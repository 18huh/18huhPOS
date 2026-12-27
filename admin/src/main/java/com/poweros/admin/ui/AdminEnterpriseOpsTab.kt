package com.poweros.admin.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.google.gson.GsonBuilder
import com.poweros.admin.architecture.AdminEnterpriseEngines
import com.poweros.admin.architecture.ApprovalGateRecord
import com.poweros.admin.architecture.CanaryApplicationsDocument
import com.poweros.admin.architecture.ChannelControlConfig
import com.poweros.admin.architecture.ChannelStatesDocument
import com.poweros.admin.architecture.EnterpriseRole
import com.poweros.admin.architecture.GateDecision
import com.poweros.admin.architecture.GovernanceDocument
import com.poweros.admin.architecture.OrgWorkspace
import com.poweros.admin.architecture.ReleaseTrain
import com.poweros.admin.architecture.WorkspacesDocument
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Enterprise Release Department Console embedded in Dev Ops:
 * Multi-team workspace isolation, Executive Go/No-Go sign-off gates,
 * Release Train scheduling, Stop-the-Line authority, and JSON exports for 18huhPOS.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminEnterpriseOpsPanel(
    workspaces: List<OrgWorkspace>,
    activeWorkspaceId: String,
    activeEnterpriseRole: EnterpriseRole,
    channelConfigs: List<ChannelControlConfig>,
    releaseTrains: List<ReleaseTrain>,
    approvalGates: List<ApprovalGateRecord>,
    onSelectWorkspace: (OrgWorkspace) -> Unit,
    onCreateWorkspace: (OrgWorkspace) -> Unit,
    onSelectEnterpriseRole: (EnterpriseRole) -> Unit,
    onAddTrain: (ReleaseTrain) -> Unit,
    onSaveGate: (ApprovalGateRecord) -> Unit,
    onEmergencyStopTheLine: () -> Unit,
    onBuildExportPayload: (String) -> String
) {
    val g = LocalAdminGlass.current
    val context = LocalContext.current
    val gson = remember { GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create() }

    var wsName by remember { mutableStateOf("") }
    var wsRepo by remember { mutableStateOf("18huh/18huhPOS") }
    var wsBrand by remember { mutableStateOf("") }
    var trainName by remember { mutableStateOf("") }
    var trainFreeze by remember { mutableStateOf("") }
    var trainSoak by remember { mutableStateOf("48") }
    var gateReleaseId by remember { mutableStateOf("rel-next") }
    var exportPreview by remember { mutableStateOf<Pair<String, String>?>(null) }

    val activeGate = remember(approvalGates, gateReleaseId) {
        approvalGates.firstOrNull { it.releaseId == gateReleaseId }
            ?: ApprovalGateRecord(releaseId = gateReleaseId, workspaceId = activeWorkspaceId)
    }

    val canSignGo = AdminEnterpriseEngines.canSignOffGoNoGo(activeEnterpriseRole)
    val canKill = AdminEnterpriseEngines.canTriggerKillSwitch(activeEnterpriseRole)
    val canTrains = AdminEnterpriseEngines.canManageTrains(activeEnterpriseRole)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Multi-Team / Multi-ROM Workspace Switcher
        AdminSectionCard(borderColor = g.primary.copy(alpha = 0.5f)) {
            Text("MULTI-TEAM WORKSPACES (ISOLATED TENANTS)", style = MaterialTheme.typography.labelSmall, color = g.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                workspaces.forEach { ws ->
                    FilterChip(
                        selected = ws.workspaceId == activeWorkspaceId,
                        onClick = { onSelectWorkspace(ws) },
                        label = { Text(ws.displayName, maxLines = 1) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = wsName, onValueChange = { wsName = it }, label = { Text("New Workspace Name") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = wsBrand, onValueChange = { wsBrand = it }, label = { Text("Brand Tag") }, singleLine = true, modifier = Modifier.weight(0.65f), shape = RoundedCornerShape(10.dp))
            }
            OutlinedTextField(value = wsRepo, onValueChange = { wsRepo = it }, label = { Text("Repository Binding (owner/repo)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedButton(
                onClick = {
                    val clean = wsName.trim()
                    if (clean.isNotBlank()) {
                        val id = clean.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-')
                        onCreateWorkspace(
                            OrgWorkspace(
                                workspaceId = id.ifBlank { "ws-${System.currentTimeMillis() % 10000}" },
                                displayName = clean,
                                repoFull = wsRepo.trim().ifBlank { "18huh/18huhPOS" },
                                branch = "main",
                                brandingTag = wsBrand.trim()
                            )
                        )
                        wsName = ""
                        wsBrand = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Create Isolated Workspace") }
        }

        // Enterprise Role Hierarchy & Kill-Switch
        AdminSectionCard(borderColor = g.danger.copy(alpha = 0.45f)) {
            Text("EXECUTIVE CONSOLE & ROLE AUTHORITY", style = MaterialTheme.typography.labelSmall, color = g.teal)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EnterpriseRole.entries.forEach { role ->
                    FilterChip(
                        selected = activeEnterpriseRole == role,
                        onClick = { onSelectEnterpriseRole(role) },
                        label = { Text(role.shortLabel) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            Text("Active Role: ${activeEnterpriseRole.label}", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            Button(
                enabled = canKill,
                onClick = onEmergencyStopTheLine,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("stop_the_line_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = g.danger)
            ) { Text("Stop the Line (Pause Beta & Canary)", fontWeight = FontWeight.Bold) }
        }

        // Release Trains
        AdminSectionCard {
            Text("RELEASE TRAINS (${releaseTrains.size})", style = MaterialTheme.typography.labelSmall, color = g.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = trainName, onValueChange = { trainName = it }, label = { Text("Train Name") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = trainFreeze, onValueChange = { trainFreeze = it }, label = { Text("Freeze YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = trainSoak, onValueChange = { trainSoak = it }, label = { Text("Soak (h)") }, singleLine = true, modifier = Modifier.weight(0.5f), shape = RoundedCornerShape(10.dp))
                OutlinedButton(
                    enabled = canTrains,
                    onClick = {
                        if (trainName.isNotBlank()) {
                            onAddTrain(
                                ReleaseTrain(
                                    trainId = "TRN-${System.currentTimeMillis() % 10000}",
                                    workspaceId = activeWorkspaceId,
                                    name = trainName.trim(),
                                    codeFreezeDate = trainFreeze.trim(),
                                    soakHours = (trainSoak.toIntOrNull() ?: 48).coerceAtLeast(0),
                                    targetChannels = channelConfigs.map { it.channelId }
                                )
                            )
                            trainName = ""
                            trainFreeze = ""
                        }
                    },
                    modifier = Modifier.weight(0.5f).height(48.dp)
                ) { Text("Add Train") }
            }
            releaseTrains.forEach { t ->
                Text("• ${t.name} • Freeze: ${t.codeFreezeDate.ifBlank { "TBD" }} • Soak: ${t.soakHours}h", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
        }

        // Go / No-Go Approval Gate
        AdminSectionCard {
            Text("GO / NO-GO PRE-PUBLISH CHECKLIST", style = MaterialTheme.typography.labelSmall, color = g.teal)
            OutlinedTextField(value = gateReleaseId, onValueChange = { gateReleaseId = it }, label = { Text("Release ID") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            activeGate.checklist.forEach { (key, checked) ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(key.replace(Regex("([A-Z])"), " $1").replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = g.textPrimary)
                    Switch(
                        checked = checked,
                        onCheckedChange = { next ->
                            val nextMap = activeGate.checklist.toMutableMap().apply { put(key, next) }
                            onSaveGate(activeGate.copy(checklist = nextMap, updatedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())))
                        }
                    )
                }
            }
            Text("Decision: ${activeGate.finalDecision} • Sign-offs: ${activeGate.signOffs.size}", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
            val allChecked = activeGate.checklist.values.all { it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    enabled = canSignGo && allChecked,
                    onClick = {
                        val nextSignOffs = activeGate.signOffs.toMutableMap().apply {
                            put(activeEnterpriseRole.key, SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()))
                        }
                        onSaveGate(activeGate.copy(signOffs = nextSignOffs, finalDecision = GateDecision.GO.key))
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = g.success)
                ) { Text("Approve GO") }
                OutlinedButton(
                    enabled = canKill,
                    onClick = {
                        val nextSignOffs = activeGate.signOffs.toMutableMap().apply {
                            put(activeEnterpriseRole.key, "NO_GO")
                        }
                        onSaveGate(activeGate.copy(signOffs = nextSignOffs, finalDecision = GateDecision.NO_GO.key))
                    },
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Hold NO-GO") }
            }
        }

        // 18huhPOS Enterprise JSON Export Helpers
        AdminSectionCard {
            Text("18huhPOS ENTERPRISE JSON EXPORTS", style = MaterialTheme.typography.labelSmall, color = g.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("channel-states.json", "canary-applications.json", "workspaces.json", "approval-gates.json").forEach { name ->
                    OutlinedButton(
                        onClick = { exportPreview = name to onBuildExportPayload(name) },
                        modifier = Modifier.height(48.dp)
                    ) { Text(name.removeSuffix(".json")) }
                }
            }
            exportPreview?.let { (name, json) ->
                HorizontalDivider(color = g.borderSubtle)
                Surface(color = g.codeBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(name, style = MaterialTheme.typography.labelSmall, color = g.teal)
                        Text(json.take(1800), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont), color = g.textPrimary)
                        OutlinedButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText(name, json))
                            Toast.makeText(context, "Copied $name", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.height(48.dp)) { Text("Copy JSON") }
                    }
                }
            }
        }
    }
}
