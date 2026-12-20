package com.aura.music.ui.nowplaying

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import com.aura.lyrics.model.*
import com.aura.lyrics.ui.*

@Composable internal fun PlayerLyricStage(lyrics:ParsedLyrics?,position:Long,offset:Long,config:LyricCustomizationConfig,dark:Boolean,
 title:String,artist:String,seek:(Long)->Unit,share:(List<LyricLine>)->Unit,labels:LyricsUiLabels,clock:()->Long,playing:Boolean,
 serial:Int,blur:Boolean,quality:Float,legacyRequired:Boolean,search:()->Unit,modifier:Modifier) {
  Box(modifier){
    StageRenderer(lyrics,config,dark,offset,clock,playing,serial,blur,quality,legacyRequired,seek){
      AppleMusicLyricsView(lyrics,position,offset,config,dark,title,artist,seek,onManualSearchLyrics=search,
        onShareSelectedLyrics=share,labels=labels,positionProvider=clock,isPlaying=playing,seekSerial=serial,
        enableDepthBlur=blur,qualityTierScale=quality,modifier=Modifier.fillMaxSize())
    }
  }
}
