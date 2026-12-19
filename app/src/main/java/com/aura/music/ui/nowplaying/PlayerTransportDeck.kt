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

@Composable
internal fun LowerControlDeck(
  playbackState: PlayerPlaybackState,
  positionProvider: () -> Long,
  isCurrentTrackFavorite: Boolean,
  showInfoBar: Boolean,
  isImmersiveOverBlur: Boolean,
  currentTab: NowPlayingTab,
  fg: Color,
  subFg: Color,
  accent: Color,
  liquidCircleTint: Color,
  liquidCircleRim: Color,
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
  val invertedIcon = auraPalette(isDarkTheme).background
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
            tintColor = if (isCurrentTrackFavorite) fg else liquidCircleTint,
            rimColor = if (isCurrentTrackFavorite) Color.White else liquidCircleRim,
            isDarkTheme = isDarkTheme && !isCurrentTrackFavorite,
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
            tintColor = liquidCircleTint,
            rimColor = liquidCircleRim,
            isDarkTheme = isDarkTheme,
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

    // Isolated 60fps Scrubber + Time Row + Center Codec/Quality Frosted Pill
    NowPlayingScrubberSection(
      durationMs = playbackState.durationMs,
      initialPositionMs = playbackState.positionMs,
      isPlaying = playbackState.isPlaying,
      positionProvider = positionProvider,
      microLabel = playbackState.autoMixState.statusLabel ?: playbackState.audioQuality.localizedTitle(s),
      fg = fg,
      subFg = subFg,
      liquidCircleTint = liquidCircleTint,
      liquidCircleRim = liquidCircleRim,
      isDarkTheme = isDarkTheme,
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
        inactiveTint = fg.copy(alpha = 0.76f),
        testTag = "tab_lyrics",
        onClick = onToggleLyricsTab,
      ) { tint ->
        Icon(Icons.Rounded.Lyrics, contentDescription = s.lyricsTabLabel, tint = tint, modifier = Modifier.size(22.dp))
      }

      BottomUtilityIconButton(
        active = false,
        activeBg = accent.copy(alpha = 0.24f),
        activeTint = accent,
        inactiveTint = fg.copy(alpha = 0.76f),
        testTag = "now_playing_audio_path_btn",
        onClick = onOpenAudioOutput,
      ) { tint ->
        Icon(Icons.Rounded.SpeakerGroup, contentDescription = s.airPlayOutputTitle, tint = tint, modifier = Modifier.size(22.dp))
      }

      BottomUtilityIconButton(
        active = currentTab == NowPlayingTab.QUEUE,
        activeBg = fg,
        activeTint = invertedIcon,
        inactiveTint = fg.copy(alpha = 0.76f),
        testTag = "tab_queue",
        onClick = onToggleQueueTab,
      ) { tint ->
        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = s.queueTabLabel, tint = tint, modifier = Modifier.size(22.dp))
      }
    }
  }
}

@Composable
internal fun NowPlayingScrubberSection(
  durationMs: Long,
  initialPositionMs: Long,
  isPlaying: Boolean,
  positionProvider: () -> Long,
  microLabel: String,
  fg: Color,
  subFg: Color,
  liquidCircleTint: Color,
  liquidCircleRim: Color,
  isDarkTheme: Boolean,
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
      activeColor = fg.copy(alpha = 0.92f),
      trackColor = fg.copy(alpha = 0.24f),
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
            .liquidGlass(
              style =
                LiquidGlassStyle(
                  cornerRadius = 10.dp,
                  tintColor = liquidCircleTint,
                  rimHighlightColor = liquidCircleRim,
                  blurRadius = 10.dp,
                  refractionPx = 6f,
                  enableShadow = false,
                  isDarkBehind = isDarkTheme,
                ),
              shape = RoundedCornerShape(10.dp),
            )
            .clickable(role = Role.Button, onClick = onOpenAudioOutput)
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .testTag("now_playing_quality_micro_label"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.GraphicEq,
          contentDescription = null,
          tint = fg.copy(alpha = 0.72f),
          modifier = Modifier.size(12.dp),
        )
        Text(
          text = microLabel,
          color = fg.copy(alpha = 0.84f),
          fontSize = 10.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = "-${formatDurationMs(remainingMs)}",
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"),
        color = subFg,
      )
    }
  }
}

@Composable
internal fun AppleLiquidCircleChip(
  onClick: () -> Unit,
  tintColor: Color,
  rimColor: Color,
  isDarkTheme: Boolean,
  contentDescription: String,
  modifier: Modifier = Modifier,
  circleSize: Dp = 36.dp,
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
          .liquidGlass(
            style =
              LiquidGlassStyle(
                cornerRadius = circleSize / 2f,
                tintColor = tintColor,
                rimHighlightColor = rimColor,
                blurRadius = 14.dp,
                refractionPx = 10f,
                enableShadow = false,
                isDarkBehind = isDarkTheme,
              ),
            shape = CircleShape,
          ),
      contentAlignment = Alignment.Center,
    ) {
      content()
    }
  }
}

@Composable
internal fun AppleTransportButton(
  icon: ImageVector,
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
internal fun ApplePlayPauseButton(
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
internal fun BottomUtilityIconButton(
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
          .width(42.dp)
          .height(36.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(if (active) activeBg else Color.Transparent),
      contentAlignment = Alignment.Center,
    ) {
      iconContent(if (active) activeTint else inactiveTint)
    }
  }
}

internal fun formatDurationMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%02d:%02d".format(min, sec)
}
