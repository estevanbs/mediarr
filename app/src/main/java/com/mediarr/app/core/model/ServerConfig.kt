package com.mediarr.app.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ServiceEndpointConfig(
    val enabled: Boolean = true,
    val port: Int,
    val customBaseUrl: String = "",
    val apiKey: String = "",
    val username: String = "",
    val password: String = "",
    val accessToken: String = "",
    val userId: String = "",
    val downloadClientType: DownloadClientType = DownloadClientType.QBITTORRENT,
)

@Serializable
data class ServerProfile(
    val name: String,
    val tailscaleHost: String = "",
    val useHttps: Boolean = false,
    val trustSelfSignedCerts: Boolean = false,
    val services: Map<ServiceType, ServiceEndpointConfig> = ServerConfig.defaultServices(),
)

@Serializable
data class ServerConfig(
    val tailscaleHost: String = "",
    val useHttps: Boolean = false,
    val trustSelfSignedCerts: Boolean = false,
    val appLanguage: String = "system",
    val preferredAudioLanguage: String = "",
    val preferredSubtitleLanguage: String = "",
    val subtitleSizeScale: Float = 1.15f,
    val subtitleStyle: String = "box",
    val maxStreamingBitrate: Int = 0,
    val wifiOnlyDownloads: Boolean = false,
    val autoDeleteWatchedOffline: Boolean = false,
    val offlineDownloadQuality: String = OfflineDownloadQuality.ORIGINAL.key,
    val enableNotifications: Boolean = false,
    val requireAppLock: Boolean = false,
    val activeProfileName: String = "Default",
    val savedProfiles: List<ServerProfile> = emptyList(),
    val services: Map<ServiceType, ServiceEndpointConfig> = defaultServices(),
) {
    fun serviceConfig(type: ServiceType): ServiceEndpointConfig {
        return services[type] ?: ServiceEndpointConfig(
            enabled = type.defaultEnabled,
            port = type.defaultPort,
        )
    }

    /**
     * Resolves the normalized base URL (without trailing slash) for a given service.
     * Priority:
     *  1. Per-service `customBaseUrl` if non-blank (automatically prepends scheme if omitted)
     *  2. Global `tailscaleHost` + per-service `port` using `useHttps` (or scheme inside `tailscaleHost`)
     */
    fun resolveBaseUrl(type: ServiceType): String? {
        val svc = serviceConfig(type)
        val custom = svc.customBaseUrl.trim()
        if (custom.isNotEmpty()) {
            return normalizeUrl(custom, defaultHttps = useHttps)
        }

        val rawHost = tailscaleHost.trim()
        if (rawHost.isEmpty()) return null

        val hasScheme = rawHost.startsWith("http://", ignoreCase = true) ||
            rawHost.startsWith("https://", ignoreCase = true)
        val scheme = when {
            rawHost.startsWith("https://", ignoreCase = true) -> "https"
            rawHost.startsWith("http://", ignoreCase = true) -> "http"
            useHttps -> "https"
            else -> "http"
        }

        val hostWithoutScheme = if (hasScheme) {
            rawHost.substringAfter("://")
        } else {
            rawHost
        }.trim().trimEnd('/')

        if (hostWithoutScheme.isEmpty()) return null

        // Strip any path or accidental port on the global host if user pasted one
        val cleanHost = hostWithoutScheme.substringBefore('/')
        val hasExplicitPort = hasExplicitPort(cleanHost)
        val hostPort = if (hasExplicitPort || svc.port <= 0) {
            cleanHost
        } else {
            "$cleanHost:${svc.port}"
        }
        return "$scheme://$hostPort"
    }

    fun isServiceEnabled(type: ServiceType): Boolean = serviceConfig(type).enabled

    fun enabledServices(): List<ServiceType> = ServiceType.entries.filter { isServiceEnabled(it) }

    fun enabledArrServices(): List<ServiceType> = ServiceType.arrServices.filter { isServiceEnabled(it) }

    fun isConfigured(type: ServiceType): Boolean {
        val svc = serviceConfig(type)
        return svc.enabled && resolveBaseUrl(type) != null
    }

    fun withServiceUpdate(
        type: ServiceType,
        transform: (ServiceEndpointConfig) -> ServiceEndpointConfig,
    ): ServerConfig {
        val current = serviceConfig(type)
        return copy(services = services + (type to transform(current)))
    }

    fun saveCurrentAsProfile(profileName: String): ServerConfig {
        val clean = profileName.trim().ifEmpty { return this }
        val entry = ServerProfile(
            name = clean,
            tailscaleHost = tailscaleHost,
            useHttps = useHttps,
            trustSelfSignedCerts = trustSelfSignedCerts,
            services = services,
        )
        val updated = savedProfiles.filterNot { it.name.equals(clean, ignoreCase = true) } + entry
        return copy(activeProfileName = clean, savedProfiles = updated)
    }

    fun switchToProfile(profileName: String): ServerConfig {
        val target = savedProfiles.firstOrNull { it.name.equals(profileName, ignoreCase = true) } ?: return this
        val withCurrentSaved = if (tailscaleHost.isNotBlank() && activeProfileName.isNotBlank()) {
            saveCurrentAsProfile(activeProfileName).savedProfiles
        } else {
            savedProfiles
        }
        return copy(
            tailscaleHost = target.tailscaleHost,
            useHttps = target.useHttps,
            trustSelfSignedCerts = target.trustSelfSignedCerts,
            services = target.services,
            activeProfileName = target.name,
            savedProfiles = withCurrentSaved,
        )
    }

    fun deleteProfile(profileName: String): ServerConfig {
        val remaining = savedProfiles.filterNot { it.name.equals(profileName, ignoreCase = true) }
        val nextActive = if (activeProfileName.equals(profileName, ignoreCase = true)) "Default" else activeProfileName
        return copy(activeProfileName = nextActive, savedProfiles = remaining)
    }

    companion object {
        fun defaultServices(): Map<ServiceType, ServiceEndpointConfig> =
            ServiceType.entries.associateWith { type ->
                ServiceEndpointConfig(
                    enabled = type.defaultEnabled,
                    port = type.defaultPort,
                    downloadClientType = DownloadClientType.QBITTORRENT,
                )
            }

        fun normalizeUrl(raw: String, defaultHttps: Boolean = false): String? {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return null
            val withScheme = if (
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                val scheme = if (defaultHttps) "https" else "http"
                "$scheme://$trimmed"
            }
            return withScheme.trimEnd('/')
        }

        private fun hasExplicitPort(host: String): Boolean {
            // IPv6 literal like [fd7a:115c:a1e0::1]:8096
            if (host.startsWith("[")) {
                val closing = host.indexOf(']')
                return closing != -1 && closing + 1 < host.length && host[closing + 1] == ':'
            }
            val colonCount = host.count { it == ':' }
            return colonCount == 1 && host.substringAfter(':').all { it.isDigit() }
        }
    }
}
