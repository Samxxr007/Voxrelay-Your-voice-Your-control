package com.voxrelay.app.core.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import com.voxrelay.app.core.model.BluetoothDeviceItem
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BluetoothController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    fun isBluetoothSupported(): Boolean = bluetoothAdapter != null

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun hasConnectPermission(): Boolean = BluetoothPermissions.hasConnectPermission(context)

    @SuppressLint("MissingPermission")
    fun getPairedDevices(
        nicknames: Map<String, String> = emptyMap(),
        connectedAddress: String? = null
    ): List<BluetoothDeviceItem> {
        if (!hasConnectPermission()) return emptyList()
        val adapter = bluetoothAdapter ?: return emptyList()
        return try {
            adapter.bondedDevices
                .orEmpty()
                .map { device ->
                    val name = device.name ?: "Unknown Device"
                    BluetoothDeviceItem(
                        name = name,
                        address = device.address,
                        nickname = nicknames[device.address],
                        isPreferred = BluetoothProtocol.isPreferredDeviceName(name),
                        isConnected = device.address == connectedAddress
                    )
                }
                .sortedWith(
                    compareByDescending<BluetoothDeviceItem> { it.isConnected }
                        .thenByDescending { it.isPreferred }
                        .thenBy { it.displayName.lowercase() }
                )
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun findPairedDeviceByAddress(address: String): BluetoothDevice? {
        if (!hasConnectPermission()) return null
        return try {
            bluetoothAdapter?.bondedDevices?.firstOrNull { it.address == address }
        } catch (_: SecurityException) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun cancelDiscovery() {
        if (!hasConnectPermission()) return
        try {
            if (bluetoothAdapter?.isDiscovering == true) {
                bluetoothAdapter?.cancelDiscovery()
            }
        } catch (_: SecurityException) {
            // Ignore if scan permission not granted
        }
    }
}
