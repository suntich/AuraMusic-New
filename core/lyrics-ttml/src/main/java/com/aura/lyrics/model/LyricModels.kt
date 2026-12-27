package com.aura.lyrics.model

import kotlinx.serialization.Serializable

enum class LyricAgent {
  MAIN,
  DUET_OPPOSITE,
  BACKGROUND,
}

enum class LyricSourceType(val displayName: String) {
  SIDECAR_TTML("Sidecar .ttml"),
  SIDECAR_LRC("Sidecar .lrc / .elrc"),
  EMBEDDED_TAG("Embedded Audio Tag"),
  LYRICO_PLUGIN("Lyrico Plugin Auto-Match"),
  APP_CACHE("Local Cache"),
  BUILTIN_DEMO("Built-in Demo"),
}

enum class LyricCharsetMode(val displayName: String) {
  AUTO("Auto Detect"),
  UTF_8("UTF-8"),
  GB18030("GB18030"),
  UTF_16("UTF-16"),
}

enum class LyricTextOrder(val displayName: String) {
  ORIGINAL_TRANSLIT_TRANSLATION("Original → Transliteration → Translation"),
  ORIGINAL_TRANSLATION_TRANSLIT("Original → Translation → Transliteration"),
  ORIGINAL_ONLY("Original Only"),
}

@Serializable
data class LyricSyllable(
  val text: String,
  val startMs: Long,
  val endMs: Long,
  val isBackground: Boolean = false,
  val romanWord: String? = null,
  val ruby: List<RubyWord> = emptyList(),
  val obscene: Boolean? = null,
)

@Serializable
data class RubyWord(val text:String, val startMs:Long, val endMs:Long)

@Serializable
data class LyricLine(
  val id: String,
  val startMs: Long,
  val endMs: Long,
  val text: String,
  val syllables: List<LyricSyllable> = emptyList(),
  /** Canonical word-level view of [syllables]; empty for line/timed-less lyrics. */
  val words: List<LyricWord> = emptyList(),
  val translation: String? = null,
  val transliteration: String? = null,
  val agent: LyricAgent = LyricAgent.MAIN,
  val backingVocals: List<LyricSyllable> = emptyList(),
  val backingWords: List<LyricWord> = emptyList(),
  val backingText: String? = null,
  val timedWords: Boolean? = null,
  val agentId: String? = null,
  val translations: Map<String,String> = emptyMap(),
  val romanizations: Map<String,String> = emptyMap(),
) {
  val hasWordTiming: Boolean
    get() = timedWords ?: (words.isNotEmpty() || syllables.size > 1)
}

/** Canonical timed word. Keep [isDuet]/[isBackground] so duet/background words survive rendering. */
@Serializable
data class LyricWord(
  val startMs: Long,
  val endMs: Long,
  val text: String,
  val romanText: String? = null,
  val ruby: List<RubyWord> = emptyList(),
  val isDuet: Boolean = false,
  val isBackground: Boolean = false,
  val obscene: Boolean? = null,
) {
  fun asSyllable(): LyricSyllable = LyricSyllable(
    text = text,
    startMs = startMs,
    endMs = endMs,
    isBackground = isBackground,
    romanWord = romanText,
    ruby = ruby,
  )
}

fun LyricSyllable.toLyricWord(isDuet: Boolean = false): LyricWord = LyricWord(
  startMs = startMs,
  endMs = endMs,
  text = text,
  romanText = romanWord,
  ruby = ruby,
  isDuet = isDuet,
  isBackground = isBackground,
  obscene = obscene,
)

fun LyricLine.ensureWordViews(): LyricLine {
  if (words.isNotEmpty() && backingWords.isNotEmpty()) return this
  val normalizedStart = startMs.coerceAtLeast(0L)
  val normalizedEnd = endMs.coerceAtLeast(normalizedStart)
  val duet = agent == LyricAgent.DUET_OPPOSITE
  val canonicalWords =
    if (words.isNotEmpty()) words
    else if (hasWordTiming && syllables.isNotEmpty()) syllables.map { it.toLyricWord(duet) }
    else if (syllables.isNotEmpty()) syllables.map { it.toLyricWord(duet) }
    else listOf(LyricWord(normalizedStart, normalizedEnd, text, isDuet = duet))
  val canonicalBacking =
    if (backingWords.isNotEmpty()) backingWords
    else backingVocals.map { it.copy(isBackground = true).toLyricWord(duet) }
  return copy(
    startMs = normalizedStart,
    endMs = normalizedEnd,
    words = canonicalWords,
    backingWords = canonicalBacking,
  )
}

fun ParsedLyrics.normalizeWordViews(): ParsedLyrics = copy(lines = lines.map { it.ensureWordViews() })

/** Build canonical words for legacy/serialized data after parsing or plugin/cloud conversion. */
fun ParsedLyrics.withUnifiedLyricModel(): ParsedLyrics =
  sanitizeTiming().normalizeWordViews()

