package com.example.feature.youtube

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.ChassisStyle
import com.example.core.designsystem.HardwareLed
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.SkeuoChipButton
import com.example.core.designsystem.SkeuoPanel
import com.example.core.designsystem.SkeuoPhysicalButton
import com.example.core.designsystem.SourceBadge
import com.example.core.security.WebViewSecurityPolicy
import com.example.domain.model.MusicTrack
import com.example.feature.common.TrackRowCard

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubePlayerScreen(
  track: MusicTrack,
  relatedTracks: List<MusicTrack>,
  isFavorite: Boolean,
  onBack: () -> Unit,
  onToggleFavorite: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onSelectRelated: (MusicTrack) -> Unit,
  onPauseLocalPlayback: () -> Unit = {},
) {
  BackHandler(onBack = onBack)

  val colors = LocalMindColors.current
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val controller =
    remember(onPauseLocalPlayback) {
      YouTubePlayerController(onYouTubePlaybackStarted = onPauseLocalPlayback)
    }
  val uiState by controller.uiState.collectAsStateWithLifecycle()

  val isValidId =
    remember(track.providerContentId) {
      WebViewSecurityPolicy.isValidYouTubeVideoId(track.providerContentId)
    }

  val webView =
    remember(context) {
      WebView(context).apply {
        settings.apply {
          javaScriptEnabled = true
          domStorageEnabled = true
          mediaPlaybackRequiresUserGesture = false
          allowFileAccess = false
          allowContentAccess = false
          mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
          javaScriptCanOpenWindowsAutomatically = false
          setSupportMultipleWindows(false)
        }
        webChromeClient = WebChromeClient()
      }
    }

  LaunchedEffect(track.providerContentId) {
    controller.cueVideo(track.providerContentId)
  }

  DisposableEffect(lifecycleOwner, webView, controller) {
    val observer = LifecycleEventObserver { _, event ->
      controller.onLifecycleEvent(event, webView)
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      controller.release(webView)
    }
  }

  DisposableEffect(track.providerContentId, uiState.reloadCounter, controller) {
    if (!isValidId) {
      controller.cueVideo(track.providerContentId)
      onDispose {}
    } else {
      val bridge =
        object {
          @JavascriptInterface
          fun onPlayerReady() {
            webView.post { controller.onPlayerReady() }
          }

          @JavascriptInterface
          fun onStateChange(stateCode: Int) {
            webView.post { controller.onStateChange(stateCode) }
          }

          @JavascriptInterface
          fun onPlayerError(errorCode: Int) {
            webView.post { controller.onPlayerError(errorCode) }
          }
        }

      webView.removeJavascriptInterface("MindYouTubeBridge")
      webView.addJavascriptInterface(bridge, "MindYouTubeBridge")
      webView.webViewClient =
        object : WebViewClient() {
          override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
          ): Boolean {
            val targetUrl = request?.url?.toString()
            return WebViewSecurityPolicy.isBlockedWatchOrExternalNavigation(targetUrl)
          }

          override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
          ) {
            if (request?.isForMainFrame == true) {
              controller.onNetworkError()
            }
          }
        }

      val html = YouTubePlayerController.buildOfficialIframeHtml(track.providerContentId)
      webView.loadDataWithBaseURL("https://mindmusic.app/", html, "text/html", "utf-8", null)
      onDispose {}
    }
  }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier =
      Modifier
        .fillMaxSize()
        .background(colors.background)
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Column(
      modifier =
        Modifier
          .widthIn(max = 600.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        SkeuoPhysicalButton(
          onClick = onBack,
          size = 48.dp,
          contentDescription = stringResource(R.string.cd_back),
          icon = Icons.AutoMirrored.Rounded.ArrowBack,
          modifier = Modifier.testTag("youtube_player_back_btn"),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text("YouTube player", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
          Spacer(modifier = Modifier.height(4.dp))
          SourceBadge(sourceType = track.sourceType)
        }
        SkeuoPhysicalButton(
          onClick = controller::requestReload,
          size = 48.dp,
          contentDescription = "Reload embedded player",
          icon = Icons.Rounded.Refresh,
        )
      }

      SkeuoPanel(
        style = ChassisStyle.ELEVATED,
        cornerRadius = 16.dp,
        modifier = Modifier.fillMaxWidth().testTag("youtube_embed_container"),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.insetSurface),
          ) {
            if (isValidId && uiState.errorDetail == null) {
              AndroidView(
                factory = { webView },
                modifier = Modifier.fillMaxSize().testTag("youtube_iframe_webview"),
              )
            }
            if (uiState.embedState == EmbedPlayerState.LOADING) {
              CircularProgressIndicator(color = colors.accentCyan)
            }
            if (uiState.errorDetail != null) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(16.dp),
              ) {
                Text("Playback unavailable", style = MaterialTheme.typography.titleMedium, color = colors.danger)
                Spacer(modifier = Modifier.height(8.dp))
                Text(uiState.errorDetail.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
          ) {
            HardwareLed(
              active = uiState.embedState == EmbedPlayerState.PLAYING,
              label = uiState.embedState.label,
              activeColor = colors.accentCyan,
            )
            Text(
              text = "YouTube IFrame · Online Only",
              style = MaterialTheme.typography.labelSmall,
              color = colors.secondaryText,
            )
          }
        }
      }

      SkeuoPanel(style = ChassisStyle.RECESSED, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(track.title, style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
          Text(
            "${track.artist} · ${track.formattedDuration} · Streaming only (offline downloads apply to local & permitted audio)",
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeuoChipButton(
              label = if (isFavorite) "Favorited" else "Favorite",
              selected = isFavorite,
              leadingIcon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
              onClick = onToggleFavorite,
              modifier = Modifier.weight(1f),
            )
            SkeuoChipButton(
              label = "Add to playlist",
              selected = false,
              leadingIcon = Icons.AutoMirrored.Rounded.PlaylistAdd,
              onClick = onAddToPlaylist,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      if (relatedTracks.isNotEmpty()) {
        Text("Up next in discovery", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          relatedTracks.filter { it.providerContentId != track.providerContentId }.take(8).forEach { rel ->
            TrackRowCard(
              track = rel,
              onClick = { onSelectRelated(rel) },
              onToggleFavorite = {},
            )
          }
        }
      }
    }
  }
}
