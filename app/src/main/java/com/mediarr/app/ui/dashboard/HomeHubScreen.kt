package com.mediarr.app.ui.dashboard

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.data.offline.OfflineDownloadStatus
import com.mediarr.app.ui.components.CompactTailscaleChip
import com.mediarr.app.ui.components.GlassIconButton
import com.mediarr.app.ui.components.TonalFilterPill
import com.mediarr.app.ui.components.directionalTabTransition
import com.mediarr.app.ui.jellyfin.COLLECTIONS_TAB_ID
import com.mediarr.app.ui.jellyfin.FAVORITES_TAB_ID
import com.mediarr.app.ui.jellyfin.JellyfinScreen
import com.mediarr.app.ui.jellyfin.OFFLINE_TAB_ID
import com.mediarr.app.ui.jellyfin.localizedLibraryLabel
import com.mediarr.app.ui.theme.ErrorRose
import com.mediarr.app.ui.theme.HairlineLight
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SecondaryCyan
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary

private sealed interface HomeHubSection {
    data object ForYou : HomeHubSection
    data object Offline : HomeHubSection
    data class Library(val libraryId: String) : HomeHubSection
    data object Favorites : HomeHubSection
    data object Collections : HomeHubSection
    data object JellyfinSignIn : HomeHubSection
}

private data class HomeHubPill(
    val section: HomeHubSection,
    val label: String,
    val leadingIcon: ImageVector? = null,
    val accentColor: Color = PrimaryViolet,
)

