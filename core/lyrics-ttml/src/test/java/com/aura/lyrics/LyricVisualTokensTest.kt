package com.aura.lyrics

import com.aura.lyrics.ui.LyricVisualTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricVisualTokensTest {
  @Test fun tokensMatchTheDocumentedUpstreamValues() {
    assertEquals(0.35f, LyricVisualTokens.FOCUS_ANCHOR_FRACTION, 0.0001f)
    assertEquals(0.97f, LyricVisualTokens.MAIN_INACTIVE_SCALE, 0.0001f)
    assertEquals(0.75f, LyricVisualTokens.BACKGROUND_INACTIVE_SCALE, 0.0001f)
    assertEquals(5f, LyricVisualTokens.MAX_BLUR_DP, 0.0001f)
    assertEquals(400, LyricVisualTokens.BLUR_TRANSITION_MS)
    assertEquals(50f, LyricVisualTokens.STAGGER_BASE_DELAY_MS, 0.0001f)
    assertEquals(7_000L, LyricVisualTokens.INTERLUDE_MIN_GAP_MS)
    assertTrue(LyricVisualTokens.STAGGER_DECAY < 1f)
  }
}
