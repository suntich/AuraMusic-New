package com.example

import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.aura.liquidglass.*
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Rendering fixture, not a MediaStore/indexing or album decode benchmark. */
class DockFrameTest {
  @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
  @Test fun measureScrollingTenThousandRowsUnderOpticalDock(){
    val current=AtomicInteger();val peak=AtomicInteger();val state=LazyListState()
    ui.setContent { LiquidGlassHost(scene={
      LazyColumn(Modifier.fillMaxSize().testTag("rows"),state=state,contentPadding=PaddingValues(bottom=190.dp)) {
        items(10_000,key={it},contentType={"track"}){i->
          DisposableEffect(i){val live=current.incrementAndGet();peak.updateAndGet{maxOf(it,live)};onDispose{current.decrementAndGet()}}
          Column(Modifier.fillMaxWidth().height(64.dp).padding(horizontal=16.dp)) {Text("Track $i");Text("Album ${i/12}")}
        }
      }
    }) {
      LiquidMergingBottomDock(listOf("home","library","cloud","me","search").map{DockNavItem(it,it,Icons.Rounded.Home,"nav_$it")},"home",{},MiniPlayerDockState("Track 0","Album 0",false,0f,0f),false,0f,true,{},{},{},Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
    } }
    val thread=HandlerThread("frame-test").apply {start()}; val samples=mutableListOf<Long>()
    val listener=Window.OnFrameMetricsAvailableListener { _,frame,_-> synchronized(samples){samples.add(frame.getMetric(FrameMetrics.TOTAL_DURATION))} }
    val window=ui.activity.window
    try {
      ui.runOnUiThread {window.addOnFrameMetricsAvailableListener(listener,Handler(thread.looper))}
      repeat(5){ui.onNodeWithTag("rows").performTouchInput {swipeUp(startY=height*.65f,endY=height*.15f,durationMillis=300)}}
      ui.waitForIdle();assertTrue(state.firstVisibleItemIndex>0);assertTrue(peak.get() in 1 until 150)
    } finally {
      ui.runOnUiThread {window.removeOnFrameMetricsAvailableListener(listener)};thread.quitSafely();thread.join(2000)
    }
    val sorted=synchronized(samples){samples.filter{it>0}.sorted()};assertTrue(sorted.isNotEmpty())
    val dir=InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)!!
    File(dir,"dock-frame-metrics.txt").writeText("api=${android.os.Build.VERSION.SDK_INT} rows=10000 peakComposed=${peak.get()} frames=${sorted.size} p95_ms=${sorted[(sorted.lastIndex*.95).toInt()]/1e6} over_16_67ms=${sorted.count{it>16_670_000}}\n")
  }
}
