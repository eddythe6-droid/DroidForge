package com.droidforge.apk.inspector

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ApkInspectorUiContractTest {
    @Test
    fun inspectSafelyReturnsTypedFailureForUnavailableSafUri() {
        val inspector = ApkInspector(RuntimeEnvironment.getApplication())
        val result = inspector.inspectSafely(
            Uri.parse("content://com.droidforge.test.missing/not-an-apk")
        )

        assertTrue(result is ApkInspectionResult.Failure)
        assertEquals(
            ApkInspectionError.SOURCE_UNAVAILABLE,
            (result as ApkInspectionResult.Failure).error
        )
    }

    @Test
    fun inspectionFailureMessageIsSafeForUiRendering() {
        val inspector = ApkInspector(RuntimeEnvironment.getApplication())
        val result = inspector.inspectSafely(
            Uri.parse("content://com.droidforge.test.missing/not-an-apk")
        ) as ApkInspectionResult.Failure

        assertTrue(result.message.isNotBlank())
    }
}
