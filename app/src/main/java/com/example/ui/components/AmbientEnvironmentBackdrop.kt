package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.SoundscapeType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class RainDropSpec(
    val xFraction: Float,
    val phaseOffset: Float,
    val speedCycles: Int,
    val lengthFraction: Float,
    val strokeWidthDp: Float,
    val alpha: Float
)

private data class RainRippleSpec(
    val xFraction: Float,
    val yFraction: Float,
    val phaseOffset: Float,
    val maxRadiusDp: Float
)

private data class FireflySpec(
    val baseX: Float,
    val baseY: Float,
    val driftAmplitude: Float,
    val phaseOffset: Float,
    val radiusDp: Float,
    val isGolden: Boolean
)

/**
 * Renders animated, ambient-aware background patterns matching the active focus soundscape:
 * - RAIN: Angled falling raindrops + subtle expanding puddle ripples + cobalt mist glow
 * - FOREST: Swaying layered pine-ridge silhouettes + softly pulsing firefly/light motes
 * - WHITE_NOISE: Flowing harmonic acoustic wave ribbons + soft studio pulse rings
 * - OFF: Calm obsidian ambient radial glow
 */
@Composable
fun AmbientEnvironmentBackdrop(
    environment: SoundscapeType,
    intensity: Float = 0.75f,
    batterySaverEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val clampedIntensity = intensity.coerceIn(0.15f, 1.0f)

    Crossfade(
        targetState = environment to batterySaverEnabled,
        animationSpec = tween(durationMillis = if (batterySaverEnabled) 220 else 700),
        label = "ambient_backdrop_crossfade",
        modifier = modifier
            .fillMaxSize()
            .testTag("ambient_backdrop_${environment.name.lowercase()}")
    ) { (env, ecoMode) ->
        if (ecoMode) {
            StaticEcoEnvironmentCanvas(environment = env, intensity = clampedIntensity * 0.72f)
        } else {
            when (env) {
                SoundscapeType.RAIN -> RainPatternCanvas(intensity = clampedIntensity)
                SoundscapeType.FOREST -> ForestPatternCanvas(intensity = clampedIntensity)
                SoundscapeType.WHITE_NOISE -> WhiteNoisePatternCanvas(intensity = clampedIntensity)
                SoundscapeType.OFF -> ObsidianCalmCanvas(intensity = clampedIntensity)
            }
        }
    }
}

@Composable
private fun RainPatternCanvas(intensity: Float) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val transition = rememberInfiniteTransition(label = "rain_animation")
    val rainProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rain_fall_cycle"
    )
    val rippleProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rain_ripple_cycle"
    )

    val drops = remember {
        List(48) { idx ->
            val hashA = ((idx * 37 + 13) % 97) / 97f
            val hashB = ((idx * 53 + 7) % 89) / 89f
            val layer = idx % 3
            RainDropSpec(
                xFraction = hashA,
                phaseOffset = hashB,
                speedCycles = 2 + layer,
                lengthFraction = 0.032f + layer * 0.014f,
                strokeWidthDp = 0.9f + layer * 0.45f,
                alpha = 0.14f + layer * 0.10f
            )
        }
    }

    val ripples = remember {
        listOf(
            RainRippleSpec(0.18f, 0.72f, 0.05f, 34f),
            RainRippleSpec(0.76f, 0.64f, 0.31f, 40f),
            RainRippleSpec(0.45f, 0.84f, 0.56f, 38f),
            RainRippleSpec(0.84f, 0.88f, 0.78f, 30f),
            RainRippleSpec(0.28f, 0.52f, 0.44f, 28f),
            RainRippleSpec(0.64f, 0.36f, 0.68f, 26f)
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        // Atmospheric midnight storm glow
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.15f * intensity),
                    tertiary.copy(alpha = 0.06f * intensity),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.5f, size.height * 0.12f),
                radius = size.maxDimension * 0.78f
            )
        )

        // Subtle falling rain streaks (diagonal gentle wind slant)
        val windSlantX = size.width * 0.025f
        drops.forEach { drop ->
            val cycle = (rainProgress * drop.speedCycles + drop.phaseOffset) % 1f
            val yStart = (cycle * 1.24f - 0.12f) * size.height
            val dropLen = size.height * drop.lengthFraction
            val xStart = drop.xFraction * size.width - (cycle * windSlantX)
            val endX = xStart - windSlantX * 0.35f
            val endY = yStart + dropLen

            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        primary.copy(alpha = drop.alpha * intensity)
                    ),
                    start = Offset(xStart, yStart),
                    end = Offset(endX, endY)
                ),
                start = Offset(xStart, yStart),
                end = Offset(endX, endY),
                strokeWidth = drop.strokeWidthDp.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Expanding soft raindrop puddle ripples
        ripples.forEach { r ->
            val phase = (rippleProgress + r.phaseOffset) % 1f
            val radius = (r.maxRadiusDp.dp.toPx() * phase).coerceAtLeast(1f)
            val alpha = ((1f - phase) * 0.22f * intensity).coerceIn(0f, 1f)
            drawCircle(
                color = secondary.copy(alpha = alpha),
                radius = radius,
                center = Offset(size.width * r.xFraction, size.height * r.yFraction),
                style = Stroke(width = 1.2.dp.toPx())
            )
        }
    }
}

