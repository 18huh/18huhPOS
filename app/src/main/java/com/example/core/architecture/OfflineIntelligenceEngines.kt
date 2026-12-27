package com.example.core.architecture

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class AvailabilityStatus(val label: String) {
    AVAILABLE_NOW("Available"),
    STAGED_ROLLOUT("Staged"),
    HOLD("Hold"),
    EARLY_ACCESS_OPT_IN("Opt-In Required"),
    PREREQUISITE_REQUIRED("Prerequisite Required"),
    BRANCH_TRANSITION_NOTICE("Branch Transition Notice"),
    PAUSED_HALTED("Paused"),
    UP_TO_DATE("Up to Date"),
    NO_MATCH_FOUND("No Match"),
    NOT_ELIGIBLE("Not Eligible")
}

data class ResolvedPolicy(
    val appliedPolicyIds: List<String> = emptyList(),
    val stagedPercentCap: Int = 100,
    val soakHours: Int = 24,
    val minFromVersionCode: Int = 0,
    val maxVersionJump: Int = 0,
    val branchSwitchPolicy: BranchSwitchRule = BranchSwitchRule.ALLOW,
    val allowDowngrade: Boolean = false,
    val allowedChannels: Set<String> = emptySet(),
    val allowedReleaseTypes: Set<String> = emptySet(),
    val allowedRegions: Set<String> = emptySet(),
    val blockedRegions: Set<String> = emptySet(),
    val holdPaused: Boolean = false,
    val holdReason: String = "",
    val availabilityWindowStart: String = "",
    val availabilityWindowEnd: String = ""
)

/**
 * Deterministic 4-tier Policy Inheritance Engine:
 * Global -> Brand/Region (Sub-Region) -> Device Model -> Variant Override
 */
object PolicyResolutionEngine {
    fun resolve(
        globalPolicy: RolloutPolicyRules,
        device: DeviceProfile?,
        variant: DeviceVariant? = null,
        regionPath: List<String> = emptyList(),
        channelKey: String = ""
    ): ResolvedPolicy {
        val applied = mutableListOf<String>()
        var stagedCap = 100
        var soak = globalPolicy.defaultSoakHours[channelKey] ?: 24
        var minFrom = 0
        var maxJump = 0
        var branchRule = BranchSwitchRule.ALLOW
        var allowDowngrade = device?.rollbackPolicy?.allowDowngrade ?: false
        var allowedChannels = emptySet<String>()
        var allowedTypes = globalPolicy.configurableReleaseTypes.map { it.lowercase(Locale.US) }.toSet()
        var allowedRegions = emptySet<String>()
        val blockedRegions = globalPolicy.regionalBlocks.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toMutableSet()
        var holdPaused = globalPolicy.emergencyPauseActive
        var holdReason = if (globalPolicy.emergencyPauseActive) "Global rollout pause is active." else ""
        var winStart = ""
        var winEnd = ""

        val normRegionPath = regionPath.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }

        val applicable = globalPolicy.scopedPolicies
            .filter { rule ->
                when (PolicyScopeType.fromKey(rule.scopeType)) {
                    PolicyScopeType.GLOBAL -> true
                    PolicyScopeType.BRAND -> device != null && rule.scopeKey.equals(device.brand, ignoreCase = true)
                    PolicyScopeType.REGION -> normRegionPath.any { it.equals(rule.scopeKey.trim(), ignoreCase = true) }
                    PolicyScopeType.DEVICE -> device != null && (
                        rule.scopeKey.equals(device.deviceId, ignoreCase = true) ||
                            rule.scopeKey.equals(device.modelSlug, ignoreCase = true)
                        )
                    PolicyScopeType.VARIANT -> variant != null && rule.scopeKey.equals(variant.variantId, ignoreCase = true)
                }
            }
            .sortedBy { PolicyScopeType.fromKey(it.scopeType).precedence }

        applicable.forEach { rule ->
            if (rule.policyId.isNotBlank()) applied.add(rule.policyId)
            rule.stagedPercent?.let { stagedCap = it.coerceIn(0, 100) }
            rule.soakHours?.let { if (it >= 0) soak = it }
            rule.minFromVersionCode?.let { if (it >= 0) minFrom = maxOf(minFrom, it) }
            rule.maxVersionJump?.let { if (it > 0) maxJump = it }
            if (rule.branchSwitchPolicy.isNotBlank()) branchRule = BranchSwitchRule.fromKey(rule.branchSwitchPolicy)
            rule.allowDowngrade?.let { allowDowngrade = it }
            if (rule.channels.isNotEmpty()) allowedChannels = rule.channels.map { it.trim().lowercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
            if (rule.releaseTypes.isNotEmpty()) allowedTypes = rule.releaseTypes.map { it.trim().lowercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
            if (rule.allowedRegions.isNotEmpty()) allowedRegions = rule.allowedRegions.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
            if (rule.blockedRegions.isNotEmpty()) blockedRegions.addAll(rule.blockedRegions.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() })
            if (rule.holdPaused) {
                holdPaused = true
                if (rule.holdReason.isNotBlank()) holdReason = rule.holdReason
            }
            if (rule.availabilityWindowStart.isNotBlank()) winStart = rule.availabilityWindowStart
            if (rule.availabilityWindowEnd.isNotBlank()) winEnd = rule.availabilityWindowEnd
        }

        return ResolvedPolicy(
            appliedPolicyIds = applied,
            stagedPercentCap = stagedCap,
            soakHours = soak,
            minFromVersionCode = minFrom,
            maxVersionJump = maxJump,
            branchSwitchPolicy = branchRule,
            allowDowngrade = allowDowngrade,
            allowedChannels = allowedChannels,
            allowedReleaseTypes = allowedTypes,
            allowedRegions = allowedRegions,
            blockedRegions = blockedRegions,
            holdPaused = holdPaused,
            holdReason = holdReason,
            availabilityWindowStart = winStart,
            availabilityWindowEnd = winEnd
        )
    }
}

