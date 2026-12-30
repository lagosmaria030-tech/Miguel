package com.vexelflow.player.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vexelflow.player.data.db.DayMediaType
import com.vexelflow.player.data.db.PlaybackSessionEntity
import com.vexelflow.player.history.domain.PlaybackCalculator
import com.vexelflow.player.model.MediaType
import java.time.LocalDate
import java.time.YearMonth

private val SPANISH_MONTHS = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
)

@Composable
fun HistoryCalendarSection(
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    activeDayTypes: List<DayMediaType>,
    monthActiveMs: Long,
    daySessions: List<PlaybackSessionEntity>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate, Boolean) -> Unit,
    onSelectMediaTitle: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val firstDay = currentMonth.atDay(1)
    val leadingEmpty = firstDay.dayOfWeek.value % 7
    val daysInMonth = currentMonth.lengthOfMonth()
    val prevMonth = currentMonth.minusMonths(1)
    val nextMonth = currentMonth.plusMonths(1)
    val prevMonthDays = prevMonth.lengthOfMonth()
    val totalCells = leadingEmpty + daysInMonth
    val rows = (totalCells + 6) / 7
    val weekHeaders = listOf("DOM", "LUN", "MAR", "MIÉ", "JUE", "VIE", "SÁB")
    val sundayColor = Color(0xFFE06C65)
    val selectedCircleColor = Color(0xFF81D4FA)

    val videoDays = activeDayTypes.filter { it.mediaType == MediaType.VIDEO.name }.map { it.dayOfMonth }.toSet()
    val audioDays = activeDayTypes.filter { it.mediaType == MediaType.AUDIO.name }.map { it.dayOfMonth }.toSet()

    val dayEffectiveMs = daySessions.sumOf { it.activeWatchedMs }
    val dayVideoCount = daySessions.filter { it.mediaType == MediaType.VIDEO.name }.map { it.mediaTitle }.distinct().size
    val dayAudioCount = daySessions.filter { it.mediaType == MediaType.AUDIO.name }.map { it.mediaTitle }.distinct().size

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPreviousMonth) { Icon(Icons.Rounded.ChevronLeft, "Mes anterior") }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${SPANISH_MONTHS[currentMonth.monthValue - 1]} de ${currentMonth.year}".replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Mes: ${PlaybackCalculator.formatCompactDuration(monthActiveMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onNextMonth) { Icon(Icons.Rounded.ChevronRight, "Mes siguiente") }
                }

                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    weekHeaders.forEachIndexed { idx, label ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (idx == 0) sundayColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                for (row in 0 until rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayOffset = cellIndex - leadingEmpty + 1
                            val isCurrentMonth = dayOffset in 1..daysInMonth

                            val cellDate: LocalDate
                            val displayDay: Int
                            when {
                                dayOffset < 1 -> {
                                    displayDay = prevMonthDays + dayOffset
                                    cellDate = prevMonth.atDay(displayDay)
                                }
                                dayOffset > daysInMonth -> {
                                    displayDay = dayOffset - daysInMonth
                                    cellDate = nextMonth.atDay(displayDay)
                                }
                                else -> {
                                    displayDay = dayOffset
                                    cellDate = currentMonth.atDay(displayDay)
                                }
                            }

                            val isSelected = isCurrentMonth && cellDate == selectedDate
                            val isToday = isCurrentMonth && cellDate == today
                            val hasVideo = isCurrentMonth && (displayDay in videoDays)
                            val hasAudio = isCurrentMonth && (displayDay in audioDays)

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.5.dp)
                                    .clip(CircleShape)
                                    .then(
                                        when {
                                            isSelected -> Modifier.background(selectedCircleColor)
                                            isToday -> Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                            else -> Modifier
                                        }
                                    )
                                    .clickable { onSelectDate(cellDate, !isCurrentMonth) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = displayDay.toString(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected || hasVideo || hasAudio) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            isSelected -> Color(0xFF0A1929)
                                            !isCurrentMonth && col == 0 -> sundayColor.copy(alpha = 0.42f)
                                            !isCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                                            col == 0 -> sundayColor
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (hasVideo || hasAudio) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
                                            if (hasVideo) Box(Modifier.size(4.5.dp).clip(CircleShape).background(if (isSelected) Color(0xFF065F46) else MaterialTheme.colorScheme.primary))
                                            if (hasAudio) Box(Modifier.size(4.5.dp).clip(CircleShape).background(if (isSelected) Color(0xFF075985) else MaterialTheme.colorScheme.secondary))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3.2 Desglose del día seleccionado
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "${selectedDate.dayOfMonth} DE ${SPANISH_MONTHS[selectedDate.monthValue - 1].uppercase()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text("Tiempo efectivo: ${PlaybackCalculator.formatCompactDuration(dayEffectiveMs)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Vídeos: $dayVideoCount archivos  •  Audio: $dayAudioCount archivos  •  Sesiones: ${daySessions.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f))
                Spacer(Modifier.height(6.dp))
                Text("Actividad registrada:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                if (daySessions.isEmpty()) {
                    Text("No hubo reproducciones este día.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                } else {
                    daySessions.forEach { s ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectMediaTitle(s.mediaTitle, s.mediaType) }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(if (s.mediaType == MediaType.VIDEO.name) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary))
                            Spacer(Modifier.width(8.dp))
                            Text(s.mediaTitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(PlaybackCalculator.formatMmSs(s.activeWatchedMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
