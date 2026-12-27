package com.poweros.admin

import com.poweros.admin.architecture.AdminOfflineEngines
import com.poweros.admin.architecture.BlackoutWindow
import com.poweros.admin.architecture.BranchTrack
import com.poweros.admin.architecture.ChecksumsInfo
import com.poweros.admin.architecture.ConfigurableChannelDef
import com.poweros.admin.architecture.DeviceProfile
import com.poweros.admin.architecture.DeviceVariant
import com.poweros.admin.architecture.ModularReleasePayload
import com.poweros.admin.architecture.QueryItemV2
import com.poweros.admin.architecture.RegionNode
import com.poweros.admin.architecture.RolloutPolicyRules
import com.poweros.admin.architecture.ScopedPolicyRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminOfflineEnginesTest {

    private val validSha = "b".repeat(64)

    @Test
    fun adviseRollout_respectsCustomChannelSoakAndBlackoutWindow() {
        val policy = RolloutPolicyRules(
            waveTargets = listOf(1, 10, 50, 100),
            defaultSoakHours = mapOf("ch-prod" to 36),
            configurableChannels = listOf(
                ConfigurableChannelDef("ch-prod", "Production", requiresOptIn = false, defaultSoakHours = 36)
            ),
            blackoutWindows = listOf(
                BlackoutWindow("bw-1", "Freeze Day", listOf("SUNDAY"), listOf("ch-prod"), "Hold widening.")
            )
        )

        val advice = AdminOfflineEngines.adviseRollout("ch-prod", 10, policy, "SUNDAY")
        assertEquals(50, advice.nextWavePercent)
        assertEquals(36, advice.recommendedSoakHours)
        assertTrue(advice.isInBlackoutWindow)
    }

    @Test
    fun detectRisksAndTriage_workWithSubRegionalScopes() {
        val rel = ModularReleasePayload(
            releaseId = "rel-101",
            deviceId = "brand-a:model-x",
            variantId = "variant-std",
            brand = "brand-a",
            modelSlug = "model-x",
            version = "1.0.1",
            versionCode = 101,
            buildString = "BUILD_101",
            channel = "ch-prod",
            checksums = ChecksumsInfo(validSha),
            downloadUrls = listOf("https://github.com/18huh/18huhPOS/releases/download/v1.0.1/pkg.zip")
        )
        val q = QueryItemV2(
            queryId = "q-10",
            title = "Checksum download error",
            details = "SHA mismatch on package",
            deviceId = "brand-a:model-x",
            variantId = "variant-std",
            regionTag = "REG-A",
            subRegionTag = "SUB-1",
            branchTag = "br-main",
            buildString = "BUILD_101",
            severity = "critical",
            linkedReleaseId = "rel-101"
        )

        val triage = AdminOfflineEngines.triageQuery(q, listOf(rel))
        assertEquals("critical", triage.predictedSeverity)
        assertEquals("Fleet Ops", triage.suggestedTeam)
        assertEquals("rel-101", triage.matchedReleaseId)
        assertTrue(triage.clusterKey.contains("SUB-1"))

        val risks = AdminOfflineEngines.detectRisks(rel, listOf(q), RolloutPolicyRules(), failedInstallRatio = 0.09, hashMismatch = true)
        assertTrue(risks.any { it.code == "HASH_MISMATCH" })
        assertTrue(risks.any { it.code == "INSTALL_FAIL_SPIKE" })
    }

    @Test
    fun validators_catchDevicePolicyAndReleaseIssues() {
        val badRelease = ModularReleasePayload(
            releaseId = "",
            deviceId = "",
            channel = "",
            releaseType = "",
            version = "",
            versionCode = 0,
            checksums = ChecksumsInfo("bad"),
            downloadUrls = listOf("http://example.com/pkg.zip")
        )
        val relIssues = AdminOfflineEngines.validateRelease(badRelease)
        assertTrue(relIssues.any { it.message.contains("releaseId") })
        assertTrue(relIssues.any { it.message.contains("SHA-256") })
        assertTrue(relIssues.any { it.message.contains("HTTPS") })

        val badDevice = DeviceProfile(
            deviceId = "brand-a:model-x",
            brand = "brand-a",
            modelSlug = "model-x",
            variants = listOf(
                DeviceVariant(
                    variantId = "v-1",
                    regionHierarchy = listOf(
                        RegionNode(id = "r-1", code = "R1"),
                        RegionNode(id = "r-1", code = "R1")
                    ),
                    branches = listOf(BranchTrack(branchId = "br-1", mergedIntoBranchId = "br-1"))
                ),
                DeviceVariant(variantId = "v-1")
            )
        )
        val devIssues = AdminOfflineEngines.validateDevice(badDevice)
        assertTrue(devIssues.any { it.message.contains("Duplicate variantId") })
        assertTrue(devIssues.any { it.message.contains("Duplicate region/sub-region ID") })
        assertTrue(devIssues.any { it.message.contains("cannot merge into itself") })

        val badPolicy = RolloutPolicyRules(
            configurableChannels = listOf(ConfigurableChannelDef("ch-a"), ConfigurableChannelDef("ch-a")),
            scopedPolicies = listOf(
                ScopedPolicyRule(
                    policyId = "pol-1",
                    allowedRegions = listOf("REG-A"),
                    blockedRegions = listOf("reg-a"),
                    stagedPercent = 150,
                    soakHours = -1
                ),
                ScopedPolicyRule(policyId = "pol-1")
            )
        )
        val polIssues = AdminOfflineEngines.validatePolicies(badPolicy)
        assertTrue(polIssues.any { it.message.contains("Duplicate channelId") })
        assertTrue(polIssues.any { it.message.contains("Duplicate policyId") })
        assertTrue(polIssues.any { it.message.contains("Region conflict") })
        assertTrue(polIssues.any { it.message.contains("stagedPercent") })
        assertTrue(polIssues.any { it.message.contains("soakHours") })

        val circDevice = DeviceProfile(
            deviceId = "brand-a:model-y",
            brand = "brand-a",
            modelSlug = "model-y",
            variants = listOf(
                DeviceVariant(
                    variantId = "v-c",
                    branches = listOf(
                        BranchTrack(branchId = "br-1", mergedIntoBranchId = "br-2"),
                        BranchTrack(branchId = "br-2", mergedIntoBranchId = "br-1")
                    )
                )
            )
        )
        assertTrue(AdminOfflineEngines.validateDevice(circDevice).any { it.message.contains("Circular branch merge") })

        val invertedWindow = RolloutPolicyRules(
            scopedPolicies = listOf(
                ScopedPolicyRule(
                    policyId = "pol-win",
                    availabilityWindowStart = "2027-06-01",
                    availabilityWindowEnd = "2027-02-01",
                    maxVersionJump = -5
                )
            )
        )
        val winIssues = AdminOfflineEngines.validatePolicies(invertedWindow)
        assertTrue(winIssues.any { it.message.contains("cannot be after") })
        assertTrue(winIssues.any { it.message.contains("maxVersionJump") })

        val customRepoRel = ModularReleasePayload(
            releaseId = "r-custom",
            deviceId = "brand-a:model-x",
            channel = "ch-prod",
            releaseType = "full",
            version = "1.0.0",
            versionCode = 100,
            checksums = ChecksumsInfo(validSha),
            downloadUrls = listOf("https://github.com/custom-org/custom-repo/releases/download/v1/pkg.zip")
        )
        assertTrue(AdminOfflineEngines.validateRelease(customRepoRel, expectedRepo = "custom-org/custom-repo").isEmpty())
    }
}
