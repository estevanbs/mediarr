package com.mediarr.app.ui.jellyfin

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.OfflineDownloadQuality
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.formatBytes
import com.mediarr.app.data.api.formatTicksDuration
import com.mediarr.app.data.offline.OfflineDownloadStatus
import com.mediarr.app.data.offline.OfflineMediaEntry
import com.mediarr.app.ui.adaptivePosterColumns
import com.mediarr.app.ui.components.CinematicCard
import com.mediarr.app.ui.components.CinematicEmptyState
import com.mediarr.app.ui.components.CinematicProgressBar
import com.mediarr.app.ui.components.CinematicSearchField
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.GlassIconButton
import com.mediarr.app.ui.components.GlassMetaChip
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.components.PosterSkeletonGrid
import com.mediarr.app.ui.components.rememberPressScale
import com.mediarr.app.ui.components.SectionHeader
import com.mediarr.app.ui.components.ServiceNotConfiguredCard
import com.mediarr.app.ui.components.TonalFilterPill
import com.mediarr.app.ui.components.directionalTabTransition
import com.mediarr.app.ui.components.heroObsidianScrim
import com.mediarr.app.ui.theme.ErrorRose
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
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

internal const val OFFLINE_TAB_ID = "__offline__"
internal const val FAVORITES_TAB_ID = "__favorites__"
internal const val COLLECTIONS_TAB_ID = "__collections__"

internal fun localizedLibraryLabelRes(
    name: String,
    collectionType: String?,
): Int? {
    val trimmed = name.trim().lowercase(Locale.ROOT)
    val ct = collectionType?.trim()?.lowercase(Locale.ROOT)
    return when {
        trimmed in setOf("movies", "filmes", "películas", "peliculas") &&
            (ct == null || ct == "movies") -> R.string.seerr_movies
        trimmed in setOf("shows", "tv shows", "series", "séries", "tv", "programas de tv") &&
            (ct == null || ct == "tvshows") -> R.string.seerr_tv
        trimmed in setOf("live tv", "tv ao vivo", "tv en vivo") &&
            (ct == null || ct == "livetv") -> R.string.jellyfin_live_tv
        trimmed in setOf("collections", "coleções", "colecoes", "colecciones") &&
            (ct == null || ct == "boxsets") -> R.string.jellyfin_collections_tab
        trimmed in setOf("music", "música", "musica", "músicas", "musicas") &&
            (ct == null || ct == "music") -> R.string.jellyfin_music
        else -> null
    }
}

