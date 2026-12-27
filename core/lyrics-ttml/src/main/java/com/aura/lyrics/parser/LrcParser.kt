package com.aura.lyrics.parser

import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.model.LyricSyllable
import com.aura.lyrics.model.ensureWordViews
import com.aura.lyrics.model.ParsedLyrics
import com.aura.lyrics.model.normalizeWordViews
import kotlin.math.abs

/**
 * Supports:
 * - Standard LRC & multi-timestamp LRC
 * - Enhanced LRC (ELRC <mm:ss.xx>word)
 * - NetEase YRC word-by-word lyrics: [lineStartMs,lineDurMs](wordStartMs,wordDurMs,0)char
 * - Inline translation merging (duplicate timestamps) & separate tlyric/romalrc track merging
 * - [offset:+/-ms]
 */
object LrcParser {
  private val lineTagRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
  private val wordTagRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
  private val yrcLineRegex = Regex("""^\[(\d+),(\d+)](.*)$""")
  private val yrcWordRegex = Regex("""\((\d+),(\d+),\d+\)""")
  private val offsetRegex = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

  fun parse(rawLrc: String, sourceType: LyricSourceType = LyricSourceType.SIDECAR_LRC): ParsedLyrics {
    if (rawLrc.length > 2_000_000) {
      return ParsedLyrics(emptyList(), sourceType, "LRC", rawLrc.take(2_000_000), parseError = "LRC size limit")
    }
    val offsetMatch = offsetRegex.find(rawLrc)
    val globalOffsetMs = offsetMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L

    // Detect NetEase YRC lines first: [startMs,durationMs](wStart,wDur,0)text
    val yrcLines = parseYrcLines(rawLrc, globalOffsetMs)
    if (yrcLines.isNotEmpty()) {
      return ParsedLyrics(
        lines = yrcLines,
        sourceType = sourceType,
        rawFormat = "YRC",
        rawContent = rawLrc,
        offsetMs = globalOffsetMs,
      ).normalizeWordViews()
    }

    val rawEntries = mutableListOf<Pair<Long, String>>()
    val unsyncedLines = mutableListOf<String>()

    for (line in rawLrc.lines()) {
      val trimmed = line.trim()
      if (trimmed.isEmpty()) continue
      // Skip JSON metadata lines occasionally embedded in YRC/KRC headers
      if (trimmed.startsWith("{") && trimmed.endsWith("}")) continue

      val matches = lineTagRegex.findAll(trimmed).toList()
      if (matches.isEmpty()) {
        if (!trimmed.startsWith("[")) {
          unsyncedLines.add(trimmed)
        }
        continue
      }

      val lastEnd = matches.last().range.last + 1
      val content = trimmed.substring(lastEnd).trim()
      for (m in matches) {
        val ts = parseTimestamp(m.groupValues[1], m.groupValues[2], m.groupValues.getOrNull(3) ?: "")
        rawEntries.add(addTime(ts,globalOffsetMs).coerceAtLeast(0L) to content)
      }
    }

    if (rawEntries.isEmpty() && unsyncedLines.isNotEmpty()) {
      val plainLines =
        unsyncedLines.mapIndexed { idx, txt ->
          LyricLine(
            id = "plain-$idx",
            startMs = 0L,
            endMs = 0L,
            text = decodeHtmlEntities(txt),
          )
        }
      return ParsedLyrics(
        lines = plainLines,
        sourceType = sourceType,
        rawFormat = "TEXT",
        rawContent = rawLrc,
        offsetMs = globalOffsetMs,
      ).normalizeWordViews()
    }

    // Group entries with identical timestamps (second line is treated as translation)
    val grouped = linkedMapOf<Long, MutableList<String>>()
    for ((ts, body) in rawEntries.sortedBy { it.first }) {
      if (body.isBlank()) continue
      grouped.getOrPut(ts) { mutableListOf() }.add(body)
    }

    val timestamps = grouped.keys.toList()
    val parsedLines =
      timestamps.mapIndexed { idx, startMs ->
        // Missing end time falls back to the next line start; the final line
        // gets a bounded, non-negative fallback instead of drifting far ahead.
        val nextStart = timestamps.getOrNull(idx + 1) ?: addTime(startMs, 4500L)
        val bodies = grouped[startMs].orEmpty()
        val primaryRaw = decodeHtmlEntities(bodies.firstOrNull().orEmpty())
        val extras = bodies.drop(1).map { decodeHtmlEntities(stripWordTags(it)).trim() }.filter(String::isNotEmpty).distinct()
        // Untagged bilingual LRC is ambiguous. If both a Chinese rendering and
        // a Latin reading are present, do not let file order select the reading.
        val translation = extras.firstOrNull { text -> text.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN } } ?: extras.firstOrNull()
        val reading = extras.firstOrNull { it != translation && it.any(Char::isLetter) && it.filter(Char::isLetter).all { ch -> Character.UnicodeScript.of(ch.code) == Character.UnicodeScript.LATIN } }

        val (cleanText, syllables) = parseEnhancedSyllables(primaryRaw, startMs, nextStart,globalOffsetMs)

        LyricLine(
          id = "lrc-$idx",
          startMs = startMs,
          endMs = nextStart.coerceAtLeast(startMs),
          timedWords = wordTagRegex.containsMatchIn(primaryRaw),
          text = cleanText,
          syllables = syllables,
          translation = translation,
          transliteration = reading,
        ).ensureWordViews()
      }

