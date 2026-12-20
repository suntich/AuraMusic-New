package com.example

import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricSyllable
import com.aura.lyrics.parser.AmllLyricOptimizer
import org.junit.Assert.*
import org.junit.Test

class TimedGlyphTest {
  @Test fun preserveGraphemesAndSourceTimingAcrossWraps() {
    val syllables = listOf(LyricSyllable("cafe",0,240), LyricSyllable("\u0301 ",240,260),
      LyricSyllable("城\uFE00堡",260,610), LyricSyllable("𠀀",610,740))
    val text = syllables.joinToString("") { it.text }
    val units = AmllLyricOptimizer.segmentLyricUnits(LyricLine("a",0,740,text,syllables))
    assertEquals(text, units.joinToString("") { it.text })
    assertEquals("cafe\u0301",units.first().text)
    assertEquals(listOf("城\uFE00","堡"),units.filter { it.startMs == 260L && it.endMs == 610L }.map { it.text })
    assertTrue(units.last().isCjkUnit)
    val rows = AmllLyricOptimizer.dpWrapLyricUnits(units,40f){it.length * 10f}
    assertTrue(rows.size > 1)
    assertTrue(rows.all { row -> row.fullText == row.units.joinToString("") { it.text } })
  }
}
