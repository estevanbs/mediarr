package com.mediarr.app

import com.mediarr.app.core.model.BazarrTimeFrame
import com.mediarr.app.core.model.DownloadClientType
import com.mediarr.app.core.model.DownloadState
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.core.model.ServiceStatus
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.BazarrApiClient
import com.mediarr.app.data.api.DownloadClientApi
import com.mediarr.app.data.api.JellyfinApiClient
import com.mediarr.app.data.api.JellyseerrApiClient
import com.mediarr.app.data.api.LingarrApiClient
import com.mediarr.app.data.api.ProwlarrApiClient
import com.mediarr.app.data.api.RadarrApiClient
import com.mediarr.app.data.api.ServiceHealthChecker
import com.mediarr.app.data.api.SonarrApiClient
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ServiceClientsTest {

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
    fun jellyfinAuthenticatesAndBuildsUrls() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"AccessToken":"tok_123","ServerId":"srv1","User":{"Id":"usr_9","Name":"Estevan"}}"""
            )
        )
        server.enqueue(
            MockResponse().setBody(
                """{"Items":[{"Id":"lib1","Name":"Movies","Type":"CollectionFolder"}],"TotalRecordCount":1}"""
            )
        )
        val client = JellyfinApiClient({ okHttp })
        val result = client.authenticateByName(baseUrl, "estevan", "secret")
        assertTrue(result is ApiResult.Success)
        val auth = (result as ApiResult.Success).data
        assertEquals("tok_123", auth.accessToken)
        assertEquals("usr_9", auth.user?.id)

        val authReq = server.takeRequest()
        val authHeader = authReq.getHeader("Authorization").orEmpty()
        assertTrue(authHeader.startsWith("MediaBrowser Client=\"Mediarr\""))

        val libsRes = client.getLibraries(
            baseUrl,
            ServiceEndpointConfig(port = 8096, accessToken = "tok_123", userId = "usr_9"),
            "usr_9",
        )
        assertTrue(libsRes is ApiResult.Success)
        val libsReq = server.takeRequest()
        assertTrue(libsReq.getHeader("Authorization").orEmpty().contains("Token=\"tok_123\""))

        val streamUrl = client.buildDirectStreamUrl(baseUrl, "item1", "src1", "tok_123")
        assertTrue(streamUrl.contains("/Videos/item1/stream?static=true&MediaSourceId=src1&api_key=tok_123"))
    }

    @Test
    fun jellyseerrParsesSearchAndSendsApiKey() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"page":1,"totalPages":1,"totalResults":1,"results":[{"id":550,"mediaType":"movie","title":"Fight Club","releaseDate":"1999-10-15","voteAverage":8.4}]}"""
            )
        )
        val client = JellyseerrApiClient({ okHttp })
        val cfg = ServiceEndpointConfig(port = 5055, apiKey = "seerr-key")
        val res = client.search(baseUrl, cfg, "Fight Club")
        assertTrue(res is ApiResult.Success)
        val media = (res as ApiResult.Success).data.results.single()
        assertEquals("Fight Club", media.displayTitle)
        assertEquals("1999", media.year)
        assertEquals("seerr-key", server.takeRequest().getHeader("X-Api-Key"))
    }

    @Test
    fun jellyseerrFetchesDetailCastTrailerAndServerOptions() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"id":550,"title":"Fight Club","tagline":"Mischief. Mayhem. Soap.","runtime":139,"voteAverage":8.4,"genres":[{"id":18,"name":"Drama"}],"credits":{"cast":[{"id":819,"name":"Edward Norton","character":"Narrator","profilePath":"/norton.jpg"}]},"relatedVideos":[{"site":"YouTube","key":"abc123","name":"Official Trailer","type":"Trailer"}]}"""
            )
        )
        server.enqueue(
            MockResponse().setBody(
                """[{"id":0,"name":"Radarr","is4k":false,"isDefault":true,"activeDirectory":"/movies","activeProfileId":4}]"""
            )
        )
        server.enqueue(
            MockResponse().setBody(
                """{"server":{"id":0,"name":"Radarr","is4k":false,"isDefault":true,"activeDirectory":"/movies","activeProfileId":4},"profiles":[{"id":4,"name":"HD-1080p"},{"id":5,"name":"Ultra-HD"}],"rootFolders":[{"id":1,"path":"/movies","freeSpace":1000}]}"""
            )
        )
        server.enqueue(MockResponse().setBody("""{"id":99,"status":2,"type":"movie","is4k":false}"""))

        val client = JellyseerrApiClient({ okHttp })
        val cfg = ServiceEndpointConfig(port = 5055, apiKey = "seerr-key")

        val detail = (client.getMediaDetail(baseUrl, cfg, "movie", 550) as ApiResult.Success).data
        assertEquals("Fight Club", detail.displayTitle)
        assertEquals("Edward Norton", detail.credits?.cast?.single()?.name)
        assertEquals("https://www.youtube.com/watch?v=abc123", detail.primaryTrailer?.watchUrl)
        assertEquals("/api/v1/movie/550", server.takeRequest().path)

        val servers = (client.getServiceServers(baseUrl, cfg, "movie") as ApiResult.Success).data
        assertEquals("Radarr", servers.single().name)
        assertEquals("/api/v1/service/radarr", server.takeRequest().path)

        val svcDetail = (client.getServiceDetail(baseUrl, cfg, "movie", 0) as ApiResult.Success).data
        assertEquals(2, svcDetail.profiles.size)
        assertEquals("/movies", svcDetail.rootFolders.single().path)
        assertEquals("/api/v1/service/radarr/0", server.takeRequest().path)

        val reqRes = client.createRequest(
            baseUrl = baseUrl,
            config = cfg,
            mediaType = "movie",
            mediaId = 550,
            is4k = false,
            serverId = 0,
            profileId = 4,
            rootFolder = "/movies",
        )
        assertTrue(reqRes is ApiResult.Success)
        val postReq = server.takeRequest()
        val body = postReq.body.readUtf8()
        assertTrue(body.contains("\"serverId\":0"))
        assertTrue(body.contains("\"profileId\":4"))
        assertTrue(body.contains("\"rootFolder\":\"/movies\""))
    }

    @Test
    fun jellyseerrRichDetailRecommendationsAndJellyfinSimilar() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{
                    "id": 27205,
                    "title": "Inception",
                    "status": "Released",
                    "originalLanguage": "en",
                    "voteAverage": 8.4,
                    "voteCount": 35000,
                    "budget": 160000000,
                    "revenue": 836800000,
                    "productionCompanies": [{"id": 1, "name": "Legendary Pictures"}],
                    "externalIds": {"imdbId": "tt1375666"},
                    "credits": {
                        "cast": [{"id": 1, "name": "Leonardo DiCaprio", "character": "Cobb"}],
                        "crew": [{"id": 2, "name": "Christopher Nolan", "job": "Director"}]
                    },
                    "mediaInfo": {
                        "id": 10,
                        "tmdbId": 27205,
                        "status": 5,
                        "jellyfinMediaId": "jf-inception",
                        "requests": [{"id": 77, "status": 2, "is4k": false, "requestedBy": {"displayName": "Alice"}}]
                    }
                }"""
            )
        )
        // Empty recommendations triggers /similar fallback
        server.enqueue(MockResponse().setBody("""{"results": []}"""))
        server.enqueue(MockResponse().setBody("""{"results": [{"id": 157336, "mediaType": "movie", "title": "Interstellar"}]}"""))
        server.enqueue(MockResponse().setBody("""{"Items": [{"Id": "jf-sim-1", "Name": "Memento", "Type": "Movie"}]}"""))

        val seerr = JellyseerrApiClient({ okHttp })
        val seerrCfg = ServiceEndpointConfig(port = 5055, apiKey = "seerr-key")
        val detail = (seerr.getMediaDetail(baseUrl, seerrCfg, "movie", 27205) as ApiResult.Success).data
        assertEquals("Released", detail.status)
        assertEquals(listOf("Christopher Nolan"), detail.directorsOrCreators)
        assertEquals(listOf("Legendary Pictures"), detail.studioNames)
        assertEquals("tt1375666", detail.externalIds?.imdbId)
        assertEquals("jf-inception", detail.mediaInfo?.jellyfinMediaId)
        assertEquals(1, detail.mediaInfo?.requests?.size)
        server.takeRequest()

        val recs = (seerr.getRecommendations(baseUrl, seerrCfg, "movie", 27205) as ApiResult.Success).data
        assertEquals("Interstellar", recs.single().displayTitle)
        assertEquals("/api/v1/movie/27205/recommendations?page=1", server.takeRequest().path)
        assertEquals("/api/v1/movie/27205/similar?page=1", server.takeRequest().path)

        val jf = JellyfinApiClient({ okHttp })
        val jfCfg = ServiceEndpointConfig(port = 8096, accessToken = "tok", userId = "u1")
        val similar = (jf.getSimilarItems(baseUrl, jfCfg, "u1", "jf-inception") as ApiResult.Success).data
        assertEquals("Memento", similar.single().name)
        assertTrue(server.takeRequest().path!!.startsWith("/Items/jf-inception/Similar?"))
    }

    @Test
    fun sonarrRadarrBazarrProwlarrParseResponses() = runTest {
        // Sonarr
        server.enqueue(MockResponse().setBody("""[{"id":1,"title":"Severance","year":2022,"status":"continuing","monitored":true,"tvdbId":371980}]"""))
        val sonarr = SonarrApiClient({ okHttp })
        val sRes = sonarr.getSeries(baseUrl, ServiceEndpointConfig(port = 8989, apiKey = "sk"))
        assertEquals("Severance", (sRes as ApiResult.Success).data.single().title)
        assertEquals("sk", server.takeRequest().getHeader("X-Api-Key"))

        // Radarr
        server.enqueue(MockResponse().setBody("""[{"id":7,"title":"Dune","year":2021,"hasFile":true,"sizeOnDisk":12000000000,"tmdbId":438631}]"""))
        val radarr = RadarrApiClient({ okHttp })
        val rRes = radarr.getMovies(baseUrl, ServiceEndpointConfig(port = 7878, apiKey = "rk"))
        assertEquals("Dune", (rRes as ApiResult.Success).data.single().title)
        assertEquals("rk", server.takeRequest().getHeader("X-Api-Key"))

        // Bazarr
        server.enqueue(MockResponse().setBody("""{"data":{"bazarr_version":"1.5.1","sonarr_version":"4.0","radarr_version":"5.0"}}"""))
        val bazarr = BazarrApiClient({ okHttp })
        val bRes = bazarr.getStatus(baseUrl, ServiceEndpointConfig(port = 6767, apiKey = "bk"))
        assertEquals("1.5.1", (bRes as ApiResult.Success).data.bazarrVersion)
        assertEquals("bk", server.takeRequest().getHeader("X-API-KEY"))

        // Prowlarr
        server.enqueue(MockResponse().setBody("""[{"id":3,"name":"1337x","protocol":"torrent","privacy":"public","enable":true,"priority":25}]"""))
        val prowlarr = ProwlarrApiClient({ okHttp })
        val pRes = prowlarr.getIndexers(baseUrl, ServiceEndpointConfig(port = 9696, apiKey = "pk"))
        assertEquals("1337x", (pRes as ApiResult.Success).data.single().name)
        assertEquals("pk", server.takeRequest().getHeader("X-Api-Key"))
    }

    @Test
    fun transmissionRetriesAutomaticallyOn409SessionHandshake() = runTest {
        server.enqueue(MockResponse().setResponseCode(409).addHeader("X-Transmission-Session-Id", "sess-xyz"))
        server.enqueue(
            MockResponse().setBody(
                """{"result":"success","arguments":{"torrents":[{"id":42,"name":"Ubuntu.iso","percentDone":0.75,"totalSize":2000,"downloadedEver":1500,"rateDownload":51200,"rateUpload":1024,"eta":10,"status":4,"uploadRatio":0.5}]}}"""
            )
        )

        val api = DownloadClientApi({ okHttp })
        val cfg = ServiceEndpointConfig(port = 9091, downloadClientType = DownloadClientType.TRANSMISSION)
        val res = api.getSnapshot(baseUrl, cfg)
        assertTrue(res is ApiResult.Success)
        val snapshot = (res as ApiResult.Success).data
        assertEquals(1, snapshot.items.size)
        assertEquals("Ubuntu.iso", snapshot.items.first().name)
        assertEquals(DownloadState.DOWNLOADING, snapshot.items.first().state)

        server.takeRequest() // initial 409 request
        val secondReq = server.takeRequest()
        assertEquals("sess-xyz", secondReq.getHeader("X-Transmission-Session-Id"))
    }

    @Test
    fun sabnzbdParsesQueue() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"queue":{"version":"4.3.2","kbpersec":"2048.0","slots":[{"nzo_id":"SAB_1","filename":"Linux.Distro","mb":"1000","mbleft":"250","percentage":"75","status":"Downloading","cat":"movies"}]}}"""
            )
        )
        val api = DownloadClientApi({ okHttp })
        val cfg = ServiceEndpointConfig(port = 8080, apiKey = "sabkey", downloadClientType = DownloadClientType.SABNZBD)
        val res = api.getSnapshot(baseUrl, cfg)
        assertTrue(res is ApiResult.Success)
        val snap = (res as ApiResult.Success).data
        assertEquals("SABnzbd", snap.summary.clientName)
        assertEquals(1, snap.items.size)
        assertEquals(DownloadState.DOWNLOADING, snap.items.first().state)
    }

    @Test
    fun bazarrProvidersStatusUsageAndReset() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/api/providers") && request.method == "POST" ->
                        MockResponse().setResponseCode(204)
                    path.startsWith("/api/providers") ->
                        MockResponse().setBody(
                            """{"data":[{"name":"opensubtitlescom","status":"Good","retry":"-"},{"name":"subdl","status":"TooManyRequests","retry":"in 12 minutes"}]}"""
                        )
                    path.contains("provider=opensubtitlescom") ->
                        MockResponse().setBody(
                            """{"series":[{"date":"2026-12-22","count":7}],"movies":[{"date":"2026-12-22","count":3}]}"""
                        )
                    path.contains("provider=subdl") ->
                        MockResponse().setBody(
                            """{"series":[{"date":"2026-12-22","count":3}],"movies":[{"date":"2026-12-22","count":2}]}"""
                        )
                    path.startsWith("/api/history/stats") ->
                        MockResponse().setBody(
                            """{"series":[{"date":"2026-12-22","count":10}],"movies":[{"date":"2026-12-22","count":5}]}"""
                        )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val bazarr = BazarrApiClient({ okHttp })
        val cfg = ServiceEndpointConfig(port = 6767, apiKey = "bk")
        val res = bazarr.getProvidersWithUsage(baseUrl, cfg, BazarrTimeFrame.WEEK)
        assertTrue(res is ApiResult.Success)
        val overview = (res as ApiResult.Success).data
        assertEquals(2, overview.providers.size)
        assertEquals(1, overview.healthyCount)
        assertEquals(1, overview.throttledCount)
        assertEquals(15, overview.totalDownloads)
        // Throttled provider should be sorted first for visibility
        assertEquals("subdl", overview.providers.first().provider.name)
        assertEquals(5, overview.providers.first().totalDownloads)
        assertTrue(overview.providers.first().provider.hasRetryWindow)
        assertEquals("opensubtitlescom", overview.providers[1].provider.name)
        assertEquals(10, overview.providers[1].totalDownloads)

        // Reset throttled providers
        val resetRes = bazarr.resetProviders(baseUrl, cfg)
        assertTrue(resetRes is ApiResult.Success)
    }

    @Test
    fun jellyfinRemoteControlSessionsAndCommands() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """[
                  {"Id":"sess_self","DeviceId":"mediarr-android-device","DeviceName":"Phone","Client":"Mediarr","SupportsRemoteControl":true},
                  {"Id":"sess_tv","DeviceId":"tv-1","DeviceName":"Living Room TV","Client":"Jellyfin Android TV","UserName":"estevan","SupportsRemoteControl":true,"PlayState":{"PositionTicks":1200000000,"IsPaused":false,"VolumeLevel":70},"NowPlayingItem":{"Id":"mov1","Name":"Dune","Type":"Movie","RunTimeTicks":90000000000}}
                ]"""
            )
        )
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(MockResponse().setResponseCode(204))

        val client = JellyfinApiClient({ okHttp })
        val cfg = ServiceEndpointConfig(port = 8096, accessToken = "tok_123", userId = "usr_9")

        val sessionsRes = client.getControllableSessions(baseUrl, cfg, "usr_9")
        assertTrue(sessionsRes is ApiResult.Success)
        val sessions = (sessionsRes as ApiResult.Success).data
        assertEquals(1, sessions.size)
        assertEquals("sess_tv", sessions.single().id)
        assertEquals("Dune", sessions.single().nowPlayingItem?.name)
        val sessionsReq = server.takeRequest()
        assertTrue(sessionsReq.getHeader("Authorization").orEmpty().contains("Token=\"tok_123\""))

        val seekRes = client.sendPlaystateCommand(baseUrl, cfg, "sess_tv", "Seek", seekPositionTicks = 600_000_000L)
        assertTrue(seekRes is ApiResult.Success)
        val seekReq = server.takeRequest()
        assertEquals("/Sessions/sess_tv/Playing/Seek?seekPositionTicks=600000000", seekReq.path)

        val volRes = client.sendGeneralCommand(baseUrl, cfg, "sess_tv", "SetVolume", mapOf("Volume" to "55"))
        assertTrue(volRes is ApiResult.Success)
        val volReq = server.takeRequest()
        assertEquals("/Sessions/sess_tv/Command", volReq.path)
        assertTrue(volReq.body.readUtf8().contains("\"Volume\":\"55\""))

        val castRes = client.playOnSession(baseUrl, cfg, "sess_tv", "mov1", startPositionTicks = 300_000_000L)
        assertTrue(castRes is ApiResult.Success)
        val castReq = server.takeRequest()
        assertEquals("/Sessions/sess_tv/Playing?playCommand=PlayNow&itemIds=mov1&startPositionTicks=300000000", castReq.path)
    }

    @Test
    fun sonarrAndRadarrInteractiveReleasesMonitoredAndQueueDelete() = runTest {
        // Radarr toggleMonitored (GET then PUT)
        server.enqueue(MockResponse().setBody("""{"id":7,"title":"Dune","year":2021,"monitored":true,"hasFile":true,"tmdbId":438631}"""))
        server.enqueue(MockResponse().setBody("""{"id":7,"title":"Dune","year":2021,"monitored":false,"hasFile":true,"tmdbId":438631}"""))
        // Radarr getReleases
        server.enqueue(
            MockResponse().setBody(
                """[{"guid":"rel-1","title":"Dune.2021.1080p.BluRay","indexer":"1337x","indexerId":2,"size":4200000000,"seeders":50,"rejected":false,"quality":{"quality":{"name":"Bluray-1080p"}}}]"""
            )
        )
        // Radarr grabRelease
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        // Sonarr deleteQueueItem with blocklist
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))

        val radarr = RadarrApiClient({ okHttp })
        val sonarr = SonarrApiClient({ okHttp })
        val cfg = ServiceEndpointConfig(port = 7878, apiKey = "rk")

        val toggled = radarr.toggleMonitored(baseUrl, cfg, 7, false)
        assertTrue(toggled is ApiResult.Success)
        assertEquals(false, (toggled as ApiResult.Success).data.monitored)
        server.takeRequest() // GET
        val putReq = server.takeRequest()
        assertEquals("PUT", putReq.method)
        assertTrue(putReq.body.readUtf8().contains("\"monitored\":false"))

        val releases = radarr.getReleases(baseUrl, cfg, 7)
        assertTrue(releases is ApiResult.Success)
        val rel = (releases as ApiResult.Success).data.single()
        assertEquals("Bluray-1080p", rel.qualityName)
        assertEquals("/api/v3/release?movieId=7", server.takeRequest().path)

        val grab = radarr.grabRelease(baseUrl, cfg, rel.guid, rel.indexerId)
        assertTrue(grab is ApiResult.Success)
        val grabReq = server.takeRequest()
        assertEquals("POST", grabReq.method)
        assertEquals("/api/v3/release", grabReq.path)

        val del = sonarr.deleteQueueItem(baseUrl, cfg, 99, blocklist = true)
        assertTrue(del is ApiResult.Success)
        val delReq = server.takeRequest()
        assertEquals("DELETE", delReq.method)
        assertEquals("/api/v3/queue/99?removeFromClient=true&blocklist=true", delReq.path)
    }

    @Test
    fun healthCheckerOnlyChecksEnabledServices() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/api/v3/system/status" -> MockResponse().setBody("""{"version":"5.10.0"}""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val checker = ServiceHealthChecker(
            jellyfinApi = JellyfinApiClient({ okHttp }),
            jellyseerrApi = JellyseerrApiClient({ okHttp }),
            sonarrApi = SonarrApiClient({ okHttp }),
            radarrApi = RadarrApiClient({ okHttp }),
            bazarrApi = BazarrApiClient({ okHttp }),
            prowlarrApi = ProwlarrApiClient({ okHttp }),
            lingarrApi = LingarrApiClient({ okHttp }),
            downloadApi = DownloadClientApi({ okHttp }),
        )

        val onlyRadarr = ServiceType.entries.fold(ServerConfig()) { acc, svc ->
            acc.withServiceUpdate(svc) {
                it.copy(
                    enabled = svc == ServiceType.RADARR,
                    customBaseUrl = baseUrl,
                    apiKey = "rk",
                )
            }
        }

        val results = checker.checkAll(onlyRadarr)
        assertEquals(setOf(ServiceType.RADARR), results.keys)
        assertEquals(ServiceStatus.ONLINE, results[ServiceType.RADARR]?.status)
        assertEquals("v5.10.0", results[ServiceType.RADARR]?.version)
        assertEquals(1, server.requestCount)
    }
}
