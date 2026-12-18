package com.aura.liquidglass

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun glassLevel(raw: Float): Float = if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0.5f

class GlassStyle private constructor(val tintAlpha: Float, val blurRadius: Dp, val lensStrength: Float, val reduced: Boolean) {
  companion object {
    fun resolve(level: Float, reduceTransparency: Boolean, reduceMotion: Boolean): GlassStyle {
      val t = glassLevel(level)
      return GlassStyle(if (reduceTransparency) 1f else 0.16f + 0.84f * t,
        if (reduceTransparency || reduceMotion) 0.dp else (6f + 14f * t).dp,
        if (reduceTransparency || reduceMotion) 0f else 16f * (1f - t), reduceTransparency || reduceMotion)
    }
  }
}
val LocalGlassStyle = staticCompositionLocalOf { GlassStyle.resolve(0.5f, false, false) }

/** Observe the platform high-contrast-text preference without changing any app preference. */
@androidx.compose.runtime.Composable
fun rememberHighContrastText(): Boolean {
  val resolver = androidx.compose.ui.platform.LocalContext.current.contentResolver
  fun enabled() = runCatching { android.provider.Settings.Secure.getInt(resolver,"high_text_contrast_enabled",0)!=0 }.getOrDefault(false)
  val value = androidx.compose.runtime.remember(resolver) { androidx.compose.runtime.mutableStateOf(enabled()) }
  androidx.compose.runtime.DisposableEffect(resolver) {
    val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
      override fun onChange(selfChange:Boolean) { value.value=enabled() }
    }
    val registered=runCatching { resolver.registerContentObserver(android.provider.Settings.Secure.getUriFor("high_text_contrast_enabled"),false,observer) }.isSuccess
    onDispose { if(registered) resolver.unregisterContentObserver(observer) }
  }
  return value.value
}
