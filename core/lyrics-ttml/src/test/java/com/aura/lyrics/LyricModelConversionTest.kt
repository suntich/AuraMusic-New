package com.aura.lyrics

import com.aura.lyrics.model.LyricAgent
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricSyllable
import com.aura.lyrics.model.RubyWord
import com.aura.lyrics.model.sanitizeTiming
import com.aura.lyrics.model.withUnifiedLyricModel
import com.aura.lyrics.parser.LrcParser
import com.aura.lyrics.parser.TtmlParser
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Format conversion and malformed-data regressions for the T1.1 unified model. */
class LyricModelConversionTest {
  private fun fixture(name: String): String {
    val fromModule = File("src/test/resources/fixtures/$name")
    val fromRoot = File("core/lyrics-ttml/src/test/resources/fixtures/$name")
    return (if (fromModule.isFile) fromModule else fromRoot).readText()
  }

  @Test fun plainLrcUsesNextStartFallbackAndCanonicalWord() {
    val parsed = LrcParser.parse(fixture("lrc_plain.lrc"))
    assertEquals("LRC", parsed.rawFormat)
    val first = parsed.lines.first()
    assertEquals(1000L, first.startMs)
    assertEquals(3500L, first.endMs)
    assertEquals("First line", first.text)
    assertFalse(first.hasWordTiming)
    assertEquals(1, first.words.size)
    assertEquals("First line", first.words.single().text)
    assertEquals(3500L, first.words.single().endMs)
    assertEquals(9000L, parsed.lines.last().startMs)
  }

  @Test fun yrcWordTimingAndLineBoundsArePreserved() {
    val parsed = LrcParser.parse(fixture("yrc_word.lrc"))
    assertEquals("YRC", parsed.rawFormat)
    val first = parsed.lines.first()
    assertEquals(1000L, first.startMs)
    assertEquals(4000L, first.endMs)
    assertEquals(listOf("你", "好 ", "世界"), first.words.map { it.text })
    assertEquals(listOf(1000L, 1500L, 2200L), first.words.map { it.startMs })
    assertEquals(listOf(1500L, 2200L, 3000L), first.words.map { it.endMs })
    assertTrue(first.hasWordTiming)
    assertTrue(first.words.all { it.endMs <= first.endMs })
  }

  @Test fun elrcKeepsWordMetadataAndDoesNotConfuseRomanizationWithTranslation() {
    val parsed = LrcParser.parse(fixture("elrc_translated.lrc"))
    val first = parsed.lines.first()
    assertEquals("ELRC", parsed.rawFormat)
    assertEquals("Hello world", first.text)
    assertEquals(listOf("Hello ", "world"), first.words.map { it.text })
    assertEquals(1100L, first.words.first().startMs)
    assertEquals(1600L, first.words.first().endMs)
    assertEquals("你好 世界", first.translation)
    assertEquals("hello world", first.transliteration)
  }

  @Test fun ttmlKeepsDuetBackingWordsRubyAndSecondaryTracks() {
    val parsed = TtmlParser.parse(fixture("ttml_word.ttml"))
    assertEquals("TTML", parsed.rawFormat)
    val first = parsed.lines[0]
    assertEquals(LyricAgent.MAIN, first.agent)
    assertEquals("你好", first.text)
    assertEquals("ni", first.words.first().romanText)
    assertEquals("Hello", first.translation)
    assertEquals("ah oh", first.backingText)
    assertEquals(2, first.backingWords.size)
    assertTrue(first.backingWords.all { it.isBackground && it.endMs <= first.endMs })
    val second = parsed.lines[1]
    assertEquals(LyricAgent.DUET_OPPOSITE, second.agent)
    assertTrue(second.words.all { it.isDuet })
    val rubyLine = LyricLine(
      id = "r",
      startMs = 0,
      endMs = 1000,
      text = "月",
      syllables = listOf(LyricSyllable("月", 0, 1000, ruby = listOf(RubyWord("つき", 0, 500)))),
      timedWords = true,
    ).withUnifiedLyricModelLine()
    assertNotNull(rubyLine.words.single().ruby.firstOrNull())
  }

  @Test fun malformedTimingIsReorderedBoundedAndDoesNotDropText() {
    val parsed = com.aura.lyrics.model.ParsedLyrics(
      lines = listOf(
        LyricLine("late", 5000, 3000, "late", listOf(LyricSyllable("late", 5000, 2000))),
        LyricLine("early", 1000, 1000, "early"),
        LyricLine("gap", 2500, 2500, "gap"),
      ),
      sourceType = com.aura.lyrics.model.LyricSourceType.SIDECAR_LRC,
      rawFormat = "LRC",
      rawContent = "",
    ).sanitizeTiming()
    assertEquals(listOf("early", "gap", "late"), parsed.lines.map { it.id })
    assertTrue(parsed.lines.all { it.startMs >= 0 && it.endMs >= it.startMs })
    assertTrue(parsed.lines.flatMap { it.words }.all { it.endMs >= it.startMs })
    assertTrue(parsed.lines.all { it.text.isNotBlank() })
  }

  @Test fun invalidAndOversizedFormatsFailSafely() {
    val bad = TtmlParser.parse("<tt><body><p begin='bad'>x</p></body")
    assertNotNull(bad.parseError)
    val oversized = LrcParser.parse("x".repeat(2_000_001))
    assertTrue(oversized.lines.isEmpty())
    assertNotNull(oversized.parseError)
    assertEquals(0, TtmlParser.parse("").lines.size)
  }

  private fun LyricLine.withUnifiedLyricModelLine(): LyricLine =
    com.aura.lyrics.model.ParsedLyrics(
      listOf(this), com.aura.lyrics.model.LyricSourceType.SIDECAR_LRC, "ELRC", ""
    ).withUnifiedLyricModel().lines.single()
}
