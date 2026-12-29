package com.mediarr.app.ui.jellyfin

import android.content.pm.ActivityInfo
import androidx.media3.common.PlaybackException
import com.mediarr.app.core.model.JellyfinMediaStream

const val PLAYER_MIN_BUFFER_MS = 30_000
const val PLAYER_MAX_BUFFER_MS = 120_000
const val PLAYER_BUFFER_FOR_PLAYBACK_MS = 2_500
const val PLAYER_BUFFER_FOR_REBUFFER_MS = 5_000

const val PLAYER_MAX_AUTO_RETRIES = 3
const val PLAYER_DOUBLE_TAP_SEEK_MS = 10_000L
const val PLAYER_BUTTON_REWIND_MS = -5_000L
const val PLAYER_BUTTON_FORWARD_MS = 15_000L
const val STALL_HARD_DIRECT_MS = 12_000L
const val STALL_HARD_HLS_MS = 16_000L
const val SLOW_BUFFER_HINT_MS = 8_000L
const val BUFFER_PROGRESS_EPSILON_MS = 250L
const val DEFAULT_HLS_FALLBACK_BITRATE = 4_000_000
const val DEFAULT_HLS_MAX_BITRATE = 12_000_000

enum class RecoveryActionType {
    RETRY_SAME,
    FALLBACK_HLS,
    STEP_DOWN_BITRATE,
    FAIL,
}

data class PlaybackRecoveryDecision(
    val action: RecoveryActionType,
    val nextUseTranscode: Boolean,
    val nextMaxBitrate: Int,
    val delayMs: Long,
    val nextRetryCount: Int,
)

enum class BufferingHealth {
    HEALTHY,
    SLOW_CONNECTION,
    STALLED_SWITCH_HLS,
    STALLED_STEP_DOWN,
    STALLED_RECONNECT,
}

data class BufferingWatchdogState(
    val bufferingSinceMs: Long = 0L,
    val lastBufferProgressAtMs: Long = 0L,
    val lastBufferedPositionMs: Long = -1L,
)

data class BufferingWatchdogStep(
    val nextState: BufferingWatchdogState,
    val health: BufferingHealth,
    val suggestedBitrate: Int? = null,
)

fun isTransientNetworkError(errorCode: Int): Boolean = when (errorCode) {
    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
    PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
    PlaybackException.ERROR_CODE_TIMEOUT,
    PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW,
    -> true
    else -> false
}

fun nextLowerBitrate(currentMaxBitrate: Int): Int? = when {
    currentMaxBitrate <= 0 -> DEFAULT_HLS_FALLBACK_BITRATE
    currentMaxBitrate > 8_000_000 -> 8_000_000
    currentMaxBitrate > 4_000_000 -> 4_000_000
    currentMaxBitrate > 2_000_000 -> 2_000_000
    else -> null
}

fun retryBackoffDelayMs(attempt: Int): Long = when {
    attempt <= 1 -> 1_500L
    attempt == 2 -> 3_000L
    else -> 6_000L
}

fun resolveResumePositionMs(
    livePositionMs: Long,
    lastKnownPositionMs: Long,
    initialPositionMs: Long,
): Long = when {
    livePositionMs > 0L -> livePositionMs
    lastKnownPositionMs > 0L -> lastKnownPositionMs
    else -> initialPositionMs.coerceAtLeast(0L)
}

/**
 * Sanitizes a stored resume timestamp so restarting a finished, played, or near-end (credits)
 * movie or episode always starts cleanly at 0:00 instead of jumping to the end.
 */
fun sanitizeInitialResumePositionMs(
    rawResumeMs: Long,
    runtimeMs: Long,
    isPlayed: Boolean = false,
): Long {
    val clean = rawResumeMs.coerceAtLeast(0L)
    if (clean == 0L) return 0L
    if (runtimeMs > 10_000L) {
        val nearEndMarginMs = maxOf(15_000L, (runtimeMs * 0.05).toLong()).coerceAtMost(120_000L)
        if (clean >= runtimeMs - nearEndMarginMs) return 0L
        if (isPlayed && clean >= (runtimeMs * 0.90).toLong()) return 0L
    } else if (isPlayed) {
        return 0L
    }
    return clean
}

/**
 * Computes a safe [0f..1f] progress bar fraction. Returns 0f whenever [durationMs] is unknown (<= 0)
 * so the scrub bar never jumps to 100% (the end) while a movie is starting or restarting.
 */
