package com.mediarr.app.data.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyfinMediaSource
import com.mediarr.app.core.model.JellyfinMediaStream
import com.mediarr.app.core.model.JellyfinUserData
import com.mediarr.app.core.model.OfflineDownloadQuality
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiJson
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.api.JellyfinApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

@Serializable
enum class OfflineDownloadStatus {
    DOWNLOADING,
    COMPLETED,
    FAILED,
}

@Serializable
data class OfflineSubtitleFile(
    val path: String,
    val label: String,
    val language: String = "",
)

@Serializable
data class OfflineMediaEntry(
    val itemId: String,
    val title: String,
    val subtitle: String = "",
    val mediaType: String = "Movie",
    val seriesName: String? = null,
    val seriesId: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val productionYear: Int? = null,
    val runTimeTicks: Long? = null,
    val overview: String? = null,
    val communityRating: Double? = null,
    val genres: List<String> = emptyList(),
    val container: String? = null,
    val videoCodec: String? = null,
    val videoHeight: Int? = null,
    val audioLanguages: List<String> = emptyList(),
    val localVideoPath: String,
    val localPosterPath: String? = null,
    val localSubtitlePath: String? = null,
    val localSubtitleLabel: String? = null,
    val localSubtitles: List<OfflineSubtitleFile> = emptyList(),
    val mediaSourceId: String? = null,
    val downloadQuality: String = OfflineDownloadQuality.ORIGINAL.key,
    val lastPositionMs: Long = 0L,
    val pendingProgressSync: Boolean = false,
    val watchedOffline: Boolean = false,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val status: OfflineDownloadStatus = OfflineDownloadStatus.DOWNLOADING,
    val errorMessage: String? = null,
    val downloadedAtMs: Long = 0L,
) {
    val progress: Float
        get() = when {
            status == OfflineDownloadStatus.COMPLETED -> 1f
            totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    fun effectiveSubtitles(): List<OfflineSubtitleFile> {
        val multi = localSubtitles.filter { File(it.path).exists() }
        if (multi.isNotEmpty()) return multi
        val single = localSubtitlePath?.takeIf { it.isNotBlank() && File(it).exists() } ?: return emptyList()
        return listOf(OfflineSubtitleFile(path = single, label = localSubtitleLabel ?: "Subtitle"))
    }

    fun toOfflineJellyfinItem(): JellyfinItem {
        val resolvedName = if (!seriesName.isNullOrBlank()) {
            subtitle.takeIf { it.contains(" • ") }?.substringAfter(" • ")?.trim().orEmpty().ifBlank { title }
        } else {
            title
        }
        val streams = buildList {
            if (!videoCodec.isNullOrBlank() || (videoHeight ?: 0) > 0) {
                add(
                    JellyfinMediaStream(
                        index = 0,
                        type = "Video",
                        codec = videoCodec,
                        height = videoHeight,
                        isDefault = true,
                    ),
                )
            }
            audioLanguages.forEachIndexed { idx, lang ->
                add(
                    JellyfinMediaStream(
                        index = idx + 1,
                        type = "Audio",
                        language = lang,
                        isDefault = idx == 0,
                    ),
                )
            }
            effectiveSubtitles().forEachIndexed { idx, sub ->
                add(
                    JellyfinMediaStream(
                        index = idx + 10,
                        type = "Subtitle",
                        language = sub.language.ifBlank { null },
                        displayTitle = sub.label,
                        isExternal = true,
                    ),
                )
            }
        }
        val sourceSize = File(localVideoPath).takeIf { it.exists() && it.length() > 0L }?.length()
            ?: totalBytes.takeIf { it > 0L }
        val syntheticSource = JellyfinMediaSource(
            id = mediaSourceId ?: itemId,
            name = resolvedName,
            container = container ?: "mkv",
            size = sourceSize,
            mediaStreams = streams,
        )
        return JellyfinItem(
            id = itemId,
            name = resolvedName,
            type = mediaType.ifBlank { if (!seriesName.isNullOrBlank()) "Episode" else "Movie" },
            overview = overview,
            productionYear = productionYear,
            communityRating = communityRating,
            runTimeTicks = runTimeTicks,
            seriesName = seriesName,
            seriesId = seriesId,
            indexNumber = episodeNumber,
            parentIndexNumber = seasonNumber,
            genres = genres,
            userData = JellyfinUserData(
                playbackPositionTicks = lastPositionMs.coerceAtLeast(0L) * 10_000L,
                played = watchedOffline,
            ),
            mediaSources = listOf(syntheticSource),
        )
    }
}

fun isOnUnmeteredNetwork(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}

@Suppress("TooManyFunctions")
class OfflineDownloadManager internal constructor(
    private val storageDir: File,
    private val clientProvider: () -> OkHttpClient,
    private val jellyfinApi: JellyfinApiClient,
    private val onActiveDownloadsChanged: ((activeCount: Int) -> Unit)? = null,
    private val maxConcurrentDownloads: Int = DEFAULT_MAX_CONCURRENT_DOWNLOADS,
    parallelChunkCount: Int = ChunkedMediaDownloader.DEFAULT_PARALLEL_CHUNKS,
    parallelMinBytes: Long = ChunkedMediaDownloader.DEFAULT_PARALLEL_MIN_BYTES,
) {
    constructor(
        context: Context,
        clientProvider: () -> OkHttpClient,
        jellyfinApi: JellyfinApiClient,
    ) : this(
        storageDir = File(
            context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                ?: context.applicationContext.filesDir,
            "mediarr_offline",
        ).apply { mkdirs() },
        clientProvider = clientProvider,
        jellyfinApi = jellyfinApi,
        onActiveDownloadsChanged = { activeCount ->
            OfflineDownloadService.syncState(context.applicationContext, activeCount)
        },
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadSlots = Semaphore(permits = maxConcurrentDownloads.coerceAtLeast(1))
    private val chunkedDownloader = ChunkedMediaDownloader(
        clientProvider = clientProvider,
        parallelChunkCount = parallelChunkCount,
        parallelMinBytes = parallelMinBytes,
    )
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeCalls = ConcurrentHashMap<String, CopyOnWriteArrayList<Call>>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()
    private val indexLock = Any()

    init {
        storageDir.mkdirs()
    }

    private val indexFile: File = File(storageDir, "offline_index.json")

    private val _downloads = MutableStateFlow<Map<String, OfflineMediaEntry>>(emptyMap())
    val downloads: StateFlow<Map<String, OfflineMediaEntry>> = _downloads.asStateFlow()

    init {
        loadIndex()
    }

    fun getEntry(itemId: String): OfflineMediaEntry? = _downloads.value[itemId]

    fun completedList(): List<OfflineMediaEntry> =
        _downloads.value.values
            .filter { it.status == OfflineDownloadStatus.COMPLETED && File(it.localVideoPath).exists() }
            .sortedByDescending { it.downloadedAtMs }

    fun totalOfflineBytes(): Long =
        _downloads.value.values
            .filter { it.status == OfflineDownloadStatus.COMPLETED }
            .sumOf { File(it.localVideoPath).takeIf { f -> f.exists() }?.length() ?: it.totalBytes }

    fun availableStorageBytes(): Long = runCatching { storageDir.usableSpace }.getOrDefault(0L)

    fun recordOfflinePlaybackProgress(itemId: String, positionMs: Long, durationMs: Long) {
        val current = _downloads.value[itemId] ?: return
        val cleanPos = positionMs.coerceAtLeast(0L)
        val watched = current.watchedOffline || (durationMs > 0L && cleanPos >= (durationMs * 0.90).toLong())
        upsertEntry(
            current.copy(
                lastPositionMs = if (watched) 0L else cleanPos,
                pendingProgressSync = true,
                watchedOffline = watched,
            ),
            persist = true,
        )
    }

    suspend fun syncPendingProgress(config: ServerConfig): Int {
        val baseUrl = config.resolveBaseUrl(ServiceType.JELLYFIN) ?: return 0
        val svc = config.serviceConfig(ServiceType.JELLYFIN)
        val hasToken = svc.accessToken.isNotBlank() || svc.apiKey.isNotBlank()
        if (!svc.enabled || svc.userId.isBlank() || !hasToken) {
            return 0
        }
        val pending = _downloads.value.values.filter { it.pendingProgressSync }
        if (pending.isEmpty()) return 0

        var syncedCount = 0
        for (entry in pending) {
            val ticks = entry.lastPositionMs.coerceAtLeast(0L) * 10_000L
            val reportOk = if (entry.watchedOffline) {
                jellyfinApi.setPlayedStatus(baseUrl, svc, svc.userId, entry.itemId, played = true) is ApiResult.Success
            } else {
                val srcId = entry.mediaSourceId ?: entry.itemId
                val syncSessionId = "mediarr-offline-${entry.itemId}"
                jellyfinApi.reportPlaybackStart(
                    baseUrl = baseUrl,
                    config = svc,
                    itemId = entry.itemId,
                    mediaSourceId = srcId,
                    positionTicks = ticks,
                    playSessionId = syncSessionId,
                    isPaused = true,
                )
                jellyfinApi.reportPlaybackProgress(
                    baseUrl = baseUrl,
                    config = svc,
                    itemId = entry.itemId,
                    mediaSourceId = srcId,
                    positionTicks = ticks,
                    isPaused = true,
                    playSessionId = syncSessionId,
                    stopped = true,
                ) is ApiResult.Success
            }
            if (reportOk) {
                syncedCount++
                if (entry.watchedOffline && config.autoDeleteWatchedOffline) {
                    cancelOrDelete(entry.itemId)
                } else {
                    val latest = _downloads.value[entry.itemId]
                    if (latest != null) {
                        upsertEntry(latest.copy(pendingProgressSync = false), persist = true)
                    }
                }
            }
        }
        return syncedCount
    }

    fun clearAllCompleted() {
        val targets = _downloads.value.values
            .filter { it.status != OfflineDownloadStatus.DOWNLOADING }
            .map { it.itemId }
        targets.forEach { cancelOrDelete(it) }
    }

    fun retryDownload(
        baseUrl: String,
        svcConfig: ServiceEndpointConfig,
        itemId: String,
        preferredSubLang: String = "",
        downloadQuality: OfflineDownloadQuality? = null,
    ) {
        val existing = _downloads.value[itemId] ?: return
        val resolvedQuality = downloadQuality ?: OfflineDownloadQuality.fromKey(existing.downloadQuality)
        startDownload(
            baseUrl = baseUrl,
            svcConfig = svcConfig,
            item = existing.toOfflineJellyfinItem(),
            preferredSubLang = preferredSubLang,
            downloadQuality = resolvedQuality,
        )
    }

    @Suppress("LongMethod")
    fun startDownload(
        baseUrl: String,
        svcConfig: ServiceEndpointConfig,
        item: JellyfinItem,
        preferredSubLang: String = "",
        downloadQuality: OfflineDownloadQuality = OfflineDownloadQuality.ORIGINAL,
    ) {
        if (activeJobs[item.id]?.isActive == true) return
        val token = svcConfig.accessToken.ifBlank { svcConfig.apiKey }.trim()
        if (token.isBlank() || svcConfig.userId.isBlank()) return

        cancelledIds.remove(item.id)
        val safeId = sanitizeItemId(item.id)
        val videoFile = File(storageDir, "$safeId.${downloadQuality.fileExtension}")
        val posterFile = File(storageDir, "$safeId.jpg")
        val tmpFile = File(storageDir, "$safeId.part")
        val chunksFile = File(storageDir, "$safeId.chunks")

        val subtitleText = if (item.seriesName != null) {
            "S${item.parentIndexNumber ?: 0}E${item.indexNumber ?: 0} • ${item.name}"
        } else {
            item.productionYear?.toString().orEmpty()
        }

        val itemStreams = item.mediaSources.firstOrNull()?.mediaStreams.orEmpty()
        val itemVideo = itemStreams.firstOrNull { it.type.equals("Video", ignoreCase = true) }
        val itemAudioLangs = itemStreams
            .filter { it.type.equals("Audio", ignoreCase = true) }
            .mapNotNull { it.language?.trim()?.takeIf { l -> l.isNotEmpty() && !l.equals("und", ignoreCase = true) } }
            .distinct()

        val previous = _downloads.value[item.id]?.takeIf {
            it.status == OfflineDownloadStatus.FAILED && it.downloadQuality == downloadQuality.key
        }

        val initial = OfflineMediaEntry(
            itemId = item.id,
            title = item.seriesName ?: item.name,
            subtitle = subtitleText,
            mediaType = item.type,
            seriesName = item.seriesName,
            seriesId = item.seriesId,
            seasonNumber = item.parentIndexNumber,
            episodeNumber = item.indexNumber,
            productionYear = item.productionYear,
            runTimeTicks = item.runTimeTicks,
            overview = item.overview,
            communityRating = item.communityRating,
            genres = item.genres,
            container = if (downloadQuality.isTranscoded) "mp4" else item.mediaSources.firstOrNull()?.container,
            videoCodec = if (downloadQuality.isTranscoded) "h264" else itemVideo?.codec,
            videoHeight = downloadQuality.maxWidth?.let { targetHeightForWidth(it) } ?: itemVideo?.height,
            audioLanguages = itemAudioLangs,
            localVideoPath = videoFile.absolutePath,
            localPosterPath = previous?.localPosterPath,
            localSubtitlePath = previous?.localSubtitlePath,
            localSubtitleLabel = previous?.localSubtitleLabel,
            localSubtitles = previous?.localSubtitles.orEmpty(),
            mediaSourceId = previous?.mediaSourceId,
            downloadQuality = downloadQuality.key,
            totalBytes = previous?.totalBytes?.takeIf { it > 0L } ?: item.primaryFileSizeBytes ?: 0L,
            downloadedBytes = previous?.downloadedBytes ?: 0L,
            status = OfflineDownloadStatus.DOWNLOADING,
            downloadedAtMs = System.currentTimeMillis(),
        )
        upsertEntry(initial)

        val lastDownloadedBytes = AtomicLong(initial.downloadedBytes)
        val lastTotalBytes = AtomicLong(initial.totalBytes)

        val job = scope.launch {
            var enrichedEntry = initial
            try {
                ensureActive()
                checkNotCancelled(item.id)

                downloadSlots.withPermit {
                    ensureActive()
                    checkNotCancelled(item.id)

                    val pbRes = jellyfinApi.getPlaybackInfo(baseUrl, svcConfig, svcConfig.userId, item.id)
                    val source = (pbRes as? ApiResult.Success)?.data?.mediaSources?.firstOrNull()
                        ?: error((pbRes as? ApiResult.Error)?.message ?: "No playable source found")

                    val authHeader = jellyfinApi.buildAuthHeader(token)
                    val expectedSize = if (downloadQuality.isTranscoded) {
                        0L
                    } else {
                        source.size?.takeIf { it > 0L } ?: item.primaryFileSizeBytes ?: 0L
                    }
                    val srcVideo = source.mediaStreams.firstOrNull { it.type.equals("Video", ignoreCase = true) }
                    val srcAudioLangs = source.mediaStreams
                        .filter { it.type.equals("Audio", ignoreCase = true) }
                        .mapNotNull { it.language?.trim()?.takeIf { l -> l.isNotEmpty() && !l.equals("und", ignoreCase = true) } }
                        .distinct()

                    enrichedEntry = initial.copy(
                        container = if (downloadQuality.isTranscoded) "mp4" else (source.container ?: initial.container),
                        videoCodec = if (downloadQuality.isTranscoded) "h264" else (srcVideo?.codec ?: initial.videoCodec),
                        videoHeight = downloadQuality.maxWidth?.let { targetHeightForWidth(it) }
                            ?: srcVideo?.height ?: initial.videoHeight,
                        audioLanguages = srcAudioLangs.ifEmpty { initial.audioLanguages },
                        mediaSourceId = source.id,
                        totalBytes = expectedSize.takeIf { it > 0L } ?: initial.totalBytes,
                    )

                    // Download poster and up to 3 subtitles concurrently with the video stream
                    val posterDeferred = async(Dispatchers.IO) {
                        if (posterFile.exists() && posterFile.length() > 0L) {
                            posterFile.absolutePath
                        } else {
                            downloadOptionalFile(
                                url = jellyfinApi.buildPrimaryImageUrl(baseUrl, item.id, maxWidth = 480),
                                authHeader = authHeader,
                                target = posterFile,
                            )
                        }
                    }

                    val subCandidates = selectSubtitleStreamsForOffline(
                        streams = source.mediaStreams,
                        preferredSubLang = preferredSubLang,
                        maxTracks = 3,
                    )
                    val subsDeferred = async(Dispatchers.IO) {
                        subCandidates.mapIndexed { idx, stream ->
                            async(Dispatchers.IO) {
                                val target = File(storageDir, "${safeId}_sub_$idx.vtt")
                                val path = downloadOptionalFile(
                                    url = jellyfinApi.buildSubtitleVttUrl(baseUrl, item.id, source.id, stream.index, token),
                                    authHeader = authHeader,
                                    target = target,
                                )
                                if (path != null) {
                                    OfflineSubtitleFile(
                                        path = path,
                                        label = stream.displayTitle ?: stream.title ?: stream.language ?: "Subtitle ${idx + 1}",
                                        language = stream.language.orEmpty(),
                                    )
                                } else {
                                    null
                                }
                            }
                        }.awaitAll().filterNotNull()
                    }

                    val streamUrl = if (downloadQuality.isTranscoded) {
                        jellyfinApi.buildOfflineTranscodeUrl(
                            baseUrl = baseUrl,
                            itemId = item.id,
                            mediaSourceId = source.id,
                            token = token,
                            quality = downloadQuality,
                        )
                    } else {
                        jellyfinApi.buildDirectStreamUrl(baseUrl, item.id, source.id, token)
                    }

                    // If previous partial download used a different quality, wipe stale temp files first
                    if (previous == null && chunksFile.exists()) {
                        chunksFile.delete()
                        tmpFile.delete()
                    }

                    chunkedDownloader.download(
                        streamUrl = streamUrl,
                        authHeader = authHeader,
                        tmpFile = tmpFile,
                        chunksFile = chunksFile,
                        mediaSourceId = source.id,
                        qualityKey = downloadQuality.key,
                        expectedSize = expectedSize,
                        allowRangeAndParallel = !downloadQuality.isTranscoded,
                        registerCall = { call -> registerCall(item.id, call) },
                        unregisterCall = { call -> unregisterCall(item.id, call) },
                        checkCancelled = { checkNotCancelled(item.id) },
                        onProgress = { copied, total ->
                            lastDownloadedBytes.set(copied)
                            if (total > 0L) lastTotalBytes.set(total)
                            upsertEntry(
                                enrichedEntry.copy(
                                    totalBytes = total.takeIf { it > 0L } ?: enrichedEntry.totalBytes,
                                    downloadedBytes = copied,
                                    status = OfflineDownloadStatus.DOWNLOADING,
                                ),
                                persist = false,
                            )
                        },
                    )

                    ensureActive()
                    checkNotCancelled(item.id)

                    val savedPoster = posterDeferred.await()
                    val savedSubs = subsDeferred.await()
                    val primarySub = savedSubs.firstOrNull()

                    if (videoFile.exists()) videoFile.delete()
                    check(tmpFile.renameTo(videoFile)) { "Failed to finalize offline video file" }
                    chunksFile.delete()

                    val finalSize = videoFile.length()
                    upsertEntry(
                        enrichedEntry.copy(
                            localPosterPath = savedPoster,
                            localSubtitlePath = primarySub?.path,
                            localSubtitleLabel = primarySub?.label,
                            localSubtitles = savedSubs,
                            mediaSourceId = source.id,
                            totalBytes = finalSize,
                            downloadedBytes = finalSize,
                            status = OfflineDownloadStatus.COMPLETED,
                            errorMessage = null,
                            downloadedAtMs = System.currentTimeMillis(),
                        ),
                        persist = true,
                    )
                }
            } catch (_: CancellationException) {
                cleanupFiles(safeId)
                removeEntry(item.id)
            } catch (e: Exception) {
                if (!isActive || item.id in cancelledIds) {
                    cleanupFiles(safeId)
                    removeEntry(item.id)
                } else {
                    // Preserve .part and .chunks so retrying resumes instead of restarting from 0%
                    val failedDownloaded = lastDownloadedBytes.get()
                    val failedTotal = lastTotalBytes.get().takeIf { it > 0L } ?: enrichedEntry.totalBytes
                    upsertEntry(
                        enrichedEntry.copy(
                            totalBytes = failedTotal,
                            downloadedBytes = failedDownloaded,
                            status = OfflineDownloadStatus.FAILED,
                            errorMessage = e.message ?: "Download failed",
                        ),
                        persist = true,
                    )
                }
            } finally {
                activeCalls.remove(item.id)
                activeJobs.remove(item.id)
                notifyActiveDownloads()
            }
        }
        activeJobs[item.id] = job
        notifyActiveDownloads()
    }

    fun startBatchDownload(
        baseUrl: String,
        svcConfig: ServiceEndpointConfig,
        items: List<JellyfinItem>,
        preferredSubLang: String = "",
        downloadQuality: OfflineDownloadQuality = OfflineDownloadQuality.ORIGINAL,
    ): Int {
        var started = 0
        items.forEach { item ->
            val current = _downloads.value[item.id]
            val alreadyDone = current?.status == OfflineDownloadStatus.COMPLETED &&
                File(current.localVideoPath).exists()
            val alreadyRunning = current?.status == OfflineDownloadStatus.DOWNLOADING ||
                activeJobs[item.id]?.isActive == true
            if (!alreadyDone && !alreadyRunning) {
                startDownload(baseUrl, svcConfig, item, preferredSubLang, downloadQuality)
                started++
            }
        }
        return started
    }

    fun cancelOrDelete(itemId: String) {
        cancelledIds.add(itemId)
        activeCalls.remove(itemId)?.forEach { runCatching { it.cancel() } }
        activeJobs.remove(itemId)?.cancel()
        val existing = _downloads.value[itemId]
        if (existing != null) {
            runCatching { File(existing.localVideoPath).delete() }
            existing.localPosterPath?.let { runCatching { File(it).delete() } }
            existing.localSubtitlePath?.let { runCatching { File(it).delete() } }
            existing.localSubtitles.forEach { sub -> runCatching { File(sub.path).delete() } }
        }
        cleanupFiles(sanitizeItemId(itemId))
        removeEntry(itemId)
        notifyActiveDownloads()
    }

    private fun registerCall(itemId: String, call: Call) {
        if (itemId in cancelledIds) {
            runCatching { call.cancel() }
            throw CancellationException("Download cancelled")
        }
        activeCalls.computeIfAbsent(itemId) { CopyOnWriteArrayList() }.add(call)
    }

    private fun unregisterCall(itemId: String, call: Call) {
        activeCalls[itemId]?.remove(call)
    }

    private fun notifyActiveDownloads() {
        val count = _downloads.value.values.count { it.status == OfflineDownloadStatus.DOWNLOADING }
        onActiveDownloadsChanged?.invoke(count)
    }

    private fun checkNotCancelled(itemId: String) {
        if (itemId in cancelledIds) throw CancellationException("Download cancelled")
    }

    private fun sanitizeItemId(itemId: String): String =
        itemId.replace(Regex("[^A-Za-z0-9_-]"), "_")

    private fun cleanupFiles(safeId: String) {
        runCatching { File(storageDir, "$safeId.part").delete() }
        runCatching { File(storageDir, "$safeId.chunks").delete() }
        runCatching { File(storageDir, "$safeId.chunks.tmp").delete() }
        runCatching { File(storageDir, "$safeId.mkv").delete() }
        runCatching { File(storageDir, "$safeId.mp4").delete() }
        runCatching { File(storageDir, "$safeId.jpg").delete() }
        runCatching { File(storageDir, "$safeId.vtt").delete() }
        runCatching {
            storageDir.listFiles { _, name ->
                name.startsWith("${safeId}_sub_") && name.endsWith(".vtt")
            }?.forEach { it.delete() }
        }
    }

    internal fun selectSubtitleStreamsForOffline(
        streams: List<JellyfinMediaStream>,
        preferredSubLang: String = "",
        maxTracks: Int = 3,
    ): List<JellyfinMediaStream> {
        val textSubs = streams.filter { it.type.equals("Subtitle", ignoreCase = true) && it.isTextSubtitleStream }
        if (textSubs.isEmpty()) return emptyList()
        val pool = textSubs.filter { it.isExternal }.ifEmpty { textSubs }
        val pref = preferredSubLang.trim().lowercase()
        val ranked = pool.sortedWith(
            compareBy<JellyfinMediaStream> { sub ->
                val lang = sub.language?.trim()?.lowercase().orEmpty()
                when {
                    pref.isNotEmpty() && pref != "off" && lang.startsWith(pref.substringBefore('-')) -> 0
                    lang.startsWith("pt") || lang.startsWith("por") || lang == "pob" -> 1
                    lang.startsWith("en") -> 2
                    sub.isDefault -> 3
                    else -> 4
                }
            }.thenBy { it.isForced }
                .thenBy { !it.isDefault }
                .thenBy { it.index }
        )
        val picked = mutableListOf<JellyfinMediaStream>()
        val seenKeys = mutableSetOf<String>()
        for (sub in ranked) {
            if (picked.size >= maxTracks) break
            val langKey = (sub.language?.trim()?.lowercase()?.take(3) ?: "track_${sub.index}") +
                if (sub.isForced) "_forced" else ""
            if (seenKeys.add(langKey)) {
                picked.add(sub)
            }
        }
        return picked
    }

    private fun downloadOptionalFile(url: String, authHeader: String, target: File): String? {
        return runCatching {
            val req = Request.Builder().url(url).header("Authorization", authHeader).get().build()
            clientProvider().newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                if (bytes.isEmpty()) return null
                target.writeBytes(bytes)
                target.absolutePath
            }
        }.getOrNull()
    }

    private fun upsertEntry(entry: OfflineMediaEntry, persist: Boolean = true) {
        if (entry.itemId in cancelledIds) return
        _downloads.update { it + (entry.itemId to entry) }
        if (persist) saveIndex()
    }

    private fun removeEntry(itemId: String) {
        _downloads.update { it - itemId }
        saveIndex()
    }

    private fun loadIndex() {
        if (!indexFile.exists()) return
        runCatching {
            val raw = indexFile.readText()
            if (raw.isBlank()) return
            val list = ApiJson.instance.decodeFromString(ListSerializer(OfflineMediaEntry.serializer()), raw)
            val valid = list.mapNotNull { entry ->
                when {
                    entry.status == OfflineDownloadStatus.COMPLETED && File(entry.localVideoPath).exists() -> entry
                    entry.status == OfflineDownloadStatus.DOWNLOADING ->
                        entry.copy(status = OfflineDownloadStatus.FAILED, errorMessage = "Interrupted")
                    entry.status == OfflineDownloadStatus.FAILED -> entry
                    else -> null
                }
            }
            _downloads.value = valid.associateBy { it.itemId }
        }
    }

    private fun saveIndex() {
        val list = _downloads.value.values.toList()
        scope.launch {
            synchronized(indexLock) {
                runCatching {
                    val tmp = File(storageDir, "offline_index.json.tmp")
                    tmp.writeText(ApiJson.instance.encodeToString(ListSerializer(OfflineMediaEntry.serializer()), list))
                    tmp.renameTo(indexFile)
                }
            }
        }
    }

    private fun targetHeightForWidth(width: Int): Int = when {
        width >= 1920 -> 1080
        width >= 1280 -> 720
        else -> 480
    }

    companion object {
        const val DEFAULT_MAX_CONCURRENT_DOWNLOADS = 2
    }
}
