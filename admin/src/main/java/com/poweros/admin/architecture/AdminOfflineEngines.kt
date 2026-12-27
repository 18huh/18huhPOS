package com.poweros.admin.architecture

import android.content.Context
import com.google.gson.Gson
import java.util.Calendar
import java.util.Locale

data class AdminRolloutAdvice(
    val nextWavePercent: Int,
    val recommendedSoakHours: Int,
    val isInBlackoutWindow: Boolean,
    val summary: String,
    val waves: List<Int>
)

data class AdminRiskFinding(
    val severity: String,
    val code: String,
    val message: String,
    val action: String
)

data class AdminTriageResult(
    val predictedSeverity: String,
    val suggestedTeam: String,
    val suggestedTags: List<String>,
    val clusterKey: String,
    val matchedReleaseId: String
)

data class AdminSchemaIssue(
    val severity: String,
    val target: String,
    val message: String
)

object AdminOfflineEngines {
    private val SHA_REGEX = Regex("^[a-fA-F0-9]{64}$")

    fun adviseRollout(
        channelKey: String,
        currentPercent: Int,
        policy: RolloutPolicyRules,
        dayOfWeekName: String = currentDayOfWeekName()
    ): AdminRolloutAdvice {
        val waves = policy.waveTargets.ifEmpty { listOf(1, 5, 25, 50, 100) }.sorted()
        val nextWave = waves.firstOrNull { it > currentPercent } ?: 100
        val soak = policy.defaultSoakHours[channelKey]
            ?: policy.configurableChannels.firstOrNull { it.channelId.equals(channelKey, true) }?.defaultSoakHours
            ?: OtaChannelV2.fromKey(channelKey)?.defaultSoakHours
            ?: 24
        val blackout = policy.blackoutWindows.firstOrNull { bw ->
            bw.daysOfWeek.any { it.equals(dayOfWeekName, ignoreCase = true) } &&
                bw.blockedChannels.any { it.equals(channelKey, ignoreCase = true) }
        }
        val summary = when {
            blackout != null -> "Blackout active (${blackout.label}): hold widening today, resume $currentPercent% -> $nextWave% with ${soak}h soak."
            currentPercent >= 100 -> "At 100% coverage — monitor telemetry for ${soak}h."
            else -> "Recommended wave: $currentPercent% -> $nextWave% after ${soak}h clean soak."
        }
        return AdminRolloutAdvice(nextWave, soak, blackout != null, summary, waves)
    }

    fun detectRisks(
        release: ModularReleasePayload,
        queries: List<QueryItemV2>,
        policy: RolloutPolicyRules,
        failedInstallRatio: Double = 0.0,
        hashMismatch: Boolean = false
    ): List<AdminRiskFinding> {
        val out = mutableListOf<AdminRiskFinding>()
        val linked = queries.filter { it.linkedReleaseId == release.releaseId }
        val highSev = linked.count { it.severity.equals("high", true) || it.severity.equals("critical", true) }

        if (hashMismatch && policy.anomalyThresholds.autoPauseOnHashMismatch) {
            out.add(AdminRiskFinding("CRITICAL", "HASH_MISMATCH", "Checksum mismatch detected.", "Auto-pause rollout and re-upload verified package."))
        }
        if (failedInstallRatio >= policy.anomalyThresholds.maxFailedInstallRatio) {
            out.add(AdminRiskFinding("CRITICAL", "INSTALL_FAIL_SPIKE", "Install failures (${"%.1f".format(failedInstallRatio * 100)}%) exceed threshold.", "Halt wave and prepare rollback or hotfix."))
        }
        if (highSev >= policy.anomalyThresholds.maxHighSeverityQueriesPerBuild) {
            out.add(AdminRiskFinding("WARN", "HIGH_SEV_SPIKE", "$highSev high-severity linked queries.", "Pause widening and review sub-regional reports."))
        }
        if (!release.checksums.sha256.matches(SHA_REGEX)) {
            out.add(AdminRiskFinding("WARN", "INVALID_SHA", "SHA-256 is missing or not 64 hex chars.", "Provide a valid 64-char SHA-256 before publishing."))
        }
        if (out.isEmpty()) {
            out.add(AdminRiskFinding("OK", "HEALTHY", "No anomalies detected ($highSev high-sev linked queries).", "Cleared for normal staged rollout."))
        }
        return out
    }