data class AvailabilityEvaluation(
    val channelKey: String,
    val channelLabel: String,
    val status: AvailabilityStatus,
    val release: ModularReleasePayload? = null,
    val headline: String,
    val plainReason: String,
    val wavePercentage: Int = 0,
    val soakHours: Int = 0,
    val requiresOptIn: Boolean = false,
    val prerequisiteNote: String = "",
    val appliedPolicyIds: List<String> = emptyList(),
    val canDownloadNow: Boolean = false
)

data class DeviceEvalContext(
    val deviceId: String,
    val variantId: String = "",
    val hardwareId: String = "",
    val regionPath: List<String> = emptyList(),
    val regionalRom: String = "",
    val branchTag: String = "",
    val currentBuildString: String = "",
    val currentVersionCode: Int,
    val batteryPercent: Int = 80,
    val freeStorageMb: Int = 4096,
    val optedInChannels: Set<String> = emptySet(),
    val rolloutBucketPercent: Int = 15,
    val evaluationDateYyyyMmDd: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
)

/**
 * Deterministic Eligibility & Availability Engine (NO AI / Zero Hardcoded Regions or Branches).
 */
object EligibilityEngine {
    private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")

    fun resolveCanonicalBranch(variant: DeviceVariant?, branchInput: String): Pair<String, Boolean> {
        val clean = branchInput.trim()
        if (clean.isBlank() || variant == null) return clean to false
        var current = clean
        var merged = false
        val visited = mutableSetOf<String>()
        while (visited.add(current.lowercase(Locale.US))) {
            val matched = variant.branches.firstOrNull { bt ->
                bt.branchId.equals(current, ignoreCase = true) ||
                    bt.displayName.equals(current, ignoreCase = true) ||
                    bt.aliases.any { it.equals(current, ignoreCase = true) }
            } ?: break
            if (matched.mergedIntoBranchId.isNotBlank() &&
                !matched.mergedIntoBranchId.equals(matched.branchId, ignoreCase = true)
            ) {
                current = matched.mergedIntoBranchId.trim()
                merged = true
            } else {
                current = matched.branchId
                break
            }
        }
        return current to merged
    }

