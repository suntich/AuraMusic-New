package com.aura.liquidglass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.input.key.*
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import kotlin.math.abs
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.animateContentSize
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
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Low-damping gel-spring interactive physics with micro haptic feedback.
 */
fun Modifier.gelPress(
  enabled: Boolean = true,
  pressedScale: Float = 0.97f,
  onClick: () -> Unit,
): Modifier = composed {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val haptic = LocalHapticFeedback.current
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && enabled && !LocalGlassStyle.current.reduced) pressedScale.coerceIn(0.9f, 1.05f) else 1f,
      animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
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
 * iOS 27 Apple Music dual-capsule floating dock powered by Kyant0/AndroidLiquidGlass (`backdrop`):
 * - Upper MiniPlayer capsule (progress ring, waveform bars, play/pause, next)
 * - Lower Navigation capsule (Home / Library / Search / Me)
 * - Gracefully degrades on Android < 13 to frosted gradient + rim border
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
  miniTint: Color? = null,
  swipeTracks:Boolean = false,
  onSkipPrevious:(()->Unit)? = null,
  onExpandDrag:((Float)->Unit)? = null,
  onExpandEnd:((Boolean)->Unit)? = null,
  artworkContent: @Composable () -> Unit = {},
) {
  val tilt by rememberDeviceTiltState()

  val capsuleGapRaw by
    animateDpAsState(
      targetValue = if (isScrolledDown) 6.dp else 10.dp,
      animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
      label = "capsuleGap",
    )
  val capsuleGap = capsuleGapRaw.coerceAtLeast(0.dp)

  val tintColor =
    MaterialTheme.colorScheme.surface
  val glassStyle =
    GlassControlStyles.squircle(
      tintColor = tintColor,
      rimHighlightColor = if (isDarkTheme) Color(0x72FFFFFF) else Color(0xC0FFFFFF),
      isDarkBehind = isDarkTheme,
      cornerRadius = 32.dp,
    )

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 10.dp),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Column(
      modifier =
        Modifier
          .widthIn(max = 560.dp)
          .fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(capsuleGap),
    ) {
      val tabs = navItems.filterNot { it.id == "search" }
      val search = navItems.firstOrNull { it.id == "search" }
      var manualExpand by remember(selectedNavId,isScrolledDown) { mutableStateOf(false) }
      val compact = isScrolledDown && !manualExpand
      val gestures=Modifier.miniDrag(swipeTracks,onSkipPrevious,onSkipNext,onExpandDrag,onExpandEnd)
      val miniStyle = glassStyle.copy(tintColor = miniTint ?: tintColor)
      if (!compact && miniPlayer != null) {
        GlassMiniPlayer(miniPlayer, miniStyle, tilt, scrollOffsetPx, onOpenNowPlaying,
          onTogglePlayPause, onSkipNext, gestures, artworkContent)
      }
      val dockMotion = LocalGlassStyle.current.reduced
      Row(
        Modifier.fillMaxWidth().then(if (dockMotion) Modifier else Modifier.animateContentSize(dockSpring())),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (compact) {
          val current = tabs.firstOrNull { it.id == selectedNavId } ?: tabs.firstOrNull()
          if (current != null) {
            DockCircle(current, glassStyle, selected = current.id == selectedNavId,
              onClick = { manualExpand = true })
          }
          if (miniPlayer != null) {
            Box(Modifier.weight(1f)) {
              GlassMiniPlayer(miniPlayer, miniStyle, tilt, scrollOffsetPx, onOpenNowPlaying,
                onTogglePlayPause, onSkipNext, gestures, artworkContent, compact = true)
            }
          } else Spacer(Modifier.weight(1f))
        } else {
          Box(Modifier.weight(1f)) {
            GlassTabBar(tabs, selectedNavId, onSelectNav, false, glassStyle, tilt, scrollOffsetPx)
          }
        }
        if (search != null) {
          DockCircle(search, glassStyle, selected = selectedNavId == search.id,
            onClick = { onSelectNav(search.id) })
        }
      }
    }
  }
}

@Composable
private fun DockCircle(item: DockNavItem, style: LiquidGlassStyle, selected: Boolean, onClick: () -> Unit) {
  var sampled by remember(style.tintColor) { mutableStateOf<Color?>(null) }
  IconButton(
    onClick = onClick,
    modifier = Modifier.size(DockLens.touchTarget)
      .liquidGlass(style, CircleShape, onSampledInk = { sampled = it })
      .testTag(item.testTag).semantics { this.selected = selected },
  ) {
    Icon(item.icon, item.label, tint = sampled ?: AdaptiveLuminance.adaptiveForeground(style.tintColor))
  }
}

