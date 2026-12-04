package com.droidforge.security.core

data class SecurityReport(
    val targetName: String,
    val findings: List<SecurityFinding>,
    val analyzerIds: List<String>
) {
    init {
        require(targetName.isNotBlank()) { "Target name must not be blank" }
        require(analyzerIds.distinct().size == analyzerIds.size) { "Analyzer ids must be unique" }
        require(findings.all { it.analyzerId in analyzerIds }) {
            "Every finding must reference an analyzer included in this report"
        }
    }

    val countsBySeverity: Map<FindingSeverity, Int>
        get() = FindingSeverity.values().associateWith { severity ->
            findings.count { it.severity == severity }
        }

    val hasActionableFindings: Boolean
        get() = findings.any { it.severity != FindingSeverity.INFO }
}
