package com.aura.liquidglass

import android.content.Context
import android.graphics.*
import android.net.Uri
import androidx.annotation.RequiresApi
import java.io.File

private const val SIDE = 128

/** Prepared 128² fields: Android 13+ uses Kawase, Canvas fallback uses Gaussian. */
internal data class PreparedCover(
  val kawase: Bitmap,
  val gaussian: Bitmap,
)

/** Decode bounded input, color-correct, then run the one-time worker filters. */
internal fun prepareCover(context: Context, path: String): PreparedCover? {
  fun stream() = if (path.startsWith("content:") || path.startsWith("file:")) context.contentResolver.openInputStream(Uri.parse(path)) else File(path).inputStream()
  val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  stream()?.use { BitmapFactory.decodeStream(it, null, opts) }
  if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
  opts.inJustDecodeBounds = false
  while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize.coerceAtLeast(1) > SIDE * 2) opts.inSampleSize = opts.inSampleSize.coerceAtLeast(1) * 2
  val decoded = stream()?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
  val small = Bitmap.createScaledBitmap(decoded, SIDE, SIDE, true)
  if (small !== decoded) decoded.recycle()
  val src = IntArray(SIDE * SIDE); small.getPixels(src, 0, SIDE, 0, 0, SIDE, SIDE); small.recycle()
  // Color correction and exactly one Kawase pass run once per cover on the
  // worker thread; the per-frame path only performs the AGSL domain warp.
  val corrected = IntArray(src.size) { BackgroundColorPolicy.correctCoverPixel(src[it]) }
  val kawase = BackgroundColorPolicy.kawaseBlurOnce(corrected, SIDE, offset = 8)
  val gaussian = BackgroundColorPolicy.gaussianBlurOnce(corrected, SIDE)
  return PreparedCover(
    kawase = Bitmap.createBitmap(kawase, SIDE, SIDE, Bitmap.Config.ARGB_8888),
    gaussian = Bitmap.createBitmap(gaussian, SIDE, SIDE, Bitmap.Config.ARGB_8888),
  )
}

@RequiresApi(33)
internal fun coverShader(bitmap: Bitmap) = RuntimeShader("""
 uniform shader cover;
 uniform float2 screen;
 uniform float phase;
 uniform float grid;
 half4 main(float2 p) {
   float2 uv = floor(p * grid) / (grid * screen);
   float2 bend = float2(sin(uv.y * 4.3 + phase * .23), cos(uv.x * 3.7 - phase * .19));
   return cover.eval((uv * .78 + .11 + bend * .10) * 128.0);
 }
""").apply { setInputShader("cover", BitmapShader(bitmap,Shader.TileMode.MIRROR,Shader.TileMode.MIRROR).apply { setFilterMode(BitmapShader.FILTER_MODE_LINEAR) }) }
