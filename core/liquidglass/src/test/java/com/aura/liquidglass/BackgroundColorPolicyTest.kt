package com.aura.liquidglass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundColorPolicyTest {
  @Test fun paletteConstraintsRespectDesignSystemLimits() {
    val vivid = BackgroundColorPolicy.constrainAccentColor(0xFFFF0000.toInt(), isDarkTheme = true)
    val hsl = BackgroundColorPolicy.rgbToHsl(vivid)
    assertTrue("saturation ${hsl[1]}", hsl[1] <= 0.6001f)
    assertTrue("lightness ${hsl[2]}", hsl[2] <= 0.5501f)

    val white = BackgroundColorPolicy.correctCoverPixel(0xFFFFFFFF.toInt())
    val whiteHsl = BackgroundColorPolicy.rgbToHsl(white)
    assertTrue(whiteHsl[2] <= 0.8801f)
    val black = BackgroundColorPolicy.correctCoverPixel(0xFF000000.toInt())
    val blackHsl = BackgroundColorPolicy.rgbToHsl(black)
    assertTrue(blackHsl[2] >= 0.0999f)
  }

  @Test fun kawaseSinglePassAveragesFourDiagonalTapsAndIsBounded() {
    val size = 4
    val pixels = IntArray(size * size) { i ->
      val x = i % size
      val y = i / size
      val r = if (x == 0 && y == 0) 255 else 0
      (0xFF shl 24) or (r shl 16) or (64 shl 8) or 32
    }
    val out = BackgroundColorPolicy.kawaseBlurOnce(pixels, size, offset = 1)
    assertEquals(size * size, out.size)
    // (0,0) on a 4x4 field with clamped taps: corner (0,0) participates in
    // (0,0),(1,0),(0,1),(1,1) only at the first two; average red is 63.75.
    assertEquals(0xFF, (out[0] ushr 24) and 0xFF)
    assertTrue((out[0] ushr 16 and 0xFF) in 63..65)
    // Every pixel remains opaque and bounded.
    assertTrue(out.all { ((it ushr 24) and 0xFF) == 0xFF })
  }

  @Test fun contrastScrimMeetsFourPointFiveToOneOrFallsBackToSolid() {
    val darkThemeOnWhite = BackgroundColorPolicy.chooseContrastScrim(0xFFFFFFFF.toInt(), isDarkTheme = true)
    assertTrue(darkThemeOnWhite.fallbackSolid)
    assertTrue(darkThemeOnWhite.overlayAlpha == 1f)

    val lightThemeOnBlack = BackgroundColorPolicy.chooseContrastScrim(0xFF000000.toInt(), isDarkTheme = false)
    assertTrue(lightThemeOnBlack.fallbackSolid)

    val darkOnDark = BackgroundColorPolicy.chooseContrastScrim(0xFF101010.toInt(), isDarkTheme = true)
    assertFalse(darkOnDark.fallbackSolid)
    assertEquals(0f, darkOnDark.overlayAlpha)

    val mid = BackgroundColorPolicy.chooseContrastScrim(0xFF777777.toInt(), isDarkTheme = true)
    assertFalse(mid.fallbackSolid)
    assertTrue(mid.overlayAlpha <= 0.35f)
    val composed = BackgroundColorPolicy.compositeOver(mid.overlayColor, mid.overlayAlpha, 0xFF777777.toInt())
    assertTrue(BackgroundColorPolicy.contrastRatio(0xFFFFFFFF.toInt(), composed) >= 4.5f)
  }

  @Test fun hslRoundTripAndLuminanceAreStable() {
    val argb = BackgroundColorPolicy.hslToArgb(210f, 0.4f, 0.3f)
    val hsl = BackgroundColorPolicy.rgbToHsl(argb)
    assertEquals(210f, hsl[0], 2f)
    assertEquals(0.4f, hsl[1], 0.05f)
    assertEquals(0.3f, hsl[2], 0.02f)
    assertEquals(21f, BackgroundColorPolicy.contrastRatio(0xFFFFFFFF.toInt(), 0xFF000000.toInt()), 0.1f)
  }
}

class GaussianFallbackPolicyTest {
  @Test fun gaussianBlurPreservesOpaqueBoundedFieldAndSmoothsImpulse() {
    val size = 8
    val field = IntArray(size * size) { i ->
      val r = if (i == 3 * size + 3) 255 else 0
      (0xFF shl 24) or (r shl 16)
    }
    val out = BackgroundColorPolicy.gaussianBlurOnce(field, size, sigma = 1.2f)
    assertEquals(size * size, out.size)
    assertTrue(out.all { ((it ushr 24) and 0xFF) == 0xFF })
    val centerRed = (out[3 * size + 3] ushr 16) and 0xFF
    val farRed = (out[0] ushr 16) and 0xFF
    assertTrue("center=$centerRed far=$farRed", centerRed > 0)
    assertEquals(0, farRed)
    assertTrue(centerRed < 255)
  }

  @Test fun gaussianBlurRejectsInvalidBuffer() {
    var threw = false
    try {
      BackgroundColorPolicy.gaussianBlurOnce(IntArray(4), size = 3)
    } catch (_: IllegalArgumentException) {
      threw = true
    }
    assertTrue(threw)
  }
}
