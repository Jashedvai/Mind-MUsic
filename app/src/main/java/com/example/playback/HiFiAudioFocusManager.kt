package com.example.playback

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.example.domain.model.AudioFocusStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Media3-integrated audio focus coordinator providing graceful Hi-Fi volume ducking
 * when navigation prompts (Maps), voice assistants, or calls request audio focus.
 */
@OptIn(UnstableApi::class)
class HiFiAudioFocusManager(
  context: Context,
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
  private val rampStepDelayMs: Long = 16L,
) {

  companion object {
    const val DUCK_VOLUME_MULTIPLIER: Float = 0.25f // -12 dB gentle attenuation
    const val DUCK_DOWN_DURATION_MS: Int = 180
    const val DUCK_RECOVER_DURATION_MS: Int = 320
    const val TRANSIENT_FADE_OUT_MS: Int = 140
  }

  private val appContext = context.applicationContext
  private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  private val mainHandler = Handler(Looper.getMainLooper())

  val media3AudioAttributes: AudioAttributes =
    AudioAttributes.Builder()
      .setUsage(C.USAGE_MEDIA)
      .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
      .build()

  private val _focusStatus = MutableStateFlow(AudioFocusStatus.NONE)
  val focusStatus: StateFlow<AudioFocusStatus> = _focusStatus.asStateFlow()

  private val _focusGainMultiplier = MutableStateFlow(1.0f)
  val focusGainMultiplier: StateFlow<Float> = _focusGainMultiplier.asStateFlow()

  private var attachedPlayer: Player? = null
  private var playerListener: Player.Listener? = null
  private var rampJob: Job? = null

  @Volatile
  private var transitionGain: Float = 1.0f

  @Volatile
  private var hasAudioFocus: Boolean = false

  @Volatile
  private var resumeOnFocusGain: Boolean = false

  @Volatile
  private var isInternalFocusPause: Boolean = false

  @Volatile
  private var duckOnAudioFocusEnabled: Boolean = true

  private var audioFocusRequest: AudioFocusRequest? = null

  fun setDuckOnAudioFocusEnabled(enabled: Boolean) {
    duckOnAudioFocusEnabled = enabled
  }

  private val focusChangeListener =
    AudioManager.OnAudioFocusChangeListener { focusChange ->
      handleAudioFocusChange(focusChange)
    }

  fun attachPlayer(player: Player) {
    detachPlayer()
    attachedPlayer = player
    val listener =
      object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
          if (playWhenReady && player.playbackState != Player.STATE_ENDED) {
            if (!hasAudioFocus) {
              requestAudioFocusForPlayback()
            }
          } else if (!playWhenReady && !isInternalFocusPause) {
            resumeOnFocusGain = false
            abandonAudioFocus()
          }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_ENDED && !player.playWhenReady) {
            abandonAudioFocus()
          }
        }
      }
    playerListener = listener
    player.addListener(listener)
    applyEffectiveVolume()
  }

  fun detachPlayer() {
    rampJob?.cancel()
    val player = attachedPlayer
    val listener = playerListener
    if (player != null && listener != null) {
      player.removeListener(listener)
    }
    attachedPlayer = null
    playerListener = null
    abandonAudioFocus()
  }

  fun setTransitionGain(gain: Float) {
    transitionGain = gain.coerceIn(0f, 1f)
    applyEffectiveVolume()
  }

  fun computeEffectiveVolume(overrideTransitionGain: Float = transitionGain): Float =
    (overrideTransitionGain.coerceIn(0f, 1f) * _focusGainMultiplier.value.coerceIn(0f, 1f)).coerceIn(0f, 1f)

  fun requestAudioFocusForPlayback(): Boolean {
    val result =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val request =
          audioFocusRequest
            ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
              .setAudioAttributes(media3AudioAttributes.audioAttributesV21.audioAttributes)
              .setAcceptsDelayedFocusGain(true)
              .setWillPauseWhenDucked(false)
              .setOnAudioFocusChangeListener(focusChangeListener, mainHandler)
              .build()
              .also { audioFocusRequest = it }
        audioManager.requestAudioFocus(request)
      } else {
        @Suppress("DEPRECATION")
        audioManager.requestAudioFocus(
          focusChangeListener,
          AudioManager.STREAM_MUSIC,
          AudioManager.AUDIOFOCUS_GAIN,
        )
      }

    return when (result) {
      AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> {
        hasAudioFocus = true
        resumeOnFocusGain = false
        _focusStatus.value = AudioFocusStatus.FOCUSED
        rampFocusMultiplierTo(1.0f, durationMs = DUCK_RECOVER_DURATION_MS)
        true
      }
      AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> {
        hasAudioFocus = false
        resumeOnFocusGain = true
        _focusStatus.value = AudioFocusStatus.PAUSED_TRANSIENT
        pausePlayerForFocus()
        false
      }
      else -> {
        hasAudioFocus = false
        resumeOnFocusGain = false
        _focusStatus.value = AudioFocusStatus.LOST
        pausePlayerForFocus()
        false
      }
    }
  }

  fun abandonAudioFocus(keepLostStatus: Boolean = false) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
    } else {
      @Suppress("DEPRECATION")
      audioManager.abandonAudioFocus(focusChangeListener)
    }
    hasAudioFocus = false
    if (!keepLostStatus) {
      _focusStatus.value = AudioFocusStatus.NONE
      rampJob?.cancel()
      _focusGainMultiplier.value = 1.0f
      applyEffectiveVolume()
    }
  }

  fun handleAudioFocusChange(focusChange: Int) {
    when (focusChange) {
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
        if (duckOnAudioFocusEnabled) {
          _focusStatus.value = AudioFocusStatus.DUCKED
          rampFocusMultiplierTo(DUCK_VOLUME_MULTIPLIER, durationMs = DUCK_DOWN_DURATION_MS)
        } else {
          val player = attachedPlayer
          resumeOnFocusGain = player?.let { it.isPlaying || it.playWhenReady } == true
          _focusStatus.value = AudioFocusStatus.PAUSED_TRANSIENT
          rampFocusMultiplierTo(0f, durationMs = TRANSIENT_FADE_OUT_MS) {
            pausePlayerForFocus()
          }
        }
      }

      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
        val player = attachedPlayer
        resumeOnFocusGain = player?.let { it.isPlaying || it.playWhenReady } == true
        _focusStatus.value = AudioFocusStatus.PAUSED_TRANSIENT
        rampFocusMultiplierTo(0f, durationMs = TRANSIENT_FADE_OUT_MS) {
          pausePlayerForFocus()
        }
      }

      AudioManager.AUDIOFOCUS_LOSS -> {
        resumeOnFocusGain = false
        hasAudioFocus = false
        _focusStatus.value = AudioFocusStatus.LOST
        rampFocusMultiplierTo(0f, durationMs = TRANSIENT_FADE_OUT_MS) {
          pausePlayerForFocus()
          _focusGainMultiplier.value = 1.0f
          applyEffectiveVolume()
          abandonAudioFocus(keepLostStatus = true)
        }
      }

      AudioManager.AUDIOFOCUS_GAIN -> {
        hasAudioFocus = true
        _focusStatus.value = AudioFocusStatus.FOCUSED
        val player = attachedPlayer
        if (resumeOnFocusGain && player != null) {
          resumeOnFocusGain = false
          _focusGainMultiplier.value = 0.05f
          applyEffectiveVolume()
          player.play()
          rampFocusMultiplierTo(1.0f, durationMs = DUCK_RECOVER_DURATION_MS)
        } else {
          rampFocusMultiplierTo(1.0f, durationMs = DUCK_RECOVER_DURATION_MS)
        }
      }
    }
  }

  private fun pausePlayerForFocus() {
    val player = attachedPlayer ?: return
    isInternalFocusPause = true
    try {
      player.pause()
    } finally {
      isInternalFocusPause = false
    }
  }

  private fun rampFocusMultiplierTo(
    target: Float,
    durationMs: Int,
    onCompleted: (() -> Unit)? = null,
  ) {
    rampJob?.cancel()
    val clampedTarget = target.coerceIn(0f, 1f)
    val start = _focusGainMultiplier.value.coerceIn(0f, 1f)
    if (rampStepDelayMs <= 0L || durationMs < 24 || kotlin.math.abs(clampedTarget - start) < 0.005f) {
      _focusGainMultiplier.value = clampedTarget
      applyEffectiveVolume()
      onCompleted?.invoke()
      return
    }
    val steps = (durationMs / rampStepDelayMs.toInt()).coerceIn(4, 24)
    val stepDelay = (durationMs / steps).toLong().coerceAtLeast(8L)
    rampJob =
      scope.launch {
        for (i in 1..steps) {
          val t = i.toFloat() / steps.toFloat()
          // Smoothstep easing for click-free Hi-Fi volume transition
          val eased = t * t * (3f - 2f * t)
          _focusGainMultiplier.value = (start + (clampedTarget - start) * eased).coerceIn(0f, 1f)
          applyEffectiveVolume()
          delay(stepDelay)
        }
        _focusGainMultiplier.value = clampedTarget
        applyEffectiveVolume()
        onCompleted?.invoke()
      }
  }

  private fun applyEffectiveVolume() {
    attachedPlayer?.volume = computeEffectiveVolume()
  }
}
