package com.aura.music.ui.nowplaying

import com.aura.music.ui.theme.auraPalette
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.aura.liquidglass.LocalLiquidBackdrop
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
import com.aura.music.data.AnimationQualityTier
import com.aura.music.data.HalcyonCoverStyle
import com.aura.music.data.PlaylistEntity
import com.aura.music.data.rememberResolvedAnimationQuality
import com.aura.music.ui.components.transitionCover
import com.aura.music.ui.components.AnimatedAlbumArtwork
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedTitle
import com.aura.plugin.InstalledLyricoPlugin
import com.aura.plugin.PluginCandidateMatch
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.roundToInt

enum class NowPlayingTab { COVER, LYRICS, QUEUE }

/**
 * Now Playing uses a separate backdrop for the foreground controls.
 * - Isolated `playerBackdrop = rememberLayerBackdrop()` captures the cover-derived aurora mesh + full-bleed hero
 *   so every foreground frosted control (Star, `•••`, `Master` badge, Lyrics floating buttons, `•••` popover)
 *   refracts real pixels underneath (with crisp frosted fallback on Android < 13 / Robolectric).
 * - Cover View: supports both Full-Bleed Immersive optical melt (`IMMERSIVE_LARGE`) & Halcyon dynamic 1:1 square
 *   with play-zoom / pause-shrink + diffuse primary shadow (`ROUNDED_SQUARE`).
 * - Lyrics View: ultra-clean 60fps AMLL/Shiny/Halcyon canvas + floating bottom-left Translate & bottom-right Mic squircles.
 * - Queue View: sticky mini header + `"Playing Next / i / N"` + glass Transition/Shuffle/Repeat + highlighted current row.
 * - Lower Deck: elastic scrubber + elapsed / centered frosted `Master` pill / remaining -> 3 transport buttons ->
 *   strictly 3 bottom utility icons (`Lyrics | AirPlay | Queue`).
 */
