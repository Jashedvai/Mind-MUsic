package com.example

import android.app.Application
import com.example.data.local.LibrarySyncScheduler

class MindMusicApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    container.preloadBackendUrl()
    LibrarySyncScheduler.schedulePeriodicSync(this)
  }
}
