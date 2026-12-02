package com.example.core.security

import com.example.BuildConfig
import java.net.URI

object CredentialStatusProvider {
  private const val YOUTUBE_PLACEHOLDER = "YOUR_YOUTUBE_DATA_API_V3_KEY"

  fun isOAuthClientIdValue(value: String): Boolean =
    value.trim().endsWith(".apps.googleusercontent.com", ignoreCase = true)

  fun isYouTubeApiKeyActuallyOAuthClientId(): Boolean =
    isOAuthClientIdValue(BuildConfig.YOUTUBE_API_KEY)

  fun getYouTubeApiKeyOrNull(): String? {
    val raw = BuildConfig.YOUTUBE_API_KEY.trim()
    if (raw.isBlank() || raw == YOUTUBE_PLACEHOLDER || isOAuthClientIdValue(raw)) {
      return null
    }
    return raw
  }

  fun getConfiguredBackendBaseUrl(userConfiguredUrl: String): String? {
    val buildUrl = BuildConfig.MIND_MUSIC_BACKEND_URL.trim().takeUnless { it == "NONE" }.orEmpty()
    val candidate = userConfiguredUrl.trim().ifBlank { buildUrl }
    if (candidate.isBlank() || candidate == "NONE") return null
    val parsed = runCatching { URI(candidate) }.getOrNull() ?: return null
    if (parsed.scheme?.lowercase() != "https" || parsed.host.isNullOrBlank()) {
      return null
    }
    return candidate.trimEnd('/') + "/"
  }

  fun isYouTubeDiscoveryConfigured(userBackendUrl: String): Boolean =
    getConfiguredBackendBaseUrl(userBackendUrl) != null || getYouTubeApiKeyOrNull() != null
}

object WebViewSecurityPolicy {
  private val ALLOWED_HOSTS =
    setOf(
      "mindmusic.app",
      "www.youtube.com",
      "youtube.com",
      "www.youtube-nocookie.com",
      "youtube-nocookie.com",
      "m.youtube.com",
      "s.ytimg.com",
      "i.ytimg.com",
      "yt3.ggpht.com",
      "googlevideo.com",
    )

  fun isValidYouTubeVideoId(videoId: String): Boolean {
    return videoId.matches(Regex("^[a-zA-Z0-9_-]{11}$"))
  }

  fun isAllowedEmbedNavigation(urlString: String?): Boolean {
    if (urlString.isNullOrBlank()) return false
    if (urlString == "about:blank") return true
    val uri = runCatching { URI(urlString) }.getOrNull() ?: return false
    if (uri.scheme?.lowercase() != "https") return false
    val host = uri.host?.lowercase() ?: return false
    if (ALLOWED_HOSTS.contains(host)) return true
    return host.endsWith(".googlevideo.com") || host.endsWith(".ytimg.com")
  }

  /**
   * Blocks navigation to watch pages or external redirects inside the embedded player frame
   * so clicking YouTube chrome doesn't hijack the WebView into youtube.com/watch.
   */
  fun isBlockedWatchOrExternalNavigation(urlString: String?): Boolean {
    if (urlString.isNullOrBlank()) return true
    val uri = runCatching { URI(urlString) }.getOrNull() ?: return true
    val host = uri.host?.lowercase().orEmpty()
    val path = uri.path.orEmpty()
    if ((host == "www.youtube.com" || host == "youtube.com" || host == "m.youtube.com") &&
      (path.startsWith("/watch") || path.startsWith("/channel") || path.startsWith("/@") || path.startsWith("/shorts"))
    ) {
      return true
    }
    return !isAllowedEmbedNavigation(urlString)
  }
}
