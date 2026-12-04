package com.droidforge.apk.inspector.security

import com.droidforge.apk.inspector.model.ApkComponent
import com.droidforge.apk.inspector.model.ApkInspectionReport
import com.droidforge.apk.inspector.model.ComponentType
import com.droidforge.security.core.FindingCategory
import com.droidforge.security.core.FindingConfidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingSdkAnalyzerTest {
    private fun report(components: List<ApkComponent> = emptyList(), permissions: List<String> = emptyList()) =
        ApkInspectionReport(
            sourceName = "owned-app.apk",
            fileSizeBytes = 2048,
            packageName = "com.example.store",
            versionName = "2.0",
            versionCode = 2,
            minSdkVersion = 28,
            targetSdkVersion = 35,
            compileSdkVersion = 35,
            requestedPermissions = permissions,
            components = components,
            dexFiles = emptyList(),
            archiveEntryCount = 12
        )

    @Test fun detectsPlayBillingComponent() {
        val findings = BillingSdkAnalyzer.analyze(report(
            components = listOf(ApkComponent(
                name = "com.android.billingclient.api.ProxyBillingActivity",
                type = ComponentType.ACTIVITY,
                exported = false,
                enabled = true,
                permission = null,
                processName = null
            ))
        ))
        assertEquals(1, findings.size)
        assertEquals(FindingCategory.BILLING, findings.single().category)
        assertEquals(FindingConfidence.HIGH, findings.single().confidence)
        assertTrue(findings.single().recommendation.contains("серверную верификацию"))
    }

    @Test fun billingPermissionAloneIsMediumConfidence() {
        val findings = BillingSdkAnalyzer.analyze(report(
            permissions = listOf("com.android.vending.BILLING")
        ))
        assertEquals("billing-permission", findings.single().id)
        assertEquals(FindingConfidence.MEDIUM, findings.single().confidence)
    }

    @Test fun noBillingMetadataProducesNoFinding() {
        assertTrue(BillingSdkAnalyzer.analyze(report()).isEmpty())
    }
}
