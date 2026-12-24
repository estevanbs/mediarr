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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.components.PosterSkeletonGrid
import com.mediarr.app.ui.components.SectionHeader
import com.mediarr.app.ui.components.ServiceNotConfiguredCard
import com.mediarr.app.ui.components.directionalTabTransition
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.OutlineSubtle
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import java.util.Locale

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
    var libraries by remember { mutableStateOf(cache.jellyfinLibraries) }
    var selectedLibraryId by remember { mutableStateOf<String?>(null) }
    var resumeItems by remember { mutableStateOf(cache.jellyfinResumeItems) }
    var itemsByKey by remember {
        mutableStateOf<Map<String, List<JellyfinItem>>>(cache.jellyfinItemsByKey.toMap())
    }
    var searchQuery by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun cacheKey(libraryId: String?, query: String): String = "${libraryId ?: "latest"}|${query.trim()}"

    // Inline login state if user hasn't signed in yet
    var loginUser by remember(svcConfig.username) { mutableStateOf(svcConfig.username) }
    var loginPass by remember(svcConfig.password) { mutableStateOf(svcConfig.password) }
    var isLoggingIn by remember { mutableStateOf(false) }

    val hasAuth = svcConfig.userId.isNotBlank() &&
        (svcConfig.accessToken.isNotBlank() || svcConfig.apiKey.isNotBlank())

    fun loadContent(libraryId: String? = selectedLibraryId, query: String = activeQuery) {
        if (baseUrl == null || !hasAuth) return
        val key = cacheKey(libraryId, query)
        scope.launch {
            errorMessage = null

            val viewsRes = container.jellyfinApi.getLibraries(baseUrl, svcConfig, svcConfig.userId)
            if (viewsRes is ApiResult.Success) {
                libraries = viewsRes.data
                cache.jellyfinLibraries = viewsRes.data
            }

            if (query.isBlank() && libraryId == null) {
                val resumeRes = container.jellyfinApi.getResumeItems(baseUrl, svcConfig, svcConfig.userId)
                if (resumeRes is ApiResult.Success) {
                    resumeItems = resumeRes.data
                    cache.jellyfinResumeItems = resumeRes.data
                }
                val latestRes = container.jellyfinApi.getLatestItems(baseUrl, svcConfig, svcConfig.userId, limit = 30)
                when (latestRes) {
                    is ApiResult.Success -> {
                        cache.jellyfinItemsByKey[key] = latestRes.data
                        itemsByKey = itemsByKey + (key to latestRes.data)
                    }
                    is ApiResult.Error -> errorMessage = latestRes.message
                }
            } else {
                val listRes = container.jellyfinApi.getLibraryItems(
                    baseUrl = baseUrl,
                    config = svcConfig,
                    userId = svcConfig.userId,
                    parentId = libraryId,
                    searchTerm = query.takeIf { it.isNotBlank() },
                    limit = 60,
                )
                when (listRes) {
                    is ApiResult.Success -> {
                        cache.jellyfinItemsByKey[key] = listRes.data
                        itemsByKey = itemsByKey + (key to listRes.data)
                    }
                    is ApiResult.Error -> errorMessage = listRes.message
                }
            }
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
                                Icon(Icons.Rounded.Cast, contentDescription = "Remote control devices")
                            }
                        }
                        IconButton(onClick = { loadContent() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.jellyfin_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        Row {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = {
                                    searchQuery = ""
                                    activeQuery = ""
                                    loadContent(selectedLibraryId, "")
                                }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                                }
                            }
                            IconButton(onClick = {
                                activeQuery = searchQuery.trim()
                                loadContent(selectedLibraryId, activeQuery)
                            }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (libraries.isNotEmpty()) {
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
            }

            val libraryOrder = remember(libraries) { listOf<String?>(null) + libraries.map { it.id } }
            AnimatedContent(
                targetState = selectedLibraryId,
                transitionSpec = {
                    val fromIdx = libraryOrder.indexOf(initialState).coerceAtLeast(0)
                    val toIdx = libraryOrder.indexOf(targetState).coerceAtLeast(0)
                    directionalTabTransition(forward = toIdx >= fromIdx)
                },
                label = "jellyfinLibrarySwitch",
                modifier = Modifier.weight(1f),
            ) { currentLibId ->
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

                    item {
                        val sectionTitle = when {
                            activeQuery.isNotBlank() -> stringResource(R.string.jellyfin_search_results)
                            currentLibId != null -> libraries.firstOrNull { it.id == currentLibId }?.name ?: "Library"
                            else -> stringResource(R.string.jellyfin_recently_added)
                        }
                        SectionHeader(title = sectionTitle)
                    }

                    if (tabItems == null) {
                        item {
                            PosterSkeletonGrid(rows = 3, columns = 3)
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
                if (item.seriesName != null) {
                    Text(
                        text = "S${item.parentIndexNumber ?: 0}E${item.indexNumber ?: 0} ${item.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
            .clip(RoundedCornerShape(12.dp))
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
