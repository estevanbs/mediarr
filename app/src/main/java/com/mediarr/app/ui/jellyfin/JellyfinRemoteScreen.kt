package com.mediarr.app.ui.jellyfin

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.ui.components.AnimatedPlayPauseMorphIcon
import com.mediarr.app.core.model.JellyfinMediaStream
import com.mediarr.app.core.model.JellyfinSessionInfo
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.ui.components.CinematicCard
import com.mediarr.app.ui.components.CinematicEmptyState
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.GlassIconButton
import com.mediarr.app.ui.components.GlassMetaChip
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.components.TonalFilterPill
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
import com.mediarr.app.ui.theme.tabularNums
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JellyfinRemoteScreen(
    container: AppContainer,
    config: ServerConfig,
    initialSessionId: String? = null,
    onBack: () -> Unit,
    onOpenItem: (String) -> Unit = {},
) {
    val resources = LocalResources.current
    val configuration = LocalConfiguration.current
    val isCompactHeight = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenHeightDp < 500
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
    val svcConfig = config.serviceConfig(ServiceType.JELLYFIN)

    var sessions by remember { mutableStateOf<List<JellyfinSessionInfo>>(emptyList()) }
    var selectedSessionId by remember(initialSessionId) { mutableStateOf(initialSessionId) }
    var isLoading by remember { mutableStateOf(true) }
    var isPullRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var loadedStreamsItemId by remember { mutableStateOf<String?>(null) }
    var mediaStreams by remember { mutableStateOf<List<JellyfinMediaStream>>(emptyList()) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }

    var isSeeking by remember { mutableStateOf(false) }
    var seekSliderValue by remember { mutableFloatStateOf(0f) }
    var isAdjustingVolume by remember { mutableStateOf(false) }
    var volumeSliderValue by remember { mutableFloatStateOf(50f) }

    fun refreshSessions(showSpinner: Boolean = false, userPull: Boolean = false) {
        if (baseUrl == null) {
            isPullRefreshing = false
            return
        }
        scope.launch {
            if (userPull) isPullRefreshing = true
            if (showSpinner) isLoading = true
            when (val res = container.jellyfinApi.getControllableSessions(baseUrl, svcConfig, svcConfig.userId)) {
                is ApiResult.Success -> {
                    sessions = res.data
                    errorMessage = null
                    if (selectedSessionId == null || res.data.none { it.id == selectedSessionId }) {
                        selectedSessionId = res.data.firstOrNull { it.nowPlayingItem != null }?.id
                            ?: res.data.firstOrNull()?.id
                    }
                }
                is ApiResult.Error -> errorMessage = res.message
            }
            isLoading = false
            isPullRefreshing = false
        }
    }

    LaunchedEffect(baseUrl, svcConfig.accessToken, svcConfig.apiKey) {
        if (baseUrl == null) {
            errorMessage = "Jellyfin is not configured"
            isLoading = false
            return@LaunchedEffect
        }
        refreshSessions(showSpinner = true)
        while (isActive) {
            delay(2_500L)
            refreshSessions(showSpinner = false)
        }
    }

    val activeSession = sessions.firstOrNull { it.id == selectedSessionId }
    val nowPlaying = activeSession?.nowPlayingItem
    val playState = activeSession?.playState

    LaunchedEffect(playState?.positionTicks, nowPlaying?.runTimeTicks) {
        if (!isSeeking) {
            val total = nowPlaying?.runTimeTicks ?: 0L
            val pos = playState?.positionTicks ?: 0L
            seekSliderValue = if (total > 0L) (pos.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
        }
    }
    LaunchedEffect(playState?.volumeLevel) {
        if (!isAdjustingVolume && playState?.volumeLevel != null) {
            volumeSliderValue = playState.volumeLevel.toFloat().coerceIn(0f, 100f)
        }
    }

    LaunchedEffect(nowPlaying?.id, baseUrl) {
        val itemId = nowPlaying?.id
        if (itemId == null || baseUrl == null || svcConfig.userId.isBlank()) {
            loadedStreamsItemId = null
            mediaStreams = emptyList()
            return@LaunchedEffect
        }
        if (itemId != loadedStreamsItemId) {
            loadedStreamsItemId = itemId
            val inlineStreams = nowPlaying.mediaSources.firstOrNull()?.mediaStreams.orEmpty()
            if (inlineStreams.isNotEmpty()) {
                mediaStreams = inlineStreams
            } else {
                val detail = container.jellyfinApi.getItemDetail(baseUrl, svcConfig, svcConfig.userId, itemId)
                mediaStreams = (detail as? ApiResult.Success)?.data?.mediaSources?.firstOrNull()?.mediaStreams.orEmpty()
            }
        }
    }

    fun sendPlaystate(command: String, seekTicks: Long? = null) {
        val url = baseUrl ?: return
        val sessionId = activeSession?.id ?: return
        scope.launch {
            val res = container.jellyfinApi.sendPlaystateCommand(url, svcConfig, sessionId, command, seekTicks)
            if (res is ApiResult.Error) {
                snackbarHostState.showSnackbar(resources.getString(R.string.msg_remote_failed, res.message))
            } else {
                delay(250L)
                refreshSessions(showSpinner = false)
            }
        }
    }

    fun sendGeneral(command: String, args: Map<String, String> = emptyMap()) {
        val url = baseUrl ?: return
        val sessionId = activeSession?.id ?: return
        scope.launch {
            val res = container.jellyfinApi.sendGeneralCommand(url, svcConfig, sessionId, command, args)
            if (res is ApiResult.Error) {
                snackbarHostState.showSnackbar(resources.getString(R.string.msg_remote_failed, res.message))
            } else {
                delay(250L)
                refreshSessions(showSpinner = false)
            }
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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.remote_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    activeSession?.let {
                        Text(
                            text = it.displayLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isPullRefreshing,
            onRefresh = { refreshSessions(showSpinner = false, userPull = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (errorMessage != null) {
                    item {
                        ErrorBanner(message = errorMessage!!, onRetry = { refreshSessions(showSpinner = true) })
                    }
                }

                if (isLoading && sessions.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = PrimaryViolet)
                        }
                    }
                    return@LazyColumn
                }

                if (sessions.isEmpty()) {
                    item {
                        CinematicEmptyState(
                            icon = Icons.Rounded.Cast,
                            title = stringResource(R.string.remote_no_devices_title),
                            subtitle = stringResource(R.string.remote_no_devices_desc),
                            action = {
                                OutlinedButton(
                                    onClick = { refreshSessions(showSpinner = true) },
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text(stringResource(R.string.remote_scan_devices))
                                }
                            },
                        )
                    }
                    return@LazyColumn
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.remote_target_device),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(sessions, key = { it.id }) { session ->
                                val isPlayingNow = session.nowPlayingItem != null
                                TonalFilterPill(
                                    label = session.displayLabel,
                                    selected = session.id == activeSession?.id,
                                    leadingIcon = Icons.Rounded.Tv,
                                    accentColor = if (isPlayingNow) SuccessGreen else PrimaryViolet,
                                    onClick = { selectedSessionId = session.id },
                                )
                            }
                        }
                    }
                }

                if (activeSession != null && baseUrl != null) {
                    item {
                        CinematicCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 22.dp,
                            accentGlow = if (nowPlaying != null) PrimaryViolet else null,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                if (nowPlaying != null) {
                                    val targetDetailId = nowPlaying.seriesId?.takeIf { it.isNotBlank() } ?: nowPlaying.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenItem(targetDetailId) },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        MediarrAsyncImage(
                                            model = container.jellyfinApi.buildPrimaryImageUrl(baseUrl, nowPlaying.id, 260),
                                            contentDescription = nowPlaying.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(68.dp)
                                                .height(100.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(SurfaceHighlight),
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            val isPaused = playState?.isPaused == true
                                            GlassMetaChip(
                                                text = if (isPaused) {
                                                    stringResource(R.string.remote_paused)
                                                } else {
                                                    stringResource(R.string.remote_now_playing)
                                                },
                                                tint = if (isPaused) TextSecondary else SuccessGreen,
                                                containerColor = if (isPaused) SurfaceHighlight else SuccessGreen.copy(alpha = 0.16f),
                                            )
                                            Text(
                                                text = nowPlaying.seriesName ?: nowPlaying.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val sub = if (nowPlaying.seriesName != null) {
                                                "S${nowPlaying.parentIndexNumber ?: 0}E${nowPlaying.indexNumber ?: 0} • ${nowPlaying.name}"
                                            } else {
                                                nowPlaying.productionYear?.toString().orEmpty()
                                            }
                                            if (sub.isNotBlank()) {
                                                Text(
                                                    text = sub,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Open media details",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }

                                    val totalTicks = nowPlaying.runTimeTicks ?: 0L
                                    if (totalTicks > 0L) {
                                        val displayTicks = (seekSliderValue * totalTicks).toLong()
                                        Column {
                                            CinematicThinSlider(
                                                value = seekSliderValue,
                                                onValueChange = {
                                                    isSeeking = true
                                                    seekSliderValue = it
                                                },
                                                onValueChangeFinished = {
                                                    val targetTicks = (seekSliderValue * totalTicks).toLong()
                                                    isSeeking = false
                                                    sendPlaystate("Seek", seekTicks = targetTicks)
                                                },
                                                startColor = PrimaryViolet,
                                                endColor = SecondaryCyan,
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = formatTicksClock(displayTicks),
                                                    style = MaterialTheme.typography.labelSmall.tabularNums(),
                                                    color = TextSecondary,
                                                )
                                                Text(
                                                    text = formatTicksClock(totalTicks),
                                                    style = MaterialTheme.typography.labelSmall.tabularNums(),
                                                    color = TextSecondary,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(PrimaryViolet.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.Tv, contentDescription = null, tint = PrimaryVioletSoft)
                                        }
                                        Column {
                                            Text(activeSession.displayLabel, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text(
                                                text = stringResource(R.string.remote_idle_desc),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(onClick = { sendPlaystate("PreviousTrack") }) {
                                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = TextPrimary)
                                    }
                                    IconButton(onClick = {
                                        val cur = playState?.positionTicks ?: 0L
                                        sendPlaystate("Seek", seekTicks = (cur - 300_000_000L).coerceAtLeast(0L))
                                    }) {
                                        Icon(Icons.Rounded.Replay30, contentDescription = "Rewind 30s", tint = TextPrimary)
                                    }
                                    FilledIconButton(
                                        onClick = { sendPlaystate("PlayPause") },
                                        modifier = Modifier.size(60.dp),
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = PrimaryViolet,
                                            contentColor = Color.White,
                                        ),
                                    ) {
                                        val isActivelyPlaying = playState?.isPaused != true && nowPlaying != null
                                        AnimatedPlayPauseMorphIcon(
                                            isPlaying = isActivelyPlaying,
                                            tint = Color.White,
                                            contentDescription = "Play / Pause",
                                            size = 32.dp,
                                        )
                                    }
                                    IconButton(onClick = {
                                        val cur = playState?.positionTicks ?: 0L
                                        val max = nowPlaying?.runTimeTicks ?: Long.MAX_VALUE
                                        sendPlaystate("Seek", seekTicks = (cur + 300_000_000L).coerceAtMost(max))
                                    }) {
                                        Icon(Icons.Rounded.Forward30, contentDescription = "Forward 30s", tint = TextPrimary)
                                    }
                                    IconButton(onClick = { sendPlaystate("NextTrack") }) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = TextPrimary)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TonalFilterPill(
                                        label = stringResource(R.string.remote_stop),
                                        selected = false,
                                        leadingIcon = Icons.Rounded.Stop,
                                        onClick = { sendPlaystate("Stop") },
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (mediaStreams.any { it.type.equals("Audio", ignoreCase = true) }) {
                                        TonalFilterPill(
                                            label = stringResource(R.string.remote_audio),
                                            selected = false,
                                            leadingIcon = Icons.Rounded.Audiotrack,
                                            onClick = { showAudioDialog = true },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (mediaStreams.any { it.type.equals("Subtitle", ignoreCase = true) }) {
                                        TonalFilterPill(
                                            label = stringResource(R.string.remote_subs),
                                            selected = false,
                                            leadingIcon = Icons.Rounded.Subtitles,
                                            onClick = { showSubtitleDialog = true },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Sculpted Circular Hardware-Style TV D-Pad
                    item {
                        CinematicCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 22.dp,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.remote_navigation),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.align(Alignment.Start),
                                )

                                Box(
                                    modifier = Modifier
                                        .size(188.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(SurfaceHighlight, SurfaceDark),
                                            ),
                                        )
                                        .border(1.dp, HairlineLight, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    IconButton(
                                        onClick = { sendGeneral("MoveUp") },
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(top = 8.dp)
                                            .size(52.dp),
                                    ) {
                                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Up", tint = TextPrimary, modifier = Modifier.size(30.dp))
                                    }
                                    IconButton(
                                        onClick = { sendGeneral("MoveDown") },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 8.dp)
                                            .size(52.dp),
                                    ) {
                                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Down", tint = TextPrimary, modifier = Modifier.size(30.dp))
                                    }
                                    IconButton(
                                        onClick = { sendGeneral("MoveLeft") },
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .padding(start = 8.dp)
                                            .size(52.dp),
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                            contentDescription = "Left",
                                            tint = TextPrimary,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { sendGeneral("MoveRight") },
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .padding(end = 8.dp)
                                            .size(52.dp),
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Right",
                                            tint = TextPrimary,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }

                                    Surface(
                                        onClick = { sendGeneral("Select") },
                                        shape = CircleShape,
                                        color = PrimaryViolet,
                                        modifier = Modifier
                                            .size(68.dp)
                                            .border(2.dp, PrimaryVioletSoft.copy(alpha = 0.65f), CircleShape),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "OK",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White,
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TonalFilterPill(
                                        label = stringResource(R.string.action_back),
                                        selected = false,
                                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                                        onClick = { sendGeneral("Back") },
                                        modifier = Modifier.weight(1f),
                                    )
                                    TonalFilterPill(
                                        label = stringResource(R.string.remote_home),
                                        selected = false,
                                        leadingIcon = Icons.Rounded.Home,
                                        onClick = { sendGeneral("GoHome") },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    // Volume & Fullscreen Card
                    item {
                        CinematicCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        stringResource(R.string.remote_volume, volumeSliderValue.toInt()),
                                        style = MaterialTheme.typography.titleMedium.tabularNums(),
                                        color = TextPrimary,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassIconButton(
                                            icon = if (playState?.isMuted == true) {
                                                Icons.AutoMirrored.Rounded.VolumeOff
                                            } else {
                                                Icons.AutoMirrored.Rounded.VolumeUp
                                            },
                                            contentDescription = "Mute",
                                            onClick = { sendGeneral("ToggleMute") },
                                            tint = if (playState?.isMuted == true) PrimaryVioletSoft else TextPrimary,
                                            size = 36.dp,
                                        )
                                        GlassIconButton(
                                            icon = Icons.Rounded.Fullscreen,
                                            contentDescription = "Toggle fullscreen",
                                            onClick = { sendGeneral("ToggleFullscreen") },
                                            size = 36.dp,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        onClick = { sendGeneral("VolumeDown") },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier.size(40.dp),
                                    ) { Text("−", color = TextPrimary) }
                                    CinematicThinSlider(
                                        value = (volumeSliderValue / 100f).coerceIn(0f, 1f),
                                        onValueChange = { frac ->
                                            isAdjustingVolume = true
                                            volumeSliderValue = (frac * 100f).coerceIn(0f, 100f)
                                        },
                                        onValueChangeFinished = {
                                            isAdjustingVolume = false
                                            sendGeneral("SetVolume", mapOf("Volume" to volumeSliderValue.toInt().toString()))
                                        },
                                        startColor = SecondaryCyan,
                                        endColor = SecondaryCyan,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = { sendGeneral("VolumeUp") },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier.size(40.dp),
                                    ) { Text("+", color = TextPrimary) }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showAudioDialog) {
        val audioTracks = mediaStreams.filter { it.type.equals("Audio", ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { showAudioDialog = false },
            title = { Text(stringResource(R.string.remote_audio_track)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    audioTracks.forEach { track ->
                        val onPick = {
                            sendGeneral("SetAudioStreamIndex", mapOf("Index" to track.index.toString()))
                            showAudioDialog = false
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onPick),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = playState?.audioStreamIndex == track.index,
                                onClick = onPick,
                            )
                            Text(
                                text = track.displayTitle ?: track.title ?: track.language ?: "Track ${track.index}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    if (showSubtitleDialog) {
        val subTracks = mediaStreams.filter { it.type.equals("Subtitle", ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            title = { Text(stringResource(R.string.jellyfin_subtitles)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    val onPickOff = {
                        sendGeneral("SetSubtitleStreamIndex", mapOf("Index" to "-1"))
                        showSubtitleDialog = false
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onPickOff),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = playState?.subtitleStreamIndex == null || playState.subtitleStreamIndex == -1,
                            onClick = onPickOff,
                        )
                        Text(stringResource(R.string.jellyfin_off))
                    }
                    subTracks.forEach { track ->
                        val onPick = {
                            sendGeneral("SetSubtitleStreamIndex", mapOf("Index" to track.index.toString()))
                            showSubtitleDialog = false
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onPick),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = playState?.subtitleStreamIndex == track.index,
                                onClick = onPick,
                            )
                            Text(
                                text = track.displayTitle ?: track.title ?: track.language ?: "Track ${track.index}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSubtitleDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CinematicThinSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    startColor: Color,
    endColor: Color,
    modifier: Modifier = Modifier,
) {
    val clamped = value.coerceIn(0f, 1f)
    val sliderState = remember { SliderState(value = clamped) }
    LaunchedEffect(clamped) {
        if (kotlin.math.abs(sliderState.value - clamped) > 0.001f) {
            sliderState.value = clamped
        }
    }
    Slider(
        state = sliderState,
        onValueChange = { frac ->
            sliderState.value = frac
            onValueChange(frac)
        },
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier,
        thumb = {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, startColor, CircleShape),
            )
        },
        track = { state ->
            val fraction = state.value.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.14f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(startColor, endColor),
                            ),
                        ),
                )
            }
        },
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = startColor,
        ),
    )
}

private fun formatTicksClock(ticks: Long): String {
    val totalSeconds = (ticks / 10_000_000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
