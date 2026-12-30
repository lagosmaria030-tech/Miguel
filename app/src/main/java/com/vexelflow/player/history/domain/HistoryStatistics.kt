package com.vexelflow.player.history.domain

import com.vexelflow.player.data.db.MediaRegistryEntity
import com.vexelflow.player.data.db.PlaybackSessionEntity
import com.vexelflow.player.model.MediaType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class StatsPeriod(val label: String) {
    DAILY("Diario"),
    WEEKLY("Semanal"),
    MONTHLY("Mensual"),
    ALL_TIME("Histórico")
}

data class PeriodBarPoint(
    val label: String,
    val videoMs: Long,
    val audioMs: Long
) {
    val totalMs: Long get() = videoMs + audioMs
}

data class HistoryStatsSnapshot(
    val totalEffectiveMs: Long = 0L,
    val uniqueFilesCount: Int = 0,
    val totalSessionsCount: Int = 0,
    val avgSessionMs: Long = 0L,
    val videoEffectiveMs: Long = 0L,
    val videoUniqueCount: Int = 0,
    val videoSessionsCount: Int = 0,
    val videoCompletedCount: Int = 0,
    val videoIncompleteCount: Int = 0,
    val audioEffectiveMs: Long = 0L,
    val audioUniqueCount: Int = 0,
    val audioSessionsCount: Int = 0,
    val periodEffectiveMs: Long = 0L,
    val periodVideoMs: Long = 0L,
    val periodAudioMs: Long = 0L,
    val periodSessionsCount: Int = 0,
    val chartBars: List<PeriodBarPoint> = emptyList()
)

object HistoryStatistics {

    fun compute(
        sessions: List<PlaybackSessionEntity>,
        mediaItems: List<MediaRegistryEntity>,
        period: StatsPeriod,
        today: LocalDate = LocalDate.now()
    ): HistoryStatsSnapshot {
        val videoSessions = sessions.filter { it.mediaType == MediaType.VIDEO.name }
        val audioSessions = sessions.filter { it.mediaType == MediaType.AUDIO.name }

        val totalMs = sessions.sumOf { it.activeWatchedMs }
        val videoMs = videoSessions.sumOf { it.activeWatchedMs }
        val audioMs = audioSessions.sumOf { it.activeWatchedMs }
        val totalCount = sessions.size
        val avgMs = if (totalCount > 0) totalMs / totalCount else 0L

        val videoItems = mediaItems.filter { it.mediaType == MediaType.VIDEO.name }
        val audioItems = mediaItems.filter { it.mediaType == MediaType.AUDIO.name }
        val completedVideos = videoItems.count { it.isCompleted }
        val incompleteVideos = (videoItems.size - completedVideos).coerceAtLeast(0)

        val currentYm = YearMonth.from(today)
        val weekStart = today.minusDays(6)

        val periodSessions = sessions.filter { s ->
            val d = parseSessionDate(s)
            when (period) {
                StatsPeriod.DAILY -> d == today
                StatsPeriod.WEEKLY -> !d.isBefore(weekStart) && !d.isAfter(today)
                StatsPeriod.MONTHLY -> YearMonth.from(d) == currentYm
                StatsPeriod.ALL_TIME -> true
            }
        }

        val bars = buildChartBars(sessions, period, today)

        return HistoryStatsSnapshot(
            totalEffectiveMs = totalMs,
            uniqueFilesCount = mediaItems.size,
            totalSessionsCount = totalCount,
            avgSessionMs = avgMs,
            videoEffectiveMs = videoMs,
            videoUniqueCount = videoItems.size,
            videoSessionsCount = videoSessions.size,
            videoCompletedCount = completedVideos,
            videoIncompleteCount = incompleteVideos,
            audioEffectiveMs = audioMs,
            audioUniqueCount = audioItems.size,
            audioSessionsCount = audioSessions.size,
            periodEffectiveMs = periodSessions.sumOf { it.activeWatchedMs },
            periodVideoMs = periodSessions.filter { it.mediaType == MediaType.VIDEO.name }.sumOf { it.activeWatchedMs },
            periodAudioMs = periodSessions.filter { it.mediaType == MediaType.AUDIO.name }.sumOf { it.activeWatchedMs },
            periodSessionsCount = periodSessions.size,
            chartBars = bars
        )
    }

