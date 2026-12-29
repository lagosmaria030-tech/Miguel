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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpeedSelectorSheet(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val finePresets = listOf(0.80f, 0.85f, 0.90f, 1.00f, 1.10f, 1.20f, 1.50f, 1.75f, 2.00f)
    val highPresets = listOf(2.0f, 2.5f, 3.0f, 3.5f, 4.0f, 4.5f)

    fun updateSpeed(raw: Float) {
        val clamped = raw.coerceIn(0.80f, 4.50f)
        val rounded = (clamped * 100f).roundToInt() / 100f
        onSpeedChange(rounded)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Velocidad de reproducción",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = formatSpeedLabel(currentSpeed),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Ajuste fino (0.80x a 2.00x • precisión 0.01x)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Slider(
                value = currentSpeed.coerceIn(0.80f, 2.00f),
                onValueChange = { updateSpeed(it) },
                valueRange = 0.80f..2.00f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { updateSpeed(currentSpeed - 0.05f) },
                    modifier = Modifier.weight(1f)
                ) { Text("-0.05") }

                OutlinedButton(
                    onClick = { updateSpeed(currentSpeed - 0.01f) },
                    modifier = Modifier.weight(1f)
                ) { Text("-0.01") }

                FilledTonalButton(
                    onClick = { updateSpeed(1.00f) },
                    modifier = Modifier.weight(1f)
                ) { Text("1.00x") }

                OutlinedButton(
                    onClick = { updateSpeed(currentSpeed + 0.01f) },
                    modifier = Modifier.weight(1f)
                ) { Text("+0.01") }

                OutlinedButton(
                    onClick = { updateSpeed(currentSpeed + 0.05f) },
                    modifier = Modifier.weight(1f)
                ) { Text("+0.05") }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Preajustes finos",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                finePresets.forEach { preset ->
                    val selected = kotlin.math.abs(currentSpeed - preset) < 0.005f
                    FilterChip(
                        selected = selected,
                        onClick = { updateSpeed(preset) },
                        label = { Text(String.format(Locale.US, "%.2fx", preset)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Alta velocidad (saltos de 0.5x hasta 4.5x)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                highPresets.forEach { preset ->
                    val selected = kotlin.math.abs(currentSpeed - preset) < 0.005f
                    FilterChip(
                        selected = selected,
                        onClick = { updateSpeed(preset) },
                        label = { Text(String.format(Locale.US, "%.1fx", preset)) }
                    )
                }
            }
        }
    }
}

fun formatSpeedLabel(speed: Float): String {
    return if (speed > 2.005f) {
        String.format(Locale.US, "%.1fx", speed)
    } else {
        String.format(Locale.US, "%.2fx", speed)
    }
}
