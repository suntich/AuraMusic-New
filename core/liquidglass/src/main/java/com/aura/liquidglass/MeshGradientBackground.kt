package com.aura.liquidglass

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.animateColorAsState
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
import androidx.palette.graphics.Palette
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class AlbumMeshPalette(
  val primary: Color = Color(0xFFFF2D55),
  val secondary: Color = Color(0xFF4C46E5),
  val tertiary: Color = Color(0xFF06B6D4),
  val quaternary: Color = Color(0xFF8B5CF6),
)

object AlbumPaletteExtractor {
  fun extractFromBitmap(bitmap: Bitmap?, isDarkTheme: Boolean): AlbumMeshPalette {
    if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
      return if (isDarkTheme) {
        AlbumMeshPalette()
      } else {
        AlbumMeshPalette(
          primary = Color(0xFFFF6B8B),
          secondary = Color(0xFF7B8CDE),
          tertiary = Color(0xFF64D2FF),
          quaternary = Color(0xFFC084FC),
        )
      }
    }

    val safeBmp =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
        bitmap.copy(Bitmap.Config.ARGB_8888, false)
      } else {
        bitmap
      }
    if (safeBmp == null || safeBmp.isRecycled) return AlbumMeshPalette()

    val palette =
      runCatching { Palette.from(safeBmp).maximumColorCount(16).generate() }.getOrNull()
        ?: return AlbumMeshPalette()
    val fallback = AlbumMeshPalette()
    val c0 = Color(palette.getVibrantColor(palette.getDominantColor(0xFFFF2D55.toInt())))
    val c1 = Color(palette.getDarkVibrantColor(palette.getMutedColor(0xFF4C46E5.toInt())))
    val c2 = Color(palette.getLightVibrantColor(palette.getDarkMutedColor(0xFF06B6D4.toInt())))
    val c3 = Color(palette.getLightMutedColor(palette.getVibrantColor(0xFF8B5CF6.toInt())))

    return AlbumMeshPalette(
      primary = if (c0 == Color.Black) fallback.primary else c0,
      secondary = if (c1 == Color.Black) fallback.secondary else c1,
      tertiary = if (c2 == Color.Black) fallback.tertiary else c2,
      quaternary = if (c3 == Color.Black) fallback.quaternary else c3,
    )
  }
}

/**
 * Real-time AMLL-inspired fluid mesh gradient background:
 * - 4-5 palette colors extracted from artwork with smooth 800ms crossfade
 * - Velocity smoothly decelerates to near-still when paused with zero phase jump
 * - Static cached film grain + subtle adaptive dark vignette scrim for crisp foreground legibility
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
  val c0 by animateColorAsState(palette.primary, animationSpec = tween(800), label = "meshC0")
  val c1 by animateColorAsState(palette.secondary, animationSpec = tween(800), label = "meshC1")
  val c2 by animateColorAsState(palette.tertiary, animationSpec = tween(800), label = "meshC2")
  val c3 by animateColorAsState(palette.quaternary, animationSpec = tween(800), label = "meshC3")

  val motionSpeed by
    animateFloatAsState(
      targetValue = if (isPlaying) 1.0f else 0.06f,
      animationSpec = tween(durationMillis = 700),
      label = "meshMotionSpeed",
    )

  var fluidTime by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(Unit) {
    var lastNanos = 0L
    while (true) {
      withFrameNanos { frameNanos ->
        if (lastNanos != 0L) {
          val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
          fluidTime = (fluidTime + dtSec * 0.85f * motionSpeed) % 628.318f
        }
        lastNanos = frameNanos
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
        val v = 112 + rnd.nextInt(32)
        val alpha = 10 + rnd.nextInt(14)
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
              meshShader.setFloatUniform("uEnergy", (audioEnergy * intensity).coerceIn(0f, 1f))
              meshShader.setFloatUniform("uColor0", c0.red, c0.green, c0.blue, 1f)
              meshShader.setFloatUniform("uColor1", c1.red, c1.green, c1.blue, 1f)
              meshShader.setFloatUniform("uColor2", c2.red, c2.green, c2.blue, 1f)
              meshShader.setFloatUniform("uColor3", c3.red, c3.green, c3.blue, 1f)
              meshShader.setFloatUniform("uIsDark", if (isDarkTheme) 1f else 0f)
              drawRect(brush = ShaderBrush(meshShader))
            }.isSuccess
          if (!ok) {
            drawRect(if (isDarkTheme) Color(0xFF090A0F) else Color(0xFFF3F5FA))
          }
          // Adaptive dark vignette scrim + subtle static film grain
          if (isDarkTheme) {
            drawRect(
              brush =
                Brush.verticalGradient(
                  colors =
                    listOf(
                      Color.Black.copy(alpha = 0.24f),
                      Color.Black.copy(alpha = 0.14f),
                      Color.Black.copy(alpha = 0.36f),
                    ),
                ),
            )
          }
          drawRect(brush = grainBrush, alpha = if (isDarkTheme) 0.55f else 0.35f)
        }
      }
    } else {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val base = if (isDarkTheme) Color(0xFF090A0F) else Color(0xFFF3F5FA)
        drawRect(base)
        val radius = maxOf(size.width, size.height) * (0.68f + audioEnergy * 0.16f)
        val alphaBoost = (if (isDarkTheme) 0.44f + audioEnergy * 0.16f else 0.32f) * intensity.coerceIn(0.3f, 1f)

        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(c0.copy(alpha = alphaBoost), Color.Transparent),
              center = Offset(size.width * (0.25f + 0.12f * sin(fluidTime * 0.45f)), size.height * 0.25f),
              radius = radius,
            ),
          radius = radius,
        )
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(c1.copy(alpha = alphaBoost), Color.Transparent),
              center = Offset(size.width * (0.78f + 0.10f * cos(fluidTime * 0.36f)), size.height * 0.30f),
              radius = radius,
            ),
          radius = radius,
        )
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(c2.copy(alpha = alphaBoost * 0.9f), Color.Transparent),
              center = Offset(size.width * 0.30f, size.height * (0.75f + 0.10f * sin(fluidTime * 0.41f))),
              radius = radius,
            ),
          radius = radius,
        )
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(c3.copy(alpha = alphaBoost * 0.85f), Color.Transparent),
              center = Offset(size.width * 0.76f, size.height * 0.78f),
              radius = radius,
            ),
          radius = radius,
        )
        if (isDarkTheme) {
          drawRect(
            brush =
              Brush.verticalGradient(
                colors = listOf(Color.Black.copy(alpha = 0.22f), Color.Black.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.34f)),
              ),
          )
        }
        drawRect(brush = grainBrush, alpha = if (isDarkTheme) 0.5f else 0.3f)
      }
    }
    content()
  }
}