    private fun buildChartBars(
        sessions: List<PlaybackSessionEntity>,
        period: StatsPeriod,
        today: LocalDate
    ): List<PeriodBarPoint> {
        return when (period) {
            StatsPeriod.DAILY -> {
                val buckets = listOf("0-5h" to 0..5, "6-11h" to 6..11, "12-17h" to 12..17, "18-23h" to 18..23)
                val todaySessions = sessions.filter { parseSessionDate(it) == today }
                buckets.map { (lbl, range) ->
                    val inBucket = todaySessions.filter {
                        val hour = Instant.ofEpochMilli(it.startedAtMs).atZone(ZoneId.systemDefault()).hour
                        hour in range
                    }
                    PeriodBarPoint(
                        label = lbl,
                        videoMs = inBucket.filter { it.mediaType == MediaType.VIDEO.name }.sumOf { it.activeWatchedMs },
                        audioMs = inBucket.filter { it.mediaType == MediaType.AUDIO.name }.sumOf { it.activeWatchedMs }
                    )
                }
            }
            StatsPeriod.WEEKLY -> {
                (6 downTo 0).map { offset ->
                    val day = today.minusDays(offset.toLong())
                    val daySessions = sessions.filter { parseSessionDate(it) == day }
                    PeriodBarPoint(
                        label = "${day.dayOfMonth}",
                        videoMs = daySessions.filter { it.mediaType == MediaType.VIDEO.name }.sumOf { it.activeWatchedMs },
                        audioMs = daySessions.filter { it.mediaType == MediaType.AUDIO.name }.sumOf { it.activeWatchedMs }
                    )
                }
            }
            StatsPeriod.MONTHLY -> {
                val ym = YearMonth.from(today)
                val monthSessions = sessions.filter { YearMonth.from(parseSessionDate(it)) == ym }
                val weeks = listOf("Sem 1" to 1..7, "Sem 2" to 8..14, "Sem 3" to 15..21, "Sem 4+" to 22..31)
                weeks.map { (lbl, range) ->
                    val inWeek = monthSessions.filter { parseSessionDate(it).dayOfMonth in range }
                    PeriodBarPoint(
                        label = lbl,
                        videoMs = inWeek.filter { it.mediaType == MediaType.VIDEO.name }.sumOf { it.activeWatchedMs },
                        audioMs = inWeek.filter { it.mediaType == MediaType.AUDIO.name }.sumOf { it.activeWatchedMs }
                    )
                }
            }
            StatsPeriod.ALL_TIME -> {
                val currentYm = YearMonth.from(today)
                val shortMonths = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")
                (5 downTo 0).map { back ->
                    val ym = currentYm.minusMonths(back.toLong())
                    val mSessions = sessions.filter { YearMonth.from(parseSessionDate(it)) == ym }
                    PeriodBarPoint(
                        label = shortMonths[ym.monthValue - 1],
                        videoMs = mSessions.filter { it.mediaType == MediaType.VIDEO.name }.sumOf { it.activeWatchedMs },
                        audioMs = mSessions.filter { it.mediaType == MediaType.AUDIO.name }.sumOf { it.activeWatchedMs }
                    )
                }
            }
        }
    }

    private fun parseSessionDate(s: PlaybackSessionEntity): LocalDate =
        runCatching { LocalDate.parse(s.dateKey) }.getOrElse {
            Instant.ofEpochMilli(s.startedAtMs).atZone(ZoneId.systemDefault()).toLocalDate()
        }
}
