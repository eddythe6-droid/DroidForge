package com.droidforge.apk.inspector

import com.droidforge.apk.inspector.model.ApkInspectionReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkInspectorUiContractTest {
    @Test
    fun successPassesCompleteReportToUiWithoutCopyingOrLoss() {
        val report = ApkInspectionReport(
            sourceName = "sample.apk",
            fileSizeBytes = 1024,
            packageName = "com.sample.app",
            versionName = "1.2.3",
            versionCode = 123L,
            minSdkVersion = 28,
            targetSdkVersion = 35,
            compileSdkVersion = 35,
            requestedPermissions = listOf("android.permission.INTERNET"),
            components = emptyList(),
            dexFiles = emptyList(),
            archiveEntryCount = 4
        )

        val result = runInspectionSafely { report }

        assertTrue(result is ApkInspectionResult.Success)
        val success = result as ApkInspectionResult.Success
        assertSame(report, success.report)
        assertEquals("com.sample.app", success.report.packageName)
        assertEquals(35, success.report.targetSdkVersion)
    }

    @Test
    fun typedInspectionErrorsBecomeUiSafeFailures() {
        val result = runInspectionSafely {
            throw ApkInspectionException(
                ApkInspectionError.MANIFEST_PARSE_FAILED,
                "Manifest не читается"
            )
        }

        assertTrue(result is ApkInspectionResult.Failure)
        val failure = result as ApkInspectionResult.Failure
        assertEquals(ApkInspectionError.MANIFEST_PARSE_FAILED, failure.error)
        assertEquals("Manifest не читается", failure.message)
    }

    @Test
    fun unexpectedIoErrorsDoNotEscapeToUi() {
        val result = runInspectionSafely {
            throw java.io.IOException("storage unavailable")
        }

        assertTrue(result is ApkInspectionResult.Failure)
        assertEquals(ApkInspectionError.IO_FAILURE, (result as ApkInspectionResult.Failure).error)
        assertTrue(result.message.isNotBlank())
    }
}
