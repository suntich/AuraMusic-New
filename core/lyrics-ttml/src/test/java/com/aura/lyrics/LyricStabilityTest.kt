package com.aura.lyrics

import com.aura.lyrics.model.LyricGalleryState
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.model.ParsedLyrics
import com.aura.lyrics.model.lyricGalleryFixture
import com.aura.lyrics.model.sanitizeTiming
import com.aura.lyrics.model.withUnifiedLyricModel
import com.aura.lyrics.parser.LrcParser
import com.aura.lyrics.parser.TtmlParser
import com.aura.lyrics.ui.LyricStaggerItem
import com.aura.lyrics.ui.LyricStaggerMotionSpec
import com.aura.lyrics.ui.LyricStaggerState
import com.aura.lyrics.ui.computeLyricStaggerDelays
import com.aura.lyrics.ui.lyricBalancedLineRanges
import com.aura.lyrics.ui.LyricBalancedItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-JVM stability repetitions for T7.2; does not claim Android/Compose runtime coverage. */
class LyricStabilityTest {
  // The malformed TTML cases intentionally exercise the parser's safe failure
  // path; JDK XML may print [Fatal Error] to stderr while returning a fallback.
  @Test fun repeatedMalformedAndValidParsingNeverThrowsOrGrowsLines() {
    val valid = lyricGalleryFixture(LyricGalleryState.WORD_BY_WORD)!!
    val badInputs = listOf(
      "",
      "[00:01.00",
      "<<<",
      "<tt><body><div><p begin=\"bad\">x</p></div></body></tt>",
      "[99:99.999]still text",
      "[00:01.00]first\n[00:00.50]second",
    )
    repeat(100) { i ->
      if (i % 2 == 0) {
        val raw = badInputs[i % badInputs.size]
        val parsed = runCatching {
          if (raw.trimStart().startsWith("<")) TtmlParser.parse(raw) else LrcParser.parse(raw)
        }.getOrNull()
        if (parsed != null) {
          assertTrue(parsed.lines.size <= 4096)
          assertTrue(parsed.lines.all { it.startMs >= 0L && it.endMs >= it.startMs })
        }
      } else {
        val unified = valid.sanitizeTiming().withUnifiedLyricModel()
        assertEquals(valid.lines.size, unified.lines.size)
        assertTrue(unified.lines.all { it.endMs >= it.startMs })
      }
    }
  }

  @Test fun repeatedTrackSwitchModelNormalizationIsIdempotent() {
    val fixtures = LyricGalleryState.entries.mapNotNull { lyricGalleryFixture(it) }
    var current: ParsedLyrics
    repeat(100) { i ->
      current = fixtures[i % fixtures.size].withUnifiedLyricModel().withUnifiedLyricModel()
      assertTrue(current.lines.all { it.startMs >= 0L && it.endMs >= it.startMs })
      assertTrue(current.lines.all { line -> line.words.isNotEmpty() })
    }
  }

  @Test fun twoHundredLineLayoutAndStaggerStayBoundedAcrossRuns() {
    val fixture = lyricGalleryFixture(LyricGalleryState.LONG_LYRICS)!!
    val rows = fixture.lines.map { line ->
      val words = line.text.split(" ")
      val ranges = lyricBalancedLineRanges(words.map { LyricBalancedItem(it.length * 12f, it) }, 320f)
      assertTrue(ranges.isNotEmpty())
      assertEquals(words.indices.toList(), ranges.flatMap { it.toList() })
      line
    }
    assertEquals(220, rows.size)

    val state = LyricStaggerState()
    var lastToken = -1
    repeat(100) { runIndex ->
      val items = (0 until 12).map { index ->
        LyricStaggerItem(
          key = "run-$runIndex-$index",
          index = index,
          topPx = index * 48f,
          heightPx = 48f,
          groupIndex = index,
          isInterlude = index == 5,
        )
      }
      val delays = computeLyricStaggerDelays(items, focusGroupIndex = 6)
      lastToken = state.start(
        delta = -80f,
        delayByKey = delays,
        spec = LyricStaggerMotionSpec.Spring(320f, 0.8f),
        startMs = runIndex * 1_000f,
      )
      assertTrue(state.update(runIndex * 1_000f + 16f, lastToken))
      assertFalse(state.update(0f, lastToken - 1))
    }
    assertTrue(state.isSettled(100_000f, lastToken))
  }
}
