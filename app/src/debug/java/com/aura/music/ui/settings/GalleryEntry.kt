package com.aura.music.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.testTag
import com.aura.liquidglass.*
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricGalleryState
import com.aura.lyrics.model.lyricGalleryFixture
import com.aura.lyrics.ui.AppleMusicLyricsView
import com.aura.audio.PlayableTrack
import com.aura.audio.PlayerPlaybackState
import com.aura.music.data.AppearanceMode
import com.aura.music.data.HalcyonCoverStyle
import com.aura.music.ui.nowplaying.AddToPlaylistSheet
import com.aura.music.ui.nowplaying.ManualLyricSearchSheet
import com.aura.music.ui.nowplaying.NowPlayingMorePopover
import com.aura.music.ui.nowplaying.NowPlayingScreen
import com.aura.music.ui.nowplaying.NowPlayingTab
import com.aura.music.ui.nowplaying.SleepTimerSheet
import com.aura.audio.AudioEqPreset
import com.aura.audio.PlaybackAudioQuality
import com.aura.audio.RepeatMode
import com.aura.audio.TransitionMode
import com.aura.music.data.PlaylistEntity
import com.aura.music.ui.components.*
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.theme.AuraTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** Debug-only fixed-fixture lyrics state gallery. Never reads or writes real playback/preferences. */
@Composable internal fun GalleryEntry() {
  val s = LocalAuraStrings.current
  var galleryVisible by remember { mutableStateOf(false) }
  var selected by remember { mutableStateOf(LyricGalleryState.WORD_BY_WORD) }
  var dark by remember { mutableStateOf(true) }
  var fontScale by remember { mutableFloatStateOf(1f) }
  var position by remember { mutableLongStateOf(1_000L) }
  var playing by remember { mutableStateOf(true) }
  var hideControls by remember { mutableStateOf(false) }
  var fullPlayer by remember { mutableStateOf(false) }
  var playerTab by remember { mutableStateOf(NowPlayingTab.COVER) }
  var overlay by remember { mutableStateOf("") }
  TextButton(onClick = { galleryVisible = true }, modifier = Modifier.testTag("lyric_gallery_entry")) {
    Text("${s.gallery} · lyrics")
  }
  if (galleryVisible) {
    Dialog(
      onDismissRequest = { galleryVisible = false },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Surface(Modifier.fillMaxSize().testTag("lyric_gallery_dialog")) {
        Column(Modifier.safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${s.gallery} · lyrics", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { dark = !dark }) { Text(if (dark) "Light" else "Dark") }
            TextButton(onClick = { playing = !playing }) { Text(if (playing) "Pause" else "Play") }
            TextButton(onClick = { hideControls = !hideControls }) { Text(if (hideControls) "Controls" else "Immersive") }
            TextButton(onClick = { fullPlayer = !fullPlayer }) { Text(if (fullPlayer) "Lyrics" else "Full") }
            TextButton(onClick = { fontScale = if (fontScale < 1.2f) 1.3f else 1f }) { Text("${(fontScale * 100).toInt()}%") }
            if (fullPlayer) {
              TextButton(onClick = { playerTab = NowPlayingTab.COVER }) { Text("Cover") }
              TextButton(onClick = { playerTab = NowPlayingTab.QUEUE }) { Text("Queue") }
              TextButton(onClick = { playerTab = NowPlayingTab.LYRICS }) { Text("Lyrics") }
            }
            TextButton(onClick = { galleryVisible = false }) { Text(s.close) }
          }
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("" to "Stage", "menu" to "Menu", "playlist" to "Playlist", "search" to "Search", "sleep" to "Sleep").forEach { (key, label) ->
              TextButton(
                onClick = { overlay = key },
                modifier = Modifier.testTag("lyric_gallery_overlay_${key.ifEmpty { "stage" }}"),
              ) { Text(label, fontWeight = if (overlay == key) FontWeight.Bold else FontWeight.Normal) }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LazyColumn(Modifier.width(112.dp).fillMaxHeight()) {
              items(LyricGalleryState.entries.size) { index ->
                val state = LyricGalleryState.entries[index]
                TextButton(
                  onClick = { selected = state; position = if (state == LyricGalleryState.INTERLUDE) 1_500L else 1_000L },
                  modifier = Modifier.testTag("lyric_gallery_state_${state.name.lowercase()}"),
                ) { Text(state.title, fontWeight = if (selected == state) FontWeight.Bold else FontWeight.Normal) }
              }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(selected.description, style = MaterialTheme.typography.bodySmall)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { position = (position - 1_000L).coerceAtLeast(0L) }) { Text("-1s") }
                TextButton(onClick = { position = position + 1_000L }) { Text("+1s") }
                Text("${position}ms", style = MaterialTheme.typography.labelSmall)
              }
              AuraTheme(if (dark) AppearanceMode.OBSIDIAN_DARK else AppearanceMode.FROSTED_LIGHT) {
                val layer = rememberLayerBackdrop()
                CompositionLocalProvider(
                  LocalDensity provides Density(LocalDensity.current.density, fontScale),
                  LocalLiquidBackdrop provides layer,
                  LocalWindowBackdrop provides layer,
                  LocalGlassStyle provides GlassStyle.resolve(0.5f, false, false),
                ) {
                  Surface(Modifier.fillMaxSize().testTag("lyric_gallery_stage"), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().layerBackdrop(layer)) {
                      Box(
                        Modifier
                          .matchParentSize()
                          .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.primaryContainer))),
                      )
                      if (fullPlayer) {
                        val galleryTrack = remember {
                          PlayableTrack(
                            id = "gallery-track",
                            uriString = "file:///gallery/fixture.flac",
                            title = "Gallery · Long title for truncation checks",
                            artist = "Fixed fixture",
                            album = "State matrix",
                            durationMs = 240_000L,
                          )
                        }
                        NowPlayingScreen(
                          playbackState = PlayerPlaybackState(
                            currentTrack = galleryTrack,
                            queue = listOf(galleryTrack),
                            currentIndex = 0,
                            isPlaying = playing,
                            positionMs = position,
                            durationMs = 240_000L,
                          ),
                          activeAlbum = null,
                          activeLyrics = remember(selected) { lyricGalleryFixture(selected) },
                          trackOffsetMs = 0L,
                          isCurrentTrackFavorite = true,
                          isTranslatingLyrics = false,
                          coverStyle = HalcyonCoverStyle.IMMERSIVE_LARGE,
                          lyricConfig = LyricCustomizationConfig(
                            immersiveIdleSeconds = if (hideControls) 10 else 0,
                            staticMode = !playing,
                          ),
                          meshPalette = AlbumMeshPalette(),
                          isDarkTheme = dark,
                          plugins = emptyList(),
                          manualSearchResults = emptyList(),
                          isSearchingManualLyrics = false,
                          sleepTimerRemainingMs = null,
                          sleepAtEndOfTrack = false,
                          onDismiss = {},
                          onTogglePlayPause = { playing = !playing },
                          onSeekToMs = { position = it },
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
                          onOpenAlbumInLibrary = { _ -> },
                          currentTab = playerTab,
                          onSelectTab = { playerTab = it },
                          animationQualityTier = com.aura.music.data.AnimationQualityTier.HIGH,
                        )
                      } else {
                        AppleMusicLyricsView(
                          lyrics = remember(selected) { lyricGalleryFixture(selected) },
                          currentPositionMs = position,
                          trackOffsetMs = 0L,
                          config = LyricCustomizationConfig(
                            immersiveIdleSeconds = if (hideControls) 10 else 0,
                            staticMode = !playing,
                          ),
                          isDarkTheme = dark,
                          trackTitle = "Gallery · ${selected.title}",
                          trackArtist = "Fixed fixture",
                          onSeekToMs = {},
                          onShareSelectedLyrics = {},
                          isPlaying = playing,
                          modifier = Modifier.fillMaxSize(),
                        )
                      }
                      if (overlay == "menu") {
                        NowPlayingMorePopover(
                          visible = true,
                          trackTitle = "Gallery · Long title for truncation checks",
                          trackArtist = "Fixed fixture",
                          trackAlbum = "State matrix",
                          coverPath = null,
                          isFavorite = true,
                          isShuffleEnabled = false,
                          repeatMode = RepeatMode.OFF,
                          transitionMode = TransitionMode.FIXED_CROSSFADE,
                          crossfadeSeconds = 4,
                          coverStyle = HalcyonCoverStyle.IMMERSIVE_LARGE,
                          playbackSpeed = 1f,
                          eqPreset = AudioEqPreset.DEFAULT,
                          audioQuality = PlaybackAudioQuality.LOSSLESS_ALAC,
                          showTranslation = selected == LyricGalleryState.TRANSLATION,
                          showTransliteration = selected == LyricGalleryState.TRANSLITERATION,
                          isTranslatingLyrics = false,
                          trackOffsetMs = 0L,
                          lyricFontSizeSp = 28f,
                          sleepTimerRemainingMs = null,
                          sleepAtEndOfTrack = false,
                          hasAlbum = true,
                          isDarkTheme = dark,
                          onToggleFavorite = {},
                          onToggleShuffle = {},
                          onCycleRepeat = {},
                          onCycleTransition = {},
                          onSetPlaybackSpeed = {},
                          onSetEqPreset = {},
                          onSetAudioQuality = {},
                          onToggleShowTranslation = {},
                          onToggleShowTransliteration = {},
                          onTranslateLyricsWithAi = {},
                          onToggleCoverStyle = {},
                          onOpenManualLyricSearch = {},
                          onOpenLyricSelection = {},
                          onShareLyricCard = {},
                          onOpenLyricCustomization = {},
                          onRefreshAnimatedCover = {},
                          onImportAnimatedMp4 = {},
                          onOpenSleepTimer = {},
                          onOpenSignalPath = {},
                          onOpenAiSettings = {},
                          onOpenAddToPlaylist = {},
                          onShareSong = {},
                          onOpenAlbum = {},
                          onDismiss = { overlay = "" },
                        )
                      }
                    }
                    if (overlay == "playlist") {
                      AddToPlaylistSheet(
                        playlists = remember {
                          listOf(
                            PlaylistEntity("gallery-p1", "Gallery playlist", "Fixed fixture"),
                            PlaylistEntity("gallery-p2", "Long playlist name for truncation checks", "Second fixture"),
                          )
                        },
                        isDarkTheme = dark,
                        onSelectPlaylist = {},
                        onDismiss = { overlay = "" },
                      )
                    }
                    if (overlay == "search") {
                      ManualLyricSearchSheet(
                        initialTitle = "Gallery · Long title for truncation checks",
                        initialArtist = "Fixed fixture",
                        initialAlbum = "State matrix",
                        plugins = emptyList(),
                        candidates = emptyList(),
                        isSearching = false,
                        isDarkTheme = dark,
                        onSearch = { _, _, _, _ -> },
                        onApplyCandidate = { _, _ -> },
                        onDismiss = { overlay = "" },
                      )
                    }
                    if (overlay == "sleep") {
                      SleepTimerSheet(
                        remainingMs = null,
                        sleepAtEndOfTrack = false,
                        isDarkTheme = dark,
                        onStartMinutes = {},
                        onSleepEndOfTrack = {},
                        onCancel = {},
                        onDismiss = { overlay = "" },
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
