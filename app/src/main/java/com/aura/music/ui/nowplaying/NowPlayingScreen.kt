package com.aura.music.ui.nowplaying

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.AudioEqPreset
import com.aura.audio.PlaybackAudioQuality
import com.aura.audio.PlayerPlaybackState
import com.aura.audio.RepeatMode
import com.aura.audio.TransitionMode
import com.aura.liquidglass.AlbumMeshPalette
import com.aura.liquidglass.GelProgressSlider
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.MeshGradientBackground
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.ParsedLyrics
import com.aura.lyrics.ui.AppleMusicLyricsView
import com.aura.lyrics.ui.LyricShareCardPreview
import com.aura.lyrics.ui.LyricsUiLabels
import com.aura.music.data.AlbumEntity
import com.aura.music.data.HalcyonCoverStyle
import com.aura.music.data.PlaylistEntity
import com.aura.music.ui.components.AnimatedAlbumArtwork
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedTitle
import com.aura.plugin.InstalledLyricoPlugin
import com.aura.plugin.PluginCandidateMatch
import kotlin.math.roundToInt

enum class NowPlayingTab { COVER, LYRICS, QUEUE }

/**
 * 1:1 Apple Music (iOS 27 Liquid Glass) Fullscreen Now Playing Screen + AMLL 60fps Engine:
 * - Full-bleed edge-to-edge animated cover melting smoothly via DstIn alpha mask into the aurora mesh
 * - Clean sticky mini header in Lyrics & Queue modes with Star & `•••` Liquid Glass circles
 * - Ultra-clean Lyrics canvas (all secondary options live in `•••` popover)
 * - 1:1 Lower Control Deck: Info bar (Cover mode) -> Elastic scrubber + elapsed / Codec Pill / -remaining ->
 *   3 transport buttons (`<<` | `▶/❚❚` | `>>`) -> Strictly 3 bottom utility icons (`Lyrics | AirPlay | Queue`)
 */
