package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.aura.music.AuraMusicViewModel
import com.aura.music.navigation.AuraMusicRoot

class MainActivity : ComponentActivity() {
  private val viewModel: AuraMusicViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      AuraMusicRoot(viewModel = viewModel)
    }
  }
}
