package com.mediarr.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mediarr.app.ui.MediarrApp
import com.mediarr.app.ui.theme.MediarrTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MediarrApplication).container
        setContent {
            MediarrTheme {
                MediarrApp(container = container)
            }
        }
    }
}
