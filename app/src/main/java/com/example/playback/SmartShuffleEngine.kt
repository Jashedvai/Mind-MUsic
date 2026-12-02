package com.example.playback

import com.example.core.database.TrackPlayStats
import com.example.domain.model.MusicTrack
import kotlin.random.Random

/**
 * Weighted smart shuffle algorithm that prioritizes less-played tracks
 * while dampening recently played tracks so the queue stays varied.
 */
object SmartShuffleEngine {

  fun computeTrackWeight(
    trackId: String,
    playStats: Map<String, TrackPlayStats>,
    recentTrackIds: Set<String>,
  ): Double {
    val playCount = playStats[trackId]?.playCount ?: 0
    val baseWeight = 1.0 / (1.0 + playCount * playCount * 1.5)
    val recencyFactor = if (trackId in recentTrackIds) 0.25 else 1.0
    return (baseWeight * recencyFactor).coerceAtLeast(0.01)
  }

  fun buildWeightedQueue(
    candidates: List<MusicTrack>,
    playStats: Map<String, TrackPlayStats>,
    recentTrackIds: List<String> = emptyList(),
    anchorTrack: MusicTrack? = null,
    random: Random = Random.Default,
  ): List<MusicTrack> {
    val unique = candidates.distinctBy { it.id }
    if (unique.isEmpty()) return emptyList()

    val recentSet = recentTrackIds.toHashSet()
    val pool =
      if (anchorTrack != null) {
        unique.filter { it.id != anchorTrack.id }.toMutableList()
      } else {
        unique.toMutableList()
      }

    val ordered = mutableListOf<MusicTrack>()
    if (anchorTrack != null && unique.any { it.id == anchorTrack.id }) {
      ordered.add(unique.first { it.id == anchorTrack.id })
    }

    while (pool.isNotEmpty()) {
      val weights = DoubleArray(pool.size) { idx ->
        computeTrackWeight(pool[idx].id, playStats, recentSet)
      }
      val totalWeight = weights.sum()
      var target = random.nextDouble() * totalWeight
      var chosenIdx = pool.lastIndex
      for (i in pool.indices) {
        target -= weights[i]
        if (target <= 0.0) {
          chosenIdx = i
          break
        }
      }
      ordered.add(pool.removeAt(chosenIdx))
    }

    return ordered
  }
}
