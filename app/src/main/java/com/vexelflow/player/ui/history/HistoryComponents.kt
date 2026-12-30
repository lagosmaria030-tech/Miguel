package com.vexelflow.player.ui.history

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vexelflow.player.data.db.MediaRegistryEntity
import com.vexelflow.player.data.db.PlaybackSessionEntity
import com.vexelflow.player.history.domain.HistoryStatsSnapshot
import com.vexelflow.player.history.domain.PlaybackCalculator
import com.vexelflow.player.history.domain.StatsPeriod
import com.vexelflow.player.model.MediaType
import java.io.File

@Composable
fun SummaryOverviewCard(
    snapshot: HistoryStatsSnapshot,
    recentSessions: List<PlaybackSessionEntity>,
    onOpenAllStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("HISTORIAL Y ESTADÍSTICAS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Tiempo total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(PlaybackCalculator.formatCompactDuration(snapshot.totalEffectiveMs), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("VÍDEOS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    Text(PlaybackCalculator.formatCompactDuration(snapshot.videoEffectiveMs), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f)) {
                    Text("AUDIO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                    Text(PlaybackCalculator.formatCompactDuration(snapshot.audioEffectiveMs), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f))
            Spacer(Modifier.height(8.dp))
            Text("Archivos reproducidos: ${snapshot.uniqueFilesCount}  •  Sesiones registradas: ${snapshot.totalSessionsCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (recentSessions.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Actividad reciente:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                recentSessions.take(3).forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (s.mediaType == MediaType.VIDEO.name) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary))
                        Spacer(Modifier.width(6.dp))
                        Text(s.mediaTitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(PlaybackCalculator.formatMmSs(s.activeWatchedMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun StatsChartCard(
    snapshot: HistoryStatsSnapshot,
    currentPeriod: StatsPeriod,
    onPeriodChange: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val maxBarMs = (snapshot.chartBars.maxOfOrNull { it.totalMs } ?: 1L).coerceAtLeast(1L).toFloat()

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("ANÁLISIS DE ACTIVIDAD", style = MaterialTheme.typography.labelMedium, color = primaryColor, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatsPeriod.entries.forEach { p ->
                    FilterChip(
                        selected = currentPeriod == p,
                        onClick = { onPeriodChange(p) },
                        label = { Text(p.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tiempo en ${currentPeriod.label}:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(PlaybackCalculator.formatCompactDuration(snapshot.periodEffectiveMs), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = primaryColor)
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(100.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    val count = snapshot.chartBars.size.coerceAtLeast(1)
                    val barWidth = (size.width / count) * 0.55f
                    val step = size.width / count
                    snapshot.chartBars.forEachIndexed { i, bar ->
                        val x = i * step + (step - barWidth) / 2f
                        val vFrac = (bar.videoMs.toFloat() / maxBarMs).coerceIn(0f, 1f)
                        val aFrac = (bar.audioMs.toFloat() / maxBarMs).coerceIn(0f, 1f)
                        val vH = vFrac * (size.height - 18.dp.toPx())
                        val aH = aFrac * (size.height - 18.dp.toPx())
                        val baseY = size.height - 16.dp.toPx()
                        drawRoundRect(Color.White.copy(alpha = 0.12f), Offset(x, 0f), Size(barWidth, baseY), CornerRadius(4.dp.toPx()))
                        if (vH > 0f) {
                            drawRoundRect(primaryColor, Offset(x, baseY - vH), Size(barWidth / 2f, vH), CornerRadius(3.dp.toPx()))
                        }
                        if (aH > 0f) {
                            drawRoundRect(secondaryColor, Offset(x + barWidth / 2f, baseY - aH), Size(barWidth / 2f, aH), CornerRadius(3.dp.toPx()))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                snapshot.chartBars.forEach { b ->
                    Text(b.label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), maxLines = 1)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(primaryColor))
                Spacer(Modifier.width(4.dp))
                Text("Vídeos (${snapshot.videoCompletedCount} compl. / ${snapshot.videoIncompleteCount} incomp.)", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.size(8.dp).clip(CircleShape).background(secondaryColor))
                Spacer(Modifier.width(4.dp))
                Text("Audio (${snapshot.audioSessionsCount} ses.)", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaDetailSheet(
    media: MediaRegistryEntity,
    sessions: List<PlaybackSessionEntity>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isVideo = media.mediaType == MediaType.VIDEO.name
    val accent = if (isVideo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val fileExists = remember(media.contentUri) {
        if (media.contentUri.isBlank()) false
        else runCatching {
            val u = Uri.parse(media.contentUri)
            if (u.scheme == "file") File(u.path ?: "").exists()
            else context.contentResolver.openFileDescriptor(u, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }
    val progressPct = PlaybackCalculator.computeProgressPercent(media.lastPositionMs, media.fileDurationMs, media.isCompleted)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (isVideo) Icons.Rounded.VideoFile else Icons.Rounded.AudioFile, null, tint = accent, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(media.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            if (!fileExists) {
                Surface(color = Color(0xFFF87171).copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, null, tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Archivo no disponible. El registro histórico se conserva.", color = Color(0xFFF87171), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Text("INFORMACIÓN", style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("Duración original: ${PlaybackCalculator.formatMmSs(media.fileDurationMs)}", style = MaterialTheme.typography.bodySmall)
            Text("Tiempo efectivo acumulado: ${PlaybackCalculator.formatCompactDuration(media.totalEffectiveMs)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            Text("Sesiones realizadas: ${media.sessionCount}", style = MaterialTheme.typography.bodySmall)
            Text("Última reproducción: ${PlaybackCalculator.formatShortDate(media.lastPlayedAtMs)}", style = MaterialTheme.typography.bodySmall)
            Text("Estado: ${if (media.isCompleted) "Completado" else "En progreso"}", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            Text("PROGRESO: $progressPct %", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            LinearProgressIndicator(progress = { progressPct / 100f }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = accent)
            Spacer(Modifier.height(12.dp))
            Text("SESIONES (${sessions.size})", style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            sessions.forEachIndexed { idx, s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Sesión ${sessions.size - idx}: ${PlaybackCalculator.formatShortDate(s.startedAtMs)}", style = MaterialTheme.typography.bodySmall)
                    Text(PlaybackCalculator.formatMmSs(s.activeWatchedMs), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = accent)
                }
            }
        }
    }
}
