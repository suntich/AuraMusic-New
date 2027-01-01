package com.aura.lyrics.ui

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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

  val livePositionMs=rememberLyricClock(lyrics,currentPositionMs,positionProvider,isPlaying,seekSerial)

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

  val overlapFocus = remember(lines,lyrics?.rawFormat) { if(lyrics?.rawFormat=="TTML") VocalFocusIndex(lines) else null }
  val activeIndex by
    remember(lines, trackOffsetMs, isSynced,overlapFocus) {
      derivedStateOf {
        if (lines.isEmpty() || !isSynced) {
          -1
        } else {
          val now=(livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L)
          overlapFocus?.at(now) ?: findActiveLyricIndex(lines,now)
        }
      }
    }

  val showIntroDots by
    remember(lines, firstLineStart, trackOffsetMs, isSynced) {
      derivedStateOf {
        isSynced &&
          firstLineStart >= 7000L &&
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
          if (next != null && next.startMs - cur.endMs >= 7000L) {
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
                val sounding by remember(line, livePositionMs, trackOffsetMs) { derivedStateOf {
                  val pos = livePositionMs.longValue + trackOffsetMs
                  pos >= line.startMs && pos < line.endMs
                } }
                val isActive = !isSynced || idx == activeIndex || sounding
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
                    config.hidePassedLines && !isActive && idx<activeIndex && !isUserBrowsingLyrics && !selectionMode -> 0f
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
                    if(isPlaying) .97f else 1f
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
                        textStyle = mainStyle.copy(fontWeight = FontWeight.Bold),
                        fadeWidth = config.wordFadeWidth,
                      )
                    } else {
                      Text(
                        text = line.text,
                        modifier = Modifier.fillMaxWidth(),
                        style = mainStyle.copy(fontWeight = FontWeight.Bold),
                        color = if (isActive) baseFg else baseFg.copy(alpha = 0.86f),
                      )
                    }

                    if (!line.backingText.isNullOrBlank()) {
                      val bgStyle=mainStyle.copy(fontSize=(clampedFontSize*.67f).sp,lineHeight=(clampedFontSize*.88f).sp,fontWeight=FontWeight.Medium)
                      if(isActive && isSynced && line.backingVocals.isNotEmpty() && line.timedWords!=false) SyllableProgressLine(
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

    SelectionActions(selectionMode,selectedLineIds,lines,isDarkTheme,baseFg,labels,onShareSelectedLyrics){selectionMode=false;selectedLineIds.clear()}

  }
}
