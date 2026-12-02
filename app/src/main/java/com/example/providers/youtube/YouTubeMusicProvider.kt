package com.example.providers.youtube

import com.example.core.network.BackendDiscoveryResponseDto
import com.example.core.network.YouTubeApiService
import com.example.core.network.YouTubeVideoItemDto
import com.example.core.security.CredentialStatusProvider
import com.example.core.security.WebViewSecurityPolicy
import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackCapabilities
import com.example.domain.model.SourceType
import com.example.domain.model.TrackAvailability
import com.example.domain.model.YouTubeCategory
import com.example.domain.model.YouTubeDiscoverySection
import com.example.domain.model.YouTubeError
import com.example.domain.model.YouTubeSearchPage
import com.example.domain.provider.MusicProvider
import com.example.domain.provider.ProviderSearchResult
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.IOException
import java.util.Locale

class YouTubeException(val error: YouTubeError) : Exception(error.toString())

class YouTubeMusicProvider(
  private val apiService: YouTubeApiService,
  private val isNetworkAvailable: () -> Boolean,
  private val backendUrlProvider: () -> String,
) : MusicProvider {

  override val providerId: String = "youtube"
  override val displayName: String = "YouTube Discovery"
  override val sourceType: SourceType = SourceType.YOUTUBE_EMBEDDED
  override val capabilities: PlaybackCapabilities = PlaybackCapabilities.YouTubeEmbedded

  private data class CacheEntry(
    val page: YouTubeSearchPage,
    val expiresAtMs: Long,
  )

  private val cacheMutex = Mutex()
  private val searchCache = LinkedHashMap<String, CacheEntry>(32, 0.75f, true)
  private val cacheTtlMs = 5 * 60 * 1000L

  override suspend fun search(query: String, pageToken: String?): Result<ProviderSearchResult> {
    return searchByCategory(
      rawQuery = query,
      category = YouTubeCategory.SONGS,
      regionCode = "BD",
      languageCode = "en",
      pageToken = pageToken,
    ).map { page ->
      ProviderSearchResult(
        items = page.items,
        nextPageToken = page.nextPageToken,
        fromCache = page.fromCache,
      )
    }
  }

  suspend fun searchByCategory(
    rawQuery: String,
    category: YouTubeCategory,
    regionCode: String = "BD",
    languageCode: String = "en",
    pageToken: String? = null,
  ): Result<YouTubeSearchPage> {
    val normalizedQuery = normalizeQuery(rawQuery)
    if (normalizedQuery.isBlank()) {
      return Result.success(
        YouTubeSearchPage(
          query = "",
          category = category,
          regionCode = regionCode,
          items = emptyList(),
          nextPageToken = null,
        )
      )
    }

    val cacheKey = "$normalizedQuery|${category.name}|$regionCode|$languageCode|${pageToken.orEmpty()}"
    val cached = cacheMutex.withLock {
      val hit = searchCache[cacheKey]
      if (hit != null && hit.expiresAtMs > System.currentTimeMillis()) {
        hit.page.copy(fromCache = true)
      } else {
        searchCache.remove(cacheKey)
        null
      }
    }
    if (cached != null) return Result.success(cached)

    if (!isNetworkAvailable()) {
      return Result.failure(YouTubeException(YouTubeError.Offline))
    }

    val backendUrl = CredentialStatusProvider.getConfiguredBackendBaseUrl(backendUrlProvider())
    if (backendUrl != null) {
      return searchViaBackendProxy(backendUrl, normalizedQuery, category, regionCode, languageCode, pageToken, cacheKey)
    }

    val apiKey = CredentialStatusProvider.getYouTubeApiKeyOrNull()
      ?: return Result.failure(
        YouTubeException(
          if (CredentialStatusProvider.isYouTubeApiKeyActuallyOAuthClientId()) {
            YouTubeError.OAuthClientIdProvidedAsApiKey
          } else {
            YouTubeError.MissingCredentials
          }
        )
      )

    return searchDirectlyWithApiKey(
      apiKey = apiKey,
      normalizedQuery = normalizedQuery,
      category = category,
      regionCode = regionCode,
      languageCode = languageCode,
      pageToken = pageToken,
      cacheKey = cacheKey,
    )
  }

  suspend fun fetchDiscoverySections(
    regionCode: String = "BD",
    languageCode: String = "en",
    recentHistory: List<MusicTrack>,
    recentQueries: List<String>,
  ): Result<List<YouTubeDiscoverySection>> {
    if (!isNetworkAvailable()) {
      return Result.failure(YouTubeException(YouTubeError.Offline))
    }

    val sections = mutableListOf<YouTubeDiscoverySection>()
    if (recentHistory.isNotEmpty()) {
      sections.add(
        YouTubeDiscoverySection(
          id = "recently_played_yt",
          title = "Recently Played",
          subtitle = "Local playback & discovery history",
          items = recentHistory.take(10),
          isHistoryBased = true,
        )
      )
    }

    val backendUrl = CredentialStatusProvider.getConfiguredBackendBaseUrl(backendUrlProvider())
    val apiKey = CredentialStatusProvider.getYouTubeApiKeyOrNull()
    if (backendUrl == null && apiKey == null) {
      return if (sections.isNotEmpty()) {
        Result.success(sections)
      } else if (CredentialStatusProvider.isYouTubeApiKeyActuallyOAuthClientId()) {
        Result.failure(YouTubeException(YouTubeError.OAuthClientIdProvidedAsApiKey))
      } else {
        Result.failure(YouTubeException(YouTubeError.MissingCredentials))
      }
    }

    if (backendUrl != null) {
      val seed = recentQueries.firstOrNull() ?: recentHistory.firstOrNull()?.artist
      val response =
        runCatching {
          apiService.recommendationsViaBackend(
            fullUrl = "${backendUrl}api/v1/youtube/recommendations",
            regionCode = regionCode,
            seed = seed,
          )
        }
      response.onSuccess { res ->
        if (res.isSuccessful) {
          val tracks = mapBackendTracks(res.body())
          if (tracks.isNotEmpty()) {
            sections.add(
              YouTubeDiscoverySection(
                id = "popular_region",
                title = if (regionCode == "BD") "Popular in Bangladesh" else "Trending Music ($regionCode)",
                subtitle = "Official YouTube Music chart",
                items = tracks,
              )
            )
          }
        }
      }
      return Result.success(sections)
    }

    // Direct API key mode
    val popularRes =
      runCatching {
        apiService.getMostPopularMusic(
          regionCode = regionCode,
          maxResults = 12,
          apiKey = apiKey!!,
        )
      }
    popularRes.fold(
      onSuccess = { resp ->
        if (resp.isSuccessful) {
          val popularTracks =
            resp.body()?.items.orEmpty()
              .mapNotNull { mapVideoItem(it, regionCode, "Trending Music") }
              .distinctBy { it.providerContentId }
          if (popularTracks.isNotEmpty()) {
            sections.add(
              YouTubeDiscoverySection(
                id = "popular_region",
                title = if (regionCode == "BD") "Popular in Bangladesh" else "Trending Music ($regionCode)",
                subtitle = "Official YouTube chart · Region $regionCode",
                items = popularTracks,
              )
            )
          }
        } else {
          return Result.failure(mapHttpError(resp.code(), resp.errorBody()?.string().orEmpty()))
        }
      },
      onFailure = { err ->
        return Result.failure(mapThrowable(err))
      },
    )

    val seedQuery = recentQueries.firstOrNull() ?: recentHistory.firstOrNull()?.artist
    if (!seedQuery.isNullOrBlank()) {
      searchByCategory(
        rawQuery = seedQuery,
        category = YouTubeCategory.OFFICIAL_AUDIO,
        regionCode = regionCode,
        languageCode = languageCode,
      ).onSuccess { recPage ->
        if (recPage.items.isNotEmpty()) {
          sections.add(
            YouTubeDiscoverySection(
              id = "recommended_metadata",
              title = "Based on \"$seedQuery\"",
              subtitle = "Metadata-matched from your recent activity",
              items = recPage.items.take(10),
              isHistoryBased = true,
            )
          )
        }
      }
    }

    return Result.success(sections)
  }

  override suspend fun getTrackMetadata(providerContentId: String): Result<MusicTrack?> {
    if (!WebViewSecurityPolicy.isValidYouTubeVideoId(providerContentId)) {
      return Result.success(null)
    }
    val apiKey = CredentialStatusProvider.getYouTubeApiKeyOrNull() ?: return Result.success(null)
    return runCatching {
      val response = apiService.getVideosByIds(ids = providerContentId, apiKey = apiKey)
      if (!response.isSuccessful) {
        throw mapHttpError(response.code(), response.errorBody()?.string().orEmpty())
      }
      response.body()?.items?.firstOrNull()?.let { mapVideoItem(it, "BD", "Video") }
    }
  }

  override suspend fun getRelated(track: MusicTrack): Result<List<MusicTrack>> {
    val query = "${track.artist} ${track.title}".trim()
    return searchByCategory(query, YouTubeCategory.SONGS).map { page ->
      page.items.filter { it.providerContentId != track.providerContentId }.take(10)
    }
  }

  override suspend fun checkAvailability(track: MusicTrack): TrackAvailability {
    if (!isNetworkAvailable()) return TrackAvailability.REQUIRES_NETWORK
    return track.availability
  }

  private suspend fun searchViaBackendProxy(
    backendUrl: String,
    normalizedQuery: String,
    category: YouTubeCategory,
    regionCode: String,
    languageCode: String,
    pageToken: String?,
    cacheKey: String,
  ): Result<YouTubeSearchPage> {
    return try {
      val response =
        apiService.searchViaBackend(
          fullUrl = "${backendUrl}api/v1/youtube/search",
          query = normalizedQuery,
          category = category.name,
          regionCode = regionCode,
          language = languageCode,
          pageToken = pageToken,
        )
      if (!response.isSuccessful) {
        return Result.failure(mapHttpError(response.code(), response.errorBody()?.string().orEmpty()))
      }
      val body = response.body()
      val items = mapBackendTracks(body).distinctBy { it.providerContentId }
      val page =
        YouTubeSearchPage(
          query = normalizedQuery,
          category = category,
          regionCode = regionCode,
          items = items,
          nextPageToken = body?.nextPageToken,
          fromCache = body?.cached == true,
        )
      putInCache(cacheKey, page)
      Result.success(page)
    } catch (t: Throwable) {
      Result.failure(mapThrowable(t))
    }
  }

  private suspend fun searchDirectlyWithApiKey(
    apiKey: String,
    normalizedQuery: String,
    category: YouTubeCategory,
    regionCode: String,
    languageCode: String,
    pageToken: String?,
    cacheKey: String,
  ): Result<YouTubeSearchPage> {
    return try {
      val effectiveQuery = buildCategoryQuery(normalizedQuery, category)
      val searchResponse =
        apiService.searchYouTube(
          query = effectiveQuery,
          type = category.searchType,
          videoCategoryId = category.videoCategoryId,
          regionCode = regionCode,
          relevanceLanguage = languageCode,
          maxResults = 20,
          pageToken = pageToken,
          videoEmbeddable = if (category.searchType == "video") "true" else null,
          apiKey = apiKey,
        )

      if (!searchResponse.isSuccessful) {
        return Result.failure(mapHttpError(searchResponse.code(), searchResponse.errorBody()?.string().orEmpty()))
      }

      val searchBody = searchResponse.body()
      val searchItems = searchBody?.items.orEmpty()

      if (category.searchType != "video") {
        val mapped =
          searchItems.mapNotNull { item ->
            val contentId = item.id?.playlistId ?: item.id?.channelId ?: return@mapNotNull null
            val snippet = item.snippet ?: return@mapNotNull null
            val thumb = snippet.thumbnails?.high?.url ?: snippet.thumbnails?.medium?.url ?: snippet.thumbnails?.defaultThumb?.url
            MusicTrack(
              id = "youtube:$contentId",
              providerId = providerId,
              providerContentId = contentId,
              title = decodeHtmlEntities(snippet.title.orEmpty()),
              artist = decodeHtmlEntities(snippet.channelTitle.orEmpty()),
              album = category.label,
              artworkUri = thumb,
              durationMs = 0L,
              sourceType = SourceType.YOUTUBE_EMBEDDED,
              availability = TrackAvailability.REQUIRES_NETWORK,
              capabilities = PlaybackCapabilities.YouTubeEmbedded,
              contentKind = category.label,
            )
          }.distinctBy { it.providerContentId }

        val page =
          YouTubeSearchPage(
            query = normalizedQuery,
            category = category,
            regionCode = regionCode,
            items = mapped,
            nextPageToken = searchBody?.nextPageToken,
          )
        putInCache(cacheKey, page)
        return Result.success(page)
      }

      // Enrich video results with exact duration, embeddability, and region restrictions
      val videoIds =
        searchItems.mapNotNull { it.id?.videoId }
          .filter { WebViewSecurityPolicy.isValidYouTubeVideoId(it) }
          .distinct()

      if (videoIds.isEmpty()) {
        val emptyPage =
          YouTubeSearchPage(
            query = normalizedQuery,
            category = category,
            regionCode = regionCode,
            items = emptyList(),
            nextPageToken = searchBody?.nextPageToken,
          )
        return Result.success(emptyPage)
      }

      val detailsResponse = apiService.getVideosByIds(ids = videoIds.joinToString(","), apiKey = apiKey)
      val detailMap =
        if (detailsResponse.isSuccessful) {
          detailsResponse.body()?.items.orEmpty().associateBy { it.id }
        } else {
          emptyMap()
        }

      val mappedTracks =
        videoIds.mapNotNull { vid ->
          val detail = detailMap[vid]
          if (detail != null) {
            mapVideoItem(detail, regionCode, category.label)
          } else {
            val snippet = searchItems.firstOrNull { it.id?.videoId == vid }?.snippet
            snippet?.let {
              val thumb = it.thumbnails?.high?.url ?: it.thumbnails?.medium?.url ?: it.thumbnails?.defaultThumb?.url
              MusicTrack(
                id = "youtube:$vid",
                providerId = providerId,
                providerContentId = vid,
                title = decodeHtmlEntities(it.title.orEmpty()),
                artist = decodeHtmlEntities(it.channelTitle.orEmpty()),
                album = "YouTube Discovery",
                artworkUri = thumb,
                durationMs = 0L,
                sourceType = SourceType.YOUTUBE_EMBEDDED,
                availability = TrackAvailability.REQUIRES_NETWORK,
                capabilities = PlaybackCapabilities.YouTubeEmbedded,
                contentKind = category.label,
              )
            }
          }
        }.distinctBy { it.providerContentId }

      val page =
        YouTubeSearchPage(
          query = normalizedQuery,
          category = category,
          regionCode = regionCode,
          items = mappedTracks,
          nextPageToken = searchBody?.nextPageToken,
        )
      putInCache(cacheKey, page)
      Result.success(page)
    } catch (t: Throwable) {
      Result.failure(mapThrowable(t))
    }
  }

  private fun mapVideoItem(
    item: YouTubeVideoItemDto,
    regionCode: String,
    contentKind: String,
  ): MusicTrack? {
    val videoId = item.id
    if (!WebViewSecurityPolicy.isValidYouTubeVideoId(videoId)) return null
    val snippet = item.snippet ?: return null
    val thumb = snippet.thumbnails?.high?.url ?: snippet.thumbnails?.medium?.url ?: snippet.thumbnails?.defaultThumb?.url
    val durationMs = parseIso8601DurationMs(item.contentDetails?.duration)

    val blockedRegions = item.contentDetails?.regionRestriction?.blocked.orEmpty()
    val allowedRegions = item.contentDetails?.regionRestriction?.allowed
    val isRegionBlocked =
      blockedRegions.any { it.equals(regionCode, ignoreCase = true) } ||
        (allowedRegions != null && allowedRegions.none { it.equals(regionCode, ignoreCase = true) })

    val embeddable = item.status?.embeddable ?: true
    val availability =
      when {
        !embeddable || isRegionBlocked -> TrackAvailability.EMBED_RESTRICTED
        else -> TrackAvailability.REQUIRES_NETWORK
      }

    return MusicTrack(
      id = "youtube:$videoId",
      providerId = providerId,
      providerContentId = videoId,
      title = decodeHtmlEntities(snippet.title.orEmpty()),
      artist = decodeHtmlEntities(snippet.channelTitle.orEmpty()),
      album = "YouTube Discovery",
      artworkUri = thumb,
      durationMs = durationMs,
      sourceType = SourceType.YOUTUBE_EMBEDDED,
      availability = availability,
      capabilities = PlaybackCapabilities.YouTubeEmbedded,
      contentKind = if (snippet.liveBroadcastContent == "live") "Live" else contentKind,
    )
  }

  private fun mapBackendTracks(dto: BackendDiscoveryResponseDto?): List<MusicTrack> {
    return dto?.items.orEmpty().mapNotNull { item ->
      if (item.providerContentId.isBlank()) return@mapNotNull null
      MusicTrack(
        id = "youtube:${item.providerContentId}",
        providerId = item.providerId,
        providerContentId = item.providerContentId,
        title = decodeHtmlEntities(item.title),
        artist = decodeHtmlEntities(item.artist),
        album = item.album.ifBlank { "YouTube Discovery" },
        artworkUri = item.artworkUri,
        durationMs = item.durationMs,
        sourceType = SourceType.YOUTUBE_EMBEDDED,
        availability = if (item.embeddable) TrackAvailability.REQUIRES_NETWORK else TrackAvailability.EMBED_RESTRICTED,
        capabilities = PlaybackCapabilities.YouTubeEmbedded,
        contentKind = item.contentKind,
      )
    }
  }

  private suspend fun putInCache(key: String, page: YouTubeSearchPage) {
    cacheMutex.withLock {
      if (searchCache.size >= 30) {
        val oldestKey = searchCache.entries.firstOrNull()?.key
        if (oldestKey != null) searchCache.remove(oldestKey)
      }
      searchCache[key] = CacheEntry(page, System.currentTimeMillis() + cacheTtlMs)
    }
  }

  private fun mapHttpError(code: Int, errorBody: String): YouTubeException {
    val err =
      when {
        code == 403 && errorBody.contains("quota", ignoreCase = true) -> YouTubeError.QuotaExceeded
        code == 400 || code == 401 || (code == 403 && errorBody.contains("key", ignoreCase = true)) ->
          YouTubeError.InvalidCredentials
        else -> YouTubeError.ApiFailure(code, "YouTube API returned HTTP $code")
      }
    return YouTubeException(err)
  }

  private fun mapThrowable(t: Throwable): YouTubeException {
    return when (t) {
      is YouTubeException -> t
      is HttpException -> mapHttpError(t.code(), "")
      is IOException -> YouTubeException(YouTubeError.NetworkFailure(t.localizedMessage ?: "Network timeout"))
      else -> YouTubeException(YouTubeError.NetworkFailure(t.localizedMessage ?: "Unexpected network error"))
    }
  }

  companion object {
    fun normalizeQuery(raw: String): String =
      raw.trim().replace(Regex("\\s+"), " ")

    fun buildCategoryQuery(normalizedQuery: String, category: YouTubeCategory): String {
      if (category == YouTubeCategory.SONGS || category == YouTubeCategory.ARTISTS_CHANNELS) {
        return normalizedQuery
      }
      val lower = normalizedQuery.lowercase(Locale.US)
      val suffixWords = category.querySuffix.lowercase(Locale.US)
      return if (lower.contains(suffixWords)) normalizedQuery else "$normalizedQuery ${category.querySuffix}"
    }

    fun parseIso8601DurationMs(iso: String?): Long {
      if (iso.isNullOrBlank()) return 0L
      val regex = Regex("^PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?$")
      val match = regex.matchEntire(iso.trim()) ?: return 0L
      val hours = match.groupValues[1].toLongOrNull() ?: 0L
      val minutes = match.groupValues[2].toLongOrNull() ?: 0L
      val seconds = match.groupValues[3].toLongOrNull() ?: 0L
      return ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L
    }

    fun decodeHtmlEntities(input: String): String =
      input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
  }
}
