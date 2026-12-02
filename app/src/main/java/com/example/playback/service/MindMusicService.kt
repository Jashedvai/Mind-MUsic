package com.example.playback.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.MindMusicApplication
import com.example.playback.HiFiAudioFocusManager
import com.example.playback.effects.FiveBandEqualizerAudioProcessor
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MindMusicService : MediaSessionService() {

  private var mediaSession: MediaSession? = null
  private var player: ExoPlayer? = null
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()

    val appContainer = (application as? MindMusicApplication)?.container
    val eqProcessor = appContainer?.equalizerAudioProcessor ?: FiveBandEqualizerAudioProcessor()
    val focusManager = appContainer?.hiFiAudioFocusManager ?: HiFiAudioFocusManager(this, serviceScope)

    val audioAttributes = focusManager.media3AudioAttributes

    val renderersFactory =
      object : DefaultRenderersFactory(this) {
        override fun buildAudioSink(
          context: Context,
          enableFloatOutput: Boolean,
          enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink =
          DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessors(arrayOf(eqProcessor))
            .build()
      }

    val exoPlayer =
      ExoPlayer.Builder(this, renderersFactory)
        .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
        .setHandleAudioBecomingNoisy(true)
        .build()

    focusManager.attachPlayer(exoPlayer)

    exoPlayer.addListener(
      object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
          val app = application as? MindMusicApplication ?: return
          app.container.audioEffectsController.attachToAudioSession(audioSessionId)
        }
      }
    )

    val sessionActivityIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    setMediaNotificationProvider(DefaultMediaNotificationProvider.Builder(this).build())

    mediaSession =
      MediaSession.Builder(this, exoPlayer)
        .setSessionActivity(sessionActivityIntent)
        .setCallback(MindMediaSessionCallback())
        .build()

    player = exoPlayer
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
    mediaSession

  override fun onTaskRemoved(rootIntent: Intent?) {
    val currentPlayer = mediaSession?.player
    if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    val app = application as? MindMusicApplication
    app?.container?.hiFiAudioFocusManager?.detachPlayer()
    app?.container?.audioEffectsController?.release()
    mediaSession?.run {
      player.release()
      release()
    }
    mediaSession = null
    player = null
    serviceScope.cancel()
    super.onDestroy()
  }

  @OptIn(UnstableApi::class)
  private inner class MindMediaSessionCallback : MediaSession.Callback {
    override fun onPlaybackResumption(
      mediaSession: MediaSession,
      controller: MediaSession.ControllerInfo,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
      val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
      serviceScope.launch {
        runCatching {
          val container = (application as MindMusicApplication).container
          val session = container.preferencesRepository.playbackSessionFlow.first()
          val tracks = container.libraryRepository.getTracksByIds(session.queueTrackIds)
          val mediaItems =
            tracks.filter { it.localUri != null }.map { track ->
              MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(track.localUri)
                .setMediaMetadata(
                  androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .setArtworkUri(track.artworkUri?.let { android.net.Uri.parse(it) })
                    .build()
                )
                .build()
            }
          val startIdx =
            tracks.indexOfFirst { it.id == session.lastTrackId }.coerceAtLeast(0)
          future.set(
            MediaSession.MediaItemsWithStartPosition(
              mediaItems,
              startIdx,
              session.lastPositionMs,
            )
          )
        }.onFailure { err ->
          future.setException(err)
        }
      }
      return future
    }
  }
}
