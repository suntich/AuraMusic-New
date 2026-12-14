package com.aura.lyrics.ui

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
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
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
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
)

/**
 * Apple Music (iOS 27) + AMLL 60fps ultra-clean lyric stage:
 * - Zero UI clutter (no floating resync pill, no source badge, no permanent bottom search/offset buttons; all in `•••`)
 * - Strictly isolated 60fps millisecond clock read inside active [SyllableProgressLine] and [InterludeBreathingDots]
 * - Smooth progressive Depth-of-Field blur (0dp / 1.5dp / 3.0dp / 4.4dp) & opacity attenuation
 * - Touch/scroll clears blur immediately and resets a 10-second idle debounce timer before auto-resyncing
 * - Vertical edge feathering mask (`BlendMode.DstIn`) so lyrics fade softly at top and bottom bounds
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
) {
  val listState = rememberLazyListState()
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current

  val currentPositionProvider by rememberUpdatedState(positionProvider)
  val livePositionMs = remember { mutableLongStateOf(currentPositionMs) }
  LaunchedEffect(currentPositionMs, isPlaying) {
    if (currentPositionProvider == null || !isPlaying) {
      livePositionMs.longValue = currentPositionMs
    }
  }
  LaunchedEffect(isPlaying, currentPositionProvider != null) {
    if (currentPositionProvider != null && isPlaying) {
      while (true) {
        withFrameNanos {
          currentPositionProvider?.let { provider ->
            livePositionMs.longValue = provider()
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
    remember(lines, firstLineStart, trackOffsetMs, isSynced) {
      derivedStateOf {
        if (lines.isEmpty() || !isSynced) {
          -1
        } else {
          val pos = (livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L)
          if (firstLineStart >= 2500L && pos < (firstLineStart - 160L)) {
            -1
          } else {
            lines.indexOfLast { line -> pos >= line.startMs }.coerceAtLeast(0)
          }
        }
      }
    }

  val showIntroDots by
    remember(lines, firstLineStart, trackOffsetMs, isSynced) {
      derivedStateOf {
        isSynced &&
          firstLineStart >= 2500L &&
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

  // 10-second idle auto-resync tracking
  val isUserScrolling by remember { derivedStateOf { listState.isScrollInProgress } }
  var isUserBrowsingLyrics by remember { mutableStateOf(false) }
  var idleInteractionTick by remember { mutableIntStateOf(0) }

  LaunchedEffect(isUserScrolling) {
    if (isUserScrolling) {
      isUserBrowsingLyrics = true
      idleInteractionTick++
    }
  }

  val blurSuppressed = isUserScrolling || isUserBrowsingLyrics || selectionMode || !isSynced
  val baseFg = if (isDarkTheme) Color.White else Color(0xFF10131C)

  var hasInitialSyncedScroll by remember(lyrics) { mutableStateOf(false) }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val rawViewportHeightPx = with(density) { maxHeight.toPx() }
    val stableViewportHeightPx = ((rawViewportHeightPx / 48f).roundToInt() * 48f).coerceAtLeast(0f)
    val focalTopPx = (stableViewportHeightPx * 0.22f).coerceAtLeast(0f)

    LaunchedEffect(idleInteractionTick, isUserScrolling, selectionMode, stableViewportHeightPx) {
      if (isUserBrowsingLyrics && !isUserScrolling && !selectionMode) {
        delay(10_000L)
        isUserBrowsingLyrics = false
        if (isSynced && activeIndex >= 0) {
          val listItemIdx = activeIndex + (if (showIntroDots) 1 else 0)
          val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == listItemIdx }
          try {
            if (visible != null) {
              listState.animateScrollBy(
                value = visible.offset - focalTopPx,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 78f),
              )
            } else {
              listState.animateScrollToItem(listItemIdx.coerceAtLeast(0), -focalTopPx.roundToInt())
            }
          } catch (e: CancellationException) {
            throw e
          } catch (_: Throwable) {
          }
        }
      }
    }

    LaunchedEffect(activeIndex, blurSuppressed, isSynced, stableViewportHeightPx) {
      if (isSynced && activeIndex >= 0 && !blurSuppressed && stableViewportHeightPx > 0f) {
        val listItemIdx = activeIndex + (if (showIntroDots) 1 else 0)
        try {
          if (!hasInitialSyncedScroll) {
            hasInitialSyncedScroll = true
            listState.scrollToItem(listItemIdx.coerceAtLeast(0), -focalTopPx.roundToInt())
          } else {
            val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == listItemIdx }
            if (visible != null) {
              val delta = visible.offset - focalTopPx
              if (abs(delta) > 6f) {
                listState.animateScrollBy(
                  value = delta,
                  animationSpec = spring(dampingRatio = 0.88f, stiffness = 76f),
                )
              }
            } else {
              listState.animateScrollToItem(listItemIdx.coerceAtLeast(0), -focalTopPx.roundToInt())
            }
          }
        } catch (e: CancellationException) {
          throw e
        } catch (_: Throwable) {
        }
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
      LazyColumn(
        state = listState,
        modifier =
          Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
              awaitPointerEventScope {
                while (true) {
                  val event = awaitPointerEvent(PointerEventPass.Initial)
                  if (event.changes.any { it.pressed }) {
                    isUserBrowsingLyrics = true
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
                    0.07f to Color.Black,
                    0.86f to Color.Black,
                    1.0f to Color.Transparent,
                  ),
                blendMode = BlendMode.DstIn,
              )
            }
            .testTag("lyrics_lazy_column"),
        contentPadding = PaddingValues(top = 46.dp, bottom = 148.dp, start = 4.dp, end = 4.dp),
        verticalArrangement = Arrangement.spacedBy(config.lineSpacingDp.coerceAtLeast(22f).dp),
      ) {
        if (showIntroDots) {
          item(key = "intro_interlude") {
            InterludeBreathingDots(
              progressProvider = {
                (effectivePosProvider().toFloat() / firstLineStart.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
              },
              baseFg = baseFg,
            )
          }
        }

        itemsIndexed(lines, key = { _, line -> line.id }) { idx, line ->
          val isActive = if (isSynced) idx == activeIndex else true
          val distance = if (activeIndex >= 0) abs(idx - activeIndex).coerceAtLeast(0) else (idx + 1)
          val isSelected = selectedLineIds.contains(line.id)

          // AMLL Progressive Depth-of-Field blur: 0dp active -> 2.4dp -> 5.0dp -> 7.6dp
          val targetBlurDp =
            when {
              isActive || blurSuppressed -> 0.dp
              distance == 1 -> minOf(2.4f, config.maxBlurDp).dp
              distance == 2 -> minOf(5.0f, config.maxBlurDp).dp
              else -> minOf(7.6f, config.maxBlurDp).dp
            }

          val animatedBlur by
            animateDpAsState(
              targetValue = targetBlurDp,
              animationSpec = spring(dampingRatio = 0.88f, stiffness = 220f),
              label = "lyricBlur",
            )

          val targetAlpha =
            when {
              selectionMode && isSelected -> 1f
              selectionMode -> 0.36f
              isActive || blurSuppressed -> 1f
              distance == 1 -> 0.55f
              distance == 2 -> 0.34f
              else -> 0.20f
            }

          val animatedAlpha by
            animateFloatAsState(
              targetValue = targetAlpha,
              animationSpec = spring(dampingRatio = 0.84f, stiffness = 240f),
              label = "lyricAlpha",
            )

          val targetScale by
            animateFloatAsState(
              targetValue = if (isActive && isSynced) config.syllableScaleBoost else 0.96f,
              animationSpec = spring(dampingRatio = config.syllableSpringDamping, stiffness = 260f),
              label = "lyricLineScale",
            )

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
              .let { mod ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && animatedBlur > 0.25.dp) {
                  mod.blur(radius = animatedBlur, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                } else {
                  mod
                }
              }
              .alpha(animatedAlpha)
              .graphicsLayer {
                scaleX = targetScale
                scaleY = targetScale
                transformOrigin =
                  TransformOrigin(
                    if (line.agent == LyricAgent.DUET_OPPOSITE) 1f else 0f,
                    0.5f,
                  )
              }
              .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                  if (selectionMode) {
                    if (isSelected) selectedLineIds.remove(line.id) else selectedLineIds.add(line.id)
                  } else if (isSynced) {
                    isUserBrowsingLyrics = false
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeekToMs((line.startMs - trackOffsetMs).coerceAtLeast(0L))
                  }
                },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  selectionMode = true
                  if (!isSelected) selectedLineIds.add(line.id)
                },
              )
              .padding(horizontal = 4.dp, vertical = 5.dp)

          Column(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = lineModifier,
              horizontalAlignment = horizontalAlignment,
            ) {
              val weight = FontWeight(config.fontWeightValue.coerceIn(400, 900))
              val mainStyle =
                TextStyle(
                  fontFamily = customFontFamily,
                  fontSize = config.fontSizeSp.sp,
                  fontWeight = weight,
                  lineHeight = (config.fontSizeSp * 1.24f).sp,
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
                        shadow = Shadow(color = baseFg.copy(alpha = 0.24f), blurRadius = 10f),
                      )
                    } else {
                      mainStyle
                    },
                  color = if (isActive) baseFg else baseFg.copy(alpha = 0.78f),
                )
              }

              if (!line.backingText.isNullOrBlank()) {
                Text(
                  text = "(${line.backingText})",
                  fontFamily = customFontFamily,
                  fontSize = (config.fontSizeSp * 0.78f).sp,
                  fontWeight = FontWeight.Medium,
                  color = baseFg.copy(alpha = if (isActive) 0.78f else 0.50f),
                  textAlign = textAlign,
                  modifier = Modifier.padding(top = 2.dp),
                )
              }

              val subFontSize = (config.fontSizeSp * config.subLineScale).sp
              val subColor = baseFg.copy(alpha = if (isActive) 0.85f else 0.54f)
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

    // Transient bottom bar ONLY appears when the user explicitly long-presses to build a lyric quote card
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
  val progress = progressProvider()
  val inf = rememberInfiniteTransition(label = "interlude")
  val pulse by inf.animateFloat(
    initialValue = 0.78f,
    targetValue = 1.18f,
    animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
    label = "dotPulse",
  )
  Row(
    modifier = modifier.padding(horizontal = 10.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(3) { idx ->
      val threshold = idx / 3f
      val activeDot = progress >= threshold
      Box(
        modifier =
          Modifier
            .size(if (activeDot) (9.dp * pulse) else 8.dp)
            .clip(CircleShape)
            .background(baseFg.copy(alpha = if (activeDot) 0.92f else 0.30f)),
      )
    }
  }
}

/**
 * AMLL continuous 60fps liquid light sweep across syllables with zero text reflow or per-char shadow thrashing:
 * - Uniform FontWeight & single TextStyle-level subtle optical shadow
 * - Smoothstep-eased 2-char chunk luminance sweep across each syllable + gentle vertical float
 */
