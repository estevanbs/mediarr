package com.mediarr.app

import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceStatus
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.core.model.SonarrSeries
import com.mediarr.app.data.api.BazarrApiClient
import com.mediarr.app.data.api.DownloadClientApi
import com.mediarr.app.data.api.JellyfinApiClient
import com.mediarr.app.data.api.JellyseerrApiClient
import com.mediarr.app.data.api.LingarrApiClient
import com.mediarr.app.data.api.ProwlarrApiClient
import com.mediarr.app.data.api.RadarrApiClient
import com.mediarr.app.data.api.ServiceHealthChecker
import com.mediarr.app.data.api.SonarrApiClient
import com.mediarr.app.ui.UiStateCache
import com.mediarr.app.ui.dashboard.HomeHubSection
import com.mediarr.app.ui.dashboard.resolveHomeHubActiveSection
import com.mediarr.app.ui.dashboard.resolveJellyfinCardTargetSection
import com.mediarr.app.ui.dashboard.shouldShowContextualJellyfinWebUi
import com.mediarr.app.ui.shouldRedirectDisabledTopLevel
import com.mediarr.app.ui.shouldShowBottomNav
import com.mediarr.app.ui.visibleTopLevelRoutes
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class ServiceHealthCheckerAndNavigationTest {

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

    private fun buildChecker(): ServiceHealthChecker = ServiceHealthChecker(
        jellyfinApi = JellyfinApiClient({ okHttp }),
        jellyseerrApi = JellyseerrApiClient({ okHttp }),
        sonarrApi = SonarrApiClient({ okHttp }),
        radarrApi = RadarrApiClient({ okHttp }),
        bazarrApi = BazarrApiClient({ okHttp }),
        prowlarrApi = ProwlarrApiClient({ okHttp }),
        lingarrApi = LingarrApiClient({ okHttp }),
        downloadApi = DownloadClientApi({ okHttp }),
    )

    @Test
    fun healthCheckerVerifiesAllEightServicesOnlineAuthAndUnconfiguredStates() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val p = request.path.orEmpty()
                return when {
                    p == "/System/Info/Public" -> MockResponse().setBody("""{"ServerName":"JF","Version":"10.10"}""")
                    p.startsWith("/Users/u1/Views") -> MockResponse().setBody("""{"Items":[]}""")
                    p == "/api/v1/status" -> MockResponse().setBody("""{"version":"2.7.3"}""")
                    p == "/api/v3/system/status" -> MockResponse().setBody("""{"version":"4.0.20"}""")
                    p == "/api/system/status" -> MockResponse().setBody("""{"data":{"bazarr_version":"1.6.3"}}""")
                    p == "/api/v1/system/status" -> MockResponse().setBody("""{"version":"1.28"}""")
                    p == "/api/version" -> MockResponse().setBody("""{"currentVersion":"1.2.0"}""")
                    p == "/api/translationRequest/active" -> MockResponse().setBody("[]")
                    p == "/api/v2/app/version" -> MockResponse().setBody("v5.0.3")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val allEnabled = ServiceType.entries.fold(ServerConfig()) { acc, svc ->
            acc.withServiceUpdate(svc) {
                it.copy(
                    enabled = true,
                    customBaseUrl = baseUrl,
                    apiKey = "k",
                    accessToken = if (svc == ServiceType.JELLYFIN) "tok" else "",
                    userId = if (svc == ServiceType.JELLYFIN) "u1" else "",
                )
            }
        }

        val checker = buildChecker()
        val results = checker.checkAll(allEnabled)
        assertEquals(ServiceType.entries.toSet(), results.keys)
        ServiceType.entries.forEach { svc ->
            assertEquals("Expected $svc ONLINE", ServiceStatus.ONLINE, results[svc]?.status)
        }
        assertEquals("JF • 10.10", results[ServiceType.JELLYFIN]?.version)
        assertEquals("v1.2.0", results[ServiceType.LINGARR]?.version)

        val disabledHealth = checker.checkOne(
            allEnabled.withServiceUpdate(ServiceType.SONARR) { it.copy(enabled = false) },
            ServiceType.SONARR,
        )
        assertEquals(ServiceStatus.UNCONFIGURED, disabledHealth.status)
        assertEquals("Disabled", disabledHealth.detail)

        val noHostHealth = checker.checkOne(ServerConfig(tailscaleHost = ""), ServiceType.SONARR)
        assertEquals(ServiceStatus.UNCONFIGURED, noHostHealth.status)
        assertEquals("Set Tailscale host or URL", noHostHealth.detail)
    }

    @Test
    fun healthCheckerSurfacesAuthErrorsAndUnreachable() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val p = request.path.orEmpty()
                return when {
                    p == "/System/Info/Public" -> MockResponse().setBody("""{"ServerName":"JF","Version":"10.10"}""")
                    p.startsWith("/Users") -> MockResponse().setResponseCode(401)
                    p == "/api/version" -> MockResponse().setBody("""{"currentVersion":"1.2.0"}""")
                    p == "/api/translationRequest/active" -> MockResponse().setResponseCode(401)
                    else -> MockResponse().setResponseCode(500)
                }
            }
        }

        val checker = buildChecker()
        val cfg = ServerConfig()
            .withServiceUpdate(ServiceType.JELLYFIN) { it.copy(customBaseUrl = baseUrl, apiKey = "bad") }
            .withServiceUpdate(ServiceType.LINGARR) { it.copy(enabled = true, customBaseUrl = baseUrl, apiKey = "bad") }
            .withServiceUpdate(ServiceType.RADARR) { it.copy(customBaseUrl = baseUrl, apiKey = "k") }

        assertEquals(ServiceStatus.AUTH_ERROR, checker.checkOne(cfg, ServiceType.JELLYFIN).status)
        assertEquals(ServiceStatus.AUTH_ERROR, checker.checkOne(cfg, ServiceType.LINGARR).status)
        assertEquals(ServiceStatus.UNREACHABLE, checker.checkOne(cfg, ServiceType.RADARR).status)
    }

    @Test
    fun topLevelNavigationHidesDisabledTabsAndRedirectsSafely() {
        val allTop = setOf("home", "discover", "arr", "downloads")

        val defaults = ServerConfig()
        val defaultRoutes = visibleTopLevelRoutes(defaults)
        assertEquals(listOf("home", "discover", "arr", "downloads"), defaultRoutes)
        assertTrue(shouldShowBottomNav("home", allTop, defaultRoutes))
        assertFalse(shouldShowBottomNav("settings", allTop, defaultRoutes))
        assertFalse(shouldRedirectDisabledTopLevel("discover", allTop, defaultRoutes))

        val onlyLingarr = ServiceType.entries.fold(defaults) { acc, svc ->
            acc.withServiceUpdate(svc) { it.copy(enabled = svc == ServiceType.LINGARR) }
        }
        val lingarrRoutes = visibleTopLevelRoutes(onlyLingarr)
        assertEquals(listOf("home", "arr"), lingarrRoutes)
        assertTrue(shouldShowBottomNav("arr", allTop, lingarrRoutes))
        assertTrue(shouldRedirectDisabledTopLevel("discover", allTop, lingarrRoutes))
        assertTrue(shouldRedirectDisabledTopLevel("downloads", allTop, lingarrRoutes))
        assertFalse(shouldRedirectDisabledTopLevel("settings", allTop, lingarrRoutes))

        val noneEnabled = ServiceType.entries.fold(defaults) { acc, svc ->
            acc.withServiceUpdate(svc) { it.copy(enabled = false) }
        }
        val noneRoutes = visibleTopLevelRoutes(noneEnabled)
        assertEquals(listOf("home"), noneRoutes)
        assertFalse(shouldShowBottomNav("home", allTop, noneRoutes))
        assertTrue(shouldRedirectDisabledTopLevel("arr", allTop, noneRoutes))
    }

    @Test
    fun homeHubSectionStateKeyRoundTripAndRoutingHelpers() {
        val sections = listOf(
            HomeHubSection.ForYou,
            HomeHubSection.Offline,
            HomeHubSection.Favorites,
            HomeHubSection.Collections,
            HomeHubSection.JellyfinSignIn,
            HomeHubSection.Library("lib-movies-42"),
        )
        sections.forEach { section ->
            assertEquals(section, HomeHubSection.fromStateKey(section.toStateKey()))
        }
        assertEquals(HomeHubSection.ForYou, HomeHubSection.fromStateKey(null))
        assertEquals(HomeHubSection.ForYou, HomeHubSection.fromStateKey(""))
        assertEquals(HomeHubSection.ForYou, HomeHubSection.fromStateKey("lib:"))
        assertEquals(HomeHubSection.ForYou, HomeHubSection.fromStateKey("unknown"))

        val available = listOf(
            HomeHubSection.ForYou,
            HomeHubSection.Offline,
            HomeHubSection.Library("movies"),
            HomeHubSection.Favorites,
        )
        assertEquals(
            HomeHubSection.Library("movies"),
            resolveHomeHubActiveSection(HomeHubSection.Library("movies"), available),
        )
        assertEquals(
            HomeHubSection.ForYou,
            resolveHomeHubActiveSection(HomeHubSection.Library("deleted"), available),
        )

        assertEquals(
            HomeHubSection.Library("movies"),
            resolveJellyfinCardTargetSection(hasAuth = true, firstLibraryId = "movies"),
        )
        assertEquals(
            HomeHubSection.Favorites,
            resolveJellyfinCardTargetSection(hasAuth = true, firstLibraryId = null),
        )
        assertEquals(
            HomeHubSection.JellyfinSignIn,
            resolveJellyfinCardTargetSection(hasAuth = false, firstLibraryId = "movies"),
        )

        assertFalse(shouldShowContextualJellyfinWebUi(hasBaseUrl = true, activeSection = HomeHubSection.ForYou))
        assertFalse(shouldShowContextualJellyfinWebUi(hasBaseUrl = true, activeSection = HomeHubSection.Offline))
        assertFalse(shouldShowContextualJellyfinWebUi(hasBaseUrl = false, activeSection = HomeHubSection.Favorites))
        assertTrue(shouldShowContextualJellyfinWebUi(hasBaseUrl = true, activeSection = HomeHubSection.Favorites))
        assertTrue(shouldShowContextualJellyfinWebUi(hasBaseUrl = true, activeSection = HomeHubSection.Collections))
        assertTrue(shouldShowContextualJellyfinWebUi(hasBaseUrl = true, activeSection = HomeHubSection.Library("movies")))
        assertTrue(shouldShowContextualJellyfinWebUi(hasBaseUrl = true, activeSection = HomeHubSection.JellyfinSignIn))
    }

    @Test
    fun uiStateCachePersistsToDiskAndHandlesCorruptJson() {
        val dir = createTempDirectory("mediarr_cache_test").toFile()
        try {
            val cacheFile = File(dir, "cache.json")
            val cache1 = UiStateCache(cacheFile)
            cache1.dashboardResumeItems = listOf(JellyfinItem(id = "m1", name = "Tampopo", type = "Movie"))
            cache1.sonarrSeries = listOf(SonarrSeries(id = 1, title = "Dark"))
            cache1.jellyfinItemsByKey["latest|"] = listOf(JellyfinItem(id = "m2", name = "Dune", type = "Movie"))
            cache1.persistNow()

            val cache2 = UiStateCache(cacheFile)
            assertEquals("Tampopo", cache2.dashboardResumeItems.single().name)
            assertEquals("Dark", cache2.sonarrSeries?.single()?.title)
            assertEquals("Dune", cache2.jellyfinItemsByKey["latest|"]?.single()?.name)

            cacheFile.writeText("{corrupt json")
            val cache3 = UiStateCache(cacheFile)
            assertTrue(cache3.dashboardResumeItems.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }
}
