package com.mediarr.app.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ==================== JELLYFIN ====================

@Serializable
data class JellyfinPublicInfo(
    @SerialName("ServerName") val serverName: String = "",
    @SerialName("Version") val version: String = "",
    @SerialName("Id") val id: String = "",
)

@Serializable
data class JellyfinAuthRequest(
    @SerialName("Username") val username: String,
    @SerialName("Pw") val pw: String,
)

@Serializable
data class JellyfinAuthResponse(
    @SerialName("AccessToken") val accessToken: String = "",
    @SerialName("User") val user: JellyfinUser? = null,
    @SerialName("ServerId") val serverId: String = "",
)

@Serializable
data class JellyfinUser(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
)

@Serializable
data class JellyfinItemsResponse(
    @SerialName("Items") val items: List<JellyfinItem> = emptyList(),
    @SerialName("TotalRecordCount") val totalRecordCount: Int = 0,
)

@Serializable
data class JellyfinItem(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("Type") val type: String = "",
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("CommunityRating") val communityRating: Double? = null,
    @SerialName("OfficialRating") val officialRating: String? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("SeasonName") val seasonName: String? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @SerialName("ImageTags") val imageTags: Map<String, String> = emptyMap(),
    @SerialName("BackdropImageTags") val backdropImageTags: List<String> = emptyList(),
    @SerialName("UserData") val userData: JellyfinUserData? = null,
    @SerialName("MediaSources") val mediaSources: List<JellyfinMediaSource> = emptyList(),
) {
    val isPlayable: Boolean
        get() = type.equals("Movie", ignoreCase = true) ||
            type.equals("Episode", ignoreCase = true) ||
            type.equals("Video", ignoreCase = true)

    val isSeries: Boolean
        get() = type.equals("Series", ignoreCase = true)

    val playbackProgressFraction: Float
        get() {
            val total = runTimeTicks ?: return 0f
            val pos = userData?.playbackPositionTicks ?: return 0f
            if (total <= 0L || pos <= 0L) return 0f
            return (pos.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
}

@Serializable
data class JellyfinUserData(
    @SerialName("PlaybackPositionTicks") val playbackPositionTicks: Long = 0L,
    @SerialName("Played") val played: Boolean = false,
    @SerialName("UnplayedItemCount") val unplayedItemCount: Int? = null,
)

@Serializable
data class JellyfinPlaybackInfoResponse(
    @SerialName("MediaSources") val mediaSources: List<JellyfinMediaSource> = emptyList(),
    @SerialName("PlaySessionId") val playSessionId: String? = null,
)

@Serializable
data class JellyfinMediaSource(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("Container") val container: String? = null,
    @SerialName("Path") val path: String? = null,
    @SerialName("SupportsDirectPlay") val supportsDirectPlay: Boolean = true,
    @SerialName("SupportsDirectStream") val supportsDirectStream: Boolean = true,
    @SerialName("SupportsTranscoding") val supportsTranscoding: Boolean = true,
    @SerialName("TranscodingUrl") val transcodingUrl: String? = null,
    @SerialName("MediaStreams") val mediaStreams: List<JellyfinMediaStream> = emptyList(),
)

@Serializable
data class JellyfinMediaStream(
    @SerialName("Index") val index: Int = 0,
    @SerialName("Type") val type: String = "",
    @SerialName("Codec") val codec: String? = null,
    @SerialName("Language") val language: String? = null,
    @SerialName("DisplayTitle") val displayTitle: String? = null,
    @SerialName("Title") val title: String? = null,
    @SerialName("IsDefault") val isDefault: Boolean = false,
    @SerialName("IsExternal") val isExternal: Boolean = false,
    @SerialName("DeliveryUrl") val deliveryUrl: String? = null,
)

@Serializable
data class JellyfinSessionInfo(
    @SerialName("Id") val id: String = "",
    @SerialName("UserId") val userId: String? = null,
    @SerialName("UserName") val userName: String? = null,
    @SerialName("Client") val client: String = "",
    @SerialName("DeviceName") val deviceName: String = "",
    @SerialName("DeviceId") val deviceId: String = "",
    @SerialName("SupportsRemoteControl") val supportsRemoteControl: Boolean = false,
    @SerialName("SupportsMediaControl") val supportsMediaControl: Boolean = false,
    @SerialName("PlayState") val playState: JellyfinPlayState? = null,
    @SerialName("NowPlayingItem") val nowPlayingItem: JellyfinItem? = null,
    @SerialName("Capabilities") val capabilities: JellyfinClientCapabilities? = null,
) {
    val displayLabel: String
        get() = listOf(deviceName, client)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" • ")
            .ifBlank { "Jellyfin Device" }

    val isControllable: Boolean
        get() = supportsRemoteControl || supportsMediaControl || capabilities?.supportsMediaControl == true
}

@Serializable
data class JellyfinPlayState(
    @SerialName("PositionTicks") val positionTicks: Long? = null,
    @SerialName("CanSeek") val canSeek: Boolean = false,
    @SerialName("IsPaused") val isPaused: Boolean = false,
    @SerialName("IsMuted") val isMuted: Boolean = false,
    @SerialName("VolumeLevel") val volumeLevel: Int? = null,
    @SerialName("AudioStreamIndex") val audioStreamIndex: Int? = null,
    @SerialName("SubtitleStreamIndex") val subtitleStreamIndex: Int? = null,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
)

@Serializable
data class JellyfinClientCapabilities(
    @SerialName("PlayableMediaTypes") val playableMediaTypes: List<String> = emptyList(),
    @SerialName("SupportedCommands") val supportedCommands: List<String> = emptyList(),
    @SerialName("SupportsMediaControl") val supportsMediaControl: Boolean = false,
)

// ==================== JELLYSEERR ====================

@Serializable
data class JellyseerrStatus(
    val version: String = "",
    val commitTag: String = "",
    val updateAvailable: Boolean = false,
)

@Serializable
data class JellyseerrPagedResults(
    val page: Int = 1,
    val totalPages: Int = 1,
    val totalResults: Int = 0,
    val results: List<JellyseerrMediaResult> = emptyList(),
)

@Serializable
data class JellyseerrMediaResult(
    val id: Int = 0,
    val mediaType: String = "movie",
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val releaseDate: String? = null,
    val firstAirDate: String? = null,
    val voteAverage: Double? = null,
    val mediaInfo: JellyseerrMediaInfo? = null,
) {
    val displayTitle: String get() = title ?: name ?: "Untitled"
    val year: String? get() = (releaseDate ?: firstAirDate)?.take(4)?.takeIf { it.length == 4 }
    val tmdbPosterUrl: String? get() = posterPath?.let { "https://image.tmdb.org/t/p/w342$it" }
}

@Serializable
data class JellyseerrMediaInfo(
    val id: Int = 0,
    val tmdbId: Int = 0,
    val mediaType: String = "movie",
    val status: Int = 1, // 1=Unknown, 2=Pending, 3=Processing, 4=PartiallyAvailable, 5=Available
) {
    val statusLabel: String
        get() = when (status) {
            2 -> "Pending"
            3 -> "Processing"
            4 -> "Partial"
            5 -> "Available"
            else -> "Not Requested"
        }
}

@Serializable
data class JellyseerrRequestsResponse(
    val results: List<JellyseerrRequest> = emptyList(),
)

@Serializable
data class JellyseerrRequest(
    val id: Int = 0,
    val status: Int = 1, // 1=Pending Approval, 2=Approved, 3=Declined
    val type: String = "movie",
    val is4k: Boolean = false,
    val createdAt: String? = null,
    val media: JellyseerrMediaInfo? = null,
    val requestedBy: JellyseerrUser? = null,
) {
    val statusLabel: String
        get() = when (status) {
            1 -> "Pending Approval"
            2 -> "Approved"
            3 -> "Declined"
            4 -> "Failed"
            5 -> "Completed"
            else -> "Status $status"
        }
}

@Serializable
data class JellyseerrUser(
    val id: Int = 0,
    val displayName: String? = null,
    val email: String? = null,
    val jellyfinUsername: String? = null,
) {
    val label: String get() = displayName ?: jellyfinUsername ?: email ?: "User"
}

// ==================== SONARR ====================

@Serializable
data class ArrSystemStatus(
    val appName: String = "",
    val version: String = "",
    val instanceName: String? = null,
)

@Serializable
data class ArrImage(
    val coverType: String = "",
    val remoteUrl: String? = null,
    val url: String? = null,
)

@Serializable
data class ArrQualityProfile(
    val id: Int = 0,
    val name: String = "",
)

@Serializable
data class ArrRootFolder(
    val id: Int = 0,
    val path: String = "",
    val freeSpace: Long = 0L,
)

@Serializable
data class ArrReleaseQualityInfo(
    val name: String = "",
)

@Serializable
data class ArrReleaseQualityWrapper(
    val quality: ArrReleaseQualityInfo? = null,
)

@Serializable
data class ArrRelease(
    val guid: String = "",
    val title: String = "",
    val indexer: String = "",
    val indexerId: Int = 0,
    val size: Long = 0L,
    val seeders: Int? = null,
    val leechers: Int? = null,
    val age: Int = 0,
    val protocol: String = "",
    val rejected: Boolean = false,
    val rejections: List<String> = emptyList(),
    val quality: ArrReleaseQualityWrapper? = null,
) {
    val qualityName: String get() = quality?.quality?.name.orEmpty()
}

@Serializable
data class SonarrSeriesStatistics(
    val seasonCount: Int = 0,
    val episodeFileCount: Int = 0,
    val episodeCount: Int = 0,
    val totalEpisodeCount: Int = 0,
    val sizeOnDisk: Long = 0L,
    val percentOfEpisodes: Double = 0.0,
)

@Serializable
data class SonarrSeries(
    val id: Int = 0,
    val title: String = "",
    val year: Int = 0,
    val status: String = "",
    val overview: String? = null,
    val network: String? = null,
    val monitored: Boolean = true,
    val tvdbId: Int = 0,
    val qualityProfileId: Int = 0,
    val path: String? = null,
    val images: List<ArrImage> = emptyList(),
    val statistics: SonarrSeriesStatistics? = null,
) {
    val posterUrl: String?
        get() = images.firstOrNull { it.coverType.equals("poster", ignoreCase = true) }?.remoteUrl

    fun resolvePosterUrl(baseUrl: String, apiKey: String): String? {
        val poster = images.firstOrNull { it.coverType.equals("poster", ignoreCase = true) }
        val base = baseUrl.trim().trimEnd('/')
        if (id > 0 && base.isNotEmpty() && poster != null) {
            val keyPart = apiKey.trim().takeIf { it.isNotEmpty() }?.let { "?apikey=$it" }.orEmpty()
            return "$base/api/v3/mediacover/$id/poster-250.jpg$keyPart"
        }
        return poster?.remoteUrl?.replace("/t/p/original/", "/t/p/w342/")
    }
}

@Serializable
data class SonarrQueueResponse(
    val totalRecords: Int = 0,
    val records: List<ArrQueueItem> = emptyList(),
)

@Serializable
data class ArrQueueItem(
    val id: Int = 0,
    val title: String = "",
    val status: String = "",
    val trackedDownloadStatus: String? = null,
    val trackedDownloadState: String? = null,
    val size: Double = 0.0,
    val sizeleft: Double = 0.0,
    val timeleft: String? = null,
    val protocol: String? = null,
    val downloadClient: String? = null,
) {
    val progress: Float
        get() = if (size > 0.0) ((size - sizeleft) / size).toFloat().coerceIn(0f, 1f) else 0f
}

@Serializable
data class SonarrCalendarEpisode(
    val id: Int = 0,
    val seriesId: Int = 0,
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val title: String = "",
    val airDateUtc: String? = null,
    val hasFile: Boolean = false,
    val monitored: Boolean = true,
    val series: SonarrSeries? = null,
)

// ==================== RADARR ====================

@Serializable
data class RadarrMovie(
    val id: Int = 0,
    val title: String = "",
    val year: Int = 0,
    val status: String = "",
    val overview: String? = null,
    val monitored: Boolean = true,
    val hasFile: Boolean = false,
    val isAvailable: Boolean = false,
    val tmdbId: Int = 0,
    val sizeOnDisk: Long = 0L,
    val qualityProfileId: Int = 0,
    val runtime: Int = 0,
    val images: List<ArrImage> = emptyList(),
) {
    val posterUrl: String?
        get() = images.firstOrNull { it.coverType.equals("poster", ignoreCase = true) }?.remoteUrl

    fun resolvePosterUrl(baseUrl: String, apiKey: String): String? {
        val poster = images.firstOrNull { it.coverType.equals("poster", ignoreCase = true) }
        val base = baseUrl.trim().trimEnd('/')
        if (id > 0 && base.isNotEmpty() && poster != null) {
            val keyPart = apiKey.trim().takeIf { it.isNotEmpty() }?.let { "?apikey=$it" }.orEmpty()
            return "$base/api/v3/mediacover/$id/poster-250.jpg$keyPart"
        }
        return poster?.remoteUrl?.replace("/t/p/original/", "/t/p/w342/")
    }
}

// ==================== BAZARR ====================

@Serializable
data class BazarrStatusWrapper(
    val data: BazarrStatusData = BazarrStatusData(),
)

@Serializable
data class BazarrStatusData(
    @SerialName("bazarr_version") val bazarrVersion: String = "",
    @SerialName("sonarr_version") val sonarrVersion: String = "",
    @SerialName("radarr_version") val radarrVersion: String = "",
    @SerialName("operating_system") val operatingSystem: String = "",
)

@Serializable
data class BazarrLanguage(
    val name: String = "",
    val code2: String = "",
    val code3: String = "",
    val forced: Boolean = false,
    val hi: Boolean = false,
)

@Serializable
data class BazarrWantedMoviesResponse(
    val data: List<BazarrWantedMovie> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class BazarrWantedMovie(
    val radarrId: Int = 0,
    val title: String = "",
    @SerialName("missing_subtitles") val missingSubtitles: List<BazarrLanguage> = emptyList(),
)

@Serializable
data class BazarrWantedEpisodesResponse(
    val data: List<BazarrWantedEpisode> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class BazarrWantedEpisode(
    val sonarrSeriesId: Int = 0,
    val sonarrEpisodeId: Int = 0,
    val seriesTitle: String = "",
    val episodeTitle: String = "",
    @SerialName("episode_number") val episodeNumber: String = "",
    @SerialName("missing_subtitles") val missingSubtitles: List<BazarrLanguage> = emptyList(),
)

@Serializable
data class BazarrHistoryResponse(
    val data: List<BazarrHistoryItem> = emptyList(),
)

@Serializable
data class BazarrHistoryItem(
    val id: Int = 0,
    val title: String? = null,
    val seriesTitle: String? = null,
    val episodeTitle: String? = null,
    val description: String = "",
    val provider: String? = null,
    val timestamp: String? = null,
    val score: String? = null,
) {
    val displayName: String
        get() = title ?: listOfNotNull(seriesTitle, episodeTitle).joinToString(" - ").ifBlank { "Subtitle Event" }
}

@Serializable
data class BazarrProvidersResponse(
    val data: List<BazarrProviderStatus> = emptyList(),
)

@Serializable
data class BazarrProviderStatus(
    val name: String = "",
    val status: String = "",
    val retry: String = "-",
) {
    val isGood: Boolean
        get() = status.equals("Good", ignoreCase = true)

    val hasRetryWindow: Boolean
        get() = retry.isNotBlank() && retry.trim() != "-"
}

@Serializable
data class BazarrHistoryStatPoint(
    val date: String = "",
    val count: Int = 0,
)

@Serializable
data class BazarrHistoryStatsResponse(
    val series: List<BazarrHistoryStatPoint> = emptyList(),
    val movies: List<BazarrHistoryStatPoint> = emptyList(),
) {
    val totalSeries: Int get() = series.sumOf { it.count }
    val totalMovies: Int get() = movies.sumOf { it.count }
    val totalCount: Int get() = totalSeries + totalMovies
}

enum class BazarrTimeFrame(
    val apiValue: String,
    val label: String,
) {
    WEEK("week", "7d"),
    MONTH("month", "30d"),
    TRIMESTER("trimester", "90d"),
    YEAR("year", "1y"),
}

data class BazarrProviderUsage(
    val provider: BazarrProviderStatus,
    val movieDownloads: Int = 0,
    val episodeDownloads: Int = 0,
) {
    val totalDownloads: Int get() = movieDownloads + episodeDownloads
}

data class BazarrProvidersOverview(
    val providers: List<BazarrProviderUsage>,
    val totalMovies: Int,
    val totalEpisodes: Int,
) {
    val totalDownloads: Int get() = totalMovies + totalEpisodes
    val healthyCount: Int get() = providers.count { it.provider.isGood }
    val throttledCount: Int get() = providers.count { !it.provider.isGood }
}

// ==================== PROWLARR ====================

@Serializable
data class ProwlarrIndexer(
    val id: Int = 0,
    val name: String = "",
    val protocol: String = "",
    val privacy: String = "",
    val enable: Boolean = true,
    val priority: Int = 25,
    val implementationName: String? = null,
)

@Serializable
data class ProwlarrSearchResult(
    val guid: String = "",
    val title: String = "",
    val indexer: String = "",
    val indexerId: Int = 0,
    val size: Long = 0L,
    val seeders: Int? = null,
    val leechers: Int? = null,
    val protocol: String = "",
    val age: Int = 0,
    val publishDate: String? = null,
    val downloadUrl: String? = null,
    val magnetUrl: String? = null,
)

@Serializable
data class ProwlarrHealthIssue(
    val source: String = "",
    val type: String = "",
    val message: String = "",
)

// ==================== LINGARR ====================

@Serializable
data class LingarrVersionInfo(
    val currentVersion: String = "",
    val latestVersion: String = "",
    val newVersion: Boolean = false,
)

@Serializable
data class LingarrSubtitleInfo(
    val language: String = "",
    val path: String = "",
    val format: String = "",
    val isEmbedded: Boolean = false,
)

@Serializable
data class LingarrMovie(
    val id: Int = 0,
    val radarrId: Int = 0,
    val title: String = "",
    val fileName: String? = null,
    val includeInTranslation: Boolean = true,
    val subtitles: List<LingarrSubtitleInfo> = emptyList(),
)

@Serializable
data class LingarrShow(
    val id: Int = 0,
    val sonarrId: Int = 0,
    val title: String = "",
    val includeInTranslation: Boolean = true,
)

@Serializable
data class LingarrTranslationRequest(
    val id: Int = 0,
    val jobId: String? = null,
    val mediaId: Int = 0,
    val title: String = "",
    val sourceLanguage: String = "",
    val targetLanguage: String = "",
    val subtitleToTranslate: String? = null,
    val translatedSubtitle: String? = null,
    val mediaType: String = "Movie",
    val status: String = "Pending",
    val progress: Float? = null,
    val completedAt: String? = null,
    val createdAt: String? = null,
    val errorMessage: String? = null,
) {
    val isActive: Boolean
        get() = status.equals("Pending", ignoreCase = true) ||
            status.equals("InProgress", ignoreCase = true)

    val isCompleted: Boolean
        get() = status.equals("Completed", ignoreCase = true)

    val isFailed: Boolean
        get() = status.equals("Failed", ignoreCase = true) ||
            status.equals("Interrupted", ignoreCase = true) ||
            status.equals("Cancelled", ignoreCase = true)
}

@Serializable
data class LingarrPagedResponse<T>(
    val items: List<T> = emptyList(),
    val totalCount: Int = 0,
    val pageNumber: Int = 1,
    val pageSize: Int = 25,
)

@Serializable
data class LingarrStatistics(
    val totalLinesTranslated: Long = 0L,
    val totalFilesTranslated: Long = 0L,
    val totalCharactersTranslated: Long = 0L,
    val totalMovies: Int = 0,
    val totalEpisodes: Int = 0,
    val totalSubtitles: Int = 0,
)

// ==================== DOWNLOAD CLIENTS ====================

enum class DownloadState {
    DOWNLOADING,
    SEEDING,
    PAUSED,
    QUEUED,
    CHECKING,
    ERROR,
    COMPLETED,
    UNKNOWN,
}

data class DownloadItem(
    val id: String,
    val name: String,
    val progress: Float,
    val sizeBytes: Long,
    val downloadedBytes: Long,
    val downloadSpeedBps: Long,
    val uploadSpeedBps: Long,
    val etaSeconds: Long,
    val state: DownloadState,
    val rawState: String,
    val category: String = "",
    val ratio: Double = 0.0,
)

data class TransferSummary(
    val downloadSpeedBps: Long = 0L,
    val uploadSpeedBps: Long = 0L,
    val activeCount: Int = 0,
    val totalCount: Int = 0,
    val clientName: String = "",
    val clientVersion: String? = null,
)
