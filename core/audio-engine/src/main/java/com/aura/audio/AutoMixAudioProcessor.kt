package com.aura.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class BiquadMode {
  BYPASS,
  HIGH_PASS,
  LOW_PASS,
}

/**
 * Lock-free Single-Producer Single-Consumer circular PCM ring buffer
 * for jitter-free DSP frame accumulation during WSOLA time-stretching.
 */
class LockFreePcmRingBuffer(private val capacityFrames: Int, private val channels: Int) {
  private val buffer = FloatArray(capacityFrames * channels)
  private val readPos = AtomicInteger(0)
  private val writePos = AtomicInteger(0)

  val availableFrames: Int
    get() = writePos.get() - readPos.get()

  fun clear() {
    readPos.set(0)
    writePos.set(0)
  }

  fun writeFrame(frame: FloatArray): Boolean {
    val w = writePos.get()
    val r = readPos.get()
    if (w - r >= capacityFrames) return false
    val idx = (w % capacityFrames) * channels
    for (c in 0 until channels) {
      buffer[idx + c] = frame[c]
    }
    writePos.lazySet(w + 1)
    return true
  }

  fun peekSample(frameOffset: Int, channel: Int): Float {
    val r = readPos.get()
    val absFrame = r + frameOffset
    if (absFrame >= writePos.get()) return 0f
    val idx = (absFrame % capacityFrames) * channels + channel
    return buffer[idx]
  }

  fun consumeFrames(count: Int) {
    val avail = availableFrames
    val toConsume = min(count, avail).coerceAtLeast(0)
    readPos.lazySet(readPos.get() + toConsume)
  }
}

/**
 * 2nd-order Butterworth Biquad filter (per-channel state) for Auto Mix Bass Swap:
 * - High-pass (~250Hz) strips conflicting sub-bass from incoming Deck B before the drop
 * - Low-pass sweeps outgoing Deck A smoothly during transition
 */
class StereoBiquadFilter(private val channels: Int) {
  private var b0 = 1.0
  private var b1 = 0.0
  private var b2 = 0.0
  private var a1 = 0.0
  private var a2 = 0.0

  private val x1 = DoubleArray(channels)
  private val x2 = DoubleArray(channels)
  private val y1 = DoubleArray(channels)
  private val y2 = DoubleArray(channels)

  @Volatile
  var mode: BiquadMode = BiquadMode.BYPASS
    private set

  @Volatile
  var cutoffHz: Double = 250.0
    private set

  fun configure(newMode: BiquadMode, sampleRate: Int, cutoff: Double) {
    if (newMode == mode && abs(cutoff - cutoffHz) < 1.0) return
    mode = newMode
    cutoffHz = cutoff.coerceIn(30.0, (sampleRate * 0.45).coerceAtLeast(100.0))
    if (newMode == BiquadMode.BYPASS || sampleRate <= 0) {
      b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
      return
    }

    val omega = 2.0 * PI * cutoffHz / sampleRate.toDouble()
    val sinW = sin(omega)
    val cosW = cos(omega)
    val q = 0.70710678 // Butterworth Q = 1 / sqrt(2)
    val alpha = sinW / (2.0 * q)
    val a0 = 1.0 + alpha

    if (newMode == BiquadMode.HIGH_PASS) {
      b0 = ((1.0 + cosW) / 2.0) / a0
      b1 = (-(1.0 + cosW)) / a0
      b2 = ((1.0 + cosW) / 2.0) / a0
    } else {
      b0 = ((1.0 - cosW) / 2.0) / a0
      b1 = (1.0 - cosW) / a0
      b2 = ((1.0 - cosW) / 2.0) / a0
    }
    a1 = (-2.0 * cosW) / a0
    a2 = (1.0 - alpha) / a0
  }

  fun resetState() {
    x1.fill(0.0); x2.fill(0.0); y1.fill(0.0); y2.fill(0.0)
  }

