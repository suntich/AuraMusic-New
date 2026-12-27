package com.aura.lyrics.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.ParsedLyrics
import kotlinx.coroutines.delay
import kotlin.math.pow
import kotlin.math.roundToInt

data class LyricsUiLabels(
  val noLyricsTitle: String = "暂无匹配歌词",
  val manualTempSearch: String = "手动临时搜词",
  val autoMatch: String = "自动匹配",
  val backToCurrent: String = "回到当前歌词",
  val cancelSelection: String = "取消选择",
  val selectedCount: (Int) -> String = { n -> "已选 $n 行" },
  val shareCard: String = "生成歌词卡片",
  val offsetReset: String = "归零",
  val manualSearchShort: String = "手动搜词",
  val offsetFineTune: String = "微调",
  val sourceLabel: String? = null,
  val menuCopy: String = "复制",
  val menuCalibrate: String = "校准时间",
  val menuSelect: String = "选择歌词",
  val scrollUp: String = "向上滚动歌词",
  val scrollDown: String = "向下滚动歌词",
)

/**
 * Distance fade tiers for lyric rows (focused row is 1.0, far rows approach 0.14).
 * Pure constants so they are testable without Compose.
 */
fun lyricRowAlphaForDistance(distance: Int, isActive: Boolean, hiddenPassed: Boolean, passed: Boolean): Float {
  if (hiddenPassed && passed) return 0f
  if (isActive || distance <= 0) return 1f
  return when (distance) {
    1 -> 0.56f
    2 -> 0.36f
    in 3..6 -> 0.22f
    else -> 0.14f
  }
}

fun lyricRowScaleForFocus(
  isActive: Boolean,
  isPlaying: Boolean,
  activeScale: Float = 1f,
  inactiveScale: Float = 0.97f,
  isBackground: Boolean = false,
  backgroundInactiveScale: Float = 0.75f,
): Float = when {
  isBackground && isPlaying && !isActive -> backgroundInactiveScale
  isActive || !isPlaying -> activeScale
  else -> inactiveScale
}

/** Quantized blur dp for the existing 0..5 tier helper; capped at upstream AMLL's 5dp. */
fun lyricBlurDpForTier(tier: Int, maxBlurDp: Float = 5f): Float {
  val cap = maxBlurDp.coerceIn(0f, 5f)
  val target = when (tier.coerceAtLeast(0)) {
    0 -> 0f
    1 -> 2f
    2 -> 3.5f
    else -> if (tier.coerceAtLeast(0) >= 3) 5f else 0f
  }
  return target.coerceAtMost(cap)
}

fun lyricBlurTierForRadiusDp(radiusDp: Float): Int = when {
  radiusDp >= 4.5f -> 3
  radiusDp >= 3.0f -> 2
  radiusDp >= 1.5f -> 1
  else -> 0
}

/**
 * Upstream AMLL distance blur rule (LyricVisualEffects.kt:6-30):
 * level = 1 + distance, narrowed viewports multiply by 0.8, result is
 * capped at 5dp. This renderer quantizes the animated radius to 0.5dp steps
 * so the cached RenderEffect table has 11 entries (0..5dp) and no per-frame
 * RenderEffect allocation is required.
 */
fun lyricBlurRadiusDp(
  distance: Int,
  isActive: Boolean,
  blurSuppressed: Boolean,
  maxBlurDp: Float,
  isNarrowViewport: Boolean = true,
): Float {
  if (isActive || blurSuppressed || distance <= 0 || distance > 6 || maxBlurDp <= 0.5f) return 0f
  val level = 1f + distance
  val adjusted = if (isNarrowViewport) level * 0.8f else level
  val capped = minOf(LyricVisualTokens.MAX_BLUR_DP, maxBlurDp.coerceIn(0f, LyricVisualTokens.MAX_BLUR_DP), adjusted)
  if (capped <= 0.5f) return 0f
  return (capped * 2f).roundToInt() / 2f
}

/** Pure-JVM frame extrapolation model for the lyric clock. */
data class LyricClockAnchor(
  val mediaMs: Long,
  val wallMs: Long,
  val playing: Boolean = false,
  val speed: Float = 1f,
  val durationMs: Long = 0L,
) {
  fun positionAt(nowWallMs: Long): Long {
    val elapsed = if (playing && nowWallMs >= wallMs) nowWallMs - wallMs else 0L
    val rate = if (speed.isFinite() && speed >= 0f) speed else 0f
    val projected = mediaMs + (elapsed * rate).toLong()
    val safeMedia = projected.coerceAtLeast(0L)
    return if (durationMs > 0L) safeMedia.coerceAtMost(durationMs) else safeMedia
  }
}

