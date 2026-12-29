package com.mediarr.app.ui.jellyseerr

import android.content.Intent
import android.content.res.Configuration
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyseerrCastMember
import com.mediarr.app.core.model.JellyseerrMediaDetail
import com.mediarr.app.core.model.JellyseerrMediaResult
import com.mediarr.app.core.model.JellyseerrRelatedVideo
import com.mediarr.app.core.model.JellyseerrSeasonInfo
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.ui.components.CinematicCard
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.GlassIconButton
import com.mediarr.app.ui.components.GlassMetaChip
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.components.SectionHeader
import com.mediarr.app.ui.components.TonalFilterPill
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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.NumberFormat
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
    onOpenJellyfinItem: (itemId: String) -> Unit = {},
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isCompactHeight = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenHeightDp < 500
    val currentLocale = LocalLocale.current.platformLocale
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYSEERR)
    val svcConfig = config.serviceConfig(ServiceType.JELLYSEERR)

    var detail by remember(mediaType, mediaId) { mutableStateOf<JellyseerrMediaDetail?>(null) }
    var recommendations by remember(mediaType, mediaId) { mutableStateOf<List<JellyseerrMediaResult>>(emptyList()) }
    var isLoading by remember(mediaType, mediaId) { mutableStateOf(true) }
    var errorMessage by remember(mediaType, mediaId) { mutableStateOf<String?>(null) }
    var showRequestDialog by remember(mediaType, mediaId) { mutableStateOf(false) }
    var overviewExpanded by remember(mediaType, mediaId) { mutableStateOf(false) }
    var selectedCast by remember(mediaType, mediaId) { mutableStateOf<JellyseerrCastMember?>(null) }
    var castCredits by remember(mediaType, mediaId) { mutableStateOf<List<JellyseerrMediaResult>>(emptyList()) }
    var loadingCredits by remember(mediaType, mediaId) { mutableStateOf(false) }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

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
            coroutineScope {
                val detailJob = async { container.jellyseerrApi.getMediaDetail(baseUrl, svcConfig, mediaType, mediaId) }
                val recJob = async { container.jellyseerrApi.getRecommendations(baseUrl, svcConfig, mediaType, mediaId) }
                when (val res = detailJob.await()) {
                    is ApiResult.Success -> detail = res.data
                    is ApiResult.Error -> errorMessage = res.message
                }
                val recRes = recJob.await()
                if (recRes is ApiResult.Success) {
                    recommendations = recRes.data
                        .filter { it.id != mediaId }
                        .distinctBy { "${it.mediaType}_${it.id}" }
                        .take(15)
                }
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
        val playableVideos = media.relatedVideos.filter { !it.watchUrl.isNullOrBlank() }.distinctBy { it.watchUrl }.take(8)
        val visibleSeasons = media.seasons.filter { it.seasonNumber > 0 }
        val jellyfinId = media.mediaInfo?.jellyfinMediaId?.takeIf { it.isNotBlank() && config.isConfigured(ServiceType.JELLYFIN) }
        val existingRequests = media.mediaInfo?.requests.orEmpty()
        val isTv = mediaType.equals("tv", ignoreCase = true)

        val quickFacts = buildList {
            media.status?.takeIf { it.isNotBlank() }?.let {
                add(resources.getString(R.string.seerr_fact_status) to it)
            }
            (media.releaseDate ?: media.firstAirDate)?.takeIf { it.isNotBlank() }?.let {
                add(resources.getString(R.string.seerr_fact_release) to it)
            }
            media.originalLanguage?.takeIf { it.isNotBlank() }?.let { code ->
                val langName = Locale.forLanguageTag(code).getDisplayLanguage(currentLocale)
                    .replaceFirstChar { it.uppercase() }
                    .ifBlank { code.uppercase() }
                add(resources.getString(R.string.seerr_fact_language) to langName)
            }
            if (media.directorsOrCreators.isNotEmpty()) {
                val label = if (isTv) {
                    resources.getString(R.string.seerr_fact_creator)
                } else {
                    resources.getString(R.string.seerr_fact_director)
                }
                add(label to media.directorsOrCreators.joinToString(", "))
            }
            if (media.studioNames.isNotEmpty()) {
                add(resources.getString(R.string.seerr_fact_studio) to media.studioNames.joinToString(", "))
            }
            if (isTv && (media.numberOfEpisodes ?: 0) > 0) {
                add(resources.getString(R.string.seerr_fact_episodes) to "${media.numberOfEpisodes}")
            }
            media.budget?.takeIf { it > 0L }?.let {
                add(resources.getString(R.string.seerr_fact_budget) to formatCompactCurrency(it))
            }
            media.revenue?.takeIf { it > 0L }?.let {
                add(resources.getString(R.string.seerr_fact_revenue) to formatCompactCurrency(it))
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 36.dp + padding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Hero Backdrop + Poster + Primary Metadata
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isCompactHeight) 204.dp else 312.dp)
                            .background(ObsidianBg),
                    ) {
                        MediarrAsyncImage(
                            model = media.backdropUrl ?: media.posterUrl,
                            contentDescription = media.displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 2.dp),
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
                                    .width(if (isCompactHeight) 68.dp else 96.dp)
                                    .height(if (isCompactHeight) 100.dp else 142.dp)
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
                                        val voteText = media.voteCount?.takeIf { it > 0 }?.let { cnt ->
                                            val formatted = NumberFormat.getIntegerInstance(currentLocale).format(cnt)
                                            "${String.format(Locale.US, "%.1f", score)} ($formatted)"
                                        } ?: String.format(Locale.US, "%.1f", score)
                                        GlassMetaChip(
                                            text = voteText,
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

                // Primary Actions (Watch in Jellyfin / Request / Trailer) + External Links
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (jellyfinId != null) {
                                Button(
                                    onClick = { onOpenJellyfinItem(jellyfinId) },
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color(0xFF06150E)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.seerr_watch_jellyfin),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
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
                            if (!trailerUrl.isNullOrBlank() && !(jellyfinId != null && canRequest)) {
                                OutlinedButton(
                                    onClick = { openUrl(trailerUrl) },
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

                        // Quick external links row (TMDB / IMDb / Trailer if 2 primary buttons filled above)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val canRequest = media.mediaInfo?.canRequest ?: true
                            if (!trailerUrl.isNullOrBlank() && jellyfinId != null && canRequest) {
                                TonalFilterPill(
                                    label = stringResource(R.string.seerr_watch_trailer),
                                    selected = false,
                                    leadingIcon = Icons.Rounded.PlayArrow,
                                    accentColor = PrimaryViolet,
                                    onClick = { openUrl(trailerUrl) },
                                )
                            }
                            media.externalIds?.imdbId?.takeIf { it.isNotBlank() }?.let { imdb ->
                                TonalFilterPill(
                                    label = "IMDb",
                                    selected = false,
                                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    accentColor = WarningAmber,
                                    onClick = { openUrl("https://www.imdb.com/title/$imdb") },
                                )
                            }
                            if (media.id > 0) {
                                val tmdbSegment = if (isTv) "tv" else "movie"
                                TonalFilterPill(
                                    label = "TMDB",
                                    selected = false,
                                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    accentColor = SecondaryCyan,
                                    onClick = { openUrl("https://www.themoviedb.org/$tmdbSegment/${media.id}") },
                                )
                            }
                        }
                    }
                }

                // Tagline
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

                // Expandable Synopsis
                if (!media.overview.isNullOrBlank()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .animateContentSize()
                                .clickable { overviewExpanded = !overviewExpanded },
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = media.overview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = if (overviewExpanded) Int.MAX_VALUE else 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (media.overview.length > 180) {
                                Text(
                                    text = if (overviewExpanded) {
                                        stringResource(R.string.seerr_show_less)
                                    } else {
                                        stringResource(R.string.seerr_read_more)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PrimaryVioletSoft,
                                )
                            }
                        }
                    }
                }

                // Active Requests Status & Approval Controls
                if (existingRequests.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SectionHeader(title = stringResource(R.string.seerr_requests_section))
                            CinematicCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    existingRequests.forEachIndexed { idx, req ->
                                        if (idx > 0) HorizontalDivider(color = HairlineLight)
                                        val reqColor = when (req.status) {
                                            1 -> WarningAmber
                                            2, 5 -> SuccessGreen
                                            3, 4 -> ErrorRose
                                            else -> TextSecondary
                                        }
                                        val reqStatusLabel = when (req.status) {
                                            1 -> stringResource(R.string.seerr_status_pending)
                                            2 -> stringResource(R.string.seerr_status_approved)
                                            3 -> stringResource(R.string.seerr_status_declined)
                                            4 -> stringResource(R.string.seerr_status_failed)
                                            else -> stringResource(R.string.seerr_status_completed)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = stringResource(R.string.seerr_requested_by, req.requestedBy?.label ?: "User") +
                                                        if (req.is4k) " • 4K" else "",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = TextPrimary,
                                                )
                                                req.createdAt?.take(10)?.let { date ->
                                                    Text(
                                                        text = date,
                                                        style = MaterialTheme.typography.labelSmall.tabularNums(),
                                                        color = TextSecondary,
                                                    )
                                                }
                                            }
                                            GlassMetaChip(
                                                text = reqStatusLabel,
                                                tint = reqColor,
                                                containerColor = reqColor.copy(alpha = 0.16f),
                                            )
                                        }
                                        if (req.status == 1) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = {
                                                        scope.launch {
                                                            val r = container.jellyseerrApi.updateRequestStatus(
                                                                baseUrl, svcConfig, req.id, approve = true,
                                                            )
                                                            snackbarHostState.showSnackbar(
                                                                if (r is ApiResult.Success) {
                                                                    resources.getString(R.string.msg_seerr_approved, req.id)
                                                                } else {
                                                                    (r as ApiResult.Error).message
                                                                },
                                                            )
                                                            loadDetail()
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(34.dp),
                                                ) {
                                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(stringResource(R.string.seerr_approve), style = MaterialTheme.typography.labelMedium)
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        scope.launch {
                                                            val r = container.jellyseerrApi.updateRequestStatus(
                                                                baseUrl, svcConfig, req.id, approve = false,
                                                            )
                                                            snackbarHostState.showSnackbar(
                                                                if (r is ApiResult.Success) {
                                                                    resources.getString(R.string.msg_seerr_declined, req.id)
                                                                } else {
                                                                    (r as ApiResult.Error).message
                                                                },
                                                            )
                                                            loadDetail()
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(34.dp),
                                                ) {
                                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(stringResource(R.string.seerr_decline), style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick Facts Structured Metadata Grid
                if (quickFacts.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SectionHeader(title = stringResource(R.string.seerr_facts_title))
                            CinematicCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    quickFacts.chunked(2).forEachIndexed { rowIdx, pair ->
                                        if (rowIdx > 0) HorizontalDivider(color = HairlineLight)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        ) {
                                            pair.forEach { (label, value) ->
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextSecondary,
                                                    )
                                                    Text(
                                                        text = value,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                        color = TextPrimary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // TV Seasons Breakdown
                if (isTv && visibleSeasons.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.seerr_seasons_title),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(visibleSeasons, key = { it.id.takeIf { id -> id > 0 } ?: it.seasonNumber }) { season ->
                                    SeasonPreviewCard(
                                        season = season,
                                        onClick = { showRequestDialog = true },
                                    )
                                }
                            }
                        }
                    }
                }

                // Cast Rail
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

                // Trailers & Videos Rail
                if (playableVideos.size > 1) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.seerr_videos_title),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                itemsIndexed(playableVideos, key = { idx, v -> "${idx}_${v.watchUrl}" }) { _, video ->
                                    RelatedVideoCard(
                                        video = video,
                                        onClick = { video.watchUrl?.let(::openUrl) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Recommended / Similar Titles Rail
                if (recommendations.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.seerr_similar_title),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(
                                    recommendations,
                                    key = { idx, item -> "${idx}_${item.mediaType}_${item.id}" },
                                ) { _, rec ->
                                    val recType = if (rec.mediaType == "tv" || rec.title == null) "tv" else "movie"
                                    SimilarPosterCard(
                                        media = rec,
                                        onClick = { onOpenDetail(recType, rec.id) },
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
                            container.starPromptTracker.markCoreActionCompleted()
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
private fun SeasonPreviewCard(
    season: JellyseerrSeasonInfo,
    onClick: () -> Unit,
) {
    CinematicCard(
        modifier = Modifier.width(172.dp),
        cornerRadius = 16.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                if (season.posterUrl != null) {
                    MediarrAsyncImage(
                        model = season.posterUrl,
                        contentDescription = season.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = season.name.ifBlank { "Season ${season.seasonNumber}" },
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (season.episodeCount > 0) {
                    Text(
                        text = stringResource(R.string.seerr_episodes_count, season.episodeCount),
                        style = MaterialTheme.typography.labelSmall.tabularNums(),
                        color = PrimaryVioletSoft,
                    )
                }
                season.airDate?.take(4)?.let { yr ->
                    Text(
                        text = yr,
                        style = MaterialTheme.typography.labelSmall.tabularNums(),
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun RelatedVideoCard(
    video: JellyseerrRelatedVideo,
    onClick: () -> Unit,
) {
    CinematicCard(
        modifier = Modifier
            .width(210.dp)
            .height(84.dp),
        cornerRadius = 16.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(PrimaryViolet.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = PrimaryVioletSoft, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = video.name?.ifBlank { video.type ?: "Video" } ?: (video.type ?: "Video"),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = video.type?.takeIf { it.isNotBlank() }.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SimilarPosterCard(
    media: JellyseerrMediaResult,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(112.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .width(112.dp)
                .height(166.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceElevated)
                .border(1.dp, HairlineLight, RoundedCornerShape(14.dp)),
        ) {
            MediarrAsyncImage(
                model = media.tmdbPosterUrl,
                contentDescription = media.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            media.voteAverage?.takeIf { it > 0.0 }?.let { score ->
                GlassMetaChip(
                    text = String.format(Locale.US, "%.1f", score),
                    icon = Icons.Rounded.Star,
                    tint = WarningAmber,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                )
            }
        }
        Text(
            text = media.displayTitle,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = media.year.orEmpty(),
            style = MaterialTheme.typography.labelSmall.tabularNums(),
            color = TextSecondary,
            maxLines = 1,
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
        Text(
            text = member.character.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

private fun formatCompactCurrency(amount: Long): String = when {
    amount >= 1_000_000_000L -> String.format(Locale.US, "$%.2fB", amount / 1_000_000_000.0)
    amount >= 1_000_000L -> String.format(Locale.US, "$%.1fM", amount / 1_000_000.0)
    amount >= 1_000L -> String.format(Locale.US, "$%.0fK", amount / 1_000.0)
    else -> "$$amount"
}
