package com.mediarr.app

import android.content.Context
import android.provider.Settings
import com.mediarr.app.core.crash.CrashReporter
import com.mediarr.app.core.network.HttpClientFactory
import com.mediarr.app.core.network.TailscaleMonitor
import com.mediarr.app.data.api.AppUpdateChecker
import com.mediarr.app.data.api.BazarrApiClient
import com.mediarr.app.data.api.DownloadClientApi
import com.mediarr.app.data.api.JellyfinApiClient
import com.mediarr.app.data.api.JellyseerrApiClient
import com.mediarr.app.data.api.LingarrApiClient
import com.mediarr.app.data.api.ProwlarrApiClient
import com.mediarr.app.data.api.RadarrApiClient
import com.mediarr.app.data.api.ServiceHealthChecker
import com.mediarr.app.data.api.SonarrApiClient
import com.mediarr.app.data.offline.OfflineDownloadManager
import com.mediarr.app.data.preferences.GitHubStarPromptTracker
import com.mediarr.app.data.preferences.ServerConfigRepository
import com.mediarr.app.ui.UiStateCache
import okhttp3.OkHttpClient
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val configRepository = ServerConfigRepository(appContext)
    val starPromptTracker = GitHubStarPromptTracker(appContext)
    val tailscaleMonitor = TailscaleMonitor(appContext)
    val uiCache = UiStateCache(appContext)
    val crashReporter = CrashReporter(appContext)

    private val trustSelfSigned = AtomicBoolean(false)
    private val clientRef = AtomicReference(HttpClientFactory.create(trustSelfSignedCerts = false))

    fun currentHttpClient(): OkHttpClient = clientRef.get()

    fun updateTlsPolicy(allowSelfSigned: Boolean) {
        if (trustSelfSigned.getAndSet(allowSelfSigned) != allowSelfSigned) {
            clientRef.set(HttpClientFactory.create(trustSelfSignedCerts = allowSelfSigned))
        }
    }

    private val deviceId: String = runCatching {
        Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
            ?.takeIf { it.isNotBlank() }
    }.getOrNull() ?: "mediarr-android"

    val jellyfinApi = JellyfinApiClient(::currentHttpClient, deviceId = deviceId)
    val offlineDownloads = OfflineDownloadManager(appContext, ::currentHttpClient, jellyfinApi)
    val jellyseerrApi = JellyseerrApiClient(::currentHttpClient)
    val sonarrApi = SonarrApiClient(::currentHttpClient)
    val radarrApi = RadarrApiClient(::currentHttpClient)
    val bazarrApi = BazarrApiClient(::currentHttpClient)
    val prowlarrApi = ProwlarrApiClient(::currentHttpClient)
    val lingarrApi = LingarrApiClient(::currentHttpClient)
    val downloadApi = DownloadClientApi(::currentHttpClient)
    val updateChecker = AppUpdateChecker(::currentHttpClient)

    val healthChecker = ServiceHealthChecker(
        jellyfinApi = jellyfinApi,
        jellyseerrApi = jellyseerrApi,
        sonarrApi = sonarrApi,
        radarrApi = radarrApi,
        bazarrApi = bazarrApi,
        prowlarrApi = prowlarrApi,
        lingarrApi = lingarrApi,
        downloadApi = downloadApi,
    )
}
