package com.mediarr.app.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.net.Uri
import android.os.LocaleList
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mediarr.app.AppContainer
import com.mediarr.app.R
import com.mediarr.app.core.crash.CrashReporter
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.offline.OfflineDownloadService
import com.mediarr.app.ui.arr.ArrHubScreen
import com.mediarr.app.ui.components.rememberKickRotation
import com.mediarr.app.ui.components.rememberPopScale
import com.mediarr.app.ui.components.rememberPressScale
import com.mediarr.app.ui.dashboard.DashboardScreen
import com.mediarr.app.ui.downloads.DownloadsScreen
import com.mediarr.app.ui.jellyfin.JellyfinDetailScreen
import com.mediarr.app.ui.jellyfin.JellyfinPlayerScreen
import com.mediarr.app.ui.jellyfin.JellyfinRemoteScreen
import com.mediarr.app.ui.jellyfin.JellyfinScreen
import com.mediarr.app.ui.jellyseerr.JellyseerrDetailScreen
import com.mediarr.app.ui.jellyseerr.JellyseerrScreen
import com.mediarr.app.ui.settings.SettingsScreen
import com.mediarr.app.ui.theme.HairlineLight
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.PrimaryVioletSoft
import com.mediarr.app.ui.theme.SurfaceDark
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.webview.ServiceWebViewScreen
import com.mediarr.app.worker.StackMonitorWorker
import java.util.Locale

private enum class TopLevelTab(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Dashboard),
    WATCH("watch", R.string.nav_watch, Icons.Rounded.PlayCircle),
    DISCOVER("discover", R.string.nav_discover, Icons.Rounded.Explore),
    ARR("arr", R.string.nav_arr, Icons.Rounded.Layers),
    DOWNLOADS("downloads", R.string.nav_downloads, Icons.Rounded.Download),
}

@Composable
private fun LocalizedApp(
    languageTag: String,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val useCustomLocale = languageTag != "system" && languageTag.isNotBlank()

    val effectiveLocale = remember(languageTag) {
        if (useCustomLocale) {
            Locale.forLanguageTag(languageTag)
        } else {
            Resources.getSystem().configuration.locales[0] ?: Locale.getDefault()
        }
    }
    val effectiveConfig = remember(baseConfig, effectiveLocale, useCustomLocale) {
        Configuration(baseConfig).apply {
            setLocale(effectiveLocale)
            setLocales(LocaleList(effectiveLocale))
        }
    }
    val localizedContext = remember(baseContext, effectiveConfig, useCustomLocale) {
        Locale.setDefault(effectiveLocale)
        @Suppress("DEPRECATION")
        baseContext.resources.updateConfiguration(effectiveConfig, baseContext.resources.displayMetrics)
        if (!useCustomLocale) {
            baseContext
        } else {
            baseContext.createConfigurationContext(effectiveConfig)
        }
    }
    val latestLocalizedContext = rememberUpdatedState(localizedContext)
    val effectiveContext = remember(baseContext, useCustomLocale) {
        if (!useCustomLocale) {
            baseContext
        } else {
            // Stable ContextWrapper identity across orientation/insets changes so remember(context) never resets
            object : ContextWrapper(baseContext) {
                override fun getResources(): Resources = latestLocalizedContext.value.resources
                override fun getAssets(): AssetManager = latestLocalizedContext.value.assets
            }
        }
    }

    // Single CompositionLocalProvider call site so changing language never resets NavHost back stack
    CompositionLocalProvider(
        LocalContext provides effectiveContext,
        LocalConfiguration provides effectiveConfig,
        LocalResources provides effectiveContext.resources,
    ) {
        content()
    }
}

