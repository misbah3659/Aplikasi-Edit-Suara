package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MerduDarkColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = StudioObsidian,
    primaryContainer = AmberDeep,
    onPrimaryContainer = AmberGlow,
    secondary = MintCyan,
    onSecondary = StudioObsidian,
    secondaryContainer = MintDeep,
    onSecondaryContainer = MintCyan,
    tertiary = CoralRecord,
    onTertiary = CrispIvory,
    tertiaryContainer = CoralDeep,
    onTertiaryContainer = CoralRecord,
    background = StudioObsidian,
    onBackground = CrispIvory,
    surface = StudioDeepSlate,
    onSurface = CrispIvory,
    surfaceVariant = StudioSurface,
    onSurfaceVariant = SoftSilver,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioDeepSlate,
    surfaceContainer = StudioSurface,
    surfaceContainerHigh = StudioSurfaceElevated,
    outline = StudioBorder,
    outlineVariant = StudioBorder.copy(alpha = 0.55f),
    error = CoralRecord,
    onError = CrispIvory
)

private val MerduShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MerduStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MerduDarkColorScheme,
        typography = StudioTypography,
        shapes = MerduShapes,
        content = content
    )
}
