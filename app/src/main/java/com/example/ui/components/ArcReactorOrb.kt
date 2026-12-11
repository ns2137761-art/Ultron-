package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class OrbState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

@Composable
fun ArcReactorOrb(
    orbState: OrbState,
    audioLevel: Float = 0f,
    size: Dp = 220.dp,
    onClick: (() -> Unit)? = null,
    contentDescriptionText: String = "Tap orb to talk or interrupt",
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val haptic = LocalHapticFeedback.current

    val infiniteTransition = rememberInfiniteTransition(label = "arc_reactor")

    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (orbState) {
                    OrbState.THINKING -> 2400
                    OrbState.LISTENING -> 5000
                    OrbState.SPEAKING -> 6000
                    OrbState.IDLE -> 14000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_rotation"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (orbState) {
                    OrbState.THINKING -> 1800
                    OrbState.LISTENING -> 3500
                    OrbState.SPEAKING -> 4200
                    OrbState.IDLE -> 9500
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_rotation"
    )

    val breathing by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (orbState) {
                    OrbState.LISTENING -> 550
                    OrbState.SPEAKING -> 700
                    OrbState.THINKING -> 850
                    OrbState.IDLE -> 2200
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing"
    )

    val smoothAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 280f),
        label = "audio_level"
    )

    val activeAccent = when (orbState) {
        OrbState.IDLE -> primary
        OrbState.LISTENING -> tertiary
        OrbState.THINKING -> secondary
        OrbState.SPEAKING -> primary
    }

    val interactionSource = remember { MutableInteractionSource() }
    val clickableModifier = if (onClick != null) {
        Modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = primary),
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
            )
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .testTag("jarvis_orb_button")
            .semantics { contentDescription = contentDescriptionText }
            .then(clickableModifier)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxRadius = this.size.minDimension / 2f
            val pulseBoost = 1f + (smoothAudio * 0.14f)
            val coreScale = breathing * pulseBoost

            // 1. Ambient radial glow halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeAccent.copy(alpha = 0.34f),
                        secondary.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * coreScale.coerceAtMost(1.0f)
                ),
                radius = maxRadius,
                center = center
            )

            // 2. Outer HUD precision tick marks (36 radial ticks)
            val tickOuter = maxRadius * 0.93f
            val tickInnerShort = maxRadius * 0.88f
            val tickInnerLong = maxRadius * 0.83f
            rotate(degrees = outerRotation * 0.25f, pivot = center) {
                for (i in 0 until 36) {
                    val angleRad = (i * 10.0) * PI / 180.0
                    val isMajor = i % 3 == 0
                    val inner = if (isMajor) tickInnerLong else tickInnerShort
                    val start = Offset(
                        center.x + (inner * cos(angleRad)).toFloat(),
                        center.y + (inner * sin(angleRad)).toFloat()
                    )
                    val end = Offset(
                        center.x + (tickOuter * cos(angleRad)).toFloat(),
                        center.y + (tickOuter * sin(angleRad)).toFloat()
                    )
                    drawLine(
                        color = activeAccent.copy(alpha = if (isMajor) 0.7f else 0.28f),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) 2.5f else 1.2f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // 3. Outer counter-rotating segmented arcs
            val outerArcRadius = maxRadius * 0.77f
            val outerArcTopLeft = Offset(center.x - outerArcRadius, center.y - outerArcRadius)
            val outerArcSize = Size(outerArcRadius * 2f, outerArcRadius * 2f)
            rotate(degrees = outerRotation, pivot = center) {
                for (segment in 0 until 3) {
                    drawArc(
                        color = activeAccent.copy(alpha = 0.85f),
                        startAngle = segment * 120f + 12f,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = outerArcTopLeft,
                        size = outerArcSize,
                        style = Stroke(width = 5.5f, cap = StrokeCap.Round)
                    )
                }
            }

            // 4. Inner segmented reactor ring
            val innerArcRadius = maxRadius * 0.62f
            val innerArcTopLeft = Offset(center.x - innerArcRadius, center.y - innerArcRadius)
            val innerArcSize = Size(innerArcRadius * 2f, innerArcRadius * 2f)
            rotate(degrees = innerRotation, pivot = center) {
                for (segment in 0 until 6) {
                    drawArc(
                        color = if (segment % 2 == 0) secondary.copy(alpha = 0.9f) else activeAccent.copy(alpha = 0.55f),
                        startAngle = segment * 60f + 8f,
                        sweepAngle = 36f,
                        useCenter = false,
                        topLeft = innerArcTopLeft,
                        size = innerArcSize,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                }
            }

            // 5. Reactive pulse ring when Listening or Speaking
            if (orbState == OrbState.LISTENING || orbState == OrbState.SPEAKING) {
                val waveRadius = maxRadius * (0.46f + 0.14f * (breathing - 0.92f) / 0.14f + smoothAudio * 0.1f)
                drawCircle(
                    color = activeAccent.copy(alpha = 0.45f),
                    radius = waveRadius.coerceAtMost(maxRadius * 0.86f),
                    center = center,
                    style = Stroke(width = 2.5f)
                )
            }

            // 6. Crystalline energy core
            val coreRadius = maxRadius * 0.40f * (0.94f + (breathing - 0.92f) * 0.5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        activeAccent.copy(alpha = 0.9f),
                        secondary.copy(alpha = 0.72f),
                        Color(0xFF041022).copy(alpha = 0.95f)
                    ),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )

            drawCircle(
                color = activeAccent,
                radius = coreRadius,
                center = center,
                style = Stroke(width = 2.5f)
            )
        }

        val centerIcon = when (orbState) {
            OrbState.IDLE -> Icons.Default.Mic
            OrbState.LISTENING -> Icons.Default.GraphicEq
            OrbState.THINKING -> Icons.Default.Psychology
            OrbState.SPEAKING -> Icons.Default.VolumeUp
        }
        Icon(
            imageVector = centerIcon,
            contentDescription = null,
            tint = Color(0xFF030712),
            modifier = Modifier.size(size * 0.19f)
        )
    }
}

fun Modifier.hudGridBackground(accentColor: Color): Modifier = this.drawBehind {
    val gridSpacing = 44.dp.toPx()
    val lineColor = accentColor.copy(alpha = 0.045f)

    // Atmospheric top-center radial glow
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.11f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.5f, size.height * 0.18f),
            radius = size.maxDimension * 0.65f
        )
    )

    var x = 0f
    while (x <= size.width) {
        drawLine(color = lineColor, start = Offset(x, 0f), end = Offset(x, size.height), strokeWidth = 1f)
        x += gridSpacing
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(color = lineColor, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1f)
        y += gridSpacing
    }
}
