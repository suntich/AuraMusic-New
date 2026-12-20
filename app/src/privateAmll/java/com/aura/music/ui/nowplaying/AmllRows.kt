package com.aura.music.ui.nowplaying

import com.aura.lyrics.model.*
import dev.yaqmc.amll.model.LyricRuby
import dev.yaqmc.amll.model.LyricWord
import dev.yaqmc.amll.model.LyricLine as RenderLine
private fun LyricSyllable.word()=LyricWord(startMs.coerceAtLeast(0),endMs.coerceAtLeast(startMs.coerceAtLeast(0)),text,romanWord,obscene==true,
 ruby.map{LyricRuby(it.startMs.coerceAtLeast(0),it.endMs.coerceAtLeast(it.startMs.coerceAtLeast(0)),it.text)})
internal fun convertAmllRows(lines:List<LyricLine>,c:LyricCustomizationConfig)=buildList {
  for(line in lines){
    val a=line.startMs.coerceAtLeast(0);val b=line.endMs.coerceAtLeast(a)
    val words=if(line.hasWordTiming && line.syllables.isNotEmpty())line.syllables.map{it.word()} else listOf(LyricWord(a,b,line.text))
    val duet=line.agent==LyricAgent.DUET_OPPOSITE
    add(RenderLine(words,line.translation.orEmpty().takeIf{c.showTranslation}.orEmpty(),line.transliteration.orEmpty().takeIf{c.showTransliteration}.orEmpty(),a,b,line.agent==LyricAgent.BACKGROUND,duet))
    if(line.backingVocals.isEmpty() && !line.backingText.isNullOrBlank()) add(RenderLine(listOf(LyricWord(a,b,line.backingText.orEmpty())),isBackground=true,isDuet=duet))
    if(line.backingVocals.isNotEmpty())add(RenderLine(line.backingVocals.map{it.word()},isBackground=true,isDuet=duet))
  }
}
