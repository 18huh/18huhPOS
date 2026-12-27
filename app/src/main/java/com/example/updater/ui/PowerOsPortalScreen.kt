package com.example.updater.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import com.example.core.architecture.ApplicationStatus
import com.example.core.architecture.ChannelControlConfig
import com.example.core.architecture.ChannelStatesDocument
import com.example.core.architecture.DeviceEvalContext
import com.example.core.architecture.EligibilityEngine
import com.example.core.architecture.ModularReleasePayload
import com.example.core.architecture.ModularRepoSnapshot
import com.example.core.architecture.PrivacySettings
import com.example.core.architecture.UserCanaryApplicationState
import com.example.core.engine.OtaEngine
import com.example.core.model.AppEngineState
import com.example.core.model.DeviceFirmwareInfo
import com.example.core.model.ReleaseChannel
import com.example.core.model.SyncState
import com.example.core.model.SystemUpdateStatus
import com.example.core.model.UpdateRelease
import com.example.core.persistence.OtaStateStore
import com.example.viewmodel.MainViewModel
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class UserDestination(val label: String) {
    UPDATES("Updates"),
    HISTORY("History"),
    SUPPORT("Support"),
    SETTINGS("Settings")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PowerOsPortalScreen(
    viewModel: MainViewModel,
    isDarkTheme: Boolean = true,
    onToggleTheme: () -> Unit = {}
) {
    val g = LocalUserGlass.current
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val modularSnapshot by viewModel.modularSnapshot.collectAsStateWithLifecycle()
    val selectedDeviceId by viewModel.selectedDeviceId.collectAsStateWithLifecycle()
    val optedInChannels by viewModel.optedInChannels.collectAsStateWithLifecycle()
    val isLoadingCatalog by viewModel.isLoadingCatalog.collectAsStateWithLifecycle()
    var activeTab by remember { mutableStateOf(UserDestination.UPDATES) }
    val snackbarHostState = remember { SnackbarHostState() }
    val deviceInfo = remember { DeviceFirmwareInfo.fromSystemBuild(BuildConfig.VERSION_NAME) }

    // Shared 100% dynamic query selection (zero hardcoded devices, regions, or branches)
    var selectedVariantId by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf("") }
    var selectedSubRegion by remember { mutableStateOf("") }
    var selectedRom by remember { mutableStateOf("") }
    var selectedBranch by remember { mutableStateOf("") }
    var currentBuildText by remember { mutableStateOf(deviceInfo.buildId) }

    // v4.0 Enterprise persisted state: channel controls, Canary app status, consent diagnostics
    val v4Prefs = remember { context.getSharedPreferences("poweros_portal_v4_prefs", Context.MODE_PRIVATE) }
    val gson = remember { Gson() }
    var channelConfigs by remember {
        val raw = v4Prefs.getString("key_channels_v4", null)
        val parsed = runCatching {
            if (raw.isNullOrBlank()) null
            else gson.fromJson<List<ChannelControlConfig>>(raw, object : TypeToken<List<ChannelControlConfig>>() {}.type)
        }.getOrNull()
        mutableStateOf(parsed?.takeIf { it.isNotEmpty() } ?: ChannelStatesDocument.defaultChannels())
    }
    var canaryAppState by remember {
        val raw = v4Prefs.getString("key_canary_app_v4", null)
        val parsed = runCatching {
            if (raw.isNullOrBlank()) null
            else gson.fromJson(raw, UserCanaryApplicationState::class.java)
        }.getOrNull()
        mutableStateOf(parsed ?: UserCanaryApplicationState())
    }
    var privacySettings by remember {
        val raw = v4Prefs.getString("key_privacy_v4", null)
        val parsed = runCatching {
            if (raw.isNullOrBlank()) null
            else gson.fromJson(raw, PrivacySettings::class.java)
        }.getOrNull()
        mutableStateOf(parsed ?: PrivacySettings())
    }

    fun persistChannels(updated: List<ChannelControlConfig>) {
        channelConfigs = updated
        runCatching { v4Prefs.edit().putString("key_channels_v4", gson.toJson(updated)).apply() }
    }

    fun persistCanaryApp(updated: UserCanaryApplicationState) {
        canaryAppState = updated
        runCatching { v4Prefs.edit().putString("key_canary_app_v4", gson.toJson(updated)).apply() }
    }

    fun persistPrivacy(updated: PrivacySettings) {
        privacySettings = updated
        runCatching { v4Prefs.edit().putString("key_privacy_v4", gson.toJson(updated)).apply() }
    }

    val latestChannels by rememberUpdatedState(channelConfigs)
    val latestCanaryApp by rememberUpdatedState(canaryAppState)

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    "com.example.updater.ACTION_CHANNEL_STATE" -> {
                        val channelId = intent.getStringExtra("extra_channel_id").orEmpty().trim()
                        if (channelId.isBlank()) return
                        val updatedCfg = ChannelControlConfig(
                            channelId = channelId,
                            displayName = intent.getStringExtra("extra_display_name").orEmpty().ifBlank { channelId.replaceFirstChar { it.uppercase() } },
                            lifecycleState = intent.getStringExtra("extra_lifecycle_state").orEmpty().ifBlank { "ON" },
                            stopNewEnrollments = intent.getBooleanExtra("extra_stop_enrollments", false),
                            pauseNewDownloads = intent.getBooleanExtra("extra_pause_downloads", false),
                            archiveRetired = intent.getBooleanExtra("extra_archive_retired", false),
                            requireApplicationGate = intent.getBooleanExtra("extra_require_gate", false),
                            shutdownNotice = intent.getStringExtra("extra_shutdown_notice").orEmpty(),
                            formQuestions = latestChannels.firstOrNull { it.channelId.equals(channelId, ignoreCase = true) }?.formQuestions.orEmpty()
                        )
                        val exists = latestChannels.any { it.channelId.equals(channelId, ignoreCase = true) }
                        val nextList = if (exists) {
                            latestChannels.map { if (it.channelId.equals(channelId, ignoreCase = true)) updatedCfg else it }
                        } else {
                            latestChannels + updatedCfg
                        }
                        persistChannels(nextList)
                    }
                    "com.example.updater.ACTION_CANARY_APP_UPDATE" -> {
                        val appId = intent.getStringExtra("extra_app_id").orEmpty().trim()
                        if (appId.isBlank() || (latestCanaryApp.applicationId.isNotBlank() && latestCanaryApp.applicationId != appId)) return
                        persistCanaryApp(
                            latestCanaryApp.copy(
                                applicationId = appId,
                                status = intent.getStringExtra("extra_status").orEmpty().ifBlank { latestCanaryApp.status },
                                cohortId = intent.getStringExtra("extra_cohort_id").orEmpty(),
                                linkedReleaseId = intent.getStringExtra("extra_release_id").orEmpty(),
                                reviewNote = intent.getStringExtra("extra_review_note").orEmpty()
                            )
                        )
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction("com.example.updater.ACTION_CHANNEL_STATE")
            addAction("com.example.updater.ACTION_CANARY_APP_UPDATE")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    BackHandler(enabled = activeTab != UserDestination.UPDATES) {
        activeTab = UserDestination.UPDATES
    }

    LaunchedEffect(Unit) {
        viewModel.userFeedback.collect { message ->
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    AmbientMeshBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UserPortalBadge(size = 38.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "PowerOS User Portal",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = g.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${uiState.currentChannel.displayName} • v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = g.textMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    },
                    actions = {
                        SyncStatePill(syncState = uiState.syncState)
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("user_theme_toggle_button")
                        ) {
                            Text(
                                text = if (isDarkTheme) "☀" else "☾",
                                style = MaterialTheme.typography.titleMedium,
                                color = g.accent
                            )
                        }
                        IconButton(
                            onClick = { viewModel.checkForUpdates(context) },
                            modifier = Modifier.testTag("refresh_updates_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh updates",
                                tint = g.accent
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = g.barSurface)
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = g.barSurface,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    UserDestination.entries.forEach { dest ->
                        val selected = activeTab == dest
                        NavigationBarItem(
                            selected = selected,
                            onClick = { activeTab = dest },
                            icon = {
                                val icon = when (dest) {
                                    UserDestination.UPDATES -> Icons.Default.Home
                                    UserDestination.HISTORY -> Icons.AutoMirrored.Filled.List
                                    UserDestination.SUPPORT -> Icons.Default.Info
                                    UserDestination.SETTINGS -> Icons.Default.Settings
                                }
                                Icon(icon, contentDescription = dest.label)
                            },
                            label = { Text(dest.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = g.accent,
                                selectedTextColor = g.accent,
                                indicatorColor = g.accentSoft,
                                unselectedIconColor = g.textMuted,
                                unselectedTextColor = g.textMuted
                            ),
                            modifier = Modifier.testTag("user_nav_${dest.name.lowercase()}")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
                    when (activeTab) {
                        UserDestination.UPDATES -> UserUpdatesTab(
                            uiState = uiState,
                            deviceInfo = deviceInfo,
                            modularSnapshot = modularSnapshot,
                            selectedDeviceId = selectedDeviceId,
                            selectedVariantId = selectedVariantId,
                            selectedRegion = selectedRegion,
                            selectedSubRegion = selectedSubRegion,
                            selectedRom = selectedRom,
                            selectedBranch = selectedBranch,
                            currentBuildText = currentBuildText,
                            onSelectVariant = { selectedVariantId = it },
                            onRegionChanged = { selectedRegion = it },
                            onSubRegionChanged = { selectedSubRegion = it },
                            onRomChanged = { selectedRom = it },
                            onBranchChanged = { selectedBranch = it },
                            onBuildChanged = { currentBuildText = it },
                            optedInChannels = optedInChannels,
                            isLoadingCatalog = isLoadingCatalog,
                            channelConfigs = channelConfigs,
                            canaryAppState = canaryAppState,
                            onSubmitCanaryApplication = { handle, notes, agreed ->
                                val appId = "APP-${System.currentTimeMillis() % 1_000_000L}"
                                val ts = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
                                persistCanaryApp(
                                    UserCanaryApplicationState(
                                        applicationId = appId,
                                        status = ApplicationStatus.PENDING.key,
                                        submittedAt = ts
                                    )
                                )
                                runCatching {
                                    val includeMeta = privacySettings.shareDiagnosticsOptIn && !privacySettings.doNotShareDiagnosticsMode
                                    val intent = Intent("com.poweros.admin.ACTION_CANARY_APPLICATION").apply {
                                        setPackage("com.poweros.admin")
                                        putExtra("extra_app_id", appId)
                                        putExtra("extra_handle", handle)
                                        putExtra("extra_device_id", if (includeMeta) selectedDeviceId.ifBlank { deviceInfo.model } else "")
                                        putExtra("extra_variant_id", if (includeMeta) selectedVariantId else "")
                                        putExtra("extra_branch", if (includeMeta) selectedBranch else "")
                                        putExtra("extra_build", if (includeMeta) currentBuildText else "")
                                        putExtra("extra_notes", notes)
                                        putExtra("extra_agreement", agreed)
                                    }
                                    context.sendBroadcast(intent)
                                }
                                Toast.makeText(context, "Canary application submitted ($appId)", Toast.LENGTH_SHORT).show()
                            },
                            viewModel = viewModel,
                            onOpenHistory = { activeTab = UserDestination.HISTORY },
                            onOpenSupport = { activeTab = UserDestination.SUPPORT },
                            onOpenSettings = { activeTab = UserDestination.SETTINGS }
                        )
                        UserDestination.HISTORY -> UserHistoryTab(
                            uiState = uiState,
                            viewModel = viewModel,
                            onSelectAndOpen = { rel ->
                                viewModel.selectRelease(rel, context)
                                activeTab = UserDestination.UPDATES
                            }
                        )
                        UserDestination.SUPPORT -> UserSupportTab(
                            queries = uiState.supportQueries,
                            deviceInfo = deviceInfo,
                            viewModel = viewModel,
                            selectedDeviceId = selectedDeviceId,
                            selectedVariantId = selectedVariantId,
                            selectedRegion = selectedRegion,
                            selectedSubRegion = selectedSubRegion,
                            selectedRom = selectedRom,
                            selectedBranch = selectedBranch,
                            selectedChannel = uiState.currentChannel.tag,
                            privacySettings = privacySettings
                        )
                        UserDestination.SETTINGS -> UserSettingsTab(
                            uiState = uiState,
                            viewModel = viewModel,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = onToggleTheme,
                            privacySettings = privacySettings,
                            onUpdatePrivacy = { persistPrivacy(it) },
                            onClearLocalCache = {
                                viewModel.clearDownloadedPackage(context)
                                v4Prefs.edit().clear().apply()
                                channelConfigs = ChannelStatesDocument.defaultChannels()
                                canaryAppState = UserCanaryApplicationState()
                                privacySettings = PrivacySettings()
                                Toast.makeText(context, "Local cache & consent settings cleared", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserUpdatesTab(
    uiState: AppEngineState,
    deviceInfo: DeviceFirmwareInfo,
    modularSnapshot: ModularRepoSnapshot,
    selectedDeviceId: String,
    selectedVariantId: String,
    selectedRegion: String,
    selectedSubRegion: String,
    selectedRom: String,
    selectedBranch: String,
    currentBuildText: String,
    onSelectVariant: (String) -> Unit,
    onRegionChanged: (String) -> Unit,
    onSubRegionChanged: (String) -> Unit,
    onRomChanged: (String) -> Unit,
    onBranchChanged: (String) -> Unit,
    onBuildChanged: (String) -> Unit,
    optedInChannels: Set<String>,
    isLoadingCatalog: Boolean,
    channelConfigs: List<ChannelControlConfig>,
    canaryAppState: UserCanaryApplicationState,
    onSubmitCanaryApplication: (handle: String, notes: String, agreementAccepted: Boolean) -> Unit,
    viewModel: MainViewModel,
    onOpenHistory: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val g = LocalUserGlass.current
    val context = LocalContext.current
    var dismissedAnnKey by remember { mutableStateOf(OtaStateStore.getDismissedAnnouncementKey(context)) }
    var showDevicePicker by remember { mutableStateOf(false) }
    var showChannelPrefs by remember { mutableStateOf(false) }
    var activeNotesRelease by remember { mutableStateOf<ModularReleasePayload?>(null) }
    var showCurrentChangelog by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val activeDevices = remember(modularSnapshot.devices) {
        modularSnapshot.devices.filter { !it.isArchived }
    }
    val selectedDevice = remember(activeDevices, selectedDeviceId) {
        activeDevices.firstOrNull { it.deviceId == selectedDeviceId }
            ?: activeDevices.firstOrNull()
    }
    val selectedVariant = remember(selectedDevice, selectedVariantId) {
        selectedDevice?.variants?.firstOrNull { it.variantId == selectedVariantId }
            ?: selectedDevice?.variants?.firstOrNull()
    }

    val batteryPercent = remember {
        runCatching {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 85
            if (pct in 1..100) pct else 85
        }.getOrDefault(85)
    }

    val freeStorageMb = remember {
        runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            (stat.availableBytes / (1024L * 1024L)).toInt().coerceAtLeast(0)
        }.getOrDefault(4096)
    }

    val evalContext = remember(
        selectedDevice, selectedVariant, selectedRegion, selectedSubRegion, selectedRom,
        selectedBranch, currentBuildText, deviceInfo, optedInChannels, batteryPercent, freeStorageMb
    ) {
        val bucket = abs("${deviceInfo.model}|${currentBuildText}".hashCode()) % 100
        DeviceEvalContext(
            deviceId = selectedDevice?.deviceId.orEmpty(),
            variantId = selectedVariant?.variantId.orEmpty(),
            hardwareId = selectedDevice?.hardwareId.orEmpty(),
            regionPath = listOf(selectedRegion.trim(), selectedSubRegion.trim()).filter { it.isNotBlank() },
            regionalRom = selectedRom.trim(),
            branchTag = selectedBranch.trim(),
            currentBuildString = currentBuildText.trim(),
            currentVersionCode = BuildConfig.VERSION_CODE,
            batteryPercent = batteryPercent,
            freeStorageMb = freeStorageMb,
            optedInChannels = optedInChannels,
            rolloutBucketPercent = bucket
        )
    }

    val availabilityMatrix = remember(selectedDevice, selectedVariant, modularSnapshot, evalContext) {
        EligibilityEngine.evaluateMatrix(
            device = selectedDevice,
            variant = selectedVariant,
            releases = modularSnapshot.releases,
            ctx = evalContext,
            policy = modularSnapshot.policies
        )
    }

    if (showDevicePicker && activeDevices.isNotEmpty()) {
        DevicePickerDialog(
            devices = activeDevices,
            selectedDeviceId = selectedDevice?.deviceId.orEmpty(),
            onSelect = { id ->
                viewModel.selectDevice(id, context)
                onSelectVariant("")
            },
            onDismiss = { showDevicePicker = false }
        )
    }

    if (showChannelPrefs) {
        ChannelPreferencesDialog(
            configurableChannels = modularSnapshot.policies.configurableChannels,
            optedInChannels = optedInChannels,
            onToggleChannel = { key -> viewModel.toggleChannelOptIn(key, context) },
            onDismiss = { showChannelPrefs = false }
        )
    }

    activeNotesRelease?.let { rel ->
        ReleaseNotesDialog(
            title = "Release Notes",
            version = rel.version,
            subtitle = "Build ${rel.buildString.ifBlank { "#${rel.versionCode}" }} • ${rel.size.ifBlank { "Verified package" }} • ${rel.releaseDate}",
            changelog = rel.changelog,
            safetyNotice = "Package integrity is verified before installation. Keep your battery above ${rel.eligibilityRules.minBatteryPercent}% during updates.",
            onDismiss = { activeNotesRelease = null }
        )
    }

    if (showCurrentChangelog) {
        val rel = uiState.latestRelease
        val matrixBest = availabilityMatrix.firstOrNull { it.canDownloadNow }?.release
            ?: availabilityMatrix.firstOrNull { it.release != null }?.release
        ReleaseNotesDialog(
            title = "Latest Release Highlights",
            version = rel?.version ?: matrixBest?.version ?: "v${BuildConfig.VERSION_NAME}",
            subtitle = rel?.let { "Build ${it.versionCode} • ${it.releaseDate} • ${it.size}" }
                ?: matrixBest?.let { "Build ${it.versionCode} • ${it.releaseDate} • ${it.size}" }
                ?: "Currently installed build",
            changelog = rel?.changelog?.takeIf { it.isNotBlank() }
                ?: matrixBest?.changelog
                ?: "Your device is running the latest verified build with no pending notes.",
            safetyNotice = "Always keep important files backed up before switching to Early Access, Beta, or Canary builds.",
            onDismiss = { showCurrentChangelog = false }
        )
    }

    val startDownloadWithPermission: (UpdateRelease) -> Unit = { release ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.startReleaseDownload(context, release, useForegroundService = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Announcement banner
        val ann = uiState.announcement
        val annKey = ann?.let { "${it.title}|${it.date}|${it.message}" }.orEmpty()
        AnimatedVisibility(visible = ann != null && ann.message.isNotBlank() && annKey != dismissedAnnKey) {
            if (ann != null) {
                FrostedCard(accentBorder = g.warning) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            GlassPill("FLEET NOTICE • ${ann.date.ifBlank { "LIVE" }}", g.warning, g.warningSoft)
                            Text(ann.title, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                            Text(ann.message, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                        }
                        IconButton(
                            onClick = {
                                dismissedAnnKey = annKey
                                OtaStateStore.saveDismissedAnnouncementKey(context, annKey)
                            }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss announcement", tint = g.textMuted)
                        }
                    }
                }
            }
        }

        // Sync state recovery banner when fallback, offline, or error
        if (uiState.syncState == SyncState.FALLBACK || uiState.syncState == SyncState.OFFLINE || uiState.syncState == SyncState.ERROR) {
            val (bannerColor, bannerBg, headline) = when (uiState.syncState) {
                SyncState.FALLBACK -> Triple(g.warning, g.warningSoft, "Connected via GitHub API fallback")
                SyncState.OFFLINE -> Triple(g.textSecondary, g.cardElevated, "You appear offline — showing cached state")
                else -> Triple(g.danger, g.dangerSoft, "Sync failed with update server")
            }
            FrostedCard(accentBorder = bannerColor, padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = bannerColor, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(headline, style = MaterialTheme.typography.titleMedium, color = bannerColor)
                        Text(
                            uiState.lastError ?: "Source: ${uiState.diagnostics.sourceUsed} • ${OtaEngine.DEFAULT_REPO_FULL}",
                            style = MaterialTheme.typography.bodySmall,
                            color = g.textSecondary
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.checkForUpdates(context, preferApiFirst = true) },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Retry API")
                    }
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Diagnostics")
                    }
                }
            }
        }

        // Device & Firmware Overview
        FrostedCard(accentBorder = g.accent.copy(alpha = 0.7f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("DEVICE & FIRMWARE", style = MaterialTheme.typography.labelSmall, color = g.accent)
                    Text(
                        selectedDevice?.displayName
                            ?: "${deviceInfo.manufacturer.replaceFirstChar { it.uppercase() }} ${deviceInfo.model}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = g.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Build: ${deviceInfo.buildId}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                        color = g.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                PowerOsMainLogo(size = 46.dp)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selectedRegion.isNotBlank()) GlassPill("REGION $selectedRegion", g.accent, g.accentSoft)
                if (selectedSubRegion.isNotBlank()) GlassPill("SUB $selectedSubRegion", g.info, g.infoSoft)
                if (selectedBranch.isNotBlank()) GlassPill("BRANCH $selectedBranch", g.info, g.infoSoft)
                GlassPill("CHANNEL ${uiState.currentChannel.displayName.substringBefore(" /").uppercase()}", g.success, g.successSoft)
                if (modularSnapshot.isOfflineOrCached) {
                    GlassPill("OFFLINE / CACHED", g.warning, g.warningSoft)
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val syncTime = if (modularSnapshot.syncedAtMs > 0L) {
                    SimpleDateFormat("HH:mm", Locale.US).format(Date(modularSnapshot.syncedAtMs))
                } else if (uiState.lastCheckedMs > 0L) {
                    SimpleDateFormat("HH:mm", Locale.US).format(Date(uiState.lastCheckedMs))
                } else "Not synced"
                Text(
                    "Installed: v${BuildConfig.VERSION_NAME} • Synced: $syncTime",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary
                )
                Text(
                    "Battery $batteryPercent% • Patch ${deviceInfo.securityPatch}",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textMuted
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (activeDevices.size > 1) {
                    OutlinedButton(
                        onClick = { showDevicePicker = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("device_picker_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Switch Device", maxLines = 1)
                    }
                }
                if (modularSnapshot.isOfflineOrCached) {
                    OutlinedButton(
                        onClick = { viewModel.refreshModularCatalog(context, forceNetwork = true) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("catalog_retry_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Retry Sync", maxLines = 1)
                    }
                }
            }
        }

        // One-tap quick actions
        QuickActionsGrid(
            onCheckUpdates = { viewModel.checkForUpdates(context) },
            onViewChangelog = { showCurrentChangelog = true },
            onTrackQuery = onOpenSupport,
            onChannelPrefs = { showChannelPrefs = true }
        )

        // Query-driven dynamic Device / Variant / Region / Sub-Region / ROM / Branch selector
        DynamicQuerySelectorCard(
            devices = activeDevices,
            selectedDevice = selectedDevice,
            selectedVariant = selectedVariant,
            selectedRegion = selectedRegion,
            selectedSubRegion = selectedSubRegion,
            selectedRom = selectedRom,
            selectedBranch = selectedBranch,
            currentBuildText = currentBuildText,
            onPickDevice = { showDevicePicker = true },
            onSelectVariant = onSelectVariant,
            onRegionChanged = onRegionChanged,
            onSubRegionChanged = onSubRegionChanged,
            onRomChanged = onRomChanged,
            onBranchChanged = onBranchChanged,
            onBuildChanged = onBuildChanged
        )

        // Channel switcher (Stable / Beta / Canary)
        FrostedCard(padding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("RELEASE CHANNEL", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
                Text(
                    text = if (uiState.lastCheckedMs > 0L) {
                        "Checked ${SimpleDateFormat("HH:mm", Locale.US).format(Date(uiState.lastCheckedMs))}"
                    } else "Not checked yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textMuted
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ReleaseChannel.entries.forEach { ch ->
                    val selected = uiState.currentChannel == ch
                    val chipColor = when (ch) {
                        ReleaseChannel.STABLE -> g.success
                        ReleaseChannel.BETA -> g.warning
                        ReleaseChannel.CANARY -> g.danger
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.switchReleaseChannel(ch, context) },
                        label = { Text(ch.displayName.substringBefore(" /"), maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("channel_chip_${ch.tag}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = chipColor.copy(alpha = if (g.isDark) 0.25f else 0.16f),
                            selectedLabelColor = chipColor
                        )
                    )
                }
            }
        }

        // Plain-language Channel Status & Canary Application Gate
        UserChannelGateCard(
            channels = channelConfigs,
            canaryAppState = canaryAppState,
            onSubmitApplication = onSubmitCanaryApplication
        )

        // Hero OTA Status Card
        val latest = uiState.latestRelease
        when (uiState.updateStatus) {
            SystemUpdateStatus.CHECKING -> {
                FrostedCard(accentBorder = g.accent) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), color = g.accent, strokeWidth = 3.dp)
                        Column {
                            Text("Checking for updates…", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                            Text(
                                "Querying ${OtaEngine.DEFAULT_REPO_FULL} (${OtaEngine.DEFAULT_GITHUB_BRANCH})",
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textMuted
                            )
                        }
                    }
                }
            }

            SystemUpdateStatus.DOWNLOADING -> {
                FrostedCard(accentBorder = g.warning) {
                    Text(
                        "Downloading ${latest?.version.orEmpty()}",
                        style = MaterialTheme.typography.titleLarge,
                        color = g.textPrimary
                    )
                    LinearProgressIndicator(
                        progress = { (uiState.downloadProgress / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = g.warning,
                        trackColor = g.codeBg
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${uiState.downloadProgress}% • ${uiState.downloadSpeedText.ifBlank { "Connecting…" }}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                            color = g.warning
                        )
                        Text(
                            uiState.downloadEtaText.ifBlank { if (uiState.isDownloadResuming) "Resuming" else "" },
                            style = MaterialTheme.typography.bodySmall,
                            color = g.textMuted
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.cancelDownload() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Pause Download")
                    }
                }
            }

            SystemUpdateStatus.READY_TO_INSTALL -> {
                FrostedCard(accentBorder = g.success) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = g.success)
                        Text("Verified & Ready to Install", style = MaterialTheme.typography.titleLarge, color = g.success)
                    }
                    if (latest != null) {
                        Text(
                            "${latest.version} (Build ${latest.versionCode}) • ${latest.size.ifBlank { "Package verified" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = g.textPrimary
                        )
                    }
                    Button(
                        onClick = { viewModel.triggerDownloadOrInstall(context) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("install_update_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = g.success)
                    ) {
                        Text("Install Update", fontWeight = FontWeight.Bold)
                    }
                }
            }

            SystemUpdateStatus.UPDATE_AVAILABLE -> {
                FrostedCard(accentBorder = g.accent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassPill("UPDATE AVAILABLE", g.accent, g.accentSoft)
                        if (latest != null) {
                            GlassPill(latest.normalizedArea, g.info, g.infoSoft)
                        }
                    }
                    if (latest != null) {
                        Text(
                            text = latest.version,
                            style = MaterialTheme.typography.headlineMedium,
                            color = g.textPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Build ${latest.versionCode} • ${latest.size.ifBlank { "Size TBD" }} • ${latest.releaseDate.ifBlank { "Latest" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textSecondary
                            )
                        }
                        if (latest.regionTag.isNotBlank() || latest.branchTag.isNotBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (latest.regionTag.isNotBlank()) GlassPill(latest.regionTag, g.success, g.successSoft)
                                if (latest.branchTag.isNotBlank()) GlassPill(latest.branchTag, g.info, g.infoSoft)
                            }
                        }
                        if (latest.changelog.isNotBlank()) {
                            Surface(
                                color = g.codeBg,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("CHANGELOG HIGHLIGHTS", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
                                    Text(latest.changelog, style = MaterialTheme.typography.bodySmall, color = g.textPrimary)
                                }
                            }
                        }
                        if (latest.sha256.isNotBlank()) {
                            Text(
                                "SHA-256: ${latest.sha256.take(24)}…",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                                color = g.textMuted
                            )
                        }
                        Button(
                            onClick = { startDownloadWithPermission(latest) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("download_update_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = g.accent)
                        ) {
                            Text("Download & Verify Update", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (uiState.installableReleases.size > 1) {
                        OutlinedButton(
                            onClick = onOpenHistory,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Choose from ${uiState.installableReleases.size} Available Builds")
                        }
                    }
                }
            }

            SystemUpdateStatus.ERROR -> {
                FrostedCard(accentBorder = g.danger) {
                    Text("Unable to Check Updates", style = MaterialTheme.typography.titleLarge, color = g.danger)
                    Text(
                        uiState.lastError ?: "Check network connectivity and retry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textSecondary
                    )
                    Button(
                        onClick = { viewModel.checkForUpdates(context) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("check_updates_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = g.accent)
                    ) {
                        Text("Check Again", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            SystemUpdateStatus.UP_TO_DATE -> {
                FrostedCard(accentBorder = g.success.copy(alpha = 0.7f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = g.success, modifier = Modifier.size(26.dp))
                        Column {
                            Text("You are up to date", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                            Text(
                                "Running latest ${uiState.currentChannel.displayName} build (${BuildConfig.VERSION_NAME})",
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textMuted
                            )
                        }
                    }
                    Button(
                        onClick = { viewModel.checkForUpdates(context) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("check_updates_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = g.accent)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Check for Updates", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Deterministic Channel Availability Matrix across configured dynamic tracks
        if (isLoadingCatalog && availabilityMatrix.all { it.release == null }) {
            CatalogLoadingSkeleton()
        } else {
            ChannelAvailabilityMatrixCard(
                evaluations = availabilityMatrix,
                onOptInClicked = { showChannelPrefs = true },
                onViewNotes = { rel -> activeNotesRelease = rel }
            )
        }

        // Safety Notice Card
        FrostedCard(padding = 14.dp) {
            Text("UPDATE SAFETY CHECKLIST", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            Text(
                "• Keep battery above 35% or connected to power before installing.\n" +
                    "• Packages are header- and SHA-256-verified before handoff to Android PackageInstaller.\n" +
                    "• Back up critical data when switching between Stable, Early Access, Beta, and Canary tracks.",
                style = MaterialTheme.typography.bodySmall,
                color = g.textSecondary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserHistoryTab(
    uiState: AppEngineState,
    viewModel: MainViewModel,
    onSelectAndOpen: (UpdateRelease) -> Unit
) {
    val g = LocalUserGlass.current
    val context = LocalContext.current
    var areaFilter by remember { mutableStateOf("ALL") }
    var channelFilter by remember { mutableStateOf("ALL") }

    val channelOptions = remember(uiState.allReleases) {
        buildList {
            add("ALL" to "All")
            val seen = mutableSetOf<String>()
            uiState.allReleases.forEach { rel ->
                val key = rel.channel.trim().lowercase(Locale.US)
                if (key.isNotBlank() && seen.add(key)) {
                    add(key to key.replace('_', ' ').replaceFirstChar { it.uppercase() })
                }
            }
            if (seen.isEmpty()) {
                add("stable" to "Stable")
                add("beta" to "Beta")
                add("canary" to "Canary")
            }
        }
    }

    val filtered = remember(uiState.allReleases, areaFilter, channelFilter) {
        uiState.allReleases.filter { rel ->
            val areaOk = areaFilter == "ALL" || rel.normalizedArea == areaFilter
            val chOk = channelFilter == "ALL" || rel.channel.equals(channelFilter, ignoreCase = true)
            areaOk && chOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FrostedCard(padding = 14.dp) {
            Text("RELEASE AREA", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("ALL" to "All", "PRIMARY" to "Core", "REGIONAL" to "Regional", "HOTFIX" to "Hotfix").forEach { (key, label) ->
                    FilterChip(
                        selected = areaFilter == key,
                        onClick = { areaFilter = key },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = g.accentSoft,
                            selectedLabelColor = g.accent
                        )
                    )
                }
            }
            Text("CHANNEL", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                channelOptions.forEach { (key, label) ->
                    FilterChip(
                        selected = channelFilter == key,
                        onClick = { channelFilter = key },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = g.infoSoft,
                            selectedLabelColor = g.info
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            FrostedCard {
                Text("No matching releases", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                Text(
                    "Pull down or tap refresh to fetch the latest manifest from ${OtaEngine.DEFAULT_REPO_FULL}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textMuted
                )
                OutlinedButton(
                    onClick = { viewModel.checkForUpdates(context) },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Refresh Manifest")
                }
            }
        } else {
            filtered.forEach { rel ->
                val installable = rel.versionCode > uiState.versionCode && !rel.freeze && !rel.isArchived
                val chColor = when (rel.channel.lowercase()) {
                    "stable" -> g.success
                    "canary" -> g.danger
                    else -> g.warning
                }
                val chBg = when (rel.channel.lowercase()) {
                    "stable" -> g.successSoft
                    "canary" -> g.dangerSoft
                    else -> g.warningSoft
                }
                FrostedCard(accentBorder = if (installable) g.accent.copy(alpha = 0.65f) else null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlassPill(rel.channel.uppercase(), chColor, chBg)
                            GlassPill(rel.normalizedArea, g.info, g.infoSoft)
                            if (rel.freeze) GlassPill("FROZEN", g.danger, g.dangerSoft)
                            if (rel.isArchived) GlassPill("ARCHIVED", g.textMuted, g.cardElevated)
                        }
                        Text(
                            "#${rel.versionCode}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                            color = g.textMuted
                        )
                    }
                    Text(rel.version, style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                    Text(
                        "${rel.releaseDate.ifBlank { "Undated" }} • ${rel.size.ifBlank { "Package" }}" +
                            (if (rel.regionTag.isNotBlank()) " • ${rel.regionTag}" else "") +
                            (if (rel.branchTag.isNotBlank()) " (${rel.branchTag})" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textSecondary
                    )
                    if (rel.changelog.isNotBlank()) {
                        Text(rel.changelog, style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (installable) {
                            Button(
                                onClick = { onSelectAndOpen(rel) },
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = g.accent)
                            ) {
                                Text("Select Build")
                            }
                        }
                        if (rel.sha256.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("SHA-256", rel.sha256))
                                    Toast.makeText(context, "SHA-256 copied", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.height(48.dp),
                                border = BorderStroke(1.dp, g.borderHighlight)
                            ) {
                                Text("Copy SHA-256")
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}
