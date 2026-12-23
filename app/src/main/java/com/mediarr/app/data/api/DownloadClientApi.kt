package com.mediarr.app.data.api

import com.mediarr.app.core.model.DownloadClientType
import com.mediarr.app.core.model.DownloadItem
import com.mediarr.app.core.model.DownloadState
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.core.model.TransferSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference

data class DownloadsSnapshot(
    val summary: TransferSummary,
    val items: List<DownloadItem>,
)

class DownloadClientApi(
    private val clientProvider: () -> OkHttpClient,
) {
    private val transmissionSessionId = AtomicReference<String>("")

    suspend fun getVersion(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<String> = when (config.downloadClientType) {
        DownloadClientType.QBITTORRENT -> qbitGetVersion(baseUrl, config)
        DownloadClientType.TRANSMISSION -> transmissionGetVersion(baseUrl, config)
        DownloadClientType.SABNZBD -> sabGetVersion(baseUrl, config)
    }

    suspend fun getSnapshot(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<DownloadsSnapshot> = when (config.downloadClientType) {
        DownloadClientType.QBITTORRENT -> qbitGetSnapshot(baseUrl, config)
        DownloadClientType.TRANSMISSION -> transmissionGetSnapshot(baseUrl, config)
        DownloadClientType.SABNZBD -> sabGetSnapshot(baseUrl, config)
    }

    suspend fun pauseItem(
        baseUrl: String,
        config: ServiceEndpointConfig,
        itemId: String,
    ): ApiResult<Unit> = when (config.downloadClientType) {
        DownloadClientType.QBITTORRENT -> qbitPauseOrResume(baseUrl, config, itemId, pause = true)
        DownloadClientType.TRANSMISSION -> transmissionControl(baseUrl, config, itemId, method = "torrent-stop")
        DownloadClientType.SABNZBD -> sabAction(baseUrl, config, "queue&name=pause&value=${urlEncode(itemId)}")
    }

    suspend fun resumeItem(
        baseUrl: String,
        config: ServiceEndpointConfig,
        itemId: String,
    ): ApiResult<Unit> = when (config.downloadClientType) {
        DownloadClientType.QBITTORRENT -> qbitPauseOrResume(baseUrl, config, itemId, pause = false)
        DownloadClientType.TRANSMISSION -> transmissionControl(baseUrl, config, itemId, method = "torrent-start")
        DownloadClientType.SABNZBD -> sabAction(baseUrl, config, "queue&name=resume&value=${urlEncode(itemId)}")
    }

    suspend fun pauseAll(baseUrl: String, config: ServiceEndpointConfig): ApiResult<Unit> =
        when (config.downloadClientType) {
            DownloadClientType.QBITTORRENT -> qbitPauseOrResume(baseUrl, config, "all", pause = true)
            DownloadClientType.TRANSMISSION -> transmissionControlAll(baseUrl, config, "torrent-stop")
            DownloadClientType.SABNZBD -> sabAction(baseUrl, config, "pause")
        }

    suspend fun resumeAll(baseUrl: String, config: ServiceEndpointConfig): ApiResult<Unit> =
        when (config.downloadClientType) {
            DownloadClientType.QBITTORRENT -> qbitPauseOrResume(baseUrl, config, "all", pause = false)
            DownloadClientType.TRANSMISSION -> transmissionControlAll(baseUrl, config, "torrent-start")
            DownloadClientType.SABNZBD -> sabAction(baseUrl, config, "resume")
        }

    suspend fun deleteItem(
        baseUrl: String,
        config: ServiceEndpointConfig,
        itemId: String,
        deleteFiles: Boolean = false,
    ): ApiResult<Unit> = when (config.downloadClientType) {
        DownloadClientType.QBITTORRENT -> qbitDelete(baseUrl, config, itemId, deleteFiles)
        DownloadClientType.TRANSMISSION -> transmissionRemove(baseUrl, config, itemId, deleteFiles)
        DownloadClientType.SABNZBD -> sabAction(baseUrl, config, "queue&name=delete&value=${urlEncode(itemId)}")
    }

    suspend fun addUrl(
        baseUrl: String,
        config: ServiceEndpointConfig,
        urlOrMagnet: String,
    ): ApiResult<Unit> = when (config.downloadClientType) {
        DownloadClientType.QBITTORRENT -> qbitAddUrl(baseUrl, config, urlOrMagnet)
        DownloadClientType.TRANSMISSION -> transmissionAddUrl(baseUrl, config, urlOrMagnet)
        DownloadClientType.SABNZBD -> sabAction(baseUrl, config, "addurl&name=${urlEncode(urlOrMagnet)}")
    }

    // ==================== qBittorrent ====================

    private suspend fun qbitLoginIfNeeded(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<Unit> {
        if (config.username.isBlank() && config.password.isBlank()) {
            return ApiResult.Success(Unit)
        }
        val body = FormBody.Builder()
            .add("username", config.username)
            .add("password", config.password)
            .build()
        val request = Request.Builder()
            .url("$baseUrl/api/v2/auth/login")
            .header("Referer", baseUrl)
            .post(body)
            .build()
        return clientProvider().executeApiCall(request) { _, text ->
            if (text.trim().equals("Fails.", ignoreCase = true)) {
                throw IllegalStateException("qBittorrent rejected username/password")
            }
            Unit
        }
    }

    private suspend fun qbitGetVersion(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<String> {
        val login = qbitLoginIfNeeded(baseUrl, config)
        if (login is ApiResult.Error) return login
        val request = Request.Builder()
            .url("$baseUrl/api/v2/app/version")
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body -> body.trim() }
    }

    private suspend fun qbitGetSnapshot(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<DownloadsSnapshot> {
        val login = qbitLoginIfNeeded(baseUrl, config)
        if (login is ApiResult.Error) return login

        val infoReq = Request.Builder().url("$baseUrl/api/v2/transfer/info").get().build()
        val transferRes = clientProvider().executeApiCall(infoReq) { _, body ->
            ApiJson.instance.parseToJsonElement(body).jsonObject
        }

        val torrentsReq = Request.Builder().url("$baseUrl/api/v2/torrents/info?sort=added_on&reverse=true").get().build()
        val torrentsRes = clientProvider().executeApiCall(torrentsReq) { _, body ->
            ApiJson.instance.parseToJsonElement(body).jsonArray.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val rawState = obj["state"]?.jsonPrimitive?.content ?: ""
                DownloadItem(
                    id = obj["hash"]?.jsonPrimitive?.content ?: "",
                    name = obj["name"]?.jsonPrimitive?.content ?: "Torrent",
                    progress = (obj["progress"]?.jsonPrimitive?.doubleOrNull ?: 0.0).toFloat().coerceIn(0f, 1f),
                    sizeBytes = obj["size"]?.jsonPrimitive?.longOrNull ?: 0L,
                    downloadedBytes = obj["completed"]?.jsonPrimitive?.longOrNull
                        ?: obj["downloaded"]?.jsonPrimitive?.longOrNull ?: 0L,
                    downloadSpeedBps = obj["dlspeed"]?.jsonPrimitive?.longOrNull ?: 0L,
                    uploadSpeedBps = obj["upspeed"]?.jsonPrimitive?.longOrNull ?: 0L,
                    etaSeconds = obj["eta"]?.jsonPrimitive?.longOrNull ?: -1L,
                    state = mapQbitState(rawState),
                    rawState = rawState,
                    category = obj["category"]?.jsonPrimitive?.content ?: "",
                    ratio = obj["ratio"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                )
            }
        }

        if (torrentsRes is ApiResult.Error) return torrentsRes
        val items = (torrentsRes as ApiResult.Success).data
        val transferObj = (transferRes as? ApiResult.Success)?.data
        val dlSpeed = transferObj?.get("dl_info_speed")?.jsonPrimitive?.longOrNull
            ?: items.sumOf { it.downloadSpeedBps }
        val ulSpeed = transferObj?.get("up_info_speed")?.jsonPrimitive?.longOrNull
            ?: items.sumOf { it.uploadSpeedBps }

        return ApiResult.Success(
            DownloadsSnapshot(
                summary = TransferSummary(
                    downloadSpeedBps = dlSpeed,
                    uploadSpeedBps = ulSpeed,
                    activeCount = items.count { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.SEEDING },
                    totalCount = items.size,
                    clientName = "qBittorrent",
                ),
                items = items,
            ),
            latencyMs = torrentsRes.latencyMs,
        )
    }

    private suspend fun qbitPauseOrResume(
        baseUrl: String,
        config: ServiceEndpointConfig,
        hashes: String,
        pause: Boolean,
    ): ApiResult<Unit> {
        val login = qbitLoginIfNeeded(baseUrl, config)
        if (login is ApiResult.Error) return login

        // qBittorrent v5 renamed pause/resume to stop/start; try v5 first and fall back to v4 on 404.
        val v5Path = if (pause) "stop" else "start"
        val v4Path = if (pause) "pause" else "resume"

        val body = FormBody.Builder().add("hashes", hashes).build()
        val req5 = Request.Builder().url("$baseUrl/api/v2/torrents/$v5Path").post(body).build()
        val res5 = clientProvider().executeApiCall(req5) { _, _ -> Unit }
        if (res5 is ApiResult.Error && res5.httpCode == 404) {
            val req4 = Request.Builder().url("$baseUrl/api/v2/torrents/$v4Path").post(body).build()
            return clientProvider().executeApiCall(req4) { _, _ -> Unit }
        }
        return res5
    }

    private suspend fun qbitDelete(
        baseUrl: String,
        config: ServiceEndpointConfig,
        hashes: String,
        deleteFiles: Boolean,
    ): ApiResult<Unit> {
        val login = qbitLoginIfNeeded(baseUrl, config)
        if (login is ApiResult.Error) return login
        val body = FormBody.Builder()
            .add("hashes", hashes)
            .add("deleteFiles", deleteFiles.toString())
            .build()
        val req = Request.Builder().url("$baseUrl/api/v2/torrents/delete").post(body).build()
        return clientProvider().executeApiCall(req) { _, _ -> Unit }
    }

    private suspend fun qbitAddUrl(
        baseUrl: String,
        config: ServiceEndpointConfig,
        urlOrMagnet: String,
    ): ApiResult<Unit> {
        val login = qbitLoginIfNeeded(baseUrl, config)
        if (login is ApiResult.Error) return login
        val body = FormBody.Builder().add("urls", urlOrMagnet.trim()).build()
        val req = Request.Builder().url("$baseUrl/api/v2/torrents/add").post(body).build()
        return clientProvider().executeApiCall(req) { _, _ -> Unit }
    }

    private fun mapQbitState(state: String): DownloadState = when (state.lowercase()) {
        "downloading", "metadl", "forceddl", "stalleddl", "allocating" -> DownloadState.DOWNLOADING
        "uploading", "forcedup", "stalledup" -> DownloadState.SEEDING
        "pauseddl", "stoppeddl" -> DownloadState.PAUSED
        "pausedup", "stoppedup" -> DownloadState.COMPLETED
        "queueddl", "queuedup" -> DownloadState.QUEUED
        "checkingdl", "checkingup", "checkingresumedata", "moving" -> DownloadState.CHECKING
        "error", "missingfiles" -> DownloadState.ERROR
        else -> DownloadState.UNKNOWN
    }

    // ==================== Transmission RPC ====================

    private suspend fun transmissionRpc(
        baseUrl: String,
        config: ServiceEndpointConfig,
        payloadJson: String,
    ): ApiResult<JsonObject> = withContext(Dispatchers.IO) {
        val rpcUrl = if (baseUrl.endsWith("/transmission/rpc")) baseUrl else "$baseUrl/transmission/rpc"
        val start = System.currentTimeMillis()
        try {
            repeat(2) {
                val builder = Request.Builder()
                    .url(rpcUrl)
                    .post(payloadJson.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
                val session = transmissionSessionId.get()
                if (session.isNotBlank()) {
                    builder.header("X-Transmission-Session-Id", session)
                }
                if (config.username.isNotBlank()) {
                    builder.header("Authorization", Credentials.basic(config.username, config.password))
                }
                clientProvider().newCall(builder.build()).execute().use { resp ->
                    if (resp.code == 409) {
                        val newSession = resp.header("X-Transmission-Session-Id").orEmpty()
                        if (newSession.isNotBlank()) {
                            transmissionSessionId.set(newSession)
                            return@use
                        }
                    }
                    val bodyStr = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val parsed = ApiJson.instance.parseToJsonElement(bodyStr).jsonObject
                        return@withContext ApiResult.Success(parsed, latencyMs = System.currentTimeMillis() - start)
                    }
                    val isAuth = resp.code == 401 || resp.code == 403
                    return@withContext ApiResult.Error(
                        message = if (isAuth) "Transmission auth failed (HTTP ${resp.code})" else "HTTP ${resp.code}: ${bodyStr.take(150)}",
                        httpCode = resp.code,
                        isAuthError = isAuth,
                    )
                }
            }
            ApiResult.Error("Transmission RPC handshake failed")
        } catch (e: IOException) {
            ApiResult.Error("Connection failed: ${e.message ?: "Host unreachable"}", isNetworkError = true)
        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "Transmission RPC error")
        }
    }

    private suspend fun transmissionGetVersion(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<String> {
        val payload = buildJsonObject { put("method", "session-get") }.toString()
        return when (val res = transmissionRpc(baseUrl, config, payload)) {
            is ApiResult.Success -> {
                val ver = res.data["arguments"]?.jsonObject?.get("version")?.jsonPrimitive?.content ?: "OK"
                ApiResult.Success(ver, latencyMs = res.latencyMs)
            }
            is ApiResult.Error -> res
        }
    }

    private suspend fun transmissionGetSnapshot(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<DownloadsSnapshot> {
        val payload = buildJsonObject {
            put("method", "torrent-get")
            put("arguments", buildJsonObject {
                put("fields", buildJsonArray {
                    listOf(
                        "id", "name", "percentDone", "totalSize", "downloadedEver",
                        "rateDownload", "rateUpload", "eta", "status", "uploadRatio",
                    ).forEach { add(JsonPrimitive(it)) }
                })
            })
        }.toString()

        return when (val res = transmissionRpc(baseUrl, config, payload)) {
            is ApiResult.Success -> {
                val torrents = res.data["arguments"]?.jsonObject?.get("torrents")?.jsonArray ?: JsonArray(emptyList())
                val items = torrents.mapNotNull { elem ->
                    val obj = elem as? JsonObject ?: return@mapNotNull null
                    val statusInt = obj["status"]?.jsonPrimitive?.intOrNull ?: 0
                    val mapped = mapTransmissionStatus(statusInt)
                    DownloadItem(
                        id = obj["id"]?.jsonPrimitive?.content ?: "",
                        name = obj["name"]?.jsonPrimitive?.content ?: "Torrent",
                        progress = (obj["percentDone"]?.jsonPrimitive?.doubleOrNull ?: 0.0).toFloat().coerceIn(0f, 1f),
                        sizeBytes = obj["totalSize"]?.jsonPrimitive?.longOrNull ?: 0L,
                        downloadedBytes = obj["downloadedEver"]?.jsonPrimitive?.longOrNull ?: 0L,
                        downloadSpeedBps = obj["rateDownload"]?.jsonPrimitive?.longOrNull ?: 0L,
                        uploadSpeedBps = obj["rateUpload"]?.jsonPrimitive?.longOrNull ?: 0L,
                        etaSeconds = obj["eta"]?.jsonPrimitive?.longOrNull ?: -1L,
                        state = mapped,
                        rawState = mapped.name.lowercase(),
                        ratio = obj["uploadRatio"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                    )
                }
                ApiResult.Success(
                    DownloadsSnapshot(
                        summary = TransferSummary(
                            downloadSpeedBps = items.sumOf { it.downloadSpeedBps },
                            uploadSpeedBps = items.sumOf { it.uploadSpeedBps },
                            activeCount = items.count { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.SEEDING },
                            totalCount = items.size,
                            clientName = "Transmission",
                        ),
                        items = items,
                    ),
                    latencyMs = res.latencyMs,
                )
            }
            is ApiResult.Error -> res
        }
    }

    private suspend fun transmissionControl(
        baseUrl: String,
        config: ServiceEndpointConfig,
        itemId: String,
        method: String,
    ): ApiResult<Unit> {
        val numericId = itemId.toIntOrNull()
        val payload = buildJsonObject {
            put("method", method)
            if (numericId != null) {
                put("arguments", buildJsonObject {
                    put("ids", buildJsonArray { add(JsonPrimitive(numericId)) })
                })
            }
        }.toString()
        return when (val res = transmissionRpc(baseUrl, config, payload)) {
            is ApiResult.Success -> ApiResult.Success(Unit, res.latencyMs)
            is ApiResult.Error -> res
        }
    }

    private suspend fun transmissionControlAll(
        baseUrl: String,
        config: ServiceEndpointConfig,
        method: String,
    ): ApiResult<Unit> {
        val payload = buildJsonObject { put("method", method) }.toString()
        return when (val res = transmissionRpc(baseUrl, config, payload)) {
            is ApiResult.Success -> ApiResult.Success(Unit, res.latencyMs)
            is ApiResult.Error -> res
        }
    }

    private suspend fun transmissionRemove(
        baseUrl: String,
        config: ServiceEndpointConfig,
        itemId: String,
        deleteFiles: Boolean,
    ): ApiResult<Unit> {
        val numericId = itemId.toIntOrNull() ?: return ApiResult.Error("Invalid torrent id")
        val payload = buildJsonObject {
            put("method", "torrent-remove")
            put("arguments", buildJsonObject {
                put("ids", buildJsonArray { add(JsonPrimitive(numericId)) })
                put("delete-local-data", deleteFiles)
            })
        }.toString()
        return when (val res = transmissionRpc(baseUrl, config, payload)) {
            is ApiResult.Success -> ApiResult.Success(Unit, res.latencyMs)
            is ApiResult.Error -> res
        }
    }

    private suspend fun transmissionAddUrl(
        baseUrl: String,
        config: ServiceEndpointConfig,
        urlOrMagnet: String,
    ): ApiResult<Unit> {
        val payload = buildJsonObject {
            put("method", "torrent-add")
            put("arguments", buildJsonObject { put("filename", urlOrMagnet.trim()) })
        }.toString()
        return when (val res = transmissionRpc(baseUrl, config, payload)) {
            is ApiResult.Success -> ApiResult.Success(Unit, res.latencyMs)
            is ApiResult.Error -> res
        }
    }

    private fun mapTransmissionStatus(status: Int): DownloadState = when (status) {
        0 -> DownloadState.PAUSED
        1, 2 -> DownloadState.CHECKING
        3 -> DownloadState.QUEUED
        4 -> DownloadState.DOWNLOADING
        5, 6 -> DownloadState.SEEDING
        else -> DownloadState.UNKNOWN
    }

    // ==================== SABnzbd ====================

    private suspend fun sabGetVersion(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<String> {
        val keyParam = if (config.apiKey.isNotBlank()) "&apikey=${urlEncode(config.apiKey.trim())}" else ""
        val req = Request.Builder().url("$baseUrl/api?mode=version&output=json$keyParam").get().build()
        return clientProvider().executeApiCall(req) { _, body ->
            val obj = ApiJson.instance.parseToJsonElement(body).jsonObject
            obj["version"]?.jsonPrimitive?.content ?: "OK"
        }
    }

    private suspend fun sabGetSnapshot(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<DownloadsSnapshot> {
        val keyParam = if (config.apiKey.isNotBlank()) "&apikey=${urlEncode(config.apiKey.trim())}" else ""
        val req = Request.Builder().url("$baseUrl/api?mode=queue&output=json$keyParam").get().build()
        return clientProvider().executeApiCall(req) { _, body ->
            val root = ApiJson.instance.parseToJsonElement(body).jsonObject
            val queue = root["queue"]?.jsonObject ?: throw IllegalStateException("Invalid SABnzbd queue response")
            val kbPerSec = queue["kbpersec"]?.jsonPrimitive?.doubleOrNull ?: 0.0
            val slots = queue["slots"]?.jsonArray ?: JsonArray(emptyList())
            val items = slots.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val mb = obj["mb"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                val mbLeft = obj["mbleft"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                val pct = (obj["percentage"]?.jsonPrimitive?.doubleOrNull ?: 0.0) / 100.0
                val statusStr = obj["status"]?.jsonPrimitive?.content ?: ""
                val state = when (statusStr.lowercase()) {
                    "downloading" -> DownloadState.DOWNLOADING
                    "paused" -> DownloadState.PAUSED
                    "queued" -> DownloadState.QUEUED
                    "failed" -> DownloadState.ERROR
                    else -> DownloadState.UNKNOWN
                }
                DownloadItem(
                    id = obj["nzo_id"]?.jsonPrimitive?.content ?: "",
                    name = obj["filename"]?.jsonPrimitive?.content ?: "NZB",
                    progress = pct.toFloat().coerceIn(0f, 1f),
                    sizeBytes = (mb * 1024 * 1024).toLong(),
                    downloadedBytes = ((mb - mbLeft).coerceAtLeast(0.0) * 1024 * 1024).toLong(),
                    downloadSpeedBps = if (state == DownloadState.DOWNLOADING) (kbPerSec * 1024).toLong() else 0L,
                    uploadSpeedBps = 0L,
                    etaSeconds = -1L,
                    state = state,
                    rawState = statusStr,
                    category = obj["cat"]?.jsonPrimitive?.content ?: "",
                )
            }
            DownloadsSnapshot(
                summary = TransferSummary(
                    downloadSpeedBps = (kbPerSec * 1024).toLong(),
                    uploadSpeedBps = 0L,
                    activeCount = items.count { it.state == DownloadState.DOWNLOADING },
                    totalCount = items.size,
                    clientName = "SABnzbd",
                    clientVersion = queue["version"]?.jsonPrimitive?.content,
                ),
                items = items,
            )
        }
    }

    private suspend fun sabAction(
        baseUrl: String,
        config: ServiceEndpointConfig,
        modeAndParams: String,
    ): ApiResult<Unit> {
        val keyParam = if (config.apiKey.isNotBlank()) "&apikey=${urlEncode(config.apiKey.trim())}" else ""
        val req = Request.Builder().url("$baseUrl/api?mode=$modeAndParams&output=json$keyParam").get().build()
        return clientProvider().executeApiCall(req) { _, _ -> Unit }
    }
}
