package com.mediarr.app.ui.arr

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.ArrQueueItem
import com.mediarr.app.core.model.ArrRelease
import com.mediarr.app.core.model.BazarrHistoryItem
import com.mediarr.app.core.model.BazarrProviderUsage
import com.mediarr.app.core.model.BazarrProvidersOverview
import com.mediarr.app.core.model.BazarrTimeFrame
import com.mediarr.app.core.model.BazarrWantedEpisode
import com.mediarr.app.core.model.BazarrWantedMovie
import com.mediarr.app.core.model.ProwlarrHealthIssue
import com.mediarr.app.core.model.ProwlarrIndexer
import com.mediarr.app.core.model.ProwlarrSearchResult
import com.mediarr.app.core.model.RadarrMovie
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.core.model.SonarrCalendarEpisode
import com.mediarr.app.core.model.SonarrSeries
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.formatBytes
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.components.MetricPill
import com.mediarr.app.ui.components.ServiceNotConfiguredCard
import com.mediarr.app.ui.components.accentColor
import com.mediarr.app.ui.components.directionalTabTransition
import com.mediarr.app.ui.components.icon
import com.mediarr.app.ui.theme.ErrorRose
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.OutlineSubtle
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SecondaryCyan
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArrHubScreen(
    container: AppContainer,
    config: ServerConfig,
    selectedService: ServiceType,
    onSelectService: (ServiceType) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWebUi: (ServiceType) -> Unit,
) {
    val visibleArrServices = remember(config.services) {
        config.enabledArrServices()
    }
    val activeService = when {
        selectedService in visibleArrServices -> selectedService
        else -> visibleArrServices.firstOrNull()
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val hubScope = rememberCoroutineScope()
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var isPullRefreshing by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                title = {
                    Text(
                        if (activeService != null) {
                            stringResource(R.string.arr_hub_title, activeService.displayName)
                        } else {
                            stringResource(R.string.nav_arr)
                        }
                    )
                },
                actions = {
                    if (activeService != null && config.resolveBaseUrl(activeService) != null) {
                        IconButton(onClick = { onOpenWebUi(activeService) }) {
                            Icon(Icons.Rounded.Language, contentDescription = "Open Web UI")
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (activeService == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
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
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.arr_no_services_enabled),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Button(onClick = onOpenSettings) {
                            Text(stringResource(R.string.action_open_settings))
                        }
                    }
                }
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(visibleArrServices) { svc ->
                    FilterChip(
                        selected = activeService == svc,
                        onClick = { onSelectService(svc) },
                        leadingIcon = {
                            Icon(
                                imageVector = svc.icon(),
                                contentDescription = null,
                                tint = svc.accentColor(),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(svc.displayName) },
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = isPullRefreshing,
                onRefresh = {
                    isPullRefreshing = true
                    refreshTrigger++
                    hubScope.launch {
                        delay(650L)
                        isPullRefreshing = false
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                AnimatedContent(
                    targetState = activeService,
                    transitionSpec = {
                        val fromIdx = visibleArrServices.indexOf(initialState).coerceAtLeast(0)
                        val toIdx = visibleArrServices.indexOf(targetState).coerceAtLeast(0)
                        directionalTabTransition(forward = toIdx >= fromIdx)
                    },
                    label = "arrServiceSwitch",
                    modifier = Modifier.fillMaxSize(),
                ) { currentArr ->
                when (currentArr) {
                    ServiceType.SONARR -> SonarrPanel(
                        container = container,
                        config = config,
                        refreshKey = refreshTrigger,
                        snackbarHostState = snackbarHostState,
                        onOpenSettings = onOpenSettings,
                    )
                    ServiceType.RADARR -> RadarrPanel(
                        container = container,
                        config = config,
                        refreshKey = refreshTrigger,
                        snackbarHostState = snackbarHostState,
                        onOpenSettings = onOpenSettings,
                    )
                    ServiceType.BAZARR -> BazarrPanel(
                        container = container,
                        config = config,
                        refreshKey = refreshTrigger,
                        snackbarHostState = snackbarHostState,
                        onOpenSettings = onOpenSettings,
                    )
                    ServiceType.PROWLARR -> ProwlarrPanel(
                        container = container,
                        config = config,
                        refreshKey = refreshTrigger,
                        snackbarHostState = snackbarHostState,
                        onOpenSettings = onOpenSettings,
                    )
                    ServiceType.LINGARR -> LingarrPanel(
                        container = container,
                        config = config,
                        refreshKey = refreshTrigger,
                        snackbarHostState = snackbarHostState,
                        onOpenSettings = onOpenSettings,
                    )
                    else -> Unit
                }
            }
            }
        }
    }
}

// ==================== SONARR ====================

@Composable
private fun SonarrPanel(
    container: AppContainer,
    config: ServerConfig,
    refreshKey: Int,
    snackbarHostState: SnackbarHostState,
    onOpenSettings: () -> Unit,
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val baseUrl = config.resolveBaseUrl(ServiceType.SONARR)
    val svcConfig = config.serviceConfig(ServiceType.SONARR)

    if (baseUrl == null || !svcConfig.enabled) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            ServiceNotConfiguredCard(
                service = ServiceType.SONARR,
                reason = "Configure your Tailscale host and Sonarr API key in Settings.",
                onOpenSettings = onOpenSettings,
            )
        }
        return
    }

    val cache = container.uiCache
    var subTab by remember { mutableIntStateOf(0) } // 0=Series, 1=Queue, 2=Calendar
    var seriesList by remember { mutableStateOf(cache.sonarrSeries.orEmpty()) }
    var queue by remember { mutableStateOf(cache.sonarrQueue.orEmpty()) }
    var calendar by remember { mutableStateOf(cache.sonarrCalendar.orEmpty()) }
    var filterQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(cache.sonarrSeries == null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showLookupDialog by remember { mutableStateOf(false) }
    var lookupQuery by remember { mutableStateOf("") }
    var lookupResults by remember { mutableStateOf<List<SonarrSeries>>(emptyList()) }
    var selectedSeries by remember { mutableStateOf<SonarrSeries?>(null) }
    var seriesReleases by remember { mutableStateOf<List<ArrRelease>?>(null) }
    var isLoadingReleases by remember { mutableStateOf(false) }
    var deleteQueueTarget by remember { mutableStateOf<ArrQueueItem?>(null) }

    fun load() {
        val hasCached = when (subTab) {
            0 -> cache.sonarrSeries != null
            1 -> cache.sonarrQueue != null
            else -> cache.sonarrCalendar != null
        }
        if (!hasCached) isLoading = true
        scope.launch {
            errorMessage = null
            when (subTab) {
                0 -> when (val res = container.sonarrApi.getSeries(baseUrl, svcConfig)) {
                    is ApiResult.Success -> {
                        val sorted = res.data.sortedBy { it.title }
                        seriesList = sorted
                        cache.sonarrSeries = sorted
                        cache.persistAsync()
                    }
                    is ApiResult.Error -> errorMessage = res.message
                }
                1 -> when (val res = container.sonarrApi.getQueue(baseUrl, svcConfig)) {
                    is ApiResult.Success -> {
                        queue = res.data
                        cache.sonarrQueue = res.data
                    }
                    is ApiResult.Error -> errorMessage = res.message
                }
                else -> when (val res = container.sonarrApi.getCalendar(baseUrl, svcConfig)) {
                    is ApiResult.Success -> {
                        calendar = res.data
                        cache.sonarrCalendar = res.data
                    }
                    is ApiResult.Error -> errorMessage = res.message
                }
            }
            isLoading = false
        }
    }

    LaunchedEffect(baseUrl, svcConfig.apiKey, subTab, refreshKey) { load() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    label = { Text(stringResource(R.string.arr_series), maxLines = 1, softWrap = false) },
                )
                FilterChip(
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    label = { Text(stringResource(R.string.arr_queue), maxLines = 1, softWrap = false) },
                )
                FilterChip(
                    selected = subTab == 2,
                    onClick = { subTab = 2 },
                    label = { Text(stringResource(R.string.arr_calendar), maxLines = 1, softWrap = false) },
                )
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = {
                        scope.launch {
                            val r = container.sonarrApi.triggerRssSync(baseUrl, svcConfig)
                            snackbarHostState.showSnackbar(
                                if (r is ApiResult.Success) resources.getString(R.string.arr_rss_triggered, "Sonarr")
                                else (r as ApiResult.Error).message
                            )
                        }
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = "RSS Sync", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { showLookupDialog = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add series", modifier = Modifier.size(22.dp))
                }
            }
        }

        if (errorMessage != null) {
            item { ErrorBanner(message = errorMessage!!, onRetry = { load() }) }
        }

        if (subTab == 0) {
            item {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.arr_filter_shows, seriesList.size),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (isLoading && seriesList.isEmpty()) {
                item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            }
            val filtered = seriesList.filter { filterQuery.isBlank() || it.title.contains(filterQuery, ignoreCase = true) }
            items(filtered, key = { it.id }) { series ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            selectedSeries = series
                            seriesReleases = null
                            isLoadingReleases = false
                        },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MediarrAsyncImage(
                            model = series.resolvePosterUrl(baseUrl, svcConfig.apiKey),
                            contentDescription = series.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(52.dp)
                                .height(76.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1F2937)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(series.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val stats = series.statistics
                            val epSummary = if (stats != null) {
                                "${stats.episodeFileCount}/${stats.episodeCount} eps • ${formatBytes(stats.sizeOnDisk)}"
                            } else {
                                "${series.year} • ${series.status}"
                            }
                            Text(epSummary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            if (stats != null && stats.episodeCount > 0) {
                                LinearProgressIndicator(
                                    progress = { (stats.episodeFileCount.toFloat() / stats.episodeCount.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                    color = SecondaryCyan,
                                )
                            }
                        }
                        IconButton(onClick = {
                            scope.launch {
                                val r = container.sonarrApi.triggerSeriesSearch(baseUrl, svcConfig, series.id)
                                snackbarHostState.showSnackbar(
                                    if (r is ApiResult.Success) resources.getString(R.string.arr_search_started, series.title)
                                    else (r as ApiResult.Error).message
                                )
                            }
                        }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search missing episodes", tint = SecondaryCyan)
                        }
                    }
                }
            }
        } else if (subTab == 1) {
            if (isLoading && queue.isEmpty()) {
                item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            }
            if (!isLoading && queue.isEmpty()) {
                item { Text(stringResource(R.string.arr_sonarr_queue_empty), color = TextSecondary) }
            }
            items(queue, key = { it.id }) { q ->
                QueueItemCard(item = q, onDelete = { deleteQueueTarget = q })
            }
        } else {
            if (isLoading && calendar.isEmpty()) {
                item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            }
            if (!isLoading && calendar.isEmpty()) {
                item { Text(stringResource(R.string.arr_sonarr_calendar_empty), color = TextSecondary) }
            }
            items(calendar, key = { it.id }) { ep ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ep.series?.title ?: "Series #${ep.seriesId}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "S${ep.seasonNumber}E${ep.episodeNumber} • ${ep.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            ep.airDateUtc?.take(10)?.let { date ->
                                Text(stringResource(R.string.arr_airs_date, date), style = MaterialTheme.typography.labelSmall, color = SecondaryCyan)
                            }
                        }
                        if (ep.hasFile) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Downloaded", tint = SuccessGreen)
                        }
                    }
                }
            }
        }
    }

    if (showLookupDialog) {
        AlertDialog(
            onDismissRequest = { showLookupDialog = false },
            title = { Text(stringResource(R.string.arr_sonarr_add_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = lookupQuery,
                            onValueChange = { lookupQuery = it },
                            label = { Text(stringResource(R.string.arr_series_title_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = {
                            scope.launch {
                                val res = container.sonarrApi.lookupSeries(baseUrl, svcConfig, lookupQuery)
                                if (res is ApiResult.Success) lookupResults = res.data.take(6)
                            }
                        }) { Text(stringResource(R.string.action_find)) }
                    }
                    lookupResults.forEach { candidate ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${candidate.title} (${candidate.year})",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                scope.launch {
                                    val profiles = (container.sonarrApi.getQualityProfiles(baseUrl, svcConfig) as? ApiResult.Success)?.data.orEmpty()
                                    val roots = (container.sonarrApi.getRootFolders(baseUrl, svcConfig) as? ApiResult.Success)?.data.orEmpty()
                                    val profileId = profiles.firstOrNull()?.id ?: 1
                                    val rootPath = roots.firstOrNull()?.path
                                    if (rootPath == null) {
                                        snackbarHostState.showSnackbar("No root folder configured in Sonarr")
                                    } else {
                                        val addRes = container.sonarrApi.addSeries(baseUrl, svcConfig, candidate, profileId, rootPath)
                                        if (addRes is ApiResult.Success) {
                                            showLookupDialog = false
                                            snackbarHostState.showSnackbar("Added ${candidate.title} to Sonarr")
                                            load()
                                        } else {
                                            snackbarHostState.showSnackbar((addRes as ApiResult.Error).message)
                                        }
                                    }
                                }
                            }) { Text("Add") }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLookupDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    selectedSeries?.let { series ->
        val stats = series.statistics
        val subtitle = if (stats != null) {
            "${series.year} • ${stats.episodeFileCount}/${stats.episodeCount} eps • ${formatBytes(stats.sizeOnDisk)}"
        } else {
            "${series.year} • ${series.status}"
        }
        val grabbedMsg = stringResource(R.string.arr_release_grabbed)
        val searchStartedMsg = stringResource(R.string.arr_search_started, series.title)
        ArrMediaDetailDialog(
            title = series.title,
            subtitle = subtitle,
            path = series.path,
            overview = series.overview,
            monitored = series.monitored,
            releases = seriesReleases,
            isLoadingReleases = isLoadingReleases,
            onToggleMonitored = { nextMonitored ->
                scope.launch {
                    when (val r = container.sonarrApi.toggleMonitored(baseUrl, svcConfig, series.id, nextMonitored)) {
                        is ApiResult.Success -> {
                            selectedSeries = r.data
                            seriesList = seriesList.map { if (it.id == r.data.id) r.data else it }
                            cache.sonarrSeries = seriesList
                            cache.persistAsync()
                        }
                        is ApiResult.Error -> snackbarHostState.showSnackbar(r.message)
                    }
                }
            },
            onAutoSearch = {
                scope.launch {
                    val r = container.sonarrApi.triggerSeriesSearch(baseUrl, svcConfig, series.id)
                    snackbarHostState.showSnackbar(
                        if (r is ApiResult.Success) searchStartedMsg else (r as ApiResult.Error).message
                    )
                }
            },
            onInteractiveSearch = {
                scope.launch {
                    isLoadingReleases = true
                    when (val r = container.sonarrApi.getReleases(baseUrl, svcConfig, series.id)) {
                        is ApiResult.Success -> seriesReleases = r.data
                        is ApiResult.Error -> snackbarHostState.showSnackbar(r.message)
                    }
                    isLoadingReleases = false
                }
            },
            onGrabRelease = { rel ->
                scope.launch {
                    val r = container.sonarrApi.grabRelease(baseUrl, svcConfig, rel.guid, rel.indexerId)
                    snackbarHostState.showSnackbar(
                        if (r is ApiResult.Success) grabbedMsg else (r as ApiResult.Error).message
                    )
                }
            },
            onDismiss = { selectedSeries = null },
        )
    }

    deleteQueueTarget?.let { target ->
        val removedMsg = stringResource(R.string.arr_queue_removed)
        ArrQueueDeleteDialog(
            item = target,
            onConfirm = { blocklist ->
                deleteQueueTarget = null
                scope.launch {
                    val r = container.sonarrApi.deleteQueueItem(baseUrl, svcConfig, target.id, blocklist)
                    snackbarHostState.showSnackbar(
                        if (r is ApiResult.Success) removedMsg else (r as ApiResult.Error).message
                    )
                    load()
                }
            },
            onDismiss = { deleteQueueTarget = null },
        )
    }
}

// ==================== RADARR ====================

@Composable
private fun RadarrPanel(
    container: AppContainer,
    config: ServerConfig,
    refreshKey: Int,
    snackbarHostState: SnackbarHostState,
    onOpenSettings: () -> Unit,
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val baseUrl = config.resolveBaseUrl(ServiceType.RADARR)
    val svcConfig = config.serviceConfig(ServiceType.RADARR)

    if (baseUrl == null || !svcConfig.enabled) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            ServiceNotConfiguredCard(
                service = ServiceType.RADARR,
                reason = "Configure your Tailscale host and Radarr API key in Settings.",
                onOpenSettings = onOpenSettings,
            )
        }
        return
    }

    val cache = container.uiCache
    var subTab by remember { mutableIntStateOf(0) } // 0=Movies, 1=Missing, 2=Queue
    var movies by remember { mutableStateOf(cache.radarrMovies.orEmpty()) }
    var queue by remember { mutableStateOf(cache.radarrQueue.orEmpty()) }
    var filterQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(cache.radarrMovies == null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showLookupDialog by remember { mutableStateOf(false) }
    var lookupQuery by remember { mutableStateOf("") }
    var lookupResults by remember { mutableStateOf<List<RadarrMovie>>(emptyList()) }
    var selectedMovie by remember { mutableStateOf<RadarrMovie?>(null) }
    var movieReleases by remember { mutableStateOf<List<ArrRelease>?>(null) }
    var isLoadingReleases by remember { mutableStateOf(false) }
    var deleteQueueTarget by remember { mutableStateOf<ArrQueueItem?>(null) }

    fun load() {
        val hasCached = if (subTab == 2) cache.radarrQueue != null else cache.radarrMovies != null
        if (!hasCached) isLoading = true
        scope.launch {
            errorMessage = null
            if (subTab == 2) {
                when (val res = container.radarrApi.getQueue(baseUrl, svcConfig)) {
                    is ApiResult.Success -> {
                        queue = res.data
                        cache.radarrQueue = res.data
                    }
                    is ApiResult.Error -> errorMessage = res.message
                }
            } else {
                when (val res = container.radarrApi.getMovies(baseUrl, svcConfig)) {
                    is ApiResult.Success -> {
                        val sorted = res.data.sortedBy { it.title }
                        movies = sorted
                        cache.radarrMovies = sorted
                        cache.persistAsync()
                    }
                    is ApiResult.Error -> errorMessage = res.message
                }
            }
            isLoading = false
        }
    }

    LaunchedEffect(baseUrl, svcConfig.apiKey, subTab, refreshKey) { load() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    label = { Text(stringResource(R.string.arr_all), maxLines = 1, softWrap = false) },
                )
                FilterChip(
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    label = { Text(stringResource(R.string.arr_missing), maxLines = 1, softWrap = false) },
                )
                FilterChip(
                    selected = subTab == 2,
                    onClick = { subTab = 2 },
                    label = { Text(stringResource(R.string.arr_queue), maxLines = 1, softWrap = false) },
                )
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = {
                        scope.launch {
                            val r = container.radarrApi.triggerRssSync(baseUrl, svcConfig)
                            snackbarHostState.showSnackbar(
                                if (r is ApiResult.Success) resources.getString(R.string.arr_rss_triggered, "Radarr")
                                else (r as ApiResult.Error).message
                            )
                        }
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = "RSS Sync", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { showLookupDialog = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add movie", modifier = Modifier.size(22.dp))
                }
            }
        }

        if (errorMessage != null) {
            item { ErrorBanner(message = errorMessage!!, onRetry = { load() }) }
        }

        if (subTab == 2) {
            if (!isLoading && queue.isEmpty()) {
                item { Text(stringResource(R.string.arr_radarr_queue_empty), color = TextSecondary) }
            }
            items(queue, key = { it.id }) { q ->
                QueueItemCard(item = q, onDelete = { deleteQueueTarget = q })
            }
        } else {
            item {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.arr_filter_movies, movies.size),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (isLoading && movies.isEmpty()) {
                item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            }
            val displayed = movies.filter { movie ->
                (subTab == 0 || !movie.hasFile) &&
                    (filterQuery.isBlank() || movie.title.contains(filterQuery, ignoreCase = true))
            }
            items(displayed, key = { it.id }) { movie ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            selectedMovie = movie
                            movieReleases = null
                            isLoadingReleases = false
                        },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MediarrAsyncImage(
                            model = movie.resolvePosterUrl(baseUrl, svcConfig.apiKey),
                            contentDescription = movie.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(52.dp)
                                .height(76.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1F2937)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(movie.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${movie.year} • ${if (movie.hasFile) formatBytes(movie.sizeOnDisk) else stringResource(R.string.arr_missing)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (movie.hasFile) SuccessGreen else WarningAmber,
                            )
                        }
                        IconButton(onClick = {
                            scope.launch {
                                val r = container.radarrApi.triggerMovieSearch(baseUrl, svcConfig, movie.id)
                                snackbarHostState.showSnackbar(
                                    if (r is ApiResult.Success) resources.getString(R.string.arr_search_started, movie.title)
                                    else (r as ApiResult.Error).message
                                )
                            }
                        }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search movie", tint = WarningAmber)
                        }
                    }
                }
            }
        }
    }

    if (showLookupDialog) {
        AlertDialog(
            onDismissRequest = { showLookupDialog = false },
            title = { Text(stringResource(R.string.arr_radarr_add_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = lookupQuery,
                            onValueChange = { lookupQuery = it },
                            label = { Text(stringResource(R.string.arr_movie_title_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = {
                            scope.launch {
                                val res = container.radarrApi.lookupMovies(baseUrl, svcConfig, lookupQuery)
                                if (res is ApiResult.Success) lookupResults = res.data.take(6)
                            }
                        }) { Text(stringResource(R.string.action_find)) }
                    }
                    lookupResults.forEach { candidate ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${candidate.title} (${candidate.year})",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                scope.launch {
                                    val profiles = (container.radarrApi.getQualityProfiles(baseUrl, svcConfig) as? ApiResult.Success)?.data.orEmpty()
                                    val roots = (container.radarrApi.getRootFolders(baseUrl, svcConfig) as? ApiResult.Success)?.data.orEmpty()
                                    val profileId = profiles.firstOrNull()?.id ?: 1
                                    val rootPath = roots.firstOrNull()?.path
                                    if (rootPath == null) {
                                        snackbarHostState.showSnackbar("No root folder configured in Radarr")
                                    } else {
                                        val addRes = container.radarrApi.addMovie(baseUrl, svcConfig, candidate, profileId, rootPath)
                                        if (addRes is ApiResult.Success) {
                                            showLookupDialog = false
                                            snackbarHostState.showSnackbar("Added ${candidate.title} to Radarr")
                                            load()
                                        } else {
                                            snackbarHostState.showSnackbar((addRes as ApiResult.Error).message)
                                        }
                                    }
                                }
                            }) { Text("Add") }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLookupDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    selectedMovie?.let { movie ->
        val fileLabel = if (movie.hasFile) formatBytes(movie.sizeOnDisk) else stringResource(R.string.arr_missing)
        val subtitle = "${movie.year} • ${movie.status} • $fileLabel"
        val grabbedMsg = stringResource(R.string.arr_release_grabbed)
        val searchStartedMsg = stringResource(R.string.arr_search_started, movie.title)
        ArrMediaDetailDialog(
            title = movie.title,
            subtitle = subtitle,
            path = null,
            overview = movie.overview,
            monitored = movie.monitored,
            releases = movieReleases,
            isLoadingReleases = isLoadingReleases,
            onToggleMonitored = { nextMonitored ->
                scope.launch {
                    when (val r = container.radarrApi.toggleMonitored(baseUrl, svcConfig, movie.id, nextMonitored)) {
                        is ApiResult.Success -> {
                            selectedMovie = r.data
                            movies = movies.map { if (it.id == r.data.id) r.data else it }
                            cache.radarrMovies = movies
                            cache.persistAsync()
                        }
                        is ApiResult.Error -> snackbarHostState.showSnackbar(r.message)
                    }
                }
            },
            onAutoSearch = {
                scope.launch {
                    val r = container.radarrApi.triggerMovieSearch(baseUrl, svcConfig, movie.id)
                    snackbarHostState.showSnackbar(
                        if (r is ApiResult.Success) searchStartedMsg else (r as ApiResult.Error).message
                    )
                }
            },
            onInteractiveSearch = {
                scope.launch {
                    isLoadingReleases = true
                    when (val r = container.radarrApi.getReleases(baseUrl, svcConfig, movie.id)) {
                        is ApiResult.Success -> movieReleases = r.data
                        is ApiResult.Error -> snackbarHostState.showSnackbar(r.message)
                    }
                    isLoadingReleases = false
                }
            },
            onGrabRelease = { rel ->
                scope.launch {
                    val r = container.radarrApi.grabRelease(baseUrl, svcConfig, rel.guid, rel.indexerId)
                    snackbarHostState.showSnackbar(
                        if (r is ApiResult.Success) grabbedMsg else (r as ApiResult.Error).message
                    )
                }
            },
            onDismiss = { selectedMovie = null },
        )
    }

    deleteQueueTarget?.let { target ->
        val removedMsg = stringResource(R.string.arr_queue_removed)
        ArrQueueDeleteDialog(
            item = target,
            onConfirm = { blocklist ->
                deleteQueueTarget = null
                scope.launch {
                    val r = container.radarrApi.deleteQueueItem(baseUrl, svcConfig, target.id, blocklist)
                    snackbarHostState.showSnackbar(
                        if (r is ApiResult.Success) removedMsg else (r as ApiResult.Error).message
                    )
                    load()
                }
            },
            onDismiss = { deleteQueueTarget = null },
        )
    }
}

// ==================== BAZARR ====================

@Composable
private fun BazarrPanel(
    container: AppContainer,
    config: ServerConfig,
    refreshKey: Int,
    snackbarHostState: SnackbarHostState,
    onOpenSettings: () -> Unit,
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val baseUrl = config.resolveBaseUrl(ServiceType.BAZARR)
    val svcConfig = config.serviceConfig(ServiceType.BAZARR)

    if (baseUrl == null || !svcConfig.enabled) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            ServiceNotConfiguredCard(
                service = ServiceType.BAZARR,
                reason = "Configure your Tailscale host and Bazarr API key in Settings.",
                onOpenSettings = onOpenSettings,
            )
        }
        return
    }

    val cache = container.uiCache
    var subTab by remember { mutableIntStateOf(0) } // 0=Wanted Movies, 1=Wanted Episodes, 2=Providers, 3=History
    var wantedMovies by remember { mutableStateOf(cache.bazarrWantedMovies.orEmpty()) }
    var wantedEpisodes by remember { mutableStateOf(cache.bazarrWantedEpisodes.orEmpty()) }
    var selectedTimeFrame by remember { mutableStateOf(BazarrTimeFrame.MONTH) }
    var providersOverview by remember { mutableStateOf(cache.bazarrProvidersByFrame[BazarrTimeFrame.MONTH.apiValue]) }
    var history by remember { mutableStateOf(cache.bazarrHistory.orEmpty()) }
    var isLoading by remember { mutableStateOf(cache.bazarrWantedMovies == null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun load() {
        val hasCached = when (subTab) {
            0 -> cache.bazarrWantedMovies != null
            1 -> cache.bazarrWantedEpisodes != null
            2 -> cache.bazarrProvidersByFrame[selectedTimeFrame.apiValue] != null
            else -> cache.bazarrHistory != null
        }
        if (subTab == 2) {
            providersOverview = cache.bazarrProvidersByFrame[selectedTimeFrame.apiValue]
        }
        if (!hasCached) isLoading = true
        scope.launch {
            errorMessage = null
            when (subTab) {
                0 -> when (val res = container.bazarrApi.getWantedMovies(baseUrl, svcConfig)) {
                    is ApiResult.Success -> {
                        wantedMovies = res.data
                        cache.bazarrWantedMovies = res.data
                        cache.persistAsync()
                    }
                    is ApiResult.Error -> errorMessage = res.message
                }
                1 -> when (val res = container.bazarrApi.getWantedEpisodes(baseUrl, svcConfig)) {
                    is ApiResult.Success -> {
                        wantedEpisodes = res.data
                        cache.bazarrWantedEpisodes = res.data
                        cache.persistAsync()
                    }
                    is ApiResult.Error -> errorMessage = res.message
                }
                2 -> when (val res = container.bazarrApi.getProvidersWithUsage(baseUrl, svcConfig, selectedTimeFrame)) {
                    is ApiResult.Success -> {
                        providersOverview = res.data
                        cache.bazarrProvidersByFrame[selectedTimeFrame.apiValue] = res.data
                    }
                    is ApiResult.Error -> errorMessage = res.message
                }
                else -> {
                    val m = container.bazarrApi.getMovieHistory(baseUrl, svcConfig)
                    val e = container.bazarrApi.getEpisodeHistory(baseUrl, svcConfig)
                    if (m is ApiResult.Error && e is ApiResult.Error) {
                        errorMessage = m.message
                    } else {
                        val combined = (m as? ApiResult.Success)?.data.orEmpty() +
                            (e as? ApiResult.Success)?.data.orEmpty()
                        history = combined
                        cache.bazarrHistory = combined
                    }
                }
            }
            isLoading = false
        }
    }

    LaunchedEffect(baseUrl, svcConfig.apiKey, subTab, selectedTimeFrame, refreshKey) { load() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item {
                    FilterChip(selected = subTab == 0, onClick = { subTab = 0 }, label = { Text(stringResource(R.string.arr_movies)) })
                }
                item {
                    FilterChip(selected = subTab == 1, onClick = { subTab = 1 }, label = { Text(stringResource(R.string.arr_episodes)) })
                }
                item {
                    val throttled = providersOverview?.throttledCount ?: 0
                    val baseLabel = stringResource(R.string.arr_providers)
                    val label = if (throttled > 0) "$baseLabel ($throttled!)" else baseLabel
                    FilterChip(selected = subTab == 2, onClick = { subTab = 2 }, label = { Text(label) })
                }
                item {
                    FilterChip(selected = subTab == 3, onClick = { subTab = 3 }, label = { Text(stringResource(R.string.arr_history)) })
                }
                if (subTab == 0 || subTab == 1) {
                    item {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val r = container.bazarrApi.runWantedSearchTask(baseUrl, svcConfig, forMovies = subTab == 0)
                                    snackbarHostState.showSnackbar(
                                        if (r is ApiResult.Success) resources.getString(R.string.arr_bazarr_wanted_started)
                                        else (r as ApiResult.Error).message
                                    )
                                }
                            },
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text(stringResource(R.string.arr_search_all), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        if (errorMessage != null) {
            item { ErrorBanner(message = errorMessage!!, onRetry = { load() }) }
        }

        if (isLoading) {
            item { Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        }

        when (subTab) {
            0 -> {
                if (!isLoading && wantedMovies.isEmpty()) {
                    item { Text(stringResource(R.string.arr_bazarr_no_missing_movies), color = SuccessGreen) }
                }
                items(wantedMovies, key = { it.radarrId }) { movie ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(movie.title, style = MaterialTheme.typography.titleMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(movie.missingSubtitles) { lang ->
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val r = container.bazarrApi.searchMovieSubtitle(
                                                    baseUrl, svcConfig, movie.radarrId, lang.code2, lang.hi, lang.forced
                                                )
                                                snackbarHostState.showSnackbar(
                                                    if (r is ApiResult.Success) "Searched ${lang.name} subtitle for ${movie.title}"
                                                    else (r as ApiResult.Error).message
                                                )
                                            }
                                        },
                                        modifier = Modifier.height(32.dp),
                                    ) {
                                        Icon(Icons.Rounded.Subtitles, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = lang.name.ifBlank { lang.code2.uppercase() },
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (!isLoading && wantedEpisodes.isEmpty()) {
                    item { Text(stringResource(R.string.arr_bazarr_no_missing_episodes), color = SuccessGreen) }
                }
                items(wantedEpisodes, key = { it.sonarrEpisodeId }) { ep ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(ep.seriesTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${ep.episodeNumber} • ${ep.episodeTitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ep.missingSubtitles) { lang ->
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val r = container.bazarrApi.searchEpisodeSubtitle(
                                                    baseUrl, svcConfig, ep.sonarrSeriesId, ep.sonarrEpisodeId, lang.code2, lang.hi, lang.forced
                                                )
                                                snackbarHostState.showSnackbar(
                                                    if (r is ApiResult.Success) "Searched ${lang.name} subtitle"
                                                    else (r as ApiResult.Error).message
                                                )
                                            }
                                        },
                                        modifier = Modifier.height(32.dp),
                                    ) {
                                        Icon(Icons.Rounded.Subtitles, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = lang.name.ifBlank { lang.code2.uppercase() },
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BazarrTimeFrame.entries.forEach { tf ->
                            FilterChip(
                                selected = selectedTimeFrame == tf,
                                onClick = { selectedTimeFrame = tf },
                                label = { Text(tf.label) },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val r = container.bazarrApi.resetProviders(baseUrl, svcConfig)
                                    snackbarHostState.showSnackbar(
                                        if (r is ApiResult.Success) resources.getString(R.string.arr_bazarr_providers_reset)
                                        else (r as ApiResult.Error).message
                                    )
                                    load()
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.arr_reset),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                providersOverview?.let { overview ->
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MetricPill(
                                label = stringResource(R.string.arr_healthy),
                                value = "${overview.healthyCount}/${overview.providers.size}",
                                accent = if (overview.throttledCount == 0) SuccessGreen else WarningAmber,
                                modifier = Modifier.weight(0.85f).fillMaxHeight(),
                            )
                            MetricPill(
                                label = stringResource(R.string.arr_downloads_timeframe, selectedTimeFrame.label),
                                value = "${overview.totalDownloads}",
                                accent = PrimaryViolet,
                                modifier = Modifier.weight(1.25f).fillMaxHeight(),
                            )
                            MetricPill(
                                label = stringResource(R.string.arr_mov_ep),
                                value = "${overview.totalMovies} / ${overview.totalEpisodes}",
                                accent = SecondaryCyan,
                                modifier = Modifier.weight(0.9f).fillMaxHeight(),
                            )
                        }
                    }

                    if (!isLoading && overview.providers.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.arr_bazarr_no_providers),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }

                    val maxProviderCount = overview.providers.maxOfOrNull { it.totalDownloads }?.coerceAtLeast(1) ?: 1
                    items(overview.providers, key = { it.provider.name }) { usage ->
                        BazarrProviderCard(
                            usage = usage,
                            totalInPeriod = overview.totalDownloads,
                            maxProviderCount = maxProviderCount,
                            timeFrameLabel = selectedTimeFrame.label,
                        )
                    }
                }
            }
            else -> {
                if (!isLoading && history.isEmpty()) {
                    item { Text(stringResource(R.string.arr_bazarr_no_history), color = TextSecondary) }
                }
                items(history) { item ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(item.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(item.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            val meta = listOfNotNull(item.provider, item.score, item.timestamp).joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(meta, style = MaterialTheme.typography.labelSmall, color = PrimaryViolet)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== PROWLARR ====================

@Composable
private fun ProwlarrPanel(
    container: AppContainer,
    config: ServerConfig,
    refreshKey: Int,
    snackbarHostState: SnackbarHostState,
    onOpenSettings: () -> Unit,
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val baseUrl = config.resolveBaseUrl(ServiceType.PROWLARR)
    val svcConfig = config.serviceConfig(ServiceType.PROWLARR)

    if (baseUrl == null || !svcConfig.enabled) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            ServiceNotConfiguredCard(
                service = ServiceType.PROWLARR,
                reason = "Configure your Tailscale host and Prowlarr API key in Settings.",
                onOpenSettings = onOpenSettings,
            )
        }
        return
    }

    val cache = container.uiCache
    var subTab by remember { mutableIntStateOf(0) } // 0=Indexers, 1=Search
    var indexers by remember { mutableStateOf(cache.prowlarrIndexers.orEmpty()) }
    var healthIssues by remember { mutableStateOf(cache.prowlarrHealth) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<ProwlarrSearchResult>>(emptyList()) }
    var isLoading by remember { mutableStateOf(cache.prowlarrIndexers == null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadIndexers() {
        if (cache.prowlarrIndexers == null) isLoading = true
        scope.launch {
            errorMessage = null
            when (val idx = container.prowlarrApi.getIndexers(baseUrl, svcConfig)) {
                is ApiResult.Success -> {
                    val sorted = idx.data.sortedBy { it.priority }
                    indexers = sorted
                    cache.prowlarrIndexers = sorted
                    cache.persistAsync()
                }
                is ApiResult.Error -> errorMessage = idx.message
            }
            val health = container.prowlarrApi.getHealth(baseUrl, svcConfig)
            if (health is ApiResult.Success) {
                healthIssues = health.data
                cache.prowlarrHealth = health.data
            }
            isLoading = false
        }
    }

    fun runSearch() {
        if (searchQuery.isBlank()) return
        scope.launch {
            isLoading = true
            errorMessage = null
            when (val res = container.prowlarrApi.search(baseUrl, svcConfig, searchQuery)) {
                is ApiResult.Success -> searchResults = res.data
                is ApiResult.Error -> errorMessage = res.message
            }
            isLoading = false
        }
    }

    LaunchedEffect(baseUrl, svcConfig.apiKey, refreshKey) { loadIndexers() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    label = { Text(stringResource(R.string.arr_indexers_count, indexers.size)) },
                )
                FilterChip(selected = subTab == 1, onClick = { subTab = 1 }, label = { Text(stringResource(R.string.action_search)) })
                Spacer(Modifier.weight(1f))
                if (subTab == 0) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val r = container.prowlarrApi.testAllIndexers(baseUrl, svcConfig)
                                snackbarHostState.showSnackbar(
                                    if (r is ApiResult.Success) resources.getString(R.string.arr_prowlarr_tested)
                                    else (r as ApiResult.Error).message
                                )
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.arr_test_all),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        if (errorMessage != null) {
            item { ErrorBanner(message = errorMessage!!, onRetry = { if (subTab == 0) loadIndexers() else runSearch() }) }
        }

        if (subTab == 0) {
            if (healthIssues.isNotEmpty()) {
                items(healthIssues) { issue ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = WarningAmber.copy(alpha = 0.14f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(issue.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            items(indexers, key = { it.id }) { idx ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(idx.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${idx.protocol.uppercase()} • ${idx.privacy} • Priority ${idx.priority}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = (if (idx.enable) SuccessGreen else ErrorRose).copy(alpha = 0.15f),
                        ) {
                            Text(
                                text = if (idx.enable) stringResource(R.string.arr_enabled) else stringResource(R.string.arr_disabled),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (idx.enable) SuccessGreen else ErrorRose,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        } else {
            item {
                val keyboardController = LocalSoftwareKeyboardController.current
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.arr_prowlarr_search_placeholder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (searchQuery.isNotBlank() && !isLoading) {
                                    keyboardController?.hide()
                                    runSearch()
                                }
                            },
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            keyboardController?.hide()
                            runSearch()
                        },
                        enabled = searchQuery.isNotBlank() && !isLoading,
                    ) {
                        Text(stringResource(R.string.action_search))
                    }
                }
            }
            if (isLoading) {
                item { Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            }
            itemsIndexed(searchResults, key = { idx, rel -> "${idx}_${rel.indexerId}_${rel.guid}" }) { _, rel ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(rel.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val seeds = rel.seeders?.let { " • S:$it" } ?: ""
                            Text(
                                text = "${rel.indexer} • ${formatBytes(rel.size)}$seeds • ${rel.age}d",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        IconButton(onClick = {
                            scope.launch {
                                val r = container.prowlarrApi.grabRelease(baseUrl, svcConfig, rel.guid, rel.indexerId)
                                snackbarHostState.showSnackbar(
                                    if (r is ApiResult.Success) resources.getString(R.string.arr_release_grabbed)
                                    else (r as ApiResult.Error).message
                                )
                            }
                        }) {
                            Icon(Icons.Rounded.Download, contentDescription = "Grab release", tint = SuccessGreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BazarrProviderCard(
    usage: BazarrProviderUsage,
    totalInPeriod: Int,
    maxProviderCount: Int,
    timeFrameLabel: String,
) {
    val provider = usage.provider
    val statusColor = when {
        provider.isGood -> SuccessGreen
        provider.status.contains("Limit", ignoreCase = true) ||
            provider.status.contains("TooMany", ignoreCase = true) ||
            provider.status.contains("Throttl", ignoreCase = true) -> WarningAmber
        else -> ErrorRose
    }
    val sharePct = if (totalInPeriod > 0) (usage.totalDownloads * 100) / totalInPeriod else 0
    val barFraction = (usage.totalDownloads.toFloat() / maxProviderCount.toFloat()).coerceIn(0f, 1f)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (provider.isGood) OutlineSubtle else statusColor.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = provider.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = if (provider.isGood) stringResource(R.string.arr_bazarr_good) else provider.status.ifBlank { "Unknown" },
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }

            if (provider.hasRetryWindow) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = stringResource(R.string.arr_bazarr_retry, provider.retry.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${usage.totalDownloads} subs ($timeFrameLabel) • ${usage.movieDownloads} mov / ${usage.episodeDownloads} ep",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Text(
                    text = "$sharePct%",
                    style = MaterialTheme.typography.labelSmall,
                    color = PrimaryViolet,
                )
            }

            LinearProgressIndicator(
                progress = { barFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (provider.isGood) PrimaryViolet else statusColor,
            )
        }
    }
}

@Composable
private fun QueueItemCard(
    item: ArrQueueItem,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_remove),
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = listOfNotNull(item.status, item.downloadClient).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Text(
                    text = "${(item.progress * 100).toInt()}% ${item.timeleft?.let { "• $it" }.orEmpty()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryCyan,
                )
            }
            LinearProgressIndicator(
                progress = { item.progress },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                color = PrimaryViolet,
            )
        }
    }
}