@Composable
private fun ForestPatternCanvas(intensity: Float) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceColor = MaterialTheme.colorScheme.surface

    val transition = rememberInfiniteTransition(label = "forest_animation")
    val swayPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "forest_sway"
    )
    val driftCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "firefly_drift"
    )

    val fireflies = remember {
        List(24) { idx ->
            FireflySpec(
                baseX = ((idx * 41 + 11) % 97) / 97f,
                baseY = ((idx * 61 + 19) % 89) / 89f,
                driftAmplitude = 0.025f + (idx % 4) * 0.012f,
                phaseOffset = ((idx * 29 + 5) % 83) / 83f,
                radiusDp = 2.0f + (idx % 3) * 1.1f,
                isGolden = idx % 3 == 0
            )
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        // Moonlit canopy glow from above
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.16f * intensity),
                    tertiary.copy(alpha = 0.06f * intensity),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.45f, size.height * 0.14f),
                radius = size.maxDimension * 0.8f
            )
        )

        // Layered woodland hill & pine-canopy silhouettes gently swaying in the breeze
        val ridgeConfigs = listOf(
            Triple(0.76f, 0.030f, primary.copy(alpha = 0.09f * intensity)),
            Triple(0.84f, 0.025f, primary.copy(alpha = 0.13f * intensity)),
            Triple(0.91f, 0.020f, surfaceColor.copy(alpha = 0.48f * intensity))
        )
        ridgeConfigs.forEachIndexed { layerIdx, (baseYFrac, ampFrac, fillColor) ->
            val path = Path()
            val baseY = size.height * baseYFrac
            val amp = size.height * ampFrac
            path.moveTo(0f, size.height)
            path.lineTo(0f, baseY)
            val steps = 36
            for (step in 0..steps) {
                val frac = step.toFloat() / steps.toFloat()
                val x = frac * size.width
                val hillWave = sin(frac * PI * (2.4 + layerIdx * 0.9) + swayPhase * (0.4f + layerIdx * 0.2f))
                val pineNotch = sin(frac * PI * (18.0 + layerIdx * 6.0) + swayPhase * 0.6f) * 0.28
                val y = baseY - ((hillWave + pineNotch) * amp).toFloat()
                path.lineTo(x, y)
            }
            path.lineTo(size.width, size.height)
            path.close()
            drawPath(path = path, color = fillColor)
        }

        // Drifting warm forest fireflies / light motes
        fireflies.forEach { fly ->
            val verticalCycle = (1f - ((driftCycle + fly.phaseOffset) % 1f))
            val y = (0.08f + verticalCycle * 0.86f) * size.height
            val xOffset = sin(swayPhase + fly.phaseOffset * 2f * PI.toFloat()) * fly.driftAmplitude * size.width
            val x = (fly.baseX * size.width + xOffset).coerceIn(0f, size.width)
            val pulse = 0.45f + 0.55f * ((sin(swayPhase * 2f + fly.phaseOffset * 9f) + 1f) * 0.5f)
            val moteColor = if (fly.isGolden) secondary else primary
            val coreRadius = fly.radiusDp.dp.toPx()

            // Soft outer halo
            drawCircle(
                color = moteColor.copy(alpha = 0.14f * pulse * intensity),
                radius = coreRadius * 3.4f,
                center = Offset(x, y)
            )
            // Bright luminous core
            drawCircle(
                color = moteColor.copy(alpha = 0.58f * pulse * intensity),
                radius = coreRadius,
                center = Offset(x, y)
            )
        }
    }
}

