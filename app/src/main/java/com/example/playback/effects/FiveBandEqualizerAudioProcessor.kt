package com.example.playback.effects

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.flow.SharedFlow

/**
 * Media3 AudioProcessor implementing a real-time 5-band peaking biquad equalizer
 * (60 Hz, 230 Hz, 910 Hz, 3.6 kHz, 14 kHz) plus stereo channel balance.
 *
 * Uses lock-free coefficient snapshots so UI fader changes apply immediately on the
 * audio rendering thread without resetting the ExoPlayer audio sink.
 */
@OptIn(UnstableApi::class)
class FiveBandEqualizerAudioProcessor : BaseAudioProcessor() {

  companion object {
    val DEFAULT_CENTER_FREQS_HZ: IntArray = intArrayOf(60, 230, 910, 3600, 14000)
    const val BAND_COUNT: Int = 5
    const val MIN_LEVEL_MB: Int = -1500
    const val MAX_LEVEL_MB: Int = 1500
    private const val BAND_Q: Double = 1.4
    const val TARGET_RMS_LINEAR: Double = 0.20 // ~ -14 dBFS perceived loudness target
    const val MIN_NORM_GAIN: Double = 0.35
    const val MAX_NORM_GAIN: Double = 2.80
    private const val NOISE_GATE_RMS: Double = 0.008
  }

