package com.mediarr.app.data.api

import com.mediarr.app.core.model.BazarrEpisodeRecord
import com.mediarr.app.core.model.BazarrEpisodesResponse
import com.mediarr.app.core.model.BazarrHistoryItem
import com.mediarr.app.core.model.BazarrHistoryResponse
import com.mediarr.app.core.model.BazarrHistoryStatsResponse
import com.mediarr.app.core.model.BazarrManualCandidate
import com.mediarr.app.core.model.BazarrManualSearchResponse
import com.mediarr.app.core.model.BazarrMovieRecord
import com.mediarr.app.core.model.BazarrMoviesResponse
import com.mediarr.app.core.model.BazarrProviderStatus
import com.mediarr.app.core.model.BazarrProviderUsage
import com.mediarr.app.core.model.BazarrProvidersOverview
import com.mediarr.app.core.model.BazarrProvidersResponse
import com.mediarr.app.core.model.BazarrSeriesRecord
import com.mediarr.app.core.model.BazarrSeriesResponse
import com.mediarr.app.core.model.BazarrStatusData
import com.mediarr.app.core.model.BazarrStatusWrapper
import com.mediarr.app.core.model.BazarrTimeFrame
import com.mediarr.app.core.model.BazarrWantedEpisode
import com.mediarr.app.core.model.BazarrWantedEpisodesResponse
import com.mediarr.app.core.model.BazarrWantedMovie
import com.mediarr.app.core.model.BazarrWantedMoviesResponse
import com.mediarr.app.core.model.ServiceEndpointConfig
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class BazarrApiClient(
    private val clientProvider: () -> OkHttpClient,
) {

    private fun Request.Builder.withApiKey(config: ServiceEndpointConfig): Request.Builder {
        if (config.apiKey.isNotBlank()) {
            header("X-API-KEY", config.apiKey.trim())
        }
        return this
    }

    suspend fun getStatus(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<BazarrStatusData> {
        val request = Request.Builder()
            .url("$baseUrl/api/system/status")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<BazarrStatusWrapper>(body).data
        }
    }

    suspend fun getWantedMovies(
        baseUrl: String,
        config: ServiceEndpointConfig,
        length: Int = 50,
    ): ApiResult<List<BazarrWantedMovie>> {
        val request = Request.Builder()
            .url("$baseUrl/api/movies/wanted?start=0&length=$length")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<BazarrWantedMoviesResponse>(body).data
        }
    }

    suspend fun getWantedEpisodes(
        baseUrl: String,
        config: ServiceEndpointConfig,
        length: Int = 50,
    ): ApiResult<List<BazarrWantedEpisode>> {
        val request = Request.Builder()
            .url("$baseUrl/api/episodes/wanted?start=0&length=$length")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<BazarrWantedEpisodesResponse>(body).data
        }
    }

    suspend fun getMovieHistory(
        baseUrl: String,
        config: ServiceEndpointConfig,
        length: Int = 25,
    ): ApiResult<List<BazarrHistoryItem>> {
        val request = Request.Builder()
            .url("$baseUrl/api/movies/history?start=0&length=$length")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<BazarrHistoryResponse>(body).data
        }
    }

    suspend fun getEpisodeHistory(
        baseUrl: String,
        config: ServiceEndpointConfig,
        length: Int = 25,
    ): ApiResult<List<BazarrHistoryItem>> {
        val request = Request.Builder()
            .url("$baseUrl/api/episodes/history?start=0&length=$length")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<BazarrHistoryResponse>(body).data
        }
    }

    suspend fun searchMovieSubtitle(
        baseUrl: String,
        config: ServiceEndpointConfig,
        radarrId: Int,
        languageCode2: String,
        hi: Boolean = false,
        forced: Boolean = false,
    ): ApiResult<Unit> {
        val url = "$baseUrl/api/movies/subtitles?radarrid=$radarrId&language=${urlEncode(languageCode2)}&hi=$hi&forced=$forced"
        val request = Request.Builder()
            .url(url)
            .withApiKey(config)
            .patch("".toRequestBody(null))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun searchEpisodeSubtitle(
        baseUrl: String,
        config: ServiceEndpointConfig,
        seriesId: Int,
        episodeId: Int,
        languageCode2: String,
        hi: Boolean = false,
        forced: Boolean = false,
    ): ApiResult<Unit> {
        val url = "$baseUrl/api/episodes/subtitles?seriesid=$seriesId&episodeid=$episodeId&language=${urlEncode(languageCode2)}&hi=$hi&forced=$forced"
        val request = Request.Builder()
            .url(url)
            .withApiKey(config)
            .patch("".toRequestBody(null))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun getMovies(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<BazarrMovieRecord>> {
        val request = Request.Builder()
            .url("$baseUrl/api/movies?start=0&length=-1")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<BazarrMoviesResponse>(body).data
        }
    }

    suspend fun getSeries(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<BazarrSeriesRecord>> {
        val request = Request.Builder()
            .url("$baseUrl/api/series?start=0&length=-1")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<BazarrSeriesResponse>(body).data
        }
    }

    suspend fun getEpisodesForSeries(
        baseUrl: String,
        config: ServiceEndpointConfig,
        seriesId: Int,
    ): ApiResult<List<BazarrEpisodeRecord>> {
        val request = Request.Builder()
            .url("$baseUrl/api/episodes?seriesid[]=$seriesId")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<BazarrEpisodesResponse>(body).data
        }
    }

    suspend fun syncSubtitle(
        baseUrl: String,
        config: ServiceEndpointConfig,
        mediaType: String,
        id: Int,
        language: String,
        path: String,
        forced: Boolean = false,
        hi: Boolean = false,
        maxOffsetSeconds: Int = 60,
    ): ApiResult<Unit> {
        val forcedFlag = if (forced) "True" else "False"
        val hiFlag = if (hi) "True" else "False"
        val url = "$baseUrl/api/subtitles?action=sync&type=${urlEncode(mediaType)}&id=$id" +
            "&language=${urlEncode(language)}&path=${urlEncode(path)}" +
            "&forced=$forcedFlag&hi=$hiFlag&gss=True&max_offset_seconds=$maxOffsetSeconds"
        val request = Request.Builder()
            .url(url)
            .withApiKey(config)
            .patch("".toRequestBody(null))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun searchManualSubtitles(
        baseUrl: String,
        config: ServiceEndpointConfig,
        isEpisode: Boolean,
        id: Int,
    ): ApiResult<List<BazarrManualCandidate>> {
        val url = if (isEpisode) {
            "$baseUrl/api/providers/episodes?episodeid=$id"
        } else {
            "$baseUrl/api/providers/movies?radarrid=$id"
        }
        val request = Request.Builder()
            .url(url)
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<BazarrManualSearchResponse>(body)
                .data
                .sortedByDescending { it.score }
        }
    }

    suspend fun downloadManualSubtitle(
        baseUrl: String,
        config: ServiceEndpointConfig,
        isEpisode: Boolean,
        id: Int,
        candidate: BazarrManualCandidate,
    ): ApiResult<Unit> {
        val url = if (isEpisode) {
            "$baseUrl/api/providers/episodes?episodeid=$id"
        } else {
            "$baseUrl/api/providers/movies?radarrid=$id"
        }
        val body = FormBody.Builder()
            .add("hi", candidate.hearingImpaired)
            .add("forced", candidate.forced)
            .add("provider", candidate.provider)
            .add("subtitle", candidate.subtitle)
            .build()
        val request = Request.Builder()
            .url(url)
            .withApiKey(config)
            .post(body)
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun runWantedSearchTask(
        baseUrl: String,
        config: ServiceEndpointConfig,
        forMovies: Boolean,
    ): ApiResult<Unit> {
        val taskId = if (forMovies) {
            "wanted_search_missing_subtitles_movies"
        } else {
            "wanted_search_missing_subtitles_series"
        }
        val body = FormBody.Builder()
            .add("taskid", taskId)
            .build()
        val request = Request.Builder()
            .url("$baseUrl/api/system/tasks")
            .withApiKey(config)
            .post(body)
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun getProviders(
        baseUrl: String,
        config: ServiceEndpointConfig,
        historyOnly: Boolean = false,
    ): ApiResult<List<BazarrProviderStatus>> {
        val query = if (historyOnly) "?history=true" else ""
        val request = Request.Builder()
            .url("$baseUrl/api/providers$query")
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<BazarrProvidersResponse>(body).data
        }
    }

    suspend fun resetProviders(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<Unit> {
        val body = FormBody.Builder()
            .add("action", "reset")
            .build()
        val request = Request.Builder()
            .url("$baseUrl/api/providers?action=reset")
            .withApiKey(config)
            .post(body)
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun getHistoryStats(
        baseUrl: String,
        config: ServiceEndpointConfig,
        timeFrame: BazarrTimeFrame = BazarrTimeFrame.MONTH,
        provider: String = "All",
    ): ApiResult<BazarrHistoryStatsResponse> {
        val url = "$baseUrl/api/history/stats?timeFrame=${urlEncode(timeFrame.apiValue)}&action=All&provider=${urlEncode(provider)}&language=All"
        val request = Request.Builder()
            .url(url)
            .withApiKey(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<BazarrHistoryStatsResponse>(body)
        }
    }

    suspend fun getProvidersWithUsage(
        baseUrl: String,
        config: ServiceEndpointConfig,
        timeFrame: BazarrTimeFrame = BazarrTimeFrame.MONTH,
    ): ApiResult<BazarrProvidersOverview> = coroutineScope {
        val providersDeferred = async { getProviders(baseUrl, config) }
        val overallStatsDeferred = async { getHistoryStats(baseUrl, config, timeFrame, provider = "All") }

        val providersRes = providersDeferred.await()
        if (providersRes is ApiResult.Error) return@coroutineScope providersRes

        val providers = (providersRes as ApiResult.Success).data
        val overallStats = (overallStatsDeferred.await() as? ApiResult.Success)?.data

        val usageList = providers.map { provider ->
            async {
                val stats = (getHistoryStats(baseUrl, config, timeFrame, provider = provider.name) as? ApiResult.Success)?.data
                BazarrProviderUsage(
                    provider = provider,
                    movieDownloads = stats?.totalMovies ?: 0,
                    episodeDownloads = stats?.totalSeries ?: 0,
                )
            }
        }.awaitAll()

        val sorted = usageList.sortedWith(
            compareBy<BazarrProviderUsage> { it.provider.isGood }
                .thenByDescending { it.totalDownloads }
                .thenBy { it.provider.name.lowercase() }
        )

        ApiResult.Success(
            BazarrProvidersOverview(
                providers = sorted,
                totalMovies = overallStats?.totalMovies ?: sorted.sumOf { it.movieDownloads },
                totalEpisodes = overallStats?.totalSeries ?: sorted.sumOf { it.episodeDownloads },
            ),
            latencyMs = providersRes.latencyMs,
        )
    }
}