    fun evaluateRelease(
        device: DeviceProfile?,
        variant: DeviceVariant?,
        channelKey: String,
        channelLabel: String,
        release: ModularReleasePayload?,
        ctx: DeviceEvalContext,
        policy: RolloutPolicyRules
    ): AvailabilityEvaluation {
        val resolvedPolicy = PolicyResolutionEngine.resolve(
            globalPolicy = policy,
            device = device,
            variant = variant,
            regionPath = ctx.regionPath,
            channelKey = channelKey
        )

        if (release == null) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.NO_MATCH_FOUND,
                headline = "No $channelLabel release matched",
                plainReason = "No verified package is currently assigned to this device, variant, or region selection.",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        val primaryUrl = release.downloadUrls.firstOrNull().orEmpty().trim()
        val hasValidUrl = primaryUrl.startsWith("https://") || primaryUrl.startsWith("http://127.0.0.1")
        val hasValidSha = release.checksums.sha256.matches(SHA256_REGEX)
        if (!hasValidUrl || !hasValidSha || release.version.isBlank() || release.versionCode <= 0) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.NOT_ELIGIBLE,
                release = release,
                headline = "Verification pending",
                plainReason = "This release is missing valid HTTPS download URL or SHA-256 checksum metadata.",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        // Policy channel & type gating
        if (resolvedPolicy.allowedChannels.isNotEmpty() && channelKey.lowercase(Locale.US) !in resolvedPolicy.allowedChannels) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.HOLD,
                release = release,
                headline = "Channel restricted by policy",
                plainReason = "Active upgrade policies do not currently enable the $channelLabel channel for this selection.",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }
        if (resolvedPolicy.allowedReleaseTypes.isNotEmpty() &&
            release.releaseType.isNotBlank() &&
            release.releaseType.lowercase(Locale.US) !in resolvedPolicy.allowedReleaseTypes
        ) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.NOT_ELIGIBLE,
                release = release,
                headline = "Package type gated",
                plainReason = "Release type '${release.releaseType}' is currently restricted by policy.",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        // Global/scoped pause or release pause/halt/deprecation
        if (resolvedPolicy.holdPaused ||
            release.rolloutStage.status.equals("paused", ignoreCase = true) ||
            release.rolloutStage.status.equals("halted", ignoreCase = true) ||
            release.deprecation.isDeprecated
        ) {
            val reason = when {
                resolvedPolicy.holdPaused && resolvedPolicy.holdReason.isNotBlank() -> resolvedPolicy.holdReason
                release.rolloutStage.pauseReason.isNotBlank() -> release.rolloutStage.pauseReason
                release.deprecation.isDeprecated -> release.deprecation.reason.ifBlank { "This release has been deprecated." }
                else -> "This rollout is temporarily paused."
            }
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.PAUSED_HALTED,
                release = release,
                headline = "Paused",
                plainReason = reason,
                wavePercentage = minOf(release.rolloutStage.percentage, resolvedPolicy.stagedPercentCap),
                soakHours = maxOf(release.rolloutStage.soakHours, resolvedPolicy.soakHours),
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        // Availability window check (YYYY-MM-DD lexicographic compare)
        if ((resolvedPolicy.availabilityWindowStart.isNotBlank() && ctx.evaluationDateYyyyMmDd < resolvedPolicy.availabilityWindowStart) ||
            (resolvedPolicy.availabilityWindowEnd.isNotBlank() && ctx.evaluationDateYyyyMmDd > resolvedPolicy.availabilityWindowEnd)
        ) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.HOLD,
                release = release,
                headline = "Outside availability window",
                plainReason = "This update is scheduled between ${resolvedPolicy.availabilityWindowStart.ifBlank { "now" }} and ${resolvedPolicy.availabilityWindowEnd.ifBlank { "open" }}.",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        // Region hierarchy node hold check
        val heldNode = findHeldRegionNode(variant?.regionHierarchy.orEmpty(), ctx.regionPath)
        if (heldNode != null) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.HOLD,
                release = release,
                headline = "Regional hold (${heldNode.label.ifBlank { heldNode.code }})",
                plainReason = heldNode.holdReason.ifBlank { "Rollouts are currently held for ${heldNode.label.ifBlank { heldNode.code }}." },
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        // Policy / release regional allow/block checks (dynamic tags only)
        val normRegions = ctx.regionPath.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }
        val policyBlocked = normRegions.firstOrNull { it in resolvedPolicy.blockedRegions }
        val releaseBlocked = normRegions.firstOrNull { tag ->
            release.eligibilityRules.blockedRegions.any { it.equals(tag, ignoreCase = true) }
        }
        val effectiveAllow = if (resolvedPolicy.allowedRegions.isNotEmpty()) resolvedPolicy.allowedRegions
        else release.eligibilityRules.allowedRegions.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()

