package com.example.core.architecture

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

@Keep
enum class OtaChannelV2(val key: String, val displayName: String, val requiresOptInByDefault: Boolean, val warningText: String) {
    STABLE("stable", "Stable", false, "Recommended production updates."),
    EARLY_ACCESS("early_access", "Early Access", true, "Pre-release builds before wide rollout. Minor issues may occur."),
    BETA("beta", "Beta", true, "Testing track for upcoming builds. Back up important data."),
    CANARY("canary", "Canary", true, "Experimental test builds. Intended for testing."),
    HOTFIX("hotfix", "Hotfix", false, "Targeted urgent fixes and recovery patches."),
    SECURITY_PATCH("security_patch", "Security Patch", false, "Security bulletin updates.");

    companion object {
        fun fromKey(key: String?): OtaChannelV2? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }

        fun displayNameFor(key: String, customDefs: List<ConfigurableChannelDef> = emptyList()): String =
            customDefs.firstOrNull { it.channelId.equals(key, ignoreCase = true) }?.displayName?.takeIf { it.isNotBlank() }
                ?: fromKey(key)?.displayName
                ?: key.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

@Keep
enum class ReleaseTypeV2(val key: String, val label: String) {
    FULL("full", "Full"),
    INCREMENTAL("incremental", "Incremental"),
    DELTA("delta", "Delta"),
    HOTFIX("hotfix", "Hotfix"),
    ROLLBACK("rollback", "Rollback"),
    EMERGENCY_ROLLBACK_META("emergency_rollback_meta", "Emergency Rollback");

