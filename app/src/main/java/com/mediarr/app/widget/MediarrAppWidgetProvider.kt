package com.mediarr.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.mediarr.app.MainActivity
import com.mediarr.app.MediarrApplication
import com.mediarr.app.R
import com.mediarr.app.core.model.ServiceStatus
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.formatSpeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MediarrAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val (statusText, detailText) = buildWidgetText(context)
                val launchIntent = Intent(context, MainActivity::class.java)
                val pi = PendingIntent.getActivity(
                    context,
                    0,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                for (widgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_mediarr_status).apply {
                        setTextViewText(R.id.widget_status_line, statusText)
                        setTextViewText(R.id.widget_detail_line, detailText)
                        setOnClickPendingIntent(R.id.widget_root, pi)
                    }
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun buildWidgetText(context: Context): Pair<String, String> {
        val app = context.applicationContext as? MediarrApplication
            ?: return "Mediarr" to "Tap to open"
        val container = app.container
        val config = runCatching { container.configRepository.configFlow.first() }.getOrNull()
            ?: return "Mediarr" to "Tap to configure"
        val enabled = config.enabledServices()
        if (enabled.isEmpty() || config.tailscaleHost.isBlank()) {
            return "Mediarr" to "Set Tailscale host in Settings"
        }
        val health = runCatching { container.healthChecker.checkAll(config) }.getOrDefault(emptyMap())
        val online = health.values.count { it.status == ServiceStatus.ONLINE }
        val statusLine = "$online / ${enabled.size} services online"

        val dlUrl = config.resolveBaseUrl(ServiceType.DOWNLOADER)
        val dlCfg = config.serviceConfig(ServiceType.DOWNLOADER)
        val detailLine = if (dlUrl != null && dlCfg.enabled) {
            val snap = runCatching { container.downloadApi.getSnapshot(dlUrl, dlCfg) }.getOrNull()
            val summary = (snap as? ApiResult.Success)?.data?.summary
            if (summary != null) {
                "↓ ${formatSpeed(summary.downloadSpeedBps)} • ↑ ${formatSpeed(summary.uploadSpeedBps)} • ${summary.activeCount} active"
            } else {
                config.activeProfileName
            }
        } else {
            config.activeProfileName
        }
        return statusLine to detailLine
    }

    companion object {
        fun requestUpdateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MediarrAppWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, MediarrAppWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
