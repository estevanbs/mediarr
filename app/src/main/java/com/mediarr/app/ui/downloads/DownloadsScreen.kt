package com.mediarr.app.ui.downloads

import androidx.annotation.StringRes
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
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
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.MediaListSkeleton
import com.mediarr.app.ui.components.MetricPill
import com.mediarr.app.ui.components.ServiceNotConfiguredCard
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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

    // Auto-refresh every 5 seconds while screen is open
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
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                title = { Text(svcConfig.downloadClientType.displayName) },
                actions = {
                    if (baseUrl != null) {
                        IconButton(onClick = onOpenWebUi) {
                            Icon(Icons.Rounded.Language, contentDescription = "Open Web UI")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (baseUrl != null && svcConfig.enabled) {
                FloatingActionButton(
                    onClick = {
                        newMagnetOrUrl = ""
                        showAddDialog = true
                    },
                    containerColor = PrimaryViolet,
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            snapshot?.summary?.let { summary ->
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricPill(
                            label = stringResource(R.string.downloads_download),
                            value = formatSpeed(summary.downloadSpeedBps),
                            accent = SuccessGreen,
                            modifier = Modifier.weight(1f),
                        )
                        MetricPill(
                            label = stringResource(R.string.downloads_upload),
                            value = formatSpeed(summary.uploadSpeedBps),
                            accent = SecondaryCyan,
                            modifier = Modifier.weight(1f),
                        )
                        MetricPill(
                            label = stringResource(R.string.downloads_active),
                            value = "${summary.activeCount}/${summary.totalCount}",
                            accent = PrimaryViolet,
                            modifier = Modifier.weight(0.85f),
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val r = container.downloadApi.pauseAll(baseUrl, svcConfig)
                                snackbarHostState.showSnackbar(
                                    if (r is ApiResult.Success) resources.getString(R.string.msg_downloads_paused_all)
                                    else (r as ApiResult.Error).message
                                )
                                load()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.downloads_pause_all))
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val r = container.downloadApi.resumeAll(baseUrl, svcConfig)
                                snackbarHostState.showSnackbar(
                                    if (r is ApiResult.Success) resources.getString(R.string.msg_downloads_resumed_all)
                                    else (r as ApiResult.Error).message
                                )
                                load()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.downloads_resume_all))
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DownloadFilter.entries) { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(stringResource(f.labelRes), maxLines = 1, softWrap = false) },
                        )
                    }
                }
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
                    Text(
                        text = stringResource(R.string.downloads_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }

            items(filtered, key = { it.id }) { item ->
                DownloadItemCard(
                    item = item,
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

            item { Spacer(Modifier.height(64.dp)) }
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
                                }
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

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.downloads_remove_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(target.name, style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                            if (r is ApiResult.Success) resources.getString(R.string.msg_downloads_removed, target.name)
                            else (r as ApiResult.Error).message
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
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onTogglePause, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (item.state == DownloadState.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = "Pause/Resume",
                        tint = barColor,
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = TextSecondary)
                }
            }

            LinearProgressIndicator(
                progress = { item.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = barColor,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${(item.progress * 100).toInt()}% • ${formatBytes(item.downloadedBytes)} / ${formatBytes(item.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Text(
                    text = when {
                        item.downloadSpeedBps > 0 -> "↓ ${formatSpeed(item.downloadSpeedBps)} • ${formatEta(item.etaSeconds)}"
                        item.uploadSpeedBps > 0 -> "↑ ${formatSpeed(item.uploadSpeedBps)}"
                        else -> item.state.name.lowercase().replaceFirstChar { it.uppercase() }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = barColor,
                )
            }
        }
    }
}
