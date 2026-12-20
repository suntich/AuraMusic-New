package com.example

import com.aura.lyrics.model.*
import com.aura.lyrics.parser.LrcParser
import org.junit.Assert.*
import org.junit.Test

class LyricTranslationChoiceTest {
  @Test fun romanOnlyDoesNotBlockChineseOrOverrideTypedPluginTrack() {
    val parsed = LrcParser.parse("[00:01.00]空に\n[00:01.00]sora ni", LyricSourceType.LYRICO_PLUGIN)
    assertFalse(parsed.lines.single().hasTranslationFor("zh"))
    val reading = "[00:01.00]sora ni"
    val only = LrcParser.mergeWithAuxLyrics(parsed, null, reading).lines.single()
    assertNull(only.translation)
    assertEquals("sora ni", only.transliteration)
    val both = LrcParser.mergeWithAuxLyrics(parsed,"[00:01.00]在天空中",reading).lines.single()
    assertTrue(both.hasTranslationFor("zh"))
    assertEquals("在天空中", both.translation)
    assertEquals("sora ni", both.transliteration)
  }
  @Test fun untaggedThirdLineCanBeChinese() {
    val both=LrcParser.parse("[00:01.00]空に\n[00:01.00]sora ni\n[00:01.00]在天空中",LyricSourceType.SIDECAR_LRC).lines.single()
    assertEquals("在天空中",both.translation)
    assertEquals("sora ni",both.transliteration)
  }
}
