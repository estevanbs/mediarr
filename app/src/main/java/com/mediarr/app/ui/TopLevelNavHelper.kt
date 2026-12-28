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

internal fun shouldUseNavigationRail(
    isLandscape: Boolean,
    screenWidthDp: Int,
): Boolean = isLandscape || screenWidthDp >= 600

internal fun adaptivePosterColumns(
    screenWidthDp: Int,
    isLandscape: Boolean,
): Int = when {
    screenWidthDp >= 900 -> 6
    screenWidthDp >= 680 || isLandscape -> 5
    screenWidthDp >= 520 -> 4
    else -> 3
}

internal fun adaptiveCardColumns(
    screenWidthDp: Int,
    isLandscape: Boolean,
): Int = when {
    screenWidthDp >= 900 -> 3
    screenWidthDp >= 600 || isLandscape -> 2
    else -> 1
}

internal fun adaptiveStackColumns(
    screenWidthDp: Int,
    isLandscape: Boolean,
): Int = when {
    screenWidthDp >= 840 -> 4
    screenWidthDp >= 600 || isLandscape -> 3
    else -> 2
}
