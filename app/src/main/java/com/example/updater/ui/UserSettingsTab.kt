package com.example.updater.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.architecture.PrivacySettings
import com.example.core.engine.OtaEngine
import com.example.core.model.AppEngineState
import com.example.core.security.NativeSecurityBridge
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
fun UserSettingsTab(
    uiState: AppEngineState,
    viewModel: MainViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    privacySettings: PrivacySettings = PrivacySettings(),
    onUpdatePrivacy: (PrivacySettings) -> Unit = {},
    onClearLocalCache: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val g = LocalUserGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var localVerifyResult by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                localVerifyResult = "Computing SHA-256 checksum…"
                val summary = withContext(Dispatchers.IO) {
                    try {
                        val temp = File(context.cacheDir, "verify_ota_pkg.tmp")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(temp).use { out -> input.copyTo(out) }
                        }
                        val validHeader = NativeSecurityBridge.verifyPayloadHeader(temp)
                        val hash = NativeSecurityBridge.computeSha256(temp.absolutePath)
                        val expected = uiState.latestRelease?.sha256.orEmpty()
                        val sizeMb = temp.length() / (1024.0 * 1024.0)
                        temp.delete()
                        buildString {
                            append("Header: ${if (validHeader) "Valid ZIP/APK" else "Invalid / corrupted"}\n")
                            append("Size: ${"%.2f".format(sizeMb)} MB\n")
                            append("SHA-256: $hash")
                            if (expected.isNotBlank()) {
                                val matched = hash.equals(expected, ignoreCase = true)
                                append("\nManifest Match: ${if (matched) "VERIFIED MATCH" else "MISMATCH"}")
                            }
                        }
                    } catch (e: Exception) {
                        "Verification failed: ${e.message}"
                    }
                }
                localVerifyResult = summary
            }
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Appearance & Preferences
        FrostedCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = g.accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Frosted Glass Preferences", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                }
                GlassPill(
                    text = if (isDarkTheme) "DARK GLASS" else "LIGHT GLASS",
                    color = g.accent,
                    containerColor = g.accentSoft
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Dark Frosted Appearance", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                    Text("Toggle high-contrast light or dark glass surfaces", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                }
                Switch(
                    checked = isDarkTheme,
                    onCheckedChange = { onToggleTheme() },
                    modifier = Modifier.testTag("user_theme_switch")
                )
            }

            HorizontalDivider(color = g.borderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Wi-Fi Only Downloads", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                    Text("Avoid mobile data charges for large OTA packages", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                }
                Switch(
                    checked = uiState.autoDownloadWifiOnly,
                    onCheckedChange = {
                        viewModel.updateSettings(it, uiState.checkIntervalMinutes, uiState.autoCheckEnabled, context)
                    },
                    modifier = Modifier.testTag("wifi_only_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Background Auto-Check", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                    Text("Poll ${OtaEngine.DEFAULT_REPO_FULL} (${OtaEngine.DEFAULT_GITHUB_BRANCH}) periodically", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                }
                Switch(
                    checked = uiState.autoCheckEnabled,
                    onCheckedChange = {
                        viewModel.updateSettings(uiState.autoDownloadWifiOnly, uiState.checkIntervalMinutes, it, context)
                    },
                    modifier = Modifier.testTag("auto_check_switch")
                )
            }

            Text("CHECK INTERVAL", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15 to "15m", 60 to "1h", 360 to "6h", 1440 to "24h").forEach { (mins, label) ->
                    FilterChip(
                        selected = uiState.checkIntervalMinutes == mins,
                        onClick = {
                            viewModel.updateSettings(uiState.autoDownloadWifiOnly, mins, uiState.autoCheckEnabled, context)
                        },
                        label = { Text(label) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = g.accentSoft,
                            selectedLabelColor = g.accent
                        )
                    )
                }
            }
        }

        // Network Configuration & Sync Diagnostics
        FrostedCard(accentBorder = g.accent.copy(alpha = 0.7f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = g.accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Network & Sync Diagnostics", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                }
                SyncStatePill(syncState = uiState.syncState)
            }

            Surface(
                color = g.codeBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    DiagRow("Source of Truth", "${OtaEngine.DEFAULT_REPO_FULL} (${OtaEngine.DEFAULT_GITHUB_BRANCH})")
                    DiagRow("Active Source", uiState.diagnostics.sourceUsed)
                    DiagRow("HTTP / Latency", "HTTP ${uiState.diagnostics.httpStatusCode} • ${uiState.diagnostics.latencyMs} ms")
                    DiagRow("Timeouts / Retry", "15s connect • 30s read • Auto-retry ON")
                    DiagRow("Cache Policy", "FORCE_NETWORK + API fallback")
                    DiagRow("Releases Indexed", "${uiState.diagnostics.totalReleasesFound} total (${uiState.diagnostics.channelReleasesFound} on channel)")
                }
            }

            Text(
                text = uiState.diagnostics.manifestUrl,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                color = g.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (!uiState.diagnostics.lastError.isNullOrBlank()) {
                Surface(
                    color = g.dangerSoft,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.diagnostics.lastError.orEmpty(),
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = g.danger
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { viewModel.checkForUpdates(context, preferApiFirst = false) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Raw Sync", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { viewModel.checkForUpdates(context, preferApiFirst = true) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("API Fallback", maxLines = 1)
                }
            }

            HorizontalDivider(color = g.borderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("ACCESS BOUNDARY", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
                GlassPill("READ & DOWNLOAD ONLY", g.success, g.successSoft)
            }
            Surface(
                color = g.codeBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_portal_source_lock_card")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    DiagRow("Authoritative Repo", OtaEngine.DEFAULT_REPO_URL)
                    DiagRow("Branch", OtaEngine.DEFAULT_GITHUB_BRANCH)
                    DiagRow("Allowed Actions", "Read • Verify • Download")
                    DiagRow("Submissions", "Canary Form & Query Only")
                }
            }
            Text(
                text = "This portal is locked to ${OtaEngine.DEFAULT_REPO_FULL} (${OtaEngine.DEFAULT_GITHUB_BRANCH}). Repository writes, policy edits, and channel toggles are disabled here and restricted to Developer Mode.",
                style = MaterialTheme.typography.bodySmall,
                color = g.textSecondary
            )
            OutlinedButton(
                onClick = { viewModel.updateManifestOverrides(OtaEngine.DEFAULT_REPO_FULL, "", context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("user_reset_authoritative_source_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Re-Verify Default Source (${OtaEngine.DEFAULT_REPO_FULL})")
            }
        }

        // Consent-based Privacy & Diagnostics Card
        UserPrivacyDiagnosticsCard(
            privacySettings = privacySettings,
            onUpdatePrivacy = onUpdatePrivacy,
            onClearLocalCache = onClearLocalCache ?: { viewModel.clearDownloadedPackage(context) }
        )

        // Local Package Verifier + Storage Cleanup
        FrostedCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = g.success, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Local Package Verifier & Cache", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
            }
            Text(
                text = "Inspect any downloaded ZIP/APK package using the zero-permission Android document picker.",
                style = MaterialTheme.typography.bodySmall,
                color = g.textMuted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Verify Package", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { viewModel.clearDownloadedPackage(context) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Clear Cache", maxLines = 1)
                }
            }
            if (!localVerifyResult.isNullOrBlank()) {
                Surface(
                    color = g.codeBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = localVerifyResult.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                            color = g.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("OTA Verification", localVerifyResult))
                                Toast.makeText(context, "Copied verification summary", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Copy Report")
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    val g = LocalUserGlass.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = g.textMuted)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Medium
            ),
            color = g.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
