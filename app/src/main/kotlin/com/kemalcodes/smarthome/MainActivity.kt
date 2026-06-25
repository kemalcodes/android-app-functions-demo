package com.kemalcodes.smarthome

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kemalcodes.smarthome.ui.SmartHomeScreen
import com.kemalcodes.smarthome.ui.theme.SmartHomeTheme

/**
 * Single-activity host for the debug UI.
 *
 * In production the App Functions are invoked by Gemini or another AI agent directly — this
 * Activity is only needed for developer testing via the self-invocation screen.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartHomeTheme {
                SmartHomeScreen()
            }
        }
    }
}
