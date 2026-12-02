package com.example.domain.provider

import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackCapabilities
import com.example.domain.model.SourceType
import com.example.domain.model.TrackAvailability

data class ProviderSearchResult(
  val items: List<MusicTrack>,
  val nextPageToken: String? = null,
  val fromCache: Boolean = false,
)

interface MusicProvider {
  val providerId: String
  val displayName: String
  val sourceType: SourceType
  val capabilities: PlaybackCapabilities

  suspend fun search(
    query: String,
    pageToken: String? = null,
  ): Result<ProviderSearchResult>

  suspend fun getTrackMetadata(providerContentId: String): Result<MusicTrack?>

  suspend fun getRelated(track: MusicTrack): Result<List<MusicTrack>>

  suspend fun checkAvailability(track: MusicTrack): TrackAvailability
}
