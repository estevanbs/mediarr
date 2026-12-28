package com.mediarr.app.ui.arr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.LingarrMovie
import com.mediarr.app.core.model.LingarrShow
import com.mediarr.app.core.model.LingarrTranslationRequest
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.ui.components.CinematicCard
import com.mediarr.app.ui.components.CinematicEmptyState
import com.mediarr.app.ui.components.CinematicProgressBar
import com.mediarr.app.ui.components.CinematicSearchField
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.GlassIconButton
import com.mediarr.app.ui.components.GlassMetaChip
import com.mediarr.app.ui.components.MetricPill
import com.mediarr.app.ui.components.SegmentedControlRow
import com.mediarr.app.ui.components.ServiceNotConfiguredCard
import com.mediarr.app.ui.components.TonalFilterPill
import com.mediarr.app.ui.theme.ErrorRose
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.PrimaryVioletSoft
import com.mediarr.app.ui.theme.SecondaryCyan
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val LINGARR_TARGET_PRESETS = listOf("pt-BR", "pt", "en", "es")

@Composable
internal fun LingarrPanel(
    container: AppContainer,
    config: ServerConfig,
    refreshKey: Int,
    snackbarHostState: SnackbarHostState,
    onOpenSettings: () -> Unit,
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val baseUrl = config.resolveBaseUrl(ServiceType.LINGARR)
    val svcConfig = config.serviceConfig(ServiceType.LINGARR)

    if (baseUrl == null || !svcConfig.enabled) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            ServiceNotConfiguredCard(
                service = ServiceType.LINGARR,
                reason = stringResource(R.string.lingarr_configure_hint),
                onOpenSettings = onOpenSettings,
            )
        }
        return
    }

    val cache = container.uiCache
    var subTab by remember { mutableIntStateOf(0) } // 0=Queue, 1=Movies, 2=Shows
    var requests by remember { mutableStateOf(cache.lingarrRequests.orEmpty()) }
    var stats by remember { mutableStateOf(cache.lingarrStats) }
    var movies by remember { mutableStateOf(cache.lingarrMovies.orEmpty()) }
    var shows by remember { mutableStateOf(cache.lingarrShows.orEmpty()) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(ArrSortOption.TITLE_ASC) }
    var targetLanguage by remember { mutableStateOf("pt-BR") }
    var isLoading by remember { mutableStateOf(cache.lingarrRequests == null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun load(query: String = searchQuery) {
        val hasCached = when (subTab) {
            0 -> cache.lingarrRequests != null
            1 -> cache.lingarrMovies != null && query.isBlank()
            else -> cache.lingarrShows != null && query.isBlank()
        }
        if (!hasCached) isLoading = true
        scope.launch {
            errorMessage = null
            when (subTab) {
                0 -> {
                    when (val reqRes = container.lingarrApi.getTranslationRequests(baseUrl, svcConfig)) {
                        is ApiResult.Success -> {
                            requests = reqRes.data.items
                            cache.lingarrRequests = reqRes.data.items
                            cache.persistAsync()
                        }
                        is ApiResult.Error -> errorMessage = reqRes.message
                    }
                    when (val statRes = container.lingarrApi.getStatistics(baseUrl, svcConfig)) {
                        is ApiResult.Success -> {
                            stats = statRes.data
                            cache.lingarrStats = statRes.data
                        }
                        is ApiResult.Error -> Unit
                    }
                }
                1 -> {
                    when (val movRes = container.lingarrApi.getMovies(baseUrl, svcConfig, searchQuery = query)) {
                        is ApiResult.Success -> {
                            movies = movRes.data.items
                            if (query.isBlank()) {
                                cache.lingarrMovies = movRes.data.items
                                cache.persistAsync()
                            }
                        }
                        is ApiResult.Error -> errorMessage = movRes.message
                    }
                }
                else -> {
                    when (val showRes = container.lingarrApi.getShows(baseUrl, svcConfig, searchQuery = query)) {
                        is ApiResult.Success -> {
                            shows = showRes.data.items
                            if (query.isBlank()) {
                                cache.lingarrShows = showRes.data.items
                                cache.persistAsync()
                            }
                        }
                        is ApiResult.Error -> errorMessage = showRes.message
                    }
                }
            }
            isLoading = false
        }
    }

    LaunchedEffect(baseUrl, svcConfig.apiKey, subTab, refreshKey) {
        if (subTab == 0) {
            searchQuery = ""
        }
        load(query = if (subTab == 0) "" else searchQuery.trim())
    }

    LaunchedEffect(subTab, searchQuery) {
        if (subTab == 0) return@LaunchedEffect
        delay(350L)
        load(query = searchQuery.trim())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SegmentedControlRow(
                    labels = listOf(
                        stringResource(R.string.arr_queue),
                        stringResource(R.string.arr_movies),
                        stringResource(R.string.arr_series),
                    ),
                    selectedIndex = subTab,
                    onSelect = { subTab = it },
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f),
                )
                GlassIconButton(
                    icon = Icons.Rounded.Sync,
                    contentDescription = "Sync libraries",
                    onClick = {
                        scope.launch {
                            val r = container.lingarrApi.syncLibraries(baseUrl, svcConfig)
                            snackbarHostState.showSnackbar(
                                if (r is ApiResult.Success) {
                                    resources.getString(R.string.lingarr_sync_started)
                                } else {
                                    (r as ApiResult.Error).message
                                },
                            )
                        }
                    },
                    tint = SuccessGreen,
                    size = 38.dp,
                    iconSize = 19.dp,
                )
            }
        }

        if (errorMessage != null) {
            item { ErrorBanner(message = errorMessage!!, onRetry = { load() }) }
        }

        if (subTab == 0) {
            stats?.let { st ->
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricPill(
                            label = stringResource(R.string.lingarr_files_translated),
                            value = st.totalFilesTranslated.toString(),
                            accent = SuccessGreen,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        MetricPill(
                            label = stringResource(R.string.lingarr_lines_translated),
                            value = st.totalLinesTranslated.toString(),
                            accent = PrimaryVioletSoft,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        MetricPill(
                            label = stringResource(R.string.lingarr_library_count),
                            value = "${st.totalMovies} / ${st.totalEpisodes}",
                            accent = SecondaryCyan,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }

            if (isLoading && requests.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = PrimaryViolet)
                    }
                }
            }

            if (!isLoading && requests.isEmpty() && errorMessage == null) {
                item {
                    CinematicEmptyState(
                        icon = Icons.Rounded.Translate,
                        title = stringResource(R.string.lingarr_no_requests),
                        accent = SuccessGreen,
                    )
                }
            }

            items(requests, key = { it.id }) { req ->
                LingarrRequestCard(
                    request = req,
                    onCancel = {
                        scope.launch {
                            val r = container.lingarrApi.cancelRequest(baseUrl, svcConfig, req)
                            snackbarHostState.showSnackbar(
                                if (r is ApiResult.Success) {
                                    resources.getString(R.string.lingarr_request_cancelled)
                                } else {
                                    (r as ApiResult.Error).message
                                },
                            )
                            load()
                        }
                    },
                    onRetry = {
                        scope.launch {
                            val r = container.lingarrApi.retryRequest(baseUrl, svcConfig, req)
                            snackbarHostState.showSnackbar(
                                if (r is ApiResult.Success) {
                                    resources.getString(R.string.lingarr_request_retried)
                                } else {
                                    (r as ApiResult.Error).message
                                },
                            )
                            load()
                        }
                    },
                    onRemove = {
                        scope.launch {
                            val r = container.lingarrApi.removeRequest(baseUrl, svcConfig, req)
                            snackbarHostState.showSnackbar(
                                if (r is ApiResult.Success) {
                                    resources.getString(R.string.lingarr_request_removed)
                                } else {
                                    (r as ApiResult.Error).message
                                },
                            )
                            load()
                        }
                    },
                )
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CinematicSearchField(
                        value = searchQuery,
                        onValueChange = { next -> searchQuery = next },
                        onSearch = { load(query = searchQuery.trim()) },
                        placeholder = stringResource(
                            if (subTab == 1) R.string.lingarr_filter_movies else R.string.lingarr_filter_shows,
                        ),
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item {
                            Text(
                                text = stringResource(R.string.lingarr_target_lang),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                modifier = Modifier.padding(end = 2.dp),
                            )
                        }
                        items(LINGARR_TARGET_PRESETS) { code ->
                            TonalFilterPill(
                                label = code,
                                selected = targetLanguage == code,
                                accentColor = SuccessGreen,
                                onClick = { targetLanguage = code },
                            )
                        }
                    }
                    ArrOrderByButton(
                        selected = sortOption,
                        options = LINGARR_SORT_OPTIONS,
                        onSelect = { sortOption = it },
                        accentColor = SuccessGreen,
                    )
                }
            }

            if (subTab == 1) {
                if (isLoading && movies.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = PrimaryViolet)
                        }
                    }
                }
                if (!isLoading && movies.isEmpty() && errorMessage == null) {
                    item { Text(stringResource(R.string.lingarr_no_movies), color = TextSecondary) }
                }
                val sortedMovies = sortLingarrMovies(movies, sortOption)
                items(sortedMovies, key = { it.id }) { movie ->
                    LingarrMovieCard(
                        movie = movie,
                        targetLanguage = targetLanguage,
                        onTranslate = {
                            scope.launch {
                                val r = container.lingarrApi.bulkTranslate(
                                    baseUrl = baseUrl,
                                    config = svcConfig,
                                    mediaIds = listOf(movie.id),
                                    targetLanguage = targetLanguage,
                                    mediaType = "Movie",
                                )
                                snackbarHostState.showSnackbar(
                                    if (r is ApiResult.Success) {
                                        resources.getString(R.string.lingarr_translate_queued, movie.title, targetLanguage)
                                    } else {
                                        (r as ApiResult.Error).message
                                    },
                                )
                            }
                        },
                    )
                }
            } else {
                if (isLoading && shows.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = PrimaryViolet)
                        }
                    }
                }
                if (!isLoading && shows.isEmpty() && errorMessage == null) {
                    item { Text(stringResource(R.string.lingarr_no_shows), color = TextSecondary) }
                }
                val sortedShows = sortLingarrShows(shows, sortOption)
                items(sortedShows, key = { it.id }) { show ->
                    LingarrShowCard(
                        show = show,
                        targetLanguage = targetLanguage,
                        onTranslate = {
                            scope.launch {
                                val r = container.lingarrApi.bulkTranslate(
                                    baseUrl = baseUrl,
                                    config = svcConfig,
                                    mediaIds = listOf(show.id),
                                    targetLanguage = targetLanguage,
                                    mediaType = "Show",
                                )
                                snackbarHostState.showSnackbar(
                                    if (r is ApiResult.Success) {
                                        resources.getString(R.string.lingarr_translate_queued, show.title, targetLanguage)
                                    } else {
                                        (r as ApiResult.Error).message
                                    },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LingarrRequestCard(
    request: LingarrTranslationRequest,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    val badgeColor = when {
        request.isCompleted -> SuccessGreen
        request.isActive -> SecondaryCyan
        request.isFailed -> ErrorRose
        else -> WarningAmber
    }
    CinematicCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = request.title.ifBlank { "${request.mediaType} #${request.mediaId}" },
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val pair = listOf(
                        request.sourceLanguage.uppercase(),
                        request.targetLanguage.uppercase(),
                    ).filter { it.isNotBlank() }.joinToString(" → ")
                    Text(
                        text = listOf(request.mediaType, pair).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                GlassMetaChip(
                    text = request.status,
                    tint = badgeColor,
                    containerColor = badgeColor.copy(alpha = 0.16f),
                )
            }

            val pct = request.progress
            if (request.isActive && pct != null) {
                val fraction = (if (pct > 1f) pct / 100f else pct).coerceIn(0f, 1f)
                CinematicProgressBar(
                    progress = fraction,
                    color = SecondaryCyan,
                    endColor = PrimaryViolet,
                    height = 5.dp,
                )
            }

            if (!request.errorMessage.isNullOrBlank()) {
                Text(
                    text = request.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRose,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (request.isActive) {
                    IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_cancel),
                            tint = WarningAmber,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (request.isFailed) {
                    IconButton(onClick = onRetry, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_retry),
                            tint = PrimaryVioletSoft,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_remove),
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LingarrMovieCard(
    movie: LingarrMovie,
    targetLanguage: String,
    onTranslate: () -> Unit,
) {
    CinematicCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val langs = movie.subtitles.map { it.language.uppercase() }.filter { it.isNotBlank() }.distinct()
                if (langs.isNotEmpty()) {
                    Text(
                        text = langs.take(6).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onTranslate,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SuccessGreen.copy(alpha = 0.20f),
                    contentColor = SuccessGreen,
                ),
                modifier = Modifier.height(34.dp),
            ) {
                Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${stringResource(R.string.lingarr_translate)} ($targetLanguage)",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun LingarrShowCard(
    show: LingarrShow,
    targetLanguage: String,
    onTranslate: () -> Unit,
) {
    CinematicCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = show.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onTranslate,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SuccessGreen.copy(alpha = 0.20f),
                    contentColor = SuccessGreen,
                ),
                modifier = Modifier.height(34.dp),
            ) {
                Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${stringResource(R.string.lingarr_translate)} ($targetLanguage)",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
