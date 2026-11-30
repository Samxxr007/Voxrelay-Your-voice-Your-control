package com.voxrelay.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voxrelay.app.core.bluetooth.BluetoothProtocol
import com.voxrelay.app.core.model.ApplianceState
import com.voxrelay.app.core.model.CommandOutcome
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.core.voice.TextToSpeechManager
import com.voxrelay.app.data.local.ActivityEntity
import com.voxrelay.app.data.repository.ActivityRepository
import com.voxrelay.app.data.repository.AutoOffTimerState
import com.voxrelay.app.data.repository.BluetoothRepository
import com.voxrelay.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val applianceState: ApplianceState = ApplianceState.Unknown,
    val lastAckTimestamp: Long? = null,
    val recentActivity: List<ActivityEntity> = emptyList(),
    val autoOffTimer: AutoOffTimerState = AutoOffTimerState(),
    val isDemoMode: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val bluetoothRepository: BluetoothRepository,
    private val activityRepository: ActivityRepository,
    private val settingsRepository: SettingsRepository,
    private val ttsManager: TextToSpeechManager
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        bluetoothRepository.connectionState,
        bluetoothRepository.applianceState,
        bluetoothRepository.lastAckTimestamp,
        activityRepository.observeRecent(3),
        bluetoothRepository.autoOffTimer,
        settingsRepository.settings,
        _statusMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        HomeUiState(
            connectionState = values[0] as ConnectionState,
            applianceState = values[1] as ApplianceState,
            lastAckTimestamp = values[2] as Long?,
            recentActivity = values[3] as List<ActivityEntity>,
            autoOffTimer = values[4] as AutoOffTimerState,
            isDemoMode = (values[5] as com.voxrelay.app.data.preferences.AppSettings).demoModeEnabled,
            statusMessage = values[6] as String?
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    init {
        viewModelScope.launch {
            bluetoothRepository.tryAutoConnectLastDevice()
        }
    }

    fun toggleAppliance(targetOn: Boolean) {
        val cmd = if (targetOn) BluetoothProtocol.CMD_ON else BluetoothProtocol.CMD_OFF
        executeManualCommand(cmd)
    }

    fun refreshStatus() {
        executeManualCommand(BluetoothProtocol.CMD_STATUS)
    }

    fun testBuzzer() {
        executeManualCommand(BluetoothProtocol.CMD_BUZZER)
    }

    fun startAutoOffTimer(minutes: Int) {
        bluetoothRepository.startAutoOffTimer(minutes)
    }

    fun cancelAutoOffTimer() {
        bluetoothRepository.cancelAutoOffTimer()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun executeManualCommand(command: String) {
        viewModelScope.launch {
            val result = bluetoothRepository.sendCommand(
                command = command,
                source = "MANUAL"
            )
            val settings = settingsRepository.settings.first()
            val message = when (result.outcome) {
                CommandOutcome.ACKNOWLEDGED -> when (command) {
                    BluetoothProtocol.CMD_ON -> "On command acknowledged."
                    BluetoothProtocol.CMD_OFF -> "Off command acknowledged."
                    BluetoothProtocol.CMD_BUZZER -> "Buzzer test acknowledged."
                    BluetoothProtocol.CMD_STATUS -> "Status synchronized."
                    else -> "Command acknowledged."
                }
                CommandOutcome.TIMEOUT -> "Controller did not respond."
                CommandOutcome.DISCONNECTED -> "Bluetooth is disconnected."
                CommandOutcome.FAILED -> result.response ?: "Command failed."
            }
            if (result.outcome != CommandOutcome.ACKNOWLEDGED || command == BluetoothProtocol.CMD_BUZZER) {
                _statusMessage.value = message
            }
            if (settings.spokenConfirmations &&
                (result.outcome != CommandOutcome.ACKNOWLEDGED || command == BluetoothProtocol.CMD_BUZZER)
            ) {
                ttsManager.speak(message, settings.speechRate)
            }
        }
    }
}
