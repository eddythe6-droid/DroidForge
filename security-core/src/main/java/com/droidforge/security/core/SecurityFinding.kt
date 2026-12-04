package com.droidforge.security.core

/** Severity is ordered from most to least urgent for stable report sorting. */
enum class FindingSeverity { CRITICAL, HIGH, MEDIUM, LOW, INFO }

enum class FindingCategory {
    MANIFEST, PERMISSIONS, EXPORTED_COMPONENT, NETWORK, SECRETS,
    BILLING, ADVERTISING, DEX, STORAGE, RUNTIME, OTHER
}

enum class FindingConfidence { CONFIRMED, HIGH, MEDIUM, LOW }

data class SecurityEvidence(
    val source: String,
    val value: String,
    val location: String? = null
) {
    init {
        require(source.isNotBlank()) { "Evidence source must not be blank" }
        require(value.isNotBlank()) { "Evidence value must not be blank" }
    }
}

/**
 * Normalized finding shared by every DroidForge analyzer.
 * Evidence must describe an observed artifact; heuristic conclusions belong in description.
 */
data class SecurityFinding(
    val id: String,
    val category: FindingCategory,
    val severity: FindingSeverity,
    val confidence: FindingConfidence,
    val title: String,
    val description: String,
    val evidence: List<SecurityEvidence>,
    val recommendation: String,
    val analyzerId: String
) {
    init {
        require(id.isNotBlank()) { "Finding id must not be blank" }
        require(title.isNotBlank()) { "Finding title must not be blank" }
        require(description.isNotBlank()) { "Finding description must not be blank" }
        require(recommendation.isNotBlank()) { "Recommendation must not be blank" }
        require(analyzerId.isNotBlank()) { "Analyzer id must not be blank" }
        require(evidence.isNotEmpty()) { "At least one evidence item is required" }
    }
}