        if (policyBlocked != null || releaseBlocked != null) {
            val tag = policyBlocked ?: releaseBlocked.orEmpty()
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.HOLD,
                release = release,
                headline = "On hold ($tag)",
                plainReason = "This update is temporarily held for region '$tag' by rollout policy.",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }
        if (effectiveAllow.isNotEmpty() && normRegions.isNotEmpty() && normRegions.none { it in effectiveAllow }) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.HOLD,
                release = release,
                headline = "Not open for selected region",
                plainReason = "Allowed targets for this build: ${effectiveAllow.joinToString(", ")}.",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        // Downgrade protection
        val rollbackAllowed = release.isAuthorizedRollback &&
            (resolvedPolicy.allowDowngrade || (device != null && release.releaseId in device.rollbackPolicy.authorizedRollbackIds))
        if (release.versionCode < ctx.currentVersionCode && !rollbackAllowed && !resolvedPolicy.allowDowngrade) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.UP_TO_DATE,
                release = release,
                headline = "Up to date",
                plainReason = "Your current build (${ctx.currentVersionCode}) is newer than ${release.version}. Downgrades are protected unless authorized.",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }
        if (release.versionCode == ctx.currentVersionCode && !rollbackAllowed) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.UP_TO_DATE,
                release = release,
                headline = "Up to date",
                plainReason = "You are already on ${release.version} ($channelLabel).",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        // Device / variant compatibility
        if (device != null && release.deviceId.isNotBlank() && !release.deviceId.equals(device.deviceId, ignoreCase = true)) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.NOT_ELIGIBLE,
                release = release,
                headline = "Different device target",
                plainReason = "This build targets ${release.modelSlug}, not ${device.displayName}.",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }
        if (release.variantId.isNotBlank() && ctx.variantId.isNotBlank() && !release.variantId.equals(ctx.variantId, ignoreCase = true)) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.NOT_ELIGIBLE,
                release = release,
                headline = "Different variant target",
                plainReason = "This package is configured for variant '${release.variantId}'.",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        // Dynamic branch resolution, merge detection & branch-switch policy
        val (canonicalBranch, wasMerged) = resolveCanonicalBranch(variant, ctx.branchTag)
        val allowedBranches = release.eligibilityRules.allowedBranches.map { it.trim() }.filter { it.isNotBlank() }
        val branchMatches = allowedBranches.isEmpty() ||
            canonicalBranch.isBlank() ||
            allowedBranches.any { it.equals(canonicalBranch, ignoreCase = true) }

        if (!branchMatches) {
            return when (resolvedPolicy.branchSwitchPolicy) {
                BranchSwitchRule.BLOCK -> AvailabilityEvaluation(
                    channelKey = channelKey,
                    channelLabel = channelLabel,
                    status = AvailabilityStatus.HOLD,
                    release = release,
                    headline = "Branch switch blocked",
                    plainReason = "Policy blocks moving from '${ctx.branchTag}' to '${allowedBranches.joinToString(", ")}'.",
                    appliedPolicyIds = resolvedPolicy.appliedPolicyIds
                )
                BranchSwitchRule.REQUIRE_APPROVAL -> AvailabilityEvaluation(
                    channelKey = channelKey,
                    channelLabel = channelLabel,
                    status = AvailabilityStatus.BRANCH_TRANSITION_NOTICE,
                    release = release,
                    headline = "Branch Transition Notice",
                    plainReason = "Switching from '${ctx.branchTag}' to '${allowedBranches.joinToString(", ")}' requires approval before installation.",
                    appliedPolicyIds = resolvedPolicy.appliedPolicyIds
                )
                BranchSwitchRule.ALLOW -> AvailabilityEvaluation(
                    channelKey = channelKey,
                    channelLabel = channelLabel,
                    status = AvailabilityStatus.BRANCH_TRANSITION_NOTICE,
                    release = release,
                    headline = "Branch Transition Notice",
                    plainReason = "This package moves your device from '${ctx.branchTag}' to '${allowedBranches.joinToString(", ")}'.",
                    appliedPolicyIds = resolvedPolicy.appliedPolicyIds,
                    canDownloadNow = true
                )
            }
        }

        // Prerequisite version & max version jump checks
        val requiredFrom = maxOf(release.minFromVersionCode, resolvedPolicy.minFromVersionCode)
        if (requiredFrom > 0 && ctx.currentVersionCode < requiredFrom && !rollbackAllowed) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.PREREQUISITE_REQUIRED,
                release = release,
                headline = "Prerequisite build required",
                plainReason = "Install build $requiredFrom${if (release.minFromVersion.isNotBlank()) " (${release.minFromVersion})" else ""} before upgrading to ${release.version}.",
                prerequisiteNote = "Minimum build: $requiredFrom",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }
        if (resolvedPolicy.maxVersionJump > 0 && (release.versionCode - ctx.currentVersionCode) > resolvedPolicy.maxVersionJump && !rollbackAllowed) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.PREREQUISITE_REQUIRED,
                release = release,
                headline = "Intermediate step required",
                plainReason = "Version jump (${release.versionCode - ctx.currentVersionCode}) exceeds policy limit (${resolvedPolicy.maxVersionJump}). Install an intermediate release first.",
                prerequisiteNote = "Max jump: ${resolvedPolicy.maxVersionJump}",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        // Battery & storage prerequisites
        val minBattery = maxOf(release.eligibilityRules.minBatteryPercent, policy.prerequisites.minBatteryPercent)
        val minStorage = maxOf(release.eligibilityRules.minFreeStorageMb, policy.prerequisites.minFreeStorageMb)
        if (ctx.batteryPercent < minBattery || ctx.freeStorageMb < minStorage) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.PREREQUISITE_REQUIRED,
                release = release,
                headline = "Device check needed",
                plainReason = "Ensure at least $minBattery% battery and $minStorage MB free storage before installing ${release.version}.",
                prerequisiteNote = "Battery >= $minBattery% • Storage >= $minStorage MB",
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        // Opt-in check
        val chDef = policy.configurableChannels.firstOrNull { it.channelId.equals(channelKey, ignoreCase = true) }
        val needsOptIn = release.eligibilityRules.requiresOptIn ||
            (chDef?.requiresOptIn ?: (OtaChannelV2.fromKey(channelKey)?.requiresOptInByDefault == true))
        val optedInLower = ctx.optedInChannels.map { it.trim().lowercase(Locale.US) }.toSet()
        if (needsOptIn && channelKey.trim().lowercase(Locale.US) !in optedInLower) {
            return AvailabilityEvaluation(
                channelKey = channelKey,
                channelLabel = channelLabel,
                status = AvailabilityStatus.EARLY_ACCESS_OPT_IN,
                release = release,
                headline = "$channelLabel opt-in required",
                plainReason = "Enable $channelLabel under Channel Preferences to access ${release.version}.",
                requiresOptIn = true,
                appliedPolicyIds = resolvedPolicy.appliedPolicyIds
            )
        }

        // Staged rollout wave % (clamped by policy cap)
        val effectivePct = minOf(release.rolloutStage.percentage, resolvedPolicy.stagedPercentCap).coerceIn(0, 100)
        val soak = maxOf(release.rolloutStage.soakHours, resolvedPolicy.soakHours)
        if ((release.rolloutStage.mode.equals("staged", ignoreCase = true) || effectivePct < 100) && effectivePct < 100) {
            if (ctx.rolloutBucketPercent >= effectivePct) {
                return AvailabilityEvaluation(
                    channelKey = channelKey,
                    channelLabel = channelLabel,
                    status = AvailabilityStatus.STAGED_ROLLOUT,
                    release = release,
                    headline = "Staged ($effectivePct%)",
                    plainReason = "${release.version} is rolling out in waves ($effectivePct% active, ${soak}h soak). Your device will receive it automatically in an upcoming wave.",
                    wavePercentage = effectivePct,
                    soakHours = soak,
                    appliedPolicyIds = resolvedPolicy.appliedPolicyIds
                )
            }
        }

        val transitionNote = if (wasMerged) " (branch '${ctx.branchTag}' migrated to '$canonicalBranch')" else ""
        return AvailabilityEvaluation(
            channelKey = channelKey,
            channelLabel = channelLabel,
            status = AvailabilityStatus.AVAILABLE_NOW,
            release = release,
            headline = if (rollbackAllowed) "Authorized rollback ready" else "${release.version} is available",
            plainReason = "Verified match for your selected device, variant, region, and policy rules$transitionNote.",
            wavePercentage = effectivePct,
            soakHours = soak,
            appliedPolicyIds = resolvedPolicy.appliedPolicyIds,
            canDownloadNow = true
        )
    }

    private fun findHeldRegionNode(nodes: List<RegionNode>, regionPath: List<String>): RegionNode? {
        if (nodes.isEmpty() || regionPath.isEmpty()) return null
        val target = regionPath.first().trim()
        val matched = nodes.firstOrNull { node ->
            node.code.equals(target, ignoreCase = true) ||
                node.id.equals(target, ignoreCase = true) ||
                node.label.equals(target, ignoreCase = true)
        } ?: return null
        if (!matched.rolloutAllowed) return matched
        return if (regionPath.size > 1) findHeldRegionNode(matched.children, regionPath.drop(1)) else null
    }

    fun evaluateMatrix(
        device: DeviceProfile?,
        variant: DeviceVariant?,
        releases: List<ModularReleasePayload>,
        ctx: DeviceEvalContext,
        policy: RolloutPolicyRules
    ): List<AvailabilityEvaluation> {
        val channelKeys = buildList {
            addAll(policy.configurableChannels.map { it.channelId })
            device?.supportedChannels?.let { addAll(it) }
            addAll(releases.map { it.channel })
        }.map { it.trim() }.filter { it.isNotBlank() }.distinct()

        if (channelKeys.isEmpty()) return emptyList()

        val normCtxRegions = ctx.regionPath.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }
        val deviceReleases = releases.filter { rel ->
            device == null || rel.deviceId.equals(device.deviceId, ignoreCase = true)
        }
        return channelKeys.map { key ->
            val label = OtaChannelV2.displayNameFor(key, policy.configurableChannels)
            val channelCandidates = deviceReleases
                .filter { it.channel.equals(key, ignoreCase = true) }
                .filter { it.variantId.isBlank() || ctx.variantId.isBlank() || it.variantId.equals(ctx.variantId, ignoreCase = true) }
            val regionMatched = if (normCtxRegions.isNotEmpty()) {
                channelCandidates.filter { rel ->
                    val relRegions = (rel.regionPath + rel.eligibilityRules.allowedRegions)
                        .map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }
                    relRegions.isEmpty() || relRegions.any { it in normCtxRegions }
                }
            } else emptyList()
            val candidate = (if (regionMatched.isNotEmpty()) regionMatched else channelCandidates)
                .maxByOrNull { it.versionCode }
            evaluateRelease(device, variant, key, label, candidate, ctx, policy)
        }
    }
}

