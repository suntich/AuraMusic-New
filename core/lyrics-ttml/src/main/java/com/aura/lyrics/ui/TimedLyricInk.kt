package com.aura.lyrics.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.ResolvedTextDirection
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.parser.AmllLyricOptimizer

private const val UNSUNG_ALPHA = .34f
private data class Run(val start: Int, val end: Int, val from: Long, val until: Long)
private data class Piece(val path: Path, val rtl: Boolean, val bounds: androidx.compose.ui.geometry.Rect = path.getBounds())
private data class Word(val run: Run, val pieces: List<Piece>, val width: Double = pieces.sumOf { it.bounds.width.toDouble() })

/** Return no ranges if the provider's timed text disagrees with the displayed lyric.
 * Never index into unrelated text or replace a legible line with partial/missing glyphs. */
private fun runs(line: LyricLine): List<Run> {
  val units = AmllLyricOptimizer.segmentLyricUnits(line)
  val raw = units.joinToString("") { it.text }
  val first = raw.indexOfFirst { !it.isWhitespace() }
  if (first < 0 || raw.trim() != line.text) return emptyList()
  var cursor = -first
  val result = mutableListOf<Run>()
  for (u in units) {
    val start = cursor.coerceIn(0,line.text.length)
    cursor += u.text.length
    val end = cursor.coerceIn(start,line.text.length)
    if (end == start) continue
    val last = result.lastOrNull()
    if (last != null && last.until == u.endMs && last.from == u.startMs && last.end == start)
      result[result.lastIndex] = last.copy(end = end)
    else result.add(Run(start,end,u.startMs,u.endMs))
  }
  return result
}

private fun pieces(run:Run, layout:TextLayoutResult): List<Piece> = buildList {
  var start = run.start
  while (start < run.end) {
    val line = layout.getLineForOffset(start)
    val stop = minOf(run.end, layout.getLineEnd(line)).coerceAtLeast(start+1)
    val direction = layout.getBidiRunDirection(start)
    var end = start + 1
    while (end < stop && layout.getBidiRunDirection(end) == direction) end++
    val path = layout.getPathForRange(start,end)
    if (!path.getBounds().isEmpty) add(Piece(path,direction == ResolvedTextDirection.Rtl))
    start = end
  }
}

/** Shape, wrap and draw Text exactly once, including font fallback, kerning and semantics.
 * Only the local opacity mask changes with media time; the row itself never gains a glow. */
@Composable internal fun SyllableProgressLine(line: LyricLine, positionProvider: ()->Long, baseFg: Color, textStyle: TextStyle, fadeWidth: Float) {
  var layout by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
  val ranges = remember(line.text,line.syllables) { runs(line) }
  val clock by rememberUpdatedState(positionProvider)
  Text(line.text, color=baseFg, style=textStyle, onTextLayout={layout=it}, modifier=Modifier.fillMaxWidth()
    .graphicsLayer { compositingStrategy=CompositingStrategy.Offscreen }
    .drawWithCache {
      val words=layout?.let { l -> ranges.map { Word(it,pieces(it,l)) } }.orEmpty()
      val faded=Color.Black.copy(alpha=UNSUNG_ALPHA)
      onDrawWithContent {
        drawContent()
        val time=clock()
        for ((run,segments,width) in words) {
          if(time>=run.until) continue
          val fraction=((time-run.from).toDouble()/(run.until-run.from).coerceAtLeast(1)).coerceIn(0.0,1.0)
          var remaining=width*fraction
          for ((path,rtl,bounds) in segments) {
            val fill=remaining.coerceIn(0.0,bounds.width.toDouble()).toFloat()
            remaining-=bounds.width
            if(fill>=bounds.width) continue
            clipPath(path) {
              if(fill<=0f) drawRect(faded,blendMode=BlendMode.DstIn)
              else {
                val feather=(bounds.height*fadeWidth.coerceIn(.2f,1.4f)).coerceAtMost(bounds.width)
                val edge=(bounds.width+feather)*fill/bounds.width
                val x=if(rtl) bounds.right-edge else bounds.left+edge-feather
                val colors=if(rtl) listOf(faded,Color.Black) else listOf(Color.Black,faded)
                drawRect(Brush.horizontalGradient(colors,x,x+feather),blendMode=BlendMode.DstIn)
              }
            }
          }
        }
      }
    })
}
