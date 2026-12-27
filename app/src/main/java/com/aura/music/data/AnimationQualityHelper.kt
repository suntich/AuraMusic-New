package com.aura.music.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

data class ResolvedAnimationQuality(
  val targetFps: Int,
  val shaderResolutionScale: Float,
  val staticGradientFallbackOnly: Boolean,
  val enableDepthBlur: Boolean,
  val qualityTierScale: Float,
  val enableLongNoteEmphasis: Boolean = true,
  val enableBackgroundAnimation: Boolean = true,
)

object AnimationQualityResolver {
  fun resolve(
    tier: AnimationQualityTier,
    isPowerSaveMode: Boolean,
    isLowRamDevice: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT,
  ): ResolvedAnimationQuality {
    val canHardwareBlur = sdkInt >= Build.VERSION_CODES.S
    val effectiveTier =
      when (tier) {
        AnimationQualityTier.AUTO -> when {
          isPowerSaveMode -> AnimationQualityTier.LOW
          isLowRamDevice || !canHardwareBlur -> AnimationQualityTier.MEDIUM
          else -> AnimationQualityTier.AUTO
        }
        else -> tier
      }

    return when (effectiveTier) {
      AnimationQualityTier.HIGH ->
        ResolvedAnimationQuality(
          targetFps = 60,
          shaderResolutionScale = 0.75f,
          staticGradientFallbackOnly = false,
          enableDepthBlur = canHardwareBlur,
          qualityTierScale = 1.0f,
          enableLongNoteEmphasis = true,
          enableBackgroundAnimation = true,
        )
      AnimationQualityTier.MEDIUM ->
        ResolvedAnimationQuality(
          targetFps = 30,
          shaderResolutionScale = 0.56f,
          staticGradientFallbackOnly = false,
          enableDepthBlur = false,
          qualityTierScale = 0.75f,
          enableLongNoteEmphasis = false,
          enableBackgroundAnimation = true,
        )
      AnimationQualityTier.LOW ->
        ResolvedAnimationQuality(
          targetFps = 15,
          shaderResolutionScale = 0.50f,
          staticGradientFallbackOnly = true,
          enableDepthBlur = false,
          qualityTierScale = 0.45f,
          enableLongNoteEmphasis = false,
          enableBackgroundAnimation = false,
        )
      AnimationQualityTier.AUTO ->
        ResolvedAnimationQuality(
          targetFps = 30,
          shaderResolutionScale = 0.62f,
          staticGradientFallbackOnly = false,
          enableDepthBlur = canHardwareBlur,
          qualityTierScale = 1.0f,
          enableLongNoteEmphasis = true,
          enableBackgroundAnimation = true,
        )
    }
  }
}

@Composable
fun rememberResolvedAnimationQuality(tier: AnimationQualityTier): ResolvedAnimationQuality {
  val context = LocalContext.current
  return remember(tier, context) {
    val pm = runCatching { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }.getOrNull()
    val am = runCatching { context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager }.getOrNull()
    val isPowerSave = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)
    val isLowRam = runCatching { am?.isLowRamDevice == true }.getOrDefault(false)
    AnimationQualityResolver.resolve(
      tier = tier,
      isPowerSaveMode = isPowerSave,
      isLowRamDevice = isLowRam,
    )
  }
}
