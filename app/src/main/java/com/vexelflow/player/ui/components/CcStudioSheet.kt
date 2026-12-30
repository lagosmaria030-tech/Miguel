package com.vexelflow.player.ui.components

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vexelflow.player.model.CcParams
import com.vexelflow.player.model.CcPresets
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CcStudioSheet(
    params: CcParams,
    folderName: String,
    hasSavedFolderProfile: Boolean,
    onParamsChange: (CcParams) -> Unit,
    onSaveForFolder: () -> Unit,
    onClearFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tabIndex by remember { mutableIntStateOf(0) }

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
                    Text(
                        text = params.presetName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = {
                    onParamsChange(CcPresets.Original.copy(splitEnabled = params.splitEnabled, splitPos = params.splitPos))
                }) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reiniciar CC")
                }
            }

            Spacer(Modifier.height(8.dp))

            TabRow(
                selectedTabIndex = tabIndex,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Perfiles") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Ajuste personal") })
            }

            Spacer(Modifier.height(14.dp))

            if (tabIndex == 0) {
                Text("Elige un estilo rápido", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CcPresets.all.forEach { preset ->
                        val selected = params.presetName == preset.presetName
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onParamsChange(preset.copy(splitEnabled = params.splitEnabled, splitPos = params.splitPos))
                            },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(preset.presetName) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.VerticalSplit, null, tint = MaterialTheme.colorScheme.secondary)
                        Column {
                            Text("Comparación dividida (Split)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Izquierda: Original • Derecha: CC", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = params.splitEnabled,
                        onCheckedChange = { onParamsChange(params.copy(splitEnabled = it)) }
                    )
                }

                if (params.splitEnabled) {
                    Slider(
                        value = params.splitPos,
                        onValueChange = { onParamsChange(params.copy(splitPos = it.coerceIn(0.08f, 0.92f))) },
                        valueRange = 0.08f..0.92f
                    )
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
                Spacer(Modifier.height(12.dp))

                Button(onClick = onSaveForFolder, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Folder, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Aplicar a carpeta: $folderName")
                }
                if (hasSavedFolderProfile) {
                    TextButton(onClick = onClearFolder, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Quitar CC automático de esta carpeta")
                    }
                }
            } else {
                CcLayerRow(
                    label = "Brillo",
                    valueText = formatSignedPct(params.brightness),
                    enabled = params.brightnessOn,
                    value = params.brightness,
                    range = -0.35f..0.35f,
                    onToggle = { onParamsChange(params.copy(brightnessOn = it)) },
                    onChange = { onParamsChange(params.copy(presetName = "Personalizado", brightness = it, brightnessOn = true)) }
                )
                CcLayerRow(
                    label = "Contraste",
                    valueText = String.format(Locale.US, "%.2fx", params.contrast),
                    enabled = params.contrastOn,
                    value = params.contrast,
                    range = 0.65f..1.55f,
                    onToggle = { onParamsChange(params.copy(contrastOn = it)) },
                    onChange = { onParamsChange(params.copy(presetName = "Personalizado", contrast = it, contrastOn = true)) }
                )
                CcLayerRow(
                    label = "Saturación",
                    valueText = String.format(Locale.US, "%.2fx", params.saturation),
                    enabled = params.saturationOn,
                    value = params.saturation,
                    range = 0.0f..1.90f,
                    onToggle = { onParamsChange(params.copy(saturationOn = it)) },
                    onChange = { onParamsChange(params.copy(presetName = "Personalizado", saturation = it, saturationOn = true)) }
                )
                CcLayerRow(
                    label = "Temperatura (Frío / Cálido)",
                    valueText = formatSignedPct(params.temperature),
                    enabled = params.temperatureOn,
                    value = params.temperature,
                    range = -0.35f..0.35f,
                    onToggle = { onParamsChange(params.copy(temperatureOn = it)) },
                    onChange = { onParamsChange(params.copy(presetName = "Personalizado", temperature = it, temperatureOn = true)) }
                )
                CcLayerRow(
                    label = "Nitidez (Bordes)",
                    valueText = "${(params.sharpness * 100f).roundToInt()}%",
                    enabled = params.sharpnessOn,
                    value = params.sharpness,
                    range = 0f..1.0f,
                    onToggle = { onParamsChange(params.copy(sharpnessOn = it)) },
                    onChange = { onParamsChange(params.copy(presetName = "Personalizado", sharpness = it, sharpnessOn = true)) }
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { onParamsChange(CcPresets.Original.copy(splitEnabled = params.splitEnabled, splitPos = params.splitPos)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reiniciar todas las capas")
                }
            }
        }
    }
}

@Composable
private fun CcLayerRow(
    label: String,
    valueText: String,
    enabled: Boolean,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onToggle: (Boolean) -> Unit,
    onChange: (Float) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = if (enabled) valueText else "Apagado",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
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
