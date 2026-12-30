package com.vexelflow.player

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vexelflow.player.service.PlaybackBridge
import com.vexelflow.player.ui.LibraryScreen
import com.vexelflow.player.ui.theme.VexelFlowTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            VexelFlowTheme {
                LibraryScreen()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        PlaybackBridge.isAppInForeground = true
    }

    override fun onStop() {
        super.onStop()
        PlaybackBridge.isAppInForeground = false
    }
}
