package com.poweros.admin.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.gson.GsonBuilder
import com.poweros.admin.AssetCheckResult
import com.poweros.admin.PublishResult
import com.poweros.admin.Release
import com.poweros.admin.ReleaseArea
import com.poweros.admin.ReleasePublisher
import com.poweros.admin.TeamRole
import com.poweros.admin.UpdaterManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminDeployTab(
    publisher: ReleasePublisher,
    repo: String,
    branch: String,
    manifestPath: String,
    token: String,
    currentManifest: UpdaterManifest,
    activeRole: TeamRole = TeamRole.RELEASE_LEAD,
    onRefreshManifest: () -> Unit,
    onPublished: (PublishResult.Success) -> Unit
) {
    val g = LocalAdminGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedArea by remember { mutableStateOf(ReleaseArea.PRIMARY) }
    var selectedChannel by remember { mutableStateOf("stable") }

    val highestInChannel = remember(currentManifest.releases, selectedChannel) {
        currentManifest.releases
            .filter { it.channel.equals(selectedChannel, ignoreCase = true) }
            .maxOfOrNull { it.versionCode } ?: 440
    }
    val suggestedNextCode = highestInChannel + 10
    val suggestedNextVersion = remember(suggestedNextCode, selectedChannel) {
        val major = suggestedNextCode / 100
        val minor = (suggestedNextCode % 100) / 10
        val patch = suggestedNextCode % 10
        when (selectedChannel) {
            "beta" -> "$major.$minor.$patch-BETA"
            "canary" -> "$major.$minor.$patch-CANARY"
            else -> "$major.$minor.$patch"
        }
    }

    var version by remember { mutableStateOf(suggestedNextVersion) }
    var versionCodeText by remember { mutableStateOf(suggestedNextCode.toString()) }
    var sizeText by remember { mutableStateOf("30 MB") }
    var downloadUrl by remember(repo) {
        mutableStateOf("${ReleasePublisher.releasesDownloadBase(repo)}v$suggestedNextVersion/PowerOS_v$suggestedNextVersion.zip")
    }
    var sha256 by remember { mutableStateOf("") }
    var changelog by remember { mutableStateOf("") }
    var regionTag by remember { mutableStateOf("") }
    var branchTag by remember { mutableStateOf("") }
    var owner by remember(activeRole) { mutableStateOf(activeRole.label) }
    var approver by remember { mutableStateOf("") }
    var rolloutNotes by remember { mutableStateOf("") }
    var freezeRollout by remember { mutableStateOf(false) }
    var archiveRelease by remember { mutableStateOf(false) }
    var autoBroadcastLocal by remember { mutableStateOf(true) }

    var isCheckingAsset by remember { mutableStateOf(false) }
    var assetResult by remember { mutableStateOf<AssetCheckResult?>(null) }
    var isHashingFile by remember { mutableStateOf(false) }

    var isPublishing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }
    var showPreviewDialog by remember { mutableStateOf(false) }

    val fileHashPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isHashingFile = true
                val (hash, formattedSize) = withContext(Dispatchers.IO) {
                    try {
                        val digest = MessageDigest.getInstance("SHA-256")
                        var total = 0L
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val buf = ByteArray(65536)
                            var read: Int
                            while (input.read(buf).also { read = it } != -1) {
                                digest.update(buf, 0, read)
                                total += read
                            }
                        }
                        digest.digest().joinToString("") { "%02x".format(it) } to ReleasePublisher.formatBytes(total)
                    } catch (_: Exception) {
                        "" to ""
                    }
                }
                if (hash.isNotBlank()) {
                    sha256 = hash
                    if (formattedSize.isNotBlank() && formattedSize != "Unknown") {
                        sizeText = formattedSize
                    }
                    isSuccess = true
                    statusMessage = "SHA-256 & package size computed from local file."
                }
                isHashingFile = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (token.isBlank()) {
            AdminSectionCard(borderColor = g.warning, containerColor = g.warningSoft) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = g.warning, modifier = Modifier.size(18.dp))
                    Text(
                        "GitHub PAT missing — add your token in Dev Ops before committing to $repo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = g.warning
                    )
                }
            }
        }

        // Release Area & Channel Selection
        AdminSectionCard(borderColor = g.primary.copy(alpha = 0.55f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("RELEASE AREA & TRACK", style = MaterialTheme.typography.labelSmall, color = g.primary)
                TextButton(
                    onClick = {
                        version = suggestedNextVersion
                        versionCodeText = suggestedNextCode.toString()
                        downloadUrl = "${ReleasePublisher.releasesDownloadBase(repo)}v$suggestedNextVersion/PowerOS_v$suggestedNextVersion.zip"
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Auto #$suggestedNextCode")
                }
            }

            Text("Segregated Release Area", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                ReleaseArea.entries.forEach { area ->
                    FilterChip(
                        selected = selectedArea == area,
                        onClick = { selectedArea = area },
                        label = { Text(area.shortLabel, maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_area_chip_${area.key.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = g.tealSoft,
                            selectedLabelColor = g.teal
                        )
                    )
                }
            }
            Text(selectedArea.description, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)

            Text("Release Channel", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("stable" to "Stable", "beta" to "Beta", "canary" to "Canary").forEach { (key, label) ->
                    val chipAccent = when (key) {
                        "stable" -> g.success
                        "canary" -> g.danger
                        else -> g.warning
                    }
                    FilterChip(
                        selected = selectedChannel == key,
                        onClick = { selectedChannel = key },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_channel_$key"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = chipAccent.copy(alpha = if (g.isDark) 0.25f else 0.16f),
                            selectedLabelColor = chipAccent
                        )
                    )
                }
            }
        }

        // Core Release Metadata
        AdminSectionCard {
            Text("BUILD METADATA & ARTIFACT", style = MaterialTheme.typography.labelSmall, color = g.textMuted)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = version,
                    onValueChange = { version = it },
                    label = { Text("Version *") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.60f)
                        .testTag("admin_version_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = versionCodeText,
                    onValueChange = { versionCodeText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Code *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(0.40f)
                        .testTag("admin_version_code_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = regionTag,
                    onValueChange = { regionTag = it },
                    label = { Text("Region / Sub-Region Tag") },
                    placeholder = { Text("Custom region or ROM tag") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = branchTag,
                    onValueChange = { branchTag = it },
                    label = { Text("Branch Tag") },
                    placeholder = { Text("Custom branch ID") },
                    singleLine = true,
                    modifier = Modifier.weight(0.75f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            OutlinedTextField(
                value = downloadUrl,
                onValueChange = { downloadUrl = it },
                label = { Text("GitHub Release Asset URL *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_download_url_input"),
                shape = RoundedCornerShape(12.dp)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isCheckingAsset = true
                            assetResult = publisher.checkAssetUrl(downloadUrl)
                            isCheckingAsset = false
                        }
                    },
                    enabled = !isCheckingAsset && downloadUrl.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(if (isCheckingAsset) "Checking…" else "Verify Asset HEAD", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { fileHashPicker.launch(arrayOf("*/*")) },
                    enabled = !isHashingFile,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(if (isHashingFile) "Hashing…" else "Compute SHA-256", maxLines = 1)
                }
            }

            assetResult?.let { res ->
                Surface(
                    color = if (res.isReachable) g.successSoft else g.dangerSoft,
                    border = BorderStroke(1.dp, (if (res.isReachable) g.success else g.danger).copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "${if (res.isReachable) "✓" else "✕"} HTTP ${res.httpCode} • ${res.formattedSize} (${res.latencyMs}ms) — ${res.message}",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (res.isReachable) g.success else g.danger
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = sizeText,
                    onValueChange = { sizeText = it },
                    label = { Text("Size") },
                    singleLine = true,
                    modifier = Modifier.weight(0.40f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = sha256,
                    onValueChange = { sha256 = it.trim() },
                    label = { Text("SHA-256 (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.60f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            OutlinedTextField(
                value = changelog,
                onValueChange = { changelog = it },
                label = { Text("Changelog Highlights") },
                placeholder = { Text("Security patches, UI polish, bug fixes…") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 90.dp)
                    .testTag("admin_changelog_input"),
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Software Upgrade Team Ownership & Governance
        AdminSectionCard {
            Text("UPGRADE TEAM GOVERNANCE", style = MaterialTheme.typography.labelSmall, color = g.teal)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = owner,
                    onValueChange = { owner = it },
                    label = { Text("Release Owner") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = approver,
                    onValueChange = { approver = it },
                    label = { Text("Approver / QA") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }
            OutlinedTextField(
                value = rolloutNotes,
                onValueChange = { rolloutNotes = it },
                label = { Text("Rollout / Approval Notes") },
                placeholder = { Text("e.g., Stage 1: 10% EU soak, expand after 24h") },
                singleLine = false,
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Freeze Rollout", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                    Text("Commit without notifying users yet", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                }
                Switch(checked = freezeRollout, onCheckedChange = { freezeRollout = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Archive / Rollback Metadata", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                    Text("Mark entry as historical archive only", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                }
                Switch(checked = archiveRelease, onCheckedChange = { archiveRelease = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Instant Local Sync Broadcast", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                    Text("Notify PowerOS User Portal on this device", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                }
                Switch(checked = autoBroadcastLocal, onCheckedChange = { autoBroadcastLocal = it })
            }
        }

        // Actions
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { showPreviewDialog = true },
                modifier = Modifier
                    .weight(0.36f)
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Preview JSON", maxLines = 1)
            }
            Button(
                onClick = {
                    val code = versionCodeText.toIntOrNull() ?: 0
                    scope.launch {
                        isPublishing = true
                        statusMessage = null
                        val res = publisher.publishRelease(
                            version = version,
                            versionCode = code,
                            channel = selectedChannel,
                            changelog = changelog.ifBlank { "PowerOS $version ($selectedChannel) rollout." },
                            downloadUrl = downloadUrl,
                            sha256 = sha256,
                            token = token,
                            repo = repo,
                            size = sizeText.ifBlank { "30 MB" },
                            branch = branch,
                            manifestPath = manifestPath,
                            freeze = freezeRollout,
                            releaseArea = selectedArea.key,
                            regionTag = regionTag.trim(),
                            branchTag = branchTag.trim(),
                            owner = owner.trim(),
                            approver = approver.trim(),
                            rolloutNotes = rolloutNotes.trim(),
                            isArchived = archiveRelease
                        )
                        when (res) {
                            is PublishResult.Success -> {
                                isSuccess = true
                                statusMessage = res.message
                                if (autoBroadcastLocal && !freezeRollout && !archiveRelease) {
                                    ReleasePublisher.sendSyncBroadcastForRelease(context, res.release)
                                }
                                onPublished(res)
                                onRefreshManifest()
                            }
                            is PublishResult.Error -> {
                                isSuccess = false
                                statusMessage = res.message
                            }
                        }
                        isPublishing = false
                    }
                },
                enabled = !isPublishing,
                modifier = Modifier
                    .weight(0.64f)
                    .height(52.dp)
                    .testTag("admin_publish_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = g.primary)
            ) {
                if (isPublishing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Publish Release", fontWeight = FontWeight.Bold)
                }
            }
        }

        AnimatedVisibility(visible = statusMessage != null) {
            Surface(
                color = if (isSuccess) g.successSoft else g.dangerSoft,
                border = BorderStroke(1.dp, (if (isSuccess) g.success else g.danger).copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isSuccess) g.success else g.danger,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSuccess) g.success else g.danger
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }

    if (showPreviewDialog) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val preview = Release(
            channel = selectedChannel,
            version = version.trim(),
            versionCode = versionCodeText.toIntOrNull() ?: 0,
            releaseDate = today,
            size = sizeText.trim(),
            downloadUrl = downloadUrl.trim(),
            sha256 = sha256.trim().lowercase(),
            changelog = changelog.trim(),
            freeze = freezeRollout,
            releaseArea = selectedArea.key,
            regionTag = regionTag.trim(),
            branchTag = branchTag.trim(),
            owner = owner.trim(),
            approver = approver.trim(),
            rolloutNotes = rolloutNotes.trim(),
            isArchived = archiveRelease
        )
        val pretty = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(preview)
        AlertDialog(
            onDismissRequest = { showPreviewDialog = false },
            title = { Text("Dry-Run Release JSON") },
            text = {
                Surface(color = g.codeBg, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        text = pretty,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                        color = g.teal
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPreviewDialog = false }) { Text("Close") }
            }
        )
    }
}
