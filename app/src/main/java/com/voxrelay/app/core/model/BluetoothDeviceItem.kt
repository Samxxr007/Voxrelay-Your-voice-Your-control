package com.voxrelay.app.core.model

data class BluetoothDeviceItem(
    val name: String,
    val address: String,
    val nickname: String? = null,
    val isPreferred: Boolean = false,
    val isConnected: Boolean = false
) {
    val displayName: String
        get() = nickname?.takeIf { it.isNotBlank() } ?: name
}
