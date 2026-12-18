package com.aura.lyrics.ui

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.liquidglass.AdaptiveLuminance
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.liquidGlass
import com.aura.lyrics.model.LyricAgent
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricTextOrder
import com.aura.lyrics.model.ParsedLyrics
import com.aura.lyrics.parser.AmllLyricOptimizer
import com.aura.lyrics.parser.LyricWrapUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TAG_LYRICS = "AuraLyrics"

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

/**
 * Apple Music (iOS 27) + AMLL + Halcyon + Shiny custom-viewport synchronized lyric canvas:
 * - O(log N) binary search active index updated in real-time (playing, paused, and after seek).
 * - Custom viewport SubcomposeLayout with cached line heights & AMLL distance-cascaded springs.
 * - Direct touch-drag & fling velocity tracking (`pointerInput`) with instant 1:1 follow and 3s auto-return.
 * - Quantized RenderEffect blur (0 / 2 / 4 / 6 / 8 / 12 dp, `TileMode.DECAL`) strictly within +/-6 lines.
 * - DP width-balanced syllable karaoke wipe (`saveLayer` + `DstIn`) + sustained word pop + 3s interlude dots.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppleMusicLyricsView(
  lyrics: ParsedLyrics?,
  currentPositionMs: Long,
  trackOffsetMs: Long,
  config: LyricCustomizationConfig,
  isDarkTheme: Boolean,
  trackTitle: String,
  trackArtist: String,
  onSeekToMs: (Long) -> Unit,
  onAdjustOffsetMs: (Long) -> Unit = {},
  onResetOffsetMs: () -> Unit = {},
  onFetchWithLyrico: () -> Unit = {},
  onManualSearchLyrics: () -> Unit = {},
  onShareSelectedLyrics: (List<LyricLine>) -> Unit,
  modifier: Modifier = Modifier,
  labels: LyricsUiLabels = LyricsUiLabels(),
  showOffsetControlsExternal: Boolean? = null,
  onToggleOffsetControlsExternal: (() -> Unit)? = null,
  positionProvider: (() -> Long)? = null,
  isPlaying: Boolean = true,
  seekSerial: Int = 0,
  enableDepthBlur: Boolean = true,
  qualityTierScale: Float = 1f,
) {
  val scope = rememberCoroutineScope()
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val clampedQualityScale = qualityTierScale.coerceIn(0.25f, 1.5f)

  val currentPositionProvider by rememberUpdatedState(positionProvider)
  val livePositionMs = remember(lyrics?.rawContent) { mutableLongStateOf(currentPositionMs.coerceAtLeast(0L)) }

  LaunchedEffect(currentPositionMs, livePositionMs) {
    livePositionMs.longValue = currentPositionMs.coerceAtLeast(0L)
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

  val effectivePosProvider: () -> Long = remember(trackOffsetMs, livePositionMs) {
    { (livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L) }
  }

  var selectionMode by remember { mutableStateOf(false) }
  val selectedLineIds = remember { mutableStateListOf<String>() }

  val customFontFamily =
    remember(config.customFontPath) {
      val path = config.customFontPath
      if (!path.isNullOrBlank() && File(path).exists()) {
        runCatching { FontFamily(Font(File(path))) }.getOrNull() ?: FontFamily.SansSerif
      } else {
        FontFamily.SansSerif
      }
    }

  val lines = lyrics?.lines.orEmpty()
  val isSynced = lyrics?.isSynced == true
  val firstLineStart = lines.firstOrNull()?.startMs ?: 0L

  val activeIndex by
    remember(lines, trackOffsetMs, isSynced) {
      derivedStateOf {
        if (lines.isEmpty() || !isSynced) {
          -1
        } else {
          findActiveLyricIndex(lines, (livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L))
        }
      }
    }

  val showIntroDots by
    remember(lines, firstLineStart, trackOffsetMs, isSynced) {
      derivedStateOf {
        isSynced &&
          firstLineStart >= 2400L &&
          (livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L) < firstLineStart
      }
    }

  val activeMidInterludeIdx by
    remember(lines, trackOffsetMs, isSynced) {
      derivedStateOf {
        if (!isSynced || activeIndex !in lines.indices) {
          -1
        } else {
          val cur = lines[activeIndex]
          val next = lines.getOrNull(activeIndex + 1)
          if (next != null && next.startMs - cur.endMs >= 3000L) {
            val pos = (livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L)
            if (pos in cur.endMs until next.startMs) activeIndex else -1
          } else {
            -1
          }
        }
      }
    }

  var isUserTouchingOrDragging by remember(lyrics) { mutableStateOf(false) }
  var isUserBrowsingLyrics by remember(lyrics) { mutableStateOf(false) }
  var idleInteractionTick by remember(lyrics) { mutableIntStateOf(0) }
  var manualSnapRequestTick by remember(lyrics) { mutableIntStateOf(0) }

  LaunchedEffect(seekSerial) {
    if (seekSerial > 0) {
      isUserBrowsingLyrics = false
      isUserTouchingOrDragging = false
      manualSnapRequestTick++
    }
  }

  val blurSuppressedRaw = !enableDepthBlur || isUserTouchingOrDragging || isUserBrowsingLyrics || selectionMode || !isSynced
  val blurGain by animateFloatAsState(
    targetValue = if (blurSuppressedRaw) 0f else 1f,
    animationSpec = tween(durationMillis = 180),
    label = "blurSuppressFade",
  )
  val blurSuppressed = blurGain < 0.08f

  val baseFg = if (isDarkTheme) Color.White else Color(0xFF10131C)

  val effectiveMaxBlur =
    if (!enableDepthBlur) 0f
    else (config.maxBlurDp * clampedQualityScale).coerceIn(0f, 12f)

  // Quantized discrete blur RenderEffects (tiers 0..5 => 0/2/4/6/8/12 dp)
  val quantizedBlurEffects: Array<ComposeRenderEffect?> =
    remember(density, effectiveMaxBlur) {
      val tierDps = floatArrayOf(0f, 2f, 4f, 6f, 8f, 12f)
      Array(tierDps.size) { tier ->
        val dpVal = tierDps[tier].coerceAtMost(effectiveMaxBlur).coerceAtLeast(0f)
        if (tier == 0 || dpVal <= 0.5f || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
          null
        } else {
          val radiusPx = with(density) { dpVal.dp.toPx() }.coerceIn(0.5f, 54f)
          runCatching {
            AndroidRenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.DECAL).asComposeRenderEffect()
          }.getOrNull()
        }
      }
    }

  var hasInitialSyncedScroll by remember(lyrics) { mutableStateOf(false) }
  var prevActiveForCascade by remember(lyrics) { mutableIntStateOf(activeIndex) }
  var lastScrollDirection by remember(lyrics) { mutableIntStateOf(1) }
  var cascadeRevision by remember(lyrics) { mutableIntStateOf(0) }

  LaunchedEffect(activeIndex) {
    if (activeIndex != prevActiveForCascade) {
      if (activeIndex >= 0 && prevActiveForCascade >= 0) {
        lastScrollDirection = if (activeIndex > prevActiveForCascade) 1 else -1
        cascadeRevision++
      }
      prevActiveForCascade = activeIndex
      runCatching {
        Log.d(
          TAG_LYRICS,
          "activeIndex=$activeIndex posMs=${effectivePosProvider()} browsing=$isUserBrowsingLyrics playing=$isPlaying",
        )
      }
    }
  }

  val scrollOffsetAnim = remember(lyrics) { Animatable(0f) }
  val lineHeightsPx = remember(lyrics, config.fontSizeSp, config.showTranslation, config.showTransliteration) {
    mutableStateMapOf<Int, Int>()
  }
  var introMeasuredHeightPx by remember(lyrics) { mutableIntStateOf(with(density) { 44.dp.roundToPx() }) }

  val lineSpacingPx = with(density) { config.lineSpacingDp.coerceIn(14f, 44f).dp.toPx() }.coerceAtLeast(12f)
  val topPadPx = with(density) { 36.dp.toPx() }.coerceAtLeast(0f)
  val bottomPadPx = with(density) { 96.dp.toPx() }.coerceAtLeast(0f)
  val defaultEstimatedLineHeightPx = with(density) { (config.fontSizeSp.coerceIn(18f, 44f) * 2.1f).dp.toPx() }.coerceAtLeast(48f)

  fun estimateItemTopPx(idx: Int): Float {
    val introOffset = if (config.showInterludes && showIntroDots) (introMeasuredHeightPx + lineSpacingPx) else 0f
    var acc = topPadPx + introOffset
    val safeIdx = idx.coerceIn(0, lines.size)
    for (i in 0 until safeIdx) {
      val h = lineHeightsPx[i]?.toFloat() ?: defaultEstimatedLineHeightPx
      acc += h + lineSpacingPx
    }
    return acc
  }

  fun totalContentHeightPx(): Float = estimateItemTopPx(lines.size) + bottomPadPx

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val rawViewportHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(0f)
    val stableViewportHeightPx = ((rawViewportHeightPx / 32f).roundToInt() * 32f).coerceAtLeast(0f)
    val focalTopPx = (stableViewportHeightPx * config.alignPosition.coerceIn(.2f,.6f)).coerceAtLeast(0f)

    // Auto-return after 3s idle when manually browsing
    LaunchedEffect(idleInteractionTick, isUserTouchingOrDragging, isUserBrowsingLyrics, selectionMode) {
      if (isUserBrowsingLyrics && !isUserTouchingOrDragging && !selectionMode) {
        delay(3_000L)
        isUserBrowsingLyrics = false
        manualSnapRequestTick++
      }
    }

    suspend fun scrollActiveLineWithSpring(targetLyricIdx: Int, immediateFirstSnap: Boolean) {
      if (!isSynced || stableViewportHeightPx <= 0f) return
      val itemTop =
        if (targetLyricIdx < 0) topPadPx
        else estimateItemTopPx(targetLyricIdx)
      val maxScroll = (totalContentHeightPx() - stableViewportHeightPx).coerceAtLeast(0f)
      val targetScroll = (itemTop - focalTopPx).coerceIn(0f, maxScroll.coerceAtLeast(0f))
      try {
        if (immediateFirstSnap || !config.springScroll) {
          scrollOffsetAnim.snapTo(targetScroll)
          runCatching { Log.d(TAG_LYRICS, "initialSnap idx=$targetLyricIdx targetScroll=$targetScroll") }
          return
        }
        val delta = targetScroll - scrollOffsetAnim.value
        if (abs(delta) > stableViewportHeightPx * 1.4f) {
          // Far jump / seek: snap cleanly near destination, then finish with smooth spring glide
          val nearStart = (targetScroll - kotlin.math.sign(delta) * (stableViewportHeightPx * 0.45f)).coerceIn(0f, maxScroll)
          scrollOffsetAnim.snapTo(nearStart)
        }
        if (abs(targetScroll - scrollOffsetAnim.value) > 1.5f) {
          runCatching {
            Log.d(TAG_LYRICS, "springScroll idx=$targetLyricIdx target=$targetScroll from=${scrollOffsetAnim.value}")
          }
          scrollOffsetAnim.animateTo(
            targetValue = targetScroll,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 148f),
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        runCatching { Log.w(TAG_LYRICS, "Lyrics scroll degraded cleanly", t) }
      }
    }

    LaunchedEffect(activeIndex, isUserBrowsingLyrics, selectionMode, isSynced, stableViewportHeightPx, manualSnapRequestTick) {
      if (isSynced && !isUserBrowsingLyrics && !selectionMode && stableViewportHeightPx > 0f) {
        val isFirst = !hasInitialSyncedScroll
        hasInitialSyncedScroll = true
        scrollActiveLineWithSpring(activeIndex, immediateFirstSnap = isFirst)
      }
    }

    if (lines.isEmpty()) {
      Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Text(
          text = labels.noLyricsTitle,
          color = baseFg.copy(alpha = 0.88f),
          fontSize = 22.sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )
        androidx.compose.material3.TextButton(onClick=onManualSearchLyrics) { Text(labels.manualTempSearch) }
        Spacer(Modifier.height(8.dp))
        Text(
          text = "$trackTitle · $trackArtist",
          color = baseFg.copy(alpha = 0.54f),
          fontSize = 14.sp,
          textAlign = TextAlign.Center,
        )
      }
    } else {
      val overscanPx = with(density) { 240.dp.toPx() }.coerceAtLeast(160f)

      SubcomposeLayout(
        modifier =
          Modifier
            .fillMaxSize()
            .pointerInput(lyrics, stableViewportHeightPx, lines.size) {
              val touchSlop = viewConfiguration.touchSlop
              val decaySpec = exponentialDecay<Float>(frictionMultiplier = 1.9f)
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)
                var prevY = down.position.y
                val startPos = down.position
                var dragging = false

                while (true) {
                  val event = awaitPointerEvent(PointerEventPass.Initial)
                  val ptr = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                  if (ptr == null || !ptr.pressed) {
                    if (dragging) {
                      isUserTouchingOrDragging = false
                      idleInteractionTick++
                      val vy = tracker.calculateVelocity().y
                      if (abs(vy) > 120f) {
                        scope.launch {
                          val maxS = (totalContentHeightPx() - stableViewportHeightPx).coerceAtLeast(0f)
                          scrollOffsetAnim.updateBounds(lowerBound = 0f, upperBound = maxS)
                          runCatching { scrollOffsetAnim.animateDecay(-vy, decaySpec) }
                          scrollOffsetAnim.updateBounds(lowerBound = Float.NEGATIVE_INFINITY, upperBound = Float.POSITIVE_INFINITY)
                          idleInteractionTick++
                        }
                      }
                    }
                    break
                  }
                  tracker.addPosition(ptr.uptimeMillis, ptr.position)
                  val dy = ptr.position.y - prevY
                  prevY = ptr.position.y
                  val movedDist = hypot(ptr.position.x - startPos.x, ptr.position.y - startPos.y)
                  if (!dragging && movedDist > touchSlop) {
                    dragging = true
                    isUserTouchingOrDragging = true
                    isUserBrowsingLyrics = true
                    idleInteractionTick++
                  }
                  if (dragging) {
                    idleInteractionTick++
                    scope.launch {
                      val maxS = (totalContentHeightPx() - stableViewportHeightPx).coerceAtLeast(0f)
                      scrollOffsetAnim.stop()
                      scrollOffsetAnim.snapTo((scrollOffsetAnim.value - dy).coerceIn(0f, maxS.coerceAtLeast(0f)))
                    }
                  }
                }
              }
            }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
              drawContent()
              drawRect(
                brush =
                  Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.06f to Color.Black,
                    0.90f to Color.Black,
                    1.0f to Color.Transparent,
                  ),
                blendMode = BlendMode.DstIn,
              )
            }
            .testTag("lyrics_lazy_column"),
      ) { constraints ->
        val widthPx = constraints.maxWidth.coerceAtLeast(1)
        val heightPx = constraints.maxHeight.coerceAtLeast(1)
        val childConstraints = Constraints(minWidth = widthPx, maxWidth = widthPx)
        val curScrollY = scrollOffsetAnim.value

        val visTop = curScrollY - overscanPx
        val visBottom = curScrollY + heightPx + overscanPx

        val placedPlaceables = mutableListOf<Pair<Int, androidx.compose.ui.layout.Placeable>>()

        // Optional intro breathing dots at top
        if (config.showInterludes && showIntroDots && topPadPx + introMeasuredHeightPx >= visTop && topPadPx <= visBottom) {
          val introMeas =
            subcompose("intro_interlude") {
              InterludeBreathingDots(
                progressProvider = {
                  (effectivePosProvider().toFloat() / firstLineStart.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                },
                baseFg = baseFg,
                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp, start = 2.dp),
              )
            }
          val introPlaceable = introMeas.firstOrNull()?.measure(childConstraints)
          if (introPlaceable != null) {
            introMeasuredHeightPx = introPlaceable.height.coerceAtLeast(24)
            placedPlaceables.add((topPadPx - curScrollY).roundToInt() to introPlaceable)
          }
        }

        // Accumulate vertical layout positions incrementally & subcompose visible window + active line
        var runningY = topPadPx + (if (config.showInterludes && showIntroDots) (introMeasuredHeightPx + lineSpacingPx) else 0f)
        for (idx in lines.indices) {
          val line = lines[idx]
          val cachedH = lineHeightsPx[idx]?.toFloat() ?: defaultEstimatedLineHeightPx
          val itemBottom = runningY + cachedH
          val isVisibleInWindow = (itemBottom >= visTop && runningY <= visBottom) || idx == activeIndex

          if (isVisibleInWindow) {
            val slotMeasurables =
              subcompose("${idx}_${line.id}") {
                val isActive = if (isSynced) idx == activeIndex else true
                val distance =
                  when {
                    !isSynced -> 0
                    activeIndex >= 0 -> abs(idx - activeIndex).coerceAtLeast(0)
                    else -> (idx + 1).coerceAtLeast(1)
                  }
                val isSelected = selectedLineIds.contains(line.id)
                val blurTier = computeQuantizedBlurTier(distance, isActive, blurSuppressed, effectiveMaxBlur)
                val lineRenderEffect = quantizedBlurEffects[blurTier]

                val targetAlpha =
                  when {
                    config.hidePassedLines && idx<activeIndex && !isUserBrowsingLyrics && !selectionMode -> 0f
                    selectionMode && isSelected -> 1f
                    selectionMode -> 0.36f
                    isActive || blurSuppressed -> 1f
                    distance == 1 -> 0.56f
                    distance == 2 -> 0.36f
                    distance <= 6 -> 0.22f
                    else -> 0.14f
                  }.coerceIn(0f, 1f)

                val targetScale =
                  if (isActive && isSynced) {
                    config.syllableScaleBoost.coerceIn(1.0f, 1.08f)
                  } else {
                    0.96f
                  }

                val alphaAnim = remember { Animatable(targetAlpha) }
                val scaleAnim = remember { Animatable(targetScale) }
                val cascadeOffsetAnim = remember { Animatable(0f) }

                LaunchedEffect(targetAlpha) {
                  alphaAnim.animateTo(
                    targetValue = targetAlpha,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 260f),
                  )
                }

                LaunchedEffect(targetScale, config.syllableSpringDamping) {
                  scaleAnim.animateTo(
                    targetValue = targetScale,
                    animationSpec =
                      spring(
                        dampingRatio = config.syllableSpringDamping.coerceIn(0.45f, 1.0f),
                        stiffness = 240f,
                      ),
                  )
                }

                // AMLL distance-cascaded spring delay (~45ms/line capped smoothly)
                val cascadeDisplacementPx = with(density) { 9.dp.toPx() }
                LaunchedEffect(cascadeRevision) {
                  if (cascadeRevision > 0 && isSynced && !blurSuppressed && distance <= 7) {
                    val delayMs = ((distance * 45L) * clampedQualityScale).toLong().coerceIn(0L, 380L)
                    val impulse = lastScrollDirection * (cascadeDisplacementPx + distance * 2.5f)
                    cascadeOffsetAnim.snapTo(impulse.coerceIn(-44f, 44f))
                    if (delayMs > 0L) delay(delayMs)
                    cascadeOffsetAnim.animateTo(
                      targetValue = 0f,
                      animationSpec = spring(dampingRatio = 0.78f, stiffness = 150f),
                    )
                  } else if (cascadeOffsetAnim.value != 0f) {
                    cascadeOffsetAnim.snapTo(0f)
                  }
                }

                val horizontalAlignment =
                  when (line.agent) {
                    LyricAgent.DUET_OPPOSITE -> Alignment.End
                    else -> Alignment.Start
                  }
                val textAlign =
                  when (line.agent) {
                    LyricAgent.DUET_OPPOSITE -> TextAlign.End
                    else -> TextAlign.Start
                  }

                val lineModifier =
                  Modifier
                    .fillMaxWidth()
                    .let { mod ->
                      if (isSelected) {
                        mod
                          .clip(RoundedCornerShape(14.dp))
                          .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.20f))
                      } else {
                        mod
                      }
                    }
                    .graphicsLayer {
                      clip = false
                      alpha = alphaAnim.value.coerceIn(0f, 1f)
                      val sc = scaleAnim.value.coerceIn(0.85f, 1.15f)
                      scaleX = sc
                      scaleY = sc
                      translationY = cascadeOffsetAnim.value
                      transformOrigin =
                        TransformOrigin(
                          if (line.agent == LyricAgent.DUET_OPPOSITE) 1f else 0f,
                          0.5f,
                        )
                      renderEffect = lineRenderEffect
                    }
                    .combinedClickable(
                      interactionSource = remember { MutableInteractionSource() },
                      indication = null,
                      onClick = {
                        if (selectionMode) {
                          if (isSelected) selectedLineIds.remove(line.id) else selectedLineIds.add(line.id)
                        } else if (isSynced) {
                          isUserBrowsingLyrics = false
                          isUserTouchingOrDragging = false
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          val targetMs = (line.startMs - trackOffsetMs).coerceAtLeast(0L)
                          onSeekToMs(targetMs)
                          scope.launch {
                            scrollActiveLineWithSpring(idx, immediateFirstSnap = false)
                          }
                        }
                      },
                      onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        selectionMode = true
                        if (!isSelected) selectedLineIds.add(line.id)
                      },
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp)

                Column(modifier = Modifier.fillMaxWidth()) {
                  Column(
                    modifier = lineModifier,
                    horizontalAlignment = horizontalAlignment,
                  ) {
                    val weight = FontWeight(config.fontWeightValue.coerceIn(400, 900))
                    val clampedFontSize = config.fontSizeSp.coerceIn(18f, 44f)
                    val mainStyle =
                      TextStyle(
                        fontFamily = customFontFamily,
                        fontSize = clampedFontSize.sp,
                        fontWeight = weight,
                        lineHeight = (clampedFontSize * 1.24f).sp,
                        letterSpacing = (-0.35).sp,
                        textAlign = textAlign,
                      )

                    if (line.hasWordTiming && isActive && isSynced) {
                      SyllableProgressLine(
                        line = line,
                        positionProvider = effectivePosProvider,
                        baseFg = baseFg,
                        textStyle = mainStyle,
                        fadeWidth = config.wordFadeWidth,
                      )
                    } else {
                      Text(
                        text = line.text,
                        style =
                          if (isActive && isSynced) {
                            mainStyle.copy(
                              fontWeight = FontWeight.Bold,
                              shadow = Shadow(color = baseFg.copy(alpha = 0.30f), blurRadius = 16f),
                            )
                          } else {
                            mainStyle.copy(fontWeight = FontWeight.Bold)
                          },
                        color = if (isActive) baseFg else baseFg.copy(alpha = 0.86f),
                      )
                    }

                    if (!line.backingText.isNullOrBlank()) {
                      val bgStyle=mainStyle.copy(fontSize=(clampedFontSize*.67f).sp,lineHeight=(clampedFontSize*.88f).sp,fontWeight=FontWeight.Medium)
                      if(line.backingVocals.isNotEmpty() && line.timedWords!=false) SyllableProgressLine(
                        line.copy(id="${line.id}-bg",text=line.backingText,syllables=line.backingVocals),effectivePosProvider,
                        baseFg.copy(alpha=.78f),bgStyle,config.wordFadeWidth)
                      else Text(line.backingText,style=bgStyle,color=baseFg.copy(alpha=.67f))
                    }

                    val subFontSize = (clampedFontSize * config.subLineScale.coerceIn(0.45f, 0.9f)).sp
                    val subColor = baseFg.copy(alpha = if (isActive) 0.82f else 0.50f)
                    when (config.textOrder) {
                      LyricTextOrder.ORIGINAL_TRANSLIT_TRANSLATION -> {
                        if (config.showTransliteration && !line.transliteration.isNullOrBlank()) {
                          Text(
                            text = line.transliteration,
                            fontFamily = customFontFamily,
                            fontSize = (clampedFontSize*.47f).sp,
                            color = subColor,
                            textAlign = textAlign,
                            modifier = Modifier.padding(top = 4.dp),
                          )
                        }
                        if (config.showTranslation && !line.translation.isNullOrBlank()) {
                          Text(
                            text = line.translation,
                            fontFamily = customFontFamily,
                            fontSize = subFontSize,
                            color = subColor,
                            textAlign = textAlign,
                            modifier = Modifier.padding(top = 3.dp),
                          )
                        }
                      }
                      LyricTextOrder.ORIGINAL_TRANSLATION_TRANSLIT -> {
                        if (config.showTranslation && !line.translation.isNullOrBlank()) {
                          Text(
                            text = line.translation,
                            fontFamily = customFontFamily,
                            fontSize = subFontSize,
                            color = subColor,
                            textAlign = textAlign,
                            modifier = Modifier.padding(top = 4.dp),
                          )
                        }
                        if (config.showTransliteration && !line.transliteration.isNullOrBlank()) {
                          Text(
                            text = line.transliteration,
                            fontFamily = customFontFamily,
                            fontSize = (clampedFontSize*.47f).sp,
                            color = subColor,
                            textAlign = textAlign,
                            modifier = Modifier.padding(top = 3.dp),
                          )
                        }
                      }
                      LyricTextOrder.ORIGINAL_ONLY -> Unit
                    }
                  }

                  if (config.showInterludes && activeMidInterludeIdx == idx) {
                    val nextStart = lines.getOrNull(idx + 1)?.startMs
                    if (nextStart != null) {
                      InterludeBreathingDots(
                        progressProvider = {
                          val span = (nextStart - line.endMs).toFloat().coerceAtLeast(1f)
                          ((effectivePosProvider() - line.endMs).toFloat() / span).coerceIn(0f, 1f)
                        },
                        baseFg = baseFg,
                        modifier = Modifier.padding(top = 10.dp),
                      )
                    }
                  }
                }
              }
            val placeable = slotMeasurables.firstOrNull()?.measure(childConstraints)
            if (placeable != null) {
              val actualH = placeable.height.coerceAtLeast(1)
              if (lineHeightsPx[idx] != actualH) {
                lineHeightsPx[idx] = actualH
              }
              placedPlaceables.add((runningY - curScrollY).roundToInt() to placeable)
              runningY += actualH.toFloat() + lineSpacingPx
              continue
            }
          }
          runningY += cachedH + lineSpacingPx
        }

        layout(widthPx, heightPx) {
          placedPlaceables.forEach { (yPx, placeable) ->
            placeable.placeWithLayer(0, yPx)
          }
        }
      }
    }

    // Floating "回到当前歌词" capsule while user manually browses lyrics
    AnimatedVisibility(
      visible = isUserBrowsingLyrics && isSynced && activeIndex >= 0 && !selectionMode,
      enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
      exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 10.dp),
    ) {
      LiquidGlassPillButton(
        text = labels.backToCurrent,
        icon = Icons.Rounded.MyLocation,
        isDarkTheme = isDarkTheme,
        highlighted = false,
        modifier = Modifier.testTag("back_to_current_lyric_btn"),
        onClick = {
          isUserBrowsingLyrics = false
          isUserTouchingOrDragging = false
          manualSnapRequestTick++
        },
      )
    }

    // Transient quote card action bar ONLY shown when the user explicitly long-presses to select lines
    AnimatedVisibility(
      visible = selectionMode,
      modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .liquidGlass(
              style =
                LiquidGlassStyle(
                  cornerRadius = 24.dp,
                  tintColor = if (isDarkTheme) Color(0xCC1E2230) else Color(0xE8FFFFFF),
                  isDarkBehind = isDarkTheme,
                ),
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IconButton(
          onClick = {
            selectionMode = false
            selectedLineIds.clear()
          },
          modifier = Modifier.size(48.dp),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = labels.cancelSelection, tint = baseFg)
        }
        Text(
          text = labels.selectedCount(selectedLineIds.size),
          color = baseFg,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.sp,
        )
        LiquidGlassPillButton(
          text = labels.shareCard,
          icon = Icons.Rounded.Share,
          isDarkTheme = isDarkTheme,
          highlighted = true,
          onClick = {
            val chosen = lines.filter { selectedLineIds.contains(it.id) }
            onShareSelectedLyrics(chosen)
            selectionMode = false
            selectedLineIds.clear()
          },
        )
      }
    }
  }
}

@Composable
private fun InterludeBreathingDots(
  progressProvider: () -> Float,
  baseFg: Color,
  modifier: Modifier = Modifier,
) {
  val progress = progressProvider().coerceIn(0f, 1f)
  val enterScale by remember(progress > 0f) {
    derivedStateOf {
      val t = (progress * 8f).coerceIn(0f, 1f)
      if (t >= 1f) 1f else (1f - 2.0f.pow(-10f * t)).coerceIn(0.2f, 1f)
    }
  }
  val inf = rememberInfiniteTransition(label = "interlude")
  val phase by inf.animateFloat(
    initialValue = 0f,
    targetValue = (2f * PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Restart),
    label = "dotPhase",
  )
  Row(
    modifier =
      modifier
        .padding(horizontal = 4.dp, vertical = 8.dp)
        .graphicsLayer {
          scaleX = enterScale
          scaleY = enterScale
          alpha = enterScale
        },
    horizontalArrangement = Arrangement.spacedBy(9.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(3) { idx ->
      val startThresh = idx / 3f
      val endThresh = (idx + 1) / 3f
      val dotProgress = ((progress - startThresh) / (endThresh - startThresh)).coerceIn(0f, 1f)
      val sineBreath = 0.5f + 0.5f * sin(phase - idx * 0.85f)
      val activeScale = (0.88f + 0.24f * sineBreath).coerceIn(0.84f, 1.16f)
      val alpha = (0.28f + 0.45f * dotProgress + 0.24f * sineBreath).coerceIn(0.26f, 0.96f)
      Box(
        modifier =
          Modifier
            .size((10.dp * activeScale).coerceAtLeast(8.dp))
            .clip(CircleShape)
            .background(baseFg.copy(alpha = alpha)),
      )
    }
  }
}

private data class AlignedSyllableSlice(
  val startMs: Long,
  val endMs: Long,
  val isEmphasized: Boolean,
  val visualLeft: Float,
  val visualRight: Float,
  val clipLeft: Float,
  val clipRight: Float,
  val lineTop: Float,
  val lineBottom: Float,
  val lineHeight: Float,
  val sliceLayout: TextLayoutResult?,
)

private data class MeasuredWrappedRow(
  val layoutResult: TextLayoutResult,
  val yOffsetPx: Float,
  val slices: List<AlignedSyllableSlice>,
)

private data class MeasuredKaraokeParagraph(
  val totalHeightPx: Float,
  val rows: List<MeasuredWrappedRow>,
)

private fun isSustainedEmphasisUnit(unit: LyricWrapUnit): Boolean {
  val trimmed = unit.text.trim()
  if (trimmed.isEmpty()) return false
  val dur = unit.endMs - unit.startMs
  if (dur < 1000L) return false
  return if (unit.isCjkUnit) {
    trimmed.length in 1..4
  } else {
    trimmed.length in 2..9
  }
}

private fun buildKaraokeRows(
  line: LyricLine,
  maxWidthPx: Int,
  textMeasurer: TextMeasurer,
  boldStyle: TextStyle,
): MeasuredKaraokeParagraph {
  val units = AmllLyricOptimizer.segmentLyricUnits(line)
  if (units.isEmpty()) {
    val fallbackLayout =
      textMeasurer.measure(
        text = line.text,
        style = boldStyle,
        softWrap = true,
        constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1)),
      )
    return MeasuredKaraokeParagraph(
      totalHeightPx = fallbackLayout.size.height.toFloat().coerceAtLeast(1f),
      rows = listOf(MeasuredWrappedRow(fallbackLayout, 0f, emptyList())),
    )
  }

  val wrappedRows =
    runCatching {
      AmllLyricOptimizer.dpWrapLyricUnits(
        units = units,
        maxWidthPx = maxWidthPx.toFloat(),
        textMeasurer = textMeasurer,
        textStyle = boldStyle.copy(textAlign = TextAlign.Start),
      )
    }.getOrNull().orEmpty()

  if (wrappedRows.isEmpty()) {
    val fallbackLayout =
      textMeasurer.measure(
        text = line.text,
        style = boldStyle,
        softWrap = true,
        constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1)),
      )
    return MeasuredKaraokeParagraph(
      totalHeightPx = fallbackLayout.size.height.toFloat().coerceAtLeast(1f),
      rows = listOf(MeasuredWrappedRow(fallbackLayout, 0f, emptyList())),
    )
  }

  val builtRows = mutableListOf<MeasuredWrappedRow>()
  var yCursor = 0f

  wrappedRows.forEach { wRow ->
    val rowText = wRow.fullText
    val rowLayout =
      textMeasurer.measure(
        text = rowText,
        style = boldStyle,
        softWrap = false,
      )
    val rowH = rowLayout.size.height.toFloat().coerceAtLeast(1f)
    val slices = mutableListOf<AlignedSyllableSlice>()

    if (rowLayout.lineCount > 0 && rowText.isNotEmpty()) {
      val lineTop = rowLayout.getLineTop(0)
      val lineBottom = rowLayout.getLineBottom(0)
      val lineLeftEdge = rowLayout.getLineLeft(0)
      val lineRightEdge = rowLayout.getLineRight(0)

      var charCursor = 0
      wRow.units.forEachIndexed { uIdx, unit ->
        val rawLen = unit.text.length
        // account for trimStart on rowText if leading spaces were stripped
        val segStart = charCursor.coerceIn(0, rowText.length)
        val matchedEnd =
          if (uIdx == 0 && !rowText.startsWith(unit.text) && unit.text.isBlank()) {
            segStart
          } else {
            (segStart + rawLen).coerceIn(segStart, rowText.length)
          }
        charCursor = matchedEnd

        if (matchedEnd > segStart) {
          val x1 =
            if (segStart <= 0) lineLeftEdge
            else rowLayout.getHorizontalPosition(segStart, usePrimaryDirection = true)
          val x2 =
            if (matchedEnd >= rowText.length) lineRightEdge
            else rowLayout.getHorizontalPosition(matchedEnd, usePrimaryDirection = true)
          val visLeft = minOf(x1, x2).coerceAtLeast(lineLeftEdge - 2f)
          val visRight = maxOf(x1, x2).coerceAtMost(lineRightEdge + 4f)
          val clipLeft = if (slices.isEmpty()) visLeft - 10f else visLeft
          val clipRight = if (matchedEnd >= rowText.length) visRight + 14f else visRight

          val segText = rowText.substring(segStart, matchedEnd)
          val segLayout =
            if (segText.isNotBlank()) {
              runCatching {
                textMeasurer.measure(
                  text = segText,
                  style = boldStyle.copy(textAlign = TextAlign.Start),
                  softWrap = false,
                )
              }.getOrNull()
            } else {
              null
            }

          slices.add(
            AlignedSyllableSlice(
              startMs = unit.startMs.coerceAtLeast(0L),
              endMs = unit.endMs.coerceAtLeast(unit.startMs + 1L),
              isEmphasized = isSustainedEmphasisUnit(unit),
              visualLeft = visLeft,
              visualRight = maxOf(visRight, visLeft + 1f),
              clipLeft = clipLeft,
              clipRight = maxOf(clipRight, clipLeft + 2f),
              lineTop = lineTop,
              lineBottom = lineBottom,
              lineHeight = (lineBottom - lineTop).coerceAtLeast(14f),
              sliceLayout = segLayout,
            )
          )
        }
      }
    }

    builtRows.add(MeasuredWrappedRow(rowLayout, yCursor, slices))
    yCursor += rowH * 1.12f
  }

  return MeasuredKaraokeParagraph(
    totalHeightPx = yCursor.coerceAtLeast(1f),
    rows = builtRows,
  )
}

/**
 * 120fps AMLL + Shiny `LyricInk` + Halcyon GPU-accelerated syllable karaoke renderer:
 * - Zero composition/layout inside frame ticks (`AmllLyricOptimizer.dpWrapLyricUnits` runs only on line/width change).
 * - Optical gradient sweep with `saveLayer` + `BlendMode.DstIn` feathered width = 0.5x–1.0x line height & easeOutQuad curve.
 * - Completed syllables remain bright until the line ends; active sustained words (>=1000ms) get pop scale + radial Shadow glow.
 */
