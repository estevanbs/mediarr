package com.mediarr.app

import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.OfflineDownloadQuality
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.JellyfinApiClient
import com.mediarr.app.data.offline.OfflineDownloadManager
import com.mediarr.app.data.offline.OfflineDownloadStatus
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class OfflineDownloadManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var okHttp: OkHttpClient
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        okHttp = OkHttpClient.Builder()
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
        baseUrl = server.url("").toString().trimEnd('/')
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun cancelInFlightDownloadStopsStreamCleansPartFilesAndNeverResurrects() {
        val storageDir = tempFolder.newFolder("offline_cancel_test")
        val payload = ByteArray(2 * 1024 * 1024) { 0x42 } // 2 MB throttled stream

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("/PlaybackInfo") -> MockResponse().setBody(
                        """{"MediaSources":[{"Id":"src1","MediaStreams":[]}],"PlaySessionId":"ps1"}"""
                    )
                    path.contains("/Images/Primary") -> MockResponse().setResponseCode(404)
                    path.contains("/Videos/") -> MockResponse()
                        .setBody(Buffer().write(payload))
                        .throttleBody(32 * 1024, 150, TimeUnit.MILLISECONDS)
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val api = JellyfinApiClient({ okHttp })
        val manager = OfflineDownloadManager(storageDir, { okHttp }, api)
        val cfg = ServiceEndpointConfig(port = 8096, accessToken = "tok", userId = "usr1")
        val item = JellyfinItem(id = "movie-cancel-1", name = "Slow Movie", type = "Movie")

        manager.startDownload(baseUrl, cfg, item)

        // Wait until download has started writing bytes
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            val cur = manager.getEntry(item.id)
            if (cur != null && cur.downloadedBytes > 0L) break
            Thread.sleep(50L)
        }
        assertEquals(OfflineDownloadStatus.DOWNLOADING, manager.getEntry(item.id)?.status)

        // Cancel in-flight download
        manager.cancelOrDelete(item.id)
        assertNull(manager.getEntry(item.id))

        // Wait longer than the 350ms progress emission interval to prove it NEVER resurrects
        Thread.sleep(900L)
        assertNull(manager.getEntry(item.id))
        assertFalse(File(storageDir, "movie-cancel-1.part").exists())
        assertFalse(File(storageDir, "movie-cancel-1.mkv").exists())
    }

    @Test
    fun completedDownloadPersistsAndCanBeDeletedCleanly() {
        val storageDir = tempFolder.newFolder("offline_complete_test")
        val videoBytes = ByteArray(16 * 1024) { 0x1A }
        val posterBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        val vttBytes = "WEBVTT\n\n00:00:01.000 --> 00:00:03.000\nHello\n".toByteArray()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("/PlaybackInfo") -> MockResponse().setBody(
                        """{"MediaSources":[{"Id":"src1","MediaStreams":[{"Index":2,"Type":"Subtitle","Language":"por","DisplayTitle":"Portuguese","IsDefault":true}]}]}"""
                    )
                    path.contains("/Images/Primary") -> MockResponse().setBody(Buffer().write(posterBytes))
                    path.contains("/Subtitles/2/0/Stream.vtt") -> MockResponse().setBody(Buffer().write(vttBytes))
                    path.contains("/Videos/") -> MockResponse().setBody(Buffer().write(videoBytes))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val api = JellyfinApiClient({ okHttp })
        val manager = OfflineDownloadManager(storageDir, { okHttp }, api)
        val cfg = ServiceEndpointConfig(port = 8096, accessToken = "tok", userId = "usr1")
        val item = JellyfinItem(id = "ep-101", name = "Pilot", type = "Episode", seriesName = "Test Show", parentIndexNumber = 1, indexNumber = 1)

        manager.startDownload(baseUrl, cfg, item)

        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            if (manager.getEntry(item.id)?.status == OfflineDownloadStatus.COMPLETED) break
            Thread.sleep(50L)
        }

        val completed = manager.getEntry(item.id)
        assertNotNull(completed)
        assertEquals(OfflineDownloadStatus.COMPLETED, completed?.status)
        assertEquals(videoBytes.size.toLong(), completed?.totalBytes)
        assertTrue(File(completed!!.localVideoPath).exists())
        assertTrue(File(completed.localPosterPath!!).exists())
        assertTrue(File(completed.localSubtitlePath!!).exists())

        // Delete removes files and entry
        manager.cancelOrDelete(item.id)
        assertNull(manager.getEntry(item.id))
        assertFalse(File(completed.localVideoPath).exists())
        assertFalse(File(completed.localPosterPath!!).exists())
        assertFalse(File(completed.localSubtitlePath!!).exists())
    }

    @Test
    fun downloadsMultipleSubtitlesAndSupportsSeasonBatchDownload() {
        val storageDir = tempFolder.newFolder("offline_batch_multi_sub")
        val videoBytes = ByteArray(8 * 1024) { 0x2B }
        val vttPt = "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nOlá\n".toByteArray()
        val vttEn = "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nHello\n".toByteArray()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("/PlaybackInfo") -> MockResponse().setBody(
                        """{"MediaSources":[{"Id":"src1","MediaStreams":[
                            {"Index":2,"Type":"Subtitle","Language":"por","DisplayTitle":"Portuguese","IsExternal":true,"IsTextSubtitleStream":true},
                            {"Index":3,"Type":"Subtitle","Language":"eng","DisplayTitle":"English","IsExternal":true,"IsTextSubtitleStream":true}
                        ]}]}"""
                    )
                    path.contains("/Images/Primary") -> MockResponse().setResponseCode(404)
                    path.contains("/Subtitles/2/0/Stream.vtt") -> MockResponse().setBody(Buffer().write(vttPt))
                    path.contains("/Subtitles/3/0/Stream.vtt") -> MockResponse().setBody(Buffer().write(vttEn))
                    path.contains("/Videos/") -> MockResponse().setBody(Buffer().write(videoBytes))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val api = JellyfinApiClient({ okHttp })
        val manager = OfflineDownloadManager(storageDir, { okHttp }, api)
        val cfg = ServiceEndpointConfig(port = 8096, accessToken = "tok", userId = "usr1")
        val ep1 = JellyfinItem(id = "s1e1", name = "Ep 1", type = "Episode", seriesName = "Show", parentIndexNumber = 1, indexNumber = 1)
        val ep2 = JellyfinItem(id = "s1e2", name = "Ep 2", type = "Episode", seriesName = "Show", parentIndexNumber = 1, indexNumber = 2)

        val started = manager.startBatchDownload(baseUrl, cfg, listOf(ep1, ep2), preferredSubLang = "eng")
        assertEquals(2, started)

        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            if (manager.completedList().size == 2) break
            Thread.sleep(50L)
        }
        assertEquals(2, manager.completedList().size)

        // Calling batch download again skips already-completed items
        assertEquals(0, manager.startBatchDownload(baseUrl, cfg, listOf(ep1, ep2)))

        val entry = manager.getEntry("s1e1")!!
        val subs = entry.effectiveSubtitles()
        assertEquals(2, subs.size)
        assertEquals("eng", subs[0].language)
        assertEquals("por", subs[1].language)
        assertTrue(subs.all { File(it.path).exists() })

        manager.cancelOrDelete("s1e1")
        assertTrue(subs.none { File(it.path).exists() })
    }

    @Test
    fun recordsOfflineProgressSyncsToJellyfinAndAutoDeletesWatched() = runTest {
        val storageDir = tempFolder.newFolder("offline_progress_sync")
        val videoBytes = ByteArray(4 * 1024) { 0x3C }
        var playedReported = false

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("/PlaybackInfo") -> MockResponse().setBody(
                        """{"MediaSources":[{"Id":"src1","MediaStreams":[]}]}"""
                    )
                    path.contains("/Videos/") -> MockResponse().setBody(Buffer().write(videoBytes))
                    path.contains("/PlayedItems/mov-sync") && request.method == "POST" -> {
                        playedReported = true
                        MockResponse().setBody("{}")
                    }
                    path.contains("/Sessions/Playing/Stopped") -> MockResponse().setBody("{}")
                    path.endsWith("/Sessions/Playing") -> MockResponse().setResponseCode(204)
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val api = JellyfinApiClient({ okHttp })
        val manager = OfflineDownloadManager(storageDir, { okHttp }, api)
        val cfg = ServiceEndpointConfig(port = 8096, accessToken = "tok", userId = "usr1")
        val item = JellyfinItem(id = "mov-sync", name = "Sync Movie", type = "Movie")
        manager.startDownload(baseUrl, cfg, item)

        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            if (manager.getEntry(item.id)?.status == OfflineDownloadStatus.COMPLETED) break
            Thread.sleep(50L)
        }
        assertEquals(OfflineDownloadStatus.COMPLETED, manager.getEntry(item.id)?.status)

        // Mid-way progress
        manager.recordOfflinePlaybackProgress(item.id, positionMs = 30_000L, durationMs = 100_000L)
        val mid = manager.getEntry(item.id)!!
        assertEquals(30_000L, mid.lastPositionMs)
        assertTrue(mid.pendingProgressSync)
        assertFalse(mid.watchedOffline)

        val serverCfg = ServerConfig(
            autoDeleteWatchedOffline = true,
        ).withServiceUpdate(ServiceType.JELLYFIN) {
            it.copy(customBaseUrl = baseUrl, accessToken = "tok", userId = "usr1")
        }
        assertEquals(1, manager.syncPendingProgress(serverCfg))
        assertFalse(manager.getEntry(item.id)!!.pendingProgressSync)

        // Finished (>= 90%) -> marks played on Jellyfin & auto-deletes local copy
        manager.recordOfflinePlaybackProgress(item.id, positionMs = 95_000L, durationMs = 100_000L)
        assertTrue(manager.getEntry(item.id)!!.watchedOffline)
        assertEquals(1, manager.syncPendingProgress(serverCfg))
        assertTrue(playedReported)
        assertNull(manager.getEntry(item.id))

        manager.clearAllCompleted()
        assertTrue(manager.completedList().isEmpty())
    }

    @Test
    fun parallelRangeDownloadReassemblesExactPayloadAndCleansManifest() {
        val storageDir = tempFolder.newFolder("offline_parallel_chunks")
        val payload = ByteArray(256 * 1024) { idx -> ((idx * 31 + 17) and 0xFF).toByte() }
        val requestedRanges = CopyOnWriteArrayList<String>()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("/PlaybackInfo") -> MockResponse().setBody(
                        """{"MediaSources":[{"Id":"src-par","Size":${payload.size},"MediaStreams":[]}]}"""
                    )
                    path.contains("/Images/Primary") -> MockResponse().setResponseCode(404)
                    path.contains("/Videos/") -> {
                        val rangeHeader = request.getHeader("Range")
                        if (rangeHeader != null) requestedRanges.add(rangeHeader)
                        serveByteRange(payload, rangeHeader)
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val api = JellyfinApiClient({ okHttp })
        val manager = OfflineDownloadManager(
            storageDir = storageDir,
            clientProvider = { okHttp },
            jellyfinApi = api,
            parallelChunkCount = 4,
            parallelMinBytes = 64 * 1024L,
        )
        val cfg = ServiceEndpointConfig(port = 8096, accessToken = "tok", userId = "usr1")
        val item = JellyfinItem(id = "par-movie-1", name = "Parallel Movie", type = "Movie")

        manager.startDownload(baseUrl, cfg, item)

        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            if (manager.getEntry(item.id)?.status == OfflineDownloadStatus.COMPLETED) break
            Thread.sleep(40L)
        }

        val completed = manager.getEntry(item.id)
        assertNotNull(completed)
        assertEquals(OfflineDownloadStatus.COMPLETED, completed?.status)
        assertEquals(payload.size.toLong(), completed?.totalBytes)
        // 1 probe (bytes=0-0) + 4 parallel chunk requests
        assertEquals(5, requestedRanges.size)
        assertTrue(requestedRanges.contains("bytes=0-0"))
        assertArrayEquals(payload, File(completed!!.localVideoPath).readBytes())
        assertFalse(File(storageDir, "par-movie-1.part").exists())
        assertFalse(File(storageDir, "par-movie-1.chunks").exists())
    }

    @Test
    fun failedParallelDownloadPreservesChunksAndResumesOnlyMissingRanges() {
        val storageDir = tempFolder.newFolder("offline_parallel_resume")
        val payload = ByteArray(256 * 1024) { idx -> ((idx * 13 + 7) and 0xFF).toByte() }
        val failChunkTwo = AtomicBoolean(true)
        val otherChunksServed = AtomicInteger(0)
        val retryRanges = CopyOnWriteArrayList<String>()
        val recordingRetry = AtomicBoolean(false)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("/PlaybackInfo") -> MockResponse().setBody(
                        """{"MediaSources":[{"Id":"src-res","Size":${payload.size},"MediaStreams":[]}]}"""
                    )
                    path.contains("/Images/Primary") -> MockResponse().setResponseCode(404)
                    path.contains("/Videos/") -> {
                        val rangeHeader = request.getHeader("Range")
                        if (recordingRetry.get() && rangeHeader != null) {
                            retryRanges.add(rangeHeader)
                        }
                        if (failChunkTwo.get() && rangeHeader == "bytes=131072-196607") {
                            // Delay error slightly so sibling chunks write & persist progress first
                            MockResponse()
                                .setHeadersDelay(250, TimeUnit.MILLISECONDS)
                                .setResponseCode(500)
                        } else {
                            if (rangeHeader != null && rangeHeader != "bytes=0-0") {
                                otherChunksServed.incrementAndGet()
                            }
                            serveByteRange(payload, rangeHeader)
                        }
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val api = JellyfinApiClient({ okHttp })
        val manager = OfflineDownloadManager(
            storageDir = storageDir,
            clientProvider = { okHttp },
            jellyfinApi = api,
            parallelChunkCount = 4,
            parallelMinBytes = 64 * 1024L,
        )
        val cfg = ServiceEndpointConfig(port = 8096, accessToken = "tok", userId = "usr1")
        val item = JellyfinItem(id = "res-movie-1", name = "Resumable Movie", type = "Movie")

        manager.startDownload(baseUrl, cfg, item)

        val failDeadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < failDeadline) {
            if (manager.getEntry(item.id)?.status == OfflineDownloadStatus.FAILED) break
            Thread.sleep(40L)
        }
        val failed = manager.getEntry(item.id)
        assertEquals(OfflineDownloadStatus.FAILED, failed?.status)
        assertTrue(File(storageDir, "res-movie-1.part").exists())
        assertTrue(File(storageDir, "res-movie-1.chunks").exists())

        // Allow chunk 2 to succeed and retry
        failChunkTwo.set(false)
        recordingRetry.set(true)
        manager.retryDownload(baseUrl, cfg, item.id)

        val okDeadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < okDeadline) {
            if (manager.getEntry(item.id)?.status == OfflineDownloadStatus.COMPLETED) break
            Thread.sleep(40L)
        }

        val completed = manager.getEntry(item.id)
        assertEquals(OfflineDownloadStatus.COMPLETED, completed?.status)
        assertArrayEquals(payload, File(completed!!.localVideoPath).readBytes())
        // On retry, existing manifest was reused: no extra probe, and fewer than 4 chunks re-downloaded
        assertFalse(retryRanges.contains("bytes=0-0"))
        assertTrue(retryRanges.contains("bytes=131072-196607"))
        assertTrue("Expected retry to skip completed chunks, got: $retryRanges", retryRanges.size < 4)
        assertFalse(File(storageDir, "res-movie-1.chunks").exists())
    }

    @Test
    fun transcodedDownloadQualityUsesStreamMp4WithTargetBitrate() {
        val storageDir = tempFolder.newFolder("offline_transcode_720p")
        val mp4Payload = ByteArray(32 * 1024) { 0x5A }
        val capturedPaths = CopyOnWriteArrayList<String>()
        val capturedRangeHeaders = CopyOnWriteArrayList<String>()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("/PlaybackInfo") -> MockResponse().setBody(
                        """{"MediaSources":[{"Id":"src-tc","Size":5000000000,"MediaStreams":[]}]}"""
                    )
                    path.contains("/Images/Primary") -> MockResponse().setResponseCode(404)
                    path.contains("/Videos/") -> {
                        capturedPaths.add(path)
                        request.getHeader("Range")?.let { capturedRangeHeaders.add(it) }
                        MockResponse().setBody(Buffer().write(mp4Payload))
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val api = JellyfinApiClient({ okHttp })
        val manager = OfflineDownloadManager(storageDir, { okHttp }, api)
        val cfg = ServiceEndpointConfig(port = 8096, accessToken = "tok", userId = "usr1")
        val item = JellyfinItem(id = "tc-movie-1", name = "Big 4K Movie", type = "Movie")

        manager.startDownload(baseUrl, cfg, item, downloadQuality = OfflineDownloadQuality.Q720P)

        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            if (manager.getEntry(item.id)?.status == OfflineDownloadStatus.COMPLETED) break
            Thread.sleep(40L)
        }

        val completed = manager.getEntry(item.id)
        assertNotNull(completed)
        assertEquals(OfflineDownloadStatus.COMPLETED, completed?.status)
        assertEquals("720p", completed?.downloadQuality)
        assertEquals(720, completed?.videoHeight)
        assertEquals("h264", completed?.videoCodec)
        assertTrue(completed!!.localVideoPath.endsWith(".mp4"))
        assertTrue(capturedRangeHeaders.isEmpty())
        assertEquals(1, capturedPaths.size)
        val urlPath = capturedPaths.first()
        assertTrue(urlPath.contains("/stream.mp4"))
        assertTrue(urlPath.contains("static=false"))
        assertTrue(urlPath.contains("VideoBitRate=3000000"))
        assertTrue(urlPath.contains("MaxWidth=1280"))
    }

    @Test
    fun batchDownloadRespectsMaxConcurrentDownloadLimit() {
        val storageDir = tempFolder.newFolder("offline_concurrency_cap")
        val payload = ByteArray(16 * 1024) { 0x11 }
        val inFlight = AtomicInteger(0)
        val peakInFlight = AtomicInteger(0)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("/PlaybackInfo") -> MockResponse().setBody(
                        """{"MediaSources":[{"Id":"src-cap","Size":${payload.size},"MediaStreams":[]}]}"""
                    )
                    path.contains("/Images/Primary") -> MockResponse().setResponseCode(404)
                    path.contains("/Videos/") -> {
                        val current = inFlight.incrementAndGet()
                        peakInFlight.accumulateAndGet(current, Math::max)
                        Thread.sleep(200L)
                        inFlight.decrementAndGet()
                        MockResponse().setBody(Buffer().write(payload))
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val api = JellyfinApiClient({ okHttp })
        val manager = OfflineDownloadManager(
            storageDir = storageDir,
            clientProvider = { okHttp },
            jellyfinApi = api,
            maxConcurrentDownloads = 2,
        )
        val cfg = ServiceEndpointConfig(port = 8096, accessToken = "tok", userId = "usr1")
        val episodes = (1..4).map { idx ->
            JellyfinItem(
                id = "cap-ep-$idx",
                name = "Ep $idx",
                type = "Episode",
                seriesName = "Queue Show",
                parentIndexNumber = 1,
                indexNumber = idx,
            )
        }

        assertEquals(4, manager.startBatchDownload(baseUrl, cfg, episodes))

        val deadline = System.currentTimeMillis() + 8_000L
        while (System.currentTimeMillis() < deadline) {
            if (manager.completedList().size == 4) break
            Thread.sleep(50L)
        }

        assertEquals(4, manager.completedList().size)
        assertTrue("Expected peak concurrent downloads <= 2, was ${peakInFlight.get()}", peakInFlight.get() <= 2)
    }

    private fun serveByteRange(payload: ByteArray, rangeHeader: String?): MockResponse {
        if (rangeHeader == null || !rangeHeader.startsWith("bytes=")) {
            return MockResponse()
                .setResponseCode(200)
                .setHeader("Accept-Ranges", "bytes")
                .setBody(Buffer().write(payload))
        }
        val spec = rangeHeader.removePrefix("bytes=").trim()
        val parts = spec.split('-')
        val start = parts[0].toLong().coerceIn(0L, payload.size - 1L)
        val end = parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.toLong()?.coerceIn(start, payload.size - 1L)
            ?: (payload.size - 1L)
        val len = (end - start + 1L).toInt()
        val slice = payload.copyOfRange(start.toInt(), start.toInt() + len)
        return MockResponse()
            .setResponseCode(206)
            .setHeader("Accept-Ranges", "bytes")
            .setHeader("Content-Range", "bytes $start-$end/${payload.size}")
            .setBody(Buffer().write(slice))
    }
}
