package com.mediarr.app.data.offline

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mediarr.app.MainActivity
import com.mediarr.app.MediarrApplication
import com.mediarr.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class OfflineDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification(
            title = getString(R.string.app_name),
            content = getString(R.string.offline_download_button),
            progressPct = 0,
            indeterminate = true,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        startMonitoring()
        return START_NOT_STICKY
    }

    private fun startMonitoring() {
        if (monitorJob?.isActive == true) return
        val app = application as? MediarrApplication ?: run {
            stopSelf()
            return
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        monitorJob = serviceScope.launch {
            app.container.offlineDownloads.downloads.collectLatest { map ->
                val active = map.values.filter { it.status == OfflineDownloadStatus.DOWNLOADING }
                if (active.isEmpty()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@collectLatest
                }
                val avgProgress = (active.map { it.progress }.average() * 100.0).toInt().coerceIn(0, 100)
                val firstTitle = active.first().title
                val title = if (active.size == 1) {
                    firstTitle
                } else {
                    "$firstTitle (+${active.size - 1})"
                }
                val content = getString(R.string.offline_downloading_pct, avgProgress)
                val indeterminate = active.all { it.totalBytes <= 0L }
                manager.notify(
                    NOTIFICATION_ID,
                    buildNotification(title, content, avgProgress, indeterminate),
                )
            }
        }
    }

    private fun buildNotification(
        title: String,
        content: String,
        progressPct: Int,
        indeterminate: Boolean,
    ): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mediarr_logo)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .setProgress(100, progressPct, indeterminate)
            .build()
    }

    private fun ensureChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Offline Downloads",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows progress while Mediarr downloads videos for offline playback"
            }
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "mediarr_offline_downloads"
        const val NOTIFICATION_ID = 4201

        fun syncState(context: Context, activeCount: Int) {
            runCatching {
                val intent = Intent(context, OfflineDownloadService::class.java)
                if (activeCount > 0) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.stopService(intent)
                }
            }
        }
    }
}
