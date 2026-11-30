package com.voxrelay.app.core.model

data class CommandResult(
    val command: String,
    val response: String?,
    val outcome: CommandOutcome,
    val latencyMs: Long,
    val timestamp: Long = System.currentTimeMillis()
)

enum class CommandOutcome {
    ACKNOWLEDGED,
    FAILED,
    TIMEOUT,
    DISCONNECTED
}
