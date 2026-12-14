package com.aura.liquidglass

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/**
 * Low-damping gel-spring interactive physics with micro haptic feedback.
 */
fun Modifier.gelPress(
  enabled: Boolean = true,
  pressedScale: Float = 0.94f,
  onClick: () -> Unit,
): Modifier = composed {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val haptic = LocalHapticFeedback.current
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && enabled) pressedScale else 1f,
      animationSpec = spring(dampingRatio = 0.75f, stiffness = 460f),
      label = "gelScale",
    )

  LaunchedEffect(isPressed) {
    if (isPressed && enabled) {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  this
    .graphicsLayer {
      scaleX = scale
      scaleY = scale
    }
    .clickable(
      interactionSource = interactionSource,
      indication = null,
      enabled = enabled,
      onClick = onClick,
    )
}

@Immutable
data class DockNavItem(
  val id: String,
  val label: String,
  val icon: ImageVector,
  val testTag: String,
)

@Immutable
data class MiniPlayerDockState(
  val title: String,
  val artist: String,
  val isPlaying: Boolean,
  val progress: Float,
  val audioEnergy: Float,
  val autoMixActiveLabel: String? = null,
)

/**
 * iOS 27 Apple Music dual-capsule floating dock:
 * - Upper MiniPlayer capsule (with progress ring, dynamic waveform bars, play/pause, next)
 * - Lower Navigation capsule (Library / Auto Mix / Settings)
 * - Uses AGSL smin liquid-merging field when collapsing on scroll so both capsules fuse smoothly.
 */
@Composable
fun LiquidMergingBottomDock(
  navItems: List<DockNavItem>,
  selectedNavId: String,
  onSelectNav: (String) -> Unit,
  miniPlayer: MiniPlayerDockState?,
  isScrolledDown: Boolean,
  scrollOffsetPx: Float,
  isDarkTheme: Boolean,
  onOpenNowPlaying: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  modifier: Modifier = Modifier,
  artworkContent: @Composable () -> Unit = {},
) {
  val tilt by rememberDeviceTiltState()
  val density = LocalDensity.current

  val collapseProgress by
    animateFloatAsState(
      targetValue = if (isScrolledDown) 1f else 0f,
      animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
      label = "dockCollapse",
    )

  val capsuleGapRaw by
    animateDpAsState(
      targetValue = if (isScrolledDown) 4.dp else 10.dp,
      animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
      label = "capsuleGap",
    )
  val capsuleGap = capsuleGapRaw.coerceAtLeast(0.dp)

  val tintColor =
    if (isDarkTheme) Color(0xCC141721) else Color(0xE8F8FAFF)
  val fgColor = AdaptiveLuminance.adaptiveForeground(tintColor)
  val secondaryColor = AdaptiveLuminance.adaptiveSecondaryForeground(tintColor)
  val accentColor = MaterialTheme.colorScheme.primary

  val glassStyle =
    LiquidGlassStyle(
      cornerRadius = 32.dp,
      tintColor = tintColor,
      rimHighlightColor = if (isDarkTheme) Color(0x72FFFFFF) else Color(0xC0FFFFFF),
      isDarkBehind = isDarkTheme,
    )

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 10.dp),
    contentAlignment = Alignment.BottomCenter,
  ) {
    val mergeShader =
      remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          LiquidGlassShader.createLiquidGlassOverlayShader()
        } else {
          null
        }
      }

    Column(
      modifier =
        Modifier
          .widthIn(max = 560.dp)
          .fillMaxWidth()
          .let { colMod ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && miniPlayer != null && mergeShader != null) {
              colMod.drawBehind {
                val w = size.width
                val h = size.height
                if (w >= 1f && h >= 1f) {
                  runCatching {
                    val gapPx = with(density) { capsuleGap.toPx() }
                    val navH = with(density) { (if (isScrolledDown) 52.dp else 62.dp).toPx() }
                    val miniH = with(density) { 64.dp.toPx() }
                    val mergeK = with(density) { (6.dp + 18.dp * collapseProgress).toPx() }

                    mergeShader.setFloatUniform("uResolution", w, h)
                    mergeShader.setFloatUniform(
                      "uCapsuleA",
                      w * 0.5f,
                      h - navH * 0.5f,
                      w * (0.5f - 0.08f * collapseProgress),
                      navH * 0.5f,
                    )
                    mergeShader.setFloatUniform("uRadiusA", navH * 0.5f)
                    mergeShader.setFloatUniform(
                      "uCapsuleB",
                      w * 0.5f,
                      h - navH - gapPx - miniH * 0.5f,
                      w * 0.5f,
                      miniH * 0.5f,
                    )
                    mergeShader.setFloatUniform("uRadiusB", miniH * 0.5f)
                    mergeShader.setFloatUniform("uMergeSmoothK", mergeK)
                    mergeShader.setFloatUniform("uTilt", tilt.x, tilt.y)
                    mergeShader.setFloatUniform("uScrollOffset", scrollOffsetPx)
                    mergeShader.setFloatUniform(
                      "uTintColor",
                      tintColor.red,
                      tintColor.green,
                      tintColor.blue,
                      0.18f,
                    )
                    mergeShader.setFloatUniform("uIsDarkBehind", if (isDarkTheme) 1f else 0f)
                    drawRect(brush = ShaderBrush(mergeShader))
                  }
                }
              }
            } else {
              colMod
            }
          },
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(capsuleGap),
    ) {
      if (miniPlayer != null) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(64.dp)
              .liquidGlass(style = glassStyle, tilt = tilt, scrollOffset = scrollOffsetPx)
              .gelPress(pressedScale = 0.97f, onClick = onOpenNowPlaying)
              .padding(horizontal = 12.dp)
              .testTag("mini_player_capsule"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier.size(46.dp),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)),
              contentAlignment = Alignment.Center,
            ) {
              artworkContent()
            }
            Canvas(modifier = Modifier.size(46.dp)) {
              drawArc(
                color = fgColor.copy(alpha = 0.16f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
              )
              drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = 360f * miniPlayer.progress.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
              )
            }
          }

          Spacer(Modifier.width(12.dp))

          Column(modifier = Modifier.weight(1f)) {
            if (miniPlayer.autoMixActiveLabel != null) {
              Text(
                text = miniPlayer.autoMixActiveLabel,
                color = accentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = miniPlayer.title,
              color = fgColor,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = miniPlayer.artist,
              color = secondaryColor,
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          AnimatedWaveformBars(
            isPlaying = miniPlayer.isPlaying,
            energy = miniPlayer.audioEnergy,
            color = accentColor,
            modifier = Modifier.padding(end = 6.dp),
          )

          IconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier.size(48.dp).testTag("mini_player_play_pause"),
          ) {
            Icon(
              imageVector = if (miniPlayer.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (miniPlayer.isPlaying) "Pause" else "Play",
              tint = fgColor,
            )
          }

          IconButton(
            onClick = onSkipNext,
            modifier = Modifier.size(48.dp).testTag("mini_player_next"),
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipNext,
              contentDescription = "Next track",
              tint = fgColor,
            )
          }
        }
      }

      val navHeightRaw by
        animateDpAsState(
          targetValue = if (isScrolledDown) 52.dp else 62.dp,
          animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
          label = "navCapsuleHeight",
        )
      val navHeight = navHeightRaw.coerceAtLeast(48.dp)
      val navHorizontalPaddingRaw by
        animateDpAsState(
          targetValue = if (isScrolledDown) 36.dp else 0.dp,
          animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 360f),
          label = "navHorizontalShrink",
        )
      val navHorizontalPadding = navHorizontalPaddingRaw.coerceAtLeast(0.dp)

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = navHorizontalPadding)
            .height(navHeight)
            .liquidGlass(style = glassStyle, tilt = tilt, scrollOffset = scrollOffsetPx)
            .padding(horizontal = 8.dp)
            .testTag("liquid_nav_capsule"),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        navItems.forEach { item ->
          val selected = item.id == selectedNavId
          LiquidNavPillItem(
            item = item,
            selected = selected,
            showLabel = !isScrolledDown,
            fgColor = fgColor,
            accentColor = accentColor,
            onClick = { onSelectNav(item.id) },
          )
        }
      }
    }
  }
}

