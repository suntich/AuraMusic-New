package com.aura.lyrics

import com.aura.lyrics.model.RubyWord
import com.aura.lyrics.ui.inverseMapLyricMask
import com.aura.lyrics.ui.isLyricEmphasisEligible
import com.aura.lyrics.ui.lyricCharacterMotion
import com.aura.lyrics.ui.lyricEmphasisParams
import com.aura.lyrics.ui.lyricRomanLeftPx
import com.aura.lyrics.ui.lyricRubySegmentLeftOffsets
import com.aura.lyrics.ui.lyricWordBoxWidthPx
import com.aura.lyrics.ui.lyricWordMaskGradient
import com.aura.lyrics.ui.lyricWordSweepProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-JVM T2.5 checks for emphasis, ruby-aware masks and annotation geometry. */
class LyricGlyphMotionTest {
  @Test fun emphasisEligibilityMatchesLongNoteAndWordLengthRules() {
    assertFalse(isLyricEmphasisEligible(0, 999, "月"))
    assertTrue(isLyricEmphasisEligible(0, 1000, "月"))
    assertTrue(isLyricEmphasisEligible(0, 1000, "hello"))
    assertFalse(isLyricEmphasisEligible(0, 1000, "a"))
    assertFalse(isLyricEmphasisEligible(0, 1500, "abcdefgh"))
    val params = lyricEmphasisParams(0, 2000, isLastWord = false)
    assertEquals(2000f, params.durationMs, 0.01f)
    assertEquals(0.6f, params.amount, 0.01f)
    assertEquals(0.148f, params.blur, 0.005f)
    val last = lyricEmphasisParams(0, 2000, isLastWord = true)
    assertEquals(2400f, last.durationMs, 0.01f)
    assertEquals(0.96f, last.amount, 0.01f)
    assertEquals(0.222f, last.blur, 0.005f)
  }

  @Test fun emphasisMotionUsesUpstreamLiftScaleAndGlowBounds() {
    val mid = lyricCharacterMotion(0, 2000, "月", emptyList(), 500, 0, 2, isLastWord = false, isBackground = false, forceEmphasize = true)
    val peak = lyricCharacterMotion(0, 2000, "月", emptyList(), 1000, 0, 2, isLastWord = false, isBackground = false, forceEmphasize = true)
    assertTrue(mid.scale > 1f && mid.scale < 1.06f)
    assertEquals(1.06f, peak.scale, 0.001f)
    assertTrue(peak.translateYEm < 0f)
    assertTrue(peak.glowAlpha > 0f && peak.glowRadiusEm > 0f)
  }

  @Test fun rubyTimingDrivesSweepShareAndGradientClamp() {
    val ruby = listOf(RubyWord("つ", 0, 500), RubyWord("き", 500, 1000))
    assertEquals(0f, lyricWordSweepProgress(0, 1000, ruby, 0), 0.001f)
    assertEquals(0.25f, lyricWordSweepProgress(0, 1000, ruby, 250), 0.001f)
    assertEquals(0.75f, lyricWordSweepProgress(0, 1000, ruby, 750), 0.001f)
    assertEquals(1f, lyricWordSweepProgress(0, 1000, ruby, 1000), 0.001f)
    val grad = lyricWordMaskGradient(10f, 100f, 40f, 0.5f, 1f)
    assertEquals(40f, grad.startX, 0.001f)
    assertEquals(80f, grad.endX, 0.001f)
    val early = lyricWordMaskGradient(10f, 100f, 40f, -1f, 1f)
    assertEquals(-30f, early.startX, 0.001f)
    assertEquals(10f, early.endX, 0.001f)
  }

  @Test fun inverseMaskKeepsScreenSpaceStableWhenGlyphScales() {
    val base = lyricWordMaskGradient(10f, 100f, 40f, 0.5f, 1f)
    val mapped = inverseMapLyricMask(base.startX, base.endX, translateXPx = 0f, scale = 1.5f, pivotXPx = 50f)
    fun back(local: Float): Float = 50f + (local - 50f) * 1.5f
    assertEquals(base.startX, back(mapped.startX), 0.001f)
    assertEquals(base.endX, back(mapped.endX), 0.001f)
  }

  @Test fun annotationBoxWidthAndRubyOffsetsFollowCenteredLayout() {
    assertEquals(120f, lyricWordBoxWidthPx(80f, romanWidthPx = 100f, rubyWidthPx = 90f, romanEndPaddingPx = 20f), 0.001f)
    assertEquals(100f, lyricWordBoxWidthPx(80f, romanWidthPx = 100f, rubyWidthPx = null, romanEndPaddingPx = 0f), 0.001f)
    assertEquals(90f, lyricWordBoxWidthPx(80f, romanWidthPx = null, rubyWidthPx = 90f, romanEndPaddingPx = 0f), 0.001f)
    val offsets = lyricRubySegmentLeftOffsets(100f, listOf(20f, 30f, 10f))
    assertEquals(70f, offsets[0], 0.001f)
    assertEquals(90f, offsets[1], 0.001f)
    assertEquals(120f, offsets[2], 0.001f)
    assertEquals(90f, lyricRomanLeftPx(100f, 10f, 10f), 0.001f)
  }
}
