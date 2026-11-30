package com.voxrelay.app.data.repository

import com.voxrelay.app.core.bluetooth.BluetoothConnectionManager
import com.voxrelay.app.core.bluetooth.BluetoothController
import com.voxrelay.app.core.bluetooth.BluetoothProtocol
import com.voxrelay.app.core.model.ApplianceState
import com.voxrelay.app.core.model.BluetoothDeviceItem
import com.voxrelay.app.core.model.CommandOutcome
import com.voxrelay.app.core.model.CommandResult
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.core.model.DiagnosticsEntry
import com.voxrelay.app.data.preferences.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class AutoOffTimerState(
    val isActive: Boolean = false,
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0
)

@Singleton
class BluetoothRepository @Inject constructor(
    private val bluetoothController: BluetoothController,
    private val connectionManager: BluetoothConnectionManager,
    private val activityRepository: ActivityRepository,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _demoConnectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    private val _demoApplianceState = MutableStateFlow<ApplianceState>(ApplianceState.Unknown)
    private val _demoDiagnostics = MutableStateFlow<List<DiagnosticsEntry>>(emptyList())
    private val _demoFailedCount = MutableStateFlow(0)
    private val _demoLastError = MutableStateFlow<String?>(null)
    private val _demoLastAck = MutableStateFlow<Long?>(null)
    private val _demoLastConnected = MutableStateFlow<Long?>(null)
    private val _demoLastLatency = MutableStateFlow<Long?>(null)

    private val _autoOffTimer = MutableStateFlow(AutoOffTimerState())
    val autoOffTimer: StateFlow<AutoOffTimerState> = _autoOffTimer.asStateFlow()
    private var timerJob: Job? = null
    private var demoConnectJob: Job? = null

    private val demoDevice = BluetoothDeviceItem(
        name = "SmartHome360 (Demo)",
        address = "00:00:00:DE:M0:01",
        isPreferred = true,
        isConnected = false
    )

    val connectionState: StateFlow<ConnectionState> = combine(
        settingsRepository.settings,
        connectionManager.connectionState,
        _demoConnectionState
    ) { settings, realState, demoState ->
        if (settings.demoModeEnabled) demoState else realState
    }.stateIn(scope, SharingStarted.Eagerly, ConnectionState.Disconnected)

    val applianceState: StateFlow<ApplianceState> = combine(
        settingsRepository.settings,
        connectionManager.applianceState,
        _demoApplianceState
    ) { settings, realState, demoState ->
        if (settings.demoModeEnabled) demoState else realState
    }.stateIn(scope, SharingStarted.Eagerly, ApplianceState.Unknown)

    val diagnosticsLog: StateFlow<List<DiagnosticsEntry>> = combine(
        settingsRepository.settings,
        connectionManager.diagnosticsLog,
        _demoDiagnostics
    ) { settings, realLog, demoLog ->
        if (settings.demoModeEnabled) demoLog else realLog
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val failedCommandCount: StateFlow<Int> = combine(
        settingsRepository.settings,
        connectionManager.failedCommandCount,
        _demoFailedCount
    ) { settings, real, demo -> if (settings.demoModeEnabled) demo else real }
        .stateIn(scope, SharingStarted.Eagerly, 0)

    val lastError: StateFlow<String?> = combine(
        settingsRepository.settings,
        connectionManager.lastError,
        _demoLastError
    ) { settings, real, demo -> if (settings.demoModeEnabled) demo else real }
        .stateIn(scope, SharingStarted.Eagerly, null)

    val lastAckTimestamp: StateFlow<Long?> = combine(
        settingsRepository.settings,
        connectionManager.lastAckTimestamp,
        _demoLastAck
    ) { settings, real, demo -> if (settings.demoModeEnabled) demo else real }
        .stateIn(scope, SharingStarted.Eagerly, null)

    val lastConnectedTimestamp: StateFlow<Long?> = combine(
        settingsRepository.settings,
        connectionManager.lastConnectedTimestamp,
        _demoLastConnected
    ) { settings, real, demo -> if (settings.demoModeEnabled) demo else real }
        .stateIn(scope, SharingStarted.Eagerly, null)

    val lastLatencyMs: StateFlow<Long?> = combine(
        settingsRepository.settings,
        connectionManager.lastLatencyMs,
        _demoLastLatency
    ) { settings, real, demo -> if (settings.demoModeEnabled) demo else real }
        .stateIn(scope, SharingStarted.Eagerly, null)

    init {
        scope.launch {
            var previous: Boolean? = null
            settingsRepository.settings.collect { settings ->
                if (previous != settings.demoModeEnabled) {
                    cancelAutoOffTimer()
                    demoConnectJob?.cancel()
                    _demoConnectionState.value = ConnectionState.Disconnected
                    _demoApplianceState.value = ApplianceState.Unknown
                    if (settings.demoModeEnabled) connectionManager.disconnect()
                    previous = settings.demoModeEnabled
                }
            }
        }
        // Cancel auto-off timer if connection is lost
        scope.launch {
            connectionState.collect { state ->
                if (state !is ConnectionState.Connected && _autoOffTimer.value.isActive) {
                    cancelAutoOffTimer()
                }
            }
        }
    }

    fun isBluetoothSupported(): Boolean = bluetoothController.isBluetoothSupported()
    fun isBluetoothEnabled(): Boolean = bluetoothController.isBluetoothEnabled()
    fun hasBluetoothPermissions(): Boolean = bluetoothController.hasConnectPermission()

    suspend fun getPairedDevices(): List<BluetoothDeviceItem> {
        val settings = settingsRepository.settings.first()
        val connectedAddr = (connectionState.value as? ConnectionState.Connected)?.deviceAddress
        if (settings.demoModeEnabled) {
            return listOf(
                demoDevice.copy(
                    nickname = settings.deviceNicknames[demoDevice.address],
                    isConnected = connectedAddr == demoDevice.address
                )
            )
        }
        return bluetoothController.getPairedDevices(
            nicknames = settings.deviceNicknames,
            connectedAddress = connectedAddr
        )
    }

    suspend fun connectToDevice(address: String) {
        val settings = settingsRepository.settings.first()
        if (settings.demoModeEnabled) {
            connectDemo()
            return
        }
        val device = bluetoothController.findPairedDeviceByAddress(address)
        if (device == null) {
            addDemoOrRealError("Paired device $address not found.")
            return
        }
        if (settings.rememberLastController) {
            settingsRepository.setLastConnectedAddress(address)
        }
        connectionManager.connect(
            device = device,
            connectionTimeoutMs = settings.connectionTimeoutSec * 1000L,
            autoReconnect = settings.autoReconnect
        )
    }

    suspend fun tryAutoConnectLastDevice() {
        val settings = settingsRepository.settings.first()
        if (settings.demoModeEnabled || !settings.rememberLastController || !settings.autoReconnect) return
        val lastAddr = settings.lastConnectedAddress ?: return
        if (connectionState.value is ConnectionState.Connected ||
            connectionState.value is ConnectionState.Connecting
        ) return
        val device = bluetoothController.findPairedDeviceByAddress(lastAddr) ?: return
        connectionManager.connect(
            device = device,
            connectionTimeoutMs = settings.connectionTimeoutSec * 1000L,
            autoReconnect = settings.autoReconnect
        )
    }

    suspend fun disconnect() {
        val settings = settingsRepository.settings.first()
        cancelAutoOffTimer()
        if (settings.demoModeEnabled) {
            demoConnectJob?.cancel()
            _demoConnectionState.value = ConnectionState.Disconnected
            _demoApplianceState.value = when (val cur = _demoApplianceState.value) {
                is ApplianceState.On -> cur.copy(isStale = true)
                is ApplianceState.Off -> cur.copy(isStale = true)
                else -> ApplianceState.Unknown
            }
            addDemoLog(DiagnosticsEntry.Direction.INFO, "[DEMO] Disconnected.")
            return
        }
        connectionManager.disconnect()
    }

    suspend fun sendCommand(
        command: String,
        source: String,
        transcript: String? = null
    ): CommandResult {
        val settings = settingsRepository.settings.first()
        val deviceId = (connectionState.value as? ConnectionState.Connected)?.deviceAddress ?: "NONE"

        val result = if (settings.demoModeEnabled) {
            sendDemoCommand(command)
        } else {
            connectionManager.sendCommand(command)
        }

        activityRepository.logEvent(
            command = result.command,
            transcript = transcript,
            source = source,
            controllerResponse = result.response,
            result = result.outcome.name,
            deviceId = deviceId
        )
        return result
    }

    fun startAutoOffTimer(durationMinutes: Int) {
        if (connectionState.value !is ConnectionState.Connected) return
        if (durationMinutes !in 1..1440) return
        val totalSeconds = durationMinutes * 60
        timerJob?.cancel()
        _autoOffTimer.value = AutoOffTimerState(
            isActive = true,
            totalSeconds = totalSeconds,
            remainingSeconds = totalSeconds
        )
        timerJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _autoOffTimer.value = AutoOffTimerState(
                    isActive = true,
                    totalSeconds = totalSeconds,
                    remainingSeconds = remaining
                )
            }
            _autoOffTimer.value = AutoOffTimerState()
            if (connectionState.value is ConnectionState.Connected) {
                sendCommand(
                    command = BluetoothProtocol.CMD_OFF,
                    source = "MANUAL",
                    transcript = "Auto-off timer ($durationMinutes min)"
                )
            }
        }
    }

    fun cancelAutoOffTimer() {
        timerJob?.cancel()
        timerJob = null
        _autoOffTimer.value = AutoOffTimerState()
    }

    suspend fun clearDiagnostics() {
        val settings = settingsRepository.settings.first()
        if (settings.demoModeEnabled) {
            _demoDiagnostics.value = emptyList()
            _demoFailedCount.value = 0
            _demoLastError.value = null
        } else {
            connectionManager.clearDiagnostics()
        }
    }

    private fun connectDemo() {
        demoConnectJob?.cancel()
        demoConnectJob = scope.launch {
            _demoConnectionState.value = ConnectionState.Connecting(demoDevice.name, demoDevice.address)
            addDemoLog(DiagnosticsEntry.Direction.INFO, "[DEMO] Connecting to ${demoDevice.name}...")
            delay(400L)
            val now = System.currentTimeMillis()
            _demoLastConnected.value = now
            _demoConnectionState.value = ConnectionState.Connected(demoDevice.name, demoDevice.address)
            addDemoLog(DiagnosticsEntry.Direction.INCOMING, BluetoothProtocol.RESP_WELCOME)
            _demoApplianceState.value = ApplianceState.Off(isStale = false, lastAckTimestamp = now)
            _demoLastAck.value = now
            addDemoLog(DiagnosticsEntry.Direction.INFO, "[DEMO] Initialized state: Light OFF")
        }
    }

    private suspend fun sendDemoCommand(command: String): CommandResult {
        if (_demoConnectionState.value !is ConnectionState.Connected) {
            return CommandResult(command, null, CommandOutcome.DISCONNECTED, 0L)
        }
        val norm = command.trim().lowercase()
        if (norm !in BluetoothProtocol.SUPPORTED_COMMANDS) {
            return CommandResult(norm, BluetoothProtocol.RESP_INVALID_COMMAND, CommandOutcome.FAILED, 0L)
        }
        val prev = _demoApplianceState.value
        val affectsRelay = norm != BluetoothProtocol.CMD_BUZZER && norm != BluetoothProtocol.CMD_BEEP
        if (affectsRelay) {
            _demoApplianceState.value = ApplianceState.CommandPending(norm, prev)
        }
        addDemoLog(DiagnosticsEntry.Direction.OUTGOING, norm)
        delay(180L)
        if (_demoConnectionState.value !is ConnectionState.Connected) {
            return CommandResult(norm, null, CommandOutcome.DISCONNECTED, 180L)
        }
        val now = System.currentTimeMillis()
        _demoLastLatency.value = 180L
        _demoLastAck.value = now

        val resp = when (norm) {
            BluetoothProtocol.CMD_ON, BluetoothProtocol.CMD_TURN_ON_LIGHT -> {
                _demoApplianceState.value = ApplianceState.On(false, now)
                BluetoothProtocol.RESP_LIGHT_ON
            }
            BluetoothProtocol.CMD_OFF, BluetoothProtocol.CMD_TURN_OFF_LIGHT -> {
                _demoApplianceState.value = ApplianceState.Off(false, now)
                BluetoothProtocol.RESP_LIGHT_OFF
            }
            BluetoothProtocol.CMD_STATUS -> {
                val isOn = prev is ApplianceState.On
                _demoApplianceState.value = if (isOn) ApplianceState.On(false, now) else ApplianceState.Off(false, now)
                if (isOn) BluetoothProtocol.RESP_LIGHT_ON else BluetoothProtocol.RESP_LIGHT_OFF
            }
            BluetoothProtocol.CMD_BUZZER, BluetoothProtocol.CMD_BEEP -> {
                BluetoothProtocol.RESP_BUZZER_COMPLETED
            }
            else -> {
                _demoFailedCount.update { it + 1 }
                return CommandResult(norm, BluetoothProtocol.RESP_INVALID_COMMAND, CommandOutcome.FAILED, 180L, now)
            }
        }
        addDemoLog(DiagnosticsEntry.Direction.INCOMING, resp, 180L)
        return CommandResult(norm, resp, CommandOutcome.ACKNOWLEDGED, 180L, now)
    }

    private fun addDemoLog(dir: DiagnosticsEntry.Direction, msg: String, latency: Long? = null) {
        _demoDiagnostics.update { (listOf(DiagnosticsEntry(direction = dir, message = msg, latencyMs = latency)) + it).take(200) }
    }

    private fun addDemoOrRealError(msg: String) {
        _demoLastError.value = msg
    }
}
