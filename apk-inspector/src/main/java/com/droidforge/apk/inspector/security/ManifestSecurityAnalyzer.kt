package com.droidforge.apk.inspector.security

import com.droidforge.apk.inspector.model.ApkInspectionReport
import com.droidforge.security.core.FindingCategory
import com.droidforge.security.core.FindingConfidence
import com.droidforge.security.core.FindingSeverity as CoreSeverity
import com.droidforge.security.core.SecurityAnalyzer
import com.droidforge.security.core.SecurityEvidence
import com.droidforge.security.core.SecurityFinding as CoreFinding
import com.droidforge.security.core.SecurityReport
import com.droidforge.security.core.SecurityReportBuilder

/**
 * Adapter that exposes the existing manifest checks through the shared Security Core contract.
 * The legacy API remains intact while callers migrate to normalized findings.
 */
object ManifestSecurityAnalyzer : SecurityAnalyzer<ApkInspectionReport> {
    override val id: String = "manifest-static"
    override val displayName: String = "Анализ Android Manifest"
    override val supportedCategories: Set<FindingCategory> = setOf(
        FindingCategory.MANIFEST,
        FindingCategory.PERMISSIONS,
        FindingCategory.EXPORTED_COMPONENT,
        FindingCategory.NETWORK,
        FindingCategory.STORAGE
    )

    override fun analyze(target: ApkInspectionReport): List<CoreFinding> =
        ApkSecurityAnalyzer.analyze(target).map(::normalize)

    fun buildReport(target: ApkInspectionReport): SecurityReport =
        SecurityReportBuilder.build(
            targetName = target.packageName,
            analyzerIds = listOf(id),
            findings = analyze(target)
        )

    private fun normalize(finding: SecurityFinding): CoreFinding {
        val category = when {
            finding.id.startsWith("permission:") -> FindingCategory.PERMISSIONS
            finding.id.startsWith("exported:") || finding.id.startsWith("provider:") ->
                FindingCategory.EXPORTED_COMPONENT
            finding.id == "application:cleartext" -> FindingCategory.NETWORK
            finding.id == "application:backup" -> FindingCategory.STORAGE
            finding.id == "no-findings" || finding.id == "target-sdk" ||
                finding.id == "application:debuggable" -> FindingCategory.MANIFEST
            else -> FindingCategory.OTHER
        }
        val severity = when (finding.severity) {
            FindingSeverity.HIGH -> CoreSeverity.HIGH
            FindingSeverity.MEDIUM -> CoreSeverity.MEDIUM
            FindingSeverity.LOW -> CoreSeverity.LOW
            FindingSeverity.INFO -> CoreSeverity.INFO
        }
        return CoreFinding(
            id = finding.id,
            category = category,
            severity = severity,
            confidence = if (finding.severity == FindingSeverity.INFO) {
                FindingConfidence.HIGH
            } else {
                FindingConfidence.MEDIUM
            },
            title = finding.title,
            description = finding.description,
            evidence = listOf(
                SecurityEvidence(
                    source = "AndroidManifest.xml",
                    value = finding.evidence
                )
            ),
            recommendation = finding.recommendation,
            analyzerId = id
        )
    }
}
