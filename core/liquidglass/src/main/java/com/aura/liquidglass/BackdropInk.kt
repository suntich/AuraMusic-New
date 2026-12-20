package com.aura.liquidglass

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Follow Kyant's onDrawBackdrop recording approach, downsampling on the GPU before any readback. */
internal class BackdropInk(private val thumbnail:GraphicsLayer) {
  private val dirty=Channel<Unit>(Channel.CONFLATED)
  fun record(scope:DrawScope,scene:DrawScope.()->Unit) = with(scope) {
    val w=size.width;val h=size.height
    if(w<=0f || h<=0f) return@with
    thumbnail.record(size=IntSize(SIDE,SIDE)) { scale(SIDE/w,SIDE/h,Offset.Zero) { scene() } }
    dirty.trySend(Unit);Unit
  }
  suspend fun observe(tint:Color,onInk:(Color)->Unit) {
    val pixels=IntArray(SIDE*SIDE)
    for(signal in dirty){
      try {
        val bmp=thumbnail.toImageBitmap()
        val ink=withContext(Dispatchers.Default){
          bmp.readPixels(pixels);var count=0;var sum=0.0
          for(pixel in pixels) {val c=Color(pixel); if(c.alpha>.5f){sum+=tint.compositeOver(c).luminance();count++}}
          if(count==0)null else if(sum/count<.179) Color.White else Color.Black
        }
        if(ink!=null)onInk(ink)
      } catch(cancel:CancellationException){throw cancel} catch(_:RuntimeException){ /* Detached/unsupported readback: keep the existing theme ink. */ }
      delay(400L)
    }
  }
  private companion object {const val SIDE=5}
}
@Composable internal fun rememberBackdropInk(tint:Color,onInk:(Color)->Unit):BackdropInk {
  val layer=rememberGraphicsLayer();val probe=remember(layer){BackdropInk(layer)};val current by rememberUpdatedState(onInk)
  LaunchedEffect(probe,tint){probe.observe(tint){current(it)}};return probe
}
