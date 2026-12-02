package com.droidforge.apk.inspector.security

import com.droidforge.apk.inspector.model.ApkComponent
import com.droidforge.apk.inspector.model.ApkInspectionReport
import com.droidforge.apk.inspector.model.ComponentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkSecurityAnalyzerTest {
    private fun report(
        permissions: List<String> = emptyList(),
        components: List<ApkComponent> = emptyList(),
        targetSdk: Int = 35
    ) = ApkInspectionReport(
        sourceName = "sample.apk", fileSizeBytes = 100, packageName = "test.app",
        versionName = "1", versionCode = 1, minSdkVersion = 23, targetSdkVersion = targetSdk,
        compileSdkVersion = null, requestedPermissions = permissions, components = components,
        dexFiles = emptyList(), archiveEntryCount = 2
    )

    @Test fun sensitivePermissionProducesEvidenceBasedFinding() {
        val findings = ApkSecurityAnalyzer.analyze(report(permissions = listOf("android.permission.CAMERA")))
        assertTrue(findings.any { it.id == "permission:android.permission.CAMERA" && it.severity == FindingSeverity.MEDIUM })
    }

    @Test fun exportedUnprotectedActivityIsReported() {
        val component = ApkComponent("test.app.Entry", ComponentType.ACTIVITY, true, true, null, null)
        assertTrue(ApkSecurityAnalyzer.analyze(report(components = listOf(component))).any { it.id.startsWith("exported:") })
    }

    @Test fun exportedActivityIsNotMisclassifiedAsContentProvider() {
        val activity = ApkComponent("test.app.Entry", ComponentType.ACTIVITY, true, true, null, null)
        val findings = ApkSecurityAnalyzer.analyze(report(components = listOf(activity)))
        assertFalse(findings.any { it.id.startsWith("provider:") })
    }

    @Test fun providerWithGeneralPermissionIsProtectedForBothOperations() {
        val provider = ApkComponent(
            name = "test.app.Data", type = ComponentType.PROVIDER, exported = true, enabled = true,
            permission = "test.ACCESS", processName = null
        )
        val findings = ApkSecurityAnalyzer.analyze(report(components = listOf(provider)))
        assertFalse(findings.any { it.id == "provider:test.app.Data" })
    }

    @Test fun providerMissingWritePermissionIsReported() {
        val provider = ApkComponent(
            name = "test.app.Data", type = ComponentType.PROVIDER, exported = true, enabled = true,
            permission = null, processName = null, readPermission = "test.READ", writePermission = null
        )
        val findings = ApkSecurityAnalyzer.analyze(report(components = listOf(provider)))
        assertTrue(findings.any { it.id == "provider:test.app.Data" })
    }

    @Test fun disabledProviderIsNotReportedAsExposed() {
        val provider = ApkComponent(
            name = "test.app.Data", type = ComponentType.PROVIDER, exported = true, enabled = false,
            permission = null, processName = null
        )
        val findings = ApkSecurityAnalyzer.analyze(report(components = listOf(provider)))
        assertFalse(findings.any { it.id == "provider:test.app.Data" })
    }

    @Test fun oldTargetSdkIsReported() {
        assertTrue(ApkSecurityAnalyzer.analyze(report(targetSdk = 26)).any { it.id == "target-sdk" })
    }

    @Test fun noFindingsIsInformational() {
        val findings = ApkSecurityAnalyzer.analyze(report())
        assertEquals(1, findings.size)
        assertEquals(FindingSeverity.INFO, findings.single().severity)
    }

    @Test fun providerSpecificReadAndWritePermissionsAvoidOpenProviderFinding() {
        val provider = ApkComponent(
            "test.app.Data", ComponentType.PROVIDER, true, true, null, null,
            readPermission = "test.READ", writePermission = "test.WRITE"
        )
        assertTrue(ApkSecurityAnalyzer.analyze(report(components = listOf(provider))).none { it.id == "provider:test.app.Data" })
    }

    @Test fun applicationDebugNetworkAndBackupFlagsAreReported() {
        val findings = ApkSecurityAnalyzer.analyze(report().copy(
            debuggable = true,
            usesCleartextTraffic = true,
            allowBackup = true
        ))
        assertTrue(findings.any { it.id == "application:debuggable" })
        assertTrue(findings.any { it.id == "application:cleartext" })
        assertTrue(findings.any { it.id == "application:backup" })
    }
}

