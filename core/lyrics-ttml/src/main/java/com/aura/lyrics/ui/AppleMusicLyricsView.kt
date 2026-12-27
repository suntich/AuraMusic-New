package com.aura.lyrics.ui

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.lyrics.model.LyricAgent
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricTextOrder
import com.aura.lyrics.model.ParsedLyrics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val TAG_LYRICS = "AuraLyrics"
private val AuraCssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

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
  selectionRequestSerial: Int = 0,
  enableDepthBlur: Boolean = true,
  qualityTierScale: Float = 1f,
  reduceMotion: Boolean = false,
) {
  val scope = rememberCoroutineScope()
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val clampedQualityScale = qualityTierScale.coerceIn(0.25f, 1.5f)

  val livePositionMs=rememberLyricClock(lyrics,currentPositionMs,positionProvider,isPlaying,seekSerial)

  val effectivePosProvider: () -> Long = remember(trackOffsetMs, livePositionMs) {
    { (livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L) }
  }

  var isUserTouchingOrDragging by remember(lyrics) { mutableStateOf(false) }
  var isUserBrowsingLyrics by remember(lyrics) { mutableStateOf(false) }
  var selectionMode by remember { mutableStateOf(false) }
  val selectedLineIds = remember { mutableStateListOf<String>() }
  var lastSelectionRequestSerial by remember(lyrics) { mutableIntStateOf(0) }
  LaunchedEffect(selectionRequestSerial) {
    if (selectionRequestSerial > 0 && selectionRequestSerial != lastSelectionRequestSerial) {
      lastSelectionRequestSerial = selectionRequestSerial
      isUserBrowsingLyrics = false
      isUserTouchingOrDragging = false
      selectedLineIds.clear()
      selectionMode = true
    }
  }
  var menuLineId by remember(lyrics) { mutableStateOf<String?>(null) }
  var calibratingLineId by remember(lyrics) { mutableStateOf<String?>(null) }
  val clipboard = LocalClipboardManager.current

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

  val activeLineDescription by
    remember(lines, activeIndex, labels.noLyricsTitle) {
      derivedStateOf {
        lyricAccessibilityLineText(lines, activeIndex, labels.noLyricsTitle)
      }
    }

  val showIntroDots by
    remember(lines, firstLineStart, trackOffsetMs, isSynced) {
      derivedStateOf {
        isSynced &&
          lyricInterludeGapEligible(firstLineStart, LyricVisualTokens.INTERLUDE_MIN_GAP_MS) &&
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
          if (next != null &&
            lyricInterludeGapEligible(
              next.startMs - cur.endMs,
              LyricVisualTokens.INTERLUDE_MIN_GAP_MS,
            )) {
            val pos = (livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L)
            if (pos in cur.endMs until next.startMs) activeIndex else -1
          } else {
            -1
          }
        }
      }
    }

  var idleInteractionTick by remember(lyrics) { mutableIntStateOf(0) }
  var manualSnapRequestTick by remember(lyrics) { mutableIntStateOf(0) }
  var lastExplicitSeekSerial by remember(lyrics) { mutableIntStateOf(0) }
  var pendingSeekScroll by remember(lyrics) { mutableStateOf(false) }

  LaunchedEffect(seekSerial) {
    if (seekSerial > 0) {
      isUserBrowsingLyrics = false
      isUserTouchingOrDragging = false
      manualSnapRequestTick++
      lastExplicitSeekSerial = seekSerial
      pendingSeekScroll = true
    }
  }

  val qualityProfile = resolveLyricRenderQuality(enableDepthBlur, qualityTierScale, reduceMotion)
  val blurSuppressedRaw =
    !qualityProfile.depthBlurEnabled || isUserTouchingOrDragging || isUserBrowsingLyrics || selectionMode || !isSynced
  val blurGain by animateFloatAsState(
    targetValue = if (blurSuppressedRaw) 0f else 1f,
    animationSpec = tween(durationMillis = 180),
    label = "blurSuppressFade",
  )
  val blurSuppressed = blurGain < 0.08f
  val showAllRowsWhileInteracting =
    isUserTouchingOrDragging || isUserBrowsingLyrics || selectionMode || !isSynced

  val baseFg = if (isDarkTheme) Color.White else Color(0xFF10131C)

  val effectiveMaxBlur =
    if (!qualityProfile.depthBlurEnabled) 0f
    else (config.maxBlurDp * clampedQualityScale).coerceIn(0f, LyricVisualTokens.MAX_BLUR_DP)

  // Upstream AMLL caps distance blur at 5dp (LyricVisualEffects.kt:6) and
  // transitions over 400ms (LyricGroupBlurAnimation.kt:8-15). Build a small
  // 0.5dp-step RenderEffect cache (0..5dp) so animated blur never allocates a
  // new RenderEffect on every frame and only API 31+ receives blur.
  val quantizedBlurEffects: Array<ComposeRenderEffect?> =
    remember(density, effectiveMaxBlur) {
      val steps = 11 // 0.0, 0.5, ..., 5.0 dp
      Array(steps) { step ->
        val dpVal = (step * 0.5f).coerceAtMost(effectiveMaxBlur)
        if (step == 0 || dpVal <= 0.5f || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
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
  val staggerState = remember(lyrics) { LyricStaggerState() }
  var staggerFrameTick by remember(lyrics) { mutableIntStateOf(0) }
  LaunchedEffect(activeIndex) {
    runCatching {
      Log.d(
        TAG_LYRICS,
        "activeIndex=$activeIndex posMs=${effectivePosProvider()} browsing=$isUserBrowsingLyrics playing=$isPlaying",
      )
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
    // Upstream responsive wrapper padding: 20dp <=500dp, else 1em
    // (refs/amll-android .../HorizontalPadding.kt:3-24).
    val responsivePaddingDp =
      if (maxWidth.value <= LyricVisualTokens.NARROW_VIEWPORT_BREAKPOINT_DP) {
        LyricVisualTokens.NARROW_PADDING_DP.dp
      } else {
        (config.fontSizeSp.coerceIn(18f, 44f)).dp
      }
    val stableViewportHeightPx = ((rawViewportHeightPx / 32f).roundToInt() * 32f).coerceAtLeast(0f)
    val hasDuetLine = remember(lines) { lines.any { it.agent == LyricAgent.DUET_OPPOSITE } }
    val contentWidthFraction = remember(hasDuetLine) { lyricContentWidthFraction(hasDuetLine) }
    val maxLineEndMs = remember(lines) { lines.maxOfOrNull { it.endMs } ?: 0L }
    val isEndOfSong by
      remember(lines, maxLineEndMs, trackOffsetMs, isSynced) {
        derivedStateOf {
          isSynced && maxLineEndMs > 0L &&
            (livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L) >= maxLineEndMs
        }
      }
    val focusIntervalMs =
      remember(lines, activeIndex) {
        if (activeIndex > 0 && activeIndex < lines.size) {
          (lines[activeIndex].startMs - lines[activeIndex - 1].startMs).coerceAtLeast(0L)
        } else {
          null
        }
      }
    val focusSpring =
      lyricFocusSpringSpec(
        isSeeking = pendingSeekScroll,
        isInterludeActive = activeMidInterludeIdx >= 0 || showIntroDots,
        intervalMs = focusIntervalMs,
        isEndOfSong = isEndOfSong,
      )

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
      val targetHeight =
        if (targetLyricIdx >= 0) {
          lineHeightsPx[targetLyricIdx]?.toFloat() ?: defaultEstimatedLineHeightPx
        } else {
          0f
        }
      // Center anchor: viewport * alignPosition - targetHeight / 2
      // (AMLL FocusAnchor.kt:23-35).
      val targetTop =
        lyricFocusRowTopPx(
          viewportHeightPx = stableViewportHeightPx,
          alignPosition = config.alignPosition,
          targetHeightPx = targetHeight,
          centerAnchor = true,
        )
      val maxScroll = (totalContentHeightPx() - stableViewportHeightPx).coerceAtLeast(0f)
      val targetScroll = (itemTop - targetTop).coerceIn(0f, maxScroll.coerceAtLeast(0f))
      val wasExplicitSeek = pendingSeekScroll
      // Consume the explicit-seek marker for every branch (including snap and
      // disabled-spring fallback) so a later normal line advance uses the
      // ordinary focus spring.
      pendingSeekScroll = false
      try {
        if (immediateFirstSnap) {
          scrollOffsetAnim.snapTo(targetScroll)
          runCatching { Log.d(TAG_LYRICS, "initialSnap idx=$targetLyricIdx targetScroll=$targetScroll") }
          return
        }
        if (reduceMotion || !config.springScroll) {
          // Reduced-motion snaps to the target row; disabling spring alone
          // keeps the upstream 500ms CSS ease fallback.
          if (reduceMotion) {
            scrollOffsetAnim.snapTo(targetScroll)
          } else {
            scrollOffsetAnim.animateTo(
              targetValue = targetScroll,
              animationSpec = tween(
                durationMillis = LyricVisualTokens.NO_SPRING_ALIGN_MS,
                easing = AuraCssEase,
              ),
            )
          }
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
          val useStagger =
            !wasExplicitSeek &&
              !reduceMotion &&
              config.springScroll &&
              !isUserBrowsingLyrics &&
              !selectionMode &&
              abs(delta) <= stableViewportHeightPx * 1.4f
          if (useStagger) {
            val visibleItems =
              buildList {
                for (i in lines.indices) {
                  val top = estimateItemTopPx(i) - targetScroll
                  val h = lineHeightsPx[i]?.toFloat() ?: defaultEstimatedLineHeightPx
                  if (top + h >= -stableViewportHeightPx * 0.25f &&
                    top <= stableViewportHeightPx * 1.25f
                  ) {
                    add(
                      LyricStaggerItem(
                        key = lyricStaggerKey(i, lines[i].id),
                        index = i,
                        topPx = top,
                        heightPx = h,
                        groupIndex = i,
                      ),
                    )
                  }
                }
              }
            val delays = computeLyricStaggerDelays(visibleItems, activeIndex.coerceAtLeast(0))
            val startFrame = withFrameNanos { it }
            val token =
              staggerState.start(
                delta = delta,
                delayByKey = delays,
                spec =
                  LyricStaggerMotionSpec.Spring(
                    stiffness = focusSpring.stiffness,
                    dampingRatio = focusSpring.dampingRatio,
                  ),
                startMs = startFrame / 1_000_000f,
              )
            val maxFrames = 420
            var safetyFrames = 0
            while (safetyFrames < maxFrames) {
              val frame = withFrameNanos { it }
              val nowMs = frame / 1_000_000f
              if (!staggerState.update(nowMs, token)) break
              val remaining = staggerState.scrollRemainingAt(nowMs)
              val nextScroll = (targetScroll - remaining).coerceIn(0f, maxScroll.coerceAtLeast(0f))
              if (abs(nextScroll - scrollOffsetAnim.value) > 0.01f) {
                scrollOffsetAnim.snapTo(nextScroll)
              }
              staggerFrameTick = (staggerFrameTick + 1) and 0x7fffffff
              if (staggerState.isSettled(nowMs, token)) break
              safetyFrames++
            }
            scrollOffsetAnim.snapTo(targetScroll)
            staggerState.settle(token)
            staggerFrameTick = (staggerFrameTick + 1) and 0x7fffffff
          } else {
            scrollOffsetAnim.animateTo(
              targetValue = targetScroll,
              animationSpec = spring(
                dampingRatio = focusSpring.dampingRatio,
                stiffness = focusSpring.stiffness,
              ),
            )
          }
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
        modifier = Modifier.fillMaxSize().testTag("lyrics_root").padding(32.dp),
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
      val estimatedRowPx = defaultEstimatedLineHeightPx.coerceAtLeast(48f)
      val overscanRowBudget = lyricOverscanRowBudget(with(density) { 240.dp.toPx() }, estimatedRowPx)
      val overscanPx = (overscanRowBudget * estimatedRowPx).coerceAtLeast(160f)

      SubcomposeLayout(
        modifier =
          Modifier
            .fillMaxSize()
            .testTag("lyrics_root")
            .semantics {
              liveRegion = LiveRegionMode.Polite
              contentDescription = activeLineDescription
              customActions = listOf(
                CustomAccessibilityAction(labels.scrollUp) {
                  isUserBrowsingLyrics = true
                  idleInteractionTick++
                  scope.launch {
                    val maxS = (totalContentHeightPx() - stableViewportHeightPx).coerceAtLeast(0f)
                    scrollOffsetAnim.stop()
                    scrollOffsetAnim.snapTo(
                      (scrollOffsetAnim.value - stableViewportHeightPx * 0.5f)
                        .coerceIn(0f, maxS.coerceAtLeast(0f)),
                    )
                  }
                  true
                },
                CustomAccessibilityAction(labels.scrollDown) {
                  isUserBrowsingLyrics = true
                  idleInteractionTick++
                  scope.launch {
                    val maxS = (totalContentHeightPx() - stableViewportHeightPx).coerceAtLeast(0f)
                    scrollOffsetAnim.stop()
                    scrollOffsetAnim.snapTo(
                      (scrollOffsetAnim.value + stableViewportHeightPx * 0.5f)
                        .coerceIn(0f, maxS.coerceAtLeast(0f)),
                    )
                  }
                  true
                },
              )
            }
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
        val childConstraints =
          Constraints(minWidth = widthPx, maxWidth = widthPx)
        val curScrollY = scrollOffsetAnim.value

        val visTop = curScrollY - overscanPx
        val visBottom = curScrollY + heightPx + overscanPx

        val placedPlaceables = mutableListOf<Pair<Int, androidx.compose.ui.layout.Placeable>>()

        // Optional intro breathing dots at top
        if (!reduceMotion && config.showInterludes && showIntroDots && topPadPx + introMeasuredHeightPx >= visTop && topPadPx <= visBottom) {
          val introMeas =
            subcompose("intro_interlude") {
              InterludeBreathingDots(
                startMs = 0L,
                endMs = firstLineStart,
                positionProvider = effectivePosProvider,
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
        var runningY = topPadPx + (if (!reduceMotion && config.showInterludes && showIntroDots) (introMeasuredHeightPx + lineSpacingPx) else 0f)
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
                val targetBlurDp =
                  lyricBlurRadiusDp(
                    distance = distance,
                    isActive = isActive,
                    blurSuppressed = blurSuppressed,
                    maxBlurDp = effectiveMaxBlur,
                    isNarrowViewport = true,
                  )
                val blurAnim = remember { Animatable(targetBlurDp) }
                LaunchedEffect(targetBlurDp) {
                  blurAnim.animateTo(
                    targetValue = targetBlurDp,
                    animationSpec = tween(
                      durationMillis =
                        if (reduceMotion) {
                          0
                        } else if (config.springScroll) {
                          LyricVisualTokens.BLUR_TRANSITION_MS
                        } else {
                          LyricVisualTokens.BLUR_TRANSITION_NO_SPRING_MS
                        },
                      easing = AuraCssEase,
                    ),
                  )
                }

                val targetAlpha = when {
                  selectionMode && isSelected -> 1f
                  selectionMode -> 0.36f
                  else -> lyricRowAlphaForDistance(
                    distance = distance,
                    isActive = isActive,
                    hiddenPassed = config.hidePassedLines && !isUserBrowsingLyrics,
                    passed = idx < activeIndex && isSynced,
                  ).let { if (showAllRowsWhileInteracting) 1f else it }
                }.coerceIn(0f, 1f)

                val targetScale =
                  if (line.agent == LyricAgent.BACKGROUND) {
                    if (isActive || !isPlaying || !qualityProfile.backgroundAnimationEnabled) {
                      LyricVisualTokens.BACKGROUND_ACTIVE_SCALE
                    } else {
                      LyricVisualTokens.BACKGROUND_INACTIVE_SCALE
                    }
                  } else {
                    lyricRowScaleForFocus(
                      isActive = isActive && isSynced,
                      isPlaying = isPlaying,
                      activeScale = config.syllableScaleBoost.coerceIn(1.0f, 1.08f),
                      inactiveScale = LyricVisualTokens.MAIN_INACTIVE_SCALE,
                    )
                  }

                val alphaAnim = remember { Animatable(targetAlpha) }
                val scaleAnim = remember { Animatable(targetScale) }

                LaunchedEffect(targetAlpha, reduceMotion) {
                  if (reduceMotion) {
                    alphaAnim.snapTo(targetAlpha)
                  } else {
                    alphaAnim.animateTo(
                      targetValue = targetAlpha,
                      animationSpec = tween(
                        durationMillis = LyricVisualTokens.BLUR_TRANSITION_MS,
                        easing = AuraCssEase,
                      ),
                    )
                  }
                }

                LaunchedEffect(targetScale, config.syllableSpringDamping, reduceMotion) {
                  if (reduceMotion) {
                    scaleAnim.snapTo(1f)
                    return@LaunchedEffect
                  }
                  scaleAnim.animateTo(
                    targetValue = targetScale,
                    animationSpec = spring(
                      dampingRatio =
                        if (config.syllableSpringDamping == 0.72f) {
                          if (line.agent == LyricAgent.BACKGROUND) {
                            backgroundLineScaleSpring().dampingRatio
                          } else {
                            mainLineScaleSpring().dampingRatio
                          }
                        } else {
                          config.syllableSpringDamping.coerceIn(0.45f, 1.0f)
                        },
                      stiffness =
                        if (config.syllableSpringDamping == 0.72f) {
                          if (line.agent == LyricAgent.BACKGROUND) {
                            backgroundLineScaleSpring().stiffness
                          } else {
                            mainLineScaleSpring().stiffness
                          }
                        } else {
                          240f
                        },
                    ),
                  )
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
                      // Reading the frame tick invalidates this layer per
                      // animation frame without recomposing the row.
                      val tick = staggerFrameTick
                      alpha = alphaAnim.value.coerceIn(0f, 1f)
                      val sc = scaleAnim.value.coerceIn(0.85f, 1.15f)
                      scaleX = sc
                      scaleY = sc
                      translationY =
                        if (tick >= 0) {
                          val rawOffset = staggerState.offsetFor(lyricStaggerKey(idx, line.id))
                          if (rawOffset.isFinite()) rawOffset.coerceIn(-4000f, 4000f) else 0f
                        } else {
                          0f
                        }
                      transformOrigin =
                        TransformOrigin(
                          if (line.agent == LyricAgent.DUET_OPPOSITE) 1f else 0f,
                          0.5f,
                        )
                      // Read the blur state inside graphicsLayer so the
                      // animation invalidates only this layer, not composition.
                      renderEffect =
                        quantizedBlurEffects[
                          (blurAnim.value * 2f).roundToInt().coerceIn(0, 10)
                        ]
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
                          // A tapped line is an explicit jump, not an auto-advance wave.
                          pendingSeekScroll = true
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
                        menuLineId = line.id
                      },
                    )
                    .padding(
                      start = responsivePaddingDp + 4.dp,
                      end = responsivePaddingDp + 4.dp,
                      top = 4.dp,
                      bottom = 4.dp,
                    )

                Column(
                  modifier = Modifier.fillMaxWidth().padding(
                    start = if (hasDuetLine && line.agent == LyricAgent.DUET_OPPOSITE) {
                      (maxWidth * (1f - contentWidthFraction)).coerceAtLeast(0.dp)
                    } else 0.dp,
                    end = if (hasDuetLine && line.agent != LyricAgent.DUET_OPPOSITE) {
                        (maxWidth * (1f - contentWidthFraction)).coerceAtLeast(0.dp)
                    } else 0.dp,
                  ),
                ) {
                  Column(
                    modifier = lineModifier,
                    horizontalAlignment = horizontalAlignment,
                  ) {
                    // Default is 600 (AMLL SemiBold, AMLLStyle.kt:23) while the
                    // persisted weight slider from the old lyric page remains
                    // effective for users who changed it.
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

                    if (line.hasWordTiming && isSynced) {
                      SyllableProgressLine(
                        line = line,
                        positionProvider = effectivePosProvider,
                        baseFg = baseFg,
                        textStyle = mainStyle,
                        fadeWidth = config.wordFadeWidth,
                        enableEmphasis = !reduceMotion && isActive && qualityProfile.longNoteEmphasisEnabled && isPlaying,
                        active = isActive,
                      )
                    } else {
                      Text(
                        text = line.text,
                        modifier = Modifier.fillMaxWidth(),
                        style = mainStyle,
                        color = if (isActive) baseFg else baseFg.copy(alpha = 0.86f),
                      )
                    }

                    if (!line.backingText.isNullOrBlank()) {
                      val bgStyle =
                        mainStyle.copy(
                          fontSize = (clampedFontSize * LyricVisualTokens.BACKGROUND_TEXT_EM_SCALE)
                            .sp,
                          lineHeight = (clampedFontSize * 0.88f).sp,
                          fontWeight = FontWeight.Medium,
                        )
                      val reducedBgMotion = reduceMotion || !config.springScroll
                      val bgAnimEnabled = qualityProfile.backgroundAnimationEnabled
                      val bgVisible = !bgAnimEnabled || isActive || !isPlaying || reducedBgMotion
                      val bgHiddenSlide =
                        if (reducedBgMotion) 0f else lyricBackgroundHiddenSlideY(placedFirst = false)
                      val bgSlide = remember { Animatable(if (bgVisible) 0f else bgHiddenSlide) }
                      val bgAlphaState =
                        animateFloatAsState(
                          targetValue = if (bgVisible) 1f else 0f,
                          animationSpec =
                            tween(
                              durationMillis = if (reduceMotion) 0 else LyricVisualTokens.BACKGROUND_WRAPPER_ALPHA_MS,
                              easing = AuraCssEase,
                            ),
                          label = "bg-vocal-alpha",
                        )
                      LaunchedEffect(bgVisible, bgHiddenSlide, config.springScroll, focusSpring, reduceMotion) {
                        bgSlide.animateTo(
                          targetValue = if (bgVisible) 0f else bgHiddenSlide,
                          animationSpec =
                            if (reduceMotion) {
                              tween(durationMillis = 0)
                            } else if (config.springScroll) {
                              spring(
                                dampingRatio = focusSpring.dampingRatio,
                                stiffness = focusSpring.stiffness,
                              )
                            } else {
                              tween(
                                durationMillis = LyricVisualTokens.NO_SPRING_ALIGN_MS,
                                easing = AuraCssEase,
                              )
                            },
                        )
                      }
                      val gapPx = with(density) { 10.dp.toPx() }.roundToInt()
                      Layout(
                        modifier = Modifier.fillMaxWidth(),
                        content = {
                          Box(Modifier.fillMaxWidth()) {
                            if (
                              isSynced &&
                                (line.backingWords.isNotEmpty() || line.backingVocals.size > 1) &&
                                line.timedWords != false
                            ) {
                              SyllableProgressLine(
                                line =
                                  line.copy(
                                    id = "${line.id}-bg",
                                    text = line.backingText,
                                    syllables = line.backingVocals,
                                    words = line.backingWords,
                                    agent = LyricAgent.BACKGROUND,
                                  ),
                                positionProvider = effectivePosProvider,
                                baseFg = baseFg,
                                textStyle = bgStyle,
                                fadeWidth = config.wordFadeWidth,
                                enableEmphasis = !reduceMotion && isActive && qualityProfile.longNoteEmphasisEnabled && isPlaying,
                                active = isActive,
                              )
                            } else {
                              Text(
                                line.backingText,
                                style = bgStyle,
                                color = baseFg,
                                textAlign = textAlign,
                              )
                            }
                          }
                        },
                      ) { measurables, constraints ->
                        val placeable =
                          measurables.firstOrNull()?.measure(
                            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
                          )
                        if (placeable == null) {
                          layout(0, 0) {}
                        } else {
                          // Read the slide Animatable in the layout phase so
                          // expand/collapse invalidates only layout, not the
                          // row's composition (AMLLBackgroundVocal).
                          val bgFrame = lyricBackgroundFrame(bgSlide.value)
                          val bgHeightPx = placeable.height.coerceAtLeast(0)
                          val layoutFrame =
                            lyricBackgroundLayoutFrame(
                              backgroundHeightPx = bgHeightPx,
                              gapPx = gapPx,
                              placedFirst = false,
                              visible = bgVisible,
                              frame = bgFrame,
                            )
                          layout(constraints.maxWidth, layoutFrame.layoutHeightPx) {
                            placeable.placeWithLayer(0, layoutFrame.childYpx) {
                              translationY =
                                (bgFrame.translationYFraction * bgHeightPx).coerceIn(-4000f, 4000f)
                              val bgSc = bgFrame.scale.coerceIn(0.75f, 1.05f)
                              scaleX = bgSc
                              scaleY = bgSc
                              alpha =
                                (bgAlphaState.value * LyricVisualTokens.BACKGROUND_TEXT_ALPHA)
                                  .coerceIn(0f, 1f)
                              transformOrigin =
                                TransformOrigin(
                                  if (line.agent == LyricAgent.DUET_OPPOSITE) 1f else 0f,
                                  0f,
                                )
                            }
                          }
                        }
                      }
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

                  if (!reduceMotion && config.showInterludes && activeMidInterludeIdx == idx) {
                    val nextStart = lines.getOrNull(idx + 1)?.startMs
                    if (nextStart != null) {
                      InterludeBreathingDots(
                        startMs = line.endMs,
                        endMs = nextStart,
                        positionProvider = effectivePosProvider,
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

    SelectionActions(selectionMode,selectedLineIds,lines,isDarkTheme,baseFg,labels,onShareSelectedLyrics){selectionMode=false;selectedLineIds.clear()}

    // Long-press contextual menu: copy, share-card selection, calibrate timing.
    // Anchored without changing existing selection-mode/share flow.
    lines.firstOrNull { it.id == menuLineId }?.let { selected ->
      DropdownMenu(
        expanded = menuLineId != null,
        onDismissRequest = { menuLineId = null },
        modifier = Modifier.testTag("lyric_line_menu"),
      ) {
        DropdownMenuItem(
          text = { Text(labels.menuCopy) },
          onClick = {
            val copyText =
              buildString {
                append(selected.text)
                selected.translation?.takeIf { it.isNotBlank() }?.let { append("\n").append(it) }
              }
            clipboard.setText(AnnotatedString(copyText))
            menuLineId = null
          },
        )
        DropdownMenuItem(
          text = { Text(labels.shareCard) },
          onClick = {
            menuLineId = null
            selectionMode = true
            selectedLineIds.clear()
            selectedLineIds.add(selected.id)
          },
        )
        DropdownMenuItem(
          text = { Text(labels.menuCalibrate) },
          onClick = {
            menuLineId = null
            calibratingLineId = selected.id
          },
        )
        DropdownMenuItem(
          text = { Text(labels.offsetFineTune) },
          onClick = {
            menuLineId = null
            if (onToggleOffsetControlsExternal != null) {
              onToggleOffsetControlsExternal.invoke()
            } else {
              onAdjustOffsetMs(100L)
            }
          },
        )
        DropdownMenuItem(
          text = { Text(labels.offsetReset) },
          onClick = {
            menuLineId = null
            onResetOffsetMs()
          },
        )
      }
    }

    calibratingLineId?.let { id ->
      val targetLine = lines.firstOrNull { it.id == id }
      AlertDialog(
        onDismissRequest = { calibratingLineId = null },
        title = { Text(labels.menuCalibrate) },
        text = {
          Column {
            Text(targetLine?.text.orEmpty())
            Text("-0.5s  /  +0.5s")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              TextButton(onClick = { onAdjustOffsetMs(-500L) }) { Text("-0.5s") }
              TextButton(onClick = { onAdjustOffsetMs(-100L) }) { Text("-0.1s") }
              TextButton(onClick = { onAdjustOffsetMs(100L) }) { Text("+0.1s") }
              TextButton(onClick = { onAdjustOffsetMs(500L) }) { Text("+0.5s") }
            }
          }
        },
        confirmButton = {
          TextButton(onClick = { onResetOffsetMs() }) { Text(labels.offsetReset) }
        },
        dismissButton = {
          TextButton(onClick = { calibratingLineId = null }) { Text(labels.cancelSelection) }
        },
        modifier = Modifier.testTag("lyric_calibration_dialog"),
      )
    }

  }
}
