package com.mediarr.app.ui.arr

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.R
import com.mediarr.app.core.model.ArrQueueItem
import com.mediarr.app.core.model.ArrRelease
import com.mediarr.app.data.api.formatBytes
import com.mediarr.app.ui.theme.ErrorRose
import com.mediarr.app.ui.theme.OutlineSubtle
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber

@Composable
fun ArrMediaDetailDialog(
    title: String,
    subtitle: String,
    path: String?,
    overview: String?,
    monitored: Boolean,
    releases: List<ArrRelease>?,
    isLoadingReleases: Boolean,
    onToggleMonitored: (Boolean) -> Unit,
    onAutoSearch: () -> Unit,
    onInteractiveSearch: () -> Unit,
    onGrabRelease: (ArrRelease) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = PrimaryViolet)
                if (!path.isNullOrBlank()) {
                    Text(
                        text = path,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!overview.isNullOrBlank()) {
                    Text(
                        text = overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.arr_monitored), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = monitored, onCheckedChange = onToggleMonitored)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onAutoSearch,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.arr_auto_search), style = MaterialTheme.typography.labelSmall)
                    }
                    Button(
                        onClick = onInteractiveSearch,
                        enabled = !isLoadingReleases,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.arr_interactive_search), style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (isLoadingReleases) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp))
                    }
                } else if (releases != null) {
                    if (releases.isEmpty()) {
                        Text(
                            text = stringResource(R.string.arr_no_releases),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(releases.take(25), key = { idx, rel -> "${idx}_${rel.indexerId}_${rel.guid}" }) { _, rel ->
                                Card(
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, OutlineSubtle, RoundedCornerShape(10.dp))
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = rel.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val seeds = rel.seeders?.let { " • S:$it" }.orEmpty()
                                            val qual = rel.qualityName.takeIf { it.isNotBlank() }?.let { "$it • " }.orEmpty()
                                            Text(
                                                text = "$qual${rel.indexer} • ${formatBytes(rel.size)}$seeds",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (rel.rejected && rel.rejections.isNotEmpty()) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        Icons.Rounded.Warning,
                                                        contentDescription = null,
                                                        tint = WarningAmber,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = rel.rejections.first(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = WarningAmber,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                        IconButton(onClick = { onGrabRelease(rel) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Download,
                                                contentDescription = stringResource(R.string.arr_grab_release),
                                                tint = if (rel.rejected) WarningAmber else SuccessGreen,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
        dismissButton = if (onDelete != null) {
            {
                TextButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = ErrorRose,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_delete), color = ErrorRose)
                }
            }
        } else {
            null
        },
    )
}

@Composable
fun ArrMediaDeleteDialog(
    title: String,
    serviceName: String,
    onConfirm: (deleteFiles: Boolean, addExclusion: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var deleteFiles by remember { mutableStateOf(false) }
    var addExclusion by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.arr_delete_title, serviceName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.arr_delete_confirm, title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { deleteFiles = !deleteFiles }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = deleteFiles, onCheckedChange = { deleteFiles = it })
                    Text(
                        text = stringResource(R.string.arr_delete_files_disk),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { addExclusion = !addExclusion }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = addExclusion, onCheckedChange = { addExclusion = it })
                    Text(
                        text = stringResource(R.string.arr_delete_add_exclusion),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(deleteFiles, addExclusion) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ErrorRose,
                    contentColor = Color.White,
                ),
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun ArrQueueDeleteDialog(
    item: ArrQueueItem,
    onConfirm: (blocklist: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var blocklist by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.arr_queue_remove_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.title, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = blocklist, onCheckedChange = { blocklist = it })
                    Text(stringResource(R.string.arr_queue_blocklist), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(blocklist) }) {
                Text(stringResource(R.string.action_remove))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