@Composable
fun HomeHubScreen(
    container: AppContainer,
    config: ServerConfig,
    openOfflineNonce: Int = 0,
    onConsumeOpenOffline: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onNavigateToService: (ServiceType) -> Unit,
    onOpenWebUi: (ServiceType) -> Unit,
    onPlayJellyfinItem: (itemId: String, title: String) -> Unit,
    onOpenJellyfinDetail: (itemId: String) -> Unit,
    onOpenJellyseerrDetail: (mediaType: String, mediaId: Int) -> Unit,
    onOpenRemote: () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCompactHeight = isLandscape || configuration.screenHeightDp < 500
    val cache = container.uiCache

    var selectedSection by remember { mutableStateOf<HomeHubSection>(HomeHubSection.ForYou) }
    var libraries by remember { mutableStateOf(cache.jellyfinLibraries) }
    var tailscaleStatus by remember {
        mutableStateOf(cache.tailscaleStatus ?: container.tailscaleMonitor.checkStatus())
    }

    val offlineMap by container.offlineDownloads.downloads.collectAsState()
    val offlineCount = remember(offlineMap) {
        offlineMap.values.count { it.status == OfflineDownloadStatus.COMPLETED }
    }

    val jfEnabled = config.isServiceEnabled(ServiceType.JELLYFIN)
    val jfUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
    val jfCfg = config.serviceConfig(ServiceType.JELLYFIN)
    val hasJfAuth = jfEnabled && jfUrl != null && jfCfg.userId.isNotBlank() &&
        (jfCfg.accessToken.isNotBlank() || jfCfg.apiKey.isNotBlank())

    LaunchedEffect(config.tailscaleHost, config.useHttps, config.services) {
        val tsStatus = container.tailscaleMonitor.checkStatus()
        tailscaleStatus = tsStatus
        cache.tailscaleStatus = tsStatus
    }

    LaunchedEffect(jfUrl, jfCfg.userId, jfCfg.accessToken, jfCfg.apiKey, jfEnabled) {
        if (!jfEnabled || jfUrl == null) return@LaunchedEffect
        if (hasJfAuth) {
            val viewsRes = container.jellyfinApi.getLibraries(jfUrl, jfCfg, jfCfg.userId)
            if (viewsRes is ApiResult.Success) {
                libraries = viewsRes.data
                cache.jellyfinLibraries = viewsRes.data
            }
        } else if (jfCfg.userId.isBlank() && (jfCfg.apiKey.isNotBlank() || jfCfg.accessToken.isNotBlank())) {
            val usersRes = container.jellyfinApi.getUsers(jfUrl, jfCfg)
            if (usersRes is ApiResult.Success) {
                val matched = usersRes.data.firstOrNull {
                    jfCfg.username.isNotBlank() && it.name.equals(jfCfg.username, ignoreCase = true)
                } ?: usersRes.data.firstOrNull()
                if (matched != null) {
                    container.configRepository.updateService(ServiceType.JELLYFIN) {
                        it.copy(userId = matched.id)
                    }
                }
            }
        }
    }

    LaunchedEffect(openOfflineNonce) {
        if (openOfflineNonce > 0) {
            selectedSection = HomeHubSection.Offline
            onConsumeOpenOffline()
        }
    }

    LaunchedEffect(hasJfAuth, libraries) {
        if (selectedSection == HomeHubSection.JellyfinSignIn && hasJfAuth) {
            selectedSection = libraries.firstOrNull()?.let { HomeHubSection.Library(it.id) }
                ?: HomeHubSection.ForYou
        }
    }

    val forYouLabel = stringResource(R.string.home_pill_for_you)
    val offlineLabel = stringResource(R.string.offline_tab_label, offlineCount)
    val favoritesLabel = stringResource(R.string.jellyfin_favorites_tab)
    val collectionsLabel = stringResource(R.string.jellyfin_collections_tab)

    val libraryPills = if (hasJfAuth) {
        libraries.map { lib ->
            HomeHubPill(
                section = HomeHubSection.Library(lib.id),
                label = lib.localizedLibraryLabel(),
            )
        }
    } else {
        emptyList()
    }

    val pills = buildList {
        add(HomeHubPill(section = HomeHubSection.ForYou, label = forYouLabel))
        if (jfEnabled || offlineCount > 0) {
            add(
                HomeHubPill(
                    section = HomeHubSection.Offline,
                    label = offlineLabel,
                    leadingIcon = Icons.Rounded.OfflinePin,
                    accentColor = if (offlineCount > 0) SuccessGreen else PrimaryViolet,
                ),
            )
        }
        if (hasJfAuth) {
            addAll(libraryPills)
            add(
                HomeHubPill(
                    section = HomeHubSection.Favorites,
                    label = favoritesLabel,
                    leadingIcon = Icons.Rounded.Favorite,
                    accentColor = ErrorRose,
                ),
            )
            add(
                HomeHubPill(
                    section = HomeHubSection.Collections,
                    label = collectionsLabel,
                    leadingIcon = Icons.Rounded.CollectionsBookmark,
                    accentColor = SecondaryCyan,
                ),
            )
        } else if (jfEnabled) {
            add(
                HomeHubPill(
                    section = HomeHubSection.JellyfinSignIn,
                    label = "Jellyfin",
                    leadingIcon = Icons.Rounded.Movie,
                    accentColor = PrimaryViolet,
                ),
            )
        }
    }

    val validSections = remember(pills) { pills.map { it.section } }
    val activeSection = if (selectedSection in validSections) selectedSection else HomeHubSection.ForYou

    val openTailscaleApp: () -> Unit = {
        container.tailscaleMonitor.buildOpenTailscaleIntent()?.let { intent ->
            runCatching { context.startActivity(intent) }
        }
    }

    val showContextualJellyfinWebUi = jfUrl != null &&
        activeSection != HomeHubSection.ForYou &&
        activeSection != HomeHubSection.Offline

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBg)
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 16.dp,
                            vertical = if (isCompactHeight) 6.dp else 10.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_mediarr_logo),
                        contentDescription = null,
                        modifier = Modifier
                            .size(if (isCompactHeight) 32.dp else 36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, HairlineLight, RoundedCornerShape(10.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = if (isCompactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            maxLines = 1,
                        )
                        if (tailscaleStatus.isVpnActive) {
                            CompactTailscaleChip(
                                status = tailscaleStatus,
                                tailscaleHost = config.tailscaleHost,
                                onClick = openTailscaleApp,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (showContextualJellyfinWebUi) {
                        GlassIconButton(
                            icon = Icons.Rounded.Language,
                            contentDescription = "Open Jellyfin Web UI",
                            onClick = { onOpenWebUi(ServiceType.JELLYFIN) },
                            size = if (isCompactHeight) 36.dp else 40.dp,
                        )
                    }
                    if (hasJfAuth) {
                        GlassIconButton(
                            icon = Icons.Rounded.SettingsRemote,
                            contentDescription = "Jellyfin Remote Control",
                            onClick = onOpenRemote,
                            size = if (isCompactHeight) 36.dp else 40.dp,
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Server Settings",
                        onClick = onOpenSettings,
                        size = if (isCompactHeight) 36.dp else 40.dp,
                    )
                }

                if (pills.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (isCompactHeight) 6.dp else 8.dp),
                    ) {
                        items(pills, key = { it.section.toString() }) { pill ->
                            TonalFilterPill(
                                label = pill.label,
                                selected = activeSection == pill.section,
                                leadingIcon = pill.leadingIcon,
                                accentColor = pill.accentColor,
                                onClick = { selectedSection = pill.section },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        AnimatedContent(
            targetState = activeSection,
            transitionSpec = {
                val fromIdx = validSections.indexOf(initialState).coerceAtLeast(0)
                val toIdx = validSections.indexOf(targetState).coerceAtLeast(0)
                directionalTabTransition(forward = toIdx >= fromIdx)
            },
            label = "homeHubSectionSwitch",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { section ->
            when (section) {
                HomeHubSection.ForYou -> {
                    DashboardScreen(
                        container = container,
                        config = config,
                        onOpenSettings = onOpenSettings,
                        onNavigateToService = { service ->
                            if (service == ServiceType.JELLYFIN) {
                                selectedSection = when {
                                    hasJfAuth && libraries.isNotEmpty() -> HomeHubSection.Library(libraries.first().id)
                                    hasJfAuth -> HomeHubSection.Favorites
                                    else -> HomeHubSection.JellyfinSignIn
                                }
                            } else {
                                onNavigateToService(service)
                            }
                        },
                        onOpenWebUi = onOpenWebUi,
                        onPlayJellyfinItem = onPlayJellyfinItem,
                        onOpenJellyfinDetail = onOpenJellyfinDetail,
                        onOpenJellyseerrDetail = onOpenJellyseerrDetail,
                        onOpenRemote = onOpenRemote,
                        onOpenOfflineDownloads = { selectedSection = HomeHubSection.Offline },
                        embedded = true,
                    )
                }
                HomeHubSection.Offline,
                HomeHubSection.Favorites,
                HomeHubSection.Collections,
                HomeHubSection.JellyfinSignIn,
                is HomeHubSection.Library,
                -> {
                    val libraryId = when (section) {
                        HomeHubSection.Offline -> OFFLINE_TAB_ID
                        HomeHubSection.Favorites -> FAVORITES_TAB_ID
                        HomeHubSection.Collections -> COLLECTIONS_TAB_ID
                        HomeHubSection.JellyfinSignIn -> null
                        is HomeHubSection.Library -> section.libraryId
                    }
                    JellyfinScreen(
                        container = container,
                        config = config,
                        onOpenSettings = onOpenSettings,
                        onOpenWebUi = { onOpenWebUi(ServiceType.JELLYFIN) },
                        onOpenRemote = onOpenRemote,
                        onOpenItem = onOpenJellyfinDetail,
                        onPlayItem = onPlayJellyfinItem,
                        embedded = true,
                        externalLibraryId = libraryId,
                    )
                }
            }
        }
    }
}
