package com.mediarr.app.ui.downloads

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.DownloadItem
import com.mediarr.app.core.model.DownloadState
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.DownloadsSnapshot
import com.mediarr.app.data.api.formatBytes
import com.mediarr.app.data.api.formatEta
import com.mediarr.app.data.api.formatSpeed
import com.mediarr.app.ui.adaptiveCardColumns
import com.mediarr.app.ui.components.AnimatedPlayPauseMorphIcon
import com.mediarr.app.ui.components.AnimatedTrashLidIcon
import com.mediarr.app.ui.components.CinematicCard
import com.mediarr.app.ui.components.CinematicEmptyState
import com.mediarr.app.ui.components.CinematicProgressBar
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.GlassIconButton
import com.mediarr.app.ui.components.GlassMetaChip
import com.mediarr.app.ui.components.MediaListSkeleton
import com.mediarr.app.ui.components.SegmentedControlRow
import com.mediarr.app.ui.components.ServiceNotConfiguredCard
import com.mediarr.app.ui.theme.ErrorRose
import com.mediarr.app.ui.theme.HairlineLight
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.PrimaryVioletSoft
import com.mediarr.app.ui.theme.SecondaryCyan
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceDark
import com.mediarr.app.ui.theme.SurfaceHighlight
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import com.mediarr.app.ui.theme.tabularNums
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

private enum class DownloadFilter(@StringRes val labelRes: Int) {
    ALL(R.string.downloads_filter_all),
    ACTIVE(R.string.downloads_filter_active),
    PAUSED(R.string.downloads_filter_paused),
    DONE(R.string.downloads_filter_done),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    container: AppContainer,
    config: ServerConfig,
    onOpenSettings: () -> Unit,
    onOpenWebUi: () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCompactHeight = isLandscape || configuration.screenHeightDp < 500
    val cardColumns = adaptiveCardColumns(configuration.screenWidthDp, isLandscape)
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val baseUrl = config.resolveBaseUrl(ServiceType.DOWNLOADER)
    val svcConfig = config.serviceConfig(ServiceType.DOWNLOADER)

