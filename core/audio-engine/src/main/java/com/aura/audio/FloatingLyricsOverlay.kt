package com.aura.audio

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.roundToInt

data class FloatingLyricState(
  val primaryLine: String = "AuraMusic",
  val subLine: String = "",
  val locked: Boolean = false,
  val isDarkTheme: Boolean = true,
)

/**
 * Manages the optional Liquid Glass Floating Desktop Lyrics Window.
 * Only activates when explicitly enabled by the user and overlay permission is granted.
 */
class FloatingLyricsOverlay(private val context: Context) {
  private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
  private val state = MutableStateFlow(FloatingLyricState())
  private var overlayView: ComposeView? = null
  private var layoutParams: WindowManager.LayoutParams? = null
  private var lifecycleOwner: OverlayLifecycleOwner? = null

  fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

  fun createOverlayPermissionIntent(): Intent =
    Intent(
      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
      Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  fun show(isDarkTheme: Boolean, locked: Boolean) {
    if (!canDrawOverlays()) return
    state.value = state.value.copy(isDarkTheme = isDarkTheme, locked = locked)
    if (overlayView != null) {
      updateFlags(locked)
      return
    }

    val type =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
      }

    val params =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        type,
        buildFlags(locked),
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        y = 140
      }

    val owner = OverlayLifecycleOwner().also { it.start() }
    val view =
      ComposeView(context).apply {
        setViewTreeLifecycleOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setContent {
          val current by state.collectAsState()
          FloatingGlassLyricCard(
            state = current,
            onDrag = { dx, dy ->
              if (!current.locked) {
                params.x += dx.roundToInt()
                params.y += dy.roundToInt()
                runCatching { windowManager.updateViewLayout(this, params) }
              }
            },
            onToggleLock = {
              val nextLock = !state.value.locked
              state.value = state.value.copy(locked = nextLock)
              updateFlags(nextLock)
            },
          )
        }
      }

    layoutParams = params
    lifecycleOwner = owner
    overlayView = view
    runCatching { windowManager.addView(view, params) }
  }

  fun updateText(primary: String, sub: String = "") {
    state.value = state.value.copy(primaryLine = primary, subLine = sub)
  }

  fun setLocked(locked: Boolean) {
    state.value = state.value.copy(locked = locked)
    updateFlags(locked)
  }

  fun dismiss() {
    overlayView?.let { v ->
      runCatching { windowManager.removeView(v) }
    }
    lifecycleOwner?.stop()
    overlayView = null
    lifecycleOwner = null
    layoutParams = null
  }

  private fun updateFlags(locked: Boolean) {
    val view = overlayView ?: return
    val params = layoutParams ?: return
    params.flags = buildFlags(locked)
    runCatching { windowManager.updateViewLayout(view, params) }
  }

  private fun buildFlags(locked: Boolean): Int {
    val base =
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
    return if (locked) base or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else base
  }
}

@Composable
private fun FloatingGlassLyricCard(
  state: FloatingLyricState,
  onDrag: (Float, Float) -> Unit,
  onToggleLock: () -> Unit,
) {
  val bg =
    if (state.isDarkTheme) {
      Brush.verticalGradient(listOf(Color(0xD8171B26), Color(0xC810131C)))
    } else {
      Brush.verticalGradient(listOf(Color(0xE8FFFFFF), Color(0xD8EDF1F9)))
    }
  val fg = if (state.isDarkTheme) Color.White else Color(0xFF10131C)

  Row(
    modifier =
      Modifier
        .clip(RoundedCornerShape(24.dp))
        .background(bg)
        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
        .pointerInput(state.locked) {
          if (!state.locked) {
            detectDragGestures { change, dragAmount ->
              change.consume()
              onDrag(dragAmount.x, dragAmount.y)
            }
          }
        }
        .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    Column(modifier = Modifier.weight(1f, fill = false)) {
      Text(
        text = state.primaryLine,
        color = fg,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (state.subLine.isNotBlank()) {
        Text(
          text = state.subLine,
          color = fg.copy(alpha = 0.72f),
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (!state.locked) {
      Spacer(Modifier.width(8.dp))
      IconButton(onClick = onToggleLock, modifier = Modifier.size(36.dp)) {
        Icon(
          imageVector = if (state.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
          contentDescription = "Lock floating lyrics",
          tint = fg.copy(alpha = 0.78f),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
  private val registry = LifecycleRegistry(this)
  private val savedStateController = SavedStateRegistryController.create(this)

  override val lifecycle: Lifecycle
    get() = registry

  override val savedStateRegistry: SavedStateRegistry
    get() = savedStateController.savedStateRegistry

  fun start() {
    savedStateController.performRestore(null)
    registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
  }

  fun stop() {
    registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
  }
}
