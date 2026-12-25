package com.mediarr.app

import androidx.media3.common.PlaybackException
import com.mediarr.app.core.model.JellyfinMediaStream
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.JellyfinApiClient
import com.mediarr.app.ui.jellyfin.BUFFER_PROGRESS_EPSILON_MS
import com.mediarr.app.ui.jellyfin.BufferingHealth
import com.mediarr.app.ui.jellyfin.BufferingWatchdogState
import com.mediarr.app.ui.jellyfin.DEFAULT_HLS_FALLBACK_BITRATE
import com.mediarr.app.ui.jellyfin.PLAYER_BUFFER_FOR_PLAYBACK_MS
import com.mediarr.app.ui.jellyfin.PLAYER_BUFFER_FOR_REBUFFER_MS
import com.mediarr.app.ui.jellyfin.PLAYER_MAX_AUTO_RETRIES
import com.mediarr.app.ui.jellyfin.PLAYER_MAX_BUFFER_MS
import com.mediarr.app.ui.jellyfin.PLAYER_MIN_BUFFER_MS
import com.mediarr.app.ui.jellyfin.PlayerAudioTrackCandidate
import com.mediarr.app.ui.jellyfin.RecoveryActionType
import com.mediarr.app.ui.jellyfin.SLOW_BUFFER_HINT_MS
import com.mediarr.app.ui.jellyfin.STALL_HARD_DIRECT_MS
import com.mediarr.app.ui.jellyfin.STALL_HARD_HLS_MS
import com.mediarr.app.ui.jellyfin.buildHlsPlaySessionId
import com.mediarr.app.ui.jellyfin.decidePlaybackRecovery
import com.mediarr.app.ui.jellyfin.evaluateBufferingWatchdog
import com.mediarr.app.ui.jellyfin.isTransientNetworkError
import com.mediarr.app.ui.jellyfin.nextLowerBitrate
import com.mediarr.app.ui.jellyfin.pickMatchingAudioCandidate
import com.mediarr.app.ui.jellyfin.pickPreferredSubtitleStream
import com.mediarr.app.ui.jellyfin.resolveEffectiveSidecarSubIndex
import com.mediarr.app.ui.jellyfin.resolveResumePositionMs
import com.mediarr.app.ui.jellyfin.retryBackoffDelayMs
import com.mediarr.app.ui.jellyfin.shouldUseSidecarSubtitle
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class PlayerEdgeCasesTest {

    @Test
    fun bufferConfigurationPreventsRapidLowSpeedRebufferLoops() {
        assertTrue(PLAYER_MIN_BUFFER_MS >= 30_000)
        assertTrue(PLAYER_MAX_BUFFER_MS >= 120_000)
        assertTrue(PLAYER_BUFFER_FOR_PLAYBACK_MS in 1_500..4_000)
        assertTrue(PLAYER_BUFFER_FOR_REBUFFER_MS > PLAYER_BUFFER_FOR_PLAYBACK_MS)
    }

    @Test
    fun classifiesTransientNetworkVsDecoderErrors() {
        assertTrue(isTransientNetworkError(PlaybackException.ERROR_CODE_IO_UNSPECIFIED))
        assertTrue(isTransientNetworkError(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED))
        assertTrue(isTransientNetworkError(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT))
        assertTrue(isTransientNetworkError(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS))
        assertTrue(isTransientNetworkError(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE))
        assertTrue(isTransientNetworkError(PlaybackException.ERROR_CODE_TIMEOUT))
        assertTrue(isTransientNetworkError(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW))

        assertFalse(isTransientNetworkError(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED))
        assertFalse(isTransientNetworkError(PlaybackException.ERROR_CODE_DECODING_FAILED))
        assertFalse(isTransientNetworkError(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED))
        assertFalse(isTransientNetworkError(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND))
    }

    @Test
    fun stepsDownBitrateChainCleanlyDownTo2Mbps() {
        assertEquals(DEFAULT_HLS_FALLBACK_BITRATE, nextLowerBitrate(0))
        assertEquals(DEFAULT_HLS_FALLBACK_BITRATE, nextLowerBitrate(-1))
        assertEquals(8_000_000, nextLowerBitrate(12_000_000))
        assertEquals(4_000_000, nextLowerBitrate(8_000_000))
        assertEquals(2_000_000, nextLowerBitrate(4_000_000))
        assertNull(nextLowerBitrate(2_000_000))
        assertNull(nextLowerBitrate(1_000_000))
    }

    @Test
    fun exponentialRetryBackoffScalesSafely() {
        assertEquals(1_500L, retryBackoffDelayMs(0))
        assertEquals(1_500L, retryBackoffDelayMs(1))
        assertEquals(3_000L, retryBackoffDelayMs(2))
        assertEquals(6_000L, retryBackoffDelayMs(3))
        assertEquals(6_000L, retryBackoffDelayMs(5))
    }

    @Test
    fun preservesLastKnownPositionWhenPlayerResetsToZeroOnError() {
        // Active playback: live position wins
        assertEquals(387_000L, resolveResumePositionMs(387_000L, 380_000L, 60_000L))
        // After PlaybackException puts player in STATE_IDLE with live=0 or TIME_UNSET (-9223372036854775807):
        assertEquals(380_000L, resolveResumePositionMs(0L, 380_000L, 60_000L))
        assertEquals(380_000L, resolveResumePositionMs(Long.MIN_VALUE + 1L, 380_000L, 60_000L))
        // Before playback ever moved: initial resume position wins
        assertEquals(60_000L, resolveResumePositionMs(0L, 0L, 60_000L))
        // Negative values clamped to 0
        assertEquals(0L, resolveResumePositionMs(-10L, -5L, -100L))
    }

    @Test
    fun directPlayRecoveryHandlesTransientNetworkAndCodecErrorsDifferently() {
        // Codec/container error on Direct Play -> immediate HLS fallback without waiting
        val codecErr = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            isOffline = false,
            useTranscode = false,
            currentMaxBitrate = 0,
            consecutiveRetries = 0,
        )
        assertEquals(RecoveryActionType.FALLBACK_HLS, codecErr.action)
        assertTrue(codecErr.nextUseTranscode)
        assertEquals(0L, codecErr.delayMs)
        assertEquals(0, codecErr.nextRetryCount)

        // First transient network hiccup on Direct Play -> quick retry same mode
        val net1 = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            isOffline = false,
            useTranscode = false,
            currentMaxBitrate = 0,
            consecutiveRetries = 0,
        )
        assertEquals(RecoveryActionType.RETRY_SAME, net1.action)
        assertFalse(net1.nextUseTranscode)
        assertEquals(1_500L, net1.delayMs)
        assertEquals(1, net1.nextRetryCount)

        // Second consecutive network failure on Direct Play -> fall back to 4 Mbps HLS
        val net2 = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            isOffline = false,
            useTranscode = false,
            currentMaxBitrate = 0,
            consecutiveRetries = 1,
        )
        assertEquals(RecoveryActionType.FALLBACK_HLS, net2.action)
        assertTrue(net2.nextUseTranscode)
        assertEquals(4_000_000, net2.nextMaxBitrate)
        assertEquals(3_000L, net2.delayMs)
        assertEquals(2, net2.nextRetryCount)

        // Third retry if still on Direct Play
        val net3 = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            isOffline = false,
            useTranscode = false,
            currentMaxBitrate = 0,
            consecutiveRetries = 2,
        )
        assertEquals(RecoveryActionType.RETRY_SAME, net3.action)
        assertEquals(6_000L, net3.delayMs)
        assertEquals(3, net3.nextRetryCount)

        // Exhausted retries -> fail with Retry/Lower Quality UI
        val exhausted = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            isOffline = false,
            useTranscode = false,
            currentMaxBitrate = 0,
            consecutiveRetries = PLAYER_MAX_AUTO_RETRIES,
        )
        assertEquals(RecoveryActionType.FAIL, exhausted.action)
    }

    @Test
    fun hlsRecoveryStepsDownBitrateOnLowSpeedAndFailsOfflineCleanly() {
        // Offline playback error never switches to HLS
        val offlineErr = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            isOffline = true,
            useTranscode = false,
            currentMaxBitrate = 0,
            consecutiveRetries = 0,
        )
        assertEquals(RecoveryActionType.FAIL, offlineErr.action)
        assertFalse(offlineErr.nextUseTranscode)

        // HLS transient error #1: retry same bitrate
        val hls1 = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            isOffline = false,
            useTranscode = true,
            currentMaxBitrate = 8_000_000,
            consecutiveRetries = 0,
        )
        assertEquals(RecoveryActionType.RETRY_SAME, hls1.action)
        assertEquals(8_000_000, hls1.nextMaxBitrate)
        assertEquals(1, hls1.nextRetryCount)

        // HLS transient error #2: step down 8 Mbps -> 4 Mbps automatically!
        val hls2 = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            isOffline = false,
            useTranscode = true,
            currentMaxBitrate = 8_000_000,
            consecutiveRetries = 1,
        )
        assertEquals(RecoveryActionType.STEP_DOWN_BITRATE, hls2.action)
        assertEquals(4_000_000, hls2.nextMaxBitrate)
        assertEquals(3_000L, hls2.delayMs)
        assertEquals(2, hls2.nextRetryCount)

        // HLS transient error #2 when already at lowest 2 Mbps -> retry same
        val hlsLow2 = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            isOffline = false,
            useTranscode = true,
            currentMaxBitrate = 2_000_000,
            consecutiveRetries = 1,
        )
        assertEquals(RecoveryActionType.RETRY_SAME, hlsLow2.action)
        assertEquals(2_000_000, hlsLow2.nextMaxBitrate)
        assertEquals(2, hlsLow2.nextRetryCount)

        // HLS transient error #3 -> final retry before failing at PLAYER_MAX_AUTO_RETRIES
        val hls3 = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            isOffline = false,
            useTranscode = true,
            currentMaxBitrate = 4_000_000,
            consecutiveRetries = 2,
        )
        assertEquals(RecoveryActionType.RETRY_SAME, hls3.action)
        assertEquals(3, hls3.nextRetryCount)
        assertEquals(6_000L, hls3.delayMs)

        val hlsExhausted = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            isOffline = false,
            useTranscode = true,
            currentMaxBitrate = 4_000_000,
            consecutiveRetries = PLAYER_MAX_AUTO_RETRIES,
        )
        assertEquals(RecoveryActionType.FAIL, hlsExhausted.action)

        // HLS non-transient error on first try with higher bitrate -> step down once
        val hlsNonTransient = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_DECODING_FAILED,
            isOffline = false,
            useTranscode = true,
            currentMaxBitrate = 12_000_000,
            consecutiveRetries = 0,
        )
        assertEquals(RecoveryActionType.STEP_DOWN_BITRATE, hlsNonTransient.action)
        assertEquals(8_000_000, hlsNonTransient.nextMaxBitrate)
        assertEquals(500L, hlsNonTransient.delayMs)

        // HLS non-transient error at lowest bitrate -> FAIL
        val hlsFail = decidePlaybackRecovery(
            errorCode = PlaybackException.ERROR_CODE_DECODING_FAILED,
            isOffline = false,
            useTranscode = true,
            currentMaxBitrate = 2_000_000,
            consecutiveRetries = 0,
        )
        assertEquals(RecoveryActionType.FAIL, hlsFail.action)
    }

    @Test
    fun bufferingWatchdogDistinguishesSlowInternetFromTrueHardStall() {
        // Simulate low internet speed where bufferedPosition IS advancing steadily every 2s
        var state = BufferingWatchdogState()
        val t0 = 10_000L

        val s1 = evaluateBufferingWatchdog(
            prev = state,
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = 120_000L,
            bufferedPositionMs = 120_500L,
            nowMs = t0,
            useTranscode = false,
            currentMaxBitrate = 0,
        )
        assertEquals(BufferingHealth.HEALTHY, s1.health)
        state = s1.nextState

        // 4s later: bufferedPosition grew by 1.5s -> healthy, still buffering slowly
        val s2 = evaluateBufferingWatchdog(
            prev = state,
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = 120_000L,
            bufferedPositionMs = 122_000L,
            nowMs = t0 + 4_000L,
            useTranscode = false,
            currentMaxBitrate = 0,
        )
        assertEquals(BufferingHealth.HEALTHY, s2.health)
        state = s2.nextState

        // 8s later: still slowly downloading (bufferedPosition grew again) -> SLOW_CONNECTION hint, NOT hard stall!
        val s3 = evaluateBufferingWatchdog(
            prev = state,
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = 120_000L,
            bufferedPositionMs = 123_500L,
            nowMs = t0 + SLOW_BUFFER_HINT_MS,
            useTranscode = false,
            currentMaxBitrate = 0,
        )
        assertEquals(BufferingHealth.SLOW_CONNECTION, s3.health)
        assertEquals(4_000_000, s3.suggestedBitrate)
        state = s3.nextState

        // 14s total buffering, still steadily progressing -> MUST NOT trigger STALLED_SWITCH_HLS!
        val s4 = evaluateBufferingWatchdog(
            prev = state,
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = 120_000L,
            bufferedPositionMs = 125_000L,
            nowMs = t0 + 14_000L,
            useTranscode = false,
            currentMaxBitrate = 0,
        )
        assertEquals(BufferingHealth.SLOW_CONNECTION, s4.health)

        // When playback resumes -> resets completely to healthy
        val resumed = evaluateBufferingWatchdog(
            prev = s4.nextState,
            isBuffering = false,
            playWhenReady = true,
            currentPositionMs = 121_000L,
            bufferedPositionMs = 130_000L,
            nowMs = t0 + 16_000L,
            useTranscode = false,
            currentMaxBitrate = 0,
        )
        assertEquals(BufferingHealth.HEALTHY, resumed.health)
        assertEquals(0L, resumed.nextState.bufferingSinceMs)
    }

    @Test
    fun bufferingWatchdogDetectsHardDirectPlayStallLikeLoveDeathAndRobots627() {
        val t0 = 1_000L
        val pos627 = 387_000L // 6:27
        val init = evaluateBufferingWatchdog(
            prev = BufferingWatchdogState(),
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = pos627,
            bufferedPositionMs = pos627,
            nowMs = t0,
            useTranscode = false,
            currentMaxBitrate = 0,
        )
        assertEquals(BufferingHealth.HEALTHY, init.health)

        // Exactly at progress epsilon (<= 250ms) does NOT count as progress; 1ms before stall threshold is still SLOW_CONNECTION
        val beforeStall = evaluateBufferingWatchdog(
            prev = init.nextState,
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = pos627,
            bufferedPositionMs = pos627 + BUFFER_PROGRESS_EPSILON_MS,
            nowMs = t0 + STALL_HARD_DIRECT_MS - 1L,
            useTranscode = false,
            currentMaxBitrate = 0,
        )
        assertEquals(BufferingHealth.SLOW_CONNECTION, beforeStall.health)

        // At currentPositionMs == 0 (initial load), hard direct-play mid-stream stall does NOT fire prematurely
        val initialLoadStall = evaluateBufferingWatchdog(
            prev = init.nextState,
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = 0L,
            bufferedPositionMs = pos627,
            nowMs = t0 + STALL_HARD_DIRECT_MS,
            useTranscode = false,
            currentMaxBitrate = 0,
        )
        assertEquals(BufferingHealth.SLOW_CONNECTION, initialLoadStall.health)

        // 12s later, bufferedPosition has NOT budged -> STALLED_SWITCH_HLS at 4 Mbps
        val stalled = evaluateBufferingWatchdog(
            prev = init.nextState,
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = pos627,
            bufferedPositionMs = pos627 + 100L, // within noise epsilon
            nowMs = t0 + STALL_HARD_DIRECT_MS,
            useTranscode = false,
            currentMaxBitrate = 0,
        )
        assertEquals(BufferingHealth.STALLED_SWITCH_HLS, stalled.health)
        assertEquals(DEFAULT_HLS_FALLBACK_BITRATE, stalled.suggestedBitrate)
        assertEquals(0L, stalled.nextState.bufferingSinceMs)
    }

    @Test
    fun bufferingWatchdogHandlesHlsStallStepDownAndLowestBitrateReconnect() {
        val t0 = 5_000L
        val initHls = evaluateBufferingWatchdog(
            prev = BufferingWatchdogState(),
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = 90_000L,
            bufferedPositionMs = 95_000L,
            nowMs = t0,
            useTranscode = true,
            currentMaxBitrate = 8_000_000,
        )
        val stepDown = evaluateBufferingWatchdog(
            prev = initHls.nextState,
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = 90_000L,
            bufferedPositionMs = 95_000L,
            nowMs = t0 + STALL_HARD_HLS_MS,
            useTranscode = true,
            currentMaxBitrate = 8_000_000,
        )
        assertEquals(BufferingHealth.STALLED_STEP_DOWN, stepDown.health)
        assertEquals(4_000_000, stepDown.suggestedBitrate)

        // At lowest bitrate (2 Mbps), a hard socket stall triggers STALLED_RECONNECT
        val initLow = evaluateBufferingWatchdog(
            prev = BufferingWatchdogState(),
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = 90_000L,
            bufferedPositionMs = 95_000L,
            nowMs = t0,
            useTranscode = true,
            currentMaxBitrate = 2_000_000,
        )
        val reconnect = evaluateBufferingWatchdog(
            prev = initLow.nextState,
            isBuffering = true,
            playWhenReady = true,
            currentPositionMs = 90_000L,
            bufferedPositionMs = 95_000L,
            nowMs = t0 + STALL_HARD_HLS_MS,
            useTranscode = true,
            currentMaxBitrate = 2_000_000,
        )
        assertEquals(BufferingHealth.STALLED_RECONNECT, reconnect.health)
        assertNull(reconnect.suggestedBitrate)

        // When paused (playWhenReady = false), watchdog never fires
        val paused = evaluateBufferingWatchdog(
            prev = initLow.nextState,
            isBuffering = true,
            playWhenReady = false,
            currentPositionMs = 90_000L,
            bufferedPositionMs = 95_000L,
            nowMs = t0 + 60_000L,
            useTranscode = true,
            currentMaxBitrate = 2_000_000,
        )
        assertEquals(BufferingHealth.HEALTHY, paused.health)
    }

    @Test
    fun sidecarSubtitleToggleOffKeepsPreviousTrackToAvoidVideoReloadAndHandlesLoadFailures() {
        val ldrBrSub = JellyfinMediaStream(
            index = 22,
            type = "Subtitle",
            language = "por",
            displayTitle = "Brazilian - Portuguese - SUBRIP",
            codec = "subrip",
            isExternal = false,
        )
        val ldrPtSub = JellyfinMediaStream(
            index = 21,
            type = "Subtitle",
            language = "por",
            displayTitle = "Portuguese - SUBRIP",
            codec = "subrip",
            isExternal = false,
        )
        // Love, Death & Robots S01E17: 177 MB MKV -> Brazilian Portuguese picked & loaded as sidecar
        assertEquals(22, pickPreferredSubtitleStream(listOf(ldrPtSub, ldrBrSub), "pt-br")?.index)
        assertTrue(shouldUseSidecarSubtitle(ldrBrSub, useTranscode = false, mediaSizeBytes = 177_265_113L))
        val initialSidecar = resolveEffectiveSidecarSubIndex(
            isOffline = false,
            selectedSubStream = ldrBrSub,
            useTranscode = false,
            mediaSizeBytes = 177_265_113L,
            forceSidecarSubIndex = null,
            failedSidecarSubIndices = emptySet(),
            previousSidecarSubIndex = null,
        )
        assertEquals(22, initialSidecar)

        // Turning subtitles OFF keeps previous sidecar attached (no video reload!)
        val afterToggleOff = resolveEffectiveSidecarSubIndex(
            isOffline = false,
            selectedSubStream = null,
            useTranscode = false,
            mediaSizeBytes = 177_265_113L,
            forceSidecarSubIndex = null,
            failedSidecarSubIndices = emptySet(),
            previousSidecarSubIndex = 22,
        )
        assertEquals(22, afterToggleOff)

        // Starting with subtitles OFF never attaches a sidecar
        assertNull(
            resolveEffectiveSidecarSubIndex(
                isOffline = false,
                selectedSubStream = null,
                useTranscode = false,
                mediaSizeBytes = 177_265_113L,
                forceSidecarSubIndex = null,
                failedSidecarSubIndices = emptySet(),
                previousSidecarSubIndex = null,
            ),
        )

        // If sidecar VTT load failed for track 22 -> falls back to native embedded (null sidecar)
        assertNull(
            resolveEffectiveSidecarSubIndex(
                isOffline = false,
                selectedSubStream = ldrBrSub,
                useTranscode = false,
                mediaSizeBytes = 177_265_113L,
                forceSidecarSubIndex = 22,
                failedSidecarSubIndices = setOf(22),
                previousSidecarSubIndex = 22,
            ),
        )

        // Force-sidecar override works on large > 1.5 GB embedded MKV when ExoPlayer lacks embedded text group
        assertEquals(
            22,
            resolveEffectiveSidecarSubIndex(
                isOffline = false,
                selectedSubStream = ldrBrSub,
                useTranscode = false,
                mediaSizeBytes = 8_000_000_000L,
                forceSidecarSubIndex = 22,
                failedSidecarSubIndices = emptySet(),
                previousSidecarSubIndex = null,
            ),
        )
        assertNull(
            resolveEffectiveSidecarSubIndex(
                isOffline = false,
                selectedSubStream = ldrBrSub,
                useTranscode = false,
                mediaSizeBytes = 8_000_000_000L,
                forceSidecarSubIndex = 99,
                failedSidecarSubIndices = emptySet(),
                previousSidecarSubIndex = null,
            ),
        )

        // Offline never uses remote sidecar
        assertNull(
            resolveEffectiveSidecarSubIndex(
                isOffline = true,
                selectedSubStream = ldrBrSub,
                useTranscode = false,
                mediaSizeBytes = 177_265_113L,
                forceSidecarSubIndex = 22,
                failedSidecarSubIndices = emptySet(),
                previousSidecarSubIndex = 22,
            ),
        )
    }

    @Test
    fun throttledAndFlakyServerNetworkResponsesHandledGracefullyByJellyfinApi() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val baseUrl = server.url("").toString().trimEnd('/')
            val cfg = ServiceEndpointConfig(port = 8096, userId = "u1", accessToken = "tok-1")

            // 1. Slow throttled playback info response (simulated low bandwidth) succeeds cleanly
            val playbackJson = """
                {
                  "PlaySessionId": "sess-low-bw",
                  "MediaSources": [
                    {
                      "Id": "src-17",
                      "Size": 177265113,
                      "MediaStreams": [
                        {"Index": 1, "Type": "Audio", "Language": "eng", "IsDefault": true},
                        {"Index": 22, "Type": "Subtitle", "Language": "por", "DisplayTitle": "Brazilian - Portuguese - SUBRIP", "Codec": "subrip", "IsExternal": false}
                      ]
                    }
                  ]
                }
            """.trimIndent()
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(playbackJson)
                    .throttleBody(64, 5, TimeUnit.MILLISECONDS),
            )
            // 2. Playback start registers active Jellyfin session before progress/stopped updates
            server.enqueue(MockResponse().setResponseCode(204))
            // 3. Transient server 503 on progress report returns ApiResult.Error without throwing
            server.enqueue(MockResponse().setResponseCode(503).setBody("Service Unavailable"))
            // 4. Final stopped progress report succeeds
            server.enqueue(MockResponse().setResponseCode(204))

            val client = OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build()
            val api = JellyfinApiClient({ client }, deviceId = "test-dev")

            val pb = api.getPlaybackInfo(baseUrl, cfg, "u1", "ep17")
            assertTrue(pb is ApiResult.Success)
            val data = (pb as ApiResult.Success).data
            assertEquals("sess-low-bw", data.playSessionId)
            assertEquals(177_265_113L, data.mediaSources.first().size)

            val hls4Mbps = api.buildHlsTranscodeUrl(
                baseUrl = baseUrl,
                itemId = "ep17",
                mediaSourceId = "src-17",
                token = "tok-1",
                playSessionId = data.playSessionId,
                audioStreamIndex = 1,
                maxBitrate = 4_000_000,
            )
            assertTrue(hls4Mbps.contains("MaxStreamingBitrate=4000000"))
            assertTrue(hls4Mbps.contains("AudioStreamIndex=1"))

            val startRes = api.reportPlaybackStart(
                baseUrl = baseUrl,
                config = cfg,
                itemId = "ep17",
                mediaSourceId = "src-17",
                positionTicks = 3_720_000_000L,
                playSessionId = data.playSessionId,
            )
            assertTrue(startRes is ApiResult.Success)

            val failedProgress = api.reportPlaybackProgress(
                baseUrl = baseUrl,
                config = cfg,
                itemId = "ep17",
                mediaSourceId = "src-17",
                positionTicks = 3_870_000_000L,
                isPaused = false,
                playSessionId = data.playSessionId,
                stopped = false,
            )
            assertTrue(failedProgress is ApiResult.Error)

            val stoppedRes = api.reportPlaybackProgress(
                baseUrl = baseUrl,
                config = cfg,
                itemId = "ep17",
                mediaSourceId = "src-17",
                positionTicks = 4_500_000_000L,
                isPaused = true,
                playSessionId = data.playSessionId,
                stopped = true,
            )
            assertTrue(stoppedRes is ApiResult.Success)

            // 5. Stop active HLS transcode encoding sends DELETE /Videos/ActiveEncodings
            server.enqueue(MockResponse().setResponseCode(204))
            val stopEncRes = api.stopActiveEncoding(baseUrl, cfg, "sess-low-bw_a6_b4000000_r0")
            assertTrue(stopEncRes is ApiResult.Success)
            assertTrue(api.stopActiveEncoding(baseUrl, cfg, null) is ApiResult.Success)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun hlsPlaySessionIdChangesWhenAudioTrackOrBitrateChanges() {
        val jpnSession = buildHlsPlaySessionId("sess123", "item1", audioStreamIndex = 5, maxBitrate = 8_000_000, reloadNonce = 0)
        val porSession = buildHlsPlaySessionId("sess123", "item1", audioStreamIndex = 6, maxBitrate = 8_000_000, reloadNonce = 0)
        val lowBitrateSession = buildHlsPlaySessionId("sess123", "item1", audioStreamIndex = 6, maxBitrate = 4_000_000, reloadNonce = 0)
        val fallbackPrefix = buildHlsPlaySessionId(null, "item1", audioStreamIndex = null, maxBitrate = 12_000_000, reloadNonce = 1)

        assertTrue(jpnSession != porSession)
        assertTrue(porSession != lowBitrateSession)
        assertEquals("sess123_a5_b8000000_r0", jpnSession)
        assertEquals("sess123_a6_b8000000_r0", porSession)
        assertEquals("item1_aauto_b12000000_r1", fallbackPrefix)
    }

    @Test
    fun picksCorrectDirectPlayAudioCandidateAcrossReorderedMultiChannelAndSingleGroupTracks() {
        val frierenStreams = listOf(
            JellyfinMediaStream(index = 5, type = "Audio", language = "jpn", channels = 2),
            JellyfinMediaStream(index = 6, type = "Audio", language = "por", channels = 2),
        )
        // Reordered container tracks: ExoPlayer exposes por at group 0, jpn at group 1
        val reorderedCandidates = listOf(
            PlayerAudioTrackCandidate(groupIndex = 0, trackIndex = 0, language = "por", label = "Portuguese", channelCount = 2, supported = true),
            PlayerAudioTrackCandidate(groupIndex = 1, trackIndex = 0, language = "jpn", label = "Japanese", channelCount = 2, supported = true),
        )
        assertEquals(1, pickMatchingAudioCandidate(reorderedCandidates, frierenStreams, selectedAudioIndex = 5)?.groupIndex)
        assertEquals(0, pickMatchingAudioCandidate(reorderedCandidates, frierenStreams, selectedAudioIndex = 6)?.groupIndex)

        // Single-group multi-track container with unsupported AC3 6ch track
        val multiStreams = listOf(
            JellyfinMediaStream(index = 3, type = "Audio", language = "rus", channels = 2),
            JellyfinMediaStream(index = 4, type = "Audio", language = "eng", channels = 6),
        )
        val singleGroupCandidates = listOf(
            PlayerAudioTrackCandidate(groupIndex = 0, trackIndex = 0, language = "rus", label = "Russian", channelCount = 2, supported = true),
            PlayerAudioTrackCandidate(groupIndex = 0, trackIndex = 1, language = "eng", label = "English 5.1", channelCount = 6, supported = false),
        )
        val pickedEng = pickMatchingAudioCandidate(singleGroupCandidates, multiStreams, selectedAudioIndex = 4)
        assertEquals(0, pickedEng?.groupIndex)
        assertEquals(1, pickedEng?.trackIndex)
        assertFalse(pickedEng?.supported ?: true)

        // Same-language stereo vs 5.1 differentiation
        val sameLangStreams = listOf(
            JellyfinMediaStream(index = 1, type = "Audio", language = "eng", channels = 2),
            JellyfinMediaStream(index = 2, type = "Audio", language = "eng", channels = 6),
        )
        val sameLangCandidates = listOf(
            PlayerAudioTrackCandidate(groupIndex = 0, trackIndex = 0, language = "eng", label = "5.1", channelCount = 6, supported = true),
            PlayerAudioTrackCandidate(groupIndex = 1, trackIndex = 0, language = "eng", label = "Stereo", channelCount = 2, supported = true),
        )
        assertEquals(1, pickMatchingAudioCandidate(sameLangCandidates, sameLangStreams, selectedAudioIndex = 1)?.groupIndex)
        assertEquals(0, pickMatchingAudioCandidate(sameLangCandidates, sameLangStreams, selectedAudioIndex = 2)?.groupIndex)

        assertNull(pickMatchingAudioCandidate(emptyList(), frierenStreams, selectedAudioIndex = 5))
    }
}
