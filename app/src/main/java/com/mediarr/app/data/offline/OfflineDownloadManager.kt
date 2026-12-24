package com.mediarr.app.data.offline

import android.content.Context
import android.os.Environment
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.ServiceEndpointConfig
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
data class OfflineMediaEntry(
    val itemId: String,
    val title: String,
    val subtitle: String = "",
    val mediaType: String = "Movie",
    val seriesName: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val productionYear: Int? = null,
    val runTimeTicks: Long? = null,
    val localVideoPath: String,
    val localPosterPath: String? = null,
    val localSubtitlePath: String? = null,
    val localSubtitleLabel: String? = null,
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
}

class OfflineDownloadManager internal constructor(
    private val storageDir: File,
    private val clientProvider: () -> OkHttpClient,
    private val jellyfinApi: JellyfinApiClient,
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

    fun startDownload(
        baseUrl: String,
        svcConfig: ServiceEndpointConfig,
        item: JellyfinItem,
    ) {
        if (activeJobs[item.id]?.isActive == true) return
        val token = svcConfig.accessToken.ifBlank { svcConfig.apiKey }.trim()
        if (token.isBlank() || svcConfig.userId.isBlank()) return

        cancelledIds.remove(item.id)
        val safeId = sanitizeItemId(item.id)
        val videoFile = File(storageDir, "$safeId.mkv")
        val posterFile = File(storageDir, "$safeId.jpg")
        val subtitleFile = File(storageDir, "$safeId.vtt")

        val subtitleText = if (item.seriesName != null) {
            "S${item.parentIndexNumber ?: 0}E${item.indexNumber ?: 0} • ${item.name}"
        } else {
            item.productionYear?.toString().orEmpty()
        }

        val initial = OfflineMediaEntry(
            itemId = item.id,
            title = item.seriesName ?: item.name,
            subtitle = subtitleText,
            mediaType = item.type,
            seriesName = item.seriesName,
            seasonNumber = item.parentIndexNumber,
            episodeNumber = item.indexNumber,
            productionYear = item.productionYear,
            runTimeTicks = item.runTimeTicks,
            localVideoPath = videoFile.absolutePath,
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

                // Best-effort default/Portuguese/English VTT subtitle download
                val subStream = source.mediaStreams
                    .filter { it.type.equals("Subtitle", ignoreCase = true) }
                    .let { subs ->
                        subs.firstOrNull { it.isDefault }
                            ?: subs.firstOrNull { it.language?.startsWith("p", ignoreCase = true) == true }
                            ?: subs.firstOrNull { it.language?.startsWith("e", ignoreCase = true) == true }
                            ?: subs.firstOrNull()
                    }
                val savedSub = if (subStream != null) {
                    downloadOptionalFile(
                        url = jellyfinApi.buildSubtitleVttUrl(baseUrl, item.id, source.id, subStream.index, token),
                        authHeader = authHeader,
                        target = subtitleFile,
                    )
                } else {
                    null
                }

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
                    val contentLength = body.contentLength().coerceAtLeast(0L)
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
                                        initial.copy(
                                            localPosterPath = savedPoster,
                                            localSubtitlePath = savedSub,
                                            localSubtitleLabel = subStream?.displayTitle ?: subStream?.language,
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
                        initial.copy(
                            localPosterPath = savedPoster,
                            localSubtitlePath = savedSub,
                            localSubtitleLabel = subStream?.displayTitle ?: subStream?.language,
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
            }
        }
        activeJobs[item.id] = job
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
        }
        cleanupFiles(sanitizeItemId(itemId))
        removeEntry(itemId)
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
        _downloads.value = _downloads.value + (entry.itemId to entry)
        if (persist) saveIndex()
    }

    private fun removeEntry(itemId: String) {
        _downloads.value = _downloads.value - itemId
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
