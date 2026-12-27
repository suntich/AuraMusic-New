package com.aura.liquidglass

import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.kyant.backdrop.backdrops.*
import kotlin.math.roundToInt

/** A moving control layer samples the track only; foreground glyphs never enter the optical pass. */
@Composable fun GlassSegmentedControl(labels:List<String>,selected:Int,onSelect:(Int)->Unit,modifier:Modifier=Modifier,tags:List<String> = emptyList()) {
  if(labels.isEmpty())return
  val src=rememberLayerBackdrop();val initial=selected.coerceIn(labels.indices);val reduced=LocalGlassStyle.current.reduced
  val animated=remember(labels.size){Animatable(initial.toFloat())}; var finger by remember { mutableFloatStateOf(initial.toFloat()) };var drag by remember {mutableStateOf(false)}
  LaunchedEffect(initial,drag,reduced){if(!drag){if(reduced) animated.snapTo(initial.toFloat()) else animated.animateTo(initial.toFloat(),spring(.8f,400f))}}
  val rtl=LocalLayoutDirection.current==LayoutDirection.Rtl;val direction=if(rtl)-1 else 1
  val surface=MaterialTheme.colorScheme.surfaceContainer
  BoxWithConstraints(modifier.fillMaxWidth().height(48.dp).clip(CircleShape)) {
    val cell=maxWidth/labels.size;val px=with(LocalDensity.current){cell.toPx().coerceAtLeast(1f)}
    Box(Modifier.fillMaxSize().draggable(rememberDraggableState { delta->finger=(finger+direction*delta/px).coerceIn(0f,labels.lastIndex.toFloat()) },Orientation.Horizontal,
      onDragStarted={pos->finger=((if(rtl) labels.size-pos.x/px else pos.x/px)-.5f).coerceIn(0f,labels.lastIndex.toFloat());drag=true},onDragStopped={animated.snapTo(finger);drag=false;onSelect(finger.roundToInt().coerceIn(labels.indices))})) {
      Box(Modifier.matchParentSize().layerBackdrop(src).background(surface))
      if(selected in labels.indices || drag) Box(Modifier.width(cell).fillMaxHeight().graphicsLayer { translationX=direction*px*(if(drag)finger else animated.value) }.padding(3.dp)
        .let { if(reduced) it.background(MaterialTheme.colorScheme.primary.copy(alpha=.15f),CircleShape) else it.liquidGlass(GlassControlStyles.circular(tintColor=surface, rimHighlightColor=surface, isDarkBehind=true, radius=24.dp),CircleShape,backdrop=src) })
      Row(Modifier.fillMaxSize().selectableGroup()) {
        labels.forEachIndexed { i,label->Box(Modifier.weight(1f).fillMaxHeight().selectable(i==selected,role=Role.Tab,onClick={onSelect(i)}).then(tags.getOrNull(i)?.let{Modifier.testTag(it)} ?: Modifier),contentAlignment=Alignment.Center){ Text(label,color=MaterialTheme.colorScheme.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelLarge) } }
      }
    }
  }
}
