package com.example.playback

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.core.preferences.UserPreferencesRepository
import com.example.data.local.MediaStoreScanner
import com.example.data.repository.LibraryRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioFocusStatus
import com.example.domain.model.AudioOutputDevice
import com.example.domain.model.MusicTrack
import com.example.domain.model.PLAYBACK_SPEED_PRESETS
import com.example.domain.model.PlaybackState
import com.example.domain.model.RepeatMode
import com.example.domain.model.SleepTimerState
import com.example.domain.model.SourceType
import com.example.domain.model.nextPlaybackSpeed
import com.example.playback.effects.AudioEffectsController
import com.example.playback.service.MindMusicService
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

class PlaybackCoordinator(
  private val context: Context,
  private val libraryRepository: LibraryRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val audioEffectsController: AudioEffectsController,
  private val mediaStoreScanner: MediaStoreScanner,
  private val audioFocusManager: HiFiAudioFocusManager = HiFiAudioFocusManager(context),
  private val beatHapticEngine: BeatHapticEngine = BeatHapticEngine(context),
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

  private val _playbackState = MutableStateFlow(PlaybackState(volumeFraction = readSystemVolumeFraction()))
  val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var mediaController: MediaController? = null
  private var progressJob: Job? = null
  private var sleepTimerJob: Job? = null
  private var fadeJob: Job? = null
  private var currentSettings: AppSettings = AppSettings()
  private var crossfadeTriggeredForTrackId: String? = null

  private var onOpenYouTubeTrack: ((MusicTrack) -> Unit)? = null

  private val deviceCallback =
    object : AudioDeviceCallback() {
      override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
        refreshAudioOutputDevice()
      }

      override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
        refreshAudioOutputDevice()
      }
    }

  private val noisyReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY &&
          currentSettings.pauseOnHeadphoneDisconnect
        ) {
          pauseIfPlaying()
        }
      }
    }

  init {
    refreshAudioOutputDevice()
    audioManager.registerAudioDeviceCallback(deviceCallback, null)
    runCatching {
      ContextCompat.registerReceiver(
        context,
        noisyReceiver,
        IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
        ContextCompat.RECEIVER_NOT_EXPORTED,
      )
    }

    scope.launch {
      audioEffectsController.fftSamples.collect { samples ->
        if (audioEffectsController.isLiveFft.value) {
          _playbackState.update { it.copy(visualizerSamples = samples, isLiveFftVisualizer = true) }
        }
      }
    }

    scope.launch {
      preferencesRepository.settingsFlow.collect { settings ->
        currentSettings = settings
        audioFocusManager.setDuckOnAudioFocusEnabled(settings.duckOnAudioFocus)
        audioEffectsController.setVolumeNormalizationEnabled(settings.volumeNormalization)
        if (!settings.beatHapticsEnabled) {
          beatHapticEngine.cancel()
        }
        _playbackState.update {
          it.copy(
            autoShuffleEnabled = settings.autoShuffleEnabled,
            waveformBarEnabled = settings.waveformBarEnabled,
            beatHapticsActive = settings.beatHapticsEnabled && beatHapticEngine.hasHardwareVibrator(),
          )
        }
      }
    }

    scope.launch {
      audioFocusManager.focusStatus.collect { status ->
        if (status == AudioFocusStatus.PAUSED_TRANSIENT || status == AudioFocusStatus.LOST) {
          beatHapticEngine.cancel()
        }
        _playbackState.update { it.copy(audioFocusStatus = status) }
      }
    }

    scope.launch {
      audioEffectsController.beatEvents.collect { beat ->
        val state = _playbackState.value
        val canPulse =
          currentSettings.beatHapticsEnabled &&
            state.isPlaying &&
            state.currentTrack?.sourceType == SourceType.LOCAL &&
            state.audioFocusStatus != AudioFocusStatus.PAUSED_TRANSIENT &&
            state.audioFocusStatus != AudioFocusStatus.LOST
        if (canPulse) {
          beatHapticEngine.triggerBeatPulse(
            beatIntensity = beat.intensity,
            userScale = currentSettings.beatHapticIntensity,
            bassEnergy = beat.bassEnergy,
            nowMs = beat.timestampMs,
          )
        }
      }
    }
  }

  fun setYouTubeNavigationCallback(callback: (MusicTrack) -> Unit) {
    onOpenYouTubeTrack = callback
  }

  fun connect() {
    if (controllerFuture != null) return
    val token = SessionToken(context, ComponentName(context, MindMusicService::class.java))
    val future = MediaController.Builder(context, token).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
        mediaController = controller
        attachControllerListener(controller)
        restoreSessionIfEmpty(controller)
        startProgressLoop()
      },
      MoreExecutors.directExecutor(),
    )
  }

  fun disconnect() {
    progressJob?.cancel()
    fadeJob?.cancel()
    controllerFuture?.let { MediaController.releaseFuture(it) }
    controllerFuture = null
    mediaController = null
  }

  private fun attachControllerListener(controller: MediaController) {
    controller.addListener(
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          if (!isPlaying) {
            audioEffectsController.resetStereoLevels()
            beatHapticEngine.cancel()
          }
          _playbackState.update {
            it.copy(
              isPlaying = isPlaying,
              errorMessage = null,
              beatPulse = if (isPlaying) it.beatPulse else 0f,
              bassEnergy = if (isPlaying) it.bassEnergy else 0f,
              leftChannelLevel = if (isPlaying) it.leftChannelLevel else 0f,
              rightChannelLevel = if (isPlaying) it.rightChannelLevel else 0f,
            )
          }
        }

        override fun onPlaybackStateChanged(state: Int) {
          _playbackState.update {
            it.copy(
              isBuffering = state == Player.STATE_BUFFERING,
              durationMs = controller.duration.coerceAtLeast(it.currentTrack?.durationMs ?: 0L),
            )
          }
          if (state == Player.STATE_ENDED && _playbackState.value.sleepTimer.stopAfterCurrentTrack) {
            controller.pause()
            cancelSleepTimer()
          }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
          val trackId = mediaItem?.mediaId ?: return
          crossfadeTriggeredForTrackId = null
          val queue = _playbackState.value.queue
          val idx = queue.indexOfFirst { it.id == trackId }
          val track = queue.getOrNull(idx)
          if (track != null) {
            audioEffectsController.setSourceSupport(track.sourceType == SourceType.LOCAL)
            audioEffectsController.resetNormalizationForNewTrack()
            _playbackState.update {
              it.copy(
                currentTrack = track,
                currentQueueIndex = idx,
                durationMs = track.durationMs,
                positionMs = 0L,
              )
            }
            scope.launch {
              libraryRepository.recordPlayback(track, 0L)
              persistCurrentSession()
            }
          }
          if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
            _playbackState.value.sleepTimer.stopAfterCurrentTrack
          ) {
            controller.pause()
            cancelSleepTimer()
            return
          }
          if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
            val fadeInMs =
              when {
                !currentSettings.gaplessPlayback && currentSettings.crossfadeMs > 0 ->
                  minOf(currentSettings.crossfadeMs, 3000)
                currentSettings.fadeTransitionsEnabled && currentSettings.fadeDurationMs > 0 ->
                  currentSettings.fadeDurationMs
                else -> 0
              }
            if (fadeInMs > 0) {
              triggerFadeIn(controller, fadeInMs)
            }
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          _playbackState.update {
            it.copy(
              isPlaying = false,
              errorMessage = "Playback failed: ${error.localizedMessage ?: "Unsupported or missing audio file"}",
            )
          }
        }
      }
    )
  }

  private fun restoreSessionIfEmpty(controller: MediaController) {
    if (controller.mediaItemCount > 0) {
      val currentId = controller.currentMediaItem?.mediaId
      scope.launch {
        val session = preferencesRepository.playbackSessionFlow.first()
        val tracks = libraryRepository.getTracksByIds(session.queueTrackIds)
        val idx = tracks.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        _playbackState.update {
          it.copy(
            queue = tracks,
            currentQueueIndex = idx,
            currentTrack = tracks.getOrNull(idx),
            isPlaying = controller.isPlaying,
            shuffleEnabled = controller.shuffleModeEnabled,
            repeatMode = mapFromMedia3Repeat(controller.repeatMode),
          )
        }
      }
      return
    }

    scope.launch {
      val settings = preferencesRepository.settingsFlow.first()
      currentSettings = settings
      if (!settings.resumePlayback) return@launch
      val session = preferencesRepository.playbackSessionFlow.first()
      if (session.queueTrackIds.isEmpty()) return@launch

      val tracks =
        libraryRepository.getTracksByIds(session.queueTrackIds)
          .filter { it.sourceType == SourceType.LOCAL && mediaStoreScanner.isLocalUriAccessible(it.localUri) }
      if (tracks.isEmpty()) return@launch

      val startIdx = tracks.indexOfFirst { it.id == session.lastTrackId }.coerceAtLeast(0)
      controller.setMediaItems(tracks.map { it.toMediaItem() }, startIdx, session.lastPositionMs)
      controller.shuffleModeEnabled = session.shuffleEnabled
      controller.repeatMode = mapToMedia3Repeat(session.repeatMode)
      controller.setPlaybackSpeed(_playbackState.value.playbackSpeed)
      controller.prepare()
      controller.pause()

      _playbackState.update {
        it.copy(
          queue = tracks,
          currentQueueIndex = startIdx,
          currentTrack = tracks[startIdx],
          positionMs = session.lastPositionMs,
          durationMs = tracks[startIdx].durationMs,
          shuffleEnabled = session.shuffleEnabled,
          repeatMode = session.repeatMode,
        )
      }
    }
  }

  fun playTrack(track: MusicTrack, contextQueue: List<MusicTrack> = listOf(track)) {
    if (track.sourceType == SourceType.YOUTUBE_EMBEDDED) {
      fadeJob?.cancel()
      mediaController?.pause()
      audioEffectsController.setSourceSupport(false)
      audioEffectsController.resetStereoLevels()
      _playbackState.update {
        it.copy(
          currentTrack = track,
          isPlaying = false,
          errorMessage = null,
          isLiveFftVisualizer = false,
          leftChannelLevel = 0f,
          rightChannelLevel = 0f,
        )
      }
      scope.launch { libraryRepository.recordPlayback(track, 0L) }
      onOpenYouTubeTrack?.invoke(track)
      return
    }

    if (track.sourceType == SourceType.LICENSED_STREAMING) {
      _playbackState.update {
        it.copy(
          errorMessage = "Apple MusicKit Android SDK & active subscriber authorization required for streaming playback."
        )
      }
      return
    }

    if (!mediaStoreScanner.isLocalUriAccessible(track.localUri)) {
      _playbackState.update {
        it.copy(errorMessage = "Audio file is no longer accessible on device storage.")
      }
      return
    }

    val rawLocalQueue =
      contextQueue.filter { it.sourceType == SourceType.LOCAL && it.localUri != null }
        .ifEmpty { listOf(track) }

    scope.launch {
      val finalQueue =
        if (currentSettings.autoShuffleEnabled && rawLocalQueue.size > 1) {
          val stats = libraryRepository.getTrackPlayStats()
          val recentIds = libraryRepository.recentHistoryFlow.first().take(8).map { it.track.id }
          SmartShuffleEngine.buildWeightedQueue(
            candidates = rawLocalQueue,
            playStats = stats,
            recentTrackIds = recentIds,
            anchorTrack = track,
          )
        } else {
          rawLocalQueue
        }

      val startIndex = finalQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
      audioEffectsController.setSourceSupport(true)
      audioEffectsController.resetNormalizationForNewTrack()
      _playbackState.update {
        it.copy(
          queue = finalQueue,
          currentQueueIndex = startIndex,
          currentTrack = finalQueue[startIndex],
          errorMessage = null,
        )
      }

      val controller = mediaController
      if (controller != null) {
        audioFocusManager.requestAudioFocusForPlayback()
        val fadeMs = if (currentSettings.fadeTransitionsEnabled) currentSettings.fadeDurationMs else 0
        if (controller.isPlaying && fadeMs > 0) {
          fadeJob?.cancel()
          fadeJob =
            scope.launch {
              rampControllerVolume(controller, controller.volume, 0.05f, minOf(fadeMs, 240))
              controller.setMediaItems(finalQueue.map { it.toMediaItem() }, startIndex, 0L)
              controller.setPlaybackSpeed(_playbackState.value.playbackSpeed)
              controller.prepare()
              controller.play()
              rampControllerVolume(controller, 0.05f, 1f, fadeMs)
            }
        } else {
          controller.setMediaItems(finalQueue.map { it.toMediaItem() }, startIndex, 0L)
          controller.setPlaybackSpeed(_playbackState.value.playbackSpeed)
          setTransitionVolume(controller, if (fadeMs > 0) 0f else 1f)
          controller.prepare()
          controller.play()
          if (fadeMs > 0) {
            triggerFadeIn(controller, fadeMs)
          }
        }
      }
      libraryRepository.recordPlayback(finalQueue[startIndex], 0L)
      persistCurrentSession()
    }
  }

  fun playNext(track: MusicTrack) {
    if (track.sourceType != SourceType.LOCAL || track.localUri == null) {
      _playbackState.update { it.copy(errorMessage = "Only local audio tracks can join the background Media3 queue.") }
      return
    }
    val currentQueue = _playbackState.value.queue.toMutableList()
    if (currentQueue.isEmpty()) {
      playTrack(track)
      return
    }
    val insertIndex = (_playbackState.value.currentQueueIndex + 1).coerceIn(0, currentQueue.size)
    currentQueue.add(insertIndex, track)
    mediaController?.addMediaItem(insertIndex, track.toMediaItem())
    _playbackState.update { it.copy(queue = currentQueue) }
    scope.launch { persistCurrentSession() }
  }

  fun addToQueue(track: MusicTrack) {
    if (track.sourceType != SourceType.LOCAL || track.localUri == null) {
      _playbackState.update { it.copy(errorMessage = "Only local audio tracks can join the background Media3 queue.") }
      return
    }
    val currentQueue = _playbackState.value.queue.toMutableList()
    if (currentQueue.isEmpty()) {
      playTrack(track)
      return
    }
    currentQueue.add(track)
    mediaController?.addMediaItem(track.toMediaItem())
    _playbackState.update { it.copy(queue = currentQueue) }
    scope.launch { persistCurrentSession() }
  }

  fun moveQueueItem(fromIndex: Int, toIndex: Int) {
    val queue = _playbackState.value.queue.toMutableList()
    if (fromIndex !in queue.indices || toIndex !in queue.indices || fromIndex == toIndex) return
    val moved = queue.removeAt(fromIndex)
    queue.add(toIndex, moved)
    mediaController?.moveMediaItem(fromIndex, toIndex)

    val oldCurrent = _playbackState.value.currentQueueIndex
    val newCurrent =
      when {
        oldCurrent == fromIndex -> toIndex
        fromIndex < oldCurrent && toIndex >= oldCurrent -> oldCurrent - 1
        fromIndex > oldCurrent && toIndex <= oldCurrent -> oldCurrent + 1
        else -> oldCurrent
      }
    _playbackState.update {
      it.copy(
        queue = queue,
        currentQueueIndex = newCurrent,
        currentTrack = queue.getOrNull(newCurrent),
      )
    }
    scope.launch { persistCurrentSession() }
  }

  fun removeFromQueue(index: Int) {
    val queue = _playbackState.value.queue.toMutableList()
    if (index !in queue.indices) return
    queue.removeAt(index)
    mediaController?.removeMediaItem(index)
    val newIdx =
      when {
        queue.isEmpty() -> -1
        index < _playbackState.value.currentQueueIndex -> _playbackState.value.currentQueueIndex - 1
        index == _playbackState.value.currentQueueIndex ->
          _playbackState.value.currentQueueIndex.coerceAtMost(queue.lastIndex)
        else -> _playbackState.value.currentQueueIndex
      }
    _playbackState.update {
      it.copy(
        queue = queue,
        currentQueueIndex = newIdx,
        currentTrack = queue.getOrNull(newIdx),
      )
    }
    scope.launch { persistCurrentSession() }
  }

  fun clearQueue() {
    fadeJob?.cancel()
    mediaController?.clearMediaItems()
    mediaController?.stop()
    audioEffectsController.resetStereoLevels()
    _playbackState.update {
      it.copy(
        queue = emptyList(),
        currentQueueIndex = -1,
        currentTrack = null,
        isPlaying = false,
        positionMs = 0L,
        durationMs = 0L,
        leftChannelLevel = 0f,
        rightChannelLevel = 0f,
      )
    }
    scope.launch { persistCurrentSession() }
  }

  fun skipToQueueIndex(index: Int) {
    val queue = _playbackState.value.queue
    if (index !in queue.indices) return
    audioEffectsController.resetNormalizationForNewTrack()
    val controller = mediaController
    if (controller != null) {
      audioFocusManager.requestAudioFocusForPlayback()
      val fadeMs = if (currentSettings.fadeTransitionsEnabled) currentSettings.fadeDurationMs else 0
      if (fadeMs > 0) {
        fadeJob?.cancel()
        fadeJob =
          scope.launch {
            if (controller.isPlaying) {
              rampControllerVolume(controller, controller.volume, 0.05f, minOf(fadeMs, 240))
            } else {
              setTransitionVolume(controller, 0f)
            }
            controller.seekToDefaultPosition(index)
            controller.play()
            rampControllerVolume(controller, 0.05f, 1f, fadeMs)
          }
      } else {
        setTransitionVolume(controller, 1f)
        controller.seekToDefaultPosition(index)
        controller.play()
      }
    }
    _playbackState.update {
      it.copy(
        currentQueueIndex = index,
        currentTrack = queue[index],
      )
    }
  }

  fun togglePlayPause() {
    val controller = mediaController ?: return
    val fadeMs = if (currentSettings.fadeTransitionsEnabled) currentSettings.fadeDurationMs else 0
    if (controller.isPlaying) {
      fadeJob?.cancel()
      if (fadeMs > 0) {
        fadeJob =
          scope.launch {
            rampControllerVolume(controller, controller.volume, 0f, fadeMs)
            controller.pause()
            setTransitionVolume(controller, 1f)
          }
      } else {
        controller.pause()
      }
    } else {
      audioFocusManager.requestAudioFocusForPlayback()
      val queue = _playbackState.value.queue
      if (controller.mediaItemCount == 0 && queue.isNotEmpty()) {
        val idx = _playbackState.value.currentQueueIndex.coerceIn(0, queue.lastIndex)
        controller.setMediaItems(queue.map { it.toMediaItem() }, idx, _playbackState.value.positionMs)
        controller.prepare()
      } else if (controller.playbackState == Player.STATE_IDLE && queue.isNotEmpty()) {
        controller.prepare()
      }
      if (fadeMs > 0) {
        setTransitionVolume(controller, 0f)
        controller.play()
        triggerFadeIn(controller, fadeMs)
      } else {
        setTransitionVolume(controller, 1f)
        controller.play()
      }
    }
  }

  fun pauseIfPlaying() {
    fadeJob?.cancel()
    mediaController?.let { setTransitionVolume(it, 1f) }
    mediaController?.pause()
    audioEffectsController.resetStereoLevels()
    beatHapticEngine.cancel()
    _playbackState.update {
      it.copy(
        beatPulse = 0f,
        bassEnergy = 0f,
        leftChannelLevel = 0f,
        rightChannelLevel = 0f,
      )
    }
  }

  fun next() {
    val controller = mediaController ?: return
    val switchAction: () -> Unit = {
      when {
        controller.hasNextMediaItem() -> controller.seekToNextMediaItem()
        controller.mediaItemCount > 1 -> controller.seekToDefaultPosition(0)
        else -> Unit
      }
    }
    val fadeMs = if (currentSettings.fadeTransitionsEnabled) currentSettings.fadeDurationMs else 0
    if (fadeMs > 0 && controller.isPlaying) {
      fadeJob?.cancel()
      fadeJob =
        scope.launch {
          rampControllerVolume(controller, controller.volume, 0.05f, minOf(fadeMs, 240))
          switchAction()
          rampControllerVolume(controller, 0.05f, 1f, fadeMs)
        }
    } else {
      setTransitionVolume(controller, 1f)
      switchAction()
    }
  }

  fun previous() {
    val controller = mediaController ?: return
    val switchAction: () -> Unit = {
      when {
        controller.currentPosition > 3500L -> controller.seekTo(0L)
        controller.hasPreviousMediaItem() -> controller.seekToPreviousMediaItem()
        else -> controller.seekTo(0L)
      }
    }
    val fadeMs = if (currentSettings.fadeTransitionsEnabled) currentSettings.fadeDurationMs else 0
    if (fadeMs > 0 && controller.isPlaying) {
      fadeJob?.cancel()
      fadeJob =
        scope.launch {
          rampControllerVolume(controller, controller.volume, 0.05f, minOf(fadeMs, 240))
          switchAction()
          rampControllerVolume(controller, 0.05f, 1f, fadeMs)
        }
    } else {
      setTransitionVolume(controller, 1f)
      switchAction()
    }
  }

  fun seekTo(positionMs: Long) {
    val dur = _playbackState.value.durationMs
    val clamped =
      if (dur > 0L) positionMs.coerceIn(0L, dur)
      else positionMs.coerceAtLeast(0L)
    mediaController?.seekTo(clamped)
    _playbackState.update { it.copy(positionMs = clamped) }
  }

  fun setPlaybackSpeed(speed: Float) {
    val normalized =
      PLAYBACK_SPEED_PRESETS.minByOrNull { preset -> abs(preset - speed) } ?: 1.0f
    mediaController?.setPlaybackSpeed(normalized)
    _playbackState.update { it.copy(playbackSpeed = normalized) }
  }

  fun cyclePlaybackSpeed() {
    setPlaybackSpeed(nextPlaybackSpeed(_playbackState.value.playbackSpeed))
  }

  fun toggleShuffle() {
    val nextVal = !_playbackState.value.shuffleEnabled
    mediaController?.shuffleModeEnabled = nextVal
    _playbackState.update { it.copy(shuffleEnabled = nextVal) }
    scope.launch { persistCurrentSession() }
  }

  fun toggleAutoShuffle(libraryTracks: List<MusicTrack> = emptyList()) {
    val nextEnabled = !_playbackState.value.autoShuffleEnabled
    _playbackState.update { it.copy(autoShuffleEnabled = nextEnabled) }
    scope.launch {
      preferencesRepository.setAutoShuffleEnabled(nextEnabled)
      if (!nextEnabled) return@launch

      val state = _playbackState.value
      val localLibrary =
        libraryTracks.filter { it.sourceType == SourceType.LOCAL && it.localUri != null }
      val pool =
        if (localLibrary.size >= state.queue.size) localLibrary
        else state.queue.filter { it.sourceType == SourceType.LOCAL && it.localUri != null }

      if (pool.isEmpty()) return@launch
      val stats = libraryRepository.getTrackPlayStats()
      val recentIds = libraryRepository.recentHistoryFlow.first().take(8).map { it.track.id }

      val currentTrack = state.currentTrack?.takeIf { it.sourceType == SourceType.LOCAL }
      val weightedQueue =
        SmartShuffleEngine.buildWeightedQueue(
          candidates = pool,
          playStats = stats,
          recentTrackIds = recentIds,
          anchorTrack = currentTrack,
        )

      if (currentTrack != null && state.queue.isNotEmpty()) {
        val controller = mediaController
        val currentIdx = state.currentQueueIndex
        if (controller != null && currentIdx in 0 until controller.mediaItemCount) {
          // Keep current item undisturbed while replacing upcoming items in weighted order
          val afterCount = controller.mediaItemCount - 1 - currentIdx
          if (afterCount > 0) {
            controller.removeMediaItems(currentIdx + 1, controller.mediaItemCount)
          }
          if (currentIdx > 0) {
            controller.removeMediaItems(0, currentIdx)
          }
          val upcoming = weightedQueue.drop(1)
          if (upcoming.isNotEmpty()) {
            controller.addMediaItems(upcoming.map { it.toMediaItem() })
          }
        }
        _playbackState.update {
          it.copy(
            queue = weightedQueue,
            currentQueueIndex = 0,
            currentTrack = weightedQueue.firstOrNull(),
          )
        }
        persistCurrentSession()
      } else {
        weightedQueue.firstOrNull()?.let { first -> playTrack(first, weightedQueue) }
      }
    }
  }

  fun setWaveformBarEnabled(enabled: Boolean) {
    _playbackState.update { it.copy(waveformBarEnabled = enabled) }
    scope.launch { preferencesRepository.setWaveformBarEnabled(enabled) }
  }

  fun toggleWaveformBar() {
    setWaveformBarEnabled(!_playbackState.value.waveformBarEnabled)
  }

  fun cycleRepeatMode() {
    val nextMode =
      when (_playbackState.value.repeatMode) {
        RepeatMode.OFF -> RepeatMode.ALL
        RepeatMode.ALL -> RepeatMode.ONE
        RepeatMode.ONE -> RepeatMode.OFF
      }
    mediaController?.repeatMode = mapToMedia3Repeat(nextMode)
    _playbackState.update { it.copy(repeatMode = nextMode) }
    scope.launch {
      preferencesRepository.setRepeatMode(nextMode)
      persistCurrentSession()
    }
  }

  fun setVolumeFraction(fraction: Float) {
    val clamped = fraction.coerceIn(0f, 1f)
    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    if (maxVol > 0) {
      val targetIndex = (clamped * maxVol).roundToInt().coerceIn(0, maxVol)
      runCatching {
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, 0)
      }
    }
    mediaController?.let { setTransitionVolume(it, 1f) }
    _playbackState.update { it.copy(volumeFraction = clamped) }
  }

  fun refreshSystemVolume() {
    _playbackState.update { it.copy(volumeFraction = readSystemVolumeFraction()) }
  }

  fun updateFavoriteInState(trackId: String, isFavorite: Boolean) {
    _playbackState.update { state ->
      state.copy(
        currentTrack =
          if (state.currentTrack?.id == trackId) {
            state.currentTrack.copy(
              isFavorite = isFavorite,
              isPinnedFavorite = if (isFavorite) state.currentTrack.isPinnedFavorite else false,
            )
          } else {
            state.currentTrack
          },
        queue =
          state.queue.map {
            if (it.id == trackId) {
              it.copy(
                isFavorite = isFavorite,
                isPinnedFavorite = if (isFavorite) it.isPinnedFavorite else false,
              )
            } else {
              it
            }
          },
      )
    }
  }

  fun updatePinInState(trackId: String, isPinned: Boolean) {
    _playbackState.update { state ->
      state.copy(
        currentTrack =
          if (state.currentTrack?.id == trackId) {
            state.currentTrack.copy(
              isPinnedFavorite = isPinned,
              isFavorite = if (isPinned) true else state.currentTrack.isFavorite,
            )
          } else {
            state.currentTrack
          },
        queue =
          state.queue.map {
            if (it.id == trackId) {
              it.copy(
                isPinnedFavorite = isPinned,
                isFavorite = if (isPinned) true else it.isFavorite,
              )
            } else {
              it
            }
          },
      )
    }
  }

  fun updateTrackMetadataInState(trackId: String, title: String, artist: String, album: String) {
    _playbackState.update { state ->
      state.copy(
        currentTrack =
          if (state.currentTrack?.id == trackId) {
            state.currentTrack.copy(title = title, artist = artist, album = album)
          } else {
            state.currentTrack
          },
        queue =
          state.queue.map {
            if (it.id == trackId) it.copy(title = title, artist = artist, album = album) else it
          },
      )
    }
  }

  fun updateTrackLyricsInState(trackId: String, lyrics: String) {
    _playbackState.update { state ->
      state.copy(
        currentTrack =
          if (state.currentTrack?.id == trackId) {
            state.currentTrack.copy(lyrics = lyrics)
          } else {
            state.currentTrack
          },
        queue = state.queue.map { if (it.id == trackId) it.copy(lyrics = lyrics) else it },
      )
    }
  }

  fun startSleepTimer(minutes: Int, fadeOut: Boolean = true) {
    sleepTimerJob?.cancel()
    if (minutes <= 0) {
      cancelSleepTimer()
      return
    }
    val totalSec = minutes * 60L
    _playbackState.update {
      it.copy(sleepTimer = SleepTimerState(isActive = true, remainingSeconds = totalSec, fadeOutEnabled = fadeOut))
    }
    sleepTimerJob =
      scope.launch {
        var remaining = totalSec
        while (remaining > 0 && isActive) {
          delay(1000L)
          remaining -= 1L
          if (fadeOut && remaining in 1..5) {
            mediaController?.let { setTransitionVolume(it, (remaining / 5f).coerceIn(0.15f, 1f)) }
          }
          _playbackState.update {
            it.copy(sleepTimer = it.sleepTimer.copy(remainingSeconds = remaining))
          }
        }
        if (isActive) {
          mediaController?.pause()
          mediaController?.let { setTransitionVolume(it, 1f) }
          cancelSleepTimer()
        }
      }
  }

  fun setStopAfterCurrentTrack(enabled: Boolean) {
    sleepTimerJob?.cancel()
    _playbackState.update {
      it.copy(
        sleepTimer = SleepTimerState(isActive = enabled, remainingSeconds = 0L, stopAfterCurrentTrack = enabled)
      )
    }
  }

  fun cancelSleepTimer() {
    sleepTimerJob?.cancel()
    mediaController?.let { setTransitionVolume(it, 1f) }
    _playbackState.update { it.copy(sleepTimer = SleepTimerState()) }
  }

  fun clearError() {
    _playbackState.update { it.copy(errorMessage = null) }
  }

  fun refreshAudioOutputDevice() {
    val devices = getConnectedAudioDevices()
    val preferred =
      devices.firstOrNull { it.isBluetooth }
        ?: devices.firstOrNull { it.isWired }
        ?: devices.firstOrNull()
    _playbackState.update { it.copy(activeOutputDevice = preferred) }
  }

  fun getConnectedAudioDevices(): List<AudioOutputDevice> {
    val rawDevices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    return rawDevices.mapNotNull { dev ->
      val type = dev.type
      val isBt =
        type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
          type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
          (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET)
      val isWired =
        type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
          type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
          type == AudioDeviceInfo.TYPE_USB_HEADSET
      val isSpeaker = type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
      if (!isBt && !isWired && !isSpeaker) return@mapNotNull null

      val typeLabel =
        when {
          isBt -> "Bluetooth Audio"
          isWired -> "Wired Headphones"
          else -> "Device Speaker"
        }
      val name = dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: typeLabel
      AudioOutputDevice(
        id = dev.id,
        name = name,
        typeLabel = typeLabel,
        isBluetooth = isBt,
        isWired = isWired,
      )
    }.distinctBy { it.typeLabel to it.name }
  }

  private fun setTransitionVolume(controller: MediaController, gain: Float) {
    audioFocusManager.setTransitionGain(gain)
    controller.volume = audioFocusManager.computeEffectiveVolume(gain)
  }

  private fun triggerFadeIn(controller: MediaController, durationMs: Int) {
    fadeJob?.cancel()
    fadeJob =
      scope.launch {
        rampControllerVolume(controller, 0.05f, 1f, durationMs)
      }
  }

  private suspend fun rampControllerVolume(
    controller: MediaController,
    from: Float,
    to: Float,
    durationMs: Int,
  ) {
    val clampedDuration = durationMs.coerceIn(0, 4000)
    if (clampedDuration < 40) {
      setTransitionVolume(controller, to.coerceIn(0f, 1f))
      return
    }
    val steps = (clampedDuration / 30).coerceIn(6, 24)
    val stepDelayMs = (clampedDuration / steps).toLong().coerceAtLeast(16L)
    for (i in 1..steps) {
      val fraction = i.toFloat() / steps.toFloat()
      val nextGain = (from + (to - from) * fraction).coerceIn(0f, 1f)
      setTransitionVolume(controller, nextGain)
      delay(stepDelayMs)
    }
    setTransitionVolume(controller, to.coerceIn(0f, 1f))
  }

  private fun startProgressLoop() {
    progressJob?.cancel()
    progressJob =
      scope.launch {
        var tick = 0
        while (isActive) {
          val controller = mediaController
          val activeTrack = _playbackState.value.currentTrack
          if (controller != null && activeTrack?.sourceType == SourceType.LOCAL) {
            val pos = controller.currentPosition.coerceAtLeast(0L)
            val dur = controller.duration.coerceAtLeast(activeTrack.durationMs)
            val crossfadeMs = currentSettings.crossfadeMs
            if (!currentSettings.gaplessPlayback &&
              crossfadeMs > 0 &&
              controller.isPlaying &&
              dur > crossfadeMs + 1000L &&
              controller.hasNextMediaItem() &&
              !_playbackState.value.sleepTimer.stopAfterCurrentTrack
            ) {
              val remainingMs = dur - pos
              if (remainingMs in 200L..crossfadeMs.toLong() &&
                crossfadeTriggeredForTrackId != activeTrack.id
              ) {
                crossfadeTriggeredForTrackId = activeTrack.id
                fadeJob?.cancel()
                fadeJob =
                  scope.launch {
                    val outMs = minOf(crossfadeMs / 2, 2000).coerceAtLeast(180)
                    rampControllerVolume(controller, controller.volume, 0.1f, outMs)
                    if (controller.hasNextMediaItem()) {
                      controller.seekToNextMediaItem()
                      rampControllerVolume(controller, 0.1f, 1f, minOf(crossfadeMs / 2, 2500))
                    } else {
                      setTransitionVolume(controller, 1f)
                    }
                  }
              }
            }

            val nowMs = System.currentTimeMillis()
            val telemetry = audioEffectsController.getRealtimeTelemetry(nowMs)
            val hasLiveMedia3 = controller.isPlaying && telemetry.isFresh(nowMs)
            val hasHardwareFft = audioEffectsController.isLiveFft.value

            val activeSpectrum =
              when {
                hasLiveMedia3 -> telemetry.spectrumBars
                hasHardwareFft -> _playbackState.value.visualizerSamples
                controller.isPlaying -> generatePlaybackMotionBars(tick)
                else -> List(24) { 0.08f }
              }

            val activeWaveform =
              when {
                hasLiveMedia3 -> telemetry.waveformPoints
                controller.isPlaying -> generatePlaybackWaveform(tick, activeSpectrum)
                else -> List(32) { 0f }
              }

            val activeBassEnergy =
              when {
                hasLiveMedia3 -> telemetry.bassEnergy
                controller.isPlaying -> activeSpectrum.take(5).average().toFloat().coerceIn(0f, 1f)
                else -> 0f
              }

            val activeBeatPulse =
              when {
                hasLiveMedia3 -> telemetry.beatPulse
                controller.isPlaying -> ((activeBassEnergy - 0.35f) * 1.4f).coerceIn(0f, 0.85f)
                else -> 0f
              }

            val (stereoLeft, stereoRight) =
              if (controller.isPlaying) {
                val (procL, procR) = audioEffectsController.getStereoOutputLevels()
                if (procL > 0f || procR > 0f) {
                  procL to procR
                } else if (hasHardwareFft && activeSpectrum.isNotEmpty()) {
                  val lowMid = activeSpectrum.take(12).average().toFloat().coerceIn(0f, 1f)
                  val midHigh = activeSpectrum.drop(12).ifEmpty { activeSpectrum }.average().toFloat().coerceIn(0f, 1f)
                  lowMid to midHigh
                } else {
                  0f to 0f
                }
              } else {
                0f to 0f
              }

            _playbackState.update {
              it.copy(
                positionMs = pos,
                durationMs = dur,
                isPlaying = controller.isPlaying,
                visualizerSamples = activeSpectrum,
                waveformSamples = activeWaveform,
                isLiveFftVisualizer = hasLiveMedia3 || hasHardwareFft,
                beatPulse = activeBeatPulse,
                bassEnergy = activeBassEnergy,
                estimatedBpm = if (hasLiveMedia3) telemetry.estimatedBpm else it.estimatedBpm,
                beatHapticsActive = currentSettings.beatHapticsEnabled && beatHapticEngine.hasHardwareVibrator(),
                leftChannelLevel = stereoLeft,
                rightChannelLevel = stereoRight,
              )
            }
            if (tick % 14 == 0 && controller.isPlaying) {
              persistCurrentSession()
            }
          }
          tick++
          val activeDelay =
            when {
              controller?.isPlaying != true -> 140L
              currentSettings.reduceMotion -> 140L
              currentSettings.visualizerFrameRateFps >= 55 -> 33L
              currentSettings.visualizerFrameRateFps >= 25 -> 66L
              else -> 110L
            }
          delay(activeDelay)
        }
      }
  }

  private fun generatePlaybackMotionBars(tick: Int): List<Float> =
    List(24) { idx ->
      val phase = tick * 0.25 + idx * 0.45
      val wave = abs(sin(phase) * 0.65 + sin(phase * 0.5 + PI / 3) * 0.25)
      wave.toFloat().coerceIn(0.10f, 0.95f)
    }

  private fun generatePlaybackWaveform(tick: Int, spectrum: List<Float>): List<Float> =
    List(32) { idx ->
      val energy = spectrum.getOrElse((idx * spectrum.size) / 32) { 0.3f }
      val phase = tick * 0.35 + idx * 0.42
      (sin(phase) * 0.7 + sin(phase * 0.45 + 1.1) * 0.3).toFloat() * energy
    }

  private suspend fun persistCurrentSession() {
    val state = _playbackState.value
    val localIds = state.queue.filter { it.sourceType == SourceType.LOCAL }.map { it.id }
    preferencesRepository.savePlaybackSession(
      trackId = state.currentTrack?.takeIf { it.sourceType == SourceType.LOCAL }?.id,
      positionMs = state.positionMs,
      queueIds = localIds,
      shuffleEnabled = state.shuffleEnabled,
      repeatMode = state.repeatMode,
    )
  }

  private fun readSystemVolumeFraction(): Float {
    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    if (maxVol <= 0) return 0.7f
    val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    return (current.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
  }

  private fun MusicTrack.toMediaItem(): MediaItem =
    MediaItem.Builder()
      .setMediaId(id)
      .setUri(localUri)
      .setMediaMetadata(
        MediaMetadata.Builder()
          .setTitle(title)
          .setArtist(artist)
          .setAlbumTitle(album)
          .setArtworkUri(artworkUri?.let { Uri.parse(it) })
          .build()
      )
      .build()

  private fun mapToMedia3Repeat(mode: RepeatMode): Int =
    when (mode) {
      RepeatMode.OFF -> Player.REPEAT_MODE_OFF
      RepeatMode.ALL -> Player.REPEAT_MODE_ALL
      RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

  private fun mapFromMedia3Repeat(mode: Int): RepeatMode =
    when (mode) {
      Player.REPEAT_MODE_ALL -> RepeatMode.ALL
      Player.REPEAT_MODE_ONE -> RepeatMode.ONE
      else -> RepeatMode.OFF
    }
}
