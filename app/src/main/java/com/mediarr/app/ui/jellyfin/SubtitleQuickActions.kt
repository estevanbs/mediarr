package com.mediarr.app.ui.jellyfin

import android.content.Context
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import java.util.Locale

suspend fun triggerBazarrSubtitleSearch(
    context: Context,
    container: AppContainer,
    config: ServerConfig,
    title: String,
    isSeriesOrEpisode: Boolean,
    seriesName: String? = null,
    preferredLanguage: String = "",
): String {
    val baseUrl = config.resolveBaseUrl(ServiceType.BAZARR) ?: return "Bazarr is not configured"
    val svc = config.serviceConfig(ServiceType.BAZARR)
    val queryTitle = (seriesName ?: title).trim()
    val normLang = normalizeLanguageCode(preferredLanguage).ifBlank {
        normalizeLanguageCode(Locale.getDefault().toLanguageTag()).ifBlank { "en" }
    }
    val bazarrCode = when {
        normLang.startsWith("pt") -> "pb"
        else -> baseLanguageCode(normLang).ifBlank { "en" }
    }

    if (!isSeriesOrEpisode) {
        val wantedRes = container.bazarrApi.getWantedMovies(baseUrl, svc, length = 100)
        val match = (wantedRes as? ApiResult.Success)?.data?.firstOrNull {
            it.title.equals(queryTitle, ignoreCase = true) ||
                it.title.contains(queryTitle, ignoreCase = true) ||
                queryTitle.contains(it.title, ignoreCase = true)
        }
        if (match != null) {
            val lang = match.missingSubtitles.firstOrNull {
                matchesLanguagePreference(it.code2, normLang) || matchesLanguagePreference(it.code3, normLang)
            } ?: match.missingSubtitles.firstOrNull()
            val code = lang?.code2?.ifBlank { bazarrCode } ?: bazarrCode
            val res = container.bazarrApi.searchMovieSubtitle(
                baseUrl = baseUrl,
                config = svc,
                radarrId = match.radarrId,
                languageCode2 = code,
                hi = lang?.hi ?: false,
                forced = lang?.forced ?: false,
            )
            return when (res) {
                is ApiResult.Success -> context.getString(R.string.sub_bazarr_triggered, match.title)
                is ApiResult.Error -> res.message
            }
        }
    } else {
        val wantedRes = container.bazarrApi.getWantedEpisodes(baseUrl, svc, length = 100)
        val match = (wantedRes as? ApiResult.Success)?.data?.firstOrNull { ep ->
            val seriesMatch = ep.seriesTitle.equals(queryTitle, ignoreCase = true) ||
                ep.seriesTitle.contains(queryTitle, ignoreCase = true) ||
                queryTitle.contains(ep.seriesTitle, ignoreCase = true)
            val titleMatch = ep.episodeTitle.equals(title, ignoreCase = true) ||
                title.contains(ep.episodeTitle, ignoreCase = true)
            seriesMatch && (titleMatch || queryTitle.equals(title, ignoreCase = true))
        } ?: (wantedRes as? ApiResult.Success)?.data?.firstOrNull { ep ->
            ep.seriesTitle.equals(queryTitle, ignoreCase = true) ||
                ep.seriesTitle.contains(queryTitle, ignoreCase = true)
        }
        if (match != null) {
            val lang = match.missingSubtitles.firstOrNull {
                matchesLanguagePreference(it.code2, normLang) || matchesLanguagePreference(it.code3, normLang)
            } ?: match.missingSubtitles.firstOrNull()
            val code = lang?.code2?.ifBlank { bazarrCode } ?: bazarrCode
            val res = container.bazarrApi.searchEpisodeSubtitle(
                baseUrl = baseUrl,
                config = svc,
                seriesId = match.sonarrSeriesId,
                episodeId = match.sonarrEpisodeId,
                languageCode2 = code,
                hi = lang?.hi ?: false,
                forced = lang?.forced ?: false,
            )
            return when (res) {
                is ApiResult.Success -> context.getString(R.string.sub_bazarr_triggered, match.seriesTitle)
                is ApiResult.Error -> res.message
            }
        }
    }

    return when (val task = container.bazarrApi.runWantedSearchTask(baseUrl, svc, forMovies = !isSeriesOrEpisode)) {
        is ApiResult.Success -> context.getString(R.string.sub_bazarr_wanted_fallback)
        is ApiResult.Error -> task.message
    }
}

suspend fun triggerLingarrTranslation(
    context: Context,
    container: AppContainer,
    config: ServerConfig,
    title: String,
    isSeriesOrEpisode: Boolean,
    seriesName: String? = null,
    targetLanguage: String = "pt",
): String {
    val baseUrl = config.resolveBaseUrl(ServiceType.LINGARR) ?: return "Lingarr is not configured"
    val svc = config.serviceConfig(ServiceType.LINGARR)
    val queryTitle = (seriesName ?: title).trim()
    val normTarget = baseLanguageCode(normalizeLanguageCode(targetLanguage)).ifBlank { "pt" }

    return if (!isSeriesOrEpisode) {
        when (val res = container.lingarrApi.getMovies(baseUrl, svc, pageNumber = 1, searchQuery = queryTitle)) {
            is ApiResult.Success -> {
                val match = res.data.items.firstOrNull { it.title.equals(queryTitle, ignoreCase = true) }
                    ?: res.data.items.firstOrNull()
                if (match == null) {
                    context.getString(R.string.sub_lingarr_not_found)
                } else {
                    when (val tr = container.lingarrApi.bulkTranslate(baseUrl, svc, listOf(match.id), normTarget, "Movie")) {
                        is ApiResult.Success -> context.getString(R.string.lingarr_translate_queued, match.title, normTarget.uppercase())
                        is ApiResult.Error -> tr.message
                    }
                }
            }
            is ApiResult.Error -> res.message
        }
    } else {
        when (val res = container.lingarrApi.getShows(baseUrl, svc, pageNumber = 1, searchQuery = queryTitle)) {
            is ApiResult.Success -> {
                val match = res.data.items.firstOrNull { it.title.equals(queryTitle, ignoreCase = true) }
                    ?: res.data.items.firstOrNull()
                if (match == null) {
                    context.getString(R.string.sub_lingarr_not_found)
                } else {
                    when (val tr = container.lingarrApi.bulkTranslate(baseUrl, svc, listOf(match.id), normTarget, "Show")) {
                        is ApiResult.Success -> context.getString(R.string.lingarr_translate_queued, match.title, normTarget.uppercase())
                        is ApiResult.Error -> tr.message
                    }
                }
            }
            is ApiResult.Error -> res.message
        }
    }
}
