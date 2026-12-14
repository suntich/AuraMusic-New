package com.aura.liquidglass

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class DeviceTilt(val x: Float = 0.18f, val y: Float = -0.25f)

@Immutable
data class LiquidGlassStyle(
  val cornerRadius: Dp = 28.dp,
  val tintColor: Color = Color(0xCC1A1D28),
  val rimHighlightColor: Color = Color(0x66FFFFFF),
  val blurRadius: Dp = 24.dp,
  val refractionPx: Float = 14f,
  val dispersionPx: Float = 3.2f,
  val isDarkBehind: Boolean = true,
)

/**
 * Observes accelerometer/gravity tilt angles with exponential smoothing so Liquid Glass
 * specular highlights shimmer realistically when tilting the phone.
 */
@Composable
fun rememberDeviceTiltState(): State<DeviceTilt> {
  val context = LocalContext.current
  val tiltState = remember { mutableStateOf(DeviceTilt()) }

  DisposableEffect(context) {
    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val sensor =
      sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    if (sensorManager == null || sensor == null) {
      return@DisposableEffect onDispose {}
    }

    var smoothX = 0.18f
    var smoothY = -0.25f
    val listener =
      object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
          val rawX = (event.values.getOrElse(0) { 0f } / 9.81f).coerceIn(-1f, 1f)
          val rawY = (event.values.getOrElse(1) { 0f } / 9.81f).coerceIn(-1f, 1f)
          smoothX = smoothX * 0.85f + rawX * 0.15f
          smoothY = smoothY * 0.85f + rawY * 0.15f
          tiltState.value = DeviceTilt(x = smoothX, y = smoothY)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
      }

    sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
    onDispose { sensorManager.unregisterListener(listener) }
  }

  return tiltState
}

/**
 * Adaptive luminance calculator: picks high-contrast foreground ink based on background brightness.
 */
object AdaptiveLuminance {
  fun isDarkColor(color: Color): Boolean = color.luminance() < 0.44f

  fun adaptiveForeground(background: Color): Color =
    if (isDarkColor(background)) Color(0xFFF7F8FC) else Color(0xFF10131C)

  fun adaptiveSecondaryForeground(background: Color): Color =
    if (isDarkColor(background)) Color(0xB8E6EAF5) else Color(0x991C2030)
}

/**
 * Applies iOS 27 Liquid Glass styling to any composable surface:
 * - Android 13+ (API 33+): AGSL RuntimeShader edge refraction, chromatic dispersion, and dynamic specular rim
 * - Android 12 (API 31-32): RenderEffect blur + luminous rim gradient
 * - Android 7-11 (API 24-30): Frosted multi-stop translucent gradient + crisp rim stroke
 */
fun Modifier.liquidGlass(
  style: LiquidGlassStyle = LiquidGlassStyle(),
  shape: Shape = RoundedCornerShape(style.cornerRadius),
  tilt: DeviceTilt = DeviceTilt(),
  scrollOffset: Float = 0f,
  applyBackdropBlurEffect: Boolean = false,
): Modifier = composed {
  val density = LocalDensity.current
  val radiusPx = with(density) { style.cornerRadius.toPx() }
  val blurPx = with(density) { style.blurRadius.toPx() }

  val baseModifier =
    this.clip(shape).let { mod ->
      if (applyBackdropBlurEffect && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        mod.graphicsLayer {
          renderEffect =
            RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
              .asComposeRenderEffect()
        }
      } else {
        mod
      }
    }

  val overlayShader =
    remember {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        LiquidGlassShader.createLiquidGlassOverlayShader()
      } else {
        null
      }
    }

  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && overlayShader != null) {
    baseModifier.drawBehind {
      val w = size.width
      val h = size.height
      if (w >= 1f && h >= 1f) {
        val ok =
          runCatching {
            overlayShader.setFloatUniform("uResolution", w, h)
            overlayShader.setFloatUniform("uCapsuleA", w * 0.5f, h * 0.5f, w * 0.5f, h * 0.5f)
            overlayShader.setFloatUniform("uRadiusA", radiusPx.coerceAtMost(minOf(w, h) * 0.5f))
            overlayShader.setFloatUniform("uCapsuleB", 0f, 0f, 0f, 0f)
            overlayShader.setFloatUniform("uRadiusB", 0f)
            overlayShader.setFloatUniform("uMergeSmoothK", 0f)
            overlayShader.setFloatUniform("uTilt", tilt.x, tilt.y)
            overlayShader.setFloatUniform("uScrollOffset", scrollOffset)
            overlayShader.setFloatUniform(
              "uTintColor",
              style.tintColor.red,
              style.tintColor.green,
              style.tintColor.blue,
              style.tintColor.alpha,
            )
            overlayShader.setFloatUniform("uIsDarkBehind", if (style.isDarkBehind) 1f else 0f)
            drawRect(brush = ShaderBrush(overlayShader))
          }.isSuccess
        if (!ok) {
          drawRect(color = style.tintColor.copy(alpha = (style.tintColor.alpha * 0.45f).coerceIn(0.15f, 0.8f)))
        }
      }
    }
  } else {
    val topAlpha = if (style.isDarkBehind) 0.22f else 0.78f
    val bottomAlpha = if (style.isDarkBehind) 0.12f else 0.58f
    baseModifier
      .background(
        brush =
          Brush.verticalGradient(
            colors =
              listOf(
                style.tintColor.copy(alpha = (style.tintColor.alpha * topAlpha).coerceIn(0.14f, 0.88f)),
                style.tintColor.copy(alpha = (style.tintColor.alpha * bottomAlpha).coerceIn(0.10f, 0.78f)),
              )
          ),
        shape = shape,
      )
      .border(
        width = 0.75.dp,
        brush =
          Brush.linearGradient(
            colors =
              listOf(
                style.rimHighlightColor,
                style.rimHighlightColor.copy(alpha = 0.10f),
                style.rimHighlightColor.copy(alpha = 0.36f),
              ),
            start = Offset(0f, 0f),
            end = Offset(600f, 400f),
          ),
        shape = shape,
      )
  }
}
