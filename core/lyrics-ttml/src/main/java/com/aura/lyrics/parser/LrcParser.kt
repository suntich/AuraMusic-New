package com.aura.lyrics.parser

import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.model.LyricSyllable
import com.aura.lyrics.model.ParsedLyrics

/**
 * Supports standard LRC, multi-timestamp LRC, Enhanced LRC (ELRC <mm:ss.xx>word),
 * inline translation merging (duplicate timestamps), and [offset:+/-ms].
 */
object LrcParser {
  private val lineTagRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
  private val wordTagRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
  private val offsetRegex = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

  fun parse(rawLrc: String, sourceType: LyricSourceType = LyricSourceType.SIDECAR_LRC): ParsedLyrics {
    val offsetMatch = offsetRegex.find(rawLrc)
    val globalOffsetMs = offsetMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L

    val rawEntries = mutableListOf<Pair<Long, String>>()
    val unsyncedLines = mutableListOf<String>()

    for (line in rawLrc.lines()) {
      val trimmed = line.trim()
      if (trimmed.isEmpty()) continue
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
        rawEntries.add((ts + globalOffsetMs).coerceAtLeast(0L) to content)
      }
    }

    if (rawEntries.isEmpty() && unsyncedLines.isNotEmpty()) {
      val plainLines =
        unsyncedLines.mapIndexed { idx, txt ->
          LyricLine(
            id = "plain-$idx",
            startMs = 0L,
            endMs = 0L,
            text = txt,
          )
        }
      return ParsedLyrics(
        lines = plainLines,
        sourceType = sourceType,
        rawFormat = "TEXT",
        rawContent = rawLrc,
        offsetMs = globalOffsetMs,
      )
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
        val nextStart = timestamps.getOrNull(idx + 1) ?: (startMs + 4500L)
        val bodies = grouped[startMs].orEmpty()
        val primaryRaw = bodies.firstOrNull().orEmpty()
        val translation = bodies.getOrNull(1)?.let { stripWordTags(it) }

        val (cleanText, syllables) = parseEnhancedSyllables(primaryRaw, startMs, nextStart)

        LyricLine(
          id = "lrc-$idx",
          startMs = startMs,
          endMs = nextStart.coerceAtLeast(startMs + 250L),
          text = cleanText,
          syllables = syllables,
          translation = translation,
        )
      }

    val isElrc = parsedLines.any { it.hasWordTiming }
    return ParsedLyrics(
      lines = parsedLines,
      sourceType = sourceType,
      rawFormat = if (isElrc) "ELRC" else "LRC",
      rawContent = rawLrc,
      offsetMs = globalOffsetMs,
    )
  }

  private fun parseEnhancedSyllables(
    raw: String,
    lineStartMs: Long,
    lineEndMs: Long,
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
      syllables.add(LyricSyllable(prefix, lineStartMs, firstStart.coerceAtLeast(lineStartMs + 50L)))
    }

    for (i in wordMatches.indices) {
      val m = wordMatches[i]
      val start = parseTimestamp(m.groupValues[1], m.groupValues[2], m.groupValues.getOrNull(3) ?: "")
      val textStart = m.range.last + 1
      val textEnd = wordMatches.getOrNull(i + 1)?.range?.first ?: raw.length
      val chunk = raw.substring(textStart, textEnd)
      val end =
        wordMatches.getOrNull(i + 1)?.let { next ->
          parseTimestamp(next.groupValues[1], next.groupValues[2], next.groupValues.getOrNull(3) ?: "")
        } ?: lineEndMs

      if (chunk.isNotEmpty()) {
        cleanBuilder.append(chunk)
        syllables.add(
          LyricSyllable(
            text = chunk,
            startMs = start,
            endMs = end.coerceAtLeast(start + 60L),
          )
        )
      }
    }

    return cleanBuilder.toString() to syllables
  }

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
}
