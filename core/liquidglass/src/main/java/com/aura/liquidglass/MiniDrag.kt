package com.aura.liquidglass

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Lock a gesture to one axis; a cancelled pointer stream must never skip or open. */
@Composable fun Modifier.miniDrag(enabled:Boolean, previous:(()->Unit)?, next:()->Unit,
  offset:((Float)->Unit)?, finish:((Boolean)->Unit)?):Modifier {
  val prev by rememberUpdatedState(previous); val advance by rememberUpdatedState(next)
  val move by rememberUpdatedState(offset); val end by rememberUpdatedState(finish)
  return pointerInput(enabled,previous!=null,offset!=null) {
    var horizontal=false;var locked=false;var amount=0f
    val threshold=56.dp.toPx()
    detectDragGestures(onDragStart={locked=false;amount=0f},onDragCancel={ if(locked && !horizontal) end?.invoke(false) },onDragEnd={
      if(locked && horizontal && enabled && abs(amount)>=threshold){if(amount<0) advance() else prev?.invoke()}
      else if(locked && !horizontal) end?.invoke(amount<=-threshold)
    }) { change,delta ->
      if(!locked){ horizontal=abs(delta.x)>abs(delta.y);locked=true }
      if(horizontal && enabled && prev!=null){ amount+=delta.x;change.consume() }
      else if(!horizontal && move!=null){amount=(amount+delta.y).coerceAtMost(0f);move?.invoke(-amount);change.consume()}
    }
  }
}
