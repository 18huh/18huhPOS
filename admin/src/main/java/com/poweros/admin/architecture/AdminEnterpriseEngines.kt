package com.poweros.admin.architecture

import com.google.gson.JsonParser
import java.net.URI
import java.util.Locale

data class ShutdownAdvisory(
    val channelId: String,
    val recommendedState: ChannelLifecycleState,
    val severity: String, // OK | WARN | CRITICAL
    val reasons: List<String>,
    val suggestedUserNotice: String
)

data class SlaAssessment(
    val label: String,
    val targetHours: Int,
    val isBreached: Boolean,
    val isAtRisk: Boolean
)

/**
 * Deterministic offline enterprise engines for channel shutdown rules,
 * role-based governance, SLA triage, URL/JSON security, and PII scrubbing.
 */
object AdminEnterpriseEngines {

    fun adviseChannelLifecycle(
        config: ChannelControlConfig,
        criticalCrashCount: Int = 0,
        checksumMismatch: Boolean = false,
        approvedCohortSize: Int = 0,
        promotedToNextTrack: Boolean = false,
        securityHoldActive: Boolean = false,
        unresolvedRegressionsPastSoak: Int = 0,
        rollbackRatePercent: Double = 0.0,
        freezeWindowActive: Boolean = false
    ): ShutdownAdvisory {
        val id = config.channelId.trim().lowercase(Locale.US)
        val reasons = mutableListOf<String>()
        var recommended = config.stateEnum
        var severity = "OK"

        if (id == "canary") {
            if (checksumMismatch) {
                reasons.add("Checksum/signature verification failed — shut down immediately.")
                recommended = ChannelLifecycleState.OFF
                severity = "CRITICAL"
            }
            if (securityHoldActive) {
                reasons.add("Security hold is active — pause new downloads and stop enrollments.")
                recommended = ChannelLifecycleState.OFF
                severity = "CRITICAL"
            }
            if (criticalCrashCount >= 2) {
                reasons.add("Critical crash/bootloop spike ($criticalCrashCount reports).")
                if (recommended != ChannelLifecycleState.OFF) recommended = ChannelLifecycleState.PAUSE
                if (severity == "OK") severity = "CRITICAL"
            }
            if (config.requireApplicationGate && approvedCohortSize == 0 && !promotedToNextTrack) {
                reasons.add("Approved tester cohort is empty — keep enrollments open or pause downloads.")
                if (recommended == ChannelLifecycleState.ON) recommended = ChannelLifecycleState.PAUSE
                if (severity == "OK") severity = "WARN"
            }
            if (promotedToNextTrack) {
                reasons.add("Canary build promoted to Beta/Stable — drain or retire this Canary wave.")
                if (severity == "OK") {
                    recommended = ChannelLifecycleState.DRAIN
                    severity = "WARN"
                }
            }
        } else if (id == "beta") {
            if (checksumMismatch || securityHoldActive) {
                reasons.add("Integrity/security hold active — halt Beta downloads.")
                recommended = ChannelLifecycleState.OFF
                severity = "CRITICAL"
            }
            if (unresolvedRegressionsPastSoak >= 2) {
                reasons.add("$unresolvedRegressionsPastSoak unresolved regressions past soak window.")
                if (recommended == ChannelLifecycleState.ON) recommended = ChannelLifecycleState.PAUSE
                if (severity == "OK") severity = "WARN"
            }
            if (rollbackRatePercent >= 5.0) {
                reasons.add("Elevated rollback rate (${"%.1f".format(rollbackRatePercent)}%).")
                if (recommended != ChannelLifecycleState.OFF) recommended = ChannelLifecycleState.DRAIN
                severity = "CRITICAL"
            }
            if (freezeWindowActive) {
                reasons.add("Code freeze / release cut active — drain enrollments.")
                if (recommended == ChannelLifecycleState.ON) recommended = ChannelLifecycleState.DRAIN
                if (severity == "OK") severity = "WARN"
            }
            if (promotedToNextTrack) {
                reasons.add("Beta wave graduated to Stable — ready to archive/drain.")
                if (recommended == ChannelLifecycleState.ON) recommended = ChannelLifecycleState.DRAIN
                if (severity == "OK") severity = "WARN"
            }
        } else {
            if (checksumMismatch || securityHoldActive) {
                reasons.add("Security or integrity hold triggered.")
                recommended = ChannelLifecycleState.PAUSE
                severity = "CRITICAL"
            }
        }

        if (reasons.isEmpty()) {
            reasons.add("No shutdown triggers detected. Channel is operating within policy bounds.")
        }

        val notice = when (recommended) {
            ChannelLifecycleState.OFF -> "${config.displayName.ifBlank { config.channelId }} is temporarily shut down for safety verification. Check Stable for verified builds."
            ChannelLifecycleState.DRAIN -> "${config.displayName.ifBlank { config.channelId }} is winding down new enrollments while the current wave concludes."
            ChannelLifecycleState.PAUSE -> "${config.displayName.ifBlank { config.channelId }} downloads are temporarily paused while engineering verifies reported checks."
            ChannelLifecycleState.ON -> ""
        }

        return ShutdownAdvisory(
            channelId = config.channelId,
            recommendedState = recommended,
            severity = severity,
            reasons = reasons,
            suggestedUserNotice = notice
        )
    }

