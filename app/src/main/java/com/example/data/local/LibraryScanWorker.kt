package com.example.data.local

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MindMusicApplication

class LibraryScanWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    return runCatching {
      val container = (applicationContext as MindMusicApplication).container
      container.libraryRepository.scanLocalLibrary()
      Result.success()
    }.getOrElse {
      Result.retry()
    }
  }
}
