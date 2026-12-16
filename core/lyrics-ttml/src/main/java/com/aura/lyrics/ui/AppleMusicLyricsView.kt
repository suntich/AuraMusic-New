package com.aura.lyrics.ui

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.aura.lyrics.model.LyricSyllable
import com.aura.lyrics.model.LyricTextOrder
import com.aura.lyrics.model.ParsedLyrics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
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
 * Returns -1 before a ≥2.4s intro first line so intro breathing dots display cleanly.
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
 * Maps distance from active line to discrete blur tiers (0 / 2 / 4 / 6 / 8 dp).
 * Lines farther than ±6 from [activeIndex] skip GPU blur (tier 0) and attenuate opacity only.
 */
fun computeQuantizedBlurTier(
  distance: Int,
  isActive: Boolean,
  blurSuppressed: Boolean,
  maxBlurDp: Float,
): Int {
  if (isActive || blurSuppressed || distance <= 0 || distance > 6 || maxBlurDp <= 0.5f) return 0
  val targetDp =
    when (distance) {
      1 -> 2f
      2 -> 4f
      3, 4 -> 6f
      else -> 8f
    }.coerceAtMost(maxBlurDp.coerceIn(0f, 8f))
  return when {
    targetDp >= 7.5f -> 4 // 8dp
    targetDp >= 5.5f -> 3 // 6dp
    targetDp >= 3.5f -> 2 // 4dp
    targetDp >= 1.5f -> 1 // 2dp
    else -> 0
  }
}

