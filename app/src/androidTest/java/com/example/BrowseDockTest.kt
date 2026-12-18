package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.runtime.*
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.aura.liquidglass.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Exercises the dock itself, not NavHost restoration or OS configuration changes. */
class BrowseDockTest {
  @get:Rule val ui = createComposeRule()
  @Test fun compactThirtyTimesAndSelectFiftyDestinations() {
    val ids = listOf("home","library","cloud","me","search")
    val compact = mutableStateOf(false)
    val current = mutableStateOf("home")
    ui.setContent {
      LiquidMergingBottomDock(ids.map { DockNavItem(it,it,Icons.Rounded.Home,"nav_$it") }, current.value,
        {current.value=it},MiniPlayerDockState("Title","Artist",false,0f,0f),compact.value,0f,true,{},{},{})
    }
    repeat(30) {
      ui.runOnIdle {compact.value=true}; ui.onNodeWithTag("nav_search").assertIsDisplayed()
      ui.onNodeWithTag("nav_home").performClick(); ui.onNodeWithTag("nav_cloud").assertIsDisplayed()
      ui.runOnIdle {compact.value=false}; ui.waitForIdle()
    }
    repeat(50) { i -> val id=ids[i%ids.size]; ui.onNodeWithTag("nav_$id").performClick(); ui.runOnIdle {assertEquals(id,current.value)} }
  }
}
