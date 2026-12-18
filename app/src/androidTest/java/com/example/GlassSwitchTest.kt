package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.aura.liquidglass.*
import com.aura.music.data.AppearanceMode
import com.aura.music.ui.theme.AuraTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import org.junit.Rule
import org.junit.Test

/** Run on API 30, 31/32 and 33+. Exercises rendering, not DataStore or visual equivalence. */
class GlassSwitchTest {
  @get:Rule val compose = createComposeRule()
  @Test fun redrawMaterialAcrossFiftyThemeAndLevelChanges() {
    val frame = mutableIntStateOf(0)
    compose.setContent {
      val dark = frame.intValue % 2 == 0
      AuraTheme(if (dark) AppearanceMode.OBSIDIAN_DARK else AppearanceMode.FROSTED_LIGHT) {
        val backdrop = rememberLayerBackdrop()
        Box(Modifier.size(180.dp)) {
          Box(Modifier.matchParentSize().layerBackdrop(backdrop).background(MaterialTheme.colorScheme.background))
          CompositionLocalProvider(LocalLiquidBackdrop provides backdrop,
            LocalGlassStyle provides GlassStyle.resolve(frame.intValue % 3 * 0.5f, false, false)) {
            LiquidGlassPillButton(frame.intValue.toString(), isDarkTheme = dark, modifier = Modifier.testTag("glass"), onClick = {})
          }
        }
      }
    }
    repeat(50) { step ->
      compose.runOnIdle { frame.intValue = step + 1 }
      compose.onNodeWithTag("glass").assertIsDisplayed()
    }
  }
}