/**
 * Apple Music (iOS 27) + AMLL + Halcyon + Shiny 120fps-capable synchronized lyric canvas:
 * - O(log N) binary search active index updated in real-time (playing, paused, and after seek).
 * - Distinguishes real user scroll/drag from programmatic `animateScrollBy`, never locking auto-follow.
 * - Auto-centers active line at ~1/3 viewport height using `animateScrollBy` + AMLL distance-cascaded line springs.
 * - Quantized RenderEffect blur (`0/2/4/6/8 dp`) with `TileMode.DECAL` strictly within `±6` lines.
 * - Draw-phase `graphicsLayer` updates for zero per-frame recomposition + glyph-exact active word glow.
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
) {
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current

  val currentPositionProvider by rememberUpdatedState(positionProvider)
  val livePositionMs = remember(lyrics?.rawContent) { mutableLongStateOf(currentPositionMs.coerceAtLeast(0L)) }

  LaunchedEffect(currentPositionMs) {
    livePositionMs.longValue = currentPositionMs.coerceAtLeast(0L)
  }

  LaunchedEffect(isPlaying, currentPositionProvider != null, seekSerial) {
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

  val effectivePosProvider: () -> Long = remember(trackOffsetMs) {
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
          if (next != null && next.startMs - cur.endMs >= 4500L) {
            val pos = (livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L)
            if (pos in cur.endMs until next.startMs) activeIndex else -1
          } else {
            -1
          }
        }
      }
    }

  // Track genuine user drag/touch separately from programmatic `animateScrollBy`
  var isUserTouchingOrDragging by remember(lyrics) { mutableStateOf(false) }
  var isUserBrowsingLyrics by remember(lyrics) { mutableStateOf(false) }
  var idleInteractionTick by remember(lyrics) { mutableIntStateOf(0) }
  var manualSnapRequestTick by remember(lyrics) { mutableIntStateOf(0) }

  LaunchedEffect(listState.interactionSource) {
    listState.interactionSource.interactions.collect { interaction ->
      when (interaction) {
        is DragInteraction.Start -> {
          isUserTouchingOrDragging = true
          isUserBrowsingLyrics = true
          idleInteractionTick++
        }
        is DragInteraction.Stop, is DragInteraction.Cancel -> {
          isUserTouchingOrDragging = false
          idleInteractionTick++
        }
      }
    }
  }

  // External seek (e.g. scrubber drag) immediately exits manual browse and re-centers
  LaunchedEffect(seekSerial) {
    if (seekSerial > 0) {
      isUserBrowsingLyrics = false
      isUserTouchingOrDragging = false
      manualSnapRequestTick++
    }
  }

  val blurSuppressed = isUserTouchingOrDragging || isUserBrowsingLyrics || selectionMode || !isSynced
  val baseFg = if (isDarkTheme) Color.White else Color(0xFF10131C)

  // Quantized discrete blur RenderEffects (tiers 0..4 => 0/2/4/6/8 dp), cached to prevent per-frame GPU reallocations
  val quantizedBlurEffects: Array<ComposeRenderEffect?> =
    remember(density, config.maxBlurDp) {
      val maxBlur = config.maxBlurDp.coerceIn(0f, 8f)
      val tierDps = floatArrayOf(0f, 2f, 4f, 6f, 8f)
      Array(tierDps.size) { tier ->
        val dpVal = tierDps[tier].coerceAtMost(maxBlur).coerceAtLeast(0f)
        if (tier == 0 || dpVal <= 0.5f || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
          null
        } else {
          val radiusPx = with(density) { dpVal.dp.toPx() }.coerceIn(0.5f, 48f)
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

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val rawViewportHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(0f)
    val stableViewportHeightPx = ((rawViewportHeightPx / 32f).roundToInt() * 32f).coerceAtLeast(0f)
    // Position active lyric around 1/3 viewport height
    val focalTopPx = (stableViewportHeightPx * 0.33f).coerceAtLeast(0f)

    // Return to current line automatically after 3s of no finger contact & settled scroll
    val isListScrolling by remember { derivedStateOf { listState.isScrollInProgress } }
    LaunchedEffect(idleInteractionTick, isUserTouchingOrDragging, isListScrolling, isUserBrowsingLyrics, selectionMode) {
      if (isUserBrowsingLyrics && !isUserTouchingOrDragging && !isListScrolling && !selectionMode) {
        delay(3_000L)
        isUserBrowsingLyrics = false
        manualSnapRequestTick++
      }
    }

    suspend fun scrollActiveLineWithSpring(targetLyricIdx: Int, immediateFirstSnap: Boolean) {
      if (!isSynced || targetLyricIdx < 0 || stableViewportHeightPx <= 0f) return
      val listItemIdx = (targetLyricIdx + (if (showIntroDots) 1 else 0)).coerceAtLeast(0)
      try {
        val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == listItemIdx }
        if (immediateFirstSnap && visible == null) {
          listState.scrollToItem(listItemIdx, -focalTopPx.roundToInt())
          runCatching {
            Log.d(TAG_LYRICS, "initialSnap listItem=$listItemIdx focalTopPx=$focalTopPx")
          }
          return
        }

        if (visible != null) {
          val delta = visible.offset - focalTopPx
          if (abs(delta) > 4f) {
            runCatching {
              Log.d(TAG_LYRICS, "animateScrollBy listItem=$listItemIdx delta=$delta focalTopPx=$focalTopPx")
            }
            listState.animateScrollBy(
              value = delta,
              animationSpec = spring(dampingRatio = 0.88f, stiffness = 82f),
            )
          }
        } else {
          // Far offscreen: pre-position near target cleanly then finish via spring animateScrollBy
          val firstVisIdx = listState.firstVisibleItemIndex
          val preJumpIdx =
            if (listItemIdx > firstVisIdx) (listItemIdx - 2).coerceAtLeast(0)
            else (listItemIdx + 1).coerceAtMost(lines.lastIndex.coerceAtLeast(0))
          listState.scrollToItem(preJumpIdx, 0)
          val measuredAfter = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == listItemIdx }
          if (measuredAfter != null) {
            val delta = measuredAfter.offset - focalTopPx
            runCatching {
              Log.d(TAG_LYRICS, "jumpThenSpring animateScrollBy listItem=$listItemIdx delta=$delta")
            }
            listState.animateScrollBy(
              value = delta,
              animationSpec = spring(dampingRatio = 0.86f, stiffness = 88f),
            )
          } else {
            listState.scrollToItem(listItemIdx, -focalTopPx.roundToInt())
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (t: Throwable) {
        runCatching { Log.w(TAG_LYRICS, "Lyrics scroll degraded cleanly", t) }
      }
    }

    LaunchedEffect(activeIndex, isUserBrowsingLyrics, selectionMode, isSynced, stableViewportHeightPx, manualSnapRequestTick) {
      if (isSynced && activeIndex >= 0 && !isUserBrowsingLyrics && !selectionMode && stableViewportHeightPx > 0f) {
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
        Spacer(Modifier.height(8.dp))
        Text(
          text = "$trackTitle · $trackArtist",
          color = baseFg.copy(alpha = 0.54f),
          fontSize = 14.sp,
          textAlign = TextAlign.Center,
        )
      }
    } else {
      val lineSpacingDp = config.lineSpacingDp.coerceIn(14f, 44f).dp
      LazyColumn(
        state = listState,
        modifier =
          Modifier
            .fillMaxSize()
            .pointerInput(lyrics) {
              val touchSlop = viewConfiguration.touchSlop
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val startPos = down.position
                var dragging = false
                while (true) {
                  val event = awaitPointerEvent(PointerEventPass.Initial)
                  val activePointer = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                  if (activePointer == null || !activePointer.pressed) {
                    if (dragging) {
                      isUserTouchingOrDragging = false
                      idleInteractionTick++
                    }
                    break
                  }
                  val movedDist = hypot(activePointer.position.x - startPos.x, activePointer.position.y - startPos.y)
                  if (!dragging && movedDist > touchSlop) {
                    dragging = true
                    isUserTouchingOrDragging = true
                    isUserBrowsingLyrics = true
                    idleInteractionTick++
                  } else if (dragging) {
                    idleInteractionTick++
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
        contentPadding = PaddingValues(top = 36.dp, bottom = 56.dp, start = 2.dp, end = 2.dp),
        verticalArrangement = Arrangement.spacedBy(lineSpacingDp),
      ) {
        if (showIntroDots) {
          item(key = "intro_interlude") {
            InterludeBreathingDots(
              progressProvider = {
                (effectivePosProvider().toFloat() / firstLineStart.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
              },
              baseFg = baseFg,
              modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
            )
          }
        }

        itemsIndexed(lines, key = { idx, line -> "${idx}_${line.id}" }) { idx, line ->
          val isActive = if (isSynced) idx == activeIndex else true
          val distance =
            when {
              !isSynced -> 0
              activeIndex >= 0 -> abs(idx - activeIndex).coerceAtLeast(0)
              else -> (idx + 1).coerceAtLeast(1)
            }
          val isSelected = selectedLineIds.contains(line.id)

          val blurTier = computeQuantizedBlurTier(distance, isActive, blurSuppressed, config.maxBlurDp)
          val lineRenderEffect = quantizedBlurEffects[blurTier]

          val targetAlpha =
            when {
              selectionMode && isSelected -> 1f
              selectionMode -> 0.36f
              isActive || blurSuppressed -> 1f
              distance == 1 -> 0.54f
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

          // Zero-recomposition draw-phase Animatables updated cleanly inside LaunchedEffects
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
                  stiffness = 260f,
                ),
            )
          }

          // AMLL distance-cascaded spring ripple when activeIndex steps forward/backward
          val cascadeDisplacementPx = with(density) { 8.dp.toPx() }
          LaunchedEffect(cascadeRevision) {
            if (cascadeRevision > 0 && isSynced && !blurSuppressed && distance <= 7) {
              val delayMs = (distance * 20L).coerceIn(0L, 140L)
              val impulse = lastScrollDirection * (cascadeDisplacementPx + distance * 2.5f)
              cascadeOffsetAnim.snapTo(impulse.coerceIn(-42f, 42f))
              if (delayMs > 0L) delay(delayMs)
              cascadeOffsetAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = 210f),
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
                Text(
                  text = "(${line.backingText})",
                  fontFamily = customFontFamily,
                  fontSize = (clampedFontSize * 0.76f).sp,
                  fontWeight = FontWeight.Medium,
                  color = baseFg.copy(alpha = if (isActive) 0.76f else 0.48f),
                  textAlign = textAlign,
                  modifier = Modifier.padding(top = 2.dp),
                )
              }

              val subFontSize = (clampedFontSize * config.subLineScale.coerceIn(0.45f, 0.9f)).sp
              val subColor = baseFg.copy(alpha = if (isActive) 0.82f else 0.50f)
              when (config.textOrder) {
                LyricTextOrder.ORIGINAL_TRANSLIT_TRANSLATION -> {
                  if (config.showTransliteration && !line.transliteration.isNullOrBlank()) {
                    Text(
                      text = line.transliteration,
                      fontFamily = customFontFamily,
                      fontSize = subFontSize,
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
                      fontSize = subFontSize,
                      color = subColor,
                      textAlign = textAlign,
                      modifier = Modifier.padding(top = 3.dp),
                    )
                  }
                }
                LyricTextOrder.ORIGINAL_ONLY -> Unit
              }
            }

            if (activeMidInterludeIdx == idx) {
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
  val inf = rememberInfiniteTransition(label = "interlude")
  val pulse by inf.animateFloat(
    initialValue = 0.84f,
    targetValue = 1.14f,
    animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
    label = "dotPulse",
  )
  Row(
    modifier = modifier.padding(horizontal = 4.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(9.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(3) { idx ->
      val startThresh = idx / 3f
      val endThresh = (idx + 1) / 3f
      val dotProgress = ((progress - startThresh) / (endThresh - startThresh)).coerceIn(0f, 1f)
      val activeScale = if (dotProgress > 0f && dotProgress < 1f) pulse else 1f
      val alpha = (0.30f + 0.65f * dotProgress).coerceIn(0.30f, 0.96f)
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

private data class AlignedSyllableToken(
  val charStart: Int,
  val charEnd: Int,
  val startMs: Long,
  val endMs: Long,
  val isSustained: Boolean,
)

private data class SyllableVisualSlice(
  val startMs: Long,
  val endMs: Long,
  val isSustained: Boolean,
  val visualLeft: Float,
  val visualRight: Float,
  val clipLeft: Float,
  val clipRight: Float,
  val lineTop: Float,
  val lineBottom: Float,
  val sliceLayout: TextLayoutResult?,
)

private data class MeasuredKaraokeLine(
  val layoutResult: TextLayoutResult,
  val slices: List<SyllableVisualSlice>,
)

private fun buildAlignedSyllables(line: LyricLine): Pair<String, List<AlignedSyllableToken>> {
  val rawSyllables = line.syllables.filter { it.text.isNotEmpty() }
  if (rawSyllables.isEmpty()) {
    return line.text to
      listOf(
        AlignedSyllableToken(
          charStart = 0,
          charEnd = line.text.length,
          startMs = line.startMs,
          endMs = line.endMs.coerceAtLeast(line.startMs + 1L),
          isSustained = (line.endMs - line.startMs) >= 420L,
        )
      )
  }

  val joinedRaw = rawSyllables.joinToString("") { it.text }
  val needsGapRecovery =
    line.text.contains(' ') &&
      !joinedRaw.contains(' ') &&
      rawSyllables.size > 1

  val builder = StringBuilder()
  val tokens = mutableListOf<AlignedSyllableToken>()
  var cursorInLineText = 0

  rawSyllables.forEachIndexed { index, syl: LyricSyllable ->
    val chunk = syl.text
    if (needsGapRecovery && index > 0 && builder.isNotEmpty() && !builder.endsWith(' ') && !chunk.startsWith(' ')) {
      val searchAt = cursorInLineText.coerceIn(0, line.text.length)
      val matchedIdx = line.text.indexOf(chunk, startIndex = searchAt)
      if (matchedIdx > searchAt && line.text.substring(searchAt, matchedIdx).contains(' ')) {
        builder.append(' ')
      } else if (isLatinWordBoundary(builder.last(), chunk.first())) {
        builder.append(' ')
      }
    }

    val startIdx = builder.length
    builder.append(chunk)
    val endIdx = builder.length

    val posInLine = line.text.indexOf(chunk.trim(), startIndex = cursorInLineText.coerceIn(0, line.text.length))
    if (posInLine >= 0) {
      cursorInLineText = (posInLine + chunk.trim().length).coerceAtMost(line.text.length)
    }

    val safeStart = syl.startMs.coerceAtLeast(0L)
    val safeEnd = syl.endMs.coerceAtLeast(safeStart + 1L)
    tokens.add(
      AlignedSyllableToken(
        charStart = startIdx,
        charEnd = endIdx,
        startMs = safeStart,
        endMs = safeEnd,
        isSustained = (safeEnd - safeStart) >= 420L,
      )
    )
  }

  return builder.toString() to tokens
}

private fun isLatinWordBoundary(prev: Char, next: Char): Boolean {
  val prevIsLatin = (prev.isLetterOrDigit() && prev.code < 0x02B0) || prev in ",.!?;:'\")"
  val nextIsLatin = (next.isLetterOrDigit() && next.code < 0x02B0) || next in "('\""
  return prevIsLatin && nextIsLatin
}

private fun buildVisualSlices(
  layoutResult: TextLayoutResult,
  tokens: List<AlignedSyllableToken>,
  fullText: String,
  textMeasurer: TextMeasurer,
  boldStyle: TextStyle,
): List<SyllableVisualSlice> {
  val fullTextLength = fullText.length
  if (layoutResult.lineCount <= 0 || tokens.isEmpty() || fullTextLength <= 0) return emptyList()
  val result = mutableListOf<SyllableVisualSlice>()

  for (visLine in 0 until layoutResult.lineCount) {
    val lineStart = layoutResult.getLineStart(visLine)
    val lineVisibleEnd = layoutResult.getLineEnd(visLine, visibleEnd = true).coerceIn(lineStart, fullTextLength)
    if (lineVisibleEnd <= lineStart) continue
    val lineTop = layoutResult.getLineTop(visLine)
    val lineBottom = layoutResult.getLineBottom(visLine)
    val lineLeftEdge = layoutResult.getLineLeft(visLine)
    val lineRightEdge = layoutResult.getLineRight(visLine)

    val rowTokens =
      tokens.mapNotNull { tok ->
        val segStart = maxOf(tok.charStart, lineStart)
        val segEnd = minOf(tok.charEnd, lineVisibleEnd)
        if (segStart < segEnd) tok to (segStart to segEnd) else null
      }

    rowTokens.forEachIndexed { idxInRow, (tok, seg) ->
      val (segStart, segEnd) = seg
      val rawX1 =
        if (segStart <= lineStart) {
          layoutResult.getHorizontalPosition(lineStart, usePrimaryDirection = true)
        } else {
          layoutResult.getHorizontalPosition(segStart, usePrimaryDirection = true)
        }
      val rawX2 =
        if (segEnd >= lineVisibleEnd) {
          lineRightEdge
        } else {
          layoutResult.getHorizontalPosition(segEnd, usePrimaryDirection = true)
        }

      val visLeft = minOf(rawX1, rawX2).coerceAtLeast(lineLeftEdge - 2f)
      val visRight = maxOf(rawX1, rawX2).coerceAtMost(lineRightEdge + 4f)
      val clipLeft = if (idxInRow == 0) visLeft - 10f else visLeft
      val clipRight = if (idxInRow == rowTokens.lastIndex) visRight + 14f else visRight

      // Pre-measure isolated glyph segment for unclipped organic radial shadow glow (no rectangular blur box!)
      val segText = fullText.substring(segStart, segEnd)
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

      result.add(
        SyllableVisualSlice(
          startMs = tok.startMs,
          endMs = tok.endMs,
          isSustained = tok.isSustained,
          visualLeft = visLeft,
          visualRight = maxOf(visRight, visLeft + 1f),
          clipLeft = clipLeft,
          clipRight = maxOf(clipRight, clipLeft + 2f),
          lineTop = lineTop,
          lineBottom = lineBottom,
          sliceLayout = segLayout,
        )
      )
    }
  }

  return result
}

/**
 * 120fps AMLL + Shiny `LyricInk` + Halcyon GPU-accelerated syllable karaoke renderer:
 * - Zero composition/layout inside frame ticks (`TextMeasurer.measure` runs only on line/width change).
 * - Glyph-exact active word glow drawn with isolated `sliceLayout` and NO rectangular clip boundary.
 * - Smooth per-syllable horizontal alpha gradient wipe (`saveLayer` + `BlendMode.DstIn`) + Halcyon upward lift.
 */
