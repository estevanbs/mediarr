package com.mediarr.app

import com.mediarr.app.core.model.ArrImage
import com.mediarr.app.core.model.BazarrProviderStatus
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyseerrMediaInfo
import com.mediarr.app.core.model.JellyseerrRequest
import com.mediarr.app.core.model.RadarrMovie
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.SonarrSeries
import com.mediarr.app.data.api.ApiJson
import com.mediarr.app.ui.UiStateCache
import com.mediarr.app.ui.jellyfin.PLAYER_BUTTON_FORWARD_MS
import com.mediarr.app.ui.jellyfin.PLAYER_BUTTON_REWIND_MS
import com.mediarr.app.ui.jellyfin.PLAYER_DOUBLE_TAP_SEEK_MS
import com.mediarr.app.ui.jellyfin.computeRelativeSeekTargetMs
import com.mediarr.app.ui.jellyfin.computeVisibleVideoBounds
import com.mediarr.app.ui.jellyfin.resolveInitialBrightness
import com.mediarr.app.ui.jellyfin.shouldShowPlayerStatusBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FixesRegressionTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun sonarrSeriesUsesAuthenticatedApiV3MediaCoverEndpoint() {
        val series = SonarrSeries(
            id = 42,
            title = "Attack on Titan",
            images = listOf(
                ArrImage(
                    coverType = "poster",
                    url = "/MediaCover/42/poster.jpg?lastWrite=123",
                    remoteUrl = "https://artworks.thetvdb.com/banners/posters/123.jpg",
                ),
            ),
        )

        val resolved = series.resolvePosterUrl("http://100.94.220.96:8989/", "secret-key")
        assertEquals(
            "http://100.94.220.96:8989/api/v3/mediacover/42/poster-250.jpg?apikey=secret-key",
            resolved,
        )
    }

    @Test
    fun radarrMovieUsesApiV3MediaCoverAndFallsBackToW342ForLookupResults() {
        val savedMovie = RadarrMovie(
            id = 7,
            title = "Anora",
            images = listOf(
                ArrImage(
                    coverType = "poster",
                    url = "/MediaCover/7/poster.jpg?h=abc",
                    remoteUrl = "https://image.tmdb.org/t/p/original/poster.jpg",
                ),
            ),
        )
        assertEquals(
            "http://100.94.220.96:7878/api/v3/mediacover/7/poster-250.jpg?apikey=rk",
            savedMovie.resolvePosterUrl("http://100.94.220.96:7878", "rk"),
        )

        // Lookup results before adding to Radarr have id=0 and should downscale TMDB original -> w342
        val lookupMovie = savedMovie.copy(id = 0)
        assertEquals(
            "https://image.tmdb.org/t/p/w342/poster.jpg",
            lookupMovie.resolvePosterUrl("http://100.94.220.96:7878", "rk"),
        )

        val noImages = RadarrMovie(id = 9, title = "No Poster", images = emptyList())
        assertNull(noImages.resolvePosterUrl("http://100.94.220.96:7878", "rk"))
    }

    @Test
    fun jellyseerrRequestMapsAllKnownStatusesIncludingFailedAndCompleted() {
        assertEquals("Pending Approval", JellyseerrRequest(status = 1).statusLabel)
        assertEquals("Approved", JellyseerrRequest(status = 2).statusLabel)
        assertEquals("Declined", JellyseerrRequest(status = 3).statusLabel)
        assertEquals("Failed", JellyseerrRequest(status = 4).statusLabel)
        assertEquals("Completed", JellyseerrRequest(status = 5).statusLabel)
        assertEquals("Status 99", JellyseerrRequest(status = 99).statusLabel)
    }

    @Test
    fun jellyseerrMediaInfoMapsAvailabilityStatuses() {
        assertEquals("Not Requested", JellyseerrMediaInfo(status = 1).statusLabel)
        assertEquals("Pending", JellyseerrMediaInfo(status = 2).statusLabel)
        assertEquals("Processing", JellyseerrMediaInfo(status = 3).statusLabel)
        assertEquals("Partial", JellyseerrMediaInfo(status = 4).statusLabel)
        assertEquals("Available", JellyseerrMediaInfo(status = 5).statusLabel)
    }

    @Test
    fun serverConfigPreservesAppLanguageAcrossJsonSerialization() {
        val original = ServerConfig(
            tailscaleHost = "100.94.220.96",
            appLanguage = "pt-BR",
        )
        val encoded = ApiJson.instance.encodeToString(ServerConfig.serializer(), original)
        val decoded = ApiJson.instance.decodeFromString(ServerConfig.serializer(), encoded)
        assertEquals("pt-BR", decoded.appLanguage)
        assertEquals("100.94.220.96", decoded.tailscaleHost)
    }

    @Test
    fun uiStateCachePersistsToDiskAndHydratesOnColdRestart() {
        val cacheFile = tempFolder.newFile("ui_cache_test.json")
        cacheFile.delete()

        val writer = UiStateCache(cacheFile)
        writer.dashboardResumeItems = listOf(JellyfinItem(id = "mov1", name = "Tampopo", type = "Movie"))
        writer.sonarrSeries = listOf(SonarrSeries(id = 1, title = "Severance", year = 2022))
        writer.radarrMovies = listOf(RadarrMovie(id = 2, title = "Anora", year = 2024))
        writer.seerrRequests = listOf(JellyseerrRequest(id = 10, status = 5, type = "movie"))
        writer.persistNow()

        val coldStartCache = UiStateCache(cacheFile)
        assertEquals(listOf("Tampopo"), coldStartCache.dashboardResumeItems.map { it.name })
        assertEquals(listOf("Severance"), coldStartCache.sonarrSeries?.map { it.title })
        assertEquals(listOf("Anora"), coldStartCache.radarrMovies?.map { it.title })
        assertEquals(5, coldStartCache.seerrRequests?.single()?.status)
    }

    @Test
    fun uiStateCacheRecoversGracefullyFromCorruptDiskFile() {
        val corruptFile = tempFolder.newFile("corrupt_cache.json")
        corruptFile.writeText("{not valid json")

        val cache = UiStateCache(corruptFile)
        assertTrue(cache.dashboardResumeItems.isEmpty())
        assertNull(cache.sonarrSeries)
        assertNull(cache.radarrMovies)
    }

    @Test
    fun bazarrProviderStatusDetectsHealthyVsThrottled() {
        val healthy = BazarrProviderStatus(name = "legendasnet", status = "Good", retry = "-")
        val throttled = BazarrProviderStatus(
            name = "opensubtitlescom",
            status = "DownloadLimitExceeded",
            retry = "in 6 hours",
        )
        assertTrue(healthy.isGood)
        assertFalse(healthy.hasRetryWindow)
        assertFalse(throttled.isGood)
        assertTrue(throttled.hasRetryWindow)
    }

    @Test
    fun playerStatusBarVisibilityTracksControlsAndLockState() {
        assertTrue(shouldShowPlayerStatusBar(controlsVisible = true, isScreenLocked = false))
        assertFalse(shouldShowPlayerStatusBar(controlsVisible = false, isScreenLocked = false))
        assertFalse(shouldShowPlayerStatusBar(controlsVisible = true, isScreenLocked = true))
        assertFalse(shouldShowPlayerStatusBar(controlsVisible = false, isScreenLocked = true))
    }

    @Test
    fun playerRelativeSeekAndBrightnessHelpersBehaveCorrectly() {
        assertEquals(10_000L, PLAYER_DOUBLE_TAP_SEEK_MS)
        assertEquals(-5_000L, PLAYER_BUTTON_REWIND_MS)
        assertEquals(15_000L, PLAYER_BUTTON_FORWARD_MS)

        assertEquals(25_000L, computeRelativeSeekTargetMs(10_000L, 15_000L, 60_000L))
        assertEquals(0L, computeRelativeSeekTargetMs(3_000L, -5_000L, 60_000L))
        assertEquals(60_000L, computeRelativeSeekTargetMs(55_000L, 15_000L, 60_000L))
        // When duration is unknown (0 or C.TIME_UNSET), forward seek must not clamp to 0
        assertEquals(20_000L, computeRelativeSeekTargetMs(10_000L, 10_000L, 0L))
        assertEquals(0L, computeRelativeSeekTargetMs(2_000L, -10_000L, 0L))

        assertEquals(0.75f, resolveInitialBrightness(windowBrightness = 0.75f, systemBrightness255 = 50), 0.001f)
        assertEquals(128f / 255f, resolveInitialBrightness(windowBrightness = -1f, systemBrightness255 = 128), 0.001f)
        assertEquals(0.05f, resolveInitialBrightness(windowBrightness = -1f, systemBrightness255 = 0), 0.001f)

        // Visible video bounds for subtitles:
        // Landscape 20:9 phone with 16:9 video in Fit mode -> constrained to exact 16:9 width (inside pillarbox)
        val (fitLandW, fitLandH) = computeVisibleVideoBounds(800f, 360f, 16f / 9f, aspectModeIndex = 0)
        assertEquals(640f, fitLandW, 0.1f)
        assertEquals(360f, fitLandH, 0.1f)

        // Portrait phone with 16:9 video in Fit mode -> constrained to exact 16:9 height (inside letterbox)
        val (fitPortW, fitPortH) = computeVisibleVideoBounds(360f, 800f, 16f / 9f, aspectModeIndex = 0)
        assertEquals(360f, fitPortW, 0.1f)
        assertEquals(202.5f, fitPortH, 0.1f)

        // Zoom (1) and Fill (2) -> fill full screen viewport without clipping subtitles off-screen
        assertEquals(800f to 360f, computeVisibleVideoBounds(800f, 360f, 16f / 9f, aspectModeIndex = 1))
        assertEquals(800f to 360f, computeVisibleVideoBounds(800f, 360f, 16f / 9f, aspectModeIndex = 2))
    }
}