@Composable
private fun RowScope.LiquidNavPillItem(
  item: DockNavItem,
  selected: Boolean,
  showLabel: Boolean,
  fgColor: Color,
  accentColor: Color,
  onClick: () -> Unit,
) {
  val bgAlpha by
    animateFloatAsState(
      targetValue = if (selected) 0.16f else 0f,
      animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
      label = "pillBg",
    )

  Column(
    modifier =
      Modifier
        .weight(1f)
        .height(48.dp)
        .clip(RoundedCornerShape(24.dp))
        .background(accentColor.copy(alpha = bgAlpha.coerceIn(0f, 1f)))
        .gelPress(onClick = onClick)
        .testTag(item.testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = item.icon,
      contentDescription = item.label,
      tint = if (selected) accentColor else fgColor.copy(alpha = 0.78f),
      modifier = Modifier.size(22.dp),
    )
    AnimatedVisibility(visible = showLabel, enter = fadeIn(), exit = fadeOut()) {
      Text(
        text = item.label,
        color = if (selected) accentColor else fgColor.copy(alpha = 0.78f),
        fontSize = 11.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun AnimatedWaveformBars(
  isPlaying: Boolean,
  energy: Float,
  color: Color,
  modifier: Modifier = Modifier,
) {
  val bar0 = remember { Animatable(0.3f) }
  val bar1 = remember { Animatable(0.6f) }
  val bar2 = remember { Animatable(0.4f) }

  LaunchedEffect(isPlaying, energy) {
    if (!isPlaying) {
      bar0.animateTo(0.25f, spring())
      bar1.animateTo(0.25f, spring())
      bar2.animateTo(0.25f, spring())
    } else {
      val boost = (0.35f + energy * 0.65f).coerceIn(0.25f, 1f)
      bar0.animateTo((0.4f * boost + 0.2f).coerceIn(0.2f, 1f), spring(dampingRatio = 0.55f))
      bar1.animateTo(boost, spring(dampingRatio = 0.55f))
      bar2.animateTo((0.65f * boost + 0.15f).coerceIn(0.2f, 1f), spring(dampingRatio = 0.55f))
    }
  }

  Canvas(modifier = modifier.size(width = 16.dp, height = 16.dp)) {
    val barW = size.width / 5f
    val values = listOf(bar0.value, bar1.value, bar2.value)
    values.forEachIndexed { idx, v ->
      val barH = size.height * v.coerceIn(0f, 1f)
      val x = idx * barW * 2f
      drawRoundRect(
        color = color,
        topLeft = Offset(x, size.height - barH),
        size = Size(barW, barH),
        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
      )
    }
  }
}

/**
 * Elastic Apple Music-style scrub bar that expands thickness (4dp -> 8dp) with spring physics while dragged.
 */
@Composable
fun GelProgressSlider(
  progress: Float,
  onSeek: (Float) -> Unit,
  activeColor: Color,
  trackColor: Color,
  modifier: Modifier = Modifier,
  onDraggingChanged: ((Boolean, Float) -> Unit)? = null,
) {
  var isDragging by remember { mutableStateOf(false) }
  var dragProgress by remember { mutableStateOf(progress) }
  val displayed = if (isDragging) dragProgress else progress.coerceIn(0f, 1f)
  val haptic = LocalHapticFeedback.current

  val trackHeightRaw by
    animateDpAsState(
      targetValue = if (isDragging) 8.dp else 4.dp,
      animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
      label = "sliderHeight",
    )
  val trackHeight = trackHeightRaw.coerceAtLeast(1.dp)

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(34.dp)
        .pointerInput(Unit) {
          detectTapGestures { offset ->
            val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSeek(ratio)
          }
        }
        .pointerInput(Unit) {
          detectHorizontalDragGestures(
            onDragStart = { offset ->
              isDragging = true
              dragProgress = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
              onDraggingChanged?.invoke(true, dragProgress)
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            },
            onHorizontalDrag = { change, _ ->
              change.consume()
              dragProgress = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
              onDraggingChanged?.invoke(true, dragProgress)
            },
            onDragEnd = {
              isDragging = false
              onDraggingChanged?.invoke(false, dragProgress)
              onSeek(dragProgress)
            },
            onDragCancel = {
              isDragging = false
              onDraggingChanged?.invoke(false, dragProgress)
            },
          )
        }
        .testTag("gel_progress_slider"),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxWidth().height(trackHeight)) {
      val radius = CornerRadius(size.height / 2f, size.height / 2f)
      drawRoundRect(color = trackColor, cornerRadius = radius)
      val activeW = (size.width * displayed).coerceAtLeast(size.height)
      drawRoundRect(
        brush =
          Brush.horizontalGradient(
            colors = listOf(activeColor.copy(alpha = 0.88f), activeColor),
          ),
        size = Size(activeW.coerceAtMost(size.width), size.height),
        cornerRadius = radius,
      )
      if (isDragging) {
        drawCircle(
          color = Color.White,
          radius = size.height * 0.78f,
          center = Offset(activeW.coerceIn(size.height * 0.5f, size.width - size.height * 0.5f), size.height / 2f),
        )
      }
    }
  }
}

/**
 * Reusable Liquid Glass tactile pill button with spring press physics.
 */
@Composable
fun LiquidGlassPillButton(
  text: String,
  icon: ImageVector? = null,
  isDarkTheme: Boolean,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  highlighted: Boolean = false,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val tint =
    if (highlighted) {
      accentColor.copy(alpha = 0.82f)
    } else if (isDarkTheme) {
      Color(0xB8222634)
    } else {
      Color(0xD8FFFFFF)
    }
  val fg = if (highlighted) Color.White else AdaptiveLuminance.adaptiveForeground(tint)

  Row(
    modifier =
      modifier
        .height(48.dp)
        .liquidGlass(
          style =
            LiquidGlassStyle(
              cornerRadius = 24.dp,
              tintColor = tint,
              isDarkBehind = isDarkTheme || highlighted,
            ),
        )
        .gelPress(onClick = onClick)
        .padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = text,
        tint = fg,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(8.dp))
    }
    Text(
      text = text,
      color = fg,
      fontSize = 13.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/**
 * iOS 27 Liquid Glass anchored floating popover container with translucent blur backdrop and 1px specular rim.
 */
@Composable
fun LiquidGlassFloatingPopover(
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val tint = if (isDarkTheme) Color(0xF0151824) else Color(0xF8F9FAFF)
  val rimColor = if (isDarkTheme) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.95f)
  val shape = RoundedCornerShape(22.dp)
  Box(
    modifier =
      modifier
        .graphicsLayer {
          shadowElevation = 32f
          this.shape = shape
          clip = false
        }
        .liquidGlass(
          style =
            LiquidGlassStyle(
              cornerRadius = 22.dp,
              tintColor = tint,
              rimHighlightColor = rimColor,
              isDarkBehind = isDarkTheme,
            ),
          shape = shape,
        ),
  ) {
    content()
  }
}
