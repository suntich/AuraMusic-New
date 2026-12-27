package com.aura.music.ui.nowplaying

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import com.aura.lyrics.model.*
import com.aura.lyrics.ui.*

@Composable internal fun PlayerLyricStage(lyrics:ParsedLyrics?,position:Long,offset:Long,config:LyricCustomizationConfig,dark:Boolean,
 title:String,artist:String,seek:(Long)->Unit,share:(List<LyricLine>)->Unit,labels:LyricsUiLabels,clock:()->Long,playing:Boolean,
 serial:Int,blur:Boolean,quality:Float,reducedMotion:Boolean,search:()->Unit,modifier:Modifier,
 onAdjustOffsetMs:(Long)->Unit = {}, onResetOffsetMs:()->Unit = {},
 selectionRequestSerial:Int = 0) {
      // Offset controls are handled by the host's NowPlaying menu; retain the
      // callbacks so a direct in-renderer calibration dialog can adjust the
      // same persistent track offset via the host as well.
      AppleMusicLyricsView(
        lyrics,position,offset,config,dark,title,artist,seek,
        onAdjustOffsetMs = onAdjustOffsetMs,
        onResetOffsetMs = onResetOffsetMs,
        onManualSearchLyrics=search,
        onShareSelectedLyrics=share,labels=labels,positionProvider=clock,isPlaying=playing,seekSerial=serial,
        selectionRequestSerial=selectionRequestSerial,
        enableDepthBlur=blur,qualityTierScale=quality,reduceMotion=reducedMotion,modifier=modifier,
      )
}
