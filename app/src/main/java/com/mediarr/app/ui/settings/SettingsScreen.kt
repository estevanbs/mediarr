package com.mediarr.app.ui.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediarr.app.AppContainer
import com.mediarr.app.BuildConfig
import com.mediarr.app.R
import com.mediarr.app.core.crash.CrashReport
import com.mediarr.app.core.crash.CrashReporter
import com.mediarr.app.core.model.DownloadClientType
import com.mediarr.app.core.model.OfflineDownloadQuality
import com.mediarr.app.core.model.ServerConfig
import com.mediarr.app.core.model.ServiceAuthKind
import com.mediarr.app.core.model.ServiceEndpointConfig
import com.mediarr.app.core.model.ServiceHealth
import com.mediarr.app.core.model.ServiceStatus
import com.mediarr.app.core.model.ServiceType
import com.mediarr.app.data.api.ApiResult
import com.mediarr.app.ui.components.CinematicCard
import com.mediarr.app.ui.components.GlassIconButton
import com.mediarr.app.ui.components.SectionHeader
import com.mediarr.app.ui.components.StatusBadge
import com.mediarr.app.ui.components.TonalFilterPill
import com.mediarr.app.ui.components.accentColor
import com.mediarr.app.ui.components.icon
import com.mediarr.app.ui.theme.ObsidianBg
import com.mediarr.app.ui.theme.OutlineSubtle
import com.mediarr.app.ui.theme.PrimaryViolet
import com.mediarr.app.ui.theme.PrimaryVioletSoft
import com.mediarr.app.ui.theme.SecondaryCyan
import com.mediarr.app.ui.theme.SuccessGreen
import com.mediarr.app.ui.theme.SurfaceElevated
import com.mediarr.app.ui.theme.TextPrimary
import com.mediarr.app.ui.theme.TextSecondary
import com.mediarr.app.ui.theme.WarningAmber
import kotlinx.coroutines.launch

