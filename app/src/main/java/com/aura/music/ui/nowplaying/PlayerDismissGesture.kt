package com.aura.music.ui.nowplaying

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** Carries only displacement; the caller owns navigation. Cancellation always rolls back. */
@Composable internal fun Modifier.playerDismissDrag(key: Any?, onDistance: (Float) -> Unit, onDismiss: () -> Unit): Modifier {
  val move by rememberUpdatedState(onDistance)
  val dismiss by rememberUpdatedState(onDismiss)
  return pointerInput(key) {
    val threshold = 72.dp.toPx()
    var distance = 0f
    try {
      detectVerticalDragGestures(
        onDragStart = { distance = 0f },
        onDragCancel = { distance = 0f; move(0f) },
        onDragEnd = {
          val committed = distance >= threshold
          distance = 0f; move(0f)
          if (committed) dismiss()
        },
      ) { _, delta -> distance = (distance + delta).coerceAtLeast(0f); move(distance) }
    } finally { if (distance != 0f) move(0f) }
  }
}
