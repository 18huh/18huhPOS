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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.architecture.ApplicationStatus
import com.example.core.architecture.ChannelControlConfig
import com.example.core.architecture.ChannelLifecycleState
import com.example.core.architecture.EnterprisePortalEngines
import com.example.core.architecture.UserCanaryApplicationState

/**
 * Plain-language channel status and Canary application gate cards for the User Portal.
 * Exposes zero internal developer controls and hardcodes zero devices or regions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserChannelGateCard(
    channels: List<ChannelControlConfig>,
    canaryAppState: UserCanaryApplicationState,
    onSubmitApplication: (handle: String, notes: String, agreementAccepted: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalUserGlass.current
    var activeApplyChannel by remember { mutableStateOf<ChannelControlConfig?>(null) }

    activeApplyChannel?.let { cfg ->
        CanaryApplicationDialog(
            config = cfg,
            onDismiss = { activeApplyChannel = null },
            onSubmit = { handle, notes, agreed ->
                onSubmitApplication(handle, notes, agreed)
                activeApplyChannel = null
            }
        )
    }

    FrostedCard(
        modifier = modifier.testTag("user_channel_gate_card"),
        accentBorder = g.info.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = g.info,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Channel Status & Access",
                    style = MaterialTheme.typography.titleMedium,
                    color = g.textPrimary
                )
            }
            GlassPill(
                text = canaryAppState.statusEnum.userLabel.uppercase(),
                color = when (canaryAppState.statusEnum) {
                    ApplicationStatus.APPROVED -> g.success
                    ApplicationStatus.PENDING -> g.warning
                    ApplicationStatus.WAITLISTED -> g.info
                    ApplicationStatus.REJECTED, ApplicationStatus.REVOKED -> g.danger
                    ApplicationStatus.NOT_APPLIED -> g.textMuted
                },
                containerColor = when (canaryAppState.statusEnum) {
                    ApplicationStatus.APPROVED -> g.successSoft
                    ApplicationStatus.PENDING -> g.warningSoft
                    ApplicationStatus.WAITLISTED -> g.infoSoft
                    ApplicationStatus.REJECTED, ApplicationStatus.REVOKED -> g.dangerSoft
                    ApplicationStatus.NOT_APPLIED -> g.cardElevated
                }
            )
        }

        channels.forEachIndexed { idx, config ->
            val gate = remember(config, canaryAppState) {
                EnterprisePortalEngines.evaluateUserChannelGate(config, canaryAppState)
            }
            val (fg, bg) = when {
                config.archiveRetired || config.stateEnum == ChannelLifecycleState.OFF -> g.danger to g.dangerSoft
                config.pauseNewDownloads || config.stateEnum == ChannelLifecycleState.PAUSE -> g.warning to g.warningSoft
                config.stateEnum == ChannelLifecycleState.DRAIN -> g.info to g.infoSoft
                gate.canDownload -> g.success to g.successSoft
                else -> g.accent to g.accentSoft
            }

            if (idx > 0) HorizontalDivider(color = g.borderSubtle)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_channel_status_${config.channelId}"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                gate.canDownload -> Icons.Default.CheckCircle
                                config.stateEnum == ChannelLifecycleState.OFF ||
                                    config.stateEnum == ChannelLifecycleState.PAUSE -> Icons.Default.Warning
                                else -> Icons.Default.Info
                            },
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = gate.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = g.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    GlassPill(text = gate.statusLabel.uppercase(), color = fg, containerColor = bg)
                }

                Text(
                    text = gate.headline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = g.textPrimary
                )
                Text(
                    text = gate.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary
                )

                if (config.requireApplicationGate && canaryAppState.statusEnum != ApplicationStatus.NOT_APPLIED) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GlassPill(
                            text = "Application: ${canaryAppState.statusEnum.userLabel}",
                            color = fg,
                            containerColor = bg
                        )
                        if (canaryAppState.cohortId.isNotBlank()) {
                            GlassPill(
                                text = "Cohort ${canaryAppState.cohortId}",
                                color = g.info,
                                containerColor = g.infoSoft
                            )
                        }
                    }
                }

                if (config.shutdownNotice.isNotBlank() &&
                    (config.archiveRetired ||
                        config.stateEnum == ChannelLifecycleState.OFF ||
                        config.stateEnum == ChannelLifecycleState.DRAIN ||
                        config.stateEnum == ChannelLifecycleState.PAUSE)
                ) {
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = config.shutdownNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = fg,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (gate.canApply) {
                    OutlinedButton(
                        onClick = { activeApplyChannel = config },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("apply_channel_${config.channelId}_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Apply for ${gate.displayName} Access", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CanaryApplicationDialog(
    config: ChannelControlConfig,
    onDismiss: () -> Unit,
    onSubmit: (handle: String, notes: String, agreementAccepted: Boolean) -> Unit
) {
    val g = LocalUserGlass.current
    var handle by remember { mutableStateOf("") }
    val textAnswers = remember { mutableStateMapOf<String, String>() }
    val checkAnswers = remember { mutableStateMapOf<String, Boolean>() }
    var formError by remember { mutableStateOf<String?>(null) }

    val questions = remember(config.formQuestions) {
        config.formQuestions.ifEmpty {
            listOf(
                com.example.core.architecture.CanaryFormQuestion(
                    id = "q-default-notes",
                    label = "Testing experience and backup confirmation notes",
                    fieldType = "multiline",
                    required = true
                ),
                com.example.core.architecture.CanaryFormQuestion(
                    id = "q-default-agree",
                    label = "I understand pre-release builds may contain issues and keep backups.",
                    fieldType = "checkbox",
                    required = true
                )
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Apply for ${config.displayName.ifBlank { config.channelId }}",
                style = MaterialTheme.typography.titleLarge,
                color = g.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Responses are automatically redacted on-device to remove emails, IPs, paths, tokens, and device IDs before sending.",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary
                )

                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("Display handle (no email required)") },
                    placeholder = { Text("e.g., tester-01") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("canary_apply_handle_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                questions.forEach { q ->
                    if (q.fieldType.equals("checkbox", ignoreCase = true)) {
                        val checked = checkAnswers[q.id] == true
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { checkAnswers[q.id] = it },
                                modifier = Modifier.testTag("canary_q_${q.id}")
                            )
                            Text(
                                text = q.label + if (q.required) " *" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        val isMulti = q.fieldType.equals("multiline", ignoreCase = true)
                        OutlinedTextField(
                            value = textAnswers[q.id].orEmpty(),
                            onValueChange = { textAnswers[q.id] = it },
                            label = { Text(q.label + if (q.required) " *" else "") },
                            singleLine = !isMulti,
                            minLines = if (isMulti) 2 else 1,
                            maxLines = if (isMulti) 4 else 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("canary_q_${q.id}"),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                if (!formError.isNullOrBlank()) {
                    Text(
                        text = formError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = g.danger
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val missingRequired = questions.firstOrNull { q ->
                        if (!q.required) false
                        else if (q.fieldType.equals("checkbox", ignoreCase = true)) checkAnswers[q.id] != true
                        else textAnswers[q.id].orEmpty().isBlank()
                    }
                    if (missingRequired != null) {
                        formError = "Please complete all required fields."
                        return@Button
                    }
                    val scrubbedHandle = EnterprisePortalEngines.scrubPii(handle.trim()).ifBlank { "community-tester" }
                    val scrubbedNotes = questions
                        .filterNot { it.fieldType.equals("checkbox", ignoreCase = true) }
                        .joinToString("\n") { q ->
                            "${q.label}: ${EnterprisePortalEngines.scrubPii(textAnswers[q.id].orEmpty().trim())}"
                        }
                    val allChecksAccepted = questions
                        .filter { it.fieldType.equals("checkbox", ignoreCase = true) }
                        .all { !it.required || checkAnswers[it.id] == true }
                    onSubmit(scrubbedHandle, scrubbedNotes, allChecksAccepted)
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("canary_apply_submit_button"),
                colors = ButtonDefaults.buttonColors(containerColor = g.accent)
            ) {
                Text("Submit Application")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
