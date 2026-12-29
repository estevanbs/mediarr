package com.mediarr.app.ui.jellyfin

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.util.Rational
import android.util.TypedValue
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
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
import com.mediarr.app.ui.components.AnimatedPlayPauseMorphIcon
import com.mediarr.app.ui.components.GlassIconButton
import com.mediarr.app.ui.components.TonalFilterPill
import com.mediarr.app.ui.components.rememberPressScale
import com.mediarr.app.ui.theme.GlassDark
import com.mediarr.app.ui.theme.HairlineLight
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.PrimaryVioletSoft
import com.mediarr.app.ui.theme.SecondaryCyan
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceDark
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.tabularNums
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
@kotlin.OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    val appContext = remember(context) { context.applicationContext }
    val resources = LocalResources.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(appContext) {
        appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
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
    var dismissedNextPrompt by remember(itemId) { mutableStateOf(false) }
    var autoPlayCancelled by remember(itemId) { mutableStateOf(false) }
    var nextCountdownSec by remember(itemId) { mutableIntStateOf(5) }
    val isCurrentlyLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsInteractionNonce by remember { mutableIntStateOf(0) }
    var isPlayingUi by remember(itemId) { mutableStateOf(false) }
    var isBufferingUi by remember(itemId) { mutableStateOf(true) }
    var currentPositionUiMs by remember(itemId) { mutableLongStateOf(0L) }
    var durationUiMs by remember(itemId) { mutableLongStateOf(0L) }
    var bufferedUiMs by remember(itemId) { mutableLongStateOf(0L) }
    var isScrubbing by remember(itemId) { mutableStateOf(false) }
    var scrubTargetMs by remember(itemId) { mutableLongStateOf(0L) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var subtitleOverlayRef by remember { mutableStateOf<SubtitleView?>(null) }
    var activeCues by remember(itemId) { mutableStateOf<List<Cue>>(emptyList()) }
    var videoAspectRatio by remember(itemId) { mutableFloatStateOf(16f / 9f) }
    var playerBrightness by remember { mutableStateOf<Float?>(null) }
    val initialScreenBrightness = remember(activity) {
        activity?.window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
    var nextEpisode by remember(itemId) { mutableStateOf<JellyfinItem?>(null) }
    var isEnded by remember(itemId) { mutableStateOf(false) }
    var isTransitioningToNextEpisode by remember(itemId) { mutableStateOf(false) }
    val triggerNextEpisode: (String, String) -> Unit = { nextId, nextTitle ->
        onOpenNextEpisode?.let { openNext ->
            isTransitioningToNextEpisode = true
            openNext(nextId, nextTitle)
        }
    }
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
        pv.useController = false
        if (isScreenLocked) {
            controlsVisible = false
            showUnlockButton = true
        } else {
            showUnlockButton = false
            controlsVisible = true
            controlsInteractionNonce++
        }
    }

    val anyOverlaySheetOpen = showAudioDialog || showSubtitleDialog || showSpeedDialog || showQualityDialog || showManualSubDialog

    // Auto-hide custom Cinema HUD after 4 seconds while playing
    LaunchedEffect(controlsVisible, controlsInteractionNonce, isPlayingUi, isScrubbing, anyOverlaySheetOpen, isScreenLocked) {
        val canAutoHide = controlsVisible && !isScreenLocked && isPlayingUi
        if (isPlayingUi) {
            container.starPromptTracker.markCoreActionCompleted()
        }
        if (canAutoHide && !isScrubbing && !anyOverlaySheetOpen) {
            delay(4_000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(showUnlockButton, isScreenLocked) {
        if (isScreenLocked && showUnlockButton) {
            delay(3_000L)
            showUnlockButton = false
        }
    }

    LaunchedEffect(subtitleOverlayRef, subtitleSizeScale, subtitleStyle) {
        val subView = subtitleOverlayRef ?: return@LaunchedEffect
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
        subView.setApplyEmbeddedFontSizes(false)
        subView.setStyle(captionStyle)
        subView.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 18f * subtitleSizeScale)
        subView.setBottomPaddingFraction(0.05f)
    }

    // Gesture HUD feedback state: keep hudLabel intact while hudVisible fades out so text never disappears before the icon
    var hudLabel by remember { mutableStateOf("") }
    var hudVisible by remember { mutableStateOf(false) }
    var hudKind by remember { mutableStateOf("seek") }
    var hudTimestamp by remember { mutableStateOf(0L) }

    fun showHud(kind: String, label: String) {
        hudKind = kind
        hudLabel = label
        hudVisible = true
        hudTimestamp = System.currentTimeMillis()
    }

    LaunchedEffect(hudTimestamp) {
        if (hudVisible) {
            delay(900L)
            hudVisible = false
        }
    }

    // Sync Android top status bar and bottom navigation bar with HUD controls,
    // and always restore system bars, orientation, and brightness when leaving the player.
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false

        onDispose {
            if (shouldResetOrientationOnPlayerDispose(isTransitioningToNextEpisode)) {
                controller?.show(WindowInsetsCompat.Type.systemBars())
                if (window != null) {
                    val lp = window.attributes
                    lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    window.attributes = lp
                }
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    val showSystemBars = shouldShowPlayerStatusBar(
        controlsVisible = controlsVisible,
        isScreenLocked = isScreenLocked,
    )
    LaunchedEffect(activity, showSystemBars) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        if (showSystemBars) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    val exoPlayer = remember(appContext, token) {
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
        val dataSourceFactory = DefaultDataSource.Factory(appContext, okHttpFactory)
        val renderersFactory = DefaultRenderersFactory(appContext)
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
        ExoPlayer.Builder(appContext, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                playWhenReady = true
            }
    }

    // Live playback clock + play/buffer state sync for the custom Cinema HUD
    LaunchedEffect(exoPlayer) {
        while (isActive) {
            isPlayingUi = exoPlayer.isPlaying
            isBufferingUi = exoPlayer.playbackState == Player.STATE_BUFFERING
            val dur = exoPlayer.duration
            if (dur > 0L) durationUiMs = dur
            if (!isScrubbing) {
                val livePos = exoPlayer.currentPosition.coerceAtLeast(0L)
                currentPositionUiMs = if (durationUiMs > 0L) livePos.coerceAtMost(durationUiMs) else livePos
            }
            val liveBuf = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            bufferedUiMs = if (durationUiMs > 0L) liveBuf.coerceAtMost(durationUiMs) else liveBuf
            delay(350L)
        }
    }

    // Load offline file OR fetch Jellyfin playback info + next episode + intro segments
    LaunchedEffect(itemId, baseUrl, isOfflinePlayback, infoReloadNonce) {
        isEnded = false
        autoPlayCancelled = false
        dismissedNextPrompt = false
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
            val offlineRuntimeMs = (offlineEntry.runTimeTicks ?: 0L) / 10_000L
            if (offlineRuntimeMs > 0L && durationUiMs <= 0L) {
                durationUiMs = offlineRuntimeMs
            }
            val sanitizedOfflineResume = sanitizeInitialResumePositionMs(
                rawResumeMs = offlineEntry.lastPositionMs,
                runtimeMs = offlineRuntimeMs,
                isPlayed = offlineEntry.watchedOffline,
            )
            initialPositionMs = sanitizedOfflineResume
            val startPos = resolveResumePositionMs(0L, lastKnownPositionMs, sanitizedOfflineResume)
            lastKnownPositionMs = startPos
            currentPositionUiMs = startPos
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
            if (runtimeMs > 0L && durationUiMs <= 0L) {
                durationUiMs = runtimeMs
            }
            val rawResumeMs = (resumeTicks / 10_000L).coerceAtLeast(0L)
            initialPositionMs = sanitizeInitialResumePositionMs(
                rawResumeMs = rawResumeMs,
                runtimeMs = runtimeMs,
                isPlayed = detail.userData?.played == true,
            )
            if (lastKnownPositionMs <= 0L) {
                lastKnownPositionMs = initialPositionMs
                currentPositionUiMs = initialPositionMs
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
        val serverSegments = (introRes as? ApiResult.Success)?.data.orEmpty()
        val chapterSegments = deriveSegmentsFromChapters(
            chapters = loadedItem?.chapters.orEmpty(),
            runtimeTicks = loadedItem?.runTimeTicks,
            itemId = itemId,
        )
        introSegments = mergeMediaSegments(serverSegments, chapterSegments)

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
                Log.i(
                    "MediarrPlayer",
                    "AudioSelect selectedIdx=$selectedAudioIndex streams=${audioStreams.map { "${it.index}:${it.language}:${it.codec}" }} " +
                        "exoGroups=${candidates.map { "g${it.groupIndex}t${it.trackIndex}:${it.language}:ch${it.channelCount}:sup=${it.supported}" }} " +
                        "chosen=${chosen?.let { "g${it.groupIndex}t${it.trackIndex}:${it.language}" }} " +
                        "activeAudio=${exoPlayer.audioFormat?.language}",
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
            activeCues = emptyList()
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

    // Attach online media item whenever player, source, mode (direct vs HLS), bitrate, sidecar sub, HLS audio, or retry changes
    LaunchedEffect(exoPlayer, mediaSource, useTranscode, maxBitrate, activeSidecarSubIndex, activeHlsAudioIndex, reloadNonce) {
        if (isOfflinePlayback) return@LaunchedEffect
        val src = mediaSource ?: return@LaunchedEffect
        if (baseUrl == null) return@LaunchedEffect

        errorMessage = null
        showSlowBanner = false
        activeCues = emptyList()
        val rawCurrentPos = resolveResumePositionMs(
            livePositionMs = exoPlayer.currentPosition,
            lastKnownPositionMs = lastKnownPositionMs,
            initialPositionMs = initialPositionMs,
        )
        val currentPos = if (durationUiMs > 10_000L && rawCurrentPos >= durationUiMs - 2_000L) {
            0L
        } else {
            rawCurrentPos
        }
        if (currentPos == 0L) {
            currentPositionUiMs = 0L
            lastKnownPositionMs = 0L
        }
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
            val initialAudioLang = audioStreams.firstOrNull { it.index == selectedAudioIndex }?.language
            if (!initialAudioLang.isNullOrBlank()) {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .setPreferredAudioLanguage(initialAudioLang)
                    .build()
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
    LaunchedEffect(exoPlayer, selectedAudioIndex, selectedOfflineAudioIdx, selectedSubtitleIndex, selectedOfflineSubIdx) {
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
        if (onOpenNextEpisode == null) return@LaunchedEffect
        if (isEnded && !autoPlayCancelled) {
            for (sec in 5 downTo 1) {
                nextCountdownSec = sec
                delay(1000L)
            }
            val nextTitle = "${up.seriesName ?: ""} • S${up.parentIndexNumber ?: 0}E${up.indexNumber ?: 0} ${up.name}"
            triggerNextEpisode(up.id, nextTitle)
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

    // Pause, restore player-only brightness, and persist progress when app goes to background
    DisposableEffect(lifecycleOwner, exoPlayer, activity) {
        val observer = LifecycleEventObserver { _, event ->
            val window = activity?.window
            if (event == Lifecycle.Event.ON_RESUME && window != null) {
                playerBrightness?.let { saved ->
                    val lp = window.attributes
                    lp.screenBrightness = saved
                    window.attributes = lp
                }
            } else if (event == Lifecycle.Event.ON_PAUSE && window != null) {
                val lp = window.attributes
                lp.screenBrightness = initialScreenBrightness
                window.attributes = lp
            }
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

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    if (ratio.isFinite() && ratio > 0.2f && ratio < 5f) {
                        videoAspectRatio = ratio
                    }
                }
            }

            override fun onCues(cueGroup: CueGroup) {
                activeCues = cueGroup.cues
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

    DisposableEffect(exoPlayer) {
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

    fun bumpControlsTimer() {
        controlsInteractionNonce++
    }

    fun toggleCinemaControls() {
        controlsVisible = !controlsVisible
        if (controlsVisible) bumpControlsTimer()
    }

    fun seekRelative(deltaMs: Long) {
        val dur = exoPlayer.duration.takeIf { it > 0L } ?: durationUiMs
        val target = computeRelativeSeekTargetMs(
            currentPositionMs = exoPlayer.currentPosition,
            deltaMs = deltaMs,
            durationMs = dur,
        )
        exoPlayer.seekTo(target)
        currentPositionUiMs = target
        lastKnownPositionMs = target
        initialPositionMs = 0L
        isEnded = false
        if (controlsVisible) bumpControlsTimer()
    }

    val activeAudioShortLabel = remember(isOfflinePlayback, offlineAudioOptions, selectedOfflineAudioIdx, audioStreams, selectedAudioIndex) {
        val raw = if (isOfflinePlayback) {
            offlineAudioOptions.getOrNull(selectedOfflineAudioIdx)?.language
        } else {
            audioStreams.firstOrNull { it.index == selectedAudioIndex }?.language
        }
        normalizeLanguageCode(raw).uppercase(Locale.ROOT).takeIf { it.isNotBlank() }
    }
    val activeSubShortLabel = remember(isOfflinePlayback, offlineSubtitles, selectedOfflineSubIdx, subtitleStreams, selectedSubtitleIndex) {
        val raw = if (isOfflinePlayback) {
            selectedOfflineSubIdx?.let { offlineSubtitles.getOrNull(it)?.language }
        } else {
            selectedSubtitleIndex?.let { idxVal -> subtitleStreams.firstOrNull { it.index == idxVal }?.language }
        }
        normalizeLanguageCode(raw).uppercase(Locale.ROOT).takeIf { it.isNotBlank() }
    }

    val upNext = nextEpisode
    val inPipMode = activity?.isInPictureInPictureMode == true
    val subtitlesEnabledNow = if (isOfflinePlayback) selectedOfflineSubIdx != null else selectedSubtitleIndex != null

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val containerW = maxWidth.value
        val containerH = maxHeight.value
        val (visibleVideoW, visibleVideoH) = computeVisibleVideoBounds(
            containerWidth = containerW,
            containerHeight = containerH,
            videoAspectRatio = videoAspectRatio,
            aspectModeIndex = aspectModeIndex,
        )
        val videoBottomInsetFromScreen = ((containerH - visibleVideoH) / 2f).coerceAtLeast(0f)
        val desiredScreenBottomClearance = if (!inPipMode && !isScreenLocked && controlsVisible) 114f else 28f
        val targetSubBottomDp = (desiredScreenBottomClearance - videoBottomInsetFromScreen).coerceAtLeast(10f).dp
        val subtitleBottomPadding by animateDpAsState(
            targetValue = targetSubBottomDp,
            label = "subtitleBottomPadding",
        )

        if (!isLoading && errorMessage == null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        keepScreenOn = true
                        // Subtitles are rendered in an independent SubtitleView bound to the visible video rect
                        // so Fit never spills into black bars and Zoom/Fill never clip subtitles off-screen.
                        subtitleView?.visibility = View.GONE
                        playerViewRef = this
                    }
                },
                update = { pv ->
                    if (pv.player !== exoPlayer) {
                        pv.player = exoPlayer
                    }
                    if (pv.subtitleView?.visibility != View.GONE) {
                        pv.subtitleView?.visibility = View.GONE
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Subtitle overlay strictly constrained to the visible video rectangle
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = visibleVideoW.dp, height = visibleVideoH.dp),
            ) {
                AndroidView(
                    factory = { ctx ->
                        SubtitleView(ctx).apply {
                            setApplyEmbeddedStyles(false)
                            setApplyEmbeddedFontSizes(false)
                            setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 18f * subtitleSizeScale)
                            setBottomPaddingFraction(0.05f)
                            subtitleOverlayRef = this
                        }
                    },
                    update = { sv ->
                        sv.setCues(if (subtitlesEnabledNow) activeCues else emptyList())
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = subtitleBottomPadding),
                )
            }

            if (isScreenLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { showUnlockButton = !showUnlockButton })
                        },
                )
            } else {
                // Full-screen gesture canvas: single-tap toggles Cinema HUD;
                // double-tap left/right seeks -10s / +10s; left/right vertical drag = player brightness / volume.
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { toggleCinemaControls() },
                                    onDoubleTap = {
                                        seekRelative(-PLAYER_DOUBLE_TAP_SEEK_MS)
                                        showHud("seek_back", "-10s")
                                    },
                                )
                            }
                            .pointerInput(activity, appContext) {
                                detectVerticalDragGestures { _, dragAmount ->
                                    val win = activity?.window ?: return@detectVerticalDragGestures
                                    val lp = win.attributes
                                    val sysBright = runCatching {
                                        Settings.System.getInt(
                                            appContext.contentResolver,
                                            Settings.System.SCREEN_BRIGHTNESS,
                                            128,
                                        )
                                    }.getOrDefault(128)
                                    val current = resolveInitialBrightness(lp.screenBrightness, sysBright)
                                    val updated = (current - dragAmount / 600f).coerceIn(0.05f, 1.0f)
                                    lp.screenBrightness = updated
                                    win.attributes = lp
                                    playerBrightness = updated
                                    showHud("brightness", "${(updated * 100).toInt()}%")
                                }
                            },
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.30f)
                            .fillMaxHeight()
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { toggleCinemaControls() })
                            },
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { toggleCinemaControls() },
                                    onDoubleTap = {
                                        seekRelative(PLAYER_DOUBLE_TAP_SEEK_MS)
                                        showHud("seek_fwd", "+10s")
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
        }

        // Custom Jetpack Compose Cinema HUD (top gradient bar + center transport + bottom scrub & quick-actions deck)
        AnimatedVisibility(
            visible = !inPipMode && !isScreenLocked && (controlsVisible || errorMessage != null || isLoading),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Soft top vignette scrim
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(128.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.80f), Color.Transparent),
                            ),
                        ),
                )

                // Soft bottom vignette scrim
                if (!isLoading && errorMessage == null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(190.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.90f)),
                                ),
                            ),
                    )
                }

                // Top Cinema Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        onClick = onBack,
                        containerColor = GlassDark,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val modeSubtitle = when {
                            isOfflinePlayback -> stringResource(R.string.offline_badge)
                            useTranscode -> "${stringResource(R.string.jellyfin_hls_transcode)} • ${formatBitrateLabel(maxBitrate)}"
                            else -> stringResource(R.string.jellyfin_direct_play)
                        }
                        Text(
                            text = modeSubtitle,
                            color = Color.White.copy(alpha = 0.68f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.player_lock_screen),
                        onClick = { isScreenLocked = true },
                        containerColor = GlassDark,
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.ScreenRotation,
                        contentDescription = stringResource(R.string.player_rotate),
                        onClick = {
                            activity?.requestedOrientation = nextPlayerOrientation(isCurrentlyLandscape)
                            bumpControlsTimer()
                        },
                        tint = if (isCurrentlyLandscape) PrimaryVioletSoft else Color.White,
                        containerColor = if (isCurrentlyLandscape) PrimaryViolet.copy(alpha = 0.30f) else GlassDark,
                    )
                    if (activity != null) {
                        GlassIconButton(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = stringResource(R.string.player_pip),
                            onClick = {
                                controlsVisible = false
                                runCatching {
                                    val params = PictureInPictureParams.Builder()
                                        .setAspectRatio(Rational(16, 9))
                                        .build()
                                    activity.enterPictureInPictureMode(params)
                                }
                            },
                            containerColor = GlassDark,
                        )
                    }
                    if (upNext != null && onOpenNextEpisode != null) {
                        GlassIconButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.player_next_episode),
                            onClick = {
                                val nextTitle = "${upNext.seriesName ?: ""} • S${upNext.parentIndexNumber ?: 0}E${upNext.indexNumber ?: 0} ${upNext.name}"
                                triggerNextEpisode(upNext.id, nextTitle)
                            },
                            containerColor = GlassDark,
                        )
                    }
                }

                // Center Cinema Transport Cluster (-5s • Play/Pause • +15s)
                if (!isLoading && errorMessage == null) {
                    var rewindNonce by remember { mutableIntStateOf(0) }
                    var forwardNonce by remember { mutableIntStateOf(0) }
                    val rewindInteraction = remember { MutableInteractionSource() }
                    val playInteraction = remember { MutableInteractionSource() }
                    val forwardInteraction = remember { MutableInteractionSource() }
                    val rewindScale = rememberPressScale(rewindInteraction, pressedScale = 0.88f)
                    val playScale = rememberPressScale(playInteraction, pressedScale = 0.90f)
                    val forwardScale = rememberPressScale(forwardInteraction, pressedScale = 0.88f)
                    val playBg by animateColorAsState(
                        targetValue = if (isPlayingUi) Color.White.copy(alpha = 0.18f) else PrimaryViolet,
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "playerPlayBg",
                    )
                    val playBorder by animateColorAsState(
                        targetValue = if (isPlayingUi) Color.White.copy(alpha = 0.35f) else PrimaryVioletSoft,
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "playerPlayBorder",
                    )
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = rewindScale
                                    scaleY = rewindScale
                                }
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(GlassDark)
                                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                .clickable(
                                    interactionSource = rewindInteraction,
                                    indication = LocalIndication.current,
                                    onClick = {
                                        rewindNonce++
                                        seekRelative(PLAYER_BUTTON_REWIND_MS)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            SeekStepIcon(
                                seconds = 5,
                                forward = false,
                                contentDescription = "-5s",
                                trigger = rewindNonce,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = playScale
                                    scaleY = playScale
                                }
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(playBg)
                                .border(1.5.dp, playBorder, CircleShape)
                                .clickable(
                                    interactionSource = playInteraction,
                                    indication = LocalIndication.current,
                                    onClick = {
                                        if (exoPlayer.isPlaying) {
                                            exoPlayer.pause()
                                        } else {
                                            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                                exoPlayer.seekTo(0L)
                                                currentPositionUiMs = 0L
                                                lastKnownPositionMs = 0L
                                                initialPositionMs = 0L
                                                isEnded = false
                                                autoPlayCancelled = false
                                                dismissedNextPrompt = false
                                            }
                                            exoPlayer.play()
                                        }
                                        isPlayingUi = exoPlayer.playWhenReady
                                        bumpControlsTimer()
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isBufferingUi) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(30.dp),
                                    strokeWidth = 3.dp,
                                    color = Color.White,
                                )
                            } else {
                                AnimatedPlayPauseMorphIcon(
                                    isPlaying = isPlayingUi,
                                    tint = Color.White,
                                    contentDescription = if (isPlayingUi) "Pause" else "Play",
                                    size = 38.dp,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = forwardScale
                                    scaleY = forwardScale
                                }
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(GlassDark)
                                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                .clickable(
                                    interactionSource = forwardInteraction,
                                    indication = LocalIndication.current,
                                    onClick = {
                                        forwardNonce++
                                        seekRelative(PLAYER_BUTTON_FORWARD_MS)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            SeekStepIcon(
                                seconds = 15,
                                forward = true,
                                contentDescription = "+15s",
                                trigger = forwardNonce,
                            )
                        }
                    }

                    // Bottom Cinema Scrubbing & Action Deck
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val displayPosMs = if (isScrubbing) scrubTargetMs else currentPositionUiMs
                        val posFraction = computePlayerBarFraction(displayPosMs, durationUiMs)
                        val bufFraction = computePlayerBarFraction(bufferedUiMs, durationUiMs)
                        val remainingMs = if (durationUiMs > 0L) (durationUiMs - displayPosMs).coerceAtLeast(0L) else 0L

                        // Time labels row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatPlayerClock(displayPosMs),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium.tabularNums().copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = if (durationUiMs > 0L) {
                                    "-${formatPlayerClock(remainingMs)}  •  ${formatPlayerClock(durationUiMs)}"
                                } else {
                                    "--:--"
                                },
                                color = Color.White.copy(alpha = 0.72f),
                                style = MaterialTheme.typography.labelSmall.tabularNums(),
                            )
                        }

                        // Interactive Slim Cinema Scrub Slider with buffered underlay & glowing thumb
                        val scrubSliderState = remember { SliderState(value = 0f) }
                        LaunchedEffect(posFraction, isScrubbing) {
                            if (!isScrubbing) {
                                scrubSliderState.value = posFraction
                            }
                        }
                        Slider(
                            state = scrubSliderState,
                            onValueChange = { frac ->
                                if (durationUiMs > 0L) {
                                    scrubSliderState.value = frac
                                    isScrubbing = true
                                    scrubTargetMs = (frac * durationUiMs).toLong().coerceIn(0L, durationUiMs)
                                    bumpControlsTimer()
                                }
                            },
                            onValueChangeFinished = {
                                if (durationUiMs > 0L) {
                                    val target = scrubTargetMs.coerceIn(0L, durationUiMs)
                                    exoPlayer.seekTo(target)
                                    currentPositionUiMs = target
                                    lastKnownPositionMs = target
                                    initialPositionMs = 0L
                                    isEnded = false
                                }
                                isScrubbing = false
                                bumpControlsTimer()
                            },
                            thumb = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .border(2.5.dp, PrimaryViolet, CircleShape),
                                )
                            },
                            track = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.White.copy(alpha = 0.20f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(bufFraction)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color.White.copy(alpha = 0.36f)),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(posFraction)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(PrimaryViolet, SecondaryCyan),
                                                ),
                                            ),
                                    )
                                }
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = PrimaryViolet,
                                inactiveTrackColor = Color.Transparent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp),
                        )

                        // Bottom Quick-Action Pill Bar (Audio & Subtitles front-and-center, side by side)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val hasAudioTracks = if (isOfflinePlayback) {
                                offlineAudioOptions.isNotEmpty()
                            } else {
                                audioStreams.isNotEmpty()
                            }
                            if (hasAudioTracks) {
                                val audioBtnLabel = if (activeAudioShortLabel != null) {
                                    "${stringResource(R.string.player_audio)} • $activeAudioShortLabel"
                                } else {
                                    stringResource(R.string.player_audio)
                                }
                                CinemaControlPill(
                                    icon = Icons.Rounded.Audiotrack,
                                    label = audioBtnLabel,
                                    active = false,
                                    onClick = {
                                        showAudioDialog = true
                                        bumpControlsTimer()
                                    },
                                )
                            }

                            val hasOfflineSub = isOfflinePlayback && offlineSubtitles.isNotEmpty()
                            val canSearchRemoteSubs = !isOfflinePlayback && (
                                config.isConfigured(ServiceType.BAZARR) || config.isConfigured(ServiceType.LINGARR)
                            )
                            val hasOnlineSubControls = !isOfflinePlayback && (subtitleStreams.isNotEmpty() || canSearchRemoteSubs)
                            if (hasOnlineSubControls || hasOfflineSub) {
                                val subActive = if (isOfflinePlayback) selectedOfflineSubIdx != null else selectedSubtitleIndex != null
                                val subBtnLabel = if (subActive && activeSubShortLabel != null) {
                                    "${stringResource(R.string.jellyfin_subtitles)} • $activeSubShortLabel"
                                } else {
                                    stringResource(R.string.jellyfin_subtitles)
                                }
                                CinemaControlPill(
                                    icon = Icons.Rounded.Subtitles,
                                    label = subBtnLabel,
                                    active = subActive,
                                    onClick = {
                                        subActionStatus = null
                                        showSubtitleDialog = true
                                        bumpControlsTimer()
                                    },
                                )
                            }

                            CinemaControlPill(
                                icon = Icons.Rounded.Speed,
                                label = "${playbackSpeed}x",
                                active = playbackSpeed != 1.0f,
                                onClick = {
                                    showSpeedDialog = true
                                    bumpControlsTimer()
                                },
                            )

                            if (isOfflinePlayback) {
                                CinemaControlPill(
                                    icon = Icons.Rounded.OfflinePin,
                                    label = stringResource(R.string.offline_badge),
                                    active = true,
                                    accentColor = SuccessGreen,
                                    onClick = { bumpControlsTimer() },
                                )
                            } else {
                                CinemaControlPill(
                                    icon = Icons.Rounded.Tune,
                                    label = if (useTranscode) {
                                        stringResource(R.string.jellyfin_hls_transcode)
                                    } else {
                                        stringResource(R.string.jellyfin_direct_play)
                                    },
                                    active = useTranscode,
                                    onClick = {
                                        retryJob?.cancel()
                                        reconnectingAttempt = 0
                                        consecutiveRetries = 0
                                        val next = !useTranscode
                                        useTranscode = next
                                        if (!next) maxBitrate = 0
                                        bumpControlsTimer()
                                    },
                                )
                            }

                            val aspectLabel = when (aspectModeIndex) {
                                1 -> stringResource(R.string.player_aspect_zoom)
                                2 -> stringResource(R.string.player_aspect_fill)
                                else -> stringResource(R.string.player_aspect_fit)
                            }
                            CinemaControlPill(
                                icon = Icons.Rounded.AspectRatio,
                                label = aspectLabel,
                                active = aspectModeIndex != 0,
                                onClick = {
                                    aspectModeIndex = (aspectModeIndex + 1) % 3
                                    bumpControlsTimer()
                                },
                            )

                            if (!isOfflinePlayback) {
                                CinemaControlPill(
                                    icon = Icons.Rounded.Hd,
                                    label = formatBitrateLabel(maxBitrate),
                                    active = maxBitrate > 0,
                                    onClick = {
                                        showQualityDialog = true
                                        bumpControlsTimer()
                                    },
                                )
                            }

                            CinemaControlPill(
                                icon = Icons.Rounded.Info,
                                label = stringResource(R.string.player_stats),
                                active = showStats,
                                onClick = {
                                    showStats = !showStats
                                    bumpControlsTimer()
                                },
                            )

                            if (!isOfflinePlayback && baseUrl != null && mediaSource != null) {
                                CinemaControlPill(
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    label = stringResource(R.string.player_external),
                                    active = false,
                                    onClick = {
                                        val srcId = mediaSource?.id ?: return@CinemaControlPill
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
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top-centered gesture HUD pill (Seek / Brightness / Volume / Info) — never overlaps center Play/Pause
        AnimatedVisibility(
            visible = !inPipMode && hudVisible && hudLabel.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .padding(top = 72.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = GlassDark,
                modifier = Modifier.border(1.dp, HairlineLight, RoundedCornerShape(999.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val icon = when (hudKind) {
                        "brightness" -> Icons.Rounded.Brightness6
                        "seek_back" -> Icons.Rounded.Replay10
                        "seek_fwd" -> Icons.Rounded.Forward10
                        "info" -> Icons.Rounded.Info
                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                    }
                    Icon(icon, contentDescription = null, tint = PrimaryVioletSoft, modifier = Modifier.size(22.dp))
                    Text(
                        text = hudLabel,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium.tabularNums(),
                    )
                }
            }
        }

        if (isLoading) {
            CircularProgressIndicator(
                color = PrimaryViolet,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Reconnecting pill
        AnimatedVisibility(
            visible = !inPipMode && reconnectingAttempt > 0 && errorMessage == null && !isLoading,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .padding(top = 68.dp, start = 24.dp, end = 24.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = GlassDark,
                modifier = Modifier.border(1.dp, PrimaryViolet.copy(alpha = 0.45f), RoundedCornerShape(999.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = PrimaryViolet,
                    )
                    Text(
                        text = stringResource(R.string.player_reconnecting, reconnectingAttempt, PLAYER_MAX_AUTO_RETRIES),
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // Non-blocking slow-connection pill
        AnimatedVisibility(
            visible = showSlowBanner && reconnectingAttempt == 0 && errorMessage == null && !isLoading && !isScreenLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = if (controlsVisible) 138.dp else 28.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = GlassDark,
                modifier = Modifier.border(1.dp, HairlineLight, RoundedCornerShape(999.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = PrimaryVioletSoft,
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
                                color = PrimaryVioletSoft,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }

        // Error overlay with Retry & Lower Quality recovery actions
        if (errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = GlassDark,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .border(1.dp, HairlineLight, RoundedCornerShape(22.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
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
                            shape = RoundedCornerShape(14.dp),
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
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.player_lower_quality, formatBitrateLabel(lowerOnErr)),
                                    color = Color.White,
                                )
                            }
                        }
                        TextButton(onClick = onBack) {
                            Text(stringResource(R.string.jellyfin_go_back), color = TextSecondary)
                        }
                    }
                }
            }
        }

        // Stats for Nerds glass card
        val canShowStats = !inPipMode && !isScreenLocked
        if (canShowStats && showStats && statsText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GlassDark,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                    .padding(start = 14.dp, top = 66.dp)
                    .border(1.dp, HairlineLight, RoundedCornerShape(12.dp)),
            ) {
                Text(
                    text = statsText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall.tabularNums(),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        // Screen Unlock floating pill
        AnimatedVisibility(
            visible = isScreenLocked && showUnlockButton,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp),
        ) {
            Button(
                onClick = { isScreenLocked = false },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GlassDark, contentColor = Color.White),
                border = BorderStroke(1.dp, PrimaryViolet.copy(alpha = 0.55f)),
                modifier = Modifier.height(40.dp),
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = PrimaryVioletSoft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.player_unlock_screen))
            }
        }

        // Skip Intro, Ending Next Episode, or Skip Outro floating pill above the bottom deck
        val introNow = activeIntro
        val overlayReady = !inPipMode && !isEnded && !isScreenLocked
        val playbackReady = !isLoading && errorMessage == null
        val canShowSegmentPill = overlayReady && playbackReady
        val isActiveIntro = introNow != null && introNow.type.equals("Intro", ignoreCase = true)
        val isActiveOutro = introNow != null && introNow.type.equals("Outro", ignoreCase = true)
        val canOpenNext = upNext != null && onOpenNextEpisode != null
        val showSkipIntroPill = canShowSegmentPill && isActiveIntro
        val inEndingPromptWindow = shouldShowEndingNextEpisodePrompt(
            activeSegment = introNow,
            segments = introSegments,
            hasNextEpisode = canOpenNext,
            positionMs = currentPositionUiMs,
            durationMs = durationUiMs,
        )
        val canShowEndingNext = canShowSegmentPill && !isActiveIntro && !dismissedNextPrompt
        val showEndingNextPill = canShowEndingNext && inEndingPromptWindow
        val showSkipOutroPill = canShowSegmentPill && isActiveOutro && !canOpenNext
        val segmentPillModifier = Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(end = 18.dp, bottom = if (controlsVisible) 154.dp else 68.dp)

        AnimatedVisibility(
            visible = showSkipIntroPill,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = segmentPillModifier,
        ) {
            val targetEndMs = introNow?.endMs
            Button(
                onClick = {
                    if (targetEndMs != null) {
                        exoPlayer.seekTo(targetEndMs)
                        activeIntro = null
                    }
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GlassDark, contentColor = Color.White),
                border = BorderStroke(1.dp, PrimaryViolet.copy(alpha = 0.65f)),
                modifier = Modifier.height(40.dp),
            ) {
                Icon(Icons.Rounded.FastForward, contentDescription = null, tint = PrimaryVioletSoft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.player_skip_intro))
            }
        }

        AnimatedVisibility(
            visible = showEndingNextPill,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = segmentPillModifier,
        ) {
            if (upNext != null && onOpenNextEpisode != null) {
                val nextCode = if (upNext.parentIndexNumber != null && upNext.indexNumber != null) {
                    "S${upNext.parentIndexNumber}E${upNext.indexNumber}"
                } else {
                    ""
                }
                val nextTitle = "${upNext.seriesName ?: ""} • S${upNext.parentIndexNumber ?: 0}E${upNext.indexNumber ?: 0} ${upNext.name}"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { triggerNextEpisode(upNext.id, nextTitle) },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryViolet,
                            contentColor = Color.White,
                        ),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (nextCode.isNotEmpty()) {
                                stringResource(R.string.player_next_episode_pill, nextCode)
                            } else {
                                stringResource(R.string.player_next_episode)
                            },
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.player_dismiss),
                        onClick = { dismissedNextPrompt = true },
                        size = 40.dp,
                        iconSize = 18.dp,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showSkipOutroPill,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = segmentPillModifier,
        ) {
            val targetEndMs = introNow?.endMs
            Button(
                onClick = {
                    if (targetEndMs != null) {
                        exoPlayer.seekTo(targetEndMs)
                        activeIntro = null
                    }
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GlassDark, contentColor = Color.White),
                border = BorderStroke(1.dp, PrimaryViolet.copy(alpha = 0.65f)),
                modifier = Modifier.height(40.dp),
            ) {
                Icon(Icons.Rounded.FastForward, contentDescription = null, tint = PrimaryVioletSoft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.player_skip_outro))
            }
        }

        // Next Episode auto-play countdown card
        if (isEnded && upNext != null && onOpenNextEpisode != null) {
            val nextTitle = "${upNext.seriesName ?: ""} • S${upNext.parentIndexNumber ?: 0}E${upNext.indexNumber ?: 0} ${upNext.name}"
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = GlassDark,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = if (controlsVisible) 136.dp else 28.dp)
                    .border(1.dp, PrimaryViolet.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (!autoPlayCancelled) {
                            stringResource(R.string.player_next_episode_countdown, nextCountdownSec)
                        } else {
                            stringResource(R.string.player_next_episode)
                        },
                        color = PrimaryVioletSoft,
                        style = MaterialTheme.typography.labelMedium.tabularNums(),
                    )
                    Text(
                        text = "S${upNext.parentIndexNumber ?: 0}E${upNext.indexNumber ?: 0} • ${upNext.name}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { triggerNextEpisode(upNext.id, nextTitle) },
                            shape = RoundedCornerShape(12.dp),
                        ) {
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
    }

    // Modern Modal Bottom Sheets for Speed, Audio, Subtitles, and Quality
    if (showSpeedDialog) {
        ModalBottomSheet(
            onDismissRequest = { showSpeedDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SurfaceDark,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.player_speed),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PLAYBACK_SPEEDS.forEach { spd ->
                        TonalFilterPill(
                            label = "${spd}x",
                            selected = playbackSpeed == spd,
                            onClick = {
                                playbackSpeed = spd
                                exoPlayer.playbackParameters = PlaybackParameters(spd)
                                showSpeedDialog = false
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showAudioDialog) {
        ModalBottomSheet(
            onDismissRequest = { showAudioDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SurfaceDark,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.remote_audio_track),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(2.dp))
                if (isOfflinePlayback) {
                    offlineAudioOptions.forEachIndexed { idx, opt ->
                        CinemaSheetOptionRow(
                            label = opt.label,
                            selected = selectedOfflineAudioIdx == idx,
                            onClick = {
                                selectedOfflineAudioIdx = idx
                                persistAudioLanguage(opt.language)
                                showAudioDialog = false
                            },
                        )
                    }
                } else {
                    audioStreams.forEach { track ->
                        CinemaSheetOptionRow(
                            label = track.displayTitle ?: track.title ?: track.language ?: "Track ${track.index}",
                            selected = selectedAudioIndex == track.index,
                            onClick = {
                                selectedAudioIndex = track.index
                                persistAudioLanguage(track.language)
                                showAudioDialog = false
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showSubtitleDialog) {
        val bazarrReady = !isOfflinePlayback && config.isConfigured(ServiceType.BAZARR)
        val lingarrReady = !isOfflinePlayback && config.isConfigured(ServiceType.LINGARR)
        ModalBottomSheet(
            onDismissRequest = { showSubtitleDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SurfaceDark,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.jellyfin_subtitles),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                CinemaSheetOptionRow(
                    label = stringResource(R.string.jellyfin_off),
                    selected = if (isOfflinePlayback) selectedOfflineSubIdx == null else selectedSubtitleIndex == null,
                    onClick = {
                        if (isOfflinePlayback) {
                            selectedOfflineSubIdx = null
                        } else {
                            selectedSubtitleIndex = null
                            forceSidecarSubIndex = null
                        }
                        persistSubtitlePreference(SUBTITLE_PREF_OFF)
                        showSubtitleDialog = false
                    },
                )
                if (isOfflinePlayback) {
                    offlineSubtitles.forEachIndexed { idx, sub ->
                        CinemaSheetOptionRow(
                            label = sub.label,
                            selected = selectedOfflineSubIdx == idx,
                            onClick = {
                                selectedOfflineSubIdx = idx
                                persistSubtitlePreference(normalizeLanguageCode(sub.language.ifBlank { sub.label }))
                                showSubtitleDialog = false
                            },
                        )
                    }
                } else {
                    subtitleStreams.forEach { sub ->
                        CinemaSheetOptionRow(
                            label = sub.displayTitle ?: sub.title ?: sub.language ?: "Track ${sub.index}",
                            selected = selectedSubtitleIndex == sub.index,
                            onClick = {
                                selectedSubtitleIndex = sub.index
                                forceSidecarSubIndex = null
                                persistSubtitlePreference(normalizeLanguageCode(sub.language))
                                showSubtitleDialog = false
                            },
                        )
                    }
                }

                HorizontalDivider(color = HairlineLight)

                Text(
                    text = stringResource(R.string.player_sub_appearance),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        SUBTITLE_SIZE_SMALL to R.string.player_sub_size_small,
                        SUBTITLE_SIZE_MEDIUM to R.string.player_sub_size_medium,
                        SUBTITLE_SIZE_LARGE to R.string.player_sub_size_large,
                    ).forEach { (scale, labelRes) ->
                        TonalFilterPill(
                            label = stringResource(labelRes),
                            selected = kotlin.math.abs(subtitleSizeScale - scale) < 0.05f,
                            onClick = { persistSubtitleAppearance(scale, subtitleStyle) },
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        SUBTITLE_STYLE_BOX to R.string.player_sub_style_box,
                        SUBTITLE_STYLE_OUTLINE to R.string.player_sub_style_outline,
                    ).forEach { (styleKey, labelRes) ->
                        TonalFilterPill(
                            label = stringResource(labelRes),
                            selected = subtitleStyle == styleKey,
                            onClick = { persistSubtitleAppearance(subtitleSizeScale, styleKey) },
                        )
                    }
                }

                if (bazarrReady || lingarrReady) {
                    HorizontalDivider(color = HairlineLight)
                    val mediaTitle = loadedItem?.name ?: title
                    val isEp = loadedItem?.type.equals("Episode", ignoreCase = true)
                    val seriesName = loadedItem?.seriesName
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (bazarrReady) {
                            TonalFilterPill(
                                label = if (subActionBusy) {
                                    stringResource(R.string.sub_action_searching)
                                } else {
                                    stringResource(R.string.sub_action_bazarr)
                                },
                                selected = false,
                                leadingIcon = Icons.Rounded.Search,
                                onClick = {
                                    if (!subActionBusy) {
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
                                    }
                                },
                            )
                            TonalFilterPill(
                                label = stringResource(R.string.sub_action_sync_bazarr),
                                selected = false,
                                leadingIcon = Icons.Rounded.Sync,
                                accentColor = SecondaryCyan,
                                onClick = {
                                    if (!subActionBusy) {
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
                                    }
                                },
                            )
                            TonalFilterPill(
                                label = stringResource(R.string.sub_action_pick_bazarr),
                                selected = false,
                                leadingIcon = Icons.AutoMirrored.Rounded.List,
                                onClick = {
                                    if (!subActionBusy) {
                                        showSubtitleDialog = false
                                        showManualSubDialog = true
                                    }
                                },
                            )
                        }
                        if (lingarrReady) {
                            TonalFilterPill(
                                label = stringResource(R.string.sub_action_lingarr),
                                selected = false,
                                leadingIcon = Icons.Rounded.Translate,
                                accentColor = SuccessGreen,
                                onClick = {
                                    if (!subActionBusy) {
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
                                    }
                                },
                            )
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
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showQualityDialog) {
        ModalBottomSheet(
            onDismissRequest = { showQualityDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SurfaceDark,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.player_quality),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                STREAMING_BITRATE_OPTIONS.forEach { bps ->
                    val label = if (bps == 0) {
                        stringResource(R.string.player_quality_original)
                    } else {
                        formatBitrateLabel(bps)
                    }
                    CinemaSheetOptionRow(
                        label = label,
                        selected = maxBitrate == bps,
                        onClick = {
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
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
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

@Composable
private fun CinemaControlPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    accentColor: Color = PrimaryViolet,
) {
    val shape = RoundedCornerShape(999.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, pressedScale = 0.92f)
    val bg by animateColorAsState(
        targetValue = if (active) accentColor.copy(alpha = 0.28f) else GlassDark,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "cinemaPillBg",
    )
    val border by animateColorAsState(
        targetValue = if (active) accentColor.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f),
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "cinemaPillBorder",
    )
    Row(
        modifier = Modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) Color.White else Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun CinemaSheetOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val bg = if (selected) PrimaryViolet.copy(alpha = 0.18f) else SurfaceElevated
    val border = if (selected) PrimaryViolet.copy(alpha = 0.55f) else HairlineLight
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = PrimaryVioletSoft,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun formatPlayerClock(ms: Long): String {
    val totalSec = (ms / 1_000L).coerceAtLeast(0L)
    val hours = totalSec / 3_600L
    val mins = (totalSec % 3_600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

@Composable
private fun SeekStepIcon(
    seconds: Int,
    forward: Boolean,
    contentDescription: String,
    trigger: Int = 0,
    modifier: Modifier = Modifier,
) {
    val arcSpin = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(trigger) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (trigger <= 0) return@LaunchedEffect
        val delta = if (forward) 360f else -360f
        arcSpin.animateTo(
            targetValue = arcSpin.value + delta,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        )
        arcSpin.snapTo(0f)
    }

    Box(
        modifier = modifier
            .size(30.dp)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = arcSpin.value },
        ) {
            val strokePx = 2.1.dp.toPx()
            val inset = strokePx + 1.5.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            if (forward) {
                drawArc(
                    color = Color.White,
                    startAngle = -90f,
                    sweepAngle = 280f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
                val tipX = size.width * 0.5f + 2.dp.toPx()
                val tipY = inset
                val arrow = Path().apply {
                    moveTo(tipX, tipY)
                    lineTo(tipX - 4.5.dp.toPx(), tipY - 3.dp.toPx())
                    lineTo(tipX - 4.5.dp.toPx(), tipY + 3.dp.toPx())
                    close()
                }
                drawPath(arrow, color = Color.White)
            } else {
                drawArc(
                    color = Color.White,
                    startAngle = -90f,
                    sweepAngle = -280f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
                val tipX = size.width * 0.5f - 2.dp.toPx()
                val tipY = inset
                val arrow = Path().apply {
                    moveTo(tipX, tipY)
                    lineTo(tipX + 4.5.dp.toPx(), tipY - 3.dp.toPx())
                    lineTo(tipX + 4.5.dp.toPx(), tipY + 3.dp.toPx())
                    close()
                }
                drawPath(arrow, color = Color.White)
            }
        }
        Text(
            text = seconds.toString(),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall.tabularNums().copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
