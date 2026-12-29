package com.mediarr.app.data.offline

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mediarr.app.MainActivity
import com.mediarr.app.MediarrApplication
import com.mediarr.app.R
import com.mediarr.app.data.api.formatBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

internal data class OfflineNotificationContent(
    val title: String,
    val content: String,
    val expandedText: String?,
    val subText: String?,
    val progressPct: Int,
    val indeterminate: Boolean,
)

internal fun buildOfflineNotificationContent(
    active: List<OfflineMediaEntry>,
    fallbackTitle: String,
    fallbackContent: String,
): OfflineNotificationContent {
    if (active.isEmpty()) {
        return OfflineNotificationContent(
            title = fallbackTitle,
            content = fallbackContent,
            expandedText = null,
            subText = null,
            progressPct = 0,
            indeterminate = true,
        )
    }

    val primary = active.first()
    val avgProgress = (active.map { it.progress }.average() * 100.0).toInt().coerceIn(0, 100)
    val indeterminate = active.all { it.totalBytes <= 0L }

    val epCode = if (primary.seasonNumber != null && primary.episodeNumber != null) {
        "S${primary.seasonNumber}E${primary.episodeNumber}"
    } else {
        null
    }
    val epName = primary.subtitle
        .takeIf { it.contains(" • ") }
        ?.substringAfter(" • ")
        ?.trim()
        .orEmpty()

    val baseTitle = when {
        epCode != null -> "${primary.title} • $epCode"
        primary.productionYear != null -> "${primary.title} (${primary.productionYear})"
        else -> primary.title
    }
    val title = if (active.size == 1) baseTitle else "$baseTitle (+${active.size - 1})"

    val bytesPart = if (primary.totalBytes > 0L) {
        "${formatBytes(primary.downloadedBytes)} / ${formatBytes(primary.totalBytes)}"
    } else {
        null
    }
    val content = buildString {
        if (epName.isNotEmpty()) {
            append(epName)
            if (bytesPart != null) {
                append(" • ")
                append(bytesPart)
            }
        } else if (bytesPart != null) {
            append(bytesPart)
        } else {
            append(fallbackContent)
        }
    }

    val expandedText = if (active.size > 1) {
        buildString {
            active.take(4).forEachIndexed { idx, entry ->
                if (idx > 0) append('\n')
                val code = if (entry.seasonNumber != null && entry.episodeNumber != null) {
                    " S${entry.seasonNumber}E${entry.episodeNumber}"
                } else {
                    ""
                }
                val name = entry.subtitle.takeIf { it.contains(" • ") }?.substringAfter(" • ")?.trim().orEmpty()
                val pct = (entry.progress * 100f).toInt().coerceIn(0, 100)
                val sizeStr = if (entry.totalBytes > 0L) {
                    " (${formatBytes(entry.downloadedBytes)} / ${formatBytes(entry.totalBytes)})"
                } else {
                    ""
                }
                append("${entry.title}$code")
                if (name.isNotEmpty()) append(" • $name")
                append(" — $pct%$sizeStr")
            }
            if (active.size > 4) {
                append("\n+${active.size - 4} more")
            }
        }
    } else if (epName.isNotEmpty()) {
        content
    } else {
        null
    }

    val subText = if (!indeterminate) "$avgProgress%" else null

    return OfflineNotificationContent(
        title = title,
        content = content,
        expandedText = expandedText,
        subText = subText,
        progressPct = avgProgress,
        indeterminate = indeterminate,
    )
}

class OfflineDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val currentActive = (application as? MediarrApplication)
            ?.container
            ?.offlineDownloads
            ?.downloads
            ?.value
            ?.values
            ?.filter { it.status == OfflineDownloadStatus.DOWNLOADING }
            .orEmpty()
        val initialContent = buildOfflineNotificationContent(
            active = currentActive,
            fallbackTitle = getString(R.string.app_name),
            fallbackContent = getString(R.string.offline_download_button),
        )
        val notification = buildNotification(initialContent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        acquireTransferLocks()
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
                val active = map.values
                    .filter { it.status == OfflineDownloadStatus.DOWNLOADING }
                    .sortedBy { it.downloadedAtMs }
                if (active.isEmpty()) {
                    releaseTransferLocks()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@collectLatest
                }
                val formatted = buildOfflineNotificationContent(
                    active = active,
                    fallbackTitle = getString(R.string.app_name),
                    fallbackContent = getString(R.string.offline_download_button),
                )
                manager.notify(NOTIFICATION_ID, buildNotification(formatted))
            }
        }
    }

    private fun buildNotification(data: OfflineNotificationContent): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_OPEN_OFFLINE_DOWNLOADS
            putExtra(EXTRA_NAV_DESTINATION, DEST_WATCH_OFFLINE)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_mediarr)
            .setColor(NOTIFICATION_ACCENT_COLOR)
            .setContentTitle(data.title)
            .setContentText(data.content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .setProgress(100, data.progressPct, data.indeterminate)

        if (!data.subText.isNullOrBlank()) {
            builder.setSubText(data.subText)
        }
        if (!data.expandedText.isNullOrBlank()) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(data.expandedText))
        }
        return builder.build()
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

    @Suppress("DEPRECATION")
    private fun acquireTransferLocks() {
        runCatching {
            if (wakeLock?.isHeld != true) {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)?.apply {
                    setReferenceCounted(false)
                    acquire(MAX_WAKE_LOCK_MS)
                }
            }
        }
        runCatching {
            if (wifiLock?.isHeld != true) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val lockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm?.createWifiLock(lockMode, WIFI_LOCK_TAG)?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        }
    }

    private fun releaseTransferLocks() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
        wifiLock = null
    }

    override fun onDestroy() {
        releaseTransferLocks()
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "mediarr_offline_downloads"
        const val NOTIFICATION_ID = 4201
        const val ACTION_OPEN_OFFLINE_DOWNLOADS = "com.mediarr.app.action.OPEN_OFFLINE_DOWNLOADS"
        const val EXTRA_NAV_DESTINATION = "mediarr_nav_destination"
        const val DEST_WATCH_OFFLINE = "watch_offline"
        private const val WAKE_LOCK_TAG = "mediarr:offline_download"
        private const val WIFI_LOCK_TAG = "mediarr:offline_wifi"
        private const val MAX_WAKE_LOCK_MS = 4L * 60L * 60L * 1000L
        private const val NOTIFICATION_ACCENT_COLOR = 0xFF6C5CE7.toInt()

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
