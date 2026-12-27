package com.aura.lyrics.ui

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Media-time interlude indicator policy.
 *
 * Timing/animation follows AMLL R1 `InterludeTimeline.kt:10-152` and
 * `AMLLStyle.kt:68-71` / `InterludeDots.kt`. The task brief requires a 7s
 * minimum gap for the ordinary renderer; the upstream native constant is 4s.
 * Keep both explicit: [LYRIC_INTERLUDE_MIN_GAP_MS] is the task/ordinary value,
 * `AMLL_INTERLUDE_MIN_GAP_MS` records the upstream fact.
 */
const val AMLL_INTERLUDE_MIN_GAP_MS: Long = 4_000L
const val LYRIC_INTERLUDE_MIN_GAP_MS: Long = LyricVisualTokens.INTERLUDE_MIN_GAP_MS
private const val LYRIC_INTERLUDE_BREATHE_TARGET_MS = 4_500f

data class LyricInterludeVisualState(
  val scale: Float = 0f,
  val globalAlpha: Float = 0f,
  val dotAlphas: List<Float> = listOf(0f, 0f, 0f),
)

fun lyricInterludeGapEligible(gapMs: Long, minGapMs: Long = LYRIC_INTERLUDE_MIN_GAP_MS): Boolean {
  val threshold = minGapMs.takeIf { it > 0L } ?: LYRIC_INTERLUDE_MIN_GAP_MS
  return gapMs >= threshold && gapMs > 0L
}

/**
 * Deterministic three-dot breathing state at [positionMs]:
 * - first 2s: exponential scale-in;
 * - first 500ms hidden, next 500ms fade-in;
 * - middle: duration/ceil(duration/4500) breathing cycle, +/-5%;
 * - final 750ms: back-eased contraction, final 375ms: fade-out;
 * - dots brighten in thirds from 0.25 to 1 and never drop below 0.25.
 */
fun lyricInterludeVisualAt(
  startMs: Long,
  endMs: Long,
  positionMs: Long,
): LyricInterludeVisualState {
  val totalMs = (endMs - startMs).toFloat()
  val currentMs = (positionMs - startMs).toFloat()
  if (!totalMs.isFinite() || totalMs <= 0f || currentMs < 0f || currentMs > totalMs) {
    return LyricInterludeVisualState()
  }

  val breatheCount = ceil(totalMs / LYRIC_INTERLUDE_BREATHE_TARGET_MS).coerceAtLeast(1f)
  val breatheDuration = totalMs / breatheCount
  val phase = if (breatheDuration > 0f) {
    1.5f * PI.toFloat() - (currentMs / breatheDuration) * 2f * PI.toFloat()
  } else {
    0f
  }
  var scale = sin(phase) / 20f + 1f
  var globalAlpha = 1f

  if (currentMs < 2_000f) {
    scale *= lyricInterludeEaseOutExpo((currentMs / 2_000f).coerceIn(0f, 1f))
  }
  if (currentMs < 500f) {
    globalAlpha = 0f
  } else if (currentMs < 1_000f) {
    globalAlpha *= (currentMs - 500f) / 500f
  }

  val remainingMs = totalMs - currentMs
  if (remainingMs < 750f) {
    val x = ((750f - remainingMs) / 750f / 2f).coerceIn(0f, 1f)
    scale *= 1f - lyricInterludeEaseInOutBack(x)
  }
  if (remainingMs < 375f) {
    globalAlpha *= (remainingMs / 375f).coerceIn(0f, 1f)
  }

  val dotsDuration = max(0f, totalMs - 750f)
  scale = max(0f, scale) * 0.7f

  fun dotAlpha(delayMs: Float): Float {
    if (dotsDuration <= 0f) return 0.25f
    val raw = (((currentMs - delayMs) * 3f) / dotsDuration) * 0.75f
    return raw.coerceIn(0.25f, 1f)
  }

  val dot0 = dotAlpha(0f)
  val dot1 = dotAlpha(dotsDuration / 3f)
  val dot2 = dotAlpha((dotsDuration / 3f) * 2f)
  return LyricInterludeVisualState(
    scale = if (scale.isFinite()) scale.coerceIn(0f, 1f) else 0f,
    globalAlpha = globalAlpha.coerceIn(0f, 1f),
    dotAlphas = listOf(
      (globalAlpha * dot0).coerceIn(0f, 1f),
      (globalAlpha * dot1).coerceIn(0f, 1f),
      (globalAlpha * dot2).coerceIn(0f, 1f),
    ),
  )
}

private fun lyricInterludeEaseOutExpo(x: Float): Float =
  if (x >= 1f) 1f else 1f - 2f.pow(-10f * x.coerceIn(0f, 1f))

private fun lyricInterludeEaseInOutBack(x: Float): Float {
  val c1 = 1.70158f
  val c2 = c1 * 1.525f
  val t = x.coerceIn(0f, 1f)
  return if (t < 0.5f) {
    ((2f * t).pow(2) * ((c2 + 1f) * 2f * t - c2)) / 2f
  } else {
    (((2f * t - 2f).pow(2) * ((c2 + 1f) * (t * 2f - 2f) + c2)) + 2f) / 2f
  }
}
