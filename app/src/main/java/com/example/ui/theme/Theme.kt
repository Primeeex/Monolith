package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MonolithDarkColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = AmberOnPrimary,
    primaryContainer = AmberPrimaryContainer,
    onPrimaryContainer = AmberPrimary,
    secondary = SageSecondary,
    onSecondary = SageOnSecondary,
    secondaryContainer = SageContainer,
    onSecondaryContainer = SageSecondary,
    tertiary = SteelTertiary,
    onTertiary = ObsidianCanvas,
    tertiaryContainer = SteelContainer,
    onTertiaryContainer = SteelTertiary,
    background = ObsidianCanvas,
    onBackground = IvoryText,
    surface = ObsidianSurface,
    onSurface = IvoryText,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = SlateTextSecondary,
    outline = ObsidianCardBorder,
    outlineVariant = ObsidianOutlineSubtle,
    error = CoralDanger,
    onError = CoralOnError,
    errorContainer = CoralContainer,
    onErrorContainer = CoralDanger
)

private val MonolithShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MonolithTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MonolithDarkColorScheme,
        typography = MonolithTypography,
        shapes = MonolithShapes,
        content = content
    )
}
