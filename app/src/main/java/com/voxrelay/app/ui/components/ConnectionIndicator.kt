package com.voxrelay.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.voxrelay.app.core.model.ConnectionState
import com.voxrelay.app.ui.theme.VoxTheme

@Composable
fun ConnectionIndicator(
    connectionState: ConnectionState,
    isDemoMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = VoxTheme.colors
    val (dotColor, icon, label) = when (connectionState) {
        is ConnectionState.Connected -> Triple(
            colors.accent,
            Icons.Outlined.BluetoothConnected,
            "Connected · ${connectionState.deviceName}"
        )
        is ConnectionState.Connecting -> Triple(
            colors.warning,
            Icons.Outlined.Bluetooth,
            "Connecting to ${connectionState.deviceName}…"
        )
        is ConnectionState.Reconnecting -> Triple(
            colors.warning,
            Icons.Outlined.Sync,
            "Reconnecting (${connectionState.attempt}/${connectionState.maxAttempts})…"
        )
        is ConnectionState.Failed -> Triple(
            colors.error,
            Icons.Outlined.ErrorOutline,
            "Connection failed"
        )
        ConnectionState.Disconnected -> Triple(
            colors.textSecondary,
            Icons.Outlined.BluetoothDisabled,
            "Disconnected"
        )
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = dotColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary
        )
        if (isDemoMode) {
            Text(
                text = "DEMO",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.warning)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
