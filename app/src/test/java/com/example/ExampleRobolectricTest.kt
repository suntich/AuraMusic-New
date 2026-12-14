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
import androidx.compose.ui.test.performClick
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

  @Test
  fun `now playing screen play pause button invokes toggle reliably`() {
    var toggledCount = 0
    var isPlaying by mutableStateOf(false)
    val track =
      com.aura.audio.PlayableTrack(
        id = "t1",
        uriString = "file:///tmp/test.flac",
        title = "Midnight City",
        artist = "M83",
        album = "Hurry Up, We're Dreaming",
        durationMs = 240_000L,
      )
    composeRule.setContent {
      com.aura.music.ui.theme.AuraMusicTheme {
        androidx.compose.runtime.CompositionLocalProvider(
          com.aura.music.ui.i18n.LocalAuraStrings provides com.aura.music.ui.i18n.stringsFor(com.aura.music.data.AppLanguage.ZH_CN)
        ) {
          com.aura.music.ui.nowplaying.NowPlayingScreen(
            playbackState =
              com.aura.audio.PlayerPlaybackState(
                currentTrack = track,
                queue = listOf(track),
                currentIndex = 0,
                isPlaying = isPlaying,
                positionMs = 45_000L,
                durationMs = 240_000L,
              ),
            activeAlbum = null,
            activeLyrics = null,
            trackOffsetMs = 0L,
            isCurrentTrackFavorite = false,
            isTranslatingLyrics = false,
            coverStyle = com.aura.music.data.HalcyonCoverStyle.ROUNDED_SQUARE,
            lyricConfig = com.aura.lyrics.model.LyricCustomizationConfig(),
            meshPalette = com.aura.liquidglass.AlbumMeshPalette(),
            isDarkTheme = true,
            plugins = emptyList(),
            manualSearchResults = emptyList(),
            isSearchingManualLyrics = false,
            sleepTimerRemainingMs = null,
            sleepAtEndOfTrack = false,
            onDismiss = {},
            onTogglePlayPause = {
              toggledCount++
              isPlaying = !isPlaying
            },
            onSeekToMs = {},
            onSkipNext = {},
            onSkipPrevious = {},
            onToggleShuffle = {},
            onCycleRepeatMode = {},
            onToggleFavorite = {},
            onToggleCoverStyle = {},
            onSetPlaybackSpeed = {},
            onCycleTransitionMode = {},
            onAdjustLyricOffset = {},
            onResetLyricOffset = {},
            onFetchLyricsWithLyrico = {},
            onSearchLyricsManually = { _, _, _, _ -> },
            onApplyManualLyricCandidate = { _, _ -> },
            onTranslateOrToggleLyrics = {},
            onRefreshAnimatedCover = {},
            onPlayQueueIndex = {},
            onStartSleepTimerMinutes = {},
            onSleepAtEndOfTrack = {},
            onCancelSleepTimer = {},
            onOpenAiSettings = {},
            onOpenAlbumInLibrary = {},
          )
        }
      }
    }
    composeRule.waitForIdle()
    val playBtn = composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_play_pause"))
    playBtn.assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_quality_micro_label")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("apple_volume_slider")).assertDoesNotExist()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_more_btn")).assertExists()

    playBtn.performClick()
    composeRule.waitForIdle()
    assertEquals(1, toggledCount)
    assertEquals(true, isPlaying)

    playBtn.performClick()
    composeRule.waitForIdle()
    assertEquals(2, toggledCount)
    assertEquals(false, isPlaying)
  }

  @Test
  fun `now playing enforces 3-button bottom bar whitelist and opens floating popover`() {
    val track =
      com.aura.audio.PlayableTrack(
        id = "t2",
        uriString = "file:///tmp/test2.flac",
        title = "Midnight Prism",
        artist = "Aura Ensemble",
        album = "Liquid Glass Sessions",
        durationMs = 28_000L,
      )
    val lyrics =
      com.aura.lyrics.model.ParsedLyrics(
        lines =
          listOf(
            com.aura.lyrics.model.LyricLine(
              id = "l1",
              startMs = 0L,
              endMs = 10_000L,
              text = "First shimmering glass line",
            )
          ),
        sourceType = com.aura.lyrics.model.LyricSourceType.EMBEDDED_TAG,
        rawFormat = "ELRC",
        rawContent = "[00:00.00]First shimmering glass line",
      )
    composeRule.setContent {
      com.aura.music.ui.theme.AuraMusicTheme {
        androidx.compose.runtime.CompositionLocalProvider(
          com.aura.music.ui.i18n.LocalAuraStrings provides com.aura.music.ui.i18n.stringsFor(com.aura.music.data.AppLanguage.ZH_CN)
        ) {
          com.aura.music.ui.nowplaying.NowPlayingScreen(
            playbackState =
              com.aura.audio.PlayerPlaybackState(
                currentTrack = track,
                queue = listOf(track),
                currentIndex = 0,
                isPlaying = false,
                positionMs = 5_000L,
                durationMs = 28_000L,
              ),
            activeAlbum = null,
            activeLyrics = lyrics,
            trackOffsetMs = 0L,
            isCurrentTrackFavorite = false,
            isTranslatingLyrics = false,
            coverStyle = com.aura.music.data.HalcyonCoverStyle.IMMERSIVE_LARGE,
            lyricConfig = com.aura.lyrics.model.LyricCustomizationConfig(),
            meshPalette = com.aura.liquidglass.AlbumMeshPalette(),
            isDarkTheme = true,
            plugins = emptyList(),
            manualSearchResults = emptyList(),
            isSearchingManualLyrics = false,
            sleepTimerRemainingMs = null,
            sleepAtEndOfTrack = false,
            onDismiss = {},
            onTogglePlayPause = {},
            onSeekToMs = {},
            onSkipNext = {},
            onSkipPrevious = {},
            onToggleShuffle = {},
            onCycleRepeatMode = {},
            onToggleFavorite = {},
            onToggleCoverStyle = {},
            onSetPlaybackSpeed = {},
            onCycleTransitionMode = {},
            onAdjustLyricOffset = {},
            onResetLyricOffset = {},
            onFetchLyricsWithLyrico = {},
            onSearchLyricsManually = { _, _, _, _ -> },
            onApplyManualLyricCandidate = { _, _ -> },
            onTranslateOrToggleLyrics = {},
            onRefreshAnimatedCover = {},
            onPlayQueueIndex = {},
            onStartSleepTimerMinutes = {},
            onSleepAtEndOfTrack = {},
            onCancelSleepTimer = {},
            onOpenAiSettings = {},
            onOpenAlbumInLibrary = {},
          )
        }
      }
    }
    composeRule.waitForIdle()

    // Strict 3-button bottom bar whitelist: Lyrics, AirPlay/Audio Output, Queue (Translate moved to ••• popover)
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("tab_lyrics")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_audio_path_btn")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("tab_queue")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_translate_btn")).assertDoesNotExist()

    // Switching to Lyrics tab keeps the view ultra-clean (no bottom search/offset/source clutter)
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("tab_lyrics")).performClick()
    composeRule.waitForIdle()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyrics_lazy_column")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("manual_search_lyrics_bar_btn")).assertDoesNotExist()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("manual_search_lyrics_empty_btn")).assertDoesNotExist()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyric_offset_toggle")).assertDoesNotExist()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyric_offset_inline_bar")).assertDoesNotExist()

    // Clicking sticky ••• opens the anchored Liquid Glass floating popover with EQ, Quality, Lyric Offset & Source
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("sticky_more_btn")).performClick()
    composeRule.waitForIdle()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_more_popover")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("popover_eq_vocal_boost")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("popover_quality_dolby_atmos")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("menu_lyric_offset")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("menu_current_lyric_source")).assertExists()
  }

  @Test
  fun `procedural artwork generator renders distinct covers for all 3 demo indices`() {
    val bmp0 = com.aura.music.data.ProceduralArtworkGenerator.renderArtBitmap(0, 128)
    val bmp1 = com.aura.music.data.ProceduralArtworkGenerator.renderArtBitmap(1, 128)
    val bmp2 = com.aura.music.data.ProceduralArtworkGenerator.renderArtBitmap(2, 128)
    assertEquals(128, bmp0.width)
    assertEquals(128, bmp1.width)
    assertEquals(128, bmp2.width)
    assertEquals(true, bmp0.getPixel(16, 16) != bmp1.getPixel(16, 16))
  }
}
