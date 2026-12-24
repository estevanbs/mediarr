package com.mediarr.app.ui

import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType

internal fun visibleTopLevelRoutes(config: ServerConfig): List<String> = buildList {
    add("home")
    if (config.isServiceEnabled(ServiceType.JELLYFIN)) add("watch")
    if (config.isServiceEnabled(ServiceType.JELLYSEERR)) add("discover")
    if (config.enabledArrServices().isNotEmpty()) add("arr")
    if (config.isServiceEnabled(ServiceType.DOWNLOADER)) add("downloads")
}

internal fun shouldShowBottomNav(
    currentRoute: String?,
    allTopLevelRoutes: Set<String>,
    visibleRoutes: List<String>,
): Boolean = currentRoute in allTopLevelRoutes && visibleRoutes.size > 1

internal fun shouldRedirectDisabledTopLevel(
    currentRoute: String?,
    allTopLevelRoutes: Set<String>,
    visibleRoutes: List<String>,
): Boolean = currentRoute in allTopLevelRoutes && currentRoute !in visibleRoutes
