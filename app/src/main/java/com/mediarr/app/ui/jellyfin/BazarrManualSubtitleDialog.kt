package com.mediarr.app.ui.jellyfin

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.BazarrManualCandidate
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.ui.theme.OutlineSubtle
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import kotlinx.coroutines.launch

@Composable
fun BazarrManualSubtitleDialog(
    container: AppContainer,
    config: ServerConfig,
    title: String,
    isSeriesOrEpisode: Boolean,
    seriesName: String? = null,
    seasonNumber: Int? = null,
    episodeNumber: Int? = null,
    onDismiss: () -> Unit,
    onResultMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(true) }
    var isDownloading by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<BazarrManualSearchOutcome?>(null) }

    LaunchedEffect(title, seriesName, seasonNumber, episodeNumber) {
        isLoading = true
        outcome = loadBazarrManualCandidates(
            context = context,
            container = container,
            config = config,
            title = title,
            isSeriesOrEpisode = isSeriesOrEpisode,
            seriesName = seriesName,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
        )
        isLoading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sub_bazarr_manual_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isLoading || isDownloading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    val result = outcome
                    if (result?.errorMessage != null) {
                        Text(
                            text = result.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningAmber,
                        )
                    } else if (result == null || result.candidates.isEmpty()) {
                        Text(
                            text = stringResource(R.string.sub_bazarr_manual_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        val target = result.target
                        result.candidates.take(25).forEach { candidate ->
                            BazarrCandidateRow(
                                candidate = candidate,
                                onClick = {
                                    if (target == null || isDownloading) return@BazarrCandidateRow
                                    isDownloading = true
                                    scope.launch {
                                        val msg = downloadBazarrManualCandidate(
                                            context = context,
                                            container = container,
                                            config = config,
                                            target = target,
                                            candidate = candidate,
                                        )
                                        isDownloading = false
                                        onResultMessage(msg)
                                        onDismiss()
                                    }
                                },
                            )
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
    )
}

@Composable
private fun BazarrCandidateRow(
    candidate: BazarrManualCandidate,
    onClick: () -> Unit,
) {
    val scoreColor = when {
        candidate.score >= 85 -> SuccessGreen
        candidate.score >= 60 -> WarningAmber
        else -> TextSecondary
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OutlineSubtle, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${candidate.provider} • ${candidate.language.uppercase()}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (candidate.isHi) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = PrimaryViolet.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = "HI",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryViolet,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = scoreColor.copy(alpha = 0.2f),
                    ) {
                        Text(
                            text = "${candidate.score}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = scoreColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = candidate.releaseLabel,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
