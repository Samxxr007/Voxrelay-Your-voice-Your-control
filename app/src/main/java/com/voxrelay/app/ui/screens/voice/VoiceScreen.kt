package com.voxrelay.app.ui.screens.voice

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voxrelay.app.core.bluetooth.BluetoothPermissions
import com.voxrelay.app.core.model.VoiceState
import com.voxrelay.app.ui.components.PrimaryButton
import com.voxrelay.app.ui.components.SecondaryButton
import com.voxrelay.app.ui.theme.VoxTheme
import com.voxrelay.app.viewmodel.VoiceViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceScreen(
    onClose: () -> Unit,
    viewModel: VoiceViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = VoxTheme.colors
    val context = LocalContext.current

    var testing by remember { mutableStateOf(false) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startListening(testOnly = testing)
        } else {
            viewModel.permissionDenied()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.cancelListening() }
    }

    LaunchedEffect(Unit) {
        if (BluetoothPermissions.hasAudioPermission(context)) {
            viewModel.startListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val voiceState = uiState.voiceState

    val heading = when (voiceState) {
        is VoiceState.Listening -> "I'm listening."
        is VoiceState.Processing -> "Processing…"
        is VoiceState.CommandRecognized -> "Confirm command."
        is VoiceState.SendingCommand -> "Sending…"
        is VoiceState.Acknowledged -> "Done."
        is VoiceState.NotRecognized -> "Not recognized."
        is VoiceState.MicrophoneUnavailable -> "Microphone unavailable."
        is VoiceState.OfflineModelUnavailable -> "Offline model needed."
        is VoiceState.BluetoothDisconnected -> "Controller disconnected."
        is VoiceState.Error -> "Something went wrong."
        is VoiceState.TestResult -> "Microphone works."
        is VoiceState.Notice -> "Speech setup."
        VoiceState.Ready -> "Tap to speak."
    }

    Scaffold(
        containerColor = colors.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimal header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.selectedLanguage} · ${if (uiState.isUsingOfflineMode) "On-device" else "System"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                IconButton(onClick = {
                    viewModel.cancelListening()
                    onClose()
                }) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = colors.textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = heading,
                style = MaterialTheme.typography.displayLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.weight(1f))

            // Central microphone button with subtle concentric rings
            val isListening = voiceState is VoiceState.Listening
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(180.dp)
            ) {
                if (isListening) {
                    Box(
                        modifier = Modifier
                            .size(172.dp)
                            .clip(CircleShape)
                            .border(1.dp, colors.accent.copy(alpha = 0.25f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .clip(CircleShape)
                            .border(1.dp, colors.accent.copy(alpha = 0.45f), CircleShape)
                    )
                }
                Surface(
                    onClick = {
                        testing = false
                        if (isListening || voiceState is VoiceState.Processing) {
                            viewModel.cancelListening()
                        } else if (BluetoothPermissions.hasAudioPermission(context)) {
                            viewModel.startListening()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    shape = CircleShape,
                    enabled = voiceState !is VoiceState.SendingCommand,
                    color = if (isListening) colors.accent else colors.surface,
                    border = BorderStroke(1.5.dp, colors.accent),
                    modifier = Modifier.size(92.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isListening) Icons.Outlined.Stop else Icons.Outlined.Mic,
                            contentDescription = if (isListening) "Stop listening" else "Start listening",
                            tint = if (isListening) colors.onAccent else colors.accent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }

            // Live RMS waveform bars ONLY while actively listening
            if (voiceState is VoiceState.Listening) {
                Spacer(modifier = Modifier.height(16.dp))
                val normalized = ((voiceState.rmsDb + 2f) / 12f).coerceIn(0.15f, 1f)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(36.dp)
                ) {
                    val multipliers = listOf(0.4f, 0.7f, 1.0f, 0.85f, 0.5f, 0.9f, 0.6f)
                    multipliers.forEach { mult ->
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height((32f * normalized * mult).dp.coerceAtLeast(6.dp))
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.accent)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Transcript & state feedback area
            when (voiceState) {
                is VoiceState.Listening -> {
                    Text(
                        text = voiceState.partialTranscript.ifBlank { "Speak a command…" },
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                }
                is VoiceState.Processing -> {
                    Text(
                        text = voiceState.transcript.ifBlank { "Processing speech…" },
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
                is VoiceState.CommandRecognized -> {
                    Text(
                        text = "\"${voiceState.transcript}\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Command: ${voiceState.canonicalCommand.uppercase()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.accent
                    )
                    if (voiceState.requiresConfirmation) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SecondaryButton(
                                text = "Cancel",
                                onClick = { viewModel.cancelListening() }
                            )
                            PrimaryButton(
                                text = "Send ${voiceState.canonicalCommand}",
                                onClick = {
                                    viewModel.confirmCommand(
                                        voiceState.sessionId,
                                        voiceState.transcript,
                                        voiceState.canonicalCommand
                                    )
                                }
                            )
                        }
                    }
                }
                is VoiceState.SendingCommand -> {
                    Text(
                        text = "Sending '${voiceState.canonicalCommand}' to ESP32…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.warning,
                        textAlign = TextAlign.Center
                    )
                }
                is VoiceState.Acknowledged -> {
                    Text(
                        text = "\"${voiceState.transcript}\"",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Controller acknowledged: ${voiceState.response}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.accent,
                        textAlign = TextAlign.Center
                    )
                }
                is VoiceState.NotRecognized -> {
                    if (voiceState.transcript.isNotBlank()) {
                        Text(
                            text = "Heard: \"${voiceState.transcript}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = "Command not recognized. Try saying 'Turn on the light'.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.error,
                        textAlign = TextAlign.Center
                    )
                }
                is VoiceState.OfflineModelUnavailable -> {
                    Text(
                        text = "On-device recognition for ${voiceState.languageTag} is unavailable. The service or language model may be missing.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.warning,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton(text = "Download model", onClick = { viewModel.requestModelDownload() })
                        SecondaryButton(
                            text = "Speech settings",
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
                                }
                            }
                        )
                        PrimaryButton(
                            text = "Use system recognition",
                            onClick = { viewModel.enableNetworkFallbackAndRetry() }
                        )
                    }
                }
                is VoiceState.MicrophoneUnavailable -> {
                    Text(
                        text = "Microphone permission is required for voice commands.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.error,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    PrimaryButton(
                        text = "Grant microphone access",
                        onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    )
                    SecondaryButton(text = "App permission settings", onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + context.packageName))) }
                    })
                }
                is VoiceState.BluetoothDisconnected -> {
                    Text(
                        text = "Bluetooth is disconnected. Connect to your controller first.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.error,
                        textAlign = TextAlign.Center
                    )
                }
                is VoiceState.Error -> {
                    Text(
                        text = voiceState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.error,
                        textAlign = TextAlign.Center
                    )
                }
                is VoiceState.TestResult -> Text("Heard: ${voiceState.transcript}. No hardware command sent.", color = colors.accent, textAlign = TextAlign.Center)
                is VoiceState.Notice -> Text(voiceState.message, color = colors.textSecondary, textAlign = TextAlign.Center)
                VoiceState.Ready -> Unit
            }

            Spacer(modifier = Modifier.weight(1f))

            if (voiceState !is VoiceState.Listening && voiceState !is VoiceState.Processing &&
                voiceState !is VoiceState.SendingCommand && voiceState !is VoiceState.CommandRecognized) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(text = "Test microphone", onClick = {
                        testing = true
                        if (BluetoothPermissions.hasAudioPermission(context)) viewModel.testMicrophone()
                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    })
                    if (voiceState is VoiceState.Error || voiceState is VoiceState.NotRecognized) {
                        SecondaryButton(text = "Use system recognition", onClick = {
                            // Explicitly opt in to the system provider, which may use internet.
                            testing = false
                            viewModel.enableNetworkFallbackAndRetry()
                        })
                    }
                }
                Text("System recognition may use internet.", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            }

            // Selectable example commands
            Text(
                text = "EXAMPLE COMMANDS",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(
                    "Turn on the light",
                    "Turn off the light",
                    "Is the light on?",
                    "Test buzzer"
                ).forEach { phrase ->
                    Surface(
                        onClick = { viewModel.executeExamplePhrase(phrase) },
                        enabled = voiceState !is VoiceState.SendingCommand,
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = phrase,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
