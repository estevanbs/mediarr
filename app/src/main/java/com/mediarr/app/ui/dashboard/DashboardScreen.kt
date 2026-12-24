package com.mediarr.app.ui.dashboard

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.BuildConfig
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyseerrMediaResult
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceHealth
import com.mediarr.app.core.model.ServiceStatus
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.core.model.SonarrCalendarEpisode
import com.mediarr.app.core.model.TailscaleStatus
import com.mediarr.app.core.model.TransferSummary
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.AppUpdateInfo
import com.mediarr.app.data.api.formatSpeed
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.components.SectionHeader
import com.mediarr.app.ui.components.StatusBadge
import com.mediarr.app.ui.components.TailscaleBanner
import com.mediarr.app.ui.components.accentColor
import com.mediarr.app.ui.components.icon
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.OutlineSubtle
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SecondaryCyan
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextSecondary
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    container: AppContainer,
    config: ServerConfig,
    onOpenSettings: () -> Unit,
    onNavigateToService: (ServiceType) -> Unit,
    onOpenWebUi: (ServiceType) -> Unit,
    onPlayJellyfinItem: (itemId: String, title: String) -> Unit,
    onOpenJellyfinDetail: (itemId: String) -> Unit,
    onOpenJellyseerrDetail: (mediaType: String, mediaId: Int) -> Unit,
    onOpenRemote: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cache = container.uiCache
    var tailscaleStatus by remember {
        mutableStateOf(cache.tailscaleStatus ?: container.tailscaleMonitor.checkStatus())
    }
    var healthMap by remember { mutableStateOf(cache.healthMap) }
    var resumeItems by remember { mutableStateOf(cache.dashboardResumeItems) }
    var nextUpItems by remember { mutableStateOf(cache.dashboardNextUpItems) }
    var upcomingEpisodes by remember { mutableStateOf(cache.dashboardUpcomingEpisodes) }
    var transferSummary by remember { mutableStateOf(cache.dashboardTransferSummary) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(cache.availableUpdate) }
    var updateDismissed by remember { mutableStateOf(false) }
    var isPullRefreshing by remember { mutableStateOf(false) }
    var quickHostInput by remember(config.tailscaleHost) { mutableStateOf(config.tailscaleHost) }
    var unifiedQuery by remember { mutableStateOf("") }
    var isSearchingUnified by remember { mutableStateOf(false) }
    var libraryMatches by remember { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var seerrMatches by remember { mutableStateOf<List<JellyseerrMediaResult>>(emptyList()) }

    val canSearchJellyfin = remember(config) {
        val jfCfg = config.serviceConfig(ServiceType.JELLYFIN)
        config.isConfigured(ServiceType.JELLYFIN) &&
            jfCfg.userId.isNotBlank() &&
            (jfCfg.accessToken.isNotBlank() || jfCfg.apiKey.isNotBlank())
    }
    val canSearchJellyseerr = remember(config) { config.isConfigured(ServiceType.JELLYSEERR) }

    suspend fun runUnifiedSearch(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.length < 2) {
            libraryMatches = emptyList()
            seerrMatches = emptyList()
            isSearchingUnified = false
            return
        }
        isSearchingUnified = true
        coroutineScope {
            val jfDeferred = async {
                if (canSearchJellyfin) {
                    val jfUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
                    val jfCfg = config.serviceConfig(ServiceType.JELLYFIN)
                    if (jfUrl != null) {
                        (container.jellyfinApi.getLibraryItems(jfUrl, jfCfg, jfCfg.userId, searchTerm = q, limit = 6) as? ApiResult.Success)
                            ?.data
                            ?.filter { it.type.equals("Movie", ignoreCase = true) || it.type.equals("Series", ignoreCase = true) }
                            .orEmpty()
                    } else {
                        emptyList()
                    }
                } else {
                    emptyList()
                }
            }
            val seerrDeferred = async {
                if (canSearchJellyseerr) {
                    val seerrUrl = config.resolveBaseUrl(ServiceType.JELLYSEERR)
                    val seerrCfg = config.serviceConfig(ServiceType.JELLYSEERR)
                    if (seerrUrl != null) {
                        (container.jellyseerrApi.search(seerrUrl, seerrCfg, q) as? ApiResult.Success)
                            ?.data
                            ?.results
                            ?.filter { it.mediaType == "movie" || it.mediaType == "tv" }
                            ?.take(6)
                            .orEmpty()
                    } else {
                        emptyList()
                    }
                } else {
                    emptyList()
                }
            }
            libraryMatches = jfDeferred.await()
            seerrMatches = seerrDeferred.await()
        }
        isSearchingUnified = false
    }

    LaunchedEffect(unifiedQuery, canSearchJellyfin, canSearchJellyseerr) {
        if (unifiedQuery.trim().length < 2) {
            libraryMatches = emptyList()
            seerrMatches = emptyList()
            isSearchingUnified = false
        } else {
            delay(400L)
            runUnifiedSearch(unifiedQuery)
        }
    }

    fun refreshAll(showCheckingBadges: Boolean = false, userPull: Boolean = false) {
        scope.launch {
            if (userPull) isPullRefreshing = true
            val tsStatus = container.tailscaleMonitor.checkStatus()
            tailscaleStatus = tsStatus
            cache.tailscaleStatus = tsStatus

            if (showCheckingBadges || healthMap.isEmpty()) {
                healthMap = config.enabledServices()
                    .associateWith { ServiceHealth(it, ServiceStatus.CHECKING) }
            }

            val jfUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
            val jfCfg = config.serviceConfig(ServiceType.JELLYFIN)
            val hasJfToken = jfCfg.accessToken.isNotBlank() || jfCfg.apiKey.isNotBlank()
            val canLoadJellyfin = jfCfg.enabled && jfCfg.userId.isNotBlank() && hasJfToken
            val dlUrl = config.resolveBaseUrl(ServiceType.DOWNLOADER)
            val dlCfg = config.serviceConfig(ServiceType.DOWNLOADER)
            val sonarrUrl = config.resolveBaseUrl(ServiceType.SONARR)
            val sonarrCfg = config.serviceConfig(ServiceType.SONARR)

            // Fetch health, Continue Watching, Next Up, Airing This Week, and transfer summary in parallel
            coroutineScope {
                val healthDeferred = async { container.healthChecker.checkAll(config) }
                val resumeDeferred = async {
                    if (jfUrl != null && canLoadJellyfin) {
                        (container.jellyfinApi.getResumeItems(jfUrl, jfCfg, jfCfg.userId, limit = 10) as? ApiResult.Success)?.data
                    } else {
                        emptyList()
                    }
                }
                val nextUpDeferred = async {
                    if (jfUrl != null && canLoadJellyfin) {
                        (container.jellyfinApi.getNextUpItems(jfUrl, jfCfg, jfCfg.userId, limit = 10) as? ApiResult.Success)?.data
                    } else {
                        emptyList()
                    }
                }
                val calendarDeferred = async {
                    if (sonarrUrl != null && sonarrCfg.enabled && sonarrCfg.apiKey.isNotBlank()) {
                        (container.sonarrApi.getCalendar(sonarrUrl, sonarrCfg, daysAhead = 7) as? ApiResult.Success)?.data
                    } else {
                        emptyList()
                    }
                }
                val transferDeferred = async {
                    if (dlUrl != null && dlCfg.enabled) {
                        (container.downloadApi.getSnapshot(dlUrl, dlCfg) as? ApiResult.Success)?.data?.summary
                    } else {
                        null
                    }
                }
                val updateDeferred = async {
                    if (!cache.updateChecked) {
                        cache.updateChecked = true
                        container.updateChecker.checkForUpdate(BuildConfig.VERSION_NAME)
                    } else {
                        cache.availableUpdate
                    }
                }

                val nextHealth = healthDeferred.await()
                val nextResume = resumeDeferred.await()
                val nextUp = nextUpDeferred.await()
                val nextCalendar = calendarDeferred.await()
                val nextTransfer = transferDeferred.await()
                val foundUpdate = updateDeferred.await()

                healthMap = nextHealth
                cache.healthMap = nextHealth
                if (nextResume != null) {
                    resumeItems = nextResume
                    cache.dashboardResumeItems = nextResume
                    cache.persistAsync()
                }
                if (nextUp != null) {
                    nextUpItems = nextUp
                    cache.dashboardNextUpItems = nextUp
                }
                if (nextCalendar != null) {
                    upcomingEpisodes = nextCalendar.take(10)
                    cache.dashboardUpcomingEpisodes = upcomingEpisodes
                }
                transferSummary = nextTransfer
                cache.dashboardTransferSummary = nextTransfer
                availableUpdate = foundUpdate
                cache.availableUpdate = foundUpdate
                if (canLoadJellyfin) {
                    container.offlineDownloads.syncPendingProgress(config)
                }
            }
            isPullRefreshing = false
        }
    }

    LaunchedEffect(config.tailscaleHost, config.useHttps, config.services) {
        refreshAll(showCheckingBadges = false)
    }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.ic_mediarr_logo),
                            contentDescription = null,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp)),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }
                    }
                },
                actions = {
                    val jfCfg = config.serviceConfig(ServiceType.JELLYFIN)
                    if (config.isConfigured(ServiceType.JELLYFIN) &&
                        (jfCfg.accessToken.isNotBlank() || jfCfg.apiKey.isNotBlank())
                    ) {
                        IconButton(onClick = onOpenRemote) {
                            Icon(Icons.Rounded.SettingsRemote, contentDescription = "Jellyfin Remote Control")
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Server Settings")
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isPullRefreshing,
            onRefresh = { refreshAll(showCheckingBadges = true, userPull = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    TailscaleBanner(
                        status = tailscaleStatus,
                        tailscaleHost = config.tailscaleHost,
                        onOpenTailscale = {
                            container.tailscaleMonitor.buildOpenTailscaleIntent()?.let { intent ->
                                runCatching { context.startActivity(intent) }
                            }
                        },
                    )
                }

                val updateInfo = availableUpdate
                if (updateInfo != null && !updateDismissed) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = PrimaryViolet.copy(alpha = 0.16f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, PrimaryViolet.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = PrimaryViolet)
                                Text(
                                    text = stringResource(R.string.update_available_title, updateInfo.tagName),
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        val targetUrl = updateInfo.apkDownloadUrl ?: updateInfo.releaseUrl
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                                        }
                                    },
                                ) {
                                    Text(stringResource(R.string.update_available_action))
                                }
                                IconButton(onClick = { updateDismissed = true }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                if (canSearchJellyfin || canSearchJellyseerr) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = unifiedQuery,
                                onValueChange = { unifiedQuery = it },
                                placeholder = { Text(stringResource(R.string.dashboard_search_placeholder)) },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (isSearchingUnified) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else if (unifiedQuery.isNotEmpty()) {
                                        IconButton(onClick = { unifiedQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                                        }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { scope.launch { runUnifiedSearch(unifiedQuery) } },
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            if (unifiedQuery.trim().length >= 2 && !isSearchingUnified) {
                                val jfBaseUrl = config.resolveBaseUrl(ServiceType.JELLYFIN).orEmpty()
                                UnifiedSearchResultsCard(
                                    libraryMatches = libraryMatches,
                                    seerrMatches = seerrMatches,
                                    jellyfinPosterUrl = { itemId ->
                                        container.jellyfinApi.buildPrimaryImageUrl(jfBaseUrl, itemId, 200)
                                    },
                                    onOpenLibraryItem = { id ->
                                        unifiedQuery = ""
                                        onOpenJellyfinDetail(id)
                                    },
                                    onOpenSeerrItem = { type, id ->
                                        unifiedQuery = ""
                                        onOpenJellyseerrDetail(type, id)
                                    },
                                )
                            }
                        }
                    }
                }

            if (config.tailscaleHost.isBlank()) {
                item {
                    QuickTailscaleSetupCard(
                        hostValue = quickHostInput,
                        onHostChange = { quickHostInput = it },
                        onApply = {
                            val trimmed = quickHostInput.trim()
                            if (trimmed.isNotEmpty()) {
                                scope.launch {
                                    container.configRepository.update { it.copy(tailscaleHost = trimmed) }
                                }
                            }
                        },
                        onFullSettings = onOpenSettings,
                    )
                }
            }

            if (config.isServiceEnabled(ServiceType.DOWNLOADER) && transferSummary != null) {
                item {
                    val summary = transferSummary!!
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onNavigateToService(ServiceType.DOWNLOADER) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.dashboard_client_activity, summary.clientName),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.dashboard_active_total,
                                        summary.activeCount,
                                        summary.totalCount,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = formatSpeed(summary.downloadSpeedBps),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SuccessGreen,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Upload,
                                        contentDescription = null,
                                        tint = SecondaryCyan,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = formatSpeed(summary.uploadSpeedBps),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SecondaryCyan,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (config.isServiceEnabled(ServiceType.JELLYFIN) && resumeItems.isNotEmpty()) {
                item {
                    val jfUrl = config.resolveBaseUrl(ServiceType.JELLYFIN).orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = stringResource(R.string.dashboard_continue_watching),
                            actionLabel = stringResource(R.string.dashboard_open_jellyfin),
                            onAction = { onNavigateToService(ServiceType.JELLYFIN) },
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(resumeItems, key = { it.id }) { item ->
                                ContinueWatchingCard(
                                    item = item,
                                    imageUrl = container.jellyfinApi.buildPrimaryImageUrl(jfUrl, item.id, maxWidth = 360),
                                    onClick = { onPlayJellyfinItem(item.id, item.name) },
                                )
                            }
                        }
                    }
                }
            }

            if (config.isServiceEnabled(ServiceType.JELLYFIN) && nextUpItems.isNotEmpty()) {
                item {
                    val jfUrl = config.resolveBaseUrl(ServiceType.JELLYFIN).orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = stringResource(R.string.jellyfin_next_up),
                            actionLabel = stringResource(R.string.dashboard_open_jellyfin),
                            onAction = { onNavigateToService(ServiceType.JELLYFIN) },
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(nextUpItems, key = { "dash_nextup_${it.id}" }) { item ->
                                ContinueWatchingCard(
                                    item = item,
                                    imageUrl = container.jellyfinApi.buildPrimaryImageUrl(jfUrl, item.id, maxWidth = 360),
                                    onClick = { onPlayJellyfinItem(item.id, item.name) },
                                )
                            }
                        }
                    }
                }
            }

            if (config.isServiceEnabled(ServiceType.SONARR) && upcomingEpisodes.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = stringResource(R.string.dashboard_airing_week),
                            actionLabel = ServiceType.SONARR.displayName,
                            onAction = { onNavigateToService(ServiceType.SONARR) },
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(upcomingEpisodes, key = { "cal_${it.id}" }) { ep ->
                                UpcomingEpisodeChipCard(
                                    episode = ep,
                                    onClick = { onNavigateToService(ServiceType.SONARR) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = stringResource(R.string.dashboard_server_stack),
                    actionLabel = stringResource(R.string.action_configure),
                    onAction = onOpenSettings,
                )
            }

            val visibleServices = config.enabledServices()
            if (visibleServices.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.dashboard_no_services_enabled),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Button(onClick = onOpenSettings) {
                                Text(stringResource(R.string.action_open_settings))
                            }
                        }
                    }
                }
            }
            val serviceRows = visibleServices.chunked(2)
            items(serviceRows) { rowServices ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (service in rowServices) {
                        val health = healthMap[service] ?: ServiceHealth(service)
                        ServiceDashboardCard(
                            service = service,
                            health = health,
                            resolvedUrl = config.resolveBaseUrl(service),
                            onClick = { onNavigateToService(service) },
                            onOpenWebUi = { onOpenWebUi(service) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowServices.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
        }
    }
}

@Composable
private fun QuickTailscaleSetupCard(
    hostValue: String,
    onHostChange: (String) -> Unit,
    onApply: () -> Unit,
    onFullSettings: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, PrimaryViolet.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.quick_setup_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.quick_setup_desc),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            OutlinedTextField(
                value = hostValue,
                onValueChange = onHostChange,
                singleLine = true,
                label = { Text(stringResource(R.string.tailscale_host_label)) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.tailscale_host_placeholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onApply,
                    enabled = hostValue.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.quick_setup_save_host))
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onFullSettings)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.quick_setup_api_keys),
                        style = MaterialTheme.typography.labelMedium,
                        color = SecondaryCyan,
                    )
                }
            }
        }
    }
}

