package com.poweros.admin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.poweros.admin.ReleasePublisher
import com.poweros.admin.TeamRole
import com.poweros.admin.architecture.AdminEnterpriseEngines
import com.poweros.admin.architecture.AdminOfflineEngines
import com.poweros.admin.architecture.DeviceProfile
import com.poweros.admin.architecture.ModularReleasePayload
import com.poweros.admin.architecture.QueryItemV2
import com.poweros.admin.architecture.QueryStatusV2
import com.poweros.admin.architecture.RolloutPolicyRules
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminQueriesTab(
    queries: List<QueryItemV2>,
    devices: List<DeviceProfile>,
    releases: List<ModularReleasePayload>,
    policy: RolloutPolicyRules,
    activeRole: TeamRole,
    onAddQuery: (QueryItemV2) -> Unit,
    onUpdateQuery: (QueryItemV2) -> Unit
) {
    val g = LocalAdminGlass.current
    val context = LocalContext.current

    var statusFilter by remember { mutableStateOf("all") }
    var severityFilter by remember { mutableStateOf("all") }
    var regionFilter by remember { mutableStateOf("all") }
    var showAddForm by remember { mutableStateOf(false) }

    // Zero hardcoded device/region/branch defaults
    var newTitle by remember { mutableStateOf("") }
    var newDetails by remember { mutableStateOf("") }
    var newDevice by remember { mutableStateOf("") }
    var newVariant by remember { mutableStateOf("") }
    var newRegion by remember { mutableStateOf("") }
    var newSubRegion by remember { mutableStateOf("") }
    var newRom by remember { mutableStateOf("") }
    var newBranch by remember { mutableStateOf("") }
    var newChannel by remember { mutableStateOf("") }
    var newBuild by remember { mutableStateOf("") }

    val regions = remember(queries) {
        listOf("all") + queries.map { it.regionTag.trim().uppercase() }.filter { it.isNotBlank() }.distinct()
    }
    val filtered = remember(queries, statusFilter, severityFilter, regionFilter) {
        queries.filter { q ->
            (statusFilter == "all" || QueryStatusV2.fromKey(q.status).key.equals(statusFilter, true)) &&
                (severityFilter == "all" || q.severity.equals(severityFilter, true)) &&
                (regionFilter == "all" || q.regionTag.equals(regionFilter, true))
        }
    }
    val clusters = remember(filtered, releases) {
        filtered.groupBy { AdminOfflineEngines.triageQuery(it, releases).clusterKey }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiTile("TOTAL", queries.size.toString(), g.primary, Modifier.weight(1f))
            KpiTile("NEW", queries.count { QueryStatusV2.fromKey(it.status) == QueryStatusV2.NEW }.toString(), g.danger, Modifier.weight(1f))
            KpiTile("ACTIVE", queries.count { QueryStatusV2.fromKey(it.status) in setOf(QueryStatusV2.INVESTIGATING, QueryStatusV2.PLANNED) }.toString(), g.warning, Modifier.weight(1f))
            KpiTile("DONE", queries.count { QueryStatusV2.fromKey(it.status) in setOf(QueryStatusV2.FIXED, QueryStatusV2.CLOSED) }.toString(), g.success, Modifier.weight(1f))
        }

        AdminSectionCard(borderColor = g.primary.copy(alpha = 0.45f)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("SUB-REGIONAL QUERY QUEUE (${clusters.size} clusters)", style = MaterialTheme.typography.labelSmall, color = g.primary)
                    Text("Linked to exact Device, Variant, Region, Sub-Region, ROM, Branch & Policy", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                }
                OutlinedButton(onClick = { showAddForm = !showAddForm }, modifier = Modifier.height(48.dp).testTag("admin_add_query_toggle")) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showAddForm) "Close" else "Log")
                }
            }

            if (showAddForm) {
                HorizontalDivider(color = g.borderSubtle)
                OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("Query Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("admin_query_title_input"), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = newDetails, onValueChange = { newDetails = it }, label = { Text("Details (offline keyword triage)") }, minLines = 2, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                val activeDevices = remember(devices) { devices.filter { !it.isArchived } }
                if (activeDevices.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeDevices.forEach { d ->
                            FilterChip(selected = newDevice == d.deviceId, onClick = { newDevice = d.deviceId }, label = { Text(d.displayName.ifBlank { d.modelSlug }) }, modifier = Modifier.height(48.dp))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = newDevice, onValueChange = { newDevice = it }, label = { Text("Device ID") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = newVariant, onValueChange = { newVariant = it }, label = { Text("Variant") }, singleLine = true, modifier = Modifier.weight(0.75f), shape = RoundedCornerShape(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = newRegion, onValueChange = { newRegion = it }, label = { Text("Region") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = newSubRegion, onValueChange = { newSubRegion = it }, label = { Text("Sub-Region") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = newRom, onValueChange = { newRom = it }, label = { Text("Regional ROM") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = newBranch, onValueChange = { newBranch = it }, label = { Text("Branch") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = newChannel, onValueChange = { newChannel = it }, label = { Text("Channel") }, singleLine = true, modifier = Modifier.weight(0.45f), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = newBuild, onValueChange = { newBuild = it }, label = { Text("Build String") }, singleLine = true, modifier = Modifier.weight(0.55f), shape = RoundedCornerShape(12.dp))
                }
                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) {
                            val draft = QueryItemV2(
                                queryId = "QRY-${(2100..9999).random()}",
                                title = newTitle.trim(),
                                details = newDetails.trim().ifBlank { "Logged by ${activeRole.label}" },
                                deviceId = newDevice.trim(),
                                variantId = newVariant.trim(),
                                regionPath = listOf(newRegion.trim(), newSubRegion.trim()).filter { it.isNotBlank() },
                                regionTag = newRegion.trim(),
                                subRegionTag = newSubRegion.trim(),
                                regionalRom = newRom.trim(),
                                branchTag = newBranch.trim(),
                                channel = newChannel.trim(),
                                buildString = newBuild.trim(),
                                status = QueryStatusV2.NEW.key,
                                createdAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
                            )
                            val tri = AdminOfflineEngines.triageQuery(draft, releases)
                            onAddQuery(
                                draft.copy(
                                    severity = tri.predictedSeverity,
                                    assignedTeam = tri.suggestedTeam,
                                    tags = tri.suggestedTags,
                                    linkedReleaseId = tri.matchedReleaseId
                                )
                            )
                            newTitle = ""
                            newDetails = ""
                            showAddForm = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_save_query_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = g.primary)
                ) { Text("Auto-Triage & Log Query", fontWeight = FontWeight.Bold) }
            }

            HorizontalDivider(color = g.borderSubtle)
            Text("STATUS", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(selected = statusFilter == "all", onClick = { statusFilter = "all" }, label = { Text("All") }, modifier = Modifier.height(48.dp))
                QueryStatusV2.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st.key,
                        onClick = { statusFilter = st.key },
                        label = { Text(st.label, maxLines = 1) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = g.primarySoft, selectedLabelColor = g.primary)
                    )
                }
            }
            if (regions.size > 1) {
                Text("REGION", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    regions.forEach { reg ->
                        FilterChip(selected = regionFilter == reg, onClick = { regionFilter = reg }, label = { Text(if (reg == "all") "ALL" else reg) }, modifier = Modifier.height(48.dp))
                    }
                }
            }
            Text("SEVERITY", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("all", "critical", "high", "medium", "low").forEach { sev ->
                    FilterChip(selected = severityFilter == sev, onClick = { severityFilter = sev }, label = { Text(sev.uppercase()) }, modifier = Modifier.height(48.dp))
                }
            }
        }

        if (filtered.isEmpty()) {
            AdminSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = g.success, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("No queries in queue", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                }
                Text("User Portal submissions appear here automatically tagged with exact Device, Variant, Region, Sub-Region, and Branch.", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
            }
        } else {
            clusters.forEach { (clusterKey, items) ->
                if (items.size > 1) {
                    Text("CLUSTER: $clusterKey (${items.size} reports)", style = MaterialTheme.typography.labelSmall, color = g.warning)
                }
                items.forEach { query ->
                    AdminQueryCardV2(
                        query = query,
                        releases = releases,
                        policy = policy,
                        activeRole = activeRole,
                        onSave = { updated ->
                            onUpdateQuery(updated)
                            ReleasePublisher.sendQueryReplyBroadcast(
                                context,
                                updated.queryId,
                                QueryStatusV2.fromKey(updated.status).label,
                                updated.resolutionNote.ifBlank { updated.responseNote }
                            )
                        }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminQueryCardV2(
    query: QueryItemV2,
    releases: List<ModularReleasePayload>,
    policy: RolloutPolicyRules,
    activeRole: TeamRole,
    onSave: (QueryItemV2) -> Unit
) {
    val g = LocalAdminGlass.current
    var statusExpanded by remember { mutableStateOf(false) }
    var releaseExpanded by remember { mutableStateOf(false) }
    var policyExpanded by remember { mutableStateOf(false) }
    var draftStatus by remember(query.queryId, query.status) { mutableStateOf(QueryStatusV2.fromKey(query.status).key) }
    var draftRelease by remember(query.queryId, query.linkedReleaseId) { mutableStateOf(query.linkedReleaseId) }
    var draftPolicy by remember(query.queryId, query.linkedPolicyId) { mutableStateOf(query.linkedPolicyId) }
    var draftResolution by remember(query.queryId, query.resolutionNote, query.responseNote) { mutableStateOf(query.resolutionNote.ifBlank { query.responseNote }) }
    val statusObj = QueryStatusV2.fromKey(draftStatus)

    val (sevFg, sevBg) = when (query.severity.lowercase()) {
        "critical", "high" -> g.danger to g.dangerSoft
        "medium" -> g.warning to g.warningSoft
        else -> g.teal to g.tealSoft
    }

    val scopePath = listOf(query.deviceId, query.variantId, query.regionTag, query.subRegionTag, query.regionalRom, query.branchTag)
        .filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Unscoped" }

    val sla = remember(query.severity, statusObj) {
        AdminEnterpriseEngines.assessSla(query.severity, statusObj, ageHours = if (statusObj == QueryStatusV2.NEW) 2 else 12)
    }
    val (slaFg, slaBg) = when {
        sla.isBreached -> g.danger to g.dangerSoft
        sla.isAtRisk -> g.warning to g.warningSoft
        else -> g.teal to g.tealSoft
    }

    AdminSectionCard(borderColor = sevFg.copy(alpha = 0.5f)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(query.queryId, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont), color = g.primary)
            StatusPill(query.severity.uppercase(), sevFg, sevBg)
            StatusPill(statusObj.label.uppercase(), g.primary, g.primarySoft)
            StatusPill(sla.label, slaFg, slaBg)
            if (query.channel.isNotBlank()) ChannelPill(query.channel)
        }
        Text(query.title, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
        Text(query.details, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
        Surface(color = g.codeBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
                "$scopePath\nBuild: ${query.buildString.ifBlank { "N/A" }} • Release: ${draftRelease.ifBlank { "None" }} • Policy: ${draftPolicy.ifBlank { "None" }}",
                modifier = Modifier.padding(8.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                color = g.textMuted
            )
        }
        OutlinedTextField(
            value = draftResolution,
            onValueChange = { draftResolution = it },
            label = { Text("Resolution / Response Note") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { statusExpanded = true }, modifier = Modifier.height(48.dp)) { Text(statusObj.label) }
            DropdownMenu(expanded = statusExpanded, onDismissRequest = { statusExpanded = false }) {
                QueryStatusV2.entries.forEach { st ->
                    DropdownMenuItem(text = { Text(st.label) }, onClick = { draftStatus = st.key; statusExpanded = false })
                }
            }
            OutlinedButton(onClick = { releaseExpanded = true }, modifier = Modifier.height(48.dp)) { Text("Link Build") }
            DropdownMenu(expanded = releaseExpanded, onDismissRequest = { releaseExpanded = false }) {
                DropdownMenuItem(text = { Text("Unlink") }, onClick = { draftRelease = ""; releaseExpanded = false })
                releases.forEach { rel ->
                    DropdownMenuItem(text = { Text("${rel.version} (${rel.channel})") }, onClick = { draftRelease = rel.releaseId; releaseExpanded = false })
                }
            }
            OutlinedButton(onClick = { policyExpanded = true }, modifier = Modifier.height(48.dp)) { Text("Link Policy") }
            DropdownMenu(expanded = policyExpanded, onDismissRequest = { policyExpanded = false }) {
                DropdownMenuItem(text = { Text("Unlink") }, onClick = { draftPolicy = ""; policyExpanded = false })
                policy.scopedPolicies.forEach { rule ->
                    DropdownMenuItem(text = { Text("${rule.policyId} (${rule.scopeType})") }, onClick = { draftPolicy = rule.policyId; policyExpanded = false })
                }
            }
            OutlinedButton(
                onClick = {
                    val hotfix = releases.firstOrNull { it.releaseType.equals("hotfix", true) || it.channel.equals("hotfix", true) }
                    draftRelease = hotfix?.releaseId ?: "hotfix-pending"
                    draftStatus = QueryStatusV2.PLANNED.key
                },
                modifier = Modifier.height(48.dp)
            ) { Text("Link Hotfix") }
            Button(
                onClick = {
                    onSave(
                        query.copy(
                            status = draftStatus,
                            linkedReleaseId = draftRelease,
                            linkedPolicyId = draftPolicy,
                            resolutionNote = draftResolution.trim(),
                            responseNote = draftResolution.trim(),
                            assignedTeam = activeRole.label
                        )
                    )
                },
                modifier = Modifier.height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = g.primary)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save & Reply")
            }
        }
    }
}
