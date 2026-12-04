package ru.droidforge.monetization

import org.junit.Assert.*
import org.junit.Test

class AdBuildConfigAuditTest {
    @Test fun detectsKnownAdSdkAndMissingBuildGate() {
        val report=AdBuildConfigAudit.analyze("""dependencies { implementation("com.google.android.gms:play-services-ads:23.0.0") }""")
        assertTrue("Google Mobile Ads" in report.detectedSdkNames)
        assertTrue(report.findings.any { it.id=="ad-gate-missing" })
    }
    @Test fun recognizesBuildConfigGateAndConditionalInitialization() {
        val report=AdBuildConfigAudit.analyze("""
            buildConfigField("boolean", "ADS_ENABLED", "false")
            if (BuildConfig.ADS_ENABLED) { MobileAds.initialize(context) }
        """.trimIndent())
        assertTrue(report.hasBuildConfigGate)
        assertTrue(report.hasConditionalInitialization)
        assertFalse(report.findings.any { it.id=="ad-gate-missing"||it.id=="ad-init-not-gated" })
    }
    @Test fun missingSdkSignaturesAreNotProofOfNoAds() {
        val report=AdBuildConfigAudit.analyze("""dependencies { implementation(project(":ads")) }""")
        assertTrue(report.findings.any { it.id=="ad-sdk-not-seen" })
    }
    @Test fun generatedSnippetsExposeTwoExplicitFlavors() {
        val snippet=AdBuildConfigAudit.adFreeGradleSnippet()
        assertTrue(snippet.contains("withAds")); assertTrue(snippet.contains("adFree")); assertTrue(snippet.contains("ADS_ENABLED"))
    }
}