  data class BiquadCoeffs(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a1: Double,
    val a2: Double,
  ) {
    fun isIdentity(): Boolean = b0 == 1.0 && b1 == 0.0 && b2 == 0.0 && a1 == 0.0 && a2 == 0.0

    fun magnitudeAt(freqHz: Double, sampleRateHz: Int): Double {
      if (isIdentity() || sampleRateHz <= 0) return 1.0
      val w = 2.0 * PI * freqHz / sampleRateHz.toDouble()
      val cos1 = cos(w)
      val sin1 = sin(w)
      val cos2 = cos(2.0 * w)
      val sin2 = sin(2.0 * w)
      val numRe = b0 + b1 * cos1 + b2 * cos2
      val numIm = -b1 * sin1 - b2 * sin2
      val denRe = 1.0 + a1 * cos1 + a2 * cos2
      val denIm = -a1 * sin1 - a2 * sin2
      val denMag = hypot(denRe, denIm).coerceAtLeast(1e-12)
      return hypot(numRe, numIm) / denMag
    }

    companion object {
      val IDENTITY = BiquadCoeffs(1.0, 0.0, 0.0, 0.0, 0.0)

      fun peakingEq(sampleRateHz: Int, centerFreqHz: Double, q: Double, gainDb: Double): BiquadCoeffs {
        if (sampleRateHz <= 0 || kotlin.math.abs(gainDb) < 0.01) return IDENTITY
        val nyquistSafeFreq = centerFreqHz.coerceIn(20.0, sampleRateHz * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * nyquistSafeFreq / sampleRateHz.toDouble()
        val sn = sin(omega)
        val cs = cos(omega)
        val alpha = sn / (2.0 * q)

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cs
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cs
        val a2 = 1.0 - alpha / a

        return BiquadCoeffs(
          b0 = b0 / a0,
          b1 = b1 / a0,
          b2 = b2 / a0,
          a1 = a1 / a0,
          a2 = a2 / a0,
        )
      }
    }
  }

  private data class DspConfig(
    val enabled: Boolean,
    val centerFreqsHz: IntArray,
    val bandLevelsMb: IntArray,
    val balance: Float,
    val volumeNormalizationEnabled: Boolean,
    val sampleRateHz: Int,
    val filters: List<BiquadCoeffs>,
    val isBypassed: Boolean,
  )

  private class ChannelBiquadState(bandCount: Int) {
    val z1 = DoubleArray(bandCount)
    val z2 = DoubleArray(bandCount)

    fun reset() {
      z1.fill(0.0)
      z2.fill(0.0)
    }
  }

  @Volatile
  private var enabled: Boolean = false

  @Volatile
  private var centerFreqsHz: IntArray = DEFAULT_CENTER_FREQS_HZ.copyOf()

  @Volatile
  private var bandLevelsMb: IntArray = IntArray(BAND_COUNT)

  @Volatile
  private var balance: Float = 0f

  @Volatile
  private var volumeNormalizationEnabled: Boolean = false

  @Volatile
  private var configuredSampleRateHz: Int = 48000

  @Volatile
  private var currentConfig: DspConfig = buildSnapshot(48000)

  private var channelStates: Array<ChannelBiquadState> = emptyArray()

  private var normalizationEnvMeanSq: Double = TARGET_RMS_LINEAR * TARGET_RMS_LINEAR
  @Volatile
  private var currentNormGain: Double = 1.0

  @Volatile
  private var leftChannelLevel: Float = 0f

  @Volatile
  private var rightChannelLevel: Float = 0f

  private val realtimeAnalyzer = RealTimeAudioAnalyzer()
  private val analyzerScratch = FloatArray(RealTimeAudioAnalyzer.WINDOW_SIZE)

  val beatEvents: SharedFlow<BeatEvent> = realtimeAnalyzer.beatEvents

  fun getRealtimeTelemetry(nowMs: Long = System.currentTimeMillis()): RealtimeAudioTelemetry =
    realtimeAnalyzer.snapshot(nowMs)

  fun setEnabled(isEnabled: Boolean) {
    enabled = isEnabled
    currentConfig = buildSnapshot(configuredSampleRateHz)
  }

  fun setVolumeNormalizationEnabled(isEnabled: Boolean) {
    volumeNormalizationEnabled = isEnabled
    if (!isEnabled) {
      resetNormalizationState()
    }
    currentConfig = buildSnapshot(configuredSampleRateHz)
  }

  fun isVolumeNormalizationEnabled(): Boolean = volumeNormalizationEnabled

  fun getCurrentNormalizationGain(): Float = currentNormGain.toFloat()

  fun getStereoOutputLevels(): Pair<Float, Float> = leftChannelLevel to rightChannelLevel

  fun resetStereoLevels() {
    leftChannelLevel = 0f
    rightChannelLevel = 0f
    realtimeAnalyzer.reset()
  }

  fun resetNormalizationState() {
    normalizationEnvMeanSq = TARGET_RMS_LINEAR * TARGET_RMS_LINEAR
    currentNormGain = 1.0
  }

  fun setBandLevelMb(bandIndex: Int, levelMb: Int) {
    if (bandIndex !in 0 until BAND_COUNT) return
    val next = bandLevelsMb.copyOf()
    next[bandIndex] = levelMb.coerceIn(MIN_LEVEL_MB, MAX_LEVEL_MB)
    bandLevelsMb = next
    currentConfig = buildSnapshot(configuredSampleRateHz)
  }

  fun setAllBandLevelsMb(levelsMb: List<Int>, centerFreqs: IntArray? = null) {
    if (centerFreqs != null && centerFreqs.size == BAND_COUNT) {
      centerFreqsHz = centerFreqs.copyOf()
    }
    val next = IntArray(BAND_COUNT) { idx ->
      (levelsMb.getOrNull(idx) ?: 0).coerceIn(MIN_LEVEL_MB, MAX_LEVEL_MB)
    }
    bandLevelsMb = next
    currentConfig = buildSnapshot(configuredSampleRateHz)
  }

  fun setBalance(newBalance: Float) {
    balance = newBalance.coerceIn(-1f, 1f)
    currentConfig = buildSnapshot(configuredSampleRateHz)
  }

  fun getBandLevelsMb(): IntArray = bandLevelsMb.copyOf()

  fun isEnabled(): Boolean = enabled

  fun computeMagnitudeResponseDb(freqHz: Double, sampleRateHz: Int = configuredSampleRateHz): Double {
    val snap = buildSnapshot(sampleRateHz)
    if (!snap.enabled) return 0.0
    var linearMag = 1.0
    for (filter in snap.filters) {
      linearMag *= filter.magnitudeAt(freqHz, sampleRateHz)
    }
    return 20.0 * kotlin.math.log10(linearMag.coerceAtLeast(1e-6))
  }

  override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
    val encoding = inputAudioFormat.encoding
    if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
      throw UnhandledAudioFormatException(inputAudioFormat)
    }
    if (inputAudioFormat.channelCount <= 0 || inputAudioFormat.sampleRate <= 0) {
      throw UnhandledAudioFormatException(inputAudioFormat)
    }
    configuredSampleRateHz = inputAudioFormat.sampleRate
    channelStates = Array(inputAudioFormat.channelCount) { ChannelBiquadState(BAND_COUNT) }
    resetNormalizationState()
    resetStereoLevels()
    currentConfig = buildSnapshot(configuredSampleRateHz)
    return inputAudioFormat
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    val remaining = inputBuffer.remaining()
    if (remaining == 0) return