  fun processSample(channel: Int, input: Float): Float {
    if (mode == BiquadMode.BYPASS || channel >= channels) return input
    val x0 = input.toDouble()
    val y0 = b0 * x0 + b1 * x1[channel] + b2 * x2[channel] - a1 * y1[channel] - a2 * y2[channel]
    x2[channel] = x1[channel]
    x1[channel] = x0
    y2[channel] = y1[channel]
    y1[channel] = y0
    return y0.toFloat()
  }
}

/**
 * Media3 AudioProcessor powering AuraMusic's Auto Mix DSP:
 * - Lock-free ring buffer + OLA/WSOLA pitch-preserving time-stretch (`tempoRatio`)
 * - Real-time Biquad HPF/LPF Bass-Swap filtering
 * - ReplayGain + crossfade gain envelope
 * - Live RMS audio energy telemetry for AGSL Liquid Glass & Mesh Gradient UI
 */
class AutoMixAudioProcessor : BaseAudioProcessor() {

  @Volatile
  var tempoRatio: Float = 1.0f
    set(value) {
      field = value.coerceIn(0.82f, 1.22f)
    }

  @Volatile
  var gain: Float = 1.0f
    set(value) {
      field = value.coerceIn(0f, 1.5f)
    }

  @Volatile
  var replayGainLinear: Float = 1.0f

  @Volatile
  private var targetFilterMode: BiquadMode = BiquadMode.BYPASS

  @Volatile
  private var targetFilterCutoffHz: Double = 250.0

  private val _rmsEnergy = MutableStateFlow(0f)
  val rmsEnergy: StateFlow<Float> = _rmsEnergy.asStateFlow()

  private var ringBuffer = LockFreePcmRingBuffer(16_384, 2)
  private var biquad = StereoBiquadFilter(2)
  private var frameScratch = FloatArray(2)
  private var sampleRateHz = 44100
  private var channels = 2

  // WSOLA overlap-add state
  private var winLen = 1024
  private var olaTail = FloatArray(0)
  private var hasOlaTail = false

  fun setFilter(mode: BiquadMode, cutoffHz: Double = 250.0) {
    targetFilterMode = mode
    targetFilterCutoffHz = cutoffHz
    biquad.configure(mode, sampleRateHz, cutoffHz)
  }

  fun setReplayGainDb(db: Double?) {
    replayGainLinear =
      if (db == null) 1.0f
      else Math.pow(10.0, db.coerceIn(-18.0, 9.0) / 20.0).toFloat()
  }

