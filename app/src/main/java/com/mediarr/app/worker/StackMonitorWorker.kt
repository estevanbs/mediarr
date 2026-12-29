package com.mediarr.app.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mediarr.app.MainActivity
import com.mediarr.app.MediarrApplication
import com.mediarr.app.R
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.widget.MediarrAppWidgetProvider
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class StackMonitorWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MediarrApplication ?: return Result.success()
        val container = app.container
        val config = container.configRepository.configFlow.first()
        if (!config.enableNotifications) return Result.success()

        ensureChannel()
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // 1. Check Bazarr throttled providers
        val bazarrUrl = config.resolveBaseUrl(ServiceType.BAZARR)
        if (config.isConfigured(ServiceType.BAZARR) && bazarrUrl != null) {
            val svc = config.serviceConfig(ServiceType.BAZARR)
            val providers = (container.bazarrApi.getProviders(bazarrUrl, svc) as? ApiResult.Success)?.data.orEmpty()
            val throttled = providers.filter { !it.isGood }.map { it.name }.sorted()
            val sig = throttled.joinToString(",")
            val prevSig = prefs.getString("bazarr_throttled", "").orEmpty()
            if (throttled.isNotEmpty() && sig != prevSig) {
                postNotification(
                    id = 5101,
                    title = "Bazarr Provider Throttled",
                    body = throttled.joinToString(", "),
                )
            }
            prefs.edit().putString("bazarr_throttled", sig).apply()
        }

        // 2. Check Lingarr completed translations
        val lingarrUrl = config.resolveBaseUrl(ServiceType.LINGARR)
        if (config.isConfigured(ServiceType.LINGARR) && lingarrUrl != null) {
            val svc = config.serviceConfig(ServiceType.LINGARR)
            val reqs = (container.lingarrApi.getTranslationRequests(lingarrUrl, svc, pageNumber = 1) as? ApiResult.Success)
                ?.data?.items.orEmpty()
            val latestCompleted = reqs.firstOrNull { it.isCompleted }
            val lastId = prefs.getInt("lingarr_last_completed_id", -1)
            if (latestCompleted != null && latestCompleted.id > 0 && latestCompleted.id != lastId) {
                if (lastId != -1) {
                    postNotification(
                        id = 5102,
                        title = "Subtitle Translated (Lingarr)",
                        body = "${latestCompleted.title} (${latestCompleted.targetLanguage.uppercase()})",
                    )
                }
                prefs.edit().putInt("lingarr_last_completed_id", latestCompleted.id).apply()
            }
        }

        // 3. Check Jellyseerr newly completed/available requests
        val seerrUrl = config.resolveBaseUrl(ServiceType.JELLYSEERR)
        if (config.isConfigured(ServiceType.JELLYSEERR) && seerrUrl != null) {
            val svc = config.serviceConfig(ServiceType.JELLYSEERR)
            val reqs = (container.jellyseerrApi.getRequests(seerrUrl, svc, take = 10) as? ApiResult.Success)?.data.orEmpty()
            val latest = reqs.firstOrNull()
            val lastId = prefs.getInt("seerr_last_req_id", -1)
            if (latest != null && latest.id > 0 && latest.id != lastId) {
                if (lastId != -1) {
                    postNotification(
                        id = 5103,
                        title = "Jellyseerr Request Update",
                        body = "Request #${latest.id} • ${latest.statusLabel}",
                    )
                }
                prefs.edit().putInt("seerr_last_req_id", latest.id).apply()
            }
        }

        // 4. Refresh Home Screen Widget snapshot
        runCatching { MediarrAppWidgetProvider.requestUpdateAll(applicationContext) }
        return Result.success()
    }

    private fun postNotification(id: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            id,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_mediarr)
            .setColor(NOTIFICATION_ACCENT_COLOR)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, notif)
    }

    private fun ensureChannel() {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Stack Alerts",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Alerts for Bazarr providers, Lingarr translations, and Jellyseerr requests"
            }
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val WORK_NAME = "mediarr_stack_monitor"
        private const val CHANNEL_ID = "mediarr_stack_alerts"
        private const val PREFS_NAME = "mediarr_notif_state"
        private const val NOTIFICATION_ACCENT_COLOR = 0xFF6C5CE7.toInt()

        fun syncSchedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<StackMonitorWorker>(30, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
