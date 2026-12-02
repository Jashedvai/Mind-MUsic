package com.example.domain.model

enum class YouTubeCategory(
  val label: String,
  val querySuffix: String,
  val searchType: String = "video",
  val videoCategoryId: String? = "10",
) {
  SONGS("Songs", "song audio", "video", "10"),
  MUSIC_VIDEOS("Music Videos", "official music video", "video", "10"),
  OFFICIAL_AUDIO("Official Audio", "official audio", "video", "10"),
  ARTISTS_CHANNELS("Artists & Channels", "music", "channel", null),
  ALBUMS("Albums", "full album", "playlist", null),
  PLAYLISTS("Playlists", "music mix playlist", "playlist", null),
  LIVE_MUSIC("Live", "live performance", "video", "10"),
  REMIXES("Remixes", "remix", "video", "10"),
  COVERS("Covers", "cover song", "video", "10"),
  INSTRUMENTAL("Instrumental", "instrumental", "video", "10"),
}

data class YouTubeSearchPage(
  val query: String,
  val category: YouTubeCategory,
  val regionCode: String,
  val items: List<MusicTrack>,
  val nextPageToken: String?,
  val fromCache: Boolean = false,
)

data class YouTubeDiscoverySection(
  val id: String,
  val title: String,
  val subtitle: String,
  val items: List<MusicTrack>,
  val isHistoryBased: Boolean = false,
)

sealed interface YouTubeError {
  data object MissingCredentials : YouTubeError
  data object OAuthClientIdProvidedAsApiKey : YouTubeError
  data object Offline : YouTubeError
  data object QuotaExceeded : YouTubeError
  data object InvalidCredentials : YouTubeError
  data class EmbedRestricted(val videoId: String, val reason: String) : YouTubeError
  data class NetworkFailure(val message: String) : YouTubeError
  data class ApiFailure(val code: Int, val message: String) : YouTubeError
}

enum class LicensedProviderStatus {
  REQUIRES_DEVELOPER_AND_SDK_SETUP,
  BACKEND_CONNECTED_AWAITING_SUBSCRIBER_AUTH,
  AUTHORIZED,
  SUBSCRIPTION_UNAVAILABLE,
  REGION_UNSUPPORTED,
  ERROR,
}

data class LicensedProviderState(
  val providerName: String = "Apple MusicKit",
  val status: LicensedProviderStatus = LicensedProviderStatus.REQUIRES_DEVELOPER_AND_SDK_SETUP,
  val statusHeadline: String = "Apple MusicKit Setup Required",
  val statusDetail: String =
    "Official Apple Music streaming requires an Apple Developer Program MusicKit private key on your backend (/api/v1/apple/developer-token), the Apple MusicKit Android SDK (.aar), and an active Apple Music subscriber authorization.",
  val catalogResults: List<MusicTrack> = emptyList(),
  val isSearching: Boolean = false,
  val errorMessage: String? = null,
)
