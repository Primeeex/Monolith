package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private enum class CelebrationParticleShape {
    CONFETTI_RIBBON,
    DIAMOND_STAR,
    GLOW_EMBER,
    RING_SPARK
}

private data class PhysicsCelebrationParticle(
    val startXFraction: Float,
    val startYFraction: Float,
    val vxFractionPerSec: Float,
    val vyFractionPerSec: Float,
    val gravityPerSec2: Float,
    val dragPerSec: Float,
    val delaySec: Float,
    val lifetimeSec: Float,
    val sizeDp: Float,
    val aspectRatio: Float,
    val initialRotationDeg: Float,
    val rotationSpeedDegPerSec: Float,
    val tumbleSpeedRadPerSec: Float,
    val flutterAmpFraction: Float,
    val flutterFreqHz: Float,
    val phaseOffset: Float,
    val shape: CelebrationParticleShape,
    val color: Color
)

/**
 * Full-screen physics-driven celebration particle & shockwave effect triggered upon
 * completing a study session (and re-triggered on claiming the Mystery Focus Spark
 * or tapping the victory crest).
 *
 * Uses frame-accurate [withFrameNanos] animation that automatically stops once all
 * particles finish (~3.8s), so zero CPU/GPU cycles are consumed at rest.
 */
@Composable
fun SessionCelebrationParticleOverlay(
    burstKey: Int,
    isGrandCelebration: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val palette = remember(primary, secondary, tertiary) {
        listOf(
            primary,
            secondary,
            tertiary,
            Color(0xFFFFD166), // Warm celebratory gold
            Color(0xFF38C69A), // Dopamine mint emerald
            Color(0xFF64D2FF), // Crisp sky cyan
            Color(0xFFFF7B72)  // Energetic coral spark
        )
    }

    val particles = remember(burstKey, isGrandCelebration, palette) {
        buildCelebrationParticles(
            seed = burstKey * 997 + if (isGrandCelebration) 131 else 37,
            palette = palette,
            isGrand = isGrandCelebration
        )
    }

    var elapsedMillis by remember(burstKey) { mutableLongStateOf(0L) }
    val totalDurationMillis = if (isGrandCelebration) 4200L else 3600L

    LaunchedEffect(burstKey) {
        elapsedMillis = 0L
        var startNanos = 0L
        while (elapsedMillis < totalDurationMillis) {
            withFrameNanos { frameNanos ->
                if (startNanos == 0L) startNanos = frameNanos
                elapsedMillis = ((frameNanos - startNanos) / 1_000_000L)
                    .coerceIn(0L, totalDurationMillis)
            }
        }
    }

    val elapsedSec = elapsedMillis / 1000f
    if (elapsedMillis >= totalDurationMillis) return

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("session_celebration_particles")
    ) {
        val w = size.width
        val h = size.height
        val minDim = size.minDimension

        // 1. Expanding radial golden shockwave rings from upper-center victory crest
        val shockCenter = Offset(w * 0.5f, h * 0.28f)
        drawShockwaveRing(
            center = shockCenter,
            elapsedSec = elapsedSec,
            delaySec = 0.0f,
            durationSec = 0.95f,
            maxRadius = minDim * 0.62f,
            color = primary,
            strokeDp = 3.2f
        )
        drawShockwaveRing(
            center = shockCenter,
            elapsedSec = elapsedSec,
            delaySec = 0.14f,
            durationSec = 1.1f,
            maxRadius = minDim * 0.78f,
            color = secondary,
            strokeDp = 2.0f
        )
        if (isGrandCelebration) {
            drawShockwaveRing(
                center = shockCenter,
                elapsedSec = elapsedSec,
                delaySec = 0.28f,
                durationSec = 1.25f,
                maxRadius = minDim * 0.92f,
                color = Color(0xFFFFD166),
                strokeDp = 1.6f
            )
        }

        // 2. Soft radiant sunburst flash fading smoothly out
        if (elapsedSec < 0.85f) {
            val flashProgress = (elapsedSec / 0.85f).coerceIn(0f, 1f)
            val flashAlpha = (1f - flashProgress) * (1f - flashProgress) * 0.28f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = flashAlpha),
                        secondary.copy(alpha = flashAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = shockCenter,
                    radius = minDim * (0.28f + 0.45f * flashProgress)
                ),
                center = shockCenter,
                radius = minDim * (0.28f + 0.45f * flashProgress)
            )
        }

        // 3. Physics particles (confetti ribbons, 4-point diamond stars, glow embers, ring sparks)
        particles.forEach { p ->
            val age = elapsedSec - p.delaySec
            if (age <= 0f || age >= p.lifetimeSec) return@forEach

            val lifeFrac = (age / p.lifetimeSec).coerceIn(0f, 1f)

            // Smooth fade-in at spawn and fade-out during final 32% of life
            val fadeIn = (age / 0.08f).coerceIn(0f, 1f)
            val fadeOut = if (lifeFrac > 0.68f) {
                (1f - ((lifeFrac - 0.68f) / 0.32f)).coerceIn(0f, 1f)
            } else {
                1f
            }
            val alpha = fadeIn * fadeOut

            // Exponential-like air drag approximation for natural firework deceleration
            val dragFactor = 1f / (1f + p.dragPerSec * age)
            val effectiveT = age * (0.55f + 0.45f * dragFactor)

            val flutterX = sin(age * p.flutterFreqHz * 2f * PI.toFloat() + p.phaseOffset) *
                p.flutterAmpFraction * w * lifeFrac

            val x = (p.startXFraction * w) + (p.vxFractionPerSec * w * effectiveT) + flutterX
            val y = (p.startYFraction * h) +
                (p.vyFractionPerSec * h * effectiveT) +
                (0.5f * p.gravityPerSec2 * h * age * age)

            if (x < -80f || x > w + 80f || y < -80f || y > h + 80f) return@forEach

            val basePx = p.sizeDp.dp.toPx()
            val rotationDeg = p.initialRotationDeg + p.rotationSpeedDegPerSec * age

            when (p.shape) {
                CelebrationParticleShape.CONFETTI_RIBBON -> {
                    val tumbleScale = cos(age * p.tumbleSpeedRadPerSec + p.phaseOffset)
                        .let { c -> if (kotlin.math.abs(c) < 0.22f) 0.22f else kotlin.math.abs(c) }
                    val ribbonW = basePx * p.aspectRatio
                    val ribbonH = basePx * tumbleScale
                    rotate(degrees = rotationDeg, pivot = Offset(x, y)) {
                        drawRoundRect(
                            color = p.color.copy(alpha = alpha * 0.94f),
                            topLeft = Offset(x - ribbonW / 2f, y - ribbonH / 2f),
                            size = Size(ribbonW, ribbonH),
                            cornerRadius = CornerRadius(ribbonH * 0.35f, ribbonH * 0.35f)
                        )
                    }
                }

                CelebrationParticleShape.DIAMOND_STAR -> {
                    val twinkle = 0.65f + 0.35f * sin(age * 11f + p.phaseOffset)
                    val starRadius = basePx * (0.75f + 0.35f * (1f - lifeFrac))
                    // Soft halo behind star
                    drawCircle(
                        color = p.color.copy(alpha = alpha * 0.22f * twinkle),
                        radius = starRadius * 2.1f,
                        center = Offset(x, y)
                    )
                    rotate(degrees = rotationDeg * 0.5f, pivot = Offset(x, y)) {
                        drawFourPointStar(
                            center = Offset(x, y),
                            outerRadius = starRadius,
                            innerRadius = starRadius * 0.36f,
                            color = p.color.copy(alpha = (alpha * twinkle).coerceIn(0f, 1f))
                        )
                    }
                }

                CelebrationParticleShape.GLOW_EMBER -> {
                    val radius = basePx * 0.52f * (1f - lifeFrac * 0.35f)
                    // Subtle motion tail pointing opposite velocity
                    val curVx = p.vxFractionPerSec * w * dragFactor
                    val curVy = p.vyFractionPerSec * h * dragFactor + p.gravityPerSec2 * h * age
                    val tailEnd = Offset(x - curVx * 0.032f, y - curVy * 0.032f)
                    drawLine(
                        color = p.color.copy(alpha = alpha * 0.45f),
                        start = Offset(x, y),
                        end = tailEnd,
                        strokeWidth = radius * 1.15f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = p.color.copy(alpha = alpha * 0.24f),
                        radius = radius * 2.4f,
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = p.color.copy(alpha = alpha),
                        radius = radius,
                        center = Offset(x, y)
                    )
                }

                CelebrationParticleShape.RING_SPARK -> {
                    val ringRadius = basePx * (0.55f + lifeFrac * 0.65f)
                    drawCircle(
                        color = p.color.copy(alpha = alpha * 0.85f),
                        radius = ringRadius,
                        center = Offset(x, y),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }
        }
    }
}

