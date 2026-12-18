package com.example

import com.aura.lyrics.parser.TtmlParser
import com.aura.lyrics.parser.LrcParser
import com.aura.lyrics.model.LyricAgent
import org.junit.Test

class NativeTtmlTest {
  private fun doc(p:String,timing:String="Word")=TtmlParser.parse("""<tt xmlns="http://www.w3.org/ns/ttml" xmlns:itunes="http://music.apple.com/lyric-ttml-internal" xmlns:ttm="http://www.w3.org/ns/ttml#metadata" xmlns:amll="http://www.example.com/ns/amll" itunes:timing="$timing"><head><metadata><amll:meta key="musicName" value="Fixture"/></metadata></head><body><div>$p</div></body></tt>""")
  @Test fun englishWords() {
    val result=doc("""<p itunes:key="L1" begin="1s" end="3s"><span begin="1s" end="1.5s">I</span> <span begin="1.5s" end="2s">love</span> <span begin="2s" end="3s">you</span></p>""")
    val line=result.lines.single(); check(result.metadata["musicName"]==listOf("Fixture")); check(line.id=="L1" && line.text=="I love you" && line.syllables[1].startMs==1500L)
  }
  @Test fun threeScriptsAndAnnotations() {
    val line=doc("""<p begin="0s" end="2s"><span begin="0s" end="1s">月</span><span begin="1s" end="2s">빛</span><span ttm:role="x-translation" xml:lang="zh-CN">月光</span><span ttm:role="x-roman" xml:lang="ja-Latn"><span begin="0s" end="1s">tsuki</span></span></p>""").lines.single()
    check(line.text=="月빛" && line.translations["zh-CN"]=="月光" && line.romanizations["ja-Latn"]=="tsuki" && line.syllables.first().romanWord=="tsuki")
  }
  @Test fun duet() { val lines=doc("""<p ttm:agent="v1" begin="0s" end="1s">私</p><p ttm:agent="v2" begin="1s" end="2s">你</p>""").lines
    check(lines.map { it.agent }==listOf(LyricAgent.MAIN,LyricAgent.DUET_OPPOSITE)) }
  @Test fun independentHarmony() { val line=doc("""<p begin="0s" end="4s"><span begin="0s" end="1s">Hey</span><span ttm:role="x-bg"><span begin="1.25s" end="2s">ah</span> <span begin="2s" end="3s">oh</span></span></p>""").lines.single()
    check(line.text=="Hey" && line.backingText=="ah oh" && line.backingVocals.first().startMs==1250L && line.backingVocals.all { it.isBackground }) }
  @Test fun lineAndFallback() { check(!doc("""<p begin="0s" end="3s"><span>One </span><span>line</span></p>""","Line").lines.single().hasWordTiming)
    check(LrcParser.parse("[00:01.00]One line").lines.single().text=="One line"); check(doc("").lines.isEmpty()); check(TtmlParser.parse("<tt>").parseError!=null) }
}
