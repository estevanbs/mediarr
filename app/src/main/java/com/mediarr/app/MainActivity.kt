package com.mediarr.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mediarr.app.data.offline.OfflineDownloadService
import com.mediarr.app.ui.MediarrApp
import com.mediarr.app.ui.theme.MediarrTheme

class MainActivity : ComponentActivity() {
    private var pendingNavDestination by mutableStateOf<String?>(null)
    private var pendingNavNonce by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleNavIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val container = (application as MediarrApplication).container
        if (savedInstanceState == null) {
            container.starPromptTracker.recordAppLaunch()
        }
        setContent {
            MediarrTheme {
                MediarrApp(
                    container = container,
                    pendingDestination = pendingNavDestination,
                    pendingDestinationNonce = pendingNavNonce,
                    onConsumeDestination = { pendingNavDestination = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavIntent(intent)
    }

    private fun handleNavIntent(intent: Intent?) {
        val dest = intent?.getStringExtra(OfflineDownloadService.EXTRA_NAV_DESTINATION)
            ?: if (intent?.action == OfflineDownloadService.ACTION_OPEN_OFFLINE_DOWNLOADS) {
                OfflineDownloadService.DEST_WATCH_OFFLINE
            } else {
                null
            }
        if (!dest.isNullOrBlank()) {
            pendingNavDestination = dest
            pendingNavNonce++
            intent?.removeExtra(OfflineDownloadService.EXTRA_NAV_DESTINATION)
        }
    }
}
