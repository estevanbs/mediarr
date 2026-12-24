package com.mediarr.app

import com.mediarr.app.core.model.DownloadClientType
import com.mediarr.app.core.model.DownloadState
import com.mediarr.app.core.model.RadarrMovie
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.core.model.SonarrSeries
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.BazarrApiClient
import com.mediarr.app.data.api.DownloadClientApi
import com.mediarr.app.data.api.JellyfinApiClient
import com.mediarr.app.data.api.JellyseerrApiClient
import com.mediarr.app.data.api.ProwlarrApiClient
import com.mediarr.app.data.api.RadarrApiClient
import com.mediarr.app.data.api.SonarrApiClient
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AllApiClientsCoverageTest {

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
    fun jellyfinCoversAllPlaybackLibraryAndRemoteEndpoints() = runTest {
        val client = JellyfinApiClient({ okHttp })
        val cfg = ServiceEndpointConfig(port = 8096, accessToken = "tok1", userId = "u1")

        server.enqueue(MockResponse().setBody("""{"ServerName":"HomeJF","Version":"10.10.0","Id":"s1"}"""))
        val pub = client.getPublicInfo(baseUrl)
        assertEquals("HomeJF", (pub as ApiResult.Success).data.serverName)
        assertEquals("/System/Info/Public", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""[{"Id":"u1","Name":"Alice"}]"""))
        assertEquals("Alice", (client.getUsers(baseUrl, cfg) as ApiResult.Success).data.single().name)
        assertEquals("/Users", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"Items":[{"Id":"m1","Name":"Matrix","Type":"Movie"}]}"""))
        assertEquals("Matrix", (client.getResumeItems(baseUrl, cfg, "u1", 5) as ApiResult.Success).data.single().name)
        assertTrue(server.takeRequest().path!!.contains("/Users/u1/Items/Resume?Limit=5"))

        server.enqueue(MockResponse().setBody("""[{"Id":"m2","Name":"Dune","Type":"Movie"}]"""))
        assertEquals(
            "Dune",
            (client.getLatestItems(baseUrl, cfg, "u1", parentId = "lib1", limit = 8) as ApiResult.Success)
                .data.single().name,
        )
        assertTrue(server.takeRequest().path!!.contains("ParentId=lib1"))

        server.enqueue(MockResponse().setBody("""{"Items":[{"Id":"m3","Name":"Arrival","Type":"Movie"}]}"""))
        assertEquals(
            "Arrival",
            (client.getLibraryItems(baseUrl, cfg, "u1", parentId = "lib1", searchTerm = "Arr") as ApiResult.Success)
                .data.single().name,
        )
        val libPath = server.takeRequest().path!!
        assertTrue(libPath.contains("ParentId=lib1") && libPath.contains("SearchTerm=Arr"))

        server.enqueue(MockResponse().setBody("""{"Id":"m3","Name":"Arrival","Type":"Movie"}"""))
        assertEquals("Arrival", (client.getItemDetail(baseUrl, cfg, "u1", "m3") as ApiResult.Success).data.name)
        assertEquals("/Users/u1/Items/m3", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        assertTrue(client.setPlayedStatus(baseUrl, cfg, "u1", "m3", played = true) is ApiResult.Success)
        val markPlayedReq = server.takeRequest()
        assertEquals("POST", markPlayedReq.method)
        assertEquals("/Users/u1/PlayedItems/m3", markPlayedReq.path)

        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        assertTrue(client.setPlayedStatus(baseUrl, cfg, "u1", "m3", played = false) is ApiResult.Success)
        val markUnplayedReq = server.takeRequest()
        assertEquals("DELETE", markUnplayedReq.method)
        assertEquals("/Users/u1/PlayedItems/m3", markUnplayedReq.path)

        server.enqueue(
            MockResponse().setBody(
                """{"Items":[{"Id":"seg1","ItemId":"m3","Type":"Intro","StartTicks":100000000,"EndTicks":450000000},{"Id":"seg2","ItemId":"m3","Type":"Outro","StartTicks":800000000,"EndTicks":900000000}]}"""
            )
        )
        val introSegs = (client.getIntroSegments(baseUrl, cfg, "m3") as ApiResult.Success).data
        assertEquals(1, introSegs.size)
        assertEquals(10_000L, introSegs.single().startMs)
        assertEquals(45_000L, introSegs.single().endMs)
        assertEquals("/MediaSegments/m3?includeSegmentTypes=Intro", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"Items":[{"Id":"s1","Name":"Season 1","Type":"Season"}]}"""))
        assertEquals("Season 1", (client.getSeasons(baseUrl, cfg, "u1", "ser1") as ApiResult.Success).data.single().name)
        assertTrue(server.takeRequest().path!!.startsWith("/Shows/ser1/Seasons"))

        server.enqueue(MockResponse().setBody("""{"Items":[{"Id":"e1","Name":"Pilot","Type":"Episode"}]}"""))
        assertEquals(
            "Pilot",
            (client.getEpisodes(baseUrl, cfg, "u1", "ser1", seasonId = "s1") as ApiResult.Success).data.single().name,
        )
        assertTrue(server.takeRequest().path!!.contains("SeasonId=s1"))

        server.enqueue(MockResponse().setBody("""{"PlaySessionId":"ps1","MediaSources":[{"Id":"ms1"}]}"""))
        assertEquals("ps1", (client.getPlaybackInfo(baseUrl, cfg, "u1", "m3") as ApiResult.Success).data.playSessionId)
        assertEquals("/Items/m3/PlaybackInfo?UserId=u1", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(client.reportPlaybackProgress(baseUrl, cfg, "m3", "ms1", 1000L, false, "ps1", false) is ApiResult.Success)
        assertEquals("/Sessions/Playing/Progress", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(client.reportPlaybackProgress(baseUrl, cfg, "m3", "ms1", 2000L, true, null, true) is ApiResult.Success)
        assertEquals("/Sessions/Playing/Stopped", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(client.sendGeneralCommand(baseUrl, cfg, "sess1", "MoveUp") is ApiResult.Success)
        assertEquals("/Sessions/sess1/Command/MoveUp", server.takeRequest().path)

        val hls = client.buildHlsTranscodeUrl(baseUrl, "m3", "ms1", "tok1", "ps1", audioStreamIndex = 2)
        assertTrue(hls.contains("AudioStreamIndex=2") && hls.contains("PlaySessionId=ps1"))
        assertTrue(client.buildSubtitleVttUrl(baseUrl, "m3", "ms1", 1, "tok1").contains("/Subtitles/1/0/Stream.vtt"))
        assertTrue(client.buildPrimaryImageUrl(baseUrl, "m3", 300).contains("/Items/m3/Images/Primary?fillWidth=300"))
        assertTrue(client.buildBackdropImageUrl(baseUrl, "m3", 720).contains("/Items/m3/Images/Backdrop/0?maxWidth=720"))
    }

    @Test
    fun jellyseerrCoversDiscoverRequestsAndMutations() = runTest {
        val client = JellyseerrApiClient({ okHttp })
        val cfg = ServiceEndpointConfig(port = 5055, apiKey = "sk")

        server.enqueue(MockResponse().setBody("""{"version":"2.7.3"}"""))
        assertEquals("2.7.3", (client.getStatus(baseUrl, cfg) as ApiResult.Success).data.version)
        assertEquals("/api/v1/status", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(client.loginLocal(baseUrl, "a@b.com", "pw") is ApiResult.Success)
        assertEquals("/api/v1/auth/local", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"results":[{"id":1,"mediaType":"movie","title":"A"}]}"""))
        assertEquals("A", (client.getTrending(baseUrl, cfg) as ApiResult.Success).data.results.single().displayTitle)
        assertEquals("/api/v1/discover/trending?page=1", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"results":[{"id":2,"mediaType":"movie","title":"B"}]}"""))
        assertEquals("B", (client.getPopularMovies(baseUrl, cfg) as ApiResult.Success).data.results.single().displayTitle)
        assertEquals("/api/v1/discover/movies?page=1", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"results":[{"id":3,"mediaType":"tv","name":"C"}]}"""))
        assertEquals("C", (client.getPopularTv(baseUrl, cfg) as ApiResult.Success).data.results.single().displayTitle)
        assertEquals("/api/v1/discover/tv?page=1", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"results":[{"id":10,"status":1,"type":"tv"}]}"""))
        assertEquals(10, (client.getRequests(baseUrl, cfg) as ApiResult.Success).data.single().id)
        assertTrue(server.takeRequest().path!!.startsWith("/api/v1/request?"))

        server.enqueue(MockResponse().setBody("""{"id":11,"status":2,"type":"tv"}"""))
        assertTrue(client.createRequest(baseUrl, cfg, "tv", 1396, seasons = listOf(1, 3)) is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("\"seasons\":[1,3]"))

        server.enqueue(MockResponse().setBody("""{"id":12,"status":2,"type":"tv"}"""))
        assertTrue(client.createRequest(baseUrl, cfg, "tv", 1396, allSeasons = true) is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("\"seasons\":\"all\""))

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(client.updateRequestStatus(baseUrl, cfg, 11, approve = true) is ApiResult.Success)
        assertEquals("/api/v1/request/11/approve", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(client.updateRequestStatus(baseUrl, cfg, 11, approve = false) is ApiResult.Success)
        assertEquals("/api/v1/request/11/decline", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(client.deleteRequest(baseUrl, cfg, 11) is ApiResult.Success)
        val delReq = server.takeRequest()
        assertEquals("DELETE", delReq.method)
        assertEquals("/api/v1/request/11", delReq.path)
    }

    @Test
    fun sonarrRadarrBazarrProwlarrCoverRemainingEndpoints() = runTest {
        val cfg = ServiceEndpointConfig(port = 8989, apiKey = "ak")
        val sonarr = SonarrApiClient({ okHttp })
        val radarr = RadarrApiClient({ okHttp })
        val bazarr = BazarrApiClient({ okHttp })
        val prowlarr = ProwlarrApiClient({ okHttp })

        // Sonarr
        server.enqueue(MockResponse().setBody("""{"version":"4.0.20"}"""))
        assertEquals("4.0.20", (sonarr.getSystemStatus(baseUrl, cfg) as ApiResult.Success).data.version)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""[{"id":1,"title":"Dark","tvdbId":334824}]"""))
        assertEquals("Dark", (sonarr.lookupSeries(baseUrl, cfg, "Dark") as ApiResult.Success).data.single().title)
        assertEquals("/api/v3/series/lookup?term=Dark", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"records":[{"id":5,"title":"Dark S01"}]}"""))
        assertEquals(5, (sonarr.getQueue(baseUrl, cfg) as ApiResult.Success).data.single().id)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""[{"id":9,"seriesId":1,"seasonNumber":1,"episodeNumber":1,"title":"Secrets"}]"""))
        assertEquals("Secrets", (sonarr.getCalendar(baseUrl, cfg) as ApiResult.Success).data.single().title)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""[{"id":1,"name":"HD-1080p"}]"""))
        assertEquals("HD-1080p", (sonarr.getQualityProfiles(baseUrl, cfg) as ApiResult.Success).data.single().name)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""[{"id":1,"path":"/tv"}]"""))
        assertEquals("/tv", (sonarr.getRootFolders(baseUrl, cfg) as ApiResult.Success).data.single().path)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""{"id":1,"title":"Dark","tvdbId":334824}"""))
        assertTrue(sonarr.addSeries(baseUrl, cfg, SonarrSeries(title = "Dark", tvdbId = 334824), 1, "/tv") is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("\"tvdbId\":334824"))

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(sonarr.triggerSeriesSearch(baseUrl, cfg, 1) is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("SeriesSearch"))

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(sonarr.triggerRssSync(baseUrl, cfg) is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("RssSync"))

        server.enqueue(MockResponse().setBody("""{"id":1,"title":"Dark","monitored":true}"""))
        server.enqueue(MockResponse().setBody("""{"id":1,"title":"Dark","monitored":false}"""))
        assertEquals(false, (sonarr.toggleMonitored(baseUrl, cfg, 1, false) as ApiResult.Success).data.monitored)
        server.takeRequest(); server.takeRequest()

        server.enqueue(MockResponse().setBody("""[{"guid":"g1","title":"Dark.1080p","indexerId":2}]"""))
        assertEquals("g1", (sonarr.getReleases(baseUrl, cfg, 1) as ApiResult.Success).data.single().guid)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(sonarr.grabRelease(baseUrl, cfg, "g1", 2) is ApiResult.Success)
        server.takeRequest()

        // Radarr
        server.enqueue(MockResponse().setBody("""{"version":"5.10"}"""))
        assertEquals("5.10", (radarr.getSystemStatus(baseUrl, cfg) as ApiResult.Success).data.version)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""[{"id":7,"title":"Dune","tmdbId":438631,"year":2021}]"""))
        assertEquals("Dune", (radarr.lookupMovies(baseUrl, cfg, "Dune") as ApiResult.Success).data.single().title)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""{"records":[{"id":8,"title":"Dune.mkv"}]}"""))
        assertEquals(8, (radarr.getQueue(baseUrl, cfg) as ApiResult.Success).data.single().id)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""[{"id":4,"name":"HD-1080p"}]"""))
        assertEquals(4, (radarr.getQualityProfiles(baseUrl, cfg) as ApiResult.Success).data.single().id)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""[{"id":1,"path":"/movies"}]"""))
        assertEquals("/movies", (radarr.getRootFolders(baseUrl, cfg) as ApiResult.Success).data.single().path)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""{"id":7,"title":"Dune","tmdbId":438631,"year":2021}"""))
        assertTrue(
            radarr.addMovie(baseUrl, cfg, RadarrMovie(title = "Dune", tmdbId = 438631, year = 2021), 4, "/movies")
                is ApiResult.Success
        )
        assertTrue(server.takeRequest().body.readUtf8().contains("\"tmdbId\":438631"))

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(radarr.triggerMovieSearch(baseUrl, cfg, 7) is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("MoviesSearch"))

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(radarr.triggerRssSync(baseUrl, cfg) is ApiResult.Success)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(radarr.deleteQueueItem(baseUrl, cfg, 8, blocklist = true) is ApiResult.Success)
        assertEquals("/api/v3/queue/8?removeFromClient=true&blocklist=true", server.takeRequest().path)

        // Bazarr
        server.enqueue(MockResponse().setBody("""{"data":[{"radarrId":7,"title":"Dune"}]}"""))
        assertEquals("Dune", (bazarr.getWantedMovies(baseUrl, cfg) as ApiResult.Success).data.single().title)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""{"data":[{"sonarrSeriesId":1,"sonarrEpisodeId":2,"seriesTitle":"Dark","episodeTitle":"Pilot"}]}"""))
        assertEquals("Dark", (bazarr.getWantedEpisodes(baseUrl, cfg) as ApiResult.Success).data.single().seriesTitle)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""{"data":[{"id":1,"description":"Downloaded"}]}"""))
        assertEquals(1, (bazarr.getMovieHistory(baseUrl, cfg) as ApiResult.Success).data.single().id)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""{"data":[{"id":2,"description":"Downloaded ep"}]}"""))
        assertEquals(2, (bazarr.getEpisodeHistory(baseUrl, cfg) as ApiResult.Success).data.single().id)
        server.takeRequest()

        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(bazarr.searchMovieSubtitle(baseUrl, cfg, 7, "pt") is ApiResult.Success)
        val mSubReq = server.takeRequest()
        assertEquals("PATCH", mSubReq.method)
        assertTrue(mSubReq.path!!.contains("radarrid=7&language=pt"))

        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(bazarr.searchEpisodeSubtitle(baseUrl, cfg, 1, 2, "en") is ApiResult.Success)
        assertTrue(server.takeRequest().path!!.contains("seriesid=1&episodeid=2"))

        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(bazarr.runWantedSearchTask(baseUrl, cfg, forMovies = true) is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("wanted_search_missing_subtitles_movies"))

        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(bazarr.runWantedSearchTask(baseUrl, cfg, forMovies = false) is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("wanted_search_missing_subtitles_series"))

        // Prowlarr
        server.enqueue(MockResponse().setBody("""{"version":"1.28"}"""))
        assertEquals("1.28", (prowlarr.getSystemStatus(baseUrl, cfg) as ApiResult.Success).data.version)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""[{"type":"warning","message":"Indexer down"}]"""))
        assertEquals("Indexer down", (prowlarr.getHealth(baseUrl, cfg) as ApiResult.Success).data.single().message)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""[{"guid":"p1","title":"Ubuntu","indexerId":3}]"""))
        assertEquals("Ubuntu", (prowlarr.search(baseUrl, cfg, "Ubuntu") as ApiResult.Success).data.single().title)
        assertTrue(server.takeRequest().path!!.contains("query=Ubuntu"))

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(prowlarr.grabRelease(baseUrl, cfg, "p1", 3) is ApiResult.Success)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("{}"))
        assertTrue(prowlarr.testAllIndexers(baseUrl, cfg) is ApiResult.Success)
        assertEquals("/api/v1/indexer/testall", server.takeRequest().path)
    }

    @Test
    fun downloadClientsCoverQbittorrentV4V5TransmissionAndSabnzbdActions() = runTest {
        val api = DownloadClientApi({ okHttp })

        // qBittorrent login + version + snapshot + v4 fallback + delete + add
        val qbitCfg = ServiceEndpointConfig(
            port = 8080,
            username = "admin",
            password = "pw",
            downloadClientType = DownloadClientType.QBITTORRENT,
        )
        server.enqueue(MockResponse().setBody("Fails."))
        val badLogin = api.getVersion(baseUrl, qbitCfg)
        assertTrue(badLogin is ApiResult.Error)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("Ok."))
        server.enqueue(MockResponse().setBody("v5.0.3"))
        assertEquals("v5.0.3", (api.getVersion(baseUrl, qbitCfg) as ApiResult.Success).data)
        server.takeRequest(); server.takeRequest()

        val qbitNoAuth = qbitCfg.copy(username = "", password = "")
        server.enqueue(MockResponse().setBody("""{"dl_info_speed":2048,"up_info_speed":512}"""))
        server.enqueue(
            MockResponse().setBody(
                """[
                  {"hash":"h1","name":"A","progress":0.5,"size":1000,"completed":500,"dlspeed":2048,"upspeed":0,"eta":30,"state":"downloading"},
                  {"hash":"h2","name":"B","progress":1.0,"size":1000,"completed":1000,"dlspeed":0,"upspeed":512,"eta":0,"state":"uploading"},
                  {"hash":"h3","name":"C","progress":0.2,"size":1000,"completed":200,"dlspeed":0,"upspeed":0,"eta":-1,"state":"pausedDL"},
                  {"hash":"h4","name":"D","progress":1.0,"size":1000,"completed":1000,"dlspeed":0,"upspeed":0,"eta":0,"state":"stoppedUP"},
                  {"hash":"h5","name":"E","progress":0.0,"size":1000,"completed":0,"dlspeed":0,"upspeed":0,"eta":-1,"state":"queuedDL"},
                  {"hash":"h6","name":"F","progress":0.1,"size":1000,"completed":100,"dlspeed":0,"upspeed":0,"eta":-1,"state":"checkingDL"},
                  {"hash":"h7","name":"G","progress":0.0,"size":1000,"completed":0,"dlspeed":0,"upspeed":0,"eta":-1,"state":"error"}
                ]"""
            )
        )
        val qSnap = (api.getSnapshot(baseUrl, qbitNoAuth) as ApiResult.Success).data
        assertEquals("qBittorrent", qSnap.summary.clientName)
        assertEquals(2, qSnap.summary.activeCount)
        assertEquals(7, qSnap.summary.totalCount)
        assertEquals(DownloadState.DOWNLOADING, qSnap.items[0].state)
        assertEquals(DownloadState.SEEDING, qSnap.items[1].state)
        assertEquals(DownloadState.PAUSED, qSnap.items[2].state)
        assertEquals(DownloadState.COMPLETED, qSnap.items[3].state)
        assertEquals(DownloadState.QUEUED, qSnap.items[4].state)
        assertEquals(DownloadState.CHECKING, qSnap.items[5].state)
        assertEquals(DownloadState.ERROR, qSnap.items[6].state)
        server.takeRequest(); server.takeRequest()

        // qBittorrent v5 404 -> v4 fallback
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(200))
        assertTrue(api.pauseItem(baseUrl, qbitNoAuth, "h1") is ApiResult.Success)
        assertEquals("/api/v2/torrents/stop", server.takeRequest().path)
        assertEquals("/api/v2/torrents/pause", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(200))
        assertTrue(api.resumeAll(baseUrl, qbitNoAuth) is ApiResult.Success)
        assertEquals("/api/v2/torrents/start", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(200))
        assertTrue(api.deleteItem(baseUrl, qbitNoAuth, "h1", deleteFiles = true) is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("deleteFiles=true"))

        server.enqueue(MockResponse().setResponseCode(200))
        assertTrue(api.addUrl(baseUrl, qbitNoAuth, "magnet:?xt=urn:btih:123") is ApiResult.Success)
        assertEquals("/api/v2/torrents/add", server.takeRequest().path)

        // Transmission actions & invalid id guard
        val trCfg = ServiceEndpointConfig(port = 9091, downloadClientType = DownloadClientType.TRANSMISSION)
        server.enqueue(MockResponse().setBody("""{"result":"success","arguments":{"version":"4.0.5"}}"""))
        assertEquals("4.0.5", (api.getVersion(baseUrl, trCfg) as ApiResult.Success).data)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""{"result":"success"}"""))
        assertTrue(api.pauseItem(baseUrl, trCfg, "42") is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("torrent-stop"))

        server.enqueue(MockResponse().setBody("""{"result":"success"}"""))
        assertTrue(api.resumeAll(baseUrl, trCfg) is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("torrent-start"))

        assertTrue(api.deleteItem(baseUrl, trCfg, "not-a-number", false) is ApiResult.Error)

        server.enqueue(MockResponse().setBody("""{"result":"success"}"""))
        assertTrue(api.deleteItem(baseUrl, trCfg, "42", deleteFiles = true) is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("\"delete-local-data\":true"))

        server.enqueue(MockResponse().setBody("""{"result":"success"}"""))
        assertTrue(api.addUrl(baseUrl, trCfg, "magnet:?xt=abc") is ApiResult.Success)
        assertTrue(server.takeRequest().body.readUtf8().contains("torrent-add"))

        // SABnzbd actions
        val sabCfg = ServiceEndpointConfig(port = 8080, apiKey = "sk", downloadClientType = DownloadClientType.SABNZBD)
        server.enqueue(MockResponse().setBody("""{"version":"4.3.2"}"""))
        assertEquals("4.3.2", (api.getVersion(baseUrl, sabCfg) as ApiResult.Success).data)
        server.takeRequest()

        server.enqueue(MockResponse().setBody("""{"status":true}"""))
        assertTrue(api.pauseItem(baseUrl, sabCfg, "SAB_1") is ApiResult.Success)
        assertTrue(server.takeRequest().path!!.contains("mode=queue&name=pause&value=SAB_1"))

        server.enqueue(MockResponse().setBody("""{"status":true}"""))
        assertTrue(api.resumeItem(baseUrl, sabCfg, "SAB_1") is ApiResult.Success)
        assertTrue(server.takeRequest().path!!.contains("mode=queue&name=resume&value=SAB_1"))

        server.enqueue(MockResponse().setBody("""{"status":true}"""))
        assertTrue(api.pauseAll(baseUrl, sabCfg) is ApiResult.Success)
        assertTrue(server.takeRequest().path!!.contains("mode=pause"))

        server.enqueue(MockResponse().setBody("""{"status":true}"""))
        assertTrue(api.resumeAll(baseUrl, sabCfg) is ApiResult.Success)
        assertTrue(server.takeRequest().path!!.contains("mode=resume"))

        server.enqueue(MockResponse().setBody("""{"status":true}"""))
        assertTrue(api.deleteItem(baseUrl, sabCfg, "SAB_1") is ApiResult.Success)
        assertTrue(server.takeRequest().path!!.contains("mode=queue&name=delete&value=SAB_1"))

        server.enqueue(MockResponse().setBody("""{"status":true}"""))
        assertTrue(api.addUrl(baseUrl, sabCfg, "https://nzb.example/test.nzb") is ApiResult.Success)
        assertTrue(server.takeRequest().path!!.contains("mode=addurl"))
    }
}
