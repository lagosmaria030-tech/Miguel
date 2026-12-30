package com.vexelflow.player.history.data

import android.content.Context
import com.vexelflow.player.data.db.MediaRegistryEntity
import com.vexelflow.player.data.db.PlaybackEventEntity
import com.vexelflow.player.data.db.PlaybackSessionEntity
import com.vexelflow.player.data.db.VexelDatabase
import com.vexelflow.player.data.db.VideoSegmentEntity
import com.vexelflow.player.history.domain.HistoryStatistics
import com.vexelflow.player.history.domain.HistoryStatsSnapshot
import com.vexelflow.player.history.domain.StatsPeriod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

class HistoryRepository(context: Context) {
    private val dao = VexelDatabase.getInstance(context).playbackSessionDao()

    fun observeAllSessions(): Flow<List<PlaybackSessionEntity>> = dao.observeAllSessions()

    fun observeSessionsByDate(dateKey: String): Flow<List<PlaybackSessionEntity>> =
        dao.observeSessionsByDate(dateKey)

    fun observeSegmentsByDate(dateKey: String): Flow<List<VideoSegmentEntity>> =
        dao.observeSegmentsByDate(dateKey)

    fun observeAllMediaItems(): Flow<List<MediaRegistryEntity>> = dao.observeAllMediaItems()

    fun observeMediaItem(mediaKey: String): Flow<MediaRegistryEntity?> =
        dao.observeMediaItem(mediaKey)

    fun observeSessionsForMedia(mediaKey: String): Flow<List<PlaybackSessionEntity>> =
        dao.observeSessionsForMedia(mediaKey)

    fun observeEventsForSession(sessionId: Long): Flow<List<PlaybackEventEntity>> =
        dao.observeEventsForSession(sessionId)

    fun observeActiveDayTypes(year: Int, month: Int) =
        dao.observeActiveDayTypesInMonth(year, month)

    fun observeMonthActiveMs(year: Int, month: Int): Flow<Long> =
        dao.observeMonthActiveMs(year, month)

    fun observeTotalActiveMs(): Flow<Long> = dao.observeTotalActiveMs()

    fun observeTotalSessionsCount(): Flow<Int> = dao.observeTotalSessionCount()

    fun observeUniqueMediaCount(): Flow<Int> = dao.observeUniqueMediaCount()

    fun observeStatistics(period: StatsPeriod, today: LocalDate = LocalDate.now()): Flow<HistoryStatsSnapshot> {
        return combine(dao.observeAllSessions(), dao.observeAllMediaItems()) { sessions, mediaItems ->
            HistoryStatistics.compute(sessions, mediaItems, period, today)
        }
    }

    suspend fun deleteSession(sessionId: Long) {
        dao.deleteSessionWithSegments(sessionId)
    }

    suspend fun deleteMediaItem(mediaKey: String) {
        dao.deleteMediaItemByKey(mediaKey)
    }

    suspend fun clearHistoryByType(mediaType: String) {
        dao.clearHistoryByType(mediaType)
    }
}
