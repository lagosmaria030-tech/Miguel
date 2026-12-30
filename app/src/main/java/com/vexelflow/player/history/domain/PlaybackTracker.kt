package com.vexelflow.player.history.domain

import android.content.Context
import android.os.SystemClock
import com.vexelflow.player.data.db.MediaRegistryEntity
import com.vexelflow.player.data.db.PlaybackEventEntity
import com.vexelflow.player.data.db.PlaybackSessionEntity
import com.vexelflow.player.data.db.VideoSegmentEntity
import com.vexelflow.player.data.db.VexelDatabase
import com.vexelflow.player.model.MediaItemLocal
import com.vexelflow.player.model.MediaType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class PlaybackTracker(
    context: Context,
    private val mediaType: MediaType,
    private val folderName: String,
    private val videoPosProvider: () -> Long = { 0L }
) {
    private val dao = VexelDatabase.getInstance(context).playbackSessionDao()
    private val dbScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    private var currentItem: MediaItemLocal? = null
    private var knownDurationMs: Long = 0L
    private var sessionId: Long = 0L
    private var startedAtMs: Long = 0L
    private var accumulatedEffectiveMs: Long = 0L
    private var lastPlayRealtimeMs: Long = 0L
    private var isPlayingNow: Boolean = false
    private var isBufferingNow: Boolean = false
    private var lastReportedPosMs: Long = 0L

    private var segmentIndex: Int = 1
    private var segmentStartWallMs: Long = 0L
    private var segmentEffectiveMs: Long = 0L
    private var segmentDbId: Long = 0L

    @Synchronized
    fun startTrack(item: MediaItemLocal, currentlyPlaying: Boolean) {
        if (currentItem != null) stopAndFlush()
        currentItem = item
        knownDurationMs = item.durationMs
        sessionId = 0L
        startedAtMs = System.currentTimeMillis()
        accumulatedEffectiveMs = 0L
        lastPlayRealtimeMs = 0L
        isPlayingNow = false
        isBufferingNow = false
        lastReportedPosMs = safePos()
        segmentIndex = 1
        segmentStartWallMs = 0L
        segmentEffectiveMs = 0L
        segmentDbId = 0L

        recordEvent("INICIO", lastReportedPosMs, "Inicia reproducción")
        if (currentlyPlaying) onPlayStateChanged(true)
    }

    @Synchronized
    fun updateDuration(durationMs: Long) {
        if (durationMs > 0L) knownDurationMs = durationMs
    }

    @Synchronized
    fun onPlayStateChanged(playing: Boolean) {
        val nowReal = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val pos = safePos()
        lastReportedPosMs = pos

        if (playing && !isPlayingNow) {
            lastPlayRealtimeMs = nowReal
            isPlayingNow = true
            if (segmentStartWallMs == 0L) segmentStartWallMs = nowWall
            recordEvent("REANUDACION", pos, "Reproducción activa")
        } else if (!playing && isPlayingNow) {
            val delta = (nowReal - lastPlayRealtimeMs).coerceAtLeast(0L)
            accumulatedEffectiveMs += delta
            segmentEffectiveMs += delta
            lastPlayRealtimeMs = 0L
            isPlayingNow = false
            recordEvent("PAUSA", pos, "Pausado en ${PlaybackCalculator.formatMmSs(pos)}")
            flush(nowWall, forceComplete = false)
            if (segmentEffectiveMs >= 1000L) segmentIndex++
            segmentStartWallMs = 0L
            segmentEffectiveMs = 0L
            segmentDbId = 0L
        }
    }

    @Synchronized
    fun onBuffering(buffering: Boolean) {
        val pos = safePos()
        if (buffering && !isBufferingNow) {
            isBufferingNow = true
            if (isPlayingNow && lastPlayRealtimeMs > 0L) {
                accumulatedEffectiveMs += (SystemClock.elapsedRealtime() - lastPlayRealtimeMs).coerceAtLeast(0L)
                lastPlayRealtimeMs = 0L
            }
            recordEvent("BUFFERING", pos, "Cargando contenido")
        } else if (!buffering && isBufferingNow) {
            isBufferingNow = false
            if (isPlayingNow) lastPlayRealtimeMs = SystemClock.elapsedRealtime()
        }
    }

    @Synchronized
    fun onSeek(fromMs: Long, toMs: Long) {
        lastReportedPosMs = toMs
        if (toMs > fromMs + 1500L) {
            recordEvent("ADELANTO", toMs, "+${PlaybackCalculator.formatMmSs(toMs - fromMs)}")
        } else if (toMs < fromMs - 1500L) {
            recordEvent("RETROCESO", toMs, "-${PlaybackCalculator.formatMmSs(fromMs - toMs)}")
        }
    }

    @Synchronized
    fun checkpoint() {
        if (!isPlayingNow) return
        val nowReal = SystemClock.elapsedRealtime()
        val delta = (nowReal - lastPlayRealtimeMs).coerceAtLeast(0L)
        accumulatedEffectiveMs += delta
        segmentEffectiveMs += delta
        lastPlayRealtimeMs = nowReal
        lastReportedPosMs = safePos()
        flush(System.currentTimeMillis(), forceComplete = false)
    }

    @Synchronized
    fun onCompleted() {
        val pos = safePos()
        recordEvent("FINALIZACION", pos, "Completado")
        stopAndFlush(forceComplete = true)
    }

    @Synchronized
    fun stopAndFlush(forceComplete: Boolean = false) {
        val nowReal = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        if (isPlayingNow && lastPlayRealtimeMs > 0L) {
            val delta = (nowReal - lastPlayRealtimeMs).coerceAtLeast(0L)
            accumulatedEffectiveMs += delta
            segmentEffectiveMs += delta
            lastPlayRealtimeMs = 0L
            isPlayingNow = false
        }
        flush(nowWall, forceComplete = forceComplete)
        currentItem = null
        sessionId = 0L
        startedAtMs = 0L
        accumulatedEffectiveMs = 0L
        segmentStartWallMs = 0L
        segmentEffectiveMs = 0L
    }

    private fun safePos(): Long = runCatching { videoPosProvider().coerceAtLeast(0L) }.getOrElse { lastReportedPosMs }

    private fun recordEvent(type: String, posMs: Long, detail: String) {
        val item = currentItem ?: return
        val currentSessId = sessionId
        val key = item.favoriteKey(mediaType)
        val now = System.currentTimeMillis()
        dbScope.launch {
            dao.insertEvent(
                PlaybackEventEntity(
                    sessionId = currentSessId,
                    mediaKey = key,
                    eventType = type,
                    timestampMs = now,
                    videoPosMs = posMs,
                    detail = detail
                )
            )
        }
    }

    private fun flush(nowWall: Long, forceComplete: Boolean) {
        val item = currentItem ?: return
        if (startedAtMs == 0L || (accumulatedEffectiveMs < 1000L && !forceComplete)) return

        val endWall = nowWall.coerceAtLeast(startedAtMs)
        val paused = PlaybackCalculator.computePausedMs(startedAtMs, endWall, accumulatedEffectiveMs)
        val localDate = Instant.ofEpochMilli(startedAtMs).atZone(ZoneId.systemDefault()).toLocalDate()
        val mediaKey = item.favoriteKey(mediaType)
        val safeDur = knownDurationMs.takeIf { it > 0L } ?: item.durationMs
        val completed = forceComplete || PlaybackCalculator.isCompleted(lastReportedPosMs, accumulatedEffectiveMs, safeDur)
        val status = if (completed) "COMPLETED" else "IN_PROGRESS"
        val origin = if (PlaybackBridge.isAppInForeground) "FOREGROUND" else "BACKGROUND"

        val sessionEntity = PlaybackSessionEntity(
            id = sessionId,
            mediaTitle = item.name,
            folderName = folderName,
            mediaType = mediaType.name,
            fileDurationMs = safeDur,
            activeWatchedMs = accumulatedEffectiveMs,
            startedAtMs = startedAtMs,
            endedAtMs = endWall,
            dateKey = localDate.format(dateFmt),
            year = localDate.year,
            month = localDate.monthValue,
            dayOfMonth = localDate.dayOfMonth,
            mediaKey = mediaKey,
            status = status,
            pausedMs = paused,
            playbackOrigin = origin
        )

        val segStart = if (segmentStartWallMs > 0L) segmentStartWallMs else startedAtMs
        val segWatched = segmentEffectiveMs
        val segIdx = segmentIndex
        val segPos = lastReportedPosMs
        val existingSegId = segmentDbId

        dbScope.launch {
            if (sessionId == 0L) {
                sessionId = dao.insertSession(sessionEntity)
            } else {
                dao.updateSession(sessionEntity)
            }

            if (mediaType == MediaType.VIDEO && segWatched >= 1000L && sessionId != 0L) {
                val seg = VideoSegmentEntity(
                    id = existingSegId,
                    sessionId = sessionId,
                    segmentIndex = segIdx,
                    startedAtMs = segStart,
                    endedAtMs = endWall,
                    watchedMs = segWatched,
                    pausedAtVideoPosMs = segPos
                )
                if (existingSegId == 0L) segmentDbId = dao.insertSegment(seg) else dao.updateSegment(seg)
            }

            val existingMedia = dao.getMediaItemOnce(mediaKey)
            val newTotalEff = (existingMedia?.totalEffectiveMs ?: 0L) + (accumulatedEffectiveMs - (existingMedia?.let { 0L } ?: 0L))
            val sessionsForThis = dao.getSessionsForMediaOnce(mediaKey)
            val realTotalEff = sessionsForThis.sumOf { it.activeWatchedMs }
            val realSessionCount = sessionsForThis.size.coerceAtLeast(1)

            dao.upsertMediaItem(
                MediaRegistryEntity(
                    mediaKey = mediaKey,
                    mediaId = item.id,
                    mediaType = mediaType.name,
                    title = item.name,
                    folderName = folderName,
                    contentUri = item.uri.toString(),
                    fileDurationMs = safeDur,
                    totalEffectiveMs = realTotalEff,
                    sessionCount = realSessionCount,
                    lastPositionMs = segPos,
                    isCompleted = completed || (existingMedia?.isCompleted == true),
                    lastPlayedAtMs = endWall
                )
            )
        }
    }
}
