package com.vexelflow.player.ui.history

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vexelflow.player.data.db.BackupManager
import com.vexelflow.player.data.db.DayMediaType
import com.vexelflow.player.data.db.PlaybackSessionEntity
import com.vexelflow.player.data.db.VideoSegmentEntity
import com.vexelflow.player.data.db.VexelDatabase
import com.vexelflow.player.model.MediaType
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val dao = remember { VexelDatabase.getInstance(context).playbackSessionDao() }

    val today = remember { LocalDate.now() }
    var currentMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var typeFilter by remember { mutableIntStateOf(0) } // 0 = Todos, 1 = Video, 2 = Audio

    var showOptionsSheet by remember { mutableStateOf(false) }
    var confirmClearType by remember { mutableStateOf<MediaType?>(null) }
    var confirmDeleteSession by remember { mutableStateOf<PlaybackSessionEntity?>(null) }
    var backupBannerDismissed by remember { mutableStateOf(false) }
    var backupRefreshTick by remember { mutableIntStateOf(0) }

    val selectedDateKey = remember(selectedDate) {
        selectedDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
    }

    val totalActiveMs by dao.observeTotalActiveMs().collectAsState(initial = 0L)
    val totalVideoMs by dao.observeTotalActiveMsByType(MediaType.VIDEO.name).collectAsState(initial = 0L)
    val totalAudioMs by dao.observeTotalActiveMsByType(MediaType.AUDIO.name).collectAsState(initial = 0L)
    val totalSessions by dao.observeTotalSessionCount().collectAsState(initial = 0)
    val monthActiveMs by dao.observeMonthActiveMs(currentMonth.year, currentMonth.monthValue)
        .collectAsState(initial = 0L)
    val dayTypes by dao.observeActiveDayTypesInMonth(currentMonth.year, currentMonth.monthValue)
        .collectAsState(initial = emptyList())
    val daySessions by dao.observeSessionsByDate(selectedDateKey)
        .collectAsState(initial = emptyList())
    val daySegments by dao.observeSegmentsByDate(selectedDateKey)
        .collectAsState(initial = emptyList())

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = BackupManager.exportToUri(context, uri)
                backupRefreshTick++
                res.onSuccess { count ->
                    snackbarHostState.showSnackbar("Copia guardada ($count sesiones)")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("Error al guardar: ${err.message}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = BackupManager.importFromUri(context, uri)
                res.onSuccess { count ->
                    snackbarHostState.showSnackbar("Restauradas $count sesiones nuevas")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("Error al importar: ${err.message}")
                }
            }
        }
    }

    val videoDaysSet = remember(dayTypes) {
        dayTypes.filter { it.mediaType == MediaType.VIDEO.name }.map { it.dayOfMonth }.toSet()
    }
    val audioDaysSet = remember(dayTypes) {
        dayTypes.filter { it.mediaType == MediaType.AUDIO.name }.map { it.dayOfMonth }.toSet()
    }
    val segmentsBySession = remember(daySegments) {
        daySegments.groupBy { it.sessionId }
    }
    val filteredSessions = remember(daySessions, typeFilter) {
        when (typeFilter) {
            1 -> daySessions.filter { it.mediaType == MediaType.VIDEO.name }
            2 -> daySessions.filter { it.mediaType == MediaType.AUDIO.name }
            else -> daySessions
        }
    }
    val dayTotalActiveMs = remember(filteredSessions) {
        filteredSessions.sumOf { it.activeWatchedMs }
    }
    val showWeeklyReminder = remember(totalSessions, backupRefreshTick, backupBannerDismissed) {
        !backupBannerDismissed && BackupManager.isWeeklyBackupDue(context, totalSessions)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showWeeklyReminder) {
                item {
                    WeeklyBackupBanner(
                        onExportClick = {
                            exportLauncher.launch("VexelFlow_Backup_${today}.json")
                        },
                        onDismiss = { backupBannerDismissed = true }
                    )
                }
            }

            item {
                GlobalStatsSection(
                    totalActiveMs = totalActiveMs,
                    totalVideoMs = totalVideoMs,
                    totalAudioMs = totalAudioMs,
                    totalSessions = totalSessions,
                    onOpenOptions = { showOptionsSheet = true }
                )
            }

            item {
                MonthlyCalendarCard(
                    currentMonth = currentMonth,
                    selectedDate = selectedDate,
                    today = today,
                    videoDays = videoDaysSet,
                    audioDays = audioDaysSet,
                    monthActiveMs = monthActiveMs,
                    onPreviousMonth = { currentMonth = currentMonth.minusMonths(1) },
                    onNextMonth = { currentMonth = currentMonth.plusMonths(1) },
                    onSelectDate = { date, monthChanged ->
                        selectedDate = date
                        if (monthChanged) {
                            currentMonth = YearMonth.from(date)
                        }
                    }
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatSpanishFullDate(selectedDate),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Activo: ${formatPrettyDuration(dayTotalActiveMs)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = typeFilter == 0,
                            onClick = { typeFilter = 0 },
                            label = { Text("Todos") }
                        )
                        FilterChip(
                            selected = typeFilter == 1,
                            onClick = { typeFilter = 1 },
                            label = { Text("Videos") }
                        )
                        FilterChip(
                            selected = typeFilter == 2,
                            onClick = { typeFilter = 2 },
                            label = { Text("Audio") }
                        )
                    }
                }
            }

            if (filteredSessions.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = "Sin reproducciones registradas en este filtro.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredSessions, key = { it.id }) { session ->
                    SessionHistoryCard(
                        session = session,
                        segments = segmentsBySession[session.id].orEmpty(),
                        onDeleteClick = { confirmDeleteSession = session }
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        )
    }

    if (showOptionsSheet) {
        val lastBackupMs = remember(backupRefreshTick) {
            BackupManager.getLastBackupMs(context)
        }
        HistoryOptionsSheet(
            lastBackupMs = lastBackupMs,
            onExportBackup = {
                showOptionsSheet = false
                exportLauncher.launch("VexelFlow_Backup_${today}.json")
            },
            onImportBackup = {
                showOptionsSheet = false
                importLauncher.launch(arrayOf("application/json", "*/*"))
            },
            onClearVideos = {
                showOptionsSheet = false
                confirmClearType = MediaType.VIDEO
            },
            onClearAudio = {
                showOptionsSheet = false
                confirmClearType = MediaType.AUDIO
            },
            onDismiss = { showOptionsSheet = false }
        )
    }

    confirmClearType?.let { targetType ->
        val label = if (targetType == MediaType.VIDEO) "Videos" else "Audio"
        AlertDialog(
            onDismissRequest = { confirmClearType = null },
            title = { Text("¿Borrar historial de $label?") },
            text = {
                Text(
                    "Se eliminarán todos los registros de $label del calendario. " +
                        "Tus archivos del teléfono NO se borran y el otro historial queda intacto."
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    onClick = {
                        confirmClearType = null
                        scope.launch {
                            dao.clearHistoryByType(targetType.name)
                            snackbarHostState.showSnackbar("Historial de $label borrado")
                        }
                    }
                ) { Text("Borrar $label") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearType = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    confirmDeleteSession?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteSession = null },
            title = { Text("¿Borrar este registro?") },
            text = { Text(target.mediaTitle) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    onClick = {
                        confirmDeleteSession = null
                        scope.launch {
                            dao.deleteSessionWithSegments(target.id)
                            snackbarHostState.showSnackbar("Registro eliminado")
                        }
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSession = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun WeeklyBackupBanner(
    onExportClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "Copia de seguridad semanal",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Guarda tu historial offline en un archivo .json en Descargas o tu SD.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onExportClick) {
                    Text("Guardar copia")
                }
                TextButton(onClick = onDismiss) {
                    Text("Luego")
                }
            }
        }
    }
}

@Composable
private fun GlobalStatsSection(
    totalActiveMs: Long,
    totalVideoMs: Long,
    totalAudioMs: Long,
    totalSessions: Int,
    onOpenOptions: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tiempo total en Vexel Flow",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatPrettyDuration(totalActiveMs),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$totalSessions sesiones registradas",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    modifier = Modifier.clickable(onClick = onOpenOptions)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Opciones",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Copia / Borrar",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Videos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatPrettyDuration(totalVideoMs),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Audio",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatPrettyDuration(totalAudioMs),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyCalendarCard(
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    videoDays: Set<Int>,
    audioDays: Set<Int>,
    monthActiveMs: Long,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate, Boolean) -> Unit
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Mes anterior")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatSpanishMonthYear(currentMonth),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Mes: ${formatPrettyDuration(monthActiveMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Mes siguiente")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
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

            Spacer(modifier = Modifier.height(8.dp))

            for (row in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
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
                                .padding(3.dp)
                                .clip(CircleShape)
                                .then(
                                    when {
                                        isSelected -> Modifier.background(selectedCircleColor)
                                        isToday -> Modifier.border(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary,
                                            CircleShape
                                        )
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
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        if (hasVideo) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) Color(0xFF065F46)
                                                        else MaterialTheme.colorScheme.primary
                                                    )
                                            )
                                        }
                                        if (hasAudio) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) Color(0xFF075985)
                                                        else MaterialTheme.colorScheme.secondary
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Video",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(14.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Audio",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SessionHistoryCard(
    session: PlaybackSessionEntity,
    segments: List<VideoSegmentEntity>,
    onDeleteClick: () -> Unit
) {
    val isVideo = session.mediaType == MediaType.VIDEO.name
    val accent = if (isVideo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val startTime = formatClockTime12h(session.startedAtMs)
    val endTime = formatClockTime12h(session.endedAtMs)
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.VideoFile else Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = session.mediaTitle,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = accent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (isVideo) "VIDEO" else "AUDIO",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Borrar registro",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "${session.folderName} • $startTime → $endTime",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Archivo: ${formatMmSs(session.fileDurationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Invertido real: ${formatMmSs(session.activeWatchedMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }

            if (isVideo && segments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PauseCircleOutline,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Pausas y retornos (${segments.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(visible = expanded) {
                    Column(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        segments.forEachIndexed { idx, seg ->
                            val label = if (idx == 0) "Inicio" else "Retomado #${idx + 1}"
                            Surface(
                                color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "$label: ${formatClockTime12h(seg.startedAtMs)} → ${formatClockTime12h(seg.endedAtMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Visto ${formatMmSs(seg.watchedMs)} • En min ${formatMmSs(seg.pausedAtVideoPosMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryOptionsSheet(
    lastBackupMs: Long,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onClearVideos: () -> Unit,
    onClearAudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Copias de seguridad y limpieza",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (lastBackupMs == 0L) {
                    "Aún no has descargado una copia de seguridad."
                } else {
                    "Última copia: ${formatBackupDate(lastBackupMs)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onExportBackup,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Descargar historial (.json)")
            }

            OutlinedButton(
                onClick = onImportBackup,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Restaurar desde archivo (.json)")
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "Borrar historial por separado",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = onClearVideos,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Borrar solo historial de Videos")
            }

            OutlinedButton(
                onClick = onClearAudio,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Borrar solo historial de Audio")
            }
        }
    }
}

private fun formatClockTime12h(epochMs: Long): String {
    val formatter = DateTimeFormatter.ofPattern("h:mm:ss a", Locale.US)
    return Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .toLocalTime()
        .format(formatter)
}

private fun formatBackupDate(epochMs: Long): String {
    val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy h:mm a", Locale.US)
    return Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(formatter)
}

private fun formatMmSs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private fun formatPrettyDuration(ms: Long): String {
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

private fun formatSpanishMonthYear(ym: YearMonth): String {
    val months = listOf(
        "enero", "febrero", "marzo", "abril", "mayo", "junio",
        "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
    )
    return "${months[ym.monthValue - 1]} de ${ym.year}"
}

private fun formatSpanishFullDate(date: LocalDate): String {
    val months = listOf(
        "enero", "febrero", "marzo", "abril", "mayo", "junio",
        "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
    )
    return "${date.dayOfMonth} de ${months[date.monthValue - 1]} de ${date.year}"
}
