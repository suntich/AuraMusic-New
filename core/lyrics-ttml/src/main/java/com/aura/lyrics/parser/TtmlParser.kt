package com.aura.lyrics.parser

import com.aura.lyrics.model.*
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import kotlin.math.roundToLong

/** Native TTML adapter. Keep original XML for export; never route word timing through LRC. */
object TtmlParser {
  fun looksLikeTtml(raw:String):Boolean {
    val prefix=raw.take(4096).trimStart('\uFEFF',' ','\r','\n','\t')
    return prefix.startsWith("<?xml",true) || Regex("<(?:[\\w.-]+:)?tt(?:\\s|>)",RegexOption.IGNORE_CASE).containsMatchIn(prefix)
  }
  private val Node.tag get()=nodeName.substringAfter(':')
  private fun Element.attr(name:String):String? {
    for(i in 0 until attributes.length) { val a=attributes.item(i); if(a.tag==name) return a.nodeValue }
    return null
  }
  private fun Node.nodes()=generateSequence(firstChild) { it.nextSibling }
  private fun Element.descendants():Sequence<Element> = sequence {
    for(e in nodes().filterIsInstance<Element>()) { yield(e); yieldAll(e.descendants()) }
  }
  private fun Element.inherited(name:String):String?=generateSequence(this) { it.parentNode as? Element }.firstNotNullOfOrNull { it.attr(name) }
  fun parseTime(raw:String?, tickRate:Double=1.0):Long? {
    val s=raw?.trim()?.lowercase() ?: return null
    val ms=when {
      ':' in s -> { val parts=s.split(':'); if(parts.size !in 2..3) return null
        parts.fold(0.0) { acc,p -> acc*60+(p.toDoubleOrNull() ?: return null) }*1000 }
      else -> { val unit=listOf("ms","s","m","h","t").firstOrNull { s.endsWith(it) }.orEmpty()
        (s.removeSuffix(unit).toDoubleOrNull() ?: return null)*when(unit) {"ms"->1.0;"h"->3600000.0;"m"->60000.0;"t"->1000/tickRate;else->1000.0} }
    }; return ms.takeIf { it.isFinite() && it>=0 }?.coerceAtMost(604800000.0)?.roundToLong()
  }
  fun parse(rawXml:String,sourceType:LyricSourceType=LyricSourceType.SIDECAR_TTML):ParsedLyrics {
    fun failed(reason:String)=ParsedLyrics(emptyList(),sourceType,"TTML",rawXml.take(2_000_000),parseError=reason)
    if(rawXml.length>2_000_000 || rawXml.count { it=='<' }>64_000) return failed("TTML size limit")
    if(rawXml.contains("<!DOCTYPE",true) || rawXml.contains("<!ENTITY",true)) return failed("Unsupported XML declaration")
    return try {
      val parser=DocumentBuilderFactory.newInstance().apply { isNamespaceAware=false; isExpandEntityReferences=false }.newDocumentBuilder()
      parser.setEntityResolver { _,_ -> InputSource(StringReader("")) }
      val root=parser.parse(InputSource(StringReader(rawXml.removePrefix("\uFEFF")))).documentElement
      require(root.tag=="tt")
      // Validate depth iteratively before visiting descendants or requesting textContent.
      val pending=ArrayDeque<Pair<Element,Int>>(); pending.add(root to 1)
      while(pending.isNotEmpty()) { val (node,d)=pending.removeLast(); require(d<=48); node.nodes().filterIsInstance<Element>().forEach { pending.add(it to d+1) } }
      val rate=root.attr("tickRate")?.toDoubleOrNull()?.takeIf { it.isFinite() && it>0 } ?: 1.0
      val timing=root.attr("timing"); val meta=mutableMapOf<String,MutableList<String>>()
      val head=root.nodes().filterIsInstance<Element>().firstOrNull { it.tag=="head" }
      head?.descendants()?.forEach { e ->
        val key=e.attr("key") ?: e.tag.takeIf { it in listOf("title","songwriter","name","artist") }
        val value=e.attr("value") ?: e.textContent
        if(key!=null && value.isNotBlank()) meta.getOrPut(key){mutableListOf()}.add(value)
      }; root.attr("lang")?.let { meta.getOrPut("language"){mutableListOf()}.add(it) }
      val body=root.nodes().filterIsInstance<Element>().firstOrNull { it.tag=="body" } ?: return failed("Missing TTML body")
      val related=head?.descendants()?.filter { it.tag=="text" && it.attr("for")!=null }?.groupBy { it.attr("for") }.orEmpty()
      val singers=head?.descendants()?.filter { it.tag=="agent" }?.mapNotNull { it.attr("id") }?.toList().orEmpty()
      val lines=body.descendants().filter { it.tag=="p" }.mapIndexedNotNull { number,p ->
        val start=parseTime(p.attr("begin"),rate) ?: 0L; val end=(parseTime(p.attr("end"),rate) ?: (start+4000)).coerceAtLeast(start)
        val words=mutableListOf<LyricSyllable>(); val bg=mutableListOf<LyricSyllable>()
        val trans=linkedMapOf<String,String>(); val roman=linkedMapOf<String,String>(); val phonetics=mutableMapOf<Long,String>()
        var timed=false
        fun walk(parent:Element,into:MutableList<LyricSyllable>,lo:Long,hi:Long) {
          var gap=""
          fun append(w:LyricSyllable) {
            if(w.text.isEmpty()) return
            val prev=into.lastOrNull(); if(prev!=null && gap.isNotEmpty() && !prev.text.last().isWhitespace() && !w.text.first().isWhitespace()) {
              val space=if(gap.any { it=='\n'||it=='\r' }) {
                if(prev.text.last().code<0x3000 && w.text.first().code<0x3000) " " else ""
              } else gap
              into[into.lastIndex]=prev.copy(text=prev.text+space)
            }; gap=""; into+=w
          }
          for(node in parent.nodes()) {
            if(node !is Element) {
              if(node.nodeType==Node.TEXT_NODE || node.nodeType==Node.CDATA_SECTION_NODE) {
                val text=node.nodeValue.orEmpty(); if(text.isBlank()) gap+=text else append(LyricSyllable(text,lo,hi,into===bg))
              }; continue
            }
            val b=parseTime(node.attr("begin"),rate) ?: lo; val e=(parseTime(node.attr("end"),rate) ?: hi).coerceAtLeast(b)
            when(node.attr("role")) {
              "x-translation","x-roman" -> { val lang=node.inherited("lang").orEmpty(); val isRoman=node.attr("role")=="x-roman"
                (if(isRoman) roman else trans)[lang]=node.textContent.trim()
                if(isRoman) node.descendants().forEach { el -> parseTime(el.attr("begin"),rate)?.let { phonetics[it]=el.textContent } }
              }
              "x-bg" -> walk(node,bg,b,e)
              else -> if(node.attr("ruby")=="container") {
                val ruby=node.descendants().filter { it.attr("ruby")=="text" }.map { RubyWord(it.textContent,parseTime(it.attr("begin"),rate) ?: b,parseTime(it.attr("end"),rate) ?: e) }.toList()
                val base=node.descendants().firstOrNull { it.attr("ruby")=="base" }?.textContent.orEmpty()
                append(LyricSyllable(base,ruby.firstOrNull()?.startMs ?: b,ruby.lastOrNull()?.endMs ?: e,into===bg,ruby=ruby,obscene=node.attr("obscene")?.toBooleanStrictOrNull())); timed=timed || ruby.isNotEmpty()
              } else if(node.nodes().any { it is Element }) walk(node,into,b,e) else {
                append(LyricSyllable(node.textContent,b,e,into===bg,romanWord=node.attr("romanWord"),obscene=node.attr("obscene")?.toBooleanStrictOrNull())); timed=timed || node.attr("begin")!=null
              }
            }
          }
        }
        for(entry in related[p.attr("key")].orEmpty()) {
          val kind=generateSequence(entry.parentNode as? Element) { it.parentNode as? Element }.firstOrNull { it.tag in listOf("translation","transliteration") }?.tag ?: continue
          val target=if(kind=="translation") trans else roman
          target[entry.inherited("lang").orEmpty()]=entry.textContent.trim()
          if(kind=="transliteration") entry.descendants().forEach { span -> parseTime(span.attr("begin"),rate)?.let { phonetics[it]=span.textContent } }
        }
        walk(p,words,start,end)
        // Some providers export phonetic tracks under <translation> with a
        // BCP-47 script subtag (ja-Latn / zh-Latn-pinyin / ko-Latn).
        for ((lang, value) in trans.toMap()) {
          val tags = lang.split('-')
          if (tags.first().lowercase() in setOf("zh", "ja", "ko") && tags.any { it.equals("Latn", true) }) {
            roman.putIfAbsent(lang, value)
            trans.remove(lang)
          } else if (roman.values.any { it.trim().equals(value.trim(), true) }) trans.remove(lang)
        }
        val text=words.joinToString(""){it.text}.trim(); if(text.isEmpty() && bg.isEmpty()) return@mapIndexedNotNull null
        val agent=p.inherited("agent"); val isWord=timing.equals("Word",true) || (timing==null && timed)
        LyricLine(
          id = p.attr("key") ?: "L$number",
          startMs = start.coerceAtLeast(0L),
          endMs = end.coerceAtLeast(start.coerceAtLeast(0L)),
          text = text,
          syllables = words.map { it.copy(romanWord = phonetics[it.startMs] ?: it.romanWord) },
          translation = trans.values.firstOrNull(),
          transliteration = roman.values.firstOrNull(),
          agent = if (agent == "v2" || (agent != null && agent != "v1" && singers.indexOf(agent) > 0)) LyricAgent.DUET_OPPOSITE else LyricAgent.MAIN,
          backingVocals = bg,
          backingText = bg.joinToString("") { it.text }.trim().ifEmpty { null },
          timedWords = isWord,
          agentId = agent,
          translations = trans,
          romanizations = roman,
        ).ensureWordViews()
      }.sortedBy { it.startMs }.toList()
      ParsedLyrics(lines,sourceType,"TTML",rawXml,metadata=meta,timingMode=timing).normalizeWordViews()
    } catch(e:Exception) { failed("TTML: ${e.javaClass.simpleName}") }
  }
}
