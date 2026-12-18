package com.aura.liquidglass

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun glassLevel(raw: Float): Float = if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0.5f

class GlassStyle private constructor(val tintAlpha: Float, val blurRadius: Dp, val lensStrength: Float, val reduced: Boolean) {
  companion object {
    fun resolve(level: Float, reduceTransparency: Boolean, reduceMotion: Boolean): GlassStyle {
      val t = glassLevel(level)
      return GlassStyle(if (reduceTransparency) 1f else 0.16f + 0.84f * t,
        if (reduceTransparency || reduceMotion) 0.dp else (6f + 14f * t).dp,
        if (reduceTransparency || reduceMotion) 0f else 16f * (1f - t), reduceTransparency || reduceMotion)
    }
  }
}
val LocalGlassStyle = staticCompositionLocalOf { GlassStyle.resolve(0.5f, false, false) }
