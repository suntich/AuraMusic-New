package com.aura.music.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs

/**
 * Generates high-craft procedural gradient album artwork on-device (zero external image URLs).
 */
object ProceduralArtworkGenerator {

  private data class ArtTheme(
    val bgStart: Int,
    val bgEnd: Int,
    val glowA: Int,
    val glowB: Int,
    val accentRing: Int,
  )

  private val themes =
    listOf(
      ArtTheme(
        bgStart = 0xFF1A0B2E.toInt(),
        bgEnd = 0xFF0A1931.toInt(),
        glowA = 0xFFFF2D55.toInt(),
        glowB = 0xFF6366F1.toInt(),
        accentRing = 0xFF38BDF8.toInt(),
      ),
      ArtTheme(
        bgStart = 0xFF0F2027.toInt(),
        bgEnd = 0xFF2C5364.toInt(),
        glowA = 0xFFF59E0B.toInt(),
        glowB = 0xFFEC4899.toInt(),
        accentRing = 0xFFFDE68A.toInt(),
      ),
      ArtTheme(
        bgStart = 0xFF091E1C.toInt(),
        bgEnd = 0xFF1E1B4B.toInt(),
        glowA = 0xFF10B981.toInt(),
        glowB = 0xFF8B5CF6.toInt(),
        accentRing = 0xFF6EE7B7.toInt(),
      ),
    )

  fun ensureGeneratedCoverFile(
    coverDir: File,
    albumKey: String,
    seedIndex: Int = abs(albumKey.hashCode()),
  ): String? {
    val file = File(coverDir, "${albumKey}_art.png")
    if (file.exists() && file.length() > 512L) {
      return file.absolutePath
    }
    return runCatching {
      val bmp = renderArtBitmap(sizePx = 640, seedIndex = seedIndex)
      val out = ByteArrayOutputStream()
      bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
      file.writeBytes(out.toByteArray())
      bmp.recycle()
      file.absolutePath
    }.getOrNull()
  }

  fun renderArtBitmap(sizePx: Int = 512, seedIndex: Int = 0): Bitmap {
    val w = sizePx.coerceAtLeast(128)
    val h = w
    val theme = themes[abs(seedIndex) % themes.size]
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Base diagonal gradient
    paint.shader =
      LinearGradient(
        0f,
        0f,
        w.toFloat(),
        h.toFloat(),
        theme.bgStart,
        theme.bgEnd,
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

    // Luminous fluid sphere A
    paint.shader =
      RadialGradient(
        w * 0.28f,
        h * 0.30f,
        w * 0.62f,
        intArrayOf(withAlpha(theme.glowA, 225), withAlpha(theme.glowA, 85), Color.TRANSPARENT),
        floatArrayOf(0f, 0.48f, 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawCircle(w * 0.28f, h * 0.30f, w * 0.62f, paint)

    // Luminous fluid sphere B
    paint.shader =
      RadialGradient(
        w * 0.76f,
        h * 0.72f,
        w * 0.65f,
        intArrayOf(withAlpha(theme.glowB, 220), withAlpha(theme.glowB, 70), Color.TRANSPARENT),
        floatArrayOf(0f, 0.50f, 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawCircle(w * 0.76f, h * 0.72f, w * 0.65f, paint)

    // Crisp Liquid Glass prism rings in center
    paint.shader = null
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = w * 0.012f
    paint.color = withAlpha(Color.WHITE, 90)
    canvas.drawCircle(w * 0.50f, h * 0.50f, w * 0.24f, paint)

    paint.strokeWidth = w * 0.005f
    paint.color = withAlpha(theme.accentRing, 145)
    canvas.drawCircle(w * 0.50f, h * 0.50f, w * 0.31f, paint)

    // Inner specular orb
    paint.style = Paint.Style.FILL
    paint.shader =
      RadialGradient(
        w * 0.46f,
        h * 0.44f,
        w * 0.16f,
        intArrayOf(withAlpha(Color.WHITE, 185), withAlpha(theme.accentRing, 65), Color.TRANSPARENT),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawCircle(w * 0.50f, h * 0.50f, w * 0.16f, paint)

    return bmp
  }

  private fun withAlpha(color: Int, alpha: Int): Int {
    return (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)
  }
}
