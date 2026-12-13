package com.aura.music.data

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.aura.taglib.SmartArtistSplitter
import com.aura.taglib.TagLibHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class LocalLibraryScanner(
  private val context: Context,
  private val trackDao: TrackDao,
) {
  private val coverDir: File
    get() = File(context.filesDir, "cover_cache").apply { if (!exists()) mkdirs() }

  private val demoDir: File
    get() = File(context.filesDir, "demo_tracks").apply { if (!exists()) mkdirs() }

  suspend fun scanFolder(
    treeUri: Uri,
    delimiters: List<String>,
    whitelist: Set<String>,
    onProgress: (scannedCount: Int, currentName: String) -> Unit = { _, _ -> },
  ): Int =
    withContext(Dispatchers.IO) {
      val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext 0
      val audioFiles = mutableListOf<DocumentFile>()
      val cueFiles = mutableListOf<DocumentFile>()
      collectFiles(root, audioFiles, cueFiles)

      val results = mutableListOf<TrackEntity>()
      val treeStr = treeUri.toString()

      audioFiles.forEachIndexed { idx, file ->
        val name = file.name ?: "Track"
        onProgress(idx + 1, name)
        val meta = TagLibHelper.readMetadata(context, file.uri) ?: return@forEachIndexed
        val id = "saf_${file.uri.toString().hashCode().toUInt()}"
        var coverPath: String? = null
        if (meta.coverArtBytes != null && meta.coverArtBytes!!.isNotEmpty()) {
          val cf = File(coverDir, "$id.jpg")
          runCatching {
            cf.writeBytes(meta.coverArtBytes!!)
            coverPath = cf.absolutePath
          }
        }
        val split = SmartArtistSplitter.split(meta.artist, delimiters, whitelist)
        results.add(
          TrackEntity(
            id = id,
            uriString = file.uri.toString(),
            folderTreeUri = treeStr,
            title = meta.title,
            artist = meta.artist,
            splitArtistsPipe = "|${split.joinToString("|")}|",
            album = meta.album,
            genre = meta.genre.ifBlank { "Lossless" },
            trackNumber = meta.trackNumber,
            year = meta.year,
            isrc = meta.isrc,
            durationMs = meta.durationMs,
            bitrateKbps = meta.bitrateKbps,
            sampleRateHz = meta.sampleRateHz,
            channels = meta.channels,
            bitDepth = meta.bitDepth,
            codecName = meta.codecName,
            bpm = meta.bpm,
            initialKey = meta.initialKey,
            replayGainDb = meta.replayGainDb,
            embeddedLyrics = meta.embeddedLyrics,
            coverPath = coverPath,
          )
        )
      }

      // Parse .cue sheets to create indexed CUE tracks linked to sibling audio files
      for (cueDoc in cueFiles) {
        val entries = TagLibHelper.readCueFile(context, cueDoc.uri)
        for (entry in entries) {
          val targetDoc = audioFiles.firstOrNull {
            it.name.equals(entry.fileRef, ignoreCase = true)
          } ?: continue
          val cueId = "cue_${cueDoc.uri.toString().hashCode().toUInt()}_${entry.trackNumber}"
          val split = SmartArtistSplitter.split(entry.performer, delimiters, whitelist)
          val duration =
            if (entry.endMs > entry.startMs) entry.endMs - entry.startMs else 240_000L
          results.add(
            TrackEntity(
              id = cueId,
              uriString = targetDoc.uri.toString(),
              folderTreeUri = treeStr,
              title = entry.title,
              artist = entry.performer,
              splitArtistsPipe = "|${split.joinToString("|")}|",
              album = entry.album,
              genre = "CUE Image",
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
              coverPath = null,
            )
          )
        }
      }

      if (results.isNotEmpty()) {
        trackDao.upsertAll(results)
      }
      results.size
    }

  /**
   * Generates real playable PCM WAV acoustic demos paired with Apple Music-grade
   * syllable-by-syllable TTML lyrics (including duet agents, x-bg backing vocals,
   * transliteration, and translation) when the user loads sample tracks.
   */
  suspend fun seedDemoTracks(): Int =
    withContext(Dispatchers.IO) {
      val demoSpecs =
        listOf(
          DemoSpec(
            id = "demo_nocturne_glass",
            title = "Midnight Prism (Demo)",
            artist = "Aura Ensemble feat. Lyra",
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
            album = "Harmonic Convergence",
            genre = "Progressive House",
            bpm = 124.0,
            key = "8B",
            baseFreqHz = 261.63,
            durationSec = 28,
            ttml = DEMO_TTML_TWO,
          ),
        )

      val entities =
        demoSpecs.map { spec ->
          val wavFile = File(demoDir, "${spec.id}.wav")
          if (!wavFile.exists()) {
            writeSynthesizedAmbientWav(wavFile, spec.baseFreqHz, spec.bpm, spec.durationSec)
          }
          val split = SmartArtistSplitter.split(spec.artist)
          TrackEntity(
            id = spec.id,
            uriString = Uri.fromFile(wavFile).toString(),
            folderTreeUri = null,
            title = spec.title,
            artist = spec.artist,
            splitArtistsPipe = "|${split.joinToString("|")}|",
            album = spec.album,
            genre = spec.genre,
            trackNumber = 1,
            year = 2026,
            isrc = "AURA2600001",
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
            coverPath = null,
          )
        }
      trackDao.upsertAll(entities)
      entities.size
    }

  private fun collectFiles(
    dir: DocumentFile,
    audioOut: MutableList<DocumentFile>,
    cueOut: MutableList<DocumentFile>,
  ) {
    for (child in dir.listFiles()) {
      if (child.isDirectory) {
        collectFiles(child, audioOut, cueOut)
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
      header.putShort(1) // PCM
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
  }
}
