package com.mediarr.app.ui.jellyseerr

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import com.mediarr.app.core.model.JellyseerrMediaResult
import com.mediarr.app.core.model.JellyseerrRequest
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.MediaListSkeleton
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.components.ServiceNotConfiguredCard
import com.mediarr.app.ui.components.directionalTabTransition
import com.mediarr.app.ui.theme.ErrorRose
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.OutlineSubtle
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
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
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYSEERR)
    val svcConfig = config.serviceConfig(ServiceType.JELLYSEERR)

    val cache = container.uiCache
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Discover, 1 = Requests
    var selectedFeed by remember { mutableStateOf(DiscoverFeed.TRENDING) }
    var searchQuery by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }
    var resultsByKey by remember {
        mutableStateOf<Map<String, List<JellyseerrMediaResult>>>(cache.seerrResultsByKey.toMap())
    }
    var requests by remember { mutableStateOf<List<JellyseerrRequest>?>(cache.seerrRequests) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isPullRefreshing by remember { mutableStateOf(false) }

    fun feedKey(feed: DiscoverFeed, query: String): String =
        if (query.isNotBlank()) "search|${query.trim()}" else feed.name

    var pendingRequestTarget by remember { mutableStateOf<JellyseerrMediaResult?>(null) }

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

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                title = { Text("Jellyseerr") },
                actions = {
                    if (baseUrl != null) {
                        IconButton(onClick = onOpenWebUi) {
                            Icon(Icons.Rounded.Language, contentDescription = "Open Jellyseerr Web UI")
                        }
                    }
                },
            )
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
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ObsidianBg,
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.seerr_discover)) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.seerr_requests_count, requests?.size ?: 0)) },
                )
            }

            if (errorMessage != null) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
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
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val keyboardController = LocalSoftwareKeyboardController.current
                            fun submitDiscoverSearch() {
                                activeQuery = searchQuery.trim()
                                keyboardController?.hide()
                                loadDiscover(selectedFeed, activeQuery)
                            }
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { next ->
                                    searchQuery = next
                                    if (next.isBlank() && activeQuery.isNotBlank()) {
                                        activeQuery = ""
                                        loadDiscover(selectedFeed, "")
                                    }
                                },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.seerr_search_placeholder),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    Row {
                                        if (searchQuery.isNotBlank()) {
                                            IconButton(onClick = {
                                                searchQuery = ""
                                                activeQuery = ""
                                                loadDiscover(selectedFeed, "")
                                            }) {
                                                Icon(Icons.Rounded.Clear, contentDescription = stringResource(R.string.action_clear))
                                            }
                                        }
                                        TextButton(onClick = { submitDiscoverSearch() }) {
                                            Text(stringResource(R.string.action_go))
                                        }
                                    }
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { submitDiscoverSearch() }),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            if (searchQuery.isBlank()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DiscoverFeed.entries.forEach { feed ->
                                        FilterChip(
                                            selected = selectedFeed == feed,
                                            onClick = { selectedFeed = feed },
                                            label = { Text(stringResource(feed.labelRes)) },
                                        )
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
                                if (feedItems == null) {
                                    item(key = "${currentFeed.name}_skeleton") { MediaListSkeleton(count = 5) }
                                } else if (feedItems.isEmpty()) {
                                    item(key = "${currentFeed.name}_empty") {
                                        Text(
                                            text = stringResource(R.string.seerr_no_results),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary,
                                        )
                                    }
                                } else {
                                    itemsIndexed(
                                        feedItems,
                                        key = { idx, media -> "${idx}_${currentFeed.name}_${media.mediaType}_${media.id}" },
                                    ) { _, media ->
                                        val resolvedType = if (media.mediaType == "tv" || media.title == null) "tv" else "movie"
                                        JellyseerrResultCard(
                                            media = media,
                                            onOpenDetail = { onOpenDetail(resolvedType, media.id) },
                                            onRequest = { pendingRequestTarget = media },
                                        )
                                    }
                                }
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
                        if (reqList == null) {
                            item { MediaListSkeleton(count = 4) }
                        } else if (reqList.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.seerr_no_requests),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        } else {
                            items(reqList, key = { it.id }) { req ->
                            JellyseerrRequestCard(
                                request = req,
                                onApprove = {
                                    scope.launch {
                                        when (val r = container.jellyseerrApi.updateRequestStatus(baseUrl, svcConfig, req.id, approve = true)) {
                                            is ApiResult.Success -> {
                                                snackbarHostState.showSnackbar(resources.getString(R.string.msg_seerr_approved, req.id))
                                                loadRequests()
                                            }
                                            is ApiResult.Error -> snackbarHostState.showSnackbar(r.message)
                                        }
                                    }
                                },
                                onDecline = {
                                    scope.launch {
                                        when (val r = container.jellyseerrApi.updateRequestStatus(baseUrl, svcConfig, req.id, approve = false)) {
                                            is ApiResult.Success -> {
                                                snackbarHostState.showSnackbar(resources.getString(R.string.msg_seerr_declined, req.id))
                                                loadRequests()
                                            }
                                            is ApiResult.Error -> snackbarHostState.showSnackbar(r.message)
                                        }
                                    }
                                },
                                onDelete = {
                                    scope.launch {
                                        when (val r = container.jellyseerrApi.deleteRequest(baseUrl, svcConfig, req.id)) {
                                            is ApiResult.Success -> {
                                                snackbarHostState.showSnackbar(resources.getString(R.string.msg_seerr_removed, req.id))
                                                loadRequests()
                                            }
                                            is ApiResult.Error -> snackbarHostState.showSnackbar(r.message)
                                        }
                                    }
                                },
                            )
                            }
                        }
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
                                    resources.getString(R.string.msg_seerr_requested, target.displayTitle)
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
        3, 4 -> PrimaryViolet
        2 -> WarningAmber
        else -> TextSecondary
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenDetail),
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
                model = media.tmdbPosterUrl,
                contentDescription = media.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(66.dp)
                    .height(98.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFF1F2937)),
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = media.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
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
                        color = PrimaryViolet,
                    )
                    media.year?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    media.voteAverage?.takeIf { it > 0.0 }?.let { score ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(String.format(Locale.US, "%.1f", score), style = MaterialTheme.typography.bodySmall)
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
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = statusColor.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = media.mediaInfo?.statusLabel ?: "Requested",
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    val canRequest = media.mediaInfo?.canRequest ?: true
                    if (canRequest) {
                        OutlinedButton(
                            onClick = onRequest,
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val typeLabel = if (request.type.equals("tv", ignoreCase = true)) {
                        stringResource(R.string.seerr_type_tv)
                    } else {
                        stringResource(R.string.seerr_type_movie)
                    }
                    Text(
                        text = "${typeLabel.uppercase()} • TMDB #${request.media?.tmdbId ?: request.id}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.seerr_requested_by, request.requestedBy?.label ?: "User") +
                            if (request.is4k) " • 4K" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = localizedStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (request.status == 1) {
                    Button(onClick = onApprove, modifier = Modifier.height(34.dp)) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.seerr_approve), style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(onClick = onDecline, modifier = Modifier.height(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.seerr_decline), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete request", tint = TextSecondary)
                }
            }
        }
    }
}
