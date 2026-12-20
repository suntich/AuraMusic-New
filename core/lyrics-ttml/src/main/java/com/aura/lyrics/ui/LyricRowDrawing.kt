package com.aura.lyrics.ui

import android.graphics.RenderEffect as AndroidRenderEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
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
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.parser.AmllLyricOptimizer
import com.aura.lyrics.parser.LyricWrapUnit
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun InterludeBreathingDots(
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
internal fun SyllableProgressLine(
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

@Composable internal fun androidx.compose.foundation.layout.BoxScope.SelectionActions(selectionMode:Boolean,selectedLineIds:List<String>,lines:List<LyricLine>,isDarkTheme:Boolean,baseFg:Color,labels:LyricsUiLabels,onShareSelectedLyrics:(List<LyricLine>)->Unit,clear:()->Unit){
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
            clear()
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
            clear()
          },
        )
      }
    }
}
