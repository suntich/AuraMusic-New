package com.aura.taglib

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.kyant.taglib.AudioPropertiesReadStyle
import com.kyant.taglib.Picture
import com.kyant.taglib.TagLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.roundToInt

data class AudioTagData(
  val title: String,
  val artist: String,
  val album: String,
  val albumArtist: String = "",
  val genre: String = "",
  val trackNumber: Int = 0,
  val year: Int = 0,
  val isrc: String = "",
  val bpm: Double? = null,
  val initialKey: String? = null,
  val replayGainDb: Double? = null,
  val embeddedLyrics: String? = null,
  val durationMs: Long = 0L,
  val bitrateKbps: Int = 0,
  val sampleRateHz: Int = 44100,
  val channels: Int = 2,
  val bitDepth: Int = 16,
  val codecName: String = "PCM",
  val coverArtBytes: ByteArray? = null,
)

data class CueTrackEntry(
  val trackNumber: Int,
  val title: String,
  val performer: String,
  val album: String,
  val fileRef: String,
  val startMs: Long,
  val endMs: Long,
)

object SmartArtistSplitter {
  val defaultDelimiters = listOf("/", ";", "、", " feat. ", " ft. ", " & ", ", ")
  val defaultWhitelist =
    setOf(
      "Guns N' Roses",
      "Above & Beyond",
      "Simon & Garfunkel",
      "Florence + The Machine",
      "AC/DC",
      "Earth, Wind & Fire",
      "Hall & Oates",
      "Crosby, Stills & Nash",
      "Of Monsters and Men",
      "Maroon 5",
    )

  fun split(
    rawArtist: String,
    delimiters: List<String> = defaultDelimiters,
    whitelist: Set<String> = defaultWhitelist,
    aliases: Map<String,String> = emptyMap(),
  ): List<String> {
    val trimmed = rawArtist.trim()
    if (trimmed.isEmpty()) return emptyList()
    if (whitelist.any { it.equals(trimmed, ignoreCase = true) }) {
      return listOf(aliases[trimmed.lowercase(java.util.Locale.ROOT)] ?: trimmed)
    }

    var working = trimmed
    val placeholders = mutableMapOf<String, String>()
    whitelist.forEachIndexed { idx, entry ->
      val regex = Regex(Regex.escape(entry), RegexOption.IGNORE_CASE)
      if (regex.containsMatchIn(working)) {
        val token = "__WL_${idx}__"
        placeholders[token] = entry
        working = regex.replace(working, token)
      }
    }

    var parts = listOf(working)
    for (delim in delimiters) {
      if (delim.isEmpty()) continue
      parts = parts.flatMap { segment -> segment.split(delim, ignoreCase = true) }
    }

    return parts
      .map { token ->
        var restored = token.trim()
        placeholders.forEach { (k, v) ->
          restored = restored.replace(k, v)
        }
        restored
      }
      .filter { it.isNotEmpty() }
      .map { aliases[it.lowercase(java.util.Locale.ROOT)] ?: it }
      .distinctBy { it.lowercase(java.util.Locale.ROOT) }
  }
}