@Composable
private fun SyllableProgressLine(
  line: LyricLine,
  positionProvider: () -> Long,
  baseFg: Color,
  textStyle: TextStyle,
  fadeWidth: Float,
) {
  val textMeasurer = rememberTextMeasurer()
  val density = LocalDensity.current
  val boldStyle = remember(textStyle) { textStyle.copy(fontWeight = FontWeight.Bold) }
  val layerPaint = remember { Paint() }
  val topPadPx = with(density) { 8.dp.toPx() }.coerceAtLeast(2f)
  val liftAmplitudePx = with(density) { max(textStyle.fontSize.toPx() * 0.06f, 4.5f) }

  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val maxWidthPx = with(density) { maxWidth.toPx().roundToInt().coerceAtLeast(1) }
    val paragraph =
      remember(line.id, line.text, line.syllables, boldStyle, maxWidthPx) {
        buildKaraokeRows(line, maxWidthPx, textMeasurer, boldStyle)
      }

    val canvasHeightDp = with(density) { (paragraph.totalHeightPx + topPadPx * 2f).toDp() }.coerceAtLeast(1.dp)
    val dimFg = baseFg.copy(alpha = 0.34f)

    Canvas(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(canvasHeightDp)
          .graphicsLayer { clip = false },
    ) {
      val posMs = positionProvider()
      translate(left = 0f, top = topPadPx) {
        for (row in paragraph.rows) {
          translate(left = if(line.agent==LyricAgent.DUET_OPPOSITE) (size.width-row.layoutResult.size.width).coerceAtLeast(0f) else 0f, top = row.yOffsetPx) {
            if (row.slices.isEmpty()) {
              drawText(textLayoutResult = row.layoutResult, color = baseFg)
              return@translate
            }

            // Pass 1: Unclipped organic radial Shadow glow + sustained word emphasis bloom
            for (slice in row.slices) {
              val spanMs = (slice.endMs - slice.startMs).coerceAtLeast(1L).toFloat()
              val rawFrac = ((posMs - slice.startMs).toFloat() / spanMs).coerceIn(0f, 1f)
              if (rawFrac <= 0f) continue

              val activeWave = if (rawFrac < 1f) sin(rawFrac * PI).toFloat() else 0f
              val liftPx = -liftAmplitudePx * activeWave
              val glowAlpha =
                when {
                  rawFrac < 1f -> (0.26f + (if (slice.isEmphasized) 0.42f else 0.32f) * activeWave).coerceIn(0f, 0.72f)
                  slice.isEmphasized && posMs >= slice.endMs && posMs - slice.endMs < 380L ->
                    (1f - (posMs - slice.endMs) / 380f).coerceIn(0f, 1f) * 0.48f
                  else -> 0f
                }

              if (glowAlpha > 0.02f && slice.sliceLayout != null) {
                val radiusGlow = if (slice.isEmphasized) 28f else 20f
                drawText(
                  textLayoutResult = slice.sliceLayout,
                  topLeft = Offset(slice.visualLeft, slice.lineTop + liftPx),
                  color = baseFg.copy(alpha = glowAlpha),
                  shadow = Shadow(color = baseFg.copy(alpha = 0.90f), blurRadius = radiusGlow),
                )
              }
            }

            // Pass 2: Feathered optical gradient sweep (easeOutQuad, feather 0.72x line height) + Halcyon lift
            for (slice in row.slices) {
              val spanMs = (slice.endMs - slice.startMs).coerceAtLeast(1L).toFloat()
              val rawFrac = ((posMs - slice.startMs).toFloat() / spanMs).coerceIn(0f, 1f)
              val easedFrac = 1f - (1f - rawFrac) * (1f - rawFrac)
              val activeWave = if (rawFrac > 0f && rawFrac < 1f) sin(rawFrac * PI).toFloat() else 0f
              val emphasisBoostPx = if (slice.isEmphasized && rawFrac in 0.02f..0.98f) liftAmplitudePx * 0.45f * activeWave else 0f
              val liftPx = -(liftAmplitudePx * activeWave + emphasisBoostPx)

              val clipTop = (slice.lineTop + liftPx - 6f).coerceAtLeast(-topPadPx)
              val clipBottom = (slice.lineBottom + liftPx + 6f).coerceAtMost(size.height)

              clipRect(
                left = slice.clipLeft,
                top = clipTop,
                right = slice.clipRight,
                bottom = clipBottom,
              ) {
                translate(left = 0f, top = liftPx) {
                  when {
                    rawFrac <= 0f -> {
                      drawText(textLayoutResult = row.layoutResult, color = dimFg)
                    }

                    rawFrac >= 1f -> {
                      drawText(textLayoutResult = row.layoutResult, color = baseFg)
                    }

                    else -> {
                      drawText(textLayoutResult = row.layoutResult, color = dimFg)

                      val sliceWidth = (slice.visualRight - slice.visualLeft).coerceAtLeast(2f)
                      val feather = (slice.lineHeight * fadeWidth.coerceIn(.2f,1.4f)).coerceIn(10f, 36f)
                      val sweepX = slice.visualLeft + sliceWidth * easedFrac
                      val gradStart = (sweepX - feather * 0.55f).coerceAtLeast(slice.clipLeft)
                      val gradEnd = (sweepX + feather * 0.45f).coerceAtLeast(gradStart + 2f)

                      val layerRect =
                        Rect(
                          left = slice.clipLeft,
                          top = slice.lineTop - 6f,
                          right = slice.clipRight,
                          bottom = slice.lineBottom + 6f,
                        )
                      drawContext.canvas.saveLayer(layerRect, layerPaint)
                      drawText(textLayoutResult = row.layoutResult, color = baseFg)
                      drawRect(
                        brush =
                          Brush.horizontalGradient(
                            0.0f to Color.Black,
                            1.0f to Color.Transparent,
                            startX = gradStart,
                            endX = gradEnd,
                          ),
                        topLeft = Offset(slice.clipLeft, slice.lineTop - 6f),
                        size =
                          Size(
                            (slice.clipRight - slice.clipLeft).coerceAtLeast(1f),
                            (slice.lineBottom - slice.lineTop + 12f).coerceAtLeast(1f),
                          ),
                        blendMode = BlendMode.DstIn,
                      )
                      drawContext.canvas.restore()
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

/**
 * Generates an Apple Music-style Liquid Glass quote card preview for sharing selected lines.
 */
@Composable
fun LyricShareCardPreview(
  selectedLines: List<LyricLine>,
  trackTitle: String,
  trackArtist: String,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
) {
  val tint = if (isDarkTheme) Color(0xD8141824) else Color(0xE8FFFFFF)
  val fg = AdaptiveLuminance.adaptiveForeground(tint)
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .liquidGlass(
          style = LiquidGlassStyle(cornerRadius = 28.dp, tintColor = tint, isDarkBehind = isDarkTheme),
        )
        .background(
          Brush.linearGradient(
            listOf(
              MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
              Color.Transparent,
            )
          )
        )
        .padding(24.dp),
  ) {
    selectedLines.take(5).forEach { line ->
      Text(
        text = line.text,
        color = fg,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 27.sp,
        modifier = Modifier.padding(bottom = 8.dp),
      )
      if (!line.translation.isNullOrBlank()) {
        Text(
          text = line.translation,
          color = fg.copy(alpha = 0.72f),
          fontSize = 14.sp,
          modifier = Modifier.padding(bottom = 10.dp),
        )
      }
    }
    Spacer(Modifier.height(12.dp))
    Text(
      text = "$trackTitle · $trackArtist",
      color = MaterialTheme.colorScheme.primary,
      fontSize = 13.sp,
      fontWeight = FontWeight.SemiBold,
    )
    Text(
      text = "AuraMusic",
      color = fg.copy(alpha = 0.55f),
      fontSize = 11.sp,
    )
  }
}
