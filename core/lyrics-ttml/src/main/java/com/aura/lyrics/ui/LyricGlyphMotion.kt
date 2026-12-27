package com.aura.lyrics.ui

import com.aura.lyrics.model.RubyWord
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-JVM word/charget motion and mask geometry copied from AMLL R1 behavior.
 * Source references are recorded in docs/np-spec.md (T2.5):
 * - WordMotion.kt:31-57,93-145,251-298
 * - WordMaskGradient.kt:14-135
 * - AnnotationBoxLayout.kt:18-80
 * - WordAnnotations.kt:85-117
 */
data class LyricGlyphEmphasisParams(
  val durationMs: Float,
  val amount: Float,
  val blur: Float,
)

data class LyricCharacterMotion(
  val translateXEm: Float = 0f,
  val translateYEm: Float = 0f,
  val scale: Float = 1f,
  val glowAlpha: Float = 0f,
  val glowRadiusEm: Float = 0f,
)

data class LyricMaskGradient(
  val startX: Float,
  val endX: Float,
)

private fun isCjkChar(ch: Char): Boolean = when (Character.UnicodeBlock.of(ch)) {
  Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS,
  Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A,
  Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS,
  Character.UnicodeBlock.HIRAGANA,
  Character.UnicodeBlock.KATAKANA,
  Character.UnicodeBlock.HANGUL_SYLLABLES,
  Character.UnicodeBlock.HANGUL_JAMO -> true
  else -> false
}

/** AMLL eligibility: >=1000ms, CJK text or a 2..7 character non-CJK word. */
fun isLyricEmphasisEligible(startMs: Long, endMs: Long, text: String): Boolean {
  val duration = endMs - startMs
  if (duration < 1_000L) return false
  val trimmed = text.trim()
  if (trimmed.isEmpty()) return false
  if (trimmed.any(::isCjkChar)) return true
  return trimmed.length in 2..7
}

fun lyricEmphasisParams(startMs: Long, endMs: Long, isLastWord: Boolean): LyricGlyphEmphasisParams {
  var durationMs = max(1_000L, endMs - startMs).toFloat()

  var amount = durationMs / 2_000f
  amount = if (amount > 1f) sqrt(amount) else amount.pow(3)

  var blur = durationMs / 3_000f
  blur = if (blur > 1f) sqrt(blur) else blur.pow(3)

  amount *= 0.6f
  blur *= 0.5f

  if (isLastWord) {
    amount *= 1.6f
    blur *= 1.5f
    durationMs *= 1.2f
  }

  return LyricGlyphEmphasisParams(
    durationMs = durationMs,
    amount = min(1.2f, amount),
    blur = min(0.8f, blur),
  )
}

fun lyricWordFloatOffsetEm(
  startMs: Long,
  endMs: Long,
  positionMs: Long,
  isBackground: Boolean,
): Float {
  val durationMs = max(1_000L, endMs - startMs).toFloat()
  val progress = ((positionMs - startMs).toFloat() / durationMs).coerceIn(0f, 1f)
  val eased = cubicBezierYForX(0f, 0f, 0.58f, 1f, progress)
  val multiplier = if (isBackground) 2f else 1f
  return -0.05f * multiplier * eased
}

fun lyricCharacterMotion(
  startMs: Long,
  endMs: Long,
  text: String,
  ruby: List<RubyWord>,
  positionMs: Long,
  characterIndex: Int,
  totalCharacters: Int,
  isLastWord: Boolean,
  isBackground: Boolean,
  forceEmphasize: Boolean = false,
): LyricCharacterMotion {
  if ((!forceEmphasize && !isLyricEmphasisEligible(startMs, endMs, text)) || totalCharacters <= 0) {
    return LyricCharacterMotion()
  }
  val params = lyricEmphasisParams(startMs, endMs, isLastWord)
  val rubyCharacterCount = ruby.sumOf { it.text.length }
  val anchorCount = max(1, if (rubyCharacterCount > 0) rubyCharacterCount else totalCharacters)
  val staggerMs = params.durationMs / 2.5f / anchorCount * characterIndex
  val characterStartMs = startMs + staggerMs
  val glowProgress = normalized(positionMs.toFloat(), characterStartMs, characterStartMs + params.durationMs)
  val emphasis = lyricEmphasisEasing(glowProgress)

  val floatProgress = normalized(
    positionMs.toFloat(),
    characterStartMs,
    characterStartMs + params.durationMs * 1.4f,
  )
  val backgroundMultiplier = if (isBackground) 2f else 1f
  val floatY =
    (sin(floatProgress * PI.toFloat()) * 0.05f + floatProgress * 0.05f) * backgroundMultiplier

  val horizontalPush = -emphasis * 0.03f * params.amount * (totalCharacters / 2f - characterIndex)
  val emphasisLift = -emphasis * 0.025f * params.amount
  return LyricCharacterMotion(
    translateXEm = horizontalPush,
    translateYEm = emphasisLift - floatY,
    scale = 1f + emphasis * 0.1f * params.amount,
    glowAlpha = (emphasis * params.blur).coerceIn(0f, 1f),
    glowRadiusEm = min(0.3f, params.blur * 0.3f),
  )
}

