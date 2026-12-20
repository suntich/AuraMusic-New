package com.aura.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.aura.liquidglass.LocalGlassStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/** The first list item owns the expanded heading. [state] also drives the small navigation title. */
@Composable
fun LargeTitleScaffold(
  title: String,
  state: LazyListState,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
  verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(24.dp),
  toolbarAction: (@Composable () -> Unit)? = null,
  content: LazyListScope.() -> Unit,
) {
  val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
  val threshold = with(LocalDensity.current) { 56.dp.toPx().coerceAtLeast(1f) }
  val surface = MaterialTheme.colorScheme.background
  val layer = rememberLayerBackdrop()
  val blurEdge = android.os.Build.VERSION.SDK_INT >= 31 && !LocalGlassStyle.current.reduced
  Box(Modifier.fillMaxSize().background(surface)) {
    LazyColumn(state = state, modifier = modifier.layerBackdrop(layer), verticalArrangement = verticalArrangement,
      contentPadding = PaddingValues(start = contentPadding.calculateStartPadding(direction), end = contentPadding.calculateEndPadding(direction),
        top = topInset + contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding()), content = content)
    Column(Modifier.fillMaxWidth().align(Alignment.TopCenter).graphicsLayer {
      alpha = if (state.firstVisibleItemIndex > 0) 1f else ((state.firstVisibleItemScrollOffset / threshold - 0.5f) * 2f).coerceIn(0f, 1f)
    }.then(if (blurEdge) Modifier.drawBackdrop(layer, { androidx.compose.ui.graphics.RectangleShape }, effects = { blur(3.dp.toPx()) },
      highlight = null, shadow = null) else Modifier).drawWithCache {
      val fade = Brush.verticalGradient(0f to surface.copy(alpha = 0.94f), 0.8f to surface.copy(alpha = 0.80f), 1f to surface.copy(alpha = 0f))
      onDrawBehind { drawRect(fade) }
    }.padding(top = topInset, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(title, modifier = Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
    }
    if(toolbarAction!=null) Box(Modifier.align(Alignment.TopEnd).padding(top=topInset+contentPadding.calculateTopPadding(),end=contentPadding.calculateEndPadding(direction))) {
      // Same window, sibling of the recorded list: scrolling artwork really passes beneath this button.
      CompositionLocalProvider(com.aura.liquidglass.LocalLiquidBackdrop provides layer) { toolbarAction() }
    }
  }
}
