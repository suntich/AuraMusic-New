package com.aura.liquidglass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** Only read inside a separately drawn popup/dialog, never in its source scene. */
val LocalWindowBackdrop = androidx.compose.runtime.staticCompositionLocalOf<com.kyant.backdrop.Backdrop?> { null }

/** Record the scene once at the host boundary. Only siblings above it may sample this layer. */
@Composable
fun LiquidGlassHost(
  modifier: Modifier = Modifier,
  scene: @Composable BoxScope.() -> Unit,
  controls: @Composable BoxScope.() -> Unit,
) {
  val source = rememberLayerBackdrop()
  Box(modifier) {
    Box(Modifier.fillMaxSize().layerBackdrop(source)) {
      CompositionLocalProvider(LocalLiquidBackdrop provides null,LocalWindowBackdrop provides source) { scene() }
    }
    CompositionLocalProvider(LocalLiquidBackdrop provides source,LocalWindowBackdrop provides source) { controls() }
  }
}