@Composable
fun NowPlayingScreen(
  playbackState: PlayerPlaybackState,
  activeAlbum: AlbumEntity?,
  activeLyrics: ParsedLyrics?,
  trackOffsetMs: Long,
  isCurrentTrackFavorite: Boolean,
  isTranslatingLyrics: Boolean,
  coverStyle: HalcyonCoverStyle,
  lyricConfig: LyricCustomizationConfig,
  meshPalette: AlbumMeshPalette,
  isDarkTheme: Boolean,
  plugins: List<InstalledLyricoPlugin>,
  manualSearchResults: List<PluginCandidateMatch>,
  isSearchingManualLyrics: Boolean,
  sleepTimerRemainingMs: Long?,
  sleepAtEndOfTrack: Boolean,
  onDismiss: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekToMs: (Long) -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeatMode: () -> Unit,
  onToggleFavorite: (String) -> Unit,
  onToggleCoverStyle: () -> Unit,
  onSetPlaybackSpeed: (Float) -> Unit,
  onCycleTransitionMode: () -> Unit,
  onAdjustLyricOffset: (Long) -> Unit,
  onResetLyricOffset: () -> Unit,
  onFetchLyricsWithLyrico: () -> Unit,
  onSearchLyricsManually: (title: String, artist: String, album: String, onlyPluginId: String?) -> Unit,
  onApplyManualLyricCandidate: (PluginCandidateMatch, persistToLibrary: Boolean) -> Unit,
  onTranslateOrToggleLyrics: () -> Unit,
  onRefreshAnimatedCover: (AlbumEntity) -> Unit,
  onImportAnimatedCoverMp4: (String, Uri) -> Unit = { _, _ -> },
  onPlayQueueIndex: (Int) -> Unit,
  onStartSleepTimerMinutes: (Int) -> Unit,
  onSleepAtEndOfTrack: () -> Unit,
  onCancelSleepTimer: () -> Unit,
  onOpenAiSettings: () -> Unit,
  onOpenLyricCustomization: () -> Unit = {},
  onOpenAlbumInLibrary: (String) -> Unit,
  positionProvider: () -> Long = { playbackState.positionMs },
  playlists: List<PlaylistEntity> = emptyList(),
  onAddToPlaylist: (String, String) -> Unit = { _, _ -> },
  onSetEqPreset: (AudioEqPreset) -> Unit = {},
  onSetAudioQuality: (PlaybackAudioQuality) -> Unit = {},
  onToggleShowTranslation: () -> Unit = {},
  onToggleShowTransliteration: () -> Unit = {},
  currentTab: NowPlayingTab? = null,
  onSelectTab: ((NowPlayingTab) -> Unit)? = null,
  onToggleLyricsTab: (() -> Unit)? = null,
  onToggleQueueTab: (() -> Unit)? = null,
) {
  val s = LocalAuraStrings.current
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current

  var fallbackTab by rememberSaveable { mutableStateOf(NowPlayingTab.COVER) }
  val activeTab = currentTab ?: fallbackTab
  fun selectTab(tab: NowPlayingTab) {
    if (onSelectTab != null) onSelectTab(tab) else fallbackTab = tab
  }
  fun handleToggleLyricsTab() {
    if (onToggleLyricsTab != null) {
      onToggleLyricsTab()
    } else {
      selectTab(if (activeTab == NowPlayingTab.LYRICS) NowPlayingTab.COVER else NowPlayingTab.LYRICS)
    }
  }
  fun handleToggleQueueTab() {
    if (onToggleQueueTab != null) {
      onToggleQueueTab()
    } else {
      selectTab(if (activeTab == NowPlayingTab.QUEUE) NowPlayingTab.COVER else NowPlayingTab.QUEUE)
    }
  }

  var showMoreMenuSheet by remember { mutableStateOf(false) }
  var showSignalPathSheet by remember { mutableStateOf(false) }
  var showManualSearchSheet by remember { mutableStateOf(false) }
  var showSleepTimerSheet by remember { mutableStateOf(false) }
  var showAddToPlaylistSheet by remember { mutableStateOf(false) }
  var shareLines by remember { mutableStateOf<List<LyricLine>?>(null) }

  BackHandler(enabled = showMoreMenuSheet) {
    showMoreMenuSheet = false
  }
  BackHandler(enabled = !showMoreMenuSheet && activeTab != NowPlayingTab.COVER) {
    selectTab(NowPlayingTab.COVER)
  }

  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  val animatedDragY by animateFloatAsState(
    targetValue = dragOffsetY,
    animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
    label = "nowPlayingDrag",
  )

  val track = playbackState.currentTrack
  val fg = if (isDarkTheme) Color.White else Color(0xFF10131C)
  val subFg = fg.copy(alpha = 0.68f)
  val accent = MaterialTheme.colorScheme.primary
  val liquidCircleBg = fg.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
  val liquidCircleBorder = Color.White.copy(alpha = if (isDarkTheme) 0.26f else 0.56f)
  val energyForMesh = if (lyricConfig.backgroundBreathingSync && playbackState.isPlaying) playbackState.audioEnergy else 0.08f

  val lyricSourceSummary =
    remember(activeLyrics?.rawFormat, activeLyrics?.sourceType, s) {
      activeLyrics?.let { lyr ->
        "${lyr.rawFormat} · ${lyr.sourceType.localizedTitle(s)}"
      }
    }

  val lyricsLabels =
    remember(s, activeLyrics?.sourceType) {
      LyricsUiLabels(
        noLyricsTitle = s.noLyricsTitle,
        manualTempSearch = s.manualTempSearchBtn,
        autoMatch = s.autoMatchLyricsBtn,
        backToCurrent = s.backToCurrentLyricBtn,
        cancelSelection = s.cancelSelectionDesc,
        selectedCount = s::selectedLinesCount,
        shareCard = s.shareLyricCardBtn,
        offsetReset = s.offsetResetBtn,
        manualSearchShort = s.manualTempSearchBtn,
        offsetFineTune = s.offsetFineTuneBtn,
        sourceLabel = activeLyrics?.sourceType?.localizedTitle(s),
      )
    }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .offset { IntOffset(0, animatedDragY.roundToInt()) },
  ) {
    MeshGradientBackground(
      palette = meshPalette,
      audioEnergy = energyForMesh,
      isDarkTheme = isDarkTheme,
      isPlaying = playbackState.isPlaying,
      modifier = Modifier.fillMaxSize(),
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideLandscape = maxWidth >= 900.dp
        val effectiveCoverMode = if (isWideLandscape) true else activeTab == NowPlayingTab.COVER
        val isImmersiveCover = !isWideLandscape && effectiveCoverMode && coverStyle == HalcyonCoverStyle.IMMERSIVE_LARGE

        if (isWideLandscape) {
          // Responsive Wide / Tablet / Landscape 2-Column Layout
          Row(
            modifier =
              Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
          ) {
            Column(
              modifier = Modifier.weight(0.46f).fillMaxHeight(),
            ) {
              TopGrabberPill(
                isImmersive = false,
                fg = fg,
                onDismiss = onDismiss,
                onDragDelta = { dragOffsetY = (dragOffsetY + it).coerceAtLeast(0f) },
                onDragFinish = {
                  if (dragOffsetY > 180f) onDismiss()
                  dragOffsetY = 0f
                },
              )

              Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                  targetState = if (activeTab == NowPlayingTab.QUEUE) NowPlayingTab.QUEUE else NowPlayingTab.COVER,
                  transitionSpec = {
                    (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 18 }) togetherWith
                      (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 18 })
                  },
                  label = "wideLeftStage",
                ) { tab ->
                  if (tab == NowPlayingTab.QUEUE) {
                    PlayingNextQueueView(
                      playbackState = playbackState,
                      fg = fg,
                      subFg = subFg,
                      accent = accent,
                      liquidCircleBg = liquidCircleBg,
                      liquidCircleBorder = liquidCircleBorder,
                      isDarkTheme = isDarkTheme,
                      onToggleShuffle = onToggleShuffle,
                      onCycleRepeatMode = onCycleRepeatMode,
                      onCycleTransitionMode = onCycleTransitionMode,
                      onPlayQueueIndex = onPlayQueueIndex,
                    )
                  } else {
                    FloatingRoundedCoverStage(
                      trackId = track?.id,
                      staticCoverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
                      animatedCoverPath = activeAlbum?.animatedCoverPath,
                      animatedCoverUrl = activeAlbum?.animatedCoverUrl,
                      isPlaying = playbackState.isPlaying,
                      primaryShadowColor = meshPalette.primary,
                      onSkipNext = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipNext()
                      },
                      onSkipPrevious = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipPrevious()
                      },
                      onDragDelta = { dragOffsetY = (dragOffsetY + it).coerceAtLeast(0f) },
                      onDragFinish = {
                        if (dragOffsetY > 200f) onDismiss()
                        dragOffsetY = 0f
                      },
                    )
                  }
                }
              }

              LowerControlDeck(
                playbackState = playbackState,
                positionProvider = positionProvider,
                isCurrentTrackFavorite = isCurrentTrackFavorite,
                showInfoBar = true,
                isImmersiveOverBlur = false,
                currentTab = activeTab,
                fg = fg,
                subFg = subFg,
                accent = accent,
                liquidCircleBg = liquidCircleBg,
                liquidCircleBorder = liquidCircleBorder,
                isDarkTheme = isDarkTheme,
                onToggleFavorite = { track?.id?.let(onToggleFavorite) },
                onOpenMorePopover = { showMoreMenuSheet = true },
                onSeekToMs = onSeekToMs,
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onToggleLyricsTab = ::handleToggleLyricsTab,
                onOpenAudioOutput = { showSignalPathSheet = true },
                onToggleQueueTab = ::handleToggleQueueTab,
              )
            }

            Box(
              modifier = Modifier.weight(0.54f).fillMaxHeight().padding(top = 12.dp, bottom = 12.dp),
            ) {
              AppleMusicLyricsView(
                lyrics = activeLyrics,
                currentPositionMs = playbackState.positionMs,
                trackOffsetMs = trackOffsetMs,
                config = lyricConfig,
                isDarkTheme = isDarkTheme,
                trackTitle = track?.title ?: s.selectTrackTitle,
                trackArtist = track?.artist ?: "",
                onSeekToMs = onSeekToMs,
                onShareSelectedLyrics = { lines -> shareLines = lines },
                labels = lyricsLabels,
                positionProvider = positionProvider,
                isPlaying = playbackState.isPlaying,
              )
            }
          }
        } else {
          // Handheld Portrait 1:1 Apple Music Locked Viewport (full-bleed box for true blurred immersive cover)
          Box(modifier = Modifier.fillMaxSize()) {
            if (isImmersiveCover) {
              ImmersiveBlurredCoverHero(
                trackId = track?.id,
                staticCoverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
                animatedCoverPath = activeAlbum?.animatedCoverPath,
                animatedCoverUrl = activeAlbum?.animatedCoverUrl,
                isPlaying = playbackState.isPlaying,
                isDarkTheme = isDarkTheme,
                primaryMeshColor = meshPalette.primary,
                secondaryMeshColor = meshPalette.secondary,
                onSkipNext = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onSkipNext()
                },
                onSkipPrevious = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onSkipPrevious()
                },
                onDragDelta = { dragOffsetY = (dragOffsetY + it).coerceAtLeast(0f) },
                onDragFinish = {
                  if (dragOffsetY > 200f) onDismiss()
                  dragOffsetY = 0f
                },
                modifier = Modifier.fillMaxSize().testTag("immersive_blurred_cover_hero"),
              )
            }

            Column(
              modifier =
                Modifier
                  .fillMaxSize()
                  .statusBarsPadding()
                  .navigationBarsPadding()
                  .widthIn(max = 540.dp)
                  .align(Alignment.Center)
                  .padding(horizontal = 24.dp),
            ) {
              // Section 1: Fixed Top Centered Grabber Capsule
              TopGrabberPill(
                isImmersive = isImmersiveCover,
                fg = fg,
                onDismiss = onDismiss,
                onDragDelta = { dragOffsetY = (dragOffsetY + it).coerceAtLeast(0f) },
                onDragFinish = {
                  if (dragOffsetY > 180f) onDismiss()
                  dragOffsetY = 0f
                },
              )

              // Sticky Mini Header in Lyrics / Queue Mode (1:1 screenshot match: 46dp cover + Title/Artist + Star + •••)
              AnimatedVisibility(visible = activeTab != NowPlayingTab.COVER && track != null) {
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .padding(top = 2.dp, bottom = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  TrackArtworkBox(
                    coverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
                    modifier =
                      Modifier
                        .size(46.dp)
                        .shadow(10.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .gelPress { selectTab(NowPlayingTab.COVER) },
                  )
                  Spacer(Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = track?.title.orEmpty(),
                      color = fg,
                      fontWeight = FontWeight.Bold,
                      fontSize = 16.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = track?.artist.orEmpty(),
                      color = subFg,
                      fontSize = 14.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  AppleLiquidCircleChip(
                    onClick = { track?.id?.let(onToggleFavorite) },
                    bgColor = if (isCurrentTrackFavorite) fg else liquidCircleBg,
                    borderColor = if (isCurrentTrackFavorite) Color.Transparent else liquidCircleBorder,
                    contentDescription = s.favoriteLabel,
                    modifier = Modifier.testTag("sticky_favorite_btn"),
                  ) {
                    Icon(
                      imageVector = if (isCurrentTrackFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                      contentDescription = null,
                      tint = if (isCurrentTrackFavorite) (if (isDarkTheme) Color(0xFF141824) else Color.White) else fg,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  AppleLiquidCircleChip(
                    onClick = { showMoreMenuSheet = true },
                    bgColor = liquidCircleBg,
                    borderColor = liquidCircleBorder,
                    contentDescription = s.moreOptionsTitle,
                    modifier = Modifier.testTag("sticky_more_btn"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.MoreHoriz,
                      contentDescription = null,
                      tint = fg,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }

              // Section 2: Center Stage (`weight(1f)`)
              Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                  targetState = activeTab,
                  transitionSpec = {
                    (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 16 }) togetherWith
                      (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 16 })
                  },
                  label = "portraitCenterStage",
                ) { tab ->
                  when (tab) {
                    NowPlayingTab.COVER -> {
                      if (isImmersiveCover) {
                        // Full-bleed edge-to-edge hero lives behind Column; keep clean gesture/breathing space above LowerControlDeck
                        Spacer(Modifier.fillMaxSize())
                      } else {
                        FloatingRoundedCoverStage(
                          trackId = track?.id,
                          staticCoverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
                          animatedCoverPath = activeAlbum?.animatedCoverPath,
                          animatedCoverUrl = activeAlbum?.animatedCoverUrl,
                          isPlaying = playbackState.isPlaying,
                          primaryShadowColor = meshPalette.primary,
                          maxWidthFraction = 0.90f,
                          onSkipNext = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSkipNext()
                          },
                          onSkipPrevious = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSkipPrevious()
                          },
                          onDragDelta = { dragOffsetY = (dragOffsetY + it).coerceAtLeast(0f) },
                          onDragFinish = {
                            if (dragOffsetY > 200f) onDismiss()
                            dragOffsetY = 0f
                          },
                        )
                      }
                    }

                    NowPlayingTab.LYRICS -> {
                      AppleMusicLyricsView(
                        lyrics = activeLyrics,
                        currentPositionMs = playbackState.positionMs,
                        trackOffsetMs = trackOffsetMs,
                        config = lyricConfig,
                        isDarkTheme = isDarkTheme,
                        trackTitle = track?.title ?: s.selectTrackTitle,
                        trackArtist = track?.artist ?: "",
                        onSeekToMs = onSeekToMs,
                        onShareSelectedLyrics = { lines -> shareLines = lines },
                        labels = lyricsLabels,
                        positionProvider = positionProvider,
                        isPlaying = playbackState.isPlaying,
                      )
                    }

                    NowPlayingTab.QUEUE -> {
                      PlayingNextQueueView(
                        playbackState = playbackState,
                        fg = fg,
                        subFg = subFg,
                        accent = accent,
                        liquidCircleBg = liquidCircleBg,
                        liquidCircleBorder = liquidCircleBorder,
                        isDarkTheme = isDarkTheme,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeatMode = onCycleRepeatMode,
                        onCycleTransitionMode = onCycleTransitionMode,
                        onPlayQueueIndex = onPlayQueueIndex,
                      )
                    }
                  }
                }
              }

              // Section 3: Fixed Lower Control Deck (1:1 Apple Music proportions)
              LowerControlDeck(
                playbackState = playbackState,
                positionProvider = positionProvider,
                isCurrentTrackFavorite = isCurrentTrackFavorite,
                showInfoBar = activeTab == NowPlayingTab.COVER,
                isImmersiveOverBlur = isImmersiveCover && activeTab == NowPlayingTab.COVER,
                currentTab = activeTab,
                fg = fg,
                subFg = subFg,
                accent = accent,
                liquidCircleBg = liquidCircleBg,
                liquidCircleBorder = liquidCircleBorder,
                isDarkTheme = isDarkTheme,
                onToggleFavorite = { track?.id?.let(onToggleFavorite) },
                onOpenMorePopover = { showMoreMenuSheet = true },
                onSeekToMs = onSeekToMs,
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onToggleLyricsTab = ::handleToggleLyricsTab,
                onOpenAudioOutput = { showSignalPathSheet = true },
                onToggleQueueTab = ::handleToggleQueueTab,
              )
            }
          }
        }
      }
    }

    // Anchored iOS 27 Liquid Glass Floating Popover for `•••` More Actions
    if (track != null) {
      val resolvedAlbumKey = activeAlbum?.albumKey ?: track.albumKey
      NowPlayingMorePopover(
        visible = showMoreMenuSheet,
        trackTitle = track.title,
        trackArtist = track.artist,
        trackAlbum = track.album,
        coverPath = activeAlbum?.staticCoverPath ?: track.coverPath,
        isFavorite = isCurrentTrackFavorite,
        isShuffleEnabled = playbackState.isShuffleEnabled,
        repeatMode = playbackState.repeatMode,
        transitionMode = playbackState.transitionMode,
        crossfadeSeconds = playbackState.crossfadeSeconds,
        coverStyle = coverStyle,
        playbackSpeed = playbackState.playbackSpeed,
        eqPreset = playbackState.eqPreset,
        audioQuality = playbackState.audioQuality,
        showTranslation = lyricConfig.showTranslation,
        showTransliteration = lyricConfig.showTransliteration,
        isTranslatingLyrics = isTranslatingLyrics,
        lyricSourceSummary = lyricSourceSummary,
        trackOffsetMs = trackOffsetMs,
        sleepTimerRemainingMs = sleepTimerRemainingMs,
        sleepAtEndOfTrack = sleepAtEndOfTrack,
        hasAlbum = resolvedAlbumKey.isNotBlank(),
        isDarkTheme = isDarkTheme,
        onToggleFavorite = { onToggleFavorite(track.id) },
        onToggleShuffle = onToggleShuffle,
        onCycleRepeat = onCycleRepeatMode,
        onCycleTransition = onCycleTransitionMode,
        onSetPlaybackSpeed = onSetPlaybackSpeed,
        onSetEqPreset = onSetEqPreset,
        onSetAudioQuality = onSetAudioQuality,
        onToggleShowTranslation = onToggleShowTranslation,
        onToggleShowTransliteration = onToggleShowTransliteration,
        onTranslateLyricsWithAi = {
          selectTab(NowPlayingTab.LYRICS)
          onTranslateOrToggleLyrics()
        },
        onToggleCoverStyle = onToggleCoverStyle,
        onOpenManualLyricSearch = { showManualSearchSheet = true },
        onAdjustLyricOffset = onAdjustLyricOffset,
        onResetLyricOffset = onResetLyricOffset,
        onOpenLyricCustomization = {
          onDismiss()
          onOpenLyricCustomization()
        },
        onRefreshAnimatedCover = { activeAlbum?.let(onRefreshAnimatedCover) },
        onImportAnimatedMp4 = { uri ->
          if (resolvedAlbumKey.isNotBlank()) {
            onImportAnimatedCoverMp4(resolvedAlbumKey, uri)
          }
        },
        onOpenSleepTimer = { showSleepTimerSheet = true },
        onOpenSignalPath = { showSignalPathSheet = true },
        onOpenAiSettings = {
          onDismiss()
          onOpenAiSettings()
        },
        onOpenAddToPlaylist = { showAddToPlaylistSheet = true },
        onShareSong = {
          val text = buildString {
            append(track.title)
            if (track.artist.isNotBlank()) append(" — ${track.artist}")
            if (track.album.isNotBlank()) append(" (${track.album})")
          }
          val intent =
            Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_SUBJECT, track.title)
              putExtra(Intent.EXTRA_TEXT, text)
            }
          runCatching {
            context.startActivity(Intent.createChooser(intent, s.shareSongMenu))
          }
        },
        onOpenAlbum = {
          if (resolvedAlbumKey.isNotBlank()) {
            onDismiss()
            onOpenAlbumInLibrary(resolvedAlbumKey)
          }
        },
        onDismiss = { showMoreMenuSheet = false },
      )
    }
  }

  if (showAddToPlaylistSheet && track != null) {
    AddToPlaylistSheet(
      playlists = playlists,
      isDarkTheme = isDarkTheme,
      onSelectPlaylist = { pl -> onAddToPlaylist(pl.id, track.id) },
      onDismiss = { showAddToPlaylistSheet = false },
    )
  }

  if (showSignalPathSheet) {
    AudioSignalPathSheet(
      signalPath = playbackState.signalPath,
      playbackSpeed = playbackState.playbackSpeed,
      eqPreset = playbackState.eqPreset,
      audioQuality = playbackState.audioQuality,
      isDarkTheme = isDarkTheme,
      onSetPlaybackSpeed = onSetPlaybackSpeed,
      onSetEqPreset = onSetEqPreset,
      onSetAudioQuality = onSetAudioQuality,
      onDismiss = { showSignalPathSheet = false },
    )
  }

  if (showManualSearchSheet && track != null) {
    ManualLyricSearchSheet(
      initialTitle = track.title,
      initialArtist = track.artist,
      initialAlbum = track.album,
      plugins = plugins,
      candidates = manualSearchResults,
      isSearching = isSearchingManualLyrics,
      isDarkTheme = isDarkTheme,
      onSearch = onSearchLyricsManually,
      onApplyCandidate = onApplyManualLyricCandidate,
      onDismiss = { showManualSearchSheet = false },
    )
  }

  if (showSleepTimerSheet) {
    SleepTimerSheet(
      remainingMs = sleepTimerRemainingMs,
      sleepAtEndOfTrack = sleepAtEndOfTrack,
      isDarkTheme = isDarkTheme,
      onStartMinutes = onStartSleepTimerMinutes,
      onSleepEndOfTrack = onSleepAtEndOfTrack,
      onCancel = onCancelSleepTimer,
      onDismiss = { showSleepTimerSheet = false },
    )
  }

  if (shareLines != null) {
    AlertDialog(
      onDismissRequest = { shareLines = null },
      title = { Text(s.lyricCardTitle) },
      text = {
        LyricShareCardPreview(
          selectedLines = shareLines.orEmpty(),
          trackTitle = track?.title ?: "",
          trackArtist = track?.artist ?: "",
          isDarkTheme = isDarkTheme,
        )
      },
      confirmButton = {
        TextButton(onClick = { shareLines = null }) { Text(s.done) }
      },
    )
  }
}

