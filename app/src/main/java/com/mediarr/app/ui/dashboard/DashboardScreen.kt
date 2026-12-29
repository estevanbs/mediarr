package com.mediarr.app.ui.dashboard

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.AppUpdateInfo
import com.mediarr.app.data.api.formatBytes
import com.mediarr.app.data.api.formatSpeed
import com.mediarr.app.data.offline.OfflineDownloadStatus
import com.mediarr.app.data.offline.OfflineMediaEntry
import com.mediarr.app.data.preferences.MEDIARR_GITHUB_URL
import com.mediarr.app.data.preferences.shouldShowGitHubStarPrompt
import com.mediarr.app.ui.adaptiveStackColumns
import com.mediarr.app.ui.components.CinematicCard
import com.mediarr.app.ui.components.CinematicProgressBar
import com.mediarr.app.ui.components.CinematicSearchField
import com.mediarr.app.ui.components.CompactTailscaleChip
import com.mediarr.app.ui.components.GlassIconButton
import com.mediarr.app.ui.components.GlassMetaChip
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.components.rememberPressScale
import com.mediarr.app.ui.components.SectionHeader
import com.mediarr.app.ui.components.StatusBadge
import com.mediarr.app.ui.components.TailscaleBanner
import com.mediarr.app.ui.components.accentColor
import com.mediarr.app.ui.components.icon
import com.mediarr.app.ui.theme.GlassDark
import com.mediarr.app.ui.theme.HairlineLight
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.PrimaryVioletSoft
import com.mediarr.app.ui.theme.SecondaryCyan
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import com.mediarr.app.ui.theme.tabularNums
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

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
    onOpenOfflineDownloads: () -> Unit = {},
    embedded: Boolean = false,
    onTailscaleStatusRefreshed: (TailscaleStatus) -> Unit = {},
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCompactHeight = isLandscape || configuration.screenHeightDp < 500
    val stackColumns = adaptiveStackColumns(configuration.screenWidthDp, isLandscape)
    val scope = rememberCoroutineScope()

    val cache = container.uiCache
    val starPromptState by container.starPromptTracker.state.collectAsState()
    val offlineMap by container.offlineDownloads.downloads.collectAsState()
    val downloadedOfflineEntries = remember(offlineMap) {
        offlineMap.values
            .filter { it.status == OfflineDownloadStatus.COMPLETED }
            .sortedByDescending { it.downloadedAtMs }
    }
    var tailscaleStatus by remember {
        mutableStateOf(cache.tailscaleStatus ?: container.tailscaleMonitor.checkStatus())
    }
    var healthMap by remember { mutableStateOf(cache.healthMap) }
    var resumeItems by remember { mutableStateOf(cache.dashboardResumeItems) }
    var nextUpItems by remember { mutableStateOf(cache.dashboardNextUpItems) }
    var latestItems by remember { mutableStateOf(cache.jellyfinItemsByKey["latest|"].orEmpty()) }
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
            onTailscaleStatusRefreshed(tsStatus)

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
                val latestDeferred = async {
                    if (jfUrl != null && canLoadJellyfin) {
                        (container.jellyfinApi.getLatestItems(jfUrl, jfCfg, jfCfg.userId, limit = 16) as? ApiResult.Success)?.data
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
                val nextLatest = latestDeferred.await()
                val nextCalendar = calendarDeferred.await()
                val nextTransfer = transferDeferred.await()
                val foundUpdate = updateDeferred.await()

                healthMap = nextHealth
                cache.healthMap = nextHealth
                if (nextResume != null) {
                    val filteredResume = cache.filterDeletedJellyfinItems(nextResume)
                    resumeItems = filteredResume
                    cache.dashboardResumeItems = filteredResume
                }
                if (nextUp != null) {
                    val filteredNextUp = cache.filterDeletedJellyfinItems(nextUp)
                    nextUpItems = filteredNextUp
                    cache.dashboardNextUpItems = filteredNextUp
                }
                if (nextLatest != null) {
                    val filteredLatest = cache.filterDeletedJellyfinItems(nextLatest)
                    latestItems = filteredLatest
                    cache.jellyfinItemsByKey["latest|"] = filteredLatest
                }
                if (nextResume != null || nextLatest != null) {
                    cache.persistAsync()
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

    val openTailscaleApp: () -> Unit = {
        container.tailscaleMonitor.buildOpenTailscaleIntent()?.let { intent ->
            runCatching { context.startActivity(intent) }
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = if (embedded) WindowInsets(0, 0, 0, 0) else WindowInsets(0, 0, 0, 0),
        topBar = {
            if (!embedded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianBg)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = if (isCompactHeight) 6.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_mediarr_logo),
                        contentDescription = null,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, HairlineLight, RoundedCornerShape(10.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            maxLines = 1,
                        )
                        if (tailscaleStatus.isVpnActive) {
                            CompactTailscaleChip(
                                status = tailscaleStatus,
                                tailscaleHost = config.tailscaleHost,
                                onClick = openTailscaleApp,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    val jfCfg = config.serviceConfig(ServiceType.JELLYFIN)
                    if (config.isConfigured(ServiceType.JELLYFIN) &&
                        (jfCfg.accessToken.isNotBlank() || jfCfg.apiKey.isNotBlank())
                    ) {
                        GlassIconButton(
                            icon = Icons.Rounded.SettingsRemote,
                            contentDescription = "Jellyfin Remote Control",
                            onClick = onOpenRemote,
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Server Settings",
                        onClick = onOpenSettings,
                    )
                }
            }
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                val jellyfinOffline = healthMap[ServiceType.JELLYFIN]?.status == ServiceStatus.UNREACHABLE
                val showOfflineShelf = shouldShowHomeOfflineShelf(
                    isTailscaleVpnActive = tailscaleStatus.isVpnActive,
                    isJellyfinOffline = jellyfinOffline,
                    downloadedCount = downloadedOfflineEntries.size,
                )
                if (!tailscaleStatus.isVpnActive) {
                    item {
                        TailscaleBanner(
                            status = tailscaleStatus,
                            tailscaleHost = config.tailscaleHost,
                            onOpenTailscale = openTailscaleApp,
                            onOpenOfflineDownloads = if (config.isServiceEnabled(ServiceType.JELLYFIN) || downloadedOfflineEntries.isNotEmpty()) {
                                onOpenOfflineDownloads
                            } else {
                                null
                            },
                        )
                    }
                }
                if (showOfflineShelf) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.tailscale_offline_videos_button),
                                actionLabel = stringResource(R.string.offline_tab_label, downloadedOfflineEntries.size),
                                onAction = onOpenOfflineDownloads,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(downloadedOfflineEntries, key = { "dash_offline_${it.itemId}" }) { entry ->
                                    DashboardOfflineCard(
                                        entry = entry,
                                        onOpenDetails = { onOpenJellyfinDetail(entry.itemId) },
                                        onPlay = {
                                            val playTitle = if (entry.subtitle.isNotBlank()) {
                                                "${entry.title} • ${entry.subtitle}"
                                            } else {
                                                entry.title
                                            }
                                            onPlayJellyfinItem(entry.itemId, playTitle)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                val updateInfo = availableUpdate
                if (updateInfo != null && !updateDismissed) {
                    item {
                        CinematicCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            containerColor = PrimaryViolet.copy(alpha = 0.14f),
                            borderColor = PrimaryViolet.copy(alpha = 0.36f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(PrimaryViolet.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.SystemUpdate,
                                        contentDescription = null,
                                        tint = PrimaryVioletSoft,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.update_available_title, updateInfo.tagName),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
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
                                    Text(stringResource(R.string.update_available_action), color = PrimaryVioletSoft)
                                }
                                IconButton(onClick = { updateDismissed = true }, modifier = Modifier.size(28.dp)) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_close),
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (canSearchJellyfin || canSearchJellyseerr) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CinematicSearchField(
                                value = unifiedQuery,
                                onValueChange = { unifiedQuery = it },
                                placeholder = stringResource(R.string.dashboard_search_placeholder),
                                onSearch = { scope.launch { runUnifiedSearch(unifiedQuery) } },
                                trailingAction = {
                                    if (isSearchingUnified) {
                                        CircularProgressIndicator(
                                            modifier = Modifier
                                                .padding(end = 10.dp)
                                                .size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = PrimaryViolet,
                                        )
                                    }
                                },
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

                if (config.isServiceEnabled(ServiceType.JELLYFIN) && resumeItems.isNotEmpty()) {
                    item {
                        val jfUrl = config.resolveBaseUrl(ServiceType.JELLYFIN).orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.dashboard_continue_watching),
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(resumeItems, key = { it.id }) { item ->
                                    CinematicContinueCard(
                                        item = item,
                                        imageUrl = container.jellyfinApi.buildPrimaryImageUrl(jfUrl, item.id, maxWidth = 480),
                                        onOpenDetails = { onOpenJellyfinDetail(item.id) },
                                        onPlay = {
                                            val playTitle = if (!item.seriesName.isNullOrBlank()) {
                                                "${item.seriesName} • S${item.parentIndexNumber ?: 0}E${item.indexNumber ?: 0} ${item.name}"
                                            } else {
                                                item.name
                                            }
                                            onPlayJellyfinItem(item.id, playTitle)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (config.isServiceEnabled(ServiceType.JELLYFIN) && nextUpItems.isNotEmpty()) {
                    item {
                        val jfUrl = config.resolveBaseUrl(ServiceType.JELLYFIN).orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.jellyfin_next_up),
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(nextUpItems, key = { "dash_nextup_${it.id}" }) { item ->
                                    CinematicContinueCard(
                                        item = item,
                                        imageUrl = container.jellyfinApi.buildPrimaryImageUrl(jfUrl, item.id, maxWidth = 480),
                                        onOpenDetails = { onOpenJellyfinDetail(item.id) },
                                        onPlay = {
                                            val playTitle = if (!item.seriesName.isNullOrBlank()) {
                                                "${item.seriesName} • S${item.parentIndexNumber ?: 0}E${item.indexNumber ?: 0} ${item.name}"
                                            } else {
                                                item.name
                                            }
                                            onPlayJellyfinItem(item.id, playTitle)
                                        },
                                        cardWidthDp = 204,
                                    )
                                }
                            }
                        }
                    }
                }

                if (config.isServiceEnabled(ServiceType.JELLYFIN) && latestItems.isNotEmpty()) {
                    item {
                        val jfUrl = config.resolveBaseUrl(ServiceType.JELLYFIN).orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.jellyfin_recently_added),
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(latestItems.take(16), key = { "dash_latest_${it.id}" }) { item ->
                                    DashboardLatestPosterCard(
                                        item = item,
                                        posterUrl = container.jellyfinApi.buildPrimaryImageUrl(jfUrl, item.id, maxWidth = 340),
                                        onClick = { onOpenJellyfinDetail(item.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (config.isServiceEnabled(ServiceType.DOWNLOADER) && transferSummary != null) {
                    item {
                        val summary = transferSummary!!
                        CinematicCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            accentGlow = if (summary.activeCount > 0) SuccessGreen else SecondaryCyan,
                            onClick = { onNavigateToService(ServiceType.DOWNLOADER) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = summary.clientName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.dashboard_active_total,
                                            summary.activeCount,
                                            summary.totalCount,
                                        ),
                                        style = MaterialTheme.typography.bodySmall.tabularNums(),
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SpeedBadgePill(
                                        icon = Icons.Rounded.Download,
                                        text = formatSpeed(summary.downloadSpeedBps),
                                        tint = SuccessGreen,
                                    )
                                    SpeedBadgePill(
                                        icon = Icons.Rounded.Upload,
                                        text = formatSpeed(summary.uploadSpeedBps),
                                        tint = SecondaryCyan,
                                    )
                                }
                            }
                        }
                    }
                }

                if (config.isServiceEnabled(ServiceType.SONARR) && upcomingEpisodes.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.dashboard_airing_week),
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

                val hasConfiguredService = config.enabledServices().any { config.isConfigured(it) }
                val showStarPrompt = shouldShowGitHubStarPrompt(
                    state = starPromptState,
                    nowMs = System.currentTimeMillis(),
                    hasConfiguredService = hasConfiguredService,
                    hasOfflineDownload = downloadedOfflineEntries.isNotEmpty(),
                )
                if (showStarPrompt) {
                    item(key = "github_star_prompt") {
                        GitHubStarPromptCard(
                            onStar = {
                                container.starPromptTracker.markDismissedOrStarred()
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(MEDIARR_GITHUB_URL)),
                                    )
                                }.getOrNull()
                            },
                            onDismiss = {
                                container.starPromptTracker.markDismissedOrStarred()
                            },
                        )
                    }
                }

                item {
                    SectionHeader(
                        title = stringResource(R.string.dashboard_server_stack),
                    )
                }

                val visibleServices = config.enabledServices()
                if (visibleServices.isEmpty()) {
                    item {
                        CinematicCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.dashboard_no_services_enabled),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                                Button(onClick = onOpenSettings, shape = RoundedCornerShape(14.dp)) {
                                    Text(stringResource(R.string.action_open_settings))
                                }
                            }
                        }
                    }
                }
                val serviceRows = visibleServices.chunked(stackColumns)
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
                        repeat(stackColumns - rowServices.size) {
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
private fun SpeedBadgePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.tabularNums(),
            color = tint,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun QuickTailscaleSetupCard(
    hostValue: String,
    onHostChange: (String) -> Unit,
    onApply: () -> Unit,
    onFullSettings: () -> Unit,
) {
    CinematicCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        accentGlow = PrimaryViolet,
        borderColor = PrimaryViolet.copy(alpha = 0.35f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.quick_setup_title),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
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
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onApply,
                    enabled = hostValue.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.quick_setup_save_host))
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SecondaryCyan.copy(alpha = 0.12f),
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
    CinematicCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        accentGlow = accent,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.30f), CircleShape),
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
                    color = TextPrimary,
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
                        style = MaterialTheme.typography.labelSmall.tabularNums(),
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

internal fun shouldShowHomeOfflineShelf(
    isTailscaleVpnActive: Boolean,
    isJellyfinOffline: Boolean,
    downloadedCount: Int,
): Boolean = downloadedCount > 0 && (!isTailscaleVpnActive || isJellyfinOffline)

@Composable
private fun DashboardOfflineCard(
    entry: OfflineMediaEntry,
    onOpenDetails: () -> Unit,
    onPlay: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val posterFile = remember(entry.localPosterPath) {
        entry.localPosterPath?.let { File(it) }?.takeIf { it.exists() }
    }
    Box(
        modifier = Modifier
            .width(228.dp)
            .height(134.dp)
            .clip(shape)
            .background(SurfaceElevated)
            .border(1.dp, SuccessGreen.copy(alpha = 0.35f), shape)
            .clickable(onClick = onOpenDetails),
    ) {
        MediarrAsyncImage(
            model = posterFile,
            contentDescription = entry.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.10f),
                            0.45f to Color.Black.copy(alpha = 0.32f),
                            1.0f to Color(0xEC090D16),
                        ),
                    ),
                ),
        )
        GlassMetaChip(
            text = formatBytes(entry.totalBytes),
            icon = Icons.Rounded.OfflinePin,
            tint = SuccessGreen,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        )
        val playInteraction = remember { MutableInteractionSource() }
        val playScale = rememberPressScale(playInteraction, pressedScale = 0.86f)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                }
                .size(38.dp)
                .clip(CircleShape)
                .background(GlassDark)
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                .clickable(
                    interactionSource = playInteraction,
                    indication = LocalIndication.current,
                    onClick = onPlay,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.jellyfin_play_now),
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.subtitle.isNotBlank()) {
                Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CinematicContinueCard(
    item: JellyfinItem,
    imageUrl: String,
    onOpenDetails: () -> Unit,
    onPlay: () -> Unit,
    cardWidthDp: Int = 228,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .width(cardWidthDp.dp)
            .height(134.dp)
            .clip(shape)
            .background(SurfaceElevated)
            .border(1.dp, HairlineLight, shape)
            .clickable(onClick = onOpenDetails),
    ) {
        MediarrAsyncImage(
            model = imageUrl,
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.08f),
                            0.45f to Color.Black.copy(alpha = 0.25f),
                            1.0f to Color(0xE8090D16),
                        ),
                    ),
                ),
        )
        val playInteraction = remember { MutableInteractionSource() }
        val playScale = rememberPressScale(playInteraction, pressedScale = 0.86f)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                }
                .size(38.dp)
                .clip(CircleShape)
                .background(GlassDark)
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                .clickable(
                    interactionSource = playInteraction,
                    indication = LocalIndication.current,
                    onClick = onPlay,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.jellyfin_play_now),
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.seriesName ?: item.name,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = if (item.seriesName != null) {
                "S${item.parentIndexNumber ?: 0}E${item.indexNumber ?: 0} • ${item.name}"
            } else {
                item.productionYear?.toString().orEmpty()
            }
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.playbackProgressFraction > 0f) {
                Spacer(Modifier.height(4.dp))
                CinematicProgressBar(
                    progress = item.playbackProgressFraction,
                    color = PrimaryViolet,
                    endColor = SecondaryCyan,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    height = 3.5.dp,
                )
            }
        }
    }
}