    val format = inputAudioFormat
    val channels = format.channelCount
    if (channels <= 0) {
      inputBuffer.position(inputBuffer.limit())
      return
    }

    if (channelStates.size != channels) {
      channelStates = Array(channels) { ChannelBiquadState(BAND_COUNT) }
    }

    val snap = currentConfig
    val outBuffer = replaceOutputBuffer(remaining)
    outBuffer.order(ByteOrder.LITTLE_ENDIAN)

    if (snap.isBypassed) {
      measureBypassedStereoLevels(inputBuffer, format.encoding, channels, remaining)
      outBuffer.put(inputBuffer)
      outBuffer.flip()
      return
    }

    val leftGain = if (channels == 2 && snap.balance > 0.01f) (1f - snap.balance).coerceIn(0f, 1f) else 1f
    val rightGain = if (channels == 2 && snap.balance < -0.01f) (1f + snap.balance).coerceIn(0f, 1f) else 1f
    val filters = snap.filters
    val normEnabled = snap.volumeNormalizationEnabled
    val sr = snap.sampleRateHz.coerceAtLeast(8000).toDouble()
    val envAlphaAttack = 1.0 - kotlin.math.exp(-1.0 / (0.045 * sr))
    val envAlphaRelease = 1.0 - kotlin.math.exp(-1.0 / (0.220 * sr))
    val gainAlphaAttack = 1.0 - kotlin.math.exp(-1.0 / (0.035 * sr))
    val gainAlphaRelease = 1.0 - kotlin.math.exp(-1.0 / (0.180 * sr))
    val frameWork = DoubleArray(channels)

    var leftSumSq = 0.0
    var rightSumSq = 0.0
    var meteredFrames = 0

