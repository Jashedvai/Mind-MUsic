package com.example.playback

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

/**
 * Hardware vibration engine adapter that generates low-latency tactile haptic pulses
 * synced to incoming musical beats detected from Media3 audio buffers.
 */
class BeatHapticEngine(context: Context) {

  companion object {
    private const val MIN_PULSE_COOLDOWN_MS = 190L
  }

  private val vibrator: Vibrator? = resolveVibrator(context.applicationContext)

  @Volatile
  private var lastPulseTimeMs: Long = 0L

  @Volatile
  var pulseCount: Long = 0L
    private set

  @Volatile
  var lastPulseIntensity: Float = 0f
    private set

  fun hasHardwareVibrator(): Boolean = vibrator?.hasVibrator() == true

  fun triggerBeatPulse(
    beatIntensity: Float,
    userScale: Float = 0.72f,
    bassEnergy: Float = 0.5f,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    val vib = vibrator ?: return false
    if (!vib.hasVibrator()) return false
    if (lastPulseTimeMs != 0L && (nowMs - lastPulseTimeMs) < MIN_PULSE_COOLDOWN_MS) return false

    val effectiveStrength =
      (beatIntensity.coerceIn(0.15f, 1f) * 0.72f + bassEnergy.coerceIn(0f, 1f) * 0.28f) *
        userScale.coerceIn(0.15f, 1f)
    val clampedStrength = effectiveStrength.coerceIn(0.12f, 1f)

    lastPulseTimeMs = nowMs
    lastPulseIntensity = clampedStrength
    pulseCount += 1L

    return runCatching {
      dispatchHapticEffect(vib, clampedStrength)
      true
    }.getOrDefault(false)
  }

  fun cancel() {
    runCatching { vibrator?.cancel() }
  }

  private fun dispatchHapticEffect(vib: Vibrator, strength: Float) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val thudSupported =
        vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
      if (thudSupported) {
        val composition =
          VibrationEffect.startComposition()
            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, strength.coerceIn(0.20f, 1f))
            .compose()
        vibrateWithMediaAttributes(vib, composition)
        return
      }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val durationMs = (14f + strength * 24f).roundToInt().coerceIn(12, 40).toLong()
      val amplitude =
        if (vib.hasAmplitudeControl()) {
          (42f + strength * 203f).roundToInt().coerceIn(36, 245)
        } else {
          VibrationEffect.DEFAULT_AMPLITUDE
        }
      val effect = VibrationEffect.createOneShot(durationMs, amplitude)
      vibrateWithMediaAttributes(vib, effect)
    } else {
      val durationMs = (16f + strength * 26f).roundToInt().coerceIn(14, 44).toLong()
      @Suppress("DEPRECATION")
      vib.vibrate(durationMs)
    }
  }

  private fun vibrateWithMediaAttributes(vib: Vibrator, effect: VibrationEffect) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val attrs =
        VibrationAttributes.Builder()
          .setUsage(VibrationAttributes.USAGE_MEDIA)
          .build()
      vib.vibrate(effect, attrs)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      @Suppress("DEPRECATION")
      val audioAttrs =
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
          .build()
      @Suppress("DEPRECATION")
      vib.vibrate(effect, audioAttrs)
    }
  }

  private fun resolveVibrator(appContext: Context): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val manager = ContextCompat.getSystemService(appContext, VibratorManager::class.java)
      manager?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}
