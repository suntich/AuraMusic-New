package com.aura.liquidglass

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Observe crossings without consuming motion or altering the upstream drag physics. */
@Composable internal fun Modifier.tabFeedback(count:Int,selected:Int):Modifier {
  val haptics=LocalHapticFeedback.current;val rtl=LocalLayoutDirection.current==LayoutDirection.Rtl
  val active=rememberUpdatedState(selected)
  return pointerInput(count,haptics,rtl){
    val pad=4.dp.toPx()
    awaitEachGesture {
      val down=awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
      val width=(size.width-2*pad).coerceAtLeast(1f)
      fun index(x:Float):Int { val i=((x-pad)/width*count).toInt().coerceIn(0,count-1);return if(rtl)count-1-i else i }
      var last=index(down.position.x);val onLens=last==active.value
      do { val event=awaitPointerEvent(PointerEventPass.Final);val point=event.changes.firstOrNull {it.id==down.id} ?: break
        val next=index(point.position.x);if(point.pressed && onLens && last!=next) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        last=next
      }while(point.pressed)
    }
  }
}
