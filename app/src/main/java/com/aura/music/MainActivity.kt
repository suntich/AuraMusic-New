package com.aura.music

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
  private var totalFrameDurationNs = 0L
  private var lastLogTimeMs = 0L

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    requestHighRefreshRate()
    enableEdgeToEdge()
    setupJankStats()
    setContent {
      AuraMusicRoot(viewModel = viewModel)
    }
  }

  override fun onResume() {
    super.onResume()
    runCatching { jankStats?.isTrackingEnabled = BuildConfig.DEBUG }
  }

  override fun onPause() {
    runCatching { jankStats?.isTrackingEnabled = false }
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
          totalFrameDurationNs += frameData.frameDurationUiNanos.coerceAtLeast(0L)
          val nowMs = System.currentTimeMillis()
          if (totalFrames >= 120L && nowMs - lastLogTimeMs >= 5000L) {
            val avgMs = (totalFrameDurationNs / totalFrames.toDouble()) / 1_000_000.0
            val jankPct = (jankFrames * 100.0) / totalFrames.toDouble()
            Log.d(
              "AuraJankStats",
              "frames=$totalFrames jank=$jankFrames (${"%.1f".format(jankPct)}%) avgFrame=${"%.2f".format(avgMs)}ms",
            )
            totalFrames = 0L
            jankFrames = 0L
            totalFrameDurationNs = 0L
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

