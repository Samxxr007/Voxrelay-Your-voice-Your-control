package com.voxrelay.app.core.model

sealed class ApplianceState {
    data object Unknown : ApplianceState()
    data class On(val isStale: Boolean = false, val lastAckTimestamp: Long? = null) : ApplianceState()
    data class Off(val isStale: Boolean = false, val lastAckTimestamp: Long? = null) : ApplianceState()
    data class CommandPending(
        val command: String,
        val previousState: ApplianceState
    ) : ApplianceState()
    data class CommandFailed(
        val reason: String,
        val previousState: ApplianceState
    ) : ApplianceState()
}
