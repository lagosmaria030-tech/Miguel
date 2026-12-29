package com.vexelflow.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val VexelAmoledColors = darkColorScheme(
    primary = Color(0xFF4ADE80),
    onPrimary = Color(0xFF00210B),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF001E2E),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF0D0F12),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF171A21),
    onSurfaceVariant = Color(0xFF9CA3AF)
)

@Composable
fun VexelFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VexelAmoledColors,
        content = content
    )
}
