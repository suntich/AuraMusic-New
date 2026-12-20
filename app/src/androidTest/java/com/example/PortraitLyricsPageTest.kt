package com.example

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.aura.audio.PlayableTrack
import com.aura.audio.PlayerPlaybackState
import com.aura.lyrics.model.*
import com.aura.lyrics.ui.LyricsUiLabels
import com.aura.music.ui.nowplaying.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class PortraitLyricsPageTest {
  @get:Rule val ui=createComposeRule()
  @Test fun rollingToNextVerseKeepsTransportStationary() {
    val time=mutableLongStateOf(11000L)
    val track=PlayableTrack("t","","Loved By You","Justin Bieber","",durationMs=159000L)
    val lyrics=ParsedLyrics(listOf(
      LyricLine("a",9000,12000,"I bought a castle in France, and",translation="我在法国买了座城堡"),
      LyricLine("b",12000,16000,"It's the same one I built in the sand for you",translation="和我两岁时为你用沙子堆的那座"),
      LyricLine("c",16000,21000,"When I was two")
    ),LyricSourceType.SIDECAR_LRC,"lrc","")
    ui.setContent {
      PortraitLyricsPage(PlayerPlaybackState(currentTrack=track,durationMs=159000,positionMs=time.longValue),null,true,false,
        LyricCustomizationConfig(),{time.longValue},{time.longValue=it},{},{},{},{},{},{},{},{},{},{},{},actions={
          Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            LyricCircle(Icons.Rounded.Translate,"Translate","translate",{},true); LyricCircle(Icons.Rounded.Mic,"Customize","customize",{})
          }
        }) { config -> PlayerLyricStage(lyrics,time.longValue,0,config,true,track.title,track.artist,{time.longValue=it},{},LyricsUiLabels(),
            {time.longValue},false,0,true,1f,false,{},Modifier.fillMaxSize()) }
    }
    fun rect(tag:String)=ui.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
    val play=rect("now_playing_play_pause")
    check(rect("translate").bottom <= rect("gel_progress_slider").top+1f)
    check(rect("gel_progress_slider").bottom <= play.top+1f)
    check(play.bottom <= rect("lyric_volume").top+1f)
    val dir=InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)!!
    for(t in listOf(11000L,12000L)) {
      ui.runOnIdle {time.longValue=t}; ui.waitForIdle()
      check(rect("now_playing_play_pause")==play)
      val image=ui.onNodeWithTag("portrait_lyrics_page").captureToImage().asAndroidBitmap()
      File(dir,"portrait-lyrics-$t.png").outputStream().use {check(image.compress(Bitmap.CompressFormat.PNG,100,it))}
    }
  }
}