@Composable
private fun SyllableProgressLine(
  line: LyricLine,
  positionProvider: () -> Long,
  baseFg: Color,
  textStyle: TextStyle,
) {
  val textMeasurer = rememberTextMeasurer()
  val density = LocalDensity.current
  val boldStyle = remember(textStyle) { textStyle.copy(fontWeight = FontWeight.Bold) }
  val (alignedText, tokens) = remember(line.id, line.text, line.syllables) { buildAlignedSyllables(line) }
  val layerPaint = remember { Paint() }
  val topPadPx = with(density) { 8.dp.toPx() }
  val liftAmplitudePx = with(density) { max(textStyle.fontSize.toPx() * 0.055f, 4.5f) }

  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val maxWidthPx = with(density) { maxWidth.toPx().roundToInt().coerceAtLeast(1) }
    val measured =
      remember(alignedText, tokens, boldStyle, maxWidthPx) {
        val layout =
          textMeasurer.measure(
            text = alignedText,
            style = boldStyle,
            softWrap = true,
            constraints = Constraints(maxWidth = maxWidthPx),
          )
        MeasuredKaraokeLine(
          layoutResult = layout,
          slices = buildVisualSlices(layout, tokens, alignedText, textMeasurer, boldStyle),
        )
      }

    val canvasHeightDp = with(density) { (measured.layoutResult.size.height.toFloat() + topPadPx * 2f).toDp() }.coerceAtLeast(1.dp)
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
        if (measured.slices.isEmpty()) {
          drawText(textLayoutResult = measured.layoutResult, color = baseFg)
          return@translate
        }

        // Pass 1 (Unclipped Glyph Glow): avoids rectangular blur box artifacts completely
        for (slice in measured.slices) {
          val spanMs = (slice.endMs - slice.startMs).coerceAtLeast(1L).toFloat()
          val rawFrac = ((posMs - slice.startMs).toFloat() / spanMs).coerceIn(0f, 1f)
          if (rawFrac <= 0f) continue

          val activeWave = if (rawFrac < 1f) sin(rawFrac * PI).toFloat() else 0f
          val liftPx = -liftAmplitudePx * activeWave
          val glowAlpha =
            when {
              rawFrac < 1f -> (0.24f + 0.34f * activeWave).coerceIn(0f, 0.62f)
              slice.isSustained && posMs >= slice.endMs && posMs - slice.endMs < 360L ->
                (1f - (posMs - slice.endMs) / 360f).coerceIn(0f, 1f) * 0.44f
              else -> 0f
            }

          if (glowAlpha > 0.02f && slice.sliceLayout != null) {
            drawText(
              textLayoutResult = slice.sliceLayout,
              topLeft = Offset(slice.visualLeft, slice.lineTop + liftPx),
              color = baseFg.copy(alpha = glowAlpha),
              shadow = Shadow(color = baseFg.copy(alpha = 0.86f), blurRadius = 22f),
            )
          }
        }

        // Pass 2: Sharp glyph sweep & Halcyon upward lift per syllable
        for (slice in measured.slices) {
          val spanMs = (slice.endMs - slice.startMs).coerceAtLeast(1L).toFloat()
          val rawFrac = ((posMs - slice.startMs).toFloat() / spanMs).coerceIn(0f, 1f)
          val activeWave = if (rawFrac > 0f && rawFrac < 1f) sin(rawFrac * PI).toFloat() else 0f
          val liftPx = -liftAmplitudePx * activeWave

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
                  drawText(textLayoutResult = measured.layoutResult, color = dimFg)
                }

                rawFrac >= 1f -> {
                  drawText(textLayoutResult = measured.layoutResult, color = baseFg)
                }

                else -> {
                  drawText(textLayoutResult = measured.layoutResult, color = dimFg)

                  val sliceWidth = (slice.visualRight - slice.visualLeft).coerceAtLeast(2f)
                  val sweepX = slice.visualLeft + sliceWidth * rawFrac
                  val feather = minOf(sliceWidth * 0.36f, liftAmplitudePx * 9f).coerceAtLeast(6f)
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
                  drawText(textLayoutResult = measured.layoutResult, color = baseFg)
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
