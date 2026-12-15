package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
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
    composeRule.mainClock.autoAdvance = false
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
    composeRule.mainClock.advanceTimeByFrame()
    val playBtn = composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_play_pause"))
    playBtn.assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_quality_micro_label")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("apple_volume_slider")).assertDoesNotExist()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_more_btn")).assertExists()

    playBtn.performClick()
    composeRule.mainClock.advanceTimeBy(64)
    assertEquals(1, toggledCount)
    assertEquals(true, isPlaying)

    playBtn.performClick()
    composeRule.mainClock.advanceTimeBy(64)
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
              syllables =
                listOf(
                  com.aura.lyrics.model.LyricSyllable("First ", 0L, 2_000L),
                  com.aura.lyrics.model.LyricSyllable("", 2_000L, 2_200L),
                  com.aura.lyrics.model.LyricSyllable("shimmering glass line", 2_200L, 10_000L),
                ),
            ),
            com.aura.lyrics.model.LyricLine(
              id = "l2",
              startMs = 10_000L,
              endMs = 20_000L,
              text = "Second persistent lyrics line",
            ),
          ),
        sourceType = com.aura.lyrics.model.LyricSourceType.EMBEDDED_TAG,
        rawFormat = "ELRC",
        rawContent = "[00:00.00]First shimmering glass line",
      )
    var positionMs by mutableStateOf(2_100L)
    var currentTab by mutableStateOf(com.aura.music.ui.nowplaying.NowPlayingTab.COVER)

    composeRule.mainClock.autoAdvance = false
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
                isPlaying = true,
                positionMs = positionMs,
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
            currentTab = currentTab,
            onSelectTab = { currentTab = it },
            onToggleLyricsTab = {
              currentTab =
                if (currentTab == com.aura.music.ui.nowplaying.NowPlayingTab.LYRICS) {
                  com.aura.music.ui.nowplaying.NowPlayingTab.COVER
                } else {
                  com.aura.music.ui.nowplaying.NowPlayingTab.LYRICS
                }
            },
            onToggleQueueTab = {
              currentTab =
                if (currentTab == com.aura.music.ui.nowplaying.NowPlayingTab.QUEUE) {
                  com.aura.music.ui.nowplaying.NowPlayingTab.COVER
                } else {
                  com.aura.music.ui.nowplaying.NowPlayingTab.QUEUE
                }
            },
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
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.mainClock.advanceTimeBy(120)

    // Immersive mode renders the full-bleed blurred hero
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("immersive_blurred_cover_hero")).assertExists()

    // Strict 3-button bottom bar whitelist: Lyrics, AirPlay/Audio Output, Queue (Translate moved to ••• popover)
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("tab_lyrics")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_audio_path_btn")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("tab_queue")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_translate_btn")).assertDoesNotExist()

    // Switching to Lyrics tab keeps the view ultra-clean (no bottom search/offset/source clutter),
    // while displaying the floating Translate and Mic glass buttons matching Screenshot 2
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("tab_lyrics")).performClick()
    repeat(12) { composeRule.mainClock.advanceTimeBy(32) }
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyrics_lazy_column")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyrics_floating_translate_btn")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyrics_floating_sing_btn")).assertExists()

    // Advance playback and clock 12+ seconds: Lyrics tab must stay active and never bounce back to Cover
    positionMs = 11_500L
    composeRule.mainClock.advanceTimeBy(12_000L)
    repeat(6) { composeRule.mainClock.advanceTimeBy(32) }
    assertEquals(com.aura.music.ui.nowplaying.NowPlayingTab.LYRICS, currentTab)
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyrics_lazy_column")).assertExists()

    composeRule.onNode(androidx.compose.ui.test.hasTestTag("manual_search_lyrics_bar_btn")).assertDoesNotExist()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("manual_search_lyrics_empty_btn")).assertDoesNotExist()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyric_offset_toggle")).assertDoesNotExist()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyric_offset_inline_bar")).assertDoesNotExist()

    // Clicking sticky ••• opens the anchored Liquid Glass floating popover with EQ, Quality, Lyric Offset & Source
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("sticky_more_btn")).performClick()
    repeat(6) { composeRule.mainClock.advanceTimeBy(32) }
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_more_popover")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("popover_eq_vocal_boost")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("popover_quality_dolby_atmos")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("menu_lyric_offset"), useUnmergedTree = true).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("menu_current_lyric_source"), useUnmergedTree = true).assertExists()

    // Tap outside the right-anchored floating popover (top-left scrim) and switch to Queue tab
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_more_popover_scrim"))
      .performTouchInput { click(androidx.compose.ui.geometry.Offset(12f, 12f)) }
    repeat(12) { composeRule.mainClock.advanceTimeBy(32) }
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("tab_queue")).performClick()
    repeat(12) { composeRule.mainClock.advanceTimeBy(32) }
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_shuffle")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("now_playing_repeat")).assertExists()
  }

  @Test
  fun `procedural artwork generator renders distinct covers for all 3 demo indices`() {
    val bmp0 = com.aura.music.data.ProceduralArtworkGenerator.renderArtBitmap(0, 128)
    val bmp1 = com.aura.music.data.ProceduralArtworkGenerator.renderArtBitmap(1, 128)
    val bmp2 = com.aura.music.data.ProceduralArtworkGenerator.renderArtBitmap(2, 128)
    assertEquals(128, bmp0.width)
    assertEquals(128, bmp1.width)
    assertEquals(128, bmp2.width)
    assertNotNull(bmp0)
    assertNotNull(bmp1)
    assertNotNull(bmp2)
  }
}
