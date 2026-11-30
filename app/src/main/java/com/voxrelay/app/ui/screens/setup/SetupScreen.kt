package com.voxrelay.app.ui.screens.setup

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voxrelay.app.core.bluetooth.BluetoothPermissions
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.ui.components.PrimaryButton
import com.voxrelay.app.ui.components.SecondaryButton
import com.voxrelay.app.ui.theme.VoxTheme
import com.voxrelay.app.viewmodel.DevicesViewModel

@Composable
fun SetupScreen(
    onSetupComplete: () -> Unit,
    viewModel: DevicesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = VoxTheme.colors
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshDevices()
    }

    Scaffold(
        containerColor = colors.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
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
                TextButton(onClick = {
                    viewModel.completeFirstLaunchSetup()
                    onSetupComplete()
                }) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Clean vector controller illustration
            val accentColor = colors.accent
            val borderColor = colors.border
            val surfaceColor = colors.surface
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
            ) {
                val w = 120.dp.toPx()
                val h = 72.dp.toPx()
                val left = (size.width - w) / 2f
                val top = (size.height - h) / 2f
                drawRoundRect(
                    color = surfaceColor,
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
                // Status LED
                drawCircle(
                    color = accentColor,
                    radius = 4.dp.toPx(),
                    center = Offset(left + 18.dp.toPx(), top + 20.dp.toPx())
                )
                // Pin traces
                for (i in 0..4) {
                    val x = left + 22.dp.toPx() + i * 18.dp.toPx()
                    drawLine(
                        color = borderColor,
                        start = Offset(x, top + h),
                        end = Offset(x, top + h + 10.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Connect your controller.",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "VoxRelay communicates directly with your ESP32 over Bluetooth Classic SPP. Pair with SmartHome360 in Android Bluetooth settings, then select it below.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary
            )

            Spacer(modifier = Modifier.height(24.dp))

            PrimaryButton(
                text = if (uiState.hasPermissions) "Find my controller" else "Grant Bluetooth permission",
                onClick = {
                    if (!uiState.hasPermissions) {
                        permissionLauncher.launch(BluetoothPermissions.requiredPermissions())
                    } else {
                        viewModel.refreshDevices()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            SecondaryButton(
                text = "Open Bluetooth settings",
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (uiState.hasPermissions && uiState.pairedDevices.isNotEmpty()) {
                Text(
                    text = "PAIRED CONTROLLERS",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.pairedDevices, key = { it.address }) { device ->
                        Surface(
                            onClick = {
                                viewModel.connect(device.address)
                                viewModel.completeFirstLaunchSetup()
                                onSetupComplete()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface,
                            border = BorderStroke(
                                1.dp,
                                if (device.isPreferred) colors.accent.copy(alpha = 0.5f) else colors.border
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bluetooth,
                                    contentDescription = null,
                                    tint = if (device.isPreferred) colors.accent else colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = device.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = device.address,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                }
                                if (device.isPreferred) {
                                    Text(
                                        text = "ESP32",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accent
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
                if (uiState.connectionState is ConnectionState.Connected) {
                    PrimaryButton(
                        text = "Continue to Home",
                        onClick = {
                            viewModel.completeFirstLaunchSetup()
                            onSetupComplete()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
