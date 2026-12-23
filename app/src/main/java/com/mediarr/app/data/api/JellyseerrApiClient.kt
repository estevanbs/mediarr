package com.mediarr.app.data.api

import com.mediarr.app.core.model.JellyseerrPagedResults
import com.mediarr.app.core.model.JellyseerrRequest
import com.mediarr.app.core.model.JellyseerrRequestsResponse
import com.mediarr.app.core.model.JellyseerrStatus
import com.mediarr.app.core.model.ServiceEndpointConfig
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

    suspend fun createRequest(
        baseUrl: String,
        config: ServiceEndpointConfig,
        mediaType: String,
        mediaId: Int,
        is4k: Boolean = false,
        allSeasons: Boolean = true,
    ): ApiResult<JellyseerrRequest> {
        val payload = buildJsonObject {
            put("mediaType", mediaType)
            put("mediaId", mediaId)
            put("is4k", is4k)
            if (mediaType.equals("tv", ignoreCase = true) && allSeasons) {
                put("seasons", "all")
            } else if (mediaType.equals("tv", ignoreCase = true)) {
                put("seasons", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive(1)) })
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