/** Sort and repair malformed timing without dropping text or metadata. */
fun ParsedLyrics.sanitizeTiming(): ParsedLyrics {
  if (lines.isEmpty()) return this
  val sorted = lines.mapIndexed { index, line ->
    if (line.id.isBlank()) line.copy(id = "lyric-$index") else line
  }.filter { it.text.isNotBlank() || it.words.isNotEmpty() || it.syllables.isNotEmpty() }
    .sortedWith(compareBy<LyricLine> { it.startMs }.thenBy { it.endMs })
  val repaired = sorted.mapIndexed { index, line ->
    val start = line.startMs.coerceAtLeast(0L)
    val rawEnd = line.endMs.coerceAtLeast(start)
    val nextStart = sorted.getOrNull(index + 1)?.startMs?.takeIf { it > start }
    val end = if (rawEnd <= start && nextStart != null) nextStart else rawEnd
    val sourceWords =
      line.words.ifEmpty {
        if (line.hasWordTiming && line.syllables.isNotEmpty()) {
          line.syllables.map { it.toLyricWord(line.agent == LyricAgent.DUET_OPPOSITE) }
        } else {
          listOf(LyricWord(start, end, line.text, isDuet = line.agent == LyricAgent.DUET_OPPOSITE))
        }
      }
    val words = sourceWords
      .filter { it.text.isNotEmpty() || it.startMs > 0L || it.endMs > 0L }
      .map { it.copy(startMs = it.startMs.coerceIn(start, end), endMs = it.endMs.coerceIn(it.startMs.coerceIn(start, end), end)) }
      .sortedBy { it.startMs }
    val safeWords = words.ifEmpty { listOf(LyricWord(start, end, line.text, isDuet = line.agent == LyricAgent.DUET_OPPOSITE)) }
    line.copy(
      startMs = start,
      endMs = end,
      words = safeWords,
      syllables = line.syllables.map { it.copy(startMs = it.startMs.coerceIn(start, end), endMs = it.endMs.coerceIn(it.startMs.coerceIn(start, end), end)) },
      backingVocals = line.backingVocals.map { it.copy(startMs = it.startMs.coerceIn(start, end), endMs = it.endMs.coerceIn(it.startMs.coerceIn(start, end), end), isBackground = true) },
      backingWords = (line.backingWords.ifEmpty {
        line.backingVocals.map { it.copy(isBackground = true).toLyricWord(line.agent == LyricAgent.DUET_OPPOSITE) }
      }).map { it.copy(startMs = it.startMs.coerceIn(start, end), endMs = it.endMs.coerceIn(it.startMs.coerceIn(start, end), end), isBackground = true) },
    )
  }
  return copy(lines = repaired)
}

@Serializable
data class ParsedLyrics(
  val lines: List<LyricLine>,
  val sourceType: LyricSourceType,
  val rawFormat: String,
  val rawContent: String,
  val offsetMs: Long = 0L,
  val metadata: Map<String,List<String>> = emptyMap(),
  val timingMode: String? = null,
  val parseError: String? = null,
) {
  val isSynced: Boolean
    get() = lines.any { it.startMs > 0L || it.endMs > 0L }
}

@Serializable
data class LyricCustomizationConfig(
  // AMLLStyle.kt:61-63 documents 1em as Android-like word-mask fade width.
  // Existing persisted user overrides are unchanged; this only updates the default.
  val wordFadeWidth: Float = 1f,
  val alignPosition: Float = .33f,
  val springScroll: Boolean = true,
  val hidePassedLines: Boolean = false,
  val showInterludes: Boolean = true,
  val fluidFps: Int = 60,
  val renderScale: Float = 1f,
  val flowSpeed: Float = 1f,
  val staticMode: Boolean = false,
  val immersiveIdleSeconds: Int = 10,
  val immersiveSystemBars: Boolean = false,
  val autoSearchAndApply: Boolean = true,
  val sourcePriority: List<LyricSourceType> =
    listOf(
      LyricSourceType.SIDECAR_TTML,
      LyricSourceType.SIDECAR_LRC,
      LyricSourceType.EMBEDDED_TAG,
      LyricSourceType.LYRICO_PLUGIN,
    ),
  val extraLyricFolderUris: List<String> = emptyList(),
  val filenameTemplates: List<String> =
    listOf("{artist} - {title}", "{title} ({album})", "{title}"),
  val charsetMode: LyricCharsetMode = LyricCharsetMode.AUTO,
  val customFontPath: String? = null,
  val fontSizeSp: Float = 28f,
  // T2.6 asks for about 600 (AMLL SemiBold). Keeping this persisted field
  // user-editable preserves the legacy weight slider instead of ignoring it.
  val fontWeightValue: Int = 600,
  val lineSpacingDp: Float = 24f,
  val maxBlurDp: Float = 8.5f,
  val syllableSpringDamping: Float = 0.72f,
  val syllableScaleBoost: Float = 1.03f,
  val backgroundBreathingSync: Boolean = true,
  val showTranslation: Boolean = true,
  val showTransliteration: Boolean = true,
  val subLineScale: Float = 0.60f,
  val textOrder: LyricTextOrder = LyricTextOrder.ORIGINAL_TRANSLIT_TRANSLATION,
  val floatingLyricsEnabled: Boolean = false,
  val floatingLyricsLocked: Boolean = false,
  val statusBarLyricsEnabled: Boolean = true,
)

/** A reading is not a translation. Prefer explicit language metadata over script guesses. */
fun LyricLine.hasTranslationFor(target: String): Boolean {
  val value = translation?.trim()?.takeIf(String::isNotEmpty) ?: return false
  if (value.equals(transliteration?.trim(), true) || romanizations.values.any { value.equals(it.trim(), true) }) return false
  val tagged = translations.filterValues { it.trim() == value }.keys.filter(String::isNotBlank)
  if (tagged.isNotEmpty()) return tagged.any { it.substringBefore('-').equals(target, true) && !it.contains("-Latn", true) }
  // Untagged Latin text can be a legitimate English translation or romanization.
  // Don't discard it, but don't claim it fulfils a request for Chinese either.
  return target != "zh" || (value.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN } &&
    value.none { Character.UnicodeScript.of(it.code) in setOf(Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA) })
}
