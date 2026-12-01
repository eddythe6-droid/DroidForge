package com.droidforge.apk.inspector.manifest

import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ManifestMetadataMapperTest {
    @Test
    fun mapsPackageVersionSdkPermissionsAndComponents() {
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
        val info = PackageInfo().apply {
            packageName = "com.sample.app"
            versionName = "2.4.1"
            versionCode = 20401
            applicationInfo = application
            requestedPermissions = arrayOf("android.permission.INTERNET", "android.permission.CAMERA", "android.permission.INTERNET")
            activities = arrayOf(activity)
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
        assertEquals(1, report.components.size)
        assertEquals("com.sample.MainActivity", report.components.single().name)
        assertTrue(report.components.single().exported)
        assertFalse(report.components.single().permission.isNullOrBlank().not())
    }
}
