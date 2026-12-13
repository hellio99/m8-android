package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RigDarkColorScheme = darkColorScheme(
    primary = RigColors.FmCyan,
    onPrimary = RigColors.ObsidianBg,
    primaryContainer = RigColors.SurfaceWell,
    onPrimaryContainer = RigColors.FmCyan,
    secondary = RigColors.M8Amber,
    onSecondary = RigColors.ObsidianBg,
    secondaryContainer = RigColors.SurfaceWell,
    onSecondaryContainer = RigColors.M8Amber,
    tertiary = RigColors.SmkEmerald,
    onTertiary = RigColors.ObsidianBg,
    tertiaryContainer = RigColors.SurfaceWell,
    onTertiaryContainer = RigColors.SmkEmerald,
    background = RigColors.ObsidianBg,
    onBackground = RigColors.TextPrimary,
    surface = RigColors.ChassisPanel,
    onSurface = RigColors.TextPrimary,
    surfaceVariant = RigColors.SurfaceCard,
    onSurfaceVariant = RigColors.TextSecondary,
    outline = RigColors.BorderHairline,
    outlineVariant = RigColors.BorderBright,
    error = RigColors.DangerRed,
    onError = RigColors.ObsidianBg
)

private val RigShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp)
)

@Composable
fun Fm8RigTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RigDarkColorScheme,
        typography = RigTypography,
        shapes = RigShapes,
        content = content
    )
}
