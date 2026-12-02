package com.example.providers.local

import com.example.core.database.TrackDao
import com.example.data.local.MediaStoreScanner
import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackCapabilities
import com.example.domain.model.SourceType
import com.example.domain.model.TrackAvailability
import com.example.domain.provider.MusicProvider
import com.example.domain.provider.ProviderSearchResult

class LocalMusicProvider(
  private val trackDao: TrackDao,
  private val mediaStoreScanner: MediaStoreScanner,
) : MusicProvider {
  override val providerId: String = "local"
  override val displayName: String = "Local Device Music"
  override val sourceType: SourceType = SourceType.LOCAL
  override val capabilities: PlaybackCapabilities = PlaybackCapabilities.Local

  override suspend fun search(query: String, pageToken: String?): Result<ProviderSearchResult> {
    val normalized = query.trim()
    if (normalized.isEmpty()) {
      return Result.success(ProviderSearchResult(items = emptyList()))
    }
    return runCatching {
      val items = trackDao.searchLocalTracks(normalized).map { it.toDomain() }
      ProviderSearchResult(items = items, nextPageToken = null, fromCache = true)
    }
  }

  override suspend fun getTrackMetadata(providerContentId: String): Result<MusicTrack?> =
    runCatching {
      trackDao.getTrackById("local:$providerContentId")?.toDomain()
    }

  override suspend fun getRelated(track: MusicTrack): Result<List<MusicTrack>> =
    runCatching {
      val candidates = trackDao.searchLocalTracks(track.artist).map { it.toDomain() }
      candidates.filter { it.id != track.id }.take(12)
    }

  override suspend fun checkAvailability(track: MusicTrack): TrackAvailability {
    return if (mediaStoreScanner.isLocalUriAccessible(track.localUri)) {
      TrackAvailability.AVAILABLE
    } else {
      TrackAvailability.UNAVAILABLE
    }
  }
}
