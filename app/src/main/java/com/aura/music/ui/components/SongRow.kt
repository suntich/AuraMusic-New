package com.aura.music.ui.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.liquidglass.LiquidGlassFloatingPopover

/** Swipe right to toggle favorite, left for queue choices. [content] supplies artwork and metadata. */
@Composable
fun SongRow(dark: Boolean, onPlay: () -> Unit, onFavorite: () -> Unit, onNext: () -> Unit,
  onAppend: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
  val s = LocalAuraStrings.current
  var menu by remember { mutableStateOf(false) }
  var offset by remember { mutableFloatStateOf(0f) }
  val favorite by rememberUpdatedState(onFavorite)
  val actions = listOf(s.nextAction to onNext, s.appendAction to onAppend, s.favoriteLabel to onFavorite)
  Box(modifier) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics {
      customActions = actions.map { (label, action) -> CustomAccessibilityAction(label) { action(); true } }
    }.pointerInput(Unit) {
      val threshold = 56.dp.toPx()
      detectHorizontalDragGestures(onDragEnd = {
        if (offset >= threshold) favorite() else if (offset <= -threshold) menu = true
        offset = 0f
      }, onDragCancel = { offset = 0f }) { change, delta ->
        change.consume(); offset = (offset + delta).coerceIn(-threshold * 1.5f, threshold * 1.5f)
      }
    }.graphicsLayer { translationX = offset * 0.5f }.combinedClickable(onClick = onPlay, onLongClick = { menu = true })
      .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, content = content)
    GlassMenu(menu, { menu = false }, dark, actions)
  }
}

/** Anchor by placing inside the same Box as the trigger. Each action dismisses before dispatch. */
@Composable fun GlassMenu(expanded: Boolean, onDismiss: () -> Unit, dark: Boolean, actions: List<Pair<String, () -> Unit>>) {
  val behind=com.aura.liquidglass.LocalWindowBackdrop.current ?: com.aura.liquidglass.LocalLiquidBackdrop.current
  DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = com.aura.music.ui.theme.AuraColorTokens.Transparent,
    shadowElevation = 0.dp, tonalElevation = 0.dp) {
    CompositionLocalProvider(com.aura.liquidglass.LocalLiquidBackdrop provides behind) { LiquidGlassFloatingPopover(dark) {
      Column { actions.forEach { (label, action) -> DropdownMenuItem(text = { Text(label) }, onClick = { onDismiss(); action() }) } }
    } }
  }
}
