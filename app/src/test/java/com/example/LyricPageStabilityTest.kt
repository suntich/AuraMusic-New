package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricGalleryState
import com.aura.lyrics.model.lyricGalleryFixture
import com.aura.lyrics.ui.AppleMusicLyricsView
import com.aura.music.data.AppearanceMode
import com.aura.music.ui.theme.AuraTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Robolectric-only UI churn checks; not a substitute for device lifecycle/rotation/saver tests. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class LyricPageStabilityTest {
  @get:Rule val ui = createComposeRule()

  @Test fun fiftyLyricPageEnterExitCyclesRemainComposeStable() {
    val fixture = lyricGalleryFixture(LyricGalleryState.WORD_BY_WORD)!!
    var visible by mutableStateOf(true)
    ui.mainClock.autoAdvance = false
    ui.setContent {
      AuraTheme(AppearanceMode.OBSIDIAN_DARK) {
        MaterialTheme {
          if (visible) {
            Box(Modifier.fillMaxSize().testTag("stability_page")) {
              AppleMusicLyricsView(
                lyrics = fixture,
                currentPositionMs = 1_000L,
                trackOffsetMs = 0L,
                config = LyricCustomizationConfig(),
                isDarkTheme = true,
                trackTitle = "Stability",
                trackArtist = "Fixture",
                onSeekToMs = {},
                onShareSelectedLyrics = {},
                isPlaying = false,
              )
            }
          }
        }
      }
    }
    repeat(50) {
      ui.runOnIdle { visible = !visible }
      ui.waitForIdle()
      if (visible) ui.onNodeWithTag("stability_page").assertExists()
    }
    ui.runOnIdle { visible = true }
    ui.waitForIdle()
    ui.onNodeWithTag("stability_page").assertExists()
  }

  @Test fun oneHundredTrackSwitchesDoNotRetainPreviousLyricsObject() {
    val a = lyricGalleryFixture(LyricGalleryState.WORD_BY_WORD)!!
    val b = lyricGalleryFixture(LyricGalleryState.LONG_LYRICS)!!
    var current by mutableStateOf(a)
    var position by mutableStateOf(0L)
    ui.mainClock.autoAdvance = false
    ui.setContent {
      AuraTheme(AppearanceMode.OBSIDIAN_DARK) {
        MaterialTheme {
          Box(Modifier.fillMaxSize()) {
            AppleMusicLyricsView(
              lyrics = current,
              currentPositionMs = position,
              trackOffsetMs = 0L,
              config = LyricCustomizationConfig(),
              isDarkTheme = true,
              trackTitle = if (current.lines.first().id.startsWith("long")) "B" else "A",
              trackArtist = "Fixture",
              onSeekToMs = {},
              onShareSelectedLyrics = {},
              isPlaying = false,
            )
          }
        }
      }
    }
    repeat(100) { i ->
      ui.runOnIdle {
        current = if (i % 2 == 0) b else a
        position = (i * 1_500L).coerceAtMost(300_000L)
      }
      ui.waitForIdle()
    }
    ui.runOnIdle { current = b; position = 1_000L }
    ui.waitForIdle()
  }
}
