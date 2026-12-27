package com.aura.lyrics

import com.aura.lyrics.ui.LyricStaggerItem
import com.aura.lyrics.ui.LyricStaggerMotionSpec
import com.aura.lyrics.ui.LyricStaggerState
import com.aura.lyrics.ui.computeLyricStaggerDelays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-JVM stagger policy tests for T2.3; device animation remains CI/device work. */
class LyricStaggerTest {
  @Test fun staggerStartsAtZeroAndDecaysAfterFocus() {
    val items = listOf(
      LyricStaggerItem("a", 0, 0f, 50f, 0),
      LyricStaggerItem("b", 1, 60f, 50f, 1),
      LyricStaggerItem("c", 2, 120f, 50f, 2),
    )
    val delays = computeLyricStaggerDelays(items, focusGroupIndex = 0)
    assertEquals(0f, delays["a"]!!, 0.001f)
    assertEquals(50f, delays["b"]!!, 0.001f)
    assertEquals(50f + 50f / 1.05f, delays["c"]!!, 0.01f)
  }

  @Test fun interludeDoesNotAdvanceTheWaveAndOffscreenLinesDoNotCount() {
    val items = listOf(
      LyricStaggerItem("above", 0, -100f, 50f, 0),
      LyricStaggerItem("focus", 1, 0f, 50f, 1),
      LyricStaggerItem("interlude", 2, 60f, 20f, 1, isInterlude = true),
      LyricStaggerItem("next", 3, 90f, 50f, 2),
    )
    val delays = computeLyricStaggerDelays(items, focusGroupIndex = 1)
    assertEquals(0f, delays["interlude"]!!, 0.001f)
    assertEquals(0f, delays["focus"]!!, 0.001f)
    assertEquals(50f, delays["next"]!!, 0.001f)
  }

  @Test fun perLineResidualStartsAfterItsDelayAndSettles() {
    val state = LyricStaggerState()
    val spec = LyricStaggerMotionSpec.Tween(durationMs = 100f, easing = { it })
    val token = state.start(100f, mapOf("a" to 0f, "b" to 50f), spec, 1000f)
    assertTrue(state.update(1000f, token))
    assertEquals(0f, state.offsetFor("a"), 0.001f)
    assertEquals(0f, state.offsetFor("b"), 0.001f)
    assertTrue(state.update(1100f, token))
    assertEquals(0f, state.offsetFor("a"), 0.001f)
    assertEquals(50f, state.offsetFor("b"), 0.5f)
    assertTrue(state.update(1150f, token))
    assertEquals(0f, state.offsetFor("b"), 0.5f)
    assertTrue(state.isSettled(1150f, token))
  }

  @Test fun staleRunCannotApplyOrClearTheNewerRun() {
    val state = LyricStaggerState()
    val spec = LyricStaggerMotionSpec.Tween(durationMs = 100f, easing = { it })
    val first = state.start(100f, emptyMap(), spec, 0f)
    val second = state.start(20f, emptyMap(), spec, 1000f)
    assertFalse(state.update(50f, first))
    assertEquals(20f, state.scrollRemainingAt(1000f), 0.001f)
    state.settle(first)
    assertEquals(20f, state.scrollRemainingAt(1000f), 0.001f)
    state.settle(second)
    assertEquals(0f, state.scrollRemainingAt(1000f), 0.001f)
  }
}
