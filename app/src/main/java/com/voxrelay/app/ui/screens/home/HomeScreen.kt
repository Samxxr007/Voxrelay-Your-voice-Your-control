package com.voxrelay.app.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.ui.components.ActivityRow
import com.voxrelay.app.ui.components.ApplianceCard
import com.voxrelay.app.ui.components.ConnectionIndicator
import com.voxrelay.app.ui.components.EmptyState
import com.voxrelay.app.ui.components.VoiceButton
import com.voxrelay.app.ui.theme.VoxTheme
import com.voxrelay.app.viewmodel.HomeViewModel

@Composable
fun HomeScreen(
    onNavigateToVoice: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToActivity: () -> Unit,
    onNavigateToDevices: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = VoxTheme.colors
    val isConnected = uiState.connectionState is ConnectionState.Connected
    var showTimerDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Top bar: wordmark left, settings icon right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "voxrelay.",
                style = MaterialTheme.typography.titleMedium,
                color = colors.accent
            )
            IconButton(onClick = onNavigateToSettings) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = colors.textPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // YOUR SPACE + Home.
        Text(
            text = "YOUR SPACE",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Home.",
            style = MaterialTheme.typography.displayLarge,
            color = colors.textPrimary
        )

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            onClick = onNavigateToDevices,
            color = colors.background
        ) {
            ConnectionIndicator(
                connectionState = uiState.connectionState,
                isDemoMode = uiState.isDemoMode
            )
        }

        if (uiState.statusMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = uiState.statusMessage.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.warning
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Main appliance panel
        ApplianceCard(
            applianceState = uiState.applianceState,
            isConnected = isConnected,
            lastAckTimestamp = uiState.lastAckTimestamp,
            onToggle = { targetOn -> viewModel.toggleAppliance(targetOn) }
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Prominent Voice Control button
        VoiceButton(onClick = onNavigateToVoice)

        Spacer(modifier = Modifier.height(24.dp))

        // Quick actions
        Text(
            text = "QUICK ACTIONS",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { viewModel.refreshStatus() },
                enabled = isConnected,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.border)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    tint = if (isConnected) colors.textPrimary else colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "Refresh status",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isConnected) colors.textPrimary else colors.textSecondary
                )
            }

            OutlinedButton(
                onClick = { viewModel.testBuzzer() },
                enabled = isConnected,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.border)
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = if (isConnected) colors.textPrimary else colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "Test buzzer",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isConnected) colors.textPrimary else colors.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Optional foreground Auto-Off Timer
        Surface(
            onClick = {
                if (uiState.autoOffTimer.isActive) {
                    viewModel.cancelAutoOffTimer()
                } else if (isConnected) {
                    showTimerDialog = true
                }
            },
            shape = RoundedCornerShape(12.dp),
            color = colors.secondaryBackground,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = if (uiState.autoOffTimer.isActive) colors.accent else colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (uiState.autoOffTimer.isActive) {
                                val min = uiState.autoOffTimer.remainingSeconds / 60
                                val sec = uiState.autoOffTimer.remainingSeconds % 60
                                "Auto-off in %02d:%02d".format(min, sec)
                            } else {
                                "Foreground auto-off timer"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (!isConnected) {
                                "Unavailable while disconnected"
                            } else if (uiState.autoOffTimer.isActive) {
                                "Tap to cancel (requires app open)"
                            } else {
                                "Schedule off command while app stays open"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider(color = colors.border, thickness = 0.5.dp)
        Spacer(modifier = Modifier.height(16.dp))

        // Recent activity
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "RECENT ACTIVITY",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            TextButton(onClick = onNavigateToActivity) {
                Text(
                    text = "View all",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.accent
                )
            }
        }

        if (uiState.recentActivity.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.History,
                title = "No commands yet",
                description = "Your voice and manual commands will appear here."
            )
        } else {
            uiState.recentActivity.forEachIndexed { index, event ->
                ActivityRow(
                    event = event,
                    showDivider = index < uiState.recentActivity.lastIndex
                )
            }
        }
    }

    if (showTimerDialog) {
        AlertDialog(
            onDismissRequest = { showTimerDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "Auto-off timer",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sends 'off' when countdown finishes. Only runs while VoxRelay stays open in the foreground.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    listOf(1, 5, 15, 30).forEach { minutes ->
                        OutlinedButton(
                            onClick = {
                                viewModel.startAutoOffTimer(minutes)
                                showTimerDialog = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Text(
                                text = "$minutes minute${if (minutes > 1) "s" else ""}",
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showTimerDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}
