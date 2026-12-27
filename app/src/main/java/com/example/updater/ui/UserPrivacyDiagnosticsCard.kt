package com.example.updater.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.architecture.EnterprisePortalEngines
import com.example.core.architecture.PrivacySettings

/**
 * Consent-based diagnostics and privacy controls for the User Portal.
 * Manual update checks remain available regardless of diagnostics sharing preference.
 */
@Composable
fun UserPrivacyDiagnosticsCard(
    privacySettings: PrivacySettings,
    onUpdatePrivacy: (PrivacySettings) -> Unit,
    onClearLocalCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalUserGlass.current
    var previewInput by remember { mutableStateOf("") }
    val redactedPreview = remember(previewInput) {
        if (previewInput.isBlank()) "" else EnterprisePortalEngines.scrubPii(previewInput)
    }

    FrostedCard(
        modifier = modifier.testTag("user_privacy_diagnostics_card"),
        accentBorder = g.success.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = g.success,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Privacy & Diagnostics Consent",
                    style = MaterialTheme.typography.titleMedium,
                    color = g.textPrimary
                )
            }
            GlassPill(
                text = if (privacySettings.doNotShareDiagnosticsMode) "PRIVATE" else "OPT-IN",
                color = if (privacySettings.doNotShareDiagnosticsMode) g.success else g.info,
                containerColor = if (privacySettings.doNotShareDiagnosticsMode) g.successSoft else g.infoSoft
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Do Not Share Diagnostics",
                    style = MaterialTheme.typography.bodyMedium,
                    color = g.textPrimary
                )
                Text(
                    text = "Keep update checks manual and send zero diagnostic metadata.",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textMuted
                )
            }
            Switch(
                checked = privacySettings.doNotShareDiagnosticsMode,
                onCheckedChange = { enabled ->
                    onUpdatePrivacy(
                        privacySettings.copy(
                            doNotShareDiagnosticsMode = enabled,
                            shareDiagnosticsOptIn = if (enabled) false else privacySettings.shareDiagnosticsOptIn
                        )
                    )
                },
                modifier = Modifier.testTag("privacy_do_not_share_switch")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Opt-In Diagnostics Sharing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = g.textPrimary
                )
                Text(
                    text = "Share redacted build status only when you submit a query.",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textMuted
                )
            }
            Switch(
                checked = privacySettings.shareDiagnosticsOptIn && !privacySettings.doNotShareDiagnosticsMode,
                onCheckedChange = { optIn ->
                    onUpdatePrivacy(
                        privacySettings.copy(
                            shareDiagnosticsOptIn = optIn,
                            doNotShareDiagnosticsMode = if (optIn) false else privacySettings.doNotShareDiagnosticsMode
                        )
                    )
                },
                modifier = Modifier.testTag("privacy_opt_in_switch")
            )
        }

        HorizontalDivider(color = g.borderSubtle)

        Text(
            text = "CLIENT-SIDE REDACTION PREVIEW",
            style = MaterialTheme.typography.labelSmall,
            color = g.textMuted
        )
        OutlinedTextField(
            value = previewInput,
            onValueChange = { previewInput = it },
            label = { Text("Test text before sending") },
            placeholder = { Text("Type text to preview automatic redaction") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("privacy_redaction_preview_input"),
            shape = RoundedCornerShape(12.dp)
        )
        if (redactedPreview.isNotBlank()) {
            Surface(
                color = g.codeBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Sent as: $redactedPreview",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                    color = g.success,
                    modifier = Modifier
                        .padding(10.dp)
                        .testTag("privacy_redaction_preview_output")
                )
            }
        }

        Text(
            text = "Retention notice: Submitted queries and redacted diagnostics are retained locally for up to ${privacySettings.retentionDays} days. Clearing local cache resets saved channel preferences, application state, and temporary files.",
            style = MaterialTheme.typography.bodySmall,
            color = g.textSecondary
        )

        OutlinedButton(
            onClick = onClearLocalCache,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("privacy_clear_local_cache_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Clear Local Cache & Reset Consent")
        }
    }
}
