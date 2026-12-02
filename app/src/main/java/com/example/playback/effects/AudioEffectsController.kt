package com.example.playback.effects

import android.media.audiofx.BassBoost
import com.example.domain.model.EqualizerBandState
import com.example.domain.model.EqualizerPreset
import com.example.domain.model.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class AudioEffectsController(
  val audioProcessor: FiveBandEqualizerAudioProcessor = FiveBandEqualizerAudioProcessor(),
) {

  private val _state = MutableStateFlow(EqualizerState(statusMessage = "Media3 AudioProcessor ready"))
  val state: StateFlow<EqualizerState> = _state.asStateFlow()

  private val _fftSamples = MutableStateFlow(List(24) { 0.08f })
  val fftSamples: StateFlow<List<Float>> = _fftSamples.asStateFlow()

  private val _isLiveFft = MutableStateFlow(false)
  val isLiveFft: StateFlow<Boolean> = _isLiveFft.asStateFlow()

  val beatEvents: SharedFlow<BeatEvent> = audioProcessor.beatEvents

  private var bassBoost: BassBoost? = null
  private var currentSessionId: Int = 0

  fun attachToAudioSession(audioSessionId: Int) {
    if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
    releaseSessionEffects()
    currentSessionId = audioSessionId

    syncProcessorFromState(_state.value)

    val bb =
      runCatching {
        BassBoost(0, audioSessionId).apply {
          enabled = _state.value.enabled
          if (strengthSupported) {
            setStrength(_state.value.bassStrength.toShort())
          }
        }
      }.getOrNull()
    bassBoost = bb

    _state.update {
      it.copy(
        hardwareAttached = true,
        statusMessage =
          if (it.enabled) {
            "Media3 AudioProcessor active (Session #$audioSessionId)"
          } else {
            "Media3 AudioProcessor bypassed (Session #$audioSessionId)"
          },
      )
    }

    // Live FFT spectrum, waveform & beat telemetry are captured in real time by Media3's
    // FiveBandEqualizerAudioProcessor (RealTimeAudioAnalyzer) without needing native
    // android.media.audiofx.Visualizer or RECORD_AUDIO permission.
    _isLiveFft.value = audioProcessor.getRealtimeTelemetry().isFresh()
  }

  fun setSourceSupport(isLocalAudio: Boolean) {
    audioProcessor.setEnabled(isLocalAudio && _state.value.enabled)
    _state.update {
      it.copy(
        isSupportedByCurrentSource = isLocalAudio,
        statusMessage =
          if (isLocalAudio) {
            if (it.enabled) "Media3 AudioProcessor active" else "Media3 AudioProcessor ready"
          } else {
            "Equalizer DSP unavailable for embedded YouTube streams"
          },
      )
    }
  }

  fun setEnabled(enabled: Boolean) {
    val active = enabled && _state.value.isSupportedByCurrentSource
    audioProcessor.setEnabled(active)
    runCatching {
      bassBoost?.enabled = active
      if (active) {
        bassBoost?.let { bb ->
          if (bb.strengthSupported) {
            bb.setStrength(_state.value.bassStrength.coerceIn(0, 1000).toShort())
          }
        }
      }
    }
    _state.update {
      it.copy(
        enabled = enabled,
        statusMessage =
          when {
            !it.isSupportedByCurrentSource -> "Equalizer DSP unavailable for embedded YouTube streams"
            enabled -> "Media3 AudioProcessor active"
            else -> "Media3 AudioProcessor bypassed"
          },
      )
    }
  }

  fun setBandLevel(bandIndex: Int, levelMb: Int) {
    val updatedBands =
      _state.value.bands.map { band ->
        if (band.index == bandIndex) {
          val clamped = levelMb.coerceIn(band.minLevelMb, band.maxLevelMb)
          audioProcessor.setBandLevelMb(bandIndex, clamped)
          band.copy(levelMb = clamped)
        } else {
          band
        }
      }
    _state.update { it.copy(bands = updatedBands, activePresetName = "Custom") }
  }

  fun setBassStrength(strength: Int) {
    val clamped = strength.coerceIn(0, 1000)
    runCatching {
      bassBoost?.let { bb ->
        if (bb.strengthSupported && _state.value.enabled) {
          bb.setStrength(clamped.toShort())
        }
      }
    }
    _state.update { it.copy(bassStrength = clamped, activePresetName = "Custom") }
  }

  fun setTrebleMb(trebleMb: Int) {
    val clamped = trebleMb.coerceIn(-1500, 1500)
    val lastBand = _state.value.bands.lastOrNull()
    if (lastBand != null) {
      setBandLevel(lastBand.index, clamped)
    }
    _state.update { it.copy(trebleMb = clamped, activePresetName = "Custom") }
  }

  fun setBalance(balance: Float) {
    val clamped = balance.coerceIn(-1f, 1f)
    audioProcessor.setBalance(clamped)
    _state.update { it.copy(balance = clamped) }
  }

  fun applyPreset(preset: EqualizerPreset) {
    val currentBands = _state.value.bands
    val updatedBands =
      currentBands.mapIndexed { idx, band ->
        val targetLevel = preset.bandLevelsMb.getOrElse(idx) { 0 }.coerceIn(band.minLevelMb, band.maxLevelMb)
        band.copy(levelMb = targetLevel)
      }

    audioProcessor.setAllBandLevelsMb(updatedBands.map { it.levelMb })
    audioProcessor.setBalance(preset.balance)

    runCatching {
      bassBoost?.let { bb ->
        if (bb.strengthSupported && _state.value.enabled) {
          bb.setStrength(preset.bassBoostStrength.coerceIn(0, 1000).toShort())
        }
      }
    }

    _state.update {
      it.copy(
        bands = updatedBands,
        bassStrength = preset.bassBoostStrength,
        trebleMb = preset.trebleBoostMb,
        balance = preset.balance,
        activePresetName = preset.name,
      )
    }
  }

  fun updateCustomPresets(presets: List<EqualizerPreset>) {
    _state.update { it.copy(customPresets = presets) }
  }

  fun setVolumeNormalizationEnabled(enabled: Boolean) {
    audioProcessor.setVolumeNormalizationEnabled(enabled)
  }

  fun resetNormalizationForNewTrack() {
    audioProcessor.resetNormalizationState()
  }

  fun getStereoOutputLevels(): Pair<Float, Float> = audioProcessor.getStereoOutputLevels()

  fun getRealtimeTelemetry(nowMs: Long = System.currentTimeMillis()): RealtimeAudioTelemetry =
    audioProcessor.getRealtimeTelemetry(nowMs)

  fun resetStereoLevels() {
    audioProcessor.resetStereoLevels()
  }

  fun resetToFlat() {
    val flat = _state.value.builtInPresets.first()
    applyPreset(flat)
  }

  fun release() {
    releaseSessionEffects()
  }

  private fun syncProcessorFromState(eqState: EqualizerState) {
    audioProcessor.setEnabled(eqState.enabled && eqState.isSupportedByCurrentSource)
    audioProcessor.setAllBandLevelsMb(eqState.bands.map { it.levelMb })
    audioProcessor.setBalance(eqState.balance)
  }

  private fun releaseSessionEffects() {
    runCatching { bassBoost?.release() }
    bassBoost = null
    currentSessionId = 0
    _isLiveFft.value = false
  }
}
