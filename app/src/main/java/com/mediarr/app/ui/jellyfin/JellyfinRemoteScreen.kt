package com.mediarr.app.ui.jellyfin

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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyfinMediaStream
import com.mediarr.app.core.model.JellyfinSessionInfo
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.ui.components.ErrorBanner
import com.mediarr.app.ui.components.MediarrAsyncImage
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.OutlineSubtle
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SecondaryCyan
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.SurfaceHighlight
import com.mediarr.app.ui.theme.TextSecondary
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
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
    val svcConfig = config.serviceConfig(ServiceType.JELLYFIN)

    var sessions by remember { mutableStateOf<List<JellyfinSessionInfo>>(emptyList()) }
    var selectedSessionId by remember(initialSessionId) { mutableStateOf(initialSessionId) }
    var isLoading by remember { mutableStateOf(true) }
    var isPullRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Media streams for the active NowPlayingItem (for remote audio/subtitle track switching)
    var loadedStreamsItemId by remember { mutableStateOf<String?>(null) }
    var mediaStreams by remember { mutableStateOf<List<JellyfinMediaStream>>(emptyList()) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }

    // Local slider tracking while user drags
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
                        // Prefer a device that is currently playing, otherwise the first controllable session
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

    // Poll active sessions every 2.5s while remote screen is open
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

    // Sync sliders with live session state when user isn't dragging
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

    // Fetch full media streams for NowPlayingItem so we can switch audio/subtitles remotely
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
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(stringResource(R.string.remote_title), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                },
            )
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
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
                        CircularProgressIndicator()
                    }
                }
                return@LazyColumn
            }

            if (sessions.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cast,
                                contentDescription = null,
                                tint = PrimaryViolet,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(stringResource(R.string.remote_no_devices_title), style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = stringResource(R.string.remote_no_devices_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            OutlinedButton(onClick = { refreshSessions(showSpinner = true) }) {
                                Text(stringResource(R.string.remote_scan_devices))
                            }
                        }
                    }
                }
                return@LazyColumn
            }

            // Device Picker Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.remote_target_device), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sessions, key = { it.id }) { session ->
                            val isPlayingNow = session.nowPlayingItem != null
                            FilterChip(
                                selected = session.id == activeSession?.id,
                                onClick = { selectedSessionId = session.id },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isPlayingNow) SuccessGreen else TextSecondary),
                                    )
                                },
                                label = { Text(session.displayLabel, maxLines = 1) },
                            )
                        }
                    }
                }
            }

            // Now Playing & Playback Transport Card
            if (activeSession != null && baseUrl != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (nowPlaying != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    MediarrAsyncImage(
                                        model = container.jellyfinApi.buildPrimaryImageUrl(baseUrl, nowPlaying.id, 240),
                                        contentDescription = nowPlaying.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(64.dp)
                                            .height(94.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(SurfaceHighlight),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = if (playState?.isPaused == true) {
                                                stringResource(R.string.remote_paused)
                                            } else {
                                                stringResource(R.string.remote_now_playing)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (playState?.isPaused == true) TextSecondary else SuccessGreen,
                                        )
                                        Text(
                                            text = nowPlaying.seriesName ?: nowPlaying.name,
                                            style = MaterialTheme.typography.titleMedium,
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
                                }

                                // Seek bar
                                val totalTicks = nowPlaying.runTimeTicks ?: 0L
                                if (totalTicks > 0L) {
                                    val displayTicks = (seekSliderValue * totalTicks).toLong()
                                    Column {
                                        Slider(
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
                                            colors = SliderDefaults.colors(
                                                thumbColor = PrimaryViolet,
                                                activeTrackColor = PrimaryViolet,
                                            ),
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = formatTicksClock(displayTicks),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                            )
                                            Text(
                                                text = formatTicksClock(totalTicks),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                            )
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Rounded.Tv, contentDescription = null, tint = PrimaryViolet)
                                    Column {
                                        Text(activeSession.displayLabel, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = stringResource(R.string.remote_idle_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                    }
                                }
                            }

                            // Transport controls row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(onClick = { sendPlaystate("PreviousTrack") }) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous")
                                }
                                IconButton(onClick = {
                                    val cur = playState?.positionTicks ?: 0L
                                    sendPlaystate("Seek", seekTicks = (cur - 300_000_000L).coerceAtLeast(0L))
                                }) {
                                    Icon(Icons.Rounded.Replay30, contentDescription = "Rewind 30s")
                                }
                                FilledIconButton(
                                    onClick = { sendPlaystate("PlayPause") },
                                    modifier = Modifier.size(56.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = PrimaryViolet,
                                        contentColor = Color.White,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = if (playState?.isPaused == true || nowPlaying == null) {
                                            Icons.Rounded.PlayArrow
                                        } else {
                                            Icons.Rounded.Pause
                                        },
                                        contentDescription = "Play / Pause",
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                                IconButton(onClick = {
                                    val cur = playState?.positionTicks ?: 0L
                                    val max = nowPlaying?.runTimeTicks ?: Long.MAX_VALUE
                                    sendPlaystate("Seek", seekTicks = (cur + 300_000_000L).coerceAtMost(max))
                                }) {
                                    Icon(Icons.Rounded.Forward30, contentDescription = "Forward 30s")
                                }
                                IconButton(onClick = { sendPlaystate("NextTrack") }) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next")
                                }
                            }

                            // Secondary playback actions (Stop, Audio, Subtitles, Fullscreen)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { sendPlaystate("Stop") },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.remote_stop),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (mediaStreams.any { it.type.equals("Audio", ignoreCase = true) }) {
                                    OutlinedButton(
                                        onClick = { showAudioDialog = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Audiotrack, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.remote_audio),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (mediaStreams.any { it.type.equals("Subtitle", ignoreCase = true) }) {
                                    OutlinedButton(
                                        onClick = { showSubtitleDialog = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.remote_subs),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Volume & Fullscreen Card
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    stringResource(R.string.remote_volume, volumeSliderValue.toInt()),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = { sendGeneral("ToggleMute") }) {
                                        Icon(
                                            imageVector = if (playState?.isMuted == true) {
                                                Icons.AutoMirrored.Rounded.VolumeOff
                                            } else {
                                                Icons.AutoMirrored.Rounded.VolumeUp
                                            },
                                            contentDescription = "Mute",
                                            tint = if (playState?.isMuted == true) PrimaryViolet else Color.White,
                                        )
                                    }
                                    IconButton(onClick = { sendGeneral("ToggleFullscreen") }) {
                                        Icon(Icons.Rounded.Fullscreen, contentDescription = "Toggle fullscreen")
                                    }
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
                                ) { Text("−") }
                                Slider(
                                    value = volumeSliderValue,
                                    onValueChange = {
                                        isAdjustingVolume = true
                                        volumeSliderValue = it
                                    },
                                    onValueChangeFinished = {
                                        isAdjustingVolume = false
                                        sendGeneral("SetVolume", mapOf("Volume" to volumeSliderValue.toInt().toString()))
                                    },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = SecondaryCyan,
                                        activeTrackColor = SecondaryCyan,
                                    ),
                                )
                                TextButton(
                                    onClick = { sendGeneral("VolumeUp") },
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.size(40.dp),
                                ) { Text("+") }
                            }
                        }
                    }
                }

                // D-Pad Navigation Card
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.remote_navigation),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.align(Alignment.Start),
                            )

                            FilledTonalIconButton(
                                onClick = { sendGeneral("MoveUp") },
                                modifier = Modifier.size(52.dp),
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Up")
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilledTonalIconButton(
                                    onClick = { sendGeneral("MoveLeft") },
                                    modifier = Modifier.size(52.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Left")
                                }

                                Surface(
                                    onClick = { sendGeneral("Select") },
                                    shape = CircleShape,
                                    color = PrimaryViolet,
                                    modifier = Modifier.size(64.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "OK",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                        )
                                    }
                                }

                                FilledTonalIconButton(
                                    onClick = { sendGeneral("MoveRight") },
                                    modifier = Modifier.size(52.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Right")
                                }
                            }

                            FilledTonalIconButton(
                                onClick = { sendGeneral("MoveDown") },
                                modifier = Modifier.size(52.dp),
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Down")
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { sendGeneral("Back") },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_back))
                                }
                                OutlinedButton(
                                    onClick = { sendGeneral("GoHome") },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.remote_home))
                                }
                            }
                        }
                    }
                }
            }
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
