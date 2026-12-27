package com.poweros.admin.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.gson.GsonBuilder
import com.poweros.admin.PublishResult
import com.poweros.admin.ReleasePublisher
import com.poweros.admin.TeamRole
import com.poweros.admin.architecture.AdminOfflineEngines
import com.poweros.admin.architecture.AuditLogEntry
import com.poweros.admin.architecture.ChecksumsInfo
import com.poweros.admin.architecture.DeviceProfile
import com.poweros.admin.architecture.EligibilityRules
import com.poweros.admin.architecture.ModularReleasePayload
import com.poweros.admin.architecture.OtaChannelV2
import com.poweros.admin.architecture.QueryItemV2
import com.poweros.admin.architecture.ReleaseTypeV2
import com.poweros.admin.architecture.RolloutPolicyRules
import com.poweros.admin.architecture.RolloutStageInfo
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminReleaseStudioTab(
    publisher: ReleasePublisher,
    repo: String,
    branch: String,
    manifestPath: String,
    token: String,
    devices: List<DeviceProfile>,
    queriesV2: List<QueryItemV2>,
    policy: RolloutPolicyRules,
    activeRole: TeamRole,
    auditTrail: List<AuditLogEntry>,
    onAuditEvent: (AuditLogEntry) -> Unit,
    onPublished: (PublishResult.Success) -> Unit,
    channelOpsSlot: (@Composable () -> Unit)? = null
) {
    val g = LocalAdminGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gson = remember { GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create() }
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    var selectedDeviceId by remember(devices) { mutableStateOf(devices.firstOrNull()?.deviceId.orEmpty()) }
    var selectedVariantId by remember { mutableStateOf("") }
    var channelKey by remember(policy.configurableChannels) {
        mutableStateOf(policy.configurableChannels.firstOrNull()?.channelId.orEmpty())
    }
    var selectedType by remember { mutableStateOf(ReleaseTypeV2.FULL) }

    var version by remember { mutableStateOf("") }
    var versionCodeText by remember { mutableStateOf("") }
    var minFromVersion by remember { mutableStateOf("") }
    var minFromCodeText by remember { mutableStateOf("0") }
    var sizeText by remember { mutableStateOf("") }
    var sha256 by remember { mutableStateOf("") }
    var changelog by remember { mutableStateOf("") }

    var rolloutMode by remember { mutableStateOf("staged") }
    var wavePercent by remember { mutableFloatStateOf(25f) }
    var soakHoursText by remember { mutableStateOf("24") }
    var rolloutStatus by remember { mutableStateOf("active") }
    var pauseReason by remember { mutableStateOf("") }
    var allowedRegionsCsv by remember { mutableStateOf("") }
    var blockedRegionsCsv by remember { mutableStateOf("") }
    var regionalRomTag by remember { mutableStateOf("") }
    var allowedBranchesCsv by remember { mutableStateOf("") }
    var isAuthorizedRollback by remember { mutableStateOf(false) }

    var owner by remember(activeRole) { mutableStateOf(activeRole.label) }
    var approver by remember { mutableStateOf("") }
    var simulatedFailRatio by remember { mutableFloatStateOf(0.0f) }
    var showDiffDialog by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }
    var publishNotice by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val activeDevice = devices.firstOrNull { it.deviceId == selectedDeviceId }
    val brand = activeDevice?.brand.orEmpty()
    val modelSlug = activeDevice?.modelSlug.orEmpty()
    val cleanVersion = version.trim()
    val downloadUrl = if (cleanVersion.isNotBlank() && modelSlug.isNotBlank()) {
        "${ReleasePublisher.releasesDownloadBase(repo)}v$cleanVersion/${modelSlug}_$cleanVersion.zip"
    } else ""

    val draftPayload = remember(
        selectedDeviceId, selectedVariantId, channelKey, selectedType, version, versionCodeText, minFromVersion, minFromCodeText,
        sizeText, sha256, changelog, rolloutMode, wavePercent, soakHoursText, rolloutStatus, pauseReason,
        allowedRegionsCsv, blockedRegionsCsv, regionalRomTag, allowedBranchesCsv, isAuthorizedRollback, owner, approver
    ) {
        ModularReleasePayload(
            releaseId = if (modelSlug.isNotBlank() && cleanVersion.isNotBlank()) "rel-$modelSlug-${cleanVersion.lowercase()}" else "",
            deviceId = selectedDeviceId,
            variantId = selectedVariantId.trim(),
            brand = brand,
            modelSlug = modelSlug,
            version = cleanVersion,
            versionCode = versionCodeText.toIntOrNull() ?: 0,
            buildString = listOf(activeDevice?.hardwareId.orEmpty(), cleanVersion).filter { it.isNotBlank() }.joinToString("_"),
            channel = channelKey.trim(),
            releaseType = selectedType.key,
            releaseDate = today,
            size = sizeText.trim(),
            minFromVersion = minFromVersion.trim(),
            minFromVersionCode = minFromCodeText.toIntOrNull() ?: 0,
            regionPath = allowedRegionsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
            regionalRom = regionalRomTag.trim(),
            rolloutStage = RolloutStageInfo(
                mode = rolloutMode,
                percentage = if (rolloutMode == "immediate") 100 else wavePercent.toInt(),
                soakHours = soakHoursText.toIntOrNull() ?: 24,
                status = rolloutStatus,
                pauseReason = pauseReason.trim()
            ),
            eligibilityRules = EligibilityRules(
                allowedRegions = allowedRegionsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                blockedRegions = blockedRegionsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                allowedBranches = allowedBranchesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                requiresOptIn = policy.configurableChannels.firstOrNull { it.channelId == channelKey }?.requiresOptIn ?: false
            ),
            checksums = ChecksumsInfo(sha256 = sha256.trim().lowercase()),
            downloadUrls = if (downloadUrl.isNotBlank()) listOf(downloadUrl) else emptyList(),
            changelog = changelog.trim(),
            owner = owner.trim(),
            approver = approver.trim(),
            isAuthorizedRollback = isAuthorizedRollback || selectedType == ReleaseTypeV2.ROLLBACK
        )
    }

    val advisor = remember(channelKey, wavePercent, policy) {
        AdminOfflineEngines.adviseRollout(channelKey, wavePercent.toInt(), policy)
    }
    val riskFindings = remember(draftPayload, queriesV2, policy, simulatedFailRatio) {
        AdminOfflineEngines.detectRisks(draftPayload, queriesV2, policy, failedInstallRatio = simulatedFailRatio.toDouble())
    }
    val schemaIssues = remember(draftPayload, repo) { AdminOfflineEngines.validateRelease(draftPayload, expectedRepo = repo) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(gson.toJson(draftPayload).toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Exported modular release JSON", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Persistent always-accessible Beta & Canary Channel Controls
        channelOpsSlot?.invoke()

        // What, When, Which Type header
        AdminSectionCard(borderColor = g.primary.copy(alpha = 0.55f)) {
            Text("RELEASE STUDIO • WHAT, WHEN & TYPE", style = MaterialTheme.typography.labelSmall, color = g.primary)
            Text(
                "Target path: releases/${channelKey.ifBlank { "<channel>" }}/${brand.ifBlank { "<brand>" }}/${modelSlug.ifBlank { "<model>" }}-${cleanVersion.ifBlank { "<version>" }}.json",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                color = g.teal
            )

            Text("DEVICE (FROM REGISTRY)", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            if (devices.isEmpty()) {
                Text("No active devices yet. Create one in Devices tab first.", style = MaterialTheme.typography.bodySmall, color = g.warning)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    devices.forEach { dev ->
                        FilterChip(
                            selected = selectedDeviceId == dev.deviceId,
                            onClick = { selectedDeviceId = dev.deviceId; selectedVariantId = dev.variants.firstOrNull()?.variantId.orEmpty() },
                            label = { Text(dev.displayName.ifBlank { dev.modelSlug }, maxLines = 1) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
            if (activeDevice != null && activeDevice.variants.isNotEmpty()) {
                Text("VARIANT", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    activeDevice.variants.forEach { v ->
                        FilterChip(selected = selectedVariantId == v.variantId, onClick = { selectedVariantId = v.variantId }, label = { Text(v.label) }, modifier = Modifier.height(48.dp))
                    }
                }
            }

            Text("CHANNEL (CONFIGURABLE)", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            if (policy.configurableChannels.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    policy.configurableChannels.forEach { ch ->
                        FilterChip(
                            selected = channelKey == ch.channelId,
                            onClick = { channelKey = ch.channelId },
                            label = { Text(ch.displayName.ifBlank { ch.channelId }, maxLines = 1) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
            OutlinedTextField(
                value = channelKey,
                onValueChange = { channelKey = it },
                label = { Text("Channel ID *") },
                placeholder = { Text("Custom channel key") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Text("RELEASE TYPE", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ReleaseTypeV2.entries.forEach { rt ->
                    FilterChip(
                        selected = selectedType == rt,
                        onClick = {
                            selectedType = rt
                            if (rt == ReleaseTypeV2.ROLLBACK) isAuthorizedRollback = true
                        },
                        label = { Text(rt.label, maxLines = 1) },
                        modifier = Modifier.height(48.dp).testTag("studio_type_${rt.key}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = g.tealSoft,
                            selectedLabelColor = g.teal
                        )
                    )
                }
            }
        }

        // Offline Rollout Advisor Card
        AdminSectionCard(borderColor = if (advisor.isInBlackoutWindow) g.warning else g.teal, containerColor = if (advisor.isInBlackoutWindow) g.warningSoft else g.tealSoft) {
            Text(
                if (advisor.isInBlackoutWindow) "ROLLOUT ADVISOR • BLACKOUT WINDOW" else "ROLLOUT ADVISOR • OFFLINE ENGINE",
                style = MaterialTheme.typography.labelSmall,
                color = if (advisor.isInBlackoutWindow) g.warning else g.teal
            )
            Text(advisor.summary, style = MaterialTheme.typography.bodySmall, color = g.textPrimary)
            Text(
                "Waves: ${advisor.waves.joinToString(" → ") { "$it%" }} • Recommended soak: ${advisor.recommendedSoakHours}h",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                color = g.textSecondary
            )
        }

        // Build & Scheduling Controls
        AdminSectionCard {
            Text("VERSION & STAGED SCHEDULING", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = version,
                    onValueChange = { version = it },
                    label = { Text("Version *") },
                    singleLine = true,
                    modifier = Modifier.weight(0.55f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = versionCodeText,
                    onValueChange = { versionCodeText = it.filter { c -> c.isDigit() } },
                    label = { Text("Code *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.45f),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = minFromVersion,
                    onValueChange = { minFromVersion = it },
                    label = { Text("Min From Ver") },
                    singleLine = true,
                    modifier = Modifier.weight(0.55f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = minFromCodeText,
                    onValueChange = { minFromCodeText = it.filter { c -> c.isDigit() } },
                    label = { Text("Min Code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.45f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("immediate" to "Immediate", "staged" to "Staged Waves").forEach { (key, label) ->
                    FilterChip(
                        selected = rolloutMode == key,
                        onClick = { rolloutMode = key },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    )
                }
            }

            if (rolloutMode == "staged") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Wave Percentage", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                    Text("${wavePercent.toInt()}%", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold), color = g.primary)
                }
                Slider(
                    value = wavePercent,
                    onValueChange = { wavePercent = it },
                    valueRange = 1f..100f
                )
                OutlinedTextField(
                    value = soakHoursText,
                    onValueChange = { soakHoursText = it.filter { c -> c.isDigit() } },
                    label = { Text("Soak Timer (Hours)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Text("ROLLOUT CONTROL", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("active" to "Active", "paused" to "Pause", "halted" to "Halt").forEach { (st, label) ->
                    FilterChip(
                        selected = rolloutStatus == st,
                        onClick = { rolloutStatus = st },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (st == "active") g.successSoft else g.dangerSoft,
                            selectedLabelColor = if (st == "active") g.success else g.danger
                        )
                    )
                }
            }
            if (rolloutStatus != "active") {
                OutlinedTextField(
                    value = pauseReason,
                    onValueChange = { pauseReason = it },
                    label = { Text("Safety Pause / Halt Reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = allowedRegionsCsv,
                    onValueChange = { allowedRegionsCsv = it },
                    label = { Text("Allowed Regions") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = blockedRegionsCsv,
                    onValueChange = { blockedRegionsCsv = it },
                    label = { Text("Blocked Regions") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = allowedBranchesCsv,
                    onValueChange = { allowedBranchesCsv = it },
                    label = { Text("Allowed Branches CSV") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = regionalRomTag,
                    onValueChange = { regionalRomTag = it },
                    label = { Text("Regional ROM (Opt)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            OutlinedTextField(
                value = sha256,
                onValueChange = { sha256 = it.trim() },
                label = { Text("SHA-256 Checksum (64 hex) *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            OutlinedTextField(
                value = changelog,
                onValueChange = { changelog = it },
                label = { Text("User-Facing Changelog") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp),
                shape = RoundedCornerShape(12.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = owner,
                    onValueChange = { owner = it },
                    label = { Text("Owner") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = approver,
                    onValueChange = { approver = it },
                    label = { Text("Approver") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Authorized Rollback Payload", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                Switch(checked = isAuthorizedRollback, onCheckedChange = { isAuthorizedRollback = it })
            }
        }

        // Offline Risk & Anomaly Detector Pre-Flight
        AdminSectionCard {
            Text("RISK & ANOMALY DETECTOR (OFFLINE)", style = MaterialTheme.typography.labelSmall, color = g.primary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Simulated Install Failure Ratio", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                Text("${"%.1f".format(simulatedFailRatio * 100)}%", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont), color = g.textPrimary)
            }
            Slider(value = simulatedFailRatio, onValueChange = { simulatedFailRatio = it }, valueRange = 0f..0.15f)
            riskFindings.forEach { f ->
                val (fg, bg) = when (f.severity) {
                    "CRITICAL" -> g.danger to g.dangerSoft
                    "WARN" -> g.warning to g.warningSoft
                    else -> g.success to g.successSoft
                }
                Surface(color = bg, border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("[${f.severity}] ${f.message}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = fg)
                        Text(f.action, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                    }
                }
            }
        }

        // Schema Validation & Actions
        if (schemaIssues.isNotEmpty()) {
            AdminSectionCard(borderColor = g.danger) {
                Text("PRE-PUBLISH SCHEMA CHECKS (${schemaIssues.size})", style = MaterialTheme.typography.labelSmall, color = g.danger)
                schemaIssues.forEach { issue ->
                    Text("[${issue.severity}] ${issue.message}", style = MaterialTheme.typography.bodySmall, color = if (issue.severity == "ERROR") g.danger else g.warning)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { showDiffDialog = true },
                modifier = Modifier.weight(0.34f).height(50.dp)
            ) { Text("Diff JSON", maxLines = 1) }

            OutlinedButton(
                onClick = { exportLauncher.launch("${modelSlug}-${version.ifBlank { "draft" }}.json") },
                modifier = Modifier.weight(0.30f).height(50.dp)
            ) { Text("Export", maxLines = 1) }

            Button(
                onClick = {
                    val errors = schemaIssues.filter { it.severity == "ERROR" }
                    if (errors.isNotEmpty()) {
                        publishNotice = false to "Fix ${errors.size} schema error(s) before publishing."
                        return@Button
                    }
                    scope.launch {
                        isPublishing = true
                        publishNotice = null
                        val mappedChannel = channelKey.trim().lowercase().ifBlank { "stable" }
                        val area = if (selectedType in setOf(ReleaseTypeV2.HOTFIX, ReleaseTypeV2.ROLLBACK)) "HOTFIX" else "PRIMARY"
                        val res = publisher.publishRelease(
                            version = draftPayload.version,
                            versionCode = draftPayload.versionCode,
                            channel = mappedChannel,
                            changelog = draftPayload.changelog,
                            downloadUrl = downloadUrl,
                            sha256 = draftPayload.checksums.sha256,
                            token = token,
                            repo = repo,
                            size = draftPayload.size,
                            branch = branch,
                            manifestPath = manifestPath,
                            freeze = rolloutStatus != "active",
                            releaseArea = area,
                            regionTag = allowedRegionsCsv.trim(),
                            branchTag = allowedBranchesCsv.trim(),
                            owner = owner.trim(),
                            approver = approver.trim(),
                            rolloutNotes = "$mappedChannel • ${selectedType.key} • ${draftPayload.rolloutStage.percentage}% wave • ${draftPayload.rolloutStage.soakHours}h soak"
                        )
                        when (res) {
                            is PublishResult.Success -> {
                                publishNotice = true to "Published ${draftPayload.version} ($mappedChannel) to $repo!"
                                onAuditEvent(
                                    AuditLogEntry(
                                        timestamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()),
                                        actor = activeRole.label,
                                        action = "PUBLISH_${mappedChannel.uppercase()}",
                                        target = "releases/$mappedChannel/$brand/$modelSlug-${draftPayload.version}.json",
                                        detail = "${draftPayload.version} (#${draftPayload.versionCode}) • ${draftPayload.rolloutStage.percentage}% wave"
                                    )
                                )
                                if (rolloutStatus == "active") {
                                    ReleasePublisher.sendSyncBroadcastForRelease(context, res.release)
                                }
                                onPublished(res)
                            }
                            is PublishResult.Error -> publishNotice = false to res.message
                        }
                        isPublishing = false
                    }
                },
                enabled = !isPublishing,
                modifier = Modifier.weight(0.36f).height(50.dp).testTag("studio_publish_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = g.primary)
            ) {
                if (isPublishing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Publish", maxLines = 1)
                }
            }
        }

        publishNotice?.let { (ok, msg) ->
            Surface(color = if (ok) g.successSoft else g.dangerSoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (ok) Icons.Default.CheckCircle else Icons.Default.Warning, contentDescription = null, tint = if (ok) g.success else g.danger, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = if (ok) g.success else g.danger)
                }
            }
        }

        if (auditTrail.isNotEmpty()) {
            AdminSectionCard {
                Text("TEAM AUDIT TRAIL (${auditTrail.size})", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
                auditTrail.take(5).forEach { entry ->
                    Text(
                        "${entry.timestamp} • ${entry.actor} [${entry.action}] -> ${entry.detail}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                        color = g.textSecondary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }

    if (showDiffDialog) {
        val json = gson.toJson(draftPayload)
        AlertDialog(
            onDismissRequest = { showDiffDialog = false },
            title = { Text("Modular Release Diff Preview") },
            text = {
                Surface(color = g.codeBg, shape = RoundedCornerShape(12.dp)) {
                    Text(json, modifier = Modifier.padding(12.dp).verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont), color = g.teal)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("release.json", json))
                    Toast.makeText(context, "Copied release JSON", Toast.LENGTH_SHORT).show()
                }) { Text("Copy") }
            },
            dismissButton = {
                TextButton(onClick = { showDiffDialog = false }) { Text("Close") }
            }
        )
    }
}