    when (format.encoding) {
      C.ENCODING_PCM_16BIT -> {
        val sampleCount = remaining / 2
        val frameCount = sampleCount / channels
        val decimation = (snap.sampleRateHz / 6000).coerceIn(1, 16)
        var captured = 0
        var prevMono = 0f
        var diffSum = 0.0
        for (frame in 0 until frameCount) {
          var frameSumSq = 0.0
          for (ch in 0 until channels) {
            val raw = inputBuffer.short
            var x = raw.toDouble() / 32768.0
            val state = channelStates[ch]
            for (b in 0 until BAND_COUNT) {
              val f = filters[b]
              if (!f.isIdentity()) {
                val y = f.b0 * x + state.z1[b]
                state.z1[b] = f.b1 * x - f.a1 * y + state.z2[b]
                state.z2[b] = f.b2 * x - f.a2 * y
                x = y
              }
            }
            if (channels == 2) {
              x *= if (ch == 0) leftGain else rightGain
            }
            frameWork[ch] = x
            frameSumSq += x * x
          }
          val frameGain =
            if (normEnabled) {
              updateNormalizationGain(
                frameMeanSq = frameSumSq / channels,
                envAlphaAttack = envAlphaAttack,
                envAlphaRelease = envAlphaRelease,
                gainAlphaAttack = gainAlphaAttack,
                gainAlphaRelease = gainAlphaRelease,
              )
            } else {
              1.0
            }
          var monoSum = 0.0
          for (ch in 0 until channels) {
            val clamped = softLimiter(frameWork[ch] * frameGain)
            monoSum += clamped
            if (ch == 0) {
              leftSumSq += clamped * clamped
              if (channels == 1) rightSumSq += clamped * clamped
            } else if (ch == 1) {
              rightSumSq += clamped * clamped
            }
            val outShort =
              (clamped * 32767.0)
                .roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            outBuffer.putShort(outShort)
          }
          val mono = (monoSum / channels).toFloat().coerceIn(-1f, 1f)
          if (frame > 0) diffSum += abs(mono - prevMono).toDouble()
          prevMono = mono
          if (frame % decimation == 0 && captured < analyzerScratch.size) {
            analyzerScratch[captured++] = mono
          }
          meteredFrames++
        }
        if (captured >= 4) {
          val highFreqDiff = (diffSum / meteredFrames.coerceAtLeast(1)).toFloat()
          realtimeAnalyzer.analyzePcmSamples(analyzerScratch, captured, snap.sampleRateHz, highFreqDiff)
        }
        // Copy any trailing partial bytes safely
        while (inputBuffer.hasRemaining()) {
          outBuffer.put(inputBuffer.get())
        }
      }

      C.ENCODING_PCM_FLOAT -> {
        val sampleCount = remaining / 4
        val frameCount = sampleCount / channels
        val decimation = (snap.sampleRateHz / 6000).coerceIn(1, 16)
        var captured = 0
        var prevMono = 0f
        var diffSum = 0.0
        for (frame in 0 until frameCount) {
          var frameSumSq = 0.0
          for (ch in 0 until channels) {
            var x = inputBuffer.float.toDouble()
            val state = channelStates[ch]
            for (b in 0 until BAND_COUNT) {
              val f = filters[b]
              if (!f.isIdentity()) {
                val y = f.b0 * x + state.z1[b]
                state.z1[b] = f.b1 * x - f.a1 * y + state.z2[b]
                state.z2[b] = f.b2 * x - f.a2 * y
                x = y
              }
            }
            if (channels == 2) {
              x *= if (ch == 0) leftGain else rightGain
            }
            frameWork[ch] = x
            frameSumSq += x * x
          }
          val frameGain =
            if (normEnabled) {
              updateNormalizationGain(
                frameMeanSq = frameSumSq / channels,
                envAlphaAttack = envAlphaAttack,
                envAlphaRelease = envAlphaRelease,
                gainAlphaAttack = gainAlphaAttack,
                gainAlphaRelease = gainAlphaRelease,
              )
            } else {
              1.0
            }
          var monoSum = 0.0
          for (ch in 0 until channels) {
            val clamped = softLimiter(frameWork[ch] * frameGain)
            monoSum += clamped
            if (ch == 0) {
              leftSumSq += clamped * clamped
              if (channels == 1) rightSumSq += clamped * clamped
            } else if (ch == 1) {
              rightSumSq += clamped * clamped
            }
            outBuffer.putFloat(clamped.toFloat())
          }
          val mono = (monoSum / channels).toFloat().coerceIn(-1f, 1f)
          if (frame > 0) diffSum += abs(mono - prevMono).toDouble()
          prevMono = mono
          if (frame % decimation == 0 && captured < analyzerScratch.size) {
            analyzerScratch[captured++] = mono
          }
          meteredFrames++
        }
        if (captured >= 4) {
          val highFreqDiff = (diffSum / meteredFrames.coerceAtLeast(1)).toFloat()
          realtimeAnalyzer.analyzePcmSamples(analyzerScratch, captured, snap.sampleRateHz, highFreqDiff)
        }
        while (inputBuffer.hasRemaining()) {
          outBuffer.put(inputBuffer.get())
        }
      }

      else -> {
        outBuffer.put(inputBuffer)
      }
    }

    if (meteredFrames > 0) {
      leftChannelLevel = linearRmsToVuFraction(kotlin.math.sqrt(leftSumSq / meteredFrames))
      rightChannelLevel = linearRmsToVuFraction(kotlin.math.sqrt(rightSumSq / meteredFrames))
    }

