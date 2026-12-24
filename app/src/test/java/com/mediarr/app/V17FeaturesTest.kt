package com.mediarr.app

import com.mediarr.app.core.model.BazarrManualCandidate
import com.mediarr.app.core.model.JellyfinMediaSegment
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiJson
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.AppUpdateChecker
import com.mediarr.app.data.api.BazarrApiClient
import com.mediarr.app.data.api.JellyfinApiClient
import com.mediarr.app.data.api.JellyseerrApiClient
import com.mediarr.app.ui.jellyfin.activeMediaSegment
import com.mediarr.app.ui.jellyfin.formatBitrateLabel
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class V17FeaturesTest {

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
    fun appUpdateCheckerComparesSemanticVersionsAndFetchesApkUrl() = runTest {
        assertTrue(AppUpdateChecker.isNewerVersion("1.6.1", "v1.7.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.6.1", "2.0.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.6", "1.6.1"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.7.0", "v1.7.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.7.0", "v1.6.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("", "v1.7.0"))

        server.enqueue(
            MockResponse().setBody(
                """{"tag_name":"v1.8.0","html_url":"https://github.com/estevanbs/mediarr/releases/tag/v1.8.0","assets":[{"name":"mediarr.apk","browser_download_url":"https://example.com/mediarr.apk"}]}"""
            )
        )
        val checker = AppUpdateChecker({ okHttp }, latestReleaseUrl = "$baseUrl/releases/latest")
        val found = checker.checkForUpdate("1.7.0")
        assertNotNull(found)
        assertEquals("v1.8.0", found?.tagName)
        assertEquals("https://example.com/mediarr.apk", found?.apkDownloadUrl)

        server.enqueue(MockResponse().setBody("""{"tag_name":"v1.7.0","html_url":"https://example.com"}"""))
        assertNull(checker.checkForUpdate("1.7.0"))

        server.enqueue(MockResponse().setResponseCode(500))
        assertNull(checker.checkForUpdate("1.7.0"))
    }

    @Test
    fun serverProfilesSaveSwitchDeleteAndRoundTripJson() {
        val home = ServerConfig(
            tailscaleHost = "100.64.0.10",
            maxStreamingBitrate = 8_000_000,
            autoDeleteWatchedOffline = true,
            enableNotifications = true,
            requireAppLock = true,
        ).saveCurrentAsProfile("Home")

        val friend = home.copy(tailscaleHost = "100.99.1.2", useHttps = true)
            .saveCurrentAsProfile("Friend")
        assertEquals(2, friend.savedProfiles.size)
        assertEquals("Friend", friend.activeProfileName)

        val backHome = friend.switchToProfile("Home")
        assertEquals("Home", backHome.activeProfileName)
        assertEquals("100.64.0.10", backHome.tailscaleHost)
        assertFalse(backHome.useHttps)

        val deleted = backHome.deleteProfile("Friend")
        assertEquals(1, deleted.savedProfiles.size)

        val encoded = ApiJson.instance.encodeToString(ServerConfig.serializer(), deleted)
        val decoded = ApiJson.instance.decodeFromString(ServerConfig.serializer(), encoded)
        assertEquals(8_000_000, decoded.maxStreamingBitrate)
        assertTrue(decoded.autoDeleteWatchedOffline)
        assertTrue(decoded.enableNotifications)
        assertTrue(decoded.requireAppLock)
        assertEquals(1, decoded.savedProfiles.size)
    }

    @Test
    fun jellyfinNextUpFavoritesCollectionsPersonAndOutroSegmentsWork() = runTest {
        val client = JellyfinApiClient({ okHttp })
        val cfg = ServiceEndpointConfig(port = 8096, accessToken = "tok", userId = "u1")

        server.enqueue(MockResponse().setBody("""{"Items":[{"Id":"ep6","Name":"Next Ep","Type":"Episode"}]}"""))
        assertEquals("Next Ep", (client.getNextUpItems(baseUrl, cfg, "u1") as ApiResult.Success).data.single().name)
        assertTrue(server.takeRequest().path!!.startsWith("/Shows/NextUp?UserId=u1"))

        server.enqueue(MockResponse().setBody("""{"Items":[{"Id":"fav1","Name":"Matrix","Type":"Movie"}]}"""))
        assertEquals("Matrix", (client.getFavoriteItems(baseUrl, cfg, "u1") as ApiResult.Success).data.single().name)
        assertTrue(server.takeRequest().path!!.contains("Filters=IsFavorite"))

        server.enqueue(MockResponse().setBody("""{"Items":[{"Id":"col1","Name":"Sci-Fi","Type":"BoxSet"}]}"""))
        assertEquals("Sci-Fi", (client.getCollections(baseUrl, cfg, "u1") as ApiResult.Success).data.single().name)
        assertTrue(server.takeRequest().path!!.contains("IncludeItemTypes=BoxSet"))

        server.enqueue(MockResponse().setBody("""{"Items":[{"Id":"m9","Name":"Inception","Type":"Movie"}]}"""))
        assertEquals("Inception", (client.getItemsByPerson(baseUrl, cfg, "u1", "actor1") as ApiResult.Success).data.single().name)
        assertTrue(server.takeRequest().path!!.contains("PersonIds=actor1"))

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(client.setFavoriteStatus(baseUrl, cfg, "u1", "m9", favorite = true) is ApiResult.Success)
        val addFav = server.takeRequest()
        assertEquals("POST", addFav.method)
        assertEquals("/Users/u1/FavoriteItems/m9", addFav.path)

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(client.setFavoriteStatus(baseUrl, cfg, "u1", "m9", favorite = false) is ApiResult.Success)
        val remFav = server.takeRequest()
        assertEquals("DELETE", remFav.method)
        assertEquals("/Users/u1/FavoriteItems/m9", remFav.path)

        server.enqueue(
            MockResponse().setBody(
                """{"Items":[{"Id":"s1","Type":"Intro","StartTicks":100000000,"EndTicks":400000000},{"Id":"s2","Type":"Outro","StartTicks":1200000000,"EndTicks":1500000000}]}"""
            )
        )
        val segs = (client.getMediaSegments(baseUrl, cfg, "ep6") as ApiResult.Success).data
        assertEquals(2, segs.size)
        assertEquals("s1", activeMediaSegment(segs, 20_000L)?.id)
        assertEquals("s2", activeMediaSegment(segs, 130_000L)?.id)
        assertNull(activeMediaSegment(segs, 60_000L))
        assertNull(activeMediaSegment(listOf(JellyfinMediaSegment(type = "Recap", startTicks = 0, endTicks = 90_000_000)), 5_000L))
        assertEquals("Original", formatBitrateLabel(0))
        assertEquals("8 Mbps", formatBitrateLabel(8_000_000))
        assertEquals("500 kbps", formatBitrateLabel(500_000))
    }

    @Test
    fun bazarrSyncManualPickerAndJellyseerrPersonCreditsWork() = runTest {
        val bazarr = BazarrApiClient({ okHttp })
        val bCfg = ServiceEndpointConfig(port = 6767, apiKey = "bkey")

        server.enqueue(MockResponse().setBody("""{"data":[{"radarrId":11,"title":"Dune","subtitles":[{"code2":"pb","path":"/movies/dune.pt-BR.srt"}]}]}"""))
        assertEquals(11, (bazarr.getMovies(baseUrl, bCfg) as ApiResult.Success).data.single().radarrId)
        assertEquals("/api/movies?start=0&length=-1", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"data":[{"sonarrSeriesId":7,"title":"AoT"}]}"""))
        assertEquals(7, (bazarr.getSeries(baseUrl, bCfg) as ApiResult.Success).data.single().sonarrSeriesId)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""{"data":[{"sonarrSeriesId":7,"sonarrEpisodeId":55,"title":"Ep5","season":1,"episode":5,"subtitles":[]}]}"""))
        assertEquals(55, (bazarr.getEpisodesForSeries(baseUrl, bCfg, 7) as ApiResult.Success).data.single().sonarrEpisodeId)
        assertEquals("/api/episodes?seriesid[]=7", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(bazarr.syncSubtitle(baseUrl, bCfg, "movie", 11, "pb", "/movies/dune.pt-BR.srt") is ApiResult.Success)
        val syncReq = server.takeRequest()
        assertEquals("PATCH", syncReq.method)
        assertTrue(syncReq.path!!.contains("action=sync") && syncReq.path!!.contains("id=11"))

        server.enqueue(
            MockResponse().setBody(
                """{"data":[{"subtitle":"abc","provider":"opensubtitlescom","score":94,"language":"pb","hearing_impaired":"False","forced":"False","release_info":["Dune.1080p"]}]}"""
            )
        )
        val candidates = (bazarr.searchManualSubtitles(baseUrl, bCfg, isEpisode = false, id = 11) as ApiResult.Success).data
        assertEquals(1, candidates.size)
        assertEquals(94, candidates.single().score)
        assertEquals("Dune.1080p", candidates.single().releaseLabel)
        assertEquals("/api/providers/movies?radarrid=11", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(204))
        val dlRes = bazarr.downloadManualSubtitle(
            baseUrl = baseUrl,
            config = bCfg,
            isEpisode = true,
            id = 55,
            candidate = BazarrManualCandidate(subtitle = "xyz", provider = "subdl", score = 90),
        )
        assertTrue(dlRes is ApiResult.Success)
        val dlReq = server.takeRequest()
        assertEquals("POST", dlReq.method)
        assertEquals("/api/providers/episodes?episodeid=55", dlReq.path)
        assertTrue(dlReq.body.readUtf8().contains("provider=subdl"))

        val seerr = JellyseerrApiClient({ okHttp })
        val sCfg = ServiceEndpointConfig(port = 5055, apiKey = "skey")
        server.enqueue(
            MockResponse().setBody(
                """{"cast":[{"id":550,"mediaType":"movie","title":"Fight Club"},{"id":550,"mediaType":"movie","title":"Fight Club"},{"id":1,"mediaType":"person","name":"Ignored"}]}"""
            )
        )
        val credits = (seerr.getPersonCredits(baseUrl, sCfg, 287) as ApiResult.Success).data
        assertEquals(1, credits.size)
        assertEquals("Fight Club", credits.single().displayTitle)
        assertEquals("/api/v1/person/287/combined_credits", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"page":1,"totalPages":1,"totalResults":1,"results":[{"id":86831,"mediaType":"tv","name":"Love, Death & Robots"}]}"""))
        val searchRes = (seerr.search(baseUrl, sCfg, "love death") as ApiResult.Success).data
        assertEquals("Love, Death & Robots", searchRes.results.single().displayTitle)
        assertEquals("/api/v1/search?query=love%20death&page=1", server.takeRequest().path)
    }
}
