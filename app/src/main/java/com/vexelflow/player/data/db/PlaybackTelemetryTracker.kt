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
    private val folderName: String,
    private val videoPosProvider: () -> Long = { 0L }
) {
    private val dao = VexelDatabase.getInstance(context).playbackSessionDao()
    private val dbDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + dbDispatcher)
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    // Estado exclusivo del hilo secuencial de base de datos
    private var dbSessionToken: Long = 0L
    private var dbSessionId: Long = 0L
    private var dbSegmentToken: Long = 0L
    private var dbSegmentId: Long = 0L

    // Estado en memoria de la reproducción actual
    private var currentItem: MediaItemLocal? = null
    private var knownFileDurationMs: Long = 0L
    private var sessionToken: Long = 0L
    private var startedAtMs: Long = 0L
    private var accumulatedActiveMs: Long = 0L

    private var segmentToken: Long = 0L
    private var currentSegmentIndex: Int = 1
    private var segmentStartWallMs: Long = 0L
    private var segmentActiveMs: Long = 0L
    private var lastKnownVideoPosMs: Long = 0L

    private var lastPlayRealtimeMs: Long = 0L
    private var isPlayingNow: Boolean = false

    private data class FlushSnapshot(
        val sessionToken: Long,
        val mediaTitle: String,
        val folderName: String,
        val mediaType: String,
        val fileDurationMs: Long,
        val activeWatchedMs: Long,
        val startedAtMs: Long,
        val endedAtMs: Long,
        val dateKey: String,
        val year: Int,
        val month: Int,
        val dayOfMonth: Int,
        val segmentToken: Long,
        val segmentIndex: Int,
        val segmentStartWallMs: Long,
        val segmentEndWallMs: Long,
        val segmentActiveMs: Long,
        val pausedAtVideoPosMs: Long
    )

    @Synchronized
    fun startOrSwitchTrack(item: MediaItemLocal, currentlyPlaying: Boolean) {
        if (currentItem != null) {
            stopCurrentInternal()
        }
        currentItem = item
        knownFileDurationMs = item.durationMs
        sessionToken = System.nanoTime()
        startedAtMs = 0L
        accumulatedActiveMs = 0L

        segmentToken = 0L
        currentSegmentIndex = 1
        segmentStartWallMs = 0L
        segmentActiveMs = 0L
        lastKnownVideoPosMs = 0L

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
        val videoPos = safeVideoPos()
        val nowRealtime = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()

        if (playing && !isPlayingNow) {
            if (startedAtMs == 0L) {
                startedAtMs = nowWall
            }
            if (segmentStartWallMs == 0L) {
                segmentToken = System.nanoTime()
                segmentStartWallMs = nowWall
                segmentActiveMs = 0L
            }
            lastPlayRealtimeMs = nowRealtime
            isPlayingNow = true
        } else if (!playing && isPlayingNow) {
            val delta = (nowRealtime - lastPlayRealtimeMs).coerceAtLeast(0L)
            accumulatedActiveMs += delta
            segmentActiveMs += delta
            lastPlayRealtimeMs = 0L
            isPlayingNow = false
            lastKnownVideoPosMs = videoPos

            enqueueFlushLocked(nowWall)
            if (segmentActiveMs >= 1000L) {
                currentSegmentIndex++
            }
            segmentStartWallMs = 0L
            segmentActiveMs = 0L
            segmentToken = 0L
        }
    }

    @Synchronized
    fun periodicCheckpoint() {
        if (!isPlayingNow) return
        val videoPos = safeVideoPos()
        val nowRealtime = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val delta = (nowRealtime - lastPlayRealtimeMs).coerceAtLeast(0L)
        accumulatedActiveMs += delta
        segmentActiveMs += delta
        lastPlayRealtimeMs = nowRealtime
        lastKnownVideoPosMs = videoPos
        enqueueFlushLocked(nowWall)
    }

    @Synchronized
    fun stopAndFlush() {
        stopCurrentInternal()
    }

    private fun stopCurrentInternal() {
        val videoPos = safeVideoPos()
        val nowRealtime = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        if (isPlayingNow && lastPlayRealtimeMs > 0L) {
            val delta = (nowRealtime - lastPlayRealtimeMs).coerceAtLeast(0L)
            accumulatedActiveMs += delta
            segmentActiveMs += delta
            lastPlayRealtimeMs = 0L
            isPlayingNow = false
        }
        if (videoPos > 0L) {
            lastKnownVideoPosMs = videoPos
        }
        enqueueFlushLocked(nowWall)
        currentItem = null
        sessionToken = 0L
        startedAtMs = 0L
        accumulatedActiveMs = 0L
        segmentToken = 0L
        segmentStartWallMs = 0L
        segmentActiveMs = 0L
    }

    private fun safeVideoPos(): Long {
        return try {
            if (mediaType == MediaType.VIDEO) videoPosProvider().coerceAtLeast(0L) else 0L
        } catch (_: Throwable) {
            lastKnownVideoPosMs
        }
    }

    private fun enqueueFlushLocked(endWallMs: Long) {
        val item = currentItem ?: return
        if (startedAtMs == 0L || accumulatedActiveMs < 1000L) return

        val safeEndMs = endWallMs.coerceAtLeast(startedAtMs)
        val localDate = Instant.ofEpochMilli(startedAtMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

        val snapshot = FlushSnapshot(
            sessionToken = sessionToken,
            mediaTitle = item.name,
            folderName = folderName,
            mediaType = mediaType.name,
            fileDurationMs = knownFileDurationMs.coerceAtLeast(0L),
            activeWatchedMs = accumulatedActiveMs,
            startedAtMs = startedAtMs,
            endedAtMs = safeEndMs,
            dateKey = localDate.format(dateFormatter),
            year = localDate.year,
            month = localDate.monthValue,
            dayOfMonth = localDate.dayOfMonth,
            segmentToken = segmentToken,
            segmentIndex = currentSegmentIndex,
            segmentStartWallMs = segmentStartWallMs.takeIf { it > 0L } ?: startedAtMs,
            segmentEndWallMs = safeEndMs,
            segmentActiveMs = segmentActiveMs,
            pausedAtVideoPosMs = lastKnownVideoPosMs
        )

        scope.launch {
            persistSnapshot(snapshot)
        }
    }

    private suspend fun persistSnapshot(s: FlushSnapshot) {
        val sessionEntity = PlaybackSessionEntity(
            id = if (s.sessionToken == dbSessionToken) dbSessionId else 0L,
            mediaTitle = s.mediaTitle,
            folderName = s.folderName,
            mediaType = s.mediaType,
            fileDurationMs = s.fileDurationMs,
            activeWatchedMs = s.activeWatchedMs,
            startedAtMs = s.startedAtMs,
            endedAtMs = s.endedAtMs,
            dateKey = s.dateKey,
            year = s.year,
            month = s.month,
            dayOfMonth = s.dayOfMonth
        )

        if (s.sessionToken != dbSessionToken || dbSessionId == 0L) {
            dbSessionToken = s.sessionToken
            dbSessionId = dao.insertSession(sessionEntity)
            dbSegmentToken = 0L
            dbSegmentId = 0L
        } else {
            dao.updateSession(sessionEntity)
        }

        if (s.mediaType == MediaType.VIDEO.name &&
            s.segmentToken != 0L &&
            s.segmentActiveMs >= 1000L &&
            dbSessionId != 0L
        ) {
            val segEntity = VideoSegmentEntity(
                id = if (s.segmentToken == dbSegmentToken) dbSegmentId else 0L,
                sessionId = dbSessionId,
                segmentIndex = s.segmentIndex,
                startedAtMs = s.segmentStartWallMs,
                endedAtMs = s.segmentEndWallMs,
                watchedMs = s.segmentActiveMs,
                pausedAtVideoPosMs = s.pausedAtVideoPosMs
            )

            if (s.segmentToken != dbSegmentToken || dbSegmentId == 0L) {
                dbSegmentToken = s.segmentToken
                dbSegmentId = dao.insertSegment(segEntity)
            } else {
                dao.updateSegment(segEntity)
            }
        }
    }
}
