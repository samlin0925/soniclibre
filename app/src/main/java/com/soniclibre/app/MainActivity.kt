package com.soniclibre.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.soniclibre.app.ui.SonicLibreApp
import com.soniclibre.app.ui.theme.SonicLibreTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            SonicLibreTheme {
                SonicLibreApp()
            }
        }
    }
}
