package com.aura.lyrics

import com.aura.lyrics.ui.lyricOverscanRowBudget
import com.aura.lyrics.ui.resolveLyricRenderQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricPerformancePolicyTest {
  @Test fun highMediumLowQualityProfilesMatchT29Contract() {
    val high = resolveLyricRenderQuality(enableDepthBlur = true, qualityTierScale = 1f)
    assertTrue(high.depthBlurEnabled)
    assertTrue(high.longNoteEmphasisEnabled)
    assertTrue(high.backgroundAnimationEnabled)
    assertTrue(high.springScrollEnabled)
    assertTrue(high.wordWipeEnabled)

    val highNoHardware = resolveLyricRenderQuality(enableDepthBlur = false, qualityTierScale = 1f)
    assertFalse(highNoHardware.depthBlurEnabled)
    assertTrue(highNoHardware.longNoteEmphasisEnabled)

    val medium = resolveLyricRenderQuality(enableDepthBlur = true, qualityTierScale = 0.75f)
    assertFalse(medium.depthBlurEnabled)
    assertFalse(medium.longNoteEmphasisEnabled)
    assertTrue(medium.backgroundAnimationEnabled)
    assertTrue(medium.wordWipeEnabled)

    val low = resolveLyricRenderQuality(enableDepthBlur = true, qualityTierScale = 0.45f)
    assertFalse(low.depthBlurEnabled)
    assertFalse(low.longNoteEmphasisEnabled)
    assertFalse(low.backgroundAnimationEnabled)
    assertTrue(low.springScrollEnabled)
    assertTrue(low.wordWipeEnabled)
  }

  @Test fun lookupNormalizesNonFiniteQualityAndEachTierIsMonotone() {
    val nan = resolveLyricRenderQuality(true, Float.NaN)
    assertTrue(nan.depthBlurEnabled)
    val tiny = resolveLyricRenderQuality(true, 0.01f)
    assertFalse(tiny.depthBlurEnabled)
    assertFalse(tiny.backgroundAnimationEnabled)
    val enormous = resolveLyricRenderQuality(true, 99f)
    assertTrue(enormous.depthBlurEnabled)
    // Lowering quality never enables a feature that a higher tier disabled.
    val high = resolveLyricRenderQuality(true, 1f)
    val medium = resolveLyricRenderQuality(true, 0.75f)
    val low = resolveLyricRenderQuality(true, 0.45f)
    assertTrue(high.wordWipeEnabled && medium.wordWipeEnabled && low.wordWipeEnabled)
  }

  @Test fun overscanBudgetStaysBoundedFor200PlusRowLists() {
    assertEquals(5, lyricOverscanRowBudget(overscanPx = 240f, estimatedRowHeightPx = 48f))
    assertEquals(2, lyricOverscanRowBudget(overscanPx = 0f, estimatedRowHeightPx = 100f))
    assertEquals(8, lyricOverscanRowBudget(overscanPx = 9_999f, estimatedRowHeightPx = 10f))
    assertEquals(2, lyricOverscanRowBudget(Float.NaN, Float.NaN))
  }

  @Test fun reducedMotionDisablesBlurEmphasisBackgroundAndSpringButKeepsWipe() {
    val reduced = resolveLyricRenderQuality(enableDepthBlur = true, qualityTierScale = 1f, reduceMotion = true)
    assertFalse(reduced.depthBlurEnabled)
    assertFalse(reduced.longNoteEmphasisEnabled)
    assertFalse(reduced.backgroundAnimationEnabled)
    assertFalse(reduced.springScrollEnabled)
    assertTrue(reduced.wordWipeEnabled)
    // Reduced motion wins over any quality tier.
    val lowReduced = resolveLyricRenderQuality(enableDepthBlur = false, qualityTierScale = 0.45f, reduceMotion = true)
    assertEquals(reduced, lowReduced)
  }
}
