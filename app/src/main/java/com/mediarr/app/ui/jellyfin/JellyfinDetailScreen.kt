package com.mediarr.app.ui.jellyfin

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyfinSessionInfo
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.formatBytes
import com.mediarr.app.data.api.formatTicksDuration
import com.mediarr.app.data.offline.OfflineDownloadStatus
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.OutlineSubtle
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JellyfinDetailScreen(
    container: AppContainer,
    config: ServerConfig,
    itemId: String,
    onBack: () -> Unit,
    onPlayItem: (itemId: String, title: String) -> Unit,
    onOpenRemote: (sessionId: String?) -> Unit,
) {
    val context = LocalContext.current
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
            errorMessage = context.getString(R.string.jellyfin_not_configured)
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
                    IconButton(onClick = { onOpenRemote(null) }) {
                        Icon(Icons.Rounded.Cast, contentDescription = "Remote Control")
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
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(R.string.offline_downloading_pct, (offlineEntry.progress * 100).toInt()),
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
                                OutlinedButton(
                                    onClick = {
                                        container.offlineDownloads.startDownload(baseUrl, svcConfig, media)
                                        scope.launch { snackbarHostState.showSnackbar(startedMsg) }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.offline_download_button))
                                }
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
                            val epStartedMsg = stringResource(R.string.offline_download_started, ep.name)
                            val epCancelledMsg = stringResource(R.string.offline_download_cancelled, ep.name)
                            val epRemovedMsg = stringResource(R.string.offline_download_removed, ep.name)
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
                                            container.offlineDownloads.startDownload(
                                                baseUrl,
                                                svcConfig,
                                                ep.copy(seriesName = ep.seriesName ?: media.name),
                                            )
                                            scope.launch { snackbarHostState.showSnackbar(epStartedMsg) }
                                        }
                                    }
                                },
                                modifier = Modifier.size(34.dp),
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
                                                    context.getString(R.string.jellyfin_cast_failed, res.message)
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
}
