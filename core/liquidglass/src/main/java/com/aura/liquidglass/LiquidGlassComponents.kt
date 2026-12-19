package com.aura.liquidglass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.key.*
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.roundToInt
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
import com.kyant.backdrop.catalog.components.LiquidBottomTab
import com.kyant.backdrop.catalog.components.LiquidBottomTabs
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
    LiquidGlassStyle(
      cornerRadius = 32.dp,
      tintColor = tintColor,
      rimHighlightColor = if (isDarkTheme) Color(0x72FFFFFF) else Color(0xC0FFFFFF),
      blurRadius = 16.dp,
      refractionPx = 14f,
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
      if (!compact && miniPlayer != null) GlassMiniPlayer(miniPlayer, glassStyle.copy(tintColor = miniTint ?: tintColor), tilt, scrollOffsetPx,
        onOpenNowPlaying, onTogglePlayPause, onSkipNext,gestures, artworkContent)
      Row(Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio=0.8f, stiffness=400f)), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (compact) {
          val current = tabs.firstOrNull { it.id == selectedNavId } ?: tabs.firstOrNull()
          if(current != null) IconButton({ manualExpand = true }, Modifier.size(48.dp).liquidGlass(glassStyle, CircleShape).testTag(current.testTag)) { Icon(current.icon,current.label) }
          if(miniPlayer != null) Row(Modifier.weight(1f).height(48.dp).then(gestures).liquidGlass(glassStyle.copy(tintColor=miniTint ?: tintColor)).gelPress(onClick=onOpenNowPlaying),verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.padding(start=4.dp).size(40.dp).clip(RoundedCornerShape(8.dp))) { artworkContent() }
            Text(miniPlayer.title,Modifier.weight(1f).padding(start=4.dp),maxLines=1,overflow=TextOverflow.Ellipsis)
            IconButton(onTogglePlayPause) { Icon(if(miniPlayer.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, miniPlayer.title) }
          } else Spacer(Modifier.weight(1f))
        } else Box(Modifier.weight(1f)) { GlassTabBar(tabs, selectedNavId, onSelectNav, false, glassStyle, tilt, scrollOffsetPx) }
        if(search != null) IconButton({ onSelectNav(search.id) },Modifier.size(48.dp).liquidGlass(glassStyle,CircleShape).testTag(search.testTag)) {
          Icon(search.icon,search.label,tint=if(selectedNavId==search.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        }
      }
    }
  }
}

