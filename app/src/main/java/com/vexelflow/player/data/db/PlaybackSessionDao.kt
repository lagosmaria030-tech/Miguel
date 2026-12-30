package com.vexelflow.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaybackSessionDao {
    @Insert
    suspend fun insertSession(session: PlaybackSessionEntity): Long

    @Update
    suspend fun updateSession(session: PlaybackSessionEntity)

    @Query("SELECT * FROM playback_sessions WHERE dateKey = :dateKey ORDER BY startedAtMs DESC")
    fun observeSessionsByDate(dateKey: String): Flow<List<PlaybackSessionEntity>>

    @Query("SELECT DISTINCT dayOfMonth FROM playback_sessions WHERE year = :year AND month = :month")
    fun observeActiveDaysInMonth(year: Int, month: Int): Flow<List<Int>>

    @Query("SELECT COALESCE(SUM(activeWatchedMs), 0) FROM playback_sessions WHERE year = :year AND month = :month")
    fun observeMonthActiveMs(year: Int, month: Int): Flow<Long>

    @Query("SELECT COALESCE(SUM(activeWatchedMs), 0) FROM playback_sessions")
    fun observeTotalActiveMs(): Flow<Long>

    @Query("SELECT COALESCE(SUM(activeWatchedMs), 0) FROM playback_sessions WHERE mediaType = :mediaType")
    fun observeTotalActiveMsByType(mediaType: String): Flow<Long>

    @Query("SELECT COUNT(*) FROM playback_sessions")
    fun observeTotalSessionCount(): Flow<Int>
}
