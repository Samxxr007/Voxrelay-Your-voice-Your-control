package com.voxrelay.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voxrelay.app.core.bluetooth.BluetoothProtocol
import com.voxrelay.app.core.model.CommandOutcome
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.core.model.VoiceState
import com.voxrelay.app.core.voice.SpeechRecognitionManager
import com.voxrelay.app.core.voice.TextToSpeechManager
import com.voxrelay.app.core.voice.VoiceCommandParser
import com.voxrelay.app.data.preferences.AppSettings
import com.voxrelay.app.data.repository.BluetoothRepository
import com.voxrelay.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VoiceUiState(
    val voiceState: VoiceState = VoiceState.Ready,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val isUsingOfflineMode: Boolean = false,
    val selectedLanguage: String = "en-IN",
    val preferOffline: Boolean = true,
    val allowNetworkFallback: Boolean = false
)

@HiltViewModel
class VoiceViewModel @Inject constructor(
    private val speechManager: SpeechRecognitionManager,
    private val bluetoothRepository: BluetoothRepository,
    private val settingsRepository: SettingsRepository,
    private val ttsManager: TextToSpeechManager
) : ViewModel() {

    val uiState: StateFlow<VoiceUiState> = combine(
        speechManager.voiceState,
        bluetoothRepository.connectionState,
        speechManager.isUsingOfflineMode,
        settingsRepository.settings
    ) { voice, conn, offline, settings ->
        VoiceUiState(
            voiceState = voice,
            connectionState = conn,
            isUsingOfflineMode = offline,
            selectedLanguage = settings.recognitionLanguage,
            preferOffline = settings.preferOfflineRecognition,
            allowNetworkFallback = settings.allowNetworkFallback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VoiceUiState()
    )

    init {
        viewModelScope.launch {
            speechManager.voiceState.collect { state ->
                if (state is VoiceState.CommandRecognized && !state.requiresConfirmation) {
                    executeRecognizedCommand(
                        sessionId = state.sessionId,
                        transcript = state.transcript,
                        canonicalCommand = state.canonicalCommand
                    )
                } else if (state is VoiceState.NotRecognized) {
                    val settings = settingsRepository.settings.first()
                    if (settings.spokenConfirmations) {
                        ttsManager.speak("Command not recognized.", settings.speechRate)
                    }
                }
            }
        }
    }

    fun startListening(forceSystem: Boolean = false, testOnly: Boolean = false) {
        viewModelScope.launch {
            if (speechManager.voiceState.value is VoiceState.SendingCommand) return@launch
            val settings = settingsRepository.settings.first()
            speechManager.startListening(
                languageTag = settings.recognitionLanguage,
                preferOffline = settings.preferOfflineRecognition,
                allowNetworkFallback = settings.allowNetworkFallback,
                confirmBeforeExecute = settings.confirmBeforeExecuting,
                forceSystem = forceSystem,
                testOnly = testOnly
            )
        }
    }

    fun enableNetworkFallbackAndRetry(testOnly: Boolean = false) {
        viewModelScope.launch {
            settingsRepository.setAllowNetworkFallback(true)
            startListening(forceSystem = true, testOnly = testOnly)
        }
    }

    fun testMicrophone() = startListening(testOnly = true)

    fun permissionDenied() = speechManager.permissionDenied()

    fun requestModelDownload() {
        viewModelScope.launch {
            speechManager.requestModelDownload(settingsRepository.settings.first().recognitionLanguage)
        }
    }

    fun cancelListening() {
        speechManager.cancel()
    }

    fun confirmCommand(sessionId: String, transcript: String, canonicalCommand: String) {
        viewModelScope.launch {
            executeRecognizedCommand(sessionId, transcript, canonicalCommand)
        }
    }

    fun executeExamplePhrase(phrase: String) {
        viewModelScope.launch {
            if (speechManager.voiceState.value is VoiceState.SendingCommand) return@launch
            speechManager.cancel()
            val parsed = VoiceCommandParser.parse(phrase)
            if (parsed is VoiceCommandParser.ParseResult.Command) {
                sendVoiceCommand(phrase, parsed.canonicalCommand)
            }
        }
    }

    private suspend fun executeRecognizedCommand(
        sessionId: String,
        transcript: String,
        canonicalCommand: String
    ) {
        if (!speechManager.tryConsumeSession(sessionId)) return
        sendVoiceCommand(transcript, canonicalCommand)
    }

    private suspend fun sendVoiceCommand(transcript: String, canonicalCommand: String) {
        val settings: AppSettings = settingsRepository.settings.first()
        if (bluetoothRepository.connectionState.value !is ConnectionState.Connected) {
            speechManager.setBluetoothDisconnected()
            if (settings.spokenConfirmations) {
                ttsManager.speak("Bluetooth is disconnected.", settings.speechRate)
            }
            return
        }

        speechManager.updateSending(transcript, canonicalCommand)
        val result = bluetoothRepository.sendCommand(
            command = canonicalCommand,
            source = "VOICE",
            transcript = transcript
        )

        when (result.outcome) {
            CommandOutcome.ACKNOWLEDGED -> {
                val resp = result.response ?: "Acknowledged"
                speechManager.updateAcknowledged(transcript, canonicalCommand, resp)
                if (settings.spokenConfirmations) {
                    val spoken = when (canonicalCommand) {
                        BluetoothProtocol.CMD_ON -> "On command acknowledged."
                        BluetoothProtocol.CMD_OFF -> "Off command acknowledged."
                        BluetoothProtocol.CMD_BUZZER -> "Buzzer test acknowledged."
                        BluetoothProtocol.CMD_STATUS -> resp
                        else -> "Command acknowledged."
                    }
                    ttsManager.speak(spoken, settings.speechRate)
                }
            }
            CommandOutcome.TIMEOUT -> {
                speechManager.updateError("Controller did not respond.")
                if (settings.spokenConfirmations) {
                    ttsManager.speak("Controller did not respond.", settings.speechRate)
                }
            }
            CommandOutcome.DISCONNECTED -> {
                speechManager.setBluetoothDisconnected()
                if (settings.spokenConfirmations) {
                    ttsManager.speak("Bluetooth is disconnected.", settings.speechRate)
                }
            }
            CommandOutcome.FAILED -> {
                val msg = result.response ?: "Command failed."
                speechManager.updateError(msg)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechManager.cancel()
    }
}
