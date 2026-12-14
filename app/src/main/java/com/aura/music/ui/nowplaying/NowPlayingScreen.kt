package com.aura.music.ui.nowplaying

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Lyrics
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
 * - Strict 3-section locked viewport (`fillMaxSize()`, no page scroll):
 *   1. Fixed top centered pill grabber (swipe-down or tap to dismiss)
 *   2. Center stage (`weight(1f)`) smoothly crossfading between Cover Art / AMLL Lyrics / Queue
 *      (Landscape/wide `>= 900.dp` switches to 2-column layout: Left = Cover + Deck, Right = AMLL Lyrics)
 *   3. Fixed lower deck: Info bar (Title/Artist + ONLY Favorite Star & `•••` button) ->
 *      Isolated 60fps elastic scrubber + elapsed/`-remaining` + plain centered micro-label ->
 *      3 transport buttons (Prev | Play/Pause | Next) -> System volume row ->
 *      Strictly 3 bottom utility buttons (`Lyrics | AirPlay / Audio Output | Queue`)
 * - Anchored Liquid Glass floating popover for `•••` (Quality, Speed, EQ, Sleep Timer, Lyrics & AI Translate, Track Actions)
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
) {
  val s = LocalAuraStrings.current
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current

  var currentTab by remember { mutableStateOf(NowPlayingTab.COVER) }
  var showMoreMenuSheet by remember { mutableStateOf(false) }
  var showSignalPathSheet by remember { mutableStateOf(false) }
  var showManualSearchSheet by remember { mutableStateOf(false) }
  var showSleepTimerSheet by remember { mutableStateOf(false) }
  var showAddToPlaylistSheet by remember { mutableStateOf(false) }
  var showOffsetControls by remember { mutableStateOf(false) }
  var shareLines by remember { mutableStateOf<List<LyricLine>?>(null) }

  BackHandler(enabled = showMoreMenuSheet) {
    showMoreMenuSheet = false
  }

  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  val animatedDragY by animateFloatAsState(
    targetValue = dragOffsetY,
    animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
    label = "nowPlayingDrag",
  )

  // Live Android STREAM_MUSIC Volume Sync
  val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
  val maxVolume = remember(audioManager) { (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1) }
  var volumeFraction by remember {
    val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8
    mutableFloatStateOf((cur.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f))
  }

  DisposableEffect(context, audioManager, maxVolume) {
    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
          if (intent?.action == "android.media.VOLUME_CHANGED_ACTION") {
            val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: return
            volumeFraction = (cur.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
          }
        }
      }
    val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
      } else {
        context.registerReceiver(receiver, filter)
      }
    }
    onDispose {
      runCatching { context.unregisterReceiver(receiver) }
    }
  }

  val track = playbackState.currentTrack
  val fg = if (isDarkTheme) Color.White else Color(0xFF10131C)
  val subFg = fg.copy(alpha = 0.68f)
  val accent = MaterialTheme.colorScheme.primary
  val liquidCircleBg = fg.copy(alpha = if (isDarkTheme) 0.16f else 0.09f)
  val liquidCircleBorder = Color.White.copy(alpha = if (isDarkTheme) 0.24f else 0.48f)
  val energyForMesh = if (lyricConfig.backgroundBreathingSync && playbackState.isPlaying) playbackState.audioEnergy else 0.1f

  val fadeBottomBg: Color =
    if (isDarkTheme) {
      lerp(Color(0xFF0A0D18), meshPalette.secondary, 0.28f).copy(alpha = 0.96f)
    } else {
      lerp(Color(0xFFF3F6FC), meshPalette.tertiary, 0.14f)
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
        val effectiveCoverMode = if (isWideLandscape) true else currentTab == NowPlayingTab.COVER
        val isImmersiveCover = !isWideLandscape && effectiveCoverMode && coverStyle == HalcyonCoverStyle.IMMERSIVE_LARGE

        // iOS 27 Full-Bleed Immersive Animated Cover Layer (Edge-to-Edge behind top bar, melting downward)
        if (isImmersiveCover) {
          val artHeight = (maxHeight * 0.56f).coerceAtLeast(260.dp)
          val artScale by
            animateFloatAsState(
              targetValue = if (playbackState.isPlaying) 1.0f else 0.96f,
              animationSpec = spring(dampingRatio = 0.72f, stiffness = 280f),
              label = "immersiveScale",
            )
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(artHeight)
                .align(Alignment.TopCenter)
                .graphicsLayer {
                  scaleX = artScale
                  scaleY = artScale
                },
          ) {
            AnimatedAlbumArtwork(
              staticCoverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
              animatedCoverPath = activeAlbum?.animatedCoverPath,
              animatedCoverUrl = activeAlbum?.animatedCoverUrl,
              isPlaying = playbackState.isPlaying,
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .height(72.dp)
                  .align(Alignment.TopCenter)
                  .background(
                    Brush.verticalGradient(
                      listOf(Color.Black.copy(alpha = 0.36f), Color.Transparent)
                    )
                  ),
            )
            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .height(artHeight * 0.42f)
                  .align(Alignment.BottomCenter)
                  .background(
                    Brush.verticalGradient(
                      listOf(
                        Color.Transparent,
                        fadeBottomBg.copy(alpha = 0.52f),
                        fadeBottomBg.copy(alpha = 0.92f),
                        fadeBottomBg,
                      )
                    )
                  ),
            )
          }
        }

        if (isWideLandscape) {
          // Responsive Wide / Tablet / Landscape 2-Column Layout: Left = Cover + Controls, Right = Fullscreen AMLL Lyrics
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
                  targetState = if (currentTab == NowPlayingTab.QUEUE) NowPlayingTab.QUEUE else NowPlayingTab.COVER,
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
                currentTab = currentTab,
                fg = fg,
                subFg = subFg,
                accent = accent,
                liquidCircleBg = liquidCircleBg,
                liquidCircleBorder = liquidCircleBorder,
                isDarkTheme = isDarkTheme,
                volumeFraction = volumeFraction,
                onVolumeChange = { frac ->
                  volumeFraction = frac
                  val targetStep = (frac * maxVolume).roundToInt().coerceIn(0, maxVolume)
                  runCatching {
                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                  }
                },
                onToggleFavorite = { track?.id?.let(onToggleFavorite) },
                onOpenMorePopover = { showMoreMenuSheet = true },
                onSeekToMs = onSeekToMs,
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onToggleLyricsTab = {
                  currentTab = if (currentTab == NowPlayingTab.LYRICS) NowPlayingTab.COVER else NowPlayingTab.LYRICS
                },
                onOpenAudioOutput = { showSignalPathSheet = true },
                onToggleQueueTab = {
                  currentTab = if (currentTab == NowPlayingTab.QUEUE) NowPlayingTab.COVER else NowPlayingTab.QUEUE
                },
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
                onAdjustOffsetMs = onAdjustLyricOffset,
                onResetOffsetMs = onResetLyricOffset,
                onFetchWithLyrico = onFetchLyricsWithLyrico,
                onManualSearchLyrics = { showManualSearchSheet = true },
                onShareSelectedLyrics = { lines -> shareLines = lines },
                labels = lyricsLabels,
                showOffsetControlsExternal = showOffsetControls,
                onToggleOffsetControlsExternal = { showOffsetControls = !showOffsetControls },
                positionProvider = positionProvider,
                isPlaying = playbackState.isPlaying,
              )
            }
          }
        } else {
          // Handheld Portrait 1:1 Apple Music Locked 3-Section Viewport
          Column(
            modifier =
              Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .widthIn(max = 540.dp)
                .align(Alignment.Center),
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

            // Sticky 40dp Mini Header in Lyrics / Queue Mode
            AnimatedVisibility(visible = currentTab != NowPlayingTab.COVER && track != null) {
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                TrackArtworkBox(
                  coverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
                  modifier =
                    Modifier
                      .size(40.dp)
                      .shadow(8.dp, RoundedCornerShape(8.dp))
                      .clip(RoundedCornerShape(8.dp))
                      .gelPress { currentTab = NowPlayingTab.COVER },
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = track?.title.orEmpty(),
                    color = fg,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = track?.artist.orEmpty(),
                    color = subFg,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                AppleLiquidCircleChip(
                  onClick = { track?.id?.let(onToggleFavorite) },
                  bgColor = liquidCircleBg,
                  borderColor = liquidCircleBorder,
                  contentDescription = s.favoriteLabel,
                  modifier = Modifier.testTag("sticky_favorite_btn"),
                ) {
                  Icon(
                    imageVector = if (isCurrentTrackFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = null,
                    tint = if (isCurrentTrackFavorite) accent else fg,
                    modifier = Modifier.size(18.dp),
                  )
                }
                Spacer(Modifier.width(6.dp))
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

            // Section 2: Center Stage (`weight(1f)`) with smooth crossfade; inactive layers do not compose or intercept
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
              AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                  (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 16 }) togetherWith
                    (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 16 })
                },
                label = "portraitCenterStage",
              ) { tab ->
                when (tab) {
                  NowPlayingTab.COVER -> {
                    if (!isImmersiveCover) {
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
                    } else {
                      var swipeAccumX by remember { mutableFloatStateOf(0f) }
                      Box(
                        modifier =
                          Modifier
                            .fillMaxSize()
                            .pointerInput(track?.id) {
                              detectVerticalDragGestures(
                                onDragEnd = {
                                  if (dragOffsetY > 200f) {
                                    dragOffsetY = 0f
                                    onDismiss()
                                  } else {
                                    dragOffsetY = 0f
                                  }
                                },
                                onDragCancel = { dragOffsetY = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                  dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                                },
                              )
                            }
                            .pointerInput(track?.id) {
                              detectHorizontalDragGestures(
                                onDragStart = { swipeAccumX = 0f },
                                onHorizontalDrag = { _, dragAmount -> swipeAccumX += dragAmount },
                                onDragEnd = {
                                  if (swipeAccumX < -120f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSkipNext()
                                  } else if (swipeAccumX > 120f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSkipPrevious()
                                  }
                                  swipeAccumX = 0f
                                },
                              )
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
                      onAdjustOffsetMs = onAdjustLyricOffset,
                      onResetOffsetMs = onResetLyricOffset,
                      onFetchWithLyrico = onFetchLyricsWithLyrico,
                      onManualSearchLyrics = { showManualSearchSheet = true },
                      onShareSelectedLyrics = { lines -> shareLines = lines },
                      labels = lyricsLabels,
                      showOffsetControlsExternal = showOffsetControls,
                      onToggleOffsetControlsExternal = { showOffsetControls = !showOffsetControls },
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

            // Section 3: Fixed Lower Control Deck
            LowerControlDeck(
              playbackState = playbackState,
              positionProvider = positionProvider,
              isCurrentTrackFavorite = isCurrentTrackFavorite,
              showInfoBar = currentTab == NowPlayingTab.COVER,
              currentTab = currentTab,
              fg = fg,
              subFg = subFg,
              accent = accent,
              liquidCircleBg = liquidCircleBg,
              liquidCircleBorder = liquidCircleBorder,
              isDarkTheme = isDarkTheme,
              volumeFraction = volumeFraction,
              onVolumeChange = { frac ->
                volumeFraction = frac
                val targetStep = (frac * maxVolume).roundToInt().coerceIn(0, maxVolume)
                runCatching {
                  audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                }
              },
              onToggleFavorite = { track?.id?.let(onToggleFavorite) },
              onOpenMorePopover = { showMoreMenuSheet = true },
              onSeekToMs = onSeekToMs,
              onSkipPrevious = onSkipPrevious,
              onTogglePlayPause = onTogglePlayPause,
              onSkipNext = onSkipNext,
              onToggleLyricsTab = {
                currentTab = if (currentTab == NowPlayingTab.LYRICS) NowPlayingTab.COVER else NowPlayingTab.LYRICS
              },
              onOpenAudioOutput = { showSignalPathSheet = true },
              onToggleQueueTab = {
                currentTab = if (currentTab == NowPlayingTab.QUEUE) NowPlayingTab.COVER else NowPlayingTab.QUEUE
              },
            )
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
          currentTab = NowPlayingTab.LYRICS
          onTranslateOrToggleLyrics()
        },
        onToggleCoverStyle = onToggleCoverStyle,
        onOpenManualLyricSearch = { showManualSearchSheet = true },
        onOpenLyricOffset = {
          currentTab = NowPlayingTab.LYRICS
          showOffsetControls = true
        },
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
        .height(34.dp)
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
          .background(if (isImmersive) Color.White.copy(alpha = 0.62f) else fg.copy(alpha = 0.32f)),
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
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onDragDelta: (Float) -> Unit,
  onDragFinish: () -> Unit,
) {
  var swipeAccumX by remember { mutableFloatStateOf(0f) }
  Box(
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
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 290f),
        label = "amCoverScale",
      )
    val shadowElev by
      animateDpAsState(
        targetValue = if (isPlaying) 28.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 280f),
        label = "amCoverShadow",
      )

    Box(
      modifier =
        Modifier
          .fillMaxWidth((0.90f * artScale).coerceIn(0.45f, 1f))
          .aspectRatio(1f)
          .shadow(
            elevation = shadowElev,
            shape = RoundedCornerShape(14.dp),
            ambientColor = primaryShadowColor,
            spotColor = primaryShadowColor,
          )
          .clip(RoundedCornerShape(14.dp)),
    ) {
      AnimatedAlbumArtwork(
        staticCoverPath = staticCoverPath,
        animatedCoverPath = animatedCoverPath,
        animatedCoverUrl = animatedCoverUrl,
        isPlaying = isPlaying,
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
  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = s.playingNextHeader,
        color = fg,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppleLiquidCircleChip(
          onClick = onToggleShuffle,
          bgColor = if (playbackState.isShuffleEnabled) accent.copy(alpha = 0.28f) else liquidCircleBg,
          borderColor = liquidCircleBorder,
          contentDescription = s.shuffleLabel,
          modifier = Modifier.testTag("now_playing_shuffle"),
        ) {
          Icon(
            Icons.Rounded.Shuffle,
            contentDescription = null,
            tint = if (playbackState.isShuffleEnabled) accent else fg,
            modifier = Modifier.size(18.dp),
          )
        }
        AppleLiquidCircleChip(
          onClick = onCycleRepeatMode,
          bgColor = if (playbackState.repeatMode != RepeatMode.OFF) accent.copy(alpha = 0.28f) else liquidCircleBg,
          borderColor = liquidCircleBorder,
          contentDescription = s.repeatLabel,
          modifier = Modifier.testTag("now_playing_repeat"),
        ) {
          Icon(
            imageVector = if (playbackState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            contentDescription = null,
            tint = if (playbackState.repeatMode != RepeatMode.OFF) accent else fg,
            modifier = Modifier.size(18.dp),
          )
        }
        AppleLiquidCircleChip(
          onClick = onCycleTransitionMode,
          bgColor = if (playbackState.transitionMode == TransitionMode.AUTO_MIX) accent.copy(alpha = 0.28f) else liquidCircleBg,
          borderColor = liquidCircleBorder,
          contentDescription = s.transitionModeMenu,
          modifier = Modifier.testTag("now_playing_transition_toggle"),
        ) {
          Icon(
            Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = if (playbackState.transitionMode == TransitionMode.AUTO_MIX) accent else fg,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(vertical = 4.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      itemsIndexed(playbackState.queue) { idx, qTrack ->
        val isCur = idx == playbackState.currentIndex
        val qTint =
          if (isCur) accent.copy(alpha = 0.28f)
          else if (isDarkTheme) Color(0x661A1E2B) else Color(0xB8FFFFFF)
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .liquidGlass(
                style = LiquidGlassStyle(cornerRadius = 14.dp, tintColor = qTint, isDarkBehind = isDarkTheme)
              )
              .gelPress { onPlayQueueIndex(idx) }
              .padding(10.dp),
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
              color = if (isCur) accent else fg,
              fontWeight = FontWeight.SemiBold,
              fontSize = 14.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              qTrack.artist,
              color = subFg,
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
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
  currentTab: NowPlayingTab,
  fg: Color,
  subFg: Color,
  accent: Color,
  liquidCircleBg: Color,
  liquidCircleBorder: Color,
  isDarkTheme: Boolean,
  volumeFraction: Float,
  onVolumeChange: (Float) -> Unit,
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

  Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
    if (showInfoBar) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = track?.title ?: s.selectTrackTitle,
            color = fg,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(Modifier.height(2.dp))
          Text(
            text = track?.let { if (it.album.isNotBlank()) "${it.artist} — ${it.album}" else it.artist } ?: "AuraMusic",
            color = subFg,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (track != null) {
          Spacer(Modifier.width(8.dp))
          AppleLiquidCircleChip(
            onClick = onToggleFavorite,
            bgColor = liquidCircleBg,
            borderColor = liquidCircleBorder,
            contentDescription = s.favoriteLabel,
            modifier = Modifier.testTag("cover_favorite_btn"),
          ) {
            Icon(
              imageVector = if (isCurrentTrackFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
              contentDescription = null,
              tint = if (isCurrentTrackFavorite) accent else fg,
              modifier = Modifier.size(19.dp),
            )
          }
          Spacer(Modifier.width(2.dp))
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
      Spacer(Modifier.height(6.dp))
    }

    // Isolated 60fps Scrubber + Time Row (outer NowPlayingScreen never recomposes at 60Hz)
    NowPlayingScrubberSection(
      durationMs = playbackState.durationMs,
      initialPositionMs = playbackState.positionMs,
      isPlaying = playbackState.isPlaying,
      positionProvider = positionProvider,
      microLabel = playbackState.autoMixState.statusLabel ?: playbackState.audioQuality.localizedTitle(s),
      fg = fg,
      subFg = subFg,
      onSeekToMs = onSeekToMs,
    )

    Spacer(Modifier.height(10.dp))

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

    Spacer(Modifier.height(10.dp))

    // 1:1 Apple Music System Volume Row
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.VolumeDown,
        contentDescription = null,
        tint = fg.copy(alpha = 0.56f),
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(10.dp))
      AppleVolumeSlider(
        volumeFraction = volumeFraction,
        activeColor = fg.copy(alpha = 0.82f),
        trackColor = fg.copy(alpha = 0.22f),
        modifier = Modifier.weight(1f),
        onVolumeChange = onVolumeChange,
      )
      Spacer(Modifier.width(10.dp))
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
        contentDescription = null,
        tint = fg.copy(alpha = 0.56f),
        modifier = Modifier.size(18.dp),
      )
    }

    Spacer(Modifier.height(10.dp))

    // Strict 3-Button Bottom Utility Dock (`Lyrics | AirPlay / Audio Output | Queue`)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BottomUtilityIconButton(
        active = currentTab == NowPlayingTab.LYRICS,
        activeBg = fg,
        activeTint = if (isDarkTheme) Color.Black else Color.White,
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
        activeTint = if (isDarkTheme) Color.Black else Color.White,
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
  onSeekToMs: (Long) -> Unit,
) {
  val dur = durationMs.coerceAtLeast(1L)
  var livePosMs by remember { mutableLongStateOf(initialPositionMs) }
  var isDragging by remember { mutableStateOf(false) }
  var dragRatio by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(initialPositionMs) {
    if (!isPlaying || !isDragging) {
      livePosMs = initialPositionMs
    }
  }

  LaunchedEffect(isPlaying, positionProvider) {
    if (isPlaying) {
      while (true) {
        withFrameNanos {
          if (!isDragging) {
            livePosMs = positionProvider()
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
      activeColor = fg.copy(alpha = 0.85f),
      trackColor = fg.copy(alpha = 0.22f),
      onDraggingChanged = { dragging, ratio ->
        isDragging = dragging
        dragRatio = ratio
      },
    )

    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 1.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = formatDurationMs(displayedMs),
        style = MaterialTheme.typography.labelMedium,
        color = subFg,
      )
      Text(
        text = microLabel,
        color = fg.copy(alpha = 0.58f),
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 8.dp).testTag("now_playing_quality_micro_label"),
      )
      Text(
        text = "-${formatDurationMs(remainingMs)}",
        style = MaterialTheme.typography.labelMedium,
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
          .size(32.dp)
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
          }
          .clip(CircleShape)
          .background(bgColor)
          .border(0.6.dp, borderColor, CircleShape),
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
  iconSize: androidx.compose.ui.unit.Dp,
  buttonSize: androidx.compose.ui.unit.Dp,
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
private fun AppleVolumeSlider(
  volumeFraction: Float,
  activeColor: Color,
  trackColor: Color,
  modifier: Modifier = Modifier,
  onVolumeChange: (Float) -> Unit,
) {
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(volumeFraction) }
  val displayed = if (isDragging) dragFraction else volumeFraction.coerceIn(0f, 1f)
  val haptic = LocalHapticFeedback.current

  val trackHeight by animateDpAsState(
    targetValue = if (isDragging) 9.dp else 4.dp,
    animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
    label = "volumeTrackH",
  )

  Box(
    modifier =
      modifier
        .height(34.dp)
        .pointerInput(Unit) {
          detectTapGestures { offset ->
            val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onVolumeChange(ratio)
          }
        }
        .pointerInput(Unit) {
          detectHorizontalDragGestures(
            onDragStart = { offset ->
              isDragging = true
              dragFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
              onVolumeChange(dragFraction)
            },
            onHorizontalDrag = { change, _ ->
              change.consume()
              dragFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
              onVolumeChange(dragFraction)
            },
            onDragEnd = { isDragging = false },
            onDragCancel = { isDragging = false },
          )
        }
        .testTag("apple_volume_slider"),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxWidth().height(trackHeight.coerceAtLeast(2.dp))) {
      val radius = CornerRadius(size.height / 2f, size.height / 2f)
      drawRoundRect(color = trackColor, cornerRadius = radius)
      val activeW = (size.width * displayed).coerceAtLeast(0f)
      if (activeW > 0.5f) {
        drawRoundRect(
          color = activeColor,
          size = Size(activeW.coerceAtMost(size.width), size.height),
          cornerRadius = radius,
        )
      }
      if (isDragging) {
        drawCircle(
          color = Color.White,
          radius = size.height * 0.72f,
          center = Offset(activeW.coerceIn(size.height * 0.5f, size.width - size.height * 0.5f), size.height / 2f),
        )
      }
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
        .clip(RoundedCornerShape(14.dp))
        .background(if (active) activeBg else Color.Transparent)
        .clickable(role = Role.Button, onClick = onClick)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    iconContent(if (active) activeTint else inactiveTint)
  }
}

private fun formatDurationMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}