@Composable
private fun DashboardLatestPosterCard(
    item: JellyfinItem,
    posterUrl: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, pressedScale = 0.96f)
    Column(
        modifier = Modifier
            .width(114.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceElevated)
                .border(1.dp, HairlineLight, RoundedCornerShape(14.dp)),
        ) {
            MediarrAsyncImage(
                model = posterUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.userData?.played == true) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(GlassDark),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            item.communityRating?.let { rating ->
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(GlassDark)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = WarningAmber,
                        modifier = Modifier.size(10.dp),
                    )
                    Text(
                        text = "%.1f".format(rating),
                        style = MaterialTheme.typography.labelSmall.tabularNums(),
                        color = Color.White,
                    )
                }
            }
        }
        Text(
            text = item.name,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        item.productionYear?.let { year ->
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.labelSmall.tabularNums(),
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun GitHubStarPromptCard(
    onStar: () -> Unit,
    onDismiss: () -> Unit,
) {
    CinematicCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        accentGlow = WarningAmber,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(WarningAmber.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = WarningAmber,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.star_prompt_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.star_prompt_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onStar,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = WarningAmber,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_star_github))
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.star_prompt_dismiss),
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingEpisodeChipCard(
    episode: SonarrCalendarEpisode,
    onClick: () -> Unit,
) {
    CinematicCard(
        modifier = Modifier.width(204.dp),
        cornerRadius = 16.dp,
        accentGlow = SecondaryCyan,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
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
                    style = MaterialTheme.typography.labelSmall.tabularNums(),
                    color = SecondaryCyan,
                )
            }
            Text(
                text = episode.series?.title ?: episode.title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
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
    CinematicCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
                            .clip(RoundedCornerShape(12.dp))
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
                                .width(38.dp)
                                .height(54.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = TextPrimary,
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
                    color = PrimaryVioletSoft,
                )
                seerrMatches.forEach { res ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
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
                                .width(38.dp)
                                .height(54.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SurfaceElevated),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = res.displayTitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = TextPrimary,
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
