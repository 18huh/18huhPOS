package com.example.core.architecture

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import java.net.URI
import java.util.Locale

data class UserChannelGateView(
    val channelId: String,
    val displayName: String,
    val statusLabel: String,
    val headline: String,
    val detail: String,
    val canApply: Boolean,
    val canDownload: Boolean,
    val appStatus: ApplicationStatus = ApplicationStatus.NOT_APPLIED
)

/**
 * Deterministic client-side privacy, security, and channel-gate evaluators for the User Portal.
 * Zero LLM/AI dependencies.
 */
object EnterprisePortalEngines {

    private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val IPV4_REGEX = Regex("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b")
    private val TOKEN_REGEX = Regex("\\b(ghp_[A-Za-z0-9]{10,}|github_pat_[A-Za-z0-9_]{10,}|Bearer\\s+[A-Za-z0-9._\\-]{10,})\\b")
    private val PATH_REGEX = Regex("(/storage/emulated/\\d+/[^\\s]+|/Users/[^\\s]+|/home/[^\\s]+)")
    private val SERIAL_REGEX = Regex("(?i)(serial|imei|android_id|device_sn)\\s*[:=]\\s*[A-Za-z0-9_-]{6,}")

    private val ALLOWED_HOSTS = setOf(
        "github.com",
        "raw.githubusercontent.com",
        "api.github.com",
        "objects.githubusercontent.com"
    )

    fun scrubPii(input: String): String {
        if (input.isBlank()) return ""
        return input
            .replace(EMAIL_REGEX, "[redacted-email]")
            .replace(TOKEN_REGEX, "[redacted-token]")
            .replace(IPV4_REGEX, "[redacted-ip]")
            .replace(SERIAL_REGEX, "$1=[redacted-id]")
            .replace(PATH_REGEX, "[redacted-path]")
    }

    fun isAllowedHttpsUrl(url: String): Boolean {
        val clean = url.trim()
        if (clean.isBlank()) return false
        return runCatching {
            val uri = URI(clean)
            uri.scheme?.equals("https", ignoreCase = true) == true &&
                uri.host?.lowercase(Locale.US) in ALLOWED_HOSTS
        }.getOrDefault(false)
    }

    fun parseSafeJson(raw: String, maxBytes: Int = 512 * 1024, maxDepth: Int = 12): Result<JsonElement> {
        if (raw.toByteArray(Charsets.UTF_8).size > maxBytes) {
            return Result.failure(IllegalArgumentException("Payload exceeds safety limit."))
        }
        return runCatching {
            val el = JsonParser.parseString(raw)
            checkDepth(el, 0, maxDepth)
            el
        }
    }

    private fun checkDepth(el: JsonElement, depth: Int, maxDepth: Int) {
        if (depth > maxDepth) throw IllegalArgumentException("JSON nesting too deep.")
        when {
            el.isJsonObject -> el.asJsonObject.entrySet().forEach { checkDepth(it.value, depth + 1, maxDepth) }
            el.isJsonArray -> el.asJsonArray.forEach { checkDepth(it, depth + 1, maxDepth) }
        }
    }

