package com.example

import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.parser.LrcParser
import com.aura.lyrics.parser.TtmlParser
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
import org.junit.Assert.assertFalse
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

    assertEquals("主页", zh.navHome)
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

  @Test
  fun qqMusicManager_buildsCommVkeyPayloadRejectsEncryptedAndPrefersHttps() {
    val session =
      com.aura.music.qq.QqSessionState(
        uin = "1008611",
        qmKeyst = "Q_H_L_test_keyst",
        cookie = "uin=o1008611",
      )
    val payload = QqMusicManager.buildVkeyRequestPayload("001abc", "F000001abc.flac", session)
    assertTrue(payload.containsKey("comm"))
    assertEquals("music.vkey.GetEVkey", payload["req_0"]?.toString()?.let { if (it.contains("GetEVkey")) "music.vkey.GetEVkey" else "" })
    assertTrue(payload["comm"].toString().contains("Q_H_L_test_keyst"))

    assertEquals(true, QqMusicManager.isEncryptedQqStreamUrl("M500001abc.mflac?guid=1"))
    assertEquals(true, QqMusicManager.isEncryptedQqStreamUrl("O600001abc.mgg"))
    assertEquals(false, QqMusicManager.isEncryptedQqStreamUrl("M500001abc.mp3?vkey=xyz"))

    val urls = QqMusicManager.buildCandidateStreamUrls("M500001abc.mp3?vkey=1", listOf("http://ws.stream.qqmusic.qq.com/"))
    assertTrue(urls.first().startsWith("https://"))
  }

  @Test
  fun lyricoManifestParser_supportsUpstreamFieldsLabelHintVersionAndFormats() {
    val raw =
      """
      {
        "id": "org.example.lyrico",
        "label": "Example Upstream Plugin",
        "version": "2.1.0",
        "hint": "Upstream plugin manifest",
        "formats": ["ttml", "qrc", "lrc"],
        "fields": [
          { "key": "mirror", "label": "Mirror Base", "type": "string", "default": "https://example.com", "hint": "Custom base URL" }
        ]
      }
      """.trimIndent()
    val parsed = com.aura.plugin.LyricoPluginManager.parseManifestJson(raw)
    assertEquals("org.example.lyrico", parsed.id)
    assertEquals("Example Upstream Plugin", parsed.name)
    assertEquals("2.1.0", parsed.versionName)
    assertEquals("Upstream plugin manifest", parsed.description)
    assertEquals(listOf("ttml", "qrc", "lrc"), parsed.supportedFormats)
    assertEquals(1, parsed.configSchema.size)
    assertEquals("Mirror Base", parsed.configSchema[0].name)
    assertEquals("https://example.com", parsed.configSchema[0].defaultValue)
    assertEquals("Custom base URL", parsed.configSchema[0].description)
  }

  @Test
  fun audioEqAndQuality_exposeExpectedPresetsAndModes() {
    assertEquals(4, com.aura.audio.AudioEqPreset.entries.size)
    assertEquals(3, com.aura.audio.PlaybackAudioQuality.entries.size)
  }

  @Test
  fun ttmlParser_preservesEnglishWordSpacesEntitiesAndBackingVocals() {
    val ttml =
      """
      <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
        <body>
          <div>
            <p begin="00:01.000" end="00:04.500">
              <span begin="00:01.000" end="00:01.600">Don&apos;t</span>
              <span begin="00:01.650" end="00:02.200">stop</span>
              <span begin="00:02.250" end="00:03.000">the &quot;music&quot;</span>
              <span ttm:role="x-bg">
                <span begin="00:03.100" end="00:03.600">(keep</span>
                <span begin="00:03.650" end="00:04.200">going)</span>
              </span>
            </p>
            <p begin="00:05.000" end="00:07.500"><span begin="00:05.000" end="00:05.500">All</span> <span begin="00:05.600" end="00:06.100">night</span> <span begin="00:06.200" end="00:07.000">long &amp; bright</span></p>
          </div>
        </body>
      </tt>
      """.trimIndent()

    val parsed = TtmlParser.parse(ttml, LyricSourceType.LYRICO_PLUGIN)
    assertEquals(2, parsed.lines.size)
    assertEquals("Don't stop the \"music\"", parsed.lines[0].text)
    assertEquals(3, parsed.lines[0].syllables.size)
    assertEquals("Don't ", parsed.lines[0].syllables[0].text)
    assertEquals("stop ", parsed.lines[0].syllables[1].text)
    assertEquals("(keep going)", parsed.lines[0].backingText)
    assertEquals(2, parsed.lines[0].backingVocals.size)
    assertEquals("All night long & bright", parsed.lines[1].text)
    assertEquals("All ", parsed.lines[1].syllables[0].text)
  }

  @Test
  fun lrcParser_decodesHtmlEntitiesInStandardAndWordLyrics() {
    val lrc =
      """
      [00:01.50]I&apos;m &quot;dancing&quot; &amp; singing
      [00:05.00]<00:05.00>You&#39;re <00:05.50>here
      """.trimIndent()

    val parsed = LrcParser.parse(lrc, LyricSourceType.EMBEDDED_TAG)
    assertEquals(2, parsed.lines.size)
    assertEquals("I'm \"dancing\" & singing", parsed.lines[0].text)
    assertEquals("You're here", parsed.lines[1].text)
    assertEquals("You're ", parsed.lines[1].syllables[0].text)
  }

  @Test
  fun ttmlParser_preservesSpacesWithCurlyApostrophesQuotesAndEmptySpans() {
    val ttml =
      """
      <tt xmlns="http://www.w3.org/ns/ttml">
        <body>
          <div>
            <p begin="00:02.000" end="00:06.000">
              <span begin="00:02.000" end="00:02.500">I’m</span>
              <span begin="00:02.500" end="00:03.200">still</span>
              <span begin="00:03.200" end="00:03.250"></span>
              <span begin="00:03.300" end="00:04.100">“awake”</span>
            </p>
          </div>
        </body>
      </tt>
      """.trimIndent()

    val parsed = TtmlParser.parse(ttml, LyricSourceType.SIDECAR_TTML)
    assertEquals(1, parsed.lines.size)
    assertEquals("I’m still “awake”", parsed.lines[0].text)
    assertTrue(parsed.lines[0].syllables.none { it.text.isEmpty() })
  }

  @Test
  fun findActiveLyricIndex_handlesIntroMiddleExactAndEndWithBinarySearch() {
    val emptyIdx = com.aura.lyrics.ui.findActiveLyricIndex(emptyList(), 5_000L)
    assertEquals(-1, emptyIdx)

    val lines =
      (0 until 30).map { i ->
        val start = 3_000L + i * 4_000L
        com.aura.lyrics.model.LyricLine(
          id = "line_$i",
          startMs = start,
          endMs = start + 3_500L,
          text = "Lyric line #$i",
        )
      }

    // Before ≥2.4s intro first line -> -1 so intro breathing dots show
    assertEquals(-1, com.aura.lyrics.ui.findActiveLyricIndex(lines, 1_500L))
    // Exact boundary at first line
    assertEquals(0, com.aura.lyrics.ui.findActiveLyricIndex(lines, 3_000L))
    // Middle of line 10 (3000 + 40000 = 43000..47000)
    assertEquals(10, com.aura.lyrics.ui.findActiveLyricIndex(lines, 44_250L))
    // Past last line
    assertEquals(29, com.aura.lyrics.ui.findActiveLyricIndex(lines, 999_000L))
  }

  @Test
  fun computeQuantizedBlurTier_clampsToDiscreteTiersAndSkipsBeyondSixLines() {
    assertEquals(0, com.aura.lyrics.ui.computeQuantizedBlurTier(distance = 0, isActive = true, blurSuppressed = false, maxBlurDp = 8f))
    assertEquals(0, com.aura.lyrics.ui.computeQuantizedBlurTier(distance = 2, isActive = false, blurSuppressed = true, maxBlurDp = 8f))
    assertEquals(1, com.aura.lyrics.ui.computeQuantizedBlurTier(distance = 1, isActive = false, blurSuppressed = false, maxBlurDp = 8f))
    assertEquals(2, com.aura.lyrics.ui.computeQuantizedBlurTier(distance = 2, isActive = false, blurSuppressed = false, maxBlurDp = 8f))
    assertEquals(3, com.aura.lyrics.ui.computeQuantizedBlurTier(distance = 3, isActive = false, blurSuppressed = false, maxBlurDp = 8f))
    assertEquals(3, com.aura.lyrics.ui.computeQuantizedBlurTier(distance = 4, isActive = false, blurSuppressed = false, maxBlurDp = 8f))
    assertEquals(4, com.aura.lyrics.ui.computeQuantizedBlurTier(distance = 5, isActive = false, blurSuppressed = false, maxBlurDp = 8f))
    assertEquals(4, com.aura.lyrics.ui.computeQuantizedBlurTier(distance = 6, isActive = false, blurSuppressed = false, maxBlurDp = 8f))
    // Beyond ±6 lines: GPU blur disabled (tier 0)
    assertEquals(0, com.aura.lyrics.ui.computeQuantizedBlurTier(distance = 7, isActive = false, blurSuppressed = false, maxBlurDp = 8f))
    // Respects lower user maxBlurDp
    assertEquals(1, com.aura.lyrics.ui.computeQuantizedBlurTier(distance = 6, isActive = false, blurSuppressed = false, maxBlurDp = 2f))
  }

  @Test
  fun lyricoPluginManager_parsesMultiFileZipManifestV5WithI18nAndOrderedLibScripts() {
    val baos = java.io.ByteArrayOutputStream()
    java.util.zip.ZipOutputStream(baos).use { zos ->
      fun put(path: String, text: String) {
        zos.putNextEntry(java.util.zip.ZipEntry(path))
        zos.write(text.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
      }
      put(
        "netease/manifest.json",
        """
        {
          "id": "com.neteasecloudmusic.source",
          "name": "@plugin.name",
          "versionCode": 10,
          "versionName": "0.5.0",
          "author": "Replica0110",
          "description": "@plugin.description",
          "apiVersion": 5,
          "minHostApiVersion": 4,
          "includeDirs": ["lib"],
          "entry": "source.js",
          "capabilities": ["searchSongs", "getLyrics", "searchCovers"],
          "configFields": [
            {
              "key": "comment_content",
              "title": "@config.comment_content.title",
              "summary": "@config.comment_content.summary",
              "type": "dropdown",
              "defaultValue": "alias",
              "options": [
                { "value": "none", "label": "@config.comment_content.option.none" },
                { "value": "alias", "label": "@config.comment_content.option.alias" }
              ]
            }
          ],
          "i18n": {
            "defaultLocale": "en",
            "resources": {
              "en": "locales/en.json",
              "zh-Hans": "locales/zh-Hans.json"
            }
          }
        }
        """.trimIndent(),
      )
      put(
        "netease/locales/en.json",
        """{"plugin.name":"NetEase","plugin.description":"EN desc","config.comment_content.title":"Comment","config.comment_content.summary":"Summary","config.comment_content.option.none":"None","config.comment_content.option.alias":"Alias"}""",
      )
      put(
        "netease/locales/zh-Hans.json",
        """{"plugin.name":"网易云音乐","plugin.description":"网易云搜索源插件","config.comment_content.title":"注释写入内容","config.comment_content.summary":"控制注释","config.comment_content.option.none":"不写入","config.comment_content.option.alias":"歌曲别名"}""",
      )
      put("netease/lib/02_lrc.js", "function helperTwo() { return 2; }")
      put("netease/lib/01_http.js", "function helperOne() { return 1; }")
      put("netease/source.js", "function searchSongs(req) { return []; }")
    }

    val pkg = com.aura.plugin.LyricoPluginManager.parsePluginPackageBytes(baos.toByteArray(), "netease")
    assertEquals("com.neteasecloudmusic.source", pkg.manifest.id)
    assertEquals("网易云音乐", pkg.manifest.name)
    assertTrue(pkg.manifest.supportsLyricsSearch())
    assertTrue(pkg.manifest.supportsCoverSearch())
    assertEquals(listOf("lib/01_http.js", "lib/02_lrc.js", "source.js"), pkg.scriptParts.map { it.path })
    assertEquals(1, pkg.manifest.configSchema.size)
    assertEquals("注释写入内容", pkg.manifest.configSchema[0].name)
    assertEquals("select", pkg.manifest.configSchema[0].type)
    assertEquals("歌曲别名", pkg.manifest.configSchema[0].optionLabels["alias"])
  }

  @Test
  fun lyricoPluginManager_convertsStructuredCompactWordLinesIntoTtmlWithAuxTranslations() {
    val apiV5Payload =
      """
      [
        {
          "type": "structured",
          "tags": { "ti": "Test", "ar": "Artist", "al": "Album", "date": "2024-01-01" },
          "original": [
            [1000, 3500, [[1000, 1500, "Hello "], [1500, 3500, "world"]]],
            [4000, 6200, [[4000, 6200, "Second line"]]]
          ],
          "translated": [
            [1000, 3500, "你好世界"],
            [4000, 6200, "第二行"]
          ],
          "romanization": [
            [1000, 3500, "ni hao shi jie"]
          ]
        }
      ]
      """.trimIndent()

    val res = com.aura.plugin.LyricoPluginManager.parseLyricsPayload(apiV5Payload, "ttml").getOrThrow()!!
    assertTrue(!res.ttml.isNullOrBlank())
    val parsed = TtmlParser.parse(res.ttml!!, LyricSourceType.LYRICO_PLUGIN)
    assertEquals(2, parsed.lines.size)
    assertEquals("Hello world", parsed.lines[0].text)
    assertEquals(2, parsed.lines[0].syllables.size)
    assertEquals("你好世界", parsed.lines[0].translation)
    assertEquals("ni hao shi jie", parsed.lines[0].transliteration)
    assertEquals("第二行", parsed.lines[1].translation)
  }

  @Test fun camelotReadsFullAndEnharmonicKeysWithoutInventingCompatibility() {
    val wheel=com.aura.automix.CamelotWheel
    assertEquals("8B",wheel.normalizeKeyTag("C major"));assertEquals("8A",wheel.normalizeKeyTag("A minor"))
    assertEquals("8A",wheel.normalizeKeyTag("Am"));assertEquals("11B",wheel.normalizeKeyTag("AM"))
    assertEquals(wheel.normalizeKeyTag("C# min"),wheel.normalizeKeyTag("D♭ minor"))
    assertFalse(wheel.isHarmonicCompatible("?","8B"));assertFalse(wheel.isHarmonicCompatible("13A","13A"))
  }

  @Test
  fun autoMixPlanner_executesThreeTierFallbackChainWithClearDowngradeReasons() {
    fun track(id: String, album: String = "Album_$id") =
      com.aura.audio.PlayableTrack(
        id = id,
        uriString = "file:///music/$id.flac",
        title = "Track $id",
        artist = "Artist",
        album = album,
        durationMs = 210_000L,
      )

    fun features(
      id: String,
      bpm: Double,
      key: String = "8A",
      beatCount: Int = 32,
      reliable: Boolean = true,
      introCueMs: Long = 2_000L,
      vocalStartsAt0: Boolean = false,
    ): com.aura.automix.TrackAudioFeatures {
      val period = if (bpm > 0.0) (60_000.0 / bpm).toLong() else 500L
      val beats = (0 until beatCount).map { idx -> idx * period }
      val downbeats = beats.indices.filter { it % 4 == 0 }
      return com.aura.automix.TrackAudioFeatures(
        trackId = id,
        bpm = bpm,
        camelotKey = key,
        beatTimestampsMs = beats,
        downbeatIndices = downbeats,
        introCueMs = introCueMs,
        outroCueMs = 195_000L,
        vocalIntervals = if (vocalStartsAt0) listOf(com.aura.automix.VocalInterval(500L, 12_000L)) else emptyList(),
        avgEnergy = 0.7f,
        confidence=if(reliable) .9 else 0.0, tailConfidence=if(reliable) .85 else 0.0, tailBpm=bpm,
        tailBeats=beats.map { 194_000L+it },tailDownbeats=downbeats.map { 194_000L+beats[it] },
        hasReliableBpm = reliable,
      )
    }

    // Tier 1: Phrase-aligned beat-matched mix (124 BPM vs 126 BPM, valid beat grids)
    val tier1 =
      com.aura.audio.AutoMixPlanner.plan(
        curTrack = track("A"),
        nextTrack = track("B"),
        featA = features("A", 124.0, "8A"),
        featB = features("B", 126.0, "9A", introCueMs = 2_000L),
        transitionMode = com.aura.audio.TransitionMode.AUTO_MIX,
        crossfadeSeconds = 6,
        protectSameAlbumGapless = true,
        remainingMs = 11_000L,
      )
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.PHRASE_BEAT_MATCH, tier1.strategy)
    assertEquals(null, tier1.downgradeReason)
    assertTrue(tier1.tempoRatio in 0.96f..1.04f)

    // Tier 2: Filtered fade-out (moderate BPM diff ~10%, 118 vs 130 BPM)
    val tier2 =
      com.aura.audio.AutoMixPlanner.plan(
        curTrack = track("A"),
        nextTrack = track("C"),
        featA = features("A", 118.0, "8A"),
        featB = features("C", 130.0, "8A"),
        transitionMode = com.aura.audio.TransitionMode.AUTO_MIX,
        crossfadeSeconds = 6,
        protectSameAlbumGapless = true,
        remainingMs = 9_000L,
      )
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.FILTERED_FADE, tier2.strategy)
    assertTrue(tier2.downgradeReason != null && tier2.tempoRatio == 1f)

    // Large delta with usable grids stays on assisted/no stretch.
    val tier3 =
      com.aura.audio.AutoMixPlanner.plan(
        curTrack = track("A"),
        nextTrack = track("D"),
        featA = features("A", 90.0, "8A"),
        featB = features("D", 140.0, "3B"),
        transitionMode = com.aura.audio.TransitionMode.AUTO_MIX,
        crossfadeSeconds = 6,
        protectSameAlbumGapless = true,
        remainingMs = 8_000L,
      )
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.FILTERED_FADE, tier3.strategy)
    assertTrue(tier3.downgradeReason != null && tier3.tempoRatio == 1f)

    // No measured grids -> equal-power fade.
    val tier4 =
      com.aura.audio.AutoMixPlanner.plan(
        curTrack = track("A"),
        nextTrack = track("E"),
        featA = features("A", 0.0, reliable = false, beatCount = 0),
        featB = null,
        transitionMode = com.aura.audio.TransitionMode.AUTO_MIX,
        crossfadeSeconds = 6,
        protectSameAlbumGapless = true,
        remainingMs = 8_000L,
      )
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.SHORT_CROSSFADE, tier4.strategy)
    assertTrue(tier4.downgradeReason != null && tier4.durationMs in 3000L..8000L)

    fun plan(a:Double,b:Double,remaining:Long=8000) = com.aura.audio.AutoMixPlanner.plan(track("A"),track("B"),features("A",a),features("B",b),com.aura.audio.TransitionMode.AUTO_MIX,6,false,remaining)
    assertEquals(1f,plan(80.0,160.0).tempoRatio,0.001f)
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.PHRASE_BEAT_MATCH,plan(104.0,100.0).strategy)
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.FILTERED_FADE,plan(104.1,100.0).strategy)
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.FILTERED_FADE,plan(120.0,120.0,180).strategy)
    assertTrue(plan(120.0,120.0,180).durationMs in 0..180L)
    fun evidence(a:com.aura.automix.TrackAudioFeatures?,b:com.aura.automix.TrackAudioFeatures?,power:Boolean=false) =
      com.aura.audio.AutoMixPlanner.plan(track("A"),track("B"),a,b,com.aura.audio.TransitionMode.AUTO_MIX,6,false,9000,economy=power)
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.FILTERED_FADE,evidence(null,features("B",100.0)).strategy)
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.FILTERED_FADE,evidence(features("A",100.0),null).strategy)
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.SHORT_CROSSFADE,evidence(features("A",100.0),features("B",100.0),true).strategy)
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.SHORT_CROSSFADE,evidence(null,features("B",100.0).copy(confidence=Double.NaN)).strategy)
    // Same-album gapless protection
    val albumGapless =
      com.aura.audio.AutoMixPlanner.plan(
        curTrack = track("A", album = "Midnights"),
        nextTrack = track("B", album = "Midnights"),
        featA = features("A", 124.0),
        featB = features("B", 124.0),
        transitionMode = com.aura.audio.TransitionMode.AUTO_MIX,
        crossfadeSeconds = 6,
        protectSameAlbumGapless = true,
        remainingMs = 8_000L,
      )
    assertEquals(com.aura.audio.AutoMixTransitionStrategy.GAPLESS, albumGapless.strategy)
  }

  @Test
  fun stressTest_thirtyMinutePlaybackAndTwoHundredTrackSkipsRemainsBoundedAndCrashFree() {
    val lines =
      (0 until 60).map { idx ->
        val s = 2_000L + idx * 3_000L
        com.aura.lyrics.model.LyricLine(
          id = "stress_$idx",
          startMs = s,
          endMs = s + 2_600L,
          text = "Line $idx across 30 min simulation",
        )
      }

    // 1) Simulate 30 minutes (1,800,000ms) at 50ms ticks across looping lyrics + blur tiers + AutoMix decisions
    var posMs = 0L
    while (posMs <= 1_800_000L) {
      val localPos = posMs % 200_000L
      val activeIdx = com.aura.lyrics.ui.findActiveLyricIndex(lines, localPos)
      assertTrue(activeIdx in -1 until lines.size)
      for (dist in 0..10) {
        val tier = com.aura.lyrics.ui.computeQuantizedBlurTier(distance = dist, isActive = dist == 0, blurSuppressed = false, maxBlurDp = 8f)
        assertTrue(tier in 0..4)
      }
      posMs += 50L
    }

    // 2) Simulate 200x rapid track skips with AutoMixPlanner + StereoBiquadFilter DSP
    val biquad = com.aura.audio.StereoBiquadFilter(channels = 2)
    biquad.configure(com.aura.audio.BiquadMode.HIGH_PASS, 48_000, 250.0)
    for (i in 0 until 200) {
      val bpmA = 80.0 + (i % 70)
      val bpmB = 82.0 + ((i * 7) % 65)
      val fA =
        com.aura.automix.TrackAudioFeatures(
          trackId = "t_$i",
          bpm = bpmA,
          camelotKey = "8A",
          beatTimestampsMs = listOf(0L, 500L, 1000L, 1500L, 2000L),
          downbeatIndices = listOf(0, 4),
          introCueMs = 1_000L,
          outroCueMs = 180_000L,
          vocalIntervals = emptyList(),
          avgEnergy = 0.6f,
          hasReliableBpm = i % 10 != 0,
        )
      val plan =
        com.aura.audio.AutoMixPlanner.plan(
          curTrack = com.aura.audio.PlayableTrack("t_$i", "file:///$i.flac", "T$i", "A", "Alb$i", durationMs = 200_000L),
          nextTrack = com.aura.audio.PlayableTrack("t_${i + 1}", "file:///${i + 1}.flac", "T${i + 1}", "B", "Alb${i + 1}", durationMs = 200_000L),
          featA = fA,
          featB = fA.copy(trackId = "t_${i + 1}", bpm = bpmB, hasReliableBpm = i % 7 != 0),
          transitionMode = com.aura.audio.TransitionMode.AUTO_MIX,
          crossfadeSeconds = 6,
          protectSameAlbumGapless = true,
          remainingMs = 8_000L,
        )
      assertTrue(plan.durationMs >= 0L)
      assertTrue(plan.tempoRatio in 0.82f..1.22f)
      val outSample = biquad.processSample(0, kotlin.math.sin(i * 0.25).toFloat())
      assertTrue(!outSample.isNaN() && !outSample.isInfinite())
    }
  }

  @Test
  fun trackDedupHelper_deduplicatesWithinThreeSecondsAndSeparatesSources() {
    val local =
      com.aura.music.data.TrackEntity(
        id = "loc_1",
        uriString = "content://media/external/audio/media/1",
        folderTreeUri = null,
        title = "Cruel Summer (Live)",
        artist = "Taylor Swift",
        splitArtistsPipe = "|Taylor Swift|",
        album = "Lover",
        genre = "Pop",
        trackNumber = 1,
        year = 2019,
        isrc = "",
        durationMs = 178_000L,
        bitrateKbps = 900,
        sampleRateHz = 44100,
        channels = 2,
        bitDepth = 16,
        codecName = "FLAC",
        bpm = null,
        initialKey = null,
        replayGainDb = null,
        embeddedLyrics = null,
        coverPath = null,
        sourceType = com.aura.music.data.TrackSourceType.LOCAL,
      )
    val onlineMatch =
      local.copy(
        id = "qq_1",
        uriString = "qqmusic://song/001abc",
        title = "Cruel Summer",
        artist = "Taylor Swift feat. Someone",
        durationMs = 179_800L, // 1.8s diff <= 3000ms
        sourceType = com.aura.music.data.TrackSourceType.ONLINE,
        sourcePluginId = "qq_music",
        remoteId = "001abc",
      )
    val onlineDifferentDur =
      onlineMatch.copy(
        id = "qq_2",
        durationMs = 205_000L, // > 3000ms diff
      )

    val allDedup =
      com.aura.music.data.TrackDedupHelper.filterAndSort(
        tracks = listOf(local, onlineMatch, onlineDifferentDur),
        sourceTab = com.aura.music.data.LibrarySourceTab.ALL,
        sortOption = com.aura.music.data.LibrarySortOption.TITLE_ASC,
      )
    assertEquals(2, allDedup.size)
    val merged = allDedup.first { it.track.id == "loc_1" }
    assertTrue(merged.hasLocal && merged.hasOnline)
    val second = allDedup.first { it.track.id == "qq_2" }
    assertTrue(!second.hasLocal && second.hasOnline)

    val localOnly =
      com.aura.music.data.TrackDedupHelper.filterAndSort(
        tracks = listOf(local, onlineMatch, onlineDifferentDur),
        sourceTab = com.aura.music.data.LibrarySourceTab.LOCAL,
        sortOption = com.aura.music.data.LibrarySortOption.ARTIST_ASC,
      )
    assertEquals(1, localOnly.size)
    assertEquals("loc_1", localOnly[0].track.id)

    val onlineOnly =
      com.aura.music.data.TrackDedupHelper.filterAndSort(
        tracks = listOf(local, onlineMatch, onlineDifferentDur),
        sourceTab = com.aura.music.data.LibrarySourceTab.ONLINE,
        sortOption = com.aura.music.data.LibrarySortOption.DURATION_ASC,
      )
    assertEquals(2, onlineOnly.size)
    assertEquals('C', com.aura.music.data.TrackDedupHelper.indexInitialFor("Cruel Summer"))
    assertEquals('#', com.aura.music.data.TrackDedupHelper.indexInitialFor("晴天"))
  }

  @Test
  fun amllLyricOptimizer_andAnimationQualityResolver_enforceBoundsAndBalanceRows() {
    val lines =
      listOf(
        com.aura.lyrics.model.LyricLine(
          id = "l1",
          startMs = 2_000L,
          endMs = 5_000L,
          text = "Hello   world",
          syllables =
            listOf(
              com.aura.lyrics.model.LyricSyllable("Hello   ", 2_000L, 3_500L),
              com.aura.lyrics.model.LyricSyllable("world", 3_500L, 5_000L),
            ),
        ),
        com.aura.lyrics.model.LyricLine(
          id = "l2",
          startMs = 4_950L, // minor 50ms overlap
          endMs = 8_000L,
          text = "Second English line with plenty of words to wrap nicely across two balanced rows",
          syllables =
            listOf(
              com.aura.lyrics.model.LyricSyllable("Second English ", 4_950L, 6_000L),
              com.aura.lyrics.model.LyricSyllable("line with plenty of words ", 6_000L, 7_000L),
              com.aura.lyrics.model.LyricSyllable("to wrap nicely across two balanced rows", 7_000L, 8_000L),
            ),
        ),
      )
    val optimized = com.aura.lyrics.parser.AmllLyricOptimizer.optimizeLyricLines(lines, maxAdvanceMs = 450L)
    assertEquals(2, optimized.size)
    assertEquals("Hello world", optimized[0].text)
    assertTrue(optimized[0].endMs <= optimized[1].startMs)

    val units = com.aura.lyrics.parser.AmllLyricOptimizer.segmentLyricUnits(optimized[1])
    val wrapped =
      com.aura.lyrics.parser.AmllLyricOptimizer.dpWrapLyricUnits(units, maxWidthPx = 220f) { text ->
        text.length * 10f
      }
    assertTrue(wrapped.size >= 2)
    assertTrue(wrapped.all { it.fullText.isNotEmpty() })

    val autoSave =
      com.aura.music.data.AnimationQualityResolver.resolve(
        tier = com.aura.music.data.AnimationQualityTier.AUTO,
        isPowerSaveMode = true,
        isLowRamDevice = false,
        sdkInt = 35,
      )
    assertEquals(true, autoSave.staticGradientFallbackOnly)
    assertEquals(false, autoSave.enableDepthBlur)

    val highS =
      com.aura.music.data.AnimationQualityResolver.resolve(
        tier = com.aura.music.data.AnimationQualityTier.HIGH,
        isPowerSaveMode = false,
        isLowRamDevice = false,
        sdkInt = 33,
      )
    assertEquals(60, highS.targetFps)
    assertEquals(true, highS.enableDepthBlur)
  }

  @Test
  fun trackMatchScorer_scoresTitleArtistAndDurationTolerance() {
    val highCand =
      com.aura.music.comments.SongMatchCandidate(
        source = com.aura.music.comments.CommentSource.NETEASE,
        remoteId = "186016",
        title = "晴天 (Live)",
        artist = "周杰伦",
        album = "叶惠美",
        durationMs = 269_500L,
      )
    val highScore = com.aura.music.comments.TrackMatchScorer.scoreCandidate("晴天", "周杰伦", 269_000L, highCand)
    assertTrue(highScore >= com.aura.music.comments.TrackMatchScorer.HIGH_CONFIDENCE_THRESHOLD)
    assertEquals(com.aura.music.comments.MatchConfidence.HIGH, com.aura.music.comments.TrackMatchScorer.classifyConfidence(highScore))

    val lowCand =
      com.aura.music.comments.SongMatchCandidate(
        source = com.aura.music.comments.CommentSource.NETEASE,
        remoteId = "999",
        title = "Completely Different Song",
        artist = "Other Singer",
        album = "Unknown",
        durationMs = 120_000L,
      )
    val lowScore = com.aura.music.comments.TrackMatchScorer.scoreCandidate("晴天", "周杰伦", 269_000L, lowCand)
    assertEquals(com.aura.music.comments.MatchConfidence.UNCERTAIN, com.aura.music.comments.TrackMatchScorer.classifyConfidence(lowScore))
    assertEquals(com.aura.music.comments.MatchConfidence.HIGH, com.aura.music.comments.TrackMatchScorer.classifyConfidence(lowScore, isManualOverride = true))
  }

  @Test
  fun commentProviders_parseNeteaseAndQqSearchCommentsAndReplies() {
    val neSearch =
      """{"code":200,"result":{"songs":[{"id":186016,"name":"晴天","ar":[{"name":"周杰伦"}],"al":{"name":"叶惠美"},"dt":269000}]}}"""
    val neCands = com.aura.music.comments.NeteaseCommentProvider.parseSearchJson(neSearch)
    assertEquals(1, neCands.size)
    assertEquals("186016", neCands[0].remoteId)
    assertEquals("周杰伦", neCands[0].artist)

    val neCommentsJson =
      """
      {
        "code":200,
        "total":120,
        "more":true,
        "hotComments":[
          {"commentId":"c1","content":"好听哭了","time":1700000000000,"likedCount":520,"user":{"nickname":"听众A","avatarUrl":"http://p1.music.126.net/a.jpg"},"ipLocation":{"location":"上海"},"replyCount":3,"beReplied":[{"beRepliedCommentId":"r1","content":"同感","user":{"nickname":"听众B"}}]}
        ],
        "comments":[]
      }
      """.trimIndent()
    val nePayload =
      com.aura.music.comments.NeteaseCommentProvider.parseCommentsJson(
        rawJson = neCommentsJson,
        sort = com.aura.music.comments.CommentSort.HOT,
        page = 1,
        pageSize = 20,
      )
    assertEquals(1, nePayload.items.size)
    assertEquals(120, nePayload.totalCount)
    assertEquals(true, nePayload.hasMore)
    assertEquals("https://p1.music.126.net/a.jpg", nePayload.items[0].authorAvatarUrl)
    assertEquals("上海", nePayload.items[0].ipLocation)

    val neReplies =
      com.aura.music.comments.NeteaseCommentProvider.parseRepliesJson(
        """{"code":200,"data":{"comments":[{"commentId":"r2","content":"楼中楼回复","time":1700000001000,"likedCount":9,"user":{"nickname":"楼友"}}]}}""",
      )
    assertEquals(1, neReplies.size)
    assertEquals("楼中楼回复", neReplies[0].content)

    val qqSearch =
      """{"req_1":{"data":{"body":{"song":{"list":[{"mid":"001mid","id":"10203","title":"夜曲","singer":[{"name":"周杰伦"}],"album":{"name":"十一月的萧邦"},"interval":226}]}}}}}"""
    val qqCands = com.aura.music.comments.QQCommentProvider.parseSearchJson(qqSearch)
    assertEquals(1, qqCands.size)
    assertEquals("001mid", qqCands[0].remoteId)
    assertEquals("10203", qqCands[0].secondaryId)

    val qqCommentsJson =
      """{"code":0,"hot_comment":{"commenttotal":50,"commentlist":[{"commentid":"qc1","rootcommentcontent":"前奏响起就回来了","time":1700000000,"praisenum":300,"nick":"Q友","avatarurl":"http://y.qq.com/a.jpg"}]}}"""
    val qqPayload =
      com.aura.music.comments.QQCommentProvider.parseCommentsJson(
        rawJson = qqCommentsJson,
        sort = com.aura.music.comments.CommentSort.HOT,
        page = 1,
        pageSize = 20,
      )
    assertEquals(1, qqPayload.items.size)
    assertEquals(true, qqPayload.hasMore)
    assertEquals(1700000000000L, qqPayload.items[0].timeMs)
  }

  @Test
  fun commentDebugLog_andAiChatParsersAndContextBuilder_enforcePrivacyAndLimits() {
    val rawSecret = "Cookie: MUSIC_U=super_secret_token_999; qm_keyst=abc123; Authorization: Bearer sk-secret-xyz https://api.example.com?key=my_api_key_123"
    val scrubbed = com.aura.music.comments.CommentDebugLog.redactSensitive(rawSecret)
    assertTrue(!scrubbed.contains("super_secret_token_999"))
    assertTrue(!scrubbed.contains("abc123"))
    assertTrue(!scrubbed.contains("sk-secret-xyz"))
    assertTrue(!scrubbed.contains("my_api_key_123"))
    assertTrue(scrubbed.contains("[REDACTED]"))

    assertEquals("Hello", com.aura.music.ai.AuraAiEngine.parseOpenAiSseDataLine("""{"choices":[{"delta":{"content":"Hello"}}]}"""))
    assertEquals(null, com.aura.music.ai.AuraAiEngine.parseOpenAiSseDataLine("[DONE]"))
    assertEquals("World", com.aura.music.ai.AuraAiEngine.parseAnthropicSseDataLine("""{"type":"content_block_delta","delta":{"text":"World"}}"""))
    assertEquals("GeminiText", com.aura.music.ai.AuraAiEngine.parseGeminiSseDataLine("""{"candidates":[{"content":{"parts":[{"text":"GeminiText"}]}}]}"""))

    val longLyrics =
      com.aura.lyrics.model.ParsedLyrics(
        lines =
          (0 until 100).map { i ->
            com.aura.lyrics.model.LyricLine("l$i", i * 1000L, (i + 1) * 1000L, "Lyric line repeated content #$i with extra length")
          },
        sourceType = LyricSourceType.EMBEDDED_TAG,
        rawFormat = "LRC",
        rawContent = "",
      )
    val manyComments =
      (0 until 20).map { i ->
        com.aura.music.comments.CommentItem(
          id = "cm$i",
          source = com.aura.music.comments.CommentSource.NETEASE,
          authorName = "User$i",
          authorAvatarUrl = null,
          content = "Comment body #$i " + "x".repeat(200),
          timeMs = 1L,
          likeCount = 100 - i,
        )
      }
    val dummyTrack =
      com.aura.music.data.TrackEntity(
        id = "t1",
        uriString = "file:///a.mp3",
        folderTreeUri = null,
        title = "Track",
        artist = "Artist",
        splitArtistsPipe = "|Artist|",
        album = "Album",
        genre = "Pop",
        trackNumber = 1,
        year = 2024,
        isrc = "",
        durationMs = 180_000L,
        bitrateKbps = 320,
        sampleRateHz = 44100,
        channels = 2,
        bitDepth = 16,
        codecName = "MP3",
        bpm = null,
        initialKey = null,
        replayGainDb = null,
        embeddedLyrics = null,
        coverPath = null,
      )
    val prompt =
      com.aura.music.ai.SongChatContextBuilder.buildSystemPrompt(
        track = dummyTrack,
        lyrics = longLyrics,
        hotComments = manyComments,
        language = AppLanguage.ZH_CN,
      )
    assertTrue(prompt.length < 3500)
    assertTrue(!prompt.contains("Comment body #15")) // capped at 10 comments

    val msgs =
      (0 until 12).map { i ->
        com.aura.music.data.ChatMessageEntity(
          id = i.toLong(),
          sessionId = "s1",
          role = if (i % 2 == 0) "user" else "assistant",
          content = "msg_$i " + "a".repeat(900),
        )
      }
    val turns = com.aura.music.ai.SongChatContextBuilder.buildConversationTurns(msgs)
    assertTrue(turns.sumOf { it.content.length } <= 6000)
  }
}

