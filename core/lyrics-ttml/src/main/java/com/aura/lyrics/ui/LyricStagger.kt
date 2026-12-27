package com.aura.lyrics.ui

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-JVM per-line stagger model for auto-advance lyric alignment.
 *
 * Behavior follows AMLL's commitLayout rule: the topmost visible line starts
 * immediately, each following line waits one base step (50ms), and after the
 * focus line each step shrinks by 1/1.05. Interlude rows never delay.
 * See docs/np-spec.md (T2.3) for source line references.
 */
data class LyricStaggerItem(
  val key: Any,
  val index: Int,
  val topPx: Float,
  val heightPx: Float,
  val groupIndex: Int,
  val isInterlude: Boolean = false,
)

fun lyricStaggerKey(index: Int, id: String): String = "$index:$id"

fun computeLyricStaggerDelays(
  items: List<LyricStaggerItem>,
  focusGroupIndex: Int,
): Map<Any, Float> {
  if (items.isEmpty()) return emptyMap()
  val result = LinkedHashMap<Any, Float>(items.size)
  var delay = 0f
  var base = LyricVisualTokens.STAGGER_BASE_DELAY_MS
  items.sortedBy { it.index }.forEach { item ->
    if (item.isInterlude) {
      result[item.key] = 0f
    } else {
      result[item.key] = delay.coerceAtLeast(0f)
      // A line that has completely scrolled above the viewport does not
      // advance the wave (upstream checks offset + size >= 0).
      if (item.topPx + item.heightPx >= 0f) {
        delay += base
        if (item.groupIndex >= focusGroupIndex) base *= LyricVisualTokens.STAGGER_DECAY
      }
    }
  }
  return result
}

sealed interface LyricStaggerMotionSpec {
  data class Spring(val stiffness: Float, val dampingRatio: Float) : LyricStaggerMotionSpec
  data class Tween(val durationMs: Float, val easing: (Float) -> Float) : LyricStaggerMotionSpec
}

private interface LyricStaggerMotion {
  fun sample(nowMs: Float): Float
  fun isSettled(nowMs: Float): Boolean
}

private class LyricSpringMotion(
  private val from: Float,
  private val velocity: Float,
  private val startMs: Float,
  stiffness: Float,
  dampingRatio: Float,
) : LyricStaggerMotion {
  private val omega = sqrt(stiffness.coerceAtLeast(0.0001f))
  private val zeta = dampingRatio.coerceAtLeast(0f)

  override fun sample(nowMs: Float): Float {
    val elapsed = nowMs - startMs
    if (elapsed <= 0f) return from
    val t = elapsed / 1000.0
    val x0 = from.toDouble()
    val v0 = velocity.toDouble()
    val decay = zeta * omega
    return when {
      zeta < 0.999f -> {
        val wd = omega * sqrt(1.0 - zeta * zeta)
        val envelope = exp(-decay * t)
        val cosine = cos(wd * t)
        val sine = sin(wd * t)
        (envelope * (x0 * cosine + ((v0 + decay * x0) / wd) * sine)).toFloat()
      }
      zeta <= 1.001f -> {
        val envelope = exp(-omega * t)
        (envelope * (x0 + (v0 + omega * x0) * t)).toFloat()
      }
      else -> {
        val wd = omega * sqrt(zeta * zeta - 1.0)
        val r1 = -decay + wd
        val r2 = -decay - wd
        val c1 = (v0 - r2 * x0) / (r1 - r2)
        val c2 = (r1 * x0 - v0) / (r1 - r2)
        (c1 * exp(r1 * t) + c2 * exp(r2 * t)).toFloat()
      }
    }
  }

  override fun isSettled(nowMs: Float): Boolean {
    val elapsed = nowMs - startMs
    if (elapsed <= 0f) return false
    val value = sample(nowMs)
    val next = sample(nowMs + 4f)
    val velocity = abs(next - value) / 0.004f
    return abs(value) < 0.05f && velocity < 1f
  }
}

private class LyricTweenMotion(
  private val from: Float,
  private val startMs: Float,
  private val durationMs: Float,
  private val easing: (Float) -> Float,
) : LyricStaggerMotion {
  override fun sample(nowMs: Float): Float {
    val elapsed = nowMs - startMs
    if (elapsed <= 0f) return from
    if (elapsed >= durationMs) return 0f
    val progress = easing((elapsed / durationMs).coerceIn(0f, 1f))
    return from * (1f - progress)
  }

  override fun isSettled(nowMs: Float): Boolean = nowMs >= startMs + durationMs
}

private fun createStaggerMotion(
  spec: LyricStaggerMotionSpec,
  from: Float,
  startMs: Float,
): LyricStaggerMotion =
  when (spec) {
    is LyricStaggerMotionSpec.Spring ->
      LyricSpringMotion(from, 0f, startMs, spec.stiffness, spec.dampingRatio)
    is LyricStaggerMotionSpec.Tween ->
      LyricTweenMotion(from, startMs, spec.durationMs.coerceAtLeast(1f), spec.easing)
  }

/**
 * Owns one alignment run. [start] returns a token; a later run invalidates the
 * previous token, so stale frame loops stop applying scroll or clearing state.
 * All methods are single-threaded (Compose main frame clock).
 */
class LyricStaggerState {
  private var frameNowMs = 0f
  private var lastFrameNowMs = 0f
  private var generation = 0
  private var scrollMotion: LyricStaggerMotion? = null
  private val motions = HashMap<Any, LyricStaggerMotion>()
  private val delays = HashMap<Any, Float>()

  fun start(
    delta: Float,
    delayByKey: Map<Any, Float>,
    spec: LyricStaggerMotionSpec,
    startMs: Float,
  ): Int {
    generation += 1
    val token = generation
    val safeDelta = if (delta.isFinite()) delta else 0f
    scrollMotion = createStaggerMotion(spec, safeDelta, startMs)
    motions.clear()
    delays.clear()
    delayByKey.forEach { (key, delay) ->
      val safeDelay = if (delay.isFinite()) delay.coerceAtLeast(0f) else 0f
      delays[key] = safeDelay
      if (safeDelay > 0f) {
        motions[key] = createStaggerMotion(spec, safeDelta, startMs + safeDelay)
      }
    }
    frameNowMs = startMs
    lastFrameNowMs = startMs
    return token
  }

  fun update(nowMs: Float, token: Int): Boolean {
    if (token != generation) return false
    frameNowMs = nowMs
    lastFrameNowMs = nowMs
    return true
  }

  fun scrollRemainingAt(nowMs: Float): Float =
    scrollMotion?.sample(nowMs) ?: 0f

  fun offsetFor(key: Any): Float {
    val motion = motions[key] ?: return 0f
    val remaining = scrollMotion?.sample(frameNowMs) ?: 0f
    val value = motion.sample(frameNowMs) - remaining
    return if (value.isFinite()) value else 0f
  }

  fun isSettled(nowMs: Float, token: Int): Boolean {
    if (token != generation) return true
    if (scrollMotion?.isSettled(nowMs) == false) return false
    return motions.values.all { it.isSettled(nowMs) }
  }

  fun settle(token: Int) {
    if (token != generation) return
    motions.clear()
    scrollMotion = null
  }

  fun clearIf(token: Int) {
    if (token != generation) return
    clear()
  }

  fun clear() {
    generation += 1
    motions.clear()
    scrollMotion = null
  }
}
