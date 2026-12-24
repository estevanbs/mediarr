package com.mediarr.app

import com.mediarr.app.core.model.LingarrTranslationRequest
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.LingarrApiClient
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LingarrClientTest {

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
    fun lingarrIsOptInDisabledByDefaultAndResolvesPort9876WhenEnabled() {
        val defaultConfig = ServerConfig(tailscaleHost = "100.94.220.96")
        assertFalse(defaultConfig.serviceConfig(ServiceType.LINGARR).enabled)
        assertFalse(defaultConfig.isConfigured(ServiceType.LINGARR))
        assertEquals("http://100.94.220.96:9876", defaultConfig.resolveBaseUrl(ServiceType.LINGARR))

        val enabledConfig = defaultConfig.withServiceUpdate(ServiceType.LINGARR) {
            it.copy(enabled = true, apiKey = "ling-key")
        }
        assertTrue(enabledConfig.isConfigured(ServiceType.LINGARR))
        assertEquals("http://100.94.220.96:9876", enabledConfig.resolveBaseUrl(ServiceType.LINGARR))
    }

    @Test
    fun lingarrParsesVersionMoviesShowsRequestsAndStatistics() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"newVersion":false,"isDevelopment":false,"currentVersion":"1.5.0","latestVersion":"1.5.0"}"""
            )
        )
        server.enqueue(
            MockResponse().setBody(
                """{"items":[{"id":30,"radarrId":10,"title":"Inception","includeInTranslation":true,"subtitles":[{"language":"en","path":"/movies/Inception/Inception.en.srt","format":"srt","isEmbedded":false}]}],"totalCount":1,"pageNumber":1,"pageSize":25}"""
            )
        )
        server.enqueue(
            MockResponse().setBody(
                """{"items":[{"id":2,"sonarrId":5,"title":"Severance","includeInTranslation":true}],"totalCount":1,"pageNumber":1,"pageSize":25}"""
            )
        )
        server.enqueue(
            MockResponse().setBody(
                """{"items":[{"id":7,"mediaId":30,"title":"Inception","sourceLanguage":"en","targetLanguage":"pt-BR","mediaType":"Movie","status":"InProgress","progress":45.0}],"totalCount":1,"pageNumber":1,"pageSize":25}"""
            )
        )
        server.enqueue(
            MockResponse().setBody(
                """{"totalLinesTranslated":1420,"totalFilesTranslated":3,"totalMovies":69,"totalEpisodes":207,"totalSubtitles":120}"""
            )
        )

        val api = LingarrApiClient({ okHttp })
        val cfg = ServiceEndpointConfig(port = 9876, apiKey = "ling-secret")

        val ver = api.getVersion(baseUrl)
        assertEquals("1.5.0", (ver as ApiResult.Success).data.currentVersion)
        assertEquals("/api/version", server.takeRequest().path)

        val movies = api.getMovies(baseUrl, cfg, searchQuery = "Inception")
        val movie = (movies as ApiResult.Success).data.items.single()
        assertEquals("Inception", movie.title)
        assertEquals("en", movie.subtitles.single().language)
        val movReq = server.takeRequest()
        assertEquals("ling-secret", movReq.getHeader("X-Api-Key"))
        assertTrue(movReq.path.orEmpty().startsWith("/api/media/movies?"))

        val shows = api.getShows(baseUrl, cfg)
        assertEquals("Severance", (shows as ApiResult.Success).data.items.single().title)
        assertEquals("ling-secret", server.takeRequest().getHeader("X-Api-Key"))

        val reqs = api.getTranslationRequests(baseUrl, cfg)
        val item = (reqs as ApiResult.Success).data.items.single()
        assertTrue(item.isActive)
        assertEquals("pt-BR", item.targetLanguage)
        assertEquals("ling-secret", server.takeRequest().getHeader("X-Api-Key"))

        val stats = api.getStatistics(baseUrl, cfg)
        assertEquals(1420L, (stats as ApiResult.Success).data.totalLinesTranslated)
        assertEquals(69, stats.data.totalMovies)
        assertEquals("ling-secret", server.takeRequest().getHeader("X-Api-Key"))
    }

    @Test
    fun lingarrBulkTranslateCancelRetryAndLibrarySyncSendExpectedPayloads() = runTest {
        repeat(5) { server.enqueue(MockResponse().setResponseCode(200).setBody("{}")) }

        val api = LingarrApiClient({ okHttp })
        val cfg = ServiceEndpointConfig(port = 9876, apiKey = "ling-secret")

        val bulkRes = api.bulkTranslate(baseUrl, cfg, listOf(30), "pt-BR", "Movie")
        assertTrue(bulkRes is ApiResult.Success)
        val bulkReq = server.takeRequest()
        assertEquals("POST", bulkReq.method)
        assertEquals("/api/translate/bulk", bulkReq.path)
        assertEquals("ling-secret", bulkReq.getHeader("X-Api-Key"))
        val bulkBody = bulkReq.body.readUtf8()
        assertTrue(bulkBody.contains("\"mediaIds\":[30]"))
        assertTrue(bulkBody.contains("\"targetLanguage\":\"pt-BR\""))
        assertTrue(bulkBody.contains("\"mediaType\":\"Movie\""))

        val sample = LingarrTranslationRequest(
            id = 9,
            mediaId = 30,
            title = "Inception",
            sourceLanguage = "en",
            targetLanguage = "pt-BR",
            status = "Failed",
        )
        assertTrue(api.cancelRequest(baseUrl, cfg, sample) is ApiResult.Success)
        assertEquals("/api/translationRequest/cancel", server.takeRequest().path)

        assertTrue(api.retryRequest(baseUrl, cfg, sample) is ApiResult.Success)
        assertEquals("/api/translationRequest/retry", server.takeRequest().path)

        assertTrue(api.syncLibraries(baseUrl, cfg) is ApiResult.Success)
        assertEquals("/api/schedule/job/index/movies", server.takeRequest().path)
        assertEquals("/api/schedule/job/index/shows", server.takeRequest().path)
    }
}
