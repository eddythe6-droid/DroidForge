package com.droidforge.apk.inspector.security

import com.droidforge.apk.inspector.model.ApkInspectionReport
import com.droidforge.security.core.FindingCategory
import com.droidforge.security.core.FindingSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManifestSecurityAnalyzerTest {
    private fun report() = ApkInspectionReport(
        sourceName = "sample.apk",
        fileSizeBytes = 100,
        packageName = "example.app",
        versionName = "1.0",
        versionCode = 1,
        minSdkVersion = 28,
        targetSdkVersion = 35,
        compileSdkVersion = 35,
        requestedPermissions = listOf("android.permission.CAMERA"),
        components = emptyList(),
        dexFiles = emptyList(),
        archiveEntryCount = 1
    )

    @Test fun findingsUseSharedContractAndPreserveEvidence() {
        val findings = ManifestSecurityAnalyzer.analyze(report())
        val permission = findings.single { it.id == "permission:android.permission.CAMERA" }

        assertEquals("manifest-static", permission.analyzerId)
        assertEquals(FindingCategory.PERMISSIONS, permission.category)
        assertEquals(FindingSeverity.MEDIUM, permission.severity)
        assertEquals("AndroidManifest.xml", permission.evidence.single().source)
        assertEquals("android.permission.CAMERA", permission.evidence.single().value)
    }

    @Test fun reportIsBuiltWithAnalyzerAttribution() {
        val report = ManifestSecurityAnalyzer.buildReport(report())

        assertEquals("example.app", report.targetName)
        assertEquals(listOf("manifest-static"), report.analyzerIds)
        assertTrue(report.findings.all { it.analyzerId == "manifest-static" })
    }

    @Test fun noFindingsRemainsInformational() {
        val clean = report().copy(requestedPermissions = emptyList())
        val finding = ManifestSecurityAnalyzer.analyze(clean).single()

        assertEquals(FindingSeverity.INFO, finding.severity)
        assertEquals(FindingCategory.MANIFEST, finding.category)
    }
}
