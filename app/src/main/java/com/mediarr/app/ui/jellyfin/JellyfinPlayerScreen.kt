package com.mediarr.app.ui.jellyfin

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.util.Rational
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyfinMediaSource
import com.mediarr.app.core.model.JellyfinMediaStream
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.offline.OfflineDownloadStatus
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SuccessGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val PLAYBACK_SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@OptIn(UnstableApi::class)
@Composable
fun JellyfinPlayerScreen(
    container: AppContainer,
    config: ServerConfig,
    itemId: String,
    title: String,
    onBack: () -> Unit,
    onOpenNextEpisode: ((nextItemId: String, nextTitle: String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val scope = rememberCoroutineScope()
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
    val svcConfig = config.serviceConfig(ServiceType.JELLYFIN)
    val token = svcConfig.accessToken.ifBlank { svcConfig.apiKey }

    val offlineEntry = remember(itemId) {
        container.offlineDownloads.getEntry(itemId)?.takeIf {
            it.status == OfflineDownloadStatus.COMPLETED && File(it.localVideoPath).exists()
        }
    }
    val isOfflinePlayback = offlineEntry != null

    var mediaSource by remember { mutableStateOf<JellyfinMediaSource?>(null) }
    var playSessionId by remember { mutableStateOf<String?>(null) }
    var initialPositionMs by remember { mutableStateOf(0L) }
    var useTranscode by remember { mutableStateOf(false) }
    var subtitleStreams by remember { mutableStateOf<List<JellyfinMediaStream>>(emptyList()) }
    var selectedSubtitleIndex by remember { mutableStateOf<Int?>(null) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var offlineSubtitlesEnabled by remember { mutableStateOf(true) }
    var isLandscapeLocked by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var nextEpisode by remember { mutableStateOf<JellyfinItem?>(null) }
    var isEnded by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Gesture HUD feedback state
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudKind by remember { mutableStateOf("seek") } // "seek", "brightness", "volume"
    var hudTimestamp by remember { mutableStateOf(0L) }

    fun showHud(kind: String, label: String) {
        hudKind = kind
        hudLabel = label
        hudTimestamp = System.currentTimeMillis()
    }

    LaunchedEffect(hudTimestamp) {
        if (hudLabel != null) {
            delay(900L)
            hudLabel = null
        }
    }

    // Fullscreen immersive system bars + restore orientation on exit
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val exoPlayer = remember(context, token) {
        val okHttpFactory = OkHttpDataSource.Factory(container.currentHttpClient())
            .setDefaultRequestProperties(
                mapOf("Authorization" to container.jellyfinApi.buildAuthHeader(token))
            )
        val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                playWhenReady = true
            }
    }

    // Load offline file OR fetch Jellyfin playback info + next episode
    LaunchedEffect(itemId, baseUrl, isOfflinePlayback) {
        isEnded = false
        if (offlineEntry != null) {
            val itemBuilder = MediaItem.Builder().setUri(Uri.fromFile(File(offlineEntry.localVideoPath)))
            val subPath = offlineEntry.localSubtitlePath
            if (!subPath.isNullOrBlank() && File(subPath).exists()) {
                val subCfg = MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(File(subPath)))
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setLabel(offlineEntry.localSubtitleLabel ?: "Offline")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                itemBuilder.setSubtitleConfigurations(listOf(subCfg))
            }
            exoPlayer.setMediaItem(itemBuilder.build())
            exoPlayer.prepare()
            isLoading = false
            return@LaunchedEffect
        }

        if (baseUrl == null || token.isBlank() || svcConfig.userId.isBlank()) {
            errorMessage = context.getString(R.string.player_not_authenticated)
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        errorMessage = null

        val detailRes = container.jellyfinApi.getItemDetail(baseUrl, svcConfig, svcConfig.userId, itemId)
        if (detailRes is ApiResult.Success) {
            val detail = detailRes.data
            val resumeTicks = detail.userData?.playbackPositionTicks ?: 0L
            initialPositionMs = (resumeTicks / 10_000L).coerceAtLeast(0L)

            // Resolve next episode if this is a TV episode
            val seriesId = detail.seriesId
            if (detail.type.equals("Episode", ignoreCase = true) && !seriesId.isNullOrBlank()) {
                val epsRes = container.jellyfinApi.getEpisodes(baseUrl, svcConfig, svcConfig.userId, seriesId)
                if (epsRes is ApiResult.Success) {
                    val idx = epsRes.data.indexOfFirst { it.id == itemId }
                    if (idx >= 0 && idx + 1 < epsRes.data.size) {
                        nextEpisode = epsRes.data[idx + 1]
                    }
                }
            }
        }

        when (val pbRes = container.jellyfinApi.getPlaybackInfo(baseUrl, svcConfig, svcConfig.userId, itemId)) {
            is ApiResult.Success -> {
                val src = pbRes.data.mediaSources.firstOrNull()
                if (src == null) {
                    errorMessage = context.getString(R.string.player_no_source)
                } else {
                    mediaSource = src
                    playSessionId = pbRes.data.playSessionId
                    subtitleStreams = src.mediaStreams.filter {
                        it.type.equals("Subtitle", ignoreCase = true)
                    }
                    selectedSubtitleIndex = subtitleStreams.firstOrNull { it.isDefault }?.index
                }
            }
            is ApiResult.Error -> errorMessage = pbRes.message
        }
        isLoading = false
    }

    // Attach online media item whenever source, mode (direct vs HLS), or subtitle changes
    LaunchedEffect(mediaSource, useTranscode, selectedSubtitleIndex) {
        if (isOfflinePlayback) return@LaunchedEffect
        val src = mediaSource ?: return@LaunchedEffect
        if (baseUrl == null) return@LaunchedEffect

        val currentPos = if (exoPlayer.currentPosition > 0L) exoPlayer.currentPosition else initialPositionMs
        val streamUrl = if (useTranscode) {
            container.jellyfinApi.buildHlsTranscodeUrl(baseUrl, itemId, src.id, token, playSessionId)
        } else {
            container.jellyfinApi.buildDirectStreamUrl(baseUrl, itemId, src.id, token)
        }

        val itemBuilder = MediaItem.Builder().setUri(Uri.parse(streamUrl))
        if (useTranscode) {
            itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

        val subIdx = selectedSubtitleIndex
        if (subIdx != null) {
            val chosen = subtitleStreams.firstOrNull { it.index == subIdx }
            val subUrl = container.jellyfinApi.buildSubtitleVttUrl(baseUrl, itemId, src.id, subIdx, token)
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUrl))
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage(chosen?.language ?: "en")
                .setLabel(chosen?.displayTitle ?: chosen?.language ?: "Subtitle $subIdx")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            itemBuilder.setSubtitleConfigurations(listOf(subConfig))
        }

        exoPlayer.setMediaItem(itemBuilder.build(), currentPos)
        exoPlayer.prepare()
    }

    // Playback state & codec-error HLS fallback listener
    DisposableEffect(exoPlayer, mediaSource, isOfflinePlayback) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (!isOfflinePlayback && !useTranscode) {
                    useTranscode = true
                } else {
                    errorMessage = error.localizedMessage ?: error.errorCodeName
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isEnded = playbackState == Player.STATE_ENDED
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // Periodically report progress back to Jellyfin when streaming online
    LaunchedEffect(exoPlayer, mediaSource, isOfflinePlayback) {
        if (isOfflinePlayback) return@LaunchedEffect
        val src = mediaSource ?: return@LaunchedEffect
        if (baseUrl == null) return@LaunchedEffect
        while (isActive) {
            delay(10_000L)
            val ticks = exoPlayer.currentPosition.coerceAtLeast(0L) * 10_000L
            container.jellyfinApi.reportPlaybackProgress(
                baseUrl = baseUrl,
                config = svcConfig,
                itemId = itemId,
                mediaSourceId = src.id,
                positionTicks = ticks,
                isPaused = !exoPlayer.isPlaying,
                playSessionId = playSessionId,
                stopped = false,
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val src = mediaSource
            val finalTicks = exoPlayer.currentPosition.coerceAtLeast(0L) * 10_000L
            exoPlayer.release()
            if (!isOfflinePlayback && baseUrl != null && src != null) {
                scope.launch {
                    container.jellyfinApi.reportPlaybackProgress(
                        baseUrl = baseUrl,
                        config = svcConfig,
                        itemId = itemId,
                        mediaSourceId = src.id,
                        positionTicks = finalTicks,
                        isPaused = true,
                        playSessionId = playSessionId,
                        stopped = true,
                    )
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (!isLoading && errorMessage == null) {
            fun toggleController() {
                val pv = playerViewRef ?: return
                if (pv.isControllerFullyVisible) {
                    pv.hideController()
                } else {
                    pv.showController()
                }
            }

            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        controllerShowTimeoutMs = 4000
                        keepScreenOn = true
                        setControllerVisibilityListener(
                            PlayerView.ControllerVisibilityListener { visibility ->
                                controlsVisible = visibility == android.view.View.VISIBLE
                            },
                        )
                        playerViewRef = this
                        showController()
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Side gesture zones (single-tap toggles controls, double-tap ±10s, vertical swipe brightness/volume)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 104.dp, bottom = 108.dp),
            ) {
                // Left zone: tap toggles controls, double-tap -10s, vertical swipe = brightness
                Box(
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxHeight()
                        .pointerInput(exoPlayer) {
                            detectTapGestures(
                                onTap = { toggleController() },
                                onDoubleTap = {
                                    val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                    exoPlayer.seekTo(target)
                                    showHud("rewind", "-10s")
                                },
                            )
                        }
                        .pointerInput(activity) {
                            detectVerticalDragGestures { _, dragAmount ->
                                val win = activity?.window ?: return@detectVerticalDragGestures
                                val lp = win.attributes
                                val current = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                                val updated = (current - dragAmount / 600f).coerceIn(0.05f, 1.0f)
                                lp.screenBrightness = updated
                                win.attributes = lp
                                showHud("brightness", "${(updated * 100).toInt()}%")
                            }
                        },
                )
                Spacer(Modifier.weight(0.3f))
                // Right zone: tap toggles controls, double-tap +10s, vertical swipe = volume
                Box(
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxHeight()
                        .pointerInput(exoPlayer) {
                            detectTapGestures(
                                onTap = { toggleController() },
                                onDoubleTap = {
                                    val dur = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                                    val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(dur)
                                    exoPlayer.seekTo(target)
                                    showHud("forward", "+10s")
                                },
                            )
                        }
                        .pointerInput(audioManager) {
                            var accumulated = 0f
                            detectVerticalDragGestures { _, dragAmount ->
                                accumulated -= dragAmount
                                val stepPx = 45f
                                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                if (accumulated >= stepPx || accumulated <= -stepPx) {
                                    val delta = if (accumulated > 0f) 1 else -1
                                    accumulated = 0f
                                    val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    val next = (cur + delta).coerceIn(0, maxVol)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                    showHud("volume", "${(next * 100) / maxVol}%")
                                }
                            }
                        },
                )
            }
        }

        // Center gesture HUD pill
        AnimatedVisibility(
            visible = hudLabel != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val icon = when (hudKind) {
                        "rewind" -> Icons.Rounded.Replay10
                        "forward" -> Icons.Rounded.Forward10
                        "brightness" -> Icons.Rounded.Brightness6
                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                    }
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Text(
                        text = hudLabel.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }

        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }

        if (errorMessage != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = errorMessage!!,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onBack) {
                    Text(stringResource(R.string.jellyfin_go_back))
                }
            }
        }

        // Next Episode button overlay when an episode finishes
        val upNext = nextEpisode
        if (isEnded && upNext != null && onOpenNextEpisode != null) {
            Button(
                onClick = {
                    val nextTitle = "${upNext.seriesName ?: ""} • S${upNext.parentIndexNumber ?: 0}E${upNext.indexNumber ?: 0} ${upNext.name}"
                    onOpenNextEpisode(upNext.id, nextTitle)
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 84.dp),
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.player_next_episode))
            }
        }

        // Top overlay toolbar (2-row layout so the title is always readable in portrait & landscape)
        AnimatedVisibility(
            visible = controlsVisible || errorMessage != null || isLoading,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            isLandscapeLocked = !isLandscapeLocked
                            activity?.requestedOrientation = if (isLandscapeLocked) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenRotation,
                            contentDescription = stringResource(R.string.player_rotate),
                            tint = if (isLandscapeLocked) PrimaryViolet else Color.White,
                        )
                    }
                    if (activity != null) {
                        IconButton(
                            onClick = {
                                runCatching {
                                    val params = PictureInPictureParams.Builder()
                                        .setAspectRatio(Rational(16, 9))
                                        .build()
                                    activity.enterPictureInPictureMode(params)
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = stringResource(R.string.player_pip),
                                tint = Color.White,
                            )
                        }
                    }
                    if (upNext != null && onOpenNextEpisode != null) {
                        IconButton(
                            onClick = {
                                val nextTitle = "${upNext.seriesName ?: ""} • S${upNext.parentIndexNumber ?: 0}E${upNext.indexNumber ?: 0} ${upNext.name}"
                                onOpenNextEpisode(upNext.id, nextTitle)
                            },
                        ) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.player_next_episode),
                                tint = Color.White,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isOfflinePlayback) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SuccessGreen.copy(alpha = 0.25f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.OfflinePin, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.offline_badge), color = SuccessGreen, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            onClick = { useTranscode = !useTranscode },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (useTranscode) {
                                        stringResource(R.string.jellyfin_hls_transcode)
                                    } else {
                                        stringResource(R.string.jellyfin_direct_play)
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        onClick = { showSpeedDialog = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = stringResource(R.string.player_speed),
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("${playbackSpeed}x", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    val hasOfflineSub = isOfflinePlayback && !offlineEntry?.localSubtitlePath.isNullOrBlank()
                    if ((!isOfflinePlayback && subtitleStreams.isNotEmpty()) || hasOfflineSub) {
                        val subActive = if (isOfflinePlayback) offlineSubtitlesEnabled else selectedSubtitleIndex != null
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (subActive) PrimaryViolet.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.16f),
                            onClick = {
                                if (isOfflinePlayback) {
                                    offlineSubtitlesEnabled = !offlineSubtitlesEnabled
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !offlineSubtitlesEnabled)
                                        .build()
                                } else {
                                    showSubtitleDialog = true
                                }
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Subtitles,
                                    contentDescription = stringResource(R.string.jellyfin_subtitles),
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.jellyfin_subtitles),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text(stringResource(R.string.player_speed)) },
            text = {
                Column {
                    PLAYBACK_SPEEDS.forEach { spd ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = playbackSpeed == spd,
                                onClick = {
                                    playbackSpeed = spd
                                    exoPlayer.playbackParameters = PlaybackParameters(spd)
                                    showSpeedDialog = false
                                },
                            )
                            Text("${spd}x")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showSubtitleDialog) {
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            title = { Text(stringResource(R.string.jellyfin_subtitles)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedSubtitleIndex == null,
                            onClick = {
                                selectedSubtitleIndex = null
                                showSubtitleDialog = false
                            },
                        )
                        Text(stringResource(R.string.jellyfin_off))
                    }
                    subtitleStreams.forEach { sub ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selectedSubtitleIndex == sub.index,
                                onClick = {
                                    selectedSubtitleIndex = sub.index
                                    showSubtitleDialog = false
                                },
                            )
                            Text(
                                text = sub.displayTitle ?: sub.title ?: sub.language ?: "Track ${sub.index}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSubtitleDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}
