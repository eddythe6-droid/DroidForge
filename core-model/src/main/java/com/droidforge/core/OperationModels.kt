package com.droidforge.core

/**
 * Stable identifier shared by operation state and diagnostic events.
 * Keep this module free of Android UI and tooling implementation dependencies.
 */
@JvmInline
value class OperationId(val value: String)

enum class OperationStage {
    QUEUED, VALIDATING, INSPECTING, COMPLETED, FAILED, CANCELLED
}

data class OperationProgress(
    val stage: OperationStage,
    val completedUnits: Long? = null,
    val totalUnits: Long? = null,
    val message: String
) {
    init {
        require(completedUnits == null || completedUnits >= 0)
        require(totalUnits == null || totalUnits >= 0)
        require(completedUnits == null || totalUnits == null || completedUnits <= totalUnits)
    }
}

enum class LogLevel { DEBUG, INFO, WARN, ERROR }

data class LogEvent(
    val id: String,
    val timestampEpochMillis: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val operationId: OperationId? = null,
    val details: Map<String, String> = emptyMap(),
    val throwableSummary: String? = null
)
