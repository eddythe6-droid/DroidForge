package com.droidforge.apk.inspector.manifest

import com.droidforge.apk.inspector.ApkInspectionError
import com.droidforge.apk.inspector.ApkInspectionException
import com.droidforge.apk.inspector.model.ComponentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManifestMetadataMapperTest {
    @Test
    fun mapsPackageVersionSdkPermissionsAndAllComponentTypes() {
        val parsed = ParsedManifestMetadata(
            packageName = "com.sample.app",
            applicationLabel = "Sample application",
            versionName = "2.4.1",
            versionCode = 20401L,
            minSdkVersion = 28,
            targetSdkVersion = 35,
            compileSdkVersion = 35,
            requestedPermissions = listOf(
                "android.permission.INTERNET",
                "android.permission.CAMERA",
                "android.permission.INTERNET",
                "",
                null
            ),
            components = listOf(
                ParsedComponentMetadata(
                    name = "com.sample.MainActivity",
                    type = ComponentType.ACTIVITY,
                    exported = true,
                    enabled = true,
                    permission = "com.sample.ACCESS",
                    processName = "com.sample"
                ),
                ParsedComponentMetadata(
                    name = "com.sample.SyncService",
                    type = ComponentType.SERVICE,
                    exported = false,
                    enabled = true,
                    permission = null,
                    processName = "com.sample:sync"
                ),
                ParsedComponentMetadata(
                    name = "com.sample.BootReceiver",
                    type = ComponentType.RECEIVER,
                    exported = true,
                    enabled = false,
                    permission = null,
                    processName = "com.sample"
                ),
                ParsedComponentMetadata(
                    name = "com.sample.DataProvider",
                    type = ComponentType.PROVIDER,
                    exported = false,
                    enabled = true,
                    permission = "com.sample.READ",
                    processName = "com.sample",
                    readPermission = "com.sample.READ",
                    writePermission = "com.sample.WRITE"
                )
            )
        )

        val report = ManifestMetadataMapper.from(parsed)

        assertEquals("com.sample.app", report.packageName)
        assertEquals("Sample application", report.applicationLabel)
        assertEquals("2.4.1", report.versionName)
        assertEquals(20401L, report.versionCode)
        assertEquals(28, report.minSdkVersion)
        assertEquals(35, report.targetSdkVersion)
        assertEquals(35, report.compileSdkVersion)
        assertEquals(
            listOf("android.permission.CAMERA", "android.permission.INTERNET"),
            report.requestedPermissions
        )
        assertEquals(4, report.components.size)
        assertEquals(
            listOf("com.sample.MainActivity", "com.sample.SyncService", "com.sample.BootReceiver", "com.sample.DataProvider"),
            report.components.map { it.name }
        )
        val activity = report.components.single { it.type == ComponentType.ACTIVITY }
        assertTrue(activity.exported)
        assertEquals("com.sample.ACCESS", activity.permission)
        val service = report.components.single { it.type == ComponentType.SERVICE }
        assertEquals("com.sample:sync", service.processName)
        assertEquals(false, service.exported)
        val receiver = report.components.single { it.type == ComponentType.RECEIVER }
        assertEquals(false, receiver.enabled)
        val provider = report.components.single { it.type == ComponentType.PROVIDER }
        assertEquals("com.sample.READ", provider.permission)
        assertEquals("com.sample.READ", provider.readPermission)
        assertEquals("com.sample.WRITE", provider.writePermission)
    }

    @Test
    fun handlesMissingOptionalManifestFieldsWithoutThrowing() {
        val parsed = ParsedManifestMetadata(
            packageName = "com.sample.minimal",
            versionName = null,
            versionCode = 0L,
            minSdkVersion = 0,
            targetSdkVersion = 0,
            compileSdkVersion = null,
            requestedPermissions = emptyList(),
            components = emptyList()
        )

        val report = ManifestMetadataMapper.from(parsed)

        assertEquals("com.sample.minimal", report.packageName)
        assertEquals("com.sample.minimal", report.applicationLabel)
        assertEquals(1, report.minSdkVersion)
        assertEquals(1, report.targetSdkVersion)
        assertTrue(report.requestedPermissions.isEmpty())
        assertTrue(report.components.isEmpty())
        assertNull(report.versionName)
        assertNull(report.compileSdkVersion)
    }

    @Test
    fun omitsCompileSdkOnAndroidNineRuntime() {
        assertNull(compileSdkVersionForRuntime(runtimeApi = 28, compileSdkVersion = 35))
        assertEquals(35, compileSdkVersionForRuntime(runtimeApi = 35, compileSdkVersion = 35))
        assertNull(compileSdkVersionForRuntime(runtimeApi = 35, compileSdkVersion = 0))
    }

    @Test
    fun failsWithTypedErrorWhenPackageNameIsMissing() {
        val parsed = ParsedManifestMetadata(
            packageName = null,
            versionName = null,
            versionCode = 0L,
            minSdkVersion = 0,
            targetSdkVersion = 0,
            compileSdkVersion = null,
            requestedPermissions = emptyList(),
            components = emptyList()
        )
        try {
            ManifestMetadataMapper.from(parsed)
            throw AssertionError("Expected ApkInspectionException")
        } catch (error: ApkInspectionException) {
            assertEquals(ApkInspectionError.MANIFEST_PARSE_FAILED, error.error)
        }
    }
}
