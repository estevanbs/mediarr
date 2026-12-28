package com.mediarr.app.ui.jellyseerr

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyseerrMediaDetail
import com.mediarr.app.core.model.JellyseerrMediaResult
import com.mediarr.app.core.model.JellyseerrRequest
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.ui.adaptiveCardColumns
import com.mediarr.app.ui.components.CinematicCard
import com.mediarr.app.ui.components.CinematicEmptyState
import com.mediarr.app.ui.components.CinematicSearchField
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.GlassIconButton
import com.mediarr.app.ui.components.GlassMetaChip
import com.mediarr.app.ui.components.MediaListSkeleton
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.components.SegmentedControlRow
import com.mediarr.app.ui.components.ServiceNotConfiguredCard
import com.mediarr.app.ui.components.TonalFilterPill
import com.mediarr.app.ui.components.directionalTabTransition
import com.mediarr.app.ui.components.heroObsidianScrim
import com.mediarr.app.ui.theme.ErrorRose
import com.mediarr.app.ui.theme.HairlineLight
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.PrimaryVioletSoft
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import java.util.Locale

private enum class DiscoverFeed(@StringRes val labelRes: Int) {
    TRENDING(R.string.seerr_trending),
    MOVIES(R.string.seerr_movies),
    TV(R.string.seerr_tv),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JellyseerrScreen(
    container: AppContainer,
    config: ServerConfig,
    onOpenSettings: () -> Unit,
    onOpenWebUi: () -> Unit,
    onOpenDetail: (mediaType: String, mediaId: Int) -> Unit,
    embedded: Boolean = false,
    externalSubTab: Int? = null,
) {
    val resources = LocalResources.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCompactHeight = isLandscape || configuration.screenHeightDp < 500
    val cardColumns = adaptiveCardColumns(configuration.screenWidthDp, isLandscape)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYSEERR)
    val svcConfig = config.serviceConfig(ServiceType.JELLYSEERR)