    fun triageQuery(query: QueryItemV2, releases: List<ModularReleasePayload>): AdminTriageResult {
        val text = "${query.title} ${query.details}".lowercase(Locale.US)
        val tags = mutableListOf<String>()
        if (text.contains("bootloop") || text.contains("brick") || text.contains("crash") || text.contains("freeze")) tags.add("critical-stability")
        if (text.contains("wifi") || text.contains("wi-fi") || text.contains("network") || text.contains("signal")) tags.add("connectivity")
        if (text.contains("battery") || text.contains("drain") || text.contains("thermal") || text.contains("heat")) tags.add("power")
        if (text.contains("checksum") || text.contains("sha") || text.contains("download")) tags.add("ota-delivery")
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
        val match = releases.firstOrNull {
            query.buildString.isNotBlank() &&
                (it.buildString.equals(query.buildString, true) ||
                    (it.version.isNotBlank() && query.buildString.contains(it.version, true)))
        }?.releaseId.orEmpty()

        val scope = listOf(query.deviceId, query.variantId, query.regionTag, query.subRegionTag, query.branchTag)
            .filter { it.isNotBlank() }.joinToString(":")
        return AdminTriageResult(
            predictedSeverity = severity,
            suggestedTeam = team,
            suggestedTags = tags.distinct(),
            clusterKey = "${scope.ifBlank { "unscoped" }}:${tags.first()}",
            matchedReleaseId = match
        )
    }

    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun validateRelease(rel: ModularReleasePayload, expectedRepo: String = "18huh/18huhPOS"): List<AdminSchemaIssue> {
        val out = mutableListOf<AdminSchemaIssue>()
        val target = "releases/${rel.channel.ifBlank { "channel" }}/${rel.brand.ifBlank { "brand" }}/${rel.modelSlug.ifBlank { "model" }}-${rel.version}.json"
        if (rel.releaseId.isBlank()) out.add(AdminSchemaIssue("ERROR", target, "Missing releaseId."))
        if (rel.deviceId.isBlank()) out.add(AdminSchemaIssue("ERROR", target, "Select or define a target device."))
        if (rel.channel.isBlank()) out.add(AdminSchemaIssue("ERROR", target, "Release channel is required."))
        if (rel.releaseType.isBlank()) out.add(AdminSchemaIssue("ERROR", target, "Release type is required."))
        if (rel.version.isBlank() || rel.versionCode <= 0) out.add(AdminSchemaIssue("ERROR", target, "Version and positive versionCode required."))
        if (rel.minFromVersionCode > rel.versionCode && !rel.isAuthorizedRollback) {
            out.add(AdminSchemaIssue("ERROR", target, "minFromVersionCode cannot exceed versionCode."))
        }
        val allow = rel.eligibilityRules.allowedRegions.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
        val block = rel.eligibilityRules.blockedRegions.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
        val conflict = allow.intersect(block)
        if (conflict.isNotEmpty()) {
            out.add(AdminSchemaIssue("ERROR", target, "Region conflict (both allowed & blocked): ${conflict.joinToString(", ")}"))
        }
        if (!rel.checksums.sha256.matches(SHA_REGEX)) out.add(AdminSchemaIssue("ERROR", target, "SHA-256 must be 64 hexadecimal chars."))
        val url = rel.downloadUrls.firstOrNull().orEmpty()
        if (!url.startsWith("https://")) out.add(AdminSchemaIssue("ERROR", target, "Download URL must use HTTPS."))
        else if (expectedRepo.isNotBlank() && !url.contains(expectedRepo, ignoreCase = true)) {
            out.add(AdminSchemaIssue("WARN", target, "Download URL does not target $expectedRepo."))
        }
        return out
    }

    fun validateDevice(dev: DeviceProfile): List<AdminSchemaIssue> {
        val out = mutableListOf<AdminSchemaIssue>()
        val target = "devices/${dev.brand.ifBlank { "brand" }}/${dev.modelSlug.ifBlank { "model" }}.json"
        if (dev.deviceId.isBlank()) out.add(AdminSchemaIssue("ERROR", target, "Missing deviceId."))
        if (dev.brand.isBlank() || dev.modelSlug.isBlank()) out.add(AdminSchemaIssue("ERROR", target, "Brand and custom model slug are required."))
        dev.variants.groupBy { it.variantId }.filter { it.key.isNotBlank() && it.value.size > 1 }.keys.forEach { vid ->
            out.add(AdminSchemaIssue("ERROR", target, "Duplicate variantId: $vid"))
        }
        dev.variants.forEach { variant ->
            val seenNodes = mutableSetOf<String>()
            validateRegionTree(variant.regionHierarchy, seenNodes, target, out)
            val branchMap = variant.branches.filter { it.branchId.isNotBlank() }.associateBy { it.branchId.lowercase(Locale.US) }
            variant.branches.groupBy { it.branchId }.filter { it.key.isNotBlank() && it.value.size > 1 }.keys.forEach { bid ->
                out.add(AdminSchemaIssue("ERROR", target, "Duplicate branchId '$bid'."))
            }
            variant.branches.forEach { bt ->
                if (bt.mergedIntoBranchId.isNotBlank()) {
                    if (bt.mergedIntoBranchId.equals(bt.branchId, ignoreCase = true)) {
                        out.add(AdminSchemaIssue("ERROR", target, "Branch '${bt.branchId}' cannot merge into itself."))
                    } else if (bt.mergedIntoBranchId.lowercase(Locale.US) !in branchMap) {
                        out.add(AdminSchemaIssue("WARN", target, "Merge target '${bt.mergedIntoBranchId}' not defined on variant '${variant.variantId}'."))
                    } else {
                        val seen = mutableSetOf(bt.branchId.lowercase(Locale.US))
                        var cur = bt.mergedIntoBranchId.lowercase(Locale.US)
                        while (cur.isNotBlank()) {
                            if (!seen.add(cur)) {
                                out.add(AdminSchemaIssue("ERROR", target, "Circular branch merge detected involving '${bt.branchId}'."))
                                break
                            }
                            cur = branchMap[cur]?.mergedIntoBranchId?.trim()?.lowercase(Locale.US).orEmpty()
                        }
                    }
                }
            }
        }
        if (dev.supportedChannels.isEmpty()) out.add(AdminSchemaIssue("WARN", target, "No supported channels configured yet."))
        return out
    }