/** Standalone mini-player; [artworkContent] draws media, callbacks own transport. */
@Composable fun GlassMiniPlayer(miniPlayer: MiniPlayerDockState, glassStyle: LiquidGlassStyle, tilt: DeviceTilt,
  scrollOffsetPx: Float, onOpenNowPlaying: () -> Unit, onTogglePlayPause: () -> Unit, onSkipNext: () -> Unit,
  gestures:Modifier = Modifier, artworkContent: @Composable () -> Unit) {
  val style=LocalGlassStyle.current
  var sampled by remember(style,glassStyle.tintColor) { mutableStateOf<Color?>(null) }
  val fgColor = sampled ?: AdaptiveLuminance.adaptiveForeground(glassStyle.tintColor)
  val secondaryColor = fgColor
  val accentColor = MaterialTheme.colorScheme.primary
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(64.dp)
        .then(gestures)
        .liquidGlass(style = glassStyle, tilt = tilt, scrollOffset = scrollOffsetPx,onSampledInk={sampled=it})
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

/** Floating navigation capsule; [isScrolledDown] selects the compact presentation. */
@Composable fun GlassTabBar(navItems: List<DockNavItem>, selectedNavId: String, onSelectNav: (String) -> Unit,
  isScrolledDown: Boolean, glassStyle: LiquidGlassStyle, tilt: DeviceTilt, scrollOffsetPx: Float) {
  val fgColor = AdaptiveLuminance.adaptiveForeground(glassStyle.tintColor)
  val accentColor = MaterialTheme.colorScheme.primary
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

  if (navItems.isEmpty()) return
  val selected = navItems.indexOfFirst { it.id == selectedNavId }
  if(selected<0){
    Row(Modifier.fillMaxWidth().height(navHeight).liquidGlass(glassStyle).testTag("liquid_nav_capsule")) {
      navItems.forEach { item -> LiquidNavPillItem(item,false,true,fgColor,accentColor){onSelectNav(item.id)} }
    };return
  }
  val reduced = LocalGlassStyle.current.reduced
  val backdrop = LocalLiquidBackdrop.current
  if (!reduced && backdrop != null && android.os.Build.VERSION.SDK_INT >= 33) {
    val index by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelectNav)
    LiquidBottomTabs({index},{ i -> navItems.getOrNull(i)?.let { select(it.id) } }, backdrop, navItems.size,
      Modifier.fillMaxWidth().padding(horizontal=navHorizontalPadding).tabFeedback(navItems.size,selected).testTag("liquid_nav_capsule").onPreviewKeyEvent { event ->
        val step=when(event.key){Key.DirectionLeft -> -1; Key.DirectionRight -> 1; else -> 0}
        if(step!=0 && event.type==KeyEventType.KeyDown){select(navItems[(index+step).coerceIn(navItems.indices)].id);true}else false
      }) {
      navItems.forEachIndexed { i,item -> LiquidBottomTab({select(item.id)},Modifier.testTag(item.testTag).semantics { this.selected = i==index }) {
        Icon(item.icon,item.label,Modifier.size(22.dp),tint=fgColor)
        if(!isScrolledDown) Text(item.label,style=MaterialTheme.typography.labelSmall,color=fgColor,maxLines=1)
      } }
    }; return
  }
  val labels = rememberLayerBackdrop()
  BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal=navHorizontalPadding).height(navHeight),
    contentAlignment=Alignment.CenterStart) {
    val glass=LocalGlassStyle.current
    val cell = maxWidth / navItems.size
    val px = with(LocalDensity.current) { cell.toPx().coerceAtLeast(1f) }
    var dragging by remember(navItems.size) { mutableStateOf(false) }
    var finger by remember { mutableStateOf(0f) }
    val index = if(dragging) finger else selected.toFloat()
    val animated by animateFloatAsState(index, animationSpec=if(dragging || reduced) androidx.compose.animation.core.snap() else spring(.78f,420f),label="dockLens")
    val growth by animateFloatAsState(if(dragging && !reduced) 1.09f else 1f, spring(.8f,400f),label="dockPressure")
    val last = navItems.lastIndex.toFloat()
    val state = rememberDraggableState { delta -> finger=(finger+delta/px).coerceIn(-1f,last+1f) }
    Box(Modifier.fillMaxWidth().height(navHeight).draggable(state,Orientation.Horizontal,
      onDragStarted={ pos -> finger=(pos.x/px-.5f).coerceIn(-.5f,last+.5f); dragging=true },
      onDragStopped={ velocity -> val target=(finger+(velocity/px*.075f).coerceIn(-.75f,.75f)).roundToInt().coerceIn(navItems.indices)
        dragging=false; onSelectNav(navItems[target].id) }).onPreviewKeyEvent { e ->
          if(e.type!=KeyEventType.KeyDown || e.key !in listOf(Key.DirectionLeft,Key.DirectionRight)) false
          else { onSelectNav(navItems[(selected+if(e.key==Key.DirectionRight) 1 else -1).coerceIn(navItems.indices)].id); true }
        },contentAlignment=Alignment.CenterStart) {
      Row(Modifier.fillMaxWidth().height(navHeight).layerBackdrop(labels).liquidGlass(style=glassStyle,tilt=tilt,scrollOffset=scrollOffsetPx)
        .testTag("liquid_nav_capsule"),verticalAlignment=Alignment.CenterVertically) {
        navItems.forEach { item -> LiquidNavPillItem(item,item.id==selectedNavId,!isScrolledDown,fgColor,accentColor) { onSelectNav(item.id) } }
      }
      val x=animated.coerceIn(0f,last)+(animated-animated.coerceIn(0f,last))*.18f
      val lens=Modifier.offset { IntOffset((x*px).roundToInt(),0) }.width(cell).height(48.dp).padding(horizontal=3.dp)
        .graphicsLayer { scaleX=growth.coerceIn(.96f,1.12f); scaleY=scaleX }
      Box(lens.background(accentColor.copy(alpha=.13f),CircleShape))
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
  Column(
    modifier =
      Modifier
        .weight(1f)
        .height(48.dp)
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
  val backdrop=LocalLiquidBackdrop.current
  if(onDraggingChanged==null && backdrop!=null && !LocalGlassStyle.current.reduced && android.os.Build.VERSION.SDK_INT>=33){
    val current by rememberUpdatedState(progress.coerceIn(0f,1f)); val seek by rememberUpdatedState(onSeek)
    com.kyant.backdrop.catalog.components.LiquidSlider({current},{seek(it)},0f..1f,0.001f,backdrop,modifier.semantics {
      progressBarRangeInfo=androidx.compose.ui.semantics.ProgressBarRangeInfo(current,0f..1f);setProgress {seek(it.coerceIn(0f,1f));true}
    }); return
  }
  var isDragging by remember { mutableStateOf(false) }
  var dragProgress by remember { mutableStateOf(progress) }
  val displayed = (if (isDragging) dragProgress else progress).coerceIn(0f, 1f)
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
        .height(32.dp)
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
            colors = listOf(activeColor.copy(alpha = 0.90f), activeColor),
          ),
        size = Size(activeW.coerceAtMost(size.width), size.height),
        cornerRadius = radius,
      )
      drawCircle(
        color = Color.White,
        radius = if (isDragging) size.height * 0.85f else size.height * 0.72f,
        center = Offset(activeW.coerceIn(size.height * 0.5f, (size.width - size.height * 0.5f).coerceAtLeast(size.height * 0.5f)), size.height / 2f),
      )
    }
  }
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
            LiquidGlassStyle(
              cornerRadius = 24.dp,
              tintColor = tint,
              blurRadius = 12.dp,
              refractionPx = 12f,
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
            LiquidGlassStyle(
              cornerRadius = 22.dp,
              tintColor = tint,
              rimHighlightColor = rimColor,
              blurRadius = 26.dp,
              refractionPx = 0f,
              enableLens = false,
              enableShadow = true,
              isDarkBehind = isDarkTheme,
            ),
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
            LiquidGlassStyle(
              cornerRadius = 24.dp,
              tintColor = containerTint,
              rimHighlightColor = if (isDarkTheme) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.90f),
              blurRadius = 16.dp,
              refractionPx = 8f,
              isDarkBehind = isDarkTheme,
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

