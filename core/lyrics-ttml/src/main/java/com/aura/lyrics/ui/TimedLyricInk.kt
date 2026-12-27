package com.aura.lyrics.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricWord
import com.aura.lyrics.model.ensureWordViews
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.max

private const val UNSUNG_ALPHA = .34f
private const val ANNOTATION_END_PADDING_EM = 0.3f

private data class GlyphBox(
  val layout: TextLayoutResult,
  val path: androidx.compose.ui.graphics.Path,
  val bounds: androidx.compose.ui.geometry.Rect,
  val offsetX: Float,
  val offsetY: Float,
)

private data class WordLayout(
  val word: LyricWord,
  val base: TextLayoutResult,
  val boxWidth: Float,
  val baseLeft: Float,
  val ruby: List<TextLayoutResult>,
  val rubyBand: Float,
  val roman: TextLayoutResult?,
  val romanBand: Float,
  val emphasized: Boolean,
  val glyphs: List<GlyphBox>,
)

private data class PlacedWord(
  val layout: WordLayout,
  val x: Float,
  val y: Float,
)

private fun graphemeRanges(text: String): List<Pair<Int, Int>> {
  if (text.isEmpty()) return emptyList()
  val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
  iterator.setText(text)
  val result = mutableListOf<Pair<Int, Int>>()
  var start = iterator.first()
  var end = iterator.next()
  while (end != BreakIterator.DONE) {
    if (end > start) result.add(start to end)
    start = end
    end = iterator.next()
  }
  return result
}

private fun measureWord(
  word: LyricWord,
  baseStyle: TextStyle,
  annotationStyle: TextStyle,
  measurer: TextMeasurer,
  maxWidthPx: Int,
  romanEndPaddingPx: Float,
  enableEmphasis: Boolean,
): WordLayout {
  val text = word.text
  val baseConstraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1))
  val baseLayout =
    if (text.isEmpty()) {
      measurer.measure(text = " ", style = baseStyle, softWrap = false, maxLines = 1)
    } else {
      measurer.measure(
        text = text,
        style = baseStyle,
        softWrap = true,
        maxLines = Int.MAX_VALUE,
        constraints = baseConstraints,
      )
    }
  val annotationConstraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1))
  val rubyLayouts =
    word.ruby
      .filter { it.text.isNotBlank() }
      .map { ruby ->
        measurer.measure(
          text = ruby.text,
          style = annotationStyle,
          softWrap = false,
          maxLines = 1,
          constraints = annotationConstraints,
        )
      }
  val rubyWidth = lyricRubyRowWidthPx(rubyLayouts.map { it.size.width.toFloat() })
  val rubyHeight = rubyLayouts.maxOfOrNull { it.size.height } ?: 0
  val romanText = word.romanText?.trim().orEmpty()
  val romanLayout =
    if (romanText.isNotEmpty()) {
      measurer.measure(
        text = romanText,
        style = annotationStyle,
        softWrap = false,
        maxLines = 1,
        constraints = annotationConstraints,
      )
    } else {
      null
    }
  val romanWidth = romanLayout?.size?.width?.toFloat()
  val boxWidth =
    lyricWordBoxWidthPx(
      baseWidthPx = baseLayout.size.width.toFloat(),
      romanWidthPx = romanWidth,
      rubyWidthPx = if (rubyLayouts.isEmpty()) null else rubyWidth,
      romanEndPaddingPx = if (romanLayout == null) 0f else romanEndPaddingPx,
    ).coerceAtLeast(1f)
  val baseLeft = ((boxWidth - baseLayout.size.width) / 2f).coerceAtLeast(0f)
  val emphasized =
    enableEmphasis &&
      isLyricEmphasisEligible(word.startMs, word.endMs, word.text) &&
      baseLayout.lineCount <= 1
  val glyphs =
    if (emphasized) {
      val baseBaseline = baseLayout.getLineBaseline(0)
      graphemeRanges(word.text).mapNotNull { (start, end) ->
        if (end <= start) return@mapNotNull null
        val glyphText = word.text.substring(start, end)
        if (glyphText.isBlank()) return@mapNotNull null
        val glyphLayout =
          measurer.measure(
            text = glyphText,
            style = baseStyle,
            softWrap = false,
            maxLines = 1,
          )
        val path = runCatching { glyphLayout.getPathForRange(0, glyphText.length) }.getOrNull()
        if (path == null) return@mapNotNull null
        val bounds =
          runCatching { glyphLayout.getBoundingBox(0) }.getOrNull()
            ?.takeUnless { it.width <= 0f || it.height <= 0f }
            ?: return@mapNotNull null
        val box = runCatching { baseLayout.getBoundingBox(start.coerceIn(0, (word.text.length - 1).coerceAtLeast(0))) }.getOrNull()
        val offsetX = box?.left ?: bounds.left
        val offsetY = baseBaseline - glyphLayout.getLineBaseline(0)
        GlyphBox(
          layout = glyphLayout,
          path = path,
          bounds = bounds,
          offsetX = offsetX,
          offsetY = offsetY,
        )
      }
    } else {
      emptyList()
    }
  return WordLayout(
    word = word,
    base = baseLayout,
    boxWidth = boxWidth,
    baseLeft = baseLeft,
    ruby = rubyLayouts,
    rubyBand = rubyHeight.toFloat(),
    roman = romanLayout,
    romanBand = romanLayout?.size?.height?.toFloat() ?: 0f,
    emphasized = emphasized,
    glyphs = glyphs,
  )
}

