package com.aura.liquidglass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.palette.graphics.Palette
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
data class AlbumMeshPalette(
  val primary: Color = Color(0xFF9E1B47),
  val secondary: Color = Color(0xFF3E2A78),
  val tertiary: Color = Color(0xFF1A4F7A),
  val quaternary: Color = Color(0xFF5D266A),
  val bottomEdge: Color = primary,
)

object AlbumPaletteExtractor {
  private val paletteCache = ConcurrentHashMap<String, AlbumMeshPalette>()

  fun getCached(cacheKey: String, isDarkTheme: Boolean): AlbumMeshPalette? =
    paletteCache["$cacheKey|$isDarkTheme"]

  fun extractFromBitmap(bitmap: Bitmap?, isDarkTheme: Boolean): AlbumMeshPalette =
    extractFromBitmap(bitmap = bitmap, isDarkTheme = isDarkTheme, cacheKey = null)

  fun extractFromBitmap(
    bitmap: Bitmap?,
    isDarkTheme: Boolean,
    cacheKey: String?,
  ): AlbumMeshPalette {
    val fullKey = if (!cacheKey.isNullOrBlank()) "$cacheKey|$isDarkTheme" else null
    if (fullKey != null) {
      paletteCache[fullKey]?.let { return it }
    }

    val defaultPalette =
      if (isDarkTheme) {
        AlbumMeshPalette()
      } else {
        AlbumMeshPalette(
          primary = Color(0xFFF37D9C),
          secondary = Color(0xFF8E9BE6),
          tertiary = Color(0xFF7BCFF2),
          quaternary = Color(0xFFC297EC),
        )
      }

    if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
      return defaultPalette
    }

    val softwareBmp =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
        runCatching { bitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
      } else {
        bitmap
      }
    if (softwareBmp == null || softwareBmp.isRecycled) return defaultPalette

    // Downscale cleanly to 32x32 for fast O(1024) HSL extraction without heavy GC churn
    val sampleBmp =
      if (softwareBmp.width > 36 || softwareBmp.height > 36) {
        runCatching { Bitmap.createScaledBitmap(softwareBmp, 32, 32, true) }.getOrNull() ?: softwareBmp
      } else {
        softwareBmp
      }
    val shouldRecycleScaled = sampleBmp !== softwareBmp && sampleBmp !== bitmap