    outBuffer.flip()
  }

  private fun measureBypassedStereoLevels(
    inputBuffer: ByteBuffer,
    encoding: Int,
    channels: Int,
    remaining: Int,
  ) {
    val dup = inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
    val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
    val frameBytes = bytesPerSample * channels
    val frameCount = remaining / frameBytes
    if (frameCount <= 0) return

    val stride = if (frameCount > 128) 4 else 1
    val decimation = (configuredSampleRateHz / 6000).coerceIn(1, 16)
    var leftSumSq = 0.0
    var rightSumSq = 0.0
    var count = 0
    var captured = 0
    var prevMono = 0f
    var diffSum = 0.0
    val basePos = dup.position()
    var frame = 0
    while (frame < frameCount) {
      val offset = basePos + frame * frameBytes
      val leftSample =
        if (encoding == C.ENCODING_PCM_FLOAT) dup.getFloat(offset).toDouble()
        else dup.getShort(offset).toDouble() / 32768.0
      val rightSample =
        if (channels >= 2) {
          val rOff = offset + bytesPerSample
          if (encoding == C.ENCODING_PCM_FLOAT) dup.getFloat(rOff).toDouble()
          else dup.getShort(rOff).toDouble() / 32768.0
        } else {
          leftSample
        }
      leftSumSq += leftSample * leftSample
      rightSumSq += rightSample * rightSample
      val mono = ((leftSample + rightSample) * 0.5).toFloat().coerceIn(-1f, 1f)
      if (count > 0) diffSum += abs(mono - prevMono).toDouble()
      prevMono = mono
      if ((frame % decimation == 0 || stride >= decimation) && captured < analyzerScratch.size) {
        analyzerScratch[captured++] = mono
      }
      count++
      frame += stride
    }
    if (count > 0) {
      leftChannelLevel = linearRmsToVuFraction(kotlin.math.sqrt(leftSumSq / count))
      rightChannelLevel = linearRmsToVuFraction(kotlin.math.sqrt(rightSumSq / count))
    }
    if (captured >= 4) {
      val highFreqDiff = (diffSum / count.coerceAtLeast(1)).toFloat()
      realtimeAnalyzer.analyzePcmSamples(analyzerScratch, captured, configuredSampleRateHz, highFreqDiff)
    }
  }

  private fun linearRmsToVuFraction(rms: Double): Float {
    if (rms <= 1e-4) return 0f
    val db = 20.0 * kotlin.math.log10(rms.coerceAtLeast(1e-4))
    return ((db + 34.0) / 36.0).toFloat().coerceIn(0f, 1f)
  }

  private fun updateNormalizationGain(
    frameMeanSq: Double,
    envAlphaAttack: Double,
    envAlphaRelease: Double,
    gainAlphaAttack: Double,
    gainAlphaRelease: Double,
  ): Double {
    val envAlpha = if (frameMeanSq > normalizationEnvMeanSq) envAlphaAttack else envAlphaRelease
    normalizationEnvMeanSq += envAlpha * (frameMeanSq - normalizationEnvMeanSq)
    val envRms = kotlin.math.sqrt(normalizationEnvMeanSq.coerceAtLeast(1e-12))
    if (envRms > NOISE_GATE_RMS) {
      val desiredGain = (TARGET_RMS_LINEAR / envRms).coerceIn(MIN_NORM_GAIN, MAX_NORM_GAIN)
      val gainAlpha = if (desiredGain < currentNormGain) gainAlphaAttack else gainAlphaRelease
      currentNormGain += gainAlpha * (desiredGain - currentNormGain)
    }
    return currentNormGain
  }

  override fun onFlush() {
    for (state in channelStates) {
      state.reset()
    }
    resetNormalizationState()
    resetStereoLevels()
  }

  override fun onReset() {
    channelStates = emptyArray()
    resetNormalizationState()
    resetStereoLevels()
  }

  private fun softLimiter(x: Double): Double {
    if (x in -0.98..0.98) return x
    // Smooth saturation above 0.98 to prevent harsh digital clipping on +15 dB boost
    val absX = kotlin.math.abs(x)
    val excess = absX - 0.98
    val compressed = 0.98 + 0.02 * (excess / (1.0 + excess * 25.0))
    val signed = if (x >= 0.0) compressed else -compressed
    return signed.coerceIn(-1.0, 1.0)
  }

  private fun buildSnapshot(sampleRateHz: Int): DspConfig {
    val freqs = centerFreqsHz.copyOf()
    val levels = bandLevelsMb.copyOf()
    val bal = balance
    val isEn = enabled
    val normEn = volumeNormalizationEnabled
    val filters =
      List(BAND_COUNT) { idx ->
        if (!isEn) {
          BiquadCoeffs.IDENTITY
        } else {
          val gainDb = levels[idx] / 100.0
          BiquadCoeffs.peakingEq(
            sampleRateHz = sampleRateHz,
            centerFreqHz = freqs[idx].toDouble(),
            q = BAND_Q,
            gainDb = gainDb,
          )
        }
      }
    val eqAndBalanceFlat = !isEn || (filters.all { it.isIdentity() } && kotlin.math.abs(bal) <= 0.01f)
    return DspConfig(
      enabled = isEn,
      centerFreqsHz = freqs,
      bandLevelsMb = levels,
      balance = bal,
      volumeNormalizationEnabled = normEn,
      sampleRateHz = sampleRateHz,
      filters = filters,
      isBypassed = eqAndBalanceFlat && !normEn,
    )
  }
}
