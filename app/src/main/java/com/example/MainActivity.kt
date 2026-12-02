package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.app.navigation.MindMusicApp

class MainActivity : ComponentActivity() {

  private val container: AppContainer
    get() = (application as MindMusicApplication).container

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MindMusicApp(container = container)
    }
  }

  override fun onStart() {
    super.onStart()
    container.playbackCoordinator.connect()
  }

  override fun onResume() {
    super.onResume()
    container.playbackCoordinator.refreshSystemVolume()
    container.playbackCoordinator.refreshAudioOutputDevice()
  }

  override fun onStop() {
    super.onStop()
    container.playbackCoordinator.disconnect()
  }
}
