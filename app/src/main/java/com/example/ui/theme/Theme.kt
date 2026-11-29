package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.SoundscapeType

private val ObsidianColorScheme = darkColorScheme(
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

private val RainColorScheme = darkColorScheme(
    primary = RainPrimary,
    onPrimary = RainOnPrimary,
    primaryContainer = RainPrimaryContainer,
    onPrimaryContainer = RainPrimary,
    secondary = RainSecondary,
    onSecondary = RainOnSecondary,
    secondaryContainer = RainSecondaryContainer,
    onSecondaryContainer = RainSecondary,
    tertiary = RainTertiary,
    onTertiary = RainCanvas,
    tertiaryContainer = RainTertiaryContainer,
    onTertiaryContainer = RainTertiary,
    background = RainCanvas,
    onBackground = IvoryText,
    surface = RainSurface,
    onSurface = IvoryText,
    surfaceVariant = RainElevated,
    onSurfaceVariant = RainTextSecondary,
    outline = RainBorder,
    outlineVariant = RainOutlineSubtle,
    error = CoralDanger,
    onError = CoralOnError,
    errorContainer = CoralContainer,
    onErrorContainer = CoralDanger
)

private val ForestColorScheme = darkColorScheme(
    primary = ForestPrimary,
    onPrimary = ForestOnPrimary,
    primaryContainer = ForestPrimaryContainer,
    onPrimaryContainer = ForestPrimary,
    secondary = ForestSecondary,
    onSecondary = ForestOnSecondary,
    secondaryContainer = ForestSecondaryContainer,
    onSecondaryContainer = ForestSecondary,
    tertiary = ForestTertiary,
    onTertiary = ForestCanvas,
    tertiaryContainer = ForestTertiaryContainer,
    onTertiaryContainer = ForestTertiary,
    background = ForestCanvas,
    onBackground = IvoryText,
    surface = ForestSurface,
    onSurface = IvoryText,
    surfaceVariant = ForestElevated,
    onSurfaceVariant = ForestTextSecondary,
    outline = ForestBorder,
    outlineVariant = ForestOutlineSubtle,
    error = CoralDanger,
    onError = CoralOnError,
    errorContainer = CoralContainer,
    onErrorContainer = CoralDanger
)

private val WhiteNoiseColorScheme = darkColorScheme(
    primary = NoisePrimary,
    onPrimary = NoiseOnPrimary,
    primaryContainer = NoisePrimaryContainer,
    onPrimaryContainer = NoisePrimary,
    secondary = NoiseSecondary,
    onSecondary = NoiseOnSecondary,
    secondaryContainer = NoiseSecondaryContainer,
    onSecondaryContainer = NoiseSecondary,
    tertiary = NoiseTertiary,
    onTertiary = NoiseCanvas,
    tertiaryContainer = NoiseTertiaryContainer,
    onTertiaryContainer = NoiseTertiary,
    background = NoiseCanvas,
    onBackground = IvoryText,
    surface = NoiseSurface,
    onSurface = IvoryText,
    surfaceVariant = NoiseElevated,
    onSurfaceVariant = NoiseTextSecondary,
    outline = NoiseBorder,
    outlineVariant = NoiseOutlineSubtle,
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
private fun animateThemeColor(target: Color, label: String): Color {
    val animated by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 650),
        label = label
    )
    return animated
}

@Composable
private fun animatedColorScheme(target: ColorScheme): ColorScheme {
    return target.copy(
        primary = animateThemeColor(target.primary, "primary"),
        onPrimary = animateThemeColor(target.onPrimary, "onPrimary"),
        primaryContainer = animateThemeColor(target.primaryContainer, "primaryContainer"),
        onPrimaryContainer = animateThemeColor(target.onPrimaryContainer, "onPrimaryContainer"),
        secondary = animateThemeColor(target.secondary, "secondary"),
        onSecondary = animateThemeColor(target.onSecondary, "onSecondary"),
        secondaryContainer = animateThemeColor(target.secondaryContainer, "secondaryContainer"),
        onSecondaryContainer = animateThemeColor(target.onSecondaryContainer, "onSecondaryContainer"),
        tertiary = animateThemeColor(target.tertiary, "tertiary"),
        tertiaryContainer = animateThemeColor(target.tertiaryContainer, "tertiaryContainer"),
        background = animateThemeColor(target.background, "background"),
        surface = animateThemeColor(target.surface, "surface"),
        surfaceVariant = animateThemeColor(target.surfaceVariant, "surfaceVariant"),
        onSurfaceVariant = animateThemeColor(target.onSurfaceVariant, "onSurfaceVariant"),
        outline = animateThemeColor(target.outline, "outline"),
        outlineVariant = animateThemeColor(target.outlineVariant, "outlineVariant")
    )
}

fun environmentThemeBadge(environment: SoundscapeType): String = when (environment) {
    SoundscapeType.RAIN -> "RAIN THEME"
    SoundscapeType.FOREST -> "FOREST THEME"
    SoundscapeType.WHITE_NOISE -> "STUDIO THEME"
    SoundscapeType.OFF -> "OBSIDIAN THEME"
}

@Composable
fun MonolithTheme(
    environment: SoundscapeType = SoundscapeType.OFF,
    content: @Composable () -> Unit
) {
    val targetScheme = when (environment) {
        SoundscapeType.RAIN -> RainColorScheme
        SoundscapeType.FOREST -> ForestColorScheme
        SoundscapeType.WHITE_NOISE -> WhiteNoiseColorScheme
        SoundscapeType.OFF -> ObsidianColorScheme
    }

    MaterialTheme(
        colorScheme = animatedColorScheme(targetScheme),
        typography = MonolithTypography,
        shapes = MonolithShapes,
        content = content
    )
}
