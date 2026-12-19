package com.aura.liquidglass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.Shadow

/**
 * Provides the active [Backdrop] layer recorded beneath Liquid Glass surfaces
 * (set at app root and locally inside NowPlayingScreen so glass buttons refract their own background).
 */
val LocalLiquidBackdrop = staticCompositionLocalOf<Backdrop?> { null }

@Immutable
data class DeviceTilt(val x: Float = 0.18f, val y: Float = -0.25f)

@Immutable
data class LiquidGlassStyle(
  val cornerRadius: Dp = 28.dp,
  val tintColor: Color = Color(0xCC1A1D28),
  val rimHighlightColor: Color = Color(0x66FFFFFF),
  val blurRadius: Dp = 18.dp,
  val refractionPx: Float = 14f,
  val dispersionPx: Float = 2.8f,
  val isDarkBehind: Boolean = true,
  val enableLens: Boolean = true,
  val enableShadow: Boolean = true,
  val saturation: Float = 1.45f,
)

/**
 * Observes accelerometer/gravity tilt angles with exponential smoothing.
 */
@Composable
fun rememberDeviceTiltState(): State<DeviceTilt> {
  val context = LocalContext.current
  val tiltState = remember { mutableStateOf(DeviceTilt()) }

  val reduced = LocalGlassStyle.current.reduced
  DisposableEffect(context,reduced) {
    if(reduced) { tiltState.value=DeviceTilt(); return@DisposableEffect onDispose {} }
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

    runCatching {
      sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
    }
    onDispose {
      runCatching { sensorManager.unregisterListener(listener) }
    }
  }

  return tiltState
}

/**
 * Adaptive luminance calculator: picks high-contrast foreground ink based on background brightness.
 */
object AdaptiveLuminance {
  fun isDarkColor(color: Color): Boolean = color.luminance() < 0.179f

  fun adaptiveForeground(background: Color): Color =
    if (isDarkColor(background)) Color.White else Color.Black

  fun adaptiveSecondaryForeground(background: Color): Color =
    adaptiveForeground(background)
}

/**
 * Applies iOS 27 Liquid Glass styling backed by `io.github.kyant0:backdrop` (AndroidLiquidGlass):
 * - Android 13+ (API 33+) with Backdrop: real Backdrop optical blur + color vibrancy + rounded-rect lens refraction + specular rim
 * - Android 12 (API 31-32) with Backdrop: Backdrop RenderEffect blur + rim highlight (no RuntimeShader lens)
 * - API 30 and below (or no backdrop): tinted solid fill + hairline, no RenderEffect
 */
fun Modifier.liquidGlass(
  style: LiquidGlassStyle = LiquidGlassStyle(),
  shape: Shape = com.kyant.shapes.RoundedRectangle((style.cornerRadius.value.takeIf { it.isFinite() } ?: 28f).coerceIn(0f, 128f).dp),
  tilt: DeviceTilt = DeviceTilt(),
  scrollOffset: Float = 0f,
  applyBackdropBlurEffect: Boolean = false,
  backdrop: Backdrop? = null,
  pressProgress: (() -> Float)? = null,
  onSampledInk: ((Color) -> Unit)? = null,
): Modifier = composed {
  val activeBackdrop = backdrop ?: LocalLiquidBackdrop.current
  val glass = LocalGlassStyle.current
  val density = LocalDensity.current
  val blurPx = with(density) { glass.blurRadius.toPx() }
  val tier = glass.tier(Build.VERSION.SDK_INT,activeBackdrop!=null)
  val canUseBackdrop =
    tier != OpticalTier.SOLID &&
      (shape is CornerBasedShape || shape is com.kyant.shapes.RoundedRectangularShape)

  if (canUseBackdrop) {
    val canUseLens =
      tier == OpticalTier.LENS &&
        style.enableLens &&
        glass.lensStrength > 0f
    val refractionHeightPx = glass.lensStrength.coerceIn(4f, 44f)
    val refractionAmountPx = (glass.lensStrength * 1.85f).coerceIn(8f, 64f)
    val highlightAngle = (45f + tilt.x * 22f + (scrollOffset * 0.02f) % 18f).coerceIn(10f, 80f)
    val highlight =
      remember(glass.highlightAlpha, style.isDarkBehind, style.rimHighlightColor, highlightAngle) {
        Highlight(
          width = 0.75.dp,
          alpha = glass.highlightAlpha,
          style =
            HighlightStyle.Default(
              color = style.rimHighlightColor.copy(alpha = 0.68f),
              angle = highlightAngle,
              falloff = 1.35f,
            ),
        )
      }
    val dropShadow =
      remember(style.isDarkBehind) {
        Shadow(
          radius = 18.dp,
          offset = DpOffset(0.dp, 4.dp),
          color = Color.Black.copy(alpha = if (style.isDarkBehind) 0.28f else 0.12f),
        )
      }
    val surfaceAlpha = glass.tintAlpha
    val inkProbe=if(onSampledInk!=null) rememberBackdropInk(style.tintColor.copy(alpha=surfaceAlpha),onSampledInk) else null

    this.drawBackdrop(
      backdrop = requireNotNull(activeBackdrop),
      shape = { shape },
      effects = {
        try {
        if (tier == OpticalTier.LENS) vibrancy()
        if (blurPx > 0f) {
          blur(blurPx)
        }
        if (canUseLens) {
          lens(
            refractionHeight = refractionHeightPx,
            refractionAmount = refractionAmountPx,
            depthEffect = true,
            chromaticAberration = style.dispersionPx * glass.dispersion > 0f,
          )
        }
        } catch (_: RuntimeException) {
          // A driver may reject the runtime shader even on a supported SDK.
          renderEffect=null; padding=0f
          if(blurPx>0f) try { blur(blurPx) } catch (_: RuntimeException) { renderEffect=null; padding=0f }
        }
      },
      highlight = { highlight },
      shadow = if (style.enableShadow) ({ dropShadow }) else null,
      onDrawBackdrop = { draw -> draw();inkProbe?.record(this,draw) },
      onDrawSurface = {
        drawRect(style.tintColor.copy(alpha = surfaceAlpha))
        val p = pressProgress?.invoke()?.coerceIn(0f, 1f) ?: 0f
        if (p.isFinite() && p > 0f) {
          drawRect(Color.White.copy(alpha = 0.16f * p), blendMode = BlendMode.Plus)
        }
      },
    )
  } else {
    this.clip(shape)
      .background(style.tintColor.copy(alpha = glass.tintAlpha.coerceAtLeast(0.5f)), shape)
      .border(0.75.dp, style.rimHighlightColor, shape)
  }
}
