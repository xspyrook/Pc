package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val WorkstationDarkColorScheme = darkColorScheme(
    primary = CyanAccent,
    onPrimary = ObsidianBlack,
    primaryContainer = CharcoalElevated,
    onPrimaryContainer = CyanAccent,
    secondary = ElectricBlue,
    onSecondary = TextPrimary,
    secondaryContainer = CharcoalSurface,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldRunning,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = CharcoalBase,
    onSurface = TextPrimary,
    surfaceVariant = CharcoalSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = CharcoalBase,
    surfaceContainer = CharcoalSurface,
    surfaceContainerHigh = CharcoalElevated,
    outline = CharcoalBorder,
    outlineVariant = CharcoalElevated,
    error = CrimsonError,
    onError = TextPrimary
)

val WorkstationShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun PCEmulatorTheme(
    highContrastBlack: Boolean = true,
    content: @Composable () -> Unit
) {
    val scheme = if (highContrastBlack) {
        WorkstationDarkColorScheme
    } else {
        WorkstationDarkColorScheme.copy(
            background = CharcoalBase,
            surface = CharcoalSurface
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = Typography,
        shapes = WorkstationShapes,
        content = content
    )
}
