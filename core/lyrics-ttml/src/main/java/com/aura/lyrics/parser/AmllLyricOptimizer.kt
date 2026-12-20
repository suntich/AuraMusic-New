package com.aura.lyrics.parser

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import com.aura.lyrics.model.LyricAgent
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricSyllable
import kotlin.math.max
import kotlin.math.min

/**
 * Atomic lyric unit for width-balanced DP wrapping & word-level spring/wipe rendering.
 */
data class LyricWrapUnit(
  val text: String,
  val startMs: Long,
  val endMs: Long,
  val isBackground: Boolean = false,
  val isBreakPreferred: Boolean = false,
  val isCjkUnit: Boolean = false,
)

data class WrappedLyricRow(
  val units: List<LyricWrapUnit>,
  val fullText: String,
  val startMs: Long,
  val endMs: Long,
)

/**
 * AMLL-grade lyric timing normalizer and line-wrapping optimizer:
 * 1) Collapses consecutive whitespace runs cleanly while preserving word separation.
 * 2) Calibrates line startMs/endMs against actual word timestamps when word timing exists.
 * 3) Demotes excessive consecutive background lines to main lines so duet spacing stays balanced.
 * 4) Clamps backing-vocal ranges within parent line bounds.
 * 5) Trims minor consecutive line overlaps (< 100ms or < 10% of previous line duration).
 * 6) Applies up to 600ms visual anticipation lead-in without colliding with previous line end.
 * 7) Provides DP balanced multi-line word wrapping for long lyrics.
 */
object AmllLyricOptimizer {

  private val multiSpaceRegex = Regex("[ \\t\\x0B\\f\\r]+")

  fun optimizeLyricLines(
    rawLines: List<LyricLine>,
    maxAdvanceMs: Long = 450L,
  ): List<LyricLine> {
    if (rawLines.isEmpty()) return emptyList()
    return runCatching {
      val clampedAdvance = maxAdvanceMs.coerceIn(0L, 600L)
      val step1 =
        rawLines.map { line ->
          val cleanText = line.text.replace(multiSpaceRegex, " ").trim()
          val cleanSyllables =
            line.syllables
              .filter { it.text.isNotEmpty() }
              .map { syl ->
                val sText = syl.text.replace(multiSpaceRegex, " ")
                val sStart = syl.startMs.coerceAtLeast(0L)
                val sEnd = syl.endMs.coerceAtLeast(sStart + 20L)
                syl.copy(text = sText, startMs = sStart, endMs = sEnd)
              }

          val calibratedStart =
            if (cleanSyllables.isNotEmpty()) {
              cleanSyllables.minOf { it.startMs }.coerceAtLeast(0L)
            } else {
              line.startMs.coerceAtLeast(0L)
            }
          val calibratedEnd =
            if (cleanSyllables.isNotEmpty()) {
              max(cleanSyllables.maxOf { it.endMs }, calibratedStart + 80L)
            } else {
              line.endMs.coerceAtLeast(calibratedStart + 120L)
            }

          // Clamp backing vocals within parent bounds
          val clampedBacking =
            line.backingVocals.map { bg ->
              val bs = bg.startMs.coerceIn(calibratedStart, calibratedEnd)
              val be = bg.endMs.coerceIn(bs + 1L, max(calibratedEnd, bs + 1L))
              bg.copy(
                text = bg.text.replace(multiSpaceRegex, " "),
                startMs = bs,
                endMs = be,
                isBackground = true,
              )
            }

          line.copy(
            text = cleanText,
            startMs = calibratedStart,
            endMs = calibratedEnd,
            syllables = cleanSyllables,
            backingVocals = clampedBacking,
            backingText = line.backingText?.replace(multiSpaceRegex, " ")?.trim(),
          )
        }.sortedBy { it.startMs }

      // Step 3: Limit consecutive standalone BACKGROUND lines (demote > 2 consecutive)
      val step3 = ArrayList<LyricLine>(step1.size)
      var bgRun = 0
      for (item in step1) {
        if (item.agent == LyricAgent.BACKGROUND) {
          bgRun++
          if (bgRun > 2) {
            step3.add(item.copy(agent = LyricAgent.MAIN))
          } else {
            step3.add(item)
          }
        } else {
          bgRun = 0
          step3.add(item)
        }
      }

      // Step 5 & 6: Trim minor overlaps & advance start up to maxAdvanceMs without overlapping previous line
      val out = step3.toMutableList()
      for (i in out.indices) {
        val cur = out[i]
        if (i > 0) {
          val prev = out[i - 1]
          if (prev.endMs > cur.startMs) {
            val overlap = prev.endMs - cur.startMs
            val prevDur = (prev.endMs - prev.startMs).coerceAtLeast(1L)
            if (overlap < 100L || overlap < (prevDur * 0.10f).toLong()) {
              val trimmedPrevEnd = cur.startMs.coerceAtLeast(prev.startMs + 40L)
              out[i - 1] = prev.copy(endMs = trimmedPrevEnd)
            }
          }
        }
      }

      for (i in out.indices) {
        val cur = out[i]
        if (cur.hasWordTiming && clampedAdvance > 0L) {
          val prevEnd = if (i > 0) out[i - 1].endMs else 0L
          val gap = (cur.startMs - prevEnd).coerceAtLeast(0L)
          if (gap > 0L) {
            val lead = min(clampedAdvance, gap)
            val newStart = (cur.startMs - lead).coerceAtLeast(prevEnd)
            out[i] = cur.copy(startMs = newStart)
          }
        }
      }
      out
    }.getOrDefault(rawLines)
  }

