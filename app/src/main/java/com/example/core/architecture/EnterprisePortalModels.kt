package com.example.core.architecture

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

@Keep
enum class ChannelLifecycleState(val key: String, val userLabel: String) {
    ON("ON", "Active"),
    PAUSE("PAUSE", "Paused"),
    DRAIN("DRAIN", "Closing Wave"),
    OFF("OFF", "Shut Down");

    companion object {
        fun fromKey(key: String?): ChannelLifecycleState =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: ON
    }
}

@Keep
enum class ApplicationStatus(val key: String, val userLabel: String) {
    NOT_APPLIED("NOT_APPLIED", "Not Applied"),
    PENDING("PENDING", "Under Review"),
    APPROVED("APPROVED", "Approved"),
    WAITLISTED("WAITLISTED", "Waitlisted"),
    REJECTED("REJECTED", "Closed"),
    REVOKED("REVOKED", "Closed");

    companion object {
        fun fromKey(key: String?): ApplicationStatus =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: NOT_APPLIED
    }
}

@Keep
data class CanaryFormQuestion(
    @SerializedName("id") val id: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("fieldType") val fieldType: String = "text",
    @SerializedName("required") val required: Boolean = true
)

@Keep
data class ChannelControlConfig(
    @SerializedName("channelId") val channelId: String = "",
    @SerializedName("displayName") val displayName: String = "",
    @SerializedName("lifecycleState") val lifecycleState: String = ChannelLifecycleState.ON.key,
    @SerializedName("stopNewEnrollments") val stopNewEnrollments: Boolean = false,
    @SerializedName("pauseNewDownloads") val pauseNewDownloads: Boolean = false,
    @SerializedName("archiveRetired") val archiveRetired: Boolean = false,
    @SerializedName("requireApplicationGate") val requireApplicationGate: Boolean = false,
    @SerializedName("shutdownNotice") val shutdownNotice: String = "",
    @SerializedName("formQuestions") val formQuestions: List<CanaryFormQuestion> = emptyList()
) {
    val stateEnum: ChannelLifecycleState get() = ChannelLifecycleState.fromKey(lifecycleState)
}

@Keep
data class ChannelStatesDocument(
    @SerializedName("schemaVersion") val schemaVersion: String = "4.0",
    @SerializedName("updatedAt") val updatedAt: String = "",
    @SerializedName("workspaceId") val workspaceId: String = "default",
    @SerializedName("channels") val channels: List<ChannelControlConfig> = defaultChannels()
) {
    companion object {
        fun defaultChannels(): List<ChannelControlConfig> = listOf(
            ChannelControlConfig("stable", "Stable", ChannelLifecycleState.ON.key),
            ChannelControlConfig("beta", "Beta", ChannelLifecycleState.ON.key),
            ChannelControlConfig(
                channelId = "canary",
                displayName = "Canary",
                lifecycleState = ChannelLifecycleState.PAUSE.key,
                pauseNewDownloads = true,
                requireApplicationGate = true,
                shutdownNotice = "Canary builds require approved cohort access.",
                formQuestions = listOf(
                    CanaryFormQuestion("q-build-notes", "Current build notes and testing environment", "multiline", true),
                    CanaryFormQuestion("q-backup-confirm", "I understand pre-release builds require full data backups.", "checkbox", true)
                )
            )
        )
    }
}

@Keep
data class UserCanaryApplicationState(
    val applicationId: String = "",
    val status: String = ApplicationStatus.NOT_APPLIED.key,
    val cohortId: String = "",
    val linkedReleaseId: String = "",
    val reviewNote: String = "",
    val submittedAt: String = ""
) {
    val statusEnum: ApplicationStatus get() = ApplicationStatus.fromKey(status)
}

@Keep
data class PrivacySettings(
    val shareDiagnosticsOptIn: Boolean = false,
    val doNotShareDiagnosticsMode: Boolean = true,
    val retentionDays: Int = 30
)
