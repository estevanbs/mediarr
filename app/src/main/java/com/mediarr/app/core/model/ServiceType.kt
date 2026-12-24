package com.mediarr.app.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ServiceType(
    val displayName: String,
    val shortName: String,
    val defaultPort: Int,
    val description: String,
    val authKind: ServiceAuthKind,
    val accentHex: Long,
    val defaultEnabled: Boolean = true,
) {
    JELLYFIN(
        displayName = "Jellyfin",
        shortName = "Jellyfin",
        defaultPort = 8096,
        description = "Media server & built-in video streaming",
        authKind = ServiceAuthKind.JELLYFIN_USER_OR_KEY,
        accentHex = 0xFF7B61FF,
    ),
    JELLYSEERR(
        displayName = "Jellyseerr",
        shortName = "Seerr",
        defaultPort = 5055,
        description = "Discover & request movies and TV shows",
        authKind = ServiceAuthKind.API_KEY_OR_LOGIN,
        accentHex = 0xFF6366F1,
    ),
    SONARR(
        displayName = "Sonarr",
        shortName = "Sonarr",
        defaultPort = 8989,
        description = "TV series tracking, calendar & queue",
        authKind = ServiceAuthKind.API_KEY,
        accentHex = 0xFF00B4D8,
    ),
    RADARR(
        displayName = "Radarr",
        shortName = "Radarr",
        defaultPort = 7878,
        description = "Movie library, lookup & download queue",
        authKind = ServiceAuthKind.API_KEY,
        accentHex = 0xFFFFC107,
    ),
    BAZARR(
        displayName = "Bazarr",
        shortName = "Bazarr",
        defaultPort = 6767,
        description = "Automatic subtitle management & search",
        authKind = ServiceAuthKind.API_KEY,
        accentHex = 0xFFA855F7,
    ),
    PROWLARR(
        displayName = "Prowlarr",
        shortName = "Prowlarr",
        defaultPort = 9696,
        description = "Indexer manager & cross-indexer search",
        authKind = ServiceAuthKind.API_KEY,
        accentHex = 0xFFF97316,
    ),
    LINGARR(
        displayName = "Lingarr",
        shortName = "Lingarr",
        defaultPort = 9876,
        description = "AI subtitle translation for Sonarr & Radarr",
        authKind = ServiceAuthKind.API_KEY,
        accentHex = 0xFFEC4899,
        defaultEnabled = false,
    ),
    DOWNLOADER(
        displayName = "Downloads",
        shortName = "Downloads",
        defaultPort = 8080,
        description = "qBittorrent, Transmission, or SABnzbd",
        authKind = ServiceAuthKind.DOWNLOAD_CLIENT,
        accentHex = 0xFF10B981,
    );

    companion object {
        val arrServices: List<ServiceType> = listOf(SONARR, RADARR, BAZARR, PROWLARR, LINGARR)
    }
}

@Serializable
enum class ServiceAuthKind {
    JELLYFIN_USER_OR_KEY,
    API_KEY_OR_LOGIN,
    API_KEY,
    DOWNLOAD_CLIENT,
}

@Serializable
enum class DownloadClientType(
    val displayName: String,
    val defaultPort: Int,
) {
    QBITTORRENT("qBittorrent", 8080),
    TRANSMISSION("Transmission", 9091),
    SABNZBD("SABnzbd", 8080),
}
