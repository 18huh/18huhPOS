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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.poweros.admin.AdminApiLog
import com.poweros.admin.Announcement
import com.poweros.admin.ApiOpResult
import com.poweros.admin.ManifestValidationIssue
import com.poweros.admin.Release
import com.poweros.admin.ReleasePublisher
import com.poweros.admin.RepoHealthResult
import com.poweros.admin.UpdaterManifest
import com.poweros.admin.VersionComparator
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminDevToolsTab(
    publisher: ReleasePublisher,
    repo: String,
    branch: String,
    manifestPath: String,
    token: String,
    rawManifestJson: String,
    manifest: UpdaterManifest,
    syncStatusLabel: String = "SYNCED",
    onConfigSaved: (repo: String, branch: String, manifestPath: String, token: String) -> Unit,
    onManifestUpdated: (UpdaterManifest, String) -> Unit,
    enterpriseOpsSlot: (@Composable () -> Unit)? = null
) {
    val g = LocalAdminGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var editRepo by remember(repo) { mutableStateOf(repo) }
    var editBranch by remember(branch) { mutableStateOf(branch) }
    var editPath by remember(manifestPath) { mutableStateOf(manifestPath) }
    var editToken by remember(token) { mutableStateOf(token) }
    var showToken by remember { mutableStateOf(false) }

    var testingConn by remember { mutableStateOf(false) }
    var repoHealth by remember { mutableStateOf<RepoHealthResult?>(null) }
    var connError by remember { mutableStateOf<String?>(null) }

    var rawEditor by remember(rawManifestJson) { mutableStateOf(rawManifestJson) }
    var validationIssues by remember { mutableStateOf<List<ManifestValidationIssue>>(emptyList()) }
    var hasValidated by remember { mutableStateOf(false) }
    var rawBusy by remember { mutableStateOf(false) }
    var rawStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var simCodeText by remember { mutableStateOf("210") }
    var simChannel by remember { mutableStateOf("stable") }
    var simOutput by remember { mutableStateOf<String?>(null) }
    var simRunning by remember { mutableStateOf(false) }

    var logs by remember { mutableStateOf<List<AdminApiLog>>(publisher.getLogsSnapshot()) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(rawEditor.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Exported updater.json successfully", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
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
        // GitHub Connection & Credentials
        AdminSectionCard(borderColor = g.primary.copy(alpha = 0.5f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Build, contentDescription = null, tint = g.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("GITHUB SYNC & CREDENTIALS", style = MaterialTheme.typography.labelSmall, color = g.primary)
                }
                StatusPill(
                    syncStatusLabel,
                    color = if (syncStatusLabel == "SYNCED") g.success else g.warning,
                    containerColor = if (syncStatusLabel == "SYNCED") g.successSoft else g.warningSoft
                )
            }

            OutlinedTextField(
                value = editRepo,
                onValueChange = { editRepo = it },
                label = { Text("Repository (owner/repo)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dev_repo_input"),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = editBranch,
                    onValueChange = { editBranch = it },
                    label = { Text("Branch") },
                    modifier = Modifier.weight(0.42f),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                OutlinedTextField(
                    value = editPath,
                    onValueChange = { editPath = it },
                    label = { Text("Manifest Path") },
                    modifier = Modifier.weight(0.58f),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
            }

            OutlinedTextField(
                value = editToken,
                onValueChange = { editToken = it },
                label = { Text("GitHub Personal Access Token (PAT)") },
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showToken = !showToken }) {
                        Text(if (showToken) "Hide" else "Show")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dev_token_input"),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Text(
                "Source of Truth: ${ReleasePublisher.rawManifestUrl(editRepo, editBranch, editPath)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                color = g.textMuted
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        onConfigSaved(
                            editRepo.trim().ifBlank { ReleasePublisher.DEFAULT_REPO },
                            editBranch.trim().ifBlank { ReleasePublisher.DEFAULT_BRANCH },
                            editPath.trim().ifBlank { ReleasePublisher.UPDATER_JSON_PATH },
                            editToken.trim()
                        )
                        Toast.makeText(context, "Saved repository config", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = g.primary)
                ) { Text("Save Config") }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            testingConn = true
                            connError = null
                            repoHealth = null
                            when (val res = publisher.testRepoConnection(editRepo, editToken, editBranch, editPath)) {
                                is ApiOpResult.Success -> repoHealth = res.data
                                is ApiOpResult.Error -> connError = res.message
                            }
                            logs = publisher.getLogsSnapshot()
                            testingConn = false
                        }
                    },
                    enabled = !testingConn,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Text(if (testingConn) "Testing…" else "Test Health") }
            }

            repoHealth?.let { h ->
                Surface(color = g.successSoft, border = BorderStroke(1.dp, g.success.copy(alpha = 0.5f)), shape = RoundedCornerShape(12.dp)) {
                    Text(
                        "✓ ${h.repoName} (${h.defaultBranch}) • Push=${h.canPush} • Quota ${h.rateLimitRemaining}/${h.rateLimitTotal} • ${h.latencyMs}ms",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = g.success
                    )
                }
            }
            connError?.let { err ->
                Surface(color = g.dangerSoft, border = BorderStroke(1.dp, g.danger.copy(alpha = 0.5f)), shape = RoundedCornerShape(12.dp)) {
                    Text(err, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall, color = g.danger)
                }
            }
        }

        // E2E User Visibility Simulator
        AdminSectionCard {
            Text("E2E USER VISIBILITY SIMULATOR", style = MaterialTheme.typography.labelSmall, color = g.teal)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = simCodeText,
                    onValueChange = { simCodeText = it.filter { c -> c.isDigit() } },
                    label = { Text("Device Code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.45f),
                    shape = RoundedCornerShape(12.dp)
                )
                listOf("stable", "beta", "canary").forEach { ch ->
                    FilterChip(
                        selected = simChannel == ch,
                        onClick = { simChannel = ch },
                        label = { Text(ch.take(3).uppercase(), maxLines = 1) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            Button(
                onClick = {
                    val code = simCodeText.toIntOrNull() ?: 210
                    val matching = manifest.releases
                        .filter { it.channel.equals(simChannel, ignoreCase = true) && !it.freeze && !it.isArchived }
                        .sortedByDescending { it.versionCode }
                    val newest = matching.maxByOrNull { it.versionCode }
                    simOutput = if (newest != null && VersionComparator.compareVersions(code, newest.versionCode)) {
                        "UPDATE AVAILABLE for #$code on $simChannel -> ${newest.version} (#${newest.versionCode}, ${newest.normalizedArea.shortLabel})"
                    } else {
                        "UP TO DATE for #$code on $simChannel (${matching.size} active release(s) found)"
                    }
                },
                enabled = !simRunning,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = g.teal)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simulate User OTA Check")
            }
            simOutput?.let { out ->
                Surface(color = g.codeBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(out, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont), color = g.teal)
                }
            }
        }

        // Debug Broadcast Simulator
        AdminSectionCard {
            Text("DEBUG BROADCAST SIMULATOR", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val sample = manifest.releases.firstOrNull() ?: Release(
                            channel = "stable",
                            version = "4.6.0-SIM",
                            versionCode = 460,
                            releaseDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
                            size = "32 MB",
                            downloadUrl = "${ReleasePublisher.releasesDownloadBase(repo)}v4.6.0/PowerOS_v4.6.0.zip",
                            changelog = "Simulated broadcast test from Dev Portal."
                        )
                        ReleasePublisher.sendSyncBroadcastForRelease(context, sample)
                        Toast.makeText(context, "Broadcast sent for ${sample.version}", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Ping Release", maxLines = 1) }

                OutlinedButton(
                    onClick = {
                        ReleasePublisher.sendSyncBroadcastForAnnouncement(
                            context,
                            Announcement("Dev Portal Test Notice", "Live", "End-to-end sync check succeeded.")
                        )
                        Toast.makeText(context, "Announcement broadcast sent", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Ping Notice", maxLines = 1) }
            }
        }

        // Raw updater.json Schema Validator & SAF Exporter
        AdminSectionCard {
            Text("SCHEMA VALIDATOR & EXPORT (18huhPOS)", style = MaterialTheme.typography.labelSmall, color = g.primary)

            OutlinedTextField(
                value = rawEditor,
                onValueChange = { rawEditor = it },
                label = { Text("updater.json Payload") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 320.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                shape = RoundedCornerShape(12.dp)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        validationIssues = publisher.validateManifestJson(rawEditor)
                        hasValidated = true
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Validate", maxLines = 1) }

                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("updater.json", rawEditor))
                        Toast.makeText(context, "Copied JSON", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Copy", maxLines = 1) }

                OutlinedButton(
                    onClick = { exportLauncher.launch("updater.json") },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Export", maxLines = 1) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        rawEditor = publisher.generateCleanSampleManifest(repo)
                        hasValidated = false
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("3-Area Sample", maxLines = 1) }

                Button(
                    onClick = {
                        scope.launch {
                            rawBusy = true
                            rawStatus = null
                            when (val res = publisher.pushRawManifestJson(rawEditor, token, repo, branch, manifestPath)) {
                                is ApiOpResult.Success -> {
                                    val parsed = try {
                                        com.google.gson.Gson().fromJson(res.data, UpdaterManifest::class.java) ?: manifest
                                    } catch (_: Exception) { manifest }
                                    onManifestUpdated(parsed, res.data)
                                    rawStatus = true to "Committed raw updater.json to $repo/$branch!"
                                }
                                is ApiOpResult.Error -> rawStatus = false to res.message
                            }
                            logs = publisher.getLogsSnapshot()
                            rawBusy = false
                        }
                    },
                    enabled = !rawBusy && token.isNotBlank(),
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = g.primary)
                ) { Text(if (rawBusy) "Pushing…" else "Push Raw", maxLines = 1) }
            }

            if (hasValidated) {
                if (validationIssues.isEmpty()) {
                    Surface(color = g.successSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = g.success, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Schema valid — compatible with 18huh/18huhPOS!", style = MaterialTheme.typography.bodySmall, color = g.success)
                        }
                    }
                } else {
                    validationIssues.forEach { issue ->
                        val isErr = issue.severity == "ERROR"
                        Surface(
                            color = if (isErr) g.dangerSoft else g.warningSoft,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = if (isErr) g.danger else g.warning, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("[${issue.severity}] ${issue.message}", style = MaterialTheme.typography.bodySmall, color = if (isErr) g.danger else g.warning)
                            }
                        }
                    }
                }
            }

            rawStatus?.let { (ok, msg) ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = if (ok) g.success else g.danger)
            }
        }

        // Enterprise Operations Suite (Workspaces, Roles, Trains, Go/No-Go, Exports)
        enterpriseOpsSlot?.invoke()

        // API Console Logs
        AdminSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("API CONSOLE (${logs.size})", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
                TextButton(onClick = {
                    publisher.clearLogs()
                    logs = emptyList()
                }) { Text("Clear") }
            }
            if (logs.isEmpty()) {
                Text("No API calls logged yet this session.", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
            } else {
                Surface(color = g.codeBg, border = BorderStroke(1.dp, g.borderSubtle), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        logs.take(10).forEach { entry ->
                            val c = when {
                                entry.statusCode in 200..299 -> g.success
                                entry.statusCode in 400..499 -> g.warning
                                else -> g.danger
                            }
                            Text(
                                "${entry.timestamp} [${entry.method}] ${entry.statusCode} (${entry.latencyMs}ms) — ${entry.summary}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                                color = c
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}
