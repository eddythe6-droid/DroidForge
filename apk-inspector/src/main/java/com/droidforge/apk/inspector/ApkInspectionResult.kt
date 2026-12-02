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
