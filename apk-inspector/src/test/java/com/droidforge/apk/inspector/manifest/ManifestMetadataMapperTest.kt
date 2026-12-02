package com.droidforge.apk.inspector.manifest

import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ProviderInfo
import android.content.pm.ServiceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ManifestMetadataMapperTest {
    @Test
    fun mapsPackageVersionSdkPermissionsAndAllComponentTypes() {
        val application = ApplicationInfo().apply {
            minSdkVersion = 28
            targetSdkVersion = 35
            compileSdkVersion = 35
        }
        val activity = ActivityInfo().apply {
            name = "com.sample.MainActivity"
            exported = true
            enabled = true
            permission = "com.sample.ACCESS"
            processName = "com.sample"
        }
        val service = ServiceInfo().apply {
            name = "com.sample.SyncService"
            exported = false
            enabled = true
            processName = "com.sample:sync"
        }
        val receiver = ActivityInfo().apply {
            name = "com.sample.BootReceiver"
            exported = true
            enabled = false
        }
        val provider = ProviderInfo().apply {
            name = "com.sample.DataProvider"
            exported = false
            readPermission = "com.sample.READ"
            writePermission = "com.sample.WRITE"
        }
        val info = PackageInfo().apply {
            packageName = "com.sample.app"
            versionName = "2.4.1"
            versionCode = 20401
            applicationInfo = application
            requestedPermissions = arrayOf(
                "android.permission.INTERNET",
                "android.permission.CAMERA",
                "android.permission.INTERNET",
                ""
            )
            activities = arrayOf(activity)
            services = arrayOf(service)
            receivers = arrayOf(receiver)
            providers = arrayOf(provider)
        }

        val report = ManifestMetadataMapper.from(info)

        assertEquals("com.sample.app", report.packageName)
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
        val activityResult = report.components.single { it.type.name == "ACTIVITY" }
        assertTrue(activityResult.exported)
        assertEquals("com.sample.ACCESS", activityResult.permission)
        val serviceResult = report.components.single { it.type.name == "SERVICE" }
        assertEquals("com.sample:sync", serviceResult.processName)
        assertEquals(false, serviceResult.exported)
        val receiverResult = report.components.single { it.type.name == "RECEIVER" }
        assertEquals(false, receiverResult.enabled)
        val providerResult = report.components.single { it.type.name == "PROVIDER" }
        assertEquals("com.sample.READ", providerResult.permission)
        assertEquals("com.sample.READ", providerResult.readPermission)
        assertEquals("com.sample.WRITE", providerResult.writePermission)
    }

    @Test
    fun handlesMissingOptionalManifestFieldsWithoutThrowing() {
        val info = PackageInfo().apply {
            packageName = "com.sample.minimal"
            applicationInfo = ApplicationInfo()
            requestedPermissions = null
            activities = null
            services = null
            receivers = null
            providers = null
        }

        val report = ManifestMetadataMapper.from(info)

        assertEquals("com.sample.minimal", report.packageName)
        assertEquals(1, report.minSdkVersion)
        assertEquals(1, report.targetSdkVersion)
        assertTrue(report.requestedPermissions.isEmpty())
        assertTrue(report.components.isEmpty())
        assertNull(report.versionName)
        assertNull(report.compileSdkVersion)
    }

    @Test
    @Config(sdk = [28])
    fun omitsCompileSdkOnAndroidNineRuntime() {
        val info = PackageInfo().apply {
            packageName = "com.sample.api28"
            applicationInfo = ApplicationInfo().apply {
                minSdkVersion = 28
                targetSdkVersion = 28
                compileSdkVersion = 35
            }
        }

        val report = ManifestMetadataMapper.from(info)

        assertEquals(28, report.minSdkVersion)
        assertEquals(28, report.targetSdkVersion)
        assertNull(report.compileSdkVersion)
    }

    @Test
    fun failsWithTypedErrorWhenApplicationInfoIsMissing() {
        val info = PackageInfo().apply { packageName = "com.sample.noapp" }
        try {
            ManifestMetadataMapper.from(info)
            throw AssertionError("Expected ApkInspectionException")
        } catch (error: com.droidforge.apk.inspector.ApkInspectionException) {
            assertEquals(
                com.droidforge.apk.inspector.ApkInspectionError.MANIFEST_PARSE_FAILED,
                error.error
            )
        }
    }
}
