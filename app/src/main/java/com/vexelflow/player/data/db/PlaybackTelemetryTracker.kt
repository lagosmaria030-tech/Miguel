package com.vexelflow.player.data.db

import android.content.Context
import android.os.SystemClock
import com.vexelflow.player.model.MediaItemLocal
import com.vexelflow.player.model.MediaType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class PlaybackTelemetryTracker(
    context: Context,
    private val mediaType: MediaType,
    private val folderName: String
) {
    private val dao = VexelDatabase.getInstance(context).playbackSessionDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    private var currentItem: MediaItemLocal? = null
    private var knownFileDurationMs: Long = 0L
    private var sessionId: Long = 0L
    private var startedAtMs: Long = 0L
    private var accumulatedActiveMs: Long = 0L
    private var lastPlayRealtimeMs: Long = 0L
    private var isPlayingNow: Boolean = false

    @Synchronized
    fun startOrSwitchTrack(item: MediaItemLocal, currentlyPlaying: Boolean) {
        if (currentItem != null) {
            flushLocked(resetAfter = true)
        }
        currentItem = item
        knownFileDurationMs = item.durationMs
        sessionId = 0L
        startedAtMs = 0L
        accumulatedActiveMs = 0L
        lastPlayRealtimeMs = 0L
        isPlayingNow = false
        if (currentlyPlaying) {
            onIsPlayingChanged(true)
        }
    }

    @Synchronized
    fun updateKnownDuration(durationMs: Long) {
        if (durationMs > 0L) {
            knownFileDurationMs = durationMs
        }
    }

    @Synchronized
    fun onIsPlayingChanged(playing: Boolean) {
        val nowRealtime = SystemClock.elapsedRealtime()
        if (playing && !isPlayingNow) {
            if (startedAtMs == 0L) {
                startedAtMs = System.currentTimeMillis()
            }
            lastPlayRealtimeMs = nowRealtime
            isPlayingNow = true
        } else if (!playing && isPlayingNow) {
            if (lastPlayRealtimeMs > 0L) {
                accumulatedActiveMs += (nowRealtime - lastPlayRealtimeMs).coerceAtLeast(0L)
            }
            lastPlayRealtimeMs = 0L
            isPlayingNow = false
            flushLocked(resetAfter = false)
        }
    }

    @Synchronized
    fun periodicCheckpoint() {
        if (!isPlayingNow) return
        val nowRealtime = SystemClock.elapsedRealtime()
        if (lastPlayRealtimeMs > 0L) {
            accumulatedActiveMs += (nowRealtime - lastPlayRealtimeMs).coerceAtLeast(0L)
            lastPlayRealtimeMs = nowRealtime
        }
        flushLocked(resetAfter = false)
    }

    @Synchronized
    fun stopAndFlush() {
        if (isPlayingNow && lastPlayRealtimeMs > 0L) {
            val nowRealtime = SystemClock.elapsedRealtime()
            accumulatedActiveMs += (nowRealtime - lastPlayRealtimeMs).coerceAtLeast(0L)
            lastPlayRealtimeMs = 0L
            isPlayingNow = false
        }
        flushLocked(resetAfter = true)
    }

    private fun flushLocked(resetAfter: Boolean) {
        val item = currentItem ?: return
        if (startedAtMs == 0L || accumulatedActiveMs < 1000L) {
            if (resetAfter) {
                currentItem = null
                sessionId = 0L
                startedAtMs = 0L
                accumulatedActiveMs = 0L
            }
            return
        }

        val endMs = System.currentTimeMillis().coerceAtLeast(startedAtMs)
        val localDate = Instant.ofEpochMilli(startedAtMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

        val entity = PlaybackSessionEntity(
            id = sessionId,
            mediaTitle = item.name,
            folderName = folderName,
            mediaType = mediaType.name,
            fileDurationMs = knownFileDurationMs.coerceAtLeast(0L),
            activeWatchedMs = accumulatedActiveMs,
            startedAtMs = startedAtMs,
            endedAtMs = endMs,
            dateKey = localDate.format(dateFormatter),
            year = localDate.year,
            month = localDate.monthValue,
            dayOfMonth = localDate.dayOfMonth
        )

        val existingId = sessionId
        if (resetAfter) {
            currentItem = null
            sessionId = 0L
            startedAtMs = 0L
            accumulatedActiveMs = 0L
        }

        scope.launch {
            if (existingId == 0L) {
                val newId = dao.insertSession(entity)
                if (!resetAfter) {
                    setSessionIdIfActive(newId, entity.startedAtMs)
                }
            } else {
                dao.updateSession(entity)
            }
        }
    }

    @Synchronized
    private fun setSessionIdIfActive(newId: Long, expectedStartMs: Long) {
        if (startedAtMs == expectedStartMs && sessionId == 0L) {
            sessionId = newId
        }
    }
}