fun lyricEmphasisEasing(x: Float): Float {
  val clamped = x.coerceIn(0f, 1f)
  return if (clamped < 0.5f) {
    cubicBezierYForX(0.2f, 0.4f, 0.58f, 1f, clamped / 0.5f)
  } else {
    1f - cubicBezierYForX(0.3f, 0f, 0.58f, 1f, (clamped - 0.5f) / 0.5f)
  }
}

/** Word mask sweep; ruby segments advance the mask by UTF-16 code-unit share. */
fun lyricWordSweepProgress(
  startMs: Long,
  endMs: Long,
  ruby: List<RubyWord>,
  positionMs: Long,
): Float {
  val durationMs = (endMs - startMs).coerceAtLeast(1L)
  if (positionMs < startMs) return (positionMs - startMs).toFloat() / durationMs.toFloat()
  if (positionMs > endMs) return 1f + (positionMs - endMs).toFloat() / durationMs.toFloat()
  val segments = ruby.filter { it.text.isNotBlank() }
  val rubyCount = segments.sumOf { it.text.length }
  if (rubyCount <= 0) return (positionMs - startMs).toFloat() / durationMs.toFloat()

  var completed = 0
  for (segment in segments) {
    val segmentStart = max(segment.startMs, startMs)
    val segmentEnd = min(max(segment.endMs, segmentStart), endMs)
    val count = segment.text.length
    if (positionMs < segmentStart) return completed.toFloat() / rubyCount.toFloat()
    if (positionMs <= segmentEnd) {
      val span = segmentEnd - segmentStart
      if (span <= 0L) {
        completed += count
        continue
      }
      val progress = ((positionMs - segmentStart).toFloat() / span).coerceIn(0f, 1f)
      return (completed + count * progress) / rubyCount.toFloat()
    }
    completed += count
  }
  return 1f
}

fun lyricWordMaskGradient(
  wordLeftPx: Float,
  wordWidthPx: Float,
  wordHeightPx: Float,
  sweepProgress: Float,
  fadeWidthFactor: Float,
): LyricMaskGradient {
  val width = wordWidthPx.takeIf { it.isFinite() && it > 0f } ?: 0f
  val height = wordHeightPx.takeIf { it.isFinite() && it > 0f } ?: 0f
  val safeFactor = fadeWidthFactor.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f
  val fadeWidth = (height * safeFactor).coerceAtLeast(0.0001f)
  val halfFade = fadeWidth / 2f
  val left = if (wordLeftPx.isFinite()) wordLeftPx else 0f
  val progress = if (sweepProgress.isFinite()) sweepProgress else 0f
  val rawCenter = left + progress * width
  val center = rawCenter.coerceIn(left - halfFade, left + width + halfFade)
  return LyricMaskGradient(startX = center - halfFade, endX = center + halfFade)
}

fun lyricWordMaskGradient(
  wordLeftPx: Float,
  wordWidthPx: Float,
  wordHeightPx: Float,
  startMs: Long,
  endMs: Long,
  positionMs: Long,
  fadeWidthFactor: Float,
): LyricMaskGradient = lyricWordMaskGradient(
  wordLeftPx = wordLeftPx,
  wordWidthPx = wordWidthPx,
  wordHeightPx = wordHeightPx,
  sweepProgress = lyricWordSweepProgress(startMs, endMs, emptyList(), positionMs),
  fadeWidthFactor = fadeWidthFactor,
)

