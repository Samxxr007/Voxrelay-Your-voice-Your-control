package com.voxrelay.app.ui.screens.diagnostics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voxrelay.app.core.bluetooth.BluetoothProtocol
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.core.model.DiagnosticsEntry
import com.voxrelay.app.ui.components.ConnectionIndicator
import com.voxrelay.app.ui.theme.VoxTheme
import com.voxrelay.app.viewmodel.SettingsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.diagnosticsState.collectAsStateWithLifecycle()
    val colors = VoxTheme.colors
    val clipboard = LocalClipboardManager.current

    Scaffold(
        containerColor = colors.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary
                        )
                    }
                    Text(
                        text = "Diagnostics.",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary
                    )
                }
                Row {
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(viewModel.formatDiagnosticsReport()))
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copy diagnostics",
                            tint = colors.textPrimary
                        )
                    }
                    IconButton(onClick = { viewModel.clearDiagnostics() }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Clear logs",
                            tint = colors.textSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Metrics summary
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ConnectionIndicator(
                        connectionState = state.connectionState,
                        isDemoMode = state.isDemoMode
                    )
                    val addr = (state.connectionState as? ConnectionState.Connected)?.deviceAddress ?: "None"
                    Text("Device address: $addr", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    Text(
                        "Last ack latency: ${state.lastLatencyMs?.let { "${it} ms" } ?: "—"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        "Failed commands: ${state.failedCommandCount}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.failedCommandCount > 0) colors.error else colors.textPrimary
                    )
                    if (state.lastError != null) {
                        Text(
                            "Last error: ${state.lastError}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error
                        )
                    }
                    Text(
                        "Note: Firmware acknowledgements confirm command receipt by ESP32 GPIO logic, not physical bulb load verification.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Test command buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    BluetoothProtocol.CMD_ON to "on",
                    BluetoothProtocol.CMD_OFF to "off",
                    BluetoothProtocol.CMD_STATUS to "status",
                    BluetoothProtocol.CMD_BUZZER to "buzzer"
                ).forEach { (cmd, label) ->
                    OutlinedButton(
                        onClick = { viewModel.sendDiagnosticCommand(cmd) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "PROTOCOL LOG",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(state.logEntries, key = { it.id }) { entry ->
                    val t = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(entry.timestamp))
                    val dirColor = when (entry.direction) {
                        DiagnosticsEntry.Direction.OUTGOING -> colors.accent
                        DiagnosticsEntry.Direction.INCOMING -> colors.textPrimary
                        DiagnosticsEntry.Direction.ERROR -> colors.error
                        DiagnosticsEntry.Direction.INFO -> colors.textSecondary
                    }
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(
                            text = "[$t] ${entry.direction.name}: ${entry.message}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = dirColor
                        )
                        HorizontalDivider(
                            color = colors.border.copy(alpha = 0.4f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
