package com.mediarr.app.data.api

import com.mediarr.app.core.model.ArrQualityProfile
import com.mediarr.app.core.model.ArrQueueItem
import com.mediarr.app.core.model.ArrRelease
import com.mediarr.app.core.model.ArrRootFolder
import com.mediarr.app.core.model.ArrSystemStatus
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.core.model.SonarrCalendarEpisode
import com.mediarr.app.core.model.SonarrQueueResponse
import com.mediarr.app.core.model.SonarrSeries
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.time.temporal.ChronoUnit

class SonarrApiClient(
    private val clientProvider: () -> OkHttpClient,
) {

    private fun Request.Builder.withApiKey(config: ServiceEndpointConfig): Request.Builder {
        if (config.apiKey.isNotBlank()) {
            header("X-Api-Key", config.apiKey.trim())
        }
        return this
    }

    suspend fun getSystemStatus(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<ArrSystemStatus> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/system/status")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<ArrSystemStatus>(body)
        }
    }

    suspend fun getSeries(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<SonarrSeries>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/series")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(SonarrSeries.serializer()), body)
        }
    }

    suspend fun lookupSeries(
        baseUrl: String,
        config: ServiceEndpointConfig,
        term: String,
    ): ApiResult<List<SonarrSeries>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/series/lookup?term=${urlEncode(term.trim())}")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(SonarrSeries.serializer()), body)
        }
    }

    suspend fun getQueue(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<ArrQueueItem>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/queue?page=1&pageSize=40&includeSeries=true&includeEpisode=true")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<SonarrQueueResponse>(body).records
        }
    }

    suspend fun getCalendar(
        baseUrl: String,
        config: ServiceEndpointConfig,
        daysAhead: Long = 14,
    ): ApiResult<List<SonarrCalendarEpisode>> {
        val now = Instant.now().truncatedTo(ChronoUnit.SECONDS)
        val end = now.plus(daysAhead, ChronoUnit.DAYS)
        val request = Request.Builder()
            .url("$baseUrl/api/v3/calendar?start=$now&end=$end&includeSeries=true")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(SonarrCalendarEpisode.serializer()), body)
        }
    }

    suspend fun getQualityProfiles(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<ArrQualityProfile>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/qualityprofile")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(ArrQualityProfile.serializer()), body)
        }
    }

    suspend fun getRootFolders(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<ArrRootFolder>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/rootfolder")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(ArrRootFolder.serializer()), body)
        }
    }

    suspend fun addSeries(
        baseUrl: String,
        config: ServiceEndpointConfig,
        series: SonarrSeries,
        qualityProfileId: Int,
        rootFolderPath: String,
    ): ApiResult<SonarrSeries> {
        val payload = buildJsonObject {
            put("title", series.title)
            put("tvdbId", series.tvdbId)
            put("qualityProfileId", qualityProfileId)
            put("rootFolderPath", rootFolderPath)
            put("monitored", true)
            put("seasonFolder", true)
            put("addOptions", buildJsonObject {
                put("searchForMissingEpisodes", true)
            })
        }.toString()
        val request = Request.Builder()
            .url("$baseUrl/api/v3/series")
            .withApiKey(config)
            .post(payload.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<SonarrSeries>(body)
        }
    }

    suspend fun triggerSeriesSearch(
        baseUrl: String,
        config: ServiceEndpointConfig,
        seriesId: Int,
    ): ApiResult<Unit> {
        val payload = buildJsonObject {
            put("name", "SeriesSearch")
            put("seriesId", seriesId)
        }.toString()
        return executeCommand(baseUrl, config, payload)
    }

    suspend fun triggerRssSync(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<Unit> {
        val payload = buildJsonObject {
            put("name", "RssSync")
        }.toString()
        return executeCommand(baseUrl, config, payload)
    }

    suspend fun toggleMonitored(
        baseUrl: String,
        config: ServiceEndpointConfig,
        seriesId: Int,
        monitored: Boolean,
    ): ApiResult<SonarrSeries> {
        val getReq = Request.Builder()
            .url("$baseUrl/api/v3/series/$seriesId")
            .withApiKey(config)
            .get()
            .build()
        val rawRes = clientProvider().executeApiCall(getReq) { _, body ->
            ApiJson.instance.parseToJsonElement(body).jsonObject
        }
        if (rawRes is ApiResult.Error) return rawRes
        val updatedJson = JsonObject((rawRes as ApiResult.Success).data + ("monitored" to JsonPrimitive(monitored))).toString()
        val putReq = Request.Builder()
            .url("$baseUrl/api/v3/series/$seriesId")
            .withApiKey(config)
            .put(updatedJson.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(putReq) { _, body ->
            ApiJson.instance.decodeFromString<SonarrSeries>(body)
        }
    }

    suspend fun getReleases(
        baseUrl: String,
        config: ServiceEndpointConfig,
        seriesId: Int,
    ): ApiResult<List<ArrRelease>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/release?seriesId=$seriesId")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(ArrRelease.serializer()), body)
        }
    }

    suspend fun grabRelease(
        baseUrl: String,
        config: ServiceEndpointConfig,
        guid: String,
        indexerId: Int,
    ): ApiResult<Unit> {
        val payload = buildJsonObject {
            put("guid", guid)
            put("indexerId", indexerId)
        }.toString()
        val request = Request.Builder()
            .url("$baseUrl/api/v3/release")
            .withApiKey(config)
            .post(payload.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun deleteSeries(
        baseUrl: String,
        config: ServiceEndpointConfig,
        seriesId: Int,
        deleteFiles: Boolean = false,
        addImportListExclusion: Boolean = false,
    ): ApiResult<Unit> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/series/$seriesId?deleteFiles=$deleteFiles&addImportListExclusion=$addImportListExclusion")
            .withApiKey(config)
            .delete()
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun deleteQueueItem(
        baseUrl: String,
        config: ServiceEndpointConfig,
        queueId: Int,
        blocklist: Boolean = false,
    ): ApiResult<Unit> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/queue/$queueId?removeFromClient=true&blocklist=$blocklist")
            .withApiKey(config)
            .delete()
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    private suspend fun executeCommand(
        baseUrl: String,
        config: ServiceEndpointConfig,
        payload: String,
    ): ApiResult<Unit> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/command")
            .withApiKey(config)
            .post(payload.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }
}
