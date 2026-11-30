package com.voxrelay.app.ui.screens.devices

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voxrelay.app.core.bluetooth.BluetoothPermissions
import com.voxrelay.app.core.model.BluetoothDeviceItem
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.ui.components.ConnectionIndicator
import com.voxrelay.app.ui.components.EmptyState
import com.voxrelay.app.ui.components.PrimaryButton
import com.voxrelay.app.ui.components.SecondaryButton
import com.voxrelay.app.ui.theme.VoxTheme
import com.voxrelay.app.viewmodel.DevicesViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DevicesScreen(
    viewModel: DevicesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = VoxTheme.colors
    val context = LocalContext.current
    var renameTarget by remember { mutableStateOf<BluetoothDeviceItem?>(null) }
    var nicknameInput by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshDevices()
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDevices()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CONTROLLERS",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "Devices.",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary
                )
            }
            IconButton(onClick = { viewModel.refreshDevices() }) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Refresh devices",
                    tint = colors.textPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Active connection summary card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                ConnectionIndicator(
                    connectionState = uiState.connectionState,
                    isDemoMode = uiState.isDemoMode
                )

                val connected = uiState.connectionState as? ConnectionState.Connected
                if (connected != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Address: ${connected.deviceAddress}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                uiState.lastConnectedTimestamp?.let { ts ->
                    val t = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ts))
                    Text(
                        text = "Last connected: $t",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                uiState.lastAckTimestamp?.let { ts ->
                    val t = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ts))
                    Text(
                        text = "Last controller ack: $t",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                if (uiState.connectionState is ConnectionState.Failed) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = (uiState.connectionState as ConnectionState.Failed).reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error
                    )
                }

                if (connected != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    SecondaryButton(
                        text = "Disconnect",
                        onClick = { viewModel.disconnect() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (!uiState.isBluetoothSupported && !uiState.isDemoMode) {
            EmptyState(
                icon = Icons.Outlined.Bluetooth,
                title = "Bluetooth unavailable",
                description = "This device does not support Bluetooth Classic hardware."
            )
        } else if (!uiState.hasPermissions && !uiState.isDemoMode) {
            PrimaryButton(
                text = "Grant Bluetooth permissions",
                onClick = { permissionLauncher.launch(BluetoothPermissions.requiredPermissions()) },
                modifier = Modifier.fillMaxWidth()
            )
        } else if (!uiState.isBluetoothEnabled && !uiState.isDemoMode) {
            PrimaryButton(
                text = "Enable Bluetooth",
                onClick = {
                    enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PAIRED DEVICES",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }) {
                    Text("System settings", color = colors.accent)
                }
            }

            if (uiState.pairedDevices.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.Bluetooth,
                    title = "No paired devices",
                    description = "Pair SmartHome360 in Android Bluetooth settings, then tap Refresh."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiState.pairedDevices, key = { it.address }) { device ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    device.isConnected -> colors.accent
                                    device.isPreferred -> colors.accent.copy(alpha = 0.4f)
                                    else -> colors.border
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (device.isConnected) Icons.Outlined.BluetoothConnected else Icons.Outlined.Bluetooth,
                                    contentDescription = null,
                                    tint = if (device.isConnected || device.isPreferred) colors.accent else colors.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = device.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = if (device.nickname != null) "${device.name} · ${device.address}" else device.address,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                    if (device.isPreferred) {
                                        Text(
                                            text = "Preferred ESP32 controller",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.accent
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    renameTarget = device
                                    nicknameInput = device.nickname.orEmpty()
                                }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Set local nickname",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (device.isConnected) {
                                    SecondaryButton(
                                        text = "Disconnect",
                                        onClick = { viewModel.disconnect() }
                                    )
                                } else {
                                    PrimaryButton(
                                        text = "Connect",
                                        onClick = { viewModel.connect(device.address) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { device ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "Local nickname",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Renames '${device.name}' inside VoxRelay only. Does not modify ESP32 Bluetooth name.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    OutlinedTextField(
                        value = nicknameInput,
                        onValueChange = { nicknameInput = it },
                        singleLine = true,
                        label = { Text("Nickname") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameDevice(device.address, nicknameInput)
                    renameTarget = null
                }) {
                    Text("Save", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}
