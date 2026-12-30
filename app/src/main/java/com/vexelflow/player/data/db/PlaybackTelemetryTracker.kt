package com.vexelflow.player.data.db

import android.content.Context
import com.vexelflow.player.history.domain.PlaybackTracker
import com.vexelflow.player.model.MediaItemLocal
import com.vexelflow.player.model.MediaType

class PlaybackTelemetryTracker(
    context: Context,
    mediaType: MediaType,
    folderName: String,
    videoPosProvider: () -> Long = { 0L }
) {
    private val delegate = PlaybackTracker(context, mediaType, folderName, videoPosProvider)

    fun startOrSwitchTrack(item: MediaItemLocal, currentlyPlaying: Boolean) {
        delegate.startTrack(item, currentlyPlaying)
    }

    fun updateKnownDuration(durationMs: Long) {
        delegate.updateDuration(durationMs)
    }

    fun onIsPlayingChanged(playing: Boolean) {
        delegate.onPlayStateChanged(playing)
    }

    fun onBuffering(buffering: Boolean) {
        delegate.onBuffering(buffering)
    }

    fun onSeek(fromMs: Long, toMs: Long) {
        delegate.onSeek(fromMs, toMs)
    }

    fun onCompleted() {
        delegate.onCompleted()
    }

    fun periodicCheckpoint() {
        delegate.checkpoint()
    }

    fun stopAndFlush() {
        delegate.stopAndFlush()
    }
}