  /**
   * Splits line text/syllables into cohesive wrapping units:
   * - Preserves word timestamps and whitespace gaps
   * - Splits long unspaced CJK blocks into single characters when missing per-char timestamps
   * - Keeps Latin words intact as indivisible units unless exceeding maxWidth
   */
  fun segmentLyricUnits(line: LyricLine): List<LyricWrapUnit> {
    val raw = line.syllables.filter { it.text.isNotEmpty() }
    if (raw.isEmpty()) {
      val clean = line.text.trim()
      if (clean.isEmpty()) return emptyList()
      return splitPlainTextUnits(clean, line.startMs, line.endMs.coerceAtLeast(line.startMs + 60L))
    }

    val units = mutableListOf<LyricWrapUnit>()
    // Some taggers split a decomposed accent or a variation selector into its
    // own timestamp. Keep the complete grapheme with its starting syllable.
    val text = raw.joinToString("") { it.text }
    val clusters = java.text.BreakIterator.getCharacterInstance(java.util.Locale.ROOT).apply { setText(text) }
    var offset = 0
    for (syl in raw) {
      val from = if (clusters.isBoundary(offset)) offset else clusters.following(offset)
      offset += syl.text.length
      val until = if (clusters.isBoundary(offset)) offset else clusters.following(offset)
      if (from >= until) continue
      val sStart = syl.startMs.coerceAtLeast(0L)
      val sEnd = syl.endMs.coerceAtLeast(sStart + 1L)
      // Split token if it mixes spaces or contains multi-character CJK block with single timestamp
      val parts = splitTokenPreservingWhitespace(text.substring(from, until))
      // Wrapping boundaries are not timing boundaries. A multi-character Chinese word
      // supplied as one timed span must pulse as one word, even if it wraps.
      parts.forEach { p ->
        val uStart = sStart
        val uEnd = sEnd
        val isSpaceOrPunct = p.isBlank() || (p.length == 1 && isBreakPunctuation(p[0]))
        val hasCjk = isCjkCodePoint(p.codePointAt(0))
        units.add(
          LyricWrapUnit(
            text = p,
            startMs = uStart,
            endMs = uEnd,
            isBackground = syl.isBackground,
            isBreakPreferred = isSpaceOrPunct,
            isCjkUnit = hasCjk,
          )
        )
      }
    }
    return units
  }

  private fun splitPlainTextUnits(text: String, startMs: Long, endMs: Long): List<LyricWrapUnit> {
    val parts = splitTokenPreservingWhitespace(text)
    if (parts.isEmpty()) return emptyList()
    val span = (endMs - startMs).coerceAtLeast(1L)
    val totalChars = parts.sumOf { it.length }.coerceAtLeast(1)
    var cursor = 0
    return parts.map { p ->
      val uStart = startMs + (span * cursor / totalChars)
      cursor += p.length
      val uEnd = (startMs + (span * cursor / totalChars)).coerceAtLeast(uStart + 1L)
      LyricWrapUnit(
        text = p,
        startMs = uStart,
        endMs = uEnd,
        isBreakPreferred = p.isBlank() || (p.length == 1 && isBreakPunctuation(p[0])),
        isCjkUnit = isCjkCodePoint(p.codePointAt(0)),
      )
    }
  }

  private fun splitTokenPreservingWhitespace(token: String): List<String> {
    if (token.isEmpty()) return emptyList()
    val result = mutableListOf<String>()
    val buf = StringBuilder()

    fun flushBuf() {
      if (buf.isNotEmpty()) {
        result.add(buf.toString())
        buf.clear()
      }
    }

    val boundaries = java.text.BreakIterator.getCharacterInstance(java.util.Locale.ROOT)
    boundaries.setText(token)
    var start = boundaries.first()
    var end = boundaries.next()
    while (end != java.text.BreakIterator.DONE) {
      val cluster = token.substring(start, end)
      when {
        cluster.isBlank() || isCjkCodePoint(cluster.codePointAt(0)) -> {
          flushBuf()
          result.add(cluster)
        }
        else -> {
          buf.append(cluster)
          if (cluster.length == 1 && isBreakPunctuation(cluster[0])) flushBuf()
        }
      }
      start = end
      end = boundaries.next()
    }
    flushBuf()
    return result
  }

