package com.mediarr.app.ui

import android.content.Context
import com.mediarr.app.core.model.ArrQueueItem
import com.mediarr.app.core.model.BazarrHistoryItem
import com.mediarr.app.core.model.BazarrProvidersOverview
import com.mediarr.app.core.model.BazarrWantedEpisode
import com.mediarr.app.core.model.BazarrWantedMovie
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyseerrMediaResult
import com.mediarr.app.core.model.JellyseerrRequest
import com.mediarr.app.core.model.LingarrMovie
import com.mediarr.app.core.model.LingarrShow
import com.mediarr.app.core.model.LingarrStatistics
import com.mediarr.app.core.model.LingarrTranslationRequest
import com.mediarr.app.core.model.ProwlarrHealthIssue
import com.mediarr.app.core.model.ProwlarrIndexer
import com.mediarr.app.core.model.RadarrMovie
import com.mediarr.app.core.model.ServiceHealth
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.core.model.SonarrCalendarEpisode
import com.mediarr.app.core.model.SonarrSeries
import com.mediarr.app.core.model.TailscaleStatus
import com.mediarr.app.core.model.TransferSummary
import com.mediarr.app.data.api.ApiJson
import com.mediarr.app.data.api.AppUpdateInfo
import com.mediarr.app.data.api.DownloadsSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class PersistedUiCacheSnapshot(
    val dashboardResumeItems: List<JellyfinItem> = emptyList(),
    val dashboardNextUpItems: List<JellyfinItem> = emptyList(),
    val dashboardUpcomingEpisodes: List<SonarrCalendarEpisode> = emptyList(),
    val jellyfinLibraries: List<JellyfinItem> = emptyList(),
    val jellyfinResumeItems: List<JellyfinItem> = emptyList(),
    val jellyfinItemsByKey: Map<String, List<JellyfinItem>> = emptyMap(),
    val seerrResultsByKey: Map<String, List<JellyseerrMediaResult>> = emptyMap(),
    val seerrRequests: List<JellyseerrRequest>? = null,
    val sonarrSeries: List<SonarrSeries>? = null,
    val radarrMovies: List<RadarrMovie>? = null,
    val bazarrWantedMovies: List<BazarrWantedMovie>? = null,
    val bazarrWantedEpisodes: List<BazarrWantedEpisode>? = null,
    val bazarrHistory: List<BazarrHistoryItem>? = null,
    val prowlarrIndexers: List<ProwlarrIndexer>? = null,
    val lingarrMovies: List<LingarrMovie>? = null,
    val lingarrShows: List<LingarrShow>? = null,
    val lingarrRequests: List<LingarrTranslationRequest>? = null,
)

/**
 * Process-scoped in-memory UI cache backed by lightweight JSON disk persistence so both
 * tab switches and cold launches (even offline) render cached data immediately.
 */
