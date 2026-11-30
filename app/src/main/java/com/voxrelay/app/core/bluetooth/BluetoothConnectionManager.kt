package com.voxrelay.app.core.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import com.voxrelay.app.core.model.ApplianceState
import com.voxrelay.app.core.model.CommandOutcome
import com.voxrelay.app.core.model.CommandResult
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.core.model.DiagnosticsEntry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BluetoothConnectionManager @Inject constructor(
    private val bluetoothController: BluetoothController
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _applianceState = MutableStateFlow<ApplianceState>(ApplianceState.Unknown)
    val applianceState: StateFlow<ApplianceState> = _applianceState.asStateFlow()

    private val _diagnosticsLog = MutableStateFlow<List<DiagnosticsEntry>>(emptyList())
    val diagnosticsLog: StateFlow<List<DiagnosticsEntry>> = _diagnosticsLog.asStateFlow()

    private val _failedCommandCount = MutableStateFlow(0)
    val failedCommandCount: StateFlow<Int> = _failedCommandCount.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _lastAckTimestamp = MutableStateFlow<Long?>(null)
    val lastAckTimestamp: StateFlow<Long?> = _lastAckTimestamp.asStateFlow()

    private val _lastConnectedTimestamp = MutableStateFlow<Long?>(null)
    val lastConnectedTimestamp: StateFlow<Long?> = _lastConnectedTimestamp.asStateFlow()

    private val _lastLatencyMs = MutableStateFlow<Long?>(null)
    val lastLatencyMs: StateFlow<Long?> = _lastLatencyMs.asStateFlow()

    private var socket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private var readerJob: Job? = null
    private var connectJob: Job? = null

    private val connectionMutex = Mutex()
    private val commandMutex = Mutex()
    private val pendingLock = Any()
    private val tokenGenerator = AtomicLong(0L)

    @Volatile
    private var intentionalDisconnect = false

    private data class PendingCommand(
        val token: Long,
        val command: String,
        val deferred: CompletableDeferred<BluetoothProtocol.ParsedResponse>
    )

    private var pendingCommand: PendingCommand? = null

    @SuppressLint("MissingPermission")
    fun connect(
        device: BluetoothDevice,
        connectionTimeoutMs: Long = 10_000L,
        autoReconnect: Boolean = false
    ) {
        if (!bluetoothController.hasConnectPermission()) {
            val msg = "Bluetooth permission denied."
            _lastError.value = msg
            _connectionState.value = ConnectionState.Failed(msg)
            addLog(DiagnosticsEntry.Direction.ERROR, msg)
            return
        }
        if (!bluetoothController.isBluetoothEnabled()) {
            val msg = "Bluetooth is turned off."
            _lastError.value = msg
            _connectionState.value = ConnectionState.Failed(msg)
            addLog(DiagnosticsEntry.Direction.ERROR, msg)
            return
        }

        connectJob?.cancel()
        connectJob = scope.launch {
            establishConnection(
                device = device,
                connectionTimeoutMs = connectionTimeoutMs,
                autoReconnect = autoReconnect
            )
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun establishConnection(
        device: BluetoothDevice,
        connectionTimeoutMs: Long,
        autoReconnect: Boolean
    ) {
        connectionMutex.withLock {
            intentionalDisconnect = false
            closeResourcesInternal()

            val deviceName = try {
                device.name ?: "ESP32 Controller"
            } catch (_: SecurityException) {
                "ESP32 Controller"
            }
            val deviceAddress = device.address

            _connectionState.value = ConnectionState.Connecting(deviceName, deviceAddress)
            addLog(DiagnosticsEntry.Direction.INFO, "Connecting to $deviceName ($deviceAddress)...")

            bluetoothController.cancelDiscovery()

            val connectedSocket = try {
                withTimeoutOrNull(connectionTimeoutMs) {
                    val rfcommSocket = device.createRfcommSocketToServiceRecord(BluetoothProtocol.SPP_UUID)
                    rfcommSocket.connect()
                    rfcommSocket
                }
            } catch (e: IOException) {
                val hint = "Connection refused or occupied. Close Serial Bluetooth Terminal if connected."
                _lastError.value = hint
                _connectionState.value = ConnectionState.Failed(hint)
                addLog(DiagnosticsEntry.Direction.ERROR, "Connect IOException: ${e.message}")
                null
            } catch (e: SecurityException) {
                val msg = "Bluetooth permission required."
                _lastError.value = msg
                _connectionState.value = ConnectionState.Failed(msg)
                addLog(DiagnosticsEntry.Direction.ERROR, msg)
                null
            }

            if (connectedSocket == null) {
                if (_connectionState.value is ConnectionState.Connecting) {
                    val msg = "Connection timed out after ${connectionTimeoutMs / 1000}s."
                    _lastError.value = msg
                    _connectionState.value = ConnectionState.Failed(msg)
                    addLog(DiagnosticsEntry.Direction.ERROR, msg)
                }
                return
            }

            try {
                socket = connectedSocket
                outputStream = connectedSocket.outputStream
                val inputStream = connectedSocket.inputStream

                _lastConnectedTimestamp.value = System.currentTimeMillis()
                _lastError.value = null
                _connectionState.value = ConnectionState.Connected(deviceName, deviceAddress)
                addLog(DiagnosticsEntry.Direction.INFO, "Connected to $deviceName ($deviceAddress)")

                startReaderLoop(inputStream, device, connectionTimeoutMs, autoReconnect)

                // Automatically request status after connecting
                scope.launch {
                    delay(250L)
                    sendCommand(BluetoothProtocol.CMD_STATUS)
                }
            } catch (e: IOException) {
                closeResourcesInternal()
                val msg = "Failed to open Bluetooth streams."
                _lastError.value = msg
                _connectionState.value = ConnectionState.Failed(msg)
                addLog(DiagnosticsEntry.Direction.ERROR, "Stream error: ${e.message}")
            }
        }
    }

    private fun startReaderLoop(
        inputStream: java.io.InputStream,
        device: BluetoothDevice,
        connectionTimeoutMs: Long,
        autoReconnect: Boolean
    ) {
        readerJob?.cancel()
        readerJob = scope.launch {
            val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
            try {
                while (isActive) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) continue

                    addLog(DiagnosticsEntry.Direction.INCOMING, trimmed)
                    val parsed = BluetoothProtocol.parseResponse(trimmed)
                    handleIncomingResponse(parsed)
                }
                if (!intentionalDisconnect) {
                    handleUnexpectedDisconnect(device, connectionTimeoutMs, autoReconnect, "Connection closed by controller.")
                }
            } catch (e: IOException) {
                if (!intentionalDisconnect) {
                    handleUnexpectedDisconnect(device, connectionTimeoutMs, autoReconnect, "Bluetooth connection lost: ${e.message ?: "Socket closed"}")
                }
            }
        }
    }

    private fun handleIncomingResponse(parsed: BluetoothProtocol.ParsedResponse) {
        if (parsed is BluetoothProtocol.ParsedResponse.Welcome) {
            return
        }

        val consumedByPending = synchronized(pendingLock) {
            val current = pendingCommand
            if (current != null &&
                (BluetoothProtocol.isExpectedAckFor(current.command, parsed) ||
                    parsed is BluetoothProtocol.ParsedResponse.InvalidCommand)
            ) {
                pendingCommand = null
                current.deferred.complete(parsed)
                true
            } else {
                false
            }
        }

        if (!consumedByPending) {
            // Late response after timeout or unsolicited firmware message
            val now = System.currentTimeMillis()
            when (parsed) {
                is BluetoothProtocol.ParsedResponse.LightOn -> {
                    if (_applianceState.value !is ApplianceState.CommandPending) {
                        _applianceState.value = ApplianceState.On(isStale = false, lastAckTimestamp = now)
                        _lastAckTimestamp.value = now
                    }
                    addLog(DiagnosticsEntry.Direction.INFO, "Late/unsolicited state sync: Light ON")
                }
                is BluetoothProtocol.ParsedResponse.LightOff -> {
                    if (_applianceState.value !is ApplianceState.CommandPending) {
                        _applianceState.value = ApplianceState.Off(isStale = false, lastAckTimestamp = now)
                        _lastAckTimestamp.value = now
                    }
                    addLog(DiagnosticsEntry.Direction.INFO, "Late/unsolicited state sync: Light OFF")
                }
                else -> {
                    addLog(DiagnosticsEntry.Direction.INFO, "Ignored unrequested/late response: ${parsed.raw}")
                }
            }
        }
    }

    private suspend fun handleUnexpectedDisconnect(
        device: BluetoothDevice,
        connectionTimeoutMs: Long,
        autoReconnect: Boolean,
        reason: String
    ) {
        closeResourcesInternal()
        markApplianceStateStale()
        _lastError.value = reason
        addLog(DiagnosticsEntry.Direction.ERROR, reason)

        if (!autoReconnect) {
            _connectionState.value = ConnectionState.Disconnected
            return
        }

        val maxAttempts = 3
        val deviceName = try {
            @SuppressLint("MissingPermission")
            if (bluetoothController.hasConnectPermission()) device.name ?: "ESP32" else "ESP32"
        } catch (_: SecurityException) {
            "ESP32"
        }

        for (attempt in 1..maxAttempts) {
            if (intentionalDisconnect || !bluetoothController.isBluetoothEnabled()) {
                _connectionState.value = ConnectionState.Disconnected
                return
            }
            _connectionState.value = ConnectionState.Reconnecting(
                deviceName = deviceName,
                deviceAddress = device.address,
                attempt = attempt,
                maxAttempts = maxAttempts
            )
            addLog(DiagnosticsEntry.Direction.INFO, "Reconnecting attempt $attempt/$maxAttempts...")
            delay(1500L * attempt)
            establishConnection(device, connectionTimeoutMs, autoReconnect = false)
            if (_connectionState.value is ConnectionState.Connected) {
                return
            }
        }

        _connectionState.value = ConnectionState.Failed("Reconnection failed after $maxAttempts attempts.")
    }

    suspend fun sendCommand(
        command: String,
        timeoutMs: Long = 5_000L
    ): CommandResult = withContext(Dispatchers.IO) {
        val normalizedCmd = command.trim().lowercase()
        if (normalizedCmd !in BluetoothProtocol.SUPPORTED_COMMANDS) {
            return@withContext CommandResult(
                command = command,
                response = null,
                outcome = CommandOutcome.FAILED,
                latencyMs = 0L
            )
        }

        if (_connectionState.value !is ConnectionState.Connected || outputStream == null) {
            return@withContext CommandResult(
                command = normalizedCmd,
                response = null,
                outcome = CommandOutcome.DISCONNECTED,
                latencyMs = 0L
            )
        }

        // Only one outstanding command awaiting acknowledgement at a time
        commandMutex.withLock {
            val stream = outputStream
            if (_connectionState.value !is ConnectionState.Connected || stream == null) {
                return@withLock CommandResult(
                    command = normalizedCmd,
                    response = null,
                    outcome = CommandOutcome.DISCONNECTED,
                    latencyMs = 0L
                )
            }

            val previousState = unwrapPreviousStableState(_applianceState.value)
            val affectsRelay = normalizedCmd != BluetoothProtocol.CMD_BUZZER &&
                normalizedCmd != BluetoothProtocol.CMD_BEEP

            if (affectsRelay) {
                _applianceState.value = ApplianceState.CommandPending(normalizedCmd, previousState)
            }

            val token = tokenGenerator.incrementAndGet()
            val deferred = CompletableDeferred<BluetoothProtocol.ParsedResponse>()
            synchronized(pendingLock) {
                pendingCommand = PendingCommand(token, normalizedCmd, deferred)
            }

            val startTime = System.currentTimeMillis()
            try {
                stream.write(BluetoothProtocol.encodeCommand(normalizedCmd))
                stream.flush()
                addLog(DiagnosticsEntry.Direction.OUTGOING, normalizedCmd)
            } catch (e: IOException) {
                synchronized(pendingLock) {
                    if (pendingCommand?.token == token) pendingCommand = null
                }
                _failedCommandCount.update { it + 1 }
                val err = "Write failed: ${e.message ?: "Stream closed"}"
                _lastError.value = err
                addLog(DiagnosticsEntry.Direction.ERROR, err)
                if (affectsRelay) {
                    _applianceState.value = ApplianceState.CommandFailed("Write failed", previousState)
                }
                return@withLock CommandResult(
                    command = normalizedCmd,
                    response = null,
                    outcome = CommandOutcome.DISCONNECTED,
                    latencyMs = System.currentTimeMillis() - startTime
                )
            }

            val response = withTimeoutOrNull(timeoutMs) {
                deferred.await()
            }

            // Clear pending token if it wasn't already cleared (e.g. on timeout)
            synchronized(pendingLock) {
                if (pendingCommand?.token == token) {
                    pendingCommand = null
                }
            }

            val latency = System.currentTimeMillis() - startTime

            if (response == null) {
                _failedCommandCount.update { it + 1 }
                val timeoutMsg = "Controller did not respond."
                _lastError.value = timeoutMsg
                addLog(DiagnosticsEntry.Direction.ERROR, "$timeoutMsg (timeout ${timeoutMs}ms for '$normalizedCmd')")
                if (affectsRelay) {
                    _applianceState.value = ApplianceState.CommandFailed(timeoutMsg, previousState)
                }
                return@withLock CommandResult(
                    command = normalizedCmd,
                    response = null,
                    outcome = CommandOutcome.TIMEOUT,
                    latencyMs = latency
                )
            }

            val now = System.currentTimeMillis()
            _lastLatencyMs.value = latency

            return@withLock when (response) {
                is BluetoothProtocol.ParsedResponse.LightOn -> {
                    _lastAckTimestamp.value = now
                    _applianceState.value = ApplianceState.On(isStale = false, lastAckTimestamp = now)
                    addLog(DiagnosticsEntry.Direction.INFO, "Ack '${response.raw}' in ${latency}ms", latency)
                    CommandResult(normalizedCmd, response.raw, CommandOutcome.ACKNOWLEDGED, latency, now)
                }
                is BluetoothProtocol.ParsedResponse.LightOff -> {
                    _lastAckTimestamp.value = now
                    _applianceState.value = ApplianceState.Off(isStale = false, lastAckTimestamp = now)
                    addLog(DiagnosticsEntry.Direction.INFO, "Ack '${response.raw}' in ${latency}ms", latency)
                    CommandResult(normalizedCmd, response.raw, CommandOutcome.ACKNOWLEDGED, latency, now)
                }
                is BluetoothProtocol.ParsedResponse.BuzzerCompleted -> {
                    _lastAckTimestamp.value = now
                    addLog(DiagnosticsEntry.Direction.INFO, "Ack '${response.raw}' in ${latency}ms", latency)
                    CommandResult(normalizedCmd, response.raw, CommandOutcome.ACKNOWLEDGED, latency, now)
                }
                is BluetoothProtocol.ParsedResponse.InvalidCommand -> {
                    _failedCommandCount.update { it + 1 }
                    val msg = "Controller rejected command: Invalid Command"
                    _lastError.value = msg
                    if (affectsRelay) {
                        _applianceState.value = ApplianceState.CommandFailed(msg, previousState)
                    }
                    CommandResult(normalizedCmd, response.raw, CommandOutcome.FAILED, latency, now)
                }
                else -> {
                    _failedCommandCount.update { it + 1 }
                    if (affectsRelay) {
                        _applianceState.value = ApplianceState.CommandFailed("Unexpected response", previousState)
                    }
                    CommandResult(normalizedCmd, response.raw, CommandOutcome.FAILED, latency, now)
                }
            }
        }
    }

    fun disconnect() {
        intentionalDisconnect = true
        connectJob?.cancel()
        scope.launch {
            connectionMutex.withLock {
                closeResourcesInternal()
                markApplianceStateStale()
                _connectionState.value = ConnectionState.Disconnected
                addLog(DiagnosticsEntry.Direction.INFO, "Disconnected by user.")
            }
        }
    }

    fun clearDiagnostics() {
        _diagnosticsLog.value = emptyList()
        _failedCommandCount.value = 0
        _lastError.value = null
    }

    private fun closeResourcesInternal() {
        synchronized(pendingLock) {
            pendingCommand?.deferred?.cancel()
            pendingCommand = null
        }
        readerJob?.cancel()
        readerJob = null
        try {
            outputStream?.close()
        } catch (_: IOException) {
        }
        outputStream = null
        try {
            socket?.close()
        } catch (_: IOException) {
        }
        socket = null
    }

    private fun unwrapPreviousStableState(state: ApplianceState): ApplianceState {
        return when (state) {
            is ApplianceState.CommandPending -> unwrapPreviousStableState(state.previousState)
            is ApplianceState.CommandFailed -> unwrapPreviousStableState(state.previousState)
            else -> state
        }
    }

    private fun markApplianceStateStale() {
        _applianceState.value = when (val current = unwrapPreviousStableState(_applianceState.value)) {
            is ApplianceState.On -> current.copy(isStale = true)
            is ApplianceState.Off -> current.copy(isStale = true)
            else -> ApplianceState.Unknown
        }
    }

    private fun addLog(direction: DiagnosticsEntry.Direction, message: String, latencyMs: Long? = null) {
        val entry = DiagnosticsEntry(
            direction = direction,
            message = message,
            latencyMs = latencyMs
        )
        _diagnosticsLog.update { current ->
            (listOf(entry) + current).take(200)
        }
    }
}
