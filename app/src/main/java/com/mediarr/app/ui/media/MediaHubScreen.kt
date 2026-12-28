package com.mediarr.app.ui.media

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayCircle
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
import com.mediarr.app.ui.dashboard.DashboardScreen
import com.mediarr.app.ui.jellyfin.COLLECTIONS_TAB_ID
import com.mediarr.app.ui.jellyfin.FAVORITES_TAB_ID
import com.mediarr.app.ui.jellyfin.JellyfinScreen
import com.mediarr.app.ui.jellyfin.OFFLINE_TAB_ID
import com.mediarr.app.ui.jellyfin.localizedLibraryLabel
import com.mediarr.app.ui.jellyseerr.JellyseerrScreen
import com.mediarr.app.ui.theme.ErrorRose
import com.mediarr.app.ui.theme.HairlineLight
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.SecondaryCyan
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary

internal const val MEDIA_SECTION_HOME = "__media_home__"
internal const val MEDIA_SECTION_OFFLINE = "__media_offline__"
internal const val MEDIA_SECTION_DISCOVER = "__media_discover__"
internal const val MEDIA_SECTION_REQUESTS = "__media_requests__"
internal const val MEDIA_SECTION_JELLYFIN_SIGNIN = "__media_jf_signin__"
internal const val MEDIA_SECTION_FAVORITES = "__media_favorites__"
internal const val MEDIA_SECTION_COLLECTIONS = "__media_collections__"
internal const val MEDIA_SECTION_LIB_PREFIX = "__media_lib__:"