@Composable
private fun SyllableProgressLine(
  line: LyricLine,
  positionProvider: () -> Long,
  baseFg: Color,
  textStyle: TextStyle,
) {
  val effectivePosMs = positionProvider()
  val lineDur = (line.endMs - line.startMs).coerceAtLeast(1L)
  val lineFrac = ((effectivePosMs - line.startMs).toFloat() / lineDur.toFloat()).coerceIn(0f, 1f)
  val gentleFloatPx = -3.0f * kotlin.math.sin(lineFrac * Math.PI).toFloat()

  val annotated =
    buildAnnotatedString {
      line.syllables.forEach { syl ->
        val chars = syl.text
        if (chars.isEmpty()) return@forEach
        val duration = (syl.endMs - syl.startMs).coerceAtLeast(1L)
        val fraction = ((effectivePosMs - syl.startMs).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        val isPast = effectivePosMs >= syl.endMs
        val isFuture = effectivePosMs <= syl.startMs

        when {
          isPast -> {
            withStyle(SpanStyle(color = baseFg, fontWeight = FontWeight.Bold)) {
              append(chars)
            }
          }
          isFuture -> {
            withStyle(SpanStyle(color = baseFg.copy(alpha = 0.34f), fontWeight = FontWeight.Bold)) {
              append(chars)
            }
          }
          else -> {
            val len = chars.length
            val chunkStep = if (len <= 3) 1 else 2
            val chunkCount = ((len + chunkStep - 1) / chunkStep).coerceAtLeast(1)
            for (c in 0 until chunkCount) {
              val startIdx = c * chunkStep
              val endIdx = minOf(len, startIdx + chunkStep)
              if (startIdx >= endIdx) continue
              val cStart = c.toFloat() / chunkCount.toFloat()
              val cEnd = (c + 1).toFloat() / chunkCount.toFloat()
              val local = ((fraction - cStart) / (cEnd - cStart).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
              val eased = local * local * (3f - 2f * local)
              val alpha = (0.34f + 0.66f * eased).coerceIn(0.34f, 1f)
              withStyle(SpanStyle(color = baseFg.copy(alpha = alpha), fontWeight = FontWeight.Bold)) {
                append(chars, startIdx, endIdx)
              }
            }
          }
        }
      }
    }

  Text(
    text = annotated,
    style =
      textStyle.copy(
        fontWeight = FontWeight.Bold,
        shadow = Shadow(color = baseFg.copy(alpha = 0.20f), blurRadius = 8f),
      ),
    modifier = Modifier.graphicsLayer { translationY = gentleFloatPx },
  )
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