@Composable
private fun TopGrabberPill(
  isImmersive: Boolean,
  fg: Color,
  onDismiss: () -> Unit,
  onDragDelta: (Float) -> Unit,
  onDragFinish: () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(30.dp)
        .pointerInput(Unit) {
          detectVerticalDragGestures(
            onDragEnd = onDragFinish,
            onDragCancel = onDragFinish,
            onVerticalDrag = { _, dragAmount -> onDragDelta(dragAmount) },
          )
        }
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          role = Role.Button,
          onClick = onDismiss,
        )
        .testTag("now_playing_dismiss"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .width(38.dp)
          .height(5.dp)
          .clip(CircleShape)
          .background(fg.copy(alpha = if (isImmersive) 0.45f else 0.30f)),
    )
  }
}

/**
 * 1:1 Apple Music (iOS 26/27) Full-Bleed Blurred Immersive Cover Hero:
 * - Edge-to-edge full-width static or animated (.mp4/.m3u8) cover preserving exact natural aspect ratio
 * - Smooth progressive optical blur extension dissolving behind Title/Artist & Scrubber (`blur(42.dp)` + `DstIn`)
 * - Subtle top status-bar protection gradient and horizontal skip / vertical dismiss gestures
 */
@Composable
private fun ImmersiveBlurredCoverHero(
  trackId: String?,
  staticCoverPath: String?,
  animatedCoverPath: String?,
  animatedCoverUrl: String?,
  isPlaying: Boolean,
  isDarkTheme: Boolean,
  primaryMeshColor: Color,
  secondaryMeshColor: Color,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onDragDelta: (Float) -> Unit,
  onDragFinish: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var swipeAccumX by remember { mutableFloatStateOf(0f) }
  var detectedAspectRatio by remember(trackId, staticCoverPath, animatedCoverPath, animatedCoverUrl) {
    mutableFloatStateOf(1f)
  }
  val smoothAspectRatio by animateFloatAsState(
    targetValue = detectedAspectRatio.coerceIn(0.45f, 2.2f),
    animationSpec = spring(dampingRatio = 0.86f, stiffness = 280f),
    label = "immersiveAspectRatio",
  )
  val glowAlpha by animateFloatAsState(
    targetValue = if (isPlaying) 0.56f else 0.30f,
    animationSpec = tween(600),
    label = "immersiveGlow",
  )
  val breatheScale by animateFloatAsState(
    targetValue = if (isPlaying) 1.0f else 0.975f,
    animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
    label = "immersiveBreatheScale",
  )

  BoxWithConstraints(
    modifier =
      modifier
        .pointerInput(trackId) {
          detectVerticalDragGestures(
            onDragEnd = onDragFinish,
            onDragCancel = onDragFinish,
            onVerticalDrag = { _, dragAmount -> onDragDelta(dragAmount) },
          )
        }
        .pointerInput(trackId) {
          detectHorizontalDragGestures(
            onDragStart = { swipeAccumX = 0f },
            onHorizontalDrag = { _, dragAmount -> swipeAccumX += dragAmount },
            onDragEnd = {
              if (swipeAccumX < -120f) onSkipNext()
              else if (swipeAccumX > 120f) onSkipPrevious()
              swipeAccumX = 0f
            },
          )
        },
  ) {
    val maxHeroW = minOf(maxWidth, 560.dp)
    val maxHeroH = (maxHeight * 0.66f).coerceAtLeast(240.dp)
    val rawNaturalH = maxHeroW / smoothAspectRatio
    val boundedW = if (rawNaturalH > maxHeroH) (maxHeroH * smoothAspectRatio) else maxHeroW
    val heroH = minOf(rawNaturalH, maxHeroH)
    val meltExtendedH = (heroH + 140.dp).coerceAtMost(maxHeight * 0.84f)

    // Layer 1: Atmospheric ambient radial halo dissolving softly behind the artwork
    Box(
      modifier =
        Modifier
          .width(maxHeroW)
          .height(meltExtendedH)
          .align(Alignment.TopCenter)
          .drawBehind {
            drawRect(
              brush =
                Brush.radialGradient(
                  colors =
                    listOf(
                      primaryMeshColor.copy(alpha = glowAlpha),
                      secondaryMeshColor.copy(alpha = glowAlpha * 0.48f),
                      Color.Transparent,
                    ),
                  center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.45f),
                  radius = size.maxDimension * 0.85f,
                )
            )
          },
    )

    // Layer 2: Optical Blur Melt Extension blooming out from the lower edge into Title / Scrubber
    Box(
      modifier =
        Modifier
          .width(maxHeroW)
          .height(meltExtendedH)
          .align(Alignment.TopCenter)
          .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            alpha = if (isDarkTheme) 0.90f else 0.72f
          }
          .drawWithContent {
            drawContent()
            drawRect(
              brush =
                Brush.verticalGradient(
                  0.00f to Color.Transparent,
                  0.32f to Color.Transparent,
                  0.50f to Color.Black.copy(alpha = 0.68f),
                  0.70f to Color.Black.copy(alpha = 0.92f),
                  0.88f to Color.Black.copy(alpha = 0.36f),
                  1.00f to Color.Transparent,
                ),
              blendMode = BlendMode.DstIn,
            )
          },
    ) {
      TrackArtworkBox(
        coverPath = staticCoverPath,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier
            .fillMaxSize()
            .blur(radius = 42.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
      )
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                listOf(
                  Color.Transparent,
                  primaryMeshColor.copy(alpha = if (isDarkTheme) 0.32f else 0.16f),
                  if (isDarkTheme) Color(0x55090B12) else Color(0x33FFFFFF),
                )
              )
            ),
      )
    }

    // Layer 3: Full-Bleed Crisp Static / Animated Artwork preserving natural aspect ratio + DstIn lower fade
    Box(
      modifier =
        Modifier
          .width(boundedW)
          .aspectRatio(smoothAspectRatio)
          .align(Alignment.TopCenter)
          .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            scaleX = breatheScale
            scaleY = breatheScale
            transformOrigin = TransformOrigin(0.5f, 0.25f)
          }
          .drawWithContent {
            drawContent()
            drawRect(
              brush =
                Brush.verticalGradient(
                  0.00f to Color.Black,
                  0.54f to Color.Black,
                  0.72f to Color.Black.copy(alpha = 0.68f),
                  0.88f to Color.Black.copy(alpha = 0.20f),
                  0.98f to Color.Transparent,
                  1.00f to Color.Transparent,
                ),
              blendMode = BlendMode.DstIn,
            )
          },
    ) {
      AnimatedAlbumArtwork(
        staticCoverPath = staticCoverPath,
        animatedCoverPath = animatedCoverPath,
        animatedCoverUrl = animatedCoverUrl,
        isPlaying = isPlaying,
        preserveAspectRatio = true,
        onAspectRatioDetected = { ratio -> detectedAspectRatio = ratio },
        modifier = Modifier.fillMaxSize(),
      )
    }

    // Layer 4: Subtle top status-bar & grabber contrast protection scrim
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(92.dp)
          .align(Alignment.TopCenter)
          .background(
            Brush.verticalGradient(
              listOf(
                if (isDarkTheme) Color.Black.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.22f),
                Color.Transparent,
              )
            )
          ),
    )
  }
}

