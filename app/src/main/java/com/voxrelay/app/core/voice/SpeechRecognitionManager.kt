package com.voxrelay.app.core.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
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
    private val handler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var currentSessionId: String? = null
    private var sessionDispatched = false
    private var terminalCallback = false
    private var started = false
    private var timeout: Runnable? = null
    private val _voiceState = MutableStateFlow<VoiceState>(VoiceState.Ready)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()
    private val _isUsingOfflineMode = MutableStateFlow(false)
    val isUsingOfflineMode: StateFlow<Boolean> = _isUsingOfflineMode.asStateFlow()

    fun isOnDeviceSupported(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

    fun isSystemRecognitionAvailable(): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    fun startListening(
        languageTag: String = "en-IN",
        preferOffline: Boolean = true,
        allowNetworkFallback: Boolean = false,
        confirmBeforeExecute: Boolean = false,
        forceSystem: Boolean = false,
        testOnly: Boolean = false
    ) {
        cancel()
        if (!BluetoothPermissions.hasAudioPermission(context)) {
            permissionDenied()
            return
        }
        ttsManager.stop()
        val offline = preferOffline && !forceSystem && isOnDeviceSupported()
        if (!offline && !allowNetworkFallback) {
            _voiceState.value = VoiceState.OfflineModelUnavailable(languageTag)
            return
        }
        if (!offline && !isSystemRecognitionAvailable()) {
            _voiceState.value = VoiceState.Error("No system speech service found. Enable or update your phone's speech recognition provider.")
            return
        }
        val id = UUID.randomUUID().toString()
        currentSessionId = id
        _isUsingOfflineMode.value = offline
        val intent = recognitionIntent(languageTag, offline)
        val recognizer = try {
            if (offline && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else SpeechRecognizer.createSpeechRecognizer(context)
        } catch (e: Exception) {
            if (offline && allowNetworkFallback && isSystemRecognitionAvailable()) {
                startListening(languageTag, false, true, confirmBeforeExecute, true, testOnly)
            } else {
                currentSessionId = null
                _voiceState.value = if (offline) VoiceState.OfflineModelUnavailable(languageTag)
                    else VoiceState.Error("Cannot initialize system speech recognition: ${e.javaClass.simpleName}.")
            }
            return
        }
        speechRecognizer = recognizer
        val fallback = {
            startListening(languageTag, false, true, confirmBeforeExecute, true, testOnly)
        }
        val canFallback = offline && allowNetworkFallback && isSystemRecognitionAvailable()
        recognizer.setRecognitionListener(createListener(id, languageTag, confirmBeforeExecute, offline, canFallback, fallback, testOnly))
        _voiceState.value = VoiceState.Processing("Preparing speech recognition…")

        fun launchRecognition() {
            if (currentSessionId != id || terminalCallback || started) return
            clearTimeout()
            started = true
            _voiceState.value = VoiceState.Listening()
            scheduleTimeout(20_000L) {
                if (currentSessionId == id && !terminalCallback) {
                    terminalCallback = true
                    destroyRecognizer()
                    _voiceState.value = VoiceState.Error("Speech recognition timed out. Tap the microphone or use system recognition.")
                }
            }
            try {
                recognizer.startListening(intent)
            } catch (e: Exception) {
                destroyRecognizer()
                if (canFallback) fallback()
                else _voiceState.value = VoiceState.Error("Cannot start speech recognition: ${e.javaClass.simpleName}.")
            }
        }

        if (offline && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            scheduleTimeout(2500L) { launchRecognition() }
            try {
                checkSupport(recognizer, intent, { installed, supported, pending ->
                    if (currentSessionId == id && !terminalCallback && !started) {
                        val missing = (supported + pending).any { languageMatches(it, languageTag) } &&
                            installed.none { languageMatches(it, languageTag) }
                        if (missing) {
                            clearTimeout()
                            destroyRecognizer()
                            if (canFallback) fallback()
                            else _voiceState.value = VoiceState.OfflineModelUnavailable(languageTag)
                        } else launchRecognition()
                    }
                }, { launchRecognition() })
            } catch (_: Exception) { launchRecognition() }
        } else launchRecognition()
    }

    @RequiresApi(33)
    private fun checkSupport(
        recognizer: SpeechRecognizer, intent: Intent,
        result: (List<String>, List<String>, List<String>) -> Unit,
        error: () -> Unit
    ) {
        recognizer.checkRecognitionSupport(intent, context.mainExecutor, object : RecognitionSupportCallback {
            override fun onSupportResult(support: RecognitionSupport) {
                result(support.installedOnDeviceLanguages, support.supportedOnDeviceLanguages, support.pendingOnDeviceLanguages)
            }
            override fun onError(errorCode: Int) { error() }
        })
    }

    private fun languageMatches(reported: String, selected: String): Boolean {
        val tag = reported.replace('_', '-')
        return tag.equals(selected, true) || tag.equals(selected.substringBefore('-'), true)
    }

    private fun recognitionIntent(language: String, offline: Boolean) =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            if (offline) putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }

    fun requestModelDownload(languageTag: String) {
        cancel()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !isOnDeviceSupported()) {
            _voiceState.value = VoiceState.Error("Model download is not supported here. Open speech settings or use system recognition.")
            return
        }
        try {
            val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.triggerModelDownload(recognitionIntent(languageTag, true))
            _voiceState.value = VoiceState.Notice("Model download requested for $languageTag. Follow any system prompts and retry after installation.")
        } catch (e: Exception) {
            destroyRecognizer()
            _voiceState.value = VoiceState.Error("Could not request model download: ${e.javaClass.simpleName}. Try speech settings.")
        }
    }

    fun permissionDenied() {
        cancel()
        _voiceState.value = VoiceState.MicrophoneUnavailable
    }

    fun cancel() {
        currentSessionId = null
        sessionDispatched = false
        terminalCallback = false
        started = false
        try { speechRecognizer?.cancel() } catch (_: Exception) {}
        destroyRecognizer()
        _isUsingOfflineMode.value = false
        _voiceState.value = VoiceState.Ready
    }

    fun resetToReady() = cancel()
    fun setBluetoothDisconnected() { _voiceState.value = VoiceState.BluetoothDisconnected }
    fun updateSending(transcript: String, command: String) { _voiceState.value = VoiceState.SendingCommand(transcript, command) }
    fun updateAcknowledged(transcript: String, command: String, response: String) { _voiceState.value = VoiceState.Acknowledged(transcript, command, response) }
    fun updateError(message: String) { _voiceState.value = VoiceState.Error(message) }

    fun tryConsumeSession(sessionId: String): Boolean {
        if (sessionId != currentSessionId || sessionDispatched || _voiceState.value !is VoiceState.CommandRecognized) return false
        sessionDispatched = true
        return true
    }

    private fun createListener(
        id: String, language: String, confirm: Boolean, offline: Boolean,
        canFallback: Boolean, fallback: () -> Unit, testOnly: Boolean
    ): RecognitionListener = object : RecognitionListener {
        private fun active() = id == currentSessionId && !terminalCallback && !sessionDispatched
        override fun onReadyForSpeech(params: Bundle?) {
            if (active()) _voiceState.value = VoiceState.Listening()
        }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {
            if (active()) {
                val state = _voiceState.value
                if (state is VoiceState.Listening) _voiceState.value = state.copy(rmsDb = rmsdB)
            }
        }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            if (active()) _voiceState.value = VoiceState.Processing((_voiceState.value as? VoiceState.Listening)?.partialTranscript.orEmpty())
        }
        override fun onError(error: Int) {
            if (!active()) return
            terminalCallback = true
            destroyRecognizer()
            android.util.Log.w("VoxRelaySpeech", "Speech error $error; language=$language; onDevice=$offline")
            if (canFallback && error in setOf(
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                    SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT
                )) {
                fallback()
                return
            }
            _voiceState.value = when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceState.MicrophoneUnavailable
                SpeechRecognizer.ERROR_AUDIO -> VoiceState.Error("Microphone audio error (3). Check microphone access and close other recording apps.")
                SpeechRecognizer.ERROR_NO_MATCH -> VoiceState.NotRecognized("")
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceState.Error("No speech detected (6). Tap the microphone to retry.")
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    if (offline) VoiceState.OfflineModelUnavailable(language)
                    else VoiceState.Error("System speech service does not support $language (error $error). Choose another language in Settings.")
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    VoiceState.Error("Speech service network error ($error). Check internet access.")
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> VoiceState.Error("Speech service is busy (8). Retry after closing other voice apps.")
                else -> VoiceState.Error("Speech service error ($error). Try system recognition or update your speech provider.")
            }
        }
        override fun onResults(results: Bundle?) {
            if (!active()) return
            terminalCallback = true
            val transcript = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
            destroyRecognizer()
            _voiceState.value = when {
                transcript.isEmpty() -> VoiceState.NotRecognized("")
                testOnly -> VoiceState.TestResult(transcript)
                else -> when (val parsed = VoiceCommandParser.parse(transcript)) {
                    is VoiceCommandParser.ParseResult.Command -> VoiceState.CommandRecognized(id, transcript, parsed.canonicalCommand, confirm)
                    is VoiceCommandParser.ParseResult.Unrecognized -> VoiceState.NotRecognized(transcript)
                }
            }
        }
        override fun onPartialResults(partialResults: Bundle?) {
            if (!active()) return
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
            val state = _voiceState.value
            if (state is VoiceState.Listening && partial.isNotEmpty()) _voiceState.value = state.copy(partialTranscript = partial)
        }
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun scheduleTimeout(ms: Long, action: () -> Unit) {
        clearTimeout()
        val task = Runnable { action() }
        timeout = task
        handler.postDelayed(task, ms)
    }

    private fun clearTimeout() {
        timeout?.let { handler.removeCallbacks(it) }
        timeout = null
    }

    fun destroyRecognizer() {
        clearTimeout()
        val previous = speechRecognizer
        speechRecognizer = null
        try { previous?.destroy() } catch (_: Exception) {}
    }
}
