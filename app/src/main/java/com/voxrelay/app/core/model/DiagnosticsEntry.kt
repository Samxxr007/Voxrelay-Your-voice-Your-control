package com.voxrelay.app.core.model

data class DiagnosticsEntry(
    val id: Long = System.nanoTime(),
    val timestamp: Long = System.currentTimeMillis(),
    val direction: Direction,
    val message: String,
    val latencyMs: Long? = null
) {
    enum class Direction {
        OUTGOING,
        INCOMING,
        INFO,
        ERROR
    }
}
