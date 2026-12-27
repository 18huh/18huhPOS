package com.poweros.admin.architecture

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

@Keep
enum class ChannelLifecycleState(val key: String, val label: String) {
    ON("ON", "Active"),
    PAUSE("PAUSE", "Paused"),
    DRAIN("DRAIN", "Draining"),
    OFF("OFF", "Shut Down");

    companion object {
        fun fromKey(key: String?): ChannelLifecycleState =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: ON
    }
}

@Keep
enum class ApplicationStatus(val key: String, val label: String) {
    PENDING("PENDING", "Pending"),
    APPROVED("APPROVED", "Approved"),
    REJECTED("REJECTED", "Rejected"),
    WAITLISTED("WAITLISTED", "Waitlisted"),
    REVOKED("REVOKED", "Revoked");

    companion object {
        fun fromKey(key: String?): ApplicationStatus =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: PENDING
    }
}

@Keep
enum class EnterpriseRole(val key: String, val label: String, val shortLabel: String) {
    HEAD_OF_RELEASE("head_of_release", "Head of Release / VP", "Executive"),
    RELEASE_TRAIN_MANAGER("release_train_manager", "Release Train Manager", "Train Lead"),
    QA_STABILITY_LEAD("qa_stability_lead", "QA & Stability Lead", "QA Lead"),
    QUERY_BETA_OPS_LEAD("query_beta_ops_lead", "Query & Beta Ops Lead", "Ops Triage"),
    SECURITY_APPROVER("security_approver", "Security & Compliance Approver", "Security")
}

@Keep
enum class GateDecision(val key: String, val label: String) {
    PENDING("PENDING", "Pending Review"),
    GO("GO", "GO Approved"),
    NO_GO("NO_GO", "NO-GO Hold")
}

@Keep
data class CanaryFormQuestion(
    @SerializedName("id") val id: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("fieldType") val fieldType: String = "text", // text | multiline | checkbox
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
data class CanaryApplication(
    @SerializedName("applicationId") val applicationId: String = "",
    @SerializedName("workspaceId") val workspaceId: String = "default",
    @SerializedName("applicantHandle") val applicantHandle: String = "",
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("variantId") val variantId: String = "",
    @SerializedName("regionPath") val regionPath: List<String> = emptyList(),
    @SerializedName("branchTag") val branchTag: String = "",
    @SerializedName("buildString") val buildString: String = "",
    @SerializedName("answers") val answers: Map<String, String> = emptyMap(),
    @SerializedName("agreementAccepted") val agreementAccepted: Boolean = false,
    @SerializedName("status") val status: String = ApplicationStatus.PENDING.key,
    @SerializedName("cohortId") val cohortId: String = "",
    @SerializedName("linkedReleaseId") val linkedReleaseId: String = "",
    @SerializedName("reviewNote") val reviewNote: String = "",
    @SerializedName("createdAt") val createdAt: String = ""
) {
    val statusEnum: ApplicationStatus get() = ApplicationStatus.fromKey(status)
}

@Keep
data class OrgWorkspace(
    @SerializedName("workspaceId") val workspaceId: String = "default",
    @SerializedName("displayName") val displayName: String = "Primary Release Workspace",
    @SerializedName("repoFull") val repoFull: String = "18huh/18huhPOS",
    @SerializedName("branch") val branch: String = "main",
    @SerializedName("brandingTag") val brandingTag: String = "PowerOS",
    @SerializedName("isolationNote") val isolationNote: String = ""
)

@Keep
data class ReleaseTrain(
    @SerializedName("trainId") val trainId: String = "",
    @SerializedName("workspaceId") val workspaceId: String = "default",
    @SerializedName("name") val name: String = "",
    @SerializedName("codeFreezeDate") val codeFreezeDate: String = "",
    @SerializedName("soakHours") val soakHours: Int = 48,
    @SerializedName("targetChannels") val targetChannels: List<String> = emptyList(),
    @SerializedName("status") val status: String = "scheduled"
)

@Keep
data class ApprovalGateRecord(
    @SerializedName("releaseId") val releaseId: String = "",
    @SerializedName("workspaceId") val workspaceId: String = "default",
    @SerializedName("checklist") val checklist: Map<String, Boolean> = defaultChecklist(),
    @SerializedName("signOffs") val signOffs: Map<String, String> = emptyMap(),
    @SerializedName("finalDecision") val finalDecision: String = GateDecision.PENDING.key,
    @SerializedName("updatedAt") val updatedAt: String = ""
) {
    companion object {
        fun defaultChecklist(): Map<String, Boolean> = linkedMapOf(
            "sha256Verified" to false,
            "httpsAllowListVerified" to false,
            "rollbackMetadataReady" to false,
            "privacyPiiScrubVerified" to false,
            "releaseNotesReviewed" to false
        )
    }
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
            ChannelControlConfig(channelId = "stable", displayName = "Stable", lifecycleState = ChannelLifecycleState.ON.key),
            ChannelControlConfig(channelId = "beta", displayName = "Beta", lifecycleState = ChannelLifecycleState.ON.key),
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
data class CanaryApplicationsDocument(
    @SerializedName("schemaVersion") val schemaVersion: String = "4.0",
    @SerializedName("updatedAt") val updatedAt: String = "",
    @SerializedName("workspaceId") val workspaceId: String = "default",
    @SerializedName("applications") val applications: List<CanaryApplication> = emptyList()
)

@Keep
data class WorkspacesDocument(
    @SerializedName("schemaVersion") val schemaVersion: String = "4.0",
    @SerializedName("updatedAt") val updatedAt: String = "",
    @SerializedName("workspaces") val workspaces: List<OrgWorkspace> = listOf(OrgWorkspace())
)

@Keep
data class GovernanceDocument(
    @SerializedName("schemaVersion") val schemaVersion: String = "4.0",
    @SerializedName("updatedAt") val updatedAt: String = "",
    @SerializedName("workspaceId") val workspaceId: String = "default",
    @SerializedName("releaseTrains") val releaseTrains: List<ReleaseTrain> = emptyList(),
    @SerializedName("approvalGates") val approvalGates: List<ApprovalGateRecord> = emptyList()
)
