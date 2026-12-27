package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricGalleryState
import com.aura.lyrics.model.lyricGalleryFixture
import com.aura.lyrics.ui.AppleMusicLyricsView
import org.junit.Rule
import org.junit.Test

/** Instrumented semantics checks; actual TalkBack speech requires a device run. */
class LyricAccessibilitySemanticsTest {
  @get:Rule val ui = createComposeRule()

  @Test fun rootAnnouncesActiveLineAndUpdatesAsPositionAdvances() {
    val position = mutableLongStateOf(1_000L)
    val lyrics = lyricGalleryFixture(LyricGalleryState.TRANSLATION)!!
    ui.setContent {
      Box(Modifier.fillMaxSize().testTag("stage")) {
        AppleMusicLyricsView(
          modifier = Modifier.fillMaxSize().testTag("lyrics_root"),
          lyrics = lyrics,
          currentPositionMs = position.longValue,
          trackOffsetMs = 0L,
          config = LyricCustomizationConfig(),
          isDarkTheme = true,
          trackTitle = "Accessibility",
          trackArtist = "Fixture",
          onSeekToMs = {},
          onShareSelectedLyrics = {},
          isPlaying = false,
        )
      }
    }
    val root = ui.onNodeWithTag("lyrics_root", useUnmergedTree = true)
    root.assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    root.assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Timed word sweep. 逐字同步翻译")))
    ui.runOnIdle { position.longValue = 2_500L }
    ui.waitForIdle()
    root.assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Second lyric line. 第二行歌词")))
  }
}
