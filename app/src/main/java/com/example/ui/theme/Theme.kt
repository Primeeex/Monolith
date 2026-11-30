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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.data.CustomThemeConfig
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
        onTertiary = animateThemeColor(target.onTertiary, "onTertiary"),
        tertiaryContainer = animateThemeColor(target.tertiaryContainer, "tertiaryContainer"),
        onTertiaryContainer = animateThemeColor(target.onTertiaryContainer, "onTertiaryContainer"),
        background = animateThemeColor(target.background, "background"),
        onBackground = animateThemeColor(target.onBackground, "onBackground"),
        surface = animateThemeColor(target.surface, "surface"),
        onSurface = animateThemeColor(target.onSurface, "onSurface"),
        surfaceVariant = animateThemeColor(target.surfaceVariant, "surfaceVariant"),
        onSurfaceVariant = animateThemeColor(target.onSurfaceVariant, "onSurfaceVariant"),
        outline = animateThemeColor(target.outline, "outline"),
        outlineVariant = animateThemeColor(target.outlineVariant, "outlineVariant")
    )
}

fun buildCustomColorScheme(config: CustomThemeConfig): ColorScheme {
    val primary = Color(config.primaryColorArgb)
    val secondary = Color(config.secondaryColorArgb)
    val rawCanvas = Color(config.canvasColorArgb)
    // Keep canvas comfortably dark/study-friendly if user drags near pure white,
    // while still preserving rich twilight/colored canvas tones.
    val canvas = if (rawCanvas.luminance() > 0.35f) {
        lerp(rawCanvas, ObsidianCanvas, 0.65f)
    } else {
        rawCanvas
    }

    val isCanvasLight = canvas.luminance() > 0.28f
    val onCanvas = if (isCanvasLight) Color(0xFF0E1116) else IvoryText
    val surface = if (isCanvasLight) {
        lerp(canvas, Color.White, 0.14f)
    } else {
        lerp(canvas, Color.White, 0.055f)
    }
    val surfaceVariant = if (isCanvasLight) {
        lerp(canvas, Color.Black, 0.08f)
    } else {
        lerp(canvas, Color.White, 0.11f)
    }
    val outline = lerp(surfaceVariant, primary, 0.18f).let {
        lerp(it, onCanvas, 0.14f)
    }
    val outlineSubtle = lerp(surface, outline, 0.55f)
    val onSurfaceVariant = lerp(onCanvas, canvas, 0.36f)

    val onPrimary = if (primary.luminance() > 0.36f) Color(0xFF0E1014) else IvoryText
    val onSecondary = if (secondary.luminance() > 0.36f) Color(0xFF0A1210) else IvoryText
    val primaryContainer = lerp(canvas, primary, 0.22f)
    val secondaryContainer = lerp(canvas, secondary, 0.22f)

    val tertiary = lerp(primary, secondary, 0.5f).let { mid ->
        lerp(mid, Color.White, 0.24f)
    }
    val onTertiary = if (tertiary.luminance() > 0.36f) Color(0xFF0E1014) else IvoryText
    val tertiaryContainer = lerp(canvas, tertiary, 0.20f)

    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = primary,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = secondary,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = tertiary,
        background = canvas,
        onBackground = onCanvas,
        surface = surface,
        onSurface = onCanvas,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline,
        outlineVariant = outlineSubtle,
        error = CoralDanger,
        onError = CoralOnError,
        errorContainer = CoralContainer,
        onErrorContainer = CoralDanger
    )
}

fun environmentThemeBadge(
    environment: SoundscapeType,
    customThemeEnabled: Boolean = false
): String {
    if (customThemeEnabled) return "CUSTOM THEME"
    return when (environment) {
        SoundscapeType.RAIN -> "RAIN THEME"
        SoundscapeType.FOREST -> "FOREST THEME"
        SoundscapeType.WHITE_NOISE -> "STUDIO THEME"
        SoundscapeType.OFF -> "OBSIDIAN THEME"
    }
}

@Composable
fun MonolithTheme(
    environment: SoundscapeType = SoundscapeType.OFF,
    customTheme: CustomThemeConfig = CustomThemeConfig(),
    content: @Composable () -> Unit
) {
    val targetScheme = if (customTheme.enabled) {
        buildCustomColorScheme(customTheme)
    } else {
        when (environment) {
            SoundscapeType.RAIN -> RainColorScheme
            SoundscapeType.FOREST -> ForestColorScheme
            SoundscapeType.WHITE_NOISE -> WhiteNoiseColorScheme
            SoundscapeType.OFF -> ObsidianColorScheme
        }
    }

    MaterialTheme(
        colorScheme = animatedColorScheme(targetScheme),
        typography = MonolithTypography,
        shapes = MonolithShapes,
        content = content
    )
}
