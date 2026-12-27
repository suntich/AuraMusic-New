package com.aura.lyrics.ui

/**
 * Pure-JVM quality policy for the three user-facing animation tiers.
 *
 * The host supplies the already-resolved depth-blur capability and a numeric
 * quality scale (AnimationQualityResolver uses 1.0 / 0.75 / 0.45):
 * - HIGH: all visual effects, blur only when hardware/SDK supports it;
 * - MEDIUM: no per-line depth blur and no long-note glow/emphasis;
 * - LOW: no blur, no emphasis, no background animation; spring scroll and
 *   word wipe stay enabled.
 *
 * This mapping lives in the lyric core so the policy can be unit-tested
 * without Android/Compose and is shared by every renderer source set.
 */
data class LyricRenderQualityProfile(
  val depthBlurEnabled: Boolean,
  val longNoteEmphasisEnabled: Boolean,
  val backgroundAnimationEnabled: Boolean,
  val springScrollEnabled: Boolean = true,
  val wordWipeEnabled: Boolean = true,
)

fun resolveLyricRenderQuality(
  enableDepthBlur: Boolean,
  qualityTierScale: Float,
  reduceMotion: Boolean = false,
): LyricRenderQualityProfile {
  val scale = if (qualityTierScale.isFinite()) qualityTierScale.coerceIn(0.25f, 1.5f) else 1f
  if (reduceMotion) {
    // Reduced-motion is a user accessibility preference: keep readable text
    // and word wipe, drop depth blur, long-note emphasis, background motion,
    // spring scroll and animated wave/glow effects.
    return LyricRenderQualityProfile(
      depthBlurEnabled = false,
      longNoteEmphasisEnabled = false,
      backgroundAnimationEnabled = false,
      springScrollEnabled = false,
      wordWipeEnabled = true,
    )
  }
  return when {
    scale <= 0.55f ->
      LyricRenderQualityProfile(
        depthBlurEnabled = false,
        longNoteEmphasisEnabled = false,
        backgroundAnimationEnabled = false,
        springScrollEnabled = true,
        wordWipeEnabled = true,
      )
    scale < 0.9f ->
      LyricRenderQualityProfile(
        depthBlurEnabled = false,
        longNoteEmphasisEnabled = false,
        backgroundAnimationEnabled = true,
        springScrollEnabled = true,
        wordWipeEnabled = true,
      )
    else ->
      LyricRenderQualityProfile(
        depthBlurEnabled = enableDepthBlur,
        longNoteEmphasisEnabled = true,
        backgroundAnimationEnabled = true,
        springScrollEnabled = true,
        wordWipeEnabled = true,
      )
  }
}

/** Number of rows outside the viewport that remain eligible for subcomposition. */
fun lyricOverscanRowBudget(overscanPx: Float, estimatedRowHeightPx: Float): Int {
  val overscan = overscanPx.takeIf { it.isFinite() && it > 0f } ?: 0f
  val row = estimatedRowHeightPx.takeIf { it.isFinite() && it > 0f } ?: 48f
  return if (overscan <= 0f) 2 else (overscan / row).toInt().coerceIn(2, 8)
}