    return try {
      val bucketWeights = FloatArray(12)
      val bucketHueSum = FloatArray(12)
      val bucketSatSum = FloatArray(12)
      val bucketWeightSum = FloatArray(12)
      val hsl = FloatArray(3)

      val w = sampleBmp.width
      val h = sampleBmp.height

      for (y in 0 until h) {
        for (x in 0 until w) {
          val px = sampleBmp.getPixel(x, y)
          val alpha = (px ushr 24) and 0xFF
          if (alpha < 128) continue
          ColorUtils.colorToHSL(px, hsl)
          val hue = hsl[0]
          val sat = hsl[1]
          val light = hsl[2]
          if (sat < 0.25f || light < 0.10f || light > 0.90f) continue

          val bucket = (((hue % 360f) + 360f) % 360f / 30f).toInt().coerceIn(0, 11)
          val score = sat * sat * (1f - abs(light - 0.48f) * 1.3f).coerceAtLeast(0.15f)
          bucketWeights[bucket] += score
          bucketHueSum[bucket] += hue * score
          bucketSatSum[bucket] += sat * score
          bucketWeightSum[bucket] += score
        }
      }

      val rankedBuckets =
        (0 until 12)
          .filter { bucketWeightSum[it] > 0f }
          .sortedByDescending { bucketWeights[it] }

      val seedHsls = mutableListOf<FloatArray>()
      for (b in rankedBuckets) {
        val avgHue = bucketHueSum[b] / bucketWeightSum[b]
        val avgSat = bucketSatSum[b] / bucketWeightSum[b]
        if (seedHsls.none { hueDistance(it[0], avgHue) < 22f }) {
          seedHsls.add(floatArrayOf(avgHue, avgSat, 0.34f))
        }
        if (seedHsls.size >= 4) break
      }

      if (seedHsls.isEmpty()) {
        val palette = runCatching { Palette.from(sampleBmp).maximumColorCount(16).generate() }.getOrNull()
        val swatches =
          palette?.swatches
            ?.sortedByDescending { swatch ->
              ColorUtils.colorToHSL(swatch.rgb, hsl)
              swatch.population * hsl[1]
            }.orEmpty()
        for (sw in swatches) {
          ColorUtils.colorToHSL(sw.rgb, hsl)
          if (hsl[1] >= 0.25f && hsl[2] in 0.10f..0.90f) {
            seedHsls.add(floatArrayOf(hsl[0], hsl[1], hsl[2]))
            if (seedHsls.size >= 4) break
          }
        }
      }

      val bottomEdgeSeed = sampleBottomStripHsl(sampleBmp, w, h)

      val result =
        if (seedHsls.isEmpty()) {
          defaultPalette
        } else {
          val anchor = seedHsls[0]
          while (seedHsls.size < 4) {
            val offsetDeg =
              when (seedHsls.size) {
                1 -> 34f
                2 -> -38f
                else -> 72f
              }
            seedHsls.add(floatArrayOf((anchor[0] + offsetDeg + 360f) % 360f, anchor[1], anchor[2]))
          }

          val edgeSeed = bottomEdgeSeed ?: seedHsls[0]
          if (isDarkTheme) {
            val p = purifyHslColor(seedHsls[0][0], seedHsls[0][1], 0.58f, 0.85f, 0.34f, 0.22f, 0.42f)
            val s = purifyHslColor(seedHsls[1][0], seedHsls[1][1], 0.55f, 0.82f, 0.26f, 0.20f, 0.38f)
            val t = purifyHslColor(seedHsls[2][0], seedHsls[2][1], 0.55f, 0.84f, 0.31f, 0.20f, 0.40f)
            val q = purifyHslColor(seedHsls[3][0], seedHsls[3][1], 0.55f, 0.80f, 0.24f, 0.20f, 0.36f)
            val edge = purifyHslColor(edgeSeed[0], edgeSeed[1], 0.48f, 0.78f, 0.22f, 0.16f, 0.34f)
            AlbumMeshPalette(primary = p, secondary = s, tertiary = t, quaternary = q, bottomEdge = edge)
          } else {
            val p = purifyHslColor(seedHsls[0][0], seedHsls[0][1], 0.55f, 0.78f, 0.68f, 0.60f, 0.78f)
            val s = purifyHslColor(seedHsls[1][0], seedHsls[1][1], 0.52f, 0.74f, 0.72f, 0.62f, 0.80f)
            val t = purifyHslColor(seedHsls[2][0], seedHsls[2][1], 0.52f, 0.76f, 0.70f, 0.62f, 0.80f)
            val q = purifyHslColor(seedHsls[3][0], seedHsls[3][1], 0.50f, 0.72f, 0.74f, 0.64f, 0.82f)
            val edge = purifyHslColor(edgeSeed[0], edgeSeed[1], 0.45f, 0.72f, 0.70f, 0.60f, 0.80f)
            AlbumMeshPalette(primary = p, secondary = s, tertiary = t, quaternary = q, bottomEdge = edge)
          }
        }

      if (fullKey != null) {
        if (paletteCache.size > 120) paletteCache.clear()
        paletteCache[fullKey] = result
      }
      result
    } finally {
      if (shouldRecycleScaled && !sampleBmp.isRecycled) {
        runCatching { sampleBmp.recycle() }
      }
      if (softwareBmp !== bitmap && !softwareBmp.isRecycled) {
        runCatching { softwareBmp.recycle() }
      }
    }
  }

  private fun sampleBottomStripHsl(bmp: Bitmap, w: Int, h: Int): FloatArray? {
    val startY = ((h * 0.82f).toInt()).coerceIn(0, (h - 1).coerceAtLeast(0))
    val hsl = FloatArray(3)
    var sinSum = 0.0
    var cosSum = 0.0
    var satSum = 0.0
    var lightSum = 0.0
    var weightSum = 0.0
    for (y in startY until h) {
      for (x in 0 until w) {
        val px = bmp.getPixel(x, y)
        if (((px ushr 24) and 0xFF) < 128) continue
        ColorUtils.colorToHSL(px, hsl)
        val wPx = (hsl[1].coerceAtLeast(0.12f)).toDouble()
        val rad = Math.toRadians(hsl[0].toDouble())
        sinSum += sin(rad) * wPx
        cosSum += cos(rad) * wPx
        satSum += hsl[1] * wPx
        lightSum += hsl[2] * wPx
        weightSum += wPx
      }
    }
    if (weightSum <= 0.0) return null
    val avgHue = ((Math.toDegrees(kotlin.math.atan2(sinSum, cosSum)) + 360.0) % 360.0).toFloat()
    return floatArrayOf(avgHue, (satSum / weightSum).toFloat(), (lightSum / weightSum).toFloat())
  }

  private fun hueDistance(a: Float, b: Float): Float =
    abs(((a - b + 540f) % 360f) - 180f)

  private fun purifyHslColor(
    hue: Float,
    rawSat: Float,
    targetSatMin: Float,
    targetSatMax: Float,
    targetLight: Float,
    minLight: Float,
    maxLight: Float,
  ): Color {
    val cleanHue = ((hue % 360f) + 360f) % 360f
    val cleanSat = (rawSat.coerceAtLeast(targetSatMin)).coerceIn(targetSatMin, targetSatMax)
    val cleanLight = targetLight.coerceIn(minLight, maxLight)
    val argb = ColorUtils.HSLToColor(floatArrayOf(cleanHue, cleanSat, cleanLight))
    return Color(argb)
  }
}

