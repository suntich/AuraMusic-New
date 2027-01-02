package com.aura.lyrics.ui

import android.graphics.RenderEffect as AndroidRenderEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.unit.dp
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.ParsedLyrics
import kotlinx.coroutines.delay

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
)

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

/** First still-sounding line anchors overlapping TTML voices. End maxima let
 * us skip non-overlapping history without scanning the track on every tick. */
class VocalFocusIndex(private val lines:List<LyricLine>) {
  private val endMax=LongArray(lines.size).also { e -> for(i in lines.indices) e[i]=maxOf(lines[i].endMs,if(i==0) Long.MIN_VALUE else e[i-1]) }
  fun at(time:Long):Int {
    val last=findActiveLyricIndex(lines,time)
    if(last<0) return last
    var low=0;var high=last
    while(low<high){val mid=(low+high) ushr 1;if(endMax[mid]>time) high=mid else low=mid+1}
    return if(lines[low].startMs<=time && lines[low].endMs>time) low else last
  }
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

/** Three visual states, independent of focus scrolling, blur support and playback rate. */
enum class LyricInkPhase { PAST, ACTIVE, UPCOMING }
fun lyricInkPhase(start:Long,end:Long,position:Long,synced:Boolean) = when {
  !synced -> LyricInkPhase.ACTIVE
  position < start -> LyricInkPhase.UPCOMING
  position < end -> LyricInkPhase.ACTIVE
  else -> LyricInkPhase.PAST
}
fun lyricLineOpacity(phase:LyricInkPhase,distance:Int):Float = when(phase){
  LyricInkPhase.ACTIVE -> 1f
  LyricInkPhase.PAST -> if(distance<=1) .39f else .32f
  LyricInkPhase.UPCOMING -> if(distance<=1) .59f else .47f
}
