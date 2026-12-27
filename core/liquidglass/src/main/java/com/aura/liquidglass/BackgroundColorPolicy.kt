package com.aura.liquidglass

/**
 * Pure JVM color/contrast policy shared by the fluid background pipeline.
 *
 * The renderer runs on a worker thread; keeping these calculations free of
 * Android graphics types lets us verify the design-system limits and the
 * single-pass Kawase blur with plain JUnit tests.
 */
object BackgroundColorPolicy {
  const val MAX_SATURATION: Float = 0.60f
  const val DARK_MAX_LIGHTNESS: Float = 0.55f
  const val MAX_OVERLAY_ALPHA: Float = 0.35f
  const val MIN_TEXT_CONTRAST: Float = 4.5f
  const val COVER_FIELD_SIZE: Int = 128

  data class ScrimDecision(
    val overlayColor: Int,
    val overlayAlpha: Float,
    val fallbackSolid: Boolean,
  )

  fun rgbToHsl(color: Int): FloatArray {
    val r = ((color ushr 16) and 0xFF) / 255f
    val g = ((color ushr 8) and 0xFF) / 255f
    val b = (color and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) * 0.5f
    if (max - min < 1e-6f) return floatArrayOf(0f, 0f, l)
    val d = max - min
    val s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    val h =
      when (max) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f)) / 6f
        g -> ((b - r) / d + 2f) / 6f
        else -> ((r - g) / d + 4f) / 6f
      }
    return floatArrayOf((h * 360f + 360f) % 360f, s, l)
  }

  fun hslToArgb(hue: Float, saturation: Float, lightness: Float): Int {
    val h = (((hue % 360f) + 360f) % 360f) / 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    if (s <= 1e-6f) {
      val v = (l * 255f).toInt().coerceIn(0, 255)
      return (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    fun channel(t: Float): Float {
      val tt = when {
        t < 0f -> t + 1f
        t > 1f -> t - 1f
        else -> t
      }
      return when {
        tt < 1f / 6f -> p + (q - p) * 6f * tt
        tt < 1f / 2f -> q
        tt < 2f / 3f -> p + (q - p) * (2f / 3f - tt) * 6f
        else -> p
      }
    }
    val r = (channel(h + 1f / 3f) * 255f).toInt().coerceIn(0, 255)
    val g = (channel(h) * 255f).toInt().coerceIn(0, 255)
    val b = (channel(h - 1f / 3f) * 255f).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
  }

  /** Clamp album-derived colors to the global design-system palette limits. */
  fun constrainAccentColor(color: Int, isDarkTheme: Boolean): Int {
    val hsl = rgbToHsl(color)
    val maxLight = if (isDarkTheme) DARK_MAX_LIGHTNESS else 0.80f
    val minLight = 0.08f
    val light = hsl[2].coerceIn(minLight, maxLight)
    return quantizeWithinLimits(hsl[0], hsl[1].coerceIn(0f, MAX_SATURATION), light, maxLight, minLight)
  }

  /** 8-bit RGB quantization can raise HSL saturation/lightness by ~0.01; back off until it complies. */
  private fun quantizeWithinLimits(
    hue: Float,
    saturation: Float,
    lightness: Float,
    maxLight: Float,
    minLight: Float = 0f,
  ): Int {
    var sat = saturation.coerceIn(0f, MAX_SATURATION)
    var light = lightness.coerceIn(minLight, maxLight)
    repeat(24) {
      val argb = hslToArgb(hue, sat, light)
      val back = rgbToHsl(argb)
      if (back[1] <= MAX_SATURATION + 0.0005f && back[2] <= maxLight + 0.0005f && back[2] >= minLight - 0.0005f) {
        return argb
      }
      sat = (sat - 0.01f).coerceAtLeast(0f)
      if (light > minLight) light = (light - 0.01f).coerceAtLeast(minLight) else light = (light + 0.01f).coerceAtMost(maxLight)
    }
    return hslToArgb(hue, 0f, light)
  }

  /**
   * Correct one cover sample before the Kawase pass: enforce the saturation
   * limit and avoid clipped black/white pixels (the caller still gets a
   * neutral default palette when the whole cover has no usable chroma).
   */
  fun correctCoverPixel(color: Int): Int {
    val alpha = (color ushr 24) and 0xFF
    if (alpha < 128) return 0xFF000000.toInt()
    val hsl = rgbToHsl(color)
    val sat = hsl[1].coerceIn(0f, MAX_SATURATION)
    val light = hsl[2].coerceIn(0.10f, 0.88f)
    return quantizeWithinLimits(hsl[0], sat, light, 0.88f, minLight = 0.10f)
  }

  /** One dual-filter Kawase pass: four diagonal taps, equal 0.25 weights. */
  fun kawaseBlurOnce(
    pixels: IntArray,
    size: Int = COVER_FIELD_SIZE,
    offset: Int = 8,
  ): IntArray {
    require(size > 0 && pixels.size >= size * size) { "invalid Kawase field" }
    val step = offset.coerceIn(1, maxOf(1, size / 2))
    val out = IntArray(size * size)
    for (y in 0 until size) {
      val y0 = (y - step).coerceIn(0, size - 1)
      val y1 = (y + step).coerceIn(0, size - 1)
      for (x in 0 until size) {
        val x0 = (x - step).coerceIn(0, size - 1)
        val x1 = (x + step).coerceIn(0, size - 1)
        val a = pixels[y0 * size + x0]
        val b = pixels[y0 * size + x1]
        val c = pixels[y1 * size + x0]
        val d = pixels[y1 * size + x1]
        val r = (((a ushr 16) and 0xFF) + ((b ushr 16) and 0xFF) + ((c ushr 16) and 0xFF) + ((d ushr 16) and 0xFF)) / 4
        val g = (((a ushr 8) and 0xFF) + ((b ushr 8) and 0xFF) + ((c ushr 8) and 0xFF) + ((d ushr 8) and 0xFF)) / 4
        val bl = ((a and 0xFF) + (b and 0xFF) + (c and 0xFF) + (d and 0xFF)) / 4
        out[y * size + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
      }
    }
    return out
  }

  /**
   * Software Gaussian blur for the Android 12-and-below Canvas fallback.
   * Runs once per cover on a worker thread over the 128² field (two separable
   * passes), then the bitmap is bilinear-upscaled by Canvas. This path does
   * not create a GLSurfaceView.
   */
  fun gaussianBlurOnce(
    pixels: IntArray,
    size: Int = COVER_FIELD_SIZE,
    sigma: Float = 3.2f,
  ): IntArray {
    require(size > 0 && pixels.size >= size * size) { "invalid Gaussian field" }
    val radius = (sigma * 2.5f).toInt().coerceIn(1, 16)
    val kernel = FloatArray(radius * 2 + 1) { i ->
      val d = (i - radius).toFloat()
      kotlin.math.exp(-(d * d) / (2f * sigma * sigma))
    }
    val sum = kernel.sum().coerceAtLeast(1e-6f)
    for (i in kernel.indices) kernel[i] /= sum

    fun horizontal(input: IntArray): IntArray {
      val out = IntArray(input.size)
      for (y in 0 until size) {
        val row = y * size
        for (x in 0 until size) {
          var r = 0f
          var g = 0f
          var b = 0f
          for (k in kernel.indices) {
            val sx = (x + k - radius).coerceIn(0, size - 1)
            val px = input[row + sx]
            val w = kernel[k]
            r += ((px ushr 16) and 0xFF) * w
            g += ((px ushr 8) and 0xFF) * w
            b += (px and 0xFF) * w
          }
          out[row + x] =
            (0xFF shl 24) or
              (r.toInt().coerceIn(0, 255) shl 16) or
              (g.toInt().coerceIn(0, 255) shl 8) or
              b.toInt().coerceIn(0, 255)
        }
      }
      return out
    }

    fun vertical(input: IntArray): IntArray {
      val out = IntArray(input.size)
      for (y in 0 until size) {
        for (x in 0 until size) {
          var r = 0f
          var g = 0f
          var b = 0f
          for (k in kernel.indices) {
            val sy = (y + k - radius).coerceIn(0, size - 1)
            val px = input[sy * size + x]
            val w = kernel[k]
            r += ((px ushr 16) and 0xFF) * w
            g += ((px ushr 8) and 0xFF) * w
            b += (px and 0xFF) * w
          }
          out[y * size + x] =
            (0xFF shl 24) or
              (r.toInt().coerceIn(0, 255) shl 16) or
              (g.toInt().coerceIn(0, 255) shl 8) or
              b.toInt().coerceIn(0, 255)
        }
      }
      return out
    }

    return vertical(horizontal(pixels))
  }

  fun relativeLuminance(color: Int): Float {
    fun linear(c: Int): Float {
      val s = c / 255f
      return if (s <= 0.04045f) s / 12.92f else Math.pow(((s + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    }
    val r = linear((color ushr 16) and 0xFF)
    val g = linear((color ushr 8) and 0xFF)
    val b = linear(color and 0xFF)
    return 0.2126f * r + 0.7152f * g + 0.0722f * b
  }

  fun contrastRatio(a: Int, b: Int): Float {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    val hi = maxOf(la, lb)
    val lo = minOf(la, lb)
    return (hi + 0.05f) / (lo + 0.05f)
  }

  /** Standard source-over composite in sRGB space. */
  fun compositeOver(foreground: Int, alpha: Float, background: Int): Int {
    val a = alpha.coerceIn(0f, 1f)
    fun ch(shift: Int): Int {
      val fg = (foreground ushr shift) and 0xFF
      val bg = (background ushr shift) and 0xFF
      return (fg * a + bg * (1f - a)).toInt().coerceIn(0, 255)
    }
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
  }

  /**
   * Choose a scrim so the theme's foreground reaches 4.5:1. Scrim strength is
   * capped at 35%; when that is insufficient (e.g. a white cover in dark
   * theme), fall back to a solid base color.
   */
  fun chooseContrastScrim(background: Int, isDarkTheme: Boolean): ScrimDecision {
    val fg = if (isDarkTheme) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    if (contrastRatio(fg, background) >= MIN_TEXT_CONTRAST) {
      return ScrimDecision(if (isDarkTheme) 0xFF000000.toInt() else 0xFFFFFFFF.toInt(), 0f, false)
    }
    val overlay = if (isDarkTheme) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    var step = 1
    while (step <= 35) {
      val alpha = step / 100f
      val composited = compositeOver(overlay, alpha, background)
      if (contrastRatio(fg, composited) >= MIN_TEXT_CONTRAST) {
        return ScrimDecision(overlay, alpha, false)
      }
      step++
    }
    return ScrimDecision(overlay, 1f, true)
  }
}
