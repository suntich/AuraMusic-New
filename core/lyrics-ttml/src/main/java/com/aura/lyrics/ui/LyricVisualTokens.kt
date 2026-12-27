package com.aura.lyrics.ui

/**
 * Pure renderer tokens derived from AMLL R1 source and the task specification.
 *
 * R1 values (all under refs/amll-android/amll/src/main/java/dev/yaqmc/amll/ui/):
 * - AMLLStyle.kt:20-28: 34sp main, SemiBold, 0.97 inactive scale;
 * - AMLLStyle.kt:41-45: 0.70em background text, 0.75 inactive scale;
 * - AMLLStyle.kt:55-63: 20dp <=500dp padding, 1em otherwise, 1em word fade;
 * - AMLLStyle.kt:72-74: 35% center anchor;
 * - LyricVisualEffects.kt:6: max blur 5dp;
 * - LyricGroupBlurAnimation.kt:9-15: 400ms blur transition (250ms without spring);
 * - PositionStagger.kt:17-18,42-66: 50ms start, 1/1.05 decay;
 * - PositionStagger.kt:205-215: 500ms ease fallback without spring.
 */
object LyricVisualTokens {
  const val FOCUS_ANCHOR_FRACTION: Float = 0.35f
  const val MAIN_ACTIVE_SCALE: Float = 1.0f
  const val MAIN_INACTIVE_SCALE: Float = 0.97f
  const val BACKGROUND_ACTIVE_SCALE: Float = 1.0f
  const val BACKGROUND_INACTIVE_SCALE: Float = 0.75f
  const val BACKGROUND_TEXT_EM_SCALE: Float = 0.70f
  const val BACKGROUND_TEXT_ALPHA: Float = 0.40f
  const val BACKGROUND_WRAPPER_ALPHA_MS: Int = 300
  const val MAX_BLUR_DP: Float = 5.0f
  const val BLUR_TRANSITION_MS: Int = 400
  const val BLUR_TRANSITION_NO_SPRING_MS: Int = 250
  const val NO_SPRING_ALIGN_MS: Int = 500
  const val STAGGER_BASE_DELAY_MS: Float = 50.0f
  const val STAGGER_DECAY: Float = 1.0f / 1.05f
  const val STAGGER_MAX_DELAY_MS: Float = 700.0f
  const val NARROW_PADDING_DP: Float = 20.0f
  const val NARROW_VIEWPORT_BREAKPOINT_DP: Float = 500.0f
  const val WORD_FADE_EM_DEFAULT: Float = 1.0f
  const val MAIN_FONT_WEIGHT: Int = 600
  const val MAIN_FONT_SIZE_SP: Float = 34.0f
  const val SECONDARY_FONT_SIZE_SP: Float = 17.0f
  const val INTERLUDE_MIN_GAP_MS: Long = 7_000L
  const val RECOVER_AFTER_MANUAL_SCROLL_MS: Long = 3_000L
}
