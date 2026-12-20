package com.example

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.aura.liquidglass.*
import com.aura.music.data.TrackEntity
import com.aura.music.ui.library.LibraryScreen
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class ScrollingArtworkTest {
  @get:Rule val ui=createComposeRule()
  @Test fun modernIcuIndexesHanInitialsKanaAndWidthVariants() {
    val b=com.aura.music.ui.browse.SpellingBuilder()
    assertTrue(b.spelling("晴天").matches("qingtian"));assertTrue(b.spelling("晴天").matches("qt"))
    assertTrue(b.spelling("さくら").matches("sakura"));assertTrue(b.spelling("Ａ Ｂ").matches("ab"))
  }
  @Test fun loadedTagCoverRemainsVisibleDuringLibraryScroll(){
    val ctx=InstrumentationRegistry.getInstrumentation().targetContext
    val file=File.createTempFile("embedded-art", ".png", ctx.cacheDir)
    val bitmap=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888).apply {eraseColor(android.graphics.Color.GREEN)}
    try {
      file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) };bitmap.recycle()
      val tracks=(0..70).map { i-> TrackEntity(id="$i",uriString="file:///song$i.flac",folderTreeUri=null,title="Track $i",artist="A",splitArtistsPipe="|A|",album="B",genre="",trackNumber=i,year=2026,isrc="",durationMs=60_000,bitrateKbps=900,sampleRateHz=44100,channels=2,bitDepth=16,codecName="FLAC",bpm=null,initialKey=null,replayGainDb=null,embeddedLyrics=null,coverPath=file.path,addedAtMs=i.toLong()) }
      lateinit var scroll:LazyListState;lateinit var scope:CoroutineScope
      ui.setContent {
        scroll=rememberLazyListState();scope=rememberCoroutineScope()
        LibraryScreen(tracks,emptyList(),emptyList(),emptyMap(),emptyList(),emptyMap(),null,false,null,false,null,{},true,false,"",scroll,{_,_->},{},{},{},{_,_->},{_,_,_->},{},{},{},{_,_->})
      }
      ui.onNodeWithTag("library_lazy_column").performScrollToKey("track_LOCAL_30")
      fun green():Boolean {val image=ui.onNodeWithTag("library_cover_30",useUnmergedTree=true).captureToImage();val c=image.toPixelMap()[image.width/2,image.height/2];return c.green>.9f && c.red<.1f && c.blue<.1f}
      ui.waitUntil(5000){ green() }
      val drag=ui.runOnIdle { scope.launch {scroll.scroll {scrollBy(2f);awaitCancellation()}} }
      try { ui.waitUntil(2000){scroll.isScrollInProgress};assertTrue("Scroll substituted placeholder",green()) } finally {drag.cancel()}
    } finally {file.delete()}
  }
  @Test fun collapsedDockHasCircularArtwork(){
    ui.setContent { LiquidMergingBottomDock(emptyList(),"home",{},MiniPlayerDockState("Track","Artist",false,0f,0f),true,0f,true,{},{},{},artworkContent={Box(Modifier.fillMaxSize().background(Color.Magenta).testTag("disc"))}) }
    val im=ui.onNodeWithTag("disc",useUnmergedTree=true).captureToImage();val px=im.toPixelMap()
    fun ink(x:Int,y:Int)=px[x,y].let {it.red>.9f && it.green<.1f && it.blue>.9f}
    assertTrue(ink(im.width/2,im.height/2));assertFalse(ink(im.width/10,im.height/10))
  }
}