    val cache = container.uiCache
    var snapshot by remember { mutableStateOf<DownloadsSnapshot?>(cache.downloadsSnapshot) }
    var filter by remember { mutableStateOf(DownloadFilter.ALL) }
    var isLoading by remember { mutableStateOf(cache.downloadsSnapshot == null) }
    var isPullRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showAddDialog by remember { mutableStateOf(false) }
    var newMagnetOrUrl by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<DownloadItem?>(null) }
    var deleteWithFiles by remember { mutableStateOf(false) }
    var inspectedItem by remember { mutableStateOf<DownloadItem?>(null) }

    fun load(showSpinner: Boolean = false, userPull: Boolean = false) {
        if (baseUrl == null) {
            isPullRefreshing = false
            return
        }
        scope.launch {
            if (userPull) isPullRefreshing = true
            if (showSpinner && snapshot == null) isLoading = true
            when (val res = container.downloadApi.getSnapshot(baseUrl, svcConfig)) {
                is ApiResult.Success -> {
                    snapshot = res.data
                    cache.downloadsSnapshot = res.data
                    errorMessage = null
                }
                is ApiResult.Error -> errorMessage = res.message
            }
            isLoading = false
            isPullRefreshing = false
        }
    }

    LaunchedEffect(baseUrl, svcConfig.downloadClientType, svcConfig.username, svcConfig.apiKey) {
        if (baseUrl == null || !svcConfig.enabled) return@LaunchedEffect
        load(showSpinner = true)
        while (isActive) {
            delay(5_000L)
            load(showSpinner = false)
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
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
                    text = svcConfig.downloadClientType.displayName,
                    style = if (isCompactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (baseUrl != null) {
                    if (isCompactHeight && svcConfig.enabled) {
                        GlassIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Add download",
                            onClick = {
                                newMagnetOrUrl = ""
                                showAddDialog = true
                            },
                            tint = Color.White,
                            containerColor = PrimaryViolet,
                            size = 36.dp,
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Language,
                        contentDescription = "Open Web UI",
                        onClick = onOpenWebUi,
                        size = if (isCompactHeight) 36.dp else 40.dp,
                    )
                }
            }
        },
        floatingActionButton = {
            if (baseUrl != null && svcConfig.enabled && !isCompactHeight) {
                FloatingActionButton(
                    onClick = {
                        newMagnetOrUrl = ""
                        showAddDialog = true
                    },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = PrimaryViolet,
                    contentColor = Color.White,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add download")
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
                    service = ServiceType.DOWNLOADER,
                    reason = "Configure qBittorrent, Transmission, or SABnzbd in Settings to manage transfers.",
                    onOpenSettings = onOpenSettings,
                )
            }
            return@Scaffold
        }

        val items = snapshot?.items.orEmpty()
        val filtered = items.filter { item ->
            when (filter) {
                DownloadFilter.ALL -> true
                DownloadFilter.ACTIVE -> item.state == DownloadState.DOWNLOADING || item.state == DownloadState.SEEDING
                DownloadFilter.PAUSED -> item.state == DownloadState.PAUSED || item.state == DownloadState.QUEUED
                DownloadFilter.DONE -> item.state == DownloadState.COMPLETED || item.progress >= 0.999f
            }
        }

        PullToRefreshBox(
            isRefreshing = isPullRefreshing,
            onRefresh = { load(showSpinner = false, userPull = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Unified Live Throughput & Control Hero Card
                item {
                    val summary = snapshot?.summary
                    CinematicCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp,
                        accentGlow = if ((summary?.downloadSpeedBps ?: 0L) > 0L) SuccessGreen else SecondaryCyan,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(if (isCompactHeight) 12.dp else 16.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Download,
                                            contentDescription = null,
                                            tint = SuccessGreen,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.downloads_download),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                        )
                                    }
                                    Text(
                                        text = formatSpeed(summary?.downloadSpeedBps ?: 0L),
                                        style = MaterialTheme.typography.headlineSmall.tabularNums(),
                                        color = SuccessGreen,
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Upload,
                                            contentDescription = null,
                                            tint = SecondaryCyan,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.downloads_upload),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                        )
                                    }
                                    Text(
                                        text = formatSpeed(summary?.uploadSpeedBps ?: 0L),
                                        style = MaterialTheme.typography.headlineSmall.tabularNums(),
                                        color = SecondaryCyan,
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.downloads_active),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                    Text(
                                        text = "${summary?.activeCount ?: 0}/${summary?.totalCount ?: items.size}",
                                        style = MaterialTheme.typography.headlineSmall.tabularNums(),
                                        color = PrimaryVioletSoft,
                                    )
                                }
                            }

                            if (!isCompactHeight) {
                                HorizontalDivider(color = HairlineLight)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SurfaceHighlight)
                                        .border(1.dp, HairlineLight, RoundedCornerShape(12.dp))
                                        .clickable {
                                            scope.launch {
                                                val r = container.downloadApi.pauseAll(baseUrl, svcConfig)
                                                snackbarHostState.showSnackbar(
                                                    if (r is ApiResult.Success) {
                                                        resources.getString(R.string.msg_downloads_paused_all)
                                                    } else {
                                                        (r as ApiResult.Error).message
                                                    },
                                                )
                                                load()
                                            }
                                        },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        stringResource(R.string.downloads_pause_all),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary,
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SurfaceHighlight)
                                        .border(1.dp, HairlineLight, RoundedCornerShape(12.dp))
                                        .clickable {
                                            scope.launch {
                                                val r = container.downloadApi.resumeAll(baseUrl, svcConfig)
                                                snackbarHostState.showSnackbar(
                                                    if (r is ApiResult.Success) {
                                                        resources.getString(R.string.msg_downloads_resumed_all)
                                                    } else {
                                                        (r as ApiResult.Error).message
                                                    },
                                                )
                                                load()
                                            }
                                        },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        stringResource(R.string.downloads_resume_all),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    SegmentedControlRow(
                        labels = DownloadFilter.entries.map { stringResource(it.labelRes) },
                        selectedIndex = filter.ordinal,
                        onSelect = { filter = DownloadFilter.entries[it] },
                    )
                }

                if (errorMessage != null) {
                    item { ErrorBanner(message = errorMessage!!, onRetry = { load(showSpinner = true) }) }
                }

                if (snapshot == null && isLoading) {
                    item {
                        MediaListSkeleton(count = 4)
                    }
                } else if (snapshot != null && filtered.isEmpty()) {
                    item {
                        CinematicEmptyState(
                            icon = Icons.Rounded.Download,
                            title = stringResource(R.string.downloads_empty),
                            accent = SecondaryCyan,
                        )
                    }
                }

                if (cardColumns <= 1) {
                    items(filtered, key = { it.id }) { item ->
                        DownloadItemCard(
                            item = item,
                            onClick = { inspectedItem = item },
                            onTogglePause = {
                                scope.launch {
                                    val r = if (item.state == DownloadState.PAUSED) {
                                        container.downloadApi.resumeItem(baseUrl, svcConfig, item.id)
                                    } else {
                                        container.downloadApi.pauseItem(baseUrl, svcConfig, item.id)
                                    }
                                    if (r is ApiResult.Error) snackbarHostState.showSnackbar(r.message)
                                    load()
                                }
                            },
                            onDelete = {
                                deleteWithFiles = false
                                deleteTarget = item
                            },
                        )
                    }
                } else {
                    val rows = filtered.chunked(cardColumns)
                    items(rows, key = { row -> row.joinToString("_") { it.id } }) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            for (item in rowItems) {
                                Box(modifier = Modifier.weight(1f)) {
                                    DownloadItemCard(
                                        item = item,
                                        onClick = { inspectedItem = item },
                                        onTogglePause = {
                                            scope.launch {
                                                val r = if (item.state == DownloadState.PAUSED) {
                                                    container.downloadApi.resumeItem(baseUrl, svcConfig, item.id)
                                                } else {
                                                    container.downloadApi.pauseItem(baseUrl, svcConfig, item.id)
                                                }
                                                if (r is ApiResult.Error) snackbarHostState.showSnackbar(r.message)
                                                load()
                                            }
                                        },
                                        onDelete = {
                                            deleteWithFiles = false
                                            deleteTarget = item
                                        },
                                    )
                                }
                            }
                            repeat(cardColumns - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(92.dp)) }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.downloads_add_title)) },
            text = {
                OutlinedTextField(
                    value = newMagnetOrUrl,
                    onValueChange = { newMagnetOrUrl = it },
                    label = { Text(stringResource(R.string.downloads_add_label)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val url = baseUrl ?: return@Button
                        val link = newMagnetOrUrl.trim()
                        showAddDialog = false
                        scope.launch {
                            val r = container.downloadApi.addUrl(url, svcConfig, link)
                            snackbarHostState.showSnackbar(
                                if (r is ApiResult.Success) {
                                    resources.getString(R.string.msg_downloads_added, svcConfig.downloadClientType.displayName)
                                } else {
                                    (r as ApiResult.Error).message
                                },
                            )
                            load()
                        }
                    },
                    enabled = newMagnetOrUrl.isNotBlank(),
                ) {
                    Text(stringResource(R.string.action_add))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    inspectedItem?.let { target ->
        val liveItem = snapshot?.items.orEmpty().firstOrNull { it.id == target.id } ?: target
        val barColor = when (liveItem.state) {
            DownloadState.DOWNLOADING -> SuccessGreen
            DownloadState.SEEDING, DownloadState.COMPLETED -> SecondaryCyan
            DownloadState.PAUSED, DownloadState.QUEUED -> WarningAmber
            DownloadState.ERROR -> ErrorRose
            else -> PrimaryViolet
        }
        val stateLabel = liveItem.state.name.lowercase().replaceFirstChar { it.uppercase() }
        ModalBottomSheet(
            onDismissRequest = { inspectedItem = null },
            containerColor = SurfaceDark,
            contentColor = TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.downloads_inspector_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    GlassMetaChip(
                        text = stateLabel,
                        tint = barColor,
                        containerColor = barColor.copy(alpha = 0.16f),
                    )
                }

                Text(
                    text = liveItem.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = TextPrimary,
                )

                CinematicProgressBar(
                    progress = liveItem.progress,
                    color = barColor,
                    endColor = if (liveItem.state == DownloadState.DOWNLOADING) SecondaryCyan else barColor,
                    height = 7.dp,
                )

                val statsPairs = buildList {
                    add(
                        resources.getString(R.string.downloads_progress_label) to
                            "${(liveItem.progress * 100).toInt()}% • ${formatBytes(liveItem.downloadedBytes)} / ${formatBytes(liveItem.sizeBytes)}",
                    )
                    add(resources.getString(R.string.downloads_download) to formatSpeed(liveItem.downloadSpeedBps))
                    add(resources.getString(R.string.downloads_upload) to formatSpeed(liveItem.uploadSpeedBps))
                    add(
                        "ETA" to if (liveItem.etaSeconds in 1L..864_000L) formatEta(liveItem.etaSeconds) else "—",
                    )
                    add(
                        resources.getString(R.string.downloads_ratio) to
                            String.format(Locale.US, "%.2f", liveItem.ratio.coerceAtLeast(0.0)),
                    )
                    if (liveItem.category.isNotBlank()) {
                        add(resources.getString(R.string.downloads_category) to liveItem.category)
                    }
                }

                CinematicCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        statsPairs.chunked(2).forEachIndexed { idx, row ->
                            if (idx > 0) HorizontalDivider(color = HairlineLight)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { (label, value) ->
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        Text(
                                            value,
                                            style = MaterialTheme.typography.bodyMedium.tabularNums(),
                                            color = TextPrimary,
                                        )
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val url = baseUrl ?: return@Button
                            scope.launch {
                                val r = if (liveItem.state == DownloadState.PAUSED) {
                                    container.downloadApi.resumeItem(url, svcConfig, liveItem.id)
                                } else {
                                    container.downloadApi.pauseItem(url, svcConfig, liveItem.id)
                                }
                                if (r is ApiResult.Error) snackbarHostState.showSnackbar(r.message)
                                load()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        AnimatedPlayPauseMorphIcon(
                            isPlaying = liveItem.state != DownloadState.PAUSED,
                            tint = Color.White,
                            contentDescription = null,
                            size = 18.dp,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (liveItem.state == DownloadState.PAUSED) {
                                stringResource(R.string.downloads_resume)
                            } else {
                                stringResource(R.string.downloads_pause)
                            },
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Torrent", liveItem.name))
                            val copiedMsg = resources.getString(R.string.downloads_name_copied)
                            inspectedItem = null
                            scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                        },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.downloads_copy_name), maxLines = 1)
                    }
                    IconButton(
                        onClick = {
                            inspectedItem = null
                            deleteWithFiles = false
                            deleteTarget = liveItem
                        },
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_remove), tint = ErrorRose)
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.downloads_remove_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(target.name, style = MaterialTheme.typography.bodyMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { deleteWithFiles = !deleteWithFiles }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = deleteWithFiles, onCheckedChange = { deleteWithFiles = it })
                        Text(stringResource(R.string.downloads_delete_files), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val url = baseUrl ?: return@Button
                    deleteTarget = null
                    scope.launch {
                        val r = container.downloadApi.deleteItem(url, svcConfig, target.id, deleteWithFiles)
                        snackbarHostState.showSnackbar(
                            if (r is ApiResult.Success) {
                                resources.getString(R.string.msg_downloads_removed, target.name)
                            } else {
                                (r as ApiResult.Error).message
                            },
                        )
                        load()
                    }
                }) {
                    Text(stringResource(R.string.action_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadItem,
    onClick: () -> Unit,
    onTogglePause: () -> Unit,
    onDelete: () -> Unit,
) {
    val barColor = when (item.state) {
        DownloadState.DOWNLOADING -> SuccessGreen
        DownloadState.SEEDING, DownloadState.COMPLETED -> SecondaryCyan
        DownloadState.PAUSED, DownloadState.QUEUED -> WarningAmber
        DownloadState.ERROR -> ErrorRose
        else -> PrimaryViolet
    }
    val endColor = when (item.state) {
        DownloadState.DOWNLOADING -> SecondaryCyan
        else -> barColor
    }
    val stateLabel = item.state.name.lowercase().replaceFirstChar { it.uppercase() }

    CinematicCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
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
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    GlassMetaChip(
                        text = stateLabel,
                        tint = barColor,
                        containerColor = barColor.copy(alpha = 0.14f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(barColor.copy(alpha = 0.14f))
                            .clickable(onClick = onTogglePause),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedPlayPauseMorphIcon(
                            isPlaying = item.state != DownloadState.PAUSED,
                            tint = barColor,
                            contentDescription = "Pause/Resume",
                            size = 20.dp,
                        )
                    }
                    var deleteNonce by remember { mutableIntStateOf(0) }
                    IconButton(
                        onClick = {
                            deleteNonce++
                            onDelete()
                        },
                        modifier = Modifier.size(40.dp),
                    ) {
                        AnimatedTrashLidIcon(
                            trigger = deleteNonce,
                            tint = TextSecondary,
                            contentDescription = "Delete",
                            size = 20.dp,
                        )
                    }
                }
            }

            CinematicProgressBar(
                progress = item.progress,
                color = barColor,
                endColor = endColor,
                height = 6.dp,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${(item.progress * 100).toInt()}% • ${formatBytes(item.downloadedBytes)} / ${formatBytes(item.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall.tabularNums(),
                    color = TextSecondary,
                )
                Text(
                    text = when {
                        item.downloadSpeedBps > 0 -> "↓ ${formatSpeed(item.downloadSpeedBps)} • ${formatEta(item.etaSeconds)}"
                        item.uploadSpeedBps > 0 -> "↑ ${formatSpeed(item.uploadSpeedBps)}"
                        else -> stateLabel
                    },
                    style = MaterialTheme.typography.labelSmall.tabularNums(),
                    color = barColor,
                )
            }
        }
    }
}
