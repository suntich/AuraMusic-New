package com.aura.music.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import androidx.documentfile.provider.DocumentFile
import com.aura.taglib.SmartArtistSplitter
import com.aura.taglib.TagLibHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

data class MediaStoreScanStats(
  val importedOrUpdated: Int,
  val removed: Int,
  val skippedUnchanged: Int,
  val totalActive: Int,
  val maxGeneration: Long,
  val maxDateModifiedSec: Long,
  val durationMs: Long,
)

class LocalLibraryScanner(
  private val context: Context,
  private val trackDao: TrackDao,
  private val albumDao: AlbumDao,
) {
  private val coverDir: File
    get() = File(context.filesDir, "cover_cache").apply { if (!exists()) mkdirs() }

  private val demoDir: File
    get() = File(context.filesDir, "demo_tracks").apply { if (!exists()) mkdirs() }

  /**
   * 高速扫描设备 MediaStore.Audio.Media 本机音乐文件：
   * - 直接读取系统媒体库游标字段（毫秒级索引上千首歌曲，避免逐首开启 TagLib/MMR 阻塞）
   * - 按 albumKey 去重提取并缓存高清静态封面（同一专辑只解码保存一次）
   * - 每 80 首分批提交数据库，UI 实时刷新；精细 TagLib 标签（BPM/Key/ReplayGain/内嵌歌词）在播放时懒加载补全
   */
  suspend fun scanMediaStore(
    delimiters: List<String>,
    whitelist: Set<String>,
    aliases: Map<String,String> = emptyMap(),
    onProgress: (scannedCount: Int, currentName: String) -> Unit = { _, _ -> },
  ): Int =
    scanMediaStoreIncremental(
      delimiters = delimiters,
      whitelist = whitelist, aliases = aliases,
      lastKnownGeneration = 0L,
      lastScanTimestampSec = 0L,
      forceFullScan = true,
      onProgress = onProgress,
    ).totalActive

  suspend fun scanMediaStoreIncremental(
    delimiters: List<String>,
    whitelist: Set<String>,
    lastKnownGeneration: Long = 0L,
    lastScanTimestampSec: Long = 0L,
    forceFullScan: Boolean = false,
    aliases: Map<String,String> = emptyMap(),
    onProgress: (scannedCount: Int, currentName: String) -> Unit = { _, _ -> },
  ): MediaStoreScanStats =
    withContext(Dispatchers.IO) {
      val startedAtMs = System.currentTimeMillis()
      val existingTracks = trackDao.getAllSnapshot().associateBy { it.id }
      val existingAlbums = albumDao.getAllSnapshot().associateBy { it.albumKey }.toMutableMap()
      val batchBuffer = ArrayList<TrackEntity>(200)
      val seenMediaStoreIds = HashSet<String>()
      val albumAggregates = linkedMapOf<String, MutableList<TrackEntity>>()
      val resolvedCoversByAlbum = HashMap<String, String?>()

      var updatedCount = 0
      var skippedUnchanged = 0
      var maxGeneration = lastKnownGeneration.coerceAtLeast(0L)
      var maxDateModified = lastScanTimestampSec.coerceAtLeast(0L)

      val projection =
        buildList {
          add(MediaStore.Audio.Media._ID)
          add(MediaStore.Audio.Media.DISPLAY_NAME)
          add(MediaStore.Audio.Media.TITLE)
          add(MediaStore.Audio.Media.ARTIST)
          add(MediaStore.Audio.Media.ALBUM)
          add(MediaStore.Audio.Media.ALBUM_ID)
          add(MediaStore.Audio.Media.DURATION)
          add(MediaStore.Audio.Media.TRACK)
          add(MediaStore.Audio.Media.YEAR)
          add(MediaStore.Audio.Media.IS_MUSIC)
          add(MediaStore.Audio.Media.MIME_TYPE)
          add(MediaStore.Audio.Media.SIZE)
          add(MediaStore.Audio.Media.DATE_MODIFIED)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            add("album_artist")
            add("bitrate")
            add(MediaStore.MediaColumns.GENERATION_MODIFIED)
          }
        }.toTypedArray()

      val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 15000"
      val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

      runCatching {
        context.contentResolver.query(
          MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
          projection,
          selection,
          null,
          sortOrder,
        )?.use { cursor ->
          val colId = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
          val colDisplay = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
          val colTitle = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
          val colArtist = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
          val colAlbum = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
          val colAlbumId = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
          val colDuration = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
          val colTrack = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
          val colYear = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
          val colMime = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
          val colSize = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
          val colDateMod = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
          val colAlbumArtist = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) cursor.getColumnIndex("album_artist") else -1
          val colBitrate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) cursor.getColumnIndex("bitrate") else -1
          val colGenMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            cursor.getColumnIndex(MediaStore.MediaColumns.GENERATION_MODIFIED)
          } else -1

          var count = 0
          while (cursor.moveToNext() && count < 10_000) {
            runCatching {
              val mediaId = cursor.getLong(colId)
              val msDuration = if (colDuration >= 0) cursor.getLong(colDuration) else 0L
              if (msDuration in 1L..4999L) return@runCatching

              val id = "ms_$mediaId"
              seenMediaStoreIds.add(id)

              val rowDateModSec = if (colDateMod >= 0) cursor.getLong(colDateMod) else 0L
              val rowGenMod = if (colGenMod >= 0) cursor.getLong(colGenMod) else 0L
              if (rowDateModSec > maxDateModified) maxDateModified = rowDateModSec
              if (rowGenMod > maxGeneration) maxGeneration = rowGenMod

              val prev = existingTracks[id]
              val isUnchangedSinceLastScan =
                !forceFullScan &&
                  prev != null &&
                  prev.sourceType == TrackSourceType.LOCAL &&
                  (lastScanTimestampSec > 0L || lastKnownGeneration > 0L) &&
                  (rowGenMod <= 0L || lastKnownGeneration <= 0L || rowGenMod <= lastKnownGeneration) &&
                  (rowDateModSec <= 0L || lastScanTimestampSec <= 0L || rowDateModSec <= lastScanTimestampSec) &&
                  (prev.coverPath == null || File(prev.coverPath).exists())

              count++
              if (isUnchangedSinceLastScan) {
                skippedUnchanged++
                if (count % 50 == 0) {
                  onProgress(count, prev!!.title)
                }
                return@runCatching
              }

              val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId)
              val displayName = if (colDisplay >= 0) cursor.getString(colDisplay).orEmpty() else ""
              val rawTitle = if (colTitle >= 0) cursor.getString(colTitle).orEmpty() else ""
              val rawArtist = if (colArtist >= 0) cursor.getString(colArtist).orEmpty() else ""
              val rawAlbum = if (colAlbum >= 0) cursor.getString(colAlbum).orEmpty() else ""
              val mediaStoreAlbumId = if (colAlbumId >= 0) cursor.getLong(colAlbumId) else -1L
              val msTrack = if (colTrack >= 0) cursor.getInt(colTrack) % 1000 else 0
              val msYear = if (colYear >= 0) cursor.getInt(colYear) else 0
              val mimeType = if (colMime >= 0) cursor.getString(colMime).orEmpty() else ""
              val sizeBytes = if (colSize >= 0) cursor.getLong(colSize) else 0L
              val rawAlbumArtist = if (colAlbumArtist >= 0) cursor.getString(colAlbumArtist).orEmpty() else ""
              val rawBitrateBps = if (colBitrate >= 0) cursor.getInt(colBitrate) else 0

              val title = rawTitle.takeIf { it.isNotBlank() && it != "<unknown>" }
                ?: displayName.substringBeforeLast('.').ifBlank { "未知曲目" }
              val artist = rawArtist.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "未知艺人"
              val album = rawAlbum.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "未知专辑"
              val albumArtist = rawAlbumArtist.takeIf { it.isNotBlank() && it != "<unknown>" } ?: artist

              if (count == 1 || count % 15 == 0) {
                onProgress(count, title)
              }

              val albumKey = AlbumKeyHelper.compute(album, albumArtist)
              val cachedCoverPath =
                resolvedCoversByAlbum.getOrPut(albumKey) {
                  val coverFile = File(coverDir, "$albumKey.jpg")
                  when {
                    coverFile.exists() && coverFile.length() > 128L -> coverFile.absolutePath
                    !existingAlbums[albumKey]?.staticCoverPath.isNullOrBlank() &&
                      File(existingAlbums[albumKey]!!.staticCoverPath!!).exists() ->
                      existingAlbums[albumKey]!!.staticCoverPath
                    else -> resolveAndCacheMediaStoreCover(uri, mediaStoreAlbumId, coverFile)
                  }
                }

              val (codecName, defaultBitDepth) = inferCodecAndBitDepth(displayName, mimeType, rawBitrateBps, sizeBytes, msDuration)
              val estBitrateKbps =
                when {
                  rawBitrateBps > 0 -> (rawBitrateBps / 1000).coerceAtLeast(64)
                  msDuration > 0L && sizeBytes > 0L -> ((sizeBytes * 8L) / msDuration).toInt().coerceIn(64, 9600)
                  else -> if (defaultBitDepth >= 24) 1411 else 320
                }

              val split = SmartArtistSplitter.split(artist, delimiters, whitelist, aliases)
              val entity =
                TrackEntity(
                  id = id,
                  uriString = uri.toString(),
                  folderTreeUri = "mediastore://audio",
                  title = title,
                  artist = artist,
                  splitArtistsPipe = "|${split.joinToString("|")}|",
                  album = album,
                  albumArtist = albumArtist,
                  albumKey = albumKey,
                  genre = prev?.genre?.takeIf { it.isNotBlank() } ?: "本机音频",
                  trackNumber = msTrack,
                  year = msYear,
                  isrc = prev?.isrc.orEmpty(),
                  durationMs = msDuration.coerceAtLeast(0L),
                  bitrateKbps = prev?.bitrateKbps?.takeIf { it > 0 } ?: estBitrateKbps,
                  sampleRateHz = prev?.sampleRateHz?.takeIf { it > 0 } ?: 44100,
                  channels = prev?.channels?.takeIf { it > 0 } ?: 2,
                  bitDepth = prev?.bitDepth?.takeIf { it > 0 } ?: defaultBitDepth,
                  codecName = prev?.codecName?.takeIf { it.isNotBlank() && it != "AUDIO" } ?: codecName,
                  bpm = prev?.bpm,
                  initialKey = prev?.initialKey,
                  replayGainDb = prev?.replayGainDb,
                  embeddedLyrics = prev?.embeddedLyrics,
                  coverPath = cachedCoverPath ?: prev?.coverPath ?: existingAlbums[albumKey]?.staticCoverPath,
                  lyricOffsetMs = prev?.lyricOffsetMs ?: 0L,
                  addedAtMs = prev?.addedAtMs ?: System.currentTimeMillis(),
                  isFavorite = prev?.isFavorite ?: false,
                  sourceType = TrackSourceType.LOCAL,
                  sourcePluginId = null,
                  remoteId = null,
                  remoteUrl = null,
                )
              updatedCount++
              batchBuffer.add(entity)
              albumAggregates.getOrPut(albumKey) { mutableListOf() }.add(entity)

              if (batchBuffer.size >= 200) {
                trackDao.upsertAll(batchBuffer.toList())
                batchBuffer.clear()
              }
            }
          }
        }
      }.onFailure { err ->
        Log.e("LocalLibraryScanner", "MediaStore scan failed", err)
      }

      if (batchBuffer.isNotEmpty()) {
        trackDao.upsertAll(batchBuffer.toList())
        batchBuffer.clear()
      }

      // Prune MediaStore records that no longer exist on device
      val deletedMediaStoreIds =
        existingTracks.keys
          .filter { it.startsWith("ms_") && it !in seenMediaStoreIds }
      if (deletedMediaStoreIds.isNotEmpty()) {
        deletedMediaStoreIds.chunked(400).forEach { chunk ->
          runCatching { trackDao.deleteByIds(chunk) }
        }
      }

      if (albumAggregates.isNotEmpty()) {
        upsertAlbumsFromBuckets(albumAggregates, existingAlbums)
      }

      val durationMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
      Log.i(
        "LocalLibraryScanner",
        "MediaStore scan finished in ${durationMs}ms: updated=$updatedCount, skipped=$skippedUnchanged, removed=${deletedMediaStoreIds.size}, active=${seenMediaStoreIds.size}",
      )
      MediaStoreScanStats(
        importedOrUpdated = updatedCount,
        removed = deletedMediaStoreIds.size,
        skippedUnchanged = skippedUnchanged,
        totalActive = seenMediaStoreIds.size,
        maxGeneration = maxGeneration,
        maxDateModifiedSec = maxDateModified,
        durationMs = durationMs,
      )
    }

  private fun inferCodecAndBitDepth(
    displayName: String,
    mimeType: String,
    bitrateBps: Int,
    sizeBytes: Long,
    durationMs: Long,
  ): Pair<String, Int> {
    val ext = displayName.substringAfterLast('.', "").lowercase()
    val m = mimeType.lowercase()
    return when {
      ext == "flac" || m.contains("flac") -> "FLAC" to 24
      ext == "alac" || m.contains("alac") -> "ALAC" to 24
      ext == "wav" || m.contains("wav") || m.contains("pcm") -> "WAV PCM" to 24
      ext == "ape" -> "Monkey's Audio" to 24
      ext == "dsf" || ext == "dff" -> "DSD" to 24
      ext == "mp3" || m.contains("mpeg") -> "MP3" to 16
      ext == "ogg" || m.contains("ogg") || m.contains("vorbis") -> "Vorbis" to 16
      ext == "opus" || m.contains("opus") -> "Opus" to 16
      ext == "m4a" || ext == "aac" || m.contains("mp4") || m.contains("aac") -> {
        val estBps =
          if (bitrateBps > 0) bitrateBps / 1000
          else if (durationMs > 0L) ((sizeBytes * 8L) / durationMs).toInt() else 256
        if (estBps > 450) "ALAC" to 24 else "AAC" to 16
      }
      else -> ext.uppercase().ifBlank { "AUDIO" } to 16
    }
  }

  suspend fun scanFolder(
    treeUri: Uri,
    delimiters: List<String>,
    whitelist: Set<String>,
    aliases: Map<String,String> = emptyMap(),
    onProgress: (scannedCount: Int, currentName: String) -> Unit = { _, _ -> },
  ): Int =
    withContext(Dispatchers.IO) {
      val root = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull() ?: return@withContext 0
      val audioFiles = mutableListOf<DocumentFile>()
      val cueFiles = mutableListOf<DocumentFile>()
      val visitedDirs = mutableSetOf<String>()
      collectFiles(root, audioFiles, cueFiles, visitedDirs, depth = 0)

      val existingTracks = trackDao.getAllSnapshot().associateBy { it.id }
      val existingAlbums = albumDao.getAllSnapshot().associateBy { it.albumKey }.toMutableMap()
      val results = java.util.Collections.synchronizedList(mutableListOf<TrackEntity>())
      val albumAggregates = java.util.concurrent.ConcurrentHashMap<String, MutableList<TrackEntity>>()
      val coverLockMap = java.util.concurrent.ConcurrentHashMap<String, String>()
      val treeStr = treeUri.toString()

      val limitedIo = Dispatchers.IO.limitedParallelism(4)
      val counter = java.util.concurrent.atomic.AtomicInteger(0)

      audioFiles.chunked(24).forEach { chunk ->
        val chunkEntities =
          coroutineScope {
            chunk.mapIndexed { localIdx, file ->
              val globalIdx = counter.getAndIncrement()
              async(limitedIo) {
                runCatching {
                  val name = file.name ?: "Track"
                  if (globalIdx == 0 || globalIdx % 8 == 0) {
                    onProgress(globalIdx + 1, name)
                  }
                  val prelim = TagLibHelper.readMetadata(context, file.uri, readPictures = false) ?: return@runCatching null
                  val albumArtist = prelim.albumArtist.ifBlank { prelim.artist }
                  val albumKey = AlbumKeyHelper.compute(prelim.album, albumArtist)
                  val coverPath =
                    coverLockMap[albumKey] ?: run {
                      val coverFile = File(coverDir, "$albumKey.jpg")
                      val resolved =
                        when {
                          coverFile.exists() && coverFile.length() > 128L -> coverFile.absolutePath
                          !existingAlbums[albumKey]?.staticCoverPath.isNullOrBlank() ->
                            existingAlbums[albumKey]?.staticCoverPath
                          else -> {
                            val withPic = TagLibHelper.readMetadata(context, file.uri, readPictures = true)
                            saveDownsampledCoverBytes(withPic?.coverArtBytes, coverFile)
                          }
                        }
                      if (resolved != null) coverLockMap.putIfAbsent(albumKey, resolved)
                      resolved
                    }

                  val id = "saf_${file.uri.toString().hashCode().toUInt()}_$globalIdx"
                  val prev = existingTracks[id]
                  val split = SmartArtistSplitter.split(prelim.artist, delimiters, whitelist, aliases)
                  TrackEntity(
                    id = id,
                    uriString = file.uri.toString(),
                    folderTreeUri = treeStr,
                    title = prelim.title,
                    artist = prelim.artist,
                    splitArtistsPipe = "|${split.joinToString("|")}|",
                    album = prelim.album,
                    albumArtist = albumArtist,
                    albumKey = albumKey,
                    genre = prelim.genre.ifBlank { "无损音乐" },
                    trackNumber = prelim.trackNumber,
                    year = prelim.year,
                    isrc = prelim.isrc,
                    durationMs = prelim.durationMs,
                    bitrateKbps = prelim.bitrateKbps,
                    sampleRateHz = prelim.sampleRateHz,
                    channels = prelim.channels,
                    bitDepth = prelim.bitDepth,
                    codecName = prelim.codecName,
                    bpm = prelim.bpm ?: prev?.bpm,
                    initialKey = prelim.initialKey ?: prev?.initialKey,
                    replayGainDb = prelim.replayGainDb ?: prev?.replayGainDb,
                    embeddedLyrics = prelim.embeddedLyrics ?: prev?.embeddedLyrics,
                    coverPath = coverPath,
                    lyricOffsetMs = prev?.lyricOffsetMs ?: 0L,
                    addedAtMs = prev?.addedAtMs ?: System.currentTimeMillis(),
                    isFavorite = prev?.isFavorite ?: false,
                    sourceType = TrackSourceType.LOCAL,
                  )
                }.getOrNull()
              }
            }.mapNotNull { it.await() }
          }

        if (chunkEntities.isNotEmpty()) {
          trackDao.upsertAll(chunkEntities)
          results.addAll(chunkEntities)
          chunkEntities.forEach { entity ->
            albumAggregates.computeIfAbsent(entity.albumKey) { java.util.Collections.synchronizedList(mutableListOf()) }.add(entity)
          }
        }
      }

      // Parse .cue sheets safely
      for (cueDoc in cueFiles) {
        runCatching {
          val entries = TagLibHelper.readCueFile(context, cueDoc.uri)
          val cueBatch = mutableListOf<TrackEntity>()
          for (entry in entries) {
            val targetDoc = audioFiles.firstOrNull {
              it.name.equals(entry.fileRef, ignoreCase = true)
            } ?: continue
            val cueId = "cue_${cueDoc.uri.toString().hashCode().toUInt()}_${entry.trackNumber}"
            val split = SmartArtistSplitter.split(entry.performer, delimiters, whitelist, aliases)
            val albumKey = AlbumKeyHelper.compute(entry.album, entry.performer)
            val duration =
              if (entry.endMs > entry.startMs) entry.endMs - entry.startMs else 240_000L
            val entity =
              TrackEntity(
                id = cueId,
                uriString = targetDoc.uri.toString(),
                folderTreeUri = treeStr,
                title = entry.title,
                artist = entry.performer,
                splitArtistsPipe = "|${split.joinToString("|")}|",
                album = entry.album,
                albumArtist = entry.performer,
                albumKey = albumKey,
                genre = "CUE 分轨",
                trackNumber = entry.trackNumber,
                year = 0,
                isrc = "",
                durationMs = duration,
                bitrateKbps = 1411,
                sampleRateHz = 44100,
                channels = 2,
                bitDepth = 16,
                codecName = "CUE / Lossless",
                bpm = null,
                initialKey = null,
                replayGainDb = null,
                embeddedLyrics = null,
                coverPath = existingAlbums[albumKey]?.staticCoverPath,
                sourceType = TrackSourceType.LOCAL,
              )
            cueBatch.add(entity)
            results.add(entity)
            albumAggregates.computeIfAbsent(albumKey) { java.util.Collections.synchronizedList(mutableListOf()) }.add(entity)
          }
          if (cueBatch.isNotEmpty()) trackDao.upsertAll(cueBatch)
        }
      }

      if (albumAggregates.isNotEmpty()) {
        upsertAlbumsFromBuckets(albumAggregates, existingAlbums)
      }
      results.distinctBy { it.id }.size
    }

  suspend fun seedDemoTracks(): Int =
    withContext(Dispatchers.IO) {
      val existingAlbums = albumDao.getAllSnapshot().associateBy { it.albumKey }.toMutableMap()
      val demoSpecs =
        listOf(
          DemoSpec(
            id = "demo_nocturne_glass",
            title = "Midnight Prism (Demo)",
            artist = "Aura Ensemble feat. Lyra",
            albumArtist = "Aura Ensemble",
            album = "Liquid Glass Sessions",
            genre = "Ambient Electronic",
            bpm = 122.0,
            key = "8A",
            baseFreqHz = 220.0,
            durationSec = 28,
            ttml = DEMO_TTML_ONE,
          ),
          DemoSpec(
            id = "demo_horizon_pulse",
            title = "Horizon Drift (Demo)",
            artist = "Aura Ensemble",
            albumArtist = "Aura Ensemble",
            album = "Harmonic Convergence",
            genre = "Progressive House",
            bpm = 124.0,
            key = "8B",
            baseFreqHz = 261.63,
            durationSec = 28,
            ttml = DEMO_TTML_TWO,
          ),
          DemoSpec(
            id = "demo_velvet_echo",
            title = "Emerald Tide (Demo)",
            artist = "Aura Ensemble feat. Kaito",
            albumArtist = "Aura Ensemble",
            album = "Solstice Acoustics",
            genre = "Spatial Neo-Classical",
            bpm = 118.0,
            key = "9A",
            baseFreqHz = 196.0,
            durationSec = 28,
            ttml = DEMO_TTML_THREE,
          ),
        )

      val albumAggregates = linkedMapOf<String, MutableList<TrackEntity>>()
      val entities =
        demoSpecs.mapIndexed { idx, spec ->
          val wavFile = File(demoDir, "${spec.id}.wav")
          if (!wavFile.exists()) {
            writeSynthesizedAmbientWav(wavFile, spec.baseFreqHz, spec.bpm, spec.durationSec)
          }
          val split = SmartArtistSplitter.split(spec.artist)
          val albumKey = AlbumKeyHelper.compute(spec.album, spec.albumArtist)
          val generatedCover =
            existingAlbums[albumKey]?.staticCoverPath?.takeIf { File(it).exists() }
              ?: ProceduralArtworkGenerator.ensureGeneratedCoverFile(coverDir, albumKey, seedIndex = idx)
          val entity =
            TrackEntity(
              id = spec.id,
              uriString = Uri.fromFile(wavFile).toString(),
              folderTreeUri = null,
              title = spec.title,
              artist = spec.artist,
              splitArtistsPipe = "|${split.joinToString("|")}|",
              album = spec.album,
              albumArtist = spec.albumArtist,
              albumKey = albumKey,
              genre = spec.genre,
              trackNumber = 1,
              year = 2026,
              isrc = "AURA260000${idx + 1}",
              durationMs = spec.durationSec * 1000L,
              bitrateKbps = 1411,
              sampleRateHz = 44100,
              channels = 2,
              bitDepth = 16,
              codecName = "WAV PCM",
              bpm = spec.bpm,
              initialKey = spec.key,
              replayGainDb = -1.2,
              embeddedLyrics = spec.ttml,
              coverPath = generatedCover,
              sourceType = TrackSourceType.LOCAL,
            )
          albumAggregates.getOrPut(albumKey) { mutableListOf() }.add(entity)
          entity
        }
      trackDao.upsertAll(entities)
      upsertAlbumsFromBuckets(albumAggregates, existingAlbums)
      entities.size
    }

  private suspend fun upsertAlbumsFromBuckets(
    albumAggregates: Map<String, List<TrackEntity>>,
    existingAlbums: Map<String, AlbumEntity>,
  ) {
    val allTracksByKey = trackDao.getAllSnapshot().groupBy { it.albumKey }
    val albumsToUpsert =
      albumAggregates.map { (key, batchTracks) ->
        val sample = batchTracks.first()
        val existing = existingAlbums[key]
        val cover = batchTracks.firstNotNullOfOrNull { it.coverPath } ?: existing?.staticCoverPath
        val totalTracksForAlbum = allTracksByKey[key]?.size ?: batchTracks.size
        AlbumEntity(
          albumKey = key,
          albumName = sample.album,
          albumArtist = sample.albumArtist.ifBlank { sample.artist },
          staticCoverPath = cover,
          animatedCoverPath = existing?.animatedCoverPath,
          animatedCoverUrl = existing?.animatedCoverUrl,
          appleCollectionUrl = existing?.appleCollectionUrl,
          trackCount = totalTracksForAlbum,
          lookupAttemptedAtMs = existing?.lookupAttemptedAtMs ?: 0L,
          updatedAtMs = System.currentTimeMillis(),
        )
      }
    if (albumsToUpsert.isNotEmpty()) {
      albumDao.upsertAll(albumsToUpsert)
    }
  }

  private fun resolveAndCacheMediaStoreCover(
    trackUri: Uri,
    mediaStoreAlbumId: Long,
    destFile: File,
  ): String? {
    if (destFile.exists() && destFile.length() > 128L) return destFile.absolutePath

    // 1. Android 10+ loadThumbnail
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val bmp = runCatching {
        context.contentResolver.loadThumbnail(trackUri, Size(600, 600), null)
      }.getOrNull()
      if (bmp != null) {
        val saved = saveBitmapAsJpeg(bmp, destFile)
        if (saved != null) return saved
      }
    }

    // 2. MediaStore albumart URI
    if (mediaStoreAlbumId > 0L) {
      val artUri = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), mediaStoreAlbumId)
      val bytes = runCatching {
        context.contentResolver.openInputStream(artUri)?.use { it.readBytes() }
      }.getOrNull()
      val saved = saveDownsampledCoverBytes(bytes, destFile)
      if (saved != null) return saved
    }

    // 3. TagLib / MediaMetadataRetriever embedded picture
    val bytes = runCatching {
      val mmr = android.media.MediaMetadataRetriever()
      try {
        mmr.setDataSource(context, trackUri)
        mmr.embeddedPicture?.takeIf { it.size <= 8 * 1024 * 1024 }
      } finally {
        runCatching { mmr.release() }
      }
    }.getOrNull()
    return saveDownsampledCoverBytes(bytes, destFile)
  }

  private fun saveDownsampledCoverBytes(bytes: ByteArray?, destFile: File): String? {
    if (bytes == null || bytes.isEmpty()) return null
    return runCatching {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      var sample = 1
      while (bounds.outWidth / sample > 640 || bounds.outHeight / sample > 640) {
        sample *= 2
      }
      val opts = BitmapFactory.Options().apply { inSampleSize = sample }
      val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@runCatching null
      saveBitmapAsJpeg(bmp, destFile)
    }.getOrNull()
  }

  private fun saveBitmapAsJpeg(bitmap: Bitmap, destFile: File): String? =
    runCatching {
      val out = ByteArrayOutputStream()
      bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
      destFile.writeBytes(out.toByteArray())
      if (!bitmap.isRecycled) bitmap.recycle()
      destFile.absolutePath
    }.getOrNull()

  private fun collectFiles(
    dir: DocumentFile,
    audioOut: MutableList<DocumentFile>,
    cueOut: MutableList<DocumentFile>,
    visitedDirs: MutableSet<String>,
    depth: Int,
  ) {
    if (depth > 8 || audioOut.size >= 3000) return
    val dirKey = dir.uri.toString()
    if (!visitedDirs.add(dirKey)) return
    val children = runCatching { dir.listFiles() }.getOrNull() ?: return
    for (child in children) {
      if (audioOut.size >= 3000) break
      if (child.isDirectory) {
        collectFiles(child, audioOut, cueOut, visitedDirs, depth + 1)
      } else if (child.isFile) {
        val ext = child.name?.substringAfterLast('.', "")?.lowercase().orEmpty()
        when {
          ext in TagLibHelper.supportedExtensions -> audioOut.add(child)
          ext == "cue" -> cueOut.add(child)
        }
      }
    }
  }

  private fun writeSynthesizedAmbientWav(
    outFile: File,
    baseFreq: Double,
    bpm: Double,
    seconds: Int,
  ) {
    val sampleRate = 44100
    val channels = 2
    val totalFrames = sampleRate * seconds
    val dataSize = totalFrames * channels * 2
    val beatSec = 60.0 / bpm

    FileOutputStream(outFile).use { fos ->
      val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
      header.put("RIFF".toByteArray())
      header.putInt(36 + dataSize)
      header.put("WAVE".toByteArray())
      header.put("fmt ".toByteArray())
      header.putInt(16)
      header.putShort(1)
      header.putShort(channels.toShort())
      header.putInt(sampleRate)
      header.putInt(sampleRate * channels * 2)
      header.putShort((channels * 2).toShort())
      header.putShort(16)
      header.put("data".toByteArray())
      header.putInt(dataSize)
      fos.write(header.array())

      val chunkFrames = 2048
      val buf = ByteBuffer.allocate(chunkFrames * channels * 2).order(ByteOrder.LITTLE_ENDIAN)
      var frame = 0
      while (frame < totalFrames) {
        buf.clear()
        val count = minOf(chunkFrames, totalFrames - frame)
        for (i in 0 until count) {
          val t = (frame + i).toDouble() / sampleRate.toDouble()
          val beatPhase = (t % beatSec) / beatSec
          val pulse = (1.0 - beatPhase).let { it * it }
          val pad =
            0.22 * sin(2.0 * PI * baseFreq * t) +
              0.14 * sin(2.0 * PI * (baseFreq * 1.25) * t) +
              0.12 * sin(2.0 * PI * (baseFreq * 1.5) * t)
          val kick = 0.28 * pulse * sin(2.0 * PI * (55.0 + 45.0 * (1.0 - beatPhase)) * t)
          val sampleL = ((pad + kick) * 0.65 * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
          val sampleR = ((pad * 0.96 + kick) * 0.65 * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
          buf.putShort(sampleL)
          buf.putShort(sampleR)
        }
        fos.write(buf.array(), 0, count * channels * 2)
        frame += count
      }
    }
  }

  private data class DemoSpec(
    val id: String,
    val title: String,
    val artist: String,
    val albumArtist: String,
    val album: String,
    val genre: String,
    val bpm: Double,
    val key: String,
    val baseFreqHz: Double,
    val durationSec: Int,
    val ttml: String,
  )

  companion object {
    private val DEMO_TTML_ONE =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
        <head><metadata><ttm:agent xml:id="v1" type="person"/><ttm:agent xml:id="v2" type="person"/></metadata></head>
        <body><div>
          <p begin="00:00.500" end="00:05.500" ttm:agent="v1">
            <span begin="00:00.500" end="00:01.600">Glass </span>
            <span begin="00:01.600" end="00:02.900">light </span>
            <span begin="00:02.900" end="00:04.200">bends </span>
            <span begin="00:04.200" end="00:05.500">through </span>
            <span ttm:role="x-bg" begin="00:03.800" end="00:05.400">shimmering</span>
            <span ttm:role="x-translation">玻璃微光在夜色中折射流转</span>
            <span ttm:role="x-roman">gu-ra-su rai-to</span>
          </p>
          <p begin="00:05.600" end="00:11.000" ttm:agent="v2">
            <span begin="00:05.600" end="00:07.200">Every </span>
            <span begin="00:07.200" end="00:08.900">frequency </span>
            <span begin="00:08.900" end="00:11.000">breathes alive</span>
            <span ttm:role="x-translation">每一缕频率都在此刻呼吸跃动</span>
          </p>
          <p begin="00:11.200" end="00:17.500" ttm:agent="v1">
            <span begin="00:11.200" end="00:13.000">Drifting </span>
            <span begin="00:13.000" end="00:15.200">into </span>
            <span begin="00:15.200" end="00:17.500">liquid sound</span>
            <span ttm:role="x-bg" begin="00:15.500" end="00:17.400">echoes fade</span>
            <span ttm:role="x-translation">缓缓沉入液态声场的霓虹余晖</span>
          </p>
          <p begin="00:17.800" end="00:26.000" ttm:agent="v1">
            <span begin="00:17.800" end="00:20.500">Hold </span>
            <span begin="00:20.500" end="00:23.000">the </span>
            <span begin="00:23.000" end="00:26.000">midnight pulse</span>
            <span ttm:role="x-translation">捕捉午夜节拍交汇的瞬间</span>
          </p>
        </div></body>
      </tt>
      """.trimIndent()

    private val DEMO_TTML_TWO =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
        <head><metadata><ttm:agent xml:id="v1" type="person"/></metadata></head>
        <body><div>
          <p begin="00:00.800" end="00:07.000" ttm:agent="v1">
            <span begin="00:00.800" end="00:02.500">Horizon </span>
            <span begin="00:02.500" end="00:04.800">opens </span>
            <span begin="00:04.800" end="00:07.000">wide tonight</span>
            <span ttm:role="x-translation">今夜地平线在声浪中缓缓展开</span>
          </p>
          <p begin="00:07.200" end="00:14.000" ttm:agent="v1">
            <span begin="00:07.200" end="00:09.600">Phase </span>
            <span begin="00:09.600" end="00:11.800">aligned </span>
            <span begin="00:11.800" end="00:14.000">in golden light</span>
            <span ttm:role="x-translation">节拍相位与金色流光精准同步</span>
          </p>
          <p begin="00:14.200" end="00:25.000" ttm:agent="v1">
            <span begin="00:14.200" end="00:18.000">Carry </span>
            <span begin="00:18.000" end="00:21.500">the rhythm </span>
            <span begin="00:21.500" end="00:25.000">home</span>
            <span ttm:role="x-translation">伴随律动归航</span>
          </p>
        </div></body>
      </tt>
      """.trimIndent()

    private val DEMO_TTML_THREE =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
        <head>
          <metadata>
            <ttm:agent xml:id="v1" type="person"/>
            <ttm:agent xml:id="v2" type="person"/>
          </metadata>
        </head>
        <body><div>
          <p begin="00:00.600" end="00:06.800" ttm:agent="v1">
            <span begin="00:00.600" end="00:02.100">Emerald </span>
            <span begin="00:02.100" end="00:03.700">tide </span>
            <span begin="00:03.700" end="00:05.200">moves </span>
            <span begin="00:05.200" end="00:06.800">softly</span>
            <span ttm:role="x-bg" begin="00:04.900" end="00:06.700">under glass</span>
            <span ttm:role="x-translation">翡翠般的潮汐在玻璃穹顶下轻柔涌动</span>
            <span ttm:role="x-roman">e-me-ra-ru-do tai-do</span>
          </p>
          <p begin="00:07.000" end="00:13.600" ttm:agent="v2">
            <span begin="00:07.000" end="00:09.000">Silver </span>
            <span begin="00:09.000" end="00:11.200">strings </span>
            <span begin="00:11.200" end="00:13.600">echo far</span>
            <span ttm:role="x-translation">银色弦音在静谧声场中悠远回响</span>
            <span ttm:role="x-roman">shi-ru-ba su-to-rin-gu-su</span>
          </p>
          <p begin="00:13.900" end="00:20.400" ttm:agent="v1">
            <span begin="00:13.900" end="00:16.000">Breathing </span>
            <span begin="00:16.000" end="00:18.100">with </span>
            <span begin="00:18.100" end="00:20.400">northern light</span>
            <span ttm:role="x-bg" begin="00:18.200" end="00:20.200">still glowing</span>
            <span ttm:role="x-translation">与极光共呼吸，余韵微光未散</span>
          </p>
          <p begin="00:20.600" end="00:27.200" ttm:agent="v1">
            <span begin="00:20.600" end="00:22.800">Until </span>
            <span begin="00:22.800" end="00:25.000">silence </span>
            <span begin="00:25.000" end="00:27.200">blooms</span>
            <span ttm:role="x-translation">直至静谧在夜色里绽放</span>
          </p>
        </div></body>
      </tt>
      """.trimIndent()
  }
}
