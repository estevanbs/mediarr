package com.mediarr.app.data.api

import com.mediarr.app.core.model.LingarrMovie
import com.mediarr.app.core.model.LingarrPagedResponse
import com.mediarr.app.core.model.LingarrShow
import com.mediarr.app.core.model.LingarrStatistics
import com.mediarr.app.core.model.LingarrTranslationRequest
import com.mediarr.app.core.model.LingarrVersionInfo
import com.mediarr.app.core.model.ServiceEndpointConfig
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class LingarrApiClient(
    private val clientProvider: () -> OkHttpClient,
) {

    private fun Request.Builder.withApiKey(config: ServiceEndpointConfig): Request.Builder {
        if (config.apiKey.isNotBlank()) {
            header("X-Api-Key", config.apiKey.trim())
        }
        return this
    }

    suspend fun getVersion(baseUrl: String): ApiResult<LingarrVersionInfo> {
        val request = Request.Builder()
            .url("$baseUrl/api/version")
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<LingarrVersionInfo>(body)
        }
    }

    suspend fun getActiveTranslations(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<LingarrTranslationRequest>> {
        val request = Request.Builder()
            .url("$baseUrl/api/translationRequest/active")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(LingarrTranslationRequest.serializer()), body)
        }
    }

    suspend fun getTranslationRequests(
        baseUrl: String,
        config: ServiceEndpointConfig,
        pageNumber: Int = 1,
        searchQuery: String = "",
    ): ApiResult<LingarrPagedResponse<LingarrTranslationRequest>> {
        val query = urlEncode(searchQuery.trim())
        val url = "$baseUrl/api/translationRequest/requests" +
            "?pageNumber=$pageNumber&searchQuery=$query&orderBy=CreatedAt&ascending=false"
        val request = Request.Builder()
            .url(url)
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(
                LingarrPagedResponse.serializer(LingarrTranslationRequest.serializer()),
                body,
            )
        }
    }

    suspend fun getMovies(
        baseUrl: String,
        config: ServiceEndpointConfig,
        pageNumber: Int = 1,
        searchQuery: String = "",
    ): ApiResult<LingarrPagedResponse<LingarrMovie>> {
        val query = urlEncode(searchQuery.trim())
        val url = "$baseUrl/api/media/movies?pageNumber=$pageNumber&searchQuery=$query&orderBy=Title&ascending=true"
        val request = Request.Builder()
            .url(url)
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(
                LingarrPagedResponse.serializer(LingarrMovie.serializer()),
                body,
            )
        }
    }

    suspend fun getShows(
        baseUrl: String,
        config: ServiceEndpointConfig,
        pageNumber: Int = 1,
        searchQuery: String = "",
    ): ApiResult<LingarrPagedResponse<LingarrShow>> {
        val query = urlEncode(searchQuery.trim())
        val url = "$baseUrl/api/media/shows?pageNumber=$pageNumber&searchQuery=$query&orderBy=Title&ascending=true"
        val request = Request.Builder()
            .url(url)
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(
                LingarrPagedResponse.serializer(LingarrShow.serializer()),
                body,
            )
        }
    }

    suspend fun getStatistics(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<LingarrStatistics> {
        val request = Request.Builder()
            .url("$baseUrl/api/statistics")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<LingarrStatistics>(body)
        }
    }

    suspend fun bulkTranslate(
        baseUrl: String,
        config: ServiceEndpointConfig,
        mediaIds: List<Int>,
        targetLanguage: String,
        mediaType: String,
    ): ApiResult<Unit> {
        val payload = buildJsonObject {
            put("mediaIds", buildJsonArray { mediaIds.forEach { add(JsonPrimitive(it)) } })
            put("targetLanguage", targetLanguage)
            put("mediaType", mediaType)
        }.toString()
        val request = Request.Builder()
            .url("$baseUrl/api/translate/bulk")
            .withApiKey(config)
            .post(payload.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun cancelRequest(
        baseUrl: String,
        config: ServiceEndpointConfig,
        translationRequest: LingarrTranslationRequest,
    ): ApiResult<Unit> = postRequestAction(baseUrl, config, "cancel", translationRequest)

    suspend fun retryRequest(
        baseUrl: String,
        config: ServiceEndpointConfig,
        translationRequest: LingarrTranslationRequest,
    ): ApiResult<Unit> = postRequestAction(baseUrl, config, "retry", translationRequest)

    suspend fun removeRequest(
        baseUrl: String,
        config: ServiceEndpointConfig,
        translationRequest: LingarrTranslationRequest,
    ): ApiResult<Unit> = postRequestAction(baseUrl, config, "remove", translationRequest)

    suspend fun syncLibraries(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<Unit> {
        val moviesReq = Request.Builder()
            .url("$baseUrl/api/schedule/job/index/movies")
            .withApiKey(config)
            .post("{}".toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        val moviesRes = clientProvider().executeApiCall(moviesReq) { _, _ -> Unit }
        if (moviesRes is ApiResult.Error) return moviesRes

        val showsReq = Request.Builder()
            .url("$baseUrl/api/schedule/job/index/shows")
            .withApiKey(config)
            .post("{}".toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(showsReq) { _, _ -> Unit }
    }

    private suspend fun postRequestAction(
        baseUrl: String,
        config: ServiceEndpointConfig,
        action: String,
        translationRequest: LingarrTranslationRequest,
    ): ApiResult<Unit> {
        val payload = ApiJson.instance.encodeToString(
            LingarrTranslationRequest.serializer(),
            translationRequest,
        )
        val request = Request.Builder()
            .url("$baseUrl/api/translationRequest/$action")
            .withApiKey(config)
            .post(payload.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }
}
