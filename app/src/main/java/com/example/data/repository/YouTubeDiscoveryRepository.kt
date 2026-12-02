package com.example.data.repository

import com.example.core.security.CredentialStatusProvider
import com.example.domain.model.MusicTrack
import com.example.domain.model.SourceType
import com.example.domain.model.YouTubeCategory
import com.example.domain.model.YouTubeDiscoverySection
import com.example.domain.model.YouTubeError
import com.example.domain.model.YouTubeSearchPage
import com.example.providers.youtube.YouTubeMusicProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Official YouTube Data API v3 Discovery Repository.
 *
 * Strictly handles public search, metadata enrichment, pagination, search suggestions,
 * and Room-backed history/favorites/playlists integration. Does not extract or download
 * YouTube audiovisual streams.
 */
class YouTubeDiscoveryRepository(
  private val youTubeProvider: YouTubeMusicProvider,
  private val libraryRepository: LibraryRepository,
) {

  private val _discoverySections = MutableStateFlow<List<YouTubeDiscoverySection>>(emptyList())
  val discoverySections: StateFlow<List<YouTubeDiscoverySection>> = _discoverySections.asStateFlow()

  val recentYouTubeQueriesFlow =
    libraryRepository.searchHistoryFlow.map { items ->
      items.filter { it.provider == "youtube" }.map { it.query }.distinct()
    }

  suspend fun search(
    rawQuery: String,
    category: YouTubeCategory,
    regionCode: String,
    languageCode: String,
    pageToken: String? = null,
    recordHistory: Boolean = true,
  ): Result<YouTubeSearchPage> {
    val cleanQuery = rawQuery.trim()
    if (cleanQuery.isNotBlank() && pageToken == null && recordHistory) {
      libraryRepository.recordSearch(cleanQuery, "youtube")
    }
    return youTubeProvider.searchByCategory(
      rawQuery = cleanQuery,
      category = category,
      regionCode = regionCode,
      languageCode = languageCode,
      pageToken = pageToken,
    )
  }

  suspend fun refreshDiscoverySections(
    regionCode: String,
    languageCode: String,
  ): Result<List<YouTubeDiscoverySection>> {
    val history =
      libraryRepository.recentHistoryFlow.first()
        .map { it.track }
        .filter { it.sourceType == SourceType.YOUTUBE_EMBEDDED }
        .distinctBy { it.providerContentId }
    val queries =
      libraryRepository.searchHistoryFlow.first()
        .filter { it.provider == "youtube" }
        .map { it.query }

    val result =
      youTubeProvider.fetchDiscoverySections(
        regionCode = regionCode,
        languageCode = languageCode,
        recentHistory = history,
        recentQueries = queries,
      )
    result.onSuccess { sections ->
      _discoverySections.value = sections
    }
    return result
  }

  suspend fun getSearchSuggestions(
    prefix: String,
    limit: Int = 6,
  ): List<String> {
    val normalizedPrefix = prefix.trim().lowercase()
    val recent = recentYouTubeQueriesFlow.first()
    val combined = (recent + CURATED_MUSIC_SUGGESTIONS).distinct()
    return if (normalizedPrefix.isBlank()) {
      combined.take(limit)
    } else {
      combined.filter { it.lowercase().contains(normalizedPrefix) }.take(limit)
    }
  }

  suspend fun getTrackMetadata(videoId: String): Result<MusicTrack?> =
    youTubeProvider.getTrackMetadata(videoId)

  suspend fun getRelatedTracks(track: MusicTrack): Result<List<MusicTrack>> =
    youTubeProvider.getRelated(track)

  fun isCredentialsConfigured(backendBaseUrl: String): Boolean =
    CredentialStatusProvider.isYouTubeDiscoveryConfigured(backendBaseUrl)

  fun isOAuthClientIdMistakenForApiKey(): Boolean =
    CredentialStatusProvider.isYouTubeApiKeyActuallyOAuthClientId()

  fun mapErrorMessage(err: YouTubeError?): String =
    when (err) {
      YouTubeError.OAuthClientIdProvidedAsApiKey ->
        "A Google OAuth Client ID (*.apps.googleusercontent.com) cannot be used as a YouTube Data API v3 key. Create a YouTube Data API v3 key in Google Cloud Console and enter it as YOUTUBE_API_KEY in AI Studio Secrets."
      YouTubeError.MissingCredentials ->
        "YouTube Data API v3 key or HTTPS Backend URL is not configured yet. Set YOUTUBE_API_KEY in AI Studio Secrets or configure MIND_MUSIC_BACKEND_URL in Settings."
      YouTubeError.Offline ->
        "You are offline. Local & permitted offline library playback remains available; connect to the internet for YouTube Discovery."
      YouTubeError.QuotaExceeded ->
        "YouTube Data API daily quota exhausted. Try again later or enable response caching via the backend."
      YouTubeError.InvalidCredentials ->
        "YouTube API key was rejected (HTTP 400/401/403). Verify that YOUTUBE_API_KEY is a valid YouTube Data API v3 key in AI Studio Secrets."
      is YouTubeError.EmbedRestricted ->
        "Video ${err.videoId} cannot be played in an embedded player (${err.reason})."
      is YouTubeError.NetworkFailure ->
        "Network error: ${err.message}"
      is YouTubeError.ApiFailure ->
        err.message
      null -> "Search failed. Please retry."
    }

  companion object {
    private val CURATED_MUSIC_SUGGESTIONS =
      listOf(
        "Lo-fi chill beats",
        "Acoustic indie session",
        "Cinematic ambient piano",
        "Synthwave night drive",
        "Bangla folk fusion",
        "Classical guitar recital",
      )
  }
}
