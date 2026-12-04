package com.droidforge.security.core

/** Builds stable, de-duplicated reports without hiding analyzer failures or changing evidence. */
object SecurityReportBuilder {
    fun build(
        targetName: String,
        analyzerIds: List<String>,
        findings: List<SecurityFinding>
    ): SecurityReport {
        require(targetName.isNotBlank())
        require(analyzerIds.isNotEmpty()) { "At least one analyzer must be recorded" }
        require(analyzerIds.all { it.isNotBlank() })
        require(analyzerIds.distinct().size == analyzerIds.size) { "Duplicate analyzer id" }

        val registered = analyzerIds.toSet()
        require(findings.all { it.analyzerId in registered }) {
            "Finding references an analyzer that did not run"
        }

        val ordered = findings
            .distinctBy { it.analyzerId to it.id }
            .sortedWith(
                compareBy<SecurityFinding> { it.severity.ordinal }
                    .thenBy { it.category.ordinal }
                    .thenBy { it.title.lowercase() }
                    .thenBy { it.id }
            )
        return SecurityReport(targetName, ordered, analyzerIds.toList())
    }
}
