package com.mediarr.app.data.api

import com.mediarr.app.core.model.ArrQualityProfile
import com.mediarr.app.core.model.ArrQueueItem
import com.mediarr.app.core.model.ArrRelease
import com.mediarr.app.core.model.ArrRootFolder
import com.mediarr.app.core.model.ArrSystemStatus
import com.mediarr.app.core.model.RadarrMovie
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.core.model.SonarrQueueResponse
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class RadarrApiClient(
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

    suspend fun getMovies(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<RadarrMovie>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/movie")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(RadarrMovie.serializer()), body)
        }
    }

    suspend fun lookupMovies(
        baseUrl: String,
        config: ServiceEndpointConfig,
        term: String,
    ): ApiResult<List<RadarrMovie>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/movie/lookup?term=${urlEncode(term.trim())}")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(RadarrMovie.serializer()), body)
        }
    }

    suspend fun getQueue(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<ArrQueueItem>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/queue?page=1&pageSize=40&includeMovie=true")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<SonarrQueueResponse>(body).records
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

    suspend fun addMovie(
        baseUrl: String,
        config: ServiceEndpointConfig,
        movie: RadarrMovie,
        qualityProfileId: Int,
        rootFolderPath: String,
    ): ApiResult<RadarrMovie> {
        val payload = buildJsonObject {
            put("title", movie.title)
            put("tmdbId", movie.tmdbId)
            put("year", movie.year)
            put("qualityProfileId", qualityProfileId)
            put("rootFolderPath", rootFolderPath)
            put("monitored", true)
            put("addOptions", buildJsonObject {
                put("searchForMovie", true)
            })
        }.toString()
        val request = Request.Builder()
            .url("$baseUrl/api/v3/movie")
            .withApiKey(config)
            .post(payload.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<RadarrMovie>(body)
        }
    }

    suspend fun triggerMovieSearch(
        baseUrl: String,
        config: ServiceEndpointConfig,
        movieId: Int,
    ): ApiResult<Unit> {
        val payload = buildJsonObject {
            put("name", "MoviesSearch")
            put("movieIds", buildJsonArray { add(JsonPrimitive(movieId)) })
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
        movieId: Int,
        monitored: Boolean,
    ): ApiResult<RadarrMovie> {
        val getReq = Request.Builder()
            .url("$baseUrl/api/v3/movie/$movieId")
            .withApiKey(config)
            .get()
            .build()
        val rawRes = clientProvider().executeApiCall(getReq) { _, body ->
            ApiJson.instance.parseToJsonElement(body).jsonObject
        }
        if (rawRes is ApiResult.Error) return rawRes
        val updatedJson = JsonObject((rawRes as ApiResult.Success).data + ("monitored" to JsonPrimitive(monitored))).toString()
        val putReq = Request.Builder()
            .url("$baseUrl/api/v3/movie/$movieId")
            .withApiKey(config)
            .put(updatedJson.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(putReq) { _, body ->
            ApiJson.instance.decodeFromString<RadarrMovie>(body)
        }
    }

    suspend fun getReleases(
        baseUrl: String,
        config: ServiceEndpointConfig,
        movieId: Int,
    ): ApiResult<List<ArrRelease>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/release?movieId=$movieId")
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

    suspend fun deleteMovie(
        baseUrl: String,
        config: ServiceEndpointConfig,
        movieId: Int,
        deleteFiles: Boolean = false,
        addImportExclusion: Boolean = false,
    ): ApiResult<Unit> {
        val request = Request.Builder()
            .url("$baseUrl/api/v3/movie/$movieId?deleteFiles=$deleteFiles&addImportExclusion=$addImportExclusion")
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
