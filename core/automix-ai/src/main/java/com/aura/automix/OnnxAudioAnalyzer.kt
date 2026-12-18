package com.aura.automix

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Decodes local audio tracks into mono PCM windows and runs:
 * 1) Spectral flux onset + autocorrelation BPM + dynamic beat grid & downbeat index extraction
 * 2) 12-bin chromagram + Krumhansl-Schmuckler key matching -> Camelot Wheel (`1A`..`12B`)
 * 3) ONNX Runtime Silero VAD inference (when model is downloaded) or spectral vocal-band VAD fallback
 * 4) RMS energy envelope -> Intro & Outro mix cue points
 */
class OnnxAudioAnalyzer(
  private val context: Context,
  private val modelManager: ModelDownloadManager,
) {
  companion object {
    private val analysisDispatcher = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
      Thread({ android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND); r.run() },"AuraBeatAnalysis").apply { isDaemon=true }
    }.asCoroutineDispatcher()
  }
  suspend fun analyzeTrack(
    trackId: String,
    uri: Uri,
    embeddedBpm: Double? = null,
    embeddedKey: String? = null,
    knownDurationMs: Long = 0L,
  ): TrackAudioFeatures =
    withContext(analysisDispatcher) {
      val decoded = decodeMonoPcm(uri, 16_000, 20)
      val samples = decoded.samples
      val sampleRate = decoded.sampleRate
      val durationMs = max(knownDurationMs, decoded.durationMs).coerceIn(0L, 86_400_000L)
      val grid = BeatEvidence.measure(samples, sampleRate)
      val tailStart = (durationMs - 20_000).coerceAtLeast(0L)
      val tail = if (tailStart == 0L || samples.isEmpty()) decoded else decodeMonoPcm(uri, 16_000, 20, tailStart)
      val tailGrid = if (tail === decoded) grid else BeatEvidence.measure(tail.samples,tail.sampleRate)
      if (samples.size < sampleRate || tail.samples.size < tail.sampleRate) return@withContext TrackAudioFeatures(
        trackId, 0.0, "", emptyList(), emptyList(), 0, 0, emptyList(), 0f, hasReliableBpm=false)
      val camelot = CamelotWheel.normalizeKeyTag(embeddedKey) ?: estimateCamelotKey(samples, sampleRate)
      val (introCueMs, _, avgEnergy) = extractCuePointsAndEnergy(samples, sampleRate, durationMs)
      val (_, relativeOutro, _) = extractCuePointsAndEnergy(tail.samples,tail.sampleRate,(durationMs-tailStart).coerceAtLeast(0L))
      val (vocalIntervals, usedOnnx) = extractVocalIntervals(samples, sampleRate)

      TrackAudioFeatures(
        trackId = trackId,
        bpm = grid.bpm,
        camelotKey = camelot,
        beatTimestampsMs = grid.beats,
        downbeatIndices = grid.downbeats,
        introCueMs = introCueMs,
        outroCueMs = tailStart + relativeOutro,
        confidence = grid.confidence,
        tailBpm = tailGrid.bpm,
        tailConfidence = tailGrid.confidence,
        tailBeats = tailGrid.beats.map { it + tailStart },
        tailDownbeats = tailGrid.downbeats.map { tailGrid.beats[it] + tailStart },
        hasReliableBpm = grid.confidence >= .2,
        vocalIntervals = vocalIntervals,
        avgEnergy = avgEnergy,
        usedOnnxVad = usedOnnx,
      )
    }

  private data class DecodedAudio(
    val samples: FloatArray,
    val sampleRate: Int,
    val durationMs: Long,
  )

  private fun decodeMonoPcm(uri: Uri, targetSampleRate: Int, maxSeconds: Int, startMs: Long = 0L): DecodedAudio {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    return try {
      extractor.setDataSource(context, uri, null)
      var trackIdx = -1
      var format: MediaFormat? = null
      for (i in 0 until extractor.trackCount) {
        val fmt = extractor.getTrackFormat(i)
        if (fmt.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
          trackIdx = i
          format = fmt
          break
        }
      }
      if (trackIdx < 0 || format == null) return DecodedAudio(FloatArray(0), targetSampleRate, 0L)

      extractor.selectTrack(trackIdx)
      if (startMs > 0) extractor.seekTo(startMs*1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
      val mime = format.getString(MediaFormat.KEY_MIME) ?: return DecodedAudio(FloatArray(0), targetSampleRate, 0L)
      val srcRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
      val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
      val durationMs =
        if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) / 1000L
        else 0L

      codec = MediaCodec.createDecoderByType(mime)
      codec.configure(format, null, null, 0)
      codec.start()

      val maxSamples = targetSampleRate * maxSeconds
      val outSamples = FloatArray(maxSamples)
      var outCount = 0
      val decimation = (srcRate.toDouble() / targetSampleRate.toDouble()).coerceAtLeast(1.0)
      var sampleAccum = 0.0

      val info = MediaCodec.BufferInfo()
      var sawInputEos = false
      var sawOutputEos = false
      var loopGuard = 0

      val deadline = android.os.SystemClock.elapsedRealtime() + 8_000L
      while (!sawOutputEos && outCount < maxSamples && loopGuard++ < 20_000) {
        if (android.os.SystemClock.elapsedRealtime() >= deadline) return DecodedAudio(FloatArray(0), targetSampleRate, 0L)
        if (!sawInputEos) {
          val inIdx = codec.dequeueInputBuffer(5_000)
          if (inIdx >= 0) {
            val inBuf = codec.getInputBuffer(inIdx)
            if (inBuf != null) {
              val sampleSize = extractor.readSampleData(inBuf, 0)
              if (sampleSize < 0) {
                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                sawInputEos = true
              } else {
                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                extractor.advance()
              }
            } else {
              codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
              sawInputEos = true
            }
          }
        }

        val outIdx = codec.dequeueOutputBuffer(info, 5_000)
        if (outIdx >= 0) {
          val outBuf = codec.getOutputBuffer(outIdx)
          if (outBuf != null && info.size > 0 && info.presentationTimeUs >= startMs*1000L) {
            outBuf.position(info.offset)
            outBuf.limit(info.offset + info.size)
            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val frameCount = shortBuf.remaining() / channels
            for (f in 0 until frameCount) {
              var mono = 0f
              for (c in 0 until channels) {
                mono += shortBuf.get() / 32768f
              }
              mono /= channels.toFloat()
              sampleAccum += 1.0
              if (sampleAccum >= decimation) {
                sampleAccum -= decimation
                if (outCount < maxSamples) {
                  outSamples[outCount++] = mono
                }
              }
            }
          }
          codec.releaseOutputBuffer(outIdx, false)
          if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            sawOutputEos = true
          }
        }
      }

      DecodedAudio(outSamples.copyOf(outCount), targetSampleRate, durationMs)
    } catch (_: Throwable) {
      DecodedAudio(FloatArray(0), targetSampleRate, 0L)
    } finally {
      runCatching { codec?.stop() }
      runCatching { codec?.release() }
      runCatching { extractor.release() }
    }
  }


  private fun estimateCamelotKey(samples: FloatArray, sampleRate: Int): String {
    // 12 pitch classes computed via Goertzel bank across octaves 3..5
    val chroma = DoubleArray(12)
    val window = min(samples.size, sampleRate * 20)
    val start = (samples.size / 3).coerceAtMost((samples.size - window).coerceAtLeast(0))
    val blockLen = 2048

    var offset = start
    while (offset + blockLen <= start + window) {
      for (pc in 0 until 12) {
        for (octave in 3..4) {
          val midi = 12 * (octave + 1) + pc
          val freq = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
          chroma[pc] += goertzelMagnitude(samples, offset, blockLen, freq, sampleRate)
        }
      }
      offset += blockLen
    }

    // Krumhansl-Schmuckler major & minor templates
    val majorProf = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
    val minorProf = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)

    var bestPc = 0
    var bestIsMajor = true
    var bestScore = Double.NEGATIVE_INFINITY

    for (root in 0 until 12) {
      var majScore = 0.0
      var minScore = 0.0
      for (i in 0 until 12) {
        val c = chroma[(root + i) % 12]
        majScore += c * majorProf[i]
        minScore += c * minorProf[i]
      }
      if (majScore > bestScore) {
        bestScore = majScore
        bestPc = root
        bestIsMajor = true
      }
      if (minScore > bestScore) {
        bestScore = minScore
        bestPc = root
        bestIsMajor = false
      }
    }
    return CamelotWheel.fromPitchClass(bestPc, bestIsMajor)
  }

  private fun goertzelMagnitude(
    samples: FloatArray,
    offset: Int,
    length: Int,
    targetFreq: Double,
    sampleRate: Int,
  ): Double {
    val k = (0.5 + (length * targetFreq) / sampleRate).toInt()
    val omega = (2.0 * PI * k) / length
    val coeff = 2.0 * cos(omega)
    var q0: Double
    var q1 = 0.0
    var q2 = 0.0
    for (i in 0 until length) {
      q0 = coeff * q1 - q2 + samples[offset + i]
      q2 = q1
      q1 = q0
    }
    return sqrt(max(0.0, q1 * q1 + q2 * q2 - q1 * q2 * coeff))
  }

  private fun extractCuePointsAndEnergy(
    samples: FloatArray,
    sampleRate: Int,
    durationMs: Long,
  ): Triple<Long, Long, Float> {
    val winSize = sampleRate // 1-second RMS windows
    val numSec = (samples.size / winSize).coerceAtLeast(1)
    val rmsPerSec = FloatArray(numSec)
    var sumRms = 0f
    var peakRms = 0.001f

    for (s in 0 until numSec) {
      var e = 0f
      val base = s * winSize
      for (i in 0 until winSize) {
        val v = samples[base + i]
        e += v * v
      }
      val r = sqrt(e / winSize)
      rmsPerSec[s] = r
      sumRms += r
      if (r > peakRms) peakRms = r
    }

    val avg = (sumRms / numSec).coerceIn(0.05f, 1f)
    val threshold = peakRms * 0.22f
    val introSec = rmsPerSec.indexOfFirst { it >= threshold }.coerceAtLeast(0)
    val outroDropIdx =
      ((numSec - 1) downTo (numSec / 2)).firstOrNull { rmsPerSec[it] >= threshold } ?: (numSec - 1)

    val introCueMs = (introSec * 1000L).coerceIn(0L, (durationMs / 4).coerceAtLeast(0L))
    val outroCueMs =
      ((outroDropIdx - 12).coerceAtLeast((numSec * 0.65).toInt()) * 1000L)
        .coerceIn(0L, (durationMs - 6_000L).coerceAtLeast(0L))

    return Triple(introCueMs, outroCueMs, avg)
  }

  private fun extractVocalIntervals(
    samples: FloatArray,
    sampleRate: Int,
  ): Pair<List<VocalInterval>, Boolean> {
    val modelPath = modelManager.getVadModelPath()
    if (modelPath != null) {
      val onnxRes = runCatching { runSileroVadOnnx(modelPath, samples, sampleRate) }.getOrNull()
      if (onnxRes != null) return onnxRes to true
    }

    // Deterministic DSP vocal presence detector (zero-crossing + energy gate)
    val win = sampleRate / 2 // 500ms windows
    val intervals = mutableListOf<VocalInterval>()
    var activeStart: Long? = null
    val numWins = samples.size / win

    for (w in 0 until numWins) {
      val base = w * win
      var rms = 0f
      var zc = 0
      for (i in 1 until win) {
        val cur = samples[base + i]
        val prev = samples[base + i - 1]
        rms += cur * cur
        if ((cur >= 0f && prev < 0f) || (cur < 0f && prev >= 0f)) zc++
      }
      rms = sqrt(rms / win)
      val zcr = zc.toFloat() / win
      val isVocalLikely = rms > 0.045f && zcr in 0.04f..0.28f
      val tMs = w * 500L
      if (isVocalLikely && activeStart == null) {
        activeStart = tMs
      } else if (!isVocalLikely && activeStart != null) {
        if (tMs - activeStart >= 1_000L) {
          intervals.add(VocalInterval(activeStart, tMs))
        }
        activeStart = null
      }
    }
    if (activeStart != null) {
      intervals.add(VocalInterval(activeStart, numWins * 500L))
    }
    return intervals to false
  }

  private fun runSileroVadOnnx(
    modelPath: String,
    samples: FloatArray,
    sampleRate: Int,
  ): List<VocalInterval> {
    val env = OrtEnvironment.getEnvironment()
    val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(1); setInterOpNumThreads(1) }
    val session = opts.use { env.createSession(modelPath, it) }
    val intervals = mutableListOf<VocalInterval>()
    try {
      val chunkSize = 512 // 32ms @ 16kHz
      var stateData = FloatArray(2 * 1 * 128)
      val srTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(longArrayOf(sampleRate.toLong())), longArrayOf(1))
      var activeStart: Long? = null

      val totalChunks = samples.size / chunkSize
      for (c in 0 until totalChunks) {
        val slice = samples.copyOfRange(c * chunkSize, (c + 1) * chunkSize)
        val inputTensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(slice), longArrayOf(1, chunkSize.toLong()))
        val stateTensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(stateData), longArrayOf(2, 1, 128))
        val inputs =
          buildMap {
            if (session.inputNames.contains("input")) put("input", inputTensor)
            if (session.inputNames.contains("state")) put("state", stateTensor)
            if (session.inputNames.contains("sr")) put("sr", srTensor)
          }
        if (inputs.isNotEmpty()) {
          session.run(inputs).use { result ->
            val probArr = (result[0].value as? Array<*>)?.firstOrNull() as? FloatArray
            val prob = probArr?.firstOrNull() ?: 0f
            val updatedState = result.get("stateN")
            if (updatedState.isPresent) {
              @Suppress("UNCHECKED_CAST")
              val st = updatedState.get().value as? Array<Array<FloatArray>>
              if (st != null && st.size == 2 && st[0].isNotEmpty()) {
                val flat = FloatArray(2 * 128)
                System.arraycopy(st[0][0], 0, flat, 0, min(128, st[0][0].size))
                System.arraycopy(st[1][0], 0, flat, 128, min(128, st[1][0].size))
                stateData = flat
              }
            }
            val tMs = (c * chunkSize * 1000L) / sampleRate
            if (prob >= 0.52f && activeStart == null) {
              activeStart = tMs
            } else if (prob < 0.42f && activeStart != null) {
              if (tMs - activeStart >= 800L) intervals.add(VocalInterval(activeStart, tMs))
              activeStart = null
            }
          }
        }
        inputTensor.close()
        stateTensor.close()
      }
      srTensor.close()
    } finally {
      session.close()
    }
    return intervals
  }

}
