package com.mediarr.app.ui.jellyfin

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyfinMediaSource
import com.mediarr.app.core.model.JellyfinMediaStream
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun JellyfinPlayerScreen(
    container: AppContainer,
    config: ServerConfig,
    itemId: String,
    title: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val baseUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
    val svcConfig = config.serviceConfig(ServiceType.JELLYFIN)
    val token = svcConfig.accessToken.ifBlank { svcConfig.apiKey }

    var mediaSource by remember { mutableStateOf<JellyfinMediaSource?>(null) }
    var playSessionId by remember { mutableStateOf<String?>(null) }
    var initialPositionMs by remember { mutableStateOf(0L) }
    var useTranscode by remember { mutableStateOf(false) }
    var subtitleStreams by remember { mutableStateOf<List<JellyfinMediaStream>>(emptyList()) }
    var selectedSubtitleIndex by remember { mutableStateOf<Int?>(null) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val exoPlayer = remember(context, token) {
        val dataSourceFactory = OkHttpDataSource.Factory(container.currentHttpClient())
            .setDefaultRequestProperties(
                mapOf("Authorization" to container.jellyfinApi.buildAuthHeader(token))
            )
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                playWhenReady = true
            }
    }

    // Load playback info & saved resume position
    LaunchedEffect(itemId, baseUrl) {
        if (baseUrl == null || token.isBlank() || svcConfig.userId.isBlank()) {
            errorMessage = "Jellyfin is not authenticated"
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        errorMessage = null

        val detailRes = container.jellyfinApi.getItemDetail(baseUrl, svcConfig, svcConfig.userId, itemId)
        if (detailRes is ApiResult.Success) {
            val resumeTicks = detailRes.data.userData?.playbackPositionTicks ?: 0L
            initialPositionMs = (resumeTicks / 10_000L).coerceAtLeast(0L)
        }

        when (val pbRes = container.jellyfinApi.getPlaybackInfo(baseUrl, svcConfig, svcConfig.userId, itemId)) {
            is ApiResult.Success -> {
                val src = pbRes.data.mediaSources.firstOrNull()
                if (src == null) {
                    errorMessage = "No playable media source returned by Jellyfin"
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

    // Attach media item whenever source, mode (direct vs HLS), or subtitle changes
    LaunchedEffect(mediaSource, useTranscode, selectedSubtitleIndex) {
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

    // Listen for codec/playback errors and auto-fallback from Direct Play to HLS transcoding once
    DisposableEffect(exoPlayer, mediaSource) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (!useTranscode) {
                    useTranscode = true
                } else {
                    errorMessage = "Playback failed: ${error.localizedMessage ?: error.errorCodeName}"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    // Report progress every 10s while playing
    LaunchedEffect(exoPlayer, mediaSource) {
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
            if (baseUrl != null && src != null) {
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
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        keepScreenOn = true
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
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

        // Top overlay toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.55f))
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.16f),
                onClick = { useTranscode = !useTranscode },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (useTranscode) {
                            stringResource(R.string.jellyfin_hls_transcode)
                        } else {
                            stringResource(R.string.jellyfin_direct_play)
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            if (subtitleStreams.isNotEmpty()) {
                IconButton(onClick = { showSubtitleDialog = true }) {
                    Icon(Icons.Rounded.Subtitles, contentDescription = "Subtitles", tint = Color.White)
                }
            }
        }
    }

    if (showSubtitleDialog) {
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            title = { Text(stringResource(R.string.jellyfin_subtitles)) },
            text = {
                Column {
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
