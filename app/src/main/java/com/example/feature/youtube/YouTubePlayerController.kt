package com.example.feature.youtube

import android.webkit.WebView
import androidx.lifecycle.Lifecycle
import com.example.core.security.WebViewSecurityPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class EmbedPlayerState(val label: String) {
  LOADING("Loading player"),
  BUFFERING("Buffering"),
  PLAYING("Playing"),
  PAUSED("Paused"),
  ENDED("Ended"),
  ERROR("Restricted"),
}

data class YouTubePlayerUiState(
  val videoId: String = "",
  val embedState: EmbedPlayerState = EmbedPlayerState.LOADING,
  val errorDetail: String? = null,
  val errorCode: Int? = null,
  val reloadCounter: Int = 0,
  val isOnlinePlayback: Boolean = true,
)

/**
 * Dedicated controller for official YouTube IFrame embedded playback.
 *
 * Kept strictly separate from Media3 local playback (PlaybackCoordinator).
 * Pauses local Media3 playback when YouTube starts playing, respects foreground
 * lifecycle rules, handles embed/private/age/region/network errors, and never
 * extracts or downloads audio streams.
 */
class YouTubePlayerController(
  private val onYouTubePlaybackStarted: () -> Unit = {},
) {

  private val _uiState = MutableStateFlow(YouTubePlayerUiState())
  val uiState: StateFlow<YouTubePlayerUiState> = _uiState.asStateFlow()

  fun cueVideo(videoId: String) {
    if (!WebViewSecurityPolicy.isValidYouTubeVideoId(videoId)) {
      _uiState.update {
        it.copy(
          videoId = videoId,
          embedState = EmbedPlayerState.ERROR,
          errorCode = 2,
          errorDetail = "Invalid YouTube video ID ($videoId).",
        )
      }
      return
    }
    _uiState.update {
      it.copy(
        videoId = videoId,
        embedState = EmbedPlayerState.LOADING,
        errorDetail = null,
        errorCode = null,
      )
    }
  }

  fun onPlayerReady() {
    _uiState.update { state ->
      if (state.embedState == EmbedPlayerState.LOADING) {
        state.copy(embedState = EmbedPlayerState.PAUSED)
      } else {
        state
      }
    }
  }

  fun onStateChange(stateCode: Int) {
    val nextState =
      when (stateCode) {
        1 -> EmbedPlayerState.PLAYING
        2 -> EmbedPlayerState.PAUSED
        3 -> EmbedPlayerState.BUFFERING
        0 -> EmbedPlayerState.ENDED
        else -> EmbedPlayerState.LOADING
      }
    if (nextState == EmbedPlayerState.PLAYING) {
      onYouTubePlaybackStarted()
    }
    _uiState.update { it.copy(embedState = nextState) }
  }

  fun onPlayerError(errorCode: Int) {
    _uiState.update {
      it.copy(
        embedState = EmbedPlayerState.ERROR,
        errorCode = errorCode,
        errorDetail = mapYouTubeEmbedError(errorCode),
      )
    }
  }

  fun onNetworkError() {
    _uiState.update {
      it.copy(
        embedState = EmbedPlayerState.ERROR,
        errorCode = -1,
        errorDetail = "Network interruption while loading YouTube player. Check connectivity and retry.",
      )
    }
  }

  fun requestReload() {
    _uiState.update {
      it.copy(
        embedState = EmbedPlayerState.LOADING,
        errorDetail = null,
        errorCode = null,
        reloadCounter = it.reloadCounter + 1,
      )
    }
  }

  fun pauseEmbeddedPlayer(webView: WebView?) {
    webView ?: return
    runCatching {
      webView.evaluateJavascript(
        "if (window.ytPlayer && window.ytPlayer.pauseVideo) { window.ytPlayer.pauseVideo(); }",
        null,
      )
      webView.onPause()
    }
  }

  fun resumeEmbeddedPlayer(webView: WebView?) {
    webView ?: return
    runCatching { webView.onResume() }
  }

  fun onLifecycleEvent(event: Lifecycle.Event, webView: WebView?) {
    when (event) {
      Lifecycle.Event.ON_PAUSE -> pauseEmbeddedPlayer(webView)
      Lifecycle.Event.ON_RESUME -> resumeEmbeddedPlayer(webView)
      else -> Unit
    }
  }

  fun release(webView: WebView?) {
    webView ?: return
    runCatching {
      webView.stopLoading()
      webView.removeJavascriptInterface("MindYouTubeBridge")
      webView.loadUrl("about:blank")
      webView.clearHistory()
      webView.destroy()
    }
  }

  companion object {
    fun buildOfficialIframeHtml(videoId: String): String =
      """
      <!DOCTYPE html>
      <html>
      <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
        <style>
          html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #0A0A0B; overflow: hidden; }
          #player { width: 100%; height: 100%; }
        </style>
      </head>
      <body>
        <div id="player"></div>
        <script src="https://www.youtube.com/iframe_api"></script>
        <script>
          var ytPlayer;
          function onYouTubeIframeAPIReady() {
            ytPlayer = new YT.Player('player', {
              width: '100%',
              height: '100%',
              videoId: '$videoId',
              playerVars: {
                controls: 1,
                playsinline: 1,
                rel: 0,
                origin: 'https://mindmusic.app'
              },
              events: {
                'onReady': function() {
                  if (window.MindYouTubeBridge) MindYouTubeBridge.onPlayerReady();
                },
                'onStateChange': function(e) {
                  if (window.MindYouTubeBridge) MindYouTubeBridge.onStateChange(e.data);
                },
                'onError': function(e) {
                  if (window.MindYouTubeBridge) MindYouTubeBridge.onPlayerError(e.data);
                }
              }
            });
          }
        </script>
      </body>
      </html>
      """.trimIndent()

    fun mapYouTubeEmbedError(code: Int): String =
      when (code) {
        2 -> "Invalid YouTube video ID parameter."
        5 -> "HTML5 embedded player playback error."
        100 -> "This video is unavailable, private, or removed."
        101, 150 -> "Playback restricted: the owner disabled embedding or the video is age/region restricted."
        152, 153 -> "Playback blocked by YouTube embed origin verification."
        else -> "Embedded player error (code $code)."
      }
  }
}
