package com.mediarr.app.ui.jellyfin

import android.content.Context
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.BazarrManualCandidate
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import java.util.Locale

data class BazarrManualTarget(
    val id: Int,
    val isEpisode: Boolean,
    val title: String,
)

data class BazarrManualSearchOutcome(
    val target: BazarrManualTarget? = null,
    val candidates: List<BazarrManualCandidate> = emptyList(),
    val errorMessage: String? = null,
)

private suspend fun resolveBazarrTarget(
    container: AppContainer,
    config: ServerConfig,
    title: String,
    isSeriesOrEpisode: Boolean,
    seriesName: String?,
    seasonNumber: Int?,
    episodeNumber: Int?,
): Triple<BazarrManualTarget?, List<com.mediarr.app.core.model.BazarrSubtitleItem>, String?> {
    val baseUrl = config.resolveBaseUrl(ServiceType.BAZARR) ?: return Triple(null, emptyList(), "Bazarr is not configured")
    val svc = config.serviceConfig(ServiceType.BAZARR)
    val queryTitle = (seriesName ?: title).trim()

    if (!isSeriesOrEpisode) {
        val moviesRes = container.bazarrApi.getMovies(baseUrl, svc)
        if (moviesRes is ApiResult.Error) return Triple(null, emptyList(), moviesRes.message)
        val match = (moviesRes as ApiResult.Success).data.firstOrNull {
            it.title.equals(queryTitle, ignoreCase = true) ||
                it.title.contains(queryTitle, ignoreCase = true) ||
                queryTitle.contains(it.title, ignoreCase = true)
        } ?: return Triple(null, emptyList(), null)
        return Triple(BazarrManualTarget(match.radarrId, isEpisode = false, title = match.title), match.subtitles, null)
    }

    val seriesRes = container.bazarrApi.getSeries(baseUrl, svc)
    if (seriesRes is ApiResult.Error) return Triple(null, emptyList(), seriesRes.message)
    val seriesMatch = (seriesRes as ApiResult.Success).data.firstOrNull {
        it.title.equals(queryTitle, ignoreCase = true) ||
            it.title.contains(queryTitle, ignoreCase = true) ||
            queryTitle.contains(it.title, ignoreCase = true)
    } ?: return Triple(null, emptyList(), null)

    val epsRes = container.bazarrApi.getEpisodesForSeries(baseUrl, svc, seriesMatch.sonarrSeriesId)
    if (epsRes is ApiResult.Error) return Triple(null, emptyList(), epsRes.message)
    val episodes = (epsRes as ApiResult.Success).data
    val epMatch = episodes.firstOrNull { ep ->
        seasonNumber != null && episodeNumber != null &&
            ep.season == seasonNumber && ep.episode == episodeNumber
    } ?: episodes.firstOrNull { ep ->
        ep.title.equals(title, ignoreCase = true) || title.contains(ep.title, ignoreCase = true)
    } ?: episodes.firstOrNull()
        ?: return Triple(null, emptyList(), null)

    return Triple(
        BazarrManualTarget(epMatch.sonarrEpisodeId, isEpisode = true, title = "${seriesMatch.title} S${epMatch.season}E${epMatch.episode}"),
        epMatch.subtitles,
        null,
    )
}

suspend fun triggerBazarrSubtitleSync(
    context: Context,
    container: AppContainer,
    config: ServerConfig,
    title: String,
    isSeriesOrEpisode: Boolean,
    seriesName: String? = null,
    seasonNumber: Int? = null,
    episodeNumber: Int? = null,
    preferredLanguage: String = "",
): String {
    val baseUrl = config.resolveBaseUrl(ServiceType.BAZARR) ?: return "Bazarr is not configured"
    val svc = config.serviceConfig(ServiceType.BAZARR)
    val (target, subs, err) = resolveBazarrTarget(
        container, config, title, isSeriesOrEpisode, seriesName, seasonNumber, episodeNumber,
    )
    if (err != null) return err
    if (target == null) return context.getString(R.string.sub_bazarr_not_found)

    val externalSubs = subs.filter { !it.path.isNullOrBlank() }
    if (externalSubs.isEmpty()) return context.getString(R.string.sub_bazarr_no_external)

    val normLang = normalizeLanguageCode(preferredLanguage)
    val chosen = (if (normLang.isNotEmpty()) {
        externalSubs.firstOrNull {
            matchesLanguagePreference(it.code2, normLang) || matchesLanguagePreference(it.code3, normLang)
        }
    } else {
        null
    }) ?: externalSubs.first()

    val res = container.bazarrApi.syncSubtitle(
        baseUrl = baseUrl,
        config = svc,
        mediaType = if (target.isEpisode) "episode" else "movie",
        id = target.id,
        language = chosen.code2.ifBlank { "pb" },
        path = chosen.path!!,
        forced = chosen.forced,
        hi = chosen.hi,
    )
    return when (res) {
        is ApiResult.Success -> context.getString(R.string.sub_bazarr_sync_queued, target.title)
        is ApiResult.Error -> res.message
    }
}

suspend fun loadBazarrManualCandidates(
    context: Context,
    container: AppContainer,
    config: ServerConfig,
    title: String,
    isSeriesOrEpisode: Boolean,
    seriesName: String? = null,
    seasonNumber: Int? = null,
    episodeNumber: Int? = null,
): BazarrManualSearchOutcome {
    val baseUrl = config.resolveBaseUrl(ServiceType.BAZARR)
        ?: return BazarrManualSearchOutcome(errorMessage = "Bazarr is not configured")
    val svc = config.serviceConfig(ServiceType.BAZARR)
    val (target, _, err) = resolveBazarrTarget(
        container, config, title, isSeriesOrEpisode, seriesName, seasonNumber, episodeNumber,
    )
    if (err != null) return BazarrManualSearchOutcome(errorMessage = err)
    if (target == null) return BazarrManualSearchOutcome(errorMessage = context.getString(R.string.sub_bazarr_not_found))

    return when (val res = container.bazarrApi.searchManualSubtitles(baseUrl, svc, target.isEpisode, target.id)) {
        is ApiResult.Success -> BazarrManualSearchOutcome(target = target, candidates = res.data)
        is ApiResult.Error -> BazarrManualSearchOutcome(target = target, errorMessage = res.message)
    }
}

suspend fun downloadBazarrManualCandidate(
    context: Context,
    container: AppContainer,
    config: ServerConfig,
    target: BazarrManualTarget,
    candidate: BazarrManualCandidate,
): String {
    val baseUrl = config.resolveBaseUrl(ServiceType.BAZARR) ?: return "Bazarr is not configured"
    val svc = config.serviceConfig(ServiceType.BAZARR)
    return when (val res = container.bazarrApi.downloadManualSubtitle(baseUrl, svc, target.isEpisode, target.id, candidate)) {
        is ApiResult.Success -> context.getString(R.string.sub_bazarr_manual_downloaded, candidate.provider)
        is ApiResult.Error -> res.message
    }
}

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
