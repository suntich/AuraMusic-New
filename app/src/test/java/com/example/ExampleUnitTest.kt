package com.example

import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.parser.LrcParser
import com.aura.music.data.AiPresetType
import com.aura.music.data.AlbumKeyHelper
import com.aura.music.data.AppLanguage
import com.aura.music.data.AuraSettingsState
import com.aura.music.data.DefaultAiPresets
import com.aura.music.data.PreferredLyricFormat
import com.aura.music.qq.QqAudioQuality
import com.aura.music.qq.QqMusicManager
import com.aura.music.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun albumKeyHelper_normalizesSameAlbumAndArtist() {
    val k1 = AlbumKeyHelper.compute("  Midnights (3am Edition) ", "Taylor Swift")
    val k2 = AlbumKeyHelper.compute("midnights (3am edition)", "taylor swift feat. Lana Del Rey")
    assertEquals(k1, k2)
  }

  @Test
  fun albumKeyHelper_distinguishesDifferentArtistsWithSameAlbumTitle() {
    val k1 = AlbumKeyHelper.compute("Greatest Hits", "Artist One")
    val k2 = AlbumKeyHelper.compute("Greatest Hits", "Artist Two")
    assertNotEquals(k1, k2)
  }

  @Test
  fun lrcParser_parsesNeteaseYrcWordByWordAndMergesAux() {
    val yrc =
      """
      {"t":0,"c":[{"tx":"作词: Test"}]}
      [1200,2400](1200,500,0)夜(1700,700,0)空(2400,1200,0)中
      [4000,1800](4000,900,0)Hello (4900,900,0)World
      """.trimIndent()
    val tlyric =
      """
      [00:01.20]In the night sky
      [00:04.00]你好世界
      """.trimIndent()
    val roma =
      """
      [00:01.20]Ye kong zhong
      """.trimIndent()

    val parsed = LrcParser.parse(yrc, LyricSourceType.LYRICO_PLUGIN)
    assertEquals("YRC", parsed.rawFormat)
    assertEquals(2, parsed.lines.size)
    assertEquals("夜空中", parsed.lines[0].text)
    assertTrue(parsed.lines[0].hasWordTiming)
    assertEquals(3, parsed.lines[0].syllables.size)
    assertEquals(1700L, parsed.lines[0].syllables[1].startMs)
    assertEquals(2400L, parsed.lines[0].syllables[1].endMs)

    val merged = LrcParser.mergeWithAuxLyrics(parsed, tlyric, roma)
    assertEquals("In the night sky", merged.lines[0].translation)
    assertEquals("Ye kong zhong", merged.lines[0].transliteration)
    assertEquals("你好世界", merged.lines[1].translation)
  }

  @Test
  fun defaultSettings_preferTtmlAndIncludeFourAiPresets() {
    val defaults = AuraSettingsState()
    assertEquals(PreferredLyricFormat.TTML, defaults.lyricoPreferredFormat)
    assertEquals("ttml", defaults.lyricoPreferredFormat.formatKey)
    assertEquals(AppLanguage.ZH_CN, defaults.appLanguage)

    val presets = DefaultAiPresets.createDefaultProfiles()
    val types = presets.map { it.presetType }.toSet()
    assertTrue(AiPresetType.OPENAI in types)
    assertTrue(AiPresetType.CLAUDE in types)
    assertTrue(AiPresetType.GEMINI in types)
    assertTrue(AiPresetType.DEEPSEEK in types)
  }

  @Test
  fun i18n_providesDistinctTranslationsForZhEnJa() {
    val zh = stringsFor(AppLanguage.ZH_CN)
    val en = stringsFor(AppLanguage.EN)
    val ja = stringsFor(AppLanguage.JA)

    assertEquals("首页", zh.navHome)
    assertEquals("Home", en.navHome)
    assertEquals("ホーム", ja.navHome)
    assertTrue(zh.aiSettingsTitle.isNotBlank() && en.aiSettingsTitle.isNotBlank() && ja.aiSettingsTitle.isNotBlank())
    assertTrue(zh.moreOptionsTitle.isNotBlank() && en.moreOptionsTitle.isNotBlank() && ja.moreOptionsTitle.isNotBlank())
    assertTrue(zh.qqManageBtn.isNotBlank() && en.qqManageBtn.isNotBlank() && ja.qqManageBtn.isNotBlank())
    assertTrue(zh.qqWebLoginBtn.isNotBlank() && en.qqWebLoginBtn.isNotBlank() && ja.qqWebLoginBtn.isNotBlank())
  }

  @Test
  fun qqMusicManager_computesPtqrtokenAndQualityFallback() {
    val token = QqMusicManager.calculatePtqrtoken("test_qrsig_123")
    assertTrue(token > 0L)
    assertEquals(token, QqMusicManager.calculatePtqrtoken("test_qrsig_123"))

    val gtk = QqMusicManager.calculateGtk("@abc123XYZ")
    assertTrue(gtk > 0L)
    assertEquals("12345678", QqMusicManager.normalizeUin("o0012345678"))

    val hiresChain = QqMusicManager.qualityFallbackChain(QqAudioQuality.HIRES)
    assertEquals(
      listOf(QqAudioQuality.HIRES, QqAudioQuality.SQ_FLAC, QqAudioQuality.HQ_320, QqAudioQuality.STANDARD_128),
      hiresChain,
    )
    val sqChain = QqMusicManager.qualityFallbackChain(QqAudioQuality.SQ_FLAC)
    assertEquals(
      listOf(QqAudioQuality.SQ_FLAC, QqAudioQuality.HQ_320, QqAudioQuality.STANDARD_128),
      sqChain,
    )
  }
}
