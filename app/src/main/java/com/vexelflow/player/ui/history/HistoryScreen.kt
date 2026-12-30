package com.vexelflow.player.ui.history

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vexelflow.player.data.db.BackupManager
import com.vexelflow.player.data.db.MediaRegistryEntity
import com.vexelflow.player.data.db.PlaybackSessionEntity
import com.vexelflow.player.history.data.HistoryRepository
import com.vexelflow.player.history.domain.HistoryStatsSnapshot
import com.vexelflow.player.history.domain.PlaybackCalculator
import com.vexelflow.player.history.domain.StatsPeriod
import com.vexelflow.player.model.MediaType
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { HistoryRepository(context) }
    val snackbarHost = remember { SnackbarHostState() }

    val today = remember { LocalDate.now() }
    var currentMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var historyFilter by remember { mutableIntStateOf(0) }
    var statsPeriod by remember { mutableStateOf(StatsPeriod.WEEKLY) }

    var selectedMediaDetail by remember { mutableStateOf<MediaRegistryEntity?>(null) }
    var detailSessions by remember { mutableStateOf<List<PlaybackSessionEntity>>(emptyList()) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var confirmClearType by remember { mutableStateOf<MediaType?>(null) }
    var confirmDeleteSession by remember { mutableStateOf<PlaybackSessionEntity?>(null) }

    val selectedDateKey = remember(selectedDate) {
        selectedDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
    }

    val allSessions by repo.observeAllSessions().collectAsState(initial = emptyList())
    val allMediaItems by repo.observeAllMediaItems().collectAsState(initial = emptyList())
    val daySessions by repo.observeSessionsByDate(selectedDateKey).collectAsState(initial = emptyList())
    val activeDayTypes by repo.observeActiveDayTypes(currentMonth.year, currentMonth.monthValue).collectAsState(initial = emptyList())
    val monthActiveMs by repo.observeMonthActiveMs(currentMonth.year, currentMonth.monthValue).collectAsState(initial = 0L)
    val statsSnapshot by repo.observeStatistics(statsPeriod, today).collectAsState(initial = HistoryStatsSnapshot())

    fun openDetailForTitle(title: String, typeStr: String) {
        val found = allMediaItems.find { it.title.equals(title, true) && it.mediaType.equals(typeStr, true) }
            ?: MediaRegistryEntity(
                mediaKey = "$typeStr:$title", mediaId = 0L, mediaType = typeStr,
                title = title, folderName = "Historial", contentUri = "",
                fileDurationMs = 0L, totalEffectiveMs = 0L, sessionCount = 1,
                lastPositionMs = 0L, isCompleted = false, lastPlayedAtMs = System.currentTimeMillis()
            )
        val sList = allSessions.filter { it.mediaTitle.equals(title, true) && it.mediaType.equals(typeStr, true) }
        selectedMediaDetail = found
        detailSessions = sList
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                BackupManager.exportToUri(context, uri)
                    .onSuccess { snackbarHost.showSnackbar("Copia guardada con éxito ($it sesiones)") }
                    .onFailure { snackbarHost.showSnackbar("Error al guardar: ${it.message}") }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                BackupManager.importFromUri(context, uri)
                    .onSuccess { snackbarHost.showSnackbar("Restauradas $it sesiones nuevas") }
                    .onFailure { snackbarHost.showSnackbar("Error al importar: ${it.message}") }
            }
        }
    }

    val filteredHistorySessions = remember(allSessions, historyFilter) {
        when (historyFilter) {
            1 -> allSessions.filter { it.mediaType == MediaType.VIDEO.name }
            2 -> allSessions.filter { it.mediaType == MediaType.AUDIO.name }
            else -> allSessions
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    title = {
                        Column {
                            Text("3. HISTORIAL", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Registro y análisis de actividad multimedia", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    actions = {
                        IconButton(onClick = { showBackupSheet = true }) {
                            Icon(Icons.Rounded.Backup, "Copias de seguridad")
                        }
                    }
                )
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    edgePadding = 12.dp
                ) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("3.1 Resumen") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("3.2 Calendario") })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("3.3 Historial") })
                    Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("3.4 Estadísticas") })
                }
            }
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            when (selectedTab) {
                0 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            SummaryOverviewCard(
                                snapshot = statsSnapshot,
                                recentSessions = allSessions,
                                onOpenAllStats = { selectedTab = 3 }
                            )
                        }
                    }
                }
                1 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            HistoryCalendarSection(
                                currentMonth = currentMonth,
                                selectedDate = selectedDate,
                                today = today,
                                activeDayTypes = activeDayTypes,
                                monthActiveMs = monthActiveMs,
                                daySessions = daySessions,
                                onPreviousMonth = { currentMonth = currentMonth.minusMonths(1) },
                                onNextMonth = { currentMonth = currentMonth.plusMonths(1) },
                                onSelectDate = { d, chg -> selectedDate = d; if (chg) currentMonth = YearMonth.from(d) },
                                onSelectMediaTitle = { t, tp -> openDetailForTitle(t, tp) }
                            )
                        }
                    }
                }
                2 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = historyFilter == 0, onClick = { historyFilter = 0 }, label = { Text("TODOS") })
                                FilterChip(selected = historyFilter == 1, onClick = { historyFilter = 1 }, label = { Text("VÍDEOS") })
                                FilterChip(selected = historyFilter == 2, onClick = { historyFilter = 2 }, label = { Text("AUDIO") })
                            }
                        }
                        if (filteredHistorySessions.isEmpty()) {
                            item {
                                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(14.dp)) {
                                    Text("Sin reproducciones en este filtro.", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            items(filteredHistorySessions, key = { it.id }) { s ->
                                HistorySessionCard(
                                    session = s,
                                    onItemClick = { openDetailForTitle(s.mediaTitle, s.mediaType) },
                                    onDeleteClick = { confirmDeleteSession = s }
                                )
                            }
                        }
                    }
                }
                3 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            StatsChartCard(
                                snapshot = statsSnapshot,
                                currentPeriod = statsPeriod,
                                onPeriodChange = { statsPeriod = it }
                            )
                        }
                    }
                }
            }
        }

        selectedMediaDetail?.let { media ->
            MediaDetailSheet(
                media = media,
                sessions = detailSessions,
                onDismiss = { selectedMediaDetail = null }
            )
        }

        if (showBackupSheet) {
            val lastBackupMs = remember { BackupManager.getLastBackupMs(context) }
            HistoryBackupSheet(
                lastBackupMs = lastBackupMs,
                onExport = {
                    showBackupSheet = false
                    exportLauncher.launch("VexelFlow_Historial_${today}.json")
                },
                onImport = {
                    showBackupSheet = false
                    importLauncher.launch(arrayOf("application/json", "*/*"))
                },
                onClearVideo = {
                    showBackupSheet = false
                    confirmClearType = MediaType.VIDEO
                },
                onClearAudio = {
                    showBackupSheet = false
                    confirmClearType = MediaType.AUDIO
                },
                onDismiss = { showBackupSheet = false }
            )
        }

        confirmClearType?.let { target ->
            val label = if (target == MediaType.VIDEO) "Vídeos" else "Audio"
            AlertDialog(
                onDismissRequest = { confirmClearType = null },
                title = { Text("¿Borrar historial de $label?") },
                text = { Text("Se eliminarán los registros de $label. Tus archivos en el teléfono NO se borrarán.") },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        onClick = {
                            confirmClearType = null
                            scope.launch {
                                repo.clearHistoryByType(target.name)
                                snackbarHost.showSnackbar("Historial de $label eliminado")
                            }
                        }
                    ) { Text("Borrar") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmClearType = null }) { Text("Cancelar") }
                }
            )
        }

        confirmDeleteSession?.let { s ->
            AlertDialog(
                onDismissRequest = { confirmDeleteSession = null },
                title = { Text("¿Eliminar registro?") },
                text = { Text("Se quitará del historial '${s.mediaTitle}'. El archivo multimedia original no se borrará.") },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        onClick = {
                            confirmDeleteSession = null
                            scope.launch {
                                repo.deleteSession(s.id)
                                snackbarHost.showSnackbar("Registro eliminado")
                            }
                        }
                    ) { Text("Eliminar") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDeleteSession = null }) { Text("Cancelar") }
                }
            )
        }
    }
}

