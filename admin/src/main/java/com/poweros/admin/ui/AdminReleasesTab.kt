package com.poweros.admin.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.poweros.admin.ApiOpResult
import com.poweros.admin.Release
import com.poweros.admin.ReleaseArea
import com.poweros.admin.ReleasePublisher
import com.poweros.admin.UpdaterManifest
import kotlinx.coroutines.launch

@Composable
fun AdminReleasesTab(
    publisher: ReleasePublisher,
    repo: String,
    branch: String,
    manifestPath: String,
    token: String,
    manifest: UpdaterManifest,
    isLoading: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onManifestUpdated: (UpdaterManifest) -> Unit
) {
    val g = LocalAdminGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedAreaTab by remember { mutableStateOf<ReleaseArea?>(null) } // null = All 3 areas
    var channelFilter by remember { mutableStateOf("all") }
    var deletingRelease by remember { mutableStateOf<Release?>(null) }
    var busyKey by remember { mutableStateOf<String?>(null) }
    var actionBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val primaryCount = manifest.releases.count { it.normalizedArea == ReleaseArea.PRIMARY }
    val regionalCount = manifest.releases.count { it.normalizedArea == ReleaseArea.REGIONAL }
    val hotfixCount = manifest.releases.count { it.normalizedArea == ReleaseArea.HOTFIX || it.isArchived }
    val frozenCount = manifest.releases.count { it.freeze }

    val filtered = remember(manifest.releases, selectedAreaTab, channelFilter) {
        manifest.releases.filter { rel ->
            val areaOk = when (selectedAreaTab) {
                null -> true
                ReleaseArea.HOTFIX -> rel.normalizedArea == ReleaseArea.HOTFIX || rel.isArchived
                else -> rel.normalizedArea == selectedAreaTab
            }
            val chOk = channelFilter == "all" || rel.channel.equals(channelFilter, ignoreCase = true)
            areaOk && chOk
        }.sortedByDescending { it.versionCode }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // KPI Strip
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiTile("CORE", primaryCount.toString(), g.primary, Modifier.weight(1f))
            KpiTile("REGIONAL", regionalCount.toString(), g.teal, Modifier.weight(1f))
            KpiTile("HOTFIX", hotfixCount.toString(), g.warning, Modifier.weight(1f))
            KpiTile("FROZEN", frozenCount.toString(), if (frozenCount > 0) g.danger else g.textMuted, Modifier.weight(1f))
        }

        // Segregated Release Area Tabs
        AdminSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SEGREGATED RELEASE AREAS", style = MaterialTheme.typography.labelSmall, color = g.primary)
                IconButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier.testTag("admin_refresh_releases")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Releases", tint = g.primary)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = selectedAreaTab == null,
                    onClick = { selectedAreaTab = null },
                    label = { Text("All", maxLines = 1) },
                    modifier = Modifier.height(48.dp)
                )
                ReleaseArea.entries.forEach { area ->
                    FilterChip(
                        selected = selectedAreaTab == area,
                        onClick = { selectedAreaTab = area },
                        label = { Text(area.shortLabel, maxLines = 1) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("admin_area_tab_${area.key.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = g.tealSoft,
                            selectedLabelColor = g.teal
                        )
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("all" to "All Ch", "stable" to "Stable", "beta" to "Beta", "canary" to "Canary").forEach { (key, label) ->
                    FilterChip(
                        selected = channelFilter == key,
                        onClick = { channelFilter = key },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("admin_filter_$key"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = g.primarySoft,
                            selectedLabelColor = g.primary
                        )
                    )
                }
            }
            selectedAreaTab?.let { area ->
                Text(
                    "${area.title} — ${area.description}",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary
                )
            }
        }

        actionBanner?.let { (ok, msg) ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (ok) g.successSoft else g.dangerSoft,
                border = BorderStroke(1.dp, (if (ok) g.success else g.danger).copy(alpha = 0.5f))
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (ok) g.success else g.danger,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = if (ok) g.success else g.danger)
                }
            }
        }

        if (isLoading && manifest.releases.isEmpty()) {
            AdminSectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = g.primary)
                    Text("Loading releases from $repo…", style = MaterialTheme.typography.bodyMedium, color = g.textSecondary)
                }
            }
        } else if (!errorMessage.isNullOrBlank() && manifest.releases.isEmpty()) {
            AdminSectionCard(borderColor = g.danger) {
                Text("Could not load manifest", style = MaterialTheme.typography.titleMedium, color = g.danger)
                Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                OutlinedButton(onClick = onRefresh, modifier = Modifier.height(48.dp)) { Text("Retry Sync") }
            }
        } else if (filtered.isEmpty()) {
            AdminSectionCard {
                Text("No builds in this release area/filter", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                Text("Publish a build from Deploy or adjust your filter selection.", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
            }
        } else {
            val areaTab = selectedAreaTab
            val grouped = if (areaTab == null) {
                filtered.groupBy { if (it.isArchived) ReleaseArea.HOTFIX else it.normalizedArea }
            } else {
                mapOf(areaTab to filtered)
            }

            ReleaseArea.entries.forEach { area ->
                val list = grouped[area].orEmpty()
                if (list.isNotEmpty()) {
                    Text(
                        text = "${area.title.uppercase()} (${list.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = g.textMuted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    list.forEach { rel ->
                        val itemKey = "${rel.channel}:${rel.versionCode}"
                        AdminSectionCard(
                            borderColor = when {
                                rel.freeze -> g.danger.copy(alpha = 0.5f)
                                rel.isArchived -> g.borderSubtle
                                else -> null
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ChannelPill(rel.channel)
                                    AreaBadge(rel.normalizedArea)
                                    if (rel.freeze) StatusPill("FROZEN", g.danger, g.dangerSoft)
                                    if (rel.isArchived) StatusPill("ARCHIVED", g.textMuted, g.cardElevated)
                                }
                                Text(
                                    "#${rel.versionCode}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                                    color = g.textMuted
                                )
                            }

                            Text(rel.version, style = MaterialTheme.typography.titleLarge, color = g.textPrimary)

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (rel.regionTag.isNotBlank()) StatusPill(rel.regionTag, g.teal, g.tealSoft)
                                if (rel.branchTag.isNotBlank()) StatusPill(rel.branchTag, g.primary, g.primarySoft)
                            }

                            Text(
                                "${rel.releaseDate.ifBlank { "Undated" }} • ${rel.size.ifBlank { "Unknown size" }}" +
                                    (if (rel.owner.isNotBlank()) " • Owner: ${rel.owner}" else "") +
                                    (if (rel.approver.isNotBlank()) " • QA: ${rel.approver}" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textSecondary
                            )

                            if (rel.rolloutNotes.isNotBlank()) {
                                Surface(color = g.codeBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "Rollout: ${rel.rolloutNotes}",
                                        modifier = Modifier.padding(8.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = g.textSecondary
                                    )
                                }
                            }

                            if (rel.changelog.isNotBlank()) {
                                Text(rel.changelog, style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            busyKey = itemKey
                                            val updated = rel.copy(freeze = !rel.freeze)
                                            when (val res = publisher.updateExistingRelease(rel.channel, rel.versionCode, updated, token, repo, branch, manifestPath)) {
                                                is ApiOpResult.Success -> {
                                                    onManifestUpdated(res.data)
                                                    actionBanner = true to "${rel.version} ${if (updated.freeze) "frozen" else "unfrozen"}."
                                                }
                                                is ApiOpResult.Error -> actionBanner = false to res.message
                                            }
                                            busyKey = null
                                        }
                                    },
                                    enabled = busyKey == null && token.isNotBlank(),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(if (rel.freeze) "Unfreeze" else "Freeze", maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            busyKey = itemKey
                                            val updated = rel.copy(isArchived = !rel.isArchived)
                                            when (val res = publisher.updateExistingRelease(rel.channel, rel.versionCode, updated, token, repo, branch, manifestPath)) {
                                                is ApiOpResult.Success -> {
                                                    onManifestUpdated(res.data)
                                                    actionBanner = true to "${rel.version} ${if (updated.isArchived) "archived" else "restored"}."
                                                }
                                                is ApiOpResult.Error -> actionBanner = false to res.message
                                            }
                                            busyKey = null
                                        }
                                    },
                                    enabled = busyKey == null && token.isNotBlank(),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(if (rel.isArchived) "Restore" else "Archive", maxLines = 1)
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("URL", rel.downloadUrl))
                                        Toast.makeText(context, "Asset URL copied", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Copy asset URL", tint = g.teal)
                                }

                                IconButton(
                                    onClick = { deletingRelease = rel },
                                    enabled = busyKey == null && token.isNotBlank()
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete release", tint = g.danger)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }

    deletingRelease?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingRelease = null },
            title = { Text("Remove ${target.version}?") },
            text = { Text("Deletes build #${target.versionCode} (${target.channel}) from $repo/$manifestPath.") },
            confirmButton = {
                Button(
                    onClick = {
                        deletingRelease = null
                        scope.launch {
                            when (val res = publisher.deleteRelease(target.channel, target.versionCode, token, repo, branch, manifestPath)) {
                                is ApiOpResult.Success -> {
                                    onManifestUpdated(res.data)
                                    actionBanner = true to "Deleted ${target.version} from manifest."
                                }
                                is ApiOpResult.Error -> actionBanner = false to res.message
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = g.danger)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingRelease = null }) { Text("Cancel") }
            }
        )
    }
}
