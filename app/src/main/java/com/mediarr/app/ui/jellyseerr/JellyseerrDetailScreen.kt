package com.mediarr.app.ui.jellyseerr

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyseerrCastMember
import com.mediarr.app.core.model.JellyseerrMediaDetail
import com.mediarr.app.core.model.JellyseerrMediaResult
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.GlassIconButton
import com.mediarr.app.ui.components.GlassMetaChip
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.components.SectionHeader
import com.mediarr.app.ui.components.heroObsidianScrim
import com.mediarr.app.ui.theme.GlassDark
import com.mediarr.app.ui.theme.HairlineLight
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.PrimaryVioletSoft
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JellyseerrDetailScreen(
    container: AppContainer,
    config: ServerConfig,
    mediaType: String,
    mediaId: Int,
    onBack: () -> Unit,
    onOpenDetail: (mediaType: String, mediaId: Int) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYSEERR)
    val svcConfig = config.serviceConfig(ServiceType.JELLYSEERR)

    var detail by remember { mutableStateOf<JellyseerrMediaDetail?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showRequestDialog by remember { mutableStateOf(false) }
    var overviewExpanded by remember { mutableStateOf(false) }
    var selectedCast by remember { mutableStateOf<JellyseerrCastMember?>(null) }
    var castCredits by remember { mutableStateOf<List<JellyseerrMediaResult>>(emptyList()) }
    var loadingCredits by remember { mutableStateOf(false) }

    fun openCastCredits(member: JellyseerrCastMember) {
        val url = baseUrl ?: return
        if (member.id <= 0) return
        selectedCast = member
        loadingCredits = true
        castCredits = emptyList()
        scope.launch {
            when (val res = container.jellyseerrApi.getPersonCredits(url, svcConfig, member.id)) {
                is ApiResult.Success -> castCredits = res.data.take(20)
                is ApiResult.Error -> snackbarHostState.showSnackbar(res.message)
            }
            loadingCredits = false
        }
    }

    fun loadDetail() {
        if (baseUrl == null) {
            errorMessage = "Jellyseerr is not configured"
            isLoading = false
            return
        }
        scope.launch {
            isLoading = true
            errorMessage = null
            when (val res = container.jellyseerrApi.getMediaDetail(baseUrl, svcConfig, mediaType, mediaId)) {
                is ApiResult.Success -> detail = res.data
                is ApiResult.Error -> errorMessage = res.message
            }
            isLoading = false
        }
    }

    LaunchedEffect(mediaType, mediaId, baseUrl) { loadDetail() }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = PrimaryViolet)
            }
            return@Scaffold
        }

        val media = detail
        if (errorMessage != null || media == null || baseUrl == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack,
                )
                ErrorBanner(
                    message = errorMessage ?: stringResource(R.string.jellyfin_unable_to_load),
                    onRetry = { loadDetail() },
                )
            }
            return@Scaffold
        }

        val status = media.mediaInfo?.status ?: 1
        val statusColor = when (status) {
            5 -> SuccessGreen
            3, 4 -> PrimaryVioletSoft
            2 -> WarningAmber
            else -> TextSecondary
        }
        val trailerUrl = media.primaryTrailer?.watchUrl
        val cast = media.credits?.cast.orEmpty().distinctBy { it.id }.take(16)

        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(312.dp)
                            .background(SurfaceElevated),
                    ) {
                        MediarrAsyncImage(
                            model = media.backdropUrl ?: media.posterUrl,
                            contentDescription = media.displayTitle,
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
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            MediarrAsyncImage(
                                model = media.posterUrl,
                                contentDescription = media.displayTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(142.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp)),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = media.displayTitle,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    media.year?.let {
                                        GlassMetaChip(text = it, tint = TextPrimary)
                                    }
                                    if (media.runtime != null && media.runtime > 0) {
                                        val hrs = media.runtime / 60
                                        val mins = media.runtime % 60
                                        val rtLabel = if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
                                        GlassMetaChip(text = rtLabel, tint = TextSecondary)
                                    } else if (media.numberOfSeasons != null && media.numberOfSeasons > 0) {
                                        GlassMetaChip(
                                            text = stringResource(R.string.seerr_seasons_count, media.numberOfSeasons),
                                            tint = TextSecondary,
                                        )
                                    }
                                    media.voteAverage?.takeIf { it > 0.0 }?.let { score ->
                                        GlassMetaChip(
                                            text = String.format(Locale.US, "%.1f", score),
                                            icon = Icons.Rounded.Star,
                                            tint = WarningAmber,
                                        )
                                    }
                                    if (status >= 2) {
                                        GlassMetaChip(
                                            text = media.mediaInfo?.statusLabel ?: "Requested",
                                            tint = statusColor,
                                            containerColor = statusColor.copy(alpha = 0.18f),
                                        )
                                    }
                                }
                                if (media.genres.isNotEmpty()) {
                                    Text(
                                        text = media.genres.take(4).joinToString(" • ") { it.name },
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

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val canRequest = media.mediaInfo?.canRequest ?: true
                        if (canRequest) {
                            Button(
                                onClick = { showRequestDialog = true },
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet, contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.seerr_request), maxLines = 1, softWrap = false)
                            }
                        }
                        if (!trailerUrl.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(trailerUrl)))
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.seerr_watch_trailer),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (!media.tagline.isNullOrBlank()) {
                    item {
                        Text(
                            text = "\"${media.tagline}\"",
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = PrimaryVioletSoft,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }

                if (!media.overview.isNullOrBlank()) {
                    item {
                        Text(
                            text = media.overview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = if (overviewExpanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .animateContentSize()
                                .clickable { overviewExpanded = !overviewExpanded },
                        )
                    }
                }

                if (cast.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.seerr_cast),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(cast, key = { idx, member -> "${idx}_${member.id}" }) { _, member ->
                                    CastMemberCard(
                                        member = member,
                                        onClick = { openCastCredits(member) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                onClick = onBack,
                containerColor = GlassDark,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }

    val media = detail
    if (showRequestDialog && media != null && baseUrl != null) {
        JellyseerrRequestDialog(
            container = container,
            baseUrl = baseUrl,
            svcConfig = svcConfig,
            title = media.displayTitle,
            mediaType = mediaType,
            mediaId = media.id,
            overview = media.overview,
            initialSeasons = media.seasons,
            onDismiss = { showRequestDialog = false },
            onSubmit = { selection ->
                showRequestDialog = false
                scope.launch {
                    val res = container.jellyseerrApi.createRequest(
                        baseUrl = baseUrl,
                        config = svcConfig,
                        mediaType = mediaType,
                        mediaId = media.id,
                        is4k = selection.is4k,
                        serverId = selection.serverId,
                        profileId = selection.profileId,
                        rootFolder = selection.rootFolder,
                        seasons = selection.seasons,
                        allSeasons = selection.allSeasons,
                    )
                    when (res) {
                        is ApiResult.Success -> {
                            snackbarHostState.showSnackbar(
                                resources.getString(R.string.msg_seerr_requested, media.displayTitle),
                            )
                            loadDetail()
                        }
                        is ApiResult.Error -> {
                            snackbarHostState.showSnackbar("Request failed: ${res.message}")
                        }
                    }
                }
            },
        )
    }

    selectedCast?.let { actor ->
        AlertDialog(
            onDismissRequest = { selectedCast = null },
            title = { Text(actor.name) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (loadingCredits) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (castCredits.isEmpty()) {
                        Text(
                            text = stringResource(R.string.actor_credits_empty, actor.name),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        castCredits.forEach { credit ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedCast = null
                                        if (!(credit.mediaType == mediaType && credit.id == mediaId)) {
                                            onOpenDetail(credit.mediaType, credit.id)
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MediarrAsyncImage(
                                    model = credit.tmdbPosterUrl,
                                    contentDescription = credit.displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(40.dp)
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF1F2937)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = credit.displayTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val kind = if (credit.mediaType == "tv") "TV" else "Movie"
                                    Text(
                                        text = listOfNotNull(credit.year, kind, credit.mediaInfo?.statusLabel).joinToString(" • "),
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
                TextButton(onClick = { selectedCast = null }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }
}

@Composable
private fun CastMemberCard(
    member: JellyseerrCastMember,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(78.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(SurfaceElevated)
                .border(1.dp, HairlineLight, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (member.profileUrl != null) {
                MediarrAsyncImage(
                    model = member.profileUrl,
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Text(
            text = member.name,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (!member.character.isNullOrBlank()) {
            Text(
                text = member.character,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
