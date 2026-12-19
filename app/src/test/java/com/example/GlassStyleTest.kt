package com.example

import com.aura.liquidglass.GlassStyle
import com.aura.liquidglass.glassLevel
import org.junit.Assert.*
import org.junit.Test

class GlassStyleTest {
  @Test fun finiteAndBounded() {
    for (value in listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 0f, 0.5f, 1f, 2f)) {
      val style = GlassStyle.resolve(value, false, false)
      assertTrue(style.tintAlpha in 0f..1f && style.blurRadius.value in 0f..24f && style.lensStrength in 0f..16f)
    }
    assertEquals(0.5f, glassLevel(Float.NaN), 0f)
  }
  @Test fun branchesAndSliderEndpoints() {
    val clear=GlassStyle.resolve(0f,false,false);val tinted=GlassStyle.resolve(1f,false,false)
    assertEquals(.04f,clear.tintAlpha,.001f);assertEquals(.55f,tinted.tintAlpha,.001f)
    assertTrue(tinted.lensStrength>0f && clear.lensStrength>tinted.lensStrength)
    for(sdk in listOf(24,30,31,32,33,37)){
      assertEquals(com.aura.liquidglass.OpticalTier.SOLID,clear.tier(sdk,false))
      assertEquals(com.aura.liquidglass.OpticalTier.SOLID,GlassStyle.resolve(.5f,true,false).tier(sdk,true))
      assertEquals(when { sdk<31->com.aura.liquidglass.OpticalTier.SOLID; sdk<33->com.aura.liquidglass.OpticalTier.BLUR;else->com.aura.liquidglass.OpticalTier.LENS },clear.tier(sdk,true))
    }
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
