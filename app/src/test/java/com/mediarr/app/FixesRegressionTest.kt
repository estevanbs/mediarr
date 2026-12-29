package com.mediarr.app

import com.mediarr.app.core.model.ArrImage
import com.mediarr.app.core.model.BazarrProviderStatus
import android.content.pm.ActivityInfo
import com.mediarr.app.core.model.JellyfinChapter
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyfinMediaSegment
import com.mediarr.app.core.model.JellyseerrMediaInfo
import com.mediarr.app.core.model.JellyseerrRequest
import com.mediarr.app.core.model.LingarrMovie
import com.mediarr.app.core.model.ProwlarrIndexer
import com.mediarr.app.core.model.ProwlarrSearchResult
import com.mediarr.app.core.model.RadarrMovie
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.SonarrSeries
import com.mediarr.app.core.model.SonarrSeriesStatistics
import com.mediarr.app.data.api.ApiJson
import com.mediarr.app.data.offline.OfflineDownloadStatus
import com.mediarr.app.data.offline.OfflineMediaEntry
import com.mediarr.app.data.offline.buildOfflineNotificationContent
import com.mediarr.app.data.preferences.GitHubStarPromptState
import com.mediarr.app.data.preferences.STAR_PROMPT_MIN_DAYS_MS
import com.mediarr.app.data.preferences.STAR_PROMPT_MIN_LAUNCHES
import com.mediarr.app.data.preferences.shouldShowGitHubStarPrompt
import com.mediarr.app.ui.UiStateCache
import com.mediarr.app.ui.adaptiveCardColumns
import com.mediarr.app.ui.adaptivePosterColumns
import com.mediarr.app.ui.adaptiveStackColumns
import com.mediarr.app.ui.arr.ArrSortOption
import com.mediarr.app.ui.arr.sortLingarrMovies
import com.mediarr.app.ui.arr.sortProwlarrIndexers
import com.mediarr.app.ui.arr.sortProwlarrResults
import com.mediarr.app.ui.arr.sortRadarrMovies
import com.mediarr.app.ui.arr.sortSonarrSeries
import com.mediarr.app.ui.dashboard.shouldShowHomeOfflineShelf
import com.mediarr.app.ui.jellyfin.PLAYER_BUTTON_FORWARD_MS
import com.mediarr.app.ui.jellyfin.PLAYER_BUTTON_REWIND_MS
import com.mediarr.app.ui.jellyfin.PLAYER_DOUBLE_TAP_SEEK_MS
import com.mediarr.app.ui.jellyfin.activeMediaSegment
import com.mediarr.app.ui.jellyfin.classifyChapterSegmentType
import com.mediarr.app.ui.jellyfin.computeRelativeSeekTargetMs
import com.mediarr.app.ui.jellyfin.computeVisibleVideoBounds
import com.mediarr.app.ui.jellyfin.deriveSegmentsFromChapters
import com.mediarr.app.ui.jellyfin.mergeMediaSegments
import com.mediarr.app.ui.jellyfin.resolveInitialBrightness
import com.mediarr.app.ui.jellyfin.shouldShowEndingNextEpisodePrompt
import com.mediarr.app.ui.jellyfin.computePlayerBarFraction
import com.mediarr.app.ui.jellyfin.localizedLibraryLabelRes
import com.mediarr.app.ui.jellyfin.nextPlayerOrientation
import com.mediarr.app.ui.jellyfin.shouldResetOrientationOnPlayerDispose
import com.mediarr.app.ui.jellyfin.sanitizeInitialResumePositionMs
import com.mediarr.app.ui.jellyfin.shouldShowPlayerStatusBar
import com.mediarr.app.ui.shouldUseNavigationRail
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
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            nextPlayerOrientation(isCurrentlyLandscape = false),
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            nextPlayerOrientation(isCurrentlyLandscape = true),
        )
        assertTrue(shouldResetOrientationOnPlayerDispose(isTransitioningToNextEpisode = false))
        assertFalse(shouldResetOrientationOnPlayerDispose(isTransitioningToNextEpisode = true))
    }

    @Test
    fun gitHubStarPromptRequiresLaunchesDaysServiceAndCoreActionAndHidesForeverOnceDismissed() {
        val firstSeen = 1_000_000_000L
        val after3Days = firstSeen + STAR_PROMPT_MIN_DAYS_MS
        val eligible = GitHubStarPromptState(
            launchCount = STAR_PROMPT_MIN_LAUNCHES,
            firstSeenAtMs = firstSeen,
            completedCoreAction = true,
            dismissedOrStarred = false,
        )
        assertTrue(
            shouldShowGitHubStarPrompt(
                state = eligible,
                nowMs = after3Days,
                hasConfiguredService = true,
            ),
        )
        assertTrue(
            shouldShowGitHubStarPrompt(
                state = eligible.copy(completedCoreAction = false),
                nowMs = after3Days,
                hasConfiguredService = true,
                hasOfflineDownload = true,
            ),
        )
        assertFalse(
            shouldShowGitHubStarPrompt(
                state = eligible.copy(launchCount = STAR_PROMPT_MIN_LAUNCHES - 1),
                nowMs = after3Days,
                hasConfiguredService = true,
            ),
        )
        assertFalse(
            shouldShowGitHubStarPrompt(
                state = eligible,
                nowMs = after3Days - 1L,
                hasConfiguredService = true,
            ),
        )
        assertFalse(
            shouldShowGitHubStarPrompt(
                state = eligible,
                nowMs = after3Days,
                hasConfiguredService = false,
            ),
        )
        assertFalse(
            shouldShowGitHubStarPrompt(
                state = eligible.copy(completedCoreAction = false),
                nowMs = after3Days,
                hasConfiguredService = true,
                hasOfflineDownload = false,
            ),
        )
        assertFalse(
            shouldShowGitHubStarPrompt(
                state = eligible.copy(dismissedOrStarred = true),
                nowMs = after3Days + STAR_PROMPT_MIN_DAYS_MS,
                hasConfiguredService = true,
                hasOfflineDownload = true,
            ),
        )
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

    @Test
    fun chapterDerivationAndEndingNextEpisodePromptWorkForAnimeAndTv() {
        // Word-boundary safety: avoid false positives like "Operation" or "Red"
        assertEquals("Intro", classifyChapterSegmentType("Opening"))
        assertEquals("Intro", classifyChapterSegmentType("OP 1"))
        assertEquals("Intro", classifyChapterSegmentType("Title Sequence"))
        assertEquals("Intro", classifyChapterSegmentType("Abertura"))
        assertEquals("Outro", classifyChapterSegmentType("Ending"))
        assertEquals("Outro", classifyChapterSegmentType("ED"))
        assertEquals("Outro", classifyChapterSegmentType("End Credits"))
        assertEquals("Outro", classifyChapterSegmentType("Credits"))
        assertNull(classifyChapterSegmentType("Operation Trost"))
        assertNull(classifyChapterSegmentType("Red Swan"))
        assertNull(classifyChapterSegmentType("Prologue"))
        assertNull(classifyChapterSegmentType("Preview"))

        // Attack on Titan S01E08 real chapter structure
        val aotChapters = listOf(
            JellyfinChapter(startPositionTicks = 0L, name = "Prologue"),
            JellyfinChapter(startPositionTicks = 601_850_000L, name = "Opening"),
            JellyfinChapter(startPositionTicks = 1_522_770_000L, name = "Part A"),
            JellyfinChapter(startPositionTicks = 6_341_340_000L, name = "Part B"),
            JellyfinChapter(startPositionTicks = 13_420_910_000L, name = "Ending"),
            JellyfinChapter(startPositionTicks = 14_321_810_000L, name = "Preview"),
        )
        val runtimeTicks = 14_479_890_000L
        val derived = deriveSegmentsFromChapters(aotChapters, runtimeTicks, itemId = "ep8")
        assertEquals(2, derived.size)
        assertEquals("Intro", derived[0].type)
        assertEquals(60_185L, derived[0].startMs)
        assertEquals(152_277L, derived[0].endMs)
        assertEquals("Outro", derived[1].type)
        assertEquals(1_342_091L, derived[1].startMs)
        assertEquals(1_432_181L, derived[1].endMs)

        // Server MediaSegments take precedence per type while chapters fill missing types
        val serverIntro = JellyfinMediaSegment(
            id = "srv_intro",
            itemId = "ep8",
            type = "Intro",
            startTicks = 610_000_000L,
            endTicks = 1_510_000_000L,
        )
        val merged = mergeMediaSegments(listOf(serverIntro), derived)
        assertEquals(2, merged.size)
        assertEquals("srv_intro", merged[0].id)
        assertEquals("Outro", merged[1].type)

        // Ending Next Episode prompt: active during Ending credits and short Preview tail
        val durMs = runtimeTicks / 10_000L
        val endingSeg = activeMediaSegment(derived, 1_360_000L)
        assertEquals("Outro", endingSeg?.type)
        assertTrue(
            shouldShowEndingNextEpisodePrompt(
                activeSegment = endingSeg,
                segments = derived,
                hasNextEpisode = true,
                positionMs = 1_360_000L,
                durationMs = durMs,
            ),
        )
        // Preview right after Ending (15s remaining) keeps Next Episode available
        assertTrue(
            shouldShowEndingNextEpisodePrompt(
                activeSegment = activeMediaSegment(derived, 1_435_000L),
                segments = derived,
                hasNextEpisode = true,
                positionMs = 1_435_000L,
                durationMs = durMs,
            ),
        )
        // Mid-episode: must NOT show Next Episode
        assertFalse(
            shouldShowEndingNextEpisodePrompt(
                activeSegment = null,
                segments = derived,
                hasNextEpisode = true,
                positionMs = 500_000L,
                durationMs = durMs,
            ),
        )
        // Movie / finale without next episode: must NOT show Next Episode
        assertFalse(
            shouldShowEndingNextEpisodePrompt(
                activeSegment = endingSeg,
                segments = derived,
                hasNextEpisode = false,
                positionMs = 1_360_000L,
                durationMs = durMs,
            ),
        )
        // Smart 30s fallback when show has no Outro segment or chapters
        assertTrue(
            shouldShowEndingNextEpisodePrompt(
                activeSegment = null,
                segments = emptyList(),
                hasNextEpisode = true,
                positionMs = 1_420_000L,
                durationMs = 1_440_000L,
            ),
        )
        assertFalse(
            shouldShowEndingNextEpisodePrompt(
                activeSegment = null,
                segments = emptyList(),
                hasNextEpisode = true,
                positionMs = 1_390_000L,
                durationMs = 1_440_000L,
            ),
        )
    }

    @Test
    fun adaptiveHorizontalLayoutHelpersSelectRailAndGridColumnsCorrectly() {
        // Portrait phone uses bottom bar and portrait column counts
        assertFalse(shouldUseNavigationRail(isLandscape = false, screenWidthDp = 390))
        assertEquals(3, adaptivePosterColumns(screenWidthDp = 390, isLandscape = false))
        assertEquals(1, adaptiveCardColumns(screenWidthDp = 390, isLandscape = false))
        assertEquals(2, adaptiveStackColumns(screenWidthDp = 390, isLandscape = false))

        // Landscape phone switches to left NavigationRail and wider multi-column grids
        assertTrue(shouldUseNavigationRail(isLandscape = true, screenWidthDp = 800))
        assertEquals(5, adaptivePosterColumns(screenWidthDp = 800, isLandscape = true))
        assertEquals(2, adaptiveCardColumns(screenWidthDp = 800, isLandscape = true))
        assertEquals(3, adaptiveStackColumns(screenWidthDp = 800, isLandscape = true))

        // Narrow landscape phone still uses NavigationRail to preserve vertical space
        assertTrue(shouldUseNavigationRail(isLandscape = true, screenWidthDp = 560))
        assertEquals(5, adaptivePosterColumns(screenWidthDp = 560, isLandscape = true))
        assertEquals(2, adaptiveCardColumns(screenWidthDp = 560, isLandscape = true))

        // Wide tablet (portrait or landscape) uses NavigationRail and highest column density
        assertTrue(shouldUseNavigationRail(isLandscape = false, screenWidthDp = 640))
        assertEquals(6, adaptivePosterColumns(screenWidthDp = 960, isLandscape = true))
        assertEquals(3, adaptiveCardColumns(screenWidthDp = 960, isLandscape = true))
        assertEquals(4, adaptiveStackColumns(screenWidthDp = 960, isLandscape = true))
    }

    @Test
    fun offlineDownloadNotificationIncludesEpisodeInfoAndBuildsOfflineDetailItem() {
        val ep10 = OfflineMediaEntry(
            itemId = "aot10",
            title = "Attack on Titan",
            subtitle = "S1E10 • Response: The Struggle for Trost (6)",
            mediaType = "Episode",
            seriesName = "Attack on Titan",
            seriesId = "aot-series",
            seasonNumber = 1,
            episodeNumber = 10,
            runTimeTicks = 14_400_000_000L,
            overview = "Eren wakes inside a half-formed Titan shell surrounded by Garrison soldiers.",
            communityRating = 8.5,
            genres = listOf("Anime", "Action"),
            container = "mkv",
            videoCodec = "hevc",
            videoHeight = 1080,
            audioLanguages = listOf("jpn", "eng"),
            localVideoPath = "/tmp/nonexistent_aot10.mkv",
            totalBytes = 341_742_000L,
            downloadedBytes = 178_268_000L,
            lastPositionMs = 180_000L,
            status = OfflineDownloadStatus.DOWNLOADING,
        )

        val single = buildOfflineNotificationContent(
            active = listOf(ep10),
            fallbackTitle = "Mediarr",
            fallbackContent = "Download",
        )
        assertEquals("Attack on Titan • S1E10", single.title)
        assertTrue(single.content.contains("Response: The Struggle for Trost (6)"))
        assertTrue(single.content.contains("/"))
        // Percentage must only appear once (in subText), never duplicated in content
        assertFalse(single.content.contains("%"))
        assertEquals("52%", single.subText)
        assertFalse(single.indeterminate)

        val ep11 = ep10.copy(
            itemId = "aot11",
            subtitle = "S1E11 • Idol: The Struggle for Trost (7)",
            episodeNumber = 11,
            downloadedBytes = 34_174_200L,
        )
        val batch = buildOfflineNotificationContent(
            active = listOf(ep10, ep11),
            fallbackTitle = "Mediarr",
            fallbackContent = "Download",
        )
        assertEquals("Attack on Titan • S1E10 (+1)", batch.title)
        assertTrue(batch.expandedText?.contains("S1E11") == true)

        // Offline detail reconstruction must work with zero server access
        val detail = ep10.toOfflineJellyfinItem()
        assertEquals("Response: The Struggle for Trost (6)", detail.name)
        assertEquals("Attack on Titan", detail.seriesName)
        assertEquals("aot-series", detail.seriesId)
        assertEquals(1, detail.parentIndexNumber)
        assertEquals(10, detail.indexNumber)
        assertEquals("Episode", detail.type)
        assertEquals(8.5, detail.communityRating ?: 0.0, 0.001)
        assertEquals(1_800_000_000L, detail.userData?.playbackPositionTicks)
        assertTrue(detail.mediaBadges().contains("1080p"))
        assertTrue(detail.mediaBadges().contains("HEVC"))
        assertEquals(341_742_000L, detail.primaryFileSizeBytes)

        // Home offline shelf shows whenever offline OR not connected to Tailscale (and >= 1 download)
        assertTrue(shouldShowHomeOfflineShelf(isTailscaleVpnActive = false, isJellyfinOffline = false, downloadedCount = 1))
        assertTrue(shouldShowHomeOfflineShelf(isTailscaleVpnActive = true, isJellyfinOffline = true, downloadedCount = 2))
        assertFalse(shouldShowHomeOfflineShelf(isTailscaleVpnActive = true, isJellyfinOffline = false, downloadedCount = 2))
        assertFalse(shouldShowHomeOfflineShelf(isTailscaleVpnActive = false, isJellyfinOffline = true, downloadedCount = 0))
    }

    @Test
    fun restartingMovieNeverJumpsPlayerBarToEnd() {
        // Unknown duration (0L) while loading/restarting must return 0f, never 1.0f (end of bar)
        assertEquals(0f, computePlayerBarFraction(positionMs = 500L, durationMs = 0L), 0.0001f)
        assertEquals(0f, computePlayerBarFraction(positionMs = 120_000L, durationMs = -1L), 0.0001f)
        assertEquals(0.25f, computePlayerBarFraction(positionMs = 1_500_000L, durationMs = 6_000_000L), 0.0001f)

        // Near-end / credits resume timestamps must reset cleanly to 0:00
        val twoHourMovieMs = 7_200_000L
        assertEquals(0L, sanitizeInitialResumePositionMs(rawResumeMs = 7_190_000L, runtimeMs = twoHourMovieMs))
        assertEquals(0L, sanitizeInitialResumePositionMs(rawResumeMs = 7_090_000L, runtimeMs = twoHourMovieMs))
        // Mid-movie resume is preserved
        assertEquals(3_600_000L, sanitizeInitialResumePositionMs(rawResumeMs = 3_600_000L, runtimeMs = twoHourMovieMs))
        // Played movie at 92% restarts cleanly from 0:00
        assertEquals(
            0L,
            sanitizeInitialResumePositionMs(rawResumeMs = 6_650_000L, runtimeMs = twoHourMovieMs, isPlayed = true),
        )
    }

    @Test
    fun arrOrderBySortsMoviesShowsIndexersAndSearchResultsCorrectly() {
        val movies = listOf(
            RadarrMovie(id = 1, title = "Dune", year = 2021, hasFile = true, sizeOnDisk = 10_000L),
            RadarrMovie(id = 3, title = "Alien", year = 1979, hasFile = false, sizeOnDisk = 0L),
            RadarrMovie(id = 2, title = "Matrix", year = 1999, hasFile = true, sizeOnDisk = 50_000L),
        )
        assertEquals(listOf("Alien", "Dune", "Matrix"), sortRadarrMovies(movies, ArrSortOption.TITLE_ASC).map { it.title })
        assertEquals(listOf("Matrix", "Dune", "Alien"), sortRadarrMovies(movies, ArrSortOption.TITLE_DESC).map { it.title })
        assertEquals(listOf("Dune", "Matrix", "Alien"), sortRadarrMovies(movies, ArrSortOption.YEAR_DESC).map { it.title })
        assertEquals(listOf("Matrix", "Dune", "Alien"), sortRadarrMovies(movies, ArrSortOption.SIZE_DESC).map { it.title })
        assertEquals("Alien", sortRadarrMovies(movies, ArrSortOption.MISSING_FIRST).first().title)
        assertEquals(3, sortRadarrMovies(movies, ArrSortOption.RECENT_ADDED).first().id)

        val shows = listOf(
            SonarrSeries(id = 10, title = "Severance", year = 2022, statistics = SonarrSeriesStatistics(episodeFileCount = 10, episodeCount = 10, sizeOnDisk = 40_000L)),
            SonarrSeries(id = 20, title = "Attack on Titan", year = 2013, statistics = SonarrSeriesStatistics(episodeFileCount = 2, episodeCount = 10, sizeOnDisk = 8_000L)),
        )
        assertEquals("Attack on Titan", sortSonarrSeries(shows, ArrSortOption.MISSING_FIRST).first().title)
        assertEquals("Severance", sortSonarrSeries(shows, ArrSortOption.SIZE_DESC).first().title)

        val indexers = listOf(
            ProwlarrIndexer(id = 1, name = "Zebra", enable = true, priority = 25),
            ProwlarrIndexer(id = 2, name = "Alpha", enable = true, priority = 10),
            ProwlarrIndexer(id = 3, name = "Disabled", enable = false, priority = 1),
        )
        assertEquals(listOf("Alpha", "Zebra", "Disabled"), sortProwlarrIndexers(indexers, ArrSortOption.PRIORITY).map { it.name })

        val results = listOf(
            ProwlarrSearchResult(guid = "1", title = "A", size = 5_000L, seeders = 4),
            ProwlarrSearchResult(guid = "2", title = "B", size = 2_000L, seeders = 42),
        )
        assertEquals("B", sortProwlarrResults(results, ArrSortOption.SEEDERS).first().title)
        assertEquals("A", sortProwlarrResults(results, ArrSortOption.SIZE_DESC).first().title)

        val lingarr = listOf(
            LingarrMovie(id = 5, title = "Zeta"),
            LingarrMovie(id = 9, title = "Beta"),
        )
        assertEquals(listOf("Beta", "Zeta"), sortLingarrMovies(lingarr, ArrSortOption.TITLE_ASC).map { it.title })
        assertEquals(listOf("Beta", "Zeta"), sortLingarrMovies(lingarr, ArrSortOption.RECENT_ADDED).map { it.title })

        // Standard Jellyfin library names normalize to app language while custom library names stay intact
        assertEquals(R.string.seerr_movies, localizedLibraryLabelRes("Filmes", "movies"))
        assertEquals(R.string.seerr_tv, localizedLibraryLabelRes("Séries", "tvshows"))
        assertEquals(R.string.jellyfin_live_tv, localizedLibraryLabelRes("Live TV", "livetv"))
        assertNull(localizedLibraryLabelRes("Anime", "tvshows"))
    }
}
