package com.aura.lyrics

import com.aura.lyrics.ui.backgroundLineScaleSpring
import com.aura.lyrics.ui.lyricBlurDpForTier
import com.aura.lyrics.ui.lyricBlurRadiusDp
import com.aura.lyrics.ui.lyricFocusRowTopPx
import com.aura.lyrics.ui.lyricFocusSpringSpec
import com.aura.lyrics.ui.lyricRowAlphaForDistance
import com.aura.lyrics.ui.lyricRowScaleForFocus
import com.aura.lyrics.ui.mainLineScaleSpring
import com.aura.lyrics.ui.staggerDelayMsForIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure renderer policy checks for T2.2–T2.5; visual behavior is checked separately on device/CI. */
class LyricRenderConstantsTest {
  @Test fun focusScaleMatchesUpstreamMainAndBackgroundDefaults() {
    assertEquals(1f, lyricRowScaleForFocus(isActive = true, isPlaying = true), 0.0001f)
    assertEquals(0.97f, lyricRowScaleForFocus(isActive = false, isPlaying = true), 0.0001f)
    assertEquals(1f, lyricRowScaleForFocus(isActive = false, isPlaying = false), 0.0001f)
    // mass=2,damping=25,stiffness=100 and mass=1,damping=20,stiffness=50.
    assertEquals(50f, mainLineScaleSpring().stiffness)
    assertEquals(25f / (2f * kotlin.math.sqrt(200f)), mainLineScaleSpring().dampingRatio, 0.0001f)
    assertEquals(50f, backgroundLineScaleSpring().stiffness)
    assertEquals(20f / (2f * kotlin.math.sqrt(50f)), backgroundLineScaleSpring().dampingRatio, 0.0001f)
  }

  @Test fun blurTiersAreQuantizedAndCappedAtFiveDp() {
    assertEquals(0f, lyricBlurDpForTier(0, 5f), 0.001f)
    assertEquals(2f, lyricBlurDpForTier(1, 5f), 0.001f)
    assertEquals(3.5f, lyricBlurDpForTier(2, 5f), 0.001f)
    assertEquals(5f, lyricBlurDpForTier(3, 5f), 0.001f)
    assertEquals(5f, lyricBlurDpForTier(5, 12f), 0.001f)
  }

  @Test fun blurRadiusMatchesUpstreamDistanceRuleAndQuantization() {
    assertEquals(0f, lyricBlurRadiusDp(0, isActive = true, blurSuppressed = false, maxBlurDp = 5f), 0.001f)
    assertEquals(0f, lyricBlurRadiusDp(1, isActive = false, blurSuppressed = true, maxBlurDp = 5f), 0.001f)
    // Narrow viewport: (1 + 1) * 0.8 = 1.6dp, quantized to 1.5dp.
    assertEquals(1.5f, lyricBlurRadiusDp(1, isActive = false, blurSuppressed = false, maxBlurDp = 5f), 0.001f)
    // Wide viewport: 2dp.
    assertEquals(2f, lyricBlurRadiusDp(1, isActive = false, blurSuppressed = false, maxBlurDp = 5f, isNarrowViewport = false), 0.001f)
    // Distance 6 narrow: 5.6 -> capped at upstream 5dp.
    assertEquals(5f, lyricBlurRadiusDp(6, isActive = false, blurSuppressed = false, maxBlurDp = 12f), 0.001f)
    // Beyond +/-6 lines: no GPU blur, opacity fallback handles the fade.
    assertEquals(0f, lyricBlurRadiusDp(7, isActive = false, blurSuppressed = false, maxBlurDp = 5f), 0.001f)
  }

  @Test fun alphaAndStaggerFollowTheExplicitTaskPolicy() {
    assertEquals(1f, lyricRowAlphaForDistance(0, true, false, false))
    assertEquals(0.56f, lyricRowAlphaForDistance(1, false, false, false), 0.0001f)
    assertEquals(0.36f, lyricRowAlphaForDistance(2, false, false, false), 0.0001f)
    assertEquals(0.22f, lyricRowAlphaForDistance(4, false, false, false), 0.0001f)
    assertEquals(0.14f, lyricRowAlphaForDistance(9, false, false, false), 0.0001f)
    assertEquals(0f, lyricRowAlphaForDistance(1, false, true, true), 0.0001f)
    assertEquals(0L, staggerDelayMsForIndex(0))
    assertEquals(50L, staggerDelayMsForIndex(1))
    assertEquals(50L + (50f / 1.05f).toLong(), staggerDelayMsForIndex(2))
    assertEquals(0L, staggerDelayMsForIndex(0, enabled = false))
  }

  @Test fun focusSpringAndCenterAnchorMatchUpstreamPolicies() {
    val slow = lyricFocusSpringSpec(isSeeking = true, isInterludeActive = false, intervalMs = 400L)
    assertEquals(90f / 0.9f, slow.stiffness, 0.001f)
    assertEquals(15f / (2f * kotlin.math.sqrt(90f * 0.9f)), slow.dampingRatio, 0.0001f)
    val end = lyricFocusSpringSpec(isSeeking = false, isInterludeActive = false, intervalMs = null, isEndOfSong = true)
    assertEquals(140f / 0.9f, end.stiffness, 0.001f)
    val ordinary = lyricFocusSpringSpec(isSeeking = false, isInterludeActive = false, intervalMs = 800L)
    assertEquals(170f / 0.9f, ordinary.stiffness, 0.01f)
    val slowInterval = lyricFocusSpringSpec(isSeeking = false, isInterludeActive = false, intervalMs = 100L)
    assertEquals(220f / 0.9f, slowInterval.stiffness, 0.01f)
    // Center anchor at 35% of a 1000px viewport, 100px row.
    assertEquals(300f, lyricFocusRowTopPx(1000f, 0.35f, 100f), 0.001f)
    assertEquals(350f, lyricFocusRowTopPx(1000f, 0.35f, 100f, centerAnchor = false), 0.001f)
    assertEquals(0f, lyricFocusRowTopPx(Float.NaN, Float.NaN, Float.NaN), 0.001f)
  }
}
