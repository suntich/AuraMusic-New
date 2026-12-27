package com.aura.lyrics.model

/**
 * Fixed, side-effect-free lyric fixtures shared by the debug state gallery and
 * pure-JVM tests. Text is synthetic and never reads playback preferences.
 */
enum class LyricGalleryState(val title: String, val description: String, val sampleText: String) {
  WORD_BY_WORD("逐字", "逐词时间戳 + 当前词高亮", "Timed word sweep"),
  LINE_BY_LINE("逐行", "只有行时间，没有逐字时间", "Line timed lyric"),
  NO_LYRICS("无歌词", "空列表与手动搜索入口", ""),
  TRANSLATION("翻译", "主行 + 翻译副行", "I found a love for me"),
  TRANSLITERATION("音译", "主行 + 罗马音", "Moonlight on the water"),
  DUET_BACKGROUND("对唱/和声", "对唱声道与背景人声", "We sing together"),
  INTERLUDE("间奏", "7 秒以上间隔的三点呼吸", "Long instrumental break"),
  LONG_LYRICS("长歌词", "200+ 行列表、滚动与记忆化", "Long lyric line #"),
}

fun lyricGalleryFixture(state: LyricGalleryState): ParsedLyrics? {
  if (state == LyricGalleryState.NO_LYRICS) return null
  val lines: List<LyricLine> =
    when (state) {
      LyricGalleryState.LONG_LYRICS ->
        (0 until 220).map { i ->
          LyricLine(
            id = "long-$i",
            startMs = i * 1_500L,
            endMs = i * 1_500L + 1_350L,
            text = "Long lyric line #$i with balanced words for viewport scrolling",
            translation = if (i % 4 == 0) "长歌词第 $i 行" else null,
          )
        }
      LyricGalleryState.INTERLUDE ->
        listOf(
          LyricLine("intro", 0, 1_000, "Before the break"),
          LyricLine("after", 9_000, 12_000, "After seven seconds of interlude"),
        )
      else -> {
        val words =
          listOf(
            LyricWord(0, 500, "Timed ", romanText = "ti-med", ruby = listOf(RubyWord("Timed", 0, 500))),
            LyricWord(500, 1_200, "word ", romanText = "word", ruby = listOf(RubyWord("word", 500, 1_200))),
            LyricWord(1_200, 2_000, "sweep", romanText = "sweep", ruby = listOf(RubyWord("sweep", 1_200, 2_000))),
          )
        listOf(
          LyricLine(
            id = "${state.name}-0",
            startMs = 0,
            endMs = 2_000,
            text = "Timed word sweep",
            words = if (state == LyricGalleryState.WORD_BY_WORD) words else emptyList(),
            syllables = if (state == LyricGalleryState.WORD_BY_WORD) words.map { it.asSyllable() } else emptyList(),
            translation = if (state == LyricGalleryState.TRANSLATION) "逐字同步翻译" else null,
            transliteration = if (state == LyricGalleryState.TRANSLITERATION) "taɪmd wɜːd swiːp" else null,
          ),
          LyricLine(
            id = "${state.name}-1",
            startMs = 2_000,
            endMs = 4_000,
            text = "Second lyric line",
            translation = if (state == LyricGalleryState.TRANSLATION) "第二行歌词" else null,
            transliteration = if (state == LyricGalleryState.TRANSLITERATION) "ˈsɛkənd ˈlɪrɪk laɪn" else null,
          ),
          LyricLine(
            id = "${state.name}-2",
            startMs = 4_000,
            endMs = 6_000,
            text = if (state == LyricGalleryState.DUET_BACKGROUND) "We sing together" else "Third lyric line",
            agent = if (state == LyricGalleryState.DUET_BACKGROUND) LyricAgent.DUET_OPPOSITE else LyricAgent.MAIN,
            backingText = if (state == LyricGalleryState.DUET_BACKGROUND) "ah ah" else null,
            backingWords =
              if (state == LyricGalleryState.DUET_BACKGROUND) {
                listOf(LyricWord(4_200, 5_800, "ah ah", isBackground = true))
              } else emptyList(),
            backingVocals =
              if (state == LyricGalleryState.DUET_BACKGROUND) {
                listOf(LyricSyllable("ah ah", 4_200, 5_800, isBackground = true))
              } else emptyList(),
          ),
        )
      }
    }
  return ParsedLyrics(
    lines = lines,
    sourceType = LyricSourceType.BUILTIN_DEMO,
    rawFormat = "GALLERY",
    rawContent = state.sampleText,
  )
}