@Composable
fun NowPlayingScreen(
  playbackState: PlayerPlaybackState,
  activeAlbum: AlbumEntity?,
  artworkChoice: String? = null,
  reducedEffects: Boolean = false,
  findArtwork: suspend (AlbumEntity) -> List<Pair<String,String>> = { emptyList() },
  chooseArtwork: (String,String?) -> Unit = { _,_ -> },
  activeLyrics: ParsedLyrics?,
  lyricsLoading: Boolean = false,
  lyricLocked: Boolean = false,
  preview: Pair<PluginCandidateMatch, ParsedLyrics>? = null,
  onRestoreLyrics: () -> Unit = {},
  previewDocument:(suspend (Uri)->ParsedLyrics?)? = null,
  saveDocument:((String,ParsedLyrics)->Unit)? = null,
  trackOffsetMs: Long,
  isCurrentTrackFavorite: Boolean,
  isTranslatingLyrics: Boolean,
  coverStyle: HalcyonCoverStyle,
  lyricConfig: LyricCustomizationConfig,
  meshPalette: AlbumMeshPalette,
  isDarkTheme: Boolean,
  plugins: List<InstalledLyricoPlugin>,
  manualSearchResults: List<PluginCandidateMatch>,
  manualSearchError: String? = null,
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
  animationQualityTier: AnimationQualityTier = AnimationQualityTier.AUTO,
  onOpenCommentsChat: (() -> Unit)? = null,
) {
  val s = LocalAuraStrings.current
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val animQuality = rememberResolvedAnimationQuality(animationQualityTier)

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
  var showManualSearchSheet by remember(playbackState.currentTrack?.id) { mutableStateOf(false) }
  var showSleepTimerSheet by remember { mutableStateOf(false) }
  var showAddToPlaylistSheet by remember { mutableStateOf(false) }
  var shareLines by remember { mutableStateOf<List<LyricLine>?>(null) }
  var lyricSeekSerial by remember { mutableIntStateOf(0) }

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
  val fg = auraPalette(isDarkTheme).ink
  val subFg = fg.copy(alpha = 0.68f)
  val accent = MaterialTheme.colorScheme.primary
  val liquidCircleTint = auraPalette(isDarkTheme).surface
  val liquidCircleRim = Color.White.copy(alpha = if (isDarkTheme) 0.30f else 0.72f)
  val energyForMesh = if (lyricConfig.backgroundBreathingSync && playbackState.isPlaying) playbackState.audioEnergy else 0.08f

  val lyricSourceSummary =
    remember(activeLyrics?.rawFormat, activeLyrics?.sourceType, s) {
      activeLyrics?.let { lyr ->
        "${lyr.rawFormat} · ${lyr.sourceType.localizedTitle(s)}"
      }
    }

  val lyricsLabels =
    remember(s, activeLyrics?.sourceType,lyricsLoading) {
      LyricsUiLabels(
        noLyricsTitle = if(lyricsLoading) s.lyricLoading else s.noLyricsTitle,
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

  var chooser by remember(activeAlbum?.albumKey) { mutableStateOf(false) }
  if (chooser && activeAlbum != null) ArtworkChooser(activeAlbum, findArtwork, reducedEffects || !playbackState.isPlaying, { choice ->
    chooseArtwork(activeAlbum.albumKey, choice); chooser = false
  }, { chooser = false })
  val animatedPath = activeAlbum?.animatedCoverPath.takeIf { !reducedEffects && artworkChoice == null }
  val animatedUrl = (artworkChoice ?: activeAlbum?.animatedCoverUrl).takeIf { !reducedEffects && it != "static" }
  val playerBackdrop = rememberLayerBackdrop()

  var lastInteractionTime by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
  var touching by remember { mutableStateOf(false) }
  var focused by remember { mutableStateOf(false) }
  val overlay = chooser || shareLines != null || showMoreMenuSheet || showManualSearchSheet || showSignalPathSheet || showSleepTimerSheet || showAddToPlaylistSheet
  val idle = lyricConfig.immersiveIdleSeconds.takeIf { it in listOf(0,5,10,20) } ?: 10
  LaunchedEffect(activeTab, idle, overlay, touching, lastInteractionTime) {
    focused = false
    if (activeTab == NowPlayingTab.LYRICS && idle > 0 && !overlay && !touching) {
      kotlinx.coroutines.delay(idle * 1000L)
      focused = true
    }
  }
  ImmersiveBars(focused && lyricConfig.immersiveSystemBars)
  BoxWithConstraints(
    modifier =
      Modifier
        .fillMaxSize()
        .pointerInput(Unit) {
          try { awaitPointerEventScope { while (true) {
            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            val down = event.changes.any { it.pressed }
            if (touching != down) {
              touching = down
              if (!down) lastInteractionTime = android.os.SystemClock.elapsedRealtime()
              focused = false
            }
          } } } finally { touching = false }
        }
        .offset { IntOffset(0, animatedDragY.roundToInt()) },
  ) {
    val isWideLandscape = maxWidth >= 900.dp || (maxWidth >= 600.dp && maxWidth > maxHeight)
    val compactLandscape = isWideLandscape && maxHeight < 540.dp
    val effectiveCoverMode = if (isWideLandscape) true else activeTab == NowPlayingTab.COVER
    val isImmersiveCover = !isWideLandscape && effectiveCoverMode && coverStyle == HalcyonCoverStyle.IMMERSIVE_LARGE

    // Layer A: Sampled background (aurora mesh + immersive full-bleed cover blur extension)
    Box(
      modifier = Modifier.fillMaxSize().layerBackdrop(playerBackdrop),
    ) {
      MeshGradientBackground(
        palette = meshPalette,
        audioEnergy = energyForMesh,
        isDarkTheme = isDarkTheme,
        isPlaying = playbackState.isPlaying,
        isVisible = true,
        targetFps = minOf(animQuality.targetFps,lyricConfig.fluidFps),
        flowSpeed = lyricConfig.flowSpeed,
        shaderResolutionScale = animQuality.shaderResolutionScale * lyricConfig.renderScale.coerceIn(.5f,1f),
        staticGradientFallbackOnly = reducedEffects || lyricConfig.staticMode || animQuality.staticGradientFallbackOnly,
        modifier = Modifier.fillMaxSize(),
      ) {
        if (isImmersiveCover) {
          ImmersiveBlurredCoverHero(
            trackId = track?.id,
            staticCoverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
            animatedCoverPath = animatedPath.takeUnless { chooser },
            animatedCoverUrl = animatedUrl.takeUnless { chooser },
            isPlaying = playbackState.isPlaying && !chooser,
            isDarkTheme = isDarkTheme,
            bottomEdgeMeshColor = meshPalette.bottomEdge,
            reduced = reducedEffects,
            modifier = Modifier.fillMaxSize().testTag("immersive_blurred_cover_hero"),
          )
        }
      }
    }

    // Layer B: Interactive Liquid Glass foreground controls consuming `playerBackdrop`
    CompositionLocalProvider(LocalLiquidBackdrop provides playerBackdrop) {
      Box(modifier = Modifier.fillMaxSize()) {
        if (isWideLandscape) {
          Row(
            modifier =
              Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
          ) {
            if (!focused) Column(
              modifier = Modifier.weight(0.46f).fillMaxHeight().then(if (compactLandscape) Modifier.verticalScroll(rememberScrollState()) else Modifier),
            ) {
              TopGrabberPill(
                isImmersive = false,
                fg = fg,
                onDismiss = onDismiss,
                onDragDistance = { dragOffsetY = it },
              )

              Box(modifier = Modifier.fillMaxWidth().then(if (compactLandscape) Modifier.height(maxHeight * .48f) else Modifier.weight(1f))) {
                AnimatedContent(
                  targetState = if (activeTab == NowPlayingTab.QUEUE) NowPlayingTab.QUEUE else NowPlayingTab.COVER,
                  transitionSpec = {
                    if (reducedEffects) fadeIn(tween(0)) togetherWith fadeOut(tween(0)) else (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 18 }) togetherWith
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
                      liquidCircleTint = liquidCircleTint,
                      liquidCircleRim = liquidCircleRim,
                      isDarkTheme = isDarkTheme,
                      onToggleShuffle = onToggleShuffle,
                      onCycleRepeatMode = onCycleRepeatMode,
                      onCycleTransitionMode = onCycleTransitionMode,
                      onPlayQueueIndex = onPlayQueueIndex,
                    )
                  } else {
                    FloatingRoundedCoverStage(
                      onTogglePlayback = onTogglePlayPause,
                      onDismiss = onDismiss,
                      trackId = track?.id,
                      staticCoverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
                      animatedCoverPath = animatedPath.takeUnless { chooser },
                      animatedCoverUrl = animatedUrl.takeUnless { chooser },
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
                      onDragDistance = { dragOffsetY = it },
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
                liquidCircleTint = liquidCircleTint,
                liquidCircleRim = liquidCircleRim,
                isDarkTheme = isDarkTheme,
                onToggleFavorite = { track?.id?.let(onToggleFavorite) },
                onOpenMorePopover = { showMoreMenuSheet = true },
                onSeekToMs = { targetMs ->
                  lyricSeekSerial++
                  onSeekToMs(targetMs)
                },
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onToggleLyricsTab = ::handleToggleLyricsTab,
                onOpenAudioOutput = { showSignalPathSheet = true },
                onToggleQueueTab = ::handleToggleQueueTab,
              )
            }

            Column(
              modifier = Modifier.weight(0.54f).fillMaxHeight().padding(top = 12.dp, bottom = 12.dp),
            ) {
              androidx.compose.runtime.key(track?.id) {
                AppleMusicLyricsView(
                  onManualSearchLyrics = { showManualSearchSheet = true },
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
                seekSerial = lyricSeekSerial,
                enableDepthBlur = !reducedEffects && animQuality.enableDepthBlur,
                qualityTierScale = animQuality.qualityTierScale,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                )
              }
              if (!focused) LyricsFloatingOverlayActions(
                activeLyrics = activeLyrics,
                showTranslation = lyricConfig.showTranslation,
                isTranslatingLyrics = isTranslatingLyrics,
                fg = fg,
                liquidCircleTint = liquidCircleTint,
                liquidCircleRim = liquidCircleRim,
                isDarkTheme = isDarkTheme,
                onToggleTranslation = {
                  val hasEmbeddedTranslation = activeLyrics?.lines?.any { !it.translation.isNullOrBlank() } == true
                  if (hasEmbeddedTranslation) {
                    onToggleShowTranslation()
                  } else {
                    onTranslateOrToggleLyrics()
                  }
                },
                onOpenLyricCustomization = onOpenLyricCustomization,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
              )
            }
          }
        } else {
          // Handheld Portrait 1:1 Apple Music Locked Viewport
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
            if (!focused) TopGrabberPill(
              isImmersive = isImmersiveCover,
              fg = fg,
              onDismiss = onDismiss,
              onDragDistance = { dragOffsetY = it },
            )

            // Sticky Mini Header in Lyrics / Queue Mode (1:1 screenshot match: 48dp cover + Title/Artist + Star + •••)
            AnimatedVisibility(visible = !focused && activeTab != NowPlayingTab.COVER && track != null) {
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
                      .size(48.dp)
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
                  tintColor = if (isCurrentTrackFavorite) fg else liquidCircleTint,
                  rimColor = if (isCurrentTrackFavorite) Color.White else liquidCircleRim,
                  isDarkTheme = isDarkTheme && !isCurrentTrackFavorite,
                  contentDescription = s.favoriteLabel,
                  modifier = Modifier.testTag("sticky_favorite_btn"),
                ) {
                  Icon(
                    imageVector = if (isCurrentTrackFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = null,
                    tint = if (isCurrentTrackFavorite) (auraPalette(isDarkTheme).background) else fg,
                    modifier = Modifier.size(19.dp),
                  )
                }
                AppleLiquidCircleChip(
                  onClick = { showMoreMenuSheet = true },
                  tintColor = liquidCircleTint,
                  rimColor = liquidCircleRim,
                  isDarkTheme = isDarkTheme,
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
                  if (reducedEffects) fadeIn(tween(0)) togetherWith fadeOut(tween(0)) else (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 16 }) togetherWith
                    (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 16 })
                },
                label = "portraitCenterStage",
              ) { tab ->
                when (tab) {
                  NowPlayingTab.COVER -> {
                    if (isImmersiveCover) {
                      ImmersiveCoverGestureZone(
                        onTogglePlayback = onTogglePlayPause,
                        onDismiss = onDismiss,
                        trackId = track?.id,
                        onSkipNext = {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onSkipNext()
                        },
                        onSkipPrevious = {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onSkipPrevious()
                        },
                        onDragDistance = { dragOffsetY = it },
                      )
                    } else {
                      FloatingRoundedCoverStage(
                        onTogglePlayback = onTogglePlayPause,
                        onDismiss = onDismiss,
                        trackId = track?.id,
                        staticCoverPath = activeAlbum?.staticCoverPath ?: track?.coverPath,
                        animatedCoverPath = animatedPath.takeUnless { chooser },
                        animatedCoverUrl = animatedUrl.takeUnless { chooser },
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
                        onDragDistance = { dragOffsetY = it },
                      )
                    }
                  }

                  NowPlayingTab.LYRICS -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                      androidx.compose.runtime.key(track?.id) {
                        AppleMusicLyricsView(
                          onManualSearchLyrics = { showManualSearchSheet = true },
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
                        seekSerial = lyricSeekSerial,
                        enableDepthBlur = !reducedEffects && animQuality.enableDepthBlur,
                        qualityTierScale = animQuality.qualityTierScale,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                      }
                      if (!focused) LyricsFloatingOverlayActions(
                        activeLyrics = activeLyrics,
                        showTranslation = lyricConfig.showTranslation,
                        isTranslatingLyrics = isTranslatingLyrics,
                        fg = fg,
                        liquidCircleTint = liquidCircleTint,
                        liquidCircleRim = liquidCircleRim,
                        isDarkTheme = isDarkTheme,
                        onToggleTranslation = {
                          val hasEmbeddedTranslation = activeLyrics?.lines?.any { !it.translation.isNullOrBlank() } == true
                          if (hasEmbeddedTranslation) {
                            onToggleShowTranslation()
                          } else {
                            onTranslateOrToggleLyrics()
                          }
                        },
                        onOpenLyricCustomization = onOpenLyricCustomization,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
                      )
                    }
                  }

                  NowPlayingTab.QUEUE -> {
                    PlayingNextQueueView(
                      playbackState = playbackState,
                      fg = fg,
                      subFg = subFg,
                      accent = accent,
                      liquidCircleTint = liquidCircleTint,
                      liquidCircleRim = liquidCircleRim,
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
            if (!focused) LowerControlDeck(
              playbackState = playbackState,
              positionProvider = positionProvider,
              isCurrentTrackFavorite = isCurrentTrackFavorite,
              showInfoBar = activeTab == NowPlayingTab.COVER,
              isImmersiveOverBlur = isImmersiveCover && activeTab == NowPlayingTab.COVER,
              currentTab = activeTab,
              fg = fg,
              subFg = subFg,
              accent = accent,
              liquidCircleTint = liquidCircleTint,
              liquidCircleRim = liquidCircleRim,
              isDarkTheme = isDarkTheme,
              onToggleFavorite = { track?.id?.let(onToggleFavorite) },
              onOpenMorePopover = { showMoreMenuSheet = true },
              onSeekToMs = { targetMs ->
                lyricSeekSerial++
                onSeekToMs(targetMs)
              },
              onSkipPrevious = onSkipPrevious,
              onTogglePlayPause = onTogglePlayPause,
              onSkipNext = onSkipNext,
              onToggleLyricsTab = ::handleToggleLyricsTab,
              onOpenAudioOutput = { showSignalPathSheet = true },
              onToggleQueueTab = ::handleToggleQueueTab,
            )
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
            onRefreshAnimatedCover = { chooser = activeAlbum != null },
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
            onOpenCommentsChat = onOpenCommentsChat,
            onDismiss = { showMoreMenuSheet = false },
          )
        }
      }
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
    androidx.compose.runtime.key(track.id) {
      ManualLyricSearchSheet(
        initialTitle = track.title,
        initialArtist = track.artist,
        initialAlbum = track.album,
        plugins = plugins,
        candidates = manualSearchResults,
        searchError = manualSearchError,
        isSearching = isSearchingManualLyrics,
        isDarkTheme = isDarkTheme,
        onSearch = onSearchLyricsManually,
        onApplyCandidate = onApplyManualLyricCandidate,
        previewDocument=previewDocument, saveDocument=saveDocument?.let { save -> { parsed -> save(track.id,parsed) } },
        preview = preview, locked = lyricLocked, onRestore = onRestoreLyrics,
        onDismiss = { showManualSearchSheet = false },
      )
    }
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
