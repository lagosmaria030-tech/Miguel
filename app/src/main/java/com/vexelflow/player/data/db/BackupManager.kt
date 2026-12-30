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

    fun getLastBackupMs(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_BACKUP_MS, 0L)
    }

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

            val sessionsArr = JSONArray()
            sessions.forEach { s ->
                sessionsArr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("mediaTitle", s.mediaTitle)
                        put("folderName", s.folderName)
                        put("mediaType", s.mediaType)
                        put("fileDurationMs", s.fileDurationMs)
                        put("activeWatchedMs", s.activeWatchedMs)
                        put("startedAtMs", s.startedAtMs)
                        put("endedAtMs", s.endedAtMs)
                        put("dateKey", s.dateKey)
                        put("year", s.year)
                        put("month", s.month)
                        put("dayOfMonth", s.dayOfMonth)
                    }
                )
            }

            val segmentsArr = JSONArray()
            segments.forEach { seg ->
                segmentsArr.put(
                    JSONObject().apply {
                        put("sessionId", seg.sessionId)
                        put("segmentIndex", seg.segmentIndex)
                        put("startedAtMs", seg.startedAtMs)
                        put("endedAtMs", seg.endedAtMs)
                        put("watchedMs", seg.watchedMs)
                        put("pausedAtVideoPosMs", seg.pausedAtVideoPosMs)
                    }
                )
            }

            val root = JSONObject().apply {
                put("app", "VexelFlow")
                put("backupVersion", 1)
                put("exportedAtMs", System.currentTimeMillis())
                put("sessions", sessionsArr)
                put("segments", segmentsArr)
            }

            val out = context.contentResolver.openOutputStream(uri)
                ?: error("No se pudo abrir el archivo de destino")
            out.use { stream ->
                stream.write(root.toString(2).toByteArray(Charsets.UTF_8))
                stream.flush()
            }

            markBackupDone(context)
            sessions.size
        }
    }

    suspend fun importFromUri(context: Context, uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val dao = VexelDatabase.getInstance(context).playbackSessionDao()
            val input = context.contentResolver.openInputStream(uri)
                ?: error("No se pudo leer el archivo seleccionado")
            val raw = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(raw)
            val sessionsArr = root.optJSONArray("sessions")
                ?: error("El archivo no es una copia válida de Vexel Flow")
            val segmentsArr = root.optJSONArray("segments") ?: JSONArray()

            val existingKeys = dao.getAllSessionsOnce()
                .map { "${it.startedAtMs}|${it.mediaTitle}|${it.mediaType}" }
                .toMutableSet()

            val idMap = mutableMapOf<Long, Long>()
            var importedCount = 0

            for (i in 0 until sessionsArr.length()) {
                val obj = sessionsArr.getJSONObject(i)
                val oldId = obj.optLong("id", 0L)
                val title = obj.getString("mediaTitle")
                val type = obj.getString("mediaType")
                val startMs = obj.getLong("startedAtMs")
                val key = "$startMs|$title|$type"
                if (key in existingKeys) continue

                val entity = PlaybackSessionEntity(
                    id = 0L,
                    mediaTitle = title,
                    folderName = obj.optString("folderName", "Carpeta"),
                    mediaType = type,
                    fileDurationMs = obj.optLong("fileDurationMs", 0L),
                    activeWatchedMs = obj.optLong("activeWatchedMs", 0L),
                    startedAtMs = startMs,
                    endedAtMs = obj.optLong("endedAtMs", startMs),
                    dateKey = obj.getString("dateKey"),
                    year = obj.getInt("year"),
                    month = obj.getInt("month"),
                    dayOfMonth = obj.getInt("dayOfMonth")
                )
                val newId = dao.insertSession(entity)
                if (oldId != 0L) {
                    idMap[oldId] = newId
                }
                existingKeys.add(key)
                importedCount++
            }

            for (i in 0 until segmentsArr.length()) {
                val obj = segmentsArr.getJSONObject(i)
                val oldSessionId = obj.optLong("sessionId", 0L)
                val mappedSessionId = idMap[oldSessionId] ?: continue
                val seg = VideoSegmentEntity(
                    id = 0L,
                    sessionId = mappedSessionId,
                    segmentIndex = obj.optInt("segmentIndex", 1),
                    startedAtMs = obj.optLong("startedAtMs", 0L),
                    endedAtMs = obj.optLong("endedAtMs", 0L),
                    watchedMs = obj.optLong("watchedMs", 0L),
                    pausedAtVideoPosMs = obj.optLong("pausedAtVideoPosMs", 0L)
                )
                dao.insertSegment(seg)
            }

            importedCount
        }
    }
}
