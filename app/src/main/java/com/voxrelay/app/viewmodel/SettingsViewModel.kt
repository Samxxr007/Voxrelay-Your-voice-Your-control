package com.voxrelay.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voxrelay.app.core.bluetooth.BluetoothProtocol
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.core.model.DiagnosticsEntry
import com.voxrelay.app.data.preferences.AppSettings
import com.voxrelay.app.data.preferences.ThemeMode
import com.voxrelay.app.data.repository.BluetoothRepository
import com.voxrelay.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class DiagnosticsUiState(
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val logEntries: List<DiagnosticsEntry> = emptyList(),
    val failedCommandCount: Int = 0,
    val lastError: String? = null,
    val lastLatencyMs: Long? = null,
    val isDemoMode: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val bluetoothRepository: BluetoothRepository
) : ViewModel() {

    val settingsState: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    val diagnosticsState: StateFlow<DiagnosticsUiState> = combine(
        bluetoothRepository.connectionState,
        bluetoothRepository.diagnosticsLog,
        bluetoothRepository.failedCommandCount,
        bluetoothRepository.lastError,
        bluetoothRepository.lastLatencyMs,
        settingsRepository.settings
    ) { values ->
        DiagnosticsUiState(
            connectionState = values[0] as ConnectionState,
            logEntries = @Suppress("UNCHECKED_CAST") (values[1] as List<DiagnosticsEntry>),
            failedCommandCount = values[2] as Int,
            lastError = values[3] as String?,
            lastLatencyMs = values[4] as Long?,
            isDemoMode = (values[5] as AppSettings).demoModeEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DiagnosticsUiState()
    )

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setRecognitionLanguage(lang: String) = viewModelScope.launch { settingsRepository.setRecognitionLanguage(lang) }
    fun setPreferOffline(prefer: Boolean) = viewModelScope.launch { settingsRepository.setPreferOfflineRecognition(prefer) }
    fun setAllowNetworkFallback(allow: Boolean) = viewModelScope.launch { settingsRepository.setAllowNetworkFallback(allow) }
    fun setSpokenConfirmations(enabled: Boolean) = viewModelScope.launch { settingsRepository.setSpokenConfirmations(enabled) }
    fun setSpeechRate(rate: Float) = viewModelScope.launch { settingsRepository.setSpeechRate(rate) }
    fun setConfirmBeforeExecuting(confirm: Boolean) = viewModelScope.launch { settingsRepository.setConfirmBeforeExecuting(confirm) }
    fun setAutoReconnect(enabled: Boolean) = viewModelScope.launch { settingsRepository.setAutoReconnect(enabled) }
    fun setRememberLastController(remember: Boolean) = viewModelScope.launch { settingsRepository.setRememberLastController(remember) }
    fun setConnectionTimeoutSec(sec: Int) = viewModelScope.launch { settingsRepository.setConnectionTimeoutSec(sec) }
    fun setDemoModeEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setDemoModeEnabled(enabled) }

    fun sendDiagnosticCommand(cmd: String) {
        viewModelScope.launch {
            bluetoothRepository.sendCommand(command = cmd, source = "MANUAL")
        }
    }

    fun testBuzzer() = sendDiagnosticCommand(BluetoothProtocol.CMD_BUZZER)
    fun refreshStatus() = sendDiagnosticCommand(BluetoothProtocol.CMD_STATUS)

    fun clearDiagnostics() {
        viewModelScope.launch { bluetoothRepository.clearDiagnostics() }
    }

    fun formatDiagnosticsReport(): String {
        val state = diagnosticsState.value
        val sdf = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        return buildString {
            appendLine("=== VoxRelay Diagnostics ===")
            appendLine("Connection: ${state.connectionState}")
            appendLine("Demo Mode: ${state.isDemoMode}")
            appendLine("Last Ack Latency: ${state.lastLatencyMs?.let { "${it}ms" } ?: "N/A"}")
            appendLine("Failed Commands: ${state.failedCommandCount}")
            appendLine("Last Error: ${state.lastError ?: "None"}")
            appendLine("--- Log ---")
            state.logEntries.forEach { entry ->
                val t = sdf.format(Date(entry.timestamp))
                appendLine("[$t] [${entry.direction}] ${entry.message}")
            }
        }
    }
}