    fun assessSla(severity: String, status: QueryStatusV2, ageHours: Int): SlaAssessment {
        val targetHours = when (severity.trim().lowercase(Locale.US)) {
            "critical" -> 4
            "high" -> 24
            "medium" -> 72
            else -> 168
        }
        val closed = status == QueryStatusV2.FIXED || status == QueryStatusV2.CLOSED
        val breached = !closed && ageHours > targetHours
        val atRisk = !closed && !breached && ageHours >= (targetHours * 0.75)
        val label = when {
            closed -> "SLA Closed"
            breached -> "SLA Breached (${targetHours}h)"
            atRisk -> "SLA At Risk (${targetHours}h)"
            else -> "SLA ${targetHours}h"
        }
        return SlaAssessment(label, targetHours, breached, atRisk)
    }

    fun canSignOffGoNoGo(role: EnterpriseRole): Boolean =
        role == EnterpriseRole.HEAD_OF_RELEASE || role == EnterpriseRole.SECURITY_APPROVER

    fun canTriggerKillSwitch(role: EnterpriseRole): Boolean =
        role == EnterpriseRole.HEAD_OF_RELEASE || role == EnterpriseRole.QA_STABILITY_LEAD || role == EnterpriseRole.SECURITY_APPROVER

    fun canManageCohorts(role: EnterpriseRole): Boolean =
        role == EnterpriseRole.HEAD_OF_RELEASE || role == EnterpriseRole.QUERY_BETA_OPS_LEAD || role == EnterpriseRole.RELEASE_TRAIN_MANAGER

    fun canManageTrains(role: EnterpriseRole): Boolean =
        role == EnterpriseRole.HEAD_OF_RELEASE || role == EnterpriseRole.RELEASE_TRAIN_MANAGER

    fun canApproveSecurity(role: EnterpriseRole): Boolean =
        role == EnterpriseRole.HEAD_OF_RELEASE || role == EnterpriseRole.SECURITY_APPROVER

    private val ALLOWED_HOSTS = setOf(
        "github.com",
        "raw.githubusercontent.com",
        "api.github.com",
        "objects.githubusercontent.com"
    )
    private val SHA_REGEX = Regex("^[a-fA-F0-9]{64}$")

    fun isAllowedHttpsUrl(url: String, allowLocalTest: Boolean = false): Boolean {
        val clean = url.trim()
        if (clean.isBlank()) return false
        return runCatching {
            val uri = URI(clean)
            val scheme = uri.scheme?.lowercase(Locale.US).orEmpty()
            val host = uri.host?.lowercase(Locale.US).orEmpty()
            if (allowLocalTest && scheme == "http" && host == "127.0.0.1") return true
            scheme == "https" && host in ALLOWED_HOSTS
        }.getOrDefault(false)
    }

    fun isValidSha256(sha: String): Boolean = sha.trim().matches(SHA_REGEX)

    private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val IPV4_REGEX = Regex("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b")
    private val TOKEN_REGEX = Regex("\\b(ghp_[A-Za-z0-9]{10,}|github_pat_[A-Za-z0-9_]{10,}|Bearer\\s+[A-Za-z0-9._\\-]{10,})\\b")
    private val PATH_REGEX = Regex("(/storage/emulated/\\d+/[^\\s]+|/Users/[^\\s]+|/home/[^\\s]+)")
    private val SERIAL_REGEX = Regex("(?i)(serial|imei|android_id|device_sn)\\s*[:=]\\s*[A-Za-z0-9_-]{6,}")

    fun scrubPii(input: String): String {
        if (input.isBlank()) return ""
        return input
            .replace(EMAIL_REGEX, "[redacted-email]")
            .replace(TOKEN_REGEX, "[redacted-token]")
            .replace(IPV4_REGEX, "[redacted-ip]")
            .replace(SERIAL_REGEX, "$1=[redacted-id]")
            .replace(PATH_REGEX, "[redacted-path]")
    }

    /** Safe JSON validator with byte-size and nesting-depth caps. */
    fun validateSafeJson(raw: String, maxBytes: Int = 512 * 1024, maxDepth: Int = 12): Result<Unit> {
        val bytes = raw.toByteArray(Charsets.UTF_8).size
        if (bytes > maxBytes) return Result.failure(IllegalArgumentException("JSON exceeds ${maxBytes / 1024} KB safety limit."))
        return runCatching {
            val el = JsonParser.parseString(raw)
            checkDepth(el, 0, maxDepth)
        }
    }

    private fun checkDepth(el: com.google.gson.JsonElement, depth: Int, maxDepth: Int) {
        if (depth > maxDepth) throw IllegalArgumentException("JSON nesting depth exceeds $maxDepth.")
        when {
            el.isJsonObject -> el.asJsonObject.entrySet().forEach { checkDepth(it.value, depth + 1, maxDepth) }
            el.isJsonArray -> el.asJsonArray.forEach { checkDepth(it, depth + 1, maxDepth) }
        }
    }

    fun evaluateCanaryReleaseGate(
        config: ChannelControlConfig,
        applications: List<CanaryApplication>,
        selectedAppIds: Set<String>
    ): Pair<Boolean, String> {
        if (config.stateEnum == ChannelLifecycleState.OFF) {
            return false to "Canary channel is OFF. Switch to ON or DRAIN before releasing."
        }
        if (config.pauseNewDownloads) {
            return false to "Pause New Downloads is enabled on Canary. Clear it before releasing."
        }
        if (!config.requireApplicationGate) {
            return true to "Direct Canary release allowed (application gate is OFF)."
        }
        val approvedSelected = applications.filter {
            it.applicationId in selectedAppIds && it.statusEnum == ApplicationStatus.APPROVED
        }
        return if (approvedSelected.isEmpty()) {
            false to "Application Gate is ON: approve and select at least one applicant/cohort before releasing."
        } else {
            true to "Ready to bind Canary release to ${approvedSelected.size} approved applicant(s)."
        }
    }
}
