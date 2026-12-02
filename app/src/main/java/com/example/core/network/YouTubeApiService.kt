package com.example.core.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

@JsonClass(generateAdapter = true)
data class YouTubeSearchResponseDto(
  val nextPageToken: String? = null,
  val items: List<YouTubeSearchItemDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchItemDto(
  val id: YouTubeResourceIdDto? = null,
  val snippet: YouTubeSnippetDto? = null,
)

@JsonClass(generateAdapter = true)
data class YouTubeResourceIdDto(
  val kind: String? = null,
  val videoId: String? = null,
  val channelId: String? = null,
  val playlistId: String? = null,
)

@JsonClass(generateAdapter = true)
data class YouTubeSnippetDto(
  val publishedAt: String? = null,
  val channelId: String? = null,
  val title: String? = null,
  val description: String? = null,
  val channelTitle: String? = null,
  val thumbnails: YouTubeThumbnailsDto? = null,
  val liveBroadcastContent: String? = null,
)

@JsonClass(generateAdapter = true)
data class YouTubeThumbnailsDto(
  val high: YouTubeThumbnailDto? = null,
  val medium: YouTubeThumbnailDto? = null,
  @Json(name = "default") val defaultThumb: YouTubeThumbnailDto? = null,
)

@JsonClass(generateAdapter = true)
data class YouTubeThumbnailDto(
  val url: String? = null,
)

@JsonClass(generateAdapter = true)
data class YouTubeVideosResponseDto(
  val nextPageToken: String? = null,
  val items: List<YouTubeVideoItemDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class YouTubeVideoItemDto(
  val id: String = "",
  val snippet: YouTubeSnippetDto? = null,
  val contentDetails: YouTubeContentDetailsDto? = null,
  val status: YouTubeVideoStatusDto? = null,
)

@JsonClass(generateAdapter = true)
data class YouTubeContentDetailsDto(
  val duration: String? = null,
  val regionRestriction: YouTubeRegionRestrictionDto? = null,
)

@JsonClass(generateAdapter = true)
data class YouTubeRegionRestrictionDto(
  val allowed: List<String>? = null,
  val blocked: List<String>? = null,
)

@JsonClass(generateAdapter = true)
data class YouTubeVideoStatusDto(
  val embeddable: Boolean? = null,
  val privacyStatus: String? = null,
)

@JsonClass(generateAdapter = true)
data class BackendDiscoveryResponseDto(
  val items: List<BackendTrackDto> = emptyList(),
  val nextPageToken: String? = null,
  val cached: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class BackendTrackDto(
  val providerId: String = "youtube",
  val providerContentId: String = "",
  val title: String = "",
  val artist: String = "",
  val album: String = "",
  val artworkUri: String? = null,
  val durationMs: Long = 0L,
  val embeddable: Boolean = true,
  val contentKind: String = "Video",
)

@JsonClass(generateAdapter = true)
data class AppleDeveloperTokenStatusDto(
  val configured: Boolean = false,
  val message: String = "",
  val storefront: String = "us",
)

interface YouTubeApiService {
  @GET("youtube/v3/search")
  suspend fun searchYouTube(
    @Query("part") part: String = "snippet",
    @Query("q") query: String,
    @Query("type") type: String = "video",
    @Query("videoCategoryId") videoCategoryId: String? = "10",
    @Query("regionCode") regionCode: String = "BD",
    @Query("relevanceLanguage") relevanceLanguage: String = "en",
    @Query("maxResults") maxResults: Int = 20,
    @Query("pageToken") pageToken: String? = null,
    @Query("videoEmbeddable") videoEmbeddable: String? = "true",
    @Query("key") apiKey: String,
  ): Response<YouTubeSearchResponseDto>

  @GET("youtube/v3/videos")
  suspend fun getVideosByIds(
    @Query("part") part: String = "snippet,contentDetails,status",
    @Query("id") ids: String,
    @Query("key") apiKey: String,
  ): Response<YouTubeVideosResponseDto>

  @GET("youtube/v3/videos")
  suspend fun getMostPopularMusic(
    @Query("part") part: String = "snippet,contentDetails,status",
    @Query("chart") chart: String = "mostPopular",
    @Query("videoCategoryId") videoCategoryId: String = "10",
    @Query("regionCode") regionCode: String = "BD",
    @Query("maxResults") maxResults: Int = 15,
    @Query("pageToken") pageToken: String? = null,
    @Query("key") apiKey: String,
  ): Response<YouTubeVideosResponseDto>

  @GET
  suspend fun searchViaBackend(
    @Url fullUrl: String,
    @Query("q") query: String,
    @Query("category") category: String,
    @Query("region") regionCode: String,
    @Query("lang") language: String,
    @Query("pageToken") pageToken: String? = null,
  ): Response<BackendDiscoveryResponseDto>

  @GET
  suspend fun recommendationsViaBackend(
    @Url fullUrl: String,
    @Query("region") regionCode: String,
    @Query("seed") seed: String? = null,
  ): Response<BackendDiscoveryResponseDto>

  @GET
  suspend fun appleDeveloperTokenStatus(
    @Url fullUrl: String,
  ): Response<AppleDeveloperTokenStatusDto>

  @GET
  suspend fun searchAppleViaBackend(
    @Url fullUrl: String,
    @Query("q") query: String,
  ): Response<BackendDiscoveryResponseDto>
}
