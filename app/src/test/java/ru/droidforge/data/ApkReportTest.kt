package ru.droidforge.data

import com.droidforge.apk.inspector.model.ApkComponent
import com.droidforge.apk.inspector.model.ApkInspectionReport
import com.droidforge.apk.inspector.model.ComponentType
import org.junit.Assert.assertEquals
import org.junit.Test

class ApkReportTest {
    @Test
    fun riskCountCountsSensitivePermissionsWithoutCountingOrdinaryOnes() {
        val report = report(
            permissions = listOf(
                "android.permission.CAMERA",
                "android.permission.RECORD_AUDIO",
                "android.permission.INTERNET",
                "android.permission.ACCESS_FINE_LOCATION"
            )
        )

        assertEquals(3, report.riskCount)
    }

    @Test
    fun exportedCountCountsOnlyExportedComponents() {
        val report = report(
            components = listOf(
                ApkComponent("MainActivity", ComponentType.ACTIVITY, true, true, null, null),
                ApkComponent("SyncService", ComponentType.SERVICE, false, true, null, null),
                ApkComponent("ShareProvider", ComponentType.PROVIDER, true, true, null, null)
            )
        )

        assertEquals(2, report.exportedCount)
    }

    private fun report(
        permissions: List<String> = emptyList(),
        components: List<ApkComponent> = emptyList()
    ) = ApkInspectionReport(
        sourceName = "sample.apk",
        applicationLabel = "Sample",
        fileSizeBytes = 1024L,
        packageName = "com.example.sample",
        versionName = "1.0",
        versionCode = 1L,
        minSdkVersion = 28,
        targetSdkVersion = 35,
        compileSdkVersion = 35,
        requestedPermissions = permissions,
        components = components,
        dexFiles = emptyList(),
        nativeLibraries = emptyList(),
        archiveEntryCount = 1,
        sha256 = "0".repeat(64)
    )
}