object CueSheetParser {
  fun parse(cueContent: String, fallbackAlbum: String = "CUE Album"): List<CueTrackEntry> {
    val lines = cueContent.lines().map { it.trim() }
    var albumTitle = fallbackAlbum
    var albumPerformer = "Unknown Artist"
    var currentFile = ""
    val rawTracks = mutableListOf<Triple<Int, MutableMap<String, String>, Long>>()

    var curTrackNum = -1
    var curFields = mutableMapOf<String, String>()
    var curFile = ""

    for (line in lines) {
      when {
        line.startsWith("PERFORMER ", ignoreCase = true) && curTrackNum < 0 -> {
          albumPerformer = extractQuoted(line.substringAfter(" "))
        }
        line.startsWith("TITLE ", ignoreCase = true) && curTrackNum < 0 -> {
          albumTitle = extractQuoted(line.substringAfter(" "))
        }
        line.startsWith("FILE ", ignoreCase = true) -> {
          currentFile = extractQuoted(line.substringAfter(" "))
        }
        line.startsWith("TRACK ", ignoreCase = true) -> {
          curTrackNum = line.split(" ").getOrNull(1)?.toIntOrNull() ?: (rawTracks.size + 1)
          curFields = mutableMapOf()
          curFile = currentFile
        }
        line.startsWith("TITLE ", ignoreCase = true) && curTrackNum >= 0 -> {
          curFields["title"] = extractQuoted(line.substringAfter(" "))
        }
        line.startsWith("PERFORMER ", ignoreCase = true) && curTrackNum >= 0 -> {
          curFields["performer"] = extractQuoted(line.substringAfter(" "))
        }
        line.startsWith("INDEX 01 ", ignoreCase = true) && curTrackNum >= 0 -> {
          val ts = line.substringAfter("INDEX 01 ").trim()
          val startMs = parseCueTimestamp(ts)
          curFields["file"] = curFile
          rawTracks.add(Triple(curTrackNum, curFields, startMs))
          curTrackNum = -1
        }
      }
    }

    return rawTracks.mapIndexed { idx, (num, fields, startMs) ->
      val nextStart = rawTracks.getOrNull(idx + 1)?.third ?: -1L
      CueTrackEntry(
        trackNumber = num,
        title = fields["title"] ?: "Track $num",
        performer = fields["performer"] ?: albumPerformer,
        album = albumTitle,
        fileRef = fields["file"] ?: "",
        startMs = startMs,
        endMs = nextStart,
      )
    }
  }

  private fun extractQuoted(raw: String): String {
    val first = raw.indexOf('"')
    val last = raw.lastIndexOf('"')
    return if (first in 0 until last) raw.substring(first + 1, last) else raw.trim()
  }

  private fun parseCueTimestamp(ts: String): Long {
    val parts = ts.split(":").mapNotNull { it.toLongOrNull() }
    if (parts.size < 3) return 0L
    val minutes = parts[0]
    val seconds = parts[1]
    val frames = parts[2]
    return (minutes * 60_000L) + (seconds * 1_000L) + ((frames * 1000.0 / 75.0).roundToInt())
  }
}

object TagLibHelper {
  val supportedExtensions =
    setOf("flac", "alac", "wav", "ape", "mp3", "m4a", "aac", "ogg", "opus", "dsf", "dff", "wv")

  suspend fun readMetadata(
    context: Context,
    uri: Uri,
    readPictures: Boolean = true,
  ): AudioTagData? =
    withContext(Dispatchers.IO) {
      val displayName = resolveDisplayName(context, uri)
      val ext = displayName.substringAfterLast('.', "").lowercase()
      val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "未知曲目" }

      var title = fallbackTitle
      var artist = "未知艺人"
      var album = "未知专辑"
      var albumArtist = ""
      var genre = ""
      var trackNumber = 0
      var year = 0
      var isrc = ""
      var bpm: Double? = null
      var initialKey: String? = null
      var replayGainDb: Double? = null
      var lyrics: String? = null
      var durationMs = 0L
      var bitrate = 0
      var sampleRate = 44100
      var channels = 2
      var bitDepth = if (ext in setOf("flac", "alac", "wav", "ape", "dsf", "dff")) 24 else 16
      var coverBytes: ByteArray? = null

