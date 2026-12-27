package com.aura.lyrics.ui

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure layout policy for T2.6. Values are from AMLL R1:
 * - LineLayout.kt:9-39 (0.5em subline, 0.75em subline line-height, 0.15 duet inset,
 *   0.4em group vertical padding, 0.3em content gap, 10dp minimum)
 * - BackgroundVocalMotion.kt:8-76 (80 slide, 0.8 min scale, layout/translation)
 * - BackgroundVocalRenderer.kt:65-145 (300ms wrapper alpha)
 */
data class LyricLineLayoutMetrics(
  val groupVerticalPaddingPx: Float,
  val groupContentGapPx: Float,
  val subLineFontPx: Float,
  val subLineHeightPx: Float,
  val backgroundFontPx: Float,
)

data class LyricBackgroundFrame(
  val activeProgress: Float,
  val scale: Float,
  val translationYFraction: Float,
  val firstOccupiedHeightFraction: Float,
)

data class LyricBackgroundLayoutFrame(
  val layoutHeightPx: Int,
  val childYpx: Int,
)

fun resolveLyricLineLayoutMetrics(
  baseFontPx: Float,
  backgroundTextScale: Float = LyricVisualTokens.BACKGROUND_TEXT_EM_SCALE,
): LyricLineLayoutMetrics {
  val base = if (baseFontPx.isFinite() && baseFontPx > 0f) baseFontPx else 0f
  return LyricLineLayoutMetrics(
    groupVerticalPaddingPx = base * 0.4f,
    groupContentGapPx = base * 0.3f,
    subLineFontPx = base * 0.5f,
    subLineHeightPx = base * 0.75f,
    backgroundFontPx = base * backgroundTextScale.coerceIn(0.2f, 1f),
  )
}

/** AMLL floors sub/background text at 10 CSS px after font scaling. */
fun resolveLyricFontSizePx(fontPx: Float, minPx: Float = 10f): Float {
  val safe = if (fontPx.isFinite() && fontPx > 0f) fontPx else 0f
  val floor = if (minPx.isFinite() && minPx > 0f) minPx else 0f
  return max(safe, floor)
}

fun lyricContentWidthFraction(hasDuetLine: Boolean): Float =
  if (hasDuetLine) 1f - 0.15f else 1f

fun lyricBackgroundFrame(slideY: Float): LyricBackgroundFrame {
  val safeSlide = if (slideY.isFinite()) slideY else 0f
  val progress = (1f - kotlin.math.abs(safeSlide) / 80f).coerceIn(0f, 1f)
  return LyricBackgroundFrame(
    activeProgress = progress,
    scale = 0.8f + progress * 0.2f,
    translationYFraction = safeSlide / 100f,
    firstOccupiedHeightFraction = progress,
  )
}

fun lyricBackgroundHiddenSlideY(placedFirst: Boolean): Float =
  if (placedFirst) 80f else -80f

fun lyricBackgroundLayoutFrame(
  backgroundHeightPx: Int,
  gapPx: Int,
  placedFirst: Boolean,
  visible: Boolean,
  frame: LyricBackgroundFrame,
): LyricBackgroundLayoutFrame {
  val height = backgroundHeightPx.coerceAtLeast(0)
  val gap = gapPx.coerceAtLeast(0)
  val occupiedHeight =
    if (placedFirst) (height * frame.firstOccupiedHeightFraction).roundToInt()
    else if (visible) height
    else 0
  // A background-first wrapper retains its gap while collapsing; a
  // post-positioned wrapper gets no gap until visible.
  val occupiedGap = if (placedFirst || visible) gap else 0
  val childY = if (placedFirst) -(height - occupiedHeight) else occupiedGap
  return LyricBackgroundLayoutFrame(
    layoutHeightPx = (occupiedHeight + occupiedGap).coerceAtLeast(0),
    childYpx = childY,
  )
}

data class LyricBalancedItem(val widthPx: Float, val text: String = "")

/**
 * Balanced line-breaking DP matching AMLL's upstream cost shape:
 * overflow is heavily penalized; slack is squared; space/punctuation
 * boundaries get a reward; CJK boundaries cost 0.15*width squared;
 * normal word boundaries cost 0.5*width squared.
 * Returns half-open index ranges for each row.
 */
fun lyricBalancedLineRanges(
  items: List<LyricBalancedItem>,
  containerWidthPx: Float,
): List<IntRange> {
  if (items.isEmpty()) return emptyList()
  val safeWidth = if (containerWidthPx.isFinite() && containerWidthPx > 0f) containerWidthPx else 1f
  val n = items.size
  val prefix = FloatArray(n + 1)
  for (i in 0 until n) {
    val width = items[i].widthPx.takeIf { it.isFinite() && it > 0f } ?: 0f
    prefix[i + 1] = prefix[i] + width
  }
  if (prefix[n] <= safeWidth) return listOf(0 until n)

  val punctuation = setOf(
    ',', ';', ':', '!', '?', '，', '。', '；', '：', '！', '？', '、',
    '）', '】', '》', '」', '』', '’', '”', ')', '[', ']', '}', '>', '~', '…',
  )
  fun isCjk(ch: Char): Boolean = when (Character.UnicodeBlock.of(ch)) {
    Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS,
    Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A,
    Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS,
    Character.UnicodeBlock.HIRAGANA,
    Character.UnicodeBlock.KATAKANA,
    Character.UnicodeBlock.HANGUL_SYLLABLES,
    Character.UnicodeBlock.HANGUL_JAMO -> true
    else -> false
  }

  val penaltyCjk = (safeWidth * 0.15f).let { (it * it).toDouble() }
  val penaltyNormal = (safeWidth * 0.5f).let { (it * it).toDouble() }
  val rewardSpace = (safeWidth * 0.4f).let { (it * it).toDouble() }
  val rewardPunct = (safeWidth * 0.6f).let { (it * it).toDouble() }
  val dp = DoubleArray(n + 1) { Double.POSITIVE_INFINITY }
  val next = IntArray(n + 1) { -1 }
  dp[n] = 0.0

  for (i in n - 1 downTo 0) {
    for (j in i + 1..n) {
      val width = prefix[j] - prefix[i]
      val lineCost: Double = if (width > safeWidth) {
        if (j == i + 1) {
          val overflow = (width - safeWidth).toDouble()
          overflow * overflow * 1000.0
        } else {
          continue
        }
      } else {
        val slack = (safeWidth - width).toDouble()
        slack * slack
      }
      var boundary = 0.0
      if (j < n) {
        val prev = items[j - 1].text.trimEnd()
        val prevChar = prev.lastOrNull()
        val nextChars = items[j].text
        boundary = when {
          prevChar != null && prevChar in punctuation -> -rewardPunct
          items[j - 1].text.isBlank() -> -rewardSpace
          prevChar != null && nextChars.firstOrNull() != null &&
            isCjk(prevChar) && isCjk(nextChars.first()) -> penaltyCjk
          else -> penaltyNormal
        }
      }
      val total = lineCost + boundary + dp[j]
      if (total < dp[i]) {
        dp[i] = total
        next[i] = j
      }
    }
    if (!dp[i].isFinite()) {
      dp[i] = dp[i + 1] + 500.0
      next[i] = i + 1
    }
  }
  val rows = mutableListOf<IntRange>()
  var index = 0
  var guard = 0
  while (index < n && guard <= n) {
    val end = next[index].takeIf { it in (index + 1)..n } ?: (index + 1)
    rows += index until end
    index = end
    guard++
  }
  return rows
}
