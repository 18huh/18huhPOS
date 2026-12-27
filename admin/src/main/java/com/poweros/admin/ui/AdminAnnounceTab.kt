package com.poweros.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.poweros.admin.Announcement
import com.poweros.admin.ApiOpResult
import com.poweros.admin.ReleasePublisher
import com.poweros.admin.UpdaterManifest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminAnnounceTab(
    publisher: ReleasePublisher,
    repo: String,
    branch: String,
    manifestPath: String,
    token: String,
    currentAnnouncement: Announcement?,
    onManifestUpdated: (UpdaterManifest) -> Unit
) {
    val g = LocalAdminGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    var title by remember(currentAnnouncement?.title) { mutableStateOf(currentAnnouncement?.title.orEmpty()) }
    var date by remember(currentAnnouncement?.date) { mutableStateOf(currentAnnouncement?.date?.ifBlank { today } ?: today) }
    var message by remember(currentAnnouncement?.message) { mutableStateOf(currentAnnouncement?.message.orEmpty()) }
    var broadcastLocal by remember { mutableStateOf(true) }

    var isBusy by remember { mutableStateOf(false) }
    var banner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AdminSectionCard(containerColor = g.tealSoft, borderColor = g.teal.copy(alpha = 0.55f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Notifications, contentDescription = null, tint = g.teal, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("LIVE USER BANNER PREVIEW", style = MaterialTheme.typography.labelSmall, color = g.teal)
            }
            Text(
                text = title.ifBlank { "No active announcement" },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = g.textPrimary
            )
            if (date.isNotBlank()) {
                Text(text = date, style = MaterialTheme.typography.bodySmall, color = g.textMuted)
            }
            Text(
                text = message.ifBlank { "Compose a fleet-wide notice below to notify all PowerOS-Updater users." },
                style = MaterialTheme.typography.bodyMedium,
                color = g.textSecondary
            )
        }

        AdminSectionCard {
            Text("ANNOUNCEMENT COMPOSER", style = MaterialTheme.typography.labelSmall, color = g.textMuted)

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title *") },
                placeholder = { Text("PowerOS Fleet Notice") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_announce_title_input"),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            OutlinedTextField(
                value = date,
                onValueChange = { date = it },
                label = { Text("Date (YYYY-MM-DD)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Message Body *") },
                placeholder = { Text("Scheduled maintenance or important OTA notice.") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp)
                    .testTag("admin_announce_message_input"),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Instant Local Sync Broadcast", style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                    Text("Also push directly to User Portal on this device", style = MaterialTheme.typography.bodySmall, color = g.textMuted)
                }
                Switch(checked = broadcastLocal, onCheckedChange = { broadcastLocal = it })
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isBusy = true
                            banner = null
                            when (val res = publisher.publishAnnouncement(null, token, repo, branch, manifestPath)) {
                                is ApiOpResult.Success -> {
                                    onManifestUpdated(res.data)
                                    title = ""
                                    message = ""
                                    banner = true to "Announcement cleared from $repo."
                                }
                                is ApiOpResult.Error -> banner = false to res.message
                            }
                            isBusy = false
                        }
                    },
                    enabled = !isBusy && token.isNotBlank(),
                    modifier = Modifier
                        .weight(0.38f)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear")
                }

                Button(
                    onClick = {
                        if (title.isBlank() || message.isBlank()) {
                            banner = false to "Both title and message are required."
                            return@Button
                        }
                        val ann = Announcement(title.trim(), date.trim().ifBlank { today }, message.trim())
                        scope.launch {
                            isBusy = true
                            banner = null
                            when (val res = publisher.publishAnnouncement(ann, token, repo, branch, manifestPath)) {
                                is ApiOpResult.Success -> {
                                    onManifestUpdated(res.data)
                                    if (broadcastLocal) {
                                        ReleasePublisher.sendSyncBroadcastForAnnouncement(context, ann)
                                    }
                                    banner = true to "Announcement committed & broadcast!"
                                }
                                is ApiOpResult.Error -> banner = false to res.message
                            }
                            isBusy = false
                        }
                    },
                    enabled = !isBusy && token.isNotBlank(),
                    modifier = Modifier
                        .weight(0.62f)
                        .height(50.dp)
                        .testTag("admin_publish_announce_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = g.primary)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publish Alert", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        banner?.let { (ok, msg) ->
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

        Spacer(modifier = Modifier.height(14.dp))
    }
}