    val isElrc = parsedLines.any { it.hasWordTiming }
    return ParsedLyrics(
      lines = parsedLines,
      sourceType = sourceType,
      rawFormat = if (isElrc) "ELRC" else "LRC",
      rawContent = rawLrc,
      offsetMs = globalOffsetMs,
    ).normalizeWordViews()
  }

  /**
   * Merges separate translation (tlyric) and romanization (romalrc) LRC tracks into parsed primary lines.
   */
  fun mergeWithAuxLyrics(
    parsed: ParsedLyrics,
    translationLrc: String?,
    romanizationLrc: String?,
  ): ParsedLyrics {
    if (parsed.lines.isEmpty()) return parsed
    val transLines =
      translationLrc?.takeIf { it.isNotBlank() }?.let { runCatching { parse(it, parsed.sourceType).lines }.getOrDefault(emptyList()) }.orEmpty()
    val romaLines =
      romanizationLrc?.takeIf { it.isNotBlank() }?.let { runCatching { parse(it, parsed.sourceType).lines }.getOrDefault(emptyList()) }.orEmpty()

    if (transLines.isEmpty() && romaLines.isEmpty()) return parsed

    val merged =
      parsed.lines.map { line ->
        val matchedTrans =
          findNearestLineText(transLines, line.startMs) ?: line.translation
        val matchedRoma =
          findNearestLineText(romaLines, line.startMs) ?: line.transliteration
        line.copy(
          translation = matchedTrans?.takeIf { it.isNotBlank() && !it.trim().equals(matchedRoma?.trim(), ignoreCase = true) },
          transliteration = matchedRoma?.takeIf { it.isNotBlank() },
        ).ensureWordViews()
      }
    return parsed.copy(lines = merged).normalizeWordViews()
  }

  private fun findNearestLineText(auxLines: List<LyricLine>, targetStartMs: Long): String? {
    if (auxLines.isEmpty()) return null
    val best = auxLines.minByOrNull { abs(it.startMs - targetStartMs) } ?: return null
    return if (abs(best.startMs - targetStartMs) <= 450L) best.text else null
  }

  private fun parseYrcLines(raw: String, globalOffsetMs: Long): List<LyricLine> {
    val results = mutableListOf<LyricLine>()
    var idx = 0
    for (line in raw.lines()) {
      val trimmed = line.trim()
      if (trimmed.isEmpty() || trimmed.startsWith("{")) continue
      val m = yrcLineRegex.find(trimmed) ?: continue
      val lineStart = addTime(m.groupValues[1].toLongOrNull() ?: continue, globalOffsetMs).coerceAtLeast(0L)
      val lineDur = m.groupValues[2].toLongOrNull() ?: 0L
      val lineEnd = addTime(lineStart, lineDur).coerceAtLeast(lineStart)
      val body = m.groupValues[3]

      val wordMatches = yrcWordRegex.findAll(body).toList()
      if (wordMatches.isEmpty()) {
        val clean = decodeHtmlEntities(body.trim())
        if (clean.isNotEmpty()) {
          results.add(
            LyricLine(
              id = "yrc-${idx++}",
              startMs = lineStart,
              endMs = lineEnd,
              text = clean,
            ).ensureWordViews()
          )
        }
        continue
      }

      val syllables = mutableListOf<LyricSyllable>()
      val textBuilder = StringBuilder()
      for (i in wordMatches.indices) {
        val wm = wordMatches[i]
        val wStart = addTime(wm.groupValues[1].toLongOrNull() ?: continue, globalOffsetMs).coerceAtLeast(lineStart)
        val wDur = wm.groupValues[2].toLongOrNull() ?: 0L
        val txtStart = wm.range.last + 1
        val txtEnd = wordMatches.getOrNull(i + 1)?.range?.first ?: body.length
        if (txtStart !in 0..body.length || txtEnd !in txtStart..body.length) continue
        val chunk = decodeHtmlEntities(body.substring(txtStart, txtEnd))
        if (chunk.isNotEmpty()) {
          textBuilder.append(chunk)
          syllables.add(
            LyricSyllable(
              text = chunk,
              startMs = wStart.coerceAtLeast(lineStart),
              endMs = addTime(wStart, wDur).coerceAtMost(lineEnd).coerceAtLeast(wStart),
            )
          )
        }
      }

      val fullText = textBuilder.toString()
      if (fullText.isNotEmpty()) {
          results.add(
            LyricLine(
              id = "yrc-${idx++}",
              startMs = lineStart,
              endMs = lineEnd,
              timedWords = syllables.isNotEmpty(),
              text = fullText,
              syllables = syllables,
            ).ensureWordViews()
          )
      }
    }
    return results.sortedBy { it.startMs }
  }

  private fun parseEnhancedSyllables(
    raw: String,
    lineStartMs: Long,
    lineEndMs: Long,
    offsetMs:Long,
  ): Pair<String, List<LyricSyllable>> {
    val wordMatches = wordTagRegex.findAll(raw).toList()
    if (wordMatches.isEmpty()) {
      return raw to listOf(LyricSyllable(raw, lineStartMs, lineEndMs))
    }

    val syllables = mutableListOf<LyricSyllable>()
    val cleanBuilder = StringBuilder()

    // Check optional prefix before first word tag
    val prefix = raw.substring(0, wordMatches.first().range.first)
    if (prefix.isNotEmpty()) {
      cleanBuilder.append(prefix)
      val firstStart = parseTimestamp(
        wordMatches.first().groupValues[1],
        wordMatches.first().groupValues[2],
        wordMatches.first().groupValues.getOrNull(3) ?: "",
      )
      syllables.add(LyricSyllable(prefix, lineStartMs, addTime(firstStart,offsetMs).coerceAtLeast(lineStartMs)))
    }

    for (i in wordMatches.indices) {
      val m = wordMatches[i]
      val start = addTime(parseTimestamp(m.groupValues[1], m.groupValues[2], m.groupValues.getOrNull(3) ?: ""),offsetMs).coerceAtLeast(0)
      val textStart = m.range.last + 1
      val textEnd = wordMatches.getOrNull(i + 1)?.range?.first ?: raw.length
      val chunk = raw.substring(textStart, textEnd)
      val end =
        wordMatches.getOrNull(i + 1)?.let { next ->
          addTime(parseTimestamp(next.groupValues[1], next.groupValues[2], next.groupValues.getOrNull(3) ?: ""),offsetMs)
        } ?: lineEndMs

      if (chunk.isNotEmpty()) {
        cleanBuilder.append(chunk)
        syllables.add(
          LyricSyllable(
            text = chunk,
            startMs = start,
            endMs = end.coerceAtLeast(start),
          )
        )
      }
    }

    return cleanBuilder.toString() to syllables
  }

  private fun addTime(a:Long,b:Long):Long = when { b>0 && a>Long.MAX_VALUE-b -> Long.MAX_VALUE; b<0 && a<Long.MIN_VALUE-b -> Long.MIN_VALUE; else -> a+b }

  private fun stripWordTags(raw: String): String = wordTagRegex.replace(raw, "").trim()

  private fun parseTimestamp(minStr: String, secStr: String, fracStr: String): Long {
    val min = minStr.toLongOrNull() ?: 0L
    val sec = secStr.toLongOrNull() ?: 0L
    val ms =
      when (fracStr.length) {
        0 -> 0L
        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
        else -> fracStr.take(3).toLongOrNull() ?: 0L
      }
    return min * 60_000L + sec * 1_000L + ms
  }

  private fun decodeHtmlEntities(raw: String): String {
    if (!raw.contains('&')) return raw
    return raw
      .replace("&apos;", "'")
      .replace("&#39;", "'")
      .replace("&#x27;", "'", ignoreCase = true)
      .replace("&quot;", "\"")
      .replace("&#34;", "\"")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&nbsp;", " ")
      .replace("&#160;", " ")
      .replace("&amp;", "&")
  }
}