data class RolloutRecommendation(
    val nextWavePercent: Int,
    val recommendedSoakHours: Int,
    val isInBlackoutWindow: Boolean,
    val blackoutReason: String,
    val waveSequence: List<Int>,
    val summary: String
)

object RolloutAdvisorEngine {
    fun advise(
        channelKey: String,
        currentPercent: Int,
        policy: RolloutPolicyRules,
        dayOfWeekName: String = currentDayOfWeekName()
    ): RolloutRecommendation {
        val waves = policy.waveTargets.ifEmpty { listOf(1, 5, 25, 50, 100) }.sorted()
        val nextWave = waves.firstOrNull { it > currentPercent } ?: 100
        val soak = policy.defaultSoakHours[channelKey]
            ?: policy.configurableChannels.firstOrNull { it.channelId.equals(channelKey, true) }?.defaultSoakHours
            ?: 24
        val activeBlackout = policy.blackoutWindows.firstOrNull { bw ->
            bw.daysOfWeek.any { it.equals(dayOfWeekName, ignoreCase = true) } &&
                bw.blockedChannels.any { it.equals(channelKey, ignoreCase = true) }
        }
        val summary = if (activeBlackout != null) {
            "Hold widening today (${activeBlackout.label}). Resume $nextWave% after blackout with ${soak}h soak."
        } else if (currentPercent >= 100) {
            "At 100% coverage. Maintain monitoring for ${soak}h soak completion."
        } else {
            "Advance from $currentPercent% -> $nextWave% after a ${soak}h clean soak window."
        }
        return RolloutRecommendation(nextWave, soak, activeBlackout != null, activeBlackout?.reason.orEmpty(), waves, summary)
    }

