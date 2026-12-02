package com.example.playback.effects

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class BeatEvent(
  val timestampMs: Long,
  val intensity: Float,
  val bassEnergy: Float,
  val estimatedBpm: Int,
)

data class RealtimeAudioTelemetry(
  val spectrumBars: List<Float> = List(RealTimeAudioAnalyzer.SPECTRUM_BINS) { 0.08f },
  val waveformPoints: List<Float> = List(RealTimeAudioAnalyzer.WAVEFORM_POINTS) { 0f },
  val bassEnergy: Float = 0f,
  val overallRms: Float = 0f,
  val beatPulse: Float = 0f,
  val estimatedBpm: Int = 0,
  val lastUpdatedAtMs: Long = 0L,
) {
  fun isFresh(nowMs: Long = System.currentTimeMillis(), maxAgeMs: Long = 450L): Boolean =
    lastUpdatedAtMs > 0L && (nowMs - lastUpdatedAtMs) <= maxAgeMs
}

/**
 * Lock-free real-time PCM analyzer fed directly by Media3's [FiveBandEqualizerAudioProcessor].
 * Computes 24-bin spectrum, 32-point waveform, and adaptive sub-bass beat onsets without
 * requiring dangerous RECORD_AUDIO permissions.
 */
class RealTimeAudioAnalyzer {

  companion object {
    const val WINDOW_SIZE: Int = 128
    const val SPECTRUM_BINS: Int = 24
    const val WAVEFORM_POINTS: Int = 32
    private const val DECIMATED_SPECTRUM_BINS: Int = 16 // 55 Hz .. 2.7 kHz DFT bins
    private const val NOMINAL_EFFECTIVE_RATE_HZ: Double = 6000.0
    private const val ENERGY_HISTORY_SIZE: Int = 40
    private const val MIN_BEAT_INTERVAL_MS: Long = 220L
    private const val MIN_BASS_THRESHOLD: Float = 0.055f
    private const val BEAT_DECAY_MS: Float = 260f
  }

  // Precomputed log-spaced DFT cosine/sine tables over WINDOW_SIZE points (zero audio-thread allocations)
  private val cosTable = Array(DECIMATED_SPECTRUM_BINS) { FloatArray(WINDOW_SIZE) }
  private val sinTable = Array(DECIMATED_SPECTRUM_BINS) { FloatArray(WINDOW_SIZE) }
  private val hannWindow = FloatArray(WINDOW_SIZE)

  // Audio-thread working state
  private val ringBuffer = FloatArray(WINDOW_SIZE)
  private var ringWriteIdx = 0
  private val orderedWindow = FloatArray(WINDOW_SIZE)
  private val smoothedBins = FloatArray(SPECTRUM_BINS) { 0.08f }
  private val waveformWork = FloatArray(WAVEFORM_POINTS)
  private val energyHistory = FloatArray(ENERGY_HISTORY_SIZE)
  private var historyIndex = 0
  private var historyCount = 0
  private var prevBassEnergy = 0f
  private var prevRms = 0f
  private var lastBeatTimestampMs = 0L
  private var lastBeatPulsePeak = 0f
  private var smoothedBpm = 0f

