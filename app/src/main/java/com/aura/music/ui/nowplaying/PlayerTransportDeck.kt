package com.aura.music.ui.nowplaying

import com.aura.music.ui.theme.auraPalette
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.audio.PlayerPlaybackState
import com.aura.liquidglass.GelProgressSlider
import com.aura.liquidglass.GlassControlStyles
import com.aura.liquidglass.liquidGlass
import com.aura.music.ui.components.transitionCoverArtist
import com.aura.music.ui.components.transitionCoverTitle
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.music.ui.i18n.localizedTitle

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
  onOpenTrackInfo: () -> Unit,
  onToggleQueueTab: () -> Unit,
  onSeekPreviewMs: ((Long?) -> Unit)? = null,
) {
  val s = LocalAuraStrings.current
  val track = playbackState.currentTrack
  val invertedIcon = auraPalette(isDarkTheme).background
  val infoTextShadow =
    if (isImmersiveOverBlur && isDarkTheme) {
      Shadow(color = com.aura.music.ui.theme.AuraColorTokens.PlayerShadowSoft, blurRadius = 10f)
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
            modifier = Modifier.transitionCoverTitle(track?.id),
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
            modifier = Modifier.transitionCoverArtist(track?.id),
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
            rimColor = if (isCurrentTrackFavorite) com.aura.music.ui.theme.AuraColorTokens.PlayerInk else liquidCircleRim,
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
      microLabel = track?.let { sourceBadge(it,androidx.compose.ui.res.stringResource(com.example.R.string.track_lossless),androidx.compose.ui.res.stringResource(com.example.R.string.track_hires)) } ?: "—",
      fg = fg,
      subFg = subFg,
      liquidCircleTint = liquidCircleTint,
      liquidCircleRim = liquidCircleRim,
      isDarkTheme = isDarkTheme,
      onOpenAudioOutput = onOpenTrackInfo,
      onSeekToMs = onSeekToMs,
      onSeekPreviewMs = onSeekPreviewMs,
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
        onLongClick = {
          onSeekToMs((playbackState.positionMs - 10_000L).coerceAtLeast(0L))
        },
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
        onLongClick = {
          val max = playbackState.durationMs.coerceAtLeast(0L)
          onSeekToMs((playbackState.positionMs + 10_000L).let { if (max > 0L) it.coerceAtMost(max) else it })
        },
      )
    }

    Spacer(Modifier.height(6.dp))

    // T4.1: Persistent media volume rail on the cover deck (same AudioManager
    // stream and content observer as the lyrics page volume rail).
    LyricVolumeRail(fg = fg, tag = "now_playing_volume_slider")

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
  onSeekPreviewMs: ((Long?) -> Unit)? = null,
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
        onSeekPreviewMs?.invoke(if (dragging) (ratio * dur).toLong() else null)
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
              style = GlassControlStyles.microChip(
                tintColor = liquidCircleTint,
                rimHighlightColor = liquidCircleRim,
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
            style = GlassControlStyles.circular(
              tintColor = tintColor,
              rimHighlightColor = rimColor,
              isDarkBehind = isDarkTheme,
              radius = circleSize / 2f,
            ),
            shape = CircleShape,
          ),
      contentAlignment = Alignment.Center,
    ) {
      content()
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppleTransportButton(
  icon: ImageVector,
  contentDescription: String,
  tint: Color,
  iconSize: Dp,
  buttonSize: Dp,
  testTag: String,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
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
        .background(if (pressed) tint.copy(alpha = 0.14f) else com.aura.music.ui.theme.AuraColorTokens.Transparent)
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
          onLongClick = onLongClick?.let {
            {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              it()
            }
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
        .background(if (pressed) tint.copy(alpha = 0.16f) else com.aura.music.ui.theme.AuraColorTokens.Transparent)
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
          .background(if (active) activeBg else com.aura.music.ui.theme.AuraColorTokens.Transparent),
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
