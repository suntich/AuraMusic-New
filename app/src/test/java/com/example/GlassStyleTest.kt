package com.example

import com.aura.liquidglass.GlassStyle
import com.aura.liquidglass.glassLevel
import org.junit.Assert.*
import org.junit.Test

class GlassStyleTest {
  @Test fun finiteAndBounded() {
    for (value in listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 0f, 0.5f, 1f, 2f)) {
      val style = GlassStyle.resolve(value, false, false)
      assertTrue(style.tintAlpha in 0f..1f && style.blurRadius.value in 0f..20f && style.lensStrength in 0f..16f)
    }
    assertEquals(0.5f, glassLevel(Float.NaN), 0f)
  }
  @Test fun accessibilityDisablesOptics() {
    for (level in listOf(0f, 0.5f, 1f)) for (transparent in listOf(true, false)) {
      val style = GlassStyle.resolve(level, transparent, !transparent)
      assertEquals(0f, style.blurRadius.value, 0f)
      assertEquals(0f, style.lensStrength, 0f)
      if (transparent) assertEquals(1f, style.tintAlpha, 0f)
    }
  }
}