@Composable
private fun WhiteNoisePatternCanvas(intensity: Float) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val transition = rememberInfiniteTransition(label = "white_noise_animation")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "acoustic_wave_phase"
    )
    val breathScale by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "acoustic_breath"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        // Cool arctic studio radial mist
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.14f * intensity),
                    tertiary.copy(alpha = 0.05f * intensity),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.5f, size.height * 0.25f),
                radius = size.maxDimension * 0.72f * breathScale
            )
        )

        // Concentric calm acoustic pulse rings
        val center = Offset(size.width * 0.5f, size.height * 0.34f)
        for (ring in 1..4) {
            val baseR = size.minDimension * (0.18f * ring) * breathScale
            drawCircle(
                color = primary.copy(alpha = (0.11f - ring * 0.018f).coerceAtLeast(0.02f) * intensity),
                radius = baseR,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Flowing translucent acoustic wave ribbons
        val waveSpecs = listOf(
            Triple(0.28f, 1.0f, primary.copy(alpha = 0.18f * intensity)),
            Triple(0.48f, -1.3f, secondary.copy(alpha = 0.14f * intensity)),
            Triple(0.66f, 0.85f, tertiary.copy(alpha = 0.15f * intensity)),
            Triple(0.82f, -0.7f, primary.copy(alpha = 0.12f * intensity))
        )
        waveSpecs.forEachIndexed { idx, (yFrac, speedMult, color) ->
            val path = Path()
            val midY = size.height * yFrac
            val amp = size.height * (0.018f + idx * 0.004f)
            val segments = 48
            for (s in 0..segments) {
                val frac = s.toFloat() / segments.toFloat()
                val x = frac * size.width
                val y = midY +
                    (sin(frac * PI * (2.5 + idx * 0.6) + wavePhase * speedMult) * amp).toFloat() +
                    (cos(frac * PI * 4.2 - wavePhase * 0.5f) * amp * 0.35f).toFloat()
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun StaticEcoEnvironmentCanvas(
    environment: SoundscapeType,
    intensity: Float
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceColor = MaterialTheme.colorScheme.surface

    Canvas(modifier = Modifier.fillMaxSize()) {
        // Soft atmospheric top glow without continuous frame animation
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.12f * intensity),
                    tertiary.copy(alpha = 0.04f * intensity),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.5f, size.height * 0.16f),
                radius = size.maxDimension * 0.74f
            )
        )

        when (environment) {
            SoundscapeType.FOREST -> {
                val path = Path()
                val baseY = size.height * 0.85f
                val amp = size.height * 0.022f
                path.moveTo(0f, size.height)
                path.lineTo(0f, baseY)
                val steps = 24
                for (step in 0..steps) {
                    val frac = step.toFloat() / steps.toFloat()
                    val x = frac * size.width
                    val y = baseY - (sin(frac * PI * 3.0) * amp).toFloat()
                    path.lineTo(x, y)
                }
                path.lineTo(size.width, size.height)
                path.close()
                drawPath(path = path, color = surfaceColor.copy(alpha = 0.42f * intensity))
            }

            SoundscapeType.RAIN -> {
                for (ring in 1..2) {
                    drawCircle(
                        color = secondary.copy(alpha = 0.12f * intensity),
                        radius = size.minDimension * (0.20f * ring),
                        center = Offset(size.width * 0.5f, size.height * 0.24f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }

            SoundscapeType.WHITE_NOISE -> {
                for (ring in 1..2) {
                    drawCircle(
                        color = primary.copy(alpha = 0.09f * intensity),
                        radius = size.minDimension * (0.24f * ring),
                        center = Offset(size.width * 0.5f, size.height * 0.30f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }

            SoundscapeType.OFF -> Unit
        }
    }
}

@Composable
private fun ObsidianCalmCanvas(intensity: Float) {
    val primary = MaterialTheme.colorScheme.primary
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.10f * intensity),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.5f, size.height * 0.14f),
                radius = size.maxDimension * 0.68f
            )
        )
    }
}