  override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
    if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
      inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
    ) {
      throw UnhandledAudioFormatException(inputAudioFormat)
    }
    sampleRateHz = inputAudioFormat.sampleRate.coerceAtLeast(8000)
    channels = inputAudioFormat.channelCount.coerceIn(1, 8)
    ringBuffer = LockFreePcmRingBuffer(16_384, channels)
    biquad = StereoBiquadFilter(channels)
    biquad.configure(targetFilterMode, sampleRateHz, targetFilterCutoffHz)
    frameScratch = FloatArray(channels)
    winLen = (sampleRateHz / 40).coerceIn(256, 2048) // ~25ms Hann window
    olaTail = FloatArray((winLen / 2) * channels)
    hasOlaTail = false
    return AudioFormat(sampleRateHz, channels, C.ENCODING_PCM_16BIT)
  }

  private var lastRmsEmitMs = 0L

  override fun queueInput(inputBuffer: ByteBuffer) {
    val remaining = inputBuffer.remaining()
    if (remaining == 0) return

    biquad.configure(targetFilterMode, sampleRateHz, targetFilterCutoffHz)
    val inEncoding = inputAudioFormat.encoding
    val bytesPerSample = if (inEncoding == C.ENCODING_PCM_FLOAT) 4 else 2
    val bytesPerFrame = bytesPerSample * channels
    val frameCount = remaining / bytesPerFrame
    if (frameCount <= 0) {
      inputBuffer.position(inputBuffer.limit())
      return
    }

    // Fast path when tempoRatio == 1.0f (zero OLA latency)
    if (abs(tempoRatio - 1.0f) < 0.002f && ringBuffer.availableFrames == 0) {
      val outBuf = replaceOutputBuffer(frameCount * channels * 2)
      outBuf.order(ByteOrder.LITTLE_ENDIAN)
      var sqSum = 0.0
      val totalSamples = frameCount * channels
      for (f in 0 until frameCount) {
        for (c in 0 until channels) {
          val raw =
            if (inEncoding == C.ENCODING_PCM_FLOAT) inputBuffer.float
            else inputBuffer.short / 32768f
          val filtered = biquad.processSample(c, raw) * gain * replayGainLinear
          sqSum += filtered * filtered
          val clamped = (filtered * 32767f).coerceIn(-32768f, 32767f).toInt().toShort()
          outBuf.putShort(clamped)
        }
      }
      if (inputBuffer.hasRemaining()) {
        inputBuffer.position(inputBuffer.limit())
      }
      outBuf.flip()
      val now = System.currentTimeMillis()
      if (now - lastRmsEmitMs >= 33L) {
        lastRmsEmitMs = now
        _rmsEnergy.value = sqrt(sqSum / totalSamples.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f)
      }
      return
    }

    // Push decoded PCM into lock-free ring buffer for pitch-preserving WSOLA time-stretch
    for (f in 0 until frameCount) {
      for (c in 0 until channels) {
        frameScratch[c] =
          if (inEncoding == C.ENCODING_PCM_FLOAT) inputBuffer.float
          else inputBuffer.short / 32768f
      }
      ringBuffer.writeFrame(frameScratch)
    }
    if (inputBuffer.hasRemaining()) {
      inputBuffer.position(inputBuffer.limit())
    }

    val halfWin = winLen / 2
    val synthesisHop = halfWin
    val analysisHop = max(16, (synthesisHop * tempoRatio).toInt())
    val maxFramesOut = (ringBuffer.availableFrames / max(1, analysisHop) + 2) * synthesisHop
    if (maxFramesOut <= 0) return

    val outBuf = replaceOutputBuffer(maxFramesOut * channels * 2)
    outBuf.order(ByteOrder.LITTLE_ENDIAN)
    var sqSum = 0.0
    var sampleCounter = 0

    while (ringBuffer.availableFrames >= winLen + analysisHop) {
      // Best-correlation search within +/- 64 frames to minimize phase discontinuities
      val searchRadius = min(64, ringBuffer.availableFrames - winLen)
      var bestDelta = 0
      if (hasOlaTail && searchRadius > 4) {
        var bestCorr = Double.NEGATIVE_INFINITY
        for (delta in 0..searchRadius step 4) {
          var corr = 0.0
          for (i in 0 until min(64, halfWin)) {
            val a = olaTail[i * channels]
            val b = ringBuffer.peekSample(delta + i, 0)
            corr += a * b
          }
          if (corr > bestCorr) {
            bestCorr = corr
            bestDelta = delta
          }
        }
      }

      for (i in 0 until halfWin) {
        val wIn = i.toFloat() / halfWin.toFloat()
        for (c in 0 until channels) {
          val cur = ringBuffer.peekSample(bestDelta + i, c)
          val blended =
            if (hasOlaTail) olaTail[i * channels + c] * (1f - wIn) + cur * wIn
            else cur
          val processed = biquad.processSample(c, blended) * gain * replayGainLinear
          sqSum += processed * processed
          sampleCounter++
          outBuf.putShort((processed * 32767f).coerceIn(-32768f, 32767f).toInt().toShort())
        }
      }

      // Save second half of window as overlap tail for next synthesis hop
      for (i in 0 until halfWin) {
        for (c in 0 until channels) {
          olaTail[i * channels + c] = ringBuffer.peekSample(bestDelta + halfWin + i, c)
        }
      }
      hasOlaTail = true
      ringBuffer.consumeFrames(analysisHop)
    }

    outBuf.flip()
    if (sampleCounter > 0) {
      _rmsEnergy.value = sqrt(sqSum / sampleCounter).toFloat().coerceIn(0f, 1f)
    }
  }

  override fun onFlush() {
    ringBuffer.clear()
    biquad.resetState()
    hasOlaTail = false
  }

  override fun onReset() {
    ringBuffer.clear()
    biquad.resetState()
    hasOlaTail = false
  }
}
