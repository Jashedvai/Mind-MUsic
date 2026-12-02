package com.example

import com.example.core.network.YouTubeApiService
import com.example.core.network.YouTubeContentDetailsDto
import com.example.core.network.YouTubeResourceIdDto
import com.example.core.network.YouTubeSearchItemDto
import com.example.core.network.YouTubeSearchResponseDto
import com.example.core.network.YouTubeSnippetDto
import com.example.core.network.YouTubeVideoItemDto
import com.example.core.network.YouTubeVideoStatusDto
import com.example.core.network.YouTubeVideosResponseDto
import com.example.core.security.WebViewSecurityPolicy
import com.example.domain.model.YouTubeCategory
import com.example.domain.model.YouTubeError
import com.example.domain.model.formatDurationMs
import com.example.providers.youtube.YouTubeException
import com.example.providers.youtube.YouTubeMusicProvider
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class MindMusicUnitTests {

  @Test
  fun `formatDurationMs formats mm_ss and hh_mm_ss accurately`() {
    assertEquals("--:--", formatDurationMs(0L))
    assertEquals("03:42", formatDurationMs(222_000L))
    assertEquals("1:02:05", formatDurationMs(3_725_000L))
  }

  @Test
  fun `YouTubeMusicProvider parses ISO8601 durations and normalizes queries`() {
    assertEquals(222_000L, YouTubeMusicProvider.parseIso8601DurationMs("PT3M42S"))
    assertEquals(3_725_000L, YouTubeMusicProvider.parseIso8601DurationMs("PT1H2M5S"))
    assertEquals(0L, YouTubeMusicProvider.parseIso8601DurationMs("BAD"))

    assertEquals("arijit singh", YouTubeMusicProvider.normalizeQuery("  arijit   singh  "))
    assertEquals(
      "tahsan official audio",
      YouTubeMusicProvider.buildCategoryQuery("tahsan", YouTubeCategory.OFFICIAL_AUDIO),
    )
    assertEquals(
      "tahsan official audio",
      YouTubeMusicProvider.buildCategoryQuery("tahsan official audio", YouTubeCategory.OFFICIAL_AUDIO),
    )
  }

  @Test
  fun `WebViewSecurityPolicy enforces valid video IDs and blocks watch redirects`() {
    assertTrue(WebViewSecurityPolicy.isValidYouTubeVideoId("dQw4w9WgXcQ"))
    assertFalse(WebViewSecurityPolicy.isValidYouTubeVideoId("bad-id"))
    assertFalse(WebViewSecurityPolicy.isValidYouTubeVideoId("javascript:alert(1)"))

    assertTrue(WebViewSecurityPolicy.isAllowedEmbedNavigation("https://www.youtube.com/embed/dQw4w9WgXcQ"))
    assertTrue(WebViewSecurityPolicy.isBlockedWatchOrExternalNavigation("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
    assertTrue(WebViewSecurityPolicy.isBlockedWatchOrExternalNavigation("https://evil.example.com/phish"))
    assertTrue(WebViewSecurityPolicy.isBlockedWatchOrExternalNavigation("http://www.youtube.com/embed/dQw4w9WgXcQ"))
  }

  @Test
  fun `YouTubeMusicProvider deduplicates results and supports pagination via backend`() = runTest {
    val fakeApi = FakeYouTubeApiService()
    val provider =
      YouTubeMusicProvider(
        apiService = fakeApi,
        isNetworkAvailable = { true },
        backendUrlProvider = { "https://api.mindmusic.test" },
      )

    val page1 = provider.searchByCategory("  lofi   beats ", YouTubeCategory.SONGS, "BD", "en").getOrThrow()
    assertEquals(2, page1.items.size)
    assertEquals("PAGE_2", page1.nextPageToken)
    assertEquals("abc12345678", page1.items[0].providerContentId)

    // Repeat identical query hits TTL cache
    val cachedPage = provider.searchByCategory("lofi beats", YouTubeCategory.SONGS, "BD", "en").getOrThrow()
    assertTrue(cachedPage.fromCache)
    assertEquals(1, fakeApi.backendCalls)
  }

  @Test
  fun `YouTubeMusicProvider maps offline and HTTP 403 quota errors cleanly`() = runTest {
    val offlineProvider =
      YouTubeMusicProvider(
        apiService = FakeYouTubeApiService(),
        isNetworkAvailable = { false },
        backendUrlProvider = { "https://api.mindmusic.test" },
      )
    val offlineErr = offlineProvider.search("test").exceptionOrNull() as YouTubeException
    assertEquals(YouTubeError.Offline, offlineErr.error)

    val quotaProvider =
      YouTubeMusicProvider(
        apiService = FakeYouTubeApiService(returnQuotaError = true),
        isNetworkAvailable = { true },
        backendUrlProvider = { "https://api.mindmusic.test" },
      )
    val quotaErr = quotaProvider.search("test").exceptionOrNull() as YouTubeException
    assertEquals(YouTubeError.QuotaExceeded, quotaErr.error)
  }

  private class FakeYouTubeApiService(private val returnQuotaError: Boolean = false) : YouTubeApiService {
    var backendCalls = 0

    override suspend fun searchYouTube(
      part: String,
      query: String,
      type: String,
      videoCategoryId: String?,
      regionCode: String,
      relevanceLanguage: String,
      maxResults: Int,
      pageToken: String?,
      videoEmbeddable: String?,
      apiKey: String,
    ): Response<YouTubeSearchResponseDto> =
      Response.success(YouTubeSearchResponseDto(items = listOf(YouTubeSearchItemDto(YouTubeResourceIdDto(videoId = "abc12345678"), YouTubeSnippetDto()))))

    override suspend fun getVideosByIds(part: String, ids: String, apiKey: String): Response<YouTubeVideosResponseDto> =
      Response.success(YouTubeVideosResponseDto(items = listOf(YouTubeVideoItemDto("abc12345678", null, YouTubeContentDetailsDto("PT3M00S"), YouTubeVideoStatusDto(true)))))

    override suspend fun getMostPopularMusic(
      part: String,
      chart: String,
      videoCategoryId: String,
      regionCode: String,
      maxResults: Int,
      pageToken: String?,
      apiKey: String,
    ): Response<YouTubeVideosResponseDto> = Response.success(YouTubeVideosResponseDto())

    override suspend fun searchViaBackend(
      fullUrl: String,
      query: String,
      category: String,
      regionCode: String,
      language: String,
      pageToken: String?,
    ): Response<com.example.core.network.BackendDiscoveryResponseDto> {
      backendCalls++
      if (returnQuotaError) {
        return Response.error(
          403,
          "{\"error\":\"quotaExceeded\"}".toResponseBody("application/json".toMediaType()),
        )
      }
      val dto =
        com.example.core.network.BackendDiscoveryResponseDto(
          items = listOf(
            com.example.core.network.BackendTrackDto("youtube", "abc12345678", "Lofi Track 1", "Artist A", "Album", null, 180000L),
            com.example.core.network.BackendTrackDto("youtube", "abc12345678", "Duplicate", "Artist A", "Album", null, 180000L),
            com.example.core.network.BackendTrackDto("youtube", "xyz98765432", "Lofi Track 2", "Artist B", "Album", null, 200000L),
          ),
          nextPageToken = "PAGE_2",
        )
      return Response.success(dto)
    }

    override suspend fun recommendationsViaBackend(
      fullUrl: String,
      regionCode: String,
      seed: String?,
    ): Response<com.example.core.network.BackendDiscoveryResponseDto> =
      Response.success(com.example.core.network.BackendDiscoveryResponseDto())

    override suspend fun appleDeveloperTokenStatus(
      fullUrl: String,
    ): Response<com.example.core.network.AppleDeveloperTokenStatusDto> =
      Response.success(com.example.core.network.AppleDeveloperTokenStatusDto(configured = false))

    override suspend fun searchAppleViaBackend(
      fullUrl: String,
      query: String,
    ): Response<com.example.core.network.BackendDiscoveryResponseDto> =
      Response.success(com.example.core.network.BackendDiscoveryResponseDto())
  }
}