  /**
   * DP line wrapper balancing line widths (Knuth-Plass-style quadratic raggedness minimization):
   * Priority for breaks:
   * 1) Space / punctuation boundaries (0 penalty)
   * 2) CJK character boundaries (low penalty)
   * 3) Mid-Latin-word forced splits only if a single word exceeds maxWidthPx
   */
  fun dpWrapLyricUnits(
    units: List<LyricWrapUnit>,
    maxWidthPx: Float,
    measureWidth: (String) -> Float,
  ): List<WrappedLyricRow> {
    if (units.isEmpty()) return emptyList()
    val safeMax = maxWidthPx.coerceAtLeast(32f)
    val n = units.size
    val totalStr = units.joinToString("") { it.text }
    if (measureWidth(totalStr) <= safeMax) {
      val start = units.minOf { it.startMs }
      val end = units.maxOf { it.endMs }
      return listOf(WrappedLyricRow(units, totalStr, start, end))
    }

    // Prefix widths evaluated incrementally using measureWidth on substrings for exact kerning
    val lineWidthCache = HashMap<Long, Float>(n * 2)
    fun spanWidth(from: Int, toExclusive: Int): Float {
      val key = (from.toLong() shl 24) or toExclusive.toLong()
      return lineWidthCache.getOrPut(key) {
        val sub = buildString {
          for (k in from until toExclusive) append(units[k].text)
        }.trimEnd()
        measureWidth(sub)
      }
    }

    val targetLineWidth = (safeMax * 0.84f).coerceAtLeast(16f)
    val dpCost = DoubleArray(n + 1) { Double.POSITIVE_INFINITY }
    val nextBreak = IntArray(n + 1) { n }
    dpCost[n] = 0.0

    for (i in (n - 1) downTo 0) {
      var anyFit = false
      for (j in (i + 1)..n) {
        val w = spanWidth(i, j)
        if (w > safeMax && j > i + 1) break
        anyFit = true

        val isLastLine = j == n
        val slackPenalty =
          if (isLastLine) {
            val shortPenalty = max(0f, (targetLineWidth * 0.35f) - w)
            (shortPenalty * shortPenalty).toDouble() * 0.25
          } else {
            val diff = (targetLineWidth - w).toDouble()
            diff * diff
          }

        val boundaryPenalty =
          if (!isLastLine) {
            val lastUnit = units[j - 1]
            val nextUnit = units[j]
            when {
              lastUnit.isBreakPreferred || nextUnit.text.isBlank() -> 0.0
              lastUnit.isCjkUnit && nextUnit.isCjkUnit -> 18.0
              else -> 1200.0
            }
          } else {
            0.0
          }

        val cand = slackPenalty + boundaryPenalty + dpCost[j]
        if (cand < dpCost[i]) {
          dpCost[i] = cand
          nextBreak[i] = j
        }
      }
      if (!anyFit) {
        dpCost[i] = dpCost[i + 1] + 500.0
        nextBreak[i] = i + 1
      }
    }

    val rows = mutableListOf<WrappedLyricRow>()
    var idx = 0
    while (idx < n) {
      val endIdx = nextBreak[idx].coerceIn(idx + 1, n)
      val slice = units.subList(idx, endIdx)
      val trimmed =
        slice.dropWhile { it.text.isBlank() }.dropLastWhile { it.text.isBlank() }
      if (trimmed.isEmpty()) { idx = endIdx; continue }
      val text = trimmed.joinToString("") { it.text }
      val rStart = trimmed.minOf { it.startMs }
      val rEnd = trimmed.maxOf { it.endMs }
      if (text.isNotEmpty()) {
        rows.add(WrappedLyricRow(trimmed, text, rStart, rEnd))
      }
      idx = endIdx
    }
    return rows
  }

  fun dpWrapLyricUnits(
    units: List<LyricWrapUnit>,
    maxWidthPx: Float,
    textMeasurer: TextMeasurer,
    textStyle: TextStyle,
  ): List<WrappedLyricRow> =
    dpWrapLyricUnits(units, maxWidthPx) { text ->
      if (text.isEmpty()) 0f
      else textMeasurer.measure(text = text, style = textStyle, softWrap = false).size.width.toFloat()
    }

  private fun isCjkCodePoint(code:Int): Boolean = when (Character.UnicodeScript.of(code)) {
    Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA,
    Character.UnicodeScript.KATAKANA, Character.UnicodeScript.HANGUL -> true
    else -> false
  }

  private fun isBreakPunctuation(ch: Char): Boolean =
    ch in charArrayOf(',', '.', '!', '?', ';', ':', '、', '，', '。', '！', '？', '；', '：', '-', '—', '/')
}
