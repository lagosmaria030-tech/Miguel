package com.vexelflow.player.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vexelflow.player.model.CcParams
import com.vexelflow.player.model.CcPresets
import com.vexelflow.player.model.MediaFolder
import com.vexelflow.player.model.StorageLocation
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CcStudioSheet(
    params: CcParams,
    currentFolderKey: String,
    currentFolderName: String,
    videoFolders: List<MediaFolder>,
    hasSavedFolderProfile: Boolean,
    onParamsChange: (CcParams) -> Unit,
    onApplyToFolders: (List<String>) -> Unit,
    onClearCurrentFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tabIndex by remember { mutableIntStateOf(0) }
    var selectedKeys by remember(currentFolderKey) {
        mutableStateOf(if (currentFolderKey.isNotBlank()) setOf(currentFolderKey) else emptySet())
    }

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
                .padding(bottom = 26.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("CC Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(params.presetName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onParamsChange(CcPresets.Original) }) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reiniciar CC")
                }
            }

            Spacer(Modifier.height(8.dp))

            TabRow(selectedTabIndex = tabIndex, containerColor = MaterialTheme.colorScheme.surface) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Perfiles") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Ajuste personal") })
            }

            Spacer(Modifier.height(14.dp))

            if (tabIndex == 0) {
                Text("Elige un estilo rápido", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CcPresets.all.forEach { preset ->
                        val selected = params.presetName == preset.presetName
                        FilterChip(
                            selected = selected,
                            onClick = { onParamsChange(preset) },
                            leadingIcon = if (selected) ({ Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }) else null,
                            label = { Text(preset.presetName) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
                Spacer(Modifier.height(10.dp))

                Text("Aplicar a carpetas de video", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { selectedKeys = videoFolders.map { it.key }.toSet() }) { Text("Todas (${videoFolders.size})") }
                    TextButton(onClick = { selectedKeys = if (currentFolderKey.isNotBlank()) setOf(currentFolderKey) else emptySet() }) { Text("Solo actual") }
                    TextButton(onClick = { selectedKeys = emptySet() }) { Text("Ninguna") }
                }

                if (videoFolders.isEmpty()) {
                    Text("Carpeta actual: $currentFolderName", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        videoFolders.forEach { folder ->
                            val checked = folder.key in selectedKeys
                            val isSd = folder.storageLocation == StorageLocation.SD_CARD
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (checked) 0.9f else 0.45f),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    selectedKeys = if (checked) selectedKeys - folder.key else selectedKeys + folder.key
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { on ->
                                            selectedKeys = if (on) selectedKeys + folder.key else selectedKeys - folder.key
                                        }
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(folder.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(if (isSd) Icons.Rounded.SdCard else Icons.Rounded.PhoneAndroid, null, Modifier.size(12.dp), tint = if (isSd) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("${folder.storageLocation.label} • ${folder.items.size} videos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onApplyToFolders(selectedKeys.toList()) },
                    enabled = selectedKeys.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Folder, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Aplicar a ${selectedKeys.size} carpeta(s)")
                }
                if (hasSavedFolderProfile) {
                    TextButton(onClick = onClearCurrentFolder, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Quitar CC de $currentFolderName")
                    }
                }
            } else {
                CcLayerRow("Brillo", formatSignedPct(params.brightness), params.brightnessOn, params.brightness, -0.35f..0.35f,
                    { onParamsChange(params.copy(brightnessOn = it)) }) { onParamsChange(params.copy(presetName = "Personalizado", brightness = it, brightnessOn = true)) }
                CcLayerRow("Contraste", String.format(Locale.US, "%.2fx", params.contrast), params.contrastOn, params.contrast, 0.65f..1.55f,
                    { onParamsChange(params.copy(contrastOn = it)) }) { onParamsChange(params.copy(presetName = "Personalizado", contrast = it, contrastOn = true)) }
                CcLayerRow("Saturación", String.format(Locale.US, "%.2fx", params.saturation), params.saturationOn, params.saturation, 0.0f..1.90f,
                    { onParamsChange(params.copy(saturationOn = it)) }) { onParamsChange(params.copy(presetName = "Personalizado", saturation = it, saturationOn = true)) }
                CcLayerRow("Temperatura (Frío / Cálido)", formatSignedPct(params.temperature), params.temperatureOn, params.temperature, -0.35f..0.35f,
                    { onParamsChange(params.copy(temperatureOn = it)) }) { onParamsChange(params.copy(presetName = "Personalizado", temperature = it, temperatureOn = true)) }
                CcLayerRow("Nitidez (Bordes)", "${(params.sharpness * 100f).roundToInt()}%", params.sharpnessOn, params.sharpness, 0f..1.0f,
                    { onParamsChange(params.copy(sharpnessOn = it)) }) { onParamsChange(params.copy(presetName = "Personalizado", sharpness = it, sharpnessOn = true)) }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { onParamsChange(CcPresets.Original) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Reiniciar todas las capas")
                }
            }
        }
    }
}

@Composable
private fun CcLayerRow(label: String, valueText: String, enabled: Boolean, value: Float, range: ClosedFloatingPointRange<Float>, onToggle: (Boolean) -> Unit, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(if (enabled) valueText else "Apagado", style = MaterialTheme.typography.labelSmall, color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, enabled = enabled)
    }
}

private fun formatSignedPct(v: Float): String {
    val pct = (v * 100f).roundToInt()
    return if (pct > 0) "+$pct%" else "$pct%"
}