      // 1. Safe Android MediaMetadataRetriever pass first (crash-proof across OEM devices)
      try {
        val mmr = MediaMetadataRetriever()
        try {
          mmr.setDataSource(context, uri)
          mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
          mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
          mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
          mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)?.takeIf { it.isNotBlank() }?.let { albumArtist = it }
          mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.takeIf { it.isNotBlank() }?.let { genre = it }
          mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
            ?.substringBefore('/')?.toIntOrNull()?.let { trackNumber = it }
          mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.take(4)?.toIntOrNull()?.let { year = it }
          mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
            if (it > 0L) durationMs = it
          }
          mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.let {
            if (it > 0) bitrate = it / 1000
          }
          if (readPictures) {
            coverBytes = mmr.embeddedPicture?.takeIf { it.size <= 8 * 1024 * 1024 }
          }
        } finally {
          runCatching { mmr.release() }
        }
      } catch (_: Throwable) {
      }

      // 2. TagLib deep metadata pass with dup().detachFd() per native call to avoid fdsan double-close crashes
      try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
          val props =
            try {
              pfd.dup().use { dupPfd ->
                TagLib.getAudioProperties(dupPfd.detachFd(), AudioPropertiesReadStyle.Average)
              }
            } catch (_: Throwable) {
              null
            }
          if (props != null) {
            if (props.length > 0) durationMs = props.length.toLong() * 1000L
            if (props.bitrate > 0) bitrate = props.bitrate
            if (props.sampleRate > 0) sampleRate = props.sampleRate
            if (props.channels > 0) channels = props.channels
          }

          val meta =
            try {
              pfd.dup().use { dupPfd ->
                TagLib.getMetadata(dupPfd.detachFd(), readPictures && coverBytes == null)
              }
            } catch (_: Throwable) {
              null
            }
          if (meta != null) {
            val map = meta.propertyMap
            fun first(vararg keys: String): String? =
              keys.firstNotNullOfOrNull { k ->
                map[k]?.firstOrNull()?.takeIf { it.isNotBlank() }
                  ?: map.entries.firstOrNull { it.key.equals(k, ignoreCase = true) }?.value?.firstOrNull()?.takeIf { it.isNotBlank() }
              }

            title = first("TITLE") ?: title
            artist = first("ARTIST", "ARTISTS") ?: artist
            album = first("ALBUM") ?: album
            albumArtist = first("ALBUMARTIST", "ALBUM ARTIST") ?: albumArtist
            genre = first("GENRE") ?: genre
            if (trackNumber == 0) {
              trackNumber = first("TRACKNUMBER", "TRACK")?.substringBefore('/')?.toIntOrNull() ?: 0
            }
            if (year == 0) {
              year = first("DATE", "YEAR")?.take(4)?.toIntOrNull() ?: 0
            }
            isrc = first("ISRC") ?: ""
            bpm = first("BPM", "TBPM")?.toDoubleOrNull()
            initialKey = first("INITIALKEY", "TKEY", "KEY")
            replayGainDb =
              first("REPLAYGAIN_TRACK_GAIN")?.replace("dB", "", ignoreCase = true)?.trim()?.toDoubleOrNull()
            lyrics = first("LYRICS", "UNSYNCEDLYRICS", "SYLT", "USLT")
            if (readPictures && coverBytes == null) {
              coverBytes = meta.pictures.firstOrNull()?.data?.takeIf { it.size <= 8 * 1024 * 1024 }
            }
          }
        }
      } catch (_: Throwable) {
      }

      // 3. Refine sampleRate / bitDepth via Android MediaExtractor only when missing
      if (durationMs <= 0L || sampleRate <= 0) {
        try {
          val extractor = MediaExtractor()
          try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
              val format = extractor.getTrackFormat(i)
              val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
              if (mime.startsWith("audio/")) {
                if (durationMs <= 0L && format.containsKey(MediaFormat.KEY_DURATION)) {
                  durationMs = format.getLong(MediaFormat.KEY_DURATION) / 1000L
                }
                if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                  sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                }
                if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                  channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                }
                if (format.containsKey("bits-per-sample")) {
                  bitDepth = format.getInteger("bits-per-sample")
                }
                break
              }
            }
          } finally {
            runCatching { extractor.release() }
          }
        } catch (_: Throwable) {
        }
      }

      val codecName =
        when (ext) {
          "flac" -> "FLAC"
          "alac" -> "ALAC"
          "wav" -> "WAV PCM"
          "ape" -> "Monkey's Audio"
          "mp3" -> "MP3"
          "m4a", "aac" -> if (bitrate > 450) "ALAC / AAC" else "AAC"
          "ogg" -> "Vorbis"
          "opus" -> "Opus"
          "dsf", "dff" -> "DSD"
          else -> ext.uppercase().ifBlank { "AUDIO" }
        }

      AudioTagData(
        title = title,
        artist = artist,
        album = album,
        albumArtist = albumArtist.ifBlank { artist },
        genre = genre,
        trackNumber = trackNumber,
        year = year,
        isrc = isrc,
        bpm = bpm,
        initialKey = initialKey,
        replayGainDb = replayGainDb,
        embeddedLyrics = lyrics,
        durationMs = durationMs,
        bitrateKbps = bitrate,
        sampleRateHz = sampleRate,
        channels = channels,
        bitDepth = bitDepth,
        codecName = codecName,
        coverArtBytes = coverBytes,
      )
    }

  suspend fun writeMetadataBack(
    context: Context,
    uri: Uri,
    title: String? = null,
    artist: String? = null,
    album: String? = null,
    lyrics: String? = null,
    bpm: Double? = null,
    initialKey: String? = null,
    coverBytes: ByteArray? = null,
  ): Boolean =
    withContext(Dispatchers.IO) {
      try {
        context.contentResolver.openFileDescriptor(uri, "rw")?.use { pfd ->
          val existing =
            try {
              pfd.dup().use { dupPfd ->
                TagLib.getMetadata(dupPfd.detachFd(), false)?.propertyMap ?: hashMapOf()
              }
            } catch (_: Throwable) {
              hashMapOf()
            }
          val updated = HashMap<String, Array<String>>(existing)
          if (!title.isNullOrBlank()) updated["TITLE"] = arrayOf(title)
          if (!artist.isNullOrBlank()) updated["ARTIST"] = arrayOf(artist)
          if (!album.isNullOrBlank()) updated["ALBUM"] = arrayOf(album)
          if (!lyrics.isNullOrBlank()) {
            updated["LYRICS"] = arrayOf(lyrics)
            updated["UNSYNCEDLYRICS"] = arrayOf(lyrics)
          }
          if (bpm != null && bpm > 0.0) {
            updated["BPM"] = arrayOf(bpm.roundToInt().toString())
          }
          if (!initialKey.isNullOrBlank()) {
            updated["INITIALKEY"] = arrayOf(initialKey)
          }
          val okProps =
            try {
              pfd.dup().use { dupPfd ->
                TagLib.savePropertyMap(dupPfd.detachFd(), updated)
              }
            } catch (_: Throwable) {
              false
            }
          val okPics =
            if (coverBytes != null && coverBytes.isNotEmpty()) {
              val pic =
                Picture(
                  data = coverBytes,
                  description = "Cover",
                  pictureType = "Front Cover",
                  mimeType = if (coverBytes.size > 4 && coverBytes[0] == 0x89.toByte()) "image/png" else "image/jpeg",
                )
              try {
                pfd.dup().use { dupPfd ->
                  TagLib.savePictures(dupPfd.detachFd(), arrayOf(pic))
                }
              } catch (_: Throwable) {
                false
              }
            } else {
              true
            }
          okProps && okPics
        } ?: false
      } catch (_: Throwable) {
        false
      }
    }

  suspend fun readCueFile(context: Context, uri: Uri): List<CueTrackEntry> =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
          val content = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
          CueSheetParser.parse(content)
        } ?: emptyList()
      }.getOrDefault(emptyList())
    }

  private fun resolveDisplayName(context: Context, uri: Uri): String {
    if (uri.scheme == "content") {
      runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx) ?: "Audio"
          }
        }
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "Audio"
  }
}
