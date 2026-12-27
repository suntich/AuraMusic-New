package com.aura.liquidglass

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Central parameters for control-layer glass only (buttons, chips, menus).
 * Content surfaces keep using solid/tonal theme surfaces; no nested glass.
 */
object GlassControlStyles {
  val circleBlur: Dp = 14.dp
  const val circleRefractionPx: Float = 10f
  val chipBlur: Dp = 10.dp
  const val chipRefractionPx: Float = 6f

  fun squircle(
    tintColor: androidx.compose.ui.graphics.Color,
    rimHighlightColor: androidx.compose.ui.graphics.Color,
    isDarkBehind: Boolean,
    cornerRadius: Dp = 14.dp,
  ): LiquidGlassStyle =
    LiquidGlassStyle(
      cornerRadius = cornerRadius,
      tintColor = tintColor,
      rimHighlightColor = rimHighlightColor,
      blurRadius = circleBlur,
      refractionPx = circleRefractionPx,
      enableShadow = false,
      isDarkBehind = isDarkBehind,
    )

  fun microChip(
    tintColor: androidx.compose.ui.graphics.Color,
    rimHighlightColor: androidx.compose.ui.graphics.Color,
    isDarkBehind: Boolean,
    cornerRadius: Dp = 10.dp,
  ): LiquidGlassStyle =
    squircle(
      tintColor = tintColor,
      rimHighlightColor = rimHighlightColor,
      isDarkBehind = isDarkBehind,
      cornerRadius = cornerRadius,
    ).copy(blurRadius = chipBlur, refractionPx = chipRefractionPx)

  fun circular(
    tintColor: androidx.compose.ui.graphics.Color,
    rimHighlightColor: androidx.compose.ui.graphics.Color,
    isDarkBehind: Boolean,
    radius: Dp,
  ): LiquidGlassStyle = squircle(tintColor, rimHighlightColor, isDarkBehind, radius)
}