@Composable
internal fun JellyfinItem.localizedLibraryLabel(): String {
    val resId = localizedLibraryLabelRes(name, collectionType)
    return if (resId != null) stringResource(resId) else name
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JellyfinScreen(
    container: AppContainer,
    config: ServerConfig,
    openOfflineNonce: Int = 0,
    onConsumeOpenOffline: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenWebUi: () -> Unit,
    onOpenItem: (itemId: String) -> Unit,
    onPlayItem: (itemId: String, title: String) -> Unit,
    embedded: Boolean = false,
    externalLibraryId: String? = null,
    onLibrariesUpdated: (List<JellyfinItem>) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCompactHeight = isLandscape || configuration.screenHeightDp < 500
    val posterColumns = adaptivePosterColumns(configuration.screenWidthDp, isLandscape)
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
    val svcConfig = config.serviceConfig(ServiceType.JELLYFIN)

    val cache = container.uiCache
    val offlineMap by container.offlineDownloads.downloads.collectAsState()
    val offlineEntries = remember(offlineMap) {
        offlineMap.values.sortedByDescending { it.downloadedAtMs }
    }
    var libraries by remember { mutableStateOf(cache.jellyfinLibraries) }
    var selectedLibraryId by remember { mutableStateOf(if (embedded) externalLibraryId else null) }
    LaunchedEffect(openOfflineNonce) {
        if (openOfflineNonce > 0) {
            selectedLibraryId = OFFLINE_TAB_ID
            onConsumeOpenOffline()
        }
    }
    var resumeItems by remember { mutableStateOf(cache.jellyfinResumeItems) }
    var nextUpItems by remember { mutableStateOf(cache.jellyfinNextUpItems) }
    var showClearOfflineDialog by remember { mutableStateOf(false) }
    var pendingDeleteOffline by remember { mutableStateOf<OfflineMediaEntry?>(null) }
    var itemsByKey by remember {
        mutableStateOf<Map<String, List<JellyfinItem>>>(cache.jellyfinItemsByKey.toMap())
    }
    var searchQuery by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isPullRefreshing by remember { mutableStateOf(false) }

    fun cacheKey(libraryId: String?, query: String): String = "${libraryId ?: "latest"}|${query.trim()}"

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
        if (libraryId == OFFLINE_TAB_ID) {
            isPullRefreshing = false
            return
        }
        val url = baseUrl
        if (url == null || !hasAuth) {
            isPullRefreshing = false
            return
        }
        val key = cacheKey(libraryId, query)
        scope.launch {
            if (userPull) isPullRefreshing = true
            errorMessage = null

            if (!embedded || libraries.isEmpty() || userPull) {
                val viewsRes = container.jellyfinApi.getLibraries(url, svcConfig, svcConfig.userId)
                if (viewsRes is ApiResult.Success) {
                    libraries = viewsRes.data
                    cache.jellyfinLibraries = viewsRes.data
                    onLibrariesUpdated(viewsRes.data)
                }
            }

            if (query.isNotBlank()) {
                val realLibraryId = libraryId?.takeIf {
                    it != OFFLINE_TAB_ID && it != FAVORITES_TAB_ID && it != COLLECTIONS_TAB_ID
                }
                val listRes = container.jellyfinApi.getLibraryItems(
                    baseUrl = url,
                    config = svcConfig,
                    userId = svcConfig.userId,
                    parentId = realLibraryId,
                    searchTerm = query.trim(),
                    limit = 60,
                )
                when (listRes) {
                    is ApiResult.Success -> {
                        val filtered = cache.filterDeletedJellyfinItems(listRes.data)
                        cache.jellyfinItemsByKey[key] = filtered
                        itemsByKey = itemsByKey + (key to filtered)
                        cache.persistAsync()
                    }
                    is ApiResult.Error -> errorMessage = listRes.message
                }
            } else if (libraryId == null) {
                val resumeRes = container.jellyfinApi.getResumeItems(url, svcConfig, svcConfig.userId)
                if (resumeRes is ApiResult.Success) {
                    val filtered = cache.filterDeletedJellyfinItems(resumeRes.data)
                    resumeItems = filtered
                    cache.jellyfinResumeItems = filtered
                }
                val nextUpRes = container.jellyfinApi.getNextUpItems(url, svcConfig, svcConfig.userId)
                if (nextUpRes is ApiResult.Success) {
                    val filtered = cache.filterDeletedJellyfinItems(nextUpRes.data)
                    nextUpItems = filtered
                    cache.jellyfinNextUpItems = filtered
                }
                val latestRes = container.jellyfinApi.getLatestItems(url, svcConfig, svcConfig.userId, limit = 30)
                when (latestRes) {
                    is ApiResult.Success -> {
                        val filtered = cache.filterDeletedJellyfinItems(latestRes.data)
                        cache.jellyfinItemsByKey[key] = filtered
                        itemsByKey = itemsByKey + (key to filtered)
                        cache.persistAsync()
                    }
                    is ApiResult.Error -> errorMessage = latestRes.message
                }
                container.offlineDownloads.syncPendingProgress(config)
            } else if (libraryId == FAVORITES_TAB_ID) {
                when (val favRes = container.jellyfinApi.getFavoriteItems(url, svcConfig, svcConfig.userId)) {
                    is ApiResult.Success -> {
                        val filtered = cache.filterDeletedJellyfinItems(favRes.data)
                        cache.jellyfinItemsByKey[key] = filtered
                        itemsByKey = itemsByKey + (key to filtered)
                    }
                    is ApiResult.Error -> errorMessage = favRes.message
                }
            } else if (libraryId == COLLECTIONS_TAB_ID) {
                when (val colRes = container.jellyfinApi.getCollections(url, svcConfig, svcConfig.userId)) {
                    is ApiResult.Success -> {
                        val filtered = cache.filterDeletedJellyfinItems(colRes.data)
                        cache.jellyfinItemsByKey[key] = filtered
                        itemsByKey = itemsByKey + (key to filtered)
                    }
                    is ApiResult.Error -> errorMessage = colRes.message
                }
            } else if (libraryId != OFFLINE_TAB_ID) {
                val listRes = container.jellyfinApi.getLibraryItems(
                    baseUrl = url,
                    config = svcConfig,
                    userId = svcConfig.userId,
                    parentId = libraryId,
                    searchTerm = null,
                    limit = 60,
                )
                when (listRes) {
                    is ApiResult.Success -> {
                        val filtered = cache.filterDeletedJellyfinItems(listRes.data)
                        cache.jellyfinItemsByKey[key] = filtered
                        itemsByKey = itemsByKey + (key to filtered)
                        cache.persistAsync()
                    }
                    is ApiResult.Error -> errorMessage = listRes.message
                }
            }
            isPullRefreshing = false
        }
    }

    LaunchedEffect(embedded, externalLibraryId) {
        if (embedded) {
            val changed = selectedLibraryId != externalLibraryId
            selectedLibraryId = externalLibraryId
            if (externalLibraryId == OFFLINE_TAB_ID) {
                searchQuery = ""
                activeQuery = ""
            } else if (changed && hasAuth) {
                val queryForTab = if (externalLibraryId == FAVORITES_TAB_ID || externalLibraryId == COLLECTIONS_TAB_ID) {
                    searchQuery = ""
                    activeQuery = ""
                    ""
                } else {
                    activeQuery
                }
                loadContent(externalLibraryId, queryForTab)
            }
        }
    }

    LaunchedEffect(baseUrl, svcConfig.userId, svcConfig.accessToken, svcConfig.apiKey) {
        if (baseUrl == null || selectedLibraryId == OFFLINE_TAB_ID) return@LaunchedEffect
        if (hasAuth) {
            loadContent()
        } else if (svcConfig.userId.isBlank() && (svcConfig.apiKey.isNotBlank() || svcConfig.accessToken.isNotBlank())) {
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

    val keyboardController = LocalSoftwareKeyboardController.current
    fun submitWatchSearch() {
        val trimmed = searchQuery.trim()
        activeQuery = trimmed
        val isVirtualTab = selectedLibraryId == OFFLINE_TAB_ID ||
            selectedLibraryId == FAVORITES_TAB_ID ||
            selectedLibraryId == COLLECTIONS_TAB_ID
        val targetLib = if (!embedded && trimmed.isNotBlank() && isVirtualTab) null else selectedLibraryId
        if (targetLib != selectedLibraryId) {
            selectedLibraryId = targetLib
        }
        keyboardController?.hide()
        loadContent(targetLib, trimmed)
    }

    val canBrowse = baseUrl != null && svcConfig.enabled && hasAuth
    val showTopBarSearch = !embedded && isCompactHeight && canBrowse

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
                        text = "Jellyfin",
                        style = if (isCompactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        modifier = if (showTopBarSearch) Modifier else Modifier.weight(1f),
                    )
                    if (showTopBarSearch) {
                        CinematicSearchField(
                            value = searchQuery,
                            onValueChange = { next ->
                                searchQuery = next
                                if (next.isBlank() && activeQuery.isNotBlank()) {
                                    activeQuery = ""
                                    loadContent(selectedLibraryId, "")
                                }
                            },
                            placeholder = stringResource(R.string.jellyfin_search_placeholder),
                            onSearch = ::submitWatchSearch,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            trailingAction = {
                                TextButton(onClick = ::submitWatchSearch) {
                                    Text(stringResource(R.string.action_go), color = PrimaryVioletSoft)
                                }
                            },
                        )
                    }
                    if (baseUrl != null) {
                        GlassIconButton(
                            icon = Icons.Rounded.Language,
                            contentDescription = "Open Jellyfin Web UI",
                            onClick = onOpenWebUi,
                            size = if (isCompactHeight) 36.dp else 40.dp,
                        )
                    }
                }
            }
        },
    ) { padding ->
        if ((baseUrl == null || !svcConfig.enabled) && selectedLibraryId != OFFLINE_TAB_ID) {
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

        if (!hasAuth && selectedLibraryId != OFFLINE_TAB_ID) {
            val authBaseUrl = baseUrl.orEmpty()
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    CinematicCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        accentGlow = PrimaryViolet,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                stringResource(R.string.jellyfin_sign_in_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Connected host: $authBaseUrl",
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
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            var showLoginPassword by remember { mutableStateOf(false) }
                            OutlinedTextField(
                                value = loginPass,
                                onValueChange = { loginPass = it },
                                label = { Text(stringResource(R.string.settings_password)) },
                                visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showLoginPassword = !showLoginPassword }) {
                                        Icon(
                                            imageVector = if (showLoginPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = stringResource(
                                                if (showLoginPassword) R.string.settings_hide_password else R.string.settings_show_password,
                                            ),
                                        )
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        isLoggingIn = true
                                        errorMessage = null
                                        when (val auth = container.jellyfinApi.authenticateByName(authBaseUrl, loginUser.trim(), loginPass)) {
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
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                            ) {
                                Text(
                                    if (isLoggingIn) {
                                        stringResource(R.string.jellyfin_signing_in)
                                    } else {
                                        stringResource(R.string.jellyfin_sign_in_button)
                                    },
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
            val showInlineSearch = if (embedded) {
                selectedLibraryId != OFFLINE_TAB_ID && canBrowse
            } else {
                !isCompactHeight
            }
            if (showInlineSearch || !embedded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = if (isCompactHeight) 4.dp else 6.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 12.dp),
                ) {
                    if (showInlineSearch) {
                        CinematicSearchField(
                            value = searchQuery,
                            onValueChange = { next ->
                                searchQuery = next
                                if (next.isBlank() && activeQuery.isNotBlank()) {
                                    activeQuery = ""
                                    loadContent(selectedLibraryId, "")
                                }
                            },
                            placeholder = stringResource(R.string.jellyfin_search_placeholder),
                            onSearch = ::submitWatchSearch,
                            trailingAction = {
                                TextButton(onClick = ::submitWatchSearch) {
                                    Text(stringResource(R.string.action_go), color = PrimaryVioletSoft)
                                }
                            },
                        )
                    }

                    if (!embedded) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                TonalFilterPill(
                                    label = stringResource(R.string.jellyfin_latest),
                                    selected = selectedLibraryId == null,
                                    onClick = {
                                        if (selectedLibraryId != null) {
                                            selectedLibraryId = null
                                            loadContent(null, activeQuery)
                                        }
                                    },
                                )
                            }
                            item {
                                val offlineCount = offlineEntries.count { it.status == OfflineDownloadStatus.COMPLETED }
                                TonalFilterPill(
                                    label = stringResource(R.string.offline_tab_label, offlineCount),
                                    selected = selectedLibraryId == OFFLINE_TAB_ID,
                                    leadingIcon = Icons.Rounded.OfflinePin,
                                    accentColor = if (offlineCount > 0) SuccessGreen else PrimaryViolet,
                                    onClick = { selectedLibraryId = OFFLINE_TAB_ID },
                                )
                            }
                            item {
                                TonalFilterPill(
                                    label = stringResource(R.string.jellyfin_favorites_tab),
                                    selected = selectedLibraryId == FAVORITES_TAB_ID,
                                    leadingIcon = Icons.Rounded.Favorite,
                                    accentColor = ErrorRose,
                                    onClick = {
                                        if (selectedLibraryId != FAVORITES_TAB_ID) {
                                            selectedLibraryId = FAVORITES_TAB_ID
                                            loadContent(FAVORITES_TAB_ID, "")
                                        }
                                    },
                                )
                            }
                            item {
                                TonalFilterPill(
                                    label = stringResource(R.string.jellyfin_collections_tab),
                                    selected = selectedLibraryId == COLLECTIONS_TAB_ID,
                                    leadingIcon = Icons.Rounded.CollectionsBookmark,
                                    accentColor = SecondaryCyan,
                                    onClick = {
                                        if (selectedLibraryId != COLLECTIONS_TAB_ID) {
                                            selectedLibraryId = COLLECTIONS_TAB_ID
                                            loadContent(COLLECTIONS_TAB_ID, "")
                                        }
                                    },
                                )
                            }
                            items(libraries, key = { it.id }) { lib ->
                                TonalFilterPill(
                                    label = lib.localizedLibraryLabel(),
                                    selected = selectedLibraryId == lib.id,
                                    onClick = {
                                        if (selectedLibraryId != lib.id) {
                                            selectedLibraryId = lib.id
                                            loadContent(lib.id, activeQuery)
                                        }
                                    },
                                )
                            }
                        }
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
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                val totalBytes = container.offlineDownloads.totalOfflineBytes()
                                val freeBytes = container.offlineDownloads.availableStorageBytes()
                                val hasDeletable = offlineEntries.any { it.status != OfflineDownloadStatus.DOWNLOADING }
                                CinematicCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 18.dp,
                                    accentGlow = SuccessGreen,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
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
                                                style = MaterialTheme.typography.labelSmall.tabularNums(),
                                                color = TextSecondary,
                                            )
                                            CinematicProgressBar(
                                                progress = usedFrac,
                                                color = PrimaryViolet,
                                                endColor = SecondaryCyan,
                                                height = 6.dp,
                                            )
                                        }
                                    }
                                }
                            }
                            if (offlineEntries.isEmpty()) {
                                item {
                                    CinematicEmptyState(
                                        icon = Icons.Rounded.OfflinePin,
                                        title = stringResource(R.string.offline_empty_hint),
                                        accent = SuccessGreen,
                                    )
                                }
                            } else {
                                items(offlineEntries, key = { "offline_${it.itemId}" }) { entry ->
                                    OfflineMediaRowCard(
                                        entry = entry,
                                        onOpenDetails = { onOpenItem(entry.itemId) },
                                        onPlay = { onPlayItem(entry.itemId, entry.title) },
                                        onRetry = baseUrl?.let { url ->
                                            {
                                                container.offlineDownloads.retryDownload(
                                                    baseUrl = url,
                                                    svcConfig = svcConfig,
                                                    itemId = entry.itemId,
                                                    preferredSubLang = config.preferredSubtitleLanguage,
                                                    downloadQuality = OfflineDownloadQuality.fromKey(config.offlineDownloadQuality),
                                                )
                                            }
                                        },
                                        onDelete = {
                                            if (entry.status == OfflineDownloadStatus.COMPLETED) {
                                                pendingDeleteOffline = entry
                                            } else {
                                                container.offlineDownloads.cancelOrDelete(entry.itemId)
                                            }
                                        },
                                    )
                                }
                            }
                            item { Spacer(Modifier.height(16.dp)) }
                        }
                    } else {
                        val onlineUrl = baseUrl.orEmpty()
                        val tabItems = itemsByKey[cacheKey(currentLibId, activeQuery)]
                        val heroItem = remember(currentLibId, activeQuery, resumeItems, nextUpItems, tabItems) {
                            if (currentLibId == null && activeQuery.isBlank()) {
                                resumeItems.firstOrNull() ?: nextUpItems.firstOrNull() ?: tabItems?.firstOrNull()
                            } else {
                                null
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            if (errorMessage != null) {
                                item {
                                    ErrorBanner(message = errorMessage!!, onRetry = { loadContent(currentLibId, activeQuery) })
                                }
                            }

                            if (heroItem != null) {
                                item {
                                    val heroImage = if (heroItem.backdropImageTags.isNotEmpty()) {
                                        container.jellyfinApi.buildBackdropImageUrl(onlineUrl, heroItem.id, 960)
                                    } else {
                                        container.jellyfinApi.buildPrimaryImageUrl(onlineUrl, heroItem.id, 720)
                                    }
                                    WatchHeroCard(
                                        item = heroItem,
                                        imageUrl = heroImage,
                                        isResume = heroItem.playbackProgressFraction > 0f,
                                        compactHeight = isCompactHeight,
                                        onPlay = {
                                            if (heroItem.isPlayable) {
                                                val playTitle = if (!heroItem.seriesName.isNullOrBlank()) {
                                                    "${heroItem.seriesName} • S${heroItem.parentIndexNumber ?: 0}E${heroItem.indexNumber ?: 0} ${heroItem.name}"
                                                } else {
                                                    heroItem.name
                                                }
                                                onPlayItem(heroItem.id, playTitle)
                                            } else {
                                                onOpenItem(heroItem.id)
                                            }
                                        },
                                        onOpenDetails = { onOpenItem(heroItem.id) },
                                    )
                                }
                            }

                            val railResume = if (heroItem != null && resumeItems.firstOrNull()?.id == heroItem.id && resumeItems.size > 1) {
                                resumeItems.drop(1)
                            } else if (heroItem != null && resumeItems.firstOrNull()?.id == heroItem.id) {
                                emptyList()
                            } else {
                                resumeItems
                            }

                            if (railResume.isNotEmpty() && currentLibId == null && activeQuery.isBlank()) {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        SectionHeader(title = stringResource(R.string.dashboard_continue_watching))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            items(railResume, key = { "resume_${it.id}" }) { item ->
                                                ResumeRowItem(
                                                    item = item,
                                                    imageUrl = container.jellyfinApi.buildPrimaryImageUrl(onlineUrl, item.id, 480),
                                                    onOpenDetails = { onOpenItem(item.id) },
                                                    onPlay = {
                                                        val playTitle = if (!item.seriesName.isNullOrBlank()) {
                                                            "${item.seriesName} • S${item.parentIndexNumber ?: 0}E${item.indexNumber ?: 0} ${item.name}"
                                                        } else {
                                                            item.name
                                                        }
                                                        onPlayItem(item.id, playTitle)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (nextUpItems.isNotEmpty() && currentLibId == null && activeQuery.isBlank()) {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        SectionHeader(title = stringResource(R.string.jellyfin_next_up))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            items(nextUpItems, key = { "nextup_${it.id}" }) { item ->
                                                ResumeRowItem(
                                                    item = item,
                                                    imageUrl = container.jellyfinApi.buildPrimaryImageUrl(onlineUrl, item.id, 480),
                                                    onOpenDetails = { onOpenItem(item.id) },
                                                    onPlay = {
                                                        val playTitle = if (!item.seriesName.isNullOrBlank()) {
                                                            "${item.seriesName} • S${item.parentIndexNumber ?: 0}E${item.indexNumber ?: 0} ${item.name}"
                                                        } else {
                                                            item.name
                                                        }
                                                        onPlayItem(item.id, playTitle)
                                                    },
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
                                    currentLibId != null -> libraries.firstOrNull { it.id == currentLibId }?.localizedLibraryLabel()
                                        ?: stringResource(R.string.nav_watch)
                                    else -> stringResource(R.string.jellyfin_recently_added)
                                }
                                SectionHeader(title = sectionTitle)
                            }

                            if (tabItems == null && errorMessage == null) {
                                item {
                                    PosterSkeletonGrid(rows = 2, columns = posterColumns)
                                }
                            } else if (tabItems != null && tabItems.isEmpty()) {
                                item {
                                    val emptyRes = when {
                                        activeQuery.isNotBlank() -> R.string.jellyfin_search_empty
                                        currentLibId == FAVORITES_TAB_ID -> R.string.jellyfin_favorites_empty
                                        currentLibId == COLLECTIONS_TAB_ID -> R.string.jellyfin_collections_empty
                                        else -> R.string.jellyfin_library_empty
                                    }
                                    CinematicEmptyState(
                                        icon = Icons.Rounded.Movie,
                                        title = stringResource(emptyRes),
                                    )
                                }
                            } else if (tabItems != null) {
                                val rows = tabItems.chunked(posterColumns)
                                items(rows) { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        for (item in rowItems) {
                                            JellyfinPosterTile(
                                                item = item,
                                                posterUrl = container.jellyfinApi.buildPrimaryImageUrl(onlineUrl, item.id, 340),
                                                onClick = { onOpenItem(item.id) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        repeat(posterColumns - rowItems.size) {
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

    pendingDeleteOffline?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDeleteOffline = null },
            title = { Text(stringResource(R.string.offline_delete_title)) },
            text = { Text(stringResource(R.string.offline_delete_confirm, entry.title)) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteOffline = null
                        container.offlineDownloads.cancelOrDelete(entry.itemId)
                    },
                ) {
                    Text(stringResource(R.string.action_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteOffline = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun WatchHeroCard(
    item: JellyfinItem,
    imageUrl: String,
    isResume: Boolean,
    compactHeight: Boolean = false,
    onPlay: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compactHeight) 168.dp else 216.dp)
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
                text = if (isResume) {
                    stringResource(R.string.dashboard_continue_watching)
                } else {
                    stringResource(R.string.jellyfin_latest)
                },
                tint = PrimaryVioletSoft,
            )
            item.communityRating?.takeIf { it > 0.0 }?.let { rating ->
                GlassMetaChip(
                    text = String.format(Locale.US, "%.1f", rating),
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.seriesName ?: item.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaParts = buildList {
                    if (item.seriesName != null) {
                        add("S${item.parentIndexNumber ?: 0}E${item.indexNumber ?: 0} • ${item.name}")
                    } else {
                        item.productionYear?.let { add(it.toString()) }
                        val rt = formatTicksDuration(item.runTimeTicks)
                        if (rt.isNotBlank()) add(rt)
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (item.playbackProgressFraction > 0f) {
                CinematicProgressBar(
                    progress = item.playbackProgressFraction,
                    color = PrimaryViolet,
                    endColor = SecondaryCyan,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    height = 4.dp,
                )
            }

            val resumeTicks = item.userData?.playbackPositionTicks ?: 0L
            val ctaLabel = if (isResume && resumeTicks > 300_000_000L) {
                stringResource(R.string.jellyfin_resume, formatTicksDuration(resumeTicks))
            } else {
                stringResource(R.string.jellyfin_play_now)
            }
            Button(
                onClick = onPlay,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryViolet,
                    contentColor = Color.White,
                ),
                modifier = Modifier.height(40.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun OfflineMediaRowCard(
    entry: OfflineMediaEntry,
    onOpenDetails: () -> Unit,
    onPlay: () -> Unit,
    onRetry: (() -> Unit)? = null,
    onDelete: () -> Unit,
) {
    val isReady = entry.status == OfflineDownloadStatus.COMPLETED
    CinematicCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        onClick = onOpenDetails,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(62.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(10.dp))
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
                    val playInteraction = remember { MutableInteractionSource() }
                    val playScale = rememberPressScale(playInteraction, pressedScale = 0.86f)
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .graphicsLayer {
                                scaleX = playScale
                                scaleY = playScale
                            }
                            .size(34.dp)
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
                            Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.jellyfin_play_now),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.subtitle.isNotBlank()) {
                    Text(
                        entry.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                when (entry.status) {
                    OfflineDownloadStatus.COMPLETED -> {
                        Text(
                            text = stringResource(R.string.offline_saved_size, formatBytes(entry.totalBytes)),
                            style = MaterialTheme.typography.labelSmall.tabularNums(),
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
                            style = MaterialTheme.typography.labelSmall.tabularNums(),
                            color = PrimaryVioletSoft,
                        )
                        CinematicProgressBar(
                            progress = entry.progress,
                            color = PrimaryViolet,
                            endColor = SecondaryCyan,
                            height = 4.dp,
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
            if (entry.status == OfflineDownloadStatus.FAILED && onRetry != null) {
                IconButton(onClick = onRetry) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_retry),
                        tint = PrimaryVioletSoft,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                val isDownloading = entry.status == OfflineDownloadStatus.DOWNLOADING
                Icon(
                    imageVector = if (isDownloading) Icons.Rounded.Close else Icons.Rounded.Delete,
                    contentDescription = stringResource(
                        if (isDownloading) R.string.action_cancel else R.string.action_remove,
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
    onOpenDetails: () -> Unit,
    onPlay: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .width(204.dp)
            .height(120.dp)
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
                .size(36.dp)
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
                Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.jellyfin_play_now),
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, bottom = 9.dp),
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
                Spacer(Modifier.height(3.dp))
                CinematicProgressBar(
                    progress = item.playbackProgressFraction,
                    color = PrimaryViolet,
                    endColor = SecondaryCyan,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    height = 3.dp,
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
        modifier = modifier.clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val posterShape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(posterShape)
                .background(SurfaceElevated)
                .border(1.dp, HairlineLight, posterShape),
        ) {
            MediarrAsyncImage(
                model = posterUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            val rating = item.communityRating
            if (rating != null && rating > 0.0) {
                GlassMetaChip(
                    text = String.format(Locale.US, "%.1f", rating),
                    icon = Icons.Rounded.Star,
                    tint = WarningAmber,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                )
            }
            if (item.userData?.played == true) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(22.dp)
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
            if (item.playbackProgressFraction > 0f) {
                CinematicProgressBar(
                    progress = item.playbackProgressFraction,
                    color = PrimaryViolet,
                    endColor = SecondaryCyan,
                    trackColor = Color.Black.copy(alpha = 0.45f),
                    height = 3.dp,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
        Text(
            text = item.name,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        item.productionYear?.let { year ->
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.labelSmall.tabularNums(),
                color = TextSecondary,
            )
        }
    }
}