    private fun currentDayOfWeekName(): String = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "MONDAY"
        Calendar.TUESDAY -> "TUESDAY"
        Calendar.WEDNESDAY -> "WEDNESDAY"
        Calendar.THURSDAY -> "THURSDAY"
        Calendar.FRIDAY -> "FRIDAY"
        Calendar.SATURDAY -> "SATURDAY"
        Calendar.SUNDAY -> "SUNDAY"
        else -> "MONDAY"
    }
}

data class RiskFinding(
    val severity: String,
    val code: String,
    val message: String,
    val recommendedAction: String
)

object RiskAnomalyEngine {
    fun analyzeRelease(
        release: ModularReleasePayload,
        queries: List<QueryItemV2>,
        policy: RolloutPolicyRules,
        failedInstallRatio: Double = 0.0,
        hashMismatchDetected: Boolean = false
    ): List<RiskFinding> {
        val findings = mutableListOf<RiskFinding>()
        val linked = queries.filter { it.linkedReleaseId == release.releaseId }
        val highSev = linked.count { it.severity.equals("high", true) || it.severity.equals("critical", true) }

        if (hashMismatchDetected && policy.anomalyThresholds.autoPauseOnHashMismatch) {
            findings.add(RiskFinding("CRITICAL", "HASH_MISMATCH", "SHA-256 mismatch detected for ${release.version}.", "Auto-pause rollout immediately."))
        }
        if (failedInstallRatio >= policy.anomalyThresholds.maxFailedInstallRatio) {
            findings.add(RiskFinding("CRITICAL", "FAILED_INSTALL_SPIKE", "Failed install ratio (${"%.1f".format(failedInstallRatio * 100)}%) exceeds threshold.", "Halt widening and prepare rollback or hotfix."))
        }
        if (highSev >= policy.anomalyThresholds.maxHighSeverityQueriesPerBuild) {
            findings.add(RiskFinding("WARN", "HIGH_SEV_SPIKE", "$highSev high-severity reports linked to ${release.version}.", "Review linked queries before widening wave percentage."))
        }
        linked.filter { it.severity.equals("high", true) || it.severity.equals("critical", true) }
            .groupBy { it.subRegionTag.ifBlank { it.regionTag }.uppercase(Locale.US) }
            .filter { (k, list) -> k.isNotBlank() && list.size >= 2 }
            .forEach { (reg, list) ->
                findings.add(RiskFinding("WARN", "REGIONAL_REGRESSION_$reg", "Cluster of ${list.size} high-severity reports in $reg.", "Consider applying a scoped hold policy for $reg."))
            }
        if (findings.isEmpty()) {
            findings.add(RiskFinding("OK", "HEALTHY", "No anomalies detected for ${release.version}.", "Cleared for normal soak monitoring."))
        }
        return findings
    }
}

data class TriageResult(
    val predictedSeverity: String,
    val suggestedTeam: String,
    val suggestedTags: List<String>,
    val clusterKey: String,
    val matchedReleaseId: String
)

