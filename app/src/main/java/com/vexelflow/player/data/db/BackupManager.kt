package com.vexelflow.player.data.db

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object BackupManager {
    private const val PREFS_NAME = "vexel_backup_prefs"
    private const val KEY_LAST_BACKUP_MS = "last_backup_ms"
    private const val WEEK_MS = 7L * 24L * 60L * 60L * 1000L

    fun isWeeklyBackupDue(context: Context, totalSessions: Int): Boolean {
        if (totalSessions <= 0) return false
        val lastMs = getLastBackupMs(context)
        if (lastMs == 0L) return totalSessions >= 3
        return (System.currentTimeMillis() - lastMs) >= WEEK_MS
    }

    fun getLastBackupMs(context: Context): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getLong(KEY_LAST_BACKUP_MS, 0L)

    private fun markBackupDone(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_BACKUP_MS, System.currentTimeMillis())
            .apply()
    }

    suspend fun exportToUri(context: Context, uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val dao = VexelDatabase.getInstance(context).playbackSessionDao()
            val sessions = dao.getAllSessionsOnce()
            val segments = dao.getAllSegmentsOnce()
            val events = dao.getAllEventsOnce()
            val mediaItems = dao.getAllMediaItemsOnce()

            val mediaArr = JSONArray()
            mediaItems.forEach { m ->
                mediaArr.put(JSONObject().apply {
                    put("mediaKey", m.mediaKey); put("mediaId", m.mediaId); put("mediaType", m.mediaType)
                    put("title", m.title); put("folderName", m.folderName); put("contentUri", m.contentUri)
                    put("fileDurationMs", m.fileDurationMs); put("totalEffectiveMs", m.totalEffectiveMs)
                    put("sessionCount", m.sessionCount); put("lastPositionMs", m.lastPositionMs)
                    put("isCompleted", m.isCompleted); put("lastPlayedAtMs", m.lastPlayedAtMs)
                })
            }

            val sessArr = JSONArray()
            sessions.forEach { s ->
                sessArr.put(JSONObject().apply {
                    put("id", s.id); put("mediaTitle", s.mediaTitle); put("folderName", s.folderName)
                    put("mediaType", s.mediaType); put("fileDurationMs", s.fileDurationMs)
                    put("activeWatchedMs", s.activeWatchedMs); put("startedAtMs", s.startedAtMs)
                    put("endedAtMs", s.endedAtMs); put("dateKey", s.dateKey); put("year", s.year)
                    put("month", s.month); put("dayOfMonth", s.dayOfMonth); put("mediaKey", s.mediaKey)
                    put("status", s.status); put("pausedMs", s.pausedMs); put("playbackOrigin", s.playbackOrigin)
                })
            }

            val segArr = JSONArray()
            segments.forEach { seg ->
                segArr.put(JSONObject().apply {
                    put("sessionId", seg.sessionId); put("segmentIndex", seg.segmentIndex)
                    put("startedAtMs", seg.startedAtMs); put("endedAtMs", seg.endedAtMs)
                    put("watchedMs", seg.watchedMs); put("pausedAtVideoPosMs", seg.pausedAtVideoPosMs)
                })
            }

            val evArr = JSONArray()
            events.forEach { ev ->
                evArr.put(JSONObject().apply {
                    put("sessionId", ev.sessionId); put("mediaKey", ev.mediaKey)
                    put("eventType", ev.eventType); put("timestampMs", ev.timestampMs)
                    put("videoPosMs", ev.videoPosMs); put("detail", ev.detail)
                })
            }

            val root = JSONObject().apply {
                put("app", "VexelFlow")
                put("backupVersion", 2)
                put("exportedAtMs", System.currentTimeMillis())
                put("mediaItems", mediaArr)
                put("sessions", sessArr)
                put("segments", segArr)
                put("events", evArr)
            }

            val out = context.contentResolver.openOutputStream(uri) ?: error("No se pudo abrir el destino")
            out.use { it.write(root.toString(2).toByteArray(Charsets.UTF_8)); it.flush() }
            markBackupDone(context)
            sessions.size
        }
    }

    suspend fun importFromUri(context: Context, uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val dao = VexelDatabase.getInstance(context).playbackSessionDao()
            val input = context.contentResolver.openInputStream(uri) ?: error("No se pudo leer el archivo")
            val raw = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(raw)

            if (!root.optString("app").equals("VexelFlow", ignoreCase = true)) {
                error("El archivo no es una copia válida de Vexel Flow")
            }

            val mediaArr = root.optJSONArray("mediaItems") ?: JSONArray()
            val sessArr = root.optJSONArray("sessions") ?: JSONArray()
            val segArr = root.optJSONArray("segments") ?: JSONArray()
            val evArr = root.optJSONArray("events") ?: JSONArray()

            for (i in 0 until mediaArr.length()) {
                val o = mediaArr.getJSONObject(i)
                val key = o.getString("mediaKey")
                val existing = dao.getMediaItemOnce(key)
                dao.upsertMediaItem(
                    MediaRegistryEntity(
                        mediaKey = key,
                        mediaId = o.optLong("mediaId", 0L),
                        mediaType = o.optString("mediaType", "VIDEO"),
                        title = o.optString("title", "Contenido"),
                        folderName = o.optString("folderName", "Carpeta"),
                        contentUri = o.optString("contentUri", ""),
                        fileDurationMs = o.optLong("fileDurationMs", 0L),
                        totalEffectiveMs = maxOf(o.optLong("totalEffectiveMs", 0L), existing?.totalEffectiveMs ?: 0L),
                        sessionCount = maxOf(o.optInt("sessionCount", 1), existing?.sessionCount ?: 1),
                        lastPositionMs = o.optLong("lastPositionMs", 0L),
                        isCompleted = o.optBoolean("isCompleted", false) || (existing?.isCompleted == true),
                        lastPlayedAtMs = maxOf(o.optLong("lastPlayedAtMs", 0L), existing?.lastPlayedAtMs ?: 0L)
                    )
                )
            }

            val existingSessionKeys = dao.getAllSessionsOnce().map { "${it.startedAtMs}|${it.mediaTitle}|${it.mediaType}" }.toMutableSet()
            val idMap = mutableMapOf<Long, Long>()
            var importedCount = 0

            for (i in 0 until sessArr.length()) {
                val s = sessArr.getJSONObject(i)
                val oldId = s.optLong("id", 0L)
                val title = s.getString("mediaTitle")
                val type = s.getString("mediaType")
                val startMs = s.getLong("startedAtMs")
                val key = "$startMs|$title|$type"
                if (key in existingSessionKeys) continue

                val entity = PlaybackSessionEntity(
                    id = 0L,
                    mediaTitle = title,
                    folderName = s.optString("folderName", "Carpeta"),
                    mediaType = type,
                    fileDurationMs = s.optLong("fileDurationMs", 0L),
                    activeWatchedMs = s.optLong("activeWatchedMs", 0L),
                    startedAtMs = startMs,
                    endedAtMs = s.optLong("endedAtMs", startMs),
                    dateKey = s.getString("dateKey"),
                    year = s.getInt("year"),
                    month = s.getInt("month"),
                    dayOfMonth = s.getInt("dayOfMonth"),
                    mediaKey = s.optString("mediaKey", "$type:$title"),
                    status = s.optString("status", "IN_PROGRESS"),
                    pausedMs = s.optLong("pausedMs", 0L),
                    playbackOrigin = s.optString("playbackOrigin", "FOREGROUND")
                )
                val newId = dao.insertSession(entity)
                if (oldId != 0L) idMap[oldId] = newId
                existingSessionKeys.add(key)
                importedCount++
            }

            for (i in 0 until segArr.length()) {
                val seg = segArr.getJSONObject(i)
                val mappedId = idMap[seg.optLong("sessionId", 0L)] ?: continue
                dao.insertSegment(
                    VideoSegmentEntity(
                        id = 0L,
                        sessionId = mappedId,
                        segmentIndex = seg.optInt("segmentIndex", 1),
                        startedAtMs = seg.optLong("startedAtMs", 0L),
                        endedAtMs = seg.optLong("endedAtMs", 0L),
                        watchedMs = seg.optLong("watchedMs", 0L),
                        pausedAtVideoPosMs = seg.optLong("pausedAtVideoPosMs", 0L)
                    )
                )
            }

            for (i in 0 until evArr.length()) {
                val ev = evArr.getJSONObject(i)
                val mappedId = idMap[ev.optLong("sessionId", 0L)] ?: 0L
                dao.insertEvent(
                    PlaybackEventEntity(
                        id = 0L,
                        sessionId = mappedId,
                        mediaKey = ev.optString("mediaKey", ""),
                        eventType = ev.optString("eventType", "EVENTO"),
                        timestampMs = ev.optLong("timestampMs", 0L),
                        videoPosMs = ev.optLong("videoPosMs", 0L),
                        detail = ev.optString("detail", "")
                    )
                )
            }

            importedCount
        }
    }
}
