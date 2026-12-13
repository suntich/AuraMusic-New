package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.aura.liquidglass.AlbumPaletteExtractor
import com.aura.liquidglass.DockNavItem
import com.aura.liquidglass.LiquidGlassShader
import com.aura.liquidglass.LiquidMergingBottomDock
import com.aura.liquidglass.MiniPlayerDockState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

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

  @Test
  fun `liquid bottom dock collapse and expand handles spring without negative padding`() {
    var scrolledDown by mutableStateOf(true)
    var selectedTab by mutableStateOf("home")
    composeRule.setContent {
      LiquidMergingBottomDock(
        navItems =
          listOf(
            DockNavItem("home", "主页", Icons.Rounded.Home, "nav_home"),
            DockNavItem("library", "资料库", Icons.Rounded.LibraryMusic, "nav_library"),
          ),
        selectedNavId = selectedTab,
        onSelectNav = { selectedTab = it },
        miniPlayer =
          MiniPlayerDockState(
            title = "Test Track",
            artist = "Test Artist",
            isPlaying = true,
            progress = 0.42f,
            audioEnergy = 0.5f,
          ),
        isScrolledDown = scrolledDown,
        scrollOffsetPx = 120f,
        isDarkTheme = true,
        onOpenNowPlaying = {},
        onTogglePlayPause = {},
        onSkipNext = {},
      )
    }
    composeRule.mainClock.advanceTimeBy(300)
    composeRule.waitForIdle()

    // Trigger expand (36.dp -> 0.dp) and switch tab (0.16f -> 0f) — previously threw on spring undershoot
    scrolledDown = false
    selectedTab = "library"
    composeRule.mainClock.advanceTimeByFrame()
    for (i in 0 until 25) {
      composeRule.mainClock.advanceTimeBy(16)
      composeRule.waitForIdle()
    }
  }
}