/** Standalone mini-player; [artworkContent] draws media, callbacks own transport. */
@Composable fun GlassMiniPlayer(miniPlayer: MiniPlayerDockState, glassStyle: LiquidGlassStyle, tilt: DeviceTilt,
  scrollOffsetPx: Float, onOpenNowPlaying: () -> Unit, onTogglePlayPause: () -> Unit, onSkipNext: () -> Unit,
  gestures:Modifier = Modifier, artworkContent: @Composable () -> Unit, compact: Boolean = false) {
  val style=LocalGlassStyle.current
  var sampled by remember(style.reduced,glassStyle.tintColor) { mutableStateOf<Color?>(null) }
  val fgColor = sampled ?: AdaptiveLuminance.adaptiveForeground(glassStyle.tintColor)
  val secondaryColor = fgColor
  val accentColor = MaterialTheme.colorScheme.primary
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(if (compact) DockLens.touchTarget else DockLens.miniPlayerHeight)
        .then(gestures)
        .liquidGlass(style = glassStyle, tilt = tilt, scrollOffset = scrollOffsetPx,onSampledInk={sampled=it})
        .gelPress(pressedScale = 0.97f, onClick = onOpenNowPlaying)
        .padding(horizontal = if (compact) 4.dp else 12.dp)
        .testTag("mini_player_capsule"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier.size(if (compact) 40.dp else 46.dp),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier.size(40.dp).clip(if (compact) CircleShape else RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
      ) {
        artworkContent()
      }
      if (!compact) Canvas(modifier = Modifier.size(46.dp)) {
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
          sweepAngle = 360f * (miniPlayer.progress.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f),
          useCenter = false,
          style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
        )
      }
    }

    Spacer(Modifier.width(if (compact) 6.dp else 12.dp))

    Column(modifier = Modifier.weight(1f)) {
      if (!compact && miniPlayer.autoMixActiveLabel != null) {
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
      if (!compact) Text(
        text = miniPlayer.artist,
        color = secondaryColor,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (!compact) AnimatedWaveformBars(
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
        contentDescription = stringResource(if (miniPlayer.isPlaying) R.string.dock_pause else R.string.dock_play),
        tint = fgColor,
      )
    }

    if (!compact) IconButton(
      onClick = onSkipNext,
      modifier = Modifier.size(48.dp).testTag("mini_player_next"),
    ) {
      Icon(
        imageVector = Icons.Rounded.SkipNext,
        contentDescription = stringResource(R.string.dock_next),
        tint = fgColor,
      )
    }
  }
}

private object DockLens {
  val compactHeight = 52.dp
  val expandedHeight = 62.dp
  val height = 48.dp
  val touchTarget = 48.dp
  val miniPlayerHeight = 64.dp
  val inset = 3.dp
  const val pressScale = 1.09f
  const val maxStretch = 0.10f
  const val stretchVelocityDpPerSecond = 2400f
  const val selectedFill = 0.13f
  const val damping = 0.8f
  const val stiffness = 400f
}

private fun <T> dockSpring() = spring<T>(dampingRatio = DockLens.damping, stiffness = DockLens.stiffness)

