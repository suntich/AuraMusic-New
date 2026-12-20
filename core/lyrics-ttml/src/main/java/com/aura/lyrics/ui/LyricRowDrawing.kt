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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.scale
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
  val x: Float,
  val baselineOffset: Float,
  val layout: TextLayoutResult,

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
      var cursor = 0
      var i = 0
      while (i < wRow.units.size) {
        val unit = wRow.units[i++]
        val start = cursor
        cursor += unit.text.length
        // Reassemble wrapping fragments belonging to the same timed vocal on this row.
        while (i < wRow.units.size && wRow.units[i].startMs == unit.startMs && wRow.units[i].endMs == unit.endMs) {
          cursor += wRow.units[i++].text.length
        }
        val token = rowText.substring(start, cursor)
        if (token.isBlank()) continue
        val layout = textMeasurer.measure(text = token, style = boldStyle.copy(textAlign = TextAlign.Start), softWrap = false)
        val x = minOf(rowLayout.getHorizontalPosition(start,true), rowLayout.getHorizontalPosition(cursor,true))
        slices.add(AlignedSyllableSlice(unit.startMs, unit.endMs, x, rowLayout.firstBaseline - layout.firstBaseline, layout))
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
 * - Word-local gradient, baseline-aligned to the wrapped row.
 * - Completed syllables remain bright until the line ends; only currently sounding words get a local scale and matching shadow.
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

            // Paint the sounding word last so an adjacent inactive glyph cannot cut off its halo.
            for (pass in 0..1) for (slice in row.slices) {
              val sounding = posMs >= slice.startMs && posMs < slice.endMs
              if (sounding != (pass == 1)) continue
              val glyph = slice.layout
              val origin = Offset(slice.x, slice.baselineOffset)
              if (!sounding) {
                drawText(glyph, color = if (posMs >= slice.endMs) baseFg else dimFg, topLeft = origin)
                continue
              }
              val fraction = ((posMs - slice.startMs).toFloat() / (slice.endMs - slice.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
              val wave = sin(fraction * PI).toFloat()
              val width = glyph.size.width.toFloat().coerceAtLeast(1f)
              val height = glyph.size.height.toFloat().coerceAtLeast(1f)
              val feather = height * fadeWidth.coerceIn(.2f, 1.4f)
              val edge = (width + feather) * fraction
              translate(slice.x, slice.baselineOffset - liftAmplitudePx * wave) {
                scale(1f + .075f * wave, pivot = Offset(width * .5f, glyph.firstBaseline)) {
                  // One shaped glyph run and one transform for both ink and glow: no
                  // rectangular per-character clip or separately positioned shadow copy.
                  drawText(glyph, brush = Brush.horizontalGradient(listOf(baseFg, dimFg), edge - feather, edge),
                    shadow = Shadow(baseFg.copy(alpha = .72f * wave), Offset.Zero, (height * .17f).coerceAtLeast(1f)))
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
