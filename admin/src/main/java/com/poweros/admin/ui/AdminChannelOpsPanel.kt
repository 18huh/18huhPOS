package com.poweros.admin.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.poweros.admin.architecture.AdminEnterpriseEngines
import com.poweros.admin.architecture.ApplicationStatus
import com.poweros.admin.architecture.CanaryApplication
import com.poweros.admin.architecture.CanaryFormQuestion
import com.poweros.admin.architecture.ChannelControlConfig
import com.poweros.admin.architecture.ChannelLifecycleState
import com.poweros.admin.architecture.EnterpriseRole
import com.poweros.admin.architecture.QueryItemV2

/**
 * Always-accessible persistent Channel Controls (Stable, Beta, Canary + custom tracks)
 * with explicit ON/PAUSE/DRAIN/OFF switches, guided shutdown advisories,
 * Canary Application Form Builder, Applicant Review Queue, and Cohort-Bound Release gate.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminChannelOpsPanel(
    channelConfigs: List<ChannelControlConfig>,
    applications: List<CanaryApplication>,
    queries: List<QueryItemV2>,
    selectedCohortAppIds: Set<String>,
    activeEnterpriseRole: EnterpriseRole,
    onUpdateChannel: (ChannelControlConfig) -> Unit,
    onUpdateApplication: (CanaryApplication) -> Unit,
    onToggleSelectCohortApp: (String) -> Unit,
    onBindCohortToRelease: (Set<String>) -> Unit,
    onBroadcastChannelState: (ChannelControlConfig) -> Unit
) {
    val g = LocalAdminGlass.current
    var expandedChannelId by remember { mutableStateOf<String?>(null) }
    var showCanaryQueue by remember { mutableStateOf(false) }
    var newQuestionLabel by remember { mutableStateOf("") }
    var newQuestionType by remember { mutableStateOf("text") }
    var newQuestionRequired by remember { mutableStateOf(true) }
    var appFilter by remember { mutableStateOf("ALL") }
    var draftCohortId by remember { mutableStateOf("cohort-1") }
    val canKill = AdminEnterpriseEngines.canTriggerKillSwitch(activeEnterpriseRole)
    val canCohort = AdminEnterpriseEngines.canManageCohorts(activeEnterpriseRole)

    val criticalCrashes = remember(queries) {
        queries.count {
            it.severity.equals("critical", true) ||
                it.title.contains("bootloop", true) ||
                it.title.contains("crash", true)
        }
    }
    val approvedCount = remember(applications) {
        applications.count { it.statusEnum == ApplicationStatus.APPROVED }
    }

    AdminSectionCard(borderColor = g.primary.copy(alpha = 0.55f)) {
        Text("PERSISTENT CHANNEL CONTROLS (CANARY & BETA)", style = MaterialTheme.typography.labelSmall, color = g.primary)
        Text(
            "Explicit ON / PAUSE / DRAIN / OFF controls, shutdown advisories & Canary Application Gate.",
            style = MaterialTheme.typography.bodySmall,
            color = g.textMuted
        )

        channelConfigs.forEach { cfg ->
            val state = cfg.stateEnum
            val (fg, bg) = when (state) {
                ChannelLifecycleState.ON -> g.success to g.successSoft
                ChannelLifecycleState.PAUSE -> g.warning to g.warningSoft
                ChannelLifecycleState.DRAIN -> g.teal to g.tealSoft
                ChannelLifecycleState.OFF -> g.danger to g.dangerSoft
            }
            val advisory = AdminEnterpriseEngines.adviseChannelLifecycle(
                config = cfg,
                criticalCrashCount = if (cfg.channelId.equals("canary", true)) criticalCrashes else 0,
                approvedCohortSize = if (cfg.channelId.equals("canary", true)) approvedCount else 0
            )
            val isExpanded = expandedChannelId == cfg.channelId

            Surface(
                color = g.cardElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, fg.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cfg.displayName.ifBlank { cfg.channelId }, style = MaterialTheme.typography.titleMedium, color = g.textPrimary, fontWeight = FontWeight.SemiBold)
                            Text(
                                buildString {
                                    if (cfg.requireApplicationGate) append("App Gate ON • ")
                                    if (cfg.stopNewEnrollments) append("Enrollments Stopped • ")
                                    if (cfg.pauseNewDownloads) append("Downloads Paused • ")
                                    if (cfg.archiveRetired) append("Archived")
                                }.trimEnd(' ', '•').ifBlank { "Open track" },
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textMuted
                            )
                        }
                        StatusPill(state.label.uppercase(), fg, bg)
                    }

                    // Explicit ON / PAUSE / DRAIN / OFF lifecycle chips
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ChannelLifecycleState.entries.forEach { target ->
                            val isSelected = state == target
                            val restricted = (target == ChannelLifecycleState.OFF || target == ChannelLifecycleState.PAUSE) && !canKill
                            FilterChip(
                                selected = isSelected,
                                enabled = !restricted || isSelected,
                                onClick = {
                                    val updated = cfg.copy(
                                        lifecycleState = target.key,
                                        stopNewEnrollments = target == ChannelLifecycleState.DRAIN || target == ChannelLifecycleState.OFF || cfg.stopNewEnrollments && target == ChannelLifecycleState.PAUSE,
                                        pauseNewDownloads = target == ChannelLifecycleState.PAUSE || target == ChannelLifecycleState.OFF,
                                        archiveRetired = target == ChannelLifecycleState.OFF,
                                        shutdownNotice = if (target != ChannelLifecycleState.ON && cfg.shutdownNotice.isBlank()) advisory.suggestedUserNotice else cfg.shutdownNotice
                                    )
                                    onUpdateChannel(updated)
                                    onBroadcastChannelState(updated)
                                },
                                label = { Text(target.key, maxLines = 1) },
                                modifier = Modifier.height(48.dp).testTag("channel_state_${cfg.channelId}_${target.key.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = bg,
                                    selectedLabelColor = fg
                                )
                            )
                        }
                    }

                    if (advisory.severity != "OK") {
                        Surface(
                            color = if (advisory.severity == "CRITICAL") g.dangerSoft else g.warningSoft,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Advisory (${advisory.severity} → ${advisory.recommendedState.key}): ${advisory.reasons.first()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (advisory.severity == "CRITICAL") g.danger else g.warning,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { expandedChannelId = if (isExpanded) null else cfg.channelId },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("channel_configure_${cfg.channelId}")
                        ) { Text(if (isExpanded) "Hide Rules" else "Configure") }
                        if (cfg.channelId.equals("canary", true)) {
                            OutlinedButton(
                                onClick = { showCanaryQueue = !showCanaryQueue },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("canary_queue_toggle")
                            ) { Text("Applicants (${applications.size})") }
                        }
                    }

                    if (isExpanded) {
                        HorizontalDivider(color = g.borderSubtle)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Require Application Form Gate", style = MaterialTheme.typography.bodySmall, color = g.textPrimary)
                            Switch(
                                checked = cfg.requireApplicationGate,
                                onCheckedChange = { onUpdateChannel(cfg.copy(requireApplicationGate = it)) },
                                modifier = Modifier.testTag("gate_switch_${cfg.channelId}")
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Stop New Enrollments", style = MaterialTheme.typography.bodySmall, color = g.textPrimary)
                            Switch(checked = cfg.stopNewEnrollments, onCheckedChange = { onUpdateChannel(cfg.copy(stopNewEnrollments = it)) })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Pause New Downloads", style = MaterialTheme.typography.bodySmall, color = g.textPrimary)
                            Switch(checked = cfg.pauseNewDownloads, onCheckedChange = { onUpdateChannel(cfg.copy(pauseNewDownloads = it)) })
                        }
                        OutlinedTextField(
                            value = cfg.shutdownNotice,
                            onValueChange = { onUpdateChannel(cfg.copy(shutdownNotice = it)) },
                            label = { Text("User-Facing Status / Shutdown Notice") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )

                        // Custom Application Form Builder
                        if (cfg.requireApplicationGate) {
                            HorizontalDivider(color = g.borderSubtle)
                            Text("APPLICATION FORM BUILDER (${cfg.formQuestions.size})", style = MaterialTheme.typography.labelSmall, color = g.teal)
                            cfg.formQuestions.forEach { q ->
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("• [${q.fieldType}] ${q.label}", style = MaterialTheme.typography.bodySmall, color = g.textSecondary, modifier = Modifier.weight(1f))
                                    OutlinedButton(
                                        onClick = { onUpdateChannel(cfg.copy(formQuestions = cfg.formQuestions.filterNot { it.id == q.id })) },
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Del") }
                                }
                            }
                            OutlinedTextField(
                                value = newQuestionLabel,
                                onValueChange = { newQuestionLabel = it },
                                label = { Text("New Question Prompt") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("text", "multiline", "checkbox").forEach { t ->
                                    FilterChip(selected = newQuestionType == t, onClick = { newQuestionType = t }, label = { Text(t) }, modifier = Modifier.height(48.dp))
                                }
                                FilterChip(selected = newQuestionRequired, onClick = { newQuestionRequired = !newQuestionRequired }, label = { Text(if (newQuestionRequired) "Required" else "Optional") }, modifier = Modifier.height(48.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    val clean = newQuestionLabel.trim()
                                    if (clean.isNotBlank()) {
                                        val nextQ = CanaryFormQuestion(
                                            id = "q-${System.currentTimeMillis() % 100000}",
                                            label = clean,
                                            fieldType = newQuestionType,
                                            required = newQuestionRequired
                                        )
                                        onUpdateChannel(cfg.copy(formQuestions = cfg.formQuestions + nextQ))
                                        newQuestionLabel = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Add Form Question") }
                        }
                    }
                }
            }
        }

        // Canary Applicant Review Queue & Cohort-Bound Release
        if (showCanaryQueue) {
            HorizontalDivider(color = g.borderSubtle)
            val canaryCfg = channelConfigs.firstOrNull { it.channelId.equals("canary", true) }
            Text("CANARY APPLICANT REVIEW QUEUE", style = MaterialTheme.typography.labelSmall, color = g.teal)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                (listOf("ALL") + ApplicationStatus.entries.map { it.key }).forEach { k ->
                    FilterChip(selected = appFilter == k, onClick = { appFilter = k }, label = { Text(k) }, modifier = Modifier.height(48.dp))
                }
            }
            OutlinedTextField(
                value = draftCohortId,
                onValueChange = { draftCohortId = it },
                label = { Text("Cohort ID for Approved Testers") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            )
            val filteredApps = applications.filter { appFilter == "ALL" || it.statusEnum.key == appFilter }
            if (filteredApps.isEmpty()) {
                Text("No Canary applications match this filter yet.", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
            } else {
                filteredApps.forEach { app ->
                    val selectedForRelease = app.applicationId in selectedCohortAppIds
                    Surface(
                        color = g.codeBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (selectedForRelease) g.success else g.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${app.applicationId} • ${app.applicantHandle.ifBlank { "Anonymous" }}", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                                StatusPill(app.statusEnum.label.uppercase(), g.primary, g.primarySoft)
                            }
                            Text(
                                listOf(app.deviceId, app.variantId, app.branchTag, app.buildString, if (app.cohortId.isNotBlank()) "Cohort:${app.cohortId}" else "")
                                    .filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "No metadata attached" },
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textMuted
                            )
                            if (app.answers.isNotEmpty()) {
                                app.answers.forEach { (q, a) ->
                                    Text("$q: $a", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                ApplicationStatus.entries.forEach { nextStatus ->
                                    OutlinedButton(
                                        enabled = canCohort,
                                        onClick = {
                                            onUpdateApplication(
                                                app.copy(
                                                    status = nextStatus.key,
                                                    cohortId = if (nextStatus == ApplicationStatus.APPROVED) draftCohortId.trim().ifBlank { "cohort-1" } else app.cohortId
                                                )
                                            )
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) { Text(nextStatus.label) }
                                }
                                if (app.statusEnum == ApplicationStatus.APPROVED) {
                                    FilterChip(
                                        selected = selectedForRelease,
                                        onClick = { onToggleSelectCohortApp(app.applicationId) },
                                        label = { Text(if (selectedForRelease) "Selected for Build" else "Select for Build") },
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (canaryCfg != null) {
                val (gateOk, gateMsg) = AdminEnterpriseEngines.evaluateCanaryReleaseGate(canaryCfg, applications, selectedCohortAppIds)
                Text(gateMsg, style = MaterialTheme.typography.bodySmall, color = if (gateOk) g.success else g.warning)
                Button(
                    enabled = gateOk && canCohort,
                    onClick = { onBindCohortToRelease(selectedCohortAppIds) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bind_canary_cohort_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = g.primary)
                ) { Text("Bind Selected Cohort to Canary Release", fontWeight = FontWeight.Bold) }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
