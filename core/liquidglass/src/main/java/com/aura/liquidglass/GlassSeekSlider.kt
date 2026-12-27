package com.aura.liquidglass

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.kyant.backdrop.backdrops.*
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.*
import kotlin.math.roundToInt

/** Seek commits once, not once per move. The optical thumb samples the independent time track. */
@Composable fun GlassSlider(value:Float, onCommit:(Float)->Unit, active:Color, inactive:Color,
  modifier:Modifier=Modifier, onPreview:((Boolean,Float)->Unit)?=null){
  val commit by rememberUpdatedState(onCommit);val preview by rememberUpdatedState(onPreview)
  val current by rememberUpdatedState(if(value.isFinite())value.coerceIn(0f,1f) else 0f)
  var drag by remember { mutableStateOf(false) };var finger by remember {mutableFloatStateOf(0f)}
  val rtl=LocalLayoutDirection.current==LayoutDirection.Rtl;val density=LocalDensity.current
  val radius=with(density){14.dp.toPx()};val source=rememberLayerBackdrop();val under=LocalLiquidBackdrop.current
  val material=LocalGlassStyle.current; val tier=material.tier(android.os.Build.VERSION.SDK_INT,true)
  val combined=if(under==null) source else rememberCombinedBackdrop(under,source)
  val scale=animateFloatAsState(if(drag && !material.reduced) 1.16f else 1f,spring(.8f,400f),label="seekPressure")
  fun ratio(x:Float,width:Int):Float {val f=((x-radius)/(width-2*radius).coerceAtLeast(1f)).coerceIn(0f,1f);return if(rtl)1f-f else f}
  BoxWithConstraints(modifier.fillMaxWidth().heightIn(min=48.dp).testTag("gel_progress_slider").semantics {
    progressBarRangeInfo=ProgressBarRangeInfo(current,0f..1f);setProgress{if(it.isFinite()){commit(it.coerceIn(0f,1f));true}else false}
  }.pointerInput(rtl,radius){detectTapGestures{commit(ratio(it.x,size.width))}}
    .pointerInput(rtl,radius){detectHorizontalDragGestures(onDragStart={drag=true;finger=ratio(it.x,size.width);preview?.invoke(true,finger)},
      onDragEnd={drag=false;preview?.invoke(false,finger);commit(finger)},onDragCancel={drag=false;preview?.invoke(false,current)}){p,_->p.consume();finger=ratio(p.position.x,size.width);preview?.invoke(true,finger)}},contentAlignment=Alignment.CenterStart){
    val width=constraints.maxWidth.toFloat();val travel=(width-2*radius).coerceAtLeast(0f)
    Canvas(Modifier.fillMaxWidth().height(if (drag) 8.dp else 6.dp).padding(horizontal=14.dp).layerBackdrop(source)) {
      val fraction=if(drag)finger else current;val r=CornerRadius(size.height/2)
      drawRoundRect(inactive,cornerRadius=r);val w=size.width*fraction
      drawRoundRect(active,topLeft=androidx.compose.ui.geometry.Offset(if(rtl)size.width-w else 0f,0f),size=Size(w,size.height),cornerRadius=r)
    }
    val thumb=Modifier.size(28.dp,20.dp).graphicsLayer {
      translationX=(if(rtl)-1 else 1)*travel*(if(drag)finger else current);scaleX=scale.value;scaleY=scale.value
    }
    Box(if(tier==OpticalTier.SOLID)thumb.background(active,CircleShape) else thumb.drawBackdrop(combined,{CircleShape},effects={
      try {blur(2.dp.toPx());if(tier==OpticalTier.LENS)lens(6.dp.toPx(),material.lensStrength,chromaticAberration=drag)}
      catch(_:RuntimeException){renderEffect=null;padding=0f}
    },onDrawSurface={drawRect(active.copy(alpha=.32f))}))
  }
}