@Composable
fun MediarrApp(
    container: AppContainer,
    pendingDestination: String? = null,
    pendingDestinationNonce: Int = 0,
    onConsumeDestination: () -> Unit = {},
) {
    val config by container.configRepository.configFlow.collectAsState(initial = null)
    val loadedConfig = config
    if (loadedConfig == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg),
        )
        return
    }

    LocalizedApp(languageTag = loadedConfig.appLanguage) {
        val context = LocalContext.current
        val resources = LocalResources.current
        LaunchedEffect(loadedConfig.enableNotifications) {
            StackMonitorWorker.syncSchedule(context, loadedConfig.enableNotifications)
        }
        var isUnlocked by remember { mutableStateOf(!loadedConfig.requireAppLock) }
        val unlockLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                isUnlocked = true
            }
        }
        val promptUnlock: () -> Unit = {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            @Suppress("DEPRECATION")
            val intent = km?.createConfirmDeviceCredentialIntent(
                resources.getString(R.string.app_lock_title),
                null,
            )
            if (intent == null) {
                isUnlocked = true
            } else {
                unlockLauncher.launch(intent)
            }
        }
        LaunchedEffect(loadedConfig.requireAppLock) {
            if (!loadedConfig.requireAppLock) {
                isUnlocked = true
            } else if (!isUnlocked) {
                promptUnlock()
            }
        }

        if (loadedConfig.requireAppLock && !isUnlocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(PrimaryViolet.copy(alpha = 0.28f), Color.Transparent),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_mediarr_logo),
                            contentDescription = null,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(18.dp)),
                        )
                    }
                    Text(
                        text = stringResource(R.string.app_lock_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Button(onClick = promptUnlock) {
                        Icon(Icons.Rounded.Lock, contentDescription = null)
                        Text(
                            text = stringResource(R.string.app_lock_unlock),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        } else {
            var pendingCrash by remember { mutableStateOf(container.crashReporter.pendingCrash()) }
            MediarrAppContent(
                container = container,
                config = loadedConfig,
                pendingDestination = pendingDestination,
                pendingDestinationNonce = pendingDestinationNonce,
                onConsumeDestination = onConsumeDestination,
            )

            pendingCrash?.let { report ->
                AlertDialog(
                    onDismissRequest = {
                        container.crashReporter.dismissPendingCrash()
                        pendingCrash = null
                    },
                    title = { Text(stringResource(R.string.crash_dialog_title)) },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.crash_dialog_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            Text(
                                text = "${report.exceptionType}: ${report.message}".trimEnd(':', ' '),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                text = report.stackTrace.lines().take(10).joinToString("\n"),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val issueUrl = CrashReporter.buildGitHubIssueUrl(report)
                                container.crashReporter.dismissPendingCrash()
                                pendingCrash = null
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(issueUrl)))
                                }
                            },
                        ) {
                            Text(stringResource(R.string.crash_report_github))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                val markdown = CrashReporter.formatMarkdownReport(report)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Mediarr Crash Log", markdown))
                                Toast.makeText(
                                    context,
                                    resources.getString(R.string.crash_log_copied),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                container.crashReporter.dismissPendingCrash()
                                pendingCrash = null
                            },
                        ) {
                            Text(stringResource(R.string.crash_copy_log))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun MediarrAppContent(
    container: AppContainer,
    config: ServerConfig,
    pendingDestination: String? = null,
    pendingDestinationNonce: Int = 0,
    onConsumeDestination: () -> Unit = {},
) {
    val navController = rememberNavController()
    val enabledArrServices = remember(config.services) { config.enabledArrServices() }
    var selectedArrService by remember {
        mutableStateOf(enabledArrServices.firstOrNull() ?: ServiceType.SONARR)
    }
    var openWatchOfflineNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(config.trustSelfSignedCerts) {
        container.updateTlsPolicy(config.trustSelfSignedCerts)
    }

    LaunchedEffect(enabledArrServices) {
        if (selectedArrService !in enabledArrServices && enabledArrServices.isNotEmpty()) {
            selectedArrService = enabledArrServices.first()
        }
    }

    val visibleRoutes = remember(config.services) { visibleTopLevelRoutes(config) }
    val visibleTabs = remember(visibleRoutes) {
        TopLevelTab.entries.filter { it.route in visibleRoutes }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val topLevelRoutes = remember { TopLevelTab.entries.map { it.route }.toSet() }
    val showTopLevelNav = shouldShowBottomNav(currentRoute, topLevelRoutes, visibleRoutes)
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val useNavRail = shouldUseNavigationRail(isLandscape, configuration.screenWidthDp)
    val showBottomBar = showTopLevelNav && !useNavRail
    val showNavRail = showTopLevelNav && useNavRail
    val isPlayerRoute = currentRoute?.startsWith("jellyfin_player/") == true

    LaunchedEffect(currentRoute, visibleRoutes) {
        if (shouldRedirectDisabledTopLevel(currentRoute, topLevelRoutes, visibleRoutes)) {
            navController.navigate(TopLevelTab.HOME.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    inclusive = false
                }
                launchSingleTop = true
            }
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openWatchOffline() {
        openWatchOfflineNonce++
        navigateTopLevel(TopLevelTab.WATCH.route)
    }

    LaunchedEffect(pendingDestination, pendingDestinationNonce) {
        if (pendingDestination == OfflineDownloadService.DEST_WATCH_OFFLINE) {
            openWatchOffline()
            onConsumeDestination()
        }
    }

    fun navigateToService(service: ServiceType) {
        when (service) {
            ServiceType.JELLYFIN -> navigateTopLevel(TopLevelTab.WATCH.route)
            ServiceType.JELLYSEERR -> navigateTopLevel(TopLevelTab.DISCOVER.route)
            ServiceType.SONARR, ServiceType.RADARR, ServiceType.BAZARR, ServiceType.PROWLARR, ServiceType.LINGARR -> {
                selectedArrService = service
                navigateTopLevel(TopLevelTab.ARR.route)
            }
            ServiceType.DOWNLOADER -> navigateTopLevel(TopLevelTab.DOWNLOADS.route)
        }
    }

    fun openWebUi(service: ServiceType) {
        navController.navigate("webview/${service.name}")
    }

    fun openPlayer(itemId: String, title: String) {
        val encodedTitle = Uri.encode(title)
        navController.navigate("jellyfin_player/$itemId?title=$encodedTitle")
    }

    fun openRemote(sessionId: String? = null) {
        val route = if (!sessionId.isNullOrBlank()) {
            "jellyfin_remote?sessionId=${Uri.encode(sessionId)}"
        } else {
            "jellyfin_remote"
        }
        navController.navigate(route)
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                CinematicBottomNavBar(
                    tabs = visibleTabs,
                    currentRoute = currentRoute,
                    onSelectTab = { navigateTopLevel(it.route) },
                )
            }
        },
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .consumeWindowInsets(innerPadding),
        ) {
            if (showNavRail) {
                CinematicNavigationRail(
                    tabs = visibleTabs,
                    currentRoute = currentRoute,
                    onSelectTab = { navigateTopLevel(it.route) },
                )
            }
            val contentInsetModifier = when {
                isPlayerRoute -> Modifier
                showNavRail -> Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.End),
                )
                isLandscape -> Modifier.windowInsetsPadding(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
                )
                else -> Modifier
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(contentInsetModifier),
            ) {
                NavHost(
                navController = navController,
                startDestination = TopLevelTab.HOME.route,
                enterTransition = {
                    fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing))
                },
                exitTransition = {
                    fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing))
                },
                popEnterTransition = {
                    fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing))
                },
                popExitTransition = {
                    fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing))
                },
            ) {
                composable(TopLevelTab.HOME.route) {
                    DashboardScreen(
                        container = container,
                        config = config,
                        onOpenSettings = { navController.navigate("settings") },
                        onNavigateToService = ::navigateToService,
                        onOpenWebUi = ::openWebUi,
                        onPlayJellyfinItem = ::openPlayer,
                        onOpenJellyfinDetail = { itemId -> navController.navigate("jellyfin_detail/$itemId") },
                        onOpenJellyseerrDetail = { mediaType, mediaId ->
                            navController.navigate("jellyseerr_detail/$mediaType/$mediaId")
                        },
                        onOpenRemote = { openRemote() },
                        onOpenOfflineDownloads = ::openWatchOffline,
                    )
                }

                composable(TopLevelTab.WATCH.route) {
                    JellyfinScreen(
                        container = container,
                        config = config,
                        openOfflineNonce = openWatchOfflineNonce,
                        onConsumeOpenOffline = { openWatchOfflineNonce = 0 },
                        onOpenSettings = { navController.navigate("settings") },
                        onOpenWebUi = { openWebUi(ServiceType.JELLYFIN) },
                        onOpenRemote = { openRemote() },
                        onOpenItem = { itemId -> navController.navigate("jellyfin_detail/$itemId") },
                        onPlayItem = ::openPlayer,
                    )
                }

                composable(
                    route = "jellyfin_detail/{itemId}",
                    arguments = listOf(navArgument("itemId") { type = NavType.StringType }),
                ) { entry ->
                    val itemId = entry.arguments?.getString("itemId").orEmpty()
                    JellyfinDetailScreen(
                        container = container,
                        config = config,
                        itemId = itemId,
                        onBack = { navController.popBackStack() },
                        onPlayItem = ::openPlayer,
                        onOpenRemote = { sessionId -> openRemote(sessionId) },
                        onOpenItem = { nextItemId -> navController.navigate("jellyfin_detail/$nextItemId") },
                    )
                }

                composable(
                    route = "jellyfin_remote?sessionId={sessionId}",
                    arguments = listOf(
                        navArgument("sessionId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    val sessionId = entry.arguments?.getString("sessionId")
                    JellyfinRemoteScreen(
                        container = container,
                        config = config,
                        initialSessionId = sessionId,
                        onBack = { navController.popBackStack() },
                        onOpenItem = { itemId -> navController.navigate("jellyfin_detail/$itemId") },
                    )
                }

                composable(
                    route = "jellyfin_player/{itemId}?title={title}",
                    arguments = listOf(
                        navArgument("itemId") { type = NavType.StringType },
                        navArgument("title") {
                            type = NavType.StringType
                            defaultValue = "Now Playing"
                        },
                    ),
                ) { entry ->
                    val itemId = entry.arguments?.getString("itemId").orEmpty()
                    val title = entry.arguments?.getString("title") ?: "Now Playing"
                    JellyfinPlayerScreen(
                        container = container,
                        config = config,
                        itemId = itemId,
                        title = title,
                        onBack = { navController.popBackStack() },
                        onOpenNextEpisode = { nextId, nextTitle ->
                            val encoded = Uri.encode(nextTitle)
                            navController.navigate("jellyfin_player/$nextId?title=$encoded") {
                                popUpTo("jellyfin_player/{itemId}?title={title}") { inclusive = true }
                            }
                        },
                    )
                }

                composable(TopLevelTab.DISCOVER.route) {
                    JellyseerrScreen(
                        container = container,
                        config = config,
                        onOpenSettings = { navController.navigate("settings") },
                        onOpenWebUi = { openWebUi(ServiceType.JELLYSEERR) },
                        onOpenDetail = { mediaType, mediaId ->
                            navController.navigate("jellyseerr_detail/$mediaType/$mediaId")
                        },
                    )
                }

                composable(
                    route = "jellyseerr_detail/{mediaType}/{mediaId}",
                    arguments = listOf(
                        navArgument("mediaType") { type = NavType.StringType },
                        navArgument("mediaId") { type = NavType.IntType },
                    ),
                ) { entry ->
                    val mediaType = entry.arguments?.getString("mediaType") ?: "movie"
                    val mediaId = entry.arguments?.getInt("mediaId") ?: 0
                    JellyseerrDetailScreen(
                        container = container,
                        config = config,
                        mediaType = mediaType,
                        mediaId = mediaId,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { nextType, nextId ->
                            navController.navigate("jellyseerr_detail/$nextType/$nextId")
                        },
                        onOpenJellyfinItem = { jfItemId ->
                            navController.navigate("jellyfin_detail/$jfItemId")
                        },
                    )
                }

                composable(TopLevelTab.ARR.route) {
                    ArrHubScreen(
                        container = container,
                        config = config,
                        selectedService = selectedArrService,
                        onSelectService = { selectedArrService = it },
                        onOpenSettings = { navController.navigate("settings") },
                        onOpenWebUi = ::openWebUi,
                    )
                }

                composable(TopLevelTab.DOWNLOADS.route) {
                    DownloadsScreen(
                        container = container,
                        config = config,
                        onOpenSettings = { navController.navigate("settings") },
                        onOpenWebUi = { openWebUi(ServiceType.DOWNLOADER) },
                    )
                }

                composable("settings") {
                    SettingsScreen(
                        container = container,
                        config = config,
                        onBack = { navController.popBackStack() },
                        onOpenWebUi = ::openWebUi,
                    )
                }

                composable(
                    route = "webview/{service}",
                    arguments = listOf(navArgument("service") { type = NavType.StringType }),
                ) { entry ->
                    val svcName = entry.arguments?.getString("service").orEmpty()
                    val service = runCatching { ServiceType.valueOf(svcName) }.getOrDefault(ServiceType.JELLYFIN)
                    ServiceWebViewScreen(
                        service = service,
                        config = config,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun CinematicNavigationRail(
    tabs: List<TopLevelTab>,
    currentRoute: String?,
    onSelectTab: (TopLevelTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxHeight()
            .background(SurfaceDark.copy(alpha = 0.96f))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)),
    ) {
        Column(
            modifier = Modifier
                .width(72.dp)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val tabLabel = stringResource(tab.labelRes)
                var tapNonce by remember { mutableIntStateOf(0) }
                val interactionSource = remember { MutableInteractionSource() }
                val pressScale = rememberPressScale(interactionSource, pressedScale = 0.90f)
                val pillScale by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.72f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "railPillScale",
                )
                val pillAlpha by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                    label = "railPillAlpha",
                )
                val activeScale by animateFloatAsState(
                    targetValue = if (selected) 1.08f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "railIconActiveScale",
                )
                val iconPop = rememberPopScale(
                    triggerKey = if (selected) tapNonce to true else -1,
                    peakScale = 1.22f,
                )
                val iconSpin = rememberKickRotation(
                    triggerKey = if (selected && tab == TopLevelTab.DISCOVER) tapNonce to true else -1,
                    kickDegrees = -22f,
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) PrimaryVioletSoft else TextSecondary.copy(alpha = 0.85f),
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                    label = "railIconTint",
                )
                val labelTint by animateColorAsState(
                    targetValue = if (selected) PrimaryVioletSoft else TextSecondary.copy(alpha = 0.80f),
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                    label = "railLabelTint",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            onClick = {
                                tapNonce++
                                onSelectTab(tab)
                            },
                        )
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer {
                                    scaleX = pillScale
                                    scaleY = pillScale
                                    alpha = pillAlpha
                                }
                                .clip(RoundedCornerShape(999.dp))
                                .background(PrimaryViolet.copy(alpha = 0.18f))
                                .border(1.dp, PrimaryViolet.copy(alpha = 0.36f), RoundedCornerShape(999.dp)),
                        )
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tabLabel,
                                tint = iconTint,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        val s = activeScale * iconPop
                                        scaleX = s
                                        scaleY = s
                                        rotationZ = iconSpin
                                    },
                            )
                        }
                    }
                    Text(
                        text = tabLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = labelTint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .background(HairlineLight),
        )
    }
}