    val cache = container.uiCache
    var selectedTab by remember { mutableIntStateOf(if (embedded) (externalSubTab ?: 0) else 0) } // 0 = Discover, 1 = Requests
    LaunchedEffect(embedded, externalSubTab) {
        if (embedded && externalSubTab != null) {
            selectedTab = externalSubTab
        }
    }
    var selectedFeed by remember { mutableStateOf(DiscoverFeed.TRENDING) }
    var searchQuery by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }
    var resultsByKey by remember {
        mutableStateOf<Map<String, List<JellyseerrMediaResult>>>(cache.seerrResultsByKey.toMap())
    }
    var requests by remember { mutableStateOf<List<JellyseerrRequest>?>(cache.seerrRequests) }
    var requestDetailsByKey by remember { mutableStateOf<Map<String, JellyseerrMediaDetail>>(emptyMap()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isPullRefreshing by remember { mutableStateOf(false) }

    fun feedKey(feed: DiscoverFeed, query: String): String =
        if (query.isNotBlank()) "search|${query.trim()}" else feed.name

    var pendingRequestTarget by remember { mutableStateOf<JellyseerrMediaResult?>(null) }
    var pendingDeleteRequest by remember { mutableStateOf<Pair<JellyseerrRequest, String>?>(null) }

    fun loadDiscover(
        feed: DiscoverFeed = selectedFeed,
        query: String = activeQuery,
        userPull: Boolean = false,
    ) {
        if (baseUrl == null) {
            isPullRefreshing = false
            return
        }
        val key = feedKey(feed, query)
        scope.launch {
            if (userPull) isPullRefreshing = true
            errorMessage = null
            val res = when {
                query.isNotBlank() -> container.jellyseerrApi.search(baseUrl, svcConfig, query)
                feed == DiscoverFeed.TRENDING -> container.jellyseerrApi.getTrending(baseUrl, svcConfig)
                feed == DiscoverFeed.MOVIES -> container.jellyseerrApi.getPopularMovies(baseUrl, svcConfig)
                else -> container.jellyseerrApi.getPopularTv(baseUrl, svcConfig)
            }
            when (res) {
                is ApiResult.Success -> {
                    val filtered = res.data.results.filter {
                        it.mediaType == "movie" || it.mediaType == "tv" || it.title != null || it.name != null
                    }
                    cache.seerrResultsByKey[key] = filtered
                    resultsByKey = resultsByKey + (key to filtered)
                    cache.persistAsync()
                }
                is ApiResult.Error -> errorMessage = res.message
            }
            isPullRefreshing = false
        }
    }

    fun loadRequests(userPull: Boolean = false) {
        if (baseUrl == null) {
            isPullRefreshing = false
            return
        }
        scope.launch {
            if (userPull) isPullRefreshing = true
            errorMessage = null
            when (val res = container.jellyseerrApi.getRequests(baseUrl, svcConfig)) {
                is ApiResult.Success -> {
                    cache.seerrRequests = res.data
                    requests = res.data
                    cache.persistAsync()
                }
                is ApiResult.Error -> errorMessage = res.message
            }
            isPullRefreshing = false
        }
    }

    LaunchedEffect(baseUrl, svcConfig.apiKey) {
        if (baseUrl == null || !svcConfig.enabled) return@LaunchedEffect
        if (requests == null) {
            loadRequests()
        }
    }

    LaunchedEffect(baseUrl, svcConfig.apiKey, selectedTab, selectedFeed) {
        if (baseUrl == null || !svcConfig.enabled) return@LaunchedEffect
        if (selectedTab == 0) loadDiscover() else loadRequests()
    }

    // Hydrate request cards with real movie/show title, poster, and year from Jellyseerr
    LaunchedEffect(baseUrl, requests) {
        val url = baseUrl ?: return@LaunchedEffect
        val reqList = requests.orEmpty()
        reqList.forEach { req ->
            val tmdbId = req.media?.tmdbId ?: 0
            if (tmdbId > 0) {
                val mediaType = if (req.type.equals("tv", ignoreCase = true)) "tv" else "movie"
                val key = "${mediaType}_$tmdbId"
                if (key !in requestDetailsByKey) {
                    launch {
                        val res = container.jellyseerrApi.getMediaDetail(url, svcConfig, mediaType, tmdbId)
                        if (res is ApiResult.Success) {
                            requestDetailsByKey = requestDetailsByKey + (key to res.data)
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                    Text(
                        text = "Jellyseerr",
                        style = if (isCompactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        modifier = if (isCompactHeight) Modifier else Modifier.weight(1f),
                    )
                    if (isCompactHeight && baseUrl != null && svcConfig.enabled) {
                        Spacer(Modifier.weight(1f))
                        SegmentedControlRow(
                            labels = listOf(
                                stringResource(R.string.seerr_discover),
                                stringResource(R.string.seerr_requests_count, requests?.size ?: 0),
                            ),
                            selectedIndex = selectedTab,
                            onSelect = { selectedTab = it },
                            modifier = Modifier.widthIn(max = 310.dp),
                        )
                    }
                    if (baseUrl != null) {
                        GlassIconButton(
                            icon = Icons.Rounded.Language,
                            contentDescription = "Open Jellyseerr Web UI",
                            onClick = onOpenWebUi,
                            size = if (isCompactHeight) 36.dp else 40.dp,
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (baseUrl == null || !svcConfig.enabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                ServiceNotConfiguredCard(
                    service = ServiceType.JELLYSEERR,
                    reason = "Add your Tailscale server host and Jellyseerr API key (or local login) in Settings to browse & request titles.",
                    onOpenSettings = onOpenSettings,
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (!embedded && !isCompactHeight) {
                SegmentedControlRow(
                    labels = listOf(
                        stringResource(R.string.seerr_discover),
                        stringResource(R.string.seerr_requests_count, requests?.size ?: 0),
                    ),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            if (errorMessage != null) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    ErrorBanner(
                        message = errorMessage!!,
                        onRetry = { if (selectedTab == 0) loadDiscover() else loadRequests() },
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = isPullRefreshing,
                onRefresh = {
                    if (selectedTab == 0) loadDiscover(userPull = true) else loadRequests(userPull = true)
                },
                modifier = Modifier.weight(1f),
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { directionalTabTransition(forward = targetState > initialState) },
                    label = "jellyseerrMainTab",
                    modifier = Modifier.fillMaxSize(),
                ) { tab ->
                    if (tab == 0) {
                        val keyboardController = LocalSoftwareKeyboardController.current
                        fun submitDiscoverSearch() {
                            activeQuery = searchQuery.trim()
                            keyboardController?.hide()
                            loadDiscover(selectedFeed, activeQuery)
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (!isCompactHeight) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CinematicSearchField(
                                        value = searchQuery,
                                        onValueChange = { next ->
                                            searchQuery = next
                                            if (next.isBlank() && activeQuery.isNotBlank()) {
                                                activeQuery = ""
                                                loadDiscover(selectedFeed, "")
                                            }
                                        },
                                        placeholder = stringResource(R.string.seerr_search_placeholder),
                                        onSearch = ::submitDiscoverSearch,
                                        trailingAction = {
                                            TextButton(onClick = ::submitDiscoverSearch) {
                                                Text(stringResource(R.string.action_go), color = PrimaryVioletSoft)
                                            }
                                        },
                                    )

                                    if (searchQuery.isBlank()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            DiscoverFeed.entries.forEach { feed ->
                                                TonalFilterPill(
                                                    label = stringResource(feed.labelRes),
                                                    selected = selectedFeed == feed,
                                                    onClick = { selectedFeed = feed },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            AnimatedContent(
                                targetState = selectedFeed,
                                transitionSpec = {
                                    directionalTabTransition(forward = targetState.ordinal >= initialState.ordinal)
                                },
                                label = "jellyseerrDiscoverFeed",
                                modifier = Modifier.weight(1f),
                            ) { currentFeed ->
                                val feedItems = resultsByKey[feedKey(currentFeed, activeQuery)]
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (isCompactHeight) {
                                        item(key = "landscape_discover_controls") {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                CinematicSearchField(
                                                    value = searchQuery,
                                                    onValueChange = { next ->
                                                        searchQuery = next
                                                        if (next.isBlank() && activeQuery.isNotBlank()) {
                                                            activeQuery = ""
                                                            loadDiscover(selectedFeed, "")
                                                        }
                                                    },
                                                    placeholder = stringResource(R.string.seerr_search_placeholder),
                                                    onSearch = ::submitDiscoverSearch,
                                                    modifier = Modifier.weight(1f),
                                                    trailingAction = {
                                                        TextButton(onClick = ::submitDiscoverSearch) {
                                                            Text(stringResource(R.string.action_go), color = PrimaryVioletSoft)
                                                        }
                                                    },
                                                )
                                                if (searchQuery.isBlank()) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        DiscoverFeed.entries.forEach { feed ->
                                                            TonalFilterPill(
                                                                label = stringResource(feed.labelRes),
                                                                selected = selectedFeed == feed,
                                                                onClick = { selectedFeed = feed },
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (feedItems == null && errorMessage == null) {
                                        item(key = "${currentFeed.name}_skeleton") { MediaListSkeleton(count = 5) }
                                    } else if (feedItems != null && feedItems.isEmpty()) {
                                        item(key = "${currentFeed.name}_empty") {
                                            CinematicEmptyState(
                                                icon = Icons.Rounded.Explore,
                                                title = stringResource(R.string.seerr_no_results),
                                            )
                                        }
                                    } else if (feedItems != null) {
                                        val spotlight = if (activeQuery.isBlank()) feedItems.firstOrNull() else null
                                        val listItems = if (spotlight != null) feedItems.drop(1) else feedItems

                                        if (spotlight != null) {
                                            item(key = "spotlight_${currentFeed.name}_${spotlight.id}") {
                                                val spotType = if (spotlight.mediaType == "tv" || spotlight.title == null) "tv" else "movie"
                                                DiscoverSpotlightCard(
                                                    media = spotlight,
                                                    compactHeight = isCompactHeight,
                                                    onOpenDetail = { onOpenDetail(spotType, spotlight.id) },
                                                    onRequest = { pendingRequestTarget = spotlight },
                                                )
                                            }
                                        }

                                        if (cardColumns <= 1) {
                                            itemsIndexed(
                                                listItems,
                                                key = { idx, media -> "${idx}_${currentFeed.name}_${media.mediaType}_${media.id}" },
                                            ) { _, media ->
                                                val resolvedType = if (media.mediaType == "tv" || media.title == null) "tv" else "movie"
                                                JellyseerrResultCard(
                                                    media = media,
                                                    onOpenDetail = { onOpenDetail(resolvedType, media.id) },
                                                    onRequest = { pendingRequestTarget = media },
                                                )
                                            }
                                        } else {
                                            val rows = listItems.chunked(cardColumns)
                                            itemsIndexed(
                                                rows,
                                                key = { idx, row -> "row_${idx}_${currentFeed.name}_${row.first().id}" },
                                            ) { _, rowItems ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    for (media in rowItems) {
                                                        val resolvedType = if (media.mediaType == "tv" || media.title == null) "tv" else "movie"
                                                        Box(modifier = Modifier.weight(1f)) {
                                                            JellyseerrResultCard(
                                                                media = media,
                                                                onOpenDetail = { onOpenDetail(resolvedType, media.id) },
                                                                onRequest = { pendingRequestTarget = media },
                                                            )
                                                        }
                                                    }
                                                    repeat(cardColumns - rowItems.size) {
                                                        Spacer(Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    item { Spacer(Modifier.height(14.dp)) }
                                }
                            }
                        }
                    } else {
                        val reqList = requests
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (reqList == null && errorMessage == null) {
                                item { MediaListSkeleton(count = 4) }
                            } else if (reqList != null && reqList.isEmpty()) {
                                item {
                                    CinematicEmptyState(
                                        icon = Icons.Rounded.Inbox,
                                        title = stringResource(R.string.seerr_no_requests),
                                    )
                                }
                            } else if (reqList != null) {
                                val reqRows = reqList.chunked(cardColumns)
                                itemsIndexed(reqRows, key = { idx, row -> "req_row_${idx}_${row.first().id}" }) { _, rowReqs ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        for (req in rowReqs) {
                                            val resolvedType = if (req.type.equals("tv", ignoreCase = true)) "tv" else "movie"
                                            val tmdbId = req.media?.tmdbId ?: 0
                                            val detailKey = "${resolvedType}_$tmdbId"
                                            Box(modifier = Modifier.weight(1f)) {
                                                JellyseerrRequestCard(
                                                    request = req,
                                                    mediaDetail = requestDetailsByKey[detailKey],
                                                    onOpenDetail = if (tmdbId > 0) {
                                                        { onOpenDetail(resolvedType, tmdbId) }
                                                    } else {
                                                        null
                                                    },
                                                    onApprove = {
                                                        scope.launch {
                                                            val res = container.jellyseerrApi.updateRequestStatus(
                                                                baseUrl,
                                                                svcConfig,
                                                                req.id,
                                                                approve = true,
                                                            )
                                                            when (res) {
                                                                is ApiResult.Success -> {
                                                                    val msg = resources.getString(R.string.msg_seerr_approved, req.id)
                                                                    snackbarHostState.showSnackbar(msg)
                                                                    loadRequests()
                                                                }
                                                                is ApiResult.Error -> snackbarHostState.showSnackbar(res.message)
                                                            }
                                                        }
                                                    },
                                                    onDecline = {
                                                        scope.launch {
                                                            val res = container.jellyseerrApi.updateRequestStatus(
                                                                baseUrl,
                                                                svcConfig,
                                                                req.id,
                                                                approve = false,
                                                            )
                                                            when (res) {
                                                                is ApiResult.Success -> {
                                                                    val msg = resources.getString(R.string.msg_seerr_declined, req.id)
                                                                    snackbarHostState.showSnackbar(msg)
                                                                    loadRequests()
                                                                }
                                                                is ApiResult.Error -> snackbarHostState.showSnackbar(res.message)
                                                            }
                                                        }
                                                    },
                                                    onDelete = {
                                                        val label = requestDetailsByKey[detailKey]?.displayTitle
                                                            ?: "#${req.id}"
                                                        pendingDeleteRequest = req to label
                                                    },
                                                )
                                            }
                                        }
                                        repeat(cardColumns - rowReqs.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(14.dp)) }
                        }
                    }
                }
            }
        }
    }

    pendingRequestTarget?.let { target ->
        val url = baseUrl
        if (url != null) {
            val type = if (target.mediaType == "tv" || target.title == null) "tv" else "movie"
            JellyseerrRequestDialog(
                container = container,
                baseUrl = url,
                svcConfig = svcConfig,
                title = target.displayTitle,
                mediaType = type,
                mediaId = target.id,
                overview = target.overview,
                onDismiss = { pendingRequestTarget = null },
                onSubmit = { selection ->
                    pendingRequestTarget = null
                    scope.launch {
                        val res = container.jellyseerrApi.createRequest(
                            baseUrl = url,
                            config = svcConfig,
                            mediaType = type,
                            mediaId = target.id,
                            is4k = selection.is4k,
                            serverId = selection.serverId,
                            profileId = selection.profileId,
                            rootFolder = selection.rootFolder,
                            seasons = selection.seasons,
                            allSeasons = selection.allSeasons,
                        )
                        when (res) {
                            is ApiResult.Success -> {
                                snackbarHostState.showSnackbar(
                                    resources.getString(R.string.msg_seerr_requested, target.displayTitle),
                                )
                                loadDiscover()
                                loadRequests()
                            }
                            is ApiResult.Error -> {
                                snackbarHostState.showSnackbar("Request failed: ${res.message}")
                            }
                        }
                    }
                },
            )
        }
    }

    pendingDeleteRequest?.let { (req, titleLabel) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRequest = null },
            title = { Text(stringResource(R.string.seerr_delete_request_title)) },
            text = { Text(stringResource(R.string.seerr_delete_request_confirm, titleLabel)) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteRequest = null
                        val url = baseUrl ?: return@Button
                        scope.launch {
                            when (val r = container.jellyseerrApi.deleteRequest(url, svcConfig, req.id)) {
                                is ApiResult.Success -> {
                                    snackbarHostState.showSnackbar(resources.getString(R.string.msg_seerr_removed, req.id))
                                    loadRequests()
                                }
                                is ApiResult.Error -> snackbarHostState.showSnackbar(r.message)
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRequest = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun DiscoverSpotlightCard(
    media: JellyseerrMediaResult,
    compactHeight: Boolean = false,
    onOpenDetail: () -> Unit,
    onRequest: () -> Unit,
) {
    val status = media.mediaInfo?.status ?: 1
    val statusColor = when (status) {
        5 -> SuccessGreen
        3, 4 -> PrimaryVioletSoft
        2 -> WarningAmber
        else -> TextSecondary
    }
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compactHeight) 164.dp else 206.dp)
            .clip(shape)
            .background(SurfaceElevated)
            .border(1.dp, HairlineLight, shape)
            .clickable(onClick = onOpenDetail),
    ) {
        MediarrAsyncImage(
            model = media.tmdbBackdropUrl ?: media.tmdbPosterUrl,
            contentDescription = media.displayTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(heroObsidianScrim()),
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassMetaChip(
                text = if (media.mediaType == "tv") {
                    stringResource(R.string.seerr_type_tv)
                } else {
                    stringResource(R.string.seerr_type_movie)
                },
                tint = PrimaryVioletSoft,
            )
            media.voteAverage?.takeIf { it > 0.0 }?.let { score ->
                GlassMetaChip(
                    text = String.format(Locale.US, "%.1f", score),
                    icon = Icons.Rounded.Star,
                    tint = WarningAmber,
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = media.displayTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!media.overview.isNullOrBlank()) {
                Text(
                    text = media.overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val canRequest = media.mediaInfo?.canRequest ?: true
                if (canRequest) {
                    Button(
                        onClick = onRequest,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet, contentColor = Color.White),
                        modifier = Modifier.height(36.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.seerr_request), style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (status >= 2) {
                    GlassMetaChip(
                        text = media.mediaInfo?.statusLabel ?: "Requested",
                        tint = statusColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun JellyseerrResultCard(
    media: JellyseerrMediaResult,
    onOpenDetail: () -> Unit,
    onRequest: () -> Unit,
) {
    val status = media.mediaInfo?.status ?: 1
    val statusColor = when (status) {
        5 -> SuccessGreen
        3, 4 -> PrimaryVioletSoft
        2 -> WarningAmber
        else -> TextSecondary
    }
    CinematicCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        onClick = onOpenDetail,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MediarrAsyncImage(
                model = media.tmdbPosterUrl,
                contentDescription = media.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(68.dp)
                    .height(100.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1F2937)),
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = media.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (media.mediaType == "tv") {
                            stringResource(R.string.seerr_type_tv)
                        } else {
                            stringResource(R.string.seerr_type_movie)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryVioletSoft,
                    )
                    media.year?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    media.voteAverage?.takeIf { it > 0.0 }?.let { score ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(String.format(Locale.US, "%.1f", score), style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }
                }
                if (!media.overview.isNullOrBlank()) {
                    Text(
                        text = media.overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (status >= 2) {
                        GlassMetaChip(
                            text = media.mediaInfo?.statusLabel ?: "Requested",
                            tint = statusColor,
                            containerColor = statusColor.copy(alpha = 0.14f),
                        )
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    val canRequest = media.mediaInfo?.canRequest ?: true
                    if (canRequest) {
                        Button(
                            onClick = onRequest,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryViolet.copy(alpha = 0.22f),
                                contentColor = PrimaryVioletSoft,
                            ),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.seerr_request), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JellyseerrRequestCard(
    request: JellyseerrRequest,
    mediaDetail: JellyseerrMediaDetail? = null,
    onOpenDetail: (() -> Unit)? = null,
    onApprove: () -> Unit,
    onDecline: () -> Unit,
    onDelete: () -> Unit,
) {
    val badgeColor = when (request.status) {
        1 -> WarningAmber
        2, 5 -> SuccessGreen
        3, 4 -> ErrorRose
        else -> TextSecondary
    }
    val localizedStatus = when (request.status) {
        1 -> stringResource(R.string.seerr_status_pending)
        2 -> stringResource(R.string.seerr_status_approved)
        3 -> stringResource(R.string.seerr_status_declined)
        4 -> stringResource(R.string.seerr_status_failed)
        5 -> stringResource(R.string.seerr_status_completed)
        else -> request.statusLabel
    }
    val typeLabel = if (request.type.equals("tv", ignoreCase = true)) {
        stringResource(R.string.seerr_type_tv)
    } else {
        stringResource(R.string.seerr_type_movie)
    }
    val mediaStatus = request.media?.status ?: 0
    val mediaStatusColor = when (mediaStatus) {
        5 -> SuccessGreen
        3, 4 -> PrimaryVioletSoft
        2 -> WarningAmber
        else -> TextSecondary
    }

    CinematicCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        accentGlow = badgeColor,
        onClick = onOpenDetail,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (mediaDetail?.posterUrl != null) {
                    MediarrAsyncImage(
                        model = mediaDetail.posterUrl,
                        contentDescription = mediaDetail.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(52.dp)
                            .height(76.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceElevated),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = mediaDetail?.displayTitle
                            ?: "${typeLabel.uppercase()} • TMDB #${request.media?.tmdbId ?: request.id}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val metaLine = listOfNotNull(
                        typeLabel,
                        mediaDetail?.year,
                        if (request.is4k) "4K" else null,
                        request.createdAt?.take(10),
                    ).joinToString(" • ")
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryVioletSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.seerr_requested_by, request.requestedBy?.label ?: "User"),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onOpenDetail != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "View details",
                        tint = TextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassMetaChip(
                    text = localizedStatus,
                    tint = badgeColor,
                    containerColor = badgeColor.copy(alpha = 0.16f),
                )
                if (mediaStatus >= 3) {
                    GlassMetaChip(
                        text = request.media?.statusLabel ?: "",
                        tint = mediaStatusColor,
                        containerColor = mediaStatusColor.copy(alpha = 0.14f),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete request", tint = TextSecondary)
                }
            }

            if (request.status == 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onApprove,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.seerr_approve), style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onDecline,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.seerr_decline), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