@Composable
fun MediaHubScreen(
    container: AppContainer,
    config: ServerConfig,
    targetSection: String? = null,
    targetSectionNonce: Int = 0,
    onConsumeTargetSection: () -> Unit = {},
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
    val isCompactHeight = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenHeightDp < 500
    val cache = container.uiCache

    val jfUrl = config.resolveBaseUrl(ServiceType.JELLYFIN)
    val jfCfg = config.serviceConfig(ServiceType.JELLYFIN)
    val hasJfAuth = jfCfg.enabled && jfUrl != null && jfCfg.userId.isNotBlank() &&
        (jfCfg.accessToken.isNotBlank() || jfCfg.apiKey.isNotBlank())
    val showJfPill = config.isServiceEnabled(ServiceType.JELLYFIN)
    val showSeerrPills = config.isServiceEnabled(ServiceType.JELLYSEERR)
    val seerrUrl = config.resolveBaseUrl(ServiceType.JELLYSEERR)
    val seerrCfg = config.serviceConfig(ServiceType.JELLYSEERR)

    var libraries by remember { mutableStateOf(cache.jellyfinLibraries) }
    var requestCount by remember { mutableStateOf(cache.seerrRequests?.size ?: 0) }
    var tailscaleStatus by remember {
        mutableStateOf(cache.tailscaleStatus ?: container.tailscaleMonitor.checkStatus())
    }
    val offlineMap by container.offlineDownloads.downloads.collectAsState()
    val offlineCount = remember(offlineMap) {
        offlineMap.values.count { it.status == OfflineDownloadStatus.COMPLETED }
    }

    var selectedSection by remember { mutableStateOf(MEDIA_SECTION_HOME) }

    LaunchedEffect(targetSection, targetSectionNonce) {
        if (targetSectionNonce > 0 && !targetSection.isNullOrBlank()) {
            selectedSection = when (targetSection) {
                MEDIA_SECTION_JELLYFIN_SIGNIN -> {
                    val firstLib = libraries.firstOrNull()?.id
                    if (hasJfAuth && firstLib != null) "$MEDIA_SECTION_LIB_PREFIX$firstLib" else MEDIA_SECTION_JELLYFIN_SIGNIN
                }
                else -> targetSection
            }
            onConsumeTargetSection()
        }
    }

    LaunchedEffect(jfUrl, jfCfg.userId, jfCfg.accessToken, jfCfg.apiKey, seerrUrl, seerrCfg.apiKey, config.services) {
        val ts = container.tailscaleMonitor.checkStatus()
        tailscaleStatus = ts
        cache.tailscaleStatus = ts
        if (hasJfAuth && jfUrl != null) {
            val res = container.jellyfinApi.getLibraries(jfUrl, jfCfg, jfCfg.userId)
            if (res is ApiResult.Success) {
                libraries = res.data
                cache.jellyfinLibraries = res.data
            }
        }
        if (showSeerrPills && seerrUrl != null && cache.seerrRequests == null) {
            val reqRes = container.jellyseerrApi.getRequests(seerrUrl, seerrCfg)
            if (reqRes is ApiResult.Success) {
                cache.seerrRequests = reqRes.data
                requestCount = reqRes.data.size
            }
        } else {
            requestCount = cache.seerrRequests?.size ?: requestCount
        }
    }

    val sectionOrder = remember(showSeerrPills, showJfPill, hasJfAuth, libraries) {
        buildList {
            add(MEDIA_SECTION_HOME)
            add(MEDIA_SECTION_OFFLINE)
            if (showSeerrPills) {
                add(MEDIA_SECTION_DISCOVER)
                add(MEDIA_SECTION_REQUESTS)
            }
            if (showJfPill) {
                if (hasJfAuth) {
                    add(MEDIA_SECTION_FAVORITES)
                    add(MEDIA_SECTION_COLLECTIONS)
                    libraries.forEach { add("$MEDIA_SECTION_LIB_PREFIX${it.id}") }
                } else {
                    add(MEDIA_SECTION_JELLYFIN_SIGNIN)
                }
            }
        }
    }

    LaunchedEffect(sectionOrder) {
        if (selectedSection !in sectionOrder) {
            selectedSection = MEDIA_SECTION_HOME
        }
    }

    val openTailscaleApp: () -> Unit = {
        container.tailscaleMonitor.buildOpenTailscaleIntent()?.let { intent ->
            runCatching { context.startActivity(intent) }
        }
    }

    val activeWebService: ServiceType? = when {
        selectedSection == MEDIA_SECTION_DISCOVER || selectedSection == MEDIA_SECTION_REQUESTS ->
            if (seerrUrl != null) ServiceType.JELLYSEERR else null
        selectedSection == MEDIA_SECTION_FAVORITES ||
            selectedSection == MEDIA_SECTION_COLLECTIONS ||
            selectedSection == MEDIA_SECTION_JELLYFIN_SIGNIN ||
            selectedSection.startsWith(MEDIA_SECTION_LIB_PREFIX) ->
            if (jfUrl != null) ServiceType.JELLYFIN else null
        else -> null
    }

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
                        .padding(horizontal = 16.dp, vertical = if (isCompactHeight) 6.dp else 10.dp),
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
                            style = if (isCompactHeight) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.headlineSmall
                            },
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
                        } else if (!isCompactHeight) {
                            Text(
                                text = stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (activeWebService != null) {
                        GlassIconButton(
                            icon = Icons.Rounded.Language,
                            contentDescription = "Open Web UI",
                            onClick = { onOpenWebUi(activeWebService) },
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

                // Unified section & library pill rail
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = if (isCompactHeight) 4.dp else 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = MEDIA_SECTION_HOME) {
                        TonalFilterPill(
                            label = stringResource(R.string.nav_home),
                            selected = selectedSection == MEDIA_SECTION_HOME,
                            leadingIcon = Icons.Rounded.Dashboard,
                            accentColor = PrimaryViolet,
                            onClick = { selectedSection = MEDIA_SECTION_HOME },
                        )
                    }
                    item(key = MEDIA_SECTION_OFFLINE) {
                        TonalFilterPill(
                            label = stringResource(R.string.offline_tab_label, offlineCount),
                            selected = selectedSection == MEDIA_SECTION_OFFLINE,
                            leadingIcon = Icons.Rounded.OfflinePin,
                            accentColor = if (offlineCount > 0) SuccessGreen else PrimaryViolet,
                            onClick = { selectedSection = MEDIA_SECTION_OFFLINE },
                        )
                    }
                    if (showSeerrPills) {
                        item(key = MEDIA_SECTION_DISCOVER) {
                            TonalFilterPill(
                                label = stringResource(R.string.seerr_discover),
                                selected = selectedSection == MEDIA_SECTION_DISCOVER,
                                leadingIcon = Icons.Rounded.Explore,
                                accentColor = PrimaryViolet,
                                onClick = { selectedSection = MEDIA_SECTION_DISCOVER },
                            )
                        }
                        item(key = MEDIA_SECTION_REQUESTS) {
                            TonalFilterPill(
                                label = stringResource(R.string.seerr_requests_count, requestCount),
                                selected = selectedSection == MEDIA_SECTION_REQUESTS,
                                leadingIcon = Icons.Rounded.BookmarkAdded,
                                accentColor = SecondaryCyan,
                                onClick = { selectedSection = MEDIA_SECTION_REQUESTS },
                            )
                        }
                    }
                    if (showJfPill) {
                        if (hasJfAuth) {
                            item(key = MEDIA_SECTION_FAVORITES) {
                                TonalFilterPill(
                                    label = stringResource(R.string.jellyfin_favorites_tab),
                                    selected = selectedSection == MEDIA_SECTION_FAVORITES,
                                    leadingIcon = Icons.Rounded.Favorite,
                                    accentColor = ErrorRose,
                                    onClick = { selectedSection = MEDIA_SECTION_FAVORITES },
                                )
                            }
                            item(key = MEDIA_SECTION_COLLECTIONS) {
                                TonalFilterPill(
                                    label = stringResource(R.string.jellyfin_collections_tab),
                                    selected = selectedSection == MEDIA_SECTION_COLLECTIONS,
                                    leadingIcon = Icons.Rounded.CollectionsBookmark,
                                    accentColor = SecondaryCyan,
                                    onClick = { selectedSection = MEDIA_SECTION_COLLECTIONS },
                                )
                            }
                            items(libraries, key = { "$MEDIA_SECTION_LIB_PREFIX${it.id}" }) { lib ->
                                val key = "$MEDIA_SECTION_LIB_PREFIX${lib.id}"
                                TonalFilterPill(
                                    label = lib.localizedLibraryLabel(),
                                    selected = selectedSection == key,
                                    onClick = { selectedSection = key },
                                )
                            }
                        } else {
                            item(key = MEDIA_SECTION_JELLYFIN_SIGNIN) {
                                TonalFilterPill(
                                    label = "Jellyfin",
                                    selected = selectedSection == MEDIA_SECTION_JELLYFIN_SIGNIN,
                                    leadingIcon = Icons.Rounded.PlayCircle,
                                    accentColor = PrimaryViolet,
                                    onClick = { selectedSection = MEDIA_SECTION_JELLYFIN_SIGNIN },
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            AnimatedContent(
                targetState = selectedSection,
                transitionSpec = {
                    val fromIdx = sectionOrder.indexOf(initialState).coerceAtLeast(0)
                    val toIdx = sectionOrder.indexOf(targetState).coerceAtLeast(0)
                    directionalTabTransition(forward = toIdx >= fromIdx)
                },
                label = "mediaHubSectionSwitch",
                modifier = Modifier.fillMaxSize(),
            ) { currentSection ->
                when {
                    currentSection == MEDIA_SECTION_HOME -> {
                        DashboardScreen(
                            container = container,
                            config = config,
                            onOpenSettings = onOpenSettings,
                            onNavigateToService = { svc ->
                                when (svc) {
                                    ServiceType.JELLYFIN -> {
                                        val firstLib = libraries.firstOrNull()?.id
                                        selectedSection = if (hasJfAuth && firstLib != null) {
                                            "$MEDIA_SECTION_LIB_PREFIX$firstLib"
                                        } else {
                                            MEDIA_SECTION_JELLYFIN_SIGNIN
                                        }
                                    }
                                    ServiceType.JELLYSEERR -> selectedSection = MEDIA_SECTION_DISCOVER
                                    else -> onNavigateToService(svc)
                                }
                            },
                            onOpenWebUi = onOpenWebUi,
                            onPlayJellyfinItem = onPlayJellyfinItem,
                            onOpenJellyfinDetail = onOpenJellyfinDetail,
                            onOpenJellyseerrDetail = onOpenJellyseerrDetail,
                            onOpenRemote = onOpenRemote,
                            onOpenOfflineDownloads = { selectedSection = MEDIA_SECTION_OFFLINE },
                            embedded = true,
                        )
                    }
                    currentSection == MEDIA_SECTION_DISCOVER || currentSection == MEDIA_SECTION_REQUESTS -> {
                        JellyseerrScreen(
                            container = container,
                            config = config,
                            onOpenSettings = onOpenSettings,
                            onOpenWebUi = { onOpenWebUi(ServiceType.JELLYSEERR) },
                            onOpenDetail = onOpenJellyseerrDetail,
                            embedded = true,
                            externalSubTab = if (currentSection == MEDIA_SECTION_REQUESTS) 1 else 0,
                        )
                    }
                    else -> {
                        val libId = when {
                            currentSection == MEDIA_SECTION_OFFLINE -> OFFLINE_TAB_ID
                            currentSection == MEDIA_SECTION_FAVORITES -> FAVORITES_TAB_ID
                            currentSection == MEDIA_SECTION_COLLECTIONS -> COLLECTIONS_TAB_ID
                            currentSection.startsWith(MEDIA_SECTION_LIB_PREFIX) ->
                                currentSection.removePrefix(MEDIA_SECTION_LIB_PREFIX)
                            else -> null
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
                            externalLibraryId = libId,
                        )
                    }
                }
            }
        }
    }
}