private fun layoutWords(
  words: List<WordLayout>,
  containerWidthPx: Float,
  textAlign: TextAlign,
): Pair<List<PlacedWord>, Float> {
  val placed = mutableListOf<PlacedWord>()
  val safeWidth = containerWidthPx.coerceAtLeast(1f)
  var y = 0f
  var totalHeight = 0f
  if (words.isEmpty()) return placed to totalHeight

  val ranges =
    lyricBalancedLineRanges(
      items = words.map { LyricBalancedItem(widthPx = it.boxWidth, text = it.word.text) },
      containerWidthPx = safeWidth,
    ).ifEmpty { listOf(0 until words.size) }

  ranges.forEach { range ->
    if (range.isEmpty()) return@forEach
    val row = words.subList(range.first, range.last + 1)
    var rowWidth = 0f
    row.forEach { word ->
      rowWidth += word.boxWidth.coerceAtLeast(0f)
    }
    val rowHeight = row.maxOf { it.rubyBand + it.base.size.height + it.romanBand }
    val startX =
      when (textAlign) {
        TextAlign.End, TextAlign.Right -> (safeWidth - rowWidth).coerceAtLeast(0f)
        TextAlign.Center -> ((safeWidth - rowWidth) / 2f).coerceAtLeast(0f)
        else -> 0f
      }
    var cursorX = startX
    row.forEach { word ->
      placed.add(PlacedWord(layout = word, x = cursorX, y = y))
      cursorX += word.boxWidth.coerceAtLeast(0f)
    }
    y += rowHeight
    totalHeight = y
  }
  return placed to totalHeight
}

/**
 * Draws one shaped-timed word according to AMLL's mask geometry.
 * [maskStart]/[maskEnd] are absolute canvas X coordinates shared by the base
 * glyphs, ruby and romanization of the same word.
 */
private fun DrawScope.drawWordMaskGradient(
  layout: TextLayoutResult,
  left: Float,
  top: Float,
  maskStart: Float,
  maskEnd: Float,
  bright: Color,
  dark: Color,
  active: Boolean,
) {
  withTransform({ translate(left = left, top = top) }) {
    if (!active) {
      drawText(layout, color = dark)
    } else {
      drawText(
        layout,
        brush =
          Brush.horizontalGradient(
            colors = listOf(bright, dark),
            startX = maskStart - left,
            endX = maskEnd - left,
          ),
      )
    }
  }
}

/**
 * Draws a timed lyric row using the unified [LyricLine.words] model.
 *
 * - Continuous horizontal bright-to-dark mask; fade width = font box height * fadeWidth.
 * - Ruby and per-word romanization share the same mask coordinates and participate in
 *   word box width measurement (AnnotationBoxLayout.kt:18-29).
 * - Long notes use AMLL emphasis eligibility and per-grapheme lift/scale/glow
 *   (WordMotion.kt:31-145,251-298). One invisible Text preserves semantics and tests.
 */
