package com.roverfleet.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.roverfleet.app.model.RoverType

fun accentForRover(rover: RoverType): Color = when (rover) {
    RoverType.ROVER_2WD -> SharpOrange
    RoverType.MECANUM -> ElectricViolet
}

fun accentSoftForRover(rover: RoverType): Color = when (rover) {
    RoverType.ROVER_2WD -> SharpOrangeSoft
    RoverType.MECANUM -> ElectricVioletSoft
}

private val SereneDarkScheme = darkColorScheme(
    primary = SharpOrange,
    onPrimary = VoidMist,
    primaryContainer = DeepFjord,
    onPrimaryContainer = MistWhite,
    secondary = ElectricViolet,
    onSecondary = VoidMist,
    background = VoidMist,
    onBackground = MistWhite,
    surface = FjordNight,
    onSurface = MistWhite,
    surfaceVariant = DeepFjord,
    onSurfaceVariant = CloudSlate,
    outline = MistBorderTop,
    error = CoralCrimson,
    onError = VoidMist,
)

@Composable
fun AetherRoverTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SereneDarkScheme,
        typography = Typography,
        content = content,
    )
}
