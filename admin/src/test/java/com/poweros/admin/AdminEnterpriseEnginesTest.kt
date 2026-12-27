package com.poweros.admin

import com.poweros.admin.architecture.AdminEnterpriseEngines
import com.poweros.admin.architecture.ApplicationStatus
import com.poweros.admin.architecture.CanaryApplication
import com.poweros.admin.architecture.ChannelControlConfig
import com.poweros.admin.architecture.ChannelLifecycleState
import com.poweros.admin.architecture.EnterpriseRole
import com.poweros.admin.architecture.QueryStatusV2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminEnterpriseEnginesTest {

    @Test
    fun canaryChecksumMismatchRecommendsOffCritical() {
        val cfg = ChannelControlConfig(
            channelId = "canary",
            displayName = "Canary",
            lifecycleState = ChannelLifecycleState.ON.key,
            requireApplicationGate = true
        )
        val adv = AdminEnterpriseEngines.adviseChannelLifecycle(
            config = cfg,
            checksumMismatch = true,
            approvedCohortSize = 3
        )
        assertEquals(ChannelLifecycleState.OFF, adv.recommendedState)
        assertEquals("CRITICAL", adv.severity)
        assertTrue(adv.suggestedUserNotice.isNotBlank())
    }

    @Test
    fun canaryCrashSpikeAndEmptyCohortAdvisePause() {
        val cfg = ChannelControlConfig(
            channelId = "canary",
            displayName = "Canary",
            lifecycleState = ChannelLifecycleState.ON.key,
            requireApplicationGate = true
        )
        val crashAdv = AdminEnterpriseEngines.adviseChannelLifecycle(
            config = cfg,
            criticalCrashCount = 3,
            approvedCohortSize = 5
        )
        assertEquals(ChannelLifecycleState.PAUSE, crashAdv.recommendedState)
        assertEquals("CRITICAL", crashAdv.severity)

        val emptyCohortAdv = AdminEnterpriseEngines.adviseChannelLifecycle(
            config = cfg,
            approvedCohortSize = 0
        )
        assertEquals(ChannelLifecycleState.PAUSE, emptyCohortAdv.recommendedState)
        assertEquals("WARN", emptyCohortAdv.severity)
    }

    @Test
    fun canaryPromotionAndBetaLifecycleAdvisories() {
        val canary = ChannelControlConfig(channelId = "canary", displayName = "Canary", lifecycleState = "ON")
        assertEquals(
            ChannelLifecycleState.DRAIN,
            AdminEnterpriseEngines.adviseChannelLifecycle(canary, promotedToNextTrack = true).recommendedState
        )

        val beta = ChannelControlConfig(channelId = "beta", displayName = "Beta", lifecycleState = "ON")
        assertEquals(
            ChannelLifecycleState.PAUSE,
            AdminEnterpriseEngines.adviseChannelLifecycle(beta, unresolvedRegressionsPastSoak = 2).recommendedState
        )
        val rollbackAdv = AdminEnterpriseEngines.adviseChannelLifecycle(beta, rollbackRatePercent = 6.5)
        assertEquals(ChannelLifecycleState.DRAIN, rollbackAdv.recommendedState)
        assertEquals("CRITICAL", rollbackAdv.severity)

        assertEquals(
            ChannelLifecycleState.DRAIN,
            AdminEnterpriseEngines.adviseChannelLifecycle(beta, freezeWindowActive = true).recommendedState
        )
        assertEquals(
            ChannelLifecycleState.DRAIN,
            AdminEnterpriseEngines.adviseChannelLifecycle(beta, promotedToNextTrack = true).recommendedState
        )
    }

    @Test
    fun evaluateCanaryReleaseGateEnforcesLifecycleAndSelection() {
        val appPending = CanaryApplication(applicationId = "APP-1", status = ApplicationStatus.PENDING.key)
        val appApproved = CanaryApplication(applicationId = "APP-2", status = ApplicationStatus.APPROVED.key)

        val offCfg = ChannelControlConfig(channelId = "canary", lifecycleState = "OFF")
        assertFalse(AdminEnterpriseEngines.evaluateCanaryReleaseGate(offCfg, listOf(appApproved), setOf("APP-2")).first)

        val pausedCfg = ChannelControlConfig(channelId = "canary", lifecycleState = "ON", pauseNewDownloads = true)
        assertFalse(AdminEnterpriseEngines.evaluateCanaryReleaseGate(pausedCfg, listOf(appApproved), setOf("APP-2")).first)

        val directCfg = ChannelControlConfig(channelId = "canary", lifecycleState = "ON", requireApplicationGate = false)
        assertTrue(AdminEnterpriseEngines.evaluateCanaryReleaseGate(directCfg, emptyList(), emptySet()).first)

        val gatedCfg = ChannelControlConfig(channelId = "canary", lifecycleState = "ON", requireApplicationGate = true)
        assertFalse(AdminEnterpriseEngines.evaluateCanaryReleaseGate(gatedCfg, listOf(appPending, appApproved), setOf("APP-1")).first)
        assertTrue(AdminEnterpriseEngines.evaluateCanaryReleaseGate(gatedCfg, listOf(appPending, appApproved), setOf("APP-2")).first)
    }

    @Test
    fun slaAssessmentHandlesBreachAtRiskAndClosed() {
        val breached = AdminEnterpriseEngines.assessSla("critical", QueryStatusV2.NEW, ageHours = 6)
        assertTrue(breached.isBreached)
        assertFalse(breached.isAtRisk)

        val atRisk = AdminEnterpriseEngines.assessSla("high", QueryStatusV2.INVESTIGATING, ageHours = 18)
        assertFalse(atRisk.isBreached)
        assertTrue(atRisk.isAtRisk)

        val closed = AdminEnterpriseEngines.assessSla("critical", QueryStatusV2.FIXED, ageHours = 100)
        assertFalse(closed.isBreached)
        assertEquals("SLA Closed", closed.label)
    }

    @Test
    fun roleGovernanceEnforcesSeparationOfDuties() {
        assertTrue(AdminEnterpriseEngines.canSignOffGoNoGo(EnterpriseRole.HEAD_OF_RELEASE))
        assertTrue(AdminEnterpriseEngines.canSignOffGoNoGo(EnterpriseRole.SECURITY_APPROVER))
        assertFalse(AdminEnterpriseEngines.canSignOffGoNoGo(EnterpriseRole.QUERY_BETA_OPS_LEAD))

        assertTrue(AdminEnterpriseEngines.canTriggerKillSwitch(EnterpriseRole.QA_STABILITY_LEAD))
        assertFalse(AdminEnterpriseEngines.canTriggerKillSwitch(EnterpriseRole.RELEASE_TRAIN_MANAGER))

        assertTrue(AdminEnterpriseEngines.canManageCohorts(EnterpriseRole.QUERY_BETA_OPS_LEAD))
        assertTrue(AdminEnterpriseEngines.canManageTrains(EnterpriseRole.RELEASE_TRAIN_MANAGER))
        assertFalse(AdminEnterpriseEngines.canApproveSecurity(EnterpriseRole.QUERY_BETA_OPS_LEAD))
    }

    @Test
    fun securityHelpersValidateUrlsHashesPiiAndJsonLimits() {
        assertTrue(AdminEnterpriseEngines.isAllowedHttpsUrl("https://raw.githubusercontent.com/18huh/18huhPOS/main/updater.json"))
        assertFalse(AdminEnterpriseEngines.isAllowedHttpsUrl("http://raw.githubusercontent.com/18huh/18huhPOS/main/updater.json"))
        assertFalse(AdminEnterpriseEngines.isAllowedHttpsUrl("https://evil.example/payload.json"))
        assertTrue(AdminEnterpriseEngines.isAllowedHttpsUrl("http://127.0.0.1:8080/test.json", allowLocalTest = true))

        assertTrue(AdminEnterpriseEngines.isValidSha256("a".repeat(64)))
        assertFalse(AdminEnterpriseEngines.isValidSha256("not-a-sha"))

        val scrubbed = AdminEnterpriseEngines.scrubPii(
            "user@example.invalid ip 192.0.2.15 ghp_1234567890abcdef imei: ABC123456 path /storage/emulated/0/Download/file.bin"
        )
        assertFalse(scrubbed.contains("user@example.invalid"))
        assertFalse(scrubbed.contains("192.0.2.15"))
        assertFalse(scrubbed.contains("ghp_1234567890abcdef"))
        assertFalse(scrubbed.contains("ABC123456"))
        assertFalse(scrubbed.contains("/storage/emulated/0/Download/file.bin"))

        assertTrue(AdminEnterpriseEngines.validateSafeJson("""{"ok":true}""").isSuccess)
        val deepJson = "[".repeat(15) + "]".repeat(15)
        assertTrue(AdminEnterpriseEngines.validateSafeJson(deepJson, maxDepth = 12).isFailure)
        val hugeJson = """{"d":"${"x".repeat(1024)}"}"""
        assertTrue(AdminEnterpriseEngines.validateSafeJson(hugeJson, maxBytes = 512).isFailure)
    }
}
