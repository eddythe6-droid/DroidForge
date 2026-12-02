package ru.droidforge.data

import com.droidforge.apk.inspector.model.ApkInspectionReport
import com.droidforge.apk.inspector.security.ApkSecurityAnalyzer
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stable, versioned JSON representation intended for sharing and external tooling.
 * Keep every field sourced from the inspector report; do not infer missing metadata.
 */
object ApkReportExporter {
    fun toJson(report: ApkInspectionReport): String {
        val root = JSONObject()
            .put("format", "droidforge-report")
            .put("schemaVersion", 3)
            .put("sourceName", report.sourceName)
            .put("applicationLabel", report.applicationLabel)
            .put("packageName", report.packageName)
            .put("versionName", report.versionName ?: JSONObject.NULL)
            .put("versionCode", report.versionCode)
            .put("minSdkVersion", report.minSdkVersion)
            .put("targetSdkVersion", report.targetSdkVersion)
            .put("compileSdkVersion", report.compileSdkVersion ?: JSONObject.NULL)
            .put("fileSizeBytes", report.fileSizeBytes)
            .put("archiveEntryCount", report.archiveEntryCount)
            .put("sha256", report.sha256)
            .put("requestedPermissions", JSONArray(report.requestedPermissions))
            .put("components", JSONArray().apply {
                report.components.forEach { component ->
                    put(JSONObject()
                        .put("name", component.name)
                        .put("type", component.type.name)
                        .put("exported", component.exported)
                        .put("enabled", component.enabled)
                        .put("permission", component.permission ?: JSONObject.NULL)
                        .put("processName", component.processName ?: JSONObject.NULL)
                        .put("readPermission", component.readPermission ?: JSONObject.NULL)
                        .put("writePermission", component.writePermission ?: JSONObject.NULL))
                }
            })
            .put("dexFiles", JSONArray().apply {
                report.dexFiles.forEach { dex ->
                    put(JSONObject()
                        .put("entryName", dex.entryName)
                        .put("uncompressedSizeBytes", dex.uncompressedSizeBytes)
                        .put("compressedSizeBytes", dex.compressedSizeBytes))
                }
            })
            .put("nativeLibraries", JSONArray(report.nativeLibraries))
            .put("debuggable", report.debuggable)
            .put("allowBackup", report.allowBackup ?: JSONObject.NULL)
            .put("usesCleartextTraffic", report.usesCleartextTraffic ?: JSONObject.NULL)
            .put("signing", report.signing?.let { s -> JSONObject()
                .put("signerCount", s.signerCount)
                .put("multipleSigners", s.multipleSigners)
                .put("certificateSubject", s.certificateSubject ?: JSONObject.NULL)
                .put("certificateIssuer", s.certificateIssuer ?: JSONObject.NULL)
                .put("certificateSerialNumber", s.certificateSerialNumber ?: JSONObject.NULL)
                .put("certificateSha256", s.certificateSha256 ?: JSONObject.NULL)
                .put("certificateNotBefore", s.certificateNotBefore ?: JSONObject.NULL)
                .put("certificateNotAfter", s.certificateNotAfter ?: JSONObject.NULL)
            } ?: JSONObject.NULL)
            .put("securityFindings", JSONArray().apply {
                ApkSecurityAnalyzer.analyze(report).forEach { finding ->
                    put(JSONObject()
                        .put("id", finding.id)
                        .put("severity", finding.severity.name)
                        .put("title", finding.title)
                        .put("description", finding.description)
                        .put("evidence", finding.evidence)
                        .put("recommendation", finding.recommendation))
                }
            })
        return root.toString(2) + "\n"
    }
}
