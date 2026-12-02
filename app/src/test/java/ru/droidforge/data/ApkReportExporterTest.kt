package ru.droidforge.data

import com.droidforge.apk.inspector.model.ApkComponent
import com.droidforge.apk.inspector.model.ApkInspectionReport
import com.droidforge.apk.inspector.model.ApkSigningInfo
import com.droidforge.apk.inspector.model.ComponentType
import com.droidforge.apk.inspector.model.DexFileInfo
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkReportExporterTest {
    @Test
    fun exportsCompleteReportWithStableSchemaAndEscapedText() {
        val report = ApkInspectionReport(
            sourceName = "demo \"quoted\".apk",
            applicationLabel = "Demo",
            fileSizeBytes = 2048,
            packageName = "com.example.demo",
            versionName = null,
            versionCode = 7,
            minSdkVersion = 28,
            targetSdkVersion = 35,
            compileSdkVersion = null,
            requestedPermissions = listOf("android.permission.CAMERA", "android.permission.INTERNET"),
            components = listOf(
                ApkComponent("com.example.Main", ComponentType.ACTIVITY, true, true, null, null)
            ),
            dexFiles = listOf(DexFileInfo("classes.dex", 100, 80)),
            nativeLibraries = listOf("lib/arm64-v8a/libdemo.so"),
            archiveEntryCount = 12,
            sha256 = "a".repeat(64),
            signing = ApkSigningInfo(1, false, "CN=Demo", "CN=Issuer", "1234", "b".repeat(64), "2025-01-01T00:00:00Z", "2027-01-01T00:00:00Z"),
            debuggable = true,
            allowBackup = false,
            usesCleartextTraffic = true
        )

        val json = ApkReportExporter.toJson(report)
        val root = JSONObject(json)

        assertEquals("droidforge-report", root.getString("format"))
        assertEquals(3, root.getInt("schemaVersion"))
        assertEquals(report.sourceName, root.getString("sourceName"))
        assertTrue(root.isNull("versionName"))
        assertTrue(root.isNull("compileSdkVersion"))
        assertEquals(2, root.getJSONArray("requestedPermissions").length())
        assertEquals("ACTIVITY", root.getJSONArray("components").getJSONObject(0).getString("type"))
        assertTrue(root.getJSONArray("components").getJSONObject(0).getBoolean("exported"))
        assertEquals("classes.dex", root.getJSONArray("dexFiles").getJSONObject(0).getString("entryName"))
        assertEquals("lib/arm64-v8a/libdemo.so", root.getJSONArray("nativeLibraries").getString(0))
        assertEquals(report.sha256, root.getString("sha256"))
        assertTrue(root.getBoolean("debuggable"))
        assertFalse(root.getBoolean("allowBackup"))
        assertTrue(root.getBoolean("usesCleartextTraffic"))
        assertEquals("b".repeat(64), root.getJSONObject("signing").getString("certificateSha256"))
        assertTrue(root.has("securityFindings"))
        assertTrue(root.getJSONArray("securityFindings").length() > 0)
    }
}
