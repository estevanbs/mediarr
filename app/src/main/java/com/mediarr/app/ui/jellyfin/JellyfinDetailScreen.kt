package com.mediarr.app.ui.jellyfin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tv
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyfinPerson
import com.mediarr.app.core.model.JellyfinSessionInfo
import com.mediarr.app.core.model.JellyfinUserData
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.formatBytes
import com.mediarr.app.data.api.formatTicksDuration
import com.mediarr.app.data.offline.OfflineDownloadStatus
import com.mediarr.app.data.offline.isOnUnmeteredNetwork
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.MediarrAsyncImage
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JellyfinDetailScreen(
    container: AppContainer,
    config: ServerConfig,
    itemId: String,
    onBack: () -> Unit,
    onPlayItem: (itemId: String, title: String) -> Unit,
    onOpenRemote: (sessionId: String?) -> Unit,
    onOpenItem: (itemId: String) -> Unit = {},
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
    val svcConfig = config.serviceConfig(ServiceType.JELLYFIN)
    val offlineMap by container.offlineDownloads.downloads.collectAsState()

    var item by remember { mutableStateOf<JellyfinItem?>(null) }
    var seasons by remember { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var selectedSeasonId by remember { mutableStateOf<String?>(null) }
    var episodes by remember { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var togglingPlayed by remember { mutableStateOf(false) }
    var togglingFavorite by remember { mutableStateOf(false) }
    var subActionBusy by remember { mutableStateOf(false) }
    var showManualSubDialog by remember { mutableStateOf(false) }
    var selectedActor by remember { mutableStateOf<JellyfinPerson?>(null) }
    var actorItems by remember { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var loadingActorItems by remember { mutableStateOf(false) }

    fun openActorCredits(person: JellyfinPerson) {
        val url = baseUrl ?: return
        if (person.id.isBlank()) return
        selectedActor = person
        loadingActorItems = true
        actorItems = emptyList()
        scope.launch {
            when (val res = container.jellyfinApi.getItemsByPerson(url, svcConfig, svcConfig.userId, person.id)) {
                is ApiResult.Success -> actorItems = res.data
                is ApiResult.Error -> snackbarHostState.showSnackbar(res.message)
            }
            loadingActorItems = false
        }
    }

    fun toggleFavorite() {
        val current = item ?: return
        val url = baseUrl ?: return
        if (togglingFavorite) return
        val targetFav = !(current.userData?.isFavorite ?: false)
        togglingFavorite = true
        scope.launch {
            when (val res = container.jellyfinApi.setFavoriteStatus(url, svcConfig, svcConfig.userId, current.id, targetFav)) {
                is ApiResult.Success -> {
                    val prev = current.userData ?: JellyfinUserData()
                    item = current.copy(userData = prev.copy(isFavorite = targetFav))
                    val msgRes = if (targetFav) R.string.jellyfin_favorited_msg else R.string.jellyfin_unfavorited_msg
                    snackbarHostState.showSnackbar(resources.getString(msgRes))
                }
                is ApiResult.Error -> snackbarHostState.showSnackbar(res.message)
            }
            togglingFavorite = false
        }
    }

    fun canStartOfflineDownload(): Boolean {
        if (config.wifiOnlyDownloads && !isOnUnmeteredNetwork(context)) {
            scope.launch {
                snackbarHostState.showSnackbar(resources.getString(R.string.offline_wifi_only_blocked))
            }
            return false
        }
        return true
    }

    fun toggleWatched() {
        val current = item ?: return
        val url = baseUrl ?: return
        if (togglingPlayed) return
        val targetPlayed = !(current.userData?.played ?: false)
        togglingPlayed = true
        scope.launch {
            when (val res = container.jellyfinApi.setPlayedStatus(url, svcConfig, svcConfig.userId, current.id, targetPlayed)) {
                is ApiResult.Success -> {
                    val prevUserData = current.userData ?: JellyfinUserData()
                    item = current.copy(userData = prevUserData.copy(played = targetPlayed))
                    val msgRes = if (targetPlayed) R.string.jellyfin_marked_watched else R.string.jellyfin_marked_unwatched
                    snackbarHostState.showSnackbar(resources.getString(msgRes))
                }
                is ApiResult.Error -> snackbarHostState.showSnackbar(res.message)
            }
            togglingPlayed = false
        }
    }

    // Cast-to-device picker state
    var castTargetItem by remember { mutableStateOf<JellyfinItem?>(null) }
    var castSessions by remember { mutableStateOf<List<JellyfinSessionInfo>>(emptyList()) }
    var isLoadingCastSessions by remember { mutableStateOf(false) }

    fun openCastPicker(target: JellyfinItem) {
        if (baseUrl == null) return
        castTargetItem = target
        isLoadingCastSessions = true
        scope.launch {
            when (val res = container.jellyfinApi.getControllableSessions(baseUrl, svcConfig, svcConfig.userId)) {
                is ApiResult.Success -> castSessions = res.data
                is ApiResult.Error -> {
                    castSessions = emptyList()
                    snackbarHostState.showSnackbar("Unable to fetch devices: ${res.message}")
                }
            }
            isLoadingCastSessions = false
        }
    }

    fun loadEpisodes(seriesId: String, seasonId: String?) {
        if (baseUrl == null) return
        scope.launch {
            val epRes = container.jellyfinApi.getEpisodes(baseUrl, svcConfig, svcConfig.userId, seriesId, seasonId)
            if (epRes is ApiResult.Success) {
                episodes = epRes.data
            }
        }
    }

    LaunchedEffect(itemId, baseUrl) {
        if (baseUrl == null || svcConfig.userId.isBlank()) {
            errorMessage = resources.getString(R.string.jellyfin_not_configured)
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        errorMessage = null
        when (val detail = container.jellyfinApi.getItemDetail(baseUrl, svcConfig, svcConfig.userId, itemId)) {
            is ApiResult.Success -> {
                item = detail.data
                if (detail.data.isSeries) {
                    val seasonsRes = container.jellyfinApi.getSeasons(baseUrl, svcConfig, svcConfig.userId, itemId)
                    if (seasonsRes is ApiResult.Success) {
                        seasons = seasonsRes.data
                        val firstId = seasonsRes.data.firstOrNull()?.id
                        selectedSeasonId = firstId
                        loadEpisodes(itemId, firstId)
                    }
                }
            }
            is ApiResult.Error -> errorMessage = detail.message
        }
        isLoading = false
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = item?.name ?: stringResource(R.string.jellyfin_details),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    val currentMedia = item
                    if (currentMedia != null) {
                        val isFav = currentMedia.userData?.isFavorite == true
                        IconButton(onClick = ::toggleFavorite, enabled = !togglingFavorite) {
                            Icon(
                                imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = stringResource(
                                    if (isFav) R.string.jellyfin_remove_favorite else R.string.jellyfin_add_favorite
                                ),
                                tint = if (isFav) ErrorRose else Color.White,
                            )
                        }
                        val isWatched = currentMedia.userData?.played == true
                        IconButton(onClick = ::toggleWatched, enabled = !togglingPlayed) {
                            Icon(
                                imageVector = if (isWatched) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                                contentDescription = stringResource(
                                    if (isWatched) R.string.jellyfin_mark_unwatched else R.string.jellyfin_mark_watched
                                ),
                                tint = if (isWatched) SuccessGreen else Color.White,
                            )
                        }
                    }
                    IconButton(onClick = { onOpenRemote(null) }) {
                        Icon(Icons.Rounded.SettingsRemote, contentDescription = "Remote Control")
                    }
                },
            )
        },
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        if (errorMessage != null || item == null || baseUrl == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
            ) {
                ErrorBanner(message = errorMessage ?: stringResource(R.string.jellyfin_unable_to_load))
            }
            return@Scaffold
        }

        val media = item!!
        val badges = remember(media) { media.mediaBadges() }
        val actors = remember(media) { media.distinctActors(limit = 16) }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(SurfaceElevated),
                ) {
                    MediarrAsyncImage(
                        model = if (media.backdropImageTags.isNotEmpty()) {
                            container.jellyfinApi.buildBackdropImageUrl(baseUrl, media.id)
                        } else {
                            container.jellyfinApi.buildPrimaryImageUrl(baseUrl, media.id, 720)
                        },
                        contentDescription = media.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, ObsidianBg),
                                    startY = 120f,
                                )
                            ),
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        MediarrAsyncImage(
                            model = container.jellyfinApi.buildPrimaryImageUrl(baseUrl, media.id, 300),
                            contentDescription = media.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(84.dp)
                                .height(124.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = media.name,
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                media.productionYear?.let {
                                    Text("$it", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                val runtime = formatTicksDuration(media.runTimeTicks)
                                if (runtime.isNotBlank()) {
                                    Text(runtime, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                media.communityRating?.let { r ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Star, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text(String.format(Locale.US, "%.1f", r), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            if (media.genres.isNotEmpty()) {
                                Text(
                                    text = media.genres.take(4).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (media.isPlayable) {
                item {
                    val resumeTicks = media.userData?.playbackPositionTicks ?: 0L
                    val playLabel = if (resumeTicks > 300_000_000L) {
                        stringResource(R.string.jellyfin_resume, formatTicksDuration(resumeTicks))
                    } else {
                        stringResource(R.string.jellyfin_play_now)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onPlayItem(media.id, media.name) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = playLabel,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = { openCastPicker(media) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Cast, contentDescription = stringResource(R.string.jellyfin_cast_to_device))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.jellyfin_cast),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    val offlineEntry = offlineMap[media.id]
                    val startedMsg = stringResource(R.string.offline_download_started, media.name)
                    val cancelledMsg = stringResource(R.string.offline_download_cancelled, media.name)
                    val deletedMsg = stringResource(R.string.offline_download_removed, media.name)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (offlineEntry?.status) {
                            OfflineDownloadStatus.COMPLETED -> {
                                OutlinedButton(
                                    onClick = { onPlayItem(media.id, media.name) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.OfflinePin, contentDescription = null, tint = SuccessGreen)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        stringResource(R.string.offline_saved_size, formatBytes(offlineEntry.totalBytes)),
                                        color = SuccessGreen,
                                    )
                                }
                                IconButton(onClick = {
                                    container.offlineDownloads.cancelOrDelete(media.id)
                                    scope.launch { snackbarHostState.showSnackbar(deletedMsg) }
                                }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_remove), tint = TextSecondary)
                                }
                            }
                            OfflineDownloadStatus.DOWNLOADING -> {
                                val pct = (offlineEntry.progress * 100).toInt()
                                val progressLabel = if (offlineEntry.totalBytes > 0L) {
                                    stringResource(
                                        R.string.offline_downloading_pct_size,
                                        pct,
                                        formatBytes(offlineEntry.downloadedBytes),
                                        formatBytes(offlineEntry.totalBytes),
                                    )
                                } else {
                                    stringResource(R.string.offline_downloading_pct, pct)
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = progressLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PrimaryViolet,
                                    )
                                    LinearProgressIndicator(
                                        progress = { offlineEntry.progress },
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                        color = PrimaryViolet,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        container.offlineDownloads.cancelOrDelete(media.id)
                                        scope.launch { snackbarHostState.showSnackbar(cancelledMsg) }
                                    },
                                ) {
                                    Text(stringResource(R.string.action_cancel), maxLines = 1, softWrap = false)
                                }
                            }
                            else -> {
                                val fileSize = media.primaryFileSizeBytes
                                val downloadLabel = if (fileSize != null && fileSize > 0L) {
                                    stringResource(R.string.offline_download_button_size, formatBytes(fileSize))
                                } else {
                                    stringResource(R.string.offline_download_button)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (canStartOfflineDownload()) {
                                            container.offlineDownloads.startDownload(
                                                baseUrl = baseUrl,
                                                svcConfig = svcConfig,
                                                item = media,
                                                preferredSubLang = config.preferredSubtitleLanguage,
                                            )
                                            scope.launch { snackbarHostState.showSnackbar(startedMsg) }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(downloadLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            val tagline = media.taglines.firstOrNull()?.takeIf { it.isNotBlank() }
            if (tagline != null) {
                item {
                    Text(
                        text = tagline,
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = PrimaryViolet,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            if (badges.isNotEmpty()) {
                item {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        badges.forEach { badge ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SurfaceElevated,
                                modifier = Modifier.border(1.dp, OutlineSubtle, RoundedCornerShape(8.dp)),
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            val bazarrReady = config.isConfigured(ServiceType.BAZARR)
            val lingarrReady = config.isConfigured(ServiceType.LINGARR)
            if (bazarrReady || lingarrReady) {
                item {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (bazarrReady) {
                            OutlinedButton(
                                enabled = !subActionBusy,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                onClick = {
                                    subActionBusy = true
                                    scope.launch {
                                        val msg = triggerBazarrSubtitleSearch(
                                            context = context,
                                            container = container,
                                            config = config,
                                            title = media.name,
                                            isSeriesOrEpisode = media.isSeries || media.type.equals("Episode", ignoreCase = true),
                                            seriesName = media.seriesName,
                                            preferredLanguage = config.preferredSubtitleLanguage,
                                        )
                                        subActionBusy = false
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.sub_action_bazarr))
                            }
                            OutlinedButton(
                                enabled = !subActionBusy,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                onClick = {
                                    subActionBusy = true
                                    scope.launch {
                                        val msg = triggerBazarrSubtitleSync(
                                            context = context,
                                            container = container,
                                            config = config,
                                            title = media.name,
                                            isSeriesOrEpisode = media.isSeries || media.type.equals("Episode", ignoreCase = true),
                                            seriesName = media.seriesName,
                                            seasonNumber = media.parentIndexNumber,
                                            episodeNumber = media.indexNumber,
                                            preferredLanguage = config.preferredSubtitleLanguage,
                                        )
                                        subActionBusy = false
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.sub_action_sync_bazarr))
                            }
                            OutlinedButton(
                                enabled = !subActionBusy,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                onClick = { showManualSubDialog = true },
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.List, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.sub_action_pick_bazarr))
                            }
                        }
                        if (lingarrReady) {
                            OutlinedButton(
                                enabled = !subActionBusy,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                onClick = {
                                    subActionBusy = true
                                    scope.launch {
                                        val target = config.preferredSubtitleLanguage
                                            .takeIf { it.isNotBlank() && !it.equals(SUBTITLE_PREF_OFF, ignoreCase = true) }
                                            ?: Locale.getDefault().language
                                        val msg = triggerLingarrTranslation(
                                            context = context,
                                            container = container,
                                            config = config,
                                            title = media.name,
                                            isSeriesOrEpisode = media.isSeries || media.type.equals("Episode", ignoreCase = true),
                                            seriesName = media.seriesName,
                                            targetLanguage = target,
                                        )
                                        subActionBusy = false
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.sub_action_lingarr))
                            }
                        }
                    }
                }
            }

            if (!media.overview.isNullOrBlank()) {
                item {
                    Text(
                        text = media.overview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            if (actors.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.jellyfin_cast_section),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(actors, key = { idx, person -> "${idx}_${person.id}_${person.name}" }) { _, person ->
                                JellyfinCastCard(
                                    person = person,
                                    imageUrl = if (person.id.isNotBlank() && !person.primaryImageTag.isNullOrBlank()) {
                                        container.jellyfinApi.buildPrimaryImageUrl(baseUrl, person.id, 185)
                                    } else {
                                        null
                                    },
                                    onClick = { openActorCredits(person) },
                                )
                            }
                        }
                    }
                }
            }

            if (media.isSeries && seasons.isNotEmpty()) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(seasons, key = { it.id }) { season ->
                            FilterChip(
                                selected = selectedSeasonId == season.id,
                                onClick = {
                                    selectedSeasonId = season.id
                                    loadEpisodes(media.id, season.id)
                                },
                                label = { Text(season.name) },
                            )
                        }
                    }
                }

                if (episodes.isNotEmpty()) {
                    item {
                        val pendingEpisodes = episodes.filter { ep ->
                            val st = offlineMap[ep.id]?.status
                            st != OfflineDownloadStatus.COMPLETED && st != OfflineDownloadStatus.DOWNLOADING
                        }
                        val allSaved = episodes.all { offlineMap[it.id]?.status == OfflineDownloadStatus.COMPLETED }
                        val pendingBytes = pendingEpisodes.sumOf { it.primaryFileSizeBytes ?: 0L }
                        val seasonBtnLabel = when {
                            allSaved -> stringResource(R.string.offline_season_all_saved)
                            pendingBytes > 0L -> stringResource(R.string.offline_download_season_size, formatBytes(pendingBytes))
                            else -> stringResource(R.string.offline_download_season)
                        }
                        OutlinedButton(
                            enabled = !allSaved && pendingEpisodes.isNotEmpty(),
                            onClick = {
                                if (canStartOfflineDownload()) {
                                    val prepared = pendingEpisodes.map { ep ->
                                        ep.copy(seriesName = ep.seriesName ?: media.name)
                                    }
                                    val started = container.offlineDownloads.startBatchDownload(
                                        baseUrl = baseUrl,
                                        svcConfig = svcConfig,
                                        items = prepared,
                                        preferredSubLang = config.preferredSubtitleLanguage,
                                    )
                                    if (started > 0) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                resources.getString(R.string.offline_season_started, started)
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Icon(
                                imageVector = if (allSaved) Icons.Rounded.OfflinePin else Icons.Rounded.Download,
                                contentDescription = null,
                                tint = if (allSaved) SuccessGreen else PrimaryViolet,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = seasonBtnLabel,
                                color = if (allSaved) SuccessGreen else Color.Unspecified,
                            )
                        }
                    }
                }

                items(episodes, key = { it.id }) { ep ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                val title = "${media.name} • S${ep.parentIndexNumber ?: 0}E${ep.indexNumber ?: 0} ${ep.name}"
                                onPlayItem(ep.id, title)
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
                            Box(
                                modifier = Modifier
                                    .width(106.dp)
                                    .height(62.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1F2937)),
                            ) {
                                MediarrAsyncImage(
                                    model = container.jellyfinApi.buildPrimaryImageUrl(baseUrl, ep.id, 300),
                                    contentDescription = ep.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (ep.playbackProgressFraction > 0f) {
                                    LinearProgressIndicator(
                                        progress = { ep.playbackProgressFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .align(Alignment.BottomCenter),
                                        color = PrimaryViolet,
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "E${ep.indexNumber ?: 0} • ${ep.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (ep.userData?.played == true) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Watched",
                                            tint = SuccessGreen,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                if (!ep.overview.isNullOrBlank()) {
                                    Text(
                                        text = ep.overview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            val epOffline = offlineMap[ep.id]
                            val epFileSize = ep.primaryFileSizeBytes
                            val epStartedMsg = stringResource(R.string.offline_download_started, ep.name)
                            val epCancelledMsg = stringResource(R.string.offline_download_cancelled, ep.name)
                            val epRemovedMsg = stringResource(R.string.offline_download_removed, ep.name)
                            Spacer(Modifier.width(8.dp))
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                IconButton(
                                    onClick = {
                                        when (epOffline?.status) {
                                            OfflineDownloadStatus.DOWNLOADING -> {
                                                container.offlineDownloads.cancelOrDelete(ep.id)
                                                scope.launch { snackbarHostState.showSnackbar(epCancelledMsg) }
                                            }
                                            OfflineDownloadStatus.COMPLETED -> {
                                                container.offlineDownloads.cancelOrDelete(ep.id)
                                                scope.launch { snackbarHostState.showSnackbar(epRemovedMsg) }
                                            }
                                            else -> {
                                                if (canStartOfflineDownload()) {
                                                    container.offlineDownloads.startDownload(
                                                        baseUrl = baseUrl,
                                                        svcConfig = svcConfig,
                                                        item = ep.copy(seriesName = ep.seriesName ?: media.name),
                                                        preferredSubLang = config.preferredSubtitleLanguage,
                                                    )
                                                    scope.launch { snackbarHostState.showSnackbar(epStartedMsg) }
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    when (epOffline?.status) {
                                        OfflineDownloadStatus.COMPLETED -> Icon(
                                            imageVector = Icons.Rounded.OfflinePin,
                                            contentDescription = stringResource(R.string.offline_badge),
                                            tint = SuccessGreen,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        OfflineDownloadStatus.DOWNLOADING -> Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.size(22.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                progress = { epOffline.progress },
                                                modifier = Modifier.size(22.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.action_cancel),
                                                tint = TextSecondary,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                        else -> Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = stringResource(R.string.offline_download_button),
                                            tint = TextSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                val epSizeLabel = when (epOffline?.status) {
                                    OfflineDownloadStatus.COMPLETED -> formatBytes(epOffline.totalBytes)
                                    OfflineDownloadStatus.DOWNLOADING -> epOffline.totalBytes
                                        .takeIf { it > 0L }
                                        ?.let { formatBytes(it) }
                                        ?: epFileSize?.let { formatBytes(it) }
                                    else -> epFileSize?.let { formatBytes(it) }
                                }
                                if (!epSizeLabel.isNullOrBlank()) {
                                    Text(
                                        text = epSizeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (epOffline?.status == OfflineDownloadStatus.COMPLETED) {
                                            SuccessGreen
                                        } else {
                                            TextSecondary
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { openCastPicker(ep) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cast,
                                    contentDescription = "Cast episode",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    castTargetItem?.let { target ->
        AlertDialog(
            onDismissRequest = { castTargetItem = null },
            title = { Text(stringResource(R.string.jellyfin_cast_to_device)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = target.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    if (isLoadingCastSessions) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (castSessions.isEmpty()) {
                        Text(
                            text = stringResource(R.string.jellyfin_no_cast_devices),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        castSessions.forEach { session ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val url = baseUrl ?: return@clickable
                                        val resumeTicks = target.userData?.playbackPositionTicks?.takeIf { it > 0L }
                                        castTargetItem = null
                                        scope.launch {
                                            when (val res = container.jellyfinApi.playOnSession(url, svcConfig, session.id, target.id, resumeTicks)) {
                                                is ApiResult.Success -> onOpenRemote(session.id)
                                                is ApiResult.Error -> snackbarHostState.showSnackbar(
                                                    resources.getString(R.string.jellyfin_cast_failed, res.message)
                                                )
                                            }
                                        }
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, OutlineSubtle, RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Rounded.Tv, contentDescription = null, tint = PrimaryViolet)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(session.displayLabel, style = MaterialTheme.typography.titleMedium)
                                        session.userName?.let {
                                            Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { castTargetItem = null }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    val currentMedia = item
    if (showManualSubDialog && currentMedia != null) {
        BazarrManualSubtitleDialog(
            container = container,
            config = config,
            title = currentMedia.name,
            isSeriesOrEpisode = currentMedia.isSeries || currentMedia.type.equals("Episode", ignoreCase = true),
            seriesName = currentMedia.seriesName,
            seasonNumber = currentMedia.parentIndexNumber,
            episodeNumber = currentMedia.indexNumber,
            onDismiss = { showManualSubDialog = false },
            onResultMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
        )
    }

    selectedActor?.let { actor ->
        AlertDialog(
            onDismissRequest = { selectedActor = null },
            title = { Text(actor.name) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (loadingActorItems) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (actorItems.isEmpty()) {
                        Text(
                            text = stringResource(R.string.actor_credits_empty, actor.name),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        actorItems.forEach { credit ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedActor = null
                                        if (credit.id != itemId) onOpenItem(credit.id)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (baseUrl != null) {
                                    MediarrAsyncImage(
                                        model = container.jellyfinApi.buildPrimaryImageUrl(baseUrl, credit.id, 160),
                                        contentDescription = credit.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(40.dp)
                                            .height(58.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(credit.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = listOfNotNull(credit.productionYear?.toString(), credit.type).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedActor = null }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }
}

@Composable
private fun JellyfinCastCard(
    person: JellyfinPerson,
    imageUrl: String?,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(84.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .width(84.dp)
                .height(106.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceElevated)
                .border(1.dp, OutlineSubtle, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (imageUrl != null) {
                MediarrAsyncImage(
                    model = imageUrl,
                    contentDescription = person.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Text(
            text = person.name,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!person.role.isNullOrBlank()) {
            Text(
                text = person.role,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
