package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.aura.liquidglass.AlbumPaletteExtractor
import com.aura.liquidglass.LiquidGlassShader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("AuraMusic", appName)
  }

  @Test
  fun `extract palette handles null and solid bitmaps safely`() {
    val nullPalette = AlbumPaletteExtractor.extractFromBitmap(null, isDarkTheme = true)
    assertNotNull(nullPalette)

    val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(0xFF3366CC.toInt())
    val palette = AlbumPaletteExtractor.extractFromBitmap(bmp, isDarkTheme = true)
    assertNotNull(palette)
  }

  @Test
  fun `liquid glass agsl shader source uses uResolution`() {
    assertEquals(true, LiquidGlassShader.LIQUID_GLASS_OVERLAY_AGSL.contains("uResolution"))
    assertEquals(true, LiquidGlassShader.LIQUID_GLASS_OVERLAY_AGSL.contains("uvNorm"))
  }
}
