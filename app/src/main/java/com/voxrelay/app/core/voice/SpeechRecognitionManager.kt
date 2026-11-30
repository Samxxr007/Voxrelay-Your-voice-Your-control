package com.voxrelay.app.core.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.voxrelay.app.core.bluetooth.BluetoothPermissions
import com.voxrelay.app.core.model.VoiceState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpeechRecognitionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ttsManager: TextToSpeechManager
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var currentSessionId: String? = null
    private var sessionDispatched: Boolean = false

    private val _voiceState = MutableStateFlow<VoiceState>(VoiceState.Ready)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    private val _isUsingOfflineMode = MutableStateFlow(false)
    val isUsingOfflineMode: StateFlow<Boolean> = _isUsingOfflineMode.asStateFlow()

    fun isOnDeviceSupported(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    }

    fun isSystemRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun startListening(
        languageTag: String = "en-IN",
        preferOffline: Boolean = true,
        allowNetworkFallback: Boolean = false,
        confirmBeforeExecute: Boolean = false
    ) {
        if (!BluetoothPermissions.hasAudioPermission(context)) {
            _voiceState.value = VoiceState.MicrophoneUnavailable
            return
        }

        cancel()

        // Prevent TTS feedback from being picked up as a voice command
        ttsManager.stop()

        val onDeviceAvailable = isOnDeviceSupported()
        val systemAvailable = isSystemRecognitionAvailable()

        if (preferOffline && !onDeviceAvailable && !allowNetworkFallback) {
            _isUsingOfflineMode.value = false
            _voiceState.value = VoiceState.OfflineModelUnavailable(languageTag)
            return
        }

        val useOnDevice = preferOffline && onDeviceAvailable
        if (!useOnDevice && !allowNetworkFallback) {
            _voiceState.value = VoiceState.OfflineModelUnavailable(languageTag)
            return
        }
        if (!useOnDevice && !systemAvailable) {
            _voiceState.value = VoiceState.Error("Speech recognition service is unavailable on this device.")
            return
        }

        destroyRecognizer()

        val sessionId = UUID.randomUUID().toString()
        currentSessionId = sessionId
        sessionDispatched = false

        val recognizer = try { if (preferOffline && onDeviceAvailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            _isUsingOfflineMode.value = true
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            _isUsingOfflineMode.value = false
            SpeechRecognizer.createSpeechRecognizer(context)
        }

        } catch (e: Exception) {
            currentSessionId = null
            _voiceState.value = VoiceState.Error("Unable to initialize speech recognition.")
            return
        }
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(createListener(sessionId, languageTag, confirmBeforeExecute))

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            if (preferOffline && onDeviceAvailable) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }

        _voiceState.value = VoiceState.Listening()
        try {
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _voiceState.value = VoiceState.Error("Unable to start speech recognition: ${e.localizedMessage ?: "Unknown error"}")
            destroyRecognizer()
        }
    }

    fun cancel() {
        currentSessionId = null
        sessionDispatched = false
        try {
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }
        destroyRecognizer()
        _voiceState.value = VoiceState.Ready
    }

    fun resetToReady() {
        _voiceState.value = VoiceState.Ready
    }

    fun setBluetoothDisconnected() {
        _voiceState.value = VoiceState.BluetoothDisconnected
    }

    fun updateSending(transcript: String, command: String) {
        _voiceState.value = VoiceState.SendingCommand(transcript, command)
    }

    fun updateAcknowledged(transcript: String, command: String, response: String) {
        _voiceState.value = VoiceState.Acknowledged(transcript, command, response)
    }

    fun updateError(message: String) {
        _voiceState.value = VoiceState.Error(message)
    }

    /**
     * Marks a session ID as consumed so duplicate callbacks never re-execute.
     * Returns true if this session had not yet been consumed.
     */
    fun tryConsumeSession(sessionId: String): Boolean {
        if (sessionId != currentSessionId || sessionDispatched) {
            return false
        }
        sessionDispatched = true
        return true
    }

    private fun createListener(
        sessionId: String,
        languageTag: String,
        confirmBeforeExecute: Boolean
    ): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (sessionId == currentSessionId) {
                    _voiceState.value = VoiceState.Listening()
                }
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                if (sessionId == currentSessionId) {
                    val current = _voiceState.value
                    if (current is VoiceState.Listening) {
                        _voiceState.value = current.copy(rmsDb = rmsdB)
                    }
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (sessionId == currentSessionId) {
                    val current = _voiceState.value
                    val partial = (current as? VoiceState.Listening)?.partialTranscript.orEmpty()
                    _voiceState.value = VoiceState.Processing(partial)
                }
            }

            override fun onError(error: Int) {
                if (sessionId != currentSessionId || sessionDispatched) return
                when (error) {
                    SpeechRecognizer.ERROR_AUDIO ->
                        _voiceState.value = VoiceState.MicrophoneUnavailable
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        _voiceState.value = VoiceState.MicrophoneUnavailable
                    SpeechRecognizer.ERROR_NO_MATCH ->
                        _voiceState.value = VoiceState.NotRecognized("")
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        _voiceState.value = VoiceState.Error("No speech detected. Tap the microphone to try again.")
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                        _voiceState.value = VoiceState.OfflineModelUnavailable(languageTag)
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        _voiceState.value = VoiceState.Error("Network unavailable for cloud speech recognition.")
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                        _voiceState.value = VoiceState.Error("Speech recognizer is busy. Please try again.")
                    else ->
                        _voiceState.value = VoiceState.Error("Speech recognition error ($error). Please retry.")
                }
                destroyRecognizer()
            }

            override fun onResults(results: Bundle?) {
                if (sessionId != currentSessionId || sessionDispatched) return
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull()?.trim().orEmpty()
                if (transcript.isEmpty()) {
                    _voiceState.value = VoiceState.NotRecognized("")
                    destroyRecognizer()
                    return
                }

                when (val parsed = VoiceCommandParser.parse(transcript)) {
                    is VoiceCommandParser.ParseResult.Command -> {
                        _voiceState.value = VoiceState.CommandRecognized(
                            sessionId = sessionId,
                            transcript = transcript,
                            canonicalCommand = parsed.canonicalCommand,
                            requiresConfirmation = confirmBeforeExecute
                        )
                    }
                    is VoiceCommandParser.ParseResult.Unrecognized -> {
                        _voiceState.value = VoiceState.NotRecognized(transcript)
                    }
                }
                destroyRecognizer()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (sessionId != currentSessionId || sessionDispatched) return
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull()?.trim().orEmpty()
                val current = _voiceState.value
                if (current is VoiceState.Listening && partial.isNotEmpty()) {
                    _voiceState.value = current.copy(partialTranscript = partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    fun destroyRecognizer() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }
}
