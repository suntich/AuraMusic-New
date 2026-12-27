package com.aura.lyrics

import com.aura.lyrics.ui.LyricBalancedItem
import com.aura.lyrics.ui.lyricBackgroundFrame
import com.aura.lyrics.ui.lyricBackgroundHiddenSlideY
import com.aura.lyrics.ui.lyricBackgroundLayoutFrame
import com.aura.lyrics.ui.lyricBalancedLineRanges
import com.aura.lyrics.ui.lyricContentWidthFraction
import com.aura.lyrics.ui.resolveLyricFontSizePx
import com.aura.lyrics.ui.resolveLyricLineLayoutMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricLayoutPolicyTest {
  @Test fun lineLayoutMetricsFollowUpstreamEmValues() {
    val m = resolveLyricLineLayoutMetrics(34f)
    assertEquals(13.6f, m.groupVerticalPaddingPx, 0.01f)
    assertEquals(10.2f, m.groupContentGapPx, 0.01f)
    assertEquals(17f, m.subLineFontPx, 0.01f)
    assertEquals(25.5f, m.subLineHeightPx, 0.01f)
    assertEquals(23.8f, m.backgroundFontPx, 0.01f)
    assertEquals(10f, resolveLyricFontSizePx(8f), 0.01f)
    assertEquals(0.85f, lyricContentWidthFraction(hasDuetLine = true), 0.001f)
    assertEquals(1f, lyricContentWidthFraction(hasDuetLine = false), 0.001f)
  }

  @Test fun backgroundSlideAndLayoutFrameMatchUpstreamConstants() {
    assertEquals(80f, lyricBackgroundHiddenSlideY(true), 0.001f)
    assertEquals(-80f, lyricBackgroundHiddenSlideY(false), 0.001f)
    val hidden = lyricBackgroundFrame(-80f)
    assertEquals(0f, hidden.activeProgress, 0.001f)
    assertEquals(0.8f, hidden.scale, 0.001f)
    assertEquals(-0.8f, hidden.translationYFraction, 0.001f)
    val shown = lyricBackgroundFrame(0f)
    assertEquals(1f, shown.activeProgress, 0.001f)
    assertEquals(1f, shown.scale, 0.001f)
    assertEquals(0f, shown.translationYFraction, 0.001f)
    val postHidden = lyricBackgroundLayoutFrame(40, 10, placedFirst = false, visible = false, frame = hidden)
    assertEquals(0, postHidden.layoutHeightPx)
    val postShown = lyricBackgroundLayoutFrame(40, 10, placedFirst = false, visible = true, frame = shown)
    assertEquals(50, postShown.layoutHeightPx)
    assertEquals(10, postShown.childYpx)
  }

  @Test fun balancedWrapPrefersPunctuationAndSpaceAndAvoidsOverflow() {
    val items = listOf("hello ", "world, ", "this ", "is ", "a ", "long ", "lyric").map {
      LyricBalancedItem(it.length * 10f, it)
    }
    val ranges = lyricBalancedLineRanges(items, containerWidthPx = 80f)
    assertTrue(ranges.size >= 2)
    assertEquals(0, ranges.first().first)
    assertEquals(items.lastIndex, ranges.last().last)
    val all = ranges.flatMap { it.toList() }
    assertEquals(items.indices.toList(), all)
    val narrow = lyricBalancedLineRanges(items, containerWidthPx = 1f)
    assertEquals(items.size, narrow.size)
  }
}