/** Pure-JVM focus animation policy matching AMLL's physical spring constants. */
data class LyricFocusSpring(val stiffness: Float, val dampingRatio: Float)

fun mainLineScaleSpring(): LyricFocusSpring =
  LyricFocusSpring(stiffness = 100f / 2f, dampingRatio = 25f / (2f * kotlin.math.sqrt(100f * 2f)))

fun backgroundLineScaleSpring(): LyricFocusSpring =
  LyricFocusSpring(stiffness = 50f, dampingRatio = 20f / (2f * kotlin.math.sqrt(50f)))

/**
 * Compose-equivalent focus scroll spring from AMLL FocusSpringPolicy.kt:11-66:
 * physical mass 0.9; slow (seek/interlude/unknown interval) k=90 c=15;
 * end-of-song k=140 c=22; ordinary interval 100..800ms interpolates k=170..220
 * with ratio=(1-(t-100)/700)^0.2 and c=2.2*sqrt(k).
 * Compose stiffness = k/mass, dampingRatio = c/(2*sqrt(k*mass)).
 */
fun lyricFocusSpringSpec(
  isSeeking: Boolean,
  isInterludeActive: Boolean,
  intervalMs: Long?,
  isEndOfSong: Boolean = false,
): LyricFocusSpring {
  val mass = 0.9f
  val physicalK: Float
  val physicalC: Float
  when {
    isSeeking || isInterludeActive -> {
      physicalK = 90f
      physicalC = 15f
    }
    isEndOfSong -> {
      physicalK = 140f
      physicalC = 22f
    }
    intervalMs == null -> {
      physicalK = 90f
      physicalC = 15f
    }
    else -> {
      val clamped = intervalMs.toFloat().coerceIn(100f, 800f)
      val ratio = (1f - (clamped - 100f) / 700f).coerceIn(0f, 1f)
      val decayed = ratio.toDouble().pow(0.2).toFloat()
      physicalK = 170f + decayed * 50f
      physicalC = kotlin.math.sqrt(physicalK) * 2.2f
    }
  }
  return LyricFocusSpring(
    stiffness = physicalK / mass,
    dampingRatio = physicalC / (2f * kotlin.math.sqrt(physicalK * mass)),
  )
}

/**
 * Target top for the focused lyric row. AMLL uses a Center anchor by default:
 * targetTop = viewport * alignPosition - rowHeight / 2 (FocusAnchor.kt:23-35).
 * Callers must keep the result finite and clamp it to the scrollable range.
 */
fun lyricFocusRowTopPx(
  viewportHeightPx: Float,
  alignPosition: Float,
  targetHeightPx: Float,
  centerAnchor: Boolean = true,
): Float {
  val viewport = viewportHeightPx.takeIf { it.isFinite() && it > 0f } ?: 0f
  val position = alignPosition.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.35f
  val height = targetHeightPx.takeIf { it.isFinite() && it > 0f } ?: 0f
  val anchorOffset = if (centerAnchor) height / 2f else 0f
  val top = viewport * position - anchorOffset
  return if (top.isFinite()) top else 0f
}

/**
 * Upstream AMLL stagger delay: 50ms initial step, decayed by 1/1.05 after the
 * focus group (refs/amll-android .../PositionStagger.kt:17-18,54-65).
 * The 120ms lead-in/35ms/line in the task brief were not found in R1 source;
 * do not treat them as measured upstream values.
 */
fun staggerDelayMsForIndex(index: Int, focusIndex: Int = 0, enabled: Boolean = true): Long {
  if (!enabled || index <= 0) return 0L
  var delay = 0f
  var base = 50f
  for (i in 0 until index) {
    delay += base
    if (i >= focusIndex) base *= 1f / 1.05f
  }
  return delay.coerceAtLeast(0f).toLong()
}

/**
 * Classifies a host position sample without relying on frame timing.
 * Explicit seek/jump never triggers the auto-advance stagger animation.
 */
fun isLyricSeekSample(
  previousMediaMs: Long,
  previousWallMs: Long,
  newMediaMs: Long,
  newWallMs: Long,
  speed: Float = 1f,
): Boolean {
  if (newMediaMs < 0L) return true
  if (newMediaMs < previousMediaMs) return true
  if (newMediaMs == previousMediaMs) return false
  val elapsedWall = (newWallMs - previousWallMs).coerceAtLeast(0L)
  // Use the predicted position at the new wall time (not the old anchor
  // sample) so a normal high-sample-rate clock is never misclassified as seek.
  val predicted = previousMediaMs + (elapsedWall * (if (speed.isFinite() && speed >= 0f) speed else 0f)).toLong()
  return kotlin.math.abs(newMediaMs - predicted) > 150L
}

