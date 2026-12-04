package com.droidforge.security.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityReportBuilderTest {
    @Test fun sortsFindingsBySeverityAndRemovesDuplicateIdsFromSameAnalyzer() {
        val report = SecurityReportBuilder.build(
            targetName = "sample.apk",
            analyzerIds = listOf("manifest", "dex"),
            findings = listOf(
                finding("info", FindingSeverity.INFO, "manifest"),
                finding("medium", FindingSeverity.MEDIUM, "manifest"),
                finding("high", FindingSeverity.HIGH, "dex"),
                finding("high", FindingSeverity.LOW, "dex")
            )
        )

        assertEquals(listOf("high", "medium", "info"), report.findings.map { it.id })
        assertEquals(1, report.countsBySeverity[FindingSeverity.HIGH])
        assertTrue(report.hasActionableFindings)
    }

    @Test fun allowsSameFindingIdFromDifferentAnalyzers() {
        val report = SecurityReportBuilder.build(
            "sample.apk",
            listOf("manifest", "dex"),
            listOf(finding("same", FindingSeverity.LOW, "manifest"), finding("same", FindingSeverity.LOW, "dex"))
        )
        assertEquals(2, report.findings.size)
    }

    @Test fun infoOnlyReportIsNotActionable() {
        val report = SecurityReportBuilder.build(
            "clean.apk",
            listOf("manifest"),
            listOf(finding("info", FindingSeverity.INFO, "manifest"))
        )
        assertFalse(report.hasActionableFindings)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsFindingsFromUnregisteredAnalyzers() {
        SecurityReportBuilder.build("sample.apk", listOf("manifest"), listOf(finding("x", FindingSeverity.HIGH, "dex")))
    }

    private fun finding(id: String, severity: FindingSeverity, analyzerId: String) = SecurityFinding(
        id = id,
        category = FindingCategory.MANIFEST,
        severity = severity,
        confidence = FindingConfidence.HIGH,
        title = id,
        description = "Test finding",
        evidence = listOf(SecurityEvidence("test", "observed")),
        recommendation = "Review the finding",
        analyzerId = analyzerId
    )
}
