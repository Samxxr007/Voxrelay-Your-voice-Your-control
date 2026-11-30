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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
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

    // All transport identity, pending commands and state transitions share this lock.
    private val lock = Any()
    private val commandMutex = Mutex()
    private var generation = 0L
    private var socket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private var connectJob: Job? = null
    private var readerJob: Job? = null
    private data class Pending(val command: String,
        val reply: CompletableDeferred<BluetoothProtocol.ParsedResponse?> = CompletableDeferred())
    private var pending: Pending? = null

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice, connectionTimeoutMs: Long = 10_000L,
                autoReconnect: Boolean = false) = synchronized(lock) {
        invalidateLocked()
        val error = when {
            !bluetoothController.hasConnectPermission() -> "Bluetooth permission denied."
            !bluetoothController.isBluetoothEnabled() -> "Bluetooth is turned off."
            else -> null
        }
        if (error != null) {
            failLocked(error)
        } else {
            beginLocked(device, connectionTimeoutMs, autoReconnect, false)
        }
    }

    @SuppressLint("MissingPermission")
    private fun beginLocked(device: BluetoothDevice, timeout: Long, autoReconnect: Boolean,
                            retry: Boolean) {
        val id = generation
        val name = try { device.name ?: "ESP32 Controller" } catch (_: SecurityException) { "ESP32 Controller" }
        val address = device.address
        _connectionState.value = if (retry) ConnectionState.Reconnecting(name, address, 1, 3)
            else ConnectionState.Connecting(name, address)
        connectJob = scope.launch {
            val attempts = if (retry) 3 else 1
            var error = "Connection failed."
            for (attempt in 1..attempts) {
                if (retry) {
                    synchronized(lock) {
                        if (id != generation) return@launch
                        _connectionState.value = ConnectionState.Reconnecting(name, address, attempt, attempts)
                    }
                    delay(1500L * attempt)
                }
                if (!bluetoothController.hasConnectPermission() || !bluetoothController.isBluetoothEnabled()) {
                    error = "Bluetooth is disabled or permission was revoked."
                    break
                }
                var candidate: BluetoothSocket? = null
                try {
                    bluetoothController.cancelDiscovery()
                    val s = device.createRfcommSocketToServiceRecord(BluetoothProtocol.SPP_UUID)
                    candidate = s
                    synchronized(lock) {
                        if (id != generation) { closeSocket(s); return@launch }
                        socket = s
                    }
                    // Android's blocking connect is interrupted by closing the socket, not
                    // by coroutine cancellation alone. The worker is deliberately separate.
                    val result = CompletableDeferred<Boolean>()
                    val worker = scope.launch {
                        try {
                            s.connect()
                            result.complete(true)
                        } catch (_: IOException) {
                            result.complete(false)
                        } catch (_: SecurityException) {
                            result.complete(false)
                        }
                    }
                    val connected = try {
                        withTimeoutOrNull(timeout) { result.await() }
                    } finally {
                        if (!result.isCompleted) {
                            closeSocket(s)
                            worker.cancel()
                        }
                    }
                    if (connected != true) {
                        error = if (connected == null) "Connection timed out." else
                            "Connection refused or occupied. Close Serial Bluetooth Terminal."
                        closeSocket(s)
                        synchronized(lock) { if (socket === s) socket = null }
                        continue
                    }
                    val input = s.inputStream
                    val output = s.outputStream
                    synchronized(lock) {
                        if (id != generation || socket !== s) { closeSocket(s); return@launch }
                        outputStream = output
                        _lastConnectedTimestamp.value = System.currentTimeMillis()
                        _lastError.value = null
                        _connectionState.value = ConnectionState.Connected(name, address)
                        addLog(DiagnosticsEntry.Direction.INFO, "Connected to $name ($address)")
                        readerJob = scope.launch {
                            try {
                                val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
                                while (isActive) {
                                    val line = reader.readLine() ?: break
                                    synchronized(lock) {
                                        if (generation == id && socket === s) acceptLocked(line)
                                    }
                                }
                            } catch (_: IOException) {
                                // EOF and socket failures take the same recovery path.
                            } catch (_: SecurityException) {
                            } finally {
                                synchronized(lock) {
                                    if (generation == id && socket === s) {
                                        invalidateLocked()
                                        _lastError.value = "Bluetooth connection lost."
                                        addLog(DiagnosticsEntry.Direction.ERROR, "Bluetooth connection lost.")
                                        if (autoReconnect) beginLocked(device, timeout, true, true)
                                        else _connectionState.value = ConnectionState.Disconnected
                                    }
                                }
                            }
                        }
                        scope.launch { sendForGeneration(BluetoothProtocol.CMD_STATUS, 5_000L, id) }
                    }
                    return@launch
                } catch (e: CancellationException) {
                    candidate?.let { closeSocket(it) }
                    throw e
                } catch (e: IOException) {
                    candidate?.let { closeSocket(it) }
                    error = e.message ?: "Bluetooth connection failed."
                } catch (_: SecurityException) {
                    candidate?.let { closeSocket(it) }
                    error = "Bluetooth permission required."
                }
            }
            synchronized(lock) {
                if (id == generation) {
                    invalidateLocked()
                    failLocked(error)
                }
            }
        }
    }

    private fun acceptLocked(line: String) {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return
        addLog(DiagnosticsEntry.Direction.INCOMING, trimmed)
        val response = BluetoothProtocol.parseResponse(trimmed)
        val current = pending
        if (current != null && (BluetoothProtocol.isExpectedAckFor(current.command, response) ||
                    response is BluetoothProtocol.ParsedResponse.InvalidCommand)) {
            current.reply.complete(response)
        } else if (response !is BluetoothProtocol.ParsedResponse.Welcome) {
            addLog(DiagnosticsEntry.Direction.INFO, "Ignored unsolicited response: ${response.raw}")
        }
    }

    suspend fun sendCommand(command: String, timeoutMs: Long = 5_000L): CommandResult {
        val id = synchronized(lock) { generation }
        return sendForGeneration(command, timeoutMs, id)
    }

    private suspend fun sendForGeneration(command: String, timeoutMs: Long, id: Long): CommandResult =
        withContext(Dispatchers.IO) {
            val cmd = command.trim().lowercase()
            if (cmd !in BluetoothProtocol.SUPPORTED_COMMANDS)
                return@withContext CommandResult(command, null, CommandOutcome.FAILED, 0L)
            commandMutex.withLock {
                val current = Pending(cmd)
                val stream = synchronized(lock) {
                    val out = outputStream
                    if (generation != id || _connectionState.value !is ConnectionState.Connected || out == null)
                        null
                    else {
                        pending = current
                        if (cmd != BluetoothProtocol.CMD_BUZZER && cmd != BluetoothProtocol.CMD_BEEP)
                            _applianceState.value = ApplianceState.CommandPending(cmd, stableState())
                        out
                    }
                } ?: return@withLock CommandResult(cmd, null, CommandOutcome.DISCONNECTED, 0L)

                val start = System.nanoTime()
                val written = CompletableDeferred<Boolean>()
                val writer = scope.launch {
                    try {
                        stream.write(BluetoothProtocol.encodeCommand(cmd))
                        stream.flush()
                        written.complete(true)
                    } catch (_: IOException) {
                        written.complete(false)
                    } catch (_: SecurityException) {
                        written.complete(false)
                    }
                }
                try {
                    var writeFailed = false
                    val response = withTimeoutOrNull(timeoutMs) {
                        if (written.await()) {
                            synchronized(lock) {
                                if (generation == id) addLog(DiagnosticsEntry.Direction.OUTGOING, cmd)
                            }
                            current.reply.await()
                        } else { writeFailed = true; null }
                    }
                    val latency = (System.nanoTime() - start) / 1_000_000L
                    synchronized(lock) {
                        if (generation != id) {
                            return@withLock CommandResult(cmd, null, CommandOutcome.DISCONNECTED, latency)
                        }
                        if (response == null) {
                            val message = if (writeFailed) "Bluetooth write failed." else
                                "Controller did not respond. Reconnect before sending another command."
                            // No request IDs exist in the firmware; never reuse a stream after
                            // an uncertain command, or a late response could acknowledge a new one.
                            invalidateLocked()
                            failLocked(message)
                            _failedCommandCount.update { it + 1 }
                            return@withLock CommandResult(cmd, null,
                                if (writeFailed) CommandOutcome.DISCONNECTED else CommandOutcome.TIMEOUT, latency)
                        }
                        pending = null
                        val now = System.currentTimeMillis()
                        _lastLatencyMs.value = latency
                        if (response is BluetoothProtocol.ParsedResponse.InvalidCommand) {
                            val message = "Controller rejected command: Invalid Command"
                            _lastError.value = message
                            _failedCommandCount.update { it + 1 }
                            if (_applianceState.value is ApplianceState.CommandPending)
                                _applianceState.value = ApplianceState.CommandFailed(message, stableState())
                            return@withLock CommandResult(cmd, response.raw, CommandOutcome.FAILED, latency, now)
                        }
                        when (response) {
                            is BluetoothProtocol.ParsedResponse.LightOn -> _applianceState.value = ApplianceState.On(false, now)
                            is BluetoothProtocol.ParsedResponse.LightOff -> _applianceState.value = ApplianceState.Off(false, now)
                            else -> Unit
                        }
                        _lastAckTimestamp.value = now
                        _lastError.value = null
                        addLog(DiagnosticsEntry.Direction.INFO, "Ack '${response.raw}' in ${latency}ms", latency)
                        CommandResult(cmd, response.raw, CommandOutcome.ACKNOWLEDGED, latency, now)
                    }
                } finally {
                    synchronized(lock) {
                        if (generation == id && pending === current) {
                            invalidateLocked()
                            failLocked("Command interrupted. Reconnect to synchronize controller state.")
                        }
                    }
                    writer.cancel()
                }
            }
        }

    fun disconnect() = synchronized(lock) {
        invalidateLocked()
        _connectionState.value = ConnectionState.Disconnected
        addLog(DiagnosticsEntry.Direction.INFO, "Disconnected by user.")
    }

    fun clearDiagnostics() {
        _diagnosticsLog.value = emptyList()
        _failedCommandCount.value = 0
        _lastError.value = null
    }

    private fun invalidateLocked() {
        generation++
        pending?.reply?.complete(null)
        pending = null
        connectJob?.cancel()
        connectJob = null
        readerJob?.cancel()
        readerJob = null
        val old = socket
        socket = null
        outputStream = null
        old?.let { closeSocket(it) }
        _applianceState.value = when (val state = stableState()) {
            is ApplianceState.On -> state.copy(isStale = true)
            is ApplianceState.Off -> state.copy(isStale = true)
            else -> ApplianceState.Unknown
        }
    }

    private fun stableState(state: ApplianceState = _applianceState.value): ApplianceState = when (state) {
        is ApplianceState.CommandPending -> stableState(state.previousState)
        is ApplianceState.CommandFailed -> stableState(state.previousState)
        else -> state
    }

    private fun closeSocket(s: BluetoothSocket) {
        try { s.close() } catch (_: IOException) {} catch (_: SecurityException) {}
    }

    private fun failLocked(message: String) {
        _lastError.value = message
        _connectionState.value = ConnectionState.Failed(message)
        addLog(DiagnosticsEntry.Direction.ERROR, message)
    }

    private fun addLog(direction: DiagnosticsEntry.Direction, message: String, latencyMs: Long? = null) {
        val entry = DiagnosticsEntry(direction = direction, message = message, latencyMs = latencyMs)
        _diagnosticsLog.update { (listOf(entry) + it).take(200) }
    }
}