    fun evaluateUserChannelGate(
        config: ChannelControlConfig,
        appState: UserCanaryApplicationState
    ): UserChannelGateView {
        val label = config.displayName.ifBlank { config.channelId.replaceFirstChar { it.uppercase() } }
        val state = config.stateEnum
        val appStatus = appState.statusEnum

        if (config.archiveRetired || state == ChannelLifecycleState.OFF) {
            return UserChannelGateView(
                channelId = config.channelId,
                displayName = label,
                statusLabel = "Shut Down",
                headline = "$label is currently closed",
                detail = config.shutdownNotice.ifBlank { "This track is retired or temporarily shut down. Use Stable for verified updates." },
                canApply = false,
                canDownload = false,
                appStatus = if (appStatus == ApplicationStatus.NOT_APPLIED) ApplicationStatus.REJECTED else appStatus
            )
        }

        if (config.pauseNewDownloads || state == ChannelLifecycleState.PAUSE) {
            val canApplyNow = config.requireApplicationGate && !config.stopNewEnrollments && appStatus == ApplicationStatus.NOT_APPLIED
            return UserChannelGateView(
                channelId = config.channelId,
                displayName = label,
                statusLabel = "Paused",
                headline = "$label downloads paused",
                detail = config.shutdownNotice.ifBlank { "New downloads are paused while checks complete. Existing devices remain safe." },
                canApply = canApplyNow,
                canDownload = false,
                appStatus = appStatus
            )
        }

        if (state == ChannelLifecycleState.DRAIN) {
            val approved = !config.requireApplicationGate || appStatus == ApplicationStatus.APPROVED
            return UserChannelGateView(
                channelId = config.channelId,
                displayName = label,
                statusLabel = "Closing Wave",
                headline = "$label is completing its current wave",
                detail = config.shutdownNotice.ifBlank { "New enrollments are closed while active testers finish this cycle." },
                canApply = false,
                canDownload = approved && !config.pauseNewDownloads,
                appStatus = appStatus
            )
        }

        if (config.requireApplicationGate) {
            return when (appStatus) {
                ApplicationStatus.APPROVED -> UserChannelGateView(
                    channelId = config.channelId,
                    displayName = label,
                    statusLabel = "Approved",
                    headline = "Cohort access approved",
                    detail = listOf(
                        if (appState.cohortId.isNotBlank()) "Cohort: ${appState.cohortId}" else "",
                        appState.reviewNote
                    ).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Your device is cleared for $label builds when released." },
                    canApply = false,
                    canDownload = true,
                    appStatus = appStatus
                )
                ApplicationStatus.PENDING -> UserChannelGateView(
                    channelId = config.channelId,
                    displayName = label,
                    statusLabel = "Under Review",
                    headline = "Application under review",
                    detail = "Your request (${appState.applicationId.ifBlank { "pending" }}) is awaiting review. No action needed right now.",
                    canApply = false,
                    canDownload = false,
                    appStatus = appStatus
                )
                ApplicationStatus.WAITLISTED -> UserChannelGateView(
                    channelId = config.channelId,
                    displayName = label,
                    statusLabel = "Waitlisted",
                    headline = "Added to waitlist",
                    detail = appState.reviewNote.ifBlank { "You will be notified when the next tester cohort opens." },
                    canApply = false,
                    canDownload = false,
                    appStatus = appStatus
                )
                ApplicationStatus.REJECTED, ApplicationStatus.REVOKED -> UserChannelGateView(
                    channelId = config.channelId,
                    displayName = label,
                    statusLabel = "Closed",
                    headline = "Access closed for this cycle",
                    detail = appState.reviewNote.ifBlank { "You can continue receiving verified updates on Stable or Beta." },
                    canApply = !config.stopNewEnrollments,
                    canDownload = false,
                    appStatus = appStatus
                )
                ApplicationStatus.NOT_APPLIED -> UserChannelGateView(
                    channelId = config.channelId,
                    displayName = label,
                    statusLabel = "Application Required",
                    headline = if (config.stopNewEnrollments) "Enrollments closed" else "Apply for $label access",
                    detail = if (config.stopNewEnrollments) {
                        "New applications are currently closed."
                    } else {
                        "Complete the short tester form to request cohort access for this device."
                    },
                    canApply = !config.stopNewEnrollments,
                    canDownload = false,
                    appStatus = appStatus
                )
            }
        }

        return UserChannelGateView(
            channelId = config.channelId,
            displayName = label,
            statusLabel = "Active",
            headline = "$label is open",
            detail = "Verified builds on this track are available directly when published.",
            canApply = false,
            canDownload = true,
            appStatus = appStatus
        )
    }
}
