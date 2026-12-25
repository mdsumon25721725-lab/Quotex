package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val QChartDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = TextPrimary,
    primaryContainer = ElectricBlueContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = BullGreen,
    onSecondary = ObsidianBg,
    secondaryContainer = BullGreenContainer,
    onSecondaryContainer = BullGreen,
    tertiary = AmberGold,
    onTertiary = ObsidianBg,
    tertiaryContainer = AmberGoldContainer,
    onTertiaryContainer = AmberGold,
    error = BearRed,
    onError = TextPrimary,
    errorContainer = BearRedContainer,
    onErrorContainer = BearRed,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHigher,
    surfaceContainerHighest = ObsidianBorder,
    outline = ObsidianBorder,
    outlineVariant = ObsidianGridLine
)

val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun QChartTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = QChartDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
