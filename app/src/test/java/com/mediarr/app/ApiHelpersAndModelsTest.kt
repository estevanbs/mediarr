package com.mediarr.app

import com.mediarr.app.core.model.BazarrProviderStatus
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyfinMediaSegment
import com.mediarr.app.core.model.JellyfinMediaSource
import com.mediarr.app.core.model.JellyfinMediaStream
import com.mediarr.app.core.model.JellyfinPerson
import com.mediarr.app.core.model.JellyfinSessionInfo
import com.mediarr.app.core.model.JellyfinUserData
import com.mediarr.app.core.model.JellyseerrCastMember
import com.mediarr.app.core.model.JellyseerrMediaDetail
import com.mediarr.app.core.model.JellyseerrMediaInfo
import com.mediarr.app.core.model.JellyseerrMediaResult
import com.mediarr.app.core.model.JellyseerrRelatedVideo
import com.mediarr.app.core.model.JellyseerrRequest
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiJson
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.executeApiCall
import com.mediarr.app.data.api.formatBytes
import com.mediarr.app.data.api.formatEta
import com.mediarr.app.data.api.formatSpeed
import com.mediarr.app.data.api.formatTicksDuration
import com.mediarr.app.data.api.urlEncode
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ApiHelpersAndModelsTest {

    private lateinit var server: MockWebServer
    private lateinit var okHttp: OkHttpClient
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        okHttp = OkHttpClient()
        baseUrl = server.url("").toString().trimEnd('/')
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun formattersCoverBoundaryValues() {
        assertEquals("0 B", formatBytes(-100L))
        assertEquals("0 B", formatBytes(0L))
        assertEquals("1 B", formatBytes(1L))
        assertEquals("512 B", formatBytes(512L))
        assertEquals("1023 B", formatBytes(1023L))
        assertEquals("1 KB", formatBytes(1024L))
        assertEquals("1023 KB", formatBytes(1023L * 1024L))
        assertEquals("1.00 MB", formatBytes(1_048_576L))
        assertEquals("1.50 MB", formatBytes(1_572_864L))
        assertEquals("2.00 GB", formatBytes(2_147_483_648L))
        assertEquals("1.00 TB", formatBytes(1_099_511_627_776L))

        assertEquals("0 B/s", formatSpeed(0L))
        assertEquals("2.00 MB/s", formatSpeed(2_097_152L))

        assertEquals("∞", formatEta(-1L))
        assertEquals("∞", formatEta(8_640_000L))
        assertEquals("Done", formatEta(0L))
        assertEquals("45s", formatEta(45L))
        assertEquals("2m 5s", formatEta(125L))
        assertEquals("1h 1m", formatEta(3665L))

        assertEquals("", formatTicksDuration(null))
        assertEquals("", formatTicksDuration(0L))
        assertEquals("", formatTicksDuration(-500L))
        assertEquals("45m", formatTicksDuration(45L * 600_000_000L))
        assertEquals("2h 15m", formatTicksDuration(135L * 600_000_000L))

        assertEquals("hello%20world%261", urlEncode("hello world&1"))
        assertEquals("love%20death", urlEncode("love death"))
        assertEquals("a%2Ab", urlEncode("a*b"))
    }

    @Test
    fun executeApiCallHandlesSuccessParseErrorAuthHttpAndNetworkFailures() = runTest {
        server.enqueue(MockResponse().setBody("""{"ok":true}"""))
        val okRes = okHttp.executeApiCall(Request.Builder().url("$baseUrl/ok").get().build()) { _, b -> b }
        assertTrue(okRes is ApiResult.Success)
        assertEquals("""{"ok":true}""", (okRes as ApiResult.Success).data)

        server.enqueue(MockResponse().setBody("not-json"))
        val parseErr = okHttp.executeApiCall(Request.Builder().url("$baseUrl/bad").get().build()) { _, _ ->
            error("boom")
        }
        assertTrue(parseErr is ApiResult.Error)
        assertEquals(200, (parseErr as ApiResult.Error).httpCode)
        assertTrue(parseErr.message.contains("Failed to parse response"))

        server.enqueue(MockResponse().setResponseCode(401).setBody("Unauthorized"))
        val auth401 = okHttp.executeApiCall(Request.Builder().url("$baseUrl/a1").get().build()) { _, _ -> Unit }
        assertTrue(auth401 is ApiResult.Error && auth401.isAuthError && auth401.httpCode == 401)

        server.enqueue(MockResponse().setResponseCode(403).setBody("Forbidden"))
        val auth403 = okHttp.executeApiCall(Request.Builder().url("$baseUrl/a3").get().build()) { _, _ -> Unit }
        assertTrue(auth403 is ApiResult.Error && auth403.isAuthError && auth403.httpCode == 403)

        server.enqueue(MockResponse().setResponseCode(500).setBody("Server Error"))
        val http500 = okHttp.executeApiCall(Request.Builder().url("$baseUrl/e5").get().build()) { _, _ -> Unit }
        assertTrue(http500 is ApiResult.Error && !http500.isAuthError && http500.httpCode == 500)
        assertTrue((http500 as ApiResult.Error).message.contains("HTTP 500"))

        val unreachable = okHttp.executeApiCall(
            Request.Builder().url("http://127.0.0.1:1/unreachable").get().build()
        ) { _, _ -> Unit }
        assertTrue(unreachable is ApiResult.Error && unreachable.isNetworkError)
    }

    @Test
    fun serverConfigHandlesIpv6SchemesAndJsonRoundTrip() {
        val ipv6 = ServerConfig(tailscaleHost = "[fd7a:115c:a1e0::1]:8096")
        assertEquals("http://[fd7a:115c:a1e0::1]:8096", ipv6.resolveBaseUrl(ServiceType.JELLYFIN))

        val withScheme = ServerConfig(tailscaleHost = "https://media.ts.net/extra")
        assertEquals("https://media.ts.net:8096", withScheme.resolveBaseUrl(ServiceType.JELLYFIN))

        val zeroPort = ServerConfig(tailscaleHost = "100.80.1.2").withServiceUpdate(ServiceType.RADARR) {
            it.copy(port = 0)
        }
        assertEquals("http://100.80.1.2", zeroPort.resolveBaseUrl(ServiceType.RADARR))
        assertTrue(zeroPort.isConfigured(ServiceType.RADARR))

        val disabled = zeroPort.withServiceUpdate(ServiceType.RADARR) { it.copy(enabled = false) }
        assertFalse(disabled.isConfigured(ServiceType.RADARR))

        assertNull(ServerConfig.normalizeUrl("   "))
        assertEquals("https://sub.ts.net", ServerConfig.normalizeUrl("sub.ts.net/", defaultHttps = true))

        val full = ServerConfig(
            tailscaleHost = "100.64.0.5",
            appLanguage = "pt-BR",
            preferredAudioLanguage = "ja",
            preferredSubtitleLanguage = "pt-br",
            subtitleSizeScale = 1.45f,
            subtitleStyle = "outline",
            wifiOnlyDownloads = true,
        )
        val encoded = ApiJson.instance.encodeToString(ServerConfig.serializer(), full)
        val decoded = ApiJson.instance.decodeFromString(ServerConfig.serializer(), encoded)
        assertEquals("pt-BR", decoded.appLanguage)
        assertEquals("ja", decoded.preferredAudioLanguage)
        assertEquals("pt-br", decoded.preferredSubtitleLanguage)
        assertEquals(1.45f, decoded.subtitleSizeScale, 0.001f)
        assertEquals("outline", decoded.subtitleStyle)
        assertTrue(decoded.wifiOnlyDownloads)
    }

    @Test
    fun mediaModelsComputedPropertiesWorkAccurately() {
        val movie = JellyfinItem(
            id = "m1",
            name = "Tampopo",
            type = "Movie",
            runTimeTicks = 10_000L,
            userData = JellyfinUserData(playbackPositionTicks = 2_500L),
            mediaSources = listOf(JellyfinMediaSource(id = "s1", size = 500_000L)),
        )
        assertTrue(movie.isPlayable)
        assertFalse(movie.isSeries)
        assertEquals(0.25f, movie.playbackProgressFraction, 0.001f)
        assertEquals(500_000L, movie.primaryFileSizeBytes)

        val series = JellyfinItem(id = "s1", name = "Frieren", type = "Series", runTimeTicks = 0L)
        assertFalse(series.isPlayable)
        assertTrue(series.isSeries)
        assertEquals(0f, series.playbackProgressFraction, 0.001f)

        val session = JellyfinSessionInfo(deviceName = "TV", client = "Android TV", supportsRemoteControl = true)
        assertEquals("TV • Android TV", session.displayLabel)
        assertTrue(session.isControllable)
        assertEquals("Jellyfin Device", JellyfinSessionInfo().displayLabel)

        val seerrResult = JellyseerrMediaResult(name = "Dark", firstAirDate = "2017-12-01", posterPath = "/p.jpg")
        assertEquals("Dark", seerrResult.displayTitle)
        assertEquals("2017", seerrResult.year)
        assertEquals("https://image.tmdb.org/t/p/w342/p.jpg", seerrResult.tmdbPosterUrl)

        assertEquals("Pending", JellyseerrMediaInfo(status = 2).statusLabel)
        assertEquals("Processing", JellyseerrMediaInfo(status = 3).statusLabel)
        assertEquals("Partial", JellyseerrMediaInfo(status = 4).statusLabel)
        assertEquals("Available", JellyseerrMediaInfo(status = 5).statusLabel)
        assertEquals("Not Requested", JellyseerrMediaInfo(status = 1).statusLabel)

        assertEquals("Pending Approval", JellyseerrRequest(status = 1).statusLabel)
        assertEquals("Approved", JellyseerrRequest(status = 2).statusLabel)
        assertEquals("Declined", JellyseerrRequest(status = 3).statusLabel)
        assertEquals("Failed", JellyseerrRequest(status = 4).statusLabel)
        assertEquals("Completed", JellyseerrRequest(status = 5).statusLabel)
        assertEquals("Status 9", JellyseerrRequest(status = 9).statusLabel)

        val detail = JellyseerrMediaDetail(
            id = 550,
            title = "Fight Club",
            releaseDate = "1999-10-15",
            posterPath = "/poster.jpg",
            backdropPath = "/back.jpg",
            relatedVideos = listOf(
                JellyseerrRelatedVideo(site = "YouTube", key = "t1", type = "Teaser"),
                JellyseerrRelatedVideo(site = "YouTube", key = "tr1", type = "Trailer"),
            ),
        )
        assertEquals("https://www.youtube.com/watch?v=tr1", detail.primaryTrailer?.watchUrl)
        assertEquals("https://image.tmdb.org/t/p/w780/back.jpg", detail.backdropUrl)
        assertEquals(
            "https://image.tmdb.org/t/p/w185/actor.jpg",
            JellyseerrCastMember(name = "Actor", profilePath = "/actor.jpg").profileUrl,
        )
        assertNull(JellyseerrCastMember(name = "NoPhoto", profilePath = "").profileUrl)

        assertTrue(BazarrProviderStatus(name = "os", status = "Good", retry = "-").isGood)
        assertFalse(BazarrProviderStatus(name = "os", status = "Good", retry = "-").hasRetryWindow)
        assertTrue(BazarrProviderStatus(name = "os", status = "Throttled", retry = "in 5m").hasRetryWindow)

        val richMovie = JellyfinItem(
            id = "m4k",
            name = "Dune",
            type = "Movie",
            mediaSources = listOf(
                JellyfinMediaSource(
                    id = "s4k",
                    mediaStreams = listOf(
                        JellyfinMediaStream(index = 0, type = "Video", codec = "hevc", width = 3840, height = 2160),
                        JellyfinMediaStream(index = 1, type = "Audio", codec = "eac3", channels = 6, isDefault = true),
                        JellyfinMediaStream(index = 2, type = "Subtitle", language = "por"),
                        JellyfinMediaStream(index = 3, type = "Subtitle", language = "eng"),
                        JellyfinMediaStream(index = 4, type = "Subtitle", language = "spa"),
                        JellyfinMediaStream(index = 5, type = "Subtitle", language = "fre"),
                    ),
                )
            ),
        )
        assertEquals(listOf("4K", "HEVC", "EAC3 5.1", "CC: POR, ENG, SPA +1"), richMovie.mediaBadges())
        val seg = JellyfinMediaSegment(type = "Intro", startTicks = 150_000_000L, endTicks = 900_000_000L)
        assertEquals(15_000L, seg.startMs)
        assertEquals(90_000L, seg.endMs)

        // Issue #7 regression: same actor listed multiple times with different voice roles
        val multiRoleShow = JellyfinItem(
            id = "ldr",
            name = "Love, Death & Robots",
            type = "Series",
            people = listOf(
                JellyfinPerson(id = "p1", name = "Josh Brener", role = "K-VRC", type = "Actor", primaryImageTag = "tag1"),
                JellyfinPerson(id = "p1", name = "Josh Brener", role = "Robot 2", type = "Actor"),
                JellyfinPerson(id = "p2", name = "Tim Miller", role = "Director", type = "Director"),
                JellyfinPerson(id = "p3", name = "Gary Anthony Williams", role = "XBOT 4000", type = "Actor"),
            ),
        )
        val actors = multiRoleShow.distinctActors()
        assertEquals(2, actors.size)
        assertEquals("Josh Brener", actors[0].name)
        assertEquals("K-VRC / Robot 2", actors[0].role)
        assertEquals("tag1", actors[0].primaryImageTag)

        // Jellyseerr deleted (status=7) vs blacklisted (status=6) vs available (status=5) regression
        assertEquals("Not Requested", JellyseerrMediaInfo(status = 1).statusLabel)
        assertTrue(JellyseerrMediaInfo(status = 1).canRequest)
        assertEquals("Pending", JellyseerrMediaInfo(status = 2).statusLabel)
        assertTrue(JellyseerrMediaInfo(status = 2).canRequest)
        assertEquals("Available", JellyseerrMediaInfo(status = 5).statusLabel)
        assertFalse(JellyseerrMediaInfo(status = 5).canRequest)
        assertEquals("Blacklisted", JellyseerrMediaInfo(status = 6).statusLabel)
        assertFalse(JellyseerrMediaInfo(status = 6).canRequest)
        assertEquals("Deleted", JellyseerrMediaInfo(status = 7).statusLabel)
        assertTrue(JellyseerrMediaInfo(status = 7).canRequest)
    }
}