@Composable
private fun ServiceDashboardCard(
    service: ServiceType,
    health: ServiceHealth,
    resolvedUrl: String?,
    onClick: () -> Unit,
    onOpenWebUi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = service.accentColor()
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = service.icon(),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp),
                    )
                }
                if (resolvedUrl != null) {
                    IconButton(
                        onClick = onOpenWebUi,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = "Open ${service.displayName} Web UI",
                            tint = TextSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = service.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = health.version
                        ?: resolvedUrl?.substringAfter("://")
                        ?: stringResource(R.string.dashboard_not_configured),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusBadge(status = health.status)
                if (health.latencyMs != null && health.status == ServiceStatus.ONLINE) {
                    Text(
                        text = "${health.latencyMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: JellyfinItem,
    imageUrl: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .width(180.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(Color(0xFF1F2937)),
            ) {
                MediarrAsyncImage(
                    model = imageUrl,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Resume",
                        tint = Color.White,
                    )
                }
                if (item.playbackProgressFraction > 0f) {
                    LinearProgressIndicator(
                        progress = { item.playbackProgressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter),
                        color = PrimaryViolet,
                        trackColor = Color.Black.copy(alpha = 0.45f),
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = item.seriesName ?: item.name,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = if (item.seriesName != null) {
                    "S${item.parentIndexNumber ?: 0}E${item.indexNumber ?: 0} • ${item.name}"
                } else {
                    item.productionYear?.toString().orEmpty()
                }
                Text(
                    text = subtitle.ifBlank { " " },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun UpcomingEpisodeChipCard(
    episode: SonarrCalendarEpisode,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .width(196.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = SecondaryCyan,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = episode.airDateUtc?.take(10).orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryCyan,
                )
            }
            Text(
                text = episode.series?.title ?: episode.title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "S${episode.seasonNumber}E${episode.episodeNumber} • ${episode.title}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun UnifiedSearchResultsCard(
    libraryMatches: List<JellyfinItem>,
    seerrMatches: List<JellyseerrMediaResult>,
    jellyfinPosterUrl: (String) -> String,
    onOpenLibraryItem: (String) -> Unit,
    onOpenSeerrItem: (String, Int) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (libraryMatches.isEmpty() && seerrMatches.isEmpty()) {
                Text(
                    text = stringResource(R.string.dashboard_search_no_results),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            if (libraryMatches.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.dashboard_search_in_library),
                    style = MaterialTheme.typography.labelLarge,
                    color = SuccessGreen,
                )
                libraryMatches.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenLibraryItem(item.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MediarrAsyncImage(
                            model = jellyfinPosterUrl(item.id),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(36.dp)
                                .height(52.dp)
                                .clip(RoundedCornerShape(6.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOfNotNull(item.productionYear?.toString(), item.type).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }
            if (seerrMatches.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.dashboard_search_on_jellyseerr),
                    style = MaterialTheme.typography.labelLarge,
                    color = PrimaryViolet,
                )
                seerrMatches.forEach { res ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenSeerrItem(res.mediaType, res.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MediarrAsyncImage(
                            model = res.tmdbPosterUrl,
                            contentDescription = res.displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(36.dp)
                                .height(52.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF1F2937)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = res.displayTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val typeLabel = if (res.mediaType == "tv") "TV" else "Movie"
                            val status = res.mediaInfo?.statusLabel
                            Text(
                                text = listOfNotNull(res.year, typeLabel, status).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}