    private fun validateRegionTree(nodes: List<RegionNode>, seen: MutableSet<String>, target: String, out: MutableList<AdminSchemaIssue>) {
        nodes.forEach { n ->
            val key = n.id.ifBlank { n.code }
            if (key.isNotBlank() && !seen.add(key)) {
                out.add(AdminSchemaIssue("ERROR", target, "Duplicate region/sub-region ID: $key"))
            }
            validateRegionTree(n.children, seen, target, out)
        }
    }

    fun validatePolicies(policy: RolloutPolicyRules): List<AdminSchemaIssue> {
        val out = mutableListOf<AdminSchemaIssue>()
        policy.scopedPolicies.groupBy { it.policyId }.filter { it.key.isNotBlank() && it.value.size > 1 }.keys.forEach { id ->
            out.add(AdminSchemaIssue("ERROR", "policies/rollout-rules.json", "Duplicate policyId: $id"))
        }
        policy.configurableChannels.groupBy { it.channelId }.filter { it.key.isNotBlank() && it.value.size > 1 }.keys.forEach { cid ->
            out.add(AdminSchemaIssue("ERROR", "policies/rollout-rules.json", "Duplicate channelId: $cid"))
        }
        policy.scopedPolicies.forEach { rule ->
            val allow = rule.allowedRegions.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
            val block = rule.blockedRegions.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.toSet()
            val conflict = allow.intersect(block)
            if (conflict.isNotEmpty()) {
                out.add(AdminSchemaIssue("ERROR", "policies/${rule.policyId}", "Region conflict (both allowed & blocked): ${conflict.joinToString(", ")}"))
            }
            rule.stagedPercent?.let {
                if (it !in 0..100) out.add(AdminSchemaIssue("ERROR", "policies/${rule.policyId}", "stagedPercent must be 0..100."))
            }
            rule.soakHours?.let {
                if (it < 0) out.add(AdminSchemaIssue("ERROR", "policies/${rule.policyId}", "soakHours cannot be negative."))
            }
            rule.maxVersionJump?.let {
                if (it < 0) out.add(AdminSchemaIssue("ERROR", "policies/${rule.policyId}", "maxVersionJump cannot be negative."))
            }
            val start = rule.availabilityWindowStart.trim()
            val end = rule.availabilityWindowEnd.trim()
            if (start.isNotBlank() && !start.matches(ISO_DATE_REGEX)) {
                out.add(AdminSchemaIssue("ERROR", "policies/${rule.policyId}", "availabilityWindowStart must use YYYY-MM-DD."))
            }
            if (end.isNotBlank() && !end.matches(ISO_DATE_REGEX)) {
                out.add(AdminSchemaIssue("ERROR", "policies/${rule.policyId}", "availabilityWindowEnd must use YYYY-MM-DD."))
            }
            if (start.matches(ISO_DATE_REGEX) && end.matches(ISO_DATE_REGEX) && start > end) {
                out.add(AdminSchemaIssue("ERROR", "policies/${rule.policyId}", "availabilityWindowStart cannot be after availabilityWindowEnd."))
            }
        }
        return out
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

object AdminRepoSeedLoader {
    private val gson = Gson()

    fun loadDevices(context: Context): List<DeviceProfile> = runCatching {
        val idx = gson.fromJson(read(context, "devices/index.json"), DevicesIndex::class.java)
        idx.devices.mapNotNull { runCatching { gson.fromJson(read(context, it.path), DeviceProfile::class.java) }.getOrNull() }
    }.getOrDefault(emptyList())

    fun loadReleases(context: Context, devices: List<DeviceProfile>): List<ModularReleasePayload> = runCatching {
        devices.flatMap { it.allActiveReleasePaths() }.distinct().mapNotNull {
            runCatching { gson.fromJson(read(context, it), ModularReleasePayload::class.java) }.getOrNull()
        }
    }.getOrDefault(emptyList())

    fun loadPolicies(context: Context): RolloutPolicyRules = runCatching {
        gson.fromJson(read(context, "policies/rollout-rules.json"), RolloutPolicyRules::class.java)
    }.getOrDefault(RolloutPolicyRules())

    fun loadQueries(context: Context): List<QueryItemV2> = runCatching {
        val idx = gson.fromJson(read(context, "queries/index.json"), QueriesIndex::class.java)
        idx.queries.mapNotNull { runCatching { gson.fromJson(read(context, it.path), QueryItemV2::class.java) }.getOrNull() }
    }.getOrDefault(emptyList())

    private fun read(context: Context, path: String): String =
        context.assets.open("repo_seed/$path").bufferedReader().use { it.readText() }
}