@Composable
private fun FloatingRoundedCoverStage(
  trackId: String?,
  staticCoverPath: String?,
  animatedCoverPath: String?,
  animatedCoverUrl: String?,
  isPlaying: Boolean,
  primaryShadowColor: Color,
  maxWidthFraction: Float = 0.88f,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onDragDelta: (Float) -> Unit,
  onDragFinish: () -> Unit,
) {
  var swipeAccumX by remember { mutableFloatStateOf(0f) }
  var detectedAspectRatio by remember(trackId, staticCoverPath, animatedCoverPath, animatedCoverUrl) {
    mutableFloatStateOf(1f)
  }
  val smoothAspectRatio by animateFloatAsState(
    targetValue = detectedAspectRatio.coerceIn(0.45f, 2.2f),
    animationSpec = spring(dampingRatio = 0.85f, stiffness = 280f),
    label = "coverNaturalAspectRatio",
  )

  BoxWithConstraints(
    modifier =
      Modifier
        .fillMaxSize()
        .pointerInput(trackId) {
          detectVerticalDragGestures(
            onDragEnd = onDragFinish,
            onDragCancel = onDragFinish,
            onVerticalDrag = { _, dragAmount -> onDragDelta(dragAmount) },
          )
        }
        .pointerInput(trackId) {
          detectHorizontalDragGestures(
            onDragStart = { swipeAccumX = 0f },
            onHorizontalDrag = { _, dragAmount -> swipeAccumX += dragAmount },
            onDragEnd = {
              if (swipeAccumX < -120f) onSkipNext()
              else if (swipeAccumX > 120f) onSkipPrevious()
              swipeAccumX = 0f
            },
          )
        },
    contentAlignment = Alignment.Center,
  ) {
    val artScale by
      animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.78f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "amCoverScale",
      )
    val shadowElev by
      animateDpAsState(
        targetValue = if (isPlaying) 28.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 300f),
        label = "amCoverShadow",
      )

    // Fit tightly inside available vertical & horizontal bounds while strictly honoring natural aspect ratio
    val maxW = maxWidth * maxWidthFraction
    val maxH = (maxHeight * 0.94f).coerceAtLeast(160.dp)
    val widthFromHeight = maxH * smoothAspectRatio
    val targetBaseW = minOf(maxW, widthFromHeight)
    val scaledW = (targetBaseW * artScale).coerceAtLeast(120.dp)

    Box(
      modifier =
        Modifier
          .width(scaledW)
          .aspectRatio(smoothAspectRatio)
          .shadow(
            elevation = shadowElev,
            shape = RoundedCornerShape(16.dp),
            ambientColor = primaryShadowColor,
            spotColor = primaryShadowColor,
          )
          .clip(RoundedCornerShape(16.dp)),
    ) {
      AnimatedAlbumArtwork(
        staticCoverPath = staticCoverPath,
        animatedCoverPath = animatedCoverPath,
        animatedCoverUrl = animatedCoverUrl,
        isPlaying = isPlaying,
        preserveAspectRatio = true,
        onAspectRatioDetected = { ratio -> detectedAspectRatio = ratio },
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

@Composable
private fun PlayingNextQueueView(
  playbackState: PlayerPlaybackState,
  fg: Color,
  subFg: Color,
  accent: Color,
  liquidCircleBg: Color,
  liquidCircleBorder: Color,
  isDarkTheme: Boolean,
  onToggleShuffle: () -> Unit,
  onCycleRepeatMode: () -> Unit,
  onCycleTransitionMode: () -> Unit,
  onPlayQueueIndex: (Int) -> Unit,
) {
  val s = LocalAuraStrings.current
  val total = playbackState.queue.size
  val displayIdx = if (total > 0) (playbackState.currentIndex.coerceAtLeast(0) + 1) else 0
  val invertedIcon = if (isDarkTheme) Color(0xFF141824) else Color.White

  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Text(
          text = s.playingNextHeader,
          color = fg,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
        )
        if (total > 0) {
          Text(
            text = "$displayIdx / $total",
            color = subFg,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        AppleLiquidCircleChip(
          onClick = onCycleTransitionMode,
          bgColor = if (playbackState.transitionMode == TransitionMode.AUTO_MIX) accent.copy(alpha = 0.28f) else liquidCircleBg,
          borderColor = liquidCircleBorder,
          contentDescription = s.transitionModeMenu,
          circleSize = 36.dp,
          modifier = Modifier.testTag("now_playing_transition_toggle"),
        ) {
          Icon(
            Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = if (playbackState.transitionMode == TransitionMode.AUTO_MIX) accent else fg,
            modifier = Modifier.size(18.dp),
          )
        }
        AppleLiquidCircleChip(
          onClick = onToggleShuffle,
          bgColor = if (playbackState.isShuffleEnabled) fg else liquidCircleBg,
          borderColor = if (playbackState.isShuffleEnabled) Color.Transparent else liquidCircleBorder,
          contentDescription = s.shuffleLabel,
          circleSize = 36.dp,
          modifier = Modifier.testTag("now_playing_shuffle"),
        ) {
          Icon(
            Icons.Rounded.Shuffle,
            contentDescription = null,
            tint = if (playbackState.isShuffleEnabled) invertedIcon else fg,
            modifier = Modifier.size(18.dp),
          )
        }
        AppleLiquidCircleChip(
          onClick = onCycleRepeatMode,
          bgColor = if (playbackState.repeatMode != RepeatMode.OFF) fg else liquidCircleBg,
          borderColor = if (playbackState.repeatMode != RepeatMode.OFF) Color.Transparent else liquidCircleBorder,
          contentDescription = s.repeatLabel,
          circleSize = 36.dp,
          modifier = Modifier.testTag("now_playing_repeat"),
        ) {
          Icon(
            imageVector = if (playbackState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            contentDescription = null,
            tint = if (playbackState.repeatMode != RepeatMode.OFF) invertedIcon else fg,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(vertical = 4.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      itemsIndexed(playbackState.queue) { idx, qTrack ->
        val isCur = idx == playbackState.currentIndex
        val rowBg =
          when {
            isCur && isDarkTheme -> Color(0x26FFFFFF)
            isCur -> Color(0xCCFFFFFF)
            else -> Color.Transparent
          }
        val rowMod =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .gelPress { onPlayQueueIndex(idx) }
            .padding(horizontal = 10.dp, vertical = 8.dp)
        Row(
          modifier = rowMod,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TrackArtworkBox(
            coverPath = qTrack.coverPath,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              qTrack.title,
              color = fg,
              fontWeight = if (isCur) FontWeight.Bold else FontWeight.SemiBold,
              fontSize = 15.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              qTrack.artist,
              color = subFg,
              fontSize = 13.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(Modifier.width(8.dp))
          Icon(
            imageVector = Icons.Rounded.Menu,
            contentDescription = null,
            tint = fg.copy(alpha = 0.34f),
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun LowerControlDeck(
  playbackState: PlayerPlaybackState,
  positionProvider: () -> Long,
  isCurrentTrackFavorite: Boolean,
  showInfoBar: Boolean,
  isImmersiveOverBlur: Boolean,
  currentTab: NowPlayingTab,
  fg: Color,
  subFg: Color,
  accent: Color,
  liquidCircleBg: Color,
  liquidCircleBorder: Color,
  isDarkTheme: Boolean,
  onToggleFavorite: () -> Unit,
  onOpenMorePopover: () -> Unit,
  onSeekToMs: (Long) -> Unit,
  onSkipPrevious: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onToggleLyricsTab: () -> Unit,
  onOpenAudioOutput: () -> Unit,
  onToggleQueueTab: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val track = playbackState.currentTrack
  val invertedIcon = if (isDarkTheme) Color(0xFF141824) else Color.White
  val infoTextShadow =
    if (isImmersiveOverBlur && isDarkTheme) {
      Shadow(color = Color.Black.copy(alpha = 0.34f), blurRadius = 10f)
    } else {
      null
    }

  Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
    if (showInfoBar) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = track?.title ?: s.selectTrackTitle,
            color = fg,
            style =
              MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                shadow = infoTextShadow,
              ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(Modifier.height(2.dp))
          Text(
            text = track?.let { if (it.album.isNotBlank()) "${it.artist} — ${it.album}" else it.artist } ?: "AuraMusic",
            color = subFg,
            style =
              MaterialTheme.typography.bodyMedium.copy(
                fontSize = 16.sp,
                shadow = infoTextShadow,
              ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (track != null) {
          Spacer(Modifier.width(4.dp))
          AppleLiquidCircleChip(
            onClick = onToggleFavorite,
            bgColor = if (isCurrentTrackFavorite) fg else liquidCircleBg,
            borderColor = if (isCurrentTrackFavorite) Color.Transparent else liquidCircleBorder,
            contentDescription = s.favoriteLabel,
            modifier = Modifier.testTag("cover_favorite_btn"),
          ) {
            Icon(
              imageVector = if (isCurrentTrackFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
              contentDescription = null,
              tint = if (isCurrentTrackFavorite) invertedIcon else fg,
              modifier = Modifier.size(19.dp),
            )
          }
          AppleLiquidCircleChip(
            onClick = onOpenMorePopover,
            bgColor = liquidCircleBg,
            borderColor = liquidCircleBorder,
            contentDescription = s.moreOptionsTitle,
            modifier = Modifier.testTag("now_playing_more_btn"),
          ) {
            Icon(
              imageVector = Icons.Rounded.MoreHoriz,
              contentDescription = null,
              tint = fg,
              modifier = Modifier.size(21.dp),
            )
          }
        }
      }
      Spacer(Modifier.height(10.dp))
    }

    // Isolated 60fps Scrubber + Time Row + Center Codec/Quality Pill
    NowPlayingScrubberSection(
      durationMs = playbackState.durationMs,
      initialPositionMs = playbackState.positionMs,
      isPlaying = playbackState.isPlaying,
      positionProvider = positionProvider,
      microLabel = playbackState.autoMixState.statusLabel ?: playbackState.audioQuality.localizedTitle(s),
      fg = fg,
      subFg = subFg,
      onOpenAudioOutput = onOpenAudioOutput,
      onSeekToMs = onSeekToMs,
    )

    Spacer(Modifier.height(16.dp))

    // Strict 3-Button Transport Controls (`FastRewind | Play/Pause | FastForward`)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      AppleTransportButton(
        icon = Icons.Rounded.FastRewind,
        contentDescription = "Previous",
        tint = fg,
        iconSize = 42.dp,
        buttonSize = 64.dp,
        testTag = "now_playing_prev",
        onClick = onSkipPrevious,
      )

      ApplePlayPauseButton(
        isPlaying = playbackState.isPlaying,
        tint = fg,
        testTag = "now_playing_play_pause",
        onClick = onTogglePlayPause,
      )

      AppleTransportButton(
        icon = Icons.Rounded.FastForward,
        contentDescription = "Next",
        tint = fg,
        iconSize = 42.dp,
        buttonSize = 64.dp,
        testTag = "now_playing_next",
        onClick = onSkipNext,
      )
    }

    Spacer(Modifier.height(18.dp))

    // Strict 3-Button Bottom Utility Dock (`Lyrics | AirPlay / Audio Output | Queue`)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BottomUtilityIconButton(
        active = currentTab == NowPlayingTab.LYRICS,
        activeBg = fg,
        activeTint = invertedIcon,
        inactiveTint = fg.copy(alpha = 0.72f),
        testTag = "tab_lyrics",
        onClick = onToggleLyricsTab,
      ) { tint ->
        Icon(Icons.Rounded.Lyrics, contentDescription = s.lyricsTabLabel, tint = tint, modifier = Modifier.size(22.dp))
      }

      BottomUtilityIconButton(
        active = false,
        activeBg = accent.copy(alpha = 0.24f),
        activeTint = accent,
        inactiveTint = fg.copy(alpha = 0.72f),
        testTag = "now_playing_audio_path_btn",
        onClick = onOpenAudioOutput,
      ) { tint ->
        Icon(Icons.Rounded.SpeakerGroup, contentDescription = s.airPlayOutputTitle, tint = tint, modifier = Modifier.size(22.dp))
      }

      BottomUtilityIconButton(
        active = currentTab == NowPlayingTab.QUEUE,
        activeBg = fg,
        activeTint = invertedIcon,
        inactiveTint = fg.copy(alpha = 0.72f),
        testTag = "tab_queue",
        onClick = onToggleQueueTab,
      ) { tint ->
        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = s.queueTabLabel, tint = tint, modifier = Modifier.size(22.dp))
      }
    }
  }
}

@Composable
private fun NowPlayingScrubberSection(
  durationMs: Long,
  initialPositionMs: Long,
  isPlaying: Boolean,
  positionProvider: () -> Long,
  microLabel: String,
  fg: Color,
  subFg: Color,
  onOpenAudioOutput: () -> Unit,
  onSeekToMs: (Long) -> Unit,
) {
  val dur = durationMs.coerceAtLeast(1L)
  val currentPositionProvider by rememberUpdatedState(positionProvider)
  var livePosMs by remember { mutableLongStateOf(initialPositionMs) }
  var isDragging by remember { mutableStateOf(false) }
  var dragRatio by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(initialPositionMs) {
    if (!isPlaying || !isDragging) {
      livePosMs = initialPositionMs
    }
  }

  LaunchedEffect(isPlaying) {
    if (isPlaying) {
      while (true) {
        withFrameNanos {
          if (!isDragging) {
            livePosMs = currentPositionProvider()
          }
        }
      }
    }
  }

  val displayedMs = if (isDragging) (dragRatio * dur).toLong() else livePosMs.coerceIn(0L, dur)
  val prog = (displayedMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
  val remainingMs = (dur - displayedMs).coerceAtLeast(0L)

  Column(modifier = Modifier.fillMaxWidth()) {
    GelProgressSlider(
      progress = prog,
      onSeek = { ratio ->
        val target = (ratio * dur).toLong()
        livePosMs = target
        onSeekToMs(target)
      },
      activeColor = fg.copy(alpha = 0.90f),
      trackColor = fg.copy(alpha = 0.22f),
      onDraggingChanged = { dragging, ratio ->
        isDragging = dragging
        dragRatio = ratio
      },
    )

    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = formatDurationMs(displayedMs),
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"),
        color = subFg,
      )
      Row(
        modifier =
          Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(fg.copy(alpha = 0.14f))
            .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onOpenAudioOutput)
            .padding(horizontal = 9.dp, vertical = 3.dp)
            .testTag("now_playing_quality_micro_label"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.GraphicEq,
          contentDescription = null,
          tint = fg.copy(alpha = 0.68f),
          modifier = Modifier.size(12.dp),
        )
        Text(
          text = microLabel,
          color = fg.copy(alpha = 0.78f),
          fontSize = 10.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = "-${formatDurationMs(remainingMs)}",
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        color = subFg,
      )
    }
  }
}

@Composable
private fun AppleLiquidCircleChip(
  onClick: () -> Unit,
  bgColor: Color,
  borderColor: Color,
  contentDescription: String,
  modifier: Modifier = Modifier,
  circleSize: Dp = 34.dp,
  content: @Composable () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.90f else 1f,
    animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
    label = "chipScale",
  )
  Box(
    modifier =
      modifier
        .size(48.dp)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClickLabel = contentDescription,
          onClick = onClick,
        ),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .size(circleSize)
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
          }
          .clip(CircleShape)
          .background(bgColor)
          .border(0.75.dp, borderColor, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      content()
    }
  }
}

@Composable
private fun AppleTransportButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  tint: Color,
  iconSize: Dp,
  buttonSize: Dp,
  testTag: String,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val haptic = LocalHapticFeedback.current
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.84f else 1f,
    animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
    label = "transportScale",
  )

  Box(
    modifier =
      Modifier
        .size(buttonSize)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(CircleShape)
        .background(if (pressed) tint.copy(alpha = 0.14f) else Color.Transparent)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
        )
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = tint,
      modifier = Modifier.size(iconSize),
    )
  }
}

