package com.example

import com.example.core.architecture.ApplicationStatus
import com.example.core.architecture.ChannelControlConfig
import com.example.core.architecture.ChannelLifecycleState
import com.example.core.architecture.EnterprisePortalEngines
import com.example.core.architecture.UserCanaryApplicationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnterprisePortalEnginesTest {

    @Test
    fun evaluateUserChannelGateCoversAllStates() {
        val offCfg = ChannelControlConfig(channelId = "canary", displayName = "Canary", lifecycleState = ChannelLifecycleState.OFF.key)
        val offView = EnterprisePortalEngines.evaluateUserChannelGate(offCfg, UserCanaryApplicationState())
        assertEquals("Shut Down", offView.statusLabel)
        assertFalse(offView.canApply)
        assertFalse(offView.canDownload)

        val pausedCfg = ChannelControlConfig(
            channelId = "canary",
            displayName = "Canary",
            lifecycleState = ChannelLifecycleState.PAUSE.key,
            pauseNewDownloads = true,
            requireApplicationGate = true
        )
        val pausedView = EnterprisePortalEngines.evaluateUserChannelGate(pausedCfg, UserCanaryApplicationState())
        assertEquals("Paused", pausedView.statusLabel)
        assertTrue(pausedView.canApply)
        assertFalse(pausedView.canDownload)

        val drainCfg = ChannelControlConfig(
            channelId = "beta",
            displayName = "Beta",
            lifecycleState = ChannelLifecycleState.DRAIN.key
        )
        val drainView = EnterprisePortalEngines.evaluateUserChannelGate(drainCfg, UserCanaryApplicationState())
        assertEquals("Closing Wave", drainView.statusLabel)
        assertFalse(drainView.canApply)
        assertTrue(drainView.canDownload)

        val gatedCfg = ChannelControlConfig(
            channelId = "canary",
            displayName = "Canary",
            lifecycleState = ChannelLifecycleState.ON.key,
            requireApplicationGate = true
        )
        assertTrue(EnterprisePortalEngines.evaluateUserChannelGate(gatedCfg, UserCanaryApplicationState()).canApply)
        val pending = EnterprisePortalEngines.evaluateUserChannelGate(
            gatedCfg,
            UserCanaryApplicationState(applicationId = "APP-99", status = ApplicationStatus.PENDING.key)
        )
        assertEquals("Under Review", pending.statusLabel)
        assertFalse(pending.canDownload)

        val approved = EnterprisePortalEngines.evaluateUserChannelGate(
            gatedCfg,
            UserCanaryApplicationState(applicationId = "APP-99", status = ApplicationStatus.APPROVED.key, cohortId = "C-ALPHA")
        )
        assertEquals("Approved", approved.statusLabel)
        assertTrue(approved.canDownload)

        val waitlisted = EnterprisePortalEngines.evaluateUserChannelGate(
            gatedCfg,
            UserCanaryApplicationState(applicationId = "APP-99", status = ApplicationStatus.WAITLISTED.key)
        )
        assertEquals("Waitlisted", waitlisted.statusLabel)
        assertFalse(waitlisted.canDownload)

        val revoked = EnterprisePortalEngines.evaluateUserChannelGate(
            gatedCfg,
            UserCanaryApplicationState(applicationId = "APP-99", status = ApplicationStatus.REVOKED.key)
        )
        assertEquals("Closed", revoked.statusLabel)
        assertFalse(revoked.canDownload)
    }

    @Test
    fun scrubPiiRedactsSensitiveTokensAndPaths() {
        val raw = "Contact test.user@example.invalid from 198.51.100.42 with Bearer abcdefghij123456 serial=ZX9876543 /home/tester/dump.log"
        val clean = EnterprisePortalEngines.scrubPii(raw)
        assertTrue(clean.contains("[redacted-email]"))
        assertTrue(clean.contains("[redacted-ip]"))
        assertTrue(clean.contains("[redacted-token]"))
        assertTrue(clean.contains("[redacted-id]"))
        assertTrue(clean.contains("[redacted-path]"))
    }

    @Test
    fun urlAllowListAndSafeJsonParsingEnforced() {
        assertTrue(EnterprisePortalEngines.isAllowedHttpsUrl("https://github.com/18huh/18huhPOS/releases/download/v1/pkg.zip"))
        assertFalse(EnterprisePortalEngines.isAllowedHttpsUrl("http://github.com/18huh/18huhPOS/releases/download/v1/pkg.zip"))
        assertFalse(EnterprisePortalEngines.isAllowedHttpsUrl("https://untrusted.example/updater.json"))

        assertTrue(EnterprisePortalEngines.parseSafeJson("""{"schema":"4.0"}""").isSuccess)
        val tooDeep = "[".repeat(14) + "]".repeat(14)
        assertTrue(EnterprisePortalEngines.parseSafeJson(tooDeep, maxDepth = 12).isFailure)
        val tooLarge = """{"blob":"${"z".repeat(600)}"}"""
        assertTrue(EnterprisePortalEngines.parseSafeJson(tooLarge, maxBytes = 256).isFailure)
    }
}
