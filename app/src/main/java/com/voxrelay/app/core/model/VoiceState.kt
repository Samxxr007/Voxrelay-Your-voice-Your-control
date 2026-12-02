package com.voxrelay.app.core.model

sealed class VoiceState {
    data object Ready : VoiceState()
    data class Listening(val partialTranscript: String = "", val rmsDb: Float = 0f) : VoiceState()
    data class Processing(val transcript: String) : VoiceState()
    data class CommandRecognized(
        val sessionId: String,
        val transcript: String,
        val canonicalCommand: String,
        val requiresConfirmation: Boolean
    ) : VoiceState()
    data class SendingCommand(val transcript: String, val canonicalCommand: String) : VoiceState()
    data class Acknowledged(val transcript: String, val canonicalCommand: String, val response: String) : VoiceState()
    data class NotRecognized(val transcript: String) : VoiceState()
    data class Error(val message: String) : VoiceState()
    data object MicrophoneUnavailable : VoiceState()
    data class OfflineModelUnavailable(val languageTag: String) : VoiceState()
    data class TestResult(val transcript: String) : VoiceState()
    data class Notice(val message: String) : VoiceState()
    data object BluetoothDisconnected : VoiceState()
}