/**
 * Zero-flicker AMLL-inspired Liquid Aurora Mesh background:
 * - 4 HSL-purified jewel tones with smooth 800ms EaseInOut crossfade on track change
 * - IGN dithering + smoothstep vignette inside AGSL shader
 * - Offscreen 0.5-0.75x downscaled shader pass on API 33+ capped at `targetFps` (default 30fps)
 * - Suspends ticker cleanly on pause, background (`ON_PAUSE`), hidden state, or battery saver mode
 */
@Composable
fun MeshGradientBackground(
  palette: AlbumMeshPalette,
  audioEnergy: Float,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
  intensity: Float = 1f,
  isPlaying: Boolean = true,
  isVisible: Boolean = true,
  targetFps: Int = 30,
  shaderResolutionScale: Float = 0.62f,
  staticGradientFallbackOnly: Boolean = false,
  flowSpeed:Float = 1f,
  content: @Composable BoxScope.() -> Unit = {},
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var isForegroundActive by remember { mutableStateOf(true) }
  var isPowerSaveMode by remember { mutableStateOf(false) }

  DisposableEffect(lifecycleOwner, context) {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    isPowerSaveMode = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)
    val observer =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_RESUME -> {
            isForegroundActive = true
            isPowerSaveMode = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)
          }
          Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
            isForegroundActive = false
          }
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val c0 by animateColorAsState(palette.primary, animationSpec = tween(800, easing = FastOutSlowInEasing), label = "meshC0")
  val c1 by animateColorAsState(palette.secondary, animationSpec = tween(800, easing = FastOutSlowInEasing), label = "meshC1")
  val c2 by animateColorAsState(palette.tertiary, animationSpec = tween(800, easing = FastOutSlowInEasing), label = "meshC2")
  val c3 by animateColorAsState(palette.quaternary, animationSpec = tween(800, easing = FastOutSlowInEasing), label = "meshC3")
  val cBottom by animateColorAsState(palette.bottomEdge, animationSpec = tween(800, easing = FastOutSlowInEasing), label = "meshCBottom")

  val shouldAnimate = isPlaying && isVisible && isForegroundActive && !isPowerSaveMode && !staticGradientFallbackOnly

  val smoothedEnergy by animateFloatAsState(
    targetValue = if (shouldAnimate) audioEnergy.coerceIn(0f, 1f) else 0f,
    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
    label = "meshSmoothEnergy",
  )

  val motionSpeed by animateFloatAsState(
    targetValue = if (shouldAnimate) 1.0f else 0.04f,
    animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
    label = "meshMotionSpeed",
  )

  val safeFps = targetFps.coerceIn(10, 60)
  val frameIntervalNs = (1_000_000_000L / safeFps.toLong()).coerceAtLeast(16_000_000L)

  var fluidTime by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(shouldAnimate, frameIntervalNs, flowSpeed) {
    var lastTickNanos = 0L
    if (shouldAnimate) {
      while (true) {
        withFrameNanos { frameNanos ->
          if (lastTickNanos == 0L) {
            lastTickNanos = frameNanos
          } else if (frameNanos - lastTickNanos >= frameIntervalNs) {
            val dtSec = ((frameNanos - lastTickNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
            fluidTime += dtSec * 0.72f * motionSpeed * flowSpeed.coerceIn(.25f,2f)
            lastTickNanos = frameNanos
          }
        }
      }
    } else if (isVisible && isForegroundActive && !staticGradientFallbackOnly) {
      val coastFrames = 14
      repeat(coastFrames) { step ->
        withFrameNanos { frameNanos ->
          if (lastTickNanos != 0L) {
            val dtSec = ((frameNanos - lastTickNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            val ease = 1f - (step.toFloat() / coastFrames.toFloat())
            fluidTime += dtSec * 0.30f * ease
          }
          lastTickNanos = frameNanos
        }
      }
    }
  }

  val meshShader =
    remember(staticGradientFallbackOnly) {
      if (!staticGradientFallbackOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        LiquidGlassShader.createMeshGradientShader()
      } else {
        null
      }
    }

  val scaleFactor = shaderResolutionScale.coerceIn(0.45f, 1.0f)

  // Reusable downscaled offscreen buffer & Matrix on API 33+ for low-fillrate smooth 30fps mesh
  val offscreenPaint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
  val srcRect = remember { Rect() }
  val dstRect = remember { Rect() }
  val downscaleBuffer = remember { mutableStateOf<Bitmap?>(null) }

  DisposableEffect(Unit) {
    onDispose {
      downscaleBuffer.value?.let { bmp ->
        if (!bmp.isRecycled) runCatching { bmp.recycle() }
      }
      downscaleBuffer.value = null
    }
  }

  Box(modifier = modifier) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && meshShader != null && !staticGradientFallbackOnly) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        if (size.width >= 2f && size.height >= 2f) {
          val ok =
            runCatching {
              val scaledW = (size.width * scaleFactor).roundToInt().coerceIn(96, 1080)
              val scaledH = (size.height * scaleFactor).roundToInt().coerceIn(96, 1920)
              meshShader.setFloatUniform("uResolution", scaledW.toFloat(), scaledH.toFloat())
              meshShader.setFloatUniform("uTime", fluidTime)
              meshShader.setFloatUniform("uEnergy", (smoothedEnergy * intensity).coerceIn(0f, 1f))
              meshShader.setFloatUniform("uColor0", c0.red, c0.green, c0.blue, 1f)
              meshShader.setFloatUniform("uColor1", c1.red, c1.green, c1.blue, 1f)
              meshShader.setFloatUniform("uColor2", c2.red, c2.green, c2.blue, 1f)
              meshShader.setFloatUniform("uColor3", c3.red, c3.green, c3.blue, 1f)
              meshShader.setFloatUniform("uIsDark", if (isDarkTheme) 1f else 0f)

              if (scaleFactor < 0.95f) {
                var bmp = downscaleBuffer.value
                if (bmp == null || bmp.isRecycled || bmp.width != scaledW || bmp.height != scaledH) {
                  bmp?.takeIf { !it.isRecycled }?.let { runCatching { it.recycle() } }
                  bmp = Bitmap.createBitmap(scaledW, scaledH, Bitmap.Config.ARGB_8888)
                  downscaleBuffer.value = bmp
                }
                val offCanvas = android.graphics.Canvas(bmp)
                offscreenPaint.shader = meshShader
                offCanvas.drawRect(0f, 0f, scaledW.toFloat(), scaledH.toFloat(), offscreenPaint)
                offscreenPaint.shader = null

                srcRect.set(0, 0, scaledW, scaledH)
                dstRect.set(0, 0, size.width.roundToInt(), size.height.roundToInt())
                drawContext.canvas.nativeCanvas.drawBitmap(bmp, srcRect, dstRect, offscreenPaint)
              } else {
                drawRect(brush = ShaderBrush(meshShader))
              }
            }.isSuccess

          if (!ok) {
            drawRect(if (isDarkTheme) Color(0xFF070911) else Color(0xFFF3F5FA))
          }

          drawRect(
            brush =
              Brush.verticalGradient(
                0.00f to Color.Transparent,
                0.42f to Color.Transparent,
                0.56f to cBottom.copy(alpha = if (isDarkTheme) 0.24f else 0.16f),
                0.76f to cBottom.copy(alpha = if (isDarkTheme) 0.40f else 0.26f),
                1.00f to cBottom.copy(alpha = if (isDarkTheme) 0.28f else 0.18f),
              ),
          )
          if (isDarkTheme) {
            drawRect(
              brush =
                Brush.verticalGradient(
                  colors =
                    listOf(
                      Color.Black.copy(alpha = 0.14f),
                      Color.Black.copy(alpha = 0.10f),
                      Color.Black.copy(alpha = 0.34f),
                    ),
                ),
            )
          }
        }
      }
    } else {
      // Static / legacy API <= 32 4-node radial gradient fallback (4-6 circles + vignette)
      Canvas(modifier = Modifier.fillMaxSize()) {
        val base = if (isDarkTheme) Color(0xFF070911) else Color(0xFFF3F5FA)
        drawRect(base)
        val radius = maxOf(size.width, size.height) * (0.76f + smoothedEnergy * 0.04f)
        val alphaBoost = (if (isDarkTheme) 0.62f + smoothedEnergy * 0.04f else 0.36f) * intensity.coerceIn(0.35f, 1f)
        val t = if (staticGradientFallbackOnly) 0.4f else fluidTime * 0.26f

        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(c0.copy(alpha = alphaBoost), Color.Transparent),
              center = Offset(size.width * (0.24f + 0.12f * sin(t * 0.9f)), size.height * (0.24f + 0.08f * cos(t * 0.7f))),
              radius = radius,
            ),
          radius = radius,
        )
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(c1.copy(alpha = alphaBoost), Color.Transparent),
              center = Offset(size.width * (0.78f + 0.10f * cos(t * 0.7f)), size.height * (0.28f + 0.10f * sin(t * 0.9f))),
              radius = radius,
            ),
          radius = radius,
        )
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(c2.copy(alpha = alphaBoost * 0.92f), Color.Transparent),
              center = Offset(size.width * (0.28f + 0.11f * cos(t * 0.8f)), size.height * (0.74f + 0.08f * sin(t * 0.6f))),
              radius = radius,
            ),
          radius = radius,
        )
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(c3.copy(alpha = alphaBoost * 0.88f), Color.Transparent),
              center = Offset(size.width * (0.74f + 0.10f * sin(t * 0.8f)), size.height * (0.76f + 0.09f * cos(t * 0.9f))),
              radius = radius,
            ),
          radius = radius,
        )
        drawRect(
          brush =
            Brush.verticalGradient(
              0.00f to Color.Transparent,
              0.42f to Color.Transparent,
              0.56f to cBottom.copy(alpha = if (isDarkTheme) 0.24f else 0.16f),
              0.76f to cBottom.copy(alpha = if (isDarkTheme) 0.40f else 0.26f),
              1.00f to cBottom.copy(alpha = if (isDarkTheme) 0.28f else 0.18f),
            ),
        )
        if (isDarkTheme) {
          drawRect(
            brush =
              Brush.verticalGradient(
                colors = listOf(Color.Black.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.34f)),
              ),
          )
        }
      }
    }
    content()
  }
}
