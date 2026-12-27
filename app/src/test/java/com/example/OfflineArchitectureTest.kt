package com.example

import com.example.core.architecture.AvailabilityStatus
import com.example.core.architecture.BlackoutWindow
import com.example.core.architecture.BranchSwitchRule
import com.example.core.architecture.BranchTrack
import com.example.core.architecture.ChecksumsInfo
import com.example.core.architecture.ConfigurableChannelDef
import com.example.core.architecture.DeviceEvalContext
import com.example.core.architecture.DeviceProfile
import com.example.core.architecture.DeviceVariant
import com.example.core.architecture.EligibilityEngine
import com.example.core.architecture.EligibilityRules
import com.example.core.architecture.ModularReleasePayload
import com.example.core.architecture.ModularRepoSnapshot
import com.example.core.architecture.ModularSchemaValidator
import com.example.core.architecture.PolicyResolutionEngine
import com.example.core.architecture.QueryItemV2
import com.example.core.architecture.QueryTriageEngine
import com.example.core.architecture.RegionNode
import com.example.core.architecture.RiskAnomalyEngine
import com.example.core.architecture.RollbackPolicy
import com.example.core.architecture.RolloutPolicyRules
import com.example.core.architecture.RolloutAdvisorEngine
import com.example.core.architecture.RolloutStageInfo
import com.example.core.architecture.ScopedPolicyRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineArchitectureTest {

    private val validSha = "a".repeat(64)
    private val validUrl = "https://github.com/18huh/18huhPOS/releases/download/v2.0/package.zip"

    private fun sampleVariant(
        regionHold: Boolean = false,
        branches: List<BranchTrack> = listOf(
            BranchTrack(branchId = "br-main", displayName = "Main"),
            BranchTrack(branchId = "br-old", displayName = "Old", aliases = listOf("legacy"), mergedIntoBranchId = "br-main")
        )
    ) = DeviceVariant(
        variantId = "variant-std",
        label = "Standard",
        type = "standard",
        platformId = "plat-1",
        regionHierarchy = listOf(
            RegionNode(
                id = "reg-alpha",
                label = "Alpha Region",
                code = "REG-A",
                levelType = "region",
                rolloutAllowed = true,
                children = listOf(
                    RegionNode(
                        id = "sub-1",
                        label = "Sub One",
                        code = "SUB-1",
                        levelType = "sub_region",
                        romTag = "rom-a1",
                        rolloutAllowed = !regionHold,
                        holdReason = if (regionHold) "Pending carrier QA" else ""
                    )
                )
            )
        ),
        branches = branches,
        activeReleasePointers = mapOf("ch-prod" to "releases/ch-prod/brand-a/model-x-2.0.0.json")
    )

    private fun sampleDevice(variant: DeviceVariant = sampleVariant()) = DeviceProfile(
        deviceId = "brand-a:model-x",
        brand = "brand-a",
        modelSlug = "model-x",
        displayName = "Model X",
        oemSkin = "skin-z",
        hardwareId = "hw-100",
        supportedChannels = listOf("ch-prod", "ch-preview"),
        variants = listOf(variant),
        rollbackPolicy = RollbackPolicy(allowDowngrade = false, authorizedRollbackIds = listOf("rel-rollback-1"))
    )

    private fun sampleRelease(
        releaseId: String = "rel-200",
        channel: String = "ch-prod",
        versionCode: Int = 200,
        minFrom: Int = 0,
        percentage: Int = 100,
        mode: String = "full",
        status: String = "active",
        requiresOptIn: Boolean = false,
        allowedRegions: List<String> = emptyList(),
        blockedRegions: List<String> = emptyList(),
        allowedBranches: List<String> = emptyList(),
        url: String = validUrl,
        sha: String = validSha,
        isAuthorizedRollback: Boolean = false
    ) = ModularReleasePayload(
        releaseId = releaseId,
        deviceId = "brand-a:model-x",
        variantId = "variant-std",
        brand = "brand-a",
        modelSlug = "model-x",
        version = "2.0.0",
        versionCode = versionCode,
        buildString = "BUILD_200",
        channel = channel,
        releaseType = if (isAuthorizedRollback) "rollback" else "full",
        minFromVersionCode = minFrom,
        rolloutStage = RolloutStageInfo(mode = mode, percentage = percentage, soakHours = 24, status = status),
        eligibilityRules = EligibilityRules(
            allowedRegions = allowedRegions,
            blockedRegions = blockedRegions,
            allowedBranches = allowedBranches,
            requiresOptIn = requiresOptIn
        ),
        checksums = ChecksumsInfo(sha256 = sha),
        downloadUrls = listOf(url),
        isAuthorizedRollback = isAuthorizedRollback
    )

    private fun samplePolicy(
        emergencyPause: Boolean = false,
        scoped: List<ScopedPolicyRule> = emptyList(),
        channels: List<ConfigurableChannelDef> = listOf(
            ConfigurableChannelDef("ch-prod", "Production", requiresOptIn = false, defaultSoakHours = 48),
            ConfigurableChannelDef("ch-preview", "Preview", requiresOptIn = true, defaultSoakHours = 12)
        )
    ) = RolloutPolicyRules(
        waveTargets = listOf(1, 5, 25, 50, 100),
        defaultSoakHours = mapOf("ch-prod" to 48, "ch-preview" to 12),
        emergencyPauseActive = emergencyPause,
        configurableChannels = channels,
        blackoutWindows = listOf(
            BlackoutWindow("bw-1", "Weekend Freeze", listOf("SATURDAY", "SUNDAY"), listOf("ch-prod"), "No wide pushes.")
        ),
        scopedPolicies = scoped
    )

    private fun sampleCtx(
        currentVersionCode: Int = 100,
        regionPath: List<String> = listOf("REG-A", "SUB-1"),
        branchTag: String = "br-main",
        optedIn: Set<String> = emptySet(),
        bucket: Int = 10,
        battery: Int = 80,
        storageMb: Int = 4096,
        evalDate: String = "2026-12-27"
    ) = DeviceEvalContext(
        deviceId = "brand-a:model-x",
        variantId = "variant-std",
        regionPath = regionPath,
        regionalRom = "rom-a1",
        branchTag = branchTag,
        currentVersionCode = currentVersionCode,
        batteryPercent = battery,
        freeStorageMb = storageMb,
        optedInChannels = optedIn,
        rolloutBucketPercent = bucket,
        evaluationDateYyyyMmDd = evalDate
    )

    @Test
    fun policyInheritance_appliesGlobalBrandRegionDeviceVariantPrecedence() {
        val dev = sampleDevice()
        val variant = dev.variants.first()
        val policy = samplePolicy(
            scoped = listOf(
                ScopedPolicyRule(policyId = "p-var", scopeType = "variant", scopeKey = "variant-std", stagedPercent = 15, branchSwitchPolicy = "require_approval"),
                ScopedPolicyRule(policyId = "p-glob", scopeType = "global", stagedPercent = 100, soakHours = 24),
                ScopedPolicyRule(policyId = "p-brand", scopeType = "brand", scopeKey = "brand-a", stagedPercent = 75, soakHours = 36),
                ScopedPolicyRule(policyId = "p-reg", scopeType = "region", scopeKey = "SUB-1", stagedPercent = 50, maxVersionJump = 150),
                ScopedPolicyRule(policyId = "p-dev", scopeType = "device", scopeKey = "brand-a:model-x", stagedPercent = 25, minFromVersionCode = 90)
            )
        )

        val resolved = PolicyResolutionEngine.resolve(policy, dev, variant, listOf("REG-A", "SUB-1"), "ch-prod")
        assertEquals(listOf("p-glob", "p-brand", "p-reg", "p-dev", "p-var"), resolved.appliedPolicyIds)
        assertEquals(15, resolved.stagedPercentCap)
        assertEquals(36, resolved.soakHours)
        assertEquals(90, resolved.minFromVersionCode)
        assertEquals(150, resolved.maxVersionJump)
        assertEquals(BranchSwitchRule.REQUIRE_APPROVAL, resolved.branchSwitchPolicy)
    }

    @Test
    fun eligibility_availableAndStagedAndMergedBranch() {
        val dev = sampleDevice()
        val variant = dev.variants.first()
        val policy = samplePolicy()
        val rel = sampleRelease(percentage = 25, mode = "staged", allowedBranches = listOf("br-main"))

        val available = EligibilityEngine.evaluateRelease(dev, variant, "ch-prod", "Production", rel, sampleCtx(bucket = 10, branchTag = "br-old"), policy)
        assertEquals(AvailabilityStatus.AVAILABLE_NOW, available.status)
        assertTrue(available.canDownloadNow)
        assertTrue(available.plainReason.contains("migrated"))

        val staged = EligibilityEngine.evaluateRelease(dev, variant, "ch-prod", "Production", rel, sampleCtx(bucket = 40), policy)
        assertEquals(AvailabilityStatus.STAGED_ROLLOUT, staged.status)
        assertFalse(staged.canDownloadNow)
        assertEquals(25, staged.wavePercentage)
    }

    @Test
    fun eligibility_holdPauseOptInPrereqBranchNoticeRollbackAndValidation() {
        val dev = sampleDevice()
        val heldVariant = sampleVariant(regionHold = true)
        val policy = samplePolicy()

        val regionNodeHold = EligibilityEngine.evaluateRelease(
            dev.copy(variants = listOf(heldVariant)), heldVariant, "ch-prod", "Production", sampleRelease(), sampleCtx(), policy
        )
        assertEquals(AvailabilityStatus.HOLD, regionNodeHold.status)

        val paused = EligibilityEngine.evaluateRelease(
            dev, dev.variants.first(), "ch-prod", "Production", sampleRelease(), sampleCtx(), samplePolicy(emergencyPause = true)
        )
        assertEquals(AvailabilityStatus.PAUSED_HALTED, paused.status)

        val optIn = EligibilityEngine.evaluateRelease(
            dev, dev.variants.first(), "ch-preview", "Preview", sampleRelease(channel = "ch-preview", requiresOptIn = true), sampleCtx(), policy
        )
        assertEquals(AvailabilityStatus.EARLY_ACCESS_OPT_IN, optIn.status)
        assertTrue(optIn.requiresOptIn)

        val prereqBuild = EligibilityEngine.evaluateRelease(
            dev, dev.variants.first(), "ch-prod", "Production", sampleRelease(minFrom = 150), sampleCtx(currentVersionCode = 100), policy
        )
        assertEquals(AvailabilityStatus.PREREQUISITE_REQUIRED, prereqBuild.status)

        val maxJumpPolicy = samplePolicy(scoped = listOf(ScopedPolicyRule(policyId = "jump", scopeType = "global", maxVersionJump = 50)))
        val prereqJump = EligibilityEngine.evaluateRelease(
            dev, dev.variants.first(), "ch-prod", "Production", sampleRelease(versionCode = 200), sampleCtx(currentVersionCode = 100), maxJumpPolicy
        )
        assertEquals(AvailabilityStatus.PREREQUISITE_REQUIRED, prereqJump.status)

        val branchSwitchPolicy = samplePolicy(scoped = listOf(ScopedPolicyRule(policyId = "sw", scopeType = "global", branchSwitchPolicy = "require_approval")))
        val branchNotice = EligibilityEngine.evaluateRelease(
            dev, dev.variants.first(), "ch-prod", "Production", sampleRelease(allowedBranches = listOf("br-other")), sampleCtx(branchTag = "br-main"), branchSwitchPolicy
        )
        assertEquals(AvailabilityStatus.BRANCH_TRANSITION_NOTICE, branchNotice.status)
        assertFalse(branchNotice.canDownloadNow)

        val blockSwitchPolicy = samplePolicy(scoped = listOf(ScopedPolicyRule(policyId = "sw-b", scopeType = "global", branchSwitchPolicy = "block")))
        val branchBlocked = EligibilityEngine.evaluateRelease(
            dev, dev.variants.first(), "ch-prod", "Production", sampleRelease(allowedBranches = listOf("br-other")), sampleCtx(branchTag = "br-main"), blockSwitchPolicy
        )
        assertEquals(AvailabilityStatus.HOLD, branchBlocked.status)

        val downgradeProtected = EligibilityEngine.evaluateRelease(
            dev, dev.variants.first(), "ch-prod", "Production", sampleRelease(versionCode = 80), sampleCtx(currentVersionCode = 120), policy
        )
        assertEquals(AvailabilityStatus.UP_TO_DATE, downgradeProtected.status)

        val authorizedRollback = EligibilityEngine.evaluateRelease(
            dev, dev.variants.first(), "ch-prod", "Production",
            sampleRelease(releaseId = "rel-rollback-1", versionCode = 80, isAuthorizedRollback = true),
            sampleCtx(currentVersionCode = 120), policy
        )
        assertEquals(AvailabilityStatus.AVAILABLE_NOW, authorizedRollback.status)
        assertTrue(authorizedRollback.canDownloadNow)

        val badUrl = EligibilityEngine.evaluateRelease(
            dev, dev.variants.first(), "ch-prod", "Production", sampleRelease(url = "http://insecure.example/a.zip"), sampleCtx(), policy
        )
        assertEquals(AvailabilityStatus.NOT_ELIGIBLE, badUrl.status)

        val badSha = EligibilityEngine.evaluateRelease(
            dev, dev.variants.first(), "ch-prod", "Production", sampleRelease(sha = "short"), sampleCtx(), policy
        )
        assertEquals(AvailabilityStatus.NOT_ELIGIBLE, badSha.status)

        val outsideWindow = samplePolicy(
            scoped = listOf(ScopedPolicyRule(policyId = "win", scopeType = "global", availabilityWindowStart = "2027-01-01"))
        )
        val windowHold = EligibilityEngine.evaluateRelease(
            dev, dev.variants.first(), "ch-prod", "Production", sampleRelease(), sampleCtx(evalDate = "2026-12-27"), outsideWindow
        )
        assertEquals(AvailabilityStatus.HOLD, windowHold.status)
    }

    @Test
    fun offlineAdvisorRiskAndTriageEngines_workDeterministically() {
        val policy = samplePolicy()
        val advice = RolloutAdvisorEngine.advise("ch-prod", 5, policy, "SATURDAY")
        assertEquals(25, advice.nextWavePercent)
        assertEquals(48, advice.recommendedSoakHours)
        assertTrue(advice.isInBlackoutWindow)

        val rel = sampleRelease()
        val q1 = QueryItemV2(
            queryId = "q-1", title = "Crash on boot", details = "Device bootloop after install",
            deviceId = "brand-a:model-x", variantId = "variant-std", regionTag = "REG-A", subRegionTag = "SUB-1",
            branchTag = "br-main", buildString = "BUILD_200", severity = "high", linkedReleaseId = "rel-200"
        )
        val q2 = q1.copy(queryId = "q-2")
        val q3 = q1.copy(queryId = "q-3")

        val triage = QueryTriageEngine.triage(q1, listOf(rel))
        assertEquals("critical", triage.predictedSeverity)
        assertEquals("rel-200", triage.matchedReleaseId)
        assertTrue(triage.clusterKey.startsWith("brand-a:model-x:variant-std:REG-A:SUB-1:br-main:"))

        val clusters = QueryTriageEngine.groupByCluster(listOf(q1, q2), listOf(rel))
        assertEquals(1, clusters.size)
        assertEquals(2, clusters.values.first().size)

        val risks = RiskAnomalyEngine.analyzeRelease(rel, listOf(q1, q2, q3), policy, failedInstallRatio = 0.08, hashMismatchDetected = true)
        assertTrue(risks.any { it.code == "HASH_MISMATCH" })
        assertTrue(risks.any { it.code == "FAILED_INSTALL_SPIKE" })
        assertTrue(risks.any { it.code == "HIGH_SEV_SPIKE" })
        assertTrue(risks.any { it.code == "REGIONAL_REGRESSION_SUB-1" })
    }

    @Test
    fun schemaValidator_catchesDuplicatesBranchSelfMergeAndPolicyConflicts() {
        val dupVariantDevice = sampleDevice(
            variant = sampleVariant(
                branches = listOf(BranchTrack(branchId = "br-self", mergedIntoBranchId = "br-self"))
            )
        ).let {
            it.copy(variants = listOf(it.variants.first(), it.variants.first()))
        }
        val devIssues = ModularSchemaValidator.validateDevice(dupVariantDevice)
        assertTrue(devIssues.any { it.message.contains("Duplicate variantId") })
        assertTrue(devIssues.any { it.message.contains("cannot merge into itself") })

        val badPolicy = samplePolicy(
            scoped = listOf(
                ScopedPolicyRule(
                    policyId = "p-dup", scopeType = "region", scopeKey = "REG-A",
                    allowedRegions = listOf("REG-A"), blockedRegions = listOf("reg-a"),
                    stagedPercent = 120, soakHours = -5
                ),
                ScopedPolicyRule(policyId = "p-dup", scopeType = "global")
            )
        )
        val polIssues = ModularSchemaValidator.validatePolicies(badPolicy)
        assertTrue(polIssues.any { it.message.contains("Duplicate policyId") })
        assertTrue(polIssues.any { it.message.contains("Conflicting allow & block") })
        assertTrue(polIssues.any { it.message.contains("stagedPercent") })
        assertTrue(polIssues.any { it.message.contains("soakHours") })

        val badWindowPolicy = samplePolicy(
            scoped = listOf(
                ScopedPolicyRule(
                    policyId = "p-win",
                    availabilityWindowStart = "2027-05-01",
                    availabilityWindowEnd = "2027-01-01",
                    maxVersionJump = -10
                )
            )
        )
        val winIssues = ModularSchemaValidator.validatePolicies(badWindowPolicy)
        assertTrue(winIssues.any { it.message.contains("cannot be after") })
        assertTrue(winIssues.any { it.message.contains("maxVersionJump") })

        val circularDev = sampleDevice(
            variant = sampleVariant(
                branches = listOf(
                    BranchTrack(branchId = "br-x", mergedIntoBranchId = "br-y"),
                    BranchTrack(branchId = "br-y", mergedIntoBranchId = "br-x")
                )
            )
        )
        val circIssues = ModularSchemaValidator.validateDevice(circularDev)
        assertTrue(circIssues.any { it.message.contains("Circular branch merge") })

        val relConflict = sampleRelease(allowedRegions = listOf("REG-A"), blockedRegions = listOf("reg-a"))
        val snapIssues = ModularSchemaValidator.validateSnapshot(
            ModularRepoSnapshot(
                devices = listOf(dupVariantDevice),
                releases = listOf(sampleRelease(minFrom = 300, versionCode = 200, url = "http://bad", sha = "xyz"), relConflict),
                policies = badPolicy
            )
        )
        assertTrue(snapIssues.any { it.message.contains("minFromVersionCode exceeds") })
        assertTrue(snapIssues.any { it.message.contains("HTTPS") })
        assertTrue(snapIssues.any { it.message.contains("SHA-256") })
        assertTrue(snapIssues.any { it.message.contains("Conflicting allow & block") })
    }

    @Test
    fun selfHealingRegressions_multiHopMergeRegionIsolationMatrixAndCaseInsensitiveOptIn() {
        val multiHopVariant = sampleVariant(
            branches = listOf(
                BranchTrack(branchId = "br-main", displayName = "Main"),
                BranchTrack(branchId = "br-mid", mergedIntoBranchId = "br-main"),
                BranchTrack(branchId = "br-old", mergedIntoBranchId = "br-mid")
            )
        )
        val (canonical, wasMerged) = EligibilityEngine.resolveCanonicalBranch(multiHopVariant, "br-old")
        assertEquals("br-main", canonical)
        assertTrue(wasMerged)

        // Holding SUB-SHARED under REG-B must NOT hold REG-A -> SUB-SHARED
        val twoRegionVariant = DeviceVariant(
            variantId = "variant-std",
            regionHierarchy = listOf(
                RegionNode(id = "reg-a", code = "REG-A", rolloutAllowed = true, children = listOf(RegionNode(id = "sub-a", code = "SUB-SHARED", rolloutAllowed = true))),
                RegionNode(id = "reg-b", code = "REG-B", rolloutAllowed = true, children = listOf(RegionNode(id = "sub-b", code = "SUB-SHARED", rolloutAllowed = false)))
            )
        )
        val dev = sampleDevice(twoRegionVariant)
        val evalA = EligibilityEngine.evaluateRelease(
            dev, twoRegionVariant, "ch-prod", "Production", sampleRelease(), sampleCtx(regionPath = listOf("REG-A", "SUB-SHARED")), samplePolicy()
        )
        assertEquals(AvailabilityStatus.AVAILABLE_NOW, evalA.status)

        // Matrix picks REG-A's valid build over REG-B's newer build
        val relA = sampleRelease(releaseId = "rel-a", versionCode = 150, allowedRegions = listOf("REG-A"))
        val relB = sampleRelease(releaseId = "rel-b", versionCode = 300, allowedRegions = listOf("REG-B"))
        val matrix = EligibilityEngine.evaluateMatrix(dev, twoRegionVariant, listOf(relA, relB), sampleCtx(regionPath = listOf("REG-A")), samplePolicy())
        val prodEval = matrix.first { it.channelKey == "ch-prod" }
        assertEquals("rel-a", prodEval.release?.releaseId)
        assertEquals(AvailabilityStatus.AVAILABLE_NOW, prodEval.status)

        // Case-insensitive opt-in matching
        val optInOk = EligibilityEngine.evaluateRelease(
            dev, twoRegionVariant, "ch-preview", "Preview",
            sampleRelease(channel = "ch-preview", requiresOptIn = true),
            sampleCtx(optedIn = setOf("CH-PREVIEW")),
            samplePolicy()
        )
        assertEquals(AvailabilityStatus.AVAILABLE_NOW, optInOk.status)
    }
}
