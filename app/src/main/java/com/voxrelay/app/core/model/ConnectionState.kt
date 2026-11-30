package com.voxrelay.app.core.model

sealed class ConnectionState {
    data object Disconnected : ConnectionState()
    data class Connecting(val deviceName: String, val deviceAddress: String) : ConnectionState()
    data class Connected(val deviceName: String, val deviceAddress: String) : ConnectionState()
    data class Reconnecting(
        val deviceName: String,
        val deviceAddress: String,
        val attempt: Int,
        val maxAttempts: Int
    ) : ConnectionState()
    data class Failed(val reason: String) : ConnectionState()
}