  private val _beatEvents =
    MutableSharedFlow<BeatEvent>(
      replay = 0,
      extraBufferCapacity = 16,
      onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
  val beatEvents: SharedFlow<BeatEvent> = _beatEvents.asSharedFlow()

  @Volatile
  private var latestSnapshot: RealtimeAudioTelemetry = RealtimeAudioTelemetry()

  init {
    for (n in 0 until WINDOW_SIZE) {
      hannWindow[n] = (0.5 * (1.0 - cos(2.0 * PI * n / (WINDOW_SIZE - 1).coerceAtLeast(1)))).toFloat()
    }
    // Log-spaced DFT bins from 55 Hz (sub-bass kick) up to 2.6 kHz (presence/snare)
    for (bin in 0 until DECIMATED_SPECTRUM_BINS) {
      val frac = bin.toDouble() / (DECIMATED_SPECTRUM_BINS - 1).coerceAtLeast(1)
      val freqHz = 55.0 * (47.0).pow(frac)
      val k = ((freqHz / NOMINAL_EFFECTIVE_RATE_HZ) * WINDOW_SIZE).coerceIn(0.8, WINDOW_SIZE / 2.2)
      for (n in 0 until WINDOW_SIZE) {
        val angle = 2.0 * PI * k * n / WINDOW_SIZE
        cosTable[bin][n] = cos(angle).toFloat()
        sinTable[bin][n] = sin(angle).toFloat()
      }
    }
  }

  /**
   * Analyzes decimated mono PCM samples in [-1f, 1f] captured from Media3 plus raw high-frequency
   * transient energy ([highFreqDiffEnergy]) measured prior to decimation.
   */
  fun analyzePcmSamples(
    monoSamples: FloatArray,
    count: Int,
    sampleRateHz: Int,
    highFreqDiffEnergy: Float = 0f,
    nowMs: Long = System.currentTimeMillis(),
  ): BeatEvent? {
    val usable = count.coerceAtMost(monoSamples.size)
    if (usable < 4 || sampleRateHz <= 0) return null

    // 1. Push into circular analysis ring buffer and compute buffer RMS
    var sumSq = 0.0
    for (i in 0 until usable) {
      val s = monoSamples[i].coerceIn(-1f, 1f)
      sumSq += s * s
      ringBuffer[ringWriteIdx] = s
      ringWriteIdx = (ringWriteIdx + 1) % WINDOW_SIZE
    }
    val rms = kotlin.math.sqrt(sumSq / usable).toFloat().coerceIn(0f, 1f)

    // Unwrap circular ring into orderedWindow & extract 32-point waveform
    for (n in 0 until WINDOW_SIZE) {
      val idx = (ringWriteIdx + n) % WINDOW_SIZE
      orderedWindow[n] = ringBuffer[idx]
    }
    for (w in 0 until WAVEFORM_POINTS) {
      val start = (w * usable) / WAVEFORM_POINTS
      val s = monoSamples[start.coerceIn(0, usable - 1)].coerceIn(-1f, 1f)
      waveformWork[w] = waveformWork[w] * 0.30f + s * 0.70f
    }

    // 2. Compute 16 low/mid DFT bins + 8 upper presence/air bins driven by high-freq transient diff
    val normFactor = (WINDOW_SIZE * 0.28f).coerceAtLeast(1f)
    var bassSum = 0f
    for (bin in 0 until DECIMATED_SPECTRUM_BINS) {
      var re = 0f
      var im = 0f
      val cosRow = cosTable[bin]
      val sinRow = sinTable[bin]
      for (n in 0 until WINDOW_SIZE) {
        val windowed = orderedWindow[n] * hannWindow[n]
        re += windowed * cosRow[n]
        im -= windowed * sinRow[n]
      }
      val rawMag = hypot(re.toDouble(), im.toDouble()).toFloat() / normFactor
      val target = (rawMag * 1.45f).coerceIn(0.06f, 1f)
      val prev = smoothedBins[bin]
      val alpha = if (target > prev) 0.62f else 0.26f
      val nextBin = prev + alpha * (target - prev)
      smoothedBins[bin] = nextBin
      if (bin < 5) {
        bassSum += nextBin
      }
    }

    val upperSeed = (highFreqDiffEnergy * 1.85f).coerceIn(0.05f, 1f)
    val midCarry = (smoothedBins[DECIMATED_SPECTRUM_BINS - 1] * 0.45f)
    for (bin in DECIMATED_SPECTRUM_BINS until SPECTRUM_BINS) {
      val rolloff = 1f - ((bin - DECIMATED_SPECTRUM_BINS).toFloat() / (SPECTRUM_BINS - DECIMATED_SPECTRUM_BINS) * 0.42f)
      val harmonicTap = smoothedBins[(bin - DECIMATED_SPECTRUM_BINS) * 2].coerceAtLeast(midCarry) * 0.35f
      val target = ((upperSeed + harmonicTap) * rolloff).coerceIn(0.06f, 1f)
      val prev = smoothedBins[bin]
      val alpha = if (target > prev) 0.58f else 0.25f
      smoothedBins[bin] = prev + alpha * (target - prev)
    }

    val bassFromSpectrum = (bassSum / 5f).coerceIn(0f, 1f)
    val instantEnergy = (bassFromSpectrum * 0.72f + rms * 0.28f).coerceIn(0f, 1f)

    // 3. Adaptive beat detection via rolling low-band energy + positive transient flux
    val avgEnergy =
      if (historyCount == 0) {
        instantEnergy
      } else {
        var acc = 0f
        for (i in 0 until historyCount) acc += energyHistory[i]
        acc / historyCount
      }

    energyHistory[historyIndex] = instantEnergy
    historyIndex = (historyIndex + 1) % ENERGY_HISTORY_SIZE
    if (historyCount < ENERGY_HISTORY_SIZE) historyCount++

    val bassFlux = (bassFromSpectrum - prevBassEnergy).coerceAtLeast(0f)
    val rmsJump = (rms - prevRms).coerceAtLeast(0f)
    prevBassEnergy = bassFromSpectrum
    prevRms = rms

    val adaptiveRatio = if (avgEnergy > 0.01f) instantEnergy / avgEnergy else 0f
    val elapsedSinceBeat = nowMs - lastBeatTimestampMs
    val isCooldownMet = lastBeatTimestampMs == 0L || elapsedSinceBeat >= MIN_BEAT_INTERVAL_MS
    val isEnergySpike =
      instantEnergy >= MIN_BASS_THRESHOLD &&
        (adaptiveRatio >= 1.24f || (bassFlux >= 0.085f && instantEnergy > avgEnergy * 1.08f) || rmsJump >= 0.14f)

    var emittedBeat: BeatEvent? = null
    if (isCooldownMet && isEnergySpike) {
      if (lastBeatTimestampMs > 0L && elapsedSinceBeat in 220L..1500L) {
        val instantBpm = (60_000f / elapsedSinceBeat.toFloat()).coerceIn(55f, 200f)
        smoothedBpm = if (smoothedBpm <= 0f) instantBpm else (smoothedBpm * 0.72f + instantBpm * 0.28f)
      }
      lastBeatTimestampMs = nowMs
      val strength =
        (((adaptiveRatio - 1.0f) * 0.9f) + bassFlux * 1.8f + instantEnergy * 0.45f)
          .coerceIn(0.28f, 1.0f)
      lastBeatPulsePeak = strength
      emittedBeat =
        BeatEvent(
          timestampMs = nowMs,
          intensity = strength,
          bassEnergy = instantEnergy,
          estimatedBpm = smoothedBpm.roundToInt(),
        )
      _beatEvents.tryEmit(emittedBeat)
    }

    val pulseAge = (nowMs - lastBeatTimestampMs).coerceAtLeast(0L).toFloat()
    val currentBeatPulse =
      if (lastBeatTimestampMs == 0L) 0f
      else (lastBeatPulsePeak * (1f - (pulseAge / BEAT_DECAY_MS)).coerceIn(0f, 1f))

    latestSnapshot =
      RealtimeAudioTelemetry(
        spectrumBars = smoothedBins.toList(),
        waveformPoints = waveformWork.toList(),
        bassEnergy = instantEnergy,
        overallRms = rms,
        beatPulse = currentBeatPulse,
        estimatedBpm = smoothedBpm.roundToInt(),
        lastUpdatedAtMs = nowMs,
      )

    return emittedBeat
  }

  fun snapshot(nowMs: Long = System.currentTimeMillis()): RealtimeAudioTelemetry {
    val snap = latestSnapshot
    if (snap.lastUpdatedAtMs == 0L) return snap
    val pulseAge = (nowMs - lastBeatTimestampMs).coerceAtLeast(0L).toFloat()
    val decayedPulse =
      if (lastBeatTimestampMs == 0L) 0f
      else (lastBeatPulsePeak * (1f - (pulseAge / BEAT_DECAY_MS)).coerceIn(0f, 1f))
    return snap.copy(beatPulse = decayedPulse)
  }

  fun reset() {
    ringBuffer.fill(0f)
    ringWriteIdx = 0
    orderedWindow.fill(0f)
    smoothedBins.fill(0.08f)
    waveformWork.fill(0f)
    energyHistory.fill(0f)
    historyIndex = 0
    historyCount = 0
    prevBassEnergy = 0f
    prevRms = 0f
    lastBeatTimestampMs = 0L
    lastBeatPulsePeak = 0f
    smoothedBpm = 0f
    latestSnapshot = RealtimeAudioTelemetry()
  }
}
