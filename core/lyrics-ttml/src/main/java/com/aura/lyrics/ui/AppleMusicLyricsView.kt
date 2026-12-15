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
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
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
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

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
 * Apple Music (iOS 27) + AMLL + Halcyon + Shiny 60fps synchronized lyric canvas:
 * - Zero text layout / AnnotatedString rebuilds at 60fps: [SyllableProgressLine] measures once via [rememberTextMeasurer]
 *   and reads `positionProvider()` exclusively inside the `Canvas` DrawScope.
 * - Active line: crisp bold left-aligned (right-aligned for duet opposite), smooth gradient syllable sweep,
 *   Halcyon upward word lift (`max(textSizePx * 0.06f, 5f)`), and luminous soft glow on sustained active words.
 * - Inactive lines: AMLL distance-based progressive blur & opacity attenuation (`0dp / 2.5dp / 5.0dp / 7.8dp`).
 * - Touch/scroll clears blur immediately for 10s so manual browsing never snaps back prematurely.
 * - Intro & mid-song interludes render 3 breathing animated dots matching the reference screenshots.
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
          if (firstLineStart >= 2400L && pos < (firstLineStart - 160L)) {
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

  // 10-second idle auto-resync tracking (Shiny + AMLL browse freedom)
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
                    0.08f to Color.Black,
                    0.85f to Color.Black,
                    1.0f to Color.Transparent,
                  ),
                blendMode = BlendMode.DstIn,
              )
            }
            .testTag("lyrics_lazy_column"),
        contentPadding = PaddingValues(top = 42.dp, bottom = 156.dp, start = 2.dp, end = 2.dp),
        verticalArrangement = Arrangement.spacedBy(config.lineSpacingDp.coerceAtLeast(22f).dp),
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

          // AMLL Progressive Depth-of-Field blur: 0dp active -> 2.5dp -> 5.0dp -> 7.8dp
          val targetBlurDp =
            when {
              isActive || blurSuppressed -> 0.dp
              distance == 1 -> minOf(2.5f, config.maxBlurDp).coerceAtLeast(0f).dp
              distance == 2 -> minOf(5.0f, config.maxBlurDp).coerceAtLeast(0f).dp
              else -> minOf(7.8f, config.maxBlurDp).coerceAtLeast(0f).dp
            }

          val animatedBlurRaw by
            animateDpAsState(
              targetValue = targetBlurDp,
              animationSpec = spring(dampingRatio = 0.88f, stiffness = 220f),
              label = "lyricBlur",
            )
          val animatedBlur = animatedBlurRaw.coerceAtLeast(0.dp)

          // Inactive lines fade cleanly so blurred lines stay legible without harshness
          val targetAlpha =
            when {
              selectionMode && isSelected -> 1f
              selectionMode -> 0.36f
              isActive || blurSuppressed -> 1f
              distance == 1 -> 0.50f
              distance == 2 -> 0.32f
              else -> 0.18f
            }

          val animatedAlphaRaw by
            animateFloatAsState(
              targetValue = targetAlpha,
              animationSpec = spring(dampingRatio = 0.84f, stiffness = 240f),
              label = "lyricAlpha",
            )
          val animatedAlpha = animatedAlphaRaw.coerceIn(0f, 1f)

          // dokar3/amlv + AMLL subtle focus scale on active line
          val targetScaleRaw by
            animateFloatAsState(
              targetValue = if (isActive && isSynced) config.syllableScaleBoost.coerceIn(1.0f, 1.08f) else 0.95f,
              animationSpec = spring(dampingRatio = config.syllableSpringDamping.coerceIn(0.45f, 1.0f), stiffness = 240f),
              label = "lyricLineScale",
            )
          val targetScale = targetScaleRaw.coerceIn(0.85f, 1.15f)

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
              .padding(horizontal = 4.dp, vertical = 4.dp)

          Column(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = lineModifier,
              horizontalAlignment = horizontalAlignment,
            ) {
              val weight = FontWeight(config.fontWeightValue.coerceIn(400, 900))
              val mainStyle =
                TextStyle(
                  fontFamily = customFontFamily,
                  fontSize = config.fontSizeSp.coerceIn(18f, 44f).sp,
                  fontWeight = weight,
                  lineHeight = (config.fontSizeSp.coerceIn(18f, 44f) * 1.24f).sp,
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
                        shadow = Shadow(color = baseFg.copy(alpha = 0.28f), blurRadius = 14f),
                      )
                    } else {
                      mainStyle.copy(fontWeight = FontWeight.Bold)
                    },
                  color = if (isActive) baseFg else baseFg.copy(alpha = 0.84f),
                )
              }

              if (!line.backingText.isNullOrBlank()) {
                Text(
                  text = "(${line.backingText})",
                  fontFamily = customFontFamily,
                  fontSize = (config.fontSizeSp * 0.76f).sp,
                  fontWeight = FontWeight.Medium,
                  color = baseFg.copy(alpha = if (isActive) 0.76f else 0.48f),
                  textAlign = textAlign,
                  modifier = Modifier.padding(top = 2.dp),
                )
              }

              val subFontSize = (config.fontSizeSp * config.subLineScale).sp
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
)

