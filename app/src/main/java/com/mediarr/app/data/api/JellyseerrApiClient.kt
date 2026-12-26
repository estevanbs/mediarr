package com.mediarr.app.data.api

import com.mediarr.app.core.model.JellyseerrMediaDetail
import com.mediarr.app.core.model.JellyseerrMediaResult
import com.mediarr.app.core.model.JellyseerrPagedResults
import com.mediarr.app.core.model.JellyseerrPersonCreditsResponse
import com.mediarr.app.core.model.JellyseerrRequest
import com.mediarr.app.core.model.JellyseerrRequestsResponse
import com.mediarr.app.core.model.JellyseerrServiceDetail
import com.mediarr.app.core.model.JellyseerrServiceServer
import com.mediarr.app.core.model.JellyseerrStatus
import com.mediarr.app.core.model.ServiceEndpointConfig
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class JellyseerrApiClient(
    private val clientProvider: () -> OkHttpClient,
) {

    private fun Request.Builder.withSeerrAuth(config: ServiceEndpointConfig): Request.Builder {
        if (config.apiKey.isNotBlank()) {
            header("X-Api-Key", config.apiKey.trim())
        }
        return this
    }

    suspend fun getStatus(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<JellyseerrStatus> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/status")
            .withSeerrAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrStatus>(body)
        }
    }

    suspend fun loginLocal(
        baseUrl: String,
        email: String,
        password: String,
    ): ApiResult<Unit> {
        val payload = buildJsonObject {
            put("email", email)
            put("password", password)
        }.toString()
        val request = Request.Builder()
            .url("$baseUrl/api/v1/auth/local")
            .post(payload.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun getTrending(
        baseUrl: String,
        config: ServiceEndpointConfig,
        page: Int = 1,
    ): ApiResult<JellyseerrPagedResults> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/discover/trending?page=$page")
            .withSeerrAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrPagedResults>(body)
        }
    }

    suspend fun getPopularMovies(
        baseUrl: String,
        config: ServiceEndpointConfig,
        page: Int = 1,
    ): ApiResult<JellyseerrPagedResults> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/discover/movies?page=$page")
            .withSeerrAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrPagedResults>(body)
        }
    }

    suspend fun getPopularTv(
        baseUrl: String,
        config: ServiceEndpointConfig,
        page: Int = 1,
    ): ApiResult<JellyseerrPagedResults> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/discover/tv?page=$page")
            .withSeerrAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrPagedResults>(body)
        }
    }

    suspend fun search(
        baseUrl: String,
        config: ServiceEndpointConfig,
        query: String,
        page: Int = 1,
    ): ApiResult<JellyseerrPagedResults> {
        val encoded = urlEncode(query.trim())
        val request = Request.Builder()
            .url("$baseUrl/api/v1/search?query=$encoded&page=$page")
            .withSeerrAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrPagedResults>(body)
        }
    }

    suspend fun getRequests(
        baseUrl: String,
        config: ServiceEndpointConfig,
        take: Int = 30,
        filter: String = "all",
    ): ApiResult<List<JellyseerrRequest>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/request?take=$take&skip=0&filter=$filter&sort=added")
            .withSeerrAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrRequestsResponse>(body).results
        }
    }

    suspend fun getMediaDetail(
        baseUrl: String,
        config: ServiceEndpointConfig,
        mediaType: String,
        mediaId: Int,
    ): ApiResult<JellyseerrMediaDetail> {
        val segment = if (mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
        val request = Request.Builder()
            .url("$baseUrl/api/v1/$segment/$mediaId")
            .withSeerrAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrMediaDetail>(body)
        }
    }

    suspend fun getRecommendations(
        baseUrl: String,
        config: ServiceEndpointConfig,
        mediaType: String,
        mediaId: Int,
        page: Int = 1,
    ): ApiResult<List<JellyseerrMediaResult>> {
        val segment = if (mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
        val recReq = Request.Builder()
            .url("$baseUrl/api/v1/$segment/$mediaId/recommendations?page=$page")
            .withSeerrAuth(config)
            .get()
            .build()
        val recRes = clientProvider().executeApiCall(recReq) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrPagedResults>(body).results
        }
        if (recRes is ApiResult.Success && recRes.data.isNotEmpty()) {
            return recRes
        }
        val simReq = Request.Builder()
            .url("$baseUrl/api/v1/$segment/$mediaId/similar?page=$page")
            .withSeerrAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(simReq) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrPagedResults>(body).results
        }
    }

    suspend fun getPersonCredits(
        baseUrl: String,
        config: ServiceEndpointConfig,
        personId: Int,
    ): ApiResult<List<JellyseerrMediaResult>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/person/$personId/combined_credits")
            .withSeerrAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrPersonCreditsResponse>(body)
                .cast
                .filter { it.mediaType == "movie" || it.mediaType == "tv" }
                .distinctBy { "${it.mediaType}_${it.id}" }
        }
    }

    suspend fun getServiceServers(
        baseUrl: String,
        config: ServiceEndpointConfig,
        mediaType: String,
    ): ApiResult<List<JellyseerrServiceServer>> {
        val service = if (mediaType.equals("tv", ignoreCase = true)) "sonarr" else "radarr"
        val request = Request.Builder()
            .url("$baseUrl/api/v1/service/$service")
            .withSeerrAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(JellyseerrServiceServer.serializer()), body)
        }
    }

    suspend fun getServiceDetail(
        baseUrl: String,
        config: ServiceEndpointConfig,
        mediaType: String,
        serverId: Int,
    ): ApiResult<JellyseerrServiceDetail> {
        val service = if (mediaType.equals("tv", ignoreCase = true)) "sonarr" else "radarr"
        val request = Request.Builder()
            .url("$baseUrl/api/v1/service/$service/$serverId")
            .withSeerrAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrServiceDetail>(body)
        }
    }

    suspend fun createRequest(
        baseUrl: String,
        config: ServiceEndpointConfig,
        mediaType: String,
        mediaId: Int,
        is4k: Boolean = false,
        serverId: Int? = null,
        profileId: Int? = null,
        rootFolder: String? = null,
        seasons: List<Int>? = null,
        allSeasons: Boolean = true,
    ): ApiResult<JellyseerrRequest> {
        val payload = buildJsonObject {
            put("mediaType", mediaType)
            put("mediaId", mediaId)
            put("is4k", is4k)
            if (serverId != null) put("serverId", serverId)
            if (profileId != null) put("profileId", profileId)
            if (!rootFolder.isNullOrBlank()) put("rootFolder", rootFolder)
            if (mediaType.equals("tv", ignoreCase = true)) {
                if (!seasons.isNullOrEmpty()) {
                    put("seasons", buildJsonArray { seasons.forEach { add(JsonPrimitive(it)) } })
                } else if (allSeasons) {
                    put("seasons", "all")
                } else {
                    put("seasons", buildJsonArray { add(JsonPrimitive(1)) })
                }
            }
        }.toString()
        val request = Request.Builder()
            .url("$baseUrl/api/v1/request")
            .withSeerrAuth(config)
            .post(payload.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyseerrRequest>(body)
        }
    }

    suspend fun updateRequestStatus(
        baseUrl: String,
        config: ServiceEndpointConfig,
        requestId: Int,
        approve: Boolean,
    ): ApiResult<Unit> {
        val action = if (approve) "approve" else "decline"
        val request = Request.Builder()
            .url("$baseUrl/api/v1/request/$requestId/$action")
            .withSeerrAuth(config)
            .post("{}".toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun deleteRequest(
        baseUrl: String,
        config: ServiceEndpointConfig,
        requestId: Int,
    ): ApiResult<Unit> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/request/$requestId")
            .withSeerrAuth(config)
            .delete()
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }
}
