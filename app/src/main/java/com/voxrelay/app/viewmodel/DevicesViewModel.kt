package com.voxrelay.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voxrelay.app.core.model.BluetoothDeviceItem
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.data.repository.BluetoothRepository
import com.voxrelay.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DevicesUiState(
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val pairedDevices: List<BluetoothDeviceItem> = emptyList(),
    val isBluetoothSupported: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
    val lastConnectedTimestamp: Long? = null,
    val lastAckTimestamp: Long? = null,
    val isDemoMode: Boolean = false
)

@HiltViewModel
class DevicesViewModel @Inject constructor(
    private val bluetoothRepository: BluetoothRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _pairedDevices = MutableStateFlow<List<BluetoothDeviceItem>>(emptyList())
    private val _btFlags = MutableStateFlow(Triple(true, false, false))

    val uiState: StateFlow<DevicesUiState> = combine(
        bluetoothRepository.connectionState,
        _pairedDevices,
        _btFlags,
        bluetoothRepository.lastConnectedTimestamp,
        bluetoothRepository.lastAckTimestamp,
        settingsRepository.settings
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val flags = values[2] as Triple<Boolean, Boolean, Boolean>
        DevicesUiState(
            connectionState = values[0] as ConnectionState,
            pairedDevices = values[1] as List<BluetoothDeviceItem>,
            isBluetoothSupported = flags.first,
            isBluetoothEnabled = flags.second,
            hasPermissions = flags.third,
            lastConnectedTimestamp = values[3] as Long?,
            lastAckTimestamp = values[4] as Long?,
            isDemoMode = (values[5] as com.voxrelay.app.data.preferences.AppSettings).demoModeEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DevicesUiState()
    )

    init {
        refreshDevices()
        viewModelScope.launch {
            bluetoothRepository.connectionState.collect {
                refreshDevices()
            }
        }
    }

    fun refreshDevices() {
        viewModelScope.launch {
            _btFlags.value = Triple(
                bluetoothRepository.isBluetoothSupported(),
                bluetoothRepository.isBluetoothEnabled(),
                bluetoothRepository.hasBluetoothPermissions()
            )
            _pairedDevices.value = bluetoothRepository.getPairedDevices()
        }
    }

    fun connect(address: String) {
        viewModelScope.launch {
            bluetoothRepository.connectToDevice(address)
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            bluetoothRepository.disconnect()
        }
    }

    fun renameDevice(address: String, nickname: String) {
        viewModelScope.launch {
            settingsRepository.setDeviceNickname(address, nickname)
            refreshDevices()
        }
    }

    fun completeFirstLaunchSetup() {
        viewModelScope.launch {
            settingsRepository.setFirstLaunchCompleted(true)
        }
    }
}