    companion object {
        fun fromKey(key: String?): ReleaseTypeV2? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

@Keep
enum class QueryStatusV2(val key: String, val label: String) {
    NEW("new", "New"),
    INVESTIGATING("investigating", "Investigating"),
    PLANNED("planned", "Planned"),
    FIXED("fixed", "Fixed"),
    CLOSED("closed", "Closed");

    companion object {
        fun fromKey(key: String?): QueryStatusV2 = when (key?.trim()?.lowercase()) {
            "new", "open", "triaged" -> NEW
            "investigating", "assigned", "waiting_logs" -> INVESTIGATING
            "planned", "scheduled", "fix_in_progress" -> PLANNED
            "fixed", "verified", "resolved" -> FIXED
            "closed" -> CLOSED
            else -> NEW
        }
    }
}

@Keep
enum class PolicyScopeType(val key: String, val label: String, val precedence: Int) {
    GLOBAL("global", "Global", 0),
    BRAND("brand", "Brand", 1),
    REGION("region", "Region / Sub-Region", 2),
    DEVICE("device", "Device Model", 3),
    VARIANT("variant", "Variant Override", 4);

    companion object {
        fun fromKey(key: String?): PolicyScopeType =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: GLOBAL
    }
}

@Keep
enum class BranchSwitchRule(val key: String, val label: String) {
    ALLOW("allow", "Allow"),
    BLOCK("block", "Block"),
    REQUIRE_APPROVAL("require_approval", "Require Approval");

    companion object {
        fun fromKey(key: String?): BranchSwitchRule =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: ALLOW
    }
}

@Keep
data class ConfigurableChannelDef(
    @SerializedName("channelId") val channelId: String = "",
    @SerializedName("displayName") val displayName: String = "",
    @SerializedName("requiresOptIn") val requiresOptIn: Boolean = false,
    @SerializedName("defaultSoakHours") val defaultSoakHours: Int = 24,
    @SerializedName("description") val description: String = ""
)

@Keep
data class RegionNode(
    @SerializedName("id") val id: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("code") val code: String = "",
    @SerializedName("levelType") val levelType: String = "region",
    @SerializedName("romTag") val romTag: String = "",
    @SerializedName("rolloutAllowed") val rolloutAllowed: Boolean = true,
    @SerializedName("holdReason") val holdReason: String = "",
    @SerializedName("children") val children: List<RegionNode> = emptyList()
)

@Keep
data class BranchTrack(
    @SerializedName("branchId") val branchId: String = "",
    @SerializedName("displayName") val displayName: String = "",
    @SerializedName("aliases") val aliases: List<String> = emptyList(),
    @SerializedName("mergedIntoBranchId") val mergedIntoBranchId: String = "",
    @SerializedName("archived") val archived: Boolean = false
)

@Keep
data class DeviceVariant(
    @SerializedName("variantId") val variantId: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("type") val type: String = "",
    @SerializedName("platformId") val platformId: String = "",
    @SerializedName("regionHierarchy") val regionHierarchy: List<RegionNode> = emptyList(),
    @SerializedName("branches") val branches: List<BranchTrack> = emptyList(),
    @SerializedName("activeReleasePointers") val activeReleasePointers: Map<String, String> = emptyMap()
)

@Keep
data class RepoEndpoints(
    @SerializedName("repoUrl") val repoUrl: String = "",
    @SerializedName("rawBase") val rawBase: String = "",
    @SerializedName("releasesBase") val releasesBase: String = "",
    @SerializedName("devicesIndex") val devicesIndex: String = "devices/index.json",
    @SerializedName("queriesIndex") val queriesIndex: String = "queries/index.json",
    @SerializedName("rolloutPolicies") val rolloutPolicies: String = "policies/rollout-rules.json",
    @SerializedName("legacyManifest") val legacyManifest: String = "updater.json"
)

@Keep
data class RepoRegistry(
    @SerializedName("manifestVersion") val manifestVersion: String = "3.0.0",
    @SerializedName("schemaVersion") val schemaVersion: String = "3.0",
    @SerializedName("updatedAt") val updatedAt: String = "",
    @SerializedName("repository") val repository: String = "18huh/18huhPOS",
    @SerializedName("branch") val branch: String = "main",
    @SerializedName("activeChannels") val activeChannels: List<String> = emptyList(),
    @SerializedName("endpoints") val endpoints: RepoEndpoints = RepoEndpoints()
)

@Keep
data class DeviceIndexEntry(
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("brand") val brand: String = "",
    @SerializedName("modelSlug") val modelSlug: String = "",
    @SerializedName("displayName") val displayName: String = "",
    @SerializedName("hardwareId") val hardwareId: String = "",
    @SerializedName("oemSkin") val oemSkin: String = "",
    @SerializedName("isArchived") val isArchived: Boolean = false,
    @SerializedName("path") val path: String = ""
)

@Keep
data class DevicesIndex(
    @SerializedName("schemaVersion") val schemaVersion: String = "3.0",
    @SerializedName("updatedAt") val updatedAt: String = "",
    @SerializedName("devices") val devices: List<DeviceIndexEntry> = emptyList()
)

@Keep
data class RegionalMatrixEntry(
    @SerializedName("regionTag") val regionTag: String = "",
    @SerializedName("branchTags") val branchTags: List<String> = emptyList(),
    @SerializedName("cscCode") val cscCode: String = "",
    @SerializedName("rolloutAllowed") val rolloutAllowed: Boolean = true
)

@Keep
data class RollbackPolicy(
    @SerializedName("allowDowngrade") val allowDowngrade: Boolean = false,
    @SerializedName("authorizedRollbackIds") val authorizedRollbackIds: List<String> = emptyList(),
    @SerializedName("requiresUserConsent") val requiresUserConsent: Boolean = true
)

@Keep
data class DeviceProfile(
    @SerializedName("schemaVersion") val schemaVersion: String = "3.0",
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("brand") val brand: String = "",
    @SerializedName("modelSlug") val modelSlug: String = "",
    @SerializedName("displayName") val displayName: String = "",
    @SerializedName("oemSkin") val oemSkin: String = "",
    @SerializedName("codename") val codename: String = "",
    @SerializedName("hardwareId") val hardwareId: String = "",
    @SerializedName("regionModelFormat") val regionModelFormat: String = "",
    @SerializedName("isArchived") val isArchived: Boolean = false,
    @SerializedName("supportedChannels") val supportedChannels: List<String> = emptyList(),
    @SerializedName("variants") val variants: List<DeviceVariant> = emptyList(),
    @SerializedName("regionalMatrix") val regionalMatrix: List<RegionalMatrixEntry> = emptyList(),
    @SerializedName("activeReleases") val activeReleases: Map<String, String> = emptyMap(),
    @SerializedName("rollbackPolicy") val rollbackPolicy: RollbackPolicy = RollbackPolicy()
) {
    /** Returns all active release pointers from both device root and nested variants. */
    fun allActiveReleasePaths(): List<String> =
        (activeReleases.values + variants.flatMap { it.activeReleasePointers.values })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
}

@Keep
data class RolloutStageInfo(
    @SerializedName("mode") val mode: String = "staged",
    @SerializedName("percentage") val percentage: Int = 100,
    @SerializedName("soakHours") val soakHours: Int = 24,
    @SerializedName("status") val status: String = "active",
    @SerializedName("pauseReason") val pauseReason: String = ""
)

@Keep
data class EligibilityRules(
    @SerializedName("allowedRegions") val allowedRegions: List<String> = emptyList(),
    @SerializedName("blockedRegions") val blockedRegions: List<String> = emptyList(),
    @SerializedName("allowedBranches") val allowedBranches: List<String> = emptyList(),
    @SerializedName("requiresOptIn") val requiresOptIn: Boolean = false,
    @SerializedName("minBatteryPercent") val minBatteryPercent: Int = 35,
    @SerializedName("minFreeStorageMb") val minFreeStorageMb: Int = 1024
)

@Keep
data class ChecksumsInfo(
    @SerializedName("sha256") val sha256: String = ""
)

@Keep
data class DeprecationInfo(
    @SerializedName("isDeprecated") val isDeprecated: Boolean = false,
    @SerializedName("reason") val reason: String = ""
)

@Keep
data class ModularReleasePayload(
    @SerializedName("schemaVersion") val schemaVersion: String = "3.0",
    @SerializedName("releaseId") val releaseId: String = "",
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("variantId") val variantId: String = "",
    @SerializedName("brand") val brand: String = "",
    @SerializedName("modelSlug") val modelSlug: String = "",
    @SerializedName("version") val version: String = "",
    @SerializedName("versionCode") val versionCode: Int = 0,
    @SerializedName("buildString") val buildString: String = "",
    @SerializedName("channel") val channel: String = "",
    @SerializedName("releaseType") val releaseType: String = "full",
    @SerializedName("releaseDate") val releaseDate: String = "",
    @SerializedName("size") val size: String = "",
    @SerializedName("minFromVersion") val minFromVersion: String = "",
    @SerializedName("minFromVersionCode") val minFromVersionCode: Int = 0,
    @SerializedName("regionPath") val regionPath: List<String> = emptyList(),
    @SerializedName("regionalRom") val regionalRom: String = "",
    @SerializedName("rolloutStage") val rolloutStage: RolloutStageInfo = RolloutStageInfo(),
    @SerializedName("eligibilityRules") val eligibilityRules: EligibilityRules = EligibilityRules(),
    @SerializedName("checksums") val checksums: ChecksumsInfo = ChecksumsInfo(),
    @SerializedName("downloadUrls") val downloadUrls: List<String> = emptyList(),
    @SerializedName("changelog") val changelog: String = "",
    @SerializedName("owner") val owner: String = "",
    @SerializedName("approver") val approver: String = "",
    @SerializedName("deprecation") val deprecation: DeprecationInfo = DeprecationInfo(),
    @SerializedName("isAuthorizedRollback") val isAuthorizedRollback: Boolean = false
)

@Keep
data class BlackoutWindow(
    @SerializedName("id") val id: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("daysOfWeek") val daysOfWeek: List<String> = emptyList(),
    @SerializedName("blockedChannels") val blockedChannels: List<String> = emptyList(),
    @SerializedName("reason") val reason: String = ""
)

@Keep
data class AnomalyThresholds(
    @SerializedName("maxFailedInstallRatio") val maxFailedInstallRatio: Double = 0.05,
    @SerializedName("maxHighSeverityQueriesPerBuild") val maxHighSeverityQueriesPerBuild: Int = 3,
    @SerializedName("autoPauseOnHashMismatch") val autoPauseOnHashMismatch: Boolean = true
)

@Keep
data class PolicyPrerequisites(
    @SerializedName("minBatteryPercent") val minBatteryPercent: Int = 35,
    @SerializedName("minFreeStorageMb") val minFreeStorageMb: Int = 1024
)

@Keep
data class ScopedPolicyRule(
    @SerializedName("policyId") val policyId: String = "",
    @SerializedName("scopeType") val scopeType: String = "global", // global | brand | region | device | variant
    @SerializedName("scopeKey") val scopeKey: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("channels") val channels: List<String> = emptyList(),
    @SerializedName("releaseTypes") val releaseTypes: List<String> = emptyList(),
    @SerializedName("stagedPercent") val stagedPercent: Int? = null,
    @SerializedName("soakHours") val soakHours: Int? = null,
    @SerializedName("minFromVersionCode") val minFromVersionCode: Int? = null,
    @SerializedName("maxVersionJump") val maxVersionJump: Int? = null,
    @SerializedName("branchSwitchPolicy") val branchSwitchPolicy: String = "",
    @SerializedName("allowDowngrade") val allowDowngrade: Boolean? = null,
    @SerializedName("allowedRegions") val allowedRegions: List<String> = emptyList(),
    @SerializedName("blockedRegions") val blockedRegions: List<String> = emptyList(),
    @SerializedName("holdPaused") val holdPaused: Boolean = false,
    @SerializedName("holdReason") val holdReason: String = "",
    @SerializedName("availabilityWindowStart") val availabilityWindowStart: String = "",
    @SerializedName("availabilityWindowEnd") val availabilityWindowEnd: String = ""
)

@Keep
data class RolloutPolicyRules(
    @SerializedName("schemaVersion") val schemaVersion: String = "3.0",
    @SerializedName("updatedAt") val updatedAt: String = "",
    @SerializedName("waveTargets") val waveTargets: List<Int> = listOf(1, 5, 25, 50, 100),
    @SerializedName("defaultSoakHours") val defaultSoakHours: Map<String, Int> = emptyMap(),
    @SerializedName("prerequisites") val prerequisites: PolicyPrerequisites = PolicyPrerequisites(),
    @SerializedName("blackoutWindows") val blackoutWindows: List<BlackoutWindow> = emptyList(),
    @SerializedName("regionalBlocks") val regionalBlocks: List<String> = emptyList(),
    @SerializedName("anomalyThresholds") val anomalyThresholds: AnomalyThresholds = AnomalyThresholds(),
    @SerializedName("emergencyPauseActive") val emergencyPauseActive: Boolean = false,
    @SerializedName("configurableChannels") val configurableChannels: List<ConfigurableChannelDef> = emptyList(),
    @SerializedName("configurableReleaseTypes") val configurableReleaseTypes: List<String> = listOf("full", "incremental", "delta", "hotfix", "rollback"),
    @SerializedName("scopedPolicies") val scopedPolicies: List<ScopedPolicyRule> = emptyList()
)

@Keep
data class QueryIndexEntry(
    @SerializedName("queryId") val queryId: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("variantId") val variantId: String = "",
    @SerializedName("channel") val channel: String = "",
    @SerializedName("regionTag") val regionTag: String = "",
    @SerializedName("subRegionTag") val subRegionTag: String = "",
    @SerializedName("regionalRom") val regionalRom: String = "",
    @SerializedName("branchTag") val branchTag: String = "",
    @SerializedName("severity") val severity: String = "medium",
    @SerializedName("status") val status: String = "new",
    @SerializedName("assignedTeam") val assignedTeam: String = "",
    @SerializedName("linkedReleaseId") val linkedReleaseId: String = "",
    @SerializedName("linkedPolicyId") val linkedPolicyId: String = "",
    @SerializedName("path") val path: String = ""
)

@Keep
data class QueriesIndex(
    @SerializedName("schemaVersion") val schemaVersion: String = "3.0",
    @SerializedName("updatedAt") val updatedAt: String = "",
    @SerializedName("queries") val queries: List<QueryIndexEntry> = emptyList()
)

@Keep
data class QueryItemV2(
    @SerializedName("schemaVersion") val schemaVersion: String = "3.0",
    @SerializedName("queryId") val queryId: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("details") val details: String = "",
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("variantId") val variantId: String = "",
    @SerializedName("regionPath") val regionPath: List<String> = emptyList(),
    @SerializedName("regionTag") val regionTag: String = "",
    @SerializedName("subRegionTag") val subRegionTag: String = "",
    @SerializedName("regionalRom") val regionalRom: String = "",
    @SerializedName("branchTag") val branchTag: String = "",
    @SerializedName("buildString") val buildString: String = "",
    @SerializedName("channel") val channel: String = "",
    @SerializedName("severity") val severity: String = "medium",
    @SerializedName("status") val status: String = "new",
    @SerializedName("assignedTeam") val assignedTeam: String = "",
    @SerializedName("linkedReleaseId") val linkedReleaseId: String = "",
    @SerializedName("linkedPolicyId") val linkedPolicyId: String = "",
    @SerializedName("tags") val tags: List<String> = emptyList(),
    @SerializedName("createdAt") val createdAt: String = "",
    @SerializedName("responseNote") val responseNote: String = "",
    @SerializedName("resolutionNote") val resolutionNote: String = ""
)

@Keep
data class ModularRepoSnapshot(
    val registry: RepoRegistry = RepoRegistry(),
    val devicesIndex: DevicesIndex = DevicesIndex(),
    val devices: List<DeviceProfile> = emptyList(),
    val releases: List<ModularReleasePayload> = emptyList(),
    val queriesIndex: QueriesIndex = QueriesIndex(),
    val queries: List<QueryItemV2> = emptyList(),
    val policies: RolloutPolicyRules = RolloutPolicyRules(),
    val sourceLabel: String = "Cached",
    val isOfflineOrCached: Boolean = true,
    val syncedAtMs: Long = 0L,
    val errorSummary: String? = null
)
