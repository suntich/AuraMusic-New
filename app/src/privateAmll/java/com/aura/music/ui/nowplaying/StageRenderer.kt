package com.aura.music.ui.nowplaying

import androidx.compose.runtime.*
import com.aura.lyrics.model.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import dev.yaqmc.amll.model.LyricRuby
import dev.yaqmc.amll.model.LyricWord
import dev.yaqmc.amll.model.LyricLine as RenderLine
import dev.yaqmc.amll.state.AMLLPlayerState
import dev.yaqmc.amll.ui.AMLLPlayer
import dev.yaqmc.amll.ui.AMLLStyle
import kotlinx.coroutines.*
import com.example.R

private fun LyricSyllable.word()=LyricWord(startMs.coerceAtLeast(0),endMs.coerceAtLeast(startMs.coerceAtLeast(0)),text,romanWord,obscene==true,
 ruby.map{LyricRuby(it.startMs.coerceAtLeast(0),it.endMs.coerceAtLeast(it.startMs.coerceAtLeast(0)),it.text)})
private fun convert(lines:List<LyricLine>,c:LyricCustomizationConfig)=buildList {
  for(line in lines){
    val a=line.startMs.coerceAtLeast(0);val b=line.endMs.coerceAtLeast(a)
    val words=if(line.hasWordTiming && line.syllables.isNotEmpty())line.syllables.map{it.word()} else listOf(LyricWord(a,b,line.text))
    val duet=line.agent==LyricAgent.DUET_OPPOSITE
    add(RenderLine(words,line.translation.orEmpty().takeIf{c.showTranslation}.orEmpty(),line.transliteration.orEmpty().takeIf{c.showTransliteration}.orEmpty(),a,b,line.agent==LyricAgent.BACKGROUND,duet))
    if(line.backingVocals.isNotEmpty())add(RenderLine(line.backingVocals.map{it.word()},isBackground=true,isDuet=duet))
  }
}
@Composable internal fun StageRenderer(lyrics:ParsedLyrics?,config:LyricCustomizationConfig,dark:Boolean,offset:Long,
 clock:()->Long,playing:Boolean,serial:Int,blur:Boolean,quality:Float,legacyRequired:Boolean,seek:(Long)->Unit,standard:@Composable ()->Unit) {
  if(lyrics==null || !lyrics.isSynced || legacyRequired){standard();return}
  val lines by produceState<List<RenderLine>>(emptyList(),lyrics,config){value=withContext(Dispatchers.Default){convert(lyrics.lines,config)}}
  var tools by remember(lyrics){mutableStateOf(false)}
  val source by rememberUpdatedState(clock)
  Column(Modifier.fillMaxSize()){
    if(tools || lines.isEmpty())Box(Modifier.weight(1f)){standard()} else {
      fun time()=(source()+offset).coerceAtLeast(0)
      val state=remember(lines){AMLLPlayerState(lines,time(),playing)}
      LaunchedEffect(state,serial){if(serial>0)state.seekTo(time())}
      LaunchedEffect(state,offset,playing){while(isActive){state.update(time(),playing);delay(if(playing) 50L else 120L)}}
      val ink=if(dark)Color.White else Color.Black
      AMLLPlayer(state,Modifier.weight(1f).fillMaxWidth(),style=AMLLStyle(activeColor=ink,inactiveColor=ink.copy(alpha=.45f),
        secondaryActiveColor=ink.copy(alpha=.65f),secondaryInactiveColor=ink.copy(alpha=.44f),lineFontSize=config.fontSizeSp.coerceIn(18f,44f).sp,
        secondaryFontSize=(config.fontSizeSp*config.subLineScale).coerceIn(12f,34f).sp,enableBlur=blur && quality>=1f,
        enableWordEmphasis=quality>=1f,hidePassedLines=config.hidePassedLines,enableSpring=config.springScroll,
        alignPosition=config.alignPosition.coerceIn(.1f,.8f),wordFadeWidthEm=config.wordFadeWidth.coerceIn(.1f,2f)),onLineClick={seek((it.startTimeMs-offset).coerceAtLeast(0))})
    }
    TextButton({tools=!tools}){Text(stringResource(if(tools) R.string.np_return_renderer else R.string.np_selection_tools))}
  }
}
