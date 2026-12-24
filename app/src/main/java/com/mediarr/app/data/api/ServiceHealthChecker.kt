package com.mediarr.app.data.api

import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceHealth
import com.mediarr.app.core.model.ServiceStatus
import com.mediarr.app.core.model.ServiceType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class ServiceHealthChecker(
    private val jellyfinApi: JellyfinApiClient,
    private val jellyseerrApi: JellyseerrApiClient,
    private val sonarrApi: SonarrApiClient,
    private val radarrApi: RadarrApiClient,
    private val bazarrApi: BazarrApiClient,
    private val prowlarrApi: ProwlarrApiClient,
    private val lingarrApi: LingarrApiClient,
    private val downloadApi: DownloadClientApi,
) {

    suspend fun checkAll(config: ServerConfig): Map<ServiceType, ServiceHealth> = coroutineScope {
        ServiceType.entries
            .filter { config.serviceConfig(it).enabled || it.defaultEnabled }
            .map { service ->
                async { service to checkOne(config, service) }
            }.awaitAll().toMap()
    }

    suspend fun checkOne(config: ServerConfig, service: ServiceType): ServiceHealth {
        val svcConfig = config.serviceConfig(service)
        val baseUrl = config.resolveBaseUrl(service)
        val now = System.currentTimeMillis()
        if (!svcConfig.enabled || baseUrl == null) {
            return ServiceHealth(
                service = service,
                status = ServiceStatus.UNCONFIGURED,
                detail = if (!svcConfig.enabled) "Disabled" else "Set Tailscale host or URL",
                checkedAtMs = now,
            )
        }

        val result: ApiResult<String> = when (service) {
            ServiceType.JELLYFIN -> when (val r = jellyfinApi.getPublicInfo(baseUrl)) {
                is ApiResult.Success -> {
                    val hasToken = svcConfig.accessToken.isNotBlank() || svcConfig.apiKey.isNotBlank()
                    val authCheck = if (hasToken && svcConfig.userId.isNotBlank()) {
                        jellyfinApi.getLibraries(baseUrl, svcConfig, svcConfig.userId)
                    } else if (hasToken) {
                        jellyfinApi.getUsers(baseUrl, svcConfig)
                    } else {
                        null
                    }
                    if (authCheck is ApiResult.Error && authCheck.isAuthError) {
                        authCheck
                    } else {
                        ApiResult.Success(
                            listOfNotNull(
                                r.data.serverName.takeIf { it.isNotBlank() },
                                r.data.version.takeIf { it.isNotBlank() },
                            ).joinToString(" • ").ifBlank { "Online" },
                            r.latencyMs,
                        )
                    }
                }
                is ApiResult.Error -> r
            }
            ServiceType.JELLYSEERR -> when (val r = jellyseerrApi.getStatus(baseUrl, svcConfig)) {
                is ApiResult.Success -> ApiResult.Success("v${r.data.version}", r.latencyMs)
                is ApiResult.Error -> r
            }
            ServiceType.SONARR -> when (val r = sonarrApi.getSystemStatus(baseUrl, svcConfig)) {
                is ApiResult.Success -> ApiResult.Success("v${r.data.version}", r.latencyMs)
                is ApiResult.Error -> r
            }
            ServiceType.RADARR -> when (val r = radarrApi.getSystemStatus(baseUrl, svcConfig)) {
                is ApiResult.Success -> ApiResult.Success("v${r.data.version}", r.latencyMs)
                is ApiResult.Error -> r
            }
            ServiceType.BAZARR -> when (val r = bazarrApi.getStatus(baseUrl, svcConfig)) {
                is ApiResult.Success -> ApiResult.Success("v${r.data.bazarrVersion}", r.latencyMs)
                is ApiResult.Error -> r
            }
            ServiceType.PROWLARR -> when (val r = prowlarrApi.getSystemStatus(baseUrl, svcConfig)) {
                is ApiResult.Success -> ApiResult.Success("v${r.data.version}", r.latencyMs)
                is ApiResult.Error -> r
            }
            ServiceType.LINGARR -> when (val r = lingarrApi.getVersion(baseUrl)) {
                is ApiResult.Success -> {
                    val authCheck = lingarrApi.getActiveTranslations(baseUrl, svcConfig)
                    if (authCheck is ApiResult.Error && authCheck.isAuthError) {
                        authCheck
                    } else {
                        ApiResult.Success(
                            r.data.currentVersion.takeIf { it.isNotBlank() }?.let { "v$it" } ?: "Online",
                            r.latencyMs,
                        )
                    }
                }
                is ApiResult.Error -> r
            }
            ServiceType.DOWNLOADER -> downloadApi.getVersion(baseUrl, svcConfig)
        }

        return when (result) {
            is ApiResult.Success -> ServiceHealth(
                service = service,
                status = ServiceStatus.ONLINE,
                latencyMs = result.latencyMs,
                version = result.data,
                detail = baseUrl,
                checkedAtMs = now,
            )
            is ApiResult.Error -> ServiceHealth(
                service = service,
                status = if (result.isAuthError) ServiceStatus.AUTH_ERROR else ServiceStatus.UNREACHABLE,
                detail = result.message,
                checkedAtMs = now,
            )
        }
    }
}
