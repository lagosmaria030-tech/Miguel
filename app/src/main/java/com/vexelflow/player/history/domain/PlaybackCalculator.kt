package com.vexelflow.player.history.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object PlaybackCalculator {
    private val CLOCK_FMT = DateTimeFormatter.ofPattern("h:mm:ss a", Locale.US)
    private val SHORT_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US)

    fun computeSessionDurationMs(startedAtMs: Long, endedAtMs: Long): Long =
        (endedAtMs - startedAtMs).coerceAtLeast(0L)

    fun computePausedMs(startedAtMs: Long, endedAtMs: Long, effectiveMs: Long): Long =
        (computeSessionDurationMs(startedAtMs, endedAtMs) - effectiveMs).coerceAtLeast(0L)

    fun computeProgressPercent(positionMs: Long, fileDurationMs: Long, isCompleted: Boolean): Int {
        if (isCompleted) return 100
        if (fileDurationMs <= 0L) return 0
        return ((positionMs.toFloat() / fileDurationMs.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }

    fun isCompleted(positionMs: Long, effectiveMs: Long, fileDurationMs: Long): Boolean {
        if (fileDurationMs <= 0L) return false
        if (positionMs > 0L) {
            return positionMs >= fileDurationMs - 5000L || positionMs >= (fileDurationMs * 0.90).toLong()
        }
        return effectiveMs >= (fileDurationMs * 0.85).toLong()
    }

    fun formatPrettyDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return when {
            h > 0 -> "${h}h ${m}m ${s}s"
            m > 0 -> "${m}m ${s}s"
            else -> "${s}s"
        }
    }

    fun formatCompactDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return when {
            h > 0 -> "${h} h ${m} min"
            m > 0 -> "$m min ${s}s"
            else -> "${s}s"
        }
    }

    fun formatMmSs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600; val m = (totalSec % 3600) / 60; val s = totalSec % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun formatClock12h(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalTime().format(CLOCK_FMT)

    fun formatShortDate(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate().format(SHORT_DATE_FMT)
}