@Composable
internal fun SyllableProgressLine(
  line: LyricLine,
  positionProvider: () -> Long,
  baseFg: Color,
  textStyle: TextStyle,
  fadeWidth: Float,
  enableEmphasis: Boolean = true,
  active: Boolean = true,
) {
  val normalizedLine = remember(line) { line.ensureWordViews() }
  val words = normalizedLine.words.filter { it.text.isNotEmpty() || it.ruby.isNotEmpty() }
  if (words.isEmpty()) {
    Text(
      text = line.text,
      modifier = Modifier.fillMaxWidth(),
      style = textStyle,
      color = if (active) baseFg else baseFg.copy(alpha = 0.86f),
    )
    return
  }
  val measurer = rememberTextMeasurer()
  val density = LocalDensity.current
  val clock by rememberUpdatedState(positionProvider)
  val annotationFontSize = textStyle.fontSize * 0.5f
  val annotationStyle =
    remember(textStyle) {
      textStyle.copy(fontSize = annotationFontSize, lineHeight = annotationFontSize)
    }
  val annotationFontPx = with(density) { annotationFontSize.toPx() }
  val romanEndPaddingPx = annotationFontPx * ANNOTATION_END_PADDING_EM

  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
    val widthInt = widthPx.toInt().coerceAtLeast(1)
    val wordLayouts =
      remember(normalizedLine.id, words, textStyle, annotationStyle, widthInt, enableEmphasis) {
        words.map { word ->
          measureWord(
            word = word,
            baseStyle = textStyle,
            annotationStyle = annotationStyle,
            measurer = measurer,
            maxWidthPx = widthInt,
            romanEndPaddingPx = romanEndPaddingPx,
            enableEmphasis = enableEmphasis,
          )
        }
      }
    val (placedWords, totalHeightPx) =
      remember(wordLayouts, widthPx, textStyle.textAlign) {
        layoutWords(wordLayouts, widthPx, textStyle.textAlign)
      }
    val canvasHeightDp = with(density) { totalHeightPx.toDp() }.coerceAtLeast(48.dp)
    Box(Modifier.fillMaxWidth().height(canvasHeightDp)) {
      // Invisible Text keeps accessibility and test semantics while Canvas does
      // the per-frame mask/glyph transforms in the draw phase.
      Text(
        text = line.text,
        style = textStyle,
        color = Color.Transparent,
        modifier = Modifier.matchParentSize().alpha(0f),
      )
      Canvas(Modifier.fillMaxWidth().height(canvasHeightDp)) {
        val time = clock()
        val bright = baseFg
        // Active-line karaoke uses AMLL's dark mask (unsung alpha .34);
        // inactive timed rows keep the prior readable inactive color so
        // their outer row alpha still controls focus depth.
        val darkAlpha = if (active) UNSUNG_ALPHA else 0.86f
        val dark = baseFg.copy(alpha = (baseFg.alpha * darkAlpha).coerceIn(0f, 1f))
        val fadeFactor = fadeWidth.coerceIn(0.2f, 1.4f)
        val fontSizePx = textStyle.fontSize.toPx()
        placedWords.forEach { placed ->
          val word = placed.layout
          val model = word.word
          val baseLeft = placed.x + word.baseLeft
          val baseTop = placed.y + word.rubyBand
          val isEmphasized = active && word.emphasized && word.glyphs.isNotEmpty()
          val wordDy =
            if (active && !isEmphasized) {
              lyricWordFloatOffsetEm(
                startMs = model.startMs,
                endMs = model.endMs,
                positionMs = time,
                isBackground = model.isBackground,
              ) * fontSizePx
            } else {
              0f
            }
          val mask =
            lyricWordMaskGradient(
              wordLeftPx = baseLeft,
              wordWidthPx = word.base.size.width.toFloat(),
              wordHeightPx = word.base.size.height.toFloat(),
              startMs = model.startMs,
              endMs = model.endMs,
              ruby = model.ruby,
              positionMs = time,
              fadeWidthFactor = fadeFactor,
            )
          val baseScreenTop = baseTop + wordDy
          if (isEmphasized) {
            val totalCharacters = word.glyphs.size
            val isLastContentWord = placed === placedWords.lastOrNull { it.layout.word.text.isNotBlank() }
            word.glyphs.forEachIndexed { glyphIndex, glyph ->
              val motion =
                lyricCharacterMotion(
                  startMs = model.startMs,
                  endMs = model.endMs,
                  text = model.text,
                  ruby = model.ruby,
                  positionMs = time,
                  characterIndex = glyphIndex,
                  totalCharacters = totalCharacters,
                  isLastWord = isLastContentWord,
                  isBackground = model.isBackground,
                  forceEmphasize = true,
                )
              val scale = if (motion.scale.isFinite()) motion.scale.coerceIn(0.5f, 2f) else 1f
              val transX = motion.translateXEm * fontSizePx
              val transY = motion.translateYEm * fontSizePx
              val originX = baseLeft + glyph.offsetX + transX
              val originY = baseScreenTop + glyph.offsetY + transY
              val pivot = glyph.bounds.center
              val glowAlpha = motion.glowAlpha.coerceIn(0f, 1f)
              val localStart = pivot.x + (mask.startX - originX - pivot.x) / scale
              val localEnd = pivot.x + (mask.endX - originX - pivot.x) / scale
              withTransform({
                translate(left = originX, top = originY)
                scale(scaleX = scale, scaleY = scale, pivot = pivot)
              }) {
                // Halo stays outside the glyph clip so its blur can extend
                // beyond the glyph edge (CharacterTextShadow.kt).
                if (glowAlpha > 0.01f && motion.glowRadiusEm > 0f) {
                  val blurPx = (motion.glowRadiusEm * fontSizePx).coerceIn(1f, 48f)
                  runCatching {
                    drawText(
                      textLayoutResult = glyph.layout,
                      color = bright.copy(alpha = 0.01f),
                      topLeft = Offset.Zero,
                      shadow =
                        Shadow(
                          color = bright.copy(alpha = glowAlpha),
                          offset = Offset.Zero,
                          blurRadius = blurPx,
                        ),
                    )
                  }
                }
                clipPath(glyph.path) {
                  drawText(
                    textLayoutResult = glyph.layout,
                    brush =
                      Brush.horizontalGradient(
                        colors = listOf(bright, dark),
                        startX = localStart,
                        endX = localEnd,
                      ),
                    topLeft = Offset.Zero,
                  )
                }
              }
            }
          } else {
            drawWordMaskGradient(
              layout = word.base,
              left = baseLeft,
              top = baseScreenTop,
              maskStart = mask.startX,
              maskEnd = mask.endX,
              bright = bright,
              dark = dark,
              active = active,
            )
          }

          // Ruby: centered above the base word, same mask as the base glyphs.
          if (word.ruby.isNotEmpty()) {
            val widths = word.ruby.map { it.size.width.toFloat() }
            val rubyCenterX = baseLeft + word.base.size.width / 2f
            val rubyLefts = lyricRubySegmentLeftOffsets(centerXPx = rubyCenterX, segmentWidthsPx = widths)
            word.ruby.forEachIndexed { index, rubyLayout ->
              drawWordMaskGradient(
                layout = rubyLayout,
                left = rubyLefts[index],
                top = placed.y + wordDy,
                maskStart = mask.startX,
                maskEnd = mask.endX,
                bright = bright,
                dark = dark,
                active = active,
              )
            }
          }
          // Romanization: centered beneath the base word; 0.3em end padding shifts visible text left.
          word.roman?.let { romanLayout ->
            val centerX = baseLeft + word.base.size.width / 2f
            val romanLeft =
              lyricRomanLeftPx(
                centerXPx = centerX,
                contentWidthPx = romanLayout.size.width.toFloat(),
                endPaddingPx = romanEndPaddingPx,
              )
            drawWordMaskGradient(
              layout = romanLayout,
              left = romanLeft,
              top = baseScreenTop + word.base.size.height,
              maskStart = mask.startX,
              maskEnd = mask.endX,
              bright = bright,
              dark = dark,
              active = active,
            )
          }
        }
      }
    }
  }
}
