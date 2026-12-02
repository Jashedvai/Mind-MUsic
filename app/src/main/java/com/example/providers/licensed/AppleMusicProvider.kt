package com.example.providers.licensed

import com.example.core.network.YouTubeApiService
import com.example.core.security.CredentialStatusProvider
import com.example.domain.model.LicensedProviderState
import com.example.domain.model.LicensedProviderStatus
import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackCapabilities
import com.example.domain.model.SourceType
import com.example.domain.model.TrackAvailability
import com.example.domain.provider.MusicProvider
import com.example.domain.provider.ProviderSearchResult

/**
 * Honest Apple MusicKit integration adapter.
 * - Catalog metadata search proxies through the user's MIND MUSIC backend (/api/v1/apple/search)
 *   only when the backend holds a valid Apple MusicKit Developer Token.
 * - Authorized audio playback requires Apple's official MusicKit for Android SDK (.aar)
 *   plus an active Apple Music subscriber token. It never simulates or fakes playback.
 */
class AppleMusicProvider(
  private val apiService: YouTubeApiService,
  private val isNetworkAvailable: () -> Boolean,
  private val backendUrlProvider: () -> String,
) : MusicProvider {

  override val providerId: String = "apple_music"
  override val displayName: String = "Apple MusicKit"
  override val sourceType: SourceType = SourceType.LICENSED_STREAMING
  override val capabilities: PlaybackCapabilities = PlaybackCapabilities.LicensedStreaming

  suspend fun inspectProviderStatus(): LicensedProviderState {
    val backendUrl = CredentialStatusProvider.getConfiguredBackendBaseUrl(backendUrlProvider())
      ?: return LicensedProviderState(
        status = LicensedProviderStatus.REQUIRES_DEVELOPER_AND_SDK_SETUP,
        statusHeadline = "Licensed Streaming Setup Required",
        statusDetail =
          "Apple MusicKit integration requires: (1) an Apple Developer Program MusicKit private key configured on your MIND MUSIC backend, (2) the official Apple MusicKit Android SDK (.aar) bundled locally, and (3) an active Apple Music subscriber authorization.",
      )

    if (!isNetworkAvailable()) {
      return LicensedProviderState(
        status = LicensedProviderStatus.ERROR,
        statusHeadline = "Offline",
        statusDetail = "Connect to the internet to verify Apple MusicKit backend developer-token status.",
      )
    }

    return runCatching {
      val response = apiService.appleDeveloperTokenStatus("${backendUrl}api/v1/apple/developer-token")
      if (!response.isSuccessful) {
        return LicensedProviderState(
          status = LicensedProviderStatus.REQUIRES_DEVELOPER_AND_SDK_SETUP,
          statusHeadline = "Backend Token Unavailable (HTTP ${response.code()})",
          statusDetail = "Configure APPLE_TEAM_ID, APPLE_KEY_ID, and APPLE_PRIVATE_KEY on your backend server.",
        )
      }
      val body = response.body()
      if (body?.configured == true) {
        LicensedProviderState(
          status = LicensedProviderStatus.BACKEND_CONNECTED_AWAITING_SUBSCRIBER_AUTH,
          statusHeadline = "Catalog Connected · Subscriber SDK Required for Audio",
          statusDetail =
            "Backend MusicKit developer token is active (storefront: ${body.storefront}). Catalog search is available; full audio streaming requires linking the proprietary MusicKit Android SDK (.aar) and signing in with an Apple Music subscription.",
        )
      } else {
        LicensedProviderState(
          status = LicensedProviderStatus.REQUIRES_DEVELOPER_AND_SDK_SETUP,
          statusHeadline = "Apple MusicKit Credentials Not Configured",
          statusDetail = body?.message?.ifBlank { null }
            ?: "Set Apple MusicKit Team ID, Key ID, and ES256 private key in backend/.env to enable catalog search.",
        )
      }
    }.getOrElse { err ->
      LicensedProviderState(
        status = LicensedProviderStatus.ERROR,
        statusHeadline = "Backend Unreachable",
        statusDetail = err.localizedMessage ?: "Could not reach licensed music backend endpoint.",
      )
    }
  }

  override suspend fun search(query: String, pageToken: String?): Result<ProviderSearchResult> {
    val backendUrl = CredentialStatusProvider.getConfiguredBackendBaseUrl(backendUrlProvider())
      ?: return Result.failure(
        IllegalStateException("Licensed catalog requires a configured HTTPS MIND MUSIC backend with Apple MusicKit credentials.")
      )
    if (!isNetworkAvailable()) {
      return Result.failure(IllegalStateException("Network connection required for Apple Music catalog search."))
    }
    return runCatching {
      val resp = apiService.searchAppleViaBackend("${backendUrl}api/v1/apple/search", query.trim())
      if (!resp.isSuccessful) {
        throw IllegalStateException("Apple Music catalog unavailable (HTTP ${resp.code()})")
      }
      val tracks =
        resp.body()?.items.orEmpty().map { dto ->
          MusicTrack(
            id = "apple:${dto.providerContentId}",
            providerId = providerId,
            providerContentId = dto.providerContentId,
            title = dto.title,
            artist = dto.artist,
            album = dto.album,
            artworkUri = dto.artworkUri,
            durationMs = dto.durationMs,
            sourceType = SourceType.LICENSED_STREAMING,
            availability = TrackAvailability.REQUIRES_SUBSCRIPTION,
            capabilities = PlaybackCapabilities.LicensedStreaming,
            contentKind = "Licensed Catalog",
          )
        }
      ProviderSearchResult(items = tracks, nextPageToken = null)
    }
  }

  override suspend fun getTrackMetadata(providerContentId: String): Result<MusicTrack?> =
    Result.success(null)

  override suspend fun getRelated(track: MusicTrack): Result<List<MusicTrack>> =
    Result.success(emptyList())

  override suspend fun checkAvailability(track: MusicTrack): TrackAvailability =
    TrackAvailability.REQUIRES_SUBSCRIPTION
}
