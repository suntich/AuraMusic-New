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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.lyrics.model.LyricAgent
import com.aura.lyrics.model.LyricCustomizationConfig
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricTextOrder
import com.aura.lyrics.model.ParsedLyrics
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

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
 * Apple Music + AMLL (amll-dev/applemusic-like-lyrics) 60fps lyric stage:
 * - High-frequency millisecond clock read strictly inside active karaoke line & interlude (zero outer tree churn)
 * - Zero-reflow progressive word-by-word sweep with subtle lift + optical glow
 * - Breathing interlude dots (•••) during long intros and instrumental breaks
 * - Fixed-tier distance DoF blur (0dp / 1.5dp / 3.5dp) cleared immediately on scroll with 3s auto-resync
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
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
  onAdjustOffsetMs: (Long) -> Unit,
  onResetOffsetMs: () -> Unit,
  onFetchWithLyrico: () -> Unit,
  onManualSearchLyrics: () -> Unit,
  onShareSelectedLyrics: (List<LyricLine>) -> Unit,
  modifier: Modifier = Modifier,
  labels: LyricsUiLabels = LyricsUiLabels(),
  showOffsetControlsExternal: Boolean? = null,
  onToggleOffsetControlsExternal: (() -> Unit)? = null,
  positionProvider: (() -> Long)? = null,
  isPlaying: Boolean = true,
) {
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val haptic = LocalHapticFeedback.current

  val livePositionMs = remember { mutableLongStateOf(currentPositionMs) }
  LaunchedEffect(currentPositionMs) {
    if (positionProvider == null || !isPlaying) {
      livePositionMs.longValue = currentPositionMs
    }
  }
  LaunchedEffect(positionProvider, isPlaying) {
    if (positionProvider != null && isPlaying) {
      while (true) {
        withFrameNanos {
          livePositionMs.longValue = positionProvider()
        }
      }
    }
  }

  val effectivePosProvider: () -> Long = remember(trackOffsetMs) {
    { (livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L) }
  }

  var internalShowOffsetControls by remember { mutableStateOf(false) }
  val showOffsetControls = showOffsetControlsExternal ?: internalShowOffsetControls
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

  val isUserScrolling by remember { derivedStateOf { listState.isScrollInProgress } }
  var keepClearUntilMs by remember { mutableLongStateOf(0L) }
  LaunchedEffect(isUserScrolling) {
    if (isUserScrolling) {
      keepClearUntilMs = System.currentTimeMillis() + 3000L
    }
  }
  val blurSuppressed = isUserScrolling || selectionMode || System.currentTimeMillis() < keepClearUntilMs

  val lines = lyrics?.lines.orEmpty()
  val activeIndex by
    remember(lines, trackOffsetMs) {
      derivedStateOf {
        if (lines.isEmpty()) -1
        else {
          val pos = (livePositionMs.longValue + trackOffsetMs).coerceAtLeast(0L)
          val idx = lines.indexOfLast { line -> pos >= line.startMs }
          idx.coerceAtLeast(0)
        }
      }
    }

  LaunchedEffect(activeIndex, isUserScrolling, selectionMode) {
    if (activeIndex >= 0 && !isUserScrolling && !selectionMode &&
      System.currentTimeMillis() >= keepClearUntilMs && lyrics?.isSynced == true
    ) {
      val target = (activeIndex - 1).coerceAtLeast(0)
      listState.animateScrollToItem(target)
    }
  }

  val baseFg = if (isDarkTheme) Color.White else Color(0xFF10131C)

  Box(modifier = modifier.fillMaxSize()) {
    if (lines.isEmpty()) {
      Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Text(
          text = labels.noLyricsTitle,
          color = baseFg,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
          text = "$trackTitle · $trackArtist",
          color = baseFg.copy(alpha = 0.68f),
          fontSize = 14.sp,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          LiquidGlassPillButton(
            text = labels.manualTempSearch,
            icon = Icons.Rounded.Search,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.testTag("manual_search_lyrics_empty_btn"),
            onClick = onManualSearchLyrics,
          )
          LiquidGlassPillButton(
            text = labels.autoMatch,
            icon = Icons.Rounded.AutoAwesome,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.testTag("fetch_lyrics_button"),
            onClick = onFetchWithLyrico,
          )
        }
      }
    } else {
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag("lyrics_lazy_column"),
        contentPadding = PaddingValues(top = 24.dp, bottom = 116.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(config.lineSpacingDp.dp),
      ) {
        val firstLineStart = lines.firstOrNull()?.startMs ?: 0L
        val showIntroDots =
          lyrics?.isSynced == true &&
            firstLineStart >= 2500L &&
            activeIndex <= 0 &&
            effectivePosProvider() < firstLineStart
        if (showIntroDots) {
          item(key = "intro_interlude") {
            InterludeBreathingDots(
              progressProvider = { (effectivePosProvider().toFloat() / firstLineStart.toFloat()).coerceIn(0f, 1f) },
              baseFg = baseFg,
            )
          }
        }

        itemsIndexed(lines, key = { _, line -> line.id }) { idx, line ->
          val isActive = if (lyrics?.isSynced == true) idx == activeIndex else true
          val distance = abs(idx - activeIndex).coerceAtLeast(0)
          val isSelected = selectedLineIds.contains(line.id)

          // Fixed-tier AMLL Depth-of-Field blur: 0dp active, 1.5dp adjacent, 3.5dp distant
          val targetBlurDp =
            when {
              isActive || blurSuppressed || lyrics?.isSynced != true -> 0.dp
              distance == 1 -> minOf(1.5f, config.maxBlurDp).dp
              else -> minOf(3.5f, config.maxBlurDp).dp
            }

          val animatedBlur by
            animateDpAsState(
              targetValue = targetBlurDp,
              animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
              label = "lyricBlur",
            )

          val targetAlpha =
            when {
              selectionMode && isSelected -> 1f
              selectionMode -> 0.45f
              isActive || blurSuppressed || lyrics?.isSynced != true -> 1f
              else -> (0.76f - distance * 0.14f).coerceAtLeast(0.24f)
            }

          val animatedAlpha by
            animateFloatAsState(
              targetValue = targetAlpha,
              animationSpec = spring(dampingRatio = 0.8f, stiffness = 320f),
              label = "lyricAlpha",
            )

          val targetScale by
            animateFloatAsState(
              targetValue = if (isActive && lyrics?.isSynced == true) config.syllableScaleBoost else 0.96f,
              animationSpec = spring(dampingRatio = config.syllableSpringDamping, stiffness = 380f),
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
              .clip(RoundedCornerShape(16.dp))
              .background(
                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent
              )
              .let { mod ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && animatedBlur > 0.2.dp) {
                  mod.blur(animatedBlur)
                } else {
                  mod
                }
              }
              .alpha(animatedAlpha)
              .graphicsLayer {
                scaleX = targetScale
                scaleY = targetScale
                transformOrigin =
                  androidx.compose.ui.graphics.TransformOrigin(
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
                  } else if (lyrics?.isSynced == true) {
                    keepClearUntilMs = 0L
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
              .padding(horizontal = 8.dp, vertical = 5.dp)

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
                  lineHeight = (config.fontSizeSp * 1.28f).sp,
                  textAlign = textAlign,
                )

              if (line.hasWordTiming && isActive && lyrics?.isSynced == true) {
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
                    if (isActive && lyrics?.isSynced == true) {
                      mainStyle.copy(
                        shadow = Shadow(color = baseFg.copy(alpha = 0.28f), blurRadius = 10f),
                      )
                    } else {
                      mainStyle
                    },
                  color = if (isActive) baseFg else baseFg.copy(alpha = 0.68f),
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

            val nextStart = lines.getOrNull(idx + 1)?.startMs
            val showMidInterlude =
              lyrics?.isSynced == true &&
                isActive &&
                nextStart != null &&
                nextStart - line.endMs >= 4500L &&
                effectivePosProvider() in line.endMs until nextStart
            if (showMidInterlude && nextStart != null) {
              InterludeBreathingDots(
                progressProvider = {
                  ((effectivePosProvider() - line.endMs).toFloat() / (nextStart - line.endMs).toFloat()).coerceIn(0f, 1f)
                },
                baseFg = baseFg,
                modifier = Modifier.padding(top = 10.dp),
              )
            }
          }
        }
      }
    }

    Column(
      modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      val showResyncPill =
        !selectionMode &&
          lines.isNotEmpty() &&
          lyrics?.isSynced == true &&
          (isUserScrolling || System.currentTimeMillis() < keepClearUntilMs)

      AnimatedVisibility(visible = showResyncPill) {
        LiquidGlassPillButton(
          text = labels.backToCurrent,
          icon = Icons.Rounded.MyLocation,
          isDarkTheme = isDarkTheme,
          highlighted = true,
          modifier = Modifier.padding(bottom = 8.dp),
          onClick = {
            keepClearUntilMs = 0L
            if (activeIndex >= 0) {
              scope.launch {
                listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
              }
            }
          },
        )
      }

      AnimatedVisibility(visible = selectionMode) {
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

      AnimatedVisibility(visible = showOffsetControls && !selectionMode) {
        FlowRow(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(bottom = 8.dp)
              .liquidGlass(
                style =
                  LiquidGlassStyle(
                    cornerRadius = 22.dp,
                    tintColor = if (isDarkTheme) Color(0xCC191D2A) else Color(0xE8FFFFFF),
                    isDarkBehind = isDarkTheme,
                  ),
              )
              .padding(horizontal = 10.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          OffsetStepPill("-0.5s", baseFg) { onAdjustOffsetMs(-500L) }
          OffsetStepPill("-0.1s", baseFg) { onAdjustOffsetMs(-100L) }
          Text(
            text = "${if (trackOffsetMs >= 0) "+" else ""}${trackOffsetMs / 1000.0}s",
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.CenterVertically).padding(horizontal = 6.dp),
          )
          OffsetStepPill("+0.1s", baseFg) { onAdjustOffsetMs(100L) }
          OffsetStepPill("+0.5s", baseFg) { onAdjustOffsetMs(500L) }
          OffsetStepPill(labels.offsetReset, baseFg) { onResetOffsetMs() }
        }
      }

      if (!selectionMode && lines.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val srcText = labels.sourceLabel ?: lyrics?.sourceType?.displayName ?: "Local"
          val badgeLabel = "${lyrics?.rawFormat ?: "LRC"} · $srcText"
          Row(
            modifier =
              Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(baseFg.copy(alpha = 0.08f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(text = badgeLabel, color = baseFg.copy(alpha = 0.72f), fontSize = 11.sp)
          }

          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LiquidGlassPillButton(
              text = labels.manualSearchShort,
              icon = Icons.Rounded.Search,
              isDarkTheme = isDarkTheme,
              modifier = Modifier.testTag("manual_search_lyrics_bar_btn"),
              onClick = onManualSearchLyrics,
            )
            LiquidGlassPillButton(
              text = if (trackOffsetMs == 0L) labels.offsetFineTune else "${trackOffsetMs}ms",
              icon = Icons.Rounded.Timer,
              isDarkTheme = isDarkTheme,
              highlighted = showOffsetControls,
              modifier = Modifier.testTag("lyric_offset_toggle"),
              onClick = {
                if (onToggleOffsetControlsExternal != null) {
                  onToggleOffsetControlsExternal()
                } else {
                  internalShowOffsetControls = !internalShowOffsetControls
                }
              },
            )
          }
        }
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
 * AMLL continuous 60fps liquid light sweep across syllables with zero text reflow:
 * - Uniform FontWeight prevents line re-wrapping jitter during singing
 * - Character-level alpha/luminance sweep + optical glow + gentle graphicsLayer float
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
  val gentleFloatPx = -3.5f * kotlin.math.sin(lineFrac * Math.PI).toFloat()

  val annotated =
    buildAnnotatedString {
      line.syllables.forEach { syl ->
        val duration = (syl.endMs - syl.startMs).coerceAtLeast(1L)
        val fraction = ((effectivePosMs - syl.startMs).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        val isPast = effectivePosMs >= syl.endMs
        val isFuture = effectivePosMs <= syl.startMs

        when {
          isPast -> {
            withStyle(
              SpanStyle(
                color = baseFg,
                fontWeight = FontWeight.Bold,
                shadow = Shadow(color = baseFg.copy(alpha = 0.30f), blurRadius = 10f),
              ),
            ) {
              append(syl.text)
            }
          }
          isFuture -> {
            withStyle(SpanStyle(color = baseFg.copy(alpha = 0.36f), fontWeight = FontWeight.Bold)) {
              append(syl.text)
            }
          }
          else -> {
            val chars = syl.text
            val len = chars.length.coerceAtLeast(1)
            if (len == 1) {
              val alpha = (0.38f + 0.62f * fraction).coerceIn(0.38f, 1f)
              withStyle(
                SpanStyle(
                  color = baseFg.copy(alpha = alpha),
                  fontWeight = FontWeight.Bold,
                  shadow = Shadow(color = baseFg.copy(alpha = 0.62f * fraction), blurRadius = 16f),
                ),
              ) {
                append(chars)
              }
            } else {
              chars.forEachIndexed { charIdx, ch ->
                val charStart = charIdx.toFloat() / len.toFloat()
                val charEnd = (charIdx + 1).toFloat() / len.toFloat()
                val localProgress =
                  ((fraction - charStart) / (charEnd - charStart).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                val alpha = 0.38f + 0.62f * localProgress
                val charGlow =
                  if (localProgress > 0.1f) {
                    Shadow(color = baseFg.copy(alpha = 0.56f * localProgress), blurRadius = 14f)
                  } else null
                withStyle(
                  SpanStyle(
                    color = baseFg.copy(alpha = alpha),
                    fontWeight = FontWeight.Bold,
                    shadow = charGlow,
                  ),
                ) {
                  append(ch)
                }
              }
            }
          }
        }
      }
    }

  Text(
    text = annotated,
    style = textStyle.copy(fontWeight = FontWeight.Bold),
    modifier = Modifier.graphicsLayer { translationY = gentleFloatPx },
  )
}

@Composable
private fun OffsetStepPill(
  label: String,
  fg: Color,
  onClick: () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .clip(RoundedCornerShape(14.dp))
        .background(fg.copy(alpha = 0.12f))
        .gelPress(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(text = label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
