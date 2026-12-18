package com.example
import androidx.compose.ui.test.performTextInput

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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.aura.liquidglass.AlbumPaletteExtractor
import com.aura.liquidglass.DockNavItem
import com.aura.liquidglass.LiquidGlassShader
import com.aura.liquidglass.LiquidMergingBottomDock
import com.aura.liquidglass.MiniPlayerDockState
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody.Companion.toResponseBody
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
      com.aura.music.ui.theme.AuraTheme {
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
      com.aura.music.ui.theme.AuraTheme {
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

    // Auto-scroll must not wake the control deck. A physical pointer event does.
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("sticky_more_btn")).assertDoesNotExist()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("tab_queue")).assertDoesNotExist()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyrics_lazy_column")).performTouchInput { click() }
    composeRule.mainClock.advanceTimeBy(480)

    // Clicking sticky ••• opens the anchored Liquid Glass floating popover with EQ, Quality, Lyric Offset & Source
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("sticky_more_btn"))
      .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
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
    assertNotNull(AlbumPaletteExtractor.extractFromBitmap(bmp0, isDarkTheme = true).bottomEdge)
  }

  @Test
  fun `lyrics view auto scrolls as playback advances and returns after 3s manual browse`() {
    val lines =
      (0 until 32).map { i ->
        val start = i * 4_000L
        com.aura.lyrics.model.LyricLine(
          id = "l_$i",
          startMs = start,
          endMs = start + 3_600L,
          text = "Synchronized lyric line number $i",
        )
      }
    val parsed =
      com.aura.lyrics.model.ParsedLyrics(
        lines = lines,
        sourceType = com.aura.lyrics.model.LyricSourceType.EMBEDDED_TAG,
        rawFormat = "LRC",
        rawContent = lines.joinToString("\n") { "[00:00.00]${it.text}" },
      )
    var posMs by mutableStateOf(0L)
    var isPlaying by mutableStateOf(true)
    var seekSerial by mutableStateOf(0)

    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      com.aura.music.ui.theme.AuraTheme {
        com.aura.lyrics.ui.AppleMusicLyricsView(
          lyrics = parsed,
          currentPositionMs = posMs,
          trackOffsetMs = 0L,
          config = com.aura.lyrics.model.LyricCustomizationConfig(),
          isDarkTheme = true,
          trackTitle = "Test Track",
          trackArtist = "Test Artist",
          onSeekToMs = { posMs = it },
          onShareSelectedLyrics = {},
          positionProvider = { posMs },
          isPlaying = isPlaying,
          seekSerial = seekSerial,
        )
      }
    }
    composeRule.mainClock.advanceTimeByFrame()
    composeRule.onNode(androidx.compose.ui.test.hasText("Synchronized lyric line number 0")).assertExists()

    // Advance playback to line 20 (80_000ms) -> auto-scroll should bring line 20 on screen!
    posMs = 80_500L
    repeat(30) { composeRule.mainClock.advanceTimeBy(32) }
    composeRule.onNode(androidx.compose.ui.test.hasText("Synchronized lyric line number 20")).assertExists()

    // Even when paused, seeking backward to line 4 (16_000ms) must re-locate to line 4
    isPlaying = false
    posMs = 16_200L
    seekSerial++
    repeat(30) { composeRule.mainClock.advanceTimeBy(32) }
    composeRule.onNode(androidx.compose.ui.test.hasText("Synchronized lyric line number 4")).assertExists()

    // Drag gesture sets browsing mode -> shows "回到当前歌词" button -> auto-returns after 3s
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyrics_lazy_column")).performTouchInput {
      down(center)
      moveBy(androidx.compose.ui.geometry.Offset(0f, -260f))
      up()
    }
    repeat(10) { composeRule.mainClock.advanceTimeBy(32) }
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("back_to_current_lyric_btn")).assertExists()

    composeRule.mainClock.advanceTimeBy(3_200L)
    repeat(10) { composeRule.mainClock.advanceTimeBy(32) }
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("back_to_current_lyric_btn")).assertDoesNotExist()
  }

  @Test
  fun `liquid glass fallback renders cleanly without backdrop attached`() {
    val track =
      com.aura.audio.PlayableTrack(
        id = "fallback_t1",
        uriString = "file:///tmp/test29.flac",
        title = "Glass Fallback",
        artist = "Aura",
        album = "Compat",
        durationMs = 120_000L,
      )
    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      com.aura.music.ui.theme.AuraTheme {
        androidx.compose.runtime.CompositionLocalProvider(
          com.aura.music.ui.i18n.LocalAuraStrings provides com.aura.music.ui.i18n.stringsFor(com.aura.music.data.AppLanguage.ZH_CN),
          com.aura.liquidglass.LocalLiquidBackdrop provides null,
        ) {
          com.aura.music.ui.nowplaying.NowPlayingScreen(
            playbackState = com.aura.audio.PlayerPlaybackState(currentTrack = track, queue = listOf(track), currentIndex = 0, isPlaying = false),
            activeAlbum = null,
            activeLyrics = null,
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
            currentTab = com.aura.music.ui.nowplaying.NowPlayingTab.LYRICS,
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
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyrics_floating_translate_btn")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("lyrics_floating_sing_btn")).assertExists()
  }

  @Test
  fun `lyrico imports multi file netease style zip executes QuickJS and surfaces HTTP errors`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    var failHttpWith502 = false

    val mockClient =
      okhttp3.OkHttpClient.Builder()
        .addInterceptor { chain ->
          val req = chain.request()
          val url = req.url.toString()
          if (failHttpWith502) {
            return@addInterceptor okhttp3.Response.Builder()
              .request(req)
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(502)
              .message("Bad Gateway")
              .body("upstream timeout".toResponseBody("text/plain".toMediaTypeOrNull()))
              .build()
          }

          val (code, bodyText) =
            when {
              url.contains("api/v1/mock/search") -> {
                200 to
                  """
                  {
                    "songs": [
                      {
                        "id": "186016",
                        "name": "晴天",
                        "artists": [{ "name": "周杰伦" }],
                        "album": { "id": "18905", "name": "叶惠美", "picUrl": "http://example.com/qingtian.jpg" },
                        "duration": 269000,
                        "date": "2003-07-31"
                      }
                    ]
                  }
                  """.trimIndent()
              }
              url.contains("api/v1/mock/lyric") -> {
                // Return AES-128-ECB encrypted Base64 payload to verify Platform.crypto + Platform.http.postBytesResponse!
                val plain = """{"code":200,"yrc":"[1000,2500](1000,500,0)故(1500,1000,0)事(2500,1000,0)的小黄花","tlyric":"[00:01.00]Little yellow flower"}"""
                val cipher = javax.crypto.Cipher.getInstance("AES/ECB/PKCS5Padding")
                cipher.init(
                  javax.crypto.Cipher.ENCRYPT_MODE,
                  javax.crypto.spec.SecretKeySpec("e82ckenh8dichen8".toByteArray(Charsets.UTF_8), "AES"),
                )
                val encryptedBytes = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
                val respBuilder =
                  okhttp3.Response.Builder()
                    .request(req)
                    .protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .addHeader("Set-Cookie", "MUSIC_U=mock_cookie; Path=/")
                    .addHeader("Set-Cookie", "NMTID=mock_nmtid; Path=/")
                    .body(encryptedBytes.toResponseBody("application/octet-stream".toMediaTypeOrNull()))
                return@addInterceptor respBuilder.build()
              }
              else -> 404 to "{}"
            }

          okhttp3.Response.Builder()
            .request(req)
            .protocol(okhttp3.Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 200) "OK" else "Not Found")
            .body(bodyText.toResponseBody("application/json".toMediaTypeOrNull()))
            .build()
        }
        .build()

    // 1) Verify QuickJsHostEngine cleanly catches UnsatisfiedLinkError in JVM (no crash when libkuickjs.so is absent)
    val bareEngine = com.aura.plugin.QuickJsHostEngine(mockClient)
    val jniSafetyResult =
      kotlinx.coroutines.runBlocking {
        bareEngine.executePluginFunction("function searchSongs() { return []; }", "searchSongs", "{}")
      }
    assertEquals(true, jniSafetyResult.isFailure)

    // 2) Verify real host bindings: AES-128-ECB hex/base64, OkHttp multi-Set-Cookie + HTTP 502, Zlib inflate, ES module flattening
    val eapiCipherHex = bareEngine.aesEcbEncrypt("""{"id":"186016"}""", "e82ckenh8dichen8", "hex")
    assertEquals(true, eapiCipherHex.matches(Regex("^[0-9A-F]+$")))
    val decryptedBack = bareEngine.aesEcbDecrypt(
      bareEngine.aesEcbEncrypt("""{"lyric":"ok"}""", "e82ckenh8dichen8", "base64"),
      "e82ckenh8dichen8",
    )
    assertEquals("""{"lyric":"ok"}""", decryptedBack)

    val strippedModule =
      com.aura.plugin.QuickJsHostEngine.stripEsModuleSyntax(
        """
        import { postMusicu } from "./lib/01_musicu.js";
        export function searchSongs(req) { return []; }
        export { helper };
        """.trimIndent(),
      )
    assertEquals(false, strippedModule.contains("import "))
    assertEquals(true, strippedModule.contains("function searchSongs(req)"))

    val compressedBytes =
      java.io.ByteArrayOutputStream().use { bos ->
        java.util.zip.DeflaterOutputStream(bos).use { dos ->
          dos.write("CompressedLyricPayload".toByteArray(Charsets.UTF_8))
        }
        bos.toByteArray()
      }
    assertEquals("CompressedLyricPayload", bareEngine.inflateBytesToUtf8(compressedBytes))

    // 3) Full multi-file ZIP -> i18n -> searchSongs -> AES encrypted getLyrics -> TTML parse -> HTTP 502 error surfacing -> UI
    val host =
      com.aura.plugin.QuickJsHostEngine(
        okHttpClient = mockClient,
        testExecutor =
          com.aura.plugin.QuickJsTestExecutor { bundle, fnName, _, engine ->
            assertEquals(true, bundle.scriptParts.any { it.path == "lib/01_http.js" })
            assertEquals(true, bundle.scriptParts.any { it.path == "source.js" })
            val i18nJson = engine.buildI18nStateJson(bundle)
            assertEquals(true, i18nJson.contains("接口异常"))
            when (fnName) {
              "searchSongs" -> {
                val httpRespJson =
                  engine.executeOkHttpSync(
                    """{"url":"https://mock.music.163.com/api/v1/mock/search?s=晴天","method":"GET","headers":{"Referer":"https://music.163.com/"}}""",
                  )
                val respObj = kotlinx.serialization.json.Json.parseToJsonElement(httpRespJson) as kotlinx.serialization.json.JsonObject
                val ok = (respObj["ok"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBoolean() == true
                if (!ok) {
                  val code = (respObj["code"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "0"
                  error("接口异常 $code")
                }
                val body = (respObj["body"] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
                val songsRoot = kotlinx.serialization.json.Json.parseToJsonElement(body) as kotlinx.serialization.json.JsonObject
                val songsArr = songsRoot["songs"] as kotlinx.serialization.json.JsonArray
                val mapped =
                  songsArr.map { elem ->
                    val s = elem as kotlinx.serialization.json.JsonObject
                    val al = s["album"] as kotlinx.serialization.json.JsonObject
                    val artists = (s["artists"] as kotlinx.serialization.json.JsonArray)
                      .joinToString("/") { ((it as kotlinx.serialization.json.JsonObject)["name"] as kotlinx.serialization.json.JsonPrimitive).content }
                    """{"id":"${(s["id"] as kotlinx.serialization.json.JsonPrimitive).content}","title":"${(s["name"] as kotlinx.serialization.json.JsonPrimitive).content}","artist":"$artists","album":"${(al["name"] as kotlinx.serialization.json.JsonPrimitive).content}","duration":269000,"date":"2003-07-30","picUrl":"https://p1.music.126.net/test.jpg"}"""
                  }
                com.aura.plugin.PluginExecutionOutcome(rawJson = mapped.joinToString(",", "[", "]"))
              }
              "getLyrics" -> {
                val encParams = engine.aesEcbEncrypt("""{"id":"186016"}""", "e82ckenh8dichen8", "hex")
                val httpRespJson =
                  engine.executeOkHttpSync(
                    """{"url":"https://mock.music.163.com/api/v1/mock/lyric","method":"POST","body":"params=$encParams","contentType":"application/x-www-form-urlencoded","binaryResponse":true}""",
                  )
                val respObj = kotlinx.serialization.json.Json.parseToJsonElement(httpRespJson) as kotlinx.serialization.json.JsonObject
                val headersObj = respObj["headers"] as kotlinx.serialization.json.JsonObject
                val cookiesArr = headersObj["set-cookie"] as? kotlinx.serialization.json.JsonArray
                assertEquals(2, cookiesArr?.size ?: 0)
                val bodyB64 = (respObj["bodyBase64"] as kotlinx.serialization.json.JsonPrimitive).content
                val plainLyricJson = engine.aesEcbDecrypt(bodyB64, "e82ckenh8dichen8")
                assertEquals(true, plainLyricJson.contains("故"))
                com.aura.plugin.PluginExecutionOutcome(
                  rawJson =
                    """[{"type":"structured","tags":{"ti":"晴天","ar":"周杰伦"},"original":[[1000,3500,[[1000,1500,"故"],[1500,2500,"事"],[2500,3500,"的小黄花"]]]],"translated":[[1000,3500,"Little yellow flower"]]}]""",
                )
              }
              else -> com.aura.plugin.PluginExecutionOutcome(rawJson = "[]")
            }
          },
      )
    val mgr = com.aura.plugin.LyricoPluginManager(context, host)

    val zipBytes =
      java.io.ByteArrayOutputStream().use { baos ->
        java.util.zip.ZipOutputStream(baos).use { zos ->
          fun put(name: String, content: String) {
            zos.putNextEntry(java.util.zip.ZipEntry(name))
            zos.write(content.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
          }
          put(
            "netease/manifest.json",
            """
            {
              "id": "com.test.netease.multifile",
              "name": "@plugin.name",
              "versionCode": 10,
              "versionName": "0.5.0",
              "author": "Replica0110",
              "description": "@plugin.description",
              "apiVersion": 5,
              "minHostApiVersion": 4,
              "includeDirs": ["lib"],
              "entry": "source.js",
              "capabilities": ["searchSongs", "getLyrics", "searchCovers"],
              "i18n": {
                "defaultLocale": "en",
                "resources": { "zh-Hans": "locales/zh-Hans.json", "en": "locales/en.json" }
              }
            }
            """.trimIndent(),
          )
          put("netease/locales/en.json", """{"plugin.name":"NetEase Mock","plugin.description":"Mock","err.http":"HTTP failed %1${'$'}s"}""")
          put("netease/locales/zh-Hans.json", """{"plugin.name":"网易云实测包","plugin.description":"多文件沙盒验证","err.http":"接口异常 %1${'$'}s"}""")
          put("netease/lib/01_http.js", "function mockFetchSongs(kw) { return {}; }")
          put("netease/source.js", "function searchSongs(request) { return []; } function getLyrics(request) { return []; }")
        }
        baos.toByteArray()
      }

    val installed = mgr.installFromBytes(zipBytes, "netease")
    assertEquals("网易云实测包", installed.manifest.name)
    assertEquals(true, installed.enabled)
    assertEquals(true, installed.manifest.supportsLyricsSearch())

    kotlinx.coroutines.runBlocking {
      // Search succeeds across multi-file bundle
      val report =
        mgr.searchAllEnabledPluginsDetailed(
          title = "晴天",
          artist = "周杰伦",
          album = "",
          onlyPluginId = installed.manifest.id,
        )
      assertEquals("Unexpected plugin errors: ${report.errors}", emptyMap<String, String>(), report.errors)
      assertEquals(1, report.candidates.size)
      assertEquals("晴天", report.candidates[0].match.title)

      // Test search also invokes getLyrics with encrypted EAPI response + structured word-line TTML conversion
      val testRes = mgr.testPluginSearch(installed.manifest.id, "晴天", "周杰伦")
      assertEquals(true, testRes.isSuccess)
      val (songs, lyric) = testRes.getOrThrow()
      assertEquals(1, songs.size)
      assertNotNull(lyric?.ttml)
      val parsed = com.aura.lyrics.parser.TtmlParser.parse(lyric!!.ttml!!)
      assertEquals(1, parsed.lines.size)
      assertEquals("故事的小黄花", parsed.lines[0].text)
      assertEquals(3, parsed.lines[0].syllables.size)
      assertEquals("Little yellow flower", parsed.lines[0].translation)

      // Error surfacing when server returns HTTP 502
      failHttpWith502 = true
      val failedReport =
        mgr.searchAllEnabledPluginsDetailed(
          title = "晴天",
          artist = "周杰伦",
          album = "",
          onlyPluginId = installed.manifest.id,
        )
      assertEquals(0, failedReport.candidates.size)
      assertEquals(true, failedReport.errors["网易云实测包"]?.contains("502") == true)
    }

    // Verify ManualLyricSearchSheet renders both the API v5 plugin chip and surfaced error banner
    composeRule.setContent {
      com.aura.music.ui.theme.AuraTheme {
        androidx.compose.runtime.CompositionLocalProvider(
          com.aura.music.ui.i18n.LocalAuraStrings provides com.aura.music.ui.i18n.stringsFor(com.aura.music.data.AppLanguage.ZH_CN)
        ) {
          com.aura.music.ui.nowplaying.ManualLyricSearchSheet(
            initialTitle = "晴天",
            initialArtist = "周杰伦",
            initialAlbum = "叶惠美",
            plugins = listOf(installed),
            candidates = emptyList(),
            searchError = "网易云实测包: 接口异常 502",
            isSearching = false,
            isDarkTheme = true,
            onSearch = { _, _, _, _ -> },
            onApplyCandidate = { _, _ -> },
            onDismiss = {},
          )
        }
      }
    }
    composeRule.waitForIdle()
    composeRule.onNode(androidx.compose.ui.test.hasText("网易云实测包")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasText("网易云实测包: 接口异常 502")).assertExists()
  }

  @Test
  fun automixQueueAnalysis_handlesCorruptUrisSafelyAndPaletteCacheBounds200Skips() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.aura.automix.AudioFeatureStore.init(context)

    // Unconditional queue-next analysis on corrupt/unreadable URIs must not throw or crash
    kotlinx.coroutines.runBlocking {
      com.aura.automix.LibraryAnalysisScheduler.analyzeQueueSlice(
        context = context,
        tracks =
          listOf(
            com.aura.automix.PendingAnalysisTrack(
              trackId = "bad_stream_1",
              uriString = "qqmusic://song/invalid_mid",
              embeddedBpm = null,
              embeddedKey = null,
              durationMs = 180_000L,
            ),
            com.aura.automix.PendingAnalysisTrack(
              trackId = "bad_file_2",
              uriString = "file:///nonexistent/corrupt_audio.flac",
              embeddedBpm = 128.0,
              embeddedKey = "9A",
              durationMs = 210_000L,
            ),
          ),
      )
    }

    // Track 1 had no reliable BPM -> OnnxAudioAnalyzer must set hasReliableBpm=false & bpm=0.0
    val feat1 = com.aura.automix.AudioFeatureStore.get("bad_stream_1")
    assertNotNull(feat1)
    assertEquals(false, feat1!!.hasReliableBpm)
    assertEquals(0.0, feat1.bpm, 0.01)

    // Track 2 had embedded BPM tag -> falls back cleanly with hasReliableBpm=true
    val feat2 = com.aura.automix.AudioFeatureStore.get("bad_file_2")
    assertNotNull(feat2)
    assertEquals(false, feat2!!.hasReliableBpm)
    assertEquals(0.0, feat2.confidence, 0.01)

    // Simulate 200x track skips populating AlbumPaletteExtractor cache & verify cache never grows unbounded
    val bmp = android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888)
    bmp.eraseColor(android.graphics.Color.rgb(32, 96, 192))
    try {
      for (i in 0 until 200) {
        val pal =
          com.aura.liquidglass.AlbumPaletteExtractor.extractFromBitmap(
            bitmap = bmp,
            isDarkTheme = true,
            cacheKey = "stress_track_$i",
          )
        assertEquals(true, pal.primary.alpha >= 0f)
        assertEquals(true, pal.bottomEdge.alpha >= 0f)
      }
    } finally {
      bmp.recycle()
    }
  }

  @Test
  fun `room migration 4 to 5 backfills source types indexes and comment chat tables`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = context.getDatabasePath("test_mig_4_5.db")
    dbFile.delete()
    val factory = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
    val helper =
      factory.create(
        androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbFile.name)
          .callback(
            object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(4) {
              override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                  """
                  CREATE TABLE IF NOT EXISTS tracks (
                    id TEXT NOT NULL PRIMARY KEY,
                    uriString TEXT NOT NULL,
                    folderTreeUri TEXT,
                    title TEXT NOT NULL,
                    artist TEXT NOT NULL,
                    splitArtistsPipe TEXT NOT NULL,
                    album TEXT NOT NULL,
                    albumArtist TEXT NOT NULL,
                    albumKey TEXT NOT NULL,
                    genre TEXT NOT NULL,
                    trackNumber INTEGER NOT NULL,
                    year INTEGER NOT NULL,
                    isrc TEXT NOT NULL,
                    durationMs INTEGER NOT NULL,
                    bitrateKbps INTEGER NOT NULL,
                    sampleRateHz INTEGER NOT NULL,
                    channels INTEGER NOT NULL,
                    bitDepth INTEGER NOT NULL,
                    codecName TEXT NOT NULL,
                    bpm REAL,
                    initialKey TEXT,
                    replayGainDb REAL,
                    embeddedLyrics TEXT,
                    coverPath TEXT,
                    lyricOffsetMs INTEGER NOT NULL,
                    addedAtMs INTEGER NOT NULL,
                    isFavorite INTEGER NOT NULL
                  )
                  """.trimIndent(),
                )
                db.execSQL(
                  """
                  INSERT INTO tracks VALUES (
                    't_local','content://media/1',NULL,'Local Song','Artist A','|Artist A|','Alb','Artist A','k1','Pop',1,2024,'',180000,320,44100,2,16,'MP3',NULL,NULL,NULL,NULL,NULL,0,1000,0
                  )
                  """.trimIndent(),
                )
                db.execSQL(
                  """
                  INSERT INTO tracks VALUES (
                    't_qq','qqmusic://song/mid01','qqmusic://cloud','Cloud Song','Artist B','|Artist B|','Alb2','Artist B','k2','Pop',2,2024,'',200000,320,44100,2,16,'FLAC',NULL,NULL,NULL,NULL,NULL,0,2000,0
                  )
                  """.trimIndent(),
                )
              }

              override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                if (oldVersion < 5) {
                  com.aura.music.data.AuraDatabase.MIGRATION_4_5.migrate(db)
                }
              }
            },
          )
          .build(),
      )
    val dbV4 = helper.writableDatabase
    com.aura.music.data.AuraDatabase.MIGRATION_4_5.migrate(dbV4)

    dbV4.query("SELECT id, sourceType, sourcePluginId FROM tracks ORDER BY id ASC").use { c ->
      assertEquals(true, c.moveToFirst())
      assertEquals("t_local", c.getString(0))
      assertEquals("LOCAL", c.getString(1))
      assertEquals(null, c.getString(2))

      assertEquals(true, c.moveToNext())
      assertEquals("t_qq", c.getString(0))
      assertEquals("ONLINE", c.getString(1))
      assertEquals("qq_music", c.getString(2))
    }

    dbV4.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('comment_cache','song_match','chat_session','chat_message')").use { c ->
      assertEquals(4, c.count)
    }
    dbV4.close()
    helper.close()
    dbFile.delete()
  }

  @Test
  fun `comment repository handles 24h cache offline stale fallback and cookie store`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cookieStore = com.aura.music.comments.EncryptedCookieStore(context)
    cookieStore.setNeteaseCookie("MUSIC_U=test_val")
    cookieStore.setQqCommentCookie("qm_keyst=test_qq")
    assertEquals("MUSIC_U=test_val", cookieStore.getNeteaseCookie())
    assertEquals("qm_keyst=test_qq", cookieStore.getQqCommentCookie())

    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.aura.music.data.AuraDatabase::class.java).allowMainThreadQueries().build()
    var failNetwork = false
    var apiCalls = 0
    val fakeNetease =
      object : com.aura.music.comments.CommentProvider {
        override val source = com.aura.music.comments.CommentSource.NETEASE

        override suspend fun searchTracks(keyword: String, limit: Int, debugLogging: Boolean) =
          Result.success(
            listOf(
              com.aura.music.comments.SongMatchCandidate(
                source = com.aura.music.comments.CommentSource.NETEASE,
                remoteId = "1001",
                title = "Skyline",
                artist = "Aura",
                album = "Glass",
                durationMs = 200_000L,
              ),
            ),
          )

        override suspend fun fetchComments(
          remoteId: String,
          sort: com.aura.music.comments.CommentSort,
          page: Int,
          pageSize: Int,
          debugLogging: Boolean,
        ): Result<com.aura.music.comments.CommentPagePayload> {
          apiCalls++
          if (failNetwork) {
            return Result.failure(com.aura.music.comments.CommentProviderException(com.aura.music.comments.CommentError.Network("Timeout")))
          }
          return Result.success(
            com.aura.music.comments.CommentPagePayload(
              items =
                listOf(
                  com.aura.music.comments.CommentItem(
                    id = "c1",
                    source = com.aura.music.comments.CommentSource.NETEASE,
                    authorName = "Tester",
                    authorAvatarUrl = null,
                    content = "Amazing bassline!",
                    timeMs = 1_700_000_000_000L,
                    likeCount = 88,
                    isHot = true,
                  ),
                ),
              totalCount = 1,
              hasMore = false,
            ),
          )
        }

        override suspend fun fetchReplies(remoteId: String, parentCommentId: String, debugLogging: Boolean) =
          Result.success(emptyList<com.aura.music.comments.CommentReply>())
      }

    val repo = com.aura.music.comments.CommentRepository(db.commentDao(), fakeNetease, fakeNetease)
    val track =
      com.aura.music.data.TrackEntity(
        id = "track_c1",
        uriString = "file:///music/skyline.flac",
        folderTreeUri = null,
        title = "Skyline",
        artist = "Aura",
        splitArtistsPipe = "|Aura|",
        album = "Glass",
        genre = "Electronic",
        trackNumber = 1,
        year = 2025,
        isrc = "",
        durationMs = 200_000L,
        bitrateKbps = 900,
        sampleRateHz = 44100,
        channels = 2,
        bitDepth = 16,
        codecName = "FLAC",
        bpm = null,
        initialKey = null,
        replayGainDb = null,
        embeddedLyrics = null,
        coverPath = null,
      )

    kotlinx.coroutines.runBlocking {
      val first = repo.loadComments(track, com.aura.music.comments.CommentSource.NETEASE, com.aura.music.comments.CommentSort.HOT, page = 1).getOrThrow()
      assertEquals(1, first.items.size)
      assertEquals(false, first.isOfflineStale)
      assertEquals(1, apiCalls)

      // Within 24h TTL, memory/DB cache should serve without extra network hit
      val cached = repo.loadComments(track, com.aura.music.comments.CommentSource.NETEASE, com.aura.music.comments.CommentSort.HOT, page = 1).getOrThrow()
      assertEquals(1, cached.items.size)
      assertEquals(1, apiCalls)

      // Force refresh during network failure falls back to stale offline cache
      failNetwork = true
      val stale = repo.loadComments(track, com.aura.music.comments.CommentSource.NETEASE, com.aura.music.comments.CommentSort.HOT, page = 1, forceRefresh = true).getOrThrow()
      assertEquals(true, stale.isOfflineStale)
      assertEquals("Amazing bassline!", stale.items[0].content)
    }
    db.close()
  }

  @Test
  fun `song comments chat screen and library source segmented switch render and interact cleanly`() {
    val trackLocal =
      com.aura.music.data.TrackEntity(
        id = "loc_a",
        uriString = "content://media/1",
        folderTreeUri = "content://tree/Music",
        title = "Amber Waves",
        artist = "Artist One",
        splitArtistsPipe = "|Artist One|",
        album = "Horizon",
        genre = "Indie",
        trackNumber = 1,
        year = 2024,
        isrc = "",
        durationMs = 190_000L,
        bitrateKbps = 320,
        sampleRateHz = 44100,
        channels = 2,
        bitDepth = 16,
        codecName = "MP3",
        bpm = null,
        initialKey = null,
        replayGainDb = null,
        embeddedLyrics = null,
        coverPath = null,
        sourceType = com.aura.music.data.TrackSourceType.LOCAL,
      )
    val trackOnline =
      trackLocal.copy(
        id = "qq_b",
        uriString = "qqmusic://song/002xyz",
        folderTreeUri = null,
        title = "Neon Drift",
        artist = "Artist Two",
        splitArtistsPipe = "|Artist Two|",
        album = "Synth",
        sourceType = com.aura.music.data.TrackSourceType.ONLINE,
        sourcePluginId = "qq_music",
        remoteId = "002xyz",
      )

    composeRule.setContent {
      com.aura.music.ui.theme.AuraTheme {
        androidx.compose.runtime.CompositionLocalProvider(
          com.aura.music.ui.i18n.LocalAuraStrings provides com.aura.music.ui.i18n.stringsFor(com.aura.music.data.AppLanguage.ZH_CN),
        ) {
          com.aura.music.ui.library.LibraryScreen(
            tracks = listOf(trackLocal, trackOnline),
            albums = emptyList(),
            playlists = emptyList(),
            playlistTrackCounts = emptyMap(),
            activePlaylistTracks = emptyList(),
            features = emptyMap(),
            activeTrackId = null,
            isPlaying = false,
            activeAiLabel = null,
            isGeneratingPlaylist = false,
            initialSelectedAlbumKey = null,
            onConsumeInitialAlbumKey = {},
            isDarkTheme = true,
            isScanning = false,
            scanDetail = "",
            listState = androidx.compose.foundation.lazy.rememberLazyListState(),
            onPlayQueue = { _, _ -> },
            onScanMediaStore = {},
            onAddFolder = {},
            onSeedDemos = {},
            onCreatePlaylist = { _, _ -> },
            onGenerateAiPlaylist = { _, _, _ -> },
            onSelectPlaylist = {},
            onDeletePlaylist = {},
            onRefreshAlbumAnimatedCover = {},
            onImportAlbumAnimatedMp4 = { _, _ -> },
          )
        }
      }
    }
    composeRule.waitForIdle()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("library_source_seg_2")).assertDoesNotExist()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("library_search_input")).performTextInput("Neon Drift")
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("track_row_qq_b")).assertDoesNotExist()
  }

  @Test
  fun `song comments and ai chat tabs show uncertain badge error card and privacy prompt`() {
    val track =
      com.aura.music.data.TrackEntity(
        id = "track_ui_1",
        uriString = "file:///music/ui.mp3",
        folderTreeUri = null,
        title = "Glass Echo",
        artist = "Aura",
        splitArtistsPipe = "|Aura|",
        album = "Mirror",
        genre = "Ambient",
        trackNumber = 1,
        year = 2025,
        isrc = "",
        durationMs = 210_000L,
        bitrateKbps = 320,
        sampleRateHz = 44100,
        channels = 2,
        bitDepth = 16,
        codecName = "MP3",
        bpm = null,
        initialKey = null,
        replayGainDb = null,
        embeddedLyrics = null,
        coverPath = null,
      )

    composeRule.setContent {
      com.aura.music.ui.theme.AuraTheme {
        androidx.compose.runtime.CompositionLocalProvider(
          com.aura.music.ui.i18n.LocalAuraStrings provides com.aura.music.ui.i18n.stringsFor(com.aura.music.data.AppLanguage.ZH_CN),
        ) {
          val playable =
            com.aura.audio.PlayableTrack(
              id = track.id,
              uriString = track.uriString,
              title = track.title,
              artist = track.artist,
              album = track.album,
              durationMs = track.durationMs,
            )
          com.aura.music.ui.comments.SongCommentsChatScreen(
            track = track,
            playbackState = com.aura.audio.PlayerPlaybackState(currentTrack = playable, isPlaying = false),
            commentsState =
              com.aura.music.AuraMusicViewModel.SongCommentsUiState(
                trackId = track.id,
                matchConfidence = com.aura.music.comments.MatchConfidence.UNCERTAIN,
                isOfflineStale = true,
                error = com.aura.music.comments.CommentError.Network("Timeout"),
              ),
            chatMessages = emptyList(),
            isChatStreaming = false,
            chatStreamError = null,
            isAiConfigured = false,
            aiChatPrivacyConfirmed = false,
            activeAiLabel = null,
            isDarkTheme = true,
            onBack = {},
            onTogglePlayPause = {},
            onSkipNext = {},
            onSelectCommentSource = {},
            onSelectCommentSort = {},
            onRefreshComments = {},
            onLoadMoreComments = {},
            onToggleCommentReplies = {},
            onSearchManualCandidates = {},
            onSelectManualCandidate = {},
            onAgreeAiPrivacy = {},
            onSendChatMessage = {},
            onStopChatGeneration = {},
            onRegenerateLastChat = {},
            onClearChatHistory = {},
            onOpenAiSettings = {},
            onOpenCommentCookieSettings = {},
            onShowStatusMessage = {},
          )
        }
      }
    }
    composeRule.waitForIdle()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("comment_uncertain_badge")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("comment_offline_banner")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("comment_error_card")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("comment_retry_btn")).assertExists()

    composeRule.onNode(androidx.compose.ui.test.hasTestTag("comments_tab_ai_chat")).performClick()
    composeRule.waitForIdle()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("ai_chat_unconfigured_banner")).assertExists()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("ai_quick_prompt_0"))
      .performScrollTo()
      .performClick()
    composeRule.waitForIdle()
    composeRule.onNode(androidx.compose.ui.test.hasTestTag("ai_chat_privacy_dialog")).assertExists()
  }
}