private data class MeasuredKaraokeLine(
  val layoutResult: TextLayoutResult,
  val slices: List<SyllableVisualSlice>,
)

/**
 * Aligns syllables against `line.text` while guaranteeing proper whitespace between English tokens
 * so words never visually concatenate even if an external parser omitted trailing spaces on spans.
 */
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
    var chunk = syl.text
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
  fullTextLength: Int,
): List<SyllableVisualSlice> {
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
        )
      )
    }
  }

  return result
}

/**
 * 60fps AMLL + Shiny `LyricInk` + Halcyon GPU-accelerated syllable karaoke renderer:
 * - Zero composition/layout inside 60fps frame ticks (`TextMeasurer.measure` runs only on line/width change).
 * - Smooth per-syllable horizontal alpha gradient wipe (`saveLayer` + `BlendMode.DstIn`).
 * - Subtle Halcyon upward word lift (`max(textSizePx * 0.055f, 4.5f)`) + luminous glow on sustained active words.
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
          slices = buildVisualSlices(layout, tokens, alignedText.length),
        )
      }

    val canvasHeightDp = with(density) { (measured.layoutResult.size.height.toFloat() + topPadPx * 2f).toDp() }
    val dimFg = baseFg.copy(alpha = 0.34f)

    Canvas(modifier = Modifier.fillMaxWidth().height(canvasHeightDp)) {
      val posMs = positionProvider()
      translate(left = 0f, top = topPadPx) {
        if (measured.slices.isEmpty()) {
          drawText(textLayoutResult = measured.layoutResult, color = baseFg)
          return@translate
        }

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
                  val tailGlowAlpha =
                    if (slice.isSustained && posMs >= slice.endMs && posMs - slice.endMs < 360L) {
                      (1f - (posMs - slice.endMs) / 360f).coerceIn(0f, 1f) * 0.48f
                    } else {
                      0f
                    }
                  if (tailGlowAlpha > 0.02f) {
                    drawText(
                      textLayoutResult = measured.layoutResult,
                      color = baseFg.copy(alpha = tailGlowAlpha),
                      shadow = Shadow(color = baseFg.copy(alpha = 0.85f), blurRadius = 22f),
                    )
                  }
                  drawText(textLayoutResult = measured.layoutResult, color = baseFg)
                }

                else -> {
                  // Luminous glow bloom behind sustained/active syllable (matching Apple Music active word glow)
                  val glowAlpha = (0.26f + 0.34f * activeWave).coerceIn(0f, 0.65f)
                  drawText(
                    textLayoutResult = measured.layoutResult,
                    color = baseFg.copy(alpha = glowAlpha),
                    shadow = Shadow(color = baseFg.copy(alpha = 0.90f), blurRadius = 22f),
                  )

                  // Unsung dim layer
                  drawText(textLayoutResult = measured.layoutResult, color = dimFg)

                  // Smooth feather horizontal sweep layer masked with DstIn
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
                    size = Size((slice.clipRight - slice.clipLeft).coerceAtLeast(1f), (slice.lineBottom - slice.lineTop + 12f).coerceAtLeast(1f)),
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
