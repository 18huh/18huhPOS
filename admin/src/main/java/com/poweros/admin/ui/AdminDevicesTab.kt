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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.poweros.admin.architecture.AdminOfflineEngines
import com.poweros.admin.architecture.BranchTrack
import com.poweros.admin.architecture.ConfigurableChannelDef
import com.poweros.admin.architecture.DeviceProfile
import com.poweros.admin.architecture.DeviceVariant
import com.poweros.admin.architecture.RegionNode
import com.poweros.admin.architecture.RollbackPolicy

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDevicesTab(
    devices: List<DeviceProfile>,
    configurableChannels: List<ConfigurableChannelDef>,
    onSaveDevice: (DeviceProfile) -> Unit,
    onToggleArchive: (String) -> Unit
) {
    val g = LocalAdminGlass.current
    val context = LocalContext.current
    val gson = remember { GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create() }

    var showEditor by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    var editingExistingId by remember { mutableStateOf<String?>(null) }

    // 100% free-form inputs — ZERO hardcoded device, brand, skin, region, or branch defaults
    var brand by remember { mutableStateOf("") }
    var oemSkin by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var modelSlug by remember { mutableStateOf("") }
    var hardwareId by remember { mutableStateOf("") }
    var codename by remember { mutableStateOf("") }
    var regionModelFormat by remember { mutableStateOf("") }
    var channelsCsv by remember { mutableStateOf("") }
    var selectedChannels by remember { mutableStateOf(setOf<String>()) }
    var allowDowngrade by remember { mutableStateOf(false) }
    var authorizedRollbacksCsv by remember { mutableStateOf("") }

    var variants by remember { mutableStateOf<List<DeviceVariant>>(emptyList()) }
    var newVariantLabel by remember { mutableStateOf("") }
    var newVariantType by remember { mutableStateOf("") }
    var newVariantPlatform by remember { mutableStateOf("") }

    // Hierarchy & branch quick editors targeting active variant index
    var activeVariantIdx by remember { mutableStateOf(0) }
    var newRegionParentCode by remember { mutableStateOf("") }
    var newRegionLabel by remember { mutableStateOf("") }
    var newRegionCode by remember { mutableStateOf("") }
    var newRegionLevelType by remember { mutableStateOf("region") }
    var newRegionRomTag by remember { mutableStateOf("") }

    var newBranchId by remember { mutableStateOf("") }
    var newBranchLabel by remember { mutableStateOf("") }
    var newBranchAliases by remember { mutableStateOf("") }
    var newBranchMergeTarget by remember { mutableStateOf("") }

    var pendingExportJson by remember { mutableStateOf("") }
    var previewJson by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null && pendingExportJson.isNotBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingExportJson.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Device JSON exported", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Export failed: ${it.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun clearForm() {
        editingExistingId = null
        brand = ""
        oemSkin = ""
        displayName = ""
        modelSlug = ""
        hardwareId = ""
        codename = ""
        regionModelFormat = ""
        channelsCsv = ""
        selectedChannels = emptySet()
        allowDowngrade = false
        authorizedRollbacksCsv = ""
        variants = emptyList()
        activeVariantIdx = 0
        previewJson = null
    }

    fun loadForEdit(dev: DeviceProfile) {
        editingExistingId = dev.deviceId
        brand = dev.brand
        oemSkin = dev.oemSkin
        displayName = dev.displayName
        modelSlug = dev.modelSlug
        hardwareId = dev.hardwareId
        codename = dev.codename
        regionModelFormat = dev.regionModelFormat
        selectedChannels = dev.supportedChannels.toSet()
        channelsCsv = dev.supportedChannels.joinToString(", ")
        allowDowngrade = dev.rollbackPolicy.allowDowngrade
        authorizedRollbacksCsv = dev.rollbackPolicy.authorizedRollbackIds.joinToString(", ")
        variants = dev.variants
        activeVariantIdx = 0
        newVariantLabel = ""
        newVariantType = ""
        newVariantPlatform = ""
        newRegionParentCode = ""
        newRegionLabel = ""
        newRegionCode = ""
        newRegionLevelType = "region"
        newRegionRomTag = ""
        newBranchId = ""
        newBranchLabel = ""
        newBranchAliases = ""
        newBranchMergeTarget = ""
        previewJson = null
        showEditor = true
    }

    fun addNodeToTree(nodes: List<RegionNode>, parentCode: String, child: RegionNode): Pair<List<RegionNode>, Boolean> {
        if (parentCode.isBlank()) return (nodes + child) to true
        var inserted = false
        val updated = nodes.map { node ->
            if (node.code.equals(parentCode, true) || node.id.equals(parentCode, true)) {
                inserted = true
                node.copy(children = node.children + child)
            } else {
                val (nextChildren, childInserted) = addNodeToTree(node.children, parentCode, child)
                if (childInserted) inserted = true
                node.copy(children = nextChildren)
            }
        }
        return updated to inserted
    }

    fun toggleNodeHold(nodes: List<RegionNode>, targetId: String): List<RegionNode> =
        nodes.map { n ->
            if (n.id == targetId || n.code == targetId) {
                n.copy(rolloutAllowed = !n.rolloutAllowed)
            } else {
                n.copy(children = toggleNodeHold(n.children, targetId))
            }
        }

    fun buildDeviceDraft(): DeviceProfile {
        val cleanBrand = brand.trim().lowercase().replace(" ", "-")
        val cleanSlug = modelSlug.trim().lowercase().replace(" ", "-")
        val customCh = channelsCsv.split(",").map { it.trim().lowercase().replace(" ", "_") }.filter { it.isNotBlank() }
        val allChannels = (selectedChannels + customCh).distinct().sorted()
        return DeviceProfile(
            deviceId = editingExistingId ?: if (cleanBrand.isNotBlank() && cleanSlug.isNotBlank()) "$cleanBrand-$cleanSlug" else "",
            brand = cleanBrand,
            modelSlug = cleanSlug,
            displayName = displayName.trim().ifBlank { cleanSlug },
            oemSkin = oemSkin.trim(),
            codename = codename.trim(),
            hardwareId = hardwareId.trim(),
            regionModelFormat = regionModelFormat.trim(),
            supportedChannels = allChannels,
            variants = variants,
            rollbackPolicy = RollbackPolicy(
                allowDowngrade = allowDowngrade,
                authorizedRollbackIds = authorizedRollbacksCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                requiresUserConsent = true
            )
        )
    }

    val visibleDevices = remember(devices, showArchived) {
        devices.filter { if (showArchived) true else !it.isArchived }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiTile("ACTIVE", devices.count { !it.isArchived }.toString(), g.primary, Modifier.weight(1f))
            KpiTile("VARIANTS", devices.sumOf { it.variants.size }.toString(), g.teal, Modifier.weight(1f))
            KpiTile("ARCHIVED", devices.count { it.isArchived }.toString(), g.warning, Modifier.weight(1f))
        }

        AdminSectionCard(borderColor = g.primary.copy(alpha = 0.5f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("DYNAMIC DEVICE & REGION REGISTRY", style = MaterialTheme.typography.labelSmall, color = g.primary)
                    Text(
                        "Zero hardcoded devices. Define any brand, model, variant, region hierarchy, and branch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textMuted
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (!showEditor) clearForm()
                        showEditor = !showEditor
                    },
                    modifier = Modifier.height(48.dp).testTag("admin_onboard_device_toggle")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showEditor) "Close" else "New")
                }
            }

            if (showEditor) {
                HorizontalDivider(color = g.borderSubtle)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text("Brand / OEM *") },
                        placeholder = { Text("Custom brand") },
                        singleLine = true,
                        modifier = Modifier.weight(0.5f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = oemSkin,
                        onValueChange = { oemSkin = it },
                        label = { Text("OS / Skin") },
                        placeholder = { Text("Optional skin") },
                        singleLine = true,
                        modifier = Modifier.weight(0.5f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Device Name") },
                        placeholder = { Text("Custom display name") },
                        singleLine = true,
                        modifier = Modifier.weight(0.55f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = modelSlug,
                        onValueChange = { modelSlug = it },
                        label = { Text("Model Number / Slug *") },
                        placeholder = { Text("custom-model") },
                        singleLine = true,
                        modifier = Modifier.weight(0.45f).testTag("device_slug_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = hardwareId,
                        onValueChange = { hardwareId = it },
                        label = { Text("Platform / HW ID (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("device_hwid_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = codename,
                        onValueChange = { codename = it },
                        label = { Text("Codename (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                OutlinedTextField(
                    value = regionModelFormat,
                    onValueChange = { regionModelFormat = it },
                    label = { Text("Custom Naming Pattern (Optional)") },
                    placeholder = { Text("{MODEL}_{REGION}_{BRANCH}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Text("SUPPORTED CHANNELS (FREE-FORM CSV OR POLICY CHANNELS)", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
                if (configurableChannels.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        configurableChannels.forEach { ch ->
                            val active = ch.channelId in selectedChannels
                            FilterChip(
                                selected = active,
                                onClick = {
                                    selectedChannels = if (active) selectedChannels - ch.channelId else selectedChannels + ch.channelId
                                },
                                label = { Text(ch.displayName.ifBlank { ch.channelId }, maxLines = 1) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = channelsCsv,
                    onValueChange = { channelsCsv = it },
                    label = { Text("Custom Channel IDs (comma-separated)") },
                    placeholder = { Text("channel_a, channel_b") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                HorizontalDivider(color = g.borderSubtle)
                Text("VARIANTS, REGION HIERARCHY & BRANCHES", style = MaterialTheme.typography.labelSmall, color = g.teal)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = newVariantLabel, onValueChange = { newVariantLabel = it }, label = { Text("Variant Name") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = newVariantType, onValueChange = { newVariantType = it }, label = { Text("Type") }, placeholder = { Text("standard/custom") }, singleLine = true, modifier = Modifier.weight(0.75f), shape = RoundedCornerShape(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = newVariantPlatform, onValueChange = { newVariantPlatform = it }, label = { Text("Variant Platform ID (Opt)") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp))
                    OutlinedButton(
                        onClick = {
                            val label = newVariantLabel.trim()
                            if (label.isNotBlank()) {
                                val vid = label.lowercase().replace(" ", "-")
                                variants = variants + DeviceVariant(
                                    variantId = vid,
                                    label = label,
                                    type = newVariantType.trim().ifBlank { "custom" },
                                    platformId = newVariantPlatform.trim()
                                )
                                activeVariantIdx = variants.lastIndex
                                newVariantLabel = ""
                                newVariantType = ""
                                newVariantPlatform = ""
                            }
                        },
                        modifier = Modifier.height(48.dp)
                    ) { Text("Add Variant") }
                }

                if (variants.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        variants.forEachIndexed { idx, v ->
                            FilterChip(
                                selected = idx == activeVariantIdx,
                                onClick = { activeVariantIdx = idx },
                                label = { Text("${v.label} (${v.type})", maxLines = 1) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    val curVariant = variants.getOrNull(activeVariantIdx)
                    if (curVariant != null) {
                        Surface(color = g.codeBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("EDITING VARIANT: ${curVariant.label}", style = MaterialTheme.typography.labelSmall, color = g.primary)

                                // Region -> Sub-Region -> ROM builder (unlimited depth)
                                Text("Add Region / Sub-Region Node", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(value = newRegionParentCode, onValueChange = { newRegionParentCode = it }, label = { Text("Parent Code (Opt)") }, singleLine = true, modifier = Modifier.weight(0.5f), shape = RoundedCornerShape(10.dp))
                                    OutlinedTextField(value = newRegionLevelType, onValueChange = { newRegionLevelType = it }, label = { Text("Level Type") }, singleLine = true, modifier = Modifier.weight(0.5f), shape = RoundedCornerShape(10.dp))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(value = newRegionLabel, onValueChange = { newRegionLabel = it }, label = { Text("Node Label") }, singleLine = true, modifier = Modifier.weight(0.55f), shape = RoundedCornerShape(10.dp))
                                    OutlinedTextField(value = newRegionCode, onValueChange = { newRegionCode = it }, label = { Text("Node Code") }, singleLine = true, modifier = Modifier.weight(0.45f), shape = RoundedCornerShape(10.dp))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(value = newRegionRomTag, onValueChange = { newRegionRomTag = it }, label = { Text("Regional ROM Tag (Opt)") }, singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp))
                                    OutlinedButton(
                                        onClick = {
                                            val code = newRegionCode.trim()
                                            val label = newRegionLabel.trim().ifBlank { code }
                                            if (code.isNotBlank()) {
                                                val node = RegionNode(
                                                    id = code.lowercase().replace(" ", "-"),
                                                    label = label,
                                                    code = code,
                                                    levelType = newRegionLevelType.trim().ifBlank { "region" },
                                                    romTag = newRegionRomTag.trim(),
                                                    rolloutAllowed = true
                                                )
                                                val (nextTree, ok) = addNodeToTree(curVariant.regionHierarchy, newRegionParentCode.trim(), node)
                                                if (ok) {
                                                    variants = variants.mapIndexed { i, v -> if (i == activeVariantIdx) v.copy(regionHierarchy = nextTree) else v }
                                                    newRegionCode = ""
                                                    newRegionLabel = ""
                                                    newRegionRomTag = ""
                                                } else {
                                                    Toast.makeText(context, "Parent code not found", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Add Node") }
                                }
                                RegionTreePreview(curVariant.regionHierarchy, depth = 0, onToggleHold = { targetId ->
                                    variants = variants.mapIndexed { i, v ->
                                        if (i == activeVariantIdx) v.copy(regionHierarchy = toggleNodeHold(v.regionHierarchy, targetId)) else v
                                    }
                                })

                                HorizontalDivider(color = g.borderSubtle)
                                // Branch / Track manager (define, rename, merge, archive)
                                Text("Add / Migrate Branch Track", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(value = newBranchId, onValueChange = { newBranchId = it }, label = { Text("Branch ID") }, singleLine = true, modifier = Modifier.weight(0.45f), shape = RoundedCornerShape(10.dp))
                                    OutlinedTextField(value = newBranchLabel, onValueChange = { newBranchLabel = it }, label = { Text("Display Label") }, singleLine = true, modifier = Modifier.weight(0.55f), shape = RoundedCornerShape(10.dp))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(value = newBranchAliases, onValueChange = { newBranchAliases = it }, label = { Text("Aliases CSV") }, singleLine = true, modifier = Modifier.weight(0.5f), shape = RoundedCornerShape(10.dp))
                                    OutlinedTextField(value = newBranchMergeTarget, onValueChange = { newBranchMergeTarget = it }, label = { Text("Merge Into (Opt)") }, singleLine = true, modifier = Modifier.weight(0.5f), shape = RoundedCornerShape(10.dp))
                                }
                                OutlinedButton(
                                    onClick = {
                                        val bid = newBranchId.trim()
                                        if (bid.isNotBlank()) {
                                            val bt = BranchTrack(
                                                branchId = bid,
                                                displayName = newBranchLabel.trim().ifBlank { bid },
                                                aliases = newBranchAliases.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                                mergedIntoBranchId = newBranchMergeTarget.trim()
                                            )
                                            variants = variants.mapIndexed { i, v ->
                                                if (i == activeVariantIdx) v.copy(branches = v.branches.filterNot { it.branchId == bid } + bt) else v
                                            }
                                            newBranchId = ""
                                            newBranchLabel = ""
                                            newBranchAliases = ""
                                            newBranchMergeTarget = ""
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) { Text("Save Branch Track") }

                                curVariant.branches.forEach { bt ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "${bt.branchId} (${bt.displayName})" +
                                                (if (bt.mergedIntoBranchId.isNotBlank()) " → ${bt.mergedIntoBranchId}" else "") +
                                                (if (bt.archived) " [ARCHIVED]" else ""),
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                                            color = if (bt.archived) g.textMuted else g.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = {
                                            variants = variants.mapIndexed { i, v ->
                                                if (i == activeVariantIdx) v.copy(branches = v.branches.map { if (it.branchId == bt.branchId) it.copy(archived = !it.archived) else it }) else v
                                            }
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Toggle archive branch", tint = g.warning)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = g.borderSubtle)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Allow General Downgrades", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                        Text("Keep OFF to restrict downgrades to authorized rollback IDs", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                    }
                    Switch(checked = allowDowngrade, onCheckedChange = { allowDowngrade = it })
                }
                OutlinedTextField(
                    value = authorizedRollbacksCsv,
                    onValueChange = { authorizedRollbacksCsv = it },
                    label = { Text("Authorized Rollback IDs (CSV)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                val draft = buildDeviceDraft()
                val issues = AdminOfflineEngines.validateDevice(draft)
                if (issues.isNotEmpty()) {
                    Surface(color = g.warningSoft, border = BorderStroke(1.dp, g.warning.copy(alpha = 0.5f)), shape = RoundedCornerShape(12.dp)) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            issues.forEach { issue ->
                                Text("[${issue.severity}] ${issue.message}", style = MaterialTheme.typography.bodySmall, color = if (issue.severity == "ERROR") g.danger else g.warning)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { previewJson = gson.toJson(draft) }, modifier = Modifier.weight(0.42f).height(48.dp)) {
                        Text("Preview JSON")
                    }
                    Button(
                        onClick = {
                            if (issues.any { it.severity == "ERROR" }) {
                                Toast.makeText(context, "Resolve schema errors before saving", Toast.LENGTH_SHORT).show()
                            } else {
                                onSaveDevice(draft)
                                previewJson = gson.toJson(draft)
                                Toast.makeText(context, "Saved ${draft.displayName}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(0.58f).height(48.dp).testTag("device_save_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = g.primary)
                    ) { Text("Save Device", fontWeight = FontWeight.Bold) }
                }

                previewJson?.let { json ->
                    Surface(color = g.codeBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("devices/${draft.brand}/${draft.modelSlug}.json", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont), color = g.teal)
                            Text(json, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont), color = g.textPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("device.json", json))
                                    Toast.makeText(context, "Copied JSON", Toast.LENGTH_SHORT).show()
                                }, modifier = Modifier.height(48.dp)) { Text("Copy") }
                                OutlinedButton(onClick = {
                                    pendingExportJson = json
                                    exportLauncher.launch("${draft.modelSlug.ifBlank { "device" }}.json")
                                }, modifier = Modifier.height(48.dp)) { Text("Export") }
                            }
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("REGISTERED DEVICES (${visibleDevices.size})", style = MaterialTheme.typography.labelSmall, color = g.textMuted)
            FilterChip(
                selected = showArchived,
                onClick = { showArchived = !showArchived },
                label = { Text("Show Archived") },
                modifier = Modifier.height(48.dp)
            )
        }

        if (visibleDevices.isEmpty()) {
            AdminSectionCard {
                Text("No devices registered yet", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                Text(
                    "Tap New above to manually register your first custom brand, device model, variants, unlimited-depth region hierarchy, and branch tracks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary
                )
            }
        } else {
            visibleDevices.forEach { dev ->
                AdminSectionCard(borderColor = if (dev.isArchived) g.warning.copy(alpha = 0.5f) else null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dev.displayName.ifBlank { dev.modelSlug }, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                            Text("devices/${dev.brand}/${dev.modelSlug}.json", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont), color = g.primary)
                        }
                        if (dev.isArchived) StatusPill("ARCHIVED", g.warning, g.warningSoft)
                        else if (dev.oemSkin.isNotBlank()) StatusPill(dev.oemSkin, g.teal, g.tealSoft)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusPill(dev.brand.uppercase(), g.primary, g.primarySoft)
                        if (dev.hardwareId.isNotBlank()) StatusPill(dev.hardwareId, g.teal, g.tealSoft)
                        StatusPill("${dev.variants.size} variants", g.success, g.successSoft)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { loadForEdit(dev) }, modifier = Modifier.height(48.dp)) { Text("Edit") }
                        OutlinedButton(onClick = { onToggleArchive(dev.deviceId) }, modifier = Modifier.height(48.dp)) {
                            Text(if (dev.isArchived) "Restore" else "Archive")
                        }
                        OutlinedButton(onClick = {
                            pendingExportJson = gson.toJson(dev)
                            exportLauncher.launch("${dev.modelSlug}.json")
                        }, modifier = Modifier.height(48.dp)) { Text("Export") }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun RegionTreePreview(
    nodes: List<RegionNode>,
    depth: Int,
    onToggleHold: (String) -> Unit
) {
    val g = LocalAdminGlass.current
    nodes.forEach { node ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = (depth.coerceAtMost(4) * 12).dp, top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "└ [${node.levelType}] ${node.label} (${node.code})" +
                    (if (node.romTag.isNotBlank()) " • ROM:${node.romTag}" else "") +
                    (if (!node.rolloutAllowed) " [HOLD]" else ""),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                color = if (node.rolloutAllowed) g.textPrimary else g.warning,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { onToggleHold(node.id.ifBlank { node.code }) },
                modifier = Modifier.height(48.dp)
            ) { Text(if (node.rolloutAllowed) "Hold" else "Open") }
        }
        if (node.children.isNotEmpty()) {
            RegionTreePreview(node.children, depth + 1, onToggleHold)
        }
    }
}