fun lyricWordMaskGradient(
  wordLeftPx: Float,
  wordWidthPx: Float,
  wordHeightPx: Float,
  startMs: Long,
  endMs: Long,
  ruby: List<RubyWord>,
  positionMs: Long,
  fadeWidthFactor: Float,
): LyricMaskGradient = lyricWordMaskGradient(
  wordLeftPx = wordLeftPx,
  wordWidthPx = wordWidthPx,
  wordHeightPx = wordHeightPx,
  sweepProgress = lyricWordSweepProgress(startMs, endMs, ruby, positionMs),
  fadeWidthFactor = fadeWidthFactor,
)

/**
 * Converts a fixed box-local mask interval into one transformed grapheme's local space.
 * Formula mirrors WordMaskGradient.kt:19-36 after the grapheme has been translated and scaled.
 */
fun inverseMapLyricMask(
  maskStartLocal: Float,
  maskEndLocal: Float,
  translateXPx: Float,
  scale: Float,
  pivotXPx: Float,
): LyricMaskGradient {
  val safeScale = if (scale.isFinite() && scale > 0.0001f) scale else 0.0001f
  fun inverse(parentX: Float): Float =
    pivotXPx + (parentX - translateXPx - pivotXPx) / safeScale
  return LyricMaskGradient(startX = inverse(maskStartLocal), endX = inverse(maskEndLocal))
}

/** Outer word footprint: max(baseWidth, romanWidth + endPadding, rubyWidth). */
fun lyricWordBoxWidthPx(
  baseWidthPx: Float,
  romanWidthPx: Float?,
  rubyWidthPx: Float?,
  romanEndPaddingPx: Float,
): Float {
  val base = baseWidthPx.takeIf { it.isFinite() && it > 0f } ?: 0f
  val roman = romanWidthPx?.takeIf { it.isFinite() && it > 0f }?.let {
    it + (romanEndPaddingPx.takeIf { it.isFinite() && it > 0f } ?: 0f)
  } ?: 0f
  val ruby = rubyWidthPx?.takeIf { it.isFinite() && it > 0f } ?: 0f
  return max(max(base, roman), ruby)
}

fun lyricRubyRowWidthPx(segmentWidthsPx: List<Float>): Float =
  segmentWidthsPx.sumOf { (it.takeIf { v -> v.isFinite() && v > 0f } ?: 0f).toDouble() }.toFloat()

fun lyricRubySegmentLeftOffsets(centerXPx: Float, segmentWidthsPx: List<Float>): FloatArray {
  val widths = segmentWidthsPx.map { it.takeIf { v -> v.isFinite() && v > 0f } ?: 0f }
  var cursor = centerXPx - lyricRubyRowWidthPx(widths) / 2f
  return FloatArray(widths.size) { index ->
    val left = cursor
    cursor += widths[index]
    left
  }
}

fun lyricRomanLeftPx(centerXPx: Float, contentWidthPx: Float, endPaddingPx: Float = 0f): Float =
  centerXPx - ((contentWidthPx.takeIf { it.isFinite() && it > 0f } ?: 0f) +
    (endPaddingPx.takeIf { it.isFinite() && it > 0f } ?: 0f)) / 2f

private fun cubicBezierYForX(x1: Float, y1: Float, x2: Float, y2: Float, x: Float): Float {
  val target = x.coerceIn(0f, 1f)
  var t = target
  repeat(6) {
    val currentX = cubic(t, x1, x2)
    val derivative = cubicDerivative(t, x1, x2)
    if (abs(derivative) > 1e-5f) {
      t = (t - (currentX - target) / derivative).coerceIn(0f, 1f)
    }
  }
  return cubic(t, y1, y2).coerceIn(0f, 1f)
}

private fun cubic(t: Float, p1: Float, p2: Float): Float {
  val oneMinusT = 1f - t
  return 3f * oneMinusT * oneMinusT * t * p1 +
    3f * oneMinusT * t * t * p2 +
    t * t * t
}

private fun cubicDerivative(t: Float, p1: Float, p2: Float): Float {
  val oneMinusT = 1f - t
  return 3f * oneMinusT * oneMinusT * p1 +
    6f * oneMinusT * t * (p2 - p1) +
    3f * t * t * (1f - p2)
}

private fun normalized(value: Float, start: Float, end: Float): Float {
  if (end <= start) return if (value >= end) 1f else 0f
  return ((value - start) / (end - start)).coerceIn(0f, 1f)
}