/** A navigation surface and moving lens that sample the host scene independently. */
@Composable
fun GlassTabBar(
  navItems: List<DockNavItem>, selectedNavId: String, onSelectNav: (String) -> Unit,
  isScrolledDown: Boolean, glassStyle: LiquidGlassStyle, tilt: DeviceTilt, scrollOffsetPx: Float,
) {
  if (navItems.isEmpty()) return
  val selected = navItems.indexOfFirst { it.id == selectedNavId }
  val material = LocalGlassStyle.current
  val backdrop = LocalLiquidBackdrop.current
  val accent = MaterialTheme.colorScheme.primary
  val navHeight = if (isScrolledDown) DockLens.compactHeight else DockLens.expandedHeight
  var sampled by remember(backdrop, material, glassStyle.tintColor) { mutableStateOf<Color?>(null) }
  val ink = sampled ?: AdaptiveLuminance.adaptiveForeground(glassStyle.tintColor)

  BoxWithConstraints(
    Modifier.fillMaxWidth().height(navHeight),
    contentAlignment = Alignment.CenterStart,
  ) {
    val cell = maxWidth / navItems.size
    val density = LocalDensity.current
    val px = with(density) { cell.toPx().coerceAtLeast(1f) }
    val stretchVelocity = with(density) { DockLens.stretchVelocityDpPerSecond.dp.toPx() }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val ids = remember(navItems) { navItems.map { it.id } }
    val onSelect by rememberUpdatedState(onSelectNav)
    val haptics = LocalHapticFeedback.current
    val last = navItems.lastIndex
    val settled = remember(ids) { Animatable(selected.coerceAtLeast(0).toFloat()) }
    var finger by remember(ids) { mutableFloatStateOf(settled.value) }
    var stretch by remember(ids) { mutableFloatStateOf(0f) }
    var dragging by remember(ids) { mutableStateOf(false) }
    var releaseSerial by remember(ids) { mutableIntStateOf(0) }
    var release by remember(ids) { mutableStateOf<DockRelease?>(null) }
    var draggedTab by remember(ids) { mutableIntStateOf(-1) }
    val animatedScale by animateFloatAsState(
      if (dragging && !material.reduced) DockLens.pressScale else 1f,
      animationSpec = if (material.reduced) snap() else dockSpring(),
      label = "dockLensPress",
    )

    LaunchedEffect(selected, dragging, releaseSerial, material.reduced) {
      if (dragging) return@LaunchedEffect
      val target = selected.coerceAtLeast(0).toFloat()
      if (material.reduced || selected < 0) {
        settled.snapTo(target)
        release = null
      } else {
        // The release remains visible until the Animatable is initialized at its exact position.
        val origin = release
        if (origin != null) settled.snapTo(origin.position)
        settled.animateTo(target, dockSpring()) { if (release === origin) release = null }
      }
    }

    val drag = if (last == 0) Modifier else Modifier.pointerInput(ids, px, direction, material.reduced, haptics) {
      val tracker = VelocityTracker()
      fun finish(select: Boolean) {
        if (!dragging) return
        val target = dockNearestTab(finger, last)
        release = DockRelease(finger)
        releaseSerial++
        dragging = false
        draggedTab = -1
        stretch = 0f
        if (select) onSelect(ids[target])
      }
      try {
        detectHorizontalDragGestures(
          onDragStart = { start ->
            tracker.resetTracking()
            finger = dockFingerIndex(start.x, size.width.toFloat(), px, direction < 0f, last)
            draggedTab = dockNearestTab(finger, last)
            dragging = true
            release = null
          },
          onHorizontalDrag = { change, delta ->
            finger = (finger + direction * delta / px).coerceIn(0f, last.toFloat())
            if (!material.reduced) {
              tracker.addPosition(change.uptimeMillis, change.position)
              val velocity = abs(tracker.calculateVelocity().x)
              stretch = if (velocity.isFinite()) (velocity / stretchVelocity).coerceIn(0f, DockLens.maxStretch) else 0f
            }
            val next = dockNearestTab(finger, last)
            if (next != draggedTab) {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              draggedTab = next
            }
          },
          onDragEnd = { finish(select = true) },
          onDragCancel = { finish(select = false) },
        )
      } finally {
        finish(select = false)
      }
    }

    Box(
      Modifier.fillMaxWidth().height(navHeight).testTag("liquid_nav_capsule").then(drag)
        .onPreviewKeyEvent { event ->
          val step = when (event.key) {
            Key.DirectionLeft -> -direction.toInt()
            Key.DirectionRight -> direction.toInt()
            else -> 0
          }
          if (event.type != KeyEventType.KeyDown || step == 0) false
          else {
            onSelect(ids[(selected + step).coerceIn(0, last)])
            true
          }
        },
      contentAlignment = Alignment.CenterStart,
    ) {
      Box(Modifier.matchParentSize().liquidGlass(
        style = glassStyle, tilt = tilt, scrollOffset = scrollOffsetPx, onSampledInk = { sampled = it },
      ))
      if (selected >= 0 || dragging) {
        val lensStyle = glassStyle.copy(cornerRadius = DockLens.height / 2, enableShadow = false)
        val lens = Modifier.width(cell).height(DockLens.height).padding(horizontal = DockLens.inset)
          .graphicsLayer {
            val position = if (dragging) finger else release?.position ?: settled.value
            translationX = position.coerceIn(0f, last.toFloat()) * px * direction
            scaleX = animatedScale * (1f + stretch)
            scaleY = animatedScale / (1f + stretch * .5f)
          }
        val optical = material.tier(android.os.Build.VERSION.SDK_INT, backdrop != null) != OpticalTier.SOLID
        Box(if (optical) lens.liquidGlass(
          style = lensStyle, shape = CircleShape, tilt = tilt,
          pressProgress = { if (dragging) 1f else 0f },
        ).background(accent.copy(alpha = DockLens.selectedFill), CircleShape)
        else lens.background(accent.copy(alpha = DockLens.selectedFill), CircleShape))
      }
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        navItems.forEachIndexed { index, item ->
          LiquidNavPillItem(item, item.id == selectedNavId, !isScrolledDown, ink, accent,
            dragging && draggedTab == index && !material.reduced) { onSelect(item.id) }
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
  raised: Boolean,
  onClick: () -> Unit,
) {
  val scale by animateFloatAsState(if (raised) DockLens.pressScale else 1f, dockSpring(), label = "tabIconScale")
  Column(
    modifier =
      Modifier
        .weight(1f)
        .height(DockLens.touchTarget)
        .clip(RoundedCornerShape(24.dp))
        .semantics { this.selected = selected;role=androidx.compose.ui.semantics.Role.Tab }
        .gelPress(onClick = onClick)
        .testTag(item.testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = item.icon,
      contentDescription = item.label,
      tint = if (selected) accentColor else fgColor.copy(alpha = 0.78f),
      modifier = Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale },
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
  val reducedMotion = LocalGlassStyle.current.reduced

  LaunchedEffect(isPlaying, energy, reducedMotion) {
    if (!isPlaying || reducedMotion) {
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
  val backdrop=LocalLiquidBackdrop.current
  if(onDraggingChanged==null && backdrop!=null && !LocalGlassStyle.current.reduced && android.os.Build.VERSION.SDK_INT>=33){
    val current by rememberUpdatedState(progress.coerceIn(0f,1f)); val seek by rememberUpdatedState(onSeek)
    com.kyant.backdrop.catalog.components.LiquidSlider({current},{seek(it)},0f..1f,0.001f,backdrop,modifier.semantics {
      progressBarRangeInfo=androidx.compose.ui.semantics.ProgressBarRangeInfo(current,0f..1f);setProgress {seek(it.coerceIn(0f,1f));true}
    }); return
  }
  GlassSlider(progress,onSeek,activeColor,trackColor,modifier,onDraggingChanged)
}

/**
 * Reusable Liquid Glass tactile pill button with AndroidLiquidGlass backdrop refraction + spring press physics.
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
    } else MaterialTheme.colorScheme.surface
  val fg = AdaptiveLuminance.adaptiveForeground(tint)

  Row(
    modifier =
      modifier
        .height(48.dp)
        .liquidGlass(
          style =
            GlassControlStyles.microChip(
              tintColor = tint,
              rimHighlightColor = Color.White.copy(alpha = 0.68f),
              isDarkBehind = isDarkTheme || highlighted,
              cornerRadius = 24.dp,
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
 * iOS 27 Liquid Glass anchored floating popover container backed by AndroidLiquidGlass thick frosted blur.
 */
@Composable
fun LiquidGlassFloatingPopover(
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val tint = MaterialTheme.colorScheme.surface
  val rimColor = if (isDarkTheme) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.92f)
  val shape = RoundedCornerShape(22.dp)
  Box(
    modifier =
      modifier
        .liquidGlass(
          style =
            GlassControlStyles.squircle(
              tintColor = tint,
              rimHighlightColor = rimColor,
              isDarkBehind = isDarkTheme,
              cornerRadius = 22.dp,
            ).copy(blurRadius = 26.dp, refractionPx = 0f, enableLens = false, enableShadow = true),
          shape = shape,
        ),
  ) {
    content()
  }
}

/**
 * Kyant0 Liquid Glass segmented control with sliding glass thumb capsule.
 */
@Composable
fun LiquidGlassSegmentedSwitch(
  options: List<String>,
  selectedIndex: Int,
  isDarkTheme: Boolean,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  testTagPrefix: String = "lg_seg",
  testTags: List<String>? = null,
) {
  if (options.isEmpty()) return
  val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)
  val containerTint = MaterialTheme.colorScheme.surface
  val activePillBg = if (isDarkTheme) Color.White.copy(alpha = 0.19f) else Color.White.copy(alpha = 0.94f)
  val fg = MaterialTheme.colorScheme.onSurface
  val subFg = fg.copy(alpha = 0.68f)

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(48.dp)
        .liquidGlass(
          style =
            GlassControlStyles.squircle(
              tintColor = containerTint,
              rimHighlightColor = if (isDarkTheme) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.90f),
              isDarkBehind = isDarkTheme,
              cornerRadius = 24.dp,
            ),
        )
        .padding(4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    options.forEachIndexed { idx, label ->
      val selected = idx == safeIndex
      val tag = testTags?.getOrNull(idx) ?: "${testTagPrefix}_$idx"
      Box(
        modifier =
          Modifier
            .weight(1f)
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) activePillBg else Color.Transparent)
            .gelPress(pressedScale = 0.96f) { onSelect(idx) }
            .padding(horizontal = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = label,
          color = if (selected) fg else subFg,
          fontSize = 13.sp,
          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
