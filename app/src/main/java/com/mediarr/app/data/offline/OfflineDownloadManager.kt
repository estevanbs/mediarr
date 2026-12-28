package com.mediarr.app.data.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyfinMediaSource
import com.mediarr.app.core.model.JellyfinMediaStream
import com.mediarr.app.core.model.JellyfinUserData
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
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap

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

class OfflineDownloadManager internal constructor(
    private val storageDir: File,
    private val clientProvider: () -> OkHttpClient,
    private val jellyfinApi: JellyfinApiClient,
    private val onActiveDownloadsChanged: ((activeCount: Int) -> Unit)? = null,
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
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeCalls = ConcurrentHashMap<String, Call>()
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

    fun startDownload(
        baseUrl: String,
        svcConfig: ServiceEndpointConfig,
        item: JellyfinItem,
        preferredSubLang: String = "",
    ) {
        if (activeJobs[item.id]?.isActive == true) return
        val token = svcConfig.accessToken.ifBlank { svcConfig.apiKey }.trim()
        if (token.isBlank() || svcConfig.userId.isBlank()) return

        cancelledIds.remove(item.id)
        val safeId = sanitizeItemId(item.id)
        val videoFile = File(storageDir, "$safeId.mkv")
        val posterFile = File(storageDir, "$safeId.jpg")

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
            container = item.mediaSources.firstOrNull()?.container,
            videoCodec = itemVideo?.codec,
            videoHeight = itemVideo?.height,
            audioLanguages = itemAudioLangs,
            localVideoPath = videoFile.absolutePath,
            totalBytes = item.primaryFileSizeBytes ?: 0L,
            status = OfflineDownloadStatus.DOWNLOADING,
            downloadedAtMs = System.currentTimeMillis(),
        )
        upsertEntry(initial)

        val job = scope.launch {
            try {
                val pbRes = jellyfinApi.getPlaybackInfo(baseUrl, svcConfig, svcConfig.userId, item.id)
                val source = (pbRes as? ApiResult.Success)?.data?.mediaSources?.firstOrNull()
                    ?: error((pbRes as? ApiResult.Error)?.message ?: "No playable source found")

                val authHeader = jellyfinApi.buildAuthHeader(token)

                // Best-effort poster download for offline browsing
                val savedPoster = downloadOptionalFile(
                    url = jellyfinApi.buildPrimaryImageUrl(baseUrl, item.id, maxWidth = 480),
                    authHeader = authHeader,
                    target = posterFile,
                )

                val expectedSize = source.size?.takeIf { it > 0L } ?: item.primaryFileSizeBytes ?: 0L
                val srcVideo = source.mediaStreams.firstOrNull { it.type.equals("Video", ignoreCase = true) }
                val srcAudioLangs = source.mediaStreams
                    .filter { it.type.equals("Audio", ignoreCase = true) }
                    .mapNotNull { it.language?.trim()?.takeIf { l -> l.isNotEmpty() && !l.equals("und", ignoreCase = true) } }
                    .distinct()
                val enrichedInitial = initial.copy(
                    container = source.container ?: initial.container,
                    videoCodec = srcVideo?.codec ?: initial.videoCodec,
                    videoHeight = srcVideo?.height ?: initial.videoHeight,
                    audioLanguages = srcAudioLangs.ifEmpty { initial.audioLanguages },
                )

                // Best-effort multi-subtitle download (up to 3 text tracks, preferring external over embedded)
                val subCandidates = selectSubtitleStreamsForOffline(
                    streams = source.mediaStreams,
                    preferredSubLang = preferredSubLang,
                    maxTracks = 3,
                )
                val savedSubs = subCandidates.mapIndexedNotNull { idx, stream ->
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
                val primarySub = savedSubs.firstOrNull()

                // Stream the actual media file to local app storage
                val streamUrl = jellyfinApi.buildDirectStreamUrl(baseUrl, item.id, source.id, token)
                val req = Request.Builder()
                    .url(streamUrl)
                    .header("Authorization", authHeader)
                    .get()
                    .build()

                val tmpFile = File(storageDir, "$safeId.part")
                ensureActive()
                checkNotCancelled(item.id)

                val call = clientProvider().newCall(req)
                activeCalls[item.id] = call
                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code} while downloading media")
                    }
                    val body = resp.body ?: error("Empty response body")
                    val contentLength = body.contentLength().takeIf { it > 0L } ?: expectedSize
                    var copied = 0L
                    var lastEmit = 0L

                    body.byteStream().use { input ->
                        tmpFile.outputStream().buffered(64 * 1024).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                ensureActive()
                                checkNotCancelled(item.id)
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                copied += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 350L) {
                                    lastEmit = now
                                    upsertEntry(
                                        enrichedInitial.copy(
                                            localPosterPath = savedPoster,
                                            localSubtitlePath = primarySub?.path,
                                            localSubtitleLabel = primarySub?.label,
                                            localSubtitles = savedSubs,
                                            mediaSourceId = source.id,
                                            totalBytes = contentLength,
                                            downloadedBytes = copied,
                                            status = OfflineDownloadStatus.DOWNLOADING,
                                        ),
                                        persist = false,
                                    )
                                }
                            }
                        }
                    }

                    ensureActive()
                    checkNotCancelled(item.id)

                    if (videoFile.exists()) videoFile.delete()
                    check(tmpFile.renameTo(videoFile)) { "Failed to finalize offline video file" }

                    val finalSize = videoFile.length()
                    upsertEntry(
                        enrichedInitial.copy(
                            localPosterPath = savedPoster,
                            localSubtitlePath = primarySub?.path,
                            localSubtitleLabel = primarySub?.label,
                            localSubtitles = savedSubs,
                            mediaSourceId = source.id,
                            totalBytes = finalSize,
                            downloadedBytes = finalSize,
                            status = OfflineDownloadStatus.COMPLETED,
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
                    File(storageDir, "$safeId.part").delete()
                    upsertEntry(
                        initial.copy(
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
    ): Int {
        var started = 0
        items.forEach { item ->
            val current = _downloads.value[item.id]
            val alreadyDone = current?.status == OfflineDownloadStatus.COMPLETED &&
                File(current.localVideoPath).exists()
            val alreadyRunning = current?.status == OfflineDownloadStatus.DOWNLOADING ||
                activeJobs[item.id]?.isActive == true
            if (!alreadyDone && !alreadyRunning) {
                startDownload(baseUrl, svcConfig, item, preferredSubLang)
                started++
            }
        }
        return started
    }

    fun cancelOrDelete(itemId: String) {
        cancelledIds.add(itemId)
        activeCalls.remove(itemId)?.cancel()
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
        runCatching { File(storageDir, "$safeId.mkv").delete() }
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
}
