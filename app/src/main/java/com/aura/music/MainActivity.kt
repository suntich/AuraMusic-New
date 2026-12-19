package com.aura.music

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.music.diagnostics.*
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState
import com.aura.music.navigation.AuraMusicRoot
import com.example.BuildConfig

class MainActivity : ComponentActivity() {
  private val viewModel: AuraMusicViewModel by viewModels()
  private var jankStats: JankStats? = null
  private var totalFrames = 0L
  private var jankFrames = 0L
  private val frames=MutableStateFlow(0 to 0L)
  @Volatile private var recording=false
  private var lastLogTimeMs = 0L

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    requestHighRefreshRate()
    enableEdgeToEdge()
    setupJankStats()
    setContent {
      Box(Modifier.fillMaxSize()) {
        AuraMusicRoot(viewModel = viewModel)
        CrashNotice()
        if(BuildConfig.DEBUG){
          val overlay by remember { flag(DebugFlag.FRAME_OVERLAY) }.collectAsStateWithLifecycle(initialValue=false)
          val record by remember { flag(DebugFlag.RECORD_JANK) }.collectAsStateWithLifecycle(initialValue=false)
          SideEffect { recording=record }
          if(overlay){ val sample by frames.collectAsStateWithLifecycle()
            Surface(Modifier.align(Alignment.TopEnd).statusBarsPadding(),shape=MaterialTheme.shapes.small){ Text(stringResource(R.string.diag_fps,sample.first,sample.second)) }
          }
        }
      }
    }
  }

  override fun onResume() {
    super.onResume()
    Diagnostics.events.record(Event.FOREGROUND)
    runCatching { jankStats?.isTrackingEnabled = BuildConfig.DEBUG }
  }

  override fun onPause() {
    runCatching { jankStats?.isTrackingEnabled = false }
    Diagnostics.events.record(Event.BACKGROUND)
    super.onPause()
  }

  override fun onDestroy() {
    runCatching { jankStats?.isTrackingEnabled = false }
    jankStats = null
    super.onDestroy()
  }

  private fun setupJankStats() {
    if (!BuildConfig.DEBUG) return
    runCatching {
      PerformanceMetricsState.getHolderForHierarchy(window.decorView)
        .state
        ?.putState("Screen", "AuraMusic")
      jankStats =
        JankStats.createAndTrack(window) { frameData ->
          totalFrames++
          if (frameData.isJank) jankFrames++
          // Window start timestamps exclude CPU time estimates; publish at most once a second.
          val nowMs = frameData.frameStartNanos / 1_000_000L
          if(lastLogTimeMs==0L) lastLogTimeMs=nowMs
          val elapsed=nowMs-lastLogTimeMs
          if(elapsed>=1000L){
            frames.value=(totalFrames*1000L/elapsed).toInt() to jankFrames
            if(recording && jankFrames>0) Diagnostics.events.record(Event.JANK)
            totalFrames=0; jankFrames=0
            lastLogTimeMs = nowMs
          }
        }
    }
  }

  private fun requestHighRefreshRate() {
    runCatching {
      val currentDisplay =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          display
        } else {
          @Suppress("DEPRECATION")
          windowManager?.defaultDisplay
        }
      val bestMode = currentDisplay?.supportedModes?.maxByOrNull { it.refreshRate }
      if (bestMode != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val attrs = window.attributes
        if (attrs.preferredDisplayModeId != bestMode.modeId) {
          attrs.preferredDisplayModeId = bestMode.modeId
          window.attributes = attrs
        }
      }
    }
  }
}

