package com.mediarr.app.ui.jellyfin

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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.formatBytes
import com.mediarr.app.data.offline.OfflineDownloadStatus
import com.mediarr.app.data.offline.OfflineMediaEntry
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.components.PosterSkeletonGrid
import com.mediarr.app.ui.components.SectionHeader
import com.mediarr.app.ui.components.ServiceNotConfiguredCard
import com.mediarr.app.ui.components.directionalTabTransition
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.OutlineSubtle
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private const val OFFLINE_TAB_ID = "__offline__"
private const val FAVORITES_TAB_ID = "__favorites__"
private const val COLLECTIONS_TAB_ID = "__collections__"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JellyfinScreen(
    container: AppContainer,
    config: ServerConfig,
    onOpenSettings: () -> Unit,
    onOpenWebUi: () -> Unit,
    onOpenRemote: () -> Unit,
    onOpenItem: (itemId: String) -> Unit,
    onPlayItem: (itemId: String, title: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
    val svcConfig = config.serviceConfig(ServiceType.JELLYFIN)

    val cache = container.uiCache
    val offlineMap by container.offlineDownloads.downloads.collectAsState()
    val offlineEntries = remember(offlineMap) {
        offlineMap.values.sortedByDescending { it.downloadedAtMs }
    }
    var libraries by remember { mutableStateOf(cache.jellyfinLibraries) }
    var selectedLibraryId by remember { mutableStateOf<String?>(null) }
    var resumeItems by remember { mutableStateOf(cache.jellyfinResumeItems) }
    var nextUpItems by remember { mutableStateOf(cache.jellyfinNextUpItems) }
    var showClearOfflineDialog by remember { mutableStateOf(false) }
    var itemsByKey by remember {
        mutableStateOf<Map<String, List<JellyfinItem>>>(cache.jellyfinItemsByKey.toMap())
    }
    var searchQuery by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isPullRefreshing by remember { mutableStateOf(false) }

    fun cacheKey(libraryId: String?, query: String): String = "${libraryId ?: "latest"}|${query.trim()}"

    // Inline login state if user hasn't signed in yet
    var loginUser by remember(svcConfig.username) { mutableStateOf(svcConfig.username) }
    var loginPass by remember(svcConfig.password) { mutableStateOf(svcConfig.password) }
    var isLoggingIn by remember { mutableStateOf(false) }

    val hasAuth = svcConfig.userId.isNotBlank() &&
        (svcConfig.accessToken.isNotBlank() || svcConfig.apiKey.isNotBlank())

    fun loadContent(
        libraryId: String? = selectedLibraryId,
        query: String = activeQuery,
        userPull: Boolean = false,
    ) {
        if (baseUrl == null || !hasAuth) {
            isPullRefreshing = false
            return
        }
        val key = cacheKey(libraryId, query)
        scope.launch {
            if (userPull) isPullRefreshing = true
            errorMessage = null

            val viewsRes = container.jellyfinApi.getLibraries(baseUrl, svcConfig, svcConfig.userId)
            if (viewsRes is ApiResult.Success) {
                libraries = viewsRes.data
                cache.jellyfinLibraries = viewsRes.data
            }

            if (query.isNotBlank()) {
                val realLibraryId = libraryId?.takeIf {
                    it != OFFLINE_TAB_ID && it != FAVORITES_TAB_ID && it != COLLECTIONS_TAB_ID
                }
                val listRes = container.jellyfinApi.getLibraryItems(
                    baseUrl = baseUrl,
                    config = svcConfig,
                    userId = svcConfig.userId,
                    parentId = realLibraryId,
                    searchTerm = query.trim(),
                    limit = 60,
                )
                when (listRes) {
                    is ApiResult.Success -> {
                        cache.jellyfinItemsByKey[key] = listRes.data
                        itemsByKey = itemsByKey + (key to listRes.data)
                        cache.persistAsync()
                    }
                    is ApiResult.Error -> errorMessage = listRes.message
                }
            } else if (libraryId == null) {
                val resumeRes = container.jellyfinApi.getResumeItems(baseUrl, svcConfig, svcConfig.userId)
                if (resumeRes is ApiResult.Success) {
                    resumeItems = resumeRes.data
                    cache.jellyfinResumeItems = resumeRes.data
                }
                val nextUpRes = container.jellyfinApi.getNextUpItems(baseUrl, svcConfig, svcConfig.userId)
                if (nextUpRes is ApiResult.Success) {
                    nextUpItems = nextUpRes.data
                    cache.jellyfinNextUpItems = nextUpRes.data
                }
                val latestRes = container.jellyfinApi.getLatestItems(baseUrl, svcConfig, svcConfig.userId, limit = 30)
                when (latestRes) {
                    is ApiResult.Success -> {
                        cache.jellyfinItemsByKey[key] = latestRes.data
                        itemsByKey = itemsByKey + (key to latestRes.data)
                        cache.persistAsync()
                    }
                    is ApiResult.Error -> errorMessage = latestRes.message
                }
                container.offlineDownloads.syncPendingProgress(config)
            } else if (libraryId == FAVORITES_TAB_ID) {
                when (val favRes = container.jellyfinApi.getFavoriteItems(baseUrl, svcConfig, svcConfig.userId)) {
                    is ApiResult.Success -> {
                        cache.jellyfinItemsByKey[key] = favRes.data
                        itemsByKey = itemsByKey + (key to favRes.data)
                    }
                    is ApiResult.Error -> errorMessage = favRes.message
                }
            } else if (libraryId == COLLECTIONS_TAB_ID) {
                when (val colRes = container.jellyfinApi.getCollections(baseUrl, svcConfig, svcConfig.userId)) {
                    is ApiResult.Success -> {
                        cache.jellyfinItemsByKey[key] = colRes.data
                        itemsByKey = itemsByKey + (key to colRes.data)
                    }
                    is ApiResult.Error -> errorMessage = colRes.message
                }
            } else {
                val listRes = container.jellyfinApi.getLibraryItems(
                    baseUrl = baseUrl,
                    config = svcConfig,
                    userId = svcConfig.userId,
                    parentId = libraryId,
                    searchTerm = null,
                    limit = 60,
                )
                when (listRes) {
                    is ApiResult.Success -> {
                        cache.jellyfinItemsByKey[key] = listRes.data
                        itemsByKey = itemsByKey + (key to listRes.data)
                        cache.persistAsync()
                    }
                    is ApiResult.Error -> errorMessage = listRes.message
                }
            }
            isPullRefreshing = false
        }
    }

    LaunchedEffect(baseUrl, svcConfig.userId, svcConfig.accessToken, svcConfig.apiKey) {
        if (baseUrl == null) return@LaunchedEffect
        if (hasAuth) {
            loadContent()
        } else if (svcConfig.userId.isBlank() && (svcConfig.apiKey.isNotBlank() || svcConfig.accessToken.isNotBlank())) {
            // Auto-resolve userId if the user entered a Jellyfin API key without signing in via password
            when (val usersRes = container.jellyfinApi.getUsers(baseUrl, svcConfig)) {
                is ApiResult.Success -> {
                    val matched = usersRes.data.firstOrNull {
                        svcConfig.username.isNotBlank() && it.name.equals(svcConfig.username, ignoreCase = true)
                    } ?: usersRes.data.firstOrNull()
                    if (matched != null) {
                        container.configRepository.updateService(ServiceType.JELLYFIN) {
                            it.copy(userId = matched.id)
                        }
                    }
                }
                is ApiResult.Error -> errorMessage = usersRes.message
            }
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                title = { Text("Jellyfin") },
                actions = {
                    if (baseUrl != null) {
                        if (hasAuth) {
                            IconButton(onClick = onOpenRemote) {
                                Icon(Icons.Rounded.SettingsRemote, contentDescription = "Remote control devices")
                            }
                        }
                        IconButton(onClick = onOpenWebUi) {
                            Icon(Icons.Rounded.Language, contentDescription = "Open Jellyfin Web UI")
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
                    service = ServiceType.JELLYFIN,
                    reason = "Set your Tailscale server host or Jellyfin URL in Settings to browse and stream your library.",
                    onOpenSettings = onOpenSettings,
                )
            }
            return@Scaffold
        }

        if (!hasAuth) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(stringResource(R.string.jellyfin_sign_in_title), style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Connected host: $baseUrl",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            if (errorMessage != null) {
                                ErrorBanner(message = errorMessage!!)
                            }
                            OutlinedTextField(
                                value = loginUser,
                                onValueChange = { loginUser = it },
                                label = { Text(stringResource(R.string.settings_username)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = loginPass,
                                onValueChange = { loginPass = it },
                                label = { Text(stringResource(R.string.settings_password)) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        isLoggingIn = true
                                        errorMessage = null
                                        when (val auth = container.jellyfinApi.authenticateByName(baseUrl, loginUser.trim(), loginPass)) {
                                            is ApiResult.Success -> {
                                                container.configRepository.updateService(ServiceType.JELLYFIN) {
                                                    it.copy(
                                                        username = loginUser.trim(),
                                                        password = loginPass,
                                                        accessToken = auth.data.accessToken,
                                                        userId = auth.data.user?.id.orEmpty(),
                                                    )
                                                }
                                            }
                                            is ApiResult.Error -> errorMessage = auth.message
                                        }
                                        isLoggingIn = false
                                    }
                                },
                                enabled = loginUser.isNotBlank() && !isLoggingIn,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    if (isLoggingIn) {
                                        stringResource(R.string.jellyfin_signing_in)
                                    } else {
                                        stringResource(R.string.jellyfin_sign_in_button)
                                    }
                                )
                            }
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val keyboardController = LocalSoftwareKeyboardController.current
                fun submitWatchSearch() {
                    val trimmed = searchQuery.trim()
                    activeQuery = trimmed
                    val isVirtualTab = selectedLibraryId == OFFLINE_TAB_ID ||
                        selectedLibraryId == FAVORITES_TAB_ID ||
                        selectedLibraryId == COLLECTIONS_TAB_ID
                    val targetLib = if (trimmed.isNotBlank() && isVirtualTab) null else selectedLibraryId
                    if (targetLib != selectedLibraryId) {
                        selectedLibraryId = targetLib
                    }
                    keyboardController?.hide()
                    loadContent(targetLib, trimmed)
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { next ->
                        searchQuery = next
                        if (next.isBlank() && activeQuery.isNotBlank()) {
                            activeQuery = ""
                            loadContent(selectedLibraryId, "")
                        }
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.jellyfin_search_placeholder),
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
                                    loadContent(selectedLibraryId, "")
                                }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = stringResource(R.string.action_clear))
                                }
                            }
                            IconButton(onClick = { submitWatchSearch() }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.action_search))
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitWatchSearch() }),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedLibraryId == null,
                            onClick = {
                                if (selectedLibraryId != null) {
                                    selectedLibraryId = null
                                    loadContent(null, activeQuery)
                                }
                            },
                            label = { Text(stringResource(R.string.jellyfin_latest)) },
                        )
                    }
                    item {
                        val offlineCount = offlineEntries.count { it.status == OfflineDownloadStatus.COMPLETED }
                        FilterChip(
                            selected = selectedLibraryId == OFFLINE_TAB_ID,
                            onClick = { selectedLibraryId = OFFLINE_TAB_ID },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.OfflinePin,
                                    contentDescription = null,
                                    tint = if (offlineCount > 0) SuccessGreen else TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(stringResource(R.string.offline_tab_label, offlineCount)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedLibraryId == FAVORITES_TAB_ID,
                            onClick = {
                                if (selectedLibraryId != FAVORITES_TAB_ID) {
                                    selectedLibraryId = FAVORITES_TAB_ID
                                    loadContent(FAVORITES_TAB_ID, "")
                                }
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text(stringResource(R.string.jellyfin_favorites_tab)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedLibraryId == COLLECTIONS_TAB_ID,
                            onClick = {
                                if (selectedLibraryId != COLLECTIONS_TAB_ID) {
                                    selectedLibraryId = COLLECTIONS_TAB_ID
                                    loadContent(COLLECTIONS_TAB_ID, "")
                                }
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.CollectionsBookmark, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text(stringResource(R.string.jellyfin_collections_tab)) },
                        )
                    }
                    items(libraries, key = { it.id }) { lib ->
                        FilterChip(
                            selected = selectedLibraryId == lib.id,
                            onClick = {
                                if (selectedLibraryId != lib.id) {
                                    selectedLibraryId = lib.id
                                    loadContent(lib.id, activeQuery)
                                }
                            },
                            label = { Text(lib.name) },
                        )
                    }
                }
            }

            val libraryOrder = remember(libraries) {
                listOf<String?>(null, OFFLINE_TAB_ID, FAVORITES_TAB_ID, COLLECTIONS_TAB_ID) + libraries.map { it.id }
            }
            PullToRefreshBox(
                isRefreshing = isPullRefreshing,
                onRefresh = { loadContent(userPull = true) },
                modifier = Modifier.weight(1f),
            ) {
                AnimatedContent(
                    targetState = selectedLibraryId,
                    transitionSpec = {
                        val fromIdx = libraryOrder.indexOf(initialState).coerceAtLeast(0)
                        val toIdx = libraryOrder.indexOf(targetState).coerceAtLeast(0)
                        directionalTabTransition(forward = toIdx >= fromIdx)
                    },
                    label = "jellyfinLibrarySwitch",
                    modifier = Modifier.fillMaxSize(),
                ) { currentLibId ->
                if (currentLibId == OFFLINE_TAB_ID) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            val totalBytes = container.offlineDownloads.totalOfflineBytes()
                            val freeBytes = container.offlineDownloads.availableStorageBytes()
                            val hasDeletable = offlineEntries.any { it.status != OfflineDownloadStatus.DOWNLOADING }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader(
                                    title = stringResource(R.string.offline_library_header, formatBytes(totalBytes)),
                                    actionLabel = if (hasDeletable) stringResource(R.string.offline_clear_all) else null,
                                    onAction = if (hasDeletable) ({ showClearOfflineDialog = true }) else null,
                                )
                                if (freeBytes > 0L) {
                                    val totalSpace = (totalBytes + freeBytes).coerceAtLeast(1L)
                                    val usedFrac = (totalBytes.toFloat() / totalSpace.toFloat()).coerceIn(0f, 1f)
                                    Text(
                                        text = stringResource(
                                            R.string.offline_storage_summary,
                                            formatBytes(totalBytes),
                                            formatBytes(freeBytes),
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                    LinearProgressIndicator(
                                        progress = { usedFrac },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = PrimaryViolet,
                                    )
                                }
                            }
                        }
                        if (offlineEntries.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.offline_empty_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        } else {
                            items(offlineEntries, key = { "offline_${it.itemId}" }) { entry ->
                                OfflineMediaRowCard(
                                    entry = entry,
                                    onPlay = { onPlayItem(entry.itemId, entry.title) },
                                    onDelete = { container.offlineDownloads.cancelOrDelete(entry.itemId) },
                                )
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                } else {
                    val tabItems = itemsByKey[cacheKey(currentLibId, activeQuery)]
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (errorMessage != null) {
                            item {
                                ErrorBanner(message = errorMessage!!, onRetry = { loadContent(currentLibId, activeQuery) })
                            }
                        }

                        if (resumeItems.isNotEmpty() && currentLibId == null && activeQuery.isBlank()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SectionHeader(title = stringResource(R.string.dashboard_continue_watching))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(resumeItems, key = { "resume_${it.id}" }) { item ->
                                            ResumeRowItem(
                                                item = item,
                                                imageUrl = container.jellyfinApi.buildPrimaryImageUrl(baseUrl, item.id, 360),
                                                onPlay = { onPlayItem(item.id, item.name) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (nextUpItems.isNotEmpty() && currentLibId == null && activeQuery.isBlank()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SectionHeader(title = stringResource(R.string.jellyfin_next_up))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(nextUpItems, key = { "nextup_${it.id}" }) { item ->
                                            ResumeRowItem(
                                                item = item,
                                                imageUrl = container.jellyfinApi.buildPrimaryImageUrl(baseUrl, item.id, 360),
                                                onPlay = { onPlayItem(item.id, item.name) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            val sectionTitle = when {
                                activeQuery.isNotBlank() -> stringResource(R.string.jellyfin_search_results)
                                currentLibId == FAVORITES_TAB_ID -> stringResource(R.string.jellyfin_favorites_tab)
                                currentLibId == COLLECTIONS_TAB_ID -> stringResource(R.string.jellyfin_collections_tab)
                                currentLibId != null -> libraries.firstOrNull { it.id == currentLibId }?.name ?: "Library"
                                else -> stringResource(R.string.jellyfin_recently_added)
                            }
                            SectionHeader(title = sectionTitle)
                        }

                        if (tabItems == null) {
                            item {
                                PosterSkeletonGrid(rows = 3, columns = 3)
                            }
                        } else if (tabItems.isEmpty()) {
                            item {
                                val emptyRes = when {
                                    activeQuery.isNotBlank() -> R.string.jellyfin_search_empty
                                    currentLibId == FAVORITES_TAB_ID -> R.string.jellyfin_favorites_empty
                                    currentLibId == COLLECTIONS_TAB_ID -> R.string.jellyfin_collections_empty
                                    else -> R.string.jellyfin_library_empty
                                }
                                Text(
                                    text = stringResource(emptyRes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        } else {
                            val rows = tabItems.chunked(3)
                            items(rows) { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    for (item in rowItems) {
                                        JellyfinPosterTile(
                                            item = item,
                                            posterUrl = container.jellyfinApi.buildPrimaryImageUrl(baseUrl, item.id, 320),
                                            onClick = { onOpenItem(item.id) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
            }
        }
    }

    if (showClearOfflineDialog) {
        AlertDialog(
            onDismissRequest = { showClearOfflineDialog = false },
            title = { Text(stringResource(R.string.offline_clear_all)) },
            text = { Text(stringResource(R.string.offline_clear_all_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        container.offlineDownloads.clearAllCompleted()
                        showClearOfflineDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearOfflineDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun OfflineMediaRowCard(
    entry: OfflineMediaEntry,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    val isReady = entry.status == OfflineDownloadStatus.COMPLETED
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = isReady, onClick = onPlay),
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
            Box(
                modifier = Modifier
                    .width(62.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFF1F2937)),
            ) {
                val posterFile = entry.localPosterPath?.let { File(it) }?.takeIf { it.exists() }
                if (posterFile != null) {
                    MediarrAsyncImage(
                        model = posterFile,
                        contentDescription = entry.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (isReady) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (entry.subtitle.isNotBlank()) {
                    Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                when (entry.status) {
                    OfflineDownloadStatus.COMPLETED -> {
                        Text(
                            text = stringResource(R.string.offline_saved_size, formatBytes(entry.totalBytes)),
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessGreen,
                        )
                    }
                    OfflineDownloadStatus.DOWNLOADING -> {
                        val pct = (entry.progress * 100).toInt()
                        val dlLabel = if (entry.totalBytes > 0L) {
                            stringResource(
                                R.string.offline_downloading_pct_size,
                                pct,
                                formatBytes(entry.downloadedBytes),
                                formatBytes(entry.totalBytes),
                            )
                        } else {
                            stringResource(R.string.offline_downloading_pct, pct)
                        }
                        Text(
                            text = dlLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryViolet,
                        )
                        LinearProgressIndicator(
                            progress = { entry.progress },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = PrimaryViolet,
                        )
                    }
                    OfflineDownloadStatus.FAILED -> {
                        Text(
                            text = entry.errorMessage ?: stringResource(R.string.offline_failed),
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            IconButton(onClick = onDelete) {
                val isDownloading = entry.status == OfflineDownloadStatus.DOWNLOADING
                Icon(
                    imageVector = if (isDownloading) Icons.Rounded.Close else Icons.Rounded.Delete,
                    contentDescription = stringResource(
                        if (isDownloading) R.string.action_cancel else R.string.action_remove
                    ),
                    tint = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun ResumeRowItem(
    item: JellyfinItem,
    imageUrl: String,
    onPlay: () -> Unit,
) {
    Card(
        modifier = Modifier
            .width(176.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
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
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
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
            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = item.seriesName ?: item.name,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = if (item.seriesName != null) {
                    "S${item.parentIndexNumber ?: 0}E${item.indexNumber ?: 0} ${item.name}"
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
private fun JellyfinPosterTile(
    item: JellyfinItem,
    posterUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceElevated),
        ) {
            MediarrAsyncImage(
                model = posterUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            val rating = item.communityRating
            if (rating != null && rating > 0.0) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(11.dp),
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = String.format(Locale.US, "%.1f", rating),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }
        Text(
            text = item.name,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        item.productionYear?.let { year ->
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
    }
}
