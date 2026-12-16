package com.aura.liquidglass

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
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

    val safeBmp =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
        bitmap.copy(Bitmap.Config.ARGB_8888, false)
      } else {
        bitmap
      }
    if (safeBmp == null || safeBmp.isRecycled) return defaultPalette

    // 1. Sample bitmap pixels directly in HSL space, filtering out gray/muddy/near-black/near-white dirt
    val bucketWeights = FloatArray(12)
    val bucketHueSum = FloatArray(12)
    val bucketSatSum = FloatArray(12)
    val bucketWeightSum = FloatArray(12)
    val hsl = FloatArray(3)

    val w = safeBmp.width
    val h = safeBmp.height
    val stepX = (w / 40).coerceAtLeast(1)
    val stepY = (h / 40).coerceAtLeast(1)

    for (y in 0 until h step stepY) {
      for (x in 0 until w step stepX) {
        val px = safeBmp.getPixel(x, y)
        val alpha = (px ushr 24) and 0xFF
        if (alpha < 128) continue
        ColorUtils.colorToHSL(px, hsl)
        val hue = hsl[0]
        val sat = hsl[1]
        val light = hsl[2]
        // Filter out dirty low-saturation gray/brown pixels and extreme dark/white pixels
        if (sat < 0.25f || light < 0.10f || light > 0.90f) continue

        val bucket = (((hue % 360f) + 360f) % 360f / 30f).toInt().coerceIn(0, 11)
        val score = sat * sat * (1f - abs(light - 0.48f) * 1.3f).coerceAtLeast(0.15f)
        bucketWeights[bucket] += score
        bucketHueSum[bucket] += hue * score
        bucketSatSum[bucket] += sat * score
        bucketWeightSum[bucket] += score
      }
    }

    // 2. Fallback to AndroidX Palette swatches if direct sampling had very few chromatic pixels
    val rankedBuckets =
      (0 until 12)
        .filter { bucketWeightSum[it] > 0f }
        .sortedByDescending { bucketWeights[it] }

    val seedHsls = mutableListOf<FloatArray>()
    for (b in rankedBuckets) {
      val avgHue = bucketHueSum[b] / bucketWeightSum[b]
      val avgSat = bucketSatSum[b] / bucketWeightSum[b]
      // Ensure selected aurora hues are visually distinct (at least 22 deg apart) unless few exist
      if (seedHsls.none { hueDistance(it[0], avgHue) < 22f }) {
        seedHsls.add(floatArrayOf(avgHue, avgSat, 0.34f))
      }
      if (seedHsls.size >= 4) break
    }

    if (seedHsls.isEmpty()) {
      val palette = runCatching { Palette.from(safeBmp).maximumColorCount(16).generate() }.getOrNull()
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

    // Sample dominant tone of the bottom ~15% strip of artwork so immersive cover fades into matching color
    val bottomEdgeSeed = sampleBottomStripHsl(safeBmp, w, h)

    val result =
      if (seedHsls.isEmpty()) {
        // Pure monochrome artwork: rich deep midnight sapphire / violet aurora
        defaultPalette
      } else {
        // Expand single/dual dominant hues into 4 rich analogous aurora shades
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
          val p = purifyHslColor(seedHsls[0][0], seedHsls[0][1], targetSatMin = 0.58f, targetSatMax = 0.85f, targetLight = 0.34f, minLight = 0.22f, maxLight = 0.42f)
          val s = purifyHslColor(seedHsls[1][0], seedHsls[1][1], targetSatMin = 0.55f, targetSatMax = 0.82f, targetLight = 0.26f, minLight = 0.20f, maxLight = 0.38f)
          val t = purifyHslColor(seedHsls[2][0], seedHsls[2][1], targetSatMin = 0.55f, targetSatMax = 0.84f, targetLight = 0.31f, minLight = 0.20f, maxLight = 0.40f)
          val q = purifyHslColor(seedHsls[3][0], seedHsls[3][1], targetSatMin = 0.55f, targetSatMax = 0.80f, targetLight = 0.24f, minLight = 0.20f, maxLight = 0.36f)
          val edge = purifyHslColor(edgeSeed[0], edgeSeed[1], targetSatMin = 0.48f, targetSatMax = 0.78f, targetLight = 0.22f, minLight = 0.16f, maxLight = 0.34f)
          AlbumMeshPalette(primary = p, secondary = s, tertiary = t, quaternary = q, bottomEdge = edge)
        } else {
          val p = purifyHslColor(seedHsls[0][0], seedHsls[0][1], targetSatMin = 0.55f, targetSatMax = 0.78f, targetLight = 0.68f, minLight = 0.60f, maxLight = 0.78f)
          val s = purifyHslColor(seedHsls[1][0], seedHsls[1][1], targetSatMin = 0.52f, targetSatMax = 0.74f, targetLight = 0.72f, minLight = 0.62f, maxLight = 0.80f)
          val t = purifyHslColor(seedHsls[2][0], seedHsls[2][1], targetSatMin = 0.52f, targetSatMax = 0.76f, targetLight = 0.70f, minLight = 0.62f, maxLight = 0.80f)
          val q = purifyHslColor(seedHsls[3][0], seedHsls[3][1], targetSatMin = 0.50f, targetSatMax = 0.72f, targetLight = 0.74f, minLight = 0.64f, maxLight = 0.82f)
          val edge = purifyHslColor(edgeSeed[0], edgeSeed[1], targetSatMin = 0.45f, targetSatMax = 0.72f, targetLight = 0.70f, minLight = 0.60f, maxLight = 0.80f)
          AlbumMeshPalette(primary = p, secondary = s, tertiary = t, quaternary = q, bottomEdge = edge)
        }
      }

    if (fullKey != null) {
      if (paletteCache.size > 120) paletteCache.clear()
      paletteCache[fullKey] = result
    }
    return result
  }

  private fun sampleBottomStripHsl(bmp: Bitmap, w: Int, h: Int): FloatArray? {
    val startY = ((h * 0.84f).toInt()).coerceIn(0, (h - 1).coerceAtLeast(0))
    val stepX = (w / 24).coerceAtLeast(1)
    val stepY = ((h - startY) / 8).coerceAtLeast(1)
    val hsl = FloatArray(3)
    var sinSum = 0.0
    var cosSum = 0.0
    var satSum = 0.0
    var lightSum = 0.0
    var weightSum = 0.0
    for (y in startY until h step stepY) {
      for (x in 0 until w step stepX) {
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

  private fun hueDistance(a: Float, b: Float): Float {
    val diff = abs(((a - b + 540f) % 360f) - 180f)
    return diff
  }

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
 * - 4 HSL-purified jewel-tone colors with single smooth 800ms EaseInOut crossfade on track changes
 * - Heavily damped audio breathing (zero RMS strobing/flicker)
 * - Motion velocity smoothly decelerates to near-still when paused
 * - Static cached 128x128 film grain texture + adaptive bottom vignette scrim
 */
@Composable
fun MeshGradientBackground(
  palette: AlbumMeshPalette,
  audioEnergy: Float,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
  intensity: Float = 1f,
  isPlaying: Boolean = true,
  content: @Composable BoxScope.() -> Unit = {},
) {
  val c0 by animateColorAsState(palette.primary, animationSpec = tween(800, easing = FastOutSlowInEasing), label = "meshC0")
  val c1 by animateColorAsState(palette.secondary, animationSpec = tween(800, easing = FastOutSlowInEasing), label = "meshC1")
  val c2 by animateColorAsState(palette.tertiary, animationSpec = tween(800, easing = FastOutSlowInEasing), label = "meshC2")
  val c3 by animateColorAsState(palette.quaternary, animationSpec = tween(800, easing = FastOutSlowInEasing), label = "meshC3")
  val cBottom by animateColorAsState(palette.bottomEdge, animationSpec = tween(800, easing = FastOutSlowInEasing), label = "meshCBottom")

  val smoothedEnergy by animateFloatAsState(
    targetValue = if (isPlaying) audioEnergy.coerceIn(0f, 1f) else 0f,
    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
    label = "meshSmoothEnergy",
  )

  val motionSpeed by animateFloatAsState(
    targetValue = if (isPlaying) 1.0f else 0.05f,
    animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
    label = "meshMotionSpeed",
  )

  var fluidTime by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(isPlaying) {
    var lastNanos = 0L
    if (isPlaying) {
      while (true) {
        withFrameNanos { frameNanos ->
          if (lastNanos != 0L) {
            val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            fluidTime += dtSec * 0.72f * motionSpeed
          }
          lastNanos = frameNanos
        }
      }
    } else {
      val coastFrames = 18
      repeat(coastFrames) { step ->
        withFrameNanos { frameNanos ->
          if (lastNanos != 0L) {
            val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            val ease = 1f - (step.toFloat() / coastFrames.toFloat())
            fluidTime += dtSec * 0.35f * ease
          }
          lastNanos = frameNanos
        }
      }
    }
  }

  // Pre-generated lightweight 128x128 monochrome film grain texture (zero per-frame alloc)
  val grainBitmap =
    remember {
      val sz = 128
      val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
      val pixels = IntArray(sz * sz)
      val rnd = java.util.Random(202607L)
      for (i in pixels.indices) {
        val v = 118 + rnd.nextInt(26)
        val alpha = 8 + rnd.nextInt(12)
        pixels[i] = (alpha shl 24) or (v shl 16) or (v shl 8) or v
      }
      bmp.setPixels(pixels, 0, sz, 0, 0, sz, sz)
      bmp.asImageBitmap()
    }
  val grainBrush = remember(grainBitmap) {
    ShaderBrush(
      android.graphics.BitmapShader(
        grainBitmap.asAndroidBitmap(),
        android.graphics.Shader.TileMode.REPEAT,
        android.graphics.Shader.TileMode.REPEAT,
      )
    )
  }

  val meshShader =
    remember {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        LiquidGlassShader.createMeshGradientShader()
      } else {
        null
      }
    }

  Box(modifier = modifier) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && meshShader != null) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        if (size.width >= 1f && size.height >= 1f) {
          val ok =
            runCatching {
              meshShader.setFloatUniform("uResolution", size.width, size.height)
              meshShader.setFloatUniform("uTime", fluidTime)
              meshShader.setFloatUniform("uEnergy", (smoothedEnergy * intensity).coerceIn(0f, 1f))
              meshShader.setFloatUniform("uColor0", c0.red, c0.green, c0.blue, 1f)
              meshShader.setFloatUniform("uColor1", c1.red, c1.green, c1.blue, 1f)
              meshShader.setFloatUniform("uColor2", c2.red, c2.green, c2.blue, 1f)
              meshShader.setFloatUniform("uColor3", c3.red, c3.green, c3.blue, 1f)
              meshShader.setFloatUniform("uIsDark", if (isDarkTheme) 1f else 0f)
              drawRect(brush = ShaderBrush(meshShader))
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
                1.00f to (if (isDarkTheme) cBottom.copy(alpha = 0.28f) else cBottom.copy(alpha = 0.18f)),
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
          // Subtle blue/monochrome noise dithering prevents 8-bit gradient banding across large screens
          drawRect(brush = grainBrush, alpha = if (isDarkTheme) 0.56f else 0.36f)
        }
      }
    } else {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val base = if (isDarkTheme) Color(0xFF070911) else Color(0xFFF3F5FA)
        drawRect(base)
        val radius = maxOf(size.width, size.height) * (0.76f + smoothedEnergy * 0.04f)
        val alphaBoost = (if (isDarkTheme) 0.62f + smoothedEnergy * 0.04f else 0.36f) * intensity.coerceIn(0.35f, 1f)
        val t = fluidTime * 0.28f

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
        drawRect(brush = grainBrush, alpha = if (isDarkTheme) 0.56f else 0.36f)
      }
    }
    content()
  }
}
