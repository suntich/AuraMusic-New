package com.aura.liquidglass

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.backdrops.*

/** No blur here: the captured symbols and track must remain legible through the moving lens. */
internal fun Modifier.focusLens(source:Backdrop,strength:Float)=drawBackdrop(source,{ CircleShape },effects={
  val radius=strength.coerceIn(1f,22f); lens(radius,radius*1.6f,depthEffect=true,chromaticAberration=true)
},shadow=null)

@Composable
fun OpticalSwitch(checked:Boolean,onCheckedChange:(Boolean)->Unit,modifier:Modifier=Modifier) {
  val sampled=rememberLayerBackdrop(); val glass=LocalGlassStyle.current
  val travel=with(LocalDensity.current){22.dp.toPx()}; var drag by remember { mutableStateOf<Float?>(null) }
  val fraction by animateFloatAsState(drag ?: if(checked) 1f else 0f,
    if(drag!=null || glass.reduced) snap() else spring(.82f,420f),label="switchThumb")
  val track=if(checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
  val ink=if(checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
  Box(modifier.size(56.dp,48.dp).toggleable(checked,role=Role.Switch,onValueChange=onCheckedChange)
    .draggable(rememberDraggableState { delta -> drag=((drag ?: fraction)+delta/travel).coerceIn(-.12f,1.12f) },Orientation.Horizontal,
      onDragStarted={ drag=fraction },onDragStopped={ v -> val target=(drag ?: fraction)+(v/travel*.04f).coerceIn(-.3f,.3f); drag=null; onCheckedChange(target>=.5f) }),contentAlignment=Alignment.CenterStart) {
    Box(Modifier.size(54.dp,32.dp).layerBackdrop(sampled).background(track,CircleShape))
    val thumb=Modifier.offset(x=3.dp+22.dp*fraction).size(26.dp).graphicsLayer { scaleX=if(drag!=null && !glass.reduced) 1.10f else 1f }
    Box(if(!glass.reduced && Build.VERSION.SDK_INT>=33 && glass.lensStrength>0) thumb.focusLens(sampled,glass.lensStrength).background(ink.copy(alpha=.48f),CircleShape) else thumb.background(ink,CircleShape))
  }
}