object QueryTriageEngine {
    fun triage(query: QueryItemV2, releases: List<ModularReleasePayload>): TriageResult {
        val text = "${query.title} ${query.details}".lowercase(Locale.US)
        val tags = mutableListOf<String>()
        if (text.contains("bootloop") || text.contains("brick") || text.contains("crash") || text.contains("freeze")) tags.add("critical-stability")
        if (text.contains("wifi") || text.contains("wi-fi") || text.contains("network") || text.contains("signal")) tags.add("connectivity")
        if (text.contains("battery") || text.contains("drain") || text.contains("heat") || text.contains("thermal")) tags.add("power")
        if (text.contains("checksum") || text.contains("sha") || text.contains("corrupt") || text.contains("download")) tags.add("ota-delivery")
        if (text.contains("region") || text.contains("branch") || text.contains("hold") || text.contains("policy")) tags.add("eligibility")
        if (tags.isEmpty()) tags.add("general")

        val severity = when {
            "critical-stability" in tags || "checksum" in text -> "critical"
            "connectivity" in tags || "power" in tags || "ota-delivery" in tags -> "high"
            "eligibility" in tags -> "medium"
            else -> "low"
        }
        val team = when {
            "ota-delivery" in tags -> "Fleet Ops"
            "eligibility" in tags -> "QA Engineer"
            else -> "Release Lead"
        }
        val matched = releases.firstOrNull { rel ->
            query.buildString.isNotBlank() &&
                (rel.buildString.equals(query.buildString, ignoreCase = true) ||
                    (rel.version.isNotBlank() && query.buildString.contains(rel.version, ignoreCase = true)))
        }?.releaseId.orEmpty()
        val scope = listOf(query.deviceId, query.variantId, query.regionTag, query.subRegionTag, query.branchTag)
            .filter { it.isNotBlank() }.joinToString(":")
        return TriageResult(severity, team, tags.distinct(), "${scope.ifBlank { "unscoped" }}:${tags.first()}", matched)
    }

    fun groupByCluster(queries: List<QueryItemV2>, releases: List<ModularReleasePayload>): Map<String, List<QueryItemV2>> =
        queries.groupBy { triage(it, releases).clusterKey }
}

data class SchemaIssue(val severity: String, val path: String, val message: String)

object ModularSchemaValidator {
    private val SHA_REGEX = Regex("^[a-fA-F0-9]{64}$")

    fun validateSnapshot(snapshot: ModularRepoSnapshot): List<SchemaIssue> {
        val issues = mutableListOf<SchemaIssue>()
        if (snapshot.registry.repository.isBlank()) {
            issues.add(SchemaIssue("ERROR", "registry/index.json", "Missing repository identifier."))
        }
        snapshot.devices.groupBy { it.deviceId }.filter { it.key.isNotBlank() && it.value.size > 1 }.keys.forEach { id ->
            issues.add(SchemaIssue("ERROR", "devices/", "Duplicate deviceId: $id"))
        }
        snapshot.devices.forEach { dev -> issues.addAll(validateDevice(dev)) }
        issues.addAll(validatePolicies(snapshot.policies))

        val releaseIds = mutableSetOf<String>()
        snapshot.releases.forEach { rel ->
            val p = "releases/${rel.channel}/${rel.brand}/${rel.modelSlug}-${rel.version}.json"
            if (rel.releaseId.isBlank()) issues.add(SchemaIssue("ERROR", p, "Missing releaseId."))
            else if (!releaseIds.add(rel.releaseId)) issues.add(SchemaIssue("ERROR", p, "Duplicate releaseId: ${rel.releaseId}"))
            if (rel.channel.isBlank()) issues.add(SchemaIssue("ERROR", p, "Missing channel."))
            if (rel.version.isBlank() || rel.versionCode <= 0) issues.add(SchemaIssue("ERROR", p, "Invalid version/versionCode."))
            if (rel.minFromVersionCode > rel.versionCode && !rel.isAuthorizedRollback) {
                issues.add(SchemaIssue("ERROR", p, "minFromVersionCode exceeds versionCode."))
            }
            val relAllow = rel.eligibilityRules.allowedRegions.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
            val relBlock = rel.eligibilityRules.blockedRegions.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
            val relOverlap = relAllow.intersect(relBlock)
            if (relOverlap.isNotEmpty()) {
                issues.add(SchemaIssue("ERROR", p, "Conflicting allow & block regions: ${relOverlap.joinToString(", ")}"))
            }
            if (!rel.checksums.sha256.matches(SHA_REGEX)) issues.add(SchemaIssue("ERROR", p, "Invalid SHA-256 checksum."))
            val url = rel.downloadUrls.firstOrNull().orEmpty()
            if (!url.startsWith("https://")) issues.add(SchemaIssue("ERROR", p, "Download URL must use HTTPS."))
        }

        snapshot.devices.forEach { dev ->
            dev.allActiveReleasePaths().forEach { ptr ->
                val found = snapshot.releases.any { rel ->
                    rel.deviceId == dev.deviceId && (rel.version.isNotBlank() && ptr.contains(rel.version, ignoreCase = true))
                }
                if (!found) {
                    issues.add(SchemaIssue("WARN", "devices/${dev.brand}/${dev.modelSlug}.json", "Missing release pointer target: $ptr"))
                }
            }
        }
        snapshot.queries.groupBy { it.queryId }.filter { it.key.isNotBlank() && it.value.size > 1 }.keys.forEach { qid ->
            issues.add(SchemaIssue("ERROR", "queries/", "Duplicate queryId: $qid"))
        }
        return issues
    }

