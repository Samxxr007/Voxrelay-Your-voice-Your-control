package com.voxrelay.app.ui.screens.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voxrelay.app.data.preferences.ThemeMode
import com.voxrelay.app.ui.theme.VoxTheme
import com.voxrelay.app.viewmodel.ActivityViewModel
import com.voxrelay.app.viewmodel.SettingsViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onOpenDiagnostics: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    activityViewModel: ActivityViewModel = hiltViewModel()
) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val colors = VoxTheme.colors
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "PREFERENCES",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Text(
            text = "Settings.",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.textPrimary
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Appearance
        SectionLabel("APPEARANCE")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeMode.entries.forEach { mode ->
                val selected = settings.themeMode == mode
                Surface(
                    onClick = { viewModel.setThemeMode(mode) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) colors.accent.copy(alpha = 0.16f) else colors.surface,
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.border)
                ) {
                    Text(
                        text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selected) colors.accent else colors.textPrimary,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                    )
                }
            }
        }

        SectionDivider()

        // Voice
        SectionLabel("VOICE")
        Text(
            text = "Recognition language",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("en-IN" to "English (IN)", "en-US" to "English (US)", "en-GB" to "English (UK)").forEach { (tag, label) ->
                val selected = settings.recognitionLanguage == tag
                Surface(
                    onClick = { viewModel.setRecognitionLanguage(tag) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) colors.accent.copy(alpha = 0.16f) else colors.surface,
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.border)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selected) colors.accent else colors.textPrimary,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        SettingSwitchRow(
            title = "Prefer offline recognition",
            subtitle = "Use on-device speech model when available",
            checked = settings.preferOfflineRecognition,
            onCheckedChange = viewModel::setPreferOffline
        )
        SettingSwitchRow(
            title = "Allow network fallback",
            subtitle = "Use online speech service if offline model is missing (requires internet)",
            checked = settings.allowNetworkFallback,
            onCheckedChange = viewModel::setAllowNetworkFallback
        )
        SettingSwitchRow(
            title = "Spoken confirmations (TTS)",
            subtitle = "Announce controller acknowledgements aloud",
            checked = settings.spokenConfirmations,
            onCheckedChange = viewModel::setSpokenConfirmations
        )
        SettingSwitchRow(
            title = "Confirm before executing",
            subtitle = "Ask confirmation after recognizing a voice command",
            checked = settings.confirmBeforeExecuting,
            onCheckedChange = viewModel::setConfirmBeforeExecuting
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Speech rate: ${"%.1f".format(settings.speechRate)}x",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary
        )
        Slider(
            value = settings.speechRate,
            onValueChange = { viewModel.setSpeechRate((it * 10f).roundToInt() / 10f) },
            valueRange = 0.6f..1.6f,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.border
            )
        )

        SectionDivider()

        // Connectivity
        SectionLabel("CONNECTIVITY")
        SettingSwitchRow(
            title = "Automatic reconnection",
            subtitle = "Retry up to 3 times if Bluetooth drops unexpectedly",
            checked = settings.autoReconnect,
            onCheckedChange = viewModel::setAutoReconnect
        )
        SettingSwitchRow(
            title = "Remember last controller",
            subtitle = "Auto-connect to the last paired controller on launch",
            checked = settings.rememberLastController,
            onCheckedChange = viewModel::setRememberLastController
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Connection timeout: ${settings.connectionTimeoutSec}s",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary
        )
        Slider(
            value = settings.connectionTimeoutSec.toFloat(),
            onValueChange = { viewModel.setConnectionTimeoutSec(it.roundToInt()) },
            valueRange = 5f..25f,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.border
            )
        )
        SettingActionRow(
            title = "Open system Bluetooth settings",
            subtitle = "Pair or manage SmartHome360",
            onClick = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        )

        SectionDivider()

        // Hardware
        SectionLabel("HARDWARE")
        InfoRow("Controller", "DOIT ESP32 DevKit V1")
        InfoRow("Bluetooth protocol", "Bluetooth Classic SPP (RFCOMM)")
        InfoRow("Relay GPIO", "GPIO 23")
        InfoRow("Buzzer GPIO", "GPIO 22")
        SettingActionRow(
            title = "Test buzzer",
            subtitle = "Send 'buzzer' command to controller",
            onClick = { viewModel.testBuzzer() }
        )

        SectionDivider()

        // Privacy
        SectionLabel("PRIVACY")
        Text(
            text = "VoxRelay stores all command history and preferences locally on your device. No analytics, cloud storage, or account is used. Manual Bluetooth controls work completely offline.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        SettingActionRow(
            title = "Clear local activity history",
            subtitle = "Delete all recorded command events",
            onClick = { showClearDialog = true }
        )

        SectionDivider()

        // Developer & Demo Mode
        SectionLabel("DEVELOPER & DIAGNOSTICS")
        SettingSwitchRow(
            title = "Demo mode (simulated ESP32)",
            subtitle = "Explicitly simulate SmartHome360 responses when hardware is unavailable",
            checked = settings.demoModeEnabled,
            onCheckedChange = viewModel::setDemoModeEnabled
        )
        SettingActionRow(
            title = "Developer diagnostics",
            subtitle = "Live logs, acknowledgement latency, and test commands",
            onClick = onOpenDiagnostics
        )

        SectionDivider()

        // About
        SectionLabel("ABOUT")
        InfoRow("Application", "VoxRelay v1.0.1")
        InfoRow("Tagline", "Your voice. Your control.")
        InfoRow("Platform", "Kotlin + Jetpack Compose + Material 3")
        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = colors.surface,
            title = { Text("Clear activity history?", color = colors.textPrimary) },
            text = { Text("This permanently removes all stored command records.", color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    activityViewModel.clearAll()
                    showClearDialog = false
                }) {
                    Text("Clear", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    val colors = VoxTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = colors.textSecondary,
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
private fun SectionDivider() {
    val colors = VoxTheme.colors
    Spacer(modifier = Modifier.height(16.dp))
    HorizontalDivider(color = colors.border, thickness = 0.5.dp)
    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = VoxTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surface,
                uncheckedBorderColor = colors.border
            )
        )
    }
}

@Composable
private fun SettingActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = VoxTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = colors.textSecondary
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = VoxTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
    }
}
