package com.vexelflow.player.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DeviceStatus(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val dateText: String,
    val timeText: String
)

private val SPANISH_DAYS = listOf(
    "lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"
)
private val SPANISH_MONTHS = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
)
private val TIME_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

private fun readBatteryFromIntent(intent: Intent?): Pair<Int, Boolean> {
    if (intent == null) return 100 to false
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
    val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
    return pct to charging
}

private fun formatNowDateAndTime(): Pair<String, String> {
    val now = LocalDateTime.now()
    val dayName = SPANISH_DAYS[(now.dayOfWeek.value - 1).coerceIn(0, 6)]
    val monthName = SPANISH_MONTHS[(now.monthValue - 1).coerceIn(0, 11)]
    val dateStr = "$dayName ${now.dayOfMonth} de $monthName ${now.year}"
    val timeStr = now.format(TIME_FMT)
    return dateStr to timeStr
}

@Composable
fun rememberDeviceStatus(): DeviceStatus {
    val context = LocalContext.current
    var batteryPct by remember { mutableIntStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }
    val initialDateTime = remember { formatNowDateAndTime() }
    var dateText by remember { mutableStateOf(initialDateTime.first) }
    var timeText by remember { mutableStateOf(initialDateTime.second) }

    DisposableEffect(context) {
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = context.registerReceiver(null, filter)
        val (pct, chg) = readBatteryFromIntent(sticky)
        batteryPct = pct
        isCharging = chg

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val (p, c) = readBatteryFromIntent(intent)
                batteryPct = p
                isCharging = c
            }
        }
        context.registerReceiver(receiver, filter)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val (d, t) = formatNowDateAndTime()
            dateText = d
            timeText = t
            delay(5000L)
        }
    }

    return DeviceStatus(batteryPct, isCharging, dateText, timeText)
}
