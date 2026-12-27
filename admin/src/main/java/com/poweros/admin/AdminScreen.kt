package com.poweros.admin

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.poweros.admin.architecture.AdminEnterpriseEngines
import com.poweros.admin.architecture.AdminOfflineEngines
import com.poweros.admin.architecture.AdminRepoSeedLoader
import com.poweros.admin.architecture.ApplicationStatus
import com.poweros.admin.architecture.ApprovalGateRecord
import com.poweros.admin.architecture.AuditLogEntry
import com.poweros.admin.architecture.CanaryApplication
import com.poweros.admin.architecture.CanaryApplicationsDocument
import com.poweros.admin.architecture.ChannelControlConfig
import com.poweros.admin.architecture.ChannelLifecycleState
import com.poweros.admin.architecture.ChannelStatesDocument
import com.poweros.admin.architecture.DeviceProfile
import com.poweros.admin.architecture.EnterpriseRole
import com.poweros.admin.architecture.GovernanceDocument
import com.poweros.admin.architecture.OrgWorkspace
import com.poweros.admin.architecture.QueryItemV2
import com.poweros.admin.architecture.QueryStatusV2
import com.poweros.admin.architecture.ReleaseTrain
import com.poweros.admin.architecture.RolloutPolicyRules
import com.poweros.admin.architecture.WorkspacesDocument
import com.poweros.admin.ui.AdminAmbientBackground
import com.poweros.admin.ui.AdminAnnounceTab
import com.poweros.admin.ui.AdminChannelOpsPanel
import com.poweros.admin.ui.AdminDevToolsTab
import com.poweros.admin.ui.AdminDevicesTab
import com.poweros.admin.ui.AdminEnterpriseOpsPanel
import com.poweros.admin.ui.AdminPoliciesTab
import com.poweros.admin.ui.AdminQueriesTab
import com.poweros.admin.ui.AdminReleaseStudioTab
import com.poweros.admin.ui.AdminReleasesTab
import com.poweros.admin.ui.DeveloperPortalBadge
import com.poweros.admin.ui.LocalAdminGlass
import com.poweros.admin.ui.StatusPill
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AdminDestination(val label: String) {
    STUDIO("Studio"),
    DEVICES("Devices"),
    POLICIES("Policies"),
    QUERIES("Queries"),
    DEV("Dev Ops")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    publisher: ReleasePublisher = remember { ReleasePublisher() },
    isDarkTheme: Boolean = true,
    onToggleTheme: () -> Unit = {}
) {
    val g = LocalAdminGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("poweros_admin_prefs", Context.MODE_PRIVATE) }
    val gson = remember { Gson() }

    val initialRepo = remember {
        val saved = prefs.getString("key_github_repo", ReleasePublisher.DEFAULT_REPO).orEmpty()
        if (saved.isBlank() || ReleasePublisher.isLegacyRepo(saved)) {
            prefs.edit().putString("key_github_repo", ReleasePublisher.DEFAULT_REPO).apply()
            ReleasePublisher.DEFAULT_REPO
        } else saved
    }
    var repo by remember { mutableStateOf(initialRepo) }
    var branch by remember { mutableStateOf(prefs.getString("key_github_branch", ReleasePublisher.DEFAULT_BRANCH).orEmpty().ifBlank { ReleasePublisher.DEFAULT_BRANCH }) }
    var manifestPath by remember { mutableStateOf(prefs.getString("key_manifest_path", ReleasePublisher.UPDATER_JSON_PATH).orEmpty().ifBlank { ReleasePublisher.UPDATER_JSON_PATH }) }
    var githubToken by remember { mutableStateOf(prefs.getString("key_github_token", "").orEmpty()) }
    var activeRole by remember {
        val saved = prefs.getString("key_team_role", TeamRole.RELEASE_LEAD.name)
        mutableStateOf(TeamRole.entries.firstOrNull { it.name == saved } ?: TeamRole.RELEASE_LEAD)
    }
    var roleMenuExpanded by remember { mutableStateOf(false) }
    var showAnnounceOverlay by remember { mutableStateOf(false) }
    var showReleasesOverlay by remember { mutableStateOf(false) }

    // 100% dynamic persisted registry, policies & queries (zero hardcoded devices or regions)
    var devices by remember {
        val raw = prefs.getString("key_devices_v3_json", "").orEmpty()
        val parsed = runCatching {
            if (raw.isNotBlank()) gson.fromJson<List<DeviceProfile>>(raw, object : TypeToken<List<DeviceProfile>>() {}.type) else null
        }.getOrNull()
        mutableStateOf(parsed ?: AdminRepoSeedLoader.loadDevices(context))
    }
    var policy by remember {
        val raw = prefs.getString("key_policies_v3_json", "").orEmpty()
        val parsed = runCatching {
            if (raw.isNotBlank()) gson.fromJson(raw, RolloutPolicyRules::class.java) else null
        }.getOrNull()
        mutableStateOf(parsed ?: AdminRepoSeedLoader.loadPolicies(context))
    }
    val modularReleases = remember(devices) { AdminRepoSeedLoader.loadReleases(context, devices) }

    var queriesV2 by remember {
        val raw = prefs.getString("key_queries_v3_json", "").orEmpty()
        val parsed = runCatching {
            if (raw.isNotBlank()) gson.fromJson<List<QueryItemV2>>(raw, object : TypeToken<List<QueryItemV2>>() {}.type) else null
        }.getOrNull()
        mutableStateOf(parsed ?: AdminRepoSeedLoader.loadQueries(context))
    }
    var auditTrail by remember { mutableStateOf<List<AuditLogEntry>>(emptyList()) }

    // v4.0 Enterprise persisted state (channel lifecycle, Canary apps, workspaces, roles, trains, approval gates)
    var channelConfigs by remember {
        val raw = prefs.getString("key_channel_states_v4_json", "").orEmpty()
        val parsed = runCatching {
            if (raw.isNotBlank()) gson.fromJson<List<ChannelControlConfig>>(raw, object : TypeToken<List<ChannelControlConfig>>() {}.type) else null
        }.getOrNull()
        mutableStateOf(parsed?.takeIf { it.isNotEmpty() } ?: ChannelStatesDocument.defaultChannels())
    }
    var canaryApps by remember {
        val raw = prefs.getString("key_canary_apps_v4_json", "").orEmpty()
        val parsed = runCatching {
            if (raw.isNotBlank()) gson.fromJson<List<CanaryApplication>>(raw, object : TypeToken<List<CanaryApplication>>() {}.type) else null
        }.getOrNull()
        mutableStateOf(parsed ?: emptyList())
    }
    var selectedCohortAppIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var workspaces by remember {
        val raw = prefs.getString("key_workspaces_v4_json", "").orEmpty()
        val parsed = runCatching {
            if (raw.isNotBlank()) gson.fromJson<List<OrgWorkspace>>(raw, object : TypeToken<List<OrgWorkspace>>() {}.type) else null
        }.getOrNull()
        mutableStateOf(parsed?.takeIf { it.isNotEmpty() } ?: listOf(OrgWorkspace()))
    }
    var activeWorkspaceId by remember {
        mutableStateOf(prefs.getString("key_active_workspace_v4", "default").orEmpty().ifBlank { "default" })
    }
    var activeEnterpriseRole by remember {
        val saved = prefs.getString("key_enterprise_role_v4", EnterpriseRole.HEAD_OF_RELEASE.name)
        mutableStateOf(EnterpriseRole.entries.firstOrNull { it.name == saved } ?: EnterpriseRole.HEAD_OF_RELEASE)
    }
    var releaseTrains by remember {
        val raw = prefs.getString("key_release_trains_v4_json", "").orEmpty()
        val parsed = runCatching {
            if (raw.isNotBlank()) gson.fromJson<List<ReleaseTrain>>(raw, object : TypeToken<List<ReleaseTrain>>() {}.type) else null
        }.getOrNull()
        mutableStateOf(parsed ?: emptyList())
    }
    var approvalGates by remember {
        val raw = prefs.getString("key_approval_gates_v4_json", "").orEmpty()
        val parsed = runCatching {
            if (raw.isNotBlank()) gson.fromJson<List<ApprovalGateRecord>>(raw, object : TypeToken<List<ApprovalGateRecord>>() {}.type) else null
        }.getOrNull()
        mutableStateOf(parsed ?: emptyList())
    }

    fun persistChannels(updated: List<ChannelControlConfig>) {
        channelConfigs = updated
        runCatching { prefs.edit().putString("key_channel_states_v4_json", gson.toJson(updated)).apply() }
    }

    fun persistCanaryApps(updated: List<CanaryApplication>) {
        canaryApps = updated
        runCatching { prefs.edit().putString("key_canary_apps_v4_json", gson.toJson(updated)).apply() }
    }

    fun persistWorkspaces(updated: List<OrgWorkspace>) {
        workspaces = updated
        runCatching { prefs.edit().putString("key_workspaces_v4_json", gson.toJson(updated)).apply() }
    }

    fun persistTrains(updated: List<ReleaseTrain>) {
        releaseTrains = updated
        runCatching { prefs.edit().putString("key_release_trains_v4_json", gson.toJson(updated)).apply() }
    }

    fun persistGates(updated: List<ApprovalGateRecord>) {
        approvalGates = updated
        runCatching { prefs.edit().putString("key_approval_gates_v4_json", gson.toJson(updated)).apply() }
    }

    fun logAudit(action: String, target: String, detail: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        auditTrail = listOf(AuditLogEntry(ts, activeEnterpriseRole.shortLabel, action, target, detail)) + auditTrail
    }

    fun broadcastChannelState(cfg: ChannelControlConfig) {
        runCatching {
            val intent = Intent("com.example.updater.ACTION_CHANNEL_STATE").apply {
                setPackage("com.example")
                putExtra("extra_channel_id", cfg.channelId)
                putExtra("extra_display_name", cfg.displayName)
                putExtra("extra_lifecycle_state", cfg.lifecycleState)
                putExtra("extra_stop_enrollments", cfg.stopNewEnrollments)
                putExtra("extra_pause_downloads", cfg.pauseNewDownloads)
                putExtra("extra_archive_retired", cfg.archiveRetired)
                putExtra("extra_require_gate", cfg.requireApplicationGate)
                putExtra("extra_shutdown_notice", cfg.shutdownNotice)
            }
            context.sendBroadcast(intent)
        }
    }

    fun broadcastCanaryDecision(app: CanaryApplication) {
        runCatching {
            val intent = Intent("com.example.updater.ACTION_CANARY_APP_UPDATE").apply {
                setPackage("com.example")
                putExtra("extra_app_id", app.applicationId)
                putExtra("extra_status", app.status)
                putExtra("extra_cohort_id", app.cohortId)
                putExtra("extra_release_id", app.linkedReleaseId)
                putExtra("extra_review_note", app.reviewNote)
            }
            context.sendBroadcast(intent)
        }
    }

    fun persistDevices(updated: List<DeviceProfile>) {
        devices = updated
        runCatching { prefs.edit().putString("key_devices_v3_json", gson.toJson(updated)).apply() }
    }

    fun persistPolicy(updated: RolloutPolicyRules) {
        policy = updated
        runCatching { prefs.edit().putString("key_policies_v3_json", gson.toJson(updated)).apply() }
    }

    fun persistQueries(updated: List<QueryItemV2>) {
        queriesV2 = updated
        runCatching { prefs.edit().putString("key_queries_v3_json", gson.toJson(updated)).apply() }
    }

    val latestQueries by rememberUpdatedState(queriesV2)
    val latestReleases by rememberUpdatedState(modularReleases)
    val latestCanaryApps by rememberUpdatedState(canaryApps)
    val latestWorkspaceId by rememberUpdatedState(activeWorkspaceId)

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    "com.poweros.admin.ACTION_SUPPORT_QUERY" -> {
                        val id = intent.getStringExtra("extra_id").orEmpty().trim().take(64)
                        val title = AdminEnterpriseEngines.scrubPii(intent.getStringExtra("extra_title").orEmpty().trim().take(200))
                        if (id.isBlank() || title.isBlank()) return
                        val region = intent.getStringExtra("extra_region").orEmpty().trim().take(64)
                        val subRegion = intent.getStringExtra("extra_sub_region").orEmpty().trim().take(64)
                        val incoming = QueryItemV2(
                            queryId = id,
                            title = title,
                            details = AdminEnterpriseEngines.scrubPii(intent.getStringExtra("extra_details").orEmpty().trim().take(2000)),
                            deviceId = intent.getStringExtra("extra_device_id").orEmpty().trim().take(120),
                            variantId = intent.getStringExtra("extra_variant_id").orEmpty().trim().take(120),
                            regionPath = listOf(region, subRegion).filter { it.isNotBlank() },
                            regionTag = region,
                            subRegionTag = subRegion,
                            regionalRom = intent.getStringExtra("extra_regional_rom").orEmpty().trim().take(120),
                            branchTag = intent.getStringExtra("extra_branch").orEmpty().trim().take(120),
                            buildString = intent.getStringExtra("extra_device_build").orEmpty().trim().take(120),
                            channel = intent.getStringExtra("extra_channel").orEmpty().trim().take(64),
                            status = QueryStatusV2.NEW.key,
                            createdAt = intent.getStringExtra("extra_date").orEmpty().trim().take(64)
                        )
                        val tri = AdminOfflineEngines.triageQuery(incoming, latestReleases)
                        persistQueries(
                            listOf(
                                incoming.copy(
                                    severity = tri.predictedSeverity,
                                    assignedTeam = tri.suggestedTeam,
                                    tags = tri.suggestedTags,
                                    linkedReleaseId = tri.matchedReleaseId
                                )
                            ) + latestQueries.filterNot { it.queryId == id }
                        )
                    }
                    "com.poweros.admin.ACTION_CANARY_APPLICATION" -> {
                        val appId = intent.getStringExtra("extra_app_id").orEmpty().trim().take(64)
                        if (appId.isBlank()) return
                        val notes = AdminEnterpriseEngines.scrubPii(intent.getStringExtra("extra_notes").orEmpty().trim().take(1000))
                        val app = CanaryApplication(
                            applicationId = appId,
                            workspaceId = latestWorkspaceId,
                            applicantHandle = AdminEnterpriseEngines.scrubPii(intent.getStringExtra("extra_handle").orEmpty().trim().take(64)),
                            deviceId = intent.getStringExtra("extra_device_id").orEmpty().trim().take(120),
                            variantId = intent.getStringExtra("extra_variant_id").orEmpty().trim().take(120),
                            branchTag = intent.getStringExtra("extra_branch").orEmpty().trim().take(120),
                            buildString = intent.getStringExtra("extra_build").orEmpty().trim().take(120),
                            answers = if (notes.isNotBlank()) mapOf("Submission" to notes) else emptyMap(),
                            agreementAccepted = intent.getBooleanExtra("extra_agreement", false),
                            status = ApplicationStatus.PENDING.key,
                            createdAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
                        )
                        persistCanaryApps(listOf(app) + latestCanaryApps.filterNot { it.applicationId == appId })
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction("com.poweros.admin.ACTION_SUPPORT_QUERY")
            addAction("com.poweros.admin.ACTION_CANARY_APPLICATION")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    var activeTab by remember { mutableStateOf(AdminDestination.STUDIO) }
    var manifest by remember { mutableStateOf(UpdaterManifest()) }
    var rawJson by remember { mutableStateOf(publisher.generateCleanSampleManifest(repo)) }
    var isLoadingManifest by remember { mutableStateOf(false) }
    var manifestError by remember { mutableStateOf<String?>(null) }
    var syncStatusLabel by remember { mutableStateOf("CHECKING") }

    fun loadManifest() {
        scope.launch {
            isLoadingManifest = true
            syncStatusLabel = "CHECKING"
            manifestError = null
            when (val res = publisher.fetchManifest(repo, githubToken.ifBlank { null }, branch, manifestPath)) {
                is ApiOpResult.Success -> {
                    manifest = res.data.first
                    rawJson = res.data.second
                    syncStatusLabel = "SYNCED"
                }
                is ApiOpResult.Error -> {
                    manifestError = res.message
                    syncStatusLabel = if (res.httpCode == 0) "OFFLINE" else "ERROR"
                }
            }
            isLoadingManifest = false
        }
    }

    LaunchedEffect(repo, branch, manifestPath) { loadManifest() }

    BackHandler(enabled = showAnnounceOverlay || showReleasesOverlay) {
        showAnnounceOverlay = false
        showReleasesOverlay = false
    }

    AdminAmbientBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DeveloperPortalBadge(size = 36.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = when {
                                        showAnnounceOverlay -> "Fleet Announcements"
                                        showReleasesOverlay -> "Published Releases"
                                        else -> "PowerOS Dev Mode"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = g.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$repo • $branch",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = g.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { showReleasesOverlay = !showReleasesOverlay; showAnnounceOverlay = false }) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Published Releases", tint = if (showReleasesOverlay) g.teal else g.primary)
                        }
                        IconButton(onClick = { showAnnounceOverlay = !showAnnounceOverlay; showReleasesOverlay = false }) {
                            Icon(Icons.Default.Notifications, contentDescription = "Fleet Announcements", tint = if (showAnnounceOverlay) g.teal else g.primary)
                        }
                        IconButton(onClick = onToggleTheme, modifier = Modifier.testTag("admin_theme_toggle_button")) {
                            Text(if (isDarkTheme) "☀" else "☾", style = MaterialTheme.typography.titleMedium, color = g.primary)
                        }
                        IconButton(onClick = { loadManifest() }, enabled = !isLoadingManifest) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Manifest", tint = g.primary)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = g.barSurface)
                )
            },
            bottomBar = {
                if (!showAnnounceOverlay && !showReleasesOverlay) {
                    NavigationBar(containerColor = g.barSurface, windowInsets = WindowInsets.navigationBars) {
                        AdminDestination.entries.forEach { dest ->
                            val icon = when (dest) {
                                AdminDestination.STUDIO -> Icons.AutoMirrored.Filled.Send
                                AdminDestination.DEVICES -> Icons.Default.Phone
                                AdminDestination.POLICIES -> Icons.Default.Lock
                                AdminDestination.QUERIES -> Icons.Default.Info
                                AdminDestination.DEV -> Icons.Default.Build
                            }
                            NavigationBarItem(
                                selected = activeTab == dest,
                                onClick = { activeTab = dest },
                                icon = { Icon(icon, contentDescription = dest.label) },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                modifier = Modifier.testTag("admin_nav_${dest.name.lowercase()}"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = g.primary,
                                    selectedTextColor = g.primary,
                                    indicatorColor = g.primarySoft,
                                    unselectedIconColor = g.textMuted,
                                    unselectedTextColor = g.textMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("TEAM:", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
                        Box {
                            TextButton(onClick = { roleMenuExpanded = true }) {
                                Text(activeRole.label, color = g.primary)
                            }
                            DropdownMenu(expanded = roleMenuExpanded, onDismissRequest = { roleMenuExpanded = false }) {
                                TeamRole.entries.forEach { role ->
                                    DropdownMenuItem(text = { Text(role.label) }, onClick = {
                                        activeRole = role
                                        roleMenuExpanded = false
                                        prefs.edit().putString("key_team_role", role.name).apply()
                                    })
                                }
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        val (pf, pb) = when (syncStatusLabel) {
                            "SYNCED" -> g.success to g.successSoft
                            "CHECKING" -> g.primary to g.primarySoft
                            else -> g.warning to g.warningSoft
                        }
                        StatusPill(syncStatusLabel, pf, pb)
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when {
                            showAnnounceOverlay -> AdminAnnounceTab(
                                publisher = publisher,
                                repo = repo,
                                branch = branch,
                                manifestPath = manifestPath,
                                token = githubToken,
                                currentAnnouncement = manifest.announcement,
                                onManifestUpdated = { updated -> manifest = updated }
                            )
                            showReleasesOverlay -> AdminReleasesTab(
                                publisher = publisher,
                                repo = repo,
                                branch = branch,
                                manifestPath = manifestPath,
                                token = githubToken,
                                manifest = manifest,
                                isLoading = isLoadingManifest,
                                errorMessage = manifestError,
                                onRefresh = { loadManifest() },
                                onManifestUpdated = { updated -> manifest = updated }
                            )
                            else -> when (activeTab) {
                                AdminDestination.STUDIO -> AdminReleaseStudioTab(
                                    publisher = publisher,
                                    repo = repo,
                                    branch = branch,
                                    manifestPath = manifestPath,
                                    token = githubToken,
                                    devices = devices.filter { !it.isArchived },
                                    queriesV2 = queriesV2,
                                    policy = policy,
                                    activeRole = activeRole,
                                    auditTrail = auditTrail,
                                    onAuditEvent = { entry -> auditTrail = listOf(entry) + auditTrail },
                                    onPublished = { success ->
                                        if (success.updatedManifestJson.isNotBlank()) rawJson = success.updatedManifestJson
                                        loadManifest()
                                    },
                                    channelOpsSlot = {
                                        AdminChannelOpsPanel(
                                            channelConfigs = channelConfigs,
                                            applications = canaryApps,
                                            queries = queriesV2,
                                            selectedCohortAppIds = selectedCohortAppIds,
                                            activeEnterpriseRole = activeEnterpriseRole,
                                            onUpdateChannel = { updated ->
                                                persistChannels(channelConfigs.map { if (it.channelId == updated.channelId) updated else it })
                                                logAudit("CHANNEL_STATE", updated.channelId, "${updated.lifecycleState} (gate=${updated.requireApplicationGate})")
                                            },
                                            onUpdateApplication = { updatedApp ->
                                                persistCanaryApps(canaryApps.map { if (it.applicationId == updatedApp.applicationId) updatedApp else it })
                                                broadcastCanaryDecision(updatedApp)
                                                logAudit("CANARY_APP", updatedApp.applicationId, updatedApp.status)
                                            },
                                            onToggleSelectCohortApp = { appId ->
                                                selectedCohortAppIds = if (appId in selectedCohortAppIds) selectedCohortAppIds - appId else selectedCohortAppIds + appId
                                            },
                                            onBindCohortToRelease = { appIds ->
                                                val bound = canaryApps.map {
                                                    if (it.applicationId in appIds) it.copy(linkedReleaseId = "canary-cohort-bound") else it
                                                }
                                                persistCanaryApps(bound)
                                                bound.filter { it.applicationId in appIds }.forEach { broadcastCanaryDecision(it) }
                                                logAudit("COHORT_BIND", "canary", "Bound ${appIds.size} approved applicants")
                                            },
                                            onBroadcastChannelState = { cfg -> broadcastChannelState(cfg) }
                                        )
                                    }
                                )
                                AdminDestination.DEVICES -> AdminDevicesTab(
                                    devices = devices,
                                    configurableChannels = policy.configurableChannels,
                                    onSaveDevice = { dev ->
                                        persistDevices(devices.filterNot { it.deviceId == dev.deviceId } + dev)
                                        logAudit("DEVICE_SAVE", "devices/${dev.brand}/${dev.modelSlug}.json", "Saved ${dev.displayName}")
                                    },
                                    onToggleArchive = { id ->
                                        persistDevices(devices.map { if (it.deviceId == id) it.copy(isArchived = !it.isArchived) else it })
                                    }
                                )
                                AdminDestination.POLICIES -> AdminPoliciesTab(
                                    policy = policy,
                                    onSavePolicy = { updated ->
                                        persistPolicy(updated)
                                        logAudit("POLICY_SAVE", "policies/rollout-rules.json", "${updated.scopedPolicies.size} scoped rules")
                                    }
                                )
                                AdminDestination.QUERIES -> AdminQueriesTab(
                                    queries = queriesV2,
                                    devices = devices,
                                    releases = modularReleases,
                                    policy = policy,
                                    activeRole = activeRole,
                                    onAddQuery = { q -> persistQueries(listOf(q) + queriesV2) },
                                    onUpdateQuery = { u -> persistQueries(queriesV2.map { if (it.queryId == u.queryId) u else it }) }
                                )
                                AdminDestination.DEV -> AdminDevToolsTab(
                                    publisher = publisher,
                                    repo = repo,
                                    branch = branch,
                                    manifestPath = manifestPath,
                                    token = githubToken,
                                    rawManifestJson = rawJson,
                                    manifest = manifest,
                                    syncStatusLabel = syncStatusLabel,
                                    onConfigSaved = { newRepo, newBranch, newPath, newToken ->
                                        repo = newRepo
                                        branch = newBranch
                                        manifestPath = newPath
                                        githubToken = newToken
                                        prefs.edit()
                                            .putString("key_github_repo", newRepo)
                                            .putString("key_github_branch", newBranch)
                                            .putString("key_manifest_path", newPath)
                                            .putString("key_github_token", newToken)
                                            .apply()
                                    },
                                    onManifestUpdated = { updated, newRaw ->
                                        manifest = updated
                                        rawJson = newRaw
                                    },
                                    enterpriseOpsSlot = {
                                        AdminEnterpriseOpsPanel(
                                            workspaces = workspaces,
                                            activeWorkspaceId = activeWorkspaceId,
                                            activeEnterpriseRole = activeEnterpriseRole,
                                            channelConfigs = channelConfigs,
                                            releaseTrains = releaseTrains,
                                            approvalGates = approvalGates,
                                            onSelectWorkspace = { ws ->
                                                activeWorkspaceId = ws.workspaceId
                                                repo = ws.repoFull
                                                branch = ws.branch
                                                prefs.edit().putString("key_active_workspace_v4", ws.workspaceId).apply()
                                                logAudit("WORKSPACE_SWITCH", ws.workspaceId, ws.repoFull)
                                            },
                                            onCreateWorkspace = { ws ->
                                                persistWorkspaces(workspaces.filterNot { it.workspaceId == ws.workspaceId } + ws)
                                                logAudit("WORKSPACE_CREATE", ws.workspaceId, ws.displayName)
                                            },
                                            onSelectEnterpriseRole = { r ->
                                                activeEnterpriseRole = r
                                                prefs.edit().putString("key_enterprise_role_v4", r.name).apply()
                                            },
                                            onAddTrain = { tr ->
                                                persistTrains(releaseTrains + tr)
                                                logAudit("TRAIN_ADD", tr.trainId, tr.name)
                                            },
                                            onSaveGate = { gate ->
                                                persistGates(approvalGates.filterNot { it.releaseId == gate.releaseId } + gate)
                                                logAudit("GATE_UPDATE", gate.releaseId, gate.finalDecision)
                                            },
                                            onEmergencyStopTheLine = {
                                                val halted = channelConfigs.map { cfg ->
                                                    if (cfg.channelId.equals("beta", true) || cfg.channelId.equals("canary", true)) {
                                                        val c = cfg.copy(
                                                            lifecycleState = ChannelLifecycleState.PAUSE.key,
                                                            pauseNewDownloads = true,
                                                            stopNewEnrollments = true,
                                                            shutdownNotice = "Temporarily paused by Stop-the-Line safety hold."
                                                        )
                                                        broadcastChannelState(c)
                                                        c
                                                    } else cfg
                                                }
                                                persistChannels(halted)
                                                logAudit("STOP_THE_LINE", "beta,canary", "Emergency safety pause activated")
                                            },
                                            onBuildExportPayload = { fileName ->
                                                val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
                                                when (fileName) {
                                                    "channel-states.json" -> gson.toJson(ChannelStatesDocument(updatedAt = now, workspaceId = activeWorkspaceId, channels = channelConfigs))
                                                    "canary-applications.json" -> gson.toJson(CanaryApplicationsDocument(updatedAt = now, workspaceId = activeWorkspaceId, applications = canaryApps))
                                                    "workspaces.json" -> gson.toJson(WorkspacesDocument(updatedAt = now, workspaces = workspaces))
                                                    else -> gson.toJson(GovernanceDocument(updatedAt = now, workspaceId = activeWorkspaceId, releaseTrains = releaseTrains, approvalGates = approvalGates))
                                                }
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