class UiStateCache internal constructor(
    private val cacheFile: File?,
) {
    constructor(context: Context? = null) : this(
        cacheFile = context?.let { File(it.filesDir, "mediarr_ui_cache.json") },
    )

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Any()

    // Dashboard (live status is memory-only; resume items persist to disk)
    @Volatile var tailscaleStatus: TailscaleStatus? = null
    @Volatile var healthMap: Map<ServiceType, ServiceHealth> = emptyMap()
    @Volatile var dashboardResumeItems: List<JellyfinItem> = emptyList()
    @Volatile var dashboardNextUpItems: List<JellyfinItem> = emptyList()
    @Volatile var dashboardUpcomingEpisodes: List<SonarrCalendarEpisode> = emptyList()
    @Volatile var dashboardTransferSummary: TransferSummary? = null
    @Volatile var availableUpdate: AppUpdateInfo? = null
    @Volatile var updateChecked: Boolean = false

    // Jellyfin
    @Volatile var jellyfinLibraries: List<JellyfinItem> = emptyList()
    @Volatile var jellyfinResumeItems: List<JellyfinItem> = emptyList()
    @Volatile var jellyfinNextUpItems: List<JellyfinItem> = emptyList()
    val jellyfinItemsByKey = ConcurrentHashMap<String, List<JellyfinItem>>()

    // Jellyseerr
    val seerrResultsByKey = ConcurrentHashMap<String, List<JellyseerrMediaResult>>()
    @Volatile var seerrRequests: List<JellyseerrRequest>? = null

    // Sonarr
    @Volatile var sonarrSeries: List<SonarrSeries>? = null
    @Volatile var sonarrQueue: List<ArrQueueItem>? = null
    @Volatile var sonarrCalendar: List<SonarrCalendarEpisode>? = null

    // Radarr
    @Volatile var radarrMovies: List<RadarrMovie>? = null
    @Volatile var radarrQueue: List<ArrQueueItem>? = null

    // Bazarr
    @Volatile var bazarrWantedMovies: List<BazarrWantedMovie>? = null
    @Volatile var bazarrWantedEpisodes: List<BazarrWantedEpisode>? = null
    val bazarrProvidersByFrame = ConcurrentHashMap<String, BazarrProvidersOverview>()
    @Volatile var bazarrHistory: List<BazarrHistoryItem>? = null

    // Prowlarr
    @Volatile var prowlarrIndexers: List<ProwlarrIndexer>? = null
    @Volatile var prowlarrHealth: List<ProwlarrHealthIssue> = emptyList()

    // Lingarr
    @Volatile var lingarrMovies: List<LingarrMovie>? = null
    @Volatile var lingarrShows: List<LingarrShow>? = null
    @Volatile var lingarrRequests: List<LingarrTranslationRequest>? = null
    @Volatile var lingarrStats: LingarrStatistics? = null

    // Downloads
    @Volatile var downloadsSnapshot: DownloadsSnapshot? = null

    init {
        loadFromDisk()
    }

    private fun loadFromDisk() {
        val file = cacheFile ?: return
        if (!file.exists()) return
        runCatching {
            val raw = file.readText()
            if (raw.isBlank()) return
            val snap = ApiJson.instance.decodeFromString<PersistedUiCacheSnapshot>(raw)
            dashboardResumeItems = snap.dashboardResumeItems
            dashboardNextUpItems = snap.dashboardNextUpItems
            dashboardUpcomingEpisodes = snap.dashboardUpcomingEpisodes
            jellyfinLibraries = snap.jellyfinLibraries
            jellyfinResumeItems = snap.jellyfinResumeItems
            jellyfinNextUpItems = snap.dashboardNextUpItems
            jellyfinItemsByKey.putAll(snap.jellyfinItemsByKey)
            seerrResultsByKey.putAll(snap.seerrResultsByKey)
            seerrRequests = snap.seerrRequests
            sonarrSeries = snap.sonarrSeries
            radarrMovies = snap.radarrMovies
            bazarrWantedMovies = snap.bazarrWantedMovies
            bazarrWantedEpisodes = snap.bazarrWantedEpisodes
            bazarrHistory = snap.bazarrHistory
            prowlarrIndexers = snap.prowlarrIndexers
            lingarrMovies = snap.lingarrMovies
            lingarrShows = snap.lingarrShows
            lingarrRequests = snap.lingarrRequests
        }
    }

    private data class DeletedTitleTombstone(
        val normalizedTitle: String,
        val year: Int?,
        val expiresAtMs: Long,
    )

    private val recentlyDeletedTitles = ConcurrentHashMap<String, DeletedTitleTombstone>()

    private fun matchesDeletedTitle(
        item: JellyfinItem,
        normalizedTitle: String,
        year: Int?,
    ): Boolean {
        val nameMatches = item.name.equals(normalizedTitle, ignoreCase = true) ||
            item.seriesName.equals(normalizedTitle, ignoreCase = true)
        if (!nameMatches) return false
        if (year != null && item.productionYear != null && item.seriesName.isNullOrBlank()) {
            return item.productionYear == year
        }
        return true
    }

    fun pruneJellyfinTitle(
        title: String,
        year: Int? = null,
        nowMs: Long = System.currentTimeMillis(),
        tombstoneTtlMs: Long = DEFAULT_DELETED_TOMBSTONE_TTL_MS,
    ) {
        val normalized = title.trim()
        if (normalized.isEmpty()) return
        val tombstoneKey = "${normalized.lowercase()}|${year ?: ""}"
        recentlyDeletedTitles[tombstoneKey] = DeletedTitleTombstone(
            normalizedTitle = normalized,
            year = year,
            expiresAtMs = nowMs + tombstoneTtlMs,
        )
        fun matches(item: JellyfinItem): Boolean = matchesDeletedTitle(item, normalized, year)
        dashboardResumeItems = dashboardResumeItems.filterNot(::matches)
        dashboardNextUpItems = dashboardNextUpItems.filterNot(::matches)
        jellyfinResumeItems = jellyfinResumeItems.filterNot(::matches)
        jellyfinNextUpItems = jellyfinNextUpItems.filterNot(::matches)
        jellyfinItemsByKey.keys.toList().forEach { key ->
            jellyfinItemsByKey[key]?.let { list ->
                val filtered = list.filterNot(::matches)
                if (filtered.size != list.size) {
                    jellyfinItemsByKey[key] = filtered
                }
            }
        }
    }

    fun filterDeletedJellyfinItems(
        items: List<JellyfinItem>,
        nowMs: Long = System.currentTimeMillis(),
    ): List<JellyfinItem> {
        if (recentlyDeletedTitles.isEmpty() || items.isEmpty()) return items
        val active = recentlyDeletedTitles.entries.mapNotNull { (key, entry) ->
            if (entry.expiresAtMs <= nowMs) {
                recentlyDeletedTitles.remove(key)
                null
            } else {
                entry
            }
        }
        if (active.isEmpty()) return items
        return items.filterNot { item ->
            active.any { tombstone ->
                matchesDeletedTitle(item, tombstone.normalizedTitle, tombstone.year)
            }
        }
    }

    companion object {
        internal const val DEFAULT_DELETED_TOMBSTONE_TTL_MS = 60_000L
    }

    fun persistAsync() {
        if (cacheFile == null) return
        val snapshot = buildSnapshot()
        ioScope.launch {
            writeSnapshot(snapshot)
        }
    }

    internal fun persistNow() {
        writeSnapshot(buildSnapshot())
    }

    private fun buildSnapshot(): PersistedUiCacheSnapshot = PersistedUiCacheSnapshot(
        dashboardResumeItems = dashboardResumeItems.take(20),
        dashboardNextUpItems = dashboardNextUpItems.take(20),
        dashboardUpcomingEpisodes = dashboardUpcomingEpisodes.take(15),
        jellyfinLibraries = jellyfinLibraries,
        jellyfinResumeItems = jellyfinResumeItems.take(20),
        jellyfinItemsByKey = jellyfinItemsByKey.entries.take(12).associate { (k, v) -> k to v.take(60) },
        seerrResultsByKey = seerrResultsByKey.entries.take(8).associate { (k, v) -> k to v.take(40) },
        seerrRequests = seerrRequests?.take(40),
        sonarrSeries = sonarrSeries,
        radarrMovies = radarrMovies,
        bazarrWantedMovies = bazarrWantedMovies?.take(60),
        bazarrWantedEpisodes = bazarrWantedEpisodes?.take(60),
        bazarrHistory = bazarrHistory?.take(40),
        prowlarrIndexers = prowlarrIndexers,
        lingarrMovies = lingarrMovies?.take(60),
        lingarrShows = lingarrShows?.take(60),
        lingarrRequests = lingarrRequests?.take(40),
    )

    private fun writeSnapshot(snapshot: PersistedUiCacheSnapshot) {
        val file = cacheFile ?: return
        synchronized(writeLock) {
            runCatching {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(ApiJson.instance.encodeToString(PersistedUiCacheSnapshot.serializer(), snapshot))
                tmp.renameTo(file)
            }
        }
    }
}
