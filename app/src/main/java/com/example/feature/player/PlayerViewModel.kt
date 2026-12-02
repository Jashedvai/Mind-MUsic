package com.example.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.preferences.StoredEqualizerPrefs
import com.example.core.preferences.UserPreferencesRepository
import com.example.data.repository.LibraryRepository
import com.example.domain.model.AnimationIntensity
import com.example.domain.model.AppSettings
import com.example.domain.model.ArtworkStyle
import com.example.domain.model.AudioOutputDevice
import com.example.domain.model.EqualizerPreset
import com.example.domain.model.EqualizerState
import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackState
import com.example.domain.model.PlayerVisualMode
import com.example.domain.model.TimeWarpPreset
import com.example.domain.model.VisualPreset
import com.example.domain.model.VisualizerMode
import com.example.playback.PlaybackCoordinator
import com.example.playback.effects.AudioEffectsController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PlayerViewModel(
  private val playbackCoordinator: PlaybackCoordinator,
  private val audioEffectsController: AudioEffectsController,
  private val libraryRepository: LibraryRepository,
  private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

  val playbackState: StateFlow<PlaybackState> = playbackCoordinator.playbackState
  val equalizerState: StateFlow<EqualizerState> = audioEffectsController.state

  private val _connectedDevices = MutableStateFlow<List<AudioOutputDevice>>(emptyList())
  val connectedDevices: StateFlow<List<AudioOutputDevice>> = _connectedDevices.asStateFlow()

  private val _previewSettings = MutableStateFlow<AppSettings?>(null)
  val previewSettings: StateFlow<AppSettings?> = _previewSettings.asStateFlow()

  init {
    viewModelScope.launch {
      val savedEq = preferencesRepository.equalizerPrefsFlow.first()
      audioEffectsController.setEnabled(savedEq.enabled)
      audioEffectsController.applyPreset(
        EqualizerPreset(
          name = savedEq.presetName,
          bandLevelsMb = savedEq.bandLevelsMb,
          bassBoostStrength = savedEq.bassStrength,
          trebleBoostMb = savedEq.trebleMb,
          balance = savedEq.balance,
        )
      )
    }

    viewModelScope.launch {
      libraryRepository.customPresetsFlow.collect { presets ->
        audioEffectsController.updateCustomPresets(presets)
      }
    }

    refreshAudioDevices()
  }

  fun playTrack(track: MusicTrack, queue: List<MusicTrack> = listOf(track)) =
    playbackCoordinator.playTrack(track, queue)

  fun playNext(track: MusicTrack) = playbackCoordinator.playNext(track)
  fun addToQueue(track: MusicTrack) = playbackCoordinator.addToQueue(track)
  fun moveQueueItem(fromIndex: Int, toIndex: Int) = playbackCoordinator.moveQueueItem(fromIndex, toIndex)
  fun removeFromQueue(index: Int) = playbackCoordinator.removeFromQueue(index)
  fun clearQueue() = playbackCoordinator.clearQueue()
  fun skipToQueueIndex(index: Int) = playbackCoordinator.skipToQueueIndex(index)
  fun togglePlayPause() = playbackCoordinator.togglePlayPause()

  fun playOrResume(fallbackQueue: List<MusicTrack>) {
    if (playbackState.value.currentTrack != null) {
      playbackCoordinator.togglePlayPause()
    } else {
      fallbackQueue.firstOrNull()?.let { first ->
        playbackCoordinator.playTrack(first, fallbackQueue)
      }
    }
  }

  fun next() = playbackCoordinator.next()
  fun previous() = playbackCoordinator.previous()
  fun seekTo(positionMs: Long) = playbackCoordinator.seekTo(positionMs)
  fun setPlaybackSpeed(speed: Float) = playbackCoordinator.setPlaybackSpeed(speed)
  fun cyclePlaybackSpeed() = playbackCoordinator.cyclePlaybackSpeed()
  fun toggleShuffle() = playbackCoordinator.toggleShuffle()
  fun toggleAutoShuffle(libraryTracks: List<MusicTrack> = emptyList()) =
    playbackCoordinator.toggleAutoShuffle(libraryTracks)
  fun setWaveformBarEnabled(enabled: Boolean) = playbackCoordinator.setWaveformBarEnabled(enabled)
  fun toggleWaveformBar() = playbackCoordinator.toggleWaveformBar()
  fun cycleRepeatMode() = playbackCoordinator.cycleRepeatMode()
  fun setVolumeFraction(fraction: Float) = playbackCoordinator.setVolumeFraction(fraction)
  fun refreshSystemVolume() = playbackCoordinator.refreshSystemVolume()
  fun clearError() = playbackCoordinator.clearError()

  fun startSleepTimer(minutes: Int, fadeOut: Boolean = true) =
    playbackCoordinator.startSleepTimer(minutes, fadeOut)

  fun setStopAfterCurrentTrack(enabled: Boolean) =
    playbackCoordinator.setStopAfterCurrentTrack(enabled)

  fun cancelSleepTimer() = playbackCoordinator.cancelSleepTimer()

  fun setPlayerVisualMode(mode: PlayerVisualMode) {
    viewModelScope.launch { preferencesRepository.setPlayerVisualMode(mode) }
  }

  fun setVisualizerMode(mode: VisualizerMode) {
    viewModelScope.launch { preferencesRepository.setVisualizerMode(mode) }
  }

  fun setAnimationIntensity(intensity: AnimationIntensity) {
    viewModelScope.launch { preferencesRepository.setAnimationIntensity(intensity) }
  }

  fun setArtworkStyle(style: ArtworkStyle) {
    viewModelScope.launch { preferencesRepository.setArtworkStyle(style) }
  }

  fun setFadeTransitionsEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setFadeTransitionsEnabled(enabled) }
  }

  fun setFadeDurationMs(ms: Int) {
    viewModelScope.launch { preferencesRepository.setFadeDurationMs(ms) }
  }

  fun startPreview(current: AppSettings) {
    _previewSettings.value = current
  }

  fun updatePreviewOrPersist(
    current: AppSettings,
    transform: (AppSettings) -> AppSettings,
  ) {
    val activePreview = _previewSettings.value
    if (activePreview != null) {
      _previewSettings.value = transform(activePreview)
    } else {
      val updated = transform(current)
      viewModelScope.launch { preferencesRepository.applySettings(updated) }
    }
  }

  fun applyPreview() {
    val draft = _previewSettings.value ?: return
    _previewSettings.value = null
    viewModelScope.launch { preferencesRepository.applySettings(draft) }
  }

  fun discardPreview() {
    _previewSettings.value = null
  }

  fun applyVisualPreset(current: AppSettings, preset: VisualPreset) {
    updatePreviewOrPersist(current) { it.applyVisualPreset(preset) }
  }

  fun applyTimeWarpPreset(current: AppSettings, preset: TimeWarpPreset) {
    updatePreviewOrPersist(current) { it.applyTimeWarpPreset(preset) }
  }

  fun resetAppearance(current: AppSettings) {
    updatePreviewOrPersist(current) { it.resetAppearance() }
  }

  fun resetMasterGrid(current: AppSettings) {
    updatePreviewOrPersist(current) { it.resetMasterGrid() }
  }

  fun resetTimeWarpFrames(current: AppSettings) {
    updatePreviewOrPersist(current) { it.resetTimeWarpFrames() }
  }

  fun restoreAllDefaults() {
    _previewSettings.value = null
    viewModelScope.launch { preferencesRepository.applySettings(AppSettings()) }
  }

  fun saveTrackLyrics(trackId: String, lyrics: String) {
    viewModelScope.launch {
      libraryRepository.updateTrackLyrics(trackId, lyrics)
      playbackCoordinator.updateTrackLyricsInState(trackId, lyrics)
    }
  }

  fun setEqualizerEnabled(enabled: Boolean) {
    audioEffectsController.setEnabled(enabled)
    persistEqualizerPrefs()
  }

  fun setBandLevel(bandIndex: Int, levelMb: Int) {
    audioEffectsController.setBandLevel(bandIndex, levelMb)
    persistEqualizerPrefs()
  }

  fun setBassStrength(strength: Int) {
    audioEffectsController.setBassStrength(strength)
    persistEqualizerPrefs()
  }

  fun setTrebleMb(trebleMb: Int) {
    audioEffectsController.setTrebleMb(trebleMb)
    persistEqualizerPrefs()
  }

  fun setBalance(balance: Float) {
    audioEffectsController.setBalance(balance)
    persistEqualizerPrefs()
  }

  fun applyPreset(preset: EqualizerPreset) {
    audioEffectsController.applyPreset(preset)
    persistEqualizerPrefs()
  }

  fun resetEqualizer() {
    audioEffectsController.resetToFlat()
    persistEqualizerPrefs()
  }

  fun saveCustomPreset(name: String) {
    if (name.isBlank()) return
    val eq = audioEffectsController.state.value
    viewModelScope.launch {
      libraryRepository.saveCustomPreset(
        EqualizerPreset(
          name = name,
          bandLevelsMb = eq.bands.map { it.levelMb },
          bassBoostStrength = eq.bassStrength,
          trebleBoostMb = eq.trebleMb,
          balance = eq.balance,
          isCustom = true,
        )
      )
    }
  }

  fun deleteCustomPreset(id: Long) {
    viewModelScope.launch { libraryRepository.deleteCustomPreset(id) }
  }

  fun refreshAudioDevices() {
    playbackCoordinator.refreshAudioOutputDevice()
    _connectedDevices.value = playbackCoordinator.getConnectedAudioDevices()
  }

  private fun persistEqualizerPrefs() {
    val eq = audioEffectsController.state.value
    viewModelScope.launch {
      preferencesRepository.saveEqualizerPrefs(
        StoredEqualizerPrefs(
          enabled = eq.enabled,
          presetName = eq.activePresetName,
          bandLevelsMb = eq.bands.map { it.levelMb },
          bassStrength = eq.bassStrength,
          trebleMb = eq.trebleMb,
          balance = eq.balance,
        )
      )
    }
  }

  class Factory(
    private val playbackCoordinator: PlaybackCoordinator,
    private val audioEffectsController: AudioEffectsController,
    private val libraryRepository: LibraryRepository,
    private val preferencesRepository: UserPreferencesRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      PlayerViewModel(playbackCoordinator, audioEffectsController, libraryRepository, preferencesRepository) as T
  }
}
