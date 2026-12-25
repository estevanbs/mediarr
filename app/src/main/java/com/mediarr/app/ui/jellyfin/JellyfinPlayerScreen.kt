package com.mediarr.app.ui.jellyfin

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.util.Log
import android.util.Rational
import android.view.View
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import java.io.IOException
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyfinMediaSegment
import com.mediarr.app.core.model.JellyfinMediaSource
import com.mediarr.app.core.model.JellyfinMediaStream
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.offline.OfflineDownloadStatus
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.TextSecondary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

private data class OfflineAudioOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?,
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val PLAYBACK_SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalLayoutApi::class)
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
    val resources = LocalResources.current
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
            val f = File(it.localVideoPath)
            it.status == OfflineDownloadStatus.COMPLETED && f.exists() && f.length() > 0L
        }
    }
    val offlineSubtitles = remember(offlineEntry) { offlineEntry?.effectiveSubtitles().orEmpty() }
    val isOfflinePlayback = offlineEntry != null
    val lifecycleOwner = LocalLifecycleOwner.current

    var loadedItem by remember(itemId) { mutableStateOf<JellyfinItem?>(null) }
    var mediaSource by remember(itemId) { mutableStateOf<JellyfinMediaSource?>(null) }
    var playSessionId by remember(itemId) { mutableStateOf<String?>(null) }
    var activeHlsSessionId by remember(itemId) { mutableStateOf<String?>(null) }
    var initialPositionMs by remember(itemId) { mutableLongStateOf(0L) }
    var lastKnownPositionMs by remember(itemId) { mutableLongStateOf(0L) }
    var reloadNonce by remember(itemId) { mutableIntStateOf(0) }
    var infoReloadNonce by remember(itemId) { mutableIntStateOf(0) }
    var consecutiveRetries by remember(itemId) { mutableIntStateOf(0) }
    var reconnectingAttempt by remember(itemId) { mutableIntStateOf(0) }
    var slowConnectionBitrateHint by remember(itemId) { mutableStateOf<Int?>(null) }
    var showSlowBanner by remember(itemId) { mutableStateOf(false) }
    var retryJob by remember { mutableStateOf<Job?>(null) }
    var maxBitrate by remember { mutableIntStateOf(config.maxStreamingBitrate) }
    var useTranscode by remember { mutableStateOf(config.maxStreamingBitrate > 0) }
    var aspectModeIndex by remember { mutableIntStateOf(0) } // 0=Fit, 1=Zoom, 2=Fill
    var isScreenLocked by remember { mutableStateOf(false) }
    var showUnlockButton by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showManualSubDialog by remember { mutableStateOf(false) }
    var statsText by remember { mutableStateOf("") }
    var audioStreams by remember(itemId) { mutableStateOf<List<JellyfinMediaStream>>(emptyList()) }
    var selectedAudioIndex by remember(itemId) { mutableStateOf<Int?>(null) }
    var offlineAudioOptions by remember(itemId) { mutableStateOf<List<OfflineAudioOption>>(emptyList()) }
    var selectedOfflineAudioIdx by remember(itemId) { mutableIntStateOf(0) }
    var offlineAudioPrefApplied by remember(itemId) { mutableStateOf(false) }
    var subtitleStreams by remember(itemId) { mutableStateOf<List<JellyfinMediaStream>>(emptyList()) }
    var selectedSubtitleIndex by remember(itemId) { mutableStateOf<Int?>(null) }
    var forceSidecarSubIndex by remember(itemId) { mutableStateOf<Int?>(null) }
    var lastAttachedSidecarSubIndex by remember(itemId) { mutableStateOf<Int?>(null) }
    var failedSidecarSubIndices by remember(itemId) { mutableStateOf<Set<Int>>(emptySet()) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var selectedOfflineSubIdx by remember(itemId, offlineSubtitles) {
        val initial = if (
            offlineSubtitles.isEmpty() ||
            config.preferredSubtitleLanguage.equals(SUBTITLE_PREF_OFF, ignoreCase = true)
        ) {
            null
        } else {
            val prefIdx = offlineSubtitles.indexOfFirst {
                matchesLanguagePreference(it.language.ifBlank { it.label }, config.preferredSubtitleLanguage)
            }
            if (prefIdx >= 0) prefIdx else 0
        }
        mutableStateOf<Int?>(initial)
    }
    var subtitleSizeScale by remember { mutableFloatStateOf(sanitizeSubtitleScale(config.subtitleSizeScale)) }
    var subtitleStyle by remember { mutableStateOf(normalizeSubtitleStyle(config.subtitleStyle)) }
    var subActionBusy by remember { mutableStateOf(false) }
    var subActionStatus by remember { mutableStateOf<String?>(null) }
    var introSegments by remember { mutableStateOf<List<JellyfinMediaSegment>>(emptyList()) }
    var activeIntro by remember { mutableStateOf<JellyfinMediaSegment?>(null) }
    var autoPlayCancelled by remember(itemId) { mutableStateOf(false) }
    var nextCountdownSec by remember(itemId) { mutableIntStateOf(5) }
    var isLandscapeLocked by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var nextEpisode by remember(itemId) { mutableStateOf<JellyfinItem?>(null) }
    var isEnded by remember(itemId) { mutableStateOf(false) }
    var isLoading by remember(itemId) { mutableStateOf(true) }
    var errorMessage by remember(itemId) { mutableStateOf<String?>(null) }

    fun persistAudioLanguage(lang: String?) {
        val norm = normalizeLanguageCode(lang)
        if (norm.isNotEmpty()) {
            scope.launch {
                container.configRepository.update { it.copy(preferredAudioLanguage = norm) }
            }
        }
    }

    fun persistSubtitlePreference(pref: String) {
        scope.launch {
            container.configRepository.update { it.copy(preferredSubtitleLanguage = pref) }
        }
    }

    fun persistSubtitleAppearance(scale: Float, style: String) {
        val cleanScale = sanitizeSubtitleScale(scale)
        val cleanStyle = normalizeSubtitleStyle(style)
        subtitleSizeScale = cleanScale
        subtitleStyle = cleanStyle
        scope.launch {
            container.configRepository.update {
                it.copy(subtitleSizeScale = cleanScale, subtitleStyle = cleanStyle)
            }
        }
    }

    LaunchedEffect(playerViewRef, aspectModeIndex) {
        val pv = playerViewRef ?: return@LaunchedEffect
        pv.resizeMode = when (aspectModeIndex) {
            1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
    }

    LaunchedEffect(playerViewRef, isScreenLocked) {
        val pv = playerViewRef ?: return@LaunchedEffect
        pv.useController = !isScreenLocked
        if (isScreenLocked) {
            pv.hideController()
            controlsVisible = false
            showUnlockButton = true
        } else {
            showUnlockButton = false
            pv.showController()
        }
    }

    LaunchedEffect(showUnlockButton, isScreenLocked) {
        if (isScreenLocked && showUnlockButton) {
            delay(3_000L)
            showUnlockButton = false
        }
    }

    LaunchedEffect(playerViewRef, subtitleSizeScale, subtitleStyle) {
        val subView = playerViewRef?.subtitleView ?: return@LaunchedEffect
        val captionStyle = if (subtitleStyle == SUBTITLE_STYLE_OUTLINE) {
            CaptionStyleCompat(
                android.graphics.Color.WHITE,
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
                CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                android.graphics.Color.BLACK,
                null,
            )
        } else {
            CaptionStyleCompat(
                android.graphics.Color.WHITE,
                0xB3000000.toInt(),
                android.graphics.Color.TRANSPARENT,
                CaptionStyleCompat.EDGE_TYPE_NONE,
                android.graphics.Color.TRANSPARENT,
                null,
            )
        }
        subView.setApplyEmbeddedStyles(false)
        subView.setStyle(captionStyle)
        subView.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * subtitleSizeScale)
    }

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
        val playerHttpClient = container.currentHttpClient()
            .newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
        val okHttpFactory = OkHttpDataSource.Factory(playerHttpClient)
            .setDefaultRequestProperties(
                mapOf("Authorization" to container.jellyfinApi.buildAuthHeader(token))
            )
        val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                PLAYER_MIN_BUFFER_MS,
                PLAYER_MAX_BUFFER_MS,
                PLAYER_BUFFER_FOR_PLAYBACK_MS,
                PLAYER_BUFFER_FOR_REBUFFER_MS,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                playWhenReady = true
            }
    }

    // Load offline file OR fetch Jellyfin playback info + next episode + intro segments
    LaunchedEffect(itemId, baseUrl, isOfflinePlayback, infoReloadNonce) {
        isEnded = false
        autoPlayCancelled = false
        nextCountdownSec = 5
        introSegments = emptyList()
        activeIntro = null
        forceSidecarSubIndex = null
        lastAttachedSidecarSubIndex = null
        failedSidecarSubIndices = emptySet()
        consecutiveRetries = 0
        reconnectingAttempt = 0
        showSlowBanner = false
        slowConnectionBitrateHint = null
        offlineAudioPrefApplied = false
        if (offlineEntry != null) {
            errorMessage = null
            val startPos = resolveResumePositionMs(0L, lastKnownPositionMs, offlineEntry.lastPositionMs)
            lastKnownPositionMs = startPos
            val itemBuilder = MediaItem.Builder().setUri(Uri.fromFile(File(offlineEntry.localVideoPath)))
            if (offlineSubtitles.isNotEmpty()) {
                val subConfigs = offlineSubtitles.mapIndexed { idx, sub ->
                    val flags = if (selectedOfflineSubIdx == idx) {
                        C.SELECTION_FLAG_DEFAULT or C.SELECTION_FLAG_FORCED
                    } else {
                        0
                    }
                    MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(File(sub.path)))
                        .setId("mediarr_offline_sub_$idx")
                        .setMimeType(MimeTypes.TEXT_VTT)
                        .setLanguage(sub.language.ifBlank { "und" })
                        .setLabel(sub.label)
                        .setSelectionFlags(flags)
                        .build()
                }
                itemBuilder.setSubtitleConfigurations(subConfigs)
            }
            exoPlayer.setMediaItem(itemBuilder.build(), startPos)
            exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
            exoPlayer.prepare()
            isLoading = false
            return@LaunchedEffect
        }

        if (baseUrl == null || token.isBlank() || svcConfig.userId.isBlank()) {
            errorMessage = resources.getString(R.string.player_not_authenticated)
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        errorMessage = null

        val detailRes = container.jellyfinApi.getItemDetail(baseUrl, svcConfig, svcConfig.userId, itemId)
        if (detailRes is ApiResult.Success) {
            val detail = detailRes.data
            loadedItem = detail
            val resumeTicks = detail.userData?.playbackPositionTicks ?: 0L
            val runtimeMs = (detail.runTimeTicks ?: 0L) / 10_000L
            val rawResumeMs = (resumeTicks / 10_000L).coerceAtLeast(0L)
            initialPositionMs = if (runtimeMs > 5_000L && rawResumeMs >= runtimeMs - 2_000L) 0L else rawResumeMs
            if (lastKnownPositionMs <= 0L) {
                lastKnownPositionMs = initialPositionMs
            }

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

        val introRes = container.jellyfinApi.getMediaSegments(baseUrl, svcConfig, itemId)
        if (introRes is ApiResult.Success) {
            introSegments = introRes.data
        }

        when (val pbRes = container.jellyfinApi.getPlaybackInfo(baseUrl, svcConfig, svcConfig.userId, itemId)) {
            is ApiResult.Success -> {
                val src = pbRes.data.mediaSources.firstOrNull()
                if (src == null) {
                    errorMessage = resources.getString(R.string.player_no_source)
                } else {
                    mediaSource = src
                    playSessionId = pbRes.data.playSessionId
                    audioStreams = src.mediaStreams.filter {
                        it.type.equals("Audio", ignoreCase = true)
                    }
                    subtitleStreams = src.mediaStreams.filter {
                        it.type.equals("Subtitle", ignoreCase = true)
                    }
                    selectedAudioIndex = pickPreferredAudioStream(
                        audioStreams = audioStreams,
                        preferredAudioLang = config.preferredAudioLanguage,
                    )?.index
                    selectedSubtitleIndex = pickPreferredSubtitleStream(
                        subtitleStreams = subtitleStreams,
                        preferredSubLang = config.preferredSubtitleLanguage,
                        fallbackDeviceLang = Locale.getDefault().language,
                    )?.index
                }
            }
            is ApiResult.Error -> errorMessage = pbRes.message
        }
        isLoading = false
    }

    val selectedSubStream = subtitleStreams.firstOrNull { it.index == selectedSubtitleIndex }
    val activeSidecarSubIndex = resolveEffectiveSidecarSubIndex(
        isOffline = isOfflinePlayback,
        selectedSubStream = selectedSubStream,
        useTranscode = useTranscode,
        mediaSizeBytes = mediaSource?.size,
        forceSidecarSubIndex = forceSidecarSubIndex,
        failedSidecarSubIndices = failedSidecarSubIndices,
        previousSidecarSubIndex = lastAttachedSidecarSubIndex,
    )
    val activeHlsAudioIndex = if (useTranscode) selectedAudioIndex else null

    fun applyTrackSelections(tracks: Tracks) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        var changed = false

        // 1. Audio track selection
        val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        if (audioGroups.isNotEmpty()) {
            if (isOfflinePlayback) {
                val opts = audioGroups.mapIndexed { idx, g ->
                    val fmt = g.getTrackFormat(0)
                    val label = fmt.label?.takeIf { it.isNotBlank() }
                        ?: fmt.language?.let { Locale.forLanguageTag(it).displayLanguage }?.takeIf { it.isNotBlank() }
                        ?: "Audio ${idx + 1}"
                    OfflineAudioOption(idx, 0, label, fmt.language)
                }
                if (opts != offlineAudioOptions) {
                    offlineAudioOptions = opts
                }
                if (!offlineAudioPrefApplied && opts.isNotEmpty()) {
                    offlineAudioPrefApplied = true
                    val prefIdx = if (config.preferredAudioLanguage.isNotBlank()) {
                        opts.indexOfFirst {
                            matchesLanguagePreference(it.language, config.preferredAudioLanguage)
                        }.takeIf { it >= 0 }
                    } else {
                        null
                    }
                    selectedOfflineAudioIdx = prefIdx ?: 0
                }
                val chosenAudioGroup = audioGroups.getOrNull(selectedOfflineAudioIdx)
                if (chosenAudioGroup != null && !chosenAudioGroup.isTrackSelected(0)) {
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                        .addOverride(TrackSelectionOverride(chosenAudioGroup.mediaTrackGroup, 0))
                    changed = true
                }
            } else if (!useTranscode && selectedAudioIndex != null) {
                val candidates = buildList {
                    audioGroups.forEachIndexed { gIdx, g ->
                        for (tIdx in 0 until g.length) {
                            val fmt = g.getTrackFormat(tIdx)
                            add(
                                PlayerAudioTrackCandidate(
                                    groupIndex = gIdx,
                                    trackIndex = tIdx,
                                    language = fmt.language,
                                    label = fmt.label,
                                    channelCount = fmt.channelCount,
                                    supported = g.isTrackSupported(tIdx),
                                )
                            )
                        }
                    }
                }
                val chosen = pickMatchingAudioCandidate(
                    candidates = candidates,
                    audioStreams = audioStreams,
                    selectedAudioIndex = selectedAudioIndex!!,
                )
                if (chosen != null) {
                    if (!chosen.supported) {
                        Log.w(
                            "MediarrPlayer",
                            "Selected Direct Play audio track idx=$selectedAudioIndex unsupported by device; switching to HLS",
                        )
                        useTranscode = true
                        return
                    }
                    val chosenAudioGroup = audioGroups[chosen.groupIndex]
                    val wantedLang = audioStreams.firstOrNull { it.index == selectedAudioIndex }?.language
                    if (!chosenAudioGroup.isTrackSelected(chosen.trackIndex)) {
                        builder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                            .setPreferredAudioLanguage(wantedLang)
                            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                            .addOverride(TrackSelectionOverride(chosenAudioGroup.mediaTrackGroup, chosen.trackIndex))
                        changed = true
                    }
                }
            }
        }

        // 2. Subtitle track selection
        val wantSubsOff = if (isOfflinePlayback) selectedOfflineSubIdx == null else selectedSubtitleIndex == null
        if (wantSubsOff) {
            if (!exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)) {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                changed = true
            }
        } else {
            if (exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)) {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setIgnoredTextSelectionFlags(0)
                changed = true
            }
            val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
            val chosenTextGroup: Tracks.Group? = if (isOfflinePlayback) {
                val targetId = "mediarr_offline_sub_${selectedOfflineSubIdx ?: 0}"
                textGroups.firstOrNull { g ->
                    (0 until g.length).any { i ->
                        g.getTrackFormat(i).id?.contains(targetId) == true
                    }
                } ?: textGroups.firstOrNull { g ->
                    (0 until g.length).any { i ->
                        g.getTrackFormat(i).id?.contains("mediarr_offline_sub") == true
                    }
                } ?: textGroups.firstOrNull()
            } else if (activeSidecarSubIndex != null) {
                val marker = "mediarr_ext_$activeSidecarSubIndex"
                textGroups.firstOrNull { g ->
                    (0 until g.length).any { i -> g.getTrackFormat(i).id?.contains(marker) == true }
                } ?: textGroups.lastOrNull()
            } else {
                val embeddedSubs = subtitleStreams.filter { !it.isExternal }
                val embeddedOrdinal = embeddedSubs.indexOfFirst { it.index == selectedSubtitleIndex }
                val embeddedGroups = textGroups.filter { g ->
                    (0 until g.length).none { i ->
                        g.getTrackFormat(i).id?.contains("mediarr_ext_") == true
                    }
                }
                val wantedLang = selectedSubStream?.language
                val matched = embeddedGroups.getOrNull(embeddedOrdinal)
                    ?: embeddedGroups.firstOrNull { g ->
                        (0 until g.length).any { i ->
                            matchesLanguagePreference(g.getTrackFormat(i).language, wantedLang)
                        }
                    }
                val hasLoadedTracks = tracks.groups.isNotEmpty()
                val shouldFallbackSidecar = hasLoadedTracks &&
                    matched == null &&
                    selectedSubStream?.isTextSubtitleStream == true &&
                    selectedSubtitleIndex !in failedSidecarSubIndices
                if (shouldFallbackSidecar && forceSidecarSubIndex != selectedSubtitleIndex) {
                    forceSidecarSubIndex = selectedSubtitleIndex
                }
                matched
            }

            if (chosenTextGroup != null) {
                val trackIdx = (0 until chosenTextGroup.length)
                    .firstOrNull { chosenTextGroup.isTrackSupported(it) } ?: 0
                val alreadySelected = chosenTextGroup.isTrackSelected(trackIdx) &&
                    !exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
                if (!alreadySelected) {
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setIgnoredTextSelectionFlags(0)
                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        .addOverride(TrackSelectionOverride(chosenTextGroup.mediaTrackGroup, trackIdx))
                    changed = true
                }
            }
        }

        if (changed) {
            exoPlayer.trackSelectionParameters = builder.build()
        }
    }

    val latestApplyState = rememberUpdatedState(::applyTrackSelections)

    // Attach online media item whenever source, mode (direct vs HLS), bitrate, sidecar sub, HLS audio, or retry changes
    LaunchedEffect(mediaSource, useTranscode, maxBitrate, activeSidecarSubIndex, activeHlsAudioIndex, reloadNonce) {
        if (isOfflinePlayback) return@LaunchedEffect
        val src = mediaSource ?: return@LaunchedEffect
        if (baseUrl == null) return@LaunchedEffect

        errorMessage = null
        showSlowBanner = false
        val currentPos = resolveResumePositionMs(
            livePositionMs = exoPlayer.currentPosition,
            lastKnownPositionMs = lastKnownPositionMs,
            initialPositionMs = initialPositionMs,
        )
        val effectiveBitrate = if (maxBitrate > 0) maxBitrate else DEFAULT_HLS_MAX_BITRATE
        val previousHlsSession = activeHlsSessionId
        val streamUrl = if (useTranscode) {
            val hlsSession = buildHlsPlaySessionId(
                baseSessionId = playSessionId,
                itemId = itemId,
                audioStreamIndex = activeHlsAudioIndex,
                maxBitrate = effectiveBitrate,
                reloadNonce = reloadNonce,
            )
            if (previousHlsSession != null && previousHlsSession != hlsSession) {
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    container.jellyfinApi.stopActiveEncoding(baseUrl, svcConfig, previousHlsSession)
                }
            }
            activeHlsSessionId = hlsSession
            // Clear any leftover Direct Play audio track overrides so HLS uses the server-selected audio track
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .setPreferredAudioLanguage(null)
                .build()
            container.jellyfinApi.buildHlsTranscodeUrl(
                baseUrl = baseUrl,
                itemId = itemId,
                mediaSourceId = src.id,
                token = token,
                playSessionId = hlsSession,
                audioStreamIndex = activeHlsAudioIndex,
                maxBitrate = effectiveBitrate,
            )
        } else {
            if (previousHlsSession != null) {
                activeHlsSessionId = null
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    container.jellyfinApi.stopActiveEncoding(baseUrl, svcConfig, previousHlsSession)
                }
            }
            container.jellyfinApi.buildDirectStreamUrl(baseUrl, itemId, src.id, token)
        }

        val itemBuilder = MediaItem.Builder().setUri(Uri.parse(streamUrl))
        if (useTranscode) {
            itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

        val subIdx = activeSidecarSubIndex
        lastAttachedSidecarSubIndex = subIdx
        if (subIdx != null) {
            val chosen = subtitleStreams.firstOrNull { it.index == subIdx }
            val subUrl = container.jellyfinApi.buildSubtitleVttUrl(baseUrl, itemId, src.id, subIdx, token)
            val subFlags = if (selectedSubtitleIndex == subIdx) {
                C.SELECTION_FLAG_DEFAULT or C.SELECTION_FLAG_FORCED
            } else {
                0
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUrl))
                .setId("mediarr_ext_$subIdx")
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage(chosen?.language ?: "und")
                .setLabel(chosen?.displayTitle ?: chosen?.title ?: chosen?.language ?: "Subtitle $subIdx")
                .setSelectionFlags(subFlags)
                .build()
            itemBuilder.setSubtitleConfigurations(listOf(subConfig))
            if (selectedSubtitleIndex == subIdx) {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setIgnoredTextSelectionFlags(0)
                    .setPreferredTextLanguage(chosen?.language)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .build()
            } else {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .build()
            }
        }

        exoPlayer.setMediaItem(itemBuilder.build(), currentPos)
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.playWhenReady = true
        exoPlayer.prepare()
    }

    // Re-apply track overrides immediately when audio/subtitle selection changes without reloading media
    LaunchedEffect(selectedAudioIndex, selectedOfflineAudioIdx, selectedSubtitleIndex, selectedOfflineSubIdx) {
        applyTrackSelections(exoPlayer.currentTracks)
    }

    // Track Skip Intro / Skip Outro window while playing
    LaunchedEffect(showStats, exoPlayer, useTranscode, isOfflinePlayback, maxBitrate) {
        if (!showStats) return@LaunchedEffect
        while (isActive) {
            val vf = exoPlayer.videoFormat
            val af = exoPlayer.audioFormat
            val mode = when {
                isOfflinePlayback -> "Offline"
                useTranscode -> "HLS (${formatBitrateLabel(if (maxBitrate > 0) maxBitrate else 12_000_000)})"
                else -> "Direct Play"
            }
            val videoLine = if (vf != null) {
                "${vf.width}x${vf.height} • ${vf.codecs ?: vf.sampleMimeType ?: "?"}"
            } else {
                "-"
            }
            val audioLine = if (af != null) {
                "${af.codecs ?: af.sampleMimeType ?: "?"} • ${af.channelCount}ch"
            } else {
                "-"
            }
            val bufferAheadSec = ((exoPlayer.bufferedPosition - exoPlayer.currentPosition).coerceAtLeast(0L)) / 1_000L
            statsText = "Mode: $mode\nVideo: $videoLine\nAudio: $audioLine\nBuffer: ${bufferAheadSec}s"
            delay(1_500L)
        }
    }

    LaunchedEffect(exoPlayer, introSegments) {
        if (introSegments.isEmpty()) {
            activeIntro = null
            return@LaunchedEffect
        }
        while (isActive) {
            activeIntro = activeMediaSegment(introSegments, exoPlayer.currentPosition)
            delay(500L)
        }
    }

    // Auto-play next episode countdown when playback ends
    LaunchedEffect(isEnded, nextEpisode, autoPlayCancelled) {
        val up = nextEpisode ?: return@LaunchedEffect
        val openNext = onOpenNextEpisode ?: return@LaunchedEffect
        if (isEnded && !autoPlayCancelled) {
            for (sec in 5 downTo 1) {
                nextCountdownSec = sec
                delay(1000L)
            }
            val nextTitle = "${up.seriesName ?: ""} • S${up.parentIndexNumber ?: 0}E${up.indexNumber ?: 0} ${up.name}"
            openNext(up.id, nextTitle)
        }
    }

    // Continuously track last known valid playback position so errors/reloads never reset to 0:00
    LaunchedEffect(exoPlayer) {
        var healthyPlayingMs = 0L
        while (isActive) {
            delay(1_000L)
            val livePos = exoPlayer.currentPosition
            if (livePos > 0L) {
                lastKnownPositionMs = livePos
            }
            if (exoPlayer.isPlaying && exoPlayer.playbackState == Player.STATE_READY) {
                healthyPlayingMs += 1_000L
                if (healthyPlayingMs >= 5_000L && consecutiveRetries > 0) {
                    consecutiveRetries = 0
                }
            } else {
                healthyPlayingMs = 0L
            }
        }
    }

    // Pause and persist progress when app goes to background (unless in Picture-in-Picture mode)
    DisposableEffect(lifecycleOwner, exoPlayer, activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && activity?.isInPictureInPictureMode != true) {
                val pos = resolveResumePositionMs(exoPlayer.currentPosition, lastKnownPositionMs, initialPositionMs)
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                if (pos > 0L) lastKnownPositionMs = pos
                if (exoPlayer.isPlaying) {
                    exoPlayer.pause()
                }
                if (isOfflinePlayback) {
                    if (pos > 0L) {
                        container.offlineDownloads.recordOfflinePlaybackProgress(itemId, pos, dur)
                    }
                } else {
                    val src = mediaSource
                    if (baseUrl != null && src != null && pos > 0L) {
                        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                            container.jellyfinApi.reportPlaybackProgress(
                                baseUrl = baseUrl,
                                config = svcConfig,
                                itemId = itemId,
                                mediaSourceId = src.id,
                                positionTicks = pos * 10_000L,
                                isPaused = true,
                                playSessionId = playSessionId,
                                stopped = false,
                            )
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Playback state, track override, transient network auto-retry, & codec-error HLS fallback listener
    DisposableEffect(exoPlayer, mediaSource, isOfflinePlayback) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Log.w("MediarrPlayer", "onPlayerError: ${error.errorCodeName} (${error.errorCode}) ${error.message}")
                val capturedPos = resolveResumePositionMs(exoPlayer.currentPosition, lastKnownPositionMs, initialPositionMs)
                if (capturedPos > 0L) {
                    lastKnownPositionMs = capturedPos
                }
                val decision = decidePlaybackRecovery(
                    errorCode = error.errorCode,
                    isOffline = isOfflinePlayback,
                    useTranscode = useTranscode,
                    currentMaxBitrate = maxBitrate,
                    consecutiveRetries = consecutiveRetries,
                )
                retryJob?.cancel()
                if (decision.action == RecoveryActionType.FAIL) {
                    reconnectingAttempt = 0
                    showSlowBanner = false
                    errorMessage = error.localizedMessage ?: error.errorCodeName
                } else {
                    consecutiveRetries = decision.nextRetryCount
                    reconnectingAttempt = decision.nextRetryCount.coerceAtLeast(1)
                    errorMessage = null
                    retryJob = scope.launch {
                        if (decision.delayMs > 0L) {
                            delay(decision.delayMs)
                        }
                        when (decision.action) {
                            RecoveryActionType.FALLBACK_HLS -> {
                                showHud("info", resources.getString(R.string.player_switching_hls))
                                maxBitrate = decision.nextMaxBitrate
                                useTranscode = true
                                reloadNonce++
                            }
                            RecoveryActionType.STEP_DOWN_BITRATE -> {
                                showHud(
                                    "info",
                                    resources.getString(
                                        R.string.player_switching_quality,
                                        formatBitrateLabel(decision.nextMaxBitrate),
                                    ),
                                )
                                maxBitrate = decision.nextMaxBitrate
                                useTranscode = true
                                reloadNonce++
                            }
                            RecoveryActionType.RETRY_SAME -> {
                                reloadNonce++
                            }
                            RecoveryActionType.FAIL -> Unit
                        }
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                latestApplyState.value(tracks)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isEnded = playbackState == Player.STATE_ENDED
                if (playbackState == Player.STATE_READY) {
                    reconnectingAttempt = 0
                    showSlowBanner = false
                } else if (playbackState == Player.STATE_ENDED && isOfflinePlayback) {
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    val endPos = resolveResumePositionMs(exoPlayer.currentPosition, lastKnownPositionMs, dur)
                    if (dur > 0L || endPos > 0L) {
                        container.offlineDownloads.recordOfflinePlaybackProgress(itemId, endPos.coerceAtLeast(dur), dur)
                    }
                }
            }
        }
        val analyticsListener = object : AnalyticsListener {
            override fun onLoadError(
                eventTime: AnalyticsListener.EventTime,
                loadEventInfo: LoadEventInfo,
                mediaLoadData: MediaLoadData,
                error: IOException,
                wasCanceled: Boolean,
            ) {
                if (!wasCanceled) {
                    val safePath = loadEventInfo.uri.path ?: loadEventInfo.uri.host ?: "stream"
                    Log.w("MediarrPlayer", "Load error path=$safePath type=${mediaLoadData.trackType}: $error")
                    if (mediaLoadData.trackType == C.TRACK_TYPE_TEXT && !isOfflinePlayback) {
                        val failedIdx = activeSidecarSubIndex
                        val stream = subtitleStreams.firstOrNull { it.index == failedIdx }
                        val canFallbackEmbedded = stream != null && !stream.isExternal && !useTranscode
                        if (failedIdx != null && canFallbackEmbedded) {
                            failedSidecarSubIndices = failedSidecarSubIndices + failedIdx
                        }
                        showHud("info", resources.getString(R.string.player_subtitle_load_failed))
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        exoPlayer.addAnalyticsListener(analyticsListener)
        onDispose {
            retryJob?.cancel()
            exoPlayer.removeListener(listener)
            exoPlayer.removeAnalyticsListener(analyticsListener)
        }
    }

    // Smart buffering & low-bandwidth watchdog: distinguishes true stalls from slow downloading
    LaunchedEffect(exoPlayer, isOfflinePlayback, useTranscode, maxBitrate, mediaSource) {
        if (isOfflinePlayback || mediaSource == null) {
            showSlowBanner = false
            return@LaunchedEffect
        }
        var watchdogState = BufferingWatchdogState()
        while (isActive) {
            delay(2_000L)
            val step = evaluateBufferingWatchdog(
                prev = watchdogState,
                isBuffering = exoPlayer.playbackState == Player.STATE_BUFFERING,
                playWhenReady = exoPlayer.playWhenReady,
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L),
                nowMs = System.currentTimeMillis(),
                useTranscode = useTranscode,
                currentMaxBitrate = maxBitrate,
            )
            watchdogState = step.nextState
            when (step.health) {
                BufferingHealth.HEALTHY -> {
                    showSlowBanner = false
                    slowConnectionBitrateHint = null
                }
                BufferingHealth.SLOW_CONNECTION -> {
                    showSlowBanner = true
                    slowConnectionBitrateHint = step.suggestedBitrate
                }
                BufferingHealth.STALLED_SWITCH_HLS -> {
                    val targetBps = step.suggestedBitrate ?: DEFAULT_HLS_FALLBACK_BITRATE
                    Log.w("MediarrPlayer", "Direct Play stalled at ${exoPlayer.currentPosition}ms; switching to HLS ($targetBps bps)")
                    showSlowBanner = false
                    showHud("info", resources.getString(R.string.player_switching_hls))
                    maxBitrate = targetBps
                    useTranscode = true
                    break
                }
                BufferingHealth.STALLED_STEP_DOWN -> {
                    val targetBps = step.suggestedBitrate ?: break
                    Log.w("MediarrPlayer", "HLS stalled at ${exoPlayer.currentPosition}ms; stepping down to $targetBps bps")
                    showSlowBanner = false
                    showHud("info", resources.getString(R.string.player_switching_quality, formatBitrateLabel(targetBps)))
                    maxBitrate = targetBps
                    break
                }
                BufferingHealth.STALLED_RECONNECT -> {
                    if (consecutiveRetries < PLAYER_MAX_AUTO_RETRIES) {
                        val nextAttempt = consecutiveRetries + 1
                        Log.w("MediarrPlayer", "Lowest-bitrate HLS stalled; reconnecting attempt $nextAttempt")
                        consecutiveRetries = nextAttempt
                        reconnectingAttempt = nextAttempt
                        showSlowBanner = false
                        reloadNonce++
                    } else {
                        showSlowBanner = true
                        slowConnectionBitrateHint = null
                    }
                    break
                }
            }
        }
    }

    // Periodically report progress back to Jellyfin (or save locally for offline sync)
    LaunchedEffect(exoPlayer, mediaSource, isOfflinePlayback) {
        if (isOfflinePlayback) {
            while (isActive) {
                delay(10_000L)
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                if (pos > 0L) {
                    container.offlineDownloads.recordOfflinePlaybackProgress(itemId, pos, dur)
                }
            }
            return@LaunchedEffect
        }
        val src = mediaSource ?: return@LaunchedEffect
        if (baseUrl == null) return@LaunchedEffect
        val startTicks = resolveResumePositionMs(
            livePositionMs = exoPlayer.currentPosition,
            lastKnownPositionMs = lastKnownPositionMs,
            initialPositionMs = initialPositionMs,
        ) * 10_000L
        container.jellyfinApi.reportPlaybackStart(
            baseUrl = baseUrl,
            config = svcConfig,
            itemId = itemId,
            mediaSourceId = src.id,
            positionTicks = startTicks,
            playSessionId = playSessionId,
            isPaused = false,
        )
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
            retryJob?.cancel()
            val src = mediaSource
            val finalPosMs = resolveResumePositionMs(
                livePositionMs = exoPlayer.currentPosition,
                lastKnownPositionMs = lastKnownPositionMs,
                initialPositionMs = 0L,
            )
            val finalDurMs = exoPlayer.duration.coerceAtLeast(0L)
            val finalTicks = finalPosMs * 10_000L
            val session = playSessionId
            val hlsSessionToStop = activeHlsSessionId
            exoPlayer.release()
            if (isOfflinePlayback) {
                if (finalPosMs > 0L) {
                    container.offlineDownloads.recordOfflinePlaybackProgress(itemId, finalPosMs, finalDurMs)
                }
            } else if (baseUrl != null && src != null) {
                // Use a detached IO scope because the composable's rememberCoroutineScope is already cancelled in onDispose
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    if (!hlsSessionToStop.isNullOrBlank()) {
                        container.jellyfinApi.stopActiveEncoding(baseUrl, svcConfig, hlsSessionToStop)
                    }
                    container.jellyfinApi.reportPlaybackProgress(
                        baseUrl = baseUrl,
                        config = svcConfig,
                        itemId = itemId,
                        mediaSourceId = src.id,
                        positionTicks = finalTicks,
                        isPaused = true,
                        playSessionId = session,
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
                        setShowSubtitleButton(false)
                        findViewById<View>(androidx.media3.ui.R.id.exo_settings)?.visibility = View.GONE
                        subtitleView?.setApplyEmbeddedStyles(true)
                        subtitleView?.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * 1.15f)
                        subtitleView?.setBottomPaddingFraction(0.08f)
                        setControllerVisibilityListener(
                            PlayerView.ControllerVisibilityListener { visibility ->
                                controlsVisible = visibility == View.VISIBLE
                            },
                        )
                        playerViewRef = this
                        showController()
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (isScreenLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { showUnlockButton = !showUnlockButton })
                        },
                )
            } else {
                // Side gesture zones (single-tap toggles controls, vertical swipe brightness/volume)
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 104.dp, bottom = 108.dp),
                ) {
                    // Left zone: tap toggles controls, vertical swipe = brightness
                    Box(
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { toggleController() })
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
                    // Right zone: tap toggles controls, vertical swipe = volume
                    Box(
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { toggleController() })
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
                        "brightness" -> Icons.Rounded.Brightness6
                        "info" -> Icons.Rounded.Info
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

        // Reconnecting banner while transient network auto-retry is in progress
        AnimatedVisibility(
            visible = reconnectingAttempt > 0 && errorMessage == null && !isLoading,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 108.dp, start = 24.dp, end = 24.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xE6111827),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = PrimaryViolet,
                    )
                    Text(
                        text = stringResource(R.string.player_reconnecting, reconnectingAttempt, PLAYER_MAX_AUTO_RETRIES),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        // Non-blocking slow-connection pill with one-tap Lower Quality action
        AnimatedVisibility(
            visible = showSlowBanner && reconnectingAttempt == 0 && errorMessage == null && !isLoading && !isScreenLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 92.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xD9111827),
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = PrimaryViolet,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.player_slow_connection),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    val lowerBps = slowConnectionBitrateHint
                    if (lowerBps != null) {
                        TextButton(
                            onClick = {
                                retryJob?.cancel()
                                reconnectingAttempt = 0
                                consecutiveRetries = 0
                                showSlowBanner = false
                                maxBitrate = lowerBps
                                useTranscode = true
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.player_lower_quality, formatBitrateLabel(lowerBps)),
                                color = PrimaryViolet,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            retryJob?.cancel()
                            errorMessage = null
                            consecutiveRetries = 0
                            reconnectingAttempt = 0
                            if (isOfflinePlayback || mediaSource == null) {
                                infoReloadNonce++
                            } else {
                                reloadNonce++
                            }
                        },
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_retry))
                    }
                    val lowerOnErr = if (!isOfflinePlayback && mediaSource != null) nextLowerBitrate(maxBitrate) else null
                    if (lowerOnErr != null) {
                        OutlinedButton(
                            onClick = {
                                retryJob?.cancel()
                                errorMessage = null
                                consecutiveRetries = 0
                                reconnectingAttempt = 0
                                maxBitrate = lowerOnErr
                                useTranscode = true
                                reloadNonce++
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.player_lower_quality, formatBitrateLabel(lowerOnErr)),
                                color = Color.White,
                            )
                        }
                    }
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.jellyfin_go_back))
                    }
                }
            }
        }

        // Stats for Nerds overlay
        if (showStats && statsText.isNotBlank() && !isScreenLocked) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.68f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 12.dp, top = 96.dp),
            ) {
                Text(
                    text = statsText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        // Screen Unlock floating button when locked
        AnimatedVisibility(
            visible = isScreenLocked && showUnlockButton,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp),
        ) {
            Button(
                onClick = { isScreenLocked = false },
                shape = RoundedCornerShape(999.dp),
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.player_unlock_screen))
            }
        }

        // Skip Intro / Skip Outro floating pill when inside a media segment
        val introNow = activeIntro
        AnimatedVisibility(
            visible = introNow != null && !isEnded && !isLoading && errorMessage == null && !isScreenLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 84.dp),
        ) {
            if (introNow != null) {
                val isOutro = introNow.type.equals("Outro", ignoreCase = true)
                Button(
                    onClick = {
                        exoPlayer.seekTo(introNow.endMs)
                        activeIntro = null
                    },
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Icon(Icons.Rounded.FastForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (isOutro) R.string.player_skip_outro else R.string.player_skip_intro
                        )
                    )
                }
            }
        }

        // Next Episode auto-play countdown overlay when an episode finishes
        val upNext = nextEpisode
        if (isEnded && upNext != null && onOpenNextEpisode != null) {
            val nextTitle = "${upNext.seriesName ?: ""} • S${upNext.parentIndexNumber ?: 0}E${upNext.indexNumber ?: 0} ${upNext.name}"
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xE6111827),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 84.dp),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (!autoPlayCancelled) {
                            stringResource(R.string.player_next_episode_countdown, nextCountdownSec)
                        } else {
                            stringResource(R.string.player_next_episode)
                        },
                        color = PrimaryViolet,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        text = "S${upNext.parentIndexNumber ?: 0}E${upNext.indexNumber ?: 0} • ${upNext.name}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onOpenNextEpisode(upNext.id, nextTitle) }) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.player_play_now))
                        }
                        if (!autoPlayCancelled) {
                            TextButton(onClick = { autoPlayCancelled = true }) {
                                Text(stringResource(R.string.action_cancel), color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Top overlay toolbar (2-row layout so the title is always readable in portrait & landscape)
        AnimatedVisibility(
            visible = !isScreenLocked && (controlsVisible || errorMessage != null || isLoading),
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
                    IconButton(onClick = { isScreenLocked = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.player_lock_screen),
                            tint = Color.White,
                        )
                    }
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
                        .horizontalScroll(rememberScrollState())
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
                            onClick = {
                                retryJob?.cancel()
                                reconnectingAttempt = 0
                                consecutiveRetries = 0
                                val next = !useTranscode
                                useTranscode = next
                                if (!next) {
                                    maxBitrate = 0
                                }
                            },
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
                        color = if (playbackSpeed != 1.0f) PrimaryViolet.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.16f),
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

                    val hasAudioTracks = if (isOfflinePlayback) {
                        offlineAudioOptions.isNotEmpty()
                    } else {
                        audioStreams.isNotEmpty()
                    }
                    if (hasAudioTracks) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            onClick = { showAudioDialog = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Audiotrack,
                                    contentDescription = stringResource(R.string.player_audio),
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.player_audio),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    val hasOfflineSub = isOfflinePlayback && offlineSubtitles.isNotEmpty()
                    val canSearchRemoteSubs = !isOfflinePlayback && (
                        config.isConfigured(ServiceType.BAZARR) || config.isConfigured(ServiceType.LINGARR)
                    )
                    val hasOnlineSubControls = !isOfflinePlayback && (subtitleStreams.isNotEmpty() || canSearchRemoteSubs)
                    if (hasOnlineSubControls || hasOfflineSub) {
                        val subActive = if (isOfflinePlayback) selectedOfflineSubIdx != null else selectedSubtitleIndex != null
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (subActive) PrimaryViolet.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.16f),
                            onClick = {
                                subActionStatus = null
                                showSubtitleDialog = true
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

                    // Aspect Ratio chip (Fit / Zoom / Fill)
                    val aspectLabel = when (aspectModeIndex) {
                        1 -> stringResource(R.string.player_aspect_zoom)
                        2 -> stringResource(R.string.player_aspect_fill)
                        else -> stringResource(R.string.player_aspect_fit)
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (aspectModeIndex != 0) PrimaryViolet.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.16f),
                        onClick = { aspectModeIndex = (aspectModeIndex + 1) % 3 },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.AspectRatio, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(aspectLabel, color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                        }
                    }

                    // Bitrate / Quality chip (online)
                    if (!isOfflinePlayback) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (maxBitrate > 0) PrimaryViolet.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.16f),
                            onClick = { showQualityDialog = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Hd, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = formatBitrateLabel(maxBitrate),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    // Stats for Nerds chip
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (showStats) PrimaryViolet.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.16f),
                        onClick = { showStats = !showStats },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.player_stats),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    // External Player chip (online)
                    if (!isOfflinePlayback && baseUrl != null && mediaSource != null) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            onClick = {
                                val srcId = mediaSource?.id ?: return@Surface
                                val directUrl = container.jellyfinApi.buildDirectStreamUrl(baseUrl, itemId, srcId, token)
                                val extIntent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(directUrl), "video/*")
                                    putExtra("title", title)
                                }
                                exoPlayer.pause()
                                runCatching { context.startActivity(extIntent) }.onFailure {
                                    Toast.makeText(
                                        context,
                                        resources.getString(R.string.player_external_unavailable),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.player_external),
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
                        val onPickSpeed = {
                            playbackSpeed = spd
                            exoPlayer.playbackParameters = PlaybackParameters(spd)
                            showSpeedDialog = false
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onPickSpeed),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = playbackSpeed == spd,
                                onClick = onPickSpeed,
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

    if (showAudioDialog) {
        AlertDialog(
            onDismissRequest = { showAudioDialog = false },
            title = { Text(stringResource(R.string.remote_audio_track)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (isOfflinePlayback) {
                        offlineAudioOptions.forEachIndexed { idx, opt ->
                            val onPickOffline = {
                                selectedOfflineAudioIdx = idx
                                persistAudioLanguage(opt.language)
                                showAudioDialog = false
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onPickOffline),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = selectedOfflineAudioIdx == idx,
                                    onClick = onPickOffline,
                                )
                                Text(
                                    text = opt.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        audioStreams.forEach { track ->
                            val onPickAudio = {
                                selectedAudioIndex = track.index
                                persistAudioLanguage(track.language)
                                showAudioDialog = false
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onPickAudio),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = selectedAudioIndex == track.index,
                                    onClick = onPickAudio,
                                )
                                Text(
                                    text = track.displayTitle ?: track.title ?: track.language ?: "Track ${track.index}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showSubtitleDialog) {
        val bazarrReady = !isOfflinePlayback && config.isConfigured(ServiceType.BAZARR)
        val lingarrReady = !isOfflinePlayback && config.isConfigured(ServiceType.LINGARR)
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            title = { Text(stringResource(R.string.jellyfin_subtitles)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val onPickOff = {
                        if (isOfflinePlayback) {
                            selectedOfflineSubIdx = null
                        } else {
                            selectedSubtitleIndex = null
                            forceSidecarSubIndex = null
                        }
                        persistSubtitlePreference(SUBTITLE_PREF_OFF)
                        showSubtitleDialog = false
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onPickOff),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = if (isOfflinePlayback) selectedOfflineSubIdx == null else selectedSubtitleIndex == null,
                            onClick = onPickOff,
                        )
                        Text(stringResource(R.string.jellyfin_off))
                    }
                    if (isOfflinePlayback) {
                        offlineSubtitles.forEachIndexed { idx, sub ->
                            val onPickOfflineSub = {
                                selectedOfflineSubIdx = idx
                                persistSubtitlePreference(normalizeLanguageCode(sub.language.ifBlank { sub.label }))
                                showSubtitleDialog = false
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onPickOfflineSub),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = selectedOfflineSubIdx == idx,
                                    onClick = onPickOfflineSub,
                                )
                                Text(
                                    text = sub.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        subtitleStreams.forEach { sub ->
                            val onPickSub = {
                                selectedSubtitleIndex = sub.index
                                forceSidecarSubIndex = null
                                persistSubtitlePreference(normalizeLanguageCode(sub.language))
                                showSubtitleDialog = false
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onPickSub),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = selectedSubtitleIndex == sub.index,
                                    onClick = onPickSub,
                                )
                                Text(
                                    text = sub.displayTitle ?: sub.title ?: sub.language ?: "Track ${sub.index}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = stringResource(R.string.player_sub_appearance),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            SUBTITLE_SIZE_SMALL to R.string.player_sub_size_small,
                            SUBTITLE_SIZE_MEDIUM to R.string.player_sub_size_medium,
                            SUBTITLE_SIZE_LARGE to R.string.player_sub_size_large,
                        ).forEach { (scale, labelRes) ->
                            FilterChip(
                                selected = kotlin.math.abs(subtitleSizeScale - scale) < 0.05f,
                                onClick = { persistSubtitleAppearance(scale, subtitleStyle) },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            SUBTITLE_STYLE_BOX to R.string.player_sub_style_box,
                            SUBTITLE_STYLE_OUTLINE to R.string.player_sub_style_outline,
                        ).forEach { (styleKey, labelRes) ->
                            FilterChip(
                                selected = subtitleStyle == styleKey,
                                onClick = { persistSubtitleAppearance(subtitleSizeScale, styleKey) },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }

                    if (bazarrReady || lingarrReady) {
                        HorizontalDivider()
                        val mediaTitle = loadedItem?.name ?: title
                        val isEp = loadedItem?.type.equals("Episode", ignoreCase = true)
                        val seriesName = loadedItem?.seriesName
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (bazarrReady) {
                                OutlinedButton(
                                    enabled = !subActionBusy,
                                    onClick = {
                                        subActionBusy = true
                                        subActionStatus = null
                                        scope.launch {
                                            subActionStatus = triggerBazarrSubtitleSearch(
                                                context = context,
                                                container = container,
                                                config = config,
                                                title = mediaTitle,
                                                isSeriesOrEpisode = isEp,
                                                seriesName = seriesName,
                                                preferredLanguage = config.preferredSubtitleLanguage,
                                            )
                                            subActionBusy = false
                                        }
                                    },
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (subActionBusy) {
                                            stringResource(R.string.sub_action_searching)
                                        } else {
                                            stringResource(R.string.sub_action_bazarr)
                                        },
                                    )
                                }
                                OutlinedButton(
                                    enabled = !subActionBusy,
                                    onClick = {
                                        subActionBusy = true
                                        subActionStatus = null
                                        scope.launch {
                                            subActionStatus = triggerBazarrSubtitleSync(
                                                context = context,
                                                container = container,
                                                config = config,
                                                title = mediaTitle,
                                                isSeriesOrEpisode = isEp,
                                                seriesName = seriesName,
                                                seasonNumber = loadedItem?.parentIndexNumber,
                                                episodeNumber = loadedItem?.indexNumber,
                                                preferredLanguage = config.preferredSubtitleLanguage,
                                            )
                                            subActionBusy = false
                                        }
                                    },
                                ) {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.sub_action_sync_bazarr))
                                }
                                OutlinedButton(
                                    enabled = !subActionBusy,
                                    onClick = {
                                        showSubtitleDialog = false
                                        showManualSubDialog = true
                                    },
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.List, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.sub_action_pick_bazarr))
                                }
                            }
                            if (lingarrReady) {
                                OutlinedButton(
                                    enabled = !subActionBusy,
                                    onClick = {
                                        subActionBusy = true
                                        subActionStatus = null
                                        scope.launch {
                                            val target = config.preferredSubtitleLanguage
                                                .takeIf { it.isNotBlank() && !it.equals(SUBTITLE_PREF_OFF, ignoreCase = true) }
                                                ?: Locale.getDefault().language
                                            subActionStatus = triggerLingarrTranslation(
                                                context = context,
                                                container = container,
                                                config = config,
                                                title = mediaTitle,
                                                isSeriesOrEpisode = isEp,
                                                seriesName = seriesName,
                                                targetLanguage = target,
                                            )
                                            subActionBusy = false
                                        }
                                    },
                                ) {
                                    Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.sub_action_lingarr))
                                }
                            }
                        }
                        if (!subActionStatus.isNullOrBlank()) {
                            Text(
                                text = subActionStatus!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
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

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            title = { Text(stringResource(R.string.player_quality)) },
            text = {
                Column {
                    STREAMING_BITRATE_OPTIONS.forEach { bps ->
                        val label = if (bps == 0) {
                            stringResource(R.string.player_quality_original)
                        } else {
                            formatBitrateLabel(bps)
                        }
                        val onPickQuality = {
                            retryJob?.cancel()
                            reconnectingAttempt = 0
                            consecutiveRetries = 0
                            showSlowBanner = false
                            maxBitrate = bps
                            useTranscode = bps > 0
                            scope.launch {
                                container.configRepository.update { it.copy(maxStreamingBitrate = bps) }
                            }
                            showQualityDialog = false
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onPickQuality),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = maxBitrate == bps, onClick = onPickQuality)
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showManualSubDialog) {
        BazarrManualSubtitleDialog(
            container = container,
            config = config,
            title = loadedItem?.name ?: title,
            isSeriesOrEpisode = loadedItem?.type.equals("Episode", ignoreCase = true),
            seriesName = loadedItem?.seriesName,
            seasonNumber = loadedItem?.parentIndexNumber,
            episodeNumber = loadedItem?.indexNumber,
            onDismiss = { showManualSubDialog = false },
            onResultMessage = { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            },
        )
    }
}
