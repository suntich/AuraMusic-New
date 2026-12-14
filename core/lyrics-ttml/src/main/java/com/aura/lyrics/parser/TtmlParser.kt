package com.aura.lyrics.parser

import android.util.Xml
import com.aura.lyrics.model.LyricAgent
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.LyricSourceType
import com.aura.lyrics.model.LyricSyllable
import com.aura.lyrics.model.ParsedLyrics
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import javax.xml.parsers.SAXParserFactory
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
    var bgHadNestedSpans = false
    var currentSpanStart = -1L
    var currentSpanEnd = -1L
    val spanTextBuilder = StringBuilder()
    val pendingRootGap = StringBuilder()
    val pendingBgGap = StringBuilder()

    fun isLatinJoinBoundary(prevText: String, nextText: String): Boolean {
      val prevChar = prevText.lastOrNull() ?: return false
      val nextChar = nextText.firstOrNull() ?: return false
      val prevLatin =
        (prevChar.isLetterOrDigit() && prevChar.code < 0x02B0) ||
          prevChar in listOf(',', '.', '!', '?', ')', '\'', '"', '’', '‘', '”', ';', ':', '—', '–')
      val nextLatin =
        (nextChar.isLetterOrDigit() && nextChar.code < 0x02B0) ||
          nextChar in listOf('(', '\'', '"', '’', '‘', '“')
      return prevLatin && nextLatin
    }

    fun resolveGapSpace(gap: String, prevText: String, nextText: String): String {
      if (gap.isEmpty()) return ""
      val hasNewline = gap.indexOf('\n') >= 0 || gap.indexOf('\r') >= 0
      return if (!hasNewline) {
        " "
      } else if (isLatinJoinBoundary(prevText, nextText)) {
        " "
      } else {
        ""
      }
    }

    fun attachSpaceToPrevious(
      list: MutableList<LyricSyllable>,
      textBuilder: StringBuilder,
      space: String,
      nextChunk: String,
    ) {
      if (space.isEmpty() || textBuilder.endsWith(" ") || nextChunk.startsWith(" ")) return
      textBuilder.append(space)
      if (list.isNotEmpty()) {
        val last = list[list.lastIndex]
        list[list.lastIndex] = last.copy(text = last.text + space)
      }
    }

    fun onStartTag(rawTag: String, getAttr: (String) -> String?) {
      val tag = rawTag.substringAfterLast(':').lowercase()
      when (tag) {
        "tt" -> {
          val tr = getAttr("tickRate")?.toDoubleOrNull()
          if (tr != null && tr > 0) tickRate = tr
        }
        "agent" -> {
          val id = getAttr("id") ?: getAttr("xml:id")
          if (!id.isNullOrBlank() && !agentOrder.contains(id)) {
            agentOrder.add(id)
          }
        }
        "p" -> {
          inP = true
          pStartMs = parseTime(getAttr("begin"), tickRate) ?: 0L
          pEndMs = parseTime(getAttr("end"), tickRate) ?: (pStartMs + 4000L)
          pAgentId = getAttr("agent") ?: getAttr("ttm:agent") ?: ""
          pKey = getAttr("key") ?: getAttr("itunes:key") ?: "L${lines.size}"
          pTextBuilder.clear()
          pSyllables.clear()
          pBackingSyllables.clear()
          pBackingText.clear()
          pTranslation.clear()
          pTranslit.clear()
          pendingRootGap.clear()
          pendingBgGap.clear()
          spanDepth = 0
          currentSpanRole = ""
          bgHadNestedSpans = false
        }
        "span" -> if (inP) {
          spanDepth++
          val role = (getAttr("role") ?: getAttr("ttm:role") ?: "").lowercase()
          if (spanDepth == 1) {
            currentSpanRole = role
            bgHadNestedSpans = false
            currentSpanStart = parseTime(getAttr("begin"), tickRate) ?: pStartMs
            currentSpanEnd = parseTime(getAttr("end"), tickRate) ?: pEndMs
            spanTextBuilder.clear()
            pendingBgGap.clear()
          } else if (currentSpanRole == "x-bg") {
            bgHadNestedSpans = true
            if (spanTextBuilder.isNotEmpty() && spanTextBuilder.toString().isBlank()) {
              pendingBgGap.append(spanTextBuilder.toString())
            }
            currentSpanStart = parseTime(getAttr("begin"), tickRate) ?: currentSpanStart
            currentSpanEnd = parseTime(getAttr("end"), tickRate) ?: currentSpanEnd
            spanTextBuilder.clear()
          }
        }
      }
    }

    fun onText(txt: String) {
      if (!inP) return
      if (spanDepth == 0) {
        if (txt.isBlank()) {
          if (pSyllables.isNotEmpty() || pTextBuilder.isNotEmpty()) {
            pendingRootGap.append(txt)
          }
        } else {
          val normalized = unescapeEntities(txt.replace(Regex("\\s+"), " "))
          val gap = pendingRootGap.toString()
          pendingRootGap.clear()
          val space =
            if (gap.isNotEmpty() && pTextBuilder.isNotEmpty()) {
              resolveGapSpace(gap, pTextBuilder.toString(), normalized.trimStart())
            } else ""
          attachSpaceToPrevious(pSyllables, pTextBuilder, space, normalized)
          pTextBuilder.append(normalized)
          pSyllables.add(
            LyricSyllable(
              text = normalized,
              startMs = pStartMs,
              endMs = pEndMs.coerceAtLeast(pStartMs + 60L),
              isBackground = false,
            )
          )
        }
      } else {
        spanTextBuilder.append(txt)
      }
    }

    fun onEndTag(rawTag: String) {
      val tag = rawTag.substringAfterLast(':').lowercase()
      when (tag) {
        "span" -> if (inP && spanDepth > 0) {
          val chunk = unescapeEntities(spanTextBuilder.toString())
          spanTextBuilder.clear()
          when {
            currentSpanRole == "x-translation" || currentSpanRole == "translation" -> {
              pTranslation.append(chunk)
            }
            currentSpanRole == "x-roman" || currentSpanRole == "x-translit" || currentSpanRole == "transliteration" -> {
              pTranslit.append(chunk)
            }
            currentSpanRole == "x-bg" -> {
              val isOuterCloseNoise = spanDepth == 1 && bgHadNestedSpans && chunk.isBlank()
              val normalizedChunk =
                if (chunk.indexOf('\n') >= 0 || chunk.indexOf('\r') >= 0) {
                  if (chunk.isBlank()) "" else chunk.replace(Regex("\\s+"), " ")
                } else chunk
              if (!isOuterCloseNoise && normalizedChunk.isNotEmpty()) {
                val gap = pendingBgGap.toString()
                pendingBgGap.clear()
                val space =
                  if (gap.isNotEmpty() && pBackingText.isNotEmpty()) {
                    resolveGapSpace(gap, pBackingText.toString(), normalizedChunk)
                  } else ""
                attachSpaceToPrevious(pBackingSyllables, pBackingText, space, normalizedChunk)
                pBackingText.append(normalizedChunk)
                pBackingSyllables.add(
                  LyricSyllable(
                    text = normalizedChunk,
                    startMs = currentSpanStart.coerceAtLeast(0L),
                    endMs = currentSpanEnd.coerceAtLeast(currentSpanStart + 60L),
                    isBackground = true,
                  )
                )
              }
            }
            else -> {
              val normalizedChunk =
                if (chunk.indexOf('\n') >= 0 || chunk.indexOf('\r') >= 0) {
                  if (chunk.isBlank()) "" else chunk.replace(Regex("\\s+"), " ")
                } else chunk
              if (normalizedChunk.isNotEmpty()) {
                val gap = pendingRootGap.toString()
                pendingRootGap.clear()
                val space =
                  if (gap.isNotEmpty() && pTextBuilder.isNotEmpty()) {
                    resolveGapSpace(gap, pTextBuilder.toString(), normalizedChunk)
                  } else ""
                attachSpaceToPrevious(pSyllables, pTextBuilder, space, normalizedChunk)
                pTextBuilder.append(normalizedChunk)
                pSyllables.add(
                  LyricSyllable(
                    text = normalizedChunk,
                    startMs = currentSpanStart.coerceAtLeast(0L),
                    endMs = currentSpanEnd.coerceAtLeast(currentSpanStart + 60L),
                    isBackground = false,
                  )
                )
              }
            }
          }
          spanDepth--
          if (spanDepth == 0) {
            currentSpanRole = ""
            bgHadNestedSpans = false
            pendingBgGap.clear()
          }
        }

        "p" -> if (inP) {
          inP = false
          pendingRootGap.clear()
          pendingBgGap.clear()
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

    val pullParser = runCatching { Xml.newPullParser() }.getOrNull()
    if (pullParser != null) {
      runCatching {
        pullParser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        pullParser.setInput(StringReader(rawXml))
        var event = pullParser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
          when (event) {
            XmlPullParser.START_TAG -> onStartTag(pullParser.name) { name -> attr(pullParser, name) }
            XmlPullParser.TEXT -> onText(pullParser.text ?: "")
            XmlPullParser.END_TAG -> onEndTag(pullParser.name)
          }
          event = pullParser.next()
        }
      }
    } else {
      runCatching {
        val factory = SAXParserFactory.newInstance().apply { isNamespaceAware = false }
        val saxParser = factory.newSAXParser()
        saxParser.parse(
          InputSource(StringReader(rawXml)),
          object : DefaultHandler() {
            override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
              val tagName = qName.ifEmpty { localName.orEmpty() }
              onStartTag(tagName) { name -> saxAttr(attributes, name) }
            }

            override fun characters(ch: CharArray, start: Int, length: Int) {
              if (length > 0) onText(String(ch, start, length))
            }

            override fun endElement(uri: String?, localName: String?, qName: String) {
              val tagName = qName.ifEmpty { localName.orEmpty() }
              onEndTag(tagName)
            }
          },
        )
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

  private fun saxAttr(attributes: Attributes, name: String): String? {
    for (i in 0 until attributes.length) {
      val attrName = attributes.getQName(i).ifEmpty { attributes.getLocalName(i) }
      if (attrName.equals(name, ignoreCase = true) || attrName.substringAfterLast(':').equals(name, ignoreCase = true)) {
        return attributes.getValue(i)
      }
    }
    return null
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

  private fun unescapeEntities(raw: String): String {
    if (!raw.contains('&')) return raw
    return raw
      .replace("&apos;", "'")
      .replace("&#39;", "'")
      .replace("&#x27;", "'")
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
