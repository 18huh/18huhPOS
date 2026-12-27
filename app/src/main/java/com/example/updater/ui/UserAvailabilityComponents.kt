package com.example.updater.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.architecture.AvailabilityEvaluation
import com.example.core.architecture.AvailabilityStatus
import com.example.core.architecture.ConfigurableChannelDef
import com.example.core.architecture.DeviceProfile
import com.example.core.architecture.DeviceVariant
import com.example.core.architecture.ModularReleasePayload
import com.example.core.architecture.RegionNode

@Composable
fun CatalogLoadingSkeleton(modifier: Modifier = Modifier) {
    val g = LocalUserGlass.current
    val transition = rememberInfiniteTransition(label = "catalog_shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "shimmer_alpha"
    )
    FrostedCard(modifier = modifier, padding = 16.dp) {
        Text("Checking available updates…", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
        repeat(3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (it == 2) 0.68f else 1f)
                    .height(14.dp)
                    .alpha(alpha)
                    .clip(RoundedCornerShape(8.dp))
                    .background(g.cardElevated)
            )
        }
    }
}

@Composable
fun QuickActionsGrid(
    onCheckUpdates: () -> Unit,
    onViewChangelog: () -> Unit,
    onTrackQuery: () -> Unit,
    onChannelPrefs: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickActionButton("Check Updates", Icons.Default.Refresh, onCheckUpdates, "quick_action_check", Modifier.weight(1f))
            QuickActionButton("View Changelog", Icons.Default.CheckCircle, onViewChangelog, "quick_action_changelog", Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickActionButton("Track My Query", Icons.Default.Info, onTrackQuery, "quick_action_track_query", Modifier.weight(1f))
            QuickActionButton("Channel Prefs", Icons.Default.Settings, onChannelPrefs, "quick_action_channel_prefs", Modifier.weight(1f))
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val g = LocalUserGlass.current
    Surface(
        onClick = onClick,
        color = g.cardElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, g.borderSubtle),
        modifier = modifier.height(52.dp).testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = g.accent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * 100% Dynamic Query-Driven Selection Card — zero hardcoded devices, regions, or branches.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DynamicQuerySelectorCard(
    devices: List<DeviceProfile>,
    selectedDevice: DeviceProfile?,
    selectedVariant: DeviceVariant?,
    selectedRegion: String,
    selectedSubRegion: String,
    selectedRom: String,
    selectedBranch: String,
    currentBuildText: String,
    onPickDevice: () -> Unit,
    onSelectVariant: (String) -> Unit,
    onRegionChanged: (String) -> Unit,
    onSubRegionChanged: (String) -> Unit,
    onRomChanged: (String) -> Unit,
    onBranchChanged: (String) -> Unit,
    onBuildChanged: (String) -> Unit
) {
    val g = LocalUserGlass.current
    val topRegions = selectedVariant?.regionHierarchy.orEmpty()
    val subRegions = topRegions.firstOrNull { it.code.equals(selectedRegion, true) || it.label.equals(selectedRegion, true) }?.children.orEmpty()
    val branches = selectedVariant?.branches?.filter { !it.archived }.orEmpty()

    FrostedCard(padding = 16.dp) {
        Text("EXACT DEVICE & REGION SELECTION", style = MaterialTheme.typography.labelSmall, color = g.accent)
        Text(
            "Populated dynamically from the live 18huhPOS registry. Enter custom values anytime if your device is not listed yet.",
            style = MaterialTheme.typography.bodySmall,
            color = g.textMuted
        )

        if (devices.isNotEmpty()) {
            OutlinedButton(
                onClick = onPickDevice,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("query_device_picker_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(selectedDevice?.displayName ?: "Choose Registered Device", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (selectedDevice != null && selectedDevice.variants.isNotEmpty()) {
            Text("VARIANT", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                selectedDevice.variants.forEach { v ->
                    FilterChip(
                        selected = selectedVariant?.variantId == v.variantId,
                        onClick = { onSelectVariant(v.variantId) },
                        label = { Text(v.label.ifBlank { v.variantId }) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        if (topRegions.isNotEmpty()) {
            Text("REGION", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                topRegions.forEach { node ->
                    FilterChip(
                        selected = selectedRegion.equals(node.code, true),
                        onClick = {
                            if (!selectedRegion.equals(node.code, true)) {
                                onSubRegionChanged("")
                            }
                            onRegionChanged(node.code)
                            if (node.romTag.isNotBlank()) onRomChanged(node.romTag)
                        },
                        label = { Text(node.label.ifBlank { node.code }) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        if (subRegions.isNotEmpty()) {
            Text("SUB-REGION", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                subRegions.forEach { node: RegionNode ->
                    FilterChip(
                        selected = selectedSubRegion.equals(node.code, true),
                        onClick = {
                            onSubRegionChanged(node.code)
                            if (node.romTag.isNotBlank()) onRomChanged(node.romTag)
                        },
                        label = { Text(node.label.ifBlank { node.code }) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            val nestedLeaves = subRegions
                .firstOrNull { it.code.equals(selectedSubRegion, true) || it.label.equals(selectedSubRegion, true) }
                ?.children.orEmpty()
            if (nestedLeaves.isNotEmpty()) {
                Text("REGIONAL ROM / BRANCH NODES", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    nestedLeaves.forEach { leaf ->
                        FilterChip(
                            selected = selectedRom.equals(leaf.romTag.ifBlank { leaf.code }, true),
                            onClick = {
                                onRomChanged(leaf.romTag.ifBlank { leaf.code })
                            },
                            label = { Text(leaf.label.ifBlank { leaf.code }) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        }

        if (branches.isNotEmpty()) {
            Text("BRANCH", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                branches.forEach { bt ->
                    FilterChip(
                        selected = selectedBranch.equals(bt.branchId, true),
                        onClick = { onBranchChanged(bt.branchId) },
                        label = { Text(bt.displayName.ifBlank { bt.branchId }) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = selectedRegion, onValueChange = onRegionChanged, label = { Text("Region") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
            OutlinedTextField(value = selectedSubRegion, onValueChange = onSubRegionChanged, label = { Text("Sub-Region") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = selectedRom, onValueChange = onRomChanged, label = { Text("Regional ROM") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
            OutlinedTextField(value = selectedBranch, onValueChange = onBranchChanged, label = { Text("Branch") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
        }
        OutlinedTextField(value = currentBuildText, onValueChange = onBuildChanged, label = { Text("Current Build / Version") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChannelAvailabilityMatrixCard(
    evaluations: List<AvailabilityEvaluation>,
    onOptInClicked: (String) -> Unit,
    onViewNotes: (ModularReleasePayload) -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalUserGlass.current
    FrostedCard(modifier = modifier, padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("AVAILABILITY BY CHANNEL", style = MaterialTheme.typography.labelSmall, color = g.accent)
            Text(
                if (evaluations.isEmpty()) "No channels configured in the live registry yet." else "Deterministic policy check across every active track",
                style = MaterialTheme.typography.bodySmall,
                color = g.textMuted
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            evaluations.forEach { eval ->
                val (fg, bg) = statusColors(eval.status, g)
                Surface(
                    color = g.cardElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (eval.canDownloadNow) fg.copy(alpha = 0.55f) else g.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(eval.channelLabel, style = MaterialTheme.typography.titleMedium, color = g.textPrimary, fontWeight = FontWeight.SemiBold)
                            GlassPill(text = eval.status.label, color = fg, containerColor = bg)
                        }
                        Text(eval.headline, style = MaterialTheme.typography.bodyMedium, color = fg, fontWeight = FontWeight.Medium)
                        Text(eval.plainReason, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)

                        if (eval.status == AvailabilityStatus.STAGED_ROLLOUT && eval.wavePercentage in 1..99) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinearProgressIndicator(
                                    progress = { eval.wavePercentage / 100f },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                                    color = fg,
                                    trackColor = g.codeBg
                                )
                                Text("Wave: ${eval.wavePercentage}% • Soak: ${eval.soakHours}h", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
                            }
                        }
                        if (eval.prerequisiteNote.isNotBlank()) {
                            GlassPill(eval.prerequisiteNote, g.warning, g.warningSoft)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (eval.requiresOptIn) {
                                Button(
                                    onClick = { onOptInClicked(eval.channelKey) },
                                    modifier = Modifier.height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = g.accent)
                                ) { Text("Manage Opt-In") }
                            }
                            if (eval.release != null) {
                                OutlinedButton(onClick = { onViewNotes(eval.release) }, modifier = Modifier.height(48.dp), shape = RoundedCornerShape(12.dp)) {
                                    Text("Release Notes")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun statusColors(status: AvailabilityStatus, g: GlassPalette): Pair<Color, Color> = when (status) {
    AvailabilityStatus.AVAILABLE_NOW -> g.success to g.successSoft
    AvailabilityStatus.STAGED_ROLLOUT -> g.info to g.infoSoft
    AvailabilityStatus.HOLD -> g.warning to g.warningSoft
    AvailabilityStatus.EARLY_ACCESS_OPT_IN -> g.accent to g.accentSoft
    AvailabilityStatus.PREREQUISITE_REQUIRED -> g.warning to g.warningSoft
    AvailabilityStatus.BRANCH_TRANSITION_NOTICE -> g.info to g.infoSoft
    AvailabilityStatus.PAUSED_HALTED -> g.danger to g.dangerSoft
    AvailabilityStatus.UP_TO_DATE -> g.success to g.successSoft
    AvailabilityStatus.NO_MATCH_FOUND -> g.textMuted to g.codeBg
    AvailabilityStatus.NOT_ELIGIBLE -> g.danger to g.dangerSoft
}

@Composable
fun DevicePickerDialog(
    devices: List<DeviceProfile>,
    selectedDeviceId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val g = LocalUserGlass.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Device Profile", color = g.textPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Choose a device registered in 18huhPOS to check exact eligibility.", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                devices.filter { !it.isArchived }.forEach { dev ->
                    val selected = dev.deviceId == selectedDeviceId
                    Surface(
                        color = if (selected) g.accentSoft else g.cardElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (selected) g.accent else g.borderSubtle),
                        modifier = Modifier.fillMaxWidth().clickable {
                            onSelect(dev.deviceId)
                            onDismiss()
                        }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(dev.displayName.ifBlank { dev.modelSlug }, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                            Text(
                                listOf(dev.brand, dev.oemSkin, dev.hardwareId).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun ChannelPreferencesDialog(
    configurableChannels: List<ConfigurableChannelDef>,
    optedInChannels: Set<String>,
    onToggleChannel: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val g = LocalUserGlass.current
    val optInList = configurableChannels.filter { it.requiresOptIn }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Channel Preferences", color = g.textPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (optInList.isEmpty()) {
                    Text("No opt-in preview channels are configured yet in the active policy.", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                } else {
                    Text("Opt into preview tracks only if you accept occasional pre-release issues.", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                    optInList.forEach { ch ->
                        val checked = ch.channelId in optedInChannels
                        Surface(
                            color = g.cardElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (checked) g.accent else g.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(ch.displayName.ifBlank { ch.channelId }, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                                    if (ch.description.isNotBlank()) Text(ch.description, style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                                }
                                Switch(checked = checked, onCheckedChange = { onToggleChannel(ch.channelId) }, modifier = Modifier.testTag("opt_in_switch_${ch.channelId}"))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun ReleaseNotesDialog(
    title: String,
    version: String,
    subtitle: String,
    changelog: String,
    safetyNotice: String,
    onDismiss: () -> Unit
) {
    val g = LocalUserGlass.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = g.textPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(version, style = MaterialTheme.typography.headlineSmall, color = g.accent)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                Surface(color = g.codeBg, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = changelog.ifBlank { "No changelog details were provided for this release." },
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Text(safetyNotice, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