fun advanceLyricClock(anchor: LyricClockAnchor, newMediaMs: Long, newWallMs: Long, speed: Float = 1f): Pair<LyricClockAnchor, Boolean> {
  val jump = isLyricSeekSample(
    previousMediaMs = anchor.mediaMs,
    previousWallMs = anchor.wallMs,
    newMediaMs = newMediaMs,
    newWallMs = newWallMs,
    speed = speed,
  )
  return LyricClockAnchor(newMediaMs.coerceAtLeast(0L), newWallMs, anchor.playing, speed, anchor.durationMs) to jump
}

/**
 * O(log N) binary search for the active lyric line index given track position + offset.
 * Returns -1 before a >=2.4s intro first line so intro breathing dots display cleanly.
 */
fun findActiveLyricIndex(lines: List<LyricLine>, posMs: Long): Int {
  if (lines.isEmpty()) return -1
  val safePos = posMs.coerceAtLeast(0L)
  val firstStart = lines.first().startMs
  if (firstStart >= 2400L && safePos < (firstStart - 160L)) {
    return -1
  }
  var low = 0
  var high = lines.lastIndex
  var candidate = 0
  while (low <= high) {
    val mid = (low + high) ushr 1
    if (lines[mid].startMs <= safePos) {
      candidate = mid
      low = mid + 1
    } else {
      high = mid - 1
    }
  }
  return candidate.coerceIn(0, lines.lastIndex)
}

/**
 * Maps distance from active line to discrete blur tiers (0 / 2 / 4 / 6 / 8 / 12 dp).
 * Lines farther than +/-6 from [activeIndex] skip GPU blur (tier 0) and attenuate opacity only.
 */
fun computeQuantizedBlurTier(
  distance: Int,
  isActive: Boolean,
  blurSuppressed: Boolean,
  maxBlurDp: Float,
): Int {
  if (isActive || blurSuppressed || distance <= 0 || distance > 6 || maxBlurDp <= 0.5f) return 0
  val clampedMax = maxBlurDp.coerceIn(0f, 12f)
  val targetDp =
    when (distance) {
      1 -> 2f
      2 -> 4f
      3, 4 -> 6f
      5 -> 8f
      else -> if (clampedMax >= 11.5f) 12f else 8f
    }.coerceAtMost(clampedMax)
  return when {
    targetDp >= 11.5f -> 5 // 12dp
    targetDp >= 7.5f -> 4  // 8dp
    targetDp >= 5.5f -> 3  // 6dp
    targetDp >= 3.5f -> 2  // 4dp
    targetDp >= 1.5f -> 1  // 2dp
    else -> 0
  }
}


@Composable internal fun rememberLyricClock(lyrics:ParsedLyrics?, currentPositionMs:Long,positionProvider:(()->Long)?,isPlaying:Boolean,seekSerial:Int):androidx.compose.runtime.MutableLongState {
  val currentPositionProvider by rememberUpdatedState(positionProvider)
  val livePositionMs = remember(lyrics?.rawContent) { mutableLongStateOf(currentPositionMs.coerceAtLeast(0L)) }

  LaunchedEffect(currentPositionMs, livePositionMs) {
    if(currentPositionProvider==null) livePositionMs.longValue = currentPositionMs.coerceAtLeast(0L)
  }

  LaunchedEffect(livePositionMs, isPlaying, currentPositionProvider != null, seekSerial) {
    val provider = currentPositionProvider
    if (provider != null) {
      livePositionMs.longValue = provider().coerceAtLeast(0L)
      if (isPlaying) {
        while (true) {
          withFrameNanos {
            currentPositionProvider?.let { p ->
              val nextPos = p().coerceAtLeast(0L)
              if (livePositionMs.longValue != nextPos) {
                livePositionMs.longValue = nextPos
              }
            }
          }
        }
      } else {
        while (true) {
          delay(64L)
          currentPositionProvider?.let { p ->
            val nextPos = p().coerceAtLeast(0L)
            if (livePositionMs.longValue != nextPos) {
              livePositionMs.longValue = nextPos
            }
          }
        }
      }
    }
  }

  return livePositionMs
}

/** Stable per-frame reader: callers read a provider once per draw/frame, not via recomposition. */
fun readLyricPositionForFrame(provider: () -> Long, offsetMs: Long = 0L): Long =
  (provider() + offsetMs).coerceAtLeast(0L)
