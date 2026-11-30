package com.voxrelay.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val VoxRelayShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),   // Buttons: 12dp
    large = RoundedCornerShape(14.dp),    // Cards: 14dp
    extraLarge = RoundedCornerShape(14.dp)
)
