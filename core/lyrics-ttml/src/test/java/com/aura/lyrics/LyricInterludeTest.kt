package com.aura.lyrics

import com.aura.lyrics.ui.AMLL_INTERLUDE_MIN_GAP_MS
import com.aura.lyrics.ui.LYRIC_INTERLUDE_MIN_GAP_MS
import com.aura.lyrics.ui.lyricInterludeGapEligible
import com.aura.lyrics.ui.lyricInterludeVisualAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricInterludeTest {
  @Test fun taskThresholdIsSevenSecondsAndUpstreamConstantStaysRecorded() {
    assertEquals(7_000L, LYRIC_INTERLUDE_MIN_GAP_MS)
    assertEquals(4_000L, AMLL_INTERLUDE_MIN_GAP_MS)
    assertFalse(lyricInterludeGapEligible(4_000L, LYRIC_INTERLUDE_MIN_GAP_MS))
    assertFalse(lyricInterludeGapEligible(6_999L, LYRIC_INTERLUDE_MIN_GAP_MS))
    assertTrue(lyricInterludeGapEligible(7_000L, LYRIC_INTERLUDE_MIN_GAP_MS))
    assertTrue(lyricInterludeGapEligible(4_000L, AMLL_INTERLUDE_MIN_GAP_MS))
  }

  @Test fun visualStateFadesInAndOutAtExactAmllWindows() {
    assertTrue(lyricInterludeVisualAt(1000, 9000, 1499).globalAlpha == 0f)
    assertTrue(lyricInterludeVisualAt(1000, 9000, 1750).globalAlpha in 0f..1f)
    val hidden = lyricInterludeVisualAt(1000, 9000, 1000)
    assertEquals(0f, hidden.scale, 0.001f)
    assertEquals(0f, hidden.globalAlpha, 0.001f)
    val fading = lyricInterludeVisualAt(1000, 9000, 9000 - 187)
    assertTrue(fading.globalAlpha in 0f..1f)
    val fadeEnd = lyricInterludeVisualAt(1000, 9000, 9000 - 375)
    assertEquals(1f, fadeEnd.globalAlpha, 0.001f)
    val out = lyricInterludeVisualAt(1000, 9000, 8999)
    assertTrue(out.globalAlpha < 0.1f)
  }

  @Test fun dotsUseSteppedThirdsAndStayVisibleDuringMiddle() {
    val middle = lyricInterludeVisualAt(0, 7000, 3500)
    assertTrue(middle.scale in 0f..1f)
    assertTrue(middle.globalAlpha == 1f)
    assertEquals(3, middle.dotAlphas.size)
    assertTrue(middle.dotAlphas.all { it in 0.25f..1f })
    val startDots = lyricInterludeVisualAt(0, 7000, 2000)
    assertTrue(startDots.dotAlphas[0] >= startDots.dotAlphas[1])
    assertTrue(startDots.dotAlphas[1] >= startDots.dotAlphas[2])
  }

  @Test fun invalidRangeOrPositionRestGivesTransparentState() {
    val out = lyricInterludeVisualAt(1000, 1000, 1000)
    assertEquals(0f, out.scale, 0.001f)
    assertEquals(0f, out.globalAlpha, 0.001f)
    val before = lyricInterludeVisualAt(2000, 9000, 1000)
    assertEquals(0f, before.globalAlpha, 0.001f)
  }
}