fun computePlayerBarFraction(
    positionMs: Long,
    durationMs: Long,
): Float = if (durationMs <= 0L) {
    0f
} else {
    (positionMs.coerceAtLeast(0L).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

fun decidePlaybackRecovery(
    errorCode: Int,
    isOffline: Boolean,
    useTranscode: Boolean,
    currentMaxBitrate: Int,
    consecutiveRetries: Int,
): PlaybackRecoveryDecision {
    if (isOffline) {
        return PlaybackRecoveryDecision(
            action = RecoveryActionType.FAIL,
            nextUseTranscode = false,
            nextMaxBitrate = currentMaxBitrate,
            delayMs = 0L,
            nextRetryCount = consecutiveRetries,
        )
    }

    val transient = isTransientNetworkError(errorCode)
    if (!useTranscode) {
        if (!transient) {
            return PlaybackRecoveryDecision(
                action = RecoveryActionType.FALLBACK_HLS,
                nextUseTranscode = true,
                nextMaxBitrate = currentMaxBitrate,
                delayMs = 0L,
                nextRetryCount = 0,
            )
        }
        return when {
            consecutiveRetries == 0 -> PlaybackRecoveryDecision(
                action = RecoveryActionType.RETRY_SAME,
                nextUseTranscode = false,
                nextMaxBitrate = currentMaxBitrate,
                delayMs = retryBackoffDelayMs(1),
                nextRetryCount = 1,
            )
            consecutiveRetries == 1 -> PlaybackRecoveryDecision(
                action = RecoveryActionType.FALLBACK_HLS,
                nextUseTranscode = true,
                nextMaxBitrate = nextLowerBitrate(currentMaxBitrate) ?: DEFAULT_HLS_FALLBACK_BITRATE,
                delayMs = retryBackoffDelayMs(2),
                nextRetryCount = 2,
            )
            consecutiveRetries < PLAYER_MAX_AUTO_RETRIES -> PlaybackRecoveryDecision(
                action = RecoveryActionType.RETRY_SAME,
                nextUseTranscode = false,
                nextMaxBitrate = currentMaxBitrate,
                delayMs = retryBackoffDelayMs(consecutiveRetries + 1),
                nextRetryCount = consecutiveRetries + 1,
            )
            else -> PlaybackRecoveryDecision(
                action = RecoveryActionType.FAIL,
                nextUseTranscode = false,
                nextMaxBitrate = currentMaxBitrate,
                delayMs = 0L,
                nextRetryCount = consecutiveRetries,
            )
        }
    }

    // Already in HLS transcode mode
    if (transient && consecutiveRetries < PLAYER_MAX_AUTO_RETRIES) {
        val lower = nextLowerBitrate(currentMaxBitrate)
        if (consecutiveRetries == 1 && lower != null) {
            return PlaybackRecoveryDecision(
                action = RecoveryActionType.STEP_DOWN_BITRATE,
                nextUseTranscode = true,
                nextMaxBitrate = lower,
                delayMs = retryBackoffDelayMs(2),
                nextRetryCount = 2,
            )
        }
        return PlaybackRecoveryDecision(
            action = RecoveryActionType.RETRY_SAME,
            nextUseTranscode = true,
            nextMaxBitrate = currentMaxBitrate,
            delayMs = retryBackoffDelayMs(consecutiveRetries + 1),
            nextRetryCount = consecutiveRetries + 1,
        )
    }

    if (!transient && consecutiveRetries == 0) {
        val lower = nextLowerBitrate(currentMaxBitrate)
        if (lower != null) {
            return PlaybackRecoveryDecision(
                action = RecoveryActionType.STEP_DOWN_BITRATE,
                nextUseTranscode = true,
                nextMaxBitrate = lower,
                delayMs = 500L,
                nextRetryCount = 1,
            )
        }
    }

    return PlaybackRecoveryDecision(
        action = RecoveryActionType.FAIL,
        nextUseTranscode = true,
        nextMaxBitrate = currentMaxBitrate,
        delayMs = 0L,
        nextRetryCount = consecutiveRetries,
    )
}

@Suppress("LongParameterList")
fun evaluateBufferingWatchdog(
    prev: BufferingWatchdogState,
    isBuffering: Boolean,
    playWhenReady: Boolean,
    currentPositionMs: Long,
    bufferedPositionMs: Long,
    nowMs: Long,
    useTranscode: Boolean,
    currentMaxBitrate: Int,
): BufferingWatchdogStep {
    if (!isBuffering || !playWhenReady) {
        return BufferingWatchdogStep(
            nextState = BufferingWatchdogState(),
            health = BufferingHealth.HEALTHY,
        )
    }

    val safeBuffered = bufferedPositionMs.coerceAtLeast(0L)
    if (prev.bufferingSinceMs <= 0L) {
        return BufferingWatchdogStep(
            nextState = BufferingWatchdogState(
                bufferingSinceMs = nowMs,
                lastBufferProgressAtMs = nowMs,
                lastBufferedPositionMs = safeBuffered,
            ),
            health = BufferingHealth.HEALTHY,
        )
    }

    val progressed = safeBuffered > prev.lastBufferedPositionMs + BUFFER_PROGRESS_EPSILON_MS
    val updatedState = if (progressed) {
        prev.copy(
            lastBufferProgressAtMs = nowMs,
            lastBufferedPositionMs = safeBuffered,
        )
    } else {
        prev
    }

    val totalBufferingMs = (nowMs - updatedState.bufferingSinceMs).coerceAtLeast(0L)
    val noProgressMs = (nowMs - updatedState.lastBufferProgressAtMs).coerceAtLeast(0L)

    if (!progressed) {
        if (!useTranscode && currentPositionMs > 0L && noProgressMs >= STALL_HARD_DIRECT_MS) {
            val targetBitrate = if (currentMaxBitrate > 0) currentMaxBitrate else DEFAULT_HLS_FALLBACK_BITRATE
            return BufferingWatchdogStep(
                nextState = BufferingWatchdogState(),
                health = BufferingHealth.STALLED_SWITCH_HLS,
                suggestedBitrate = targetBitrate,
            )
        }
        if (useTranscode && noProgressMs >= STALL_HARD_HLS_MS) {
            val lower = nextLowerBitrate(currentMaxBitrate)
            return if (lower != null) {
                BufferingWatchdogStep(
                    nextState = BufferingWatchdogState(),
                    health = BufferingHealth.STALLED_STEP_DOWN,
                    suggestedBitrate = lower,
                )
            } else {
                BufferingWatchdogStep(
                    nextState = BufferingWatchdogState(),
                    health = BufferingHealth.STALLED_RECONNECT,
                    suggestedBitrate = null,
                )
            }
        }
    }

    return if (totalBufferingMs >= SLOW_BUFFER_HINT_MS) {
        BufferingWatchdogStep(
            nextState = updatedState,
            health = BufferingHealth.SLOW_CONNECTION,
            suggestedBitrate = nextLowerBitrate(currentMaxBitrate),
        )
    } else {
        BufferingWatchdogStep(
            nextState = updatedState,
            health = BufferingHealth.HEALTHY,
        )
    }
}

@Suppress("LongParameterList")
fun resolveEffectiveSidecarSubIndex(
    isOffline: Boolean,
    selectedSubStream: JellyfinMediaStream?,
    useTranscode: Boolean,
    mediaSizeBytes: Long?,
    forceSidecarSubIndex: Int?,
    failedSidecarSubIndices: Set<Int>,
    previousSidecarSubIndex: Int?,
): Int? {
    if (isOffline) return null
    if (selectedSubStream == null) {
        return previousSidecarSubIndex?.takeIf { it !in failedSidecarSubIndices }
    }
    if (selectedSubStream.index in failedSidecarSubIndices) return null
    if (forceSidecarSubIndex == selectedSubStream.index) return selectedSubStream.index
    return if (shouldUseSidecarSubtitle(selectedSubStream, useTranscode, mediaSizeBytes)) {
        selectedSubStream.index
    } else {
        null
    }
}

data class PlayerAudioTrackCandidate(
    val groupIndex: Int,
    val trackIndex: Int,
    val language: String?,
    val label: String?,
    val channelCount: Int,
    val supported: Boolean,
)

/**
 * Generates a unique PlaySessionId per (audioTrack, bitrate, reload) combination so Jellyfin never
 * serves cached HLS transcode segments from a previously selected audio stream or bitrate.
 */
fun buildHlsPlaySessionId(
    baseSessionId: String?,
    itemId: String,
    audioStreamIndex: Int?,
    maxBitrate: Int,
    reloadNonce: Int,
): String {
    val prefix = baseSessionId?.takeIf { it.isNotBlank() } ?: itemId
    val audioPart = audioStreamIndex?.toString() ?: "auto"
    return "${prefix}_a${audioPart}_b${maxBitrate}_r$reloadNonce"
}

/**
 * Matches a Jellyfin audio stream selection against ExoPlayer's extracted audio track candidates.
 * Prevents picking a wrong-language track when container track order differs from Jellyfin's list,
 * and handles both multi-group and single-group multi-track containers.
 */
fun pickMatchingAudioCandidate(
    candidates: List<PlayerAudioTrackCandidate>,
    audioStreams: List<JellyfinMediaStream>,
    selectedAudioIndex: Int,
): PlayerAudioTrackCandidate? {
    if (candidates.isEmpty()) return null
    val ordinal = audioStreams.indexOfFirst { it.index == selectedAudioIndex }
    val wanted = audioStreams.getOrNull(ordinal) ?: return candidates.firstOrNull()
    val wantedLang = normalizeLanguageCode(wanted.language)
    val wantedChannels = wanted.channels ?: 0

    // 1. If ordinal candidate exists and matches the wanted language (or language is unspecified), trust exact ordinal
    val ordinalCandidate = candidates.getOrNull(ordinal)
    if (ordinalCandidate != null) {
        val candLang = normalizeLanguageCode(ordinalCandidate.language)
        val langConsistent = wantedLang.isEmpty() ||
            candLang.isEmpty() ||
            matchesLanguagePreference(candLang, wantedLang)
        val channelsConsistent = wantedChannels <= 0 ||
            ordinalCandidate.channelCount <= 0 ||
            ordinalCandidate.channelCount == wantedChannels
        if (langConsistent && channelsConsistent) {
            return ordinalCandidate
        }
    }

    // 2. Prefer exact language + channel count match (handles reordered MKV audio tracks)
    if (wantedLang.isNotEmpty()) {
        val exactLangAndCh = candidates.firstOrNull { c ->
            normalizeLanguageCode(c.language) == wantedLang &&
                wantedChannels > 0 &&
                c.channelCount == wantedChannels
        }
        if (exactLangAndCh != null) return exactLangAndCh

        val baseLangAndCh = candidates.firstOrNull { c ->
            matchesLanguagePreference(c.language, wantedLang) &&
                wantedChannels > 0 &&
                c.channelCount == wantedChannels
        }
        if (baseLangAndCh != null) return baseLangAndCh

        val exactLang = candidates.firstOrNull { normalizeLanguageCode(it.language) == wantedLang }
        if (exactLang != null) return exactLang

        val baseLang = candidates.firstOrNull { matchesLanguagePreference(it.language, wantedLang) }
        if (baseLang != null) return baseLang
    }

    // 3. Fallback to ordinal if in bounds, otherwise first available
    return ordinalCandidate ?: candidates.firstOrNull()
}

/**
 * Android system bars (top status bar and bottom navigation bar) should be visible whenever
 * the player transport HUD (play/pause/seek icons) is on screen, and hidden during
 * unobstructed playback or lock mode.
 */
fun shouldShowPlayerStatusBar(
    controlsVisible: Boolean,
    isScreenLocked: Boolean,
): Boolean = controlsVisible && !isScreenLocked

/**
 * Computes the target Android [ActivityInfo] screen orientation when the user taps the player's
 * rotate button, toggling cleanly from either orientation:
 * - Landscape -> Portrait ([ActivityInfo.SCREEN_ORIENTATION_PORTRAIT])
 * - Portrait -> Sensor Landscape ([ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE])
 */
fun nextPlayerOrientation(isCurrentlyLandscape: Boolean): Int =
    if (isCurrentlyLandscape) {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

/**
 * Only reset Activity orientation / system chrome when truly leaving the player,
 * NOT when replacing the current player route with the next episode (which would
 * snap a landscape playback session back to portrait).
 */
fun shouldResetOrientationOnPlayerDispose(isTransitioningToNextEpisode: Boolean): Boolean =
    !isTransitioningToNextEpisode

/**
 * Computes a safe relative seek target, clamping to [0, durationMs] when duration is known,
 * or >= 0 when duration has not yet been reported.
 */
fun computeRelativeSeekTargetMs(
    currentPositionMs: Long,
    deltaMs: Long,
    durationMs: Long,
): Long {
    val raw = currentPositionMs.coerceAtLeast(0L) + deltaMs
    return if (durationMs > 0L) raw.coerceIn(0L, durationMs) else raw.coerceAtLeast(0L)
}

/**
 * Resolves the starting normalized brightness [0.05..1.0] for the player's vertical brightness gesture.
 * Uses the window override when set; otherwise reads the device's current system brightness (0..255).
 */
fun resolveInitialBrightness(
    windowBrightness: Float,
    systemBrightness255: Int,
): Float = if (windowBrightness >= 0f) {
    windowBrightness.coerceIn(0.05f, 1.0f)
} else {
    (systemBrightness255.coerceIn(0, 255) / 255f).coerceIn(0.05f, 1.0f)
}

/**
 * Computes the visible video rectangle (width, height) clamped to the screen viewport
 * so subtitles never spill into pillarbox/letterbox bars in Fit mode and never clip off-screen in Zoom/Fill.
 */
fun computeVisibleVideoBounds(
    containerWidth: Float,
    containerHeight: Float,
    videoAspectRatio: Float,
    aspectModeIndex: Int,
): Pair<Float, Float> {
    if (containerWidth <= 0f || containerHeight <= 0f) return 0f to 0f
    // Zoom (1) and Fill (2) cover the entire visible viewport
    if (aspectModeIndex != 0 || videoAspectRatio <= 0f) {
        return containerWidth to containerHeight
    }
    val containerRatio = containerWidth / containerHeight
    return if (containerRatio > videoAspectRatio) {
        val visibleW = (containerHeight * videoAspectRatio).coerceAtMost(containerWidth)
        visibleW to containerHeight
    } else {
        val visibleH = (containerWidth / videoAspectRatio).coerceAtMost(containerHeight)
        containerWidth to visibleH
    }
}
