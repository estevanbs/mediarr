package com.mediarr.app.data.api

import com.mediarr.app.core.model.ArrSystemStatus
import com.mediarr.app.core.model.ProwlarrHealthIssue
import com.mediarr.app.core.model.ProwlarrIndexer
import com.mediarr.app.core.model.ProwlarrSearchResult
import com.mediarr.app.core.model.ServiceEndpointConfig
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class ProwlarrApiClient(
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
            .url("$baseUrl/api/v1/system/status")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<ArrSystemStatus>(body)
        }
    }

    suspend fun getIndexers(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<ProwlarrIndexer>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/indexer")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(ProwlarrIndexer.serializer()), body)
        }
    }

    suspend fun getHealth(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<ProwlarrHealthIssue>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/health")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(ProwlarrHealthIssue.serializer()), body)
        }
    }

    suspend fun search(
        baseUrl: String,
        config: ServiceEndpointConfig,
        query: String,
        limit: Int = 50,
    ): ApiResult<List<ProwlarrSearchResult>> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/search?query=${urlEncode(query.trim())}&type=search&limit=$limit")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(ProwlarrSearchResult.serializer()), body)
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
            .url("$baseUrl/api/v1/search")
            .withApiKey(config)
            .post(payload.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun testAllIndexers(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<Unit> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/indexer/testall")
            .withApiKey(config)
            .post("{}".toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }
}
