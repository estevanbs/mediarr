package com.mediarr.app.ui.jellyseerr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyseerrRequestSelection
import com.mediarr.app.core.model.JellyseerrSeasonInfo
import com.mediarr.app.core.model.JellyseerrServiceDetail
import com.mediarr.app.core.model.JellyseerrServiceServer
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JellyseerrRequestDialog(
    container: AppContainer,
    baseUrl: String,
    svcConfig: ServiceEndpointConfig,
    title: String,
    mediaType: String,
    mediaId: Int,
    overview: String? = null,
    initialSeasons: List<JellyseerrSeasonInfo> = emptyList(),
    onDismiss: () -> Unit,
    onSubmit: (JellyseerrRequestSelection) -> Unit,
) {
    val isTv = mediaType.equals("tv", ignoreCase = true)
    var isLoadingOptions by remember { mutableStateOf(true) }
    var servers by remember { mutableStateOf<List<JellyseerrServiceServer>>(emptyList()) }
    var selectedServerId by remember { mutableStateOf<Int?>(null) }
    var serviceDetail by remember { mutableStateOf<JellyseerrServiceDetail?>(null) }
    var selectedProfileId by remember { mutableStateOf<Int?>(null) }
    var selectedRootFolder by remember { mutableStateOf<String?>(null) }
    var tvSeasons by remember(initialSeasons) {
        mutableStateOf(initialSeasons.filter { it.seasonNumber > 0 })
    }
    var selectAllSeasons by remember { mutableStateOf(true) }
    var pickedSeasons by remember { mutableStateOf<Set<Int>>(emptySet()) }

    LaunchedEffect(baseUrl, mediaType, mediaId) {
        isLoadingOptions = true
        when (val srvRes = container.jellyseerrApi.getServiceServers(baseUrl, svcConfig, mediaType)) {
            is ApiResult.Success -> {
                servers = srvRes.data
                val defaultSrv = srvRes.data.firstOrNull { it.isDefault } ?: srvRes.data.firstOrNull()
                selectedServerId = defaultSrv?.id
            }
            is ApiResult.Error -> servers = emptyList()
        }
        if (isTv && tvSeasons.isEmpty()) {
            val detRes = container.jellyseerrApi.getMediaDetail(baseUrl, svcConfig, "tv", mediaId)
            if (detRes is ApiResult.Success) {
                tvSeasons = detRes.data.seasons.filter { it.seasonNumber > 0 }
            }
        }
        isLoadingOptions = false
    }

    LaunchedEffect(selectedServerId, baseUrl, mediaType) {
        val srvId = selectedServerId ?: return@LaunchedEffect
        when (val det = container.jellyseerrApi.getServiceDetail(baseUrl, svcConfig, mediaType, srvId)) {
            is ApiResult.Success -> {
                serviceDetail = det.data
                val srv = det.data.server
                selectedProfileId = det.data.profiles.firstOrNull { it.id == srv.activeProfileId }?.id
                    ?: det.data.profiles.firstOrNull()?.id
                selectedRootFolder = det.data.rootFolders.firstOrNull { it.path == srv.activeDirectory }?.path
                    ?: det.data.rootFolders.firstOrNull()?.path
                    ?: srv.activeDirectory.takeIf { it.isNotBlank() }
            }
            is ApiResult.Error -> serviceDetail = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.seerr_request_title, title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!overview.isNullOrBlank()) {
                    Text(
                        text = overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (isLoadingOptions) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    if (servers.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.seerr_request_server),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            servers.forEach { srv ->
                                val label = buildString {
                                    append(srv.name.ifBlank { "Server #${srv.id}" })
                                    if (srv.is4k) append(" (4K)")
                                }
                                FilterChip(
                                    selected = selectedServerId == srv.id,
                                    onClick = { selectedServerId = srv.id },
                                    label = { Text(label, maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                    }

                    val profiles = serviceDetail?.profiles.orEmpty()
                    if (profiles.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.seerr_request_profile),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            profiles.forEach { profile ->
                                FilterChip(
                                    selected = selectedProfileId == profile.id,
                                    onClick = { selectedProfileId = profile.id },
                                    label = { Text(profile.name, maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                    }

                    val rootFolders = serviceDetail?.rootFolders.orEmpty()
                    if (rootFolders.size > 1) {
                        Text(
                            text = stringResource(R.string.seerr_request_root_folder),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            rootFolders.forEach { folder ->
                                FilterChip(
                                    selected = selectedRootFolder == folder.path,
                                    onClick = { selectedRootFolder = folder.path },
                                    label = { Text(folder.path, maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                    }

                    if (isTv && tvSeasons.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.seerr_request_seasons),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = selectAllSeasons,
                                onClick = {
                                    selectAllSeasons = true
                                    pickedSeasons = emptySet()
                                },
                                label = { Text(stringResource(R.string.seerr_request_all_seasons)) },
                            )
                            tvSeasons.forEach { s ->
                                val isSelected = !selectAllSeasons && s.seasonNumber in pickedSeasons
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectAllSeasons = false
                                        pickedSeasons = if (s.seasonNumber in pickedSeasons) {
                                            pickedSeasons - s.seasonNumber
                                        } else {
                                            pickedSeasons + s.seasonNumber
                                        }
                                        if (pickedSeasons.isEmpty()) selectAllSeasons = true
                                    },
                                    label = { Text("S${s.seasonNumber}") },
                                )
                            }
                        }
                    }

                    if (servers.isEmpty() && (!isTv || tvSeasons.isEmpty())) {
                        Text(
                            text = stringResource(R.string.seerr_request_no_options),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isLoadingOptions,
                onClick = {
                    val chosenServer = servers.firstOrNull { it.id == selectedServerId }
                    onSubmit(
                        JellyseerrRequestSelection(
                            is4k = chosenServer?.is4k == true,
                            serverId = chosenServer?.id,
                            profileId = selectedProfileId,
                            rootFolder = selectedRootFolder,
                            seasons = if (isTv && !selectAllSeasons && pickedSeasons.isNotEmpty()) {
                                pickedSeasons.sorted()
                            } else {
                                null
                            },
                            allSeasons = selectAllSeasons,
                        )
                    )
                },
            ) {
                Text(stringResource(R.string.seerr_submit_request))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
