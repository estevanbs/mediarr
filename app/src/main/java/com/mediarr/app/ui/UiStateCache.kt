package com.mediarr.app.ui

import com.mediarr.app.core.model.ArrQueueItem
import com.mediarr.app.core.model.BazarrHistoryItem
import com.mediarr.app.core.model.BazarrProvidersOverview
import com.mediarr.app.core.model.BazarrWantedEpisode
import com.mediarr.app.core.model.BazarrWantedMovie
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyseerrMediaResult
import com.mediarr.app.core.model.JellyseerrRequest
import com.mediarr.app.core.model.ProwlarrHealthIssue
import com.mediarr.app.core.model.ProwlarrIndexer
import com.mediarr.app.core.model.RadarrMovie
import com.mediarr.app.core.model.ServiceHealth
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.core.model.SonarrCalendarEpisode
import com.mediarr.app.core.model.SonarrSeries
import com.mediarr.app.core.model.TailscaleStatus
import com.mediarr.app.core.model.TransferSummary
import com.mediarr.app.data.api.DownloadsSnapshot
import java.util.concurrent.ConcurrentHashMap

/**
 * Process-scoped in-memory UI cache so switching bottom tabs, sub-tabs, or returning from detail
 * screens renders already-fetched content immediately without blank flashes or layout jumps.
 */
class UiStateCache {
    // Dashboard
    @Volatile var tailscaleStatus: TailscaleStatus? = null
    @Volatile var healthMap: Map<ServiceType, ServiceHealth> = emptyMap()
    @Volatile var dashboardResumeItems: List<JellyfinItem> = emptyList()
    @Volatile var dashboardTransferSummary: TransferSummary? = null

    // Jellyfin
    @Volatile var jellyfinLibraries: List<JellyfinItem> = emptyList()
    @Volatile var jellyfinResumeItems: List<JellyfinItem> = emptyList()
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

    // Downloads
    @Volatile var downloadsSnapshot: DownloadsSnapshot? = null
}
