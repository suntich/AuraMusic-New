package com.aura.music

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.aura.music.navigation.AuraMusicRoot

class MainActivity : ComponentActivity() {
  private val viewModel: AuraMusicViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    requestHighRefreshRate()
    enableEdgeToEdge()
    setContent {
      AuraMusicRoot(viewModel = viewModel)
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

