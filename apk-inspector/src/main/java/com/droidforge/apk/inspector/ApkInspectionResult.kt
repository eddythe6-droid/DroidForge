package com.droidforge.apk.inspector

import com.droidforge.apk.inspector.model.ApkInspectionReport

/**
 * Stable, UI-safe result contract. UI code can render this sealed result without
 * allowing expected APK/SAF parsing failures to escape the operation callback.
 */
sealed interface ApkInspectionResult {
    data class Success(val report: ApkInspectionReport) : ApkInspectionResult

    data class Failure(
        val error: ApkInspectionError,
        val message: String
    ) : ApkInspectionResult
}

/** Pure helper used by ApkInspector and unit-tested without Android framework emulation. */
internal fun runInspectionSafely(block: () -> ApkInspectionReport): ApkInspectionResult = try {
    ApkInspectionResult.Success(block())
} catch (e: ApkInspectionException) {
    ApkInspectionResult.Failure(e.error, e.message ?: "Не удалось проанализировать APK")
} catch (e: Exception) {
    ApkInspectionResult.Failure(
        ApkInspectionError.IO_FAILURE,
        e.message ?: "Не удалось проанализировать APK"
    )
}
