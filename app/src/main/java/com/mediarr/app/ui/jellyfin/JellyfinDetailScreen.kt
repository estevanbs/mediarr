package com.mediarr.app.ui.jellyfin

import android.content.res.Configuration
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
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.mediarr.app.ui.components.CinematicCard
import com.mediarr.app.ui.components.CinematicProgressBar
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
import com.mediarr.app.ui.theme.SurfaceDark
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import com.mediarr.app.ui.theme.tabularNums
import kotlinx.coroutines.launch
import java.io.File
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
    val configuration = LocalConfiguration.current
    val isCompactHeight = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenHeightDp < 500
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
    val svcConfig = config.serviceConfig(ServiceType.JELLYFIN)
    val offlineMap by container.offlineDownloads.downloads.collectAsState()
    val localOfflineEntry = offlineMap[itemId] ?: remember(itemId) { container.offlineDownloads.getEntry(itemId) }

    var item by remember(itemId) { mutableStateOf<JellyfinItem?>(localOfflineEntry?.toOfflineJellyfinItem()) }
    var isOfflineFallback by remember(itemId) { mutableStateOf(localOfflineEntry != null) }
    var seasons by remember(itemId) { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var selectedSeasonId by remember(itemId) { mutableStateOf<String?>(null) }
    var episodes by remember(itemId) { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var similarItems by remember(itemId) { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var isLoading by remember(itemId) { mutableStateOf(localOfflineEntry == null) }
    var errorMessage by remember(itemId) { mutableStateOf<String?>(null) }
    var togglingPlayed by remember(itemId) { mutableStateOf(false) }
    var togglingFavorite by remember(itemId) { mutableStateOf(false) }
    var subActionBusy by remember(itemId) { mutableStateOf(false) }
    var showSubtitlesSheet by remember(itemId) { mutableStateOf(false) }
    var showManualSubDialog by remember(itemId) { mutableStateOf(false) }
    var confirmDeleteOffline by remember(itemId) { mutableStateOf(false) }
    var overviewExpanded by remember(itemId) { mutableStateOf(false) }
    var selectedActor by remember(itemId) { mutableStateOf<JellyfinPerson?>(null) }
    var actorItems by remember(itemId) { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var loadingActorItems by remember(itemId) { mutableStateOf(false) }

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
        val offlineFallback = container.offlineDownloads.getEntry(itemId)
        if (offlineFallback != null && item == null) {
            item = offlineFallback.toOfflineJellyfinItem()
            isOfflineFallback = true
            isLoading = false
        }
        if (baseUrl == null || svcConfig.userId.isBlank()) {
            if (offlineFallback != null) {
                item = offlineFallback.toOfflineJellyfinItem()
                isOfflineFallback = true
                errorMessage = null
            } else {
                errorMessage = resources.getString(R.string.jellyfin_not_configured)
            }
            isLoading = false
            return@LaunchedEffect
        }
        if (offlineFallback == null) {
            isLoading = true
        }
        errorMessage = null
        when (val detail = container.jellyfinApi.getItemDetail(baseUrl, svcConfig, svcConfig.userId, itemId)) {
            is ApiResult.Success -> {
                item = detail.data
                isOfflineFallback = false
                if (detail.data.isSeries) {
                    val seasonsRes = container.jellyfinApi.getSeasons(baseUrl, svcConfig, svcConfig.userId, itemId)
                    if (seasonsRes is ApiResult.Success) {
                        seasons = seasonsRes.data
                        val firstId = seasonsRes.data.firstOrNull()?.id
                        selectedSeasonId = firstId
                        loadEpisodes(itemId, firstId)
                    }
                }
                val simRes = container.jellyfinApi.getSimilarItems(baseUrl, svcConfig, svcConfig.userId, itemId)
                if (simRes is ApiResult.Success) {
                    similarItems = simRes.data.filter { it.id != itemId }.take(12)
                }
            }
            is ApiResult.Error -> {
                val fallbackNow = container.offlineDownloads.getEntry(itemId)
                if (fallbackNow != null) {
                    item = fallbackNow.toOfflineJellyfinItem()
                    isOfflineFallback = true
                    errorMessage = null
                } else {
                    errorMessage = detail.message
                }
            }
        }
        isLoading = false
    }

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

        val missingSource = baseUrl == null && localOfflineEntry == null
        if (errorMessage != null || item == null || missingSource) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                )
                ErrorBanner(message = errorMessage ?: stringResource(R.string.jellyfin_unable_to_load))
            }
            return@Scaffold
        }

        val media = item!!
        val badges = remember(media) { media.mediaBadges() }
        val actors = remember(media) { media.distinctActors(limit = 16) }
        val localPosterFile = remember(localOfflineEntry?.localPosterPath) {
            localOfflineEntry?.localPosterPath?.let { File(it) }?.takeIf { it.exists() }
        }
        val heroBackdropModel: Any? = when {
            isOfflineFallback || baseUrl == null -> localPosterFile
            media.backdropImageTags.isNotEmpty() -> container.jellyfinApi.buildBackdropImageUrl(baseUrl, media.id, 1080)
            else -> container.jellyfinApi.buildPrimaryImageUrl(baseUrl, media.id, 720)
        }
        val heroPosterModel: Any? = when {
            isOfflineFallback || baseUrl == null -> localPosterFile
            else -> container.jellyfinApi.buildPrimaryImageUrl(baseUrl, media.id, 340)
        }

        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp + padding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isCompactHeight) 204.dp else 312.dp)
                            .background(ObsidianBg),
                    ) {
                        MediarrAsyncImage(
                            model = heroBackdropModel,
                            contentDescription = media.name,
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
                                model = heroPosterModel,
                                contentDescription = media.name,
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
                                val seriesName = media.seriesName?.takeIf { it.isNotBlank() }
                                if (seriesName != null) {
                                    val epCode = if (media.parentIndexNumber != null && media.indexNumber != null) {
                                        " • S${media.parentIndexNumber}E${media.indexNumber}"
                                    } else {
                                        ""
                                    }
                                    val parentSeriesId = media.seriesId?.takeIf { it.isNotBlank() }
                                    Text(
                                        text = "$seriesName$epCode",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PrimaryVioletSoft,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = if (parentSeriesId != null) {
                                            Modifier.clickable { onOpenItem(parentSeriesId) }
                                        } else {
                                            Modifier
                                        },
                                    )
                                }
                                Text(
                                    text = media.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (isOfflineFallback) {
                                        GlassMetaChip(
                                            text = stringResource(R.string.offline_badge),
                                            icon = Icons.Rounded.OfflinePin,
                                            tint = SuccessGreen,
                                            containerColor = SuccessGreen.copy(alpha = 0.16f),
                                        )
                                    }
                                    media.productionYear?.let {
                                        GlassMetaChip(text = it.toString(), tint = TextPrimary)
                                    }
                                    val runtime = formatTicksDuration(media.runTimeTicks)
                                    if (runtime.isNotBlank()) {
                                        GlassMetaChip(text = runtime, tint = TextSecondary)
                                    }
                                    media.communityRating?.takeIf { it > 0.0 }?.let { r ->
                                        GlassMetaChip(
                                            text = String.format(Locale.US, "%.1f", r),
                                            icon = Icons.Rounded.Star,
                                            tint = WarningAmber,
                                        )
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
                        val rawResumeMs = (media.userData?.playbackPositionTicks ?: 0L) / 10_000L
                        val runtimeMs = (media.runTimeTicks ?: 0L) / 10_000L
                        val sanitizedResumeMs = sanitizeInitialResumePositionMs(
                            rawResumeMs = rawResumeMs,
                            runtimeMs = runtimeMs,
                            isPlayed = media.userData?.played == true,
                        )
                        val resumeTicks = sanitizedResumeMs * 10_000L
                        val playLabel = if (resumeTicks > 300_000_000L) {
                            stringResource(R.string.jellyfin_resume, formatTicksDuration(resumeTicks))
                        } else {
                            stringResource(R.string.jellyfin_play_now)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = {
                                        val playTitle = if (!media.seriesName.isNullOrBlank()) {
                                            "${media.seriesName} • S${media.parentIndexNumber ?: 0}E${media.indexNumber ?: 0} ${media.name}"
                                        } else {
                                            media.name
                                        }
                                        onPlayItem(media.id, playTitle)
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PrimaryViolet,
                                        contentColor = Color.White,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = playLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                GlassIconButton(
                                    icon = Icons.Rounded.Cast,
                                    contentDescription = stringResource(R.string.jellyfin_cast_to_device),
                                    onClick = { openCastPicker(media) },
                                    size = 50.dp,
                                    iconSize = 22.dp,
                                )
                            }

                            if (media.playbackProgressFraction > 0f) {
                                CinematicProgressBar(
                                    progress = media.playbackProgressFraction,
                                    color = PrimaryViolet,
                                    endColor = SecondaryCyan,
                                    height = 4.dp,
                                )
                            }

                            val offlineEntry = offlineMap[media.id]
                            val startedMsg = stringResource(R.string.offline_download_started, media.name)
                            val cancelledMsg = stringResource(R.string.offline_download_cancelled, media.name)
                            val deletedMsg = stringResource(R.string.offline_download_removed, media.name)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                when (offlineEntry?.status) {
                                    OfflineDownloadStatus.COMPLETED -> {
                                        CinematicCard(
                                            modifier = Modifier.weight(1f),
                                            cornerRadius = 14.dp,
                                            accentGlow = SuccessGreen,
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                            ) {
                                                Icon(
                                                    Icons.Rounded.OfflinePin,
                                                    contentDescription = null,
                                                    tint = SuccessGreen,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    stringResource(R.string.offline_saved_size, formatBytes(offlineEntry.totalBytes)),
                                                    style = MaterialTheme.typography.labelLarge.tabularNums(),
                                                    color = SuccessGreen,
                                                )
                                            }
                                        }
                                        GlassIconButton(
                                            icon = Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.action_remove),
                                            onClick = { confirmDeleteOffline = true },
                                            tint = TextSecondary,
                                            size = 44.dp,
                                        )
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
                                        CinematicCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            cornerRadius = 14.dp,
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        text = progressLabel,
                                                        style = MaterialTheme.typography.labelMedium.tabularNums(),
                                                        color = PrimaryVioletSoft,
                                                    )
                                                    CinematicProgressBar(
                                                        progress = offlineEntry.progress,
                                                        color = PrimaryViolet,
                                                        endColor = SecondaryCyan,
                                                        height = 5.dp,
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
                                            enabled = baseUrl != null,
                                            onClick = {
                                                val url = baseUrl ?: return@OutlinedButton
                                                if (canStartOfflineDownload()) {
                                                    container.offlineDownloads.startDownload(
                                                        baseUrl = url,
                                                        svcConfig = svcConfig,
                                                        item = media,
                                                        preferredSubLang = config.preferredSubtitleLanguage,
                                                    )
                                                    scope.launch { snackbarHostState.showSnackbar(startedMsg) }
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp),
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(downloadLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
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
                            color = PrimaryVioletSoft,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }

                val bazarrReady = config.isConfigured(ServiceType.BAZARR)
                val lingarrReady = config.isConfigured(ServiceType.LINGARR)
                val canManageSubtitles = !isOfflineFallback && (bazarrReady || lingarrReady)
                val nonCcBadges = badges.filterNot { it.startsWith("CC:") }
                val ccBadge = badges.firstOrNull { it.startsWith("CC:") }

                if (nonCcBadges.isNotEmpty() || ccBadge != null || canManageSubtitles) {
                    item {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            nonCcBadges.forEach { badge ->
                                GlassMetaChip(
                                    text = badge,
                                    tint = TextSecondary,
                                    containerColor = SurfaceElevated,
                                )
                            }
                            if (canManageSubtitles) {
                                val chipLabel = ccBadge ?: stringResource(R.string.sub_manage_chip)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(PrimaryViolet.copy(alpha = 0.20f))
                                        .border(1.dp, PrimaryViolet.copy(alpha = 0.52f), RoundedCornerShape(999.dp))
                                        .clickable(enabled = !subActionBusy) { showSubtitlesSheet = true }
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    if (subActionBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.6.dp,
                                            color = PrimaryVioletSoft,
                                        )
                                    } else if (ccBadge == null) {
                                        Icon(
                                            imageVector = Icons.Rounded.ClosedCaption,
                                            contentDescription = null,
                                            tint = PrimaryVioletSoft,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.sub_sheet_title),
                                        tint = PrimaryVioletSoft,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            } else if (ccBadge != null) {
                                GlassMetaChip(
                                    text = ccBadge,
                                    tint = TextSecondary,
                                    containerColor = SurfaceElevated,
                                )
                            }
                        }
                    }
                }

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

                if (actors.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.jellyfin_cast_section),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(actors, key = { idx, person -> "${idx}_${person.id}_${person.name}" }) { _, person ->
                                    JellyfinCastCard(
                                        person = person,
                                        imageUrl = if (baseUrl != null && person.id.isNotBlank() && !person.primaryImageTag.isNullOrBlank()) {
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
                                TonalFilterPill(
                                    label = season.name,
                                    selected = selectedSeasonId == season.id,
                                    onClick = {
                                        selectedSeasonId = season.id
                                        loadEpisodes(media.id, season.id)
                                    },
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
                                enabled = baseUrl != null && !allSaved && pendingEpisodes.isNotEmpty(),
                                onClick = {
                                    val url = baseUrl ?: return@OutlinedButton
                                    if (canStartOfflineDownload()) {
                                        val prepared = pendingEpisodes.map { ep ->
                                            ep.copy(seriesName = ep.seriesName ?: media.name)
                                        }
                                        val started = container.offlineDownloads.startBatchDownload(
                                            baseUrl = url,
                                            svcConfig = svcConfig,
                                            items = prepared,
                                            preferredSubLang = config.preferredSubtitleLanguage,
                                        )
                                        if (started > 0) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    resources.getString(R.string.offline_season_started, started),
                                                )
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(44.dp),
                            ) {
                                Icon(
                                    imageVector = if (allSaved) Icons.Rounded.OfflinePin else Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = if (allSaved) SuccessGreen else PrimaryVioletSoft,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = seasonBtnLabel,
                                    color = if (allSaved) SuccessGreen else TextPrimary,
                                )
                            }
                        }
                    }

                    items(episodes, key = { it.id }) { ep ->
                        val epPlayTitle = "${media.name} • S${ep.parentIndexNumber ?: 0}E${ep.indexNumber ?: 0} ${ep.name}"
                        CinematicCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            cornerRadius = 16.dp,
                            onClick = { onOpenItem(ep.id) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(114.dp)
                                        .height(66.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF1F2937)),
                                ) {
                                    MediarrAsyncImage(
                                        model = baseUrl?.let { container.jellyfinApi.buildPrimaryImageUrl(it, ep.id, 320) },
                                        contentDescription = ep.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(GlassDark)
                                            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                            .clickable { onPlayItem(ep.id, epPlayTitle) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Rounded.PlayArrow,
                                            contentDescription = stringResource(R.string.jellyfin_play_now),
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    if (ep.playbackProgressFraction > 0f) {
                                        CinematicProgressBar(
                                            progress = ep.playbackProgressFraction,
                                            color = PrimaryViolet,
                                            endColor = SecondaryCyan,
                                            trackColor = Color.Black.copy(alpha = 0.5f),
                                            height = 3.dp,
                                            modifier = Modifier.align(Alignment.BottomCenter),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "E${ep.indexNumber ?: 0} • ${ep.name}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (ep.userData?.played == true) {
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "Watched",
                                                tint = SuccessGreen,
                                                modifier = Modifier.size(15.dp),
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
                                Spacer(Modifier.width(6.dp))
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
                                                    val url = baseUrl ?: return@IconButton
                                                    if (canStartOfflineDownload()) {
                                                        container.offlineDownloads.startDownload(
                                                            baseUrl = url,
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
                                            style = MaterialTheme.typography.labelSmall.tabularNums(),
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

                // Technical & Studio Media Info Card (gives movies & shows structured depth)
                val directors = media.people
                    .filter { it.type.equals("Director", ignoreCase = true) && it.name.isNotBlank() }
                    .map { it.name }
                    .distinct()
                    .take(3)
                val studioList = media.studios.map { it.name }.filter { it.isNotBlank() }.distinct().take(3)
                val primarySource = media.mediaSources.firstOrNull()
                val audioLangs = primarySource?.mediaStreams.orEmpty()
                    .filter { it.type.equals("Audio", ignoreCase = true) }
                    .mapNotNull { it.language?.trim()?.uppercase()?.takeIf { l -> l.isNotEmpty() && l != "UND" } }
                    .distinct()
                val subLangs = primarySource?.mediaStreams.orEmpty()
                    .filter { it.type.equals("Subtitle", ignoreCase = true) }
                    .mapNotNull { it.language?.trim()?.uppercase()?.takeIf { l -> l.isNotEmpty() && l != "UND" } }
                    .distinct()
                val mediaFacts = buildList {
                    if (directors.isNotEmpty()) {
                        add(resources.getString(R.string.jellyfin_director) to directors.joinToString(", "))
                    }
                    if (studioList.isNotEmpty()) {
                        add(resources.getString(R.string.jellyfin_studio) to studioList.joinToString(", "))
                    }
                    primarySource?.container?.takeIf { it.isNotBlank() }?.let {
                        add(resources.getString(R.string.jellyfin_container) to it.uppercase())
                    }
                    media.primaryFileSizeBytes?.takeIf { it > 0L }?.let {
                        add(resources.getString(R.string.jellyfin_file_size) to formatBytes(it))
                    }
                    if (audioLangs.isNotEmpty()) {
                        add(resources.getString(R.string.jellyfin_audio_tracks) to audioLangs.take(5).joinToString(", "))
                    }
                    if (subLangs.isNotEmpty()) {
                        val suffix = if (subLangs.size > 5) " +${subLangs.size - 5}" else ""
                        add(resources.getString(R.string.jellyfin_subtitle_tracks) to subLangs.take(5).joinToString(", ") + suffix)
                    }
                }
                if (mediaFacts.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SectionHeader(title = stringResource(R.string.jellyfin_media_details))
                            CinematicCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    mediaFacts.chunked(2).forEachIndexed { idx, pair ->
                                        if (idx > 0) HorizontalDivider(color = HairlineLight)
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

                // More Like This Similar Titles Rail
                if (similarItems.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(
                                title = stringResource(R.string.jellyfin_more_like_this),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(similarItems, key = { "sim_${it.id}" }) { sim ->
                                    Column(
                                        modifier = Modifier
                                            .width(112.dp)
                                            .clickable { onOpenItem(sim.id) },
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
                                                model = baseUrl?.let { container.jellyfinApi.buildPrimaryImageUrl(it, sim.id, 300) },
                                                contentDescription = sim.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            sim.communityRating?.takeIf { it > 0.0 }?.let { score ->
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
                                            text = sim.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        sim.productionYear?.let { yr ->
                                            Text(
                                                text = yr.toString(),
                                                style = MaterialTheme.typography.labelSmall.tabularNums(),
                                                color = TextSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating frosted top controls overlaid smoothly on top of the full-bleed hero
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    containerColor = GlassDark,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isFav = media.userData?.isFavorite == true
                    GlassIconButton(
                        icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(
                            if (isFav) R.string.jellyfin_remove_favorite else R.string.jellyfin_add_favorite,
                        ),
                        onClick = { if (!togglingFavorite) toggleFavorite() },
                        tint = if (isFav) ErrorRose else Color.White,
                        containerColor = GlassDark,
                    )
                    val isWatched = media.userData?.played == true
                    GlassIconButton(
                        icon = if (isWatched) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                        contentDescription = stringResource(
                            if (isWatched) R.string.jellyfin_mark_unwatched else R.string.jellyfin_mark_watched,
                        ),
                        onClick = { if (!togglingPlayed) toggleWatched() },
                        tint = if (isWatched) SuccessGreen else Color.White,
                        containerColor = GlassDark,
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.SettingsRemote,
                        contentDescription = "Remote Control",
                        onClick = { onOpenRemote(null) },
                        containerColor = GlassDark,
                    )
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
                            CinematicCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 14.dp,
                                onClick = {
                                    val url = baseUrl ?: return@CinematicCard
                                    val resumeTicks = target.userData?.playbackPositionTicks?.takeIf { it > 0L }
                                    castTargetItem = null
                                    scope.launch {
                                        when (val res = container.jellyfinApi.playOnSession(url, svcConfig, session.id, target.id, resumeTicks)) {
                                            is ApiResult.Success -> onOpenRemote(session.id)
                                            is ApiResult.Error -> snackbarHostState.showSnackbar(
                                                resources.getString(R.string.jellyfin_cast_failed, res.message),
                                            )
                                        }
                                    }
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Rounded.Tv, contentDescription = null, tint = PrimaryVioletSoft)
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
    if (confirmDeleteOffline && currentMedia != null) {
        val deletedMsg = stringResource(R.string.offline_download_removed, currentMedia.name)
        AlertDialog(
            onDismissRequest = { confirmDeleteOffline = false },
            title = { Text(stringResource(R.string.offline_delete_title)) },
            text = { Text(stringResource(R.string.offline_delete_confirm, currentMedia.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteOffline = false
                        container.offlineDownloads.cancelOrDelete(currentMedia.id)
                        scope.launch { snackbarHostState.showSnackbar(deletedMsg) }
                    },
                ) {
                    Text(stringResource(R.string.action_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteOffline = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showSubtitlesSheet && currentMedia != null) {
        val bazarrReady = config.isConfigured(ServiceType.BAZARR)
        val lingarrReady = config.isConfigured(ServiceType.LINGARR)
        val installedTracks = remember(currentMedia) {
            currentMedia.mediaSources.firstOrNull()?.mediaStreams.orEmpty()
                .filter { it.type.equals("Subtitle", ignoreCase = true) }
                .mapNotNull { stream ->
                    stream.displayTitle?.trim()?.takeIf { it.isNotEmpty() }
                        ?: stream.language?.trim()?.takeIf { it.isNotEmpty() && !it.equals("und", ignoreCase = true) }?.uppercase()
                }
                .distinct()
        }
        SubtitlesManagementSheet(
            installedTracks = installedTracks,
            bazarrReady = bazarrReady,
            lingarrReady = lingarrReady,
            onDismiss = { showSubtitlesSheet = false },
            onAutoSearch = {
                showSubtitlesSheet = false
                if (!subActionBusy) {
                    subActionBusy = true
                    scope.launch {
                        val msg = triggerBazarrSubtitleSearch(
                            context = context,
                            container = container,
                            config = config,
                            title = currentMedia.name,
                            isSeriesOrEpisode = currentMedia.isSeries || currentMedia.type.equals("Episode", ignoreCase = true),
                            seriesName = currentMedia.seriesName,
                            preferredLanguage = config.preferredSubtitleLanguage,
                        )
                        subActionBusy = false
                        snackbarHostState.showSnackbar(msg)
                    }
                }
            },
            onPickManually = {
                showSubtitlesSheet = false
                if (!subActionBusy) showManualSubDialog = true
            },
            onAutoSync = {
                showSubtitlesSheet = false
                if (!subActionBusy) {
                    subActionBusy = true
                    scope.launch {
                        val msg = triggerBazarrSubtitleSync(
                            context = context,
                            container = container,
                            config = config,
                            title = currentMedia.name,
                            isSeriesOrEpisode = currentMedia.isSeries || currentMedia.type.equals("Episode", ignoreCase = true),
                            seriesName = currentMedia.seriesName,
                            seasonNumber = currentMedia.parentIndexNumber,
                            episodeNumber = currentMedia.indexNumber,
                            preferredLanguage = config.preferredSubtitleLanguage,
                        )
                        subActionBusy = false
                        snackbarHostState.showSnackbar(msg)
                    }
                }
            },
            onTranslate = {
                showSubtitlesSheet = false
                if (!subActionBusy) {
                    subActionBusy = true
                    scope.launch {
                        val target = config.preferredSubtitleLanguage
                            .takeIf { it.isNotBlank() && !it.equals(SUBTITLE_PREF_OFF, ignoreCase = true) }
                            ?: Locale.getDefault().language
                        val msg = triggerLingarrTranslation(
                            context = context,
                            container = container,
                            config = config,
                            title = currentMedia.name,
                            isSeriesOrEpisode = currentMedia.isSeries || currentMedia.type.equals("Episode", ignoreCase = true),
                            seriesName = currentMedia.seriesName,
                            targetLanguage = target,
                        )
                        subActionBusy = false
                        snackbarHostState.showSnackbar(msg)
                    }
                }
            },
        )
    }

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
                                            .clip(RoundedCornerShape(8.dp)),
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
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Text(
            text = person.name,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (!person.role.isNullOrBlank()) {
            Text(
                text = person.role,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SubtitlesManagementSheet(
    installedTracks: List<String>,
    bazarrReady: Boolean,
    lingarrReady: Boolean,
    onDismiss: () -> Unit,
    onAutoSearch: () -> Unit,
    onPickManually: () -> Unit,
    onAutoSync: () -> Unit,
    onTranslate: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.sub_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sub_sheet_installed_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
                if (installedTracks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.sub_sheet_none_installed),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        installedTracks.forEach { track ->
                            GlassMetaChip(
                                text = track,
                                tint = SuccessGreen,
                                containerColor = SuccessGreen.copy(alpha = 0.14f),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            if (bazarrReady) {
                SubtitleSheetActionRow(
                    icon = Icons.Rounded.Search,
                    accent = PrimaryViolet,
                    title = stringResource(R.string.sub_sheet_auto_search_title),
                    description = stringResource(R.string.sub_sheet_auto_search_desc),
                    onClick = onAutoSearch,
                )
                SubtitleSheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.List,
                    accent = SecondaryCyan,
                    title = stringResource(R.string.sub_sheet_pick_title),
                    description = stringResource(R.string.sub_sheet_pick_desc),
                    onClick = onPickManually,
                )
                SubtitleSheetActionRow(
                    icon = Icons.Rounded.Sync,
                    accent = WarningAmber,
                    title = stringResource(R.string.sub_sheet_sync_title),
                    description = stringResource(R.string.sub_sheet_sync_desc),
                    onClick = onAutoSync,
                )
            }
            if (lingarrReady) {
                SubtitleSheetActionRow(
                    icon = Icons.Rounded.Translate,
                    accent = SuccessGreen,
                    title = stringResource(R.string.sub_sheet_translate_title),
                    description = stringResource(R.string.sub_sheet_translate_desc),
                    onClick = onTranslate,
                )
            }
        }
    }
}

@Composable
private fun SubtitleSheetActionRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    CinematicCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
