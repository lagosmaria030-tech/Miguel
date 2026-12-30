package com.vexelflow.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class DayMediaType(
    val dayOfMonth: Int,
    val mediaType: String
)

@Dao
interface PlaybackSessionDao {
    @Insert
    suspend fun insertSession(session: PlaybackSessionEntity): Long

    @Update
    suspend fun updateSession(session: PlaybackSessionEntity)

    @Insert
    suspend fun insertSegment(segment: VideoSegmentEntity): Long

    @Update
    suspend fun updateSegment(segment: VideoSegmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMediaItem(item: MediaRegistryEntity)

    @Insert
    suspend fun insertEvent(event: PlaybackEventEntity): Long

    @Query("SELECT * FROM playback_sessions WHERE dateKey = :dateKey ORDER BY startedAtMs DESC")
    fun observeSessionsByDate(dateKey: String): Flow<List<PlaybackSessionEntity>>

    @Query("SELECT * FROM playback_sessions ORDER BY startedAtMs DESC")
    fun observeAllSessions(): Flow<List<PlaybackSessionEntity>>

    @Query("SELECT * FROM playback_sessions WHERE mediaKey = :mediaKey ORDER BY startedAtMs DESC")
    fun observeSessionsForMedia(mediaKey: String): Flow<List<PlaybackSessionEntity>>

    @Query("SELECT * FROM playback_sessions WHERE mediaKey = :mediaKey")
    suspend fun getSessionsForMediaOnce(mediaKey: String): List<PlaybackSessionEntity>

    @Query("SELECT * FROM playback_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionByIdOnce(sessionId: Long): PlaybackSessionEntity?

    @Query("SELECT * FROM video_segments WHERE sessionId IN (SELECT id FROM playback_sessions WHERE dateKey = :dateKey) ORDER BY segmentIndex ASC")
    fun observeSegmentsByDate(dateKey: String): Flow<List<VideoSegmentEntity>>

    @Query("SELECT DISTINCT dayOfMonth, mediaType FROM playback_sessions WHERE year = :year AND month = :month")
    fun observeActiveDayTypesInMonth(year: Int, month: Int): Flow<List<DayMediaType>>

    @Query("SELECT COALESCE(SUM(activeWatchedMs), 0) FROM playback_sessions WHERE year = :year AND month = :month")
    fun observeMonthActiveMs(year: Int, month: Int): Flow<Long>

    @Query("SELECT COALESCE(SUM(activeWatchedMs), 0) FROM playback_sessions")
    fun observeTotalActiveMs(): Flow<Long>

    @Query("SELECT COALESCE(SUM(activeWatchedMs), 0) FROM playback_sessions WHERE mediaType = :mediaType")
    fun observeTotalActiveMsByType(mediaType: String): Flow<Long>

    @Query("SELECT COUNT(*) FROM playback_sessions")
    fun observeTotalSessionCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM media_items")
    fun observeUniqueMediaCount(): Flow<Int>

    @Query("SELECT * FROM media_items WHERE mediaKey = :mediaKey LIMIT 1")
    suspend fun getMediaItemOnce(mediaKey: String): MediaRegistryEntity?

    @Query("SELECT * FROM media_items WHERE mediaKey = :mediaKey LIMIT 1")
    fun observeMediaItem(mediaKey: String): Flow<MediaRegistryEntity?>

    @Query("SELECT * FROM media_items ORDER BY lastPlayedAtMs DESC")
    fun observeAllMediaItems(): Flow<List<MediaRegistryEntity>>

    @Query("SELECT * FROM media_items ORDER BY lastPlayedAtMs DESC")
    suspend fun getAllMediaItemsOnce(): List<MediaRegistryEntity>

    @Query("SELECT * FROM playback_events WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    fun observeEventsForSession(sessionId: Long): Flow<List<PlaybackEventEntity>>

    @Query("SELECT * FROM playback_events WHERE mediaKey = :mediaKey ORDER BY timestampMs DESC LIMIT 100")
    fun observeEventsForMedia(mediaKey: String): Flow<List<PlaybackEventEntity>>

    @Query("DELETE FROM video_segments WHERE sessionId IN (SELECT id FROM playback_sessions WHERE mediaType = :mediaType)")
    suspend fun deleteSegmentsByMediaType(mediaType: String)

    @Query("DELETE FROM playback_events WHERE sessionId IN (SELECT id FROM playback_sessions WHERE mediaType = :mediaType) OR mediaKey IN (SELECT mediaKey FROM media_items WHERE mediaType = :mediaType)")
    suspend fun deleteEventsByMediaType(mediaType: String)

    @Query("DELETE FROM playback_sessions WHERE mediaType = :mediaType")
    suspend fun deleteSessionsByMediaType(mediaType: String)

    @Query("DELETE FROM media_items WHERE mediaType = :mediaType")
    suspend fun deleteMediaItemsByType(mediaType: String)

    @Transaction
    suspend fun clearHistoryByType(mediaType: String) {
        deleteSegmentsByMediaType(mediaType)
        deleteEventsByMediaType(mediaType)
        deleteSessionsByMediaType(mediaType)
        deleteMediaItemsByType(mediaType)
    }

    @Query("DELETE FROM video_segments WHERE sessionId = :sessionId")
    suspend fun deleteSegmentsForSession(sessionId: Long)

    @Query("DELETE FROM playback_events WHERE sessionId = :sessionId")
    suspend fun deleteEventsForSession(sessionId: Long)

    @Query("DELETE FROM playback_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("DELETE FROM media_items WHERE mediaKey = :mediaKey")
    suspend fun deleteMediaItemByKey(mediaKey: String)

    @Transaction
    suspend fun deleteSessionWithSegments(sessionId: Long) {
        deleteSegmentsForSession(sessionId)
        deleteEventsForSession(sessionId)
        deleteSessionById(sessionId)
    }

    @Query("SELECT * FROM playback_sessions ORDER BY startedAtMs ASC")
    suspend fun getAllSessionsOnce(): List<PlaybackSessionEntity>

    @Query("SELECT * FROM video_segments ORDER BY sessionId ASC, segmentIndex ASC")
    suspend fun getAllSegmentsOnce(): List<VideoSegmentEntity>

    @Query("SELECT * FROM playback_events ORDER BY timestampMs ASC")
    suspend fun getAllEventsOnce(): List<PlaybackEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE favKey = :favKey")
    suspend fun removeFavorite(favKey: String)

    @Query("SELECT favKey FROM favorites WHERE mediaType = :mediaType")
    fun observeFavoriteKeysByType(mediaType: String): Flow<List<String>>

    @Query("SELECT * FROM favorites ORDER BY addedAtMs DESC")
    fun observeAllFavorites(): Flow<List<FavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaybackPosition(position: PlaybackPositionEntity)

    @Query("SELECT * FROM playback_positions WHERE mediaKey = :mediaKey LIMIT 1")
    suspend fun getPlaybackPosition(mediaKey: String): PlaybackPositionEntity?

    @Query("SELECT * FROM playback_positions WHERE mediaType = :mediaType")
    fun observePositionsByType(mediaType: String): Flow<List<PlaybackPositionEntity>>

    @Query("DELETE FROM playback_positions WHERE mediaKey = :mediaKey")
    suspend fun clearPlaybackPosition(mediaKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMarker(marker: VideoMarkerEntity): Long

    @Query("DELETE FROM video_markers WHERE id = :markerId")
    suspend fun deleteMarkerById(markerId: Long)

    @Query("SELECT * FROM video_markers WHERE mediaId = :mediaId ORDER BY startMs ASC")
    fun observeMarkersForVideo(mediaId: Long): Flow<List<VideoMarkerEntity>>
}