private const val GITHUB_REPO_URL = "https://github.com/estevanbs/mediarr"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    config: ServerConfig,
    onBack: () -> Unit,
    onOpenWebUi: (ServiceType) -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isCompactHeight = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenHeightDp < 500
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var draftConfig by remember(config) { mutableStateOf(config) }
    val hasUnsavedChanges = draftConfig != config
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var pendingDeleteProfile by remember { mutableStateOf<String?>(null) }
    var expandedService by remember { mutableStateOf<ServiceType?>(ServiceType.JELLYFIN) }
    var healthMap by remember { mutableStateOf<Map<ServiceType, ServiceHealth>>(emptyMap()) }
    var testingAll by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var showSaveProfileDialog by remember { mutableStateOf(false) }
    var newProfileName by remember { mutableStateOf("") }
    var showCrashLogsDialog by remember { mutableStateOf(false) }
    var crashHistory by remember { mutableStateOf<List<CrashReport>>(container.crashReporter.crashHistory()) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    fun saveConfig(updated: ServerConfig, message: String? = null) {
        draftConfig = updated
        scope.launch {
            container.updateTlsPolicy(updated.trustSelfSignedCerts)
            container.configRepository.save(updated)
            if (message != null) {
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    fun testOne(service: ServiceType) {
        scope.launch {
            container.updateTlsPolicy(draftConfig.trustSelfSignedCerts)
            container.configRepository.save(draftConfig)
            healthMap = healthMap + (service to ServiceHealth(service, ServiceStatus.CHECKING))
            val result = container.healthChecker.checkOne(draftConfig, service)
            healthMap = healthMap + (service to result)
            val msg = when (result.status) {
                ServiceStatus.ONLINE -> "${service.displayName}: Connected (${result.version ?: "OK"}, ${result.latencyMs}ms)"
                else -> "${service.displayName}: ${result.detail ?: result.status.name}"
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun testAll() {
        scope.launch {
            testingAll = true
            container.updateTlsPolicy(draftConfig.trustSelfSignedCerts)
            container.configRepository.save(draftConfig)
            val targets = draftConfig.enabledServices()
            if (targets.isEmpty()) {
                healthMap = emptyMap()
                testingAll = false
                snackbarHostState.showSnackbar(resources.getString(R.string.msg_no_services_enabled))
                return@launch
            }
            healthMap = targets.associateWith { ServiceHealth(it, ServiceStatus.CHECKING) }
            val results = container.healthChecker.checkAll(draftConfig)
            healthMap = results
            testingAll = false
            val onlineCount = results.values.count { it.status == ServiceStatus.ONLINE }
            snackbarHostState.showSnackbar(
                resources.getString(R.string.msg_services_online, onlineCount, targets.size)
            )
        }
    }

    fun handleBackPress() {
        if (hasUnsavedChanges) {
            showUnsavedDialog = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = hasUnsavedChanges) {
        showUnsavedDialog = true
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBg)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = if (isCompactHeight) 6.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = { handleBackPress() },
                )
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val savedMsg = stringResource(R.string.settings_saved_msg)
                Button(
                    onClick = { saveConfig(draftConfig, savedMsg) },
                    enabled = hasUnsavedChanges,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryViolet,
                        contentColor = androidx.compose.ui.graphics.Color.White,
                        disabledContainerColor = SurfaceElevated,
                        disabledContentColor = TextSecondary,
                    ),
                    modifier = Modifier.height(36.dp),
                ) {
                    Text(
                        text = if (hasUnsavedChanges) {
                            stringResource(R.string.action_save)
                        } else {
                            stringResource(R.string.settings_saved_badge)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(stringResource(R.string.settings_tailscale_card_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = stringResource(R.string.settings_tailscale_card_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        OutlinedTextField(
                            value = draftConfig.tailscaleHost,
                            onValueChange = { draftConfig = draftConfig.copy(tailscaleHost = it) },
                            label = { Text(stringResource(R.string.tailscale_host_label)) },
                            placeholder = { Text("100.90.12.34 or my-pc.tail1234.ts.net") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SettingsToggleRow(
                            title = stringResource(R.string.settings_use_https),
                            subtitle = stringResource(R.string.settings_use_https_desc),
                            checked = draftConfig.useHttps,
                            onCheckedChange = { draftConfig = draftConfig.copy(useHttps = it) },
                        )
                        SettingsToggleRow(
                            title = stringResource(R.string.settings_trust_self_signed),
                            subtitle = stringResource(R.string.settings_trust_self_signed_desc),
                            checked = draftConfig.trustSelfSignedCerts,
                            onCheckedChange = { draftConfig = draftConfig.copy(trustSelfSignedCerts = it) },
                        )
                        OutlinedButton(
                            onClick = { testAll() },
                            enabled = !testingAll,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                if (testingAll) {
                                    stringResource(R.string.settings_testing)
                                } else {
                                    stringResource(R.string.settings_test_all)
                                },
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(stringResource(R.string.settings_preferences_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = stringResource(R.string.settings_preferences_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val selectedQuality = OfflineDownloadQuality.fromKey(draftConfig.offlineDownloadQuality)
                            Text(
                                text = stringResource(R.string.settings_offline_quality_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            Text(
                                text = when (selectedQuality) {
                                    OfflineDownloadQuality.ORIGINAL ->
                                        stringResource(R.string.settings_offline_quality_desc_original)
                                    OfflineDownloadQuality.Q1080P ->
                                        stringResource(R.string.settings_offline_quality_desc_transcode, "6 Mbps")
                                    OfflineDownloadQuality.Q720P ->
                                        stringResource(R.string.settings_offline_quality_desc_transcode, "3 Mbps")
                                    OfflineDownloadQuality.Q480P ->
                                        stringResource(R.string.settings_offline_quality_desc_transcode, "1.5 Mbps")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val qualityOptions = listOf(
                                    OfflineDownloadQuality.ORIGINAL to stringResource(R.string.settings_offline_quality_original),
                                    OfflineDownloadQuality.Q1080P to stringResource(R.string.settings_offline_quality_1080p),
                                    OfflineDownloadQuality.Q720P to stringResource(R.string.settings_offline_quality_720p),
                                    OfflineDownloadQuality.Q480P to stringResource(R.string.settings_offline_quality_480p),
                                )
                                qualityOptions.forEach { (preset, label) ->
                                    TonalFilterPill(
                                        label = label,
                                        selected = selectedQuality == preset,
                                        onClick = {
                                            draftConfig = draftConfig.copy(offlineDownloadQuality = preset.key)
                                        },
                                    )
                                }
                            }
                        }
                        SettingsToggleRow(
                            title = stringResource(R.string.settings_wifi_only_downloads),
                            subtitle = stringResource(R.string.settings_wifi_only_downloads_desc),
                            checked = draftConfig.wifiOnlyDownloads,
                            onCheckedChange = { draftConfig = draftConfig.copy(wifiOnlyDownloads = it) },
                        )
                        SettingsToggleRow(
                            title = stringResource(R.string.settings_auto_delete_offline),
                            subtitle = stringResource(R.string.settings_auto_delete_offline_desc),
                            checked = draftConfig.autoDeleteWatchedOffline,
                            onCheckedChange = { draftConfig = draftConfig.copy(autoDeleteWatchedOffline = it) },
                        )
                        SettingsToggleRow(
                            title = stringResource(R.string.settings_notifications),
                            subtitle = stringResource(R.string.settings_notifications_desc),
                            checked = draftConfig.enableNotifications,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                draftConfig = draftConfig.copy(enableNotifications = enabled)
                            },
                        )
                        SettingsToggleRow(
                            title = stringResource(R.string.settings_app_lock),
                            subtitle = stringResource(R.string.settings_app_lock_desc),
                            checked = draftConfig.requireAppLock,
                            onCheckedChange = { draftConfig = draftConfig.copy(requireAppLock = it) },
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.settings_profiles_title), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = stringResource(R.string.settings_profiles_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                            TextButton(
                                onClick = {
                                    newProfileName = draftConfig.activeProfileName
                                    showSaveProfileDialog = true
                                },
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.settings_profile_save))
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val profiles = draftConfig.savedProfiles
                            if (profiles.isEmpty()) {
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        newProfileName = draftConfig.activeProfileName
                                        showSaveProfileDialog = true
                                    },
                                    label = { Text(draftConfig.activeProfileName) },
                                )
                            } else {
                                profiles.forEach { profile ->
                                    val isCurrent = draftConfig.activeProfileName.equals(profile.name, ignoreCase = true)
                                    FilterChip(
                                        selected = isCurrent,
                                        onClick = {
                                            if (!isCurrent) {
                                                val switched = draftConfig.switchToProfile(profile.name)
                                                saveConfig(
                                                    switched,
                                                    resources.getString(R.string.settings_profile_switched, profile.name),
                                                )
                                            }
                                        },
                                        label = { Text(profile.name) },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { pendingDeleteProfile = profile.name },
                                                modifier = Modifier.size(28.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = stringResource(R.string.action_remove),
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(R.string.settings_language_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = stringResource(R.string.settings_language_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val options = listOf(
                                "system" to stringResource(R.string.settings_language_system),
                                "en" to stringResource(R.string.settings_language_en),
                                "pt-BR" to stringResource(R.string.settings_language_pt_br),
                            )
                            options.forEach { (tag, label) ->
                                TonalFilterPill(
                                    label = label,
                                    selected = draftConfig.appLanguage == tag,
                                    onClick = { saveConfig(draftConfig.copy(appLanguage = tag)) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = stringResource(R.string.settings_services_header),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            items(ServiceType.entries, key = { it.name }) { service ->
                val svcConfig = draftConfig.serviceConfig(service)
                val resolvedUrl = draftConfig.resolveBaseUrl(service)
                ServiceConfigAccordionCard(
                    service = service,
                    svcConfig = svcConfig,
                    resolvedUrl = resolvedUrl,
                    health = healthMap[service],
                    expanded = expandedService == service,
                    onToggleExpand = {
                        expandedService = if (expandedService == service) null else service
                    },
                    onUpdate = { updatedSvc ->
                        draftConfig = draftConfig.withServiceUpdate(service) { updatedSvc }
                    },
                    onTest = { testOne(service) },
                    onOpenWebUi = {
                        saveConfig(draftConfig)
                        onOpenWebUi(service)
                    },
                    onJellyfinSignIn = {
                        scope.launch {
                            val url = draftConfig.resolveBaseUrl(ServiceType.JELLYFIN)
                            if (url == null) {
                                snackbarHostState.showSnackbar(resources.getString(R.string.settings_enter_host_first))
                                return@launch
                            }
                            container.updateTlsPolicy(draftConfig.trustSelfSignedCerts)
                            when (val auth = container.jellyfinApi.authenticateByName(url, svcConfig.username, svcConfig.password)) {
                                is ApiResult.Success -> {
                                    val updated = draftConfig.withServiceUpdate(ServiceType.JELLYFIN) {
                                        it.copy(
                                            accessToken = auth.data.accessToken,
                                            userId = auth.data.user?.id.orEmpty(),
                                        )
                                    }
                                    val userLabel = auth.data.user?.name ?: svcConfig.username
                                    saveConfig(updated, resources.getString(R.string.settings_jellyfin_signed_in, userLabel))
                                    healthMap = healthMap + (ServiceType.JELLYFIN to ServiceHealth(
                                        ServiceType.JELLYFIN, ServiceStatus.ONLINE, latencyMs = auth.latencyMs, version = auth.data.user?.name
                                    ))
                                }
                                is ApiResult.Error -> {
                                    snackbarHostState.showSnackbar(
                                        resources.getString(R.string.settings_jellyfin_login_failed, auth.message),
                                    )
                                }
                            }
                        }
                    },
                    onJellyseerrSignIn = {
                        scope.launch {
                            val url = draftConfig.resolveBaseUrl(ServiceType.JELLYSEERR)
                            if (url == null) {
                                snackbarHostState.showSnackbar(resources.getString(R.string.settings_enter_host_first))
                                return@launch
                            }
                            container.updateTlsPolicy(draftConfig.trustSelfSignedCerts)
                            when (val res = container.jellyseerrApi.loginLocal(url, svcConfig.username, svcConfig.password)) {
                                is ApiResult.Success -> {
                                    saveConfig(draftConfig, resources.getString(R.string.settings_jellyseerr_signed_in))
                                }
                                is ApiResult.Error -> {
                                    snackbarHostState.showSnackbar(
                                        resources.getString(R.string.settings_jellyseerr_login_failed, res.message),
                                    )
                                }
                            }
                        }
                    },
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(R.string.settings_backup_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = stringResource(R.string.settings_backup_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        container.configRepository.save(draftConfig)
                                        val json = container.configRepository.exportJson()
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Mediarr Config", json))
                                        snackbarHostState.showSnackbar(resources.getString(R.string.msg_config_copied))
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.settings_copy_json),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    importText = ""
                                    showImportDialog = true
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.settings_import_json),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.settings_crash_logs_title), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (crashHistory.isEmpty()) {
                                        stringResource(R.string.settings_crash_logs_empty)
                                    } else {
                                        stringResource(R.string.settings_crash_logs_count, crashHistory.size)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    crashHistory = container.crashReporter.crashHistory()
                                    showCrashLogsDialog = true
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_crash_logs_view))
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_mediarr_logo),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_about_title, BuildConfig.VERSION_NAME),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(R.string.settings_about_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                container.starPromptTracker.markDismissedOrStarred()
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_REPO_URL)))
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.settings_star_github))
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(stringResource(R.string.settings_import_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text(stringResource(R.string.settings_import_dialog_label)) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val res = container.configRepository.importJson(importText)
                        if (res.isSuccess) {
                            draftConfig = res.getOrThrow()
                            showImportDialog = false
                            snackbarHostState.showSnackbar(resources.getString(R.string.msg_config_imported))
                        } else {
                            snackbarHostState.showSnackbar(
                                resources.getString(R.string.settings_invalid_json, res.exceptionOrNull()?.message.orEmpty()),
                            )
                        }
                    }
                }) {
                    Text(stringResource(R.string.settings_import_json))
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showSaveProfileDialog) {
        AlertDialog(
            onDismissRequest = { showSaveProfileDialog = false },
            title = { Text(stringResource(R.string.settings_profile_save)) },
            text = {
                OutlinedTextField(
                    value = newProfileName,
                    onValueChange = { newProfileName = it },
                    label = { Text(stringResource(R.string.settings_profile_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newProfileName.isNotBlank(),
                    onClick = {
                        val trimmed = newProfileName.trim()
                        val updated = draftConfig.saveCurrentAsProfile(trimmed)
                        showSaveProfileDialog = false
                        saveConfig(updated, resources.getString(R.string.settings_profile_saved, trimmed))
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveProfileDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showCrashLogsDialog) {
        AlertDialog(
            onDismissRequest = { showCrashLogsDialog = false },
            title = { Text(stringResource(R.string.settings_crash_logs_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (crashHistory.isEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_crash_logs_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        crashHistory.forEach { report ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, OutlineSubtle, RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "${report.exceptionType} • v${report.appVersion}",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Text(
                                        text = CrashReporter.formatTimestampUtc(report.timestampMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                    if (report.message.isNotBlank()) {
                                        Text(
                                            text = report.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            onClick = {
                                                val url = CrashReporter.buildGitHubIssueUrl(report)
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                }
                                            },
                                        ) {
                                            Text(stringResource(R.string.crash_report_github))
                                        }
                                        TextButton(
                                            onClick = {
                                                val md = CrashReporter.formatMarkdownReport(report)
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("Mediarr Crash Log", md))
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(resources.getString(R.string.crash_log_copied))
                                                }
                                            },
                                        ) {
                                            Text(stringResource(R.string.crash_copy_log))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCrashLogsDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
            dismissButton = {
                if (crashHistory.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            container.crashReporter.clearHistory()
                            crashHistory = emptyList()
                        },
                    ) {
                        Text(stringResource(R.string.offline_clear_all))
                    }
                }
            },
        )
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text(stringResource(R.string.settings_unsaved_title)) },
            text = { Text(stringResource(R.string.settings_unsaved_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        showUnsavedDialog = false
                        saveConfig(draftConfig)
                        onBack()
                    },
                ) {
                    Text(stringResource(R.string.settings_save_and_exit))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showUnsavedDialog = false
                        onBack()
                    },
                ) {
                    Text(stringResource(R.string.settings_discard))
                }
            },
        )
    }

    pendingDeleteProfile?.let { profileName ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProfile = null },
            title = { Text(stringResource(R.string.settings_delete_profile_title)) },
            text = { Text(stringResource(R.string.settings_delete_profile_confirm, profileName)) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteProfile = null
                        saveConfig(draftConfig.deleteProfile(profileName))
                    },
                ) {
                    Text(stringResource(R.string.action_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProfile = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServiceConfigAccordionCard(
    service: ServiceType,
    svcConfig: ServiceEndpointConfig,
    resolvedUrl: String?,
    health: ServiceHealth?,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onUpdate: (ServiceEndpointConfig) -> Unit,
    onTest: () -> Unit,
    onOpenWebUi: () -> Unit,
    onJellyfinSignIn: () -> Unit,
    onJellyseerrSignIn: () -> Unit,
) {
    val accent = service.accentColor()
    CinematicCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        accentGlow = if (expanded && svcConfig.enabled) accent else null,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (svcConfig.enabled) 0.16f else 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = service.icon(),
                        contentDescription = null,
                        tint = accent.copy(alpha = if (svcConfig.enabled) 1f else 0.45f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = service.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (svcConfig.enabled) MaterialTheme.colorScheme.onSurface else TextSecondary,
                    )
                    Text(
                        text = when {
                            !svcConfig.enabled -> stringResource(R.string.settings_service_disabled_hint)
                            else -> resolvedUrl ?: stringResource(R.string.settings_no_url)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (health != null && svcConfig.enabled) {
                    StatusBadge(status = health.status)
                    Spacer(Modifier.width(6.dp))
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = TextSecondary,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.settings_enabled), style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = svcConfig.enabled,
                            onCheckedChange = { onUpdate(svcConfig.copy(enabled = it)) },
                        )
                    }

                    if (service == ServiceType.DOWNLOADER) {
                        Text(
                            text = stringResource(R.string.settings_download_client_type),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            DownloadClientType.entries.forEach { clientType ->
                                TonalFilterPill(
                                    label = clientType.displayName,
                                    selected = svcConfig.downloadClientType == clientType,
                                    accentColor = accent,
                                    onClick = {
                                        val nextPort = if (svcConfig.port == svcConfig.downloadClientType.defaultPort) {
                                            clientType.defaultPort
                                        } else {
                                            svcConfig.port
                                        }
                                        onUpdate(svcConfig.copy(downloadClientType = clientType, port = nextPort))
                                    },
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = if (svcConfig.port > 0) svcConfig.port.toString() else "",
                            onValueChange = { raw ->
                                val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                                onUpdate(svcConfig.copy(port = parsed))
                            },
                            label = { Text(stringResource(R.string.settings_port)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(105.dp),
                        )
                        OutlinedTextField(
                            value = svcConfig.customBaseUrl,
                            onValueChange = { onUpdate(svcConfig.copy(customBaseUrl = it)) },
                            label = {
                                Text(
                                    text = stringResource(R.string.settings_custom_url),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            placeholder = { Text("https://sub.host.ts.net", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    when (service.authKind) {
                        ServiceAuthKind.JELLYFIN_USER_OR_KEY -> {
                            var showPassword by remember(service) { mutableStateOf(false) }
                            OutlinedTextField(
                                value = svcConfig.username,
                                onValueChange = { onUpdate(svcConfig.copy(username = it)) },
                                label = { Text(stringResource(R.string.settings_username)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = svcConfig.password,
                                onValueChange = { onUpdate(svcConfig.copy(password = it)) },
                                label = { Text(stringResource(R.string.settings_password)) },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = stringResource(
                                                if (showPassword) R.string.settings_hide_password else R.string.settings_show_password,
                                            ),
                                        )
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(onClick = onJellyfinSignIn) {
                                    Text(stringResource(R.string.settings_sign_in_jellyfin), maxLines = 1, softWrap = false)
                                }
                                if (svcConfig.accessToken.isNotBlank() && svcConfig.userId.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = SuccessGreen,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.settings_signed_in),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SuccessGreen,
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = svcConfig.apiKey,
                                onValueChange = { onUpdate(svcConfig.copy(apiKey = it)) },
                                label = { Text(stringResource(R.string.settings_or_api_key)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        ServiceAuthKind.API_KEY_OR_LOGIN -> {
                            var showPassword by remember(service) { mutableStateOf(false) }
                            OutlinedTextField(
                                value = svcConfig.apiKey,
                                onValueChange = { onUpdate(svcConfig.copy(apiKey = it)) },
                                label = { Text(stringResource(R.string.settings_api_key_general, service.displayName)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = stringResource(R.string.settings_or_local_login),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = svcConfig.username,
                                    onValueChange = { onUpdate(svcConfig.copy(username = it)) },
                                    label = { Text(stringResource(R.string.settings_email)) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = svcConfig.password,
                                    onValueChange = { onUpdate(svcConfig.copy(password = it)) },
                                    label = { Text(stringResource(R.string.settings_password)) },
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = stringResource(
                                                    if (showPassword) R.string.settings_hide_password else R.string.settings_show_password,
                                                ),
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            OutlinedButton(onClick = onJellyseerrSignIn) {
                                Text(stringResource(R.string.settings_sign_in_local))
                            }
                        }

                        ServiceAuthKind.API_KEY -> {
                            OutlinedTextField(
                                value = svcConfig.apiKey,
                                onValueChange = { onUpdate(svcConfig.copy(apiKey = it)) },
                                label = { Text(stringResource(R.string.settings_api_key_general, service.displayName)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        ServiceAuthKind.DOWNLOAD_CLIENT -> {
                            if (svcConfig.downloadClientType == DownloadClientType.SABNZBD) {
                                OutlinedTextField(
                                    value = svcConfig.apiKey,
                                    onValueChange = { onUpdate(svcConfig.copy(apiKey = it)) },
                                    label = { Text(stringResource(R.string.settings_sabnzbd_api_key)) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                var showPassword by remember(service) { mutableStateOf(false) }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = svcConfig.username,
                                        onValueChange = { onUpdate(svcConfig.copy(username = it)) },
                                        label = { Text(stringResource(R.string.settings_username)) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedTextField(
                                        value = svcConfig.password,
                                        onValueChange = { onUpdate(svcConfig.copy(password = it)) },
                                        label = { Text(stringResource(R.string.settings_password)) },
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            IconButton(onClick = { showPassword = !showPassword }) {
                                                Icon(
                                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = stringResource(
                                                        if (showPassword) R.string.settings_hide_password else R.string.settings_show_password,
                                                    ),
                                                )
                                            }
                                        },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onTest,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_test_connection),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (resolvedUrl != null) {
                            OutlinedButton(
                                onClick = onOpenWebUi,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.action_open_web_ui),
                                    color = SecondaryCyan,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