    fun validateDevice(dev: DeviceProfile): List<SchemaIssue> {
        val issues = mutableListOf<SchemaIssue>()
        val target = "devices/${dev.brand.ifBlank { "custom" }}/${dev.modelSlug.ifBlank { "model" }}.json"
        if (dev.deviceId.isBlank()) issues.add(SchemaIssue("ERROR", target, "Missing deviceId."))
        if (dev.brand.isBlank() || dev.modelSlug.isBlank()) issues.add(SchemaIssue("ERROR", target, "Brand and custom model slug are required."))
        dev.variants.groupBy { it.variantId }.filter { it.key.isNotBlank() && it.value.size > 1 }.keys.forEach { vid ->
            issues.add(SchemaIssue("ERROR", target, "Duplicate variantId: $vid"))
        }
        dev.variants.forEach { variant ->
            val regionIds = mutableSetOf<String>()
            checkRegionNodes(variant.regionHierarchy, regionIds, target, issues)
            val branchMap = variant.branches.filter { it.branchId.isNotBlank() }.associateBy { it.branchId.lowercase(Locale.US) }
            variant.branches.groupBy { it.branchId }.filter { it.key.isNotBlank() && it.value.size > 1 }.keys.forEach { bid ->
                issues.add(SchemaIssue("ERROR", target, "Duplicate branchId '${bid}' in variant '${variant.variantId}'."))
            }
            variant.branches.forEach { bt ->
                if (bt.mergedIntoBranchId.isNotBlank()) {
                    if (bt.mergedIntoBranchId.equals(bt.branchId, ignoreCase = true)) {
                        issues.add(SchemaIssue("ERROR", target, "Branch '${bt.branchId}' cannot merge into itself."))
                    } else if (bt.mergedIntoBranchId.lowercase(Locale.US) !in branchMap) {
                        issues.add(SchemaIssue("WARN", target, "Branch merge target '${bt.mergedIntoBranchId}' not found."))
                    } else {
                        val seen = mutableSetOf(bt.branchId.lowercase(Locale.US))
                        var cur = bt.mergedIntoBranchId.lowercase(Locale.US)
                        while (cur.isNotBlank()) {
                            if (!seen.add(cur)) {
                                issues.add(SchemaIssue("ERROR", target, "Circular branch merge detected involving '${bt.branchId}'."))
                                break
                            }
                            cur = branchMap[cur]?.mergedIntoBranchId?.trim()?.lowercase(Locale.US).orEmpty()
                        }
                    }
                }
            }
        }
        return issues
    }

    private fun checkRegionNodes(nodes: List<RegionNode>, seen: MutableSet<String>, target: String, out: MutableList<SchemaIssue>) {
        nodes.forEach { node ->
            val key = node.id.ifBlank { node.code }
            if (key.isNotBlank() && !seen.add(key)) {
                out.add(SchemaIssue("ERROR", target, "Duplicate region node ID/code: $key"))
            }
            checkRegionNodes(node.children, seen, target, out)
        }
    }

    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun validatePolicies(policy: RolloutPolicyRules): List<SchemaIssue> {
        val issues = mutableListOf<SchemaIssue>()
        policy.scopedPolicies.groupBy { it.policyId }.filter { it.key.isNotBlank() && it.value.size > 1 }.keys.forEach { id ->
            issues.add(SchemaIssue("ERROR", "policies/rollout-rules.json", "Duplicate policyId: $id"))
        }
        policy.scopedPolicies.forEach { rule ->
            val allowed = rule.allowedRegions.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
            val blocked = rule.blockedRegions.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
            val overlap = allowed.intersect(blocked)
            if (overlap.isNotEmpty()) {
                issues.add(SchemaIssue("ERROR", "policies/${rule.policyId}", "Conflicting allow & block rules for: ${overlap.joinToString(", ")}"))
            }
            rule.stagedPercent?.let {
                if (it !in 0..100) issues.add(SchemaIssue("ERROR", "policies/${rule.policyId}", "stagedPercent must be between 0 and 100."))
            }
            rule.soakHours?.let {
                if (it < 0) issues.add(SchemaIssue("ERROR", "policies/${rule.policyId}", "soakHours cannot be negative."))
            }
            rule.maxVersionJump?.let {
                if (it < 0) issues.add(SchemaIssue("ERROR", "policies/${rule.policyId}", "maxVersionJump cannot be negative."))
            }
            val start = rule.availabilityWindowStart.trim()
            val end = rule.availabilityWindowEnd.trim()
            if (start.isNotBlank() && !start.matches(ISO_DATE_REGEX)) {
                issues.add(SchemaIssue("ERROR", "policies/${rule.policyId}", "availabilityWindowStart must use YYYY-MM-DD."))
            }
            if (end.isNotBlank() && !end.matches(ISO_DATE_REGEX)) {
                issues.add(SchemaIssue("ERROR", "policies/${rule.policyId}", "availabilityWindowEnd must use YYYY-MM-DD."))
            }
            if (start.matches(ISO_DATE_REGEX) && end.matches(ISO_DATE_REGEX) && start > end) {
                issues.add(SchemaIssue("ERROR", "policies/${rule.policyId}", "availabilityWindowStart cannot be after availabilityWindowEnd."))
            }
        }
        return issues
    }
}
