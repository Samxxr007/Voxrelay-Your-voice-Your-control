package com.voxrelay.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.voxrelay.app.core.model.ApplianceState
import com.voxrelay.app.ui.theme.VoxTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ApplianceCard(
    applianceState: ApplianceState,
    isConnected: Boolean,
    lastAckTimestamp: Long?,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = VoxTheme.colors
    val haptic = LocalHapticFeedback.current

    val isOn = when (applianceState) {
        is ApplianceState.On -> true
        is ApplianceState.CommandPending -> applianceState.previousState is ApplianceState.On
        is ApplianceState.CommandFailed -> applianceState.previousState is ApplianceState.On
        else -> false
    }

    val isPending = applianceState is ApplianceState.CommandPending
    val isStale = (applianceState as? ApplianceState.On)?.isStale == true ||
        (applianceState as? ApplianceState.Off)?.isStale == true

    val stateLabel = when (applianceState) {
        is ApplianceState.On -> if (applianceState.isStale) "ON (Stale)" else "ON"
        is ApplianceState.Off -> if (applianceState.isStale) "OFF (Stale)" else "OFF"
        is ApplianceState.CommandPending -> "Pending…"
        is ApplianceState.CommandFailed -> "Failed"
        ApplianceState.Unknown -> "Unknown"
    }

    val stateColor by animateColorAsState(
        targetValue = when {
            isPending -> colors.warning
            applianceState is ApplianceState.CommandFailed -> colors.error
            isOn && !isStale -> colors.accent
            else -> colors.textSecondary
        },
        animationSpec = tween(durationMillis = 200),
        label = "applianceStateColor"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isOn && isConnected && !isStale) colors.accent.copy(alpha = 0.45f) else colors.border,
        animationSpec = tween(durationMillis = 200),
        label = "cardBorderColor"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lightbulb,
                        contentDescription = "Main light",
                        tint = if (isOn && !isStale) colors.accent else colors.textSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = "Main light",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Relay 01 · GPIO 23",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                if (isPending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = colors.warning,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Switch(
                        checked = isOn,
                        onCheckedChange = { targetOn ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggle(targetOn)
                        },
                        enabled = isConnected && !isPending,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent,
                            uncheckedThumbColor = colors.textSecondary,
                            uncheckedTrackColor = colors.elevatedSurface,
                            uncheckedBorderColor = colors.border
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = stateLabel,
                    style = MaterialTheme.typography.displayLarge,
                    color = stateColor
                )

                Column(horizontalAlignment = Alignment.End) {
                    if (applianceState is ApplianceState.CommandFailed) {
                        Text(
                            text = applianceState.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error
                        )
                    } else if (lastAckTimestamp != null) {
                        val timeFormatted = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            .format(Date(lastAckTimestamp))
                        Text(
                            text = if (isStale) "Last ack $timeFormatted (stale)" else "Controller ack $timeFormatted",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    } else {
                        Text(
                            text = "Awaiting controller sync",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}
