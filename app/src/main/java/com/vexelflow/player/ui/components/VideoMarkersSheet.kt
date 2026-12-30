package com.vexelflow.player.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vexelflow.player.data.db.VideoMarkerEntity
import java.util.Locale

private val MARKER_PRESETS = listOf(
    "Prólogo" to 0xFF38BDF8L,
    "Opening" to 0xFFFACC15L,
    "Historia" to 0xFF4ADE80L,
    "Intermedio" to 0xFF22D3EEL,
    "Ending" to 0xFFA855F7L,
    "Escena adicional" to 0xFFF87171L
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VideoMarkersSheet(
    mediaId: Long,
    currentPosMs: Long,
    durationMs: Long,
    markers: List<VideoMarkerEntity>,
    onSaveMarker: (VideoMarkerEntity) -> Unit,
    onDeleteMarker: (Long) -> Unit,
    onJumpTo: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val safeDur = durationMs.coerceAtLeast(1000L)

    var editingId by remember { mutableLongStateOf(0L) }
    var labelText by remember { mutableStateOf("Opening") }
    var selectedColor by remember { mutableLongStateOf(0xFFFACC15L) }
    var startMs by remember { mutableLongStateOf(currentPosMs.coerceIn(0L, safeDur)) }
    var endMs by remember { mutableLongStateOf((currentPosMs + 90_000L).coerceIn(0L, safeDur)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (editingId == 0L) "Marcadores y Segmentos" else "Editando segmento",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MARKER_PRESETS.forEach { (name, colorHex) ->
                    val selected = labelText == name
                    FilterChip(
                        selected = selected,
                        onClick = { labelText = name; selectedColor = colorHex },
                        leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(Color(colorHex))) },
                        label = { Text(name) }
                    )
                }
            }

            OutlinedTextField(
                value = labelText,
                onValueChange = { labelText = it },
                label = { Text("Nombre del segmento") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            TimeAdjustRow("Inicio", startMs, safeDur, currentPosMs) { newStart ->
                startMs = newStart
                if (endMs < startMs) endMs = (startMs + 30_000L).coerceAtMost(safeDur)
            }

            TimeAdjustRow("Final", endMs, safeDur, currentPosMs) { newEnd ->
                endMs = newEnd.coerceAtLeast(startMs)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val finalLabel = labelText.trim().ifBlank { "Segmento" }
                        val safeEnd = endMs.coerceAtLeast(startMs)
                        onSaveMarker(VideoMarkerEntity(editingId, mediaId, finalLabel, startMs, safeEnd, selectedColor))
                        editingId = 0L; labelText = "Opening"; selectedColor = 0xFFFACC15L
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (editingId == 0L) "Guardar segmento" else "Actualizar")
                }
                if (editingId != 0L) {
                    OutlinedButton(onClick = { editingId = 0L; labelText = "Opening" }) { Text("Cancelar") }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))

            Text("Segmentos guardados (${markers.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

            if (markers.isEmpty()) {
                Text("Aún no hay marcadores en este video.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                markers.forEach { marker ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, Color(marker.colorHex).copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(Color(marker.colorHex)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(marker.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${formatMarkerTime(marker.startMs)} → ${formatMarkerTime(marker.endMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onJumpTo(marker.startMs); onDismiss() }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.PlayArrow, "Saltar", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = {
                                editingId = marker.id; labelText = marker.label; selectedColor = marker.colorHex
                                startMs = marker.startMs; endMs = marker.endMs
                            }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Edit, "Editar", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteMarker(marker.id) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, "Eliminar", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeAdjustRow(title: String, valueMs: Long, maxMs: Long, currentPosMs: Long, onChange: (Long) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("$title: ${formatMarkerTime(valueMs)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { onChange(currentPosMs.coerceIn(0L, maxMs)) }) {
                Icon(Icons.Rounded.Schedule, null, Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Aquí (${formatMarkerTime(currentPosMs)})")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(-10_000L to "-10s", -1_000L to "-1s", 1_000L to "+1s", 10_000L to "+10s").forEach { (delta, lbl) ->
                OutlinedButton(
                    onClick = { onChange((valueMs + delta).coerceIn(0L, maxMs)) },
                    modifier = Modifier.weight(1f)
                ) { Text(lbl, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

private fun formatMarkerTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)
}
