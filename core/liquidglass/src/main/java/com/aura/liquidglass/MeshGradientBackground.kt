package com.aura.liquidglass

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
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
    if (bitmap == null) {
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

    val palette = Palette.from(bitmap).maximumColorCount(16).generate()
    val fallback = AlbumMeshPalette()
    val c0 = Color(palette.getVibrantColor(palette.getDominantColor(fallback.primary.hashCode())))
    val c1 = Color(palette.getDarkVibrantColor(palette.getMutedColor(fallback.secondary.hashCode())))
    val c2 = Color(palette.getLightVibrantColor(palette.getDarkMutedColor(fallback.tertiary.hashCode())))
    val c3 = Color(palette.getLightMutedColor(palette.getVibrantColor(fallback.quaternary.hashCode())))

    return AlbumMeshPalette(
      primary = if (c0 == Color.Black) fallback.primary else c0,
      secondary = if (c1 == Color.Black) fallback.secondary else c1,
      tertiary = if (c2 == Color.Black) fallback.tertiary else c2,
      quaternary = if (c3 == Color.Black) fallback.quaternary else c3,
    )
  }
}

/**
 * Real-time fluid mesh gradient background driven by album artwork colors and audio RMS energy.
 */
@Composable
fun MeshGradientBackground(
  palette: AlbumMeshPalette,
  audioEnergy: Float,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit = {},
) {
  val c0 by animateColorAsState(palette.primary, animationSpec = tween(900), label = "meshC0")
  val c1 by animateColorAsState(palette.secondary, animationSpec = tween(900), label = "meshC1")
  val c2 by animateColorAsState(palette.tertiary, animationSpec = tween(900), label = "meshC2")
  val c3 by animateColorAsState(palette.quaternary, animationSpec = tween(900), label = "meshC3")

  val infiniteTransition = rememberInfiniteTransition(label = "meshPhase")
  val time by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 62.8318f,
      animationSpec = infiniteRepeatable(animation = tween(24000, easing = LinearEasing), repeatMode = RepeatMode.Restart),
      label = "meshTime",
    )

  Box(modifier = modifier) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val shader = remember { LiquidGlassShader.createMeshGradientShader() }
      Canvas(modifier = Modifier.fillMaxSize()) {
        shader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
        shader.setFloatUniform("uTime", time)
        shader.setFloatUniform("uEnergy", audioEnergy.coerceIn(0f, 1f))
        shader.setFloatUniform("uColor0", c0.red, c0.green, c0.blue, 1f)
        shader.setFloatUniform("uColor1", c1.red, c1.green, c1.blue, 1f)
        shader.setFloatUniform("uColor2", c2.red, c2.green, c2.blue, 1f)
        shader.setFloatUniform("uColor3", c3.red, c3.green, c3.blue, 1f)
        shader.setFloatUniform("uIsDark", if (isDarkTheme) 1f else 0f)
        drawRect(brush = ShaderBrush(shader))
      }
    } else {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val base = if (isDarkTheme) Color(0xFF090A0F) else Color(0xFFF3F5FA)
        drawRect(base)
        val radius = maxOf(size.width, size.height) * (0.65f + audioEnergy * 0.16f)
        val alphaBoost = if (isDarkTheme) 0.42f + audioEnergy * 0.16f else 0.30f

        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(c0.copy(alpha = alphaBoost), Color.Transparent),
              center = Offset(size.width * (0.25f + 0.12f * sin(time * 0.35f)), size.height * 0.25f),
              radius = radius,
            ),
          radius = radius,
        )
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(c1.copy(alpha = alphaBoost), Color.Transparent),
              center = Offset(size.width * (0.78f + 0.10f * cos(time * 0.28f)), size.height * 0.30f),
              radius = radius,
            ),
          radius = radius,
        )
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(c2.copy(alpha = alphaBoost * 0.9f), Color.Transparent),
              center = Offset(size.width * 0.30f, size.height * (0.75f + 0.10f * sin(time * 0.31f))),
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
      }
    }
    content()
  }
}
