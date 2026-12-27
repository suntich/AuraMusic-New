package com.example

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.aura.music.ui.nowplaying.playerDismissDrag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertDoesNotExist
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
  @Test fun cancelledPlayerPullRollsBackEvenPastThreshold() {
    var offset=0f;var closes=0
    ui.setContent { Box(Modifier.size(120.dp,240.dp).testTag("drag").playerDismissDrag(Unit,{offset=it},{closes++})) }
    val node=ui.onNodeWithTag("drag")
    node.performTouchInput { down(Offset(width*.5f,height*.1f)); moveTo(Offset(width*.5f,height*.4f));moveTo(Offset(width*.5f,height*.85f));cancel() }
    ui.runOnIdle { assertEquals(0,closes);assertEquals(0f,offset,0f) }
    node.performTouchInput { swipe(Offset(width*.5f,height*.1f),Offset(width*.5f,height*.85f),400) }
    ui.runOnIdle { assertEquals(1,closes);assertEquals(0f,offset,0f) }
  }
  @Test fun glassLensDragsAcrossFourTabsWithSearchOutside() {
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
      ui.onNodeWithTag("mini_player_capsule").assertIsDisplayed()
      ui.onNodeWithTag("mini_player_next").assertDoesNotExist()
      ui.onNodeWithTag("nav_cloud").assertDoesNotExist()
      ui.onNodeWithTag("nav_home").performClick(); ui.onNodeWithTag("nav_cloud").assertIsDisplayed()
      ui.runOnIdle {compact.value=false}; ui.waitForIdle()
    }
    repeat(50) { i -> val id=ids[i%ids.size]; ui.onNodeWithTag("nav_$id").performClick(); ui.runOnIdle {assertEquals(id,current.value)} }
  }
  @Test fun rightToLeftDragCancelsWithoutChangingTabAndSelectsOnRelease() {
    val ids = listOf("home", "library", "cloud", "me", "search")
    val active = mutableStateOf("home")
    ui.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        LiquidMergingBottomDock(
          ids.map { DockNavItem(it, it, Icons.Rounded.Home, "nav_$it") }, active.value,
          { active.value = it }, null, false, 0f, true, {}, {}, {},
        )
      }
    }
    val tabs = ui.onNodeWithTag("liquid_nav_capsule")
    tabs.performTouchInput {
      down(Offset(width * 0.875f, center.y))
      moveTo(Offset(width * 0.4f, center.y))
      moveTo(Offset(width * 0.125f, center.y))
      cancel()
    }
    ui.runOnIdle { assertEquals("home", active.value) }
    tabs.performTouchInput {
      swipe(Offset(width * 0.875f, center.y), Offset(width * 0.125f, center.y), 550)
    }
    ui.runOnIdle { assertEquals("me", active.value) }
  }
}