@Composable
private fun HistorySessionCard(
    session: PlaybackSessionEntity,
    onItemClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isVideo = session.mediaType == MediaType.VIDEO.name
    val accent = if (isVideo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val startTime = PlaybackCalculator.formatClock12h(session.startedAtMs)
    val endTime = PlaybackCalculator.formatClock12h(session.endedAtMs)
    val statusLabel = if (session.status == "COMPLETED") "Completado" else "En progreso"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onItemClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = session.mediaTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDeleteClick, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Eliminar del historial",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = if (isVideo) "VÍDEO" else "AUDIO",
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Inicio: $startTime", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Finalización: $endTime", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Duración original: ${PlaybackCalculator.formatMmSs(session.fileDurationMs)}", style = MaterialTheme.typography.bodySmall)
                Text("Tiempo efectivo: ${PlaybackCalculator.formatMmSs(session.activeWatchedMs)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = accent)
            }

            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "Estado: $statusLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (session.status == "COMPLETED") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
                if (session.playbackOrigin == "BACKGROUND") {
                    Text("• 2.º plano", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryBackupSheet(
    lastBackupMs: Long,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onClearVideo: () -> Unit,
    onClearAudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("3.6 COPIAS DE SEGURIDAD", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = if (lastBackupMs == 0L) "Aún no se ha creado una copia de seguridad."
                else "Última copia: ${PlaybackCalculator.formatShortDate(lastBackupMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                Text("Crear y exportar copia (JSON)")
            }
            OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                Text("Importar y restaurar información")
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text("Borrado selectivo del historial", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onClearVideo, modifier = Modifier.fillMaxWidth()) {
                Text("Borrar solo historial de Vídeos")
            }
            OutlinedButton(onClick = onClearAudio, modifier = Modifier.fillMaxWidth()) {
                Text("Borrar solo historial de Audio")
            }
        }
    }
}
