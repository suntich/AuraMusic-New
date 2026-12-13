package com.aura.lyrics.parser

import android.util.Xml
import com.aura.lyrics.model.LyricAgent
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.model.LyricSyllable
import com.aura.lyrics.model.ParsedLyrics
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import kotlin.math.roundToLong

/**
 * Full-featured TTML / Apple Music XML (and TDML-compatible) lyric parser:
 * - <p begin end ttm:agent>
 * - <span begin end ttm:role="x-bg" | "x-translation" | "x-roman">
 * - Nested syllable spans inside <p> and inside <span ttm:role="x-bg">
 * - <ttm:agent xml:id="..." type="..."> duet left/right agent mapping
 */
object TtmlParser {

  fun looksLikeTtml(raw: String): Boolean {
    val trimmed = raw.trimStart()
    return trimmed.startsWith("<tt", ignoreCase = true) ||
      trimmed.startsWith("<?xml", ignoreCase = true) ||
      (trimmed.contains("<p ", ignoreCase = true) && trimmed.contains("begin=", ignoreCase = true))
  }

  fun parse(rawXml: String, sourceType: LyricSourceType = LyricSourceType.SIDECAR_TTML): ParsedLyrics {
    val lines = mutableListOf<LyricLine>()
    val agentOrder = mutableListOf<String>()
    var tickRate = 1.0

    runCatching {
      val parser = Xml.newPullParser()
      parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
      parser.setInput(StringReader(rawXml))

      var inP = false
      var pStartMs = 0L
      var pEndMs = 0L
      var pAgentId = ""
      var pKey = ""

      val pTextBuilder = StringBuilder()
      val pSyllables = mutableListOf<LyricSyllable>()
      val pBackingSyllables = mutableListOf<LyricSyllable>()
      val pBackingText = StringBuilder()
      val pTranslation = StringBuilder()
      val pTranslit = StringBuilder()

      var spanDepth = 0
      var currentSpanRole = ""
      var currentSpanStart = -1L
      var currentSpanEnd = -1L
      val spanTextBuilder = StringBuilder()

      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
          XmlPullParser.START_TAG -> {
            val tag = parser.name.substringAfterLast(':').lowercase()
            when (tag) {
              "tt" -> {
                val tr = attr(parser, "tickRate")?.toDoubleOrNull()
                if (tr != null && tr > 0) tickRate = tr
              }
              "agent" -> {
                val id = attr(parser, "id") ?: attr(parser, "xml:id")
                if (!id.isNullOrBlank() && !agentOrder.contains(id)) {
                  agentOrder.add(id)
                }
              }
              "p" -> {
                inP = true
                pStartMs = parseTime(attr(parser, "begin"), tickRate) ?: 0L
                pEndMs = parseTime(attr(parser, "end"), tickRate) ?: (pStartMs + 4000L)
                pAgentId = attr(parser, "agent") ?: attr(parser, "ttm:agent") ?: ""
                pKey = attr(parser, "key") ?: attr(parser, "itunes:key") ?: "L${lines.size}"
                pTextBuilder.clear()
                pSyllables.clear()
                pBackingSyllables.clear()
                pBackingText.clear()
                pTranslation.clear()
                pTranslit.clear()
                spanDepth = 0
                currentSpanRole = ""
              }
              "span" -> if (inP) {
                spanDepth++
                val role = (attr(parser, "role") ?: attr(parser, "ttm:role") ?: "").lowercase()
                if (spanDepth == 1) {
                  currentSpanRole = role
                  currentSpanStart = parseTime(attr(parser, "begin"), tickRate) ?: pStartMs
                  currentSpanEnd = parseTime(attr(parser, "end"), tickRate) ?: pEndMs
                  spanTextBuilder.clear()
                } else if (currentSpanRole == "x-bg") {
                  // Nested syllable inside backing vocal span
                  currentSpanStart = parseTime(attr(parser, "begin"), tickRate) ?: currentSpanStart
                  currentSpanEnd = parseTime(attr(parser, "end"), tickRate) ?: currentSpanEnd
                  spanTextBuilder.clear()
                }
              }
            }
          }

          XmlPullParser.TEXT -> if (inP) {
            val txt = parser.text ?: ""
            if (spanDepth == 0) {
              pTextBuilder.append(txt)
            } else {
              spanTextBuilder.append(txt)
            }
          }

          XmlPullParser.END_TAG -> {
            val tag = parser.name.substringAfterLast(':').lowercase()
            when (tag) {
              "span" -> if (inP && spanDepth > 0) {
                val chunk = spanTextBuilder.toString()
                spanTextBuilder.clear()
                when {
                  currentSpanRole == "x-translation" || currentSpanRole == "translation" -> {
                    pTranslation.append(chunk)
                  }
                  currentSpanRole == "x-roman" || currentSpanRole == "x-translit" || currentSpanRole == "transliteration" -> {
                    pTranslit.append(chunk)
                  }
                  currentSpanRole == "x-bg" -> {
                    if (chunk.isNotEmpty()) {
                      pBackingText.append(chunk)
                      pBackingSyllables.add(
                        LyricSyllable(
                          text = chunk,
                          startMs = currentSpanStart.coerceAtLeast(0L),
                          endMs = currentSpanEnd.coerceAtLeast(currentSpanStart + 60L),
                          isBackground = true,
                        )
                      )
                    }
                  }
                  else -> {
                    if (chunk.isNotEmpty()) {
                      pTextBuilder.append(chunk)
                      pSyllables.add(
                        LyricSyllable(
                          text = chunk,
                          startMs = currentSpanStart.coerceAtLeast(0L),
                          endMs = currentSpanEnd.coerceAtLeast(currentSpanStart + 60L),
                          isBackground = false,
                        )
                      )
                    }
                  }
                }
                spanDepth--
                if (spanDepth == 0) currentSpanRole = ""
              }

              "p" -> if (inP) {
                inP = false
                val fullText = pTextBuilder.toString().trim()
                if (fullText.isNotEmpty() || pBackingText.isNotBlank()) {
                  val agent =
                    when {
                      pAgentId.isEmpty() -> LyricAgent.MAIN
                      agentOrder.indexOf(pAgentId) >= 1 || pAgentId.contains("2") || pAgentId.contains("v2") ->
                        LyricAgent.DUET_OPPOSITE
                      else -> LyricAgent.MAIN
                    }
                  val finalSyllables =
                    if (pSyllables.isNotEmpty()) {
                      pSyllables.toList()
                    } else if (fullText.isNotEmpty()) {
                      listOf(LyricSyllable(fullText, pStartMs, pEndMs))
                    } else {
                      emptyList()
                    }
                  lines.add(
                    LyricLine(
                      id = "$pKey-${lines.size}",
                      startMs = pStartMs,
                      endMs = pEndMs.coerceAtLeast(pStartMs + 200L),
                      text = fullText,
                      syllables = finalSyllables,
                      translation = pTranslation.toString().trim().takeIf { it.isNotEmpty() },
                      transliteration = pTranslit.toString().trim().takeIf { it.isNotEmpty() },
                      agent = agent,
                      backingVocals = pBackingSyllables.toList(),
                      backingText = pBackingText.toString().trim().takeIf { it.isNotEmpty() },
                    )
                  )
                }
              }
            }
          }
        }
        event = parser.next()
      }
    }

    val sorted = lines.sortedBy { it.startMs }
    return ParsedLyrics(
      lines = sorted,
      sourceType = sourceType,
      rawFormat = "TTML",
      rawContent = rawXml,
    )
  }

  private fun attr(parser: XmlPullParser, name: String): String? {
    for (i in 0 until parser.attributeCount) {
      val attrName = parser.getAttributeName(i)
      if (attrName.equals(name, ignoreCase = true) || attrName.substringAfterLast(':').equals(name, ignoreCase = true)) {
        return parser.getAttributeValue(i)
      }
    }
    return null
  }

  /**
   * Parses TTML time expressions:
   * - `01:23.456`, `00:01:23.456`, `12.345s`, `1234ms`, `480t`
   */
  fun parseTime(raw: String?, tickRate: Double = 1.0): Long? {
    if (raw.isNullOrBlank()) return null
    val s = raw.trim()
    return when {
      s.endsWith("ms", ignoreCase = true) -> s.dropLast(2).toDoubleOrNull()?.roundToLong()
      s.endsWith("s", ignoreCase = true) -> s.dropLast(1).toDoubleOrNull()?.times(1000.0)?.roundToLong()
      s.endsWith("m", ignoreCase = true) -> s.dropLast(1).toDoubleOrNull()?.times(60_000.0)?.roundToLong()
      s.endsWith("t", ignoreCase = true) -> {
        val ticks = s.dropLast(1).toDoubleOrNull() ?: return null
        ((ticks / tickRate) * 1000.0).roundToLong()
      }
      s.contains(":") -> {
        val parts = s.split(":")
        when (parts.size) {
          2 -> {
            val min = parts[0].toDoubleOrNull() ?: 0.0
            val sec = parts[1].toDoubleOrNull() ?: 0.0
            ((min * 60.0 + sec) * 1000.0).roundToLong()
          }
          3 -> {
            val hr = parts[0].toDoubleOrNull() ?: 0.0
            val min = parts[1].toDoubleOrNull() ?: 0.0
            val sec = parts[2].toDoubleOrNull() ?: 0.0
            ((hr * 3600.0 + min * 60.0 + sec) * 1000.0).roundToLong()
          }
          else -> null
        }
      }
      else -> s.toDoubleOrNull()?.times(1000.0)?.roundToLong()
    }
  }
}
