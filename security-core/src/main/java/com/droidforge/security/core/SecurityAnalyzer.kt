package com.droidforge.security.core

/** Marker contract for a single deterministic analysis pass over a caller-provided target. */
interface SecurityAnalyzer<T : Any> {
    val id: String
    val displayName: String
    val supportedCategories: Set<FindingCategory>

    fun analyze(target: T): List<SecurityFinding>
}