@Composable
private fun CinematicBottomNavBar(
    tabs: List<TopLevelTab>,
    currentRoute: String?,
    onSelectTab: (TopLevelTab) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceDark.copy(alpha = 0.96f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(HairlineLight),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val tabLabel = stringResource(tab.labelRes)
                var tapNonce by remember { mutableIntStateOf(0) }
                val interactionSource = remember { MutableInteractionSource() }
                val pressScale = rememberPressScale(interactionSource, pressedScale = 0.90f)
                val pillScaleX by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.58f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "navPillScaleX",
                )
                val pillAlpha by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                    label = "navPillAlpha",
                )
                val activeScale by animateFloatAsState(
                    targetValue = if (selected) 1.08f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "navIconActiveScale",
                )
                val iconLift by animateDpAsState(
                    targetValue = if (selected) (-1).dp else 0.dp,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "navIconLift",
                )
                val iconPop = rememberPopScale(
                    triggerKey = if (selected) tapNonce to true else -1,
                    peakScale = 1.24f,
                )
                val iconSpin = rememberKickRotation(
                    triggerKey = if (selected && tab == TopLevelTab.DISCOVER) tapNonce to true else -1,
                    kickDegrees = -24f,
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) PrimaryVioletSoft else TextSecondary.copy(alpha = 0.85f),
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                    label = "navIconTint",
                )
                val labelTint by animateColorAsState(
                    targetValue = if (selected) PrimaryVioletSoft else TextSecondary.copy(alpha = 0.80f),
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                    label = "navLabelTint",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            onClick = {
                                tapNonce++
                                onSelectTab(tab)
                            },
                        )
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer {
                                    scaleX = pillScaleX
                                    alpha = pillAlpha
                                }
                                .clip(RoundedCornerShape(999.dp))
                                .background(PrimaryViolet.copy(alpha = 0.18f))
                                .border(1.dp, PrimaryViolet.copy(alpha = 0.36f), RoundedCornerShape(999.dp)),
                        )
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tabLabel,
                                tint = iconTint,
                                modifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        val s = activeScale * iconPop
                                        scaleX = s
                                        scaleY = s
                                        translationY = iconLift.toPx()
                                        rotationZ = iconSpin
                                    },
                            )
                        }
                    }
                    Text(
                        text = tabLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = labelTint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