@Composable
private fun ApplePlayPauseButton(
  isPlaying: Boolean,
  tint: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val haptic = LocalHapticFeedback.current
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.84f else 1f,
    animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
    label = "playPauseScale",
  )

  Box(
    modifier =
      Modifier
        .size(74.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(CircleShape)
        .background(if (pressed) tint.copy(alpha = 0.16f) else Color.Transparent)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
        )
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    AnimatedContent(
      targetState = isPlaying,
      transitionSpec = { fadeIn(spring()) togetherWith fadeOut(spring()) },
      label = "playPauseIcon",
    ) { playing ->
      Icon(
        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = if (playing) "Pause" else "Play",
        tint = tint,
        modifier = Modifier.size(54.dp),
      )
    }
  }
}

@Composable
private fun BottomUtilityIconButton(
  active: Boolean,
  activeBg: Color,
  activeTint: Color,
  inactiveTint: Color,
  testTag: String,
  onClick: () -> Unit,
  iconContent: @Composable (Color) -> Unit,
) {
  Box(
    modifier =
      Modifier
        .size(48.dp)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          role = Role.Button,
          onClick = onClick,
        )
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(if (active) activeBg else Color.Transparent),
      contentAlignment = Alignment.Center,
    ) {
      iconContent(if (active) activeTint else inactiveTint)
    }
  }
}

private fun formatDurationMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}
