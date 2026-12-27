package com.example.updater.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.architecture.EnterprisePortalEngines
import com.example.core.architecture.PrivacySettings
import com.example.core.architecture.QueryStatusV2
import com.example.core.model.DeviceFirmwareInfo
import com.example.core.model.SupportQuery
import com.example.viewmodel.MainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserSupportTab(
    queries: List<SupportQuery>,
    deviceInfo: DeviceFirmwareInfo,
    viewModel: MainViewModel,
    selectedDeviceId: String = "",
    selectedVariantId: String = "",
    selectedRegion: String = "",
    selectedSubRegion: String = "",
    selectedRom: String = "",
    selectedBranch: String = "",
    selectedChannel: String = "",
    privacySettings: PrivacySettings = PrivacySettings(),
    modifier: Modifier = Modifier
) {
    val g = LocalUserGlass.current
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("OTA Update") }
    var statusFilter by remember { mutableStateOf("All") }

    val categories = listOf("OTA Update", "Download", "Region / Policy", "Stability")
    val filterOptions = listOf("All") + QueryStatusV2.entries.map { it.label }

    val filtered = remember(queries, statusFilter) {
        if (statusFilter == "All") queries
        else queries.filter { QueryStatusV2.fromKey(it.status).label.equals(statusFilter, ignoreCase = true) }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FrostedCard(accentBorder = g.accent) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = g.accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Submit Feedback or OTA Query",
                    style = MaterialTheme.typography.titleMedium,
                    color = g.textPrimary
                )
            }
            val attachDiagnostics = privacySettings.shareDiagnosticsOptIn && !privacySettings.doNotShareDiagnosticsMode
            val attachedTag = listOf(selectedDeviceId.ifBlank { deviceInfo.model }, selectedVariantId, selectedRegion, selectedSubRegion, selectedRom, selectedBranch)
                .filter { it.isNotBlank() }.joinToString(" • ")
            Text(
                text = if (attachDiagnostics) {
                    "Auto-redacted context attached (consent ON): $attachedTag"
                } else {
                    "Privacy mode ON: device diagnostics omitted. Text is auto-redacted before sending."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (attachDiagnostics) g.textMuted else g.success
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat, maxLines = 1) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = g.accentSoft,
                            selectedLabelColor = g.accent
                        )
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Summary") },
                placeholder = { Text("e.g., Download stalled at 62% on Wi-Fi") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("support_title_input"),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = details,
                onValueChange = { details = it },
                label = { Text("Details (optional)") },
                placeholder = { Text("Steps to reproduce, carrier/region, or error note") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("support_details_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Button(
                onClick = {
                    val scrubbedTitle = EnterprisePortalEngines.scrubPii(title.trim())
                    val scrubbedDetails = EnterprisePortalEngines.scrubPii(details.trim())
                    val includeMeta = privacySettings.shareDiagnosticsOptIn && !privacySettings.doNotShareDiagnosticsMode
                    viewModel.submitSupportQuery(
                        context = context,
                        title = scrubbedTitle,
                        category = category,
                        details = scrubbedDetails,
                        deviceBuild = if (includeMeta) deviceInfo.buildId else "",
                        deviceId = if (includeMeta) selectedDeviceId.ifBlank { deviceInfo.model } else "",
                        variantId = if (includeMeta) selectedVariantId else "",
                        region = if (includeMeta) selectedRegion else "",
                        subRegion = if (includeMeta) selectedSubRegion else "",
                        regionalRom = if (includeMeta) selectedRom else "",
                        branch = if (includeMeta) selectedBranch else "",
                        channel = selectedChannel
                    )
                    if (scrubbedTitle.isNotBlank()) {
                        title = ""
                        details = ""
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_support_query_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = g.accent)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Submit Support Ticket", fontWeight = FontWeight.SemiBold)
            }
        }

        // Tracker header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "MY QUERIES (${queries.size})",
                style = MaterialTheme.typography.labelSmall,
                color = g.textMuted
            )
            TextButton(
                onClick = { viewModel.refreshSupportQueries(context) },
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh tickets", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Refresh Status")
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            filterOptions.forEach { opt ->
                FilterChip(
                    selected = statusFilter == opt,
                    onClick = { statusFilter = opt },
                    label = { Text(opt, maxLines = 1) },
                    modifier = Modifier.height(48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = g.infoSoft,
                        selectedLabelColor = g.info
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            FrostedCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = g.success,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (queries.isEmpty()) "No submitted queries yet" else "No tickets in \"$statusFilter\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = g.textPrimary
                    )
                }
                Text(
                    text = "Submitted bug reports and OTA requests appear here with live engineering status updates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textMuted
                )
            }
        } else {
            filtered.forEach { query ->
                SupportQueryCard(query = query)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SupportQueryCard(query: SupportQuery) {
    val g = LocalUserGlass.current
    val (fg, bg) = when (query.status.lowercase()) {
        "new", "open" -> g.danger to g.dangerSoft
        "investigating" -> g.warning to g.warningSoft
        "planned", "scheduled" -> g.info to g.infoSoft
        "fixed", "resolved", "closed" -> g.success to g.successSoft
        else -> g.textMuted to g.cardElevated
    }
    FrostedCard(accentBorder = fg.copy(alpha = 0.6f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = query.id,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                color = g.accent
            )
            GlassPill(text = query.status.uppercase(), color = fg, containerColor = bg)
        }
        Text(
            text = query.title,
            style = MaterialTheme.typography.titleMedium,
            color = g.textPrimary
        )
        Text(
            text = query.details,
            style = MaterialTheme.typography.bodySmall,
            color = g.textSecondary
        )
        Text(
            text = "${query.category} • ${query.createdDate} • ${query.deviceBuild}",
            style = MaterialTheme.typography.bodySmall,
            color = g.textMuted
        )
        if (query.responseNote.isNotBlank()) {
            Surface(
                color = g.codeBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "ENGINEERING NOTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = g.textMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = query.responseNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textPrimary
                    )
                }
            }
        }
    }
}
