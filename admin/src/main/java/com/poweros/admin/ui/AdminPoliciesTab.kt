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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.gson.GsonBuilder
import com.poweros.admin.architecture.AdminOfflineEngines
import com.poweros.admin.architecture.BranchSwitchRule
import com.poweros.admin.architecture.ConfigurableChannelDef
import com.poweros.admin.architecture.PolicyScopeType
import com.poweros.admin.architecture.RolloutPolicyRules
import com.poweros.admin.architecture.ScopedPolicyRule
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPoliciesTab(
    policy: RolloutPolicyRules,
    onSavePolicy: (RolloutPolicyRules) -> Unit
) {
    val g = LocalAdminGlass.current
    val context = LocalContext.current
    val gson = remember { GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create() }

    var waveTargetsCsv by remember(policy.waveTargets) { mutableStateOf(policy.waveTargets.joinToString(", ")) }
    var minBatteryText by remember(policy.prerequisites.minBatteryPercent) { mutableStateOf(policy.prerequisites.minBatteryPercent.toString()) }
    var minStorageText by remember(policy.prerequisites.minFreeStorageMb) { mutableStateOf(policy.prerequisites.minFreeStorageMb.toString()) }
    var releaseTypesCsv by remember(policy.configurableReleaseTypes) { mutableStateOf(policy.configurableReleaseTypes.joinToString(", ")) }
    var emergencyPause by remember(policy.emergencyPauseActive) { mutableStateOf(policy.emergencyPauseActive) }

    // Configurable channels
    var newChannelId by remember { mutableStateOf("") }
    var newChannelLabel by remember { mutableStateOf("") }
    var newChannelSoak by remember { mutableStateOf("24") }
    var newChannelOptIn by remember { mutableStateOf(false) }

    // Scoped policy inheritance rule editor
    var ruleId by remember { mutableStateOf("") }
    var ruleScope by remember { mutableStateOf(PolicyScopeType.GLOBAL) }
    var ruleScopeKey by remember { mutableStateOf("") }
    var ruleChannelsCsv by remember { mutableStateOf("") }
    var ruleStagedPct by remember { mutableStateOf("100") }
    var ruleSoakHours by remember { mutableStateOf("24") }
    var ruleMinFrom by remember { mutableStateOf("0") }
    var ruleMaxJump by remember { mutableStateOf("0") }
    var ruleBranchSwitch by remember { mutableStateOf(BranchSwitchRule.ALLOW) }
    var ruleAllowDowngrade by remember { mutableStateOf(false) }
    var ruleAllowRegionsCsv by remember { mutableStateOf("") }
    var ruleBlockRegionsCsv by remember { mutableStateOf("") }
    var ruleHoldPaused by remember { mutableStateOf(false) }
    var ruleHoldReason by remember { mutableStateOf("") }
    var ruleWindowStart by remember { mutableStateOf("") }
    var ruleWindowEnd by remember { mutableStateOf("") }

    var previewJson by remember { mutableStateOf<String?>(null) }
    var pendingExportJson by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null && pendingExportJson.isNotBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingExportJson.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Policy JSON exported", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Export failed: ${it.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val issues = AdminOfflineEngines.validatePolicies(policy)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiTile("CHANNELS", policy.configurableChannels.size.toString(), g.primary, Modifier.weight(1f))
            KpiTile("POLICIES", policy.scopedPolicies.size.toString(), g.teal, Modifier.weight(1f))
            KpiTile("CONFLICTS", issues.count { it.severity == "ERROR" }.toString(), if (issues.any { it.severity == "ERROR" }) g.danger else g.success, Modifier.weight(1f))
        }

        // Global Baseline
        AdminSectionCard(borderColor = if (emergencyPause) g.danger else g.primary.copy(alpha = 0.45f)) {
            Text("GLOBAL UPGRADE POLICY BASELINE", style = MaterialTheme.typography.labelSmall, color = g.primary)
            Text("Inheritance order: Global → Brand → Region/Sub-Region → Device Model → Variant Override", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Emergency Global Pause", style = MaterialTheme.typography.bodyMedium, color = if (emergencyPause) g.danger else g.textPrimary)
                    Text("Halts all downloads across every device and channel", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                }
                Switch(checked = emergencyPause, onCheckedChange = { emergencyPause = it })
            }
            OutlinedTextField(value = waveTargetsCsv, onValueChange = { waveTargetsCsv = it }, label = { Text("Staged Wave Targets (%) CSV") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            OutlinedTextField(value = releaseTypesCsv, onValueChange = { releaseTypesCsv = it }, label = { Text("Configurable Release Types CSV") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = minBatteryText, onValueChange = { minBatteryText = it }, label = { Text("Min Battery %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = minStorageText, onValueChange = { minStorageText = it }, label = { Text("Min Storage MB") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
            }
            Button(
                onClick = {
                    val waves = waveTargetsCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..100 }.sorted().ifEmpty { listOf(1, 5, 25, 50, 100) }
                    val types = releaseTypesCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct()
                    val updated = policy.copy(
                        updatedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()),
                        waveTargets = waves,
                        configurableReleaseTypes = types.ifEmpty { listOf("full", "incremental", "delta", "hotfix", "rollback") },
                        prerequisites = policy.prerequisites.copy(
                            minBatteryPercent = (minBatteryText.toIntOrNull() ?: 35).coerceIn(5, 100),
                            minFreeStorageMb = (minStorageText.toIntOrNull() ?: 1024).coerceAtLeast(100)
                        ),
                        emergencyPauseActive = emergencyPause
                    )
                    onSavePolicy(updated)
                    Toast.makeText(context, "Global policy saved", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("policy_save_global_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = g.primary)
            ) { Text("Save Global Policy", fontWeight = FontWeight.Bold) }
        }

        // Configurable Channels
        AdminSectionCard {
            Text("CONFIGURABLE RELEASE CHANNELS", style = MaterialTheme.typography.labelSmall, color = g.teal)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = newChannelId, onValueChange = { newChannelId = it }, label = { Text("Channel ID") }, singleLine = true, modifier = Modifier.weight(0.45f), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = newChannelLabel, onValueChange = { newChannelLabel = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.weight(0.55f), shape = RoundedCornerShape(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = newChannelSoak, onValueChange = { newChannelSoak = it }, label = { Text("Default Soak (h)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.5f), shape = RoundedCornerShape(12.dp))
                Text("Opt-In", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                Switch(checked = newChannelOptIn, onCheckedChange = { newChannelOptIn = it })
            }
            OutlinedButton(
                onClick = {
                    val cid = newChannelId.trim().lowercase().replace(" ", "_")
                    if (cid.isNotBlank()) {
                        val def = ConfigurableChannelDef(
                            channelId = cid,
                            displayName = newChannelLabel.trim().ifBlank { cid },
                            requiresOptIn = newChannelOptIn,
                            defaultSoakHours = (newChannelSoak.toIntOrNull() ?: 24).coerceAtLeast(0)
                        )
                        onSavePolicy(policy.copy(configurableChannels = policy.configurableChannels.filterNot { it.channelId == cid } + def))
                        newChannelId = ""
                        newChannelLabel = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Add / Update Channel") }
            if (policy.configurableChannels.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    policy.configurableChannels.forEach { ch ->
                        StatusPill(
                            "${ch.displayName} (${ch.defaultSoakHours}h${if (ch.requiresOptIn) ", Opt-In" else ""})",
                            g.teal,
                            g.tealSoft
                        )
                    }
                }
            }
        }

        // Scoped Policy Rule Builder (4-tier inheritance)
        AdminSectionCard {
            Text("SCOPED POLICY RULE (INHERITANCE OVERRIDE)", style = MaterialTheme.typography.labelSmall, color = g.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PolicyScopeType.entries.forEach { s ->
                    FilterChip(selected = ruleScope == s, onClick = { ruleScope = s }, label = { Text(s.label, maxLines = 1) }, modifier = Modifier.height(48.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = ruleId, onValueChange = { ruleId = it }, label = { Text("Policy ID *") }, singleLine = true, modifier = Modifier.weight(0.45f), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = ruleScopeKey, onValueChange = { ruleScopeKey = it }, label = { Text("Scope Key") }, placeholder = { Text("brand/region/device/variant") }, singleLine = true, modifier = Modifier.weight(0.55f), shape = RoundedCornerShape(12.dp))
            }
            OutlinedTextField(value = ruleChannelsCsv, onValueChange = { ruleChannelsCsv = it }, label = { Text("Allowed Channels CSV (Opt)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = ruleStagedPct, onValueChange = { ruleStagedPct = it }, label = { Text("Max Wave %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = ruleSoakHours, onValueChange = { ruleSoakHours = it }, label = { Text("Soak (h)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = ruleMinFrom, onValueChange = { ruleMinFrom = it }, label = { Text("Min From Code") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = ruleMaxJump, onValueChange = { ruleMaxJump = it }, label = { Text("Max Version Jump") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
            }
            Text("BRANCH-SWITCH RULE", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BranchSwitchRule.entries.forEach { br ->
                    FilterChip(selected = ruleBranchSwitch == br, onClick = { ruleBranchSwitch = br }, label = { Text(br.label) }, modifier = Modifier.height(48.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = ruleAllowRegionsCsv, onValueChange = { ruleAllowRegionsCsv = it }, label = { Text("Allow Regions CSV") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = ruleBlockRegionsCsv, onValueChange = { ruleBlockRegionsCsv = it }, label = { Text("Block Regions CSV") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = ruleWindowStart, onValueChange = { ruleWindowStart = it }, label = { Text("Window Start (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = ruleWindowEnd, onValueChange = { ruleWindowEnd = it }, label = { Text("Window End") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Allow Downgrade", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                Switch(checked = ruleAllowDowngrade, onCheckedChange = { ruleAllowDowngrade = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Hold / Pause Toggle", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                Switch(checked = ruleHoldPaused, onCheckedChange = { ruleHoldPaused = it })
            }
            if (ruleHoldPaused) {
                OutlinedTextField(value = ruleHoldReason, onValueChange = { ruleHoldReason = it }, label = { Text("Hold Reason") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            }
            Button(
                onClick = {
                    val pid = ruleId.trim().ifBlank { "pol-${System.currentTimeMillis() % 10000}" }
                    val newRule = ScopedPolicyRule(
                        policyId = pid,
                        scopeType = ruleScope.key,
                        scopeKey = ruleScopeKey.trim(),
                        channels = ruleChannelsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                        stagedPercent = ruleStagedPct.toIntOrNull(),
                        soakHours = ruleSoakHours.toIntOrNull(),
                        minFromVersionCode = ruleMinFrom.toIntOrNull(),
                        maxVersionJump = ruleMaxJump.toIntOrNull(),
                        branchSwitchPolicy = ruleBranchSwitch.key,
                        allowDowngrade = ruleAllowDowngrade,
                        allowedRegions = ruleAllowRegionsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                        blockedRegions = ruleBlockRegionsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                        holdPaused = ruleHoldPaused,
                        holdReason = ruleHoldReason.trim(),
                        availabilityWindowStart = ruleWindowStart.trim(),
                        availabilityWindowEnd = ruleWindowEnd.trim()
                    )
                    val candidate = policy.copy(scopedPolicies = policy.scopedPolicies.filterNot { it.policyId == pid } + newRule)
                    val ruleIssues = AdminOfflineEngines.validatePolicies(candidate)
                    if (ruleIssues.any { it.severity == "ERROR" }) {
                        Toast.makeText(context, ruleIssues.first { it.severity == "ERROR" }.message, Toast.LENGTH_LONG).show()
                    } else {
                        onSavePolicy(candidate)
                        ruleId = ""
                        ruleScopeKey = ""
                        Toast.makeText(context, "Saved scoped policy $pid", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("policy_add_rule_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = g.primary)
            ) { Text("Save Policy Rule", fontWeight = FontWeight.Bold) }
        }

        if (issues.isNotEmpty()) {
            AdminSectionCard(borderColor = g.danger) {
                Text("POLICY VALIDATION (${issues.size})", style = MaterialTheme.typography.labelSmall, color = g.danger)
                issues.forEach { issue ->
                    Text("[${issue.severity}] ${issue.message}", style = MaterialTheme.typography.bodySmall, color = if (issue.severity == "ERROR") g.danger else g.warning)
                }
            }
        }

        policy.scopedPolicies.forEach { rule ->
            AdminSectionCard(borderColor = if (rule.holdPaused) g.warning else null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(rule.policyId, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                    StatusPill("${rule.scopeType.uppercase()}: ${rule.scopeKey.ifBlank { "*" }}", g.primary, g.primarySoft)
                }
                Text(
                    "Wave cap: ${rule.stagedPercent ?: 100}% • Soak: ${rule.soakHours ?: 24}h • Branch switch: ${rule.branchSwitchPolicy.ifBlank { "allow" }}" +
                        (if (rule.holdPaused) " • HOLD" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            ruleId = rule.policyId
                            ruleScope = PolicyScopeType.fromKey(rule.scopeType)
                            ruleScopeKey = rule.scopeKey
                            ruleChannelsCsv = rule.channels.joinToString(", ")
                            ruleStagedPct = rule.stagedPercent?.toString().orEmpty()
                            ruleSoakHours = rule.soakHours?.toString().orEmpty()
                            ruleMinFrom = rule.minFromVersionCode?.toString().orEmpty()
                            ruleMaxJump = rule.maxVersionJump?.toString().orEmpty()
                            ruleBranchSwitch = BranchSwitchRule.fromKey(rule.branchSwitchPolicy)
                            ruleAllowDowngrade = rule.allowDowngrade ?: false
                            ruleAllowRegionsCsv = rule.allowedRegions.joinToString(", ")
                            ruleBlockRegionsCsv = rule.blockedRegions.joinToString(", ")
                            ruleHoldPaused = rule.holdPaused
                            ruleHoldReason = rule.holdReason
                            ruleWindowStart = rule.availabilityWindowStart
                            ruleWindowEnd = rule.availabilityWindowEnd
                        },
                        modifier = Modifier.height(48.dp)
                    ) { Text("Edit") }
                    OutlinedButton(
                        onClick = { onSavePolicy(policy.copy(scopedPolicies = policy.scopedPolicies.filterNot { it.policyId == rule.policyId })) },
                        modifier = Modifier.height(48.dp)
                    ) { Text("Remove") }
                }
            }
        }

        AdminSectionCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { previewJson = gson.toJson(policy) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Preview JSON") }
                OutlinedButton(onClick = {
                    pendingExportJson = gson.toJson(policy)
                    exportLauncher.launch("rollout-rules.json")
                }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Export Policy") }
            }
            previewJson?.let { json ->
                HorizontalDivider(color = g.borderSubtle)
                Surface(color = g.codeBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(json, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont), color = g.textPrimary)
                        OutlinedButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("rollout-rules.json", json))
                            Toast.makeText(context, "Copied policy JSON", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.height(48.dp)) { Text("Copy") }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}