/**
 * Spring-animated Victory Trophy / Rank Crest displayed at the top of the completion card.
 * Tapping it replays the full-screen celebration particle burst with tactile feedback.
 */
@Composable
fun VictoryCelebrationCrest(
    isGrandReward: Boolean,
    burstKey: Int,
    onReplayBurst: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    val crestScale = remember { Animatable(0.35f) }
    LaunchedEffect(burstKey) {
        crestScale.snapTo(0.45f)
        crestScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "victory_crest_rays")
    val rayRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sunburst_rotation"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "crest_glow_pulse"
    )

    val badgeColor = if (isGrandReward) primary else secondary

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(92.dp)
            .scale(crestScale.value)
            .clip(CircleShape)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onReplayBurst()
            }
            .testTag("victory_celebration_crest")
    ) {
        // Rotating sunburst rays behind the trophy medallion
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension * 0.49f * glowPulse
            val innerR = size.minDimension * 0.27f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        badgeColor.copy(alpha = 0.34f),
                        primary.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerR
                ),
                center = center,
                radius = outerR
            )

            val rayCount = 12
            rotate(degrees = rayRotation, pivot = center) {
                for (i in 0 until rayCount) {
                    val angle = (i.toFloat() / rayCount) * (2f * PI.toFloat())
                    val rayLen = if (i % 2 == 0) outerR * 0.96f else outerR * 0.80f
                    val start = Offset(
                        center.x + cos(angle) * innerR,
                        center.y + sin(angle) * innerR
                    )
                    val end = Offset(
                        center.x + cos(angle) * rayLen,
                        center.y + sin(angle) * rayLen
                    )
                    drawLine(
                        color = badgeColor.copy(alpha = if (i % 2 == 0) 0.55f else 0.30f),
                        start = start,
                        end = end,
                        strokeWidth = if (i % 2 == 0) 2.2.dp.toPx() else 1.3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = badgeColor.copy(alpha = 0.20f),
            border = BorderStroke(2.dp, badgeColor.copy(alpha = 0.85f)),
            modifier = Modifier.size(60.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                badgeColor.copy(alpha = 0.36f),
                                badgeColor.copy(alpha = 0.12f)
                            )
                        )
                    )
            ) {
                Icon(
                    imageVector = if (isGrandReward) Icons.Default.WorkspacePremium else Icons.Default.EmojiEvents,
                    contentDescription = stringResource(R.string.celebration_replay_cd),
                    tint = badgeColor,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

private fun DrawScope.drawShockwaveRing(
    center: Offset,
    elapsedSec: Float,
    delaySec: Float,
    durationSec: Float,
    maxRadius: Float,
    color: Color,
    strokeDp: Float
) {
    val age = elapsedSec - delaySec
    if (age <= 0f || age >= durationSec) return
    val progress = (age / durationSec).coerceIn(0f, 1f)
    // Cubic ease-out expansion
    val eased = 1f - (1f - progress) * (1f - progress) * (1f - progress)
    val radius = (maxRadius * eased).coerceAtLeast(1f)
    val alpha = ((1f - progress) * (1f - progress) * 0.72f).coerceIn(0f, 1f)
    val strokeWidth = (strokeDp * (1f - progress * 0.65f)).dp.toPx().coerceAtLeast(1f)
    drawCircle(
        color = color.copy(alpha = alpha),
        radius = radius,
        center = center,
        style = Stroke(width = strokeWidth)
    )
}

private fun DrawScope.drawFourPointStar(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    color: Color
) {
    val path = Path()
    for (i in 0 until 8) {
        val angle = (i * PI / 4.0) - (PI / 2.0)
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val px = center.x + (cos(angle) * r).toFloat()
        val py = center.y + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path = path, color = color)
}

private fun buildCelebrationParticles(
    seed: Int,
    palette: List<Color>,
    isGrand: Boolean
): List<PhysicsCelebrationParticle> {
    val rng = Random(seed)
    val list = mutableListOf<PhysicsCelebrationParticle>()

    // Wave 1: Central radial supernova burst around the victory crest
    val coreCount = if (isGrand) 46 else 36
    repeat(coreCount) { idx ->
        val angle = (idx.toFloat() / coreCount) * (2f * PI.toFloat()) + rng.nextFloat() * 0.22f
        val speed = 0.28f + rng.nextFloat() * 0.56f
        val shape = when (idx % 5) {
            0, 1 -> CelebrationParticleShape.DIAMOND_STAR
            2 -> CelebrationParticleShape.GLOW_EMBER
            3 -> CelebrationParticleShape.CONFETTI_RIBBON
            else -> CelebrationParticleShape.RING_SPARK
        }
        list += PhysicsCelebrationParticle(
            startXFraction = 0.5f + (rng.nextFloat() - 0.5f) * 0.04f,
            startYFraction = 0.28f + (rng.nextFloat() - 0.5f) * 0.03f,
            vxFractionPerSec = cos(angle) * speed * 0.85f,
            vyFractionPerSec = sin(angle) * speed * 0.72f - 0.14f,
            gravityPerSec2 = 0.42f + rng.nextFloat() * 0.24f,
            dragPerSec = 0.95f + rng.nextFloat() * 0.55f,
            delaySec = rng.nextFloat() * 0.08f,
            lifetimeSec = 1.65f + rng.nextFloat() * 0.95f,
            sizeDp = 5.5f + rng.nextFloat() * 5.0f,
            aspectRatio = 1.6f + rng.nextFloat() * 0.9f,
            initialRotationDeg = rng.nextFloat() * 360f,
            rotationSpeedDegPerSec = (rng.nextFloat() - 0.5f) * 440f,
            tumbleSpeedRadPerSec = 5f + rng.nextFloat() * 7f,
            flutterAmpFraction = 0.015f + rng.nextFloat() * 0.025f,
            flutterFreqHz = 1.4f + rng.nextFloat() * 1.8f,
            phaseOffset = rng.nextFloat() * (2f * PI.toFloat()),
            shape = shape,
            color = palette[idx % palette.size]
        )
    }

    // Wave 2: Dual angled side confetti cannons
    val cannonPerSide = if (isGrand) 26 else 20
    listOf(0.06f to 1f, 0.94f to -1f).forEach { (originX, dirX) ->
        repeat(cannonPerSide) { idx ->
            val vx = dirX * (0.28f + rng.nextFloat() * 0.54f)
            val vy = -(0.52f + rng.nextFloat() * 0.42f)
            val shape = if (idx % 3 == 0) {
                CelebrationParticleShape.DIAMOND_STAR
            } else {
                CelebrationParticleShape.CONFETTI_RIBBON
            }
            list += PhysicsCelebrationParticle(
                startXFraction = originX,
                startYFraction = 0.46f + (rng.nextFloat() - 0.5f) * 0.08f,
                vxFractionPerSec = vx,
                vyFractionPerSec = vy,
                gravityPerSec2 = 0.52f + rng.nextFloat() * 0.22f,
                dragPerSec = 0.72f + rng.nextFloat() * 0.48f,
                delaySec = 0.12f + rng.nextFloat() * 0.16f,
                lifetimeSec = 2.2f + rng.nextFloat() * 1.15f,
                sizeDp = 6.0f + rng.nextFloat() * 4.5f,
                aspectRatio = 1.8f + rng.nextFloat() * 1.0f,
                initialRotationDeg = rng.nextFloat() * 360f,
                rotationSpeedDegPerSec = (rng.nextFloat() - 0.5f) * 520f,
                tumbleSpeedRadPerSec = 6f + rng.nextFloat() * 8f,
                flutterAmpFraction = 0.025f + rng.nextFloat() * 0.035f,
                flutterFreqHz = 1.5f + rng.nextFloat() * 2.0f,
                phaseOffset = rng.nextFloat() * (2f * PI.toFloat()),
                shape = shape,
                color = palette[(idx + 2) % palette.size]
            )
        }
    }

    // Wave 3: Top golden shimmer cascade for grand / streak / spark celebrations
    val showerCount = if (isGrand) 30 else 16
    repeat(showerCount) { idx ->
        list += PhysicsCelebrationParticle(
            startXFraction = 0.08f + rng.nextFloat() * 0.84f,
            startYFraction = -0.02f - rng.nextFloat() * 0.06f,
            vxFractionPerSec = (rng.nextFloat() - 0.5f) * 0.14f,
            vyFractionPerSec = 0.14f + rng.nextFloat() * 0.20f,
            gravityPerSec2 = 0.22f + rng.nextFloat() * 0.14f,
            dragPerSec = 0.45f + rng.nextFloat() * 0.25f,
            delaySec = 0.26f + rng.nextFloat() * 0.48f,
            lifetimeSec = 2.3f + rng.nextFloat() * 1.1f,
            sizeDp = 5.0f + rng.nextFloat() * 4.2f,
            aspectRatio = 1.7f + rng.nextFloat() * 0.9f,
            initialRotationDeg = rng.nextFloat() * 360f,
            rotationSpeedDegPerSec = (rng.nextFloat() - 0.5f) * 320f,
            tumbleSpeedRadPerSec = 4f + rng.nextFloat() * 6f,
            flutterAmpFraction = 0.03f + rng.nextFloat() * 0.04f,
            flutterFreqHz = 1.2f + rng.nextFloat() * 1.5f,
            phaseOffset = rng.nextFloat() * (2f * PI.toFloat()),
            shape = if (idx % 2 == 0) {
                CelebrationParticleShape.CONFETTI_RIBBON
            } else {
                CelebrationParticleShape.DIAMOND_STAR
            },
            color = palette[(idx + 4) % palette.size]
        )
    }

    return list
}
