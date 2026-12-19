package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.runtime.*
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performClick
import com.aura.liquidglass.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Exercises the dock itself, not NavHost restoration or OS configuration changes. */
class BrowseDockTest {
  @get:Rule val ui = createComposeRule()
  @Test fun officialLensDragsAcrossFourTabsWithSearchOutside() {
    val ids=listOf("home","library","cloud","me","search"); val current=mutableStateOf("home")
    ui.setContent { LiquidGlassHost(scene={ androidx.compose.material3.Text("Artwork and text behind tabs") }) {
      LiquidMergingBottomDock(ids.map { DockNavItem(it,it,Icons.Rounded.Home,"nav_$it") },current.value,{current.value=it},null,false,0f,true,{},{},{})
    } }
    ui.onNodeWithTag("liquid_nav_capsule").performTouchInput { swipe(Offset(width*.12f,height*.5f),Offset(width*.92f,height*.5f),700) }
    ui.waitForIdle();ui.runOnIdle {assertEquals("me",current.value)}
    ui.onNodeWithTag("nav_search").performClick();ui.runOnIdle {assertEquals("search",current.value)}
  }
  @Test fun compactThirtyTimesAndSelectFiftyDestinations() {
    val ids = listOf("home","library","cloud","me","search")
    val compact = mutableStateOf(false)
    val current = mutableStateOf("home")
    ui.setContent {
      LiquidMergingBottomDock(ids.map { DockNavItem(it,it,Icons.Rounded.Home,"nav_$it") }, current.value,
        {current.value=it},MiniPlayerDockState("Title","Artist",false,0f,0f),compact.value,0f,true,{},{},{})
    }
    ui.onNodeWithTag("liquid_nav_capsule").performTouchInput {
      swipe(Offset(width*.1f,height*.5f),Offset(width*.9f,height*.5f),700)
    }
    ui.runOnIdle { assertEquals("me",current.value); current.value="home" }
    repeat(30) {
      ui.runOnIdle {compact.value=true}; ui.onNodeWithTag("nav_search").assertIsDisplayed()
      ui.onNodeWithTag("nav_home").performClick(); ui.onNodeWithTag("nav_cloud").assertIsDisplayed()
      ui.runOnIdle {compact.value=false}; ui.waitForIdle()
    }
    repeat(50) { i -> val id=ids[i%ids.size]; ui.onNodeWithTag("nav_$id").performClick(); ui.runOnIdle {assertEquals(id,current.value)} }
  }
}
