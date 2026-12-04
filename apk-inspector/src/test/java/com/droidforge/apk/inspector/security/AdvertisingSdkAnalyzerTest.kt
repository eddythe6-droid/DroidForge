package com.droidforge.apk.inspector.security

import com.droidforge.apk.inspector.model.ApkComponent
import com.droidforge.apk.inspector.model.ApkInspectionReport
import com.droidforge.apk.inspector.model.ComponentType
import com.droidforge.security.core.FindingCategory
import com.droidforge.security.core.FindingConfidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvertisingSdkAnalyzerTest {
    private fun report(
        components: List<ApkComponent> = emptyList(),
        permissions: List<String> = emptyList(),
        libraries: List<String> = emptyList()
    ) = ApkInspectionReport(
        sourceName = "owned-app.apk",
        fileSizeBytes = 1024,
        packageName = "com.example.owned",
        versionName = "1.0",
        versionCode = 1,
        minSdkVersion = 28,
        targetSdkVersion = 35,
        compileSdkVersion = 35,
        requestedPermissions = permissions,
        components = components,
        dexFiles = emptyList(),
        archiveEntryCount = 10,
        nativeLibraries = libraries
    )

    @Test fun detectsAdvertisingSdkFromManifestComponent() {
        val findings = AdvertisingSdkAnalyzer.analyze(report(
            components = listOf(ApkComponent(
                name = "com.google.android.gms.ads.AdActivity",
                type = ComponentType.ACTIVITY,
                exported = false,
                enabled = true,
                permission = null,
                processName = null
            ))
        ))
        val finding = findings.single()
        assertEquals(FindingCategory.ADVERTISING, finding.category)
        assertEquals(FindingConfidence.HIGH, finding.confidence)
        assertTrue(finding.title.contains("Google Mobile Ads"))
    }

    @Test fun detectsNativeSdkLibraryWithMediumConfidence() {
        val findings = AdvertisingSdkAnalyzer.analyze(report(
            libraries = listOf("lib/arm64-v8a/libapplovin.so")
        ))
        assertEquals(FindingConfidence.MEDIUM, findings.single().confidence)
        assertTrue(findings.single().title.contains("AppLovin"))
    }

    @Test fun adIdPermissionAloneIsLowConfidenceAndNotSdkAttribution() {
        val findings = AdvertisingSdkAnalyzer.analyze(report(
            permissions = listOf("com.google.android.gms.permission.AD_ID")
        ))
        assertEquals(1, findings.size)
        assertEquals(FindingConfidence.LOW, findings.single().confidence)
        assertEquals("ad-id-permission", findings.single().id)
    }

    @Test fun unrelatedAppHasNoAdvertisingFindings() {
        assertTrue(AdvertisingSdkAnalyzer.analyze(report()).isEmpty())
    }
}
