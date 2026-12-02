package com.example.data.local

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MindMusicApplication
import java.util.concurrent.TimeUnit

class LibrarySyncWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    if (!hasAudioPermission(applicationContext)) {
      return Result.success()
    }
    val app = applicationContext as? MindMusicApplication ?: return Result.success()
    return runCatching {
      app.container.libraryRepository.scanLocalLibrary()
      Result.success()
    }.getOrElse { err ->
      if (err is SecurityException) {
        Result.success()
      } else if (runAttemptCount < 3) {
        Result.retry()
      } else {
        Result.failure()
      }
    }
  }

  companion object {
    fun hasAudioPermission(context: Context): Boolean {
      val perm =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          Manifest.permission.READ_MEDIA_AUDIO
        } else {
          Manifest.permission.READ_EXTERNAL_STORAGE
        }
      return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }
  }
}

object LibrarySyncScheduler {
  const val PERIODIC_WORK_NAME = "mind_music_periodic_library_scan"
  const val ONE_TIME_WORK_NAME = "mind_music_immediate_library_scan"
  const val WORK_TAG = "mind_music_library_sync"

  fun buildPeriodicRequest(constraints: Constraints = Constraints.NONE): androidx.work.PeriodicWorkRequest =
    PeriodicWorkRequestBuilder<LibrarySyncWorker>(6, TimeUnit.HOURS)
      .setConstraints(constraints)
      .addTag(WORK_TAG)
      .build()

  fun schedulePeriodicSync(
    context: Context,
    constraints: Constraints = Constraints.NONE,
  ) {
    runCatching {
      val request = buildPeriodicRequest(constraints)
      WorkManager.getInstance(context.applicationContext)
        .enqueueUniquePeriodicWork(
          PERIODIC_WORK_NAME,
          ExistingPeriodicWorkPolicy.KEEP,
          request,
        )
    }
  }

  fun enqueueImmediateSync(context: Context) {
    runCatching {
      val request =
        OneTimeWorkRequestBuilder<LibrarySyncWorker>()
          .addTag(WORK_TAG)
          .build()
      WorkManager.getInstance(context.applicationContext)
        .enqueueUniqueWork(
          ONE_TIME_WORK_NAME,
          ExistingWorkPolicy.REPLACE,
          request,
        )
    }
  }
}
