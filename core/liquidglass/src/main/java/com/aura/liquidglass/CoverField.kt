package com.aura.liquidglass

import android.content.Context
import android.graphics.*
import android.net.Uri
import androidx.annotation.RequiresApi
import java.io.File

private const val SIDE = 128

/** Decode bounded input, correct extreme luminance, then four diagonal Kawase taps. Worker only. */
internal fun prepareCover(context: Context, path: String): Bitmap? {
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
  fun sample(x:Int,y:Int) = src[y.coerceIn(0,SIDE-1)*SIDE+x.coerceIn(0,SIDE-1)]
  val out = IntArray(src.size) { i ->
    val x=i%SIDE; val y=i/SIDE
    val a=sample(x-8,y-8); val b=sample(x+8,y-8); val c=sample(x-8,y+8); val d=sample(x+8,y+8)
    fun channel(n:Int) = (24+(((a ushr n and 255)+(b ushr n and 255)+(c ushr n and 255)+(d ushr n and 255))*0.20f).toInt()).coerceIn(24,228)
    Color.rgb(channel(16),channel(8),channel(0))
  }
  return Bitmap.createBitmap(out,SIDE,SIDE,Bitmap.Config.ARGB_8888)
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
