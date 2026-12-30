package com.vexelflow.player.service

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.vexelflow.player.MainActivity
import com.vexelflow.player.data.db.PlaybackTelemetryTracker
import com.vexelflow.player.model.MediaItemLocal
import com.vexelflow.player.model.MediaType
import kotlinx.coroutines.flow.MutableStateFlow

data class MiniPlayerState(
    val mediaId: Long = 0L,
    val title: String = "",
    val artist: String = "",
    val folderName: String = "",
    val uri: Uri? = null,
    val isPlaying: Boolean = false
)

object PlaybackBridge {
    @Volatile
    var isAppInForeground: Boolean = true

    @Volatile
    var activeAudioPlayer: ExoPlayer? = null

    val miniState = MutableStateFlow<MiniPlayerState?>(null)

    var lastPlaylist: List<MediaItemLocal> = emptyList()
    var lastFolderTitle: String = "Audio"

    fun pauseBackgroundAudio() {
        activeAudioPlayer?.let { p ->
            if (p.isPlaying || p.playWhenReady) p.pause()
        }
    }

    fun togglePlayPause() {
        activeAudioPlayer?.let { p ->
            if (p.isPlaying) p.pause() else p.play()
        }
    }

    fun skipNext() {
        activeAudioPlayer?.let { p ->
            if (p.hasNextMediaItem()) p.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        activeAudioPlayer?.let { p ->
            if (p.hasPreviousMediaItem()) p.seekToPreviousMediaItem()
        }
    }

    fun currentIndex(): Int = activeAudioPlayer?.currentMediaItemIndex ?: 0
}

class VexelAudioService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var tracker: PlaybackTelemetryTracker? = null
    private var currentFolderLabel: String = ""

    override fun onCreate() {
        super.onCreate()
        val exoPlayer = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_LOCAL)
        }

        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val item = exoPlayer.currentMediaItem
                if (item != null && tracker == null && isPlaying) {
                    beginTrackingItem(item, true)
                } else {
                    tracker?.onIsPlayingChanged(isPlaying)
                }
                publishMiniState(exoPlayer)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mediaItem != null) {
                    beginTrackingItem(mediaItem, exoPlayer.isPlaying)
                }
                publishMiniState(exoPlayer)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = exoPlayer.duration
                if (dur > 0L) tracker?.updateKnownDuration(dur)
                publishMiniState(exoPlayer)
            }
        })

        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        player = exoPlayer
        PlaybackBridge.activeAudioPlayer = exoPlayer
        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(pendingIntent)
            .build()
    }

    private fun publishMiniState(exoPlayer: ExoPlayer) {
        val item = exoPlayer.currentMediaItem
        if (item == null) {
            PlaybackBridge.miniState.value = null
            return
        }
        val extras = item.mediaMetadata.extras
        val title = item.mediaMetadata.title?.toString() ?: "Audio"
        val artist = item.mediaMetadata.artist?.toString() ?: "Artista desconocido"
        val folder = extras?.getString("folderName") ?: "Audio"
        val mediaId = extras?.getLong("mediaId") ?: item.hashCode().toLong()
        PlaybackBridge.miniState.value = MiniPlayerState(
            mediaId = mediaId,
            title = title,
            artist = artist,
            folderName = folder,
            uri = item.localConfiguration?.uri,
            isPlaying = exoPlayer.isPlaying
        )
    }

    private fun beginTrackingItem(mediaItem: MediaItem, playing: Boolean) {
        val extras = mediaItem.mediaMetadata.extras
        val baseFolder = extras?.getString("folderName") ?: "Audio"
        val label = if (PlaybackBridge.isAppInForeground) baseFolder else "$baseFolder • 2.º plano"
        val title = mediaItem.mediaMetadata.title?.toString() ?: "Audio"
        val durationMs = (extras?.getLong("durationMs") ?: 0L).takeIf { it > 0L }
            ?: (player?.duration ?: 0L).coerceAtLeast(0L)
        val id = extras?.getLong("mediaId") ?: mediaItem.hashCode().toLong()
        val uri = mediaItem.localConfiguration?.uri ?: Uri.EMPTY

        if (label != currentFolderLabel || tracker == null) {
            tracker?.stopAndFlush()
            currentFolderLabel = label
            tracker = PlaybackTelemetryTracker(
                context = this,
                mediaType = MediaType.AUDIO,
                folderName = label
            )
        }

        val local = MediaItemLocal(
            id = id,
            name = title,
            uri = uri,
            durationMs = durationMs,
            sizeBytes = 0L,
            folderKey = baseFolder,
            folderName = label,
            extension = ""
        )
        tracker?.startOrSwitchTrack(local, currentlyPlaying = playing)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        PlaybackBridge.activeAudioPlayer = null
        PlaybackBridge.miniState.value = null
        tracker?.stopAndFlush()
        tracker = null
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }
}
