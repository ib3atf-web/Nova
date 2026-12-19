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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.SphereState
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LocalNovaAccents
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaGlow
import com.example.ui.theme.NovaLavender
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SoftRose
import com.example.ui.theme.VelvetCrimson
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reactive NOVA voice orb. Runs animations ONLY while actively listening, thinking, or speaking;
 * remains completely static at 0 fps when idle/ready to conserve battery and GPU.
 */
@Composable
fun NovaOrbSphere(
    state: SphereState,
    incomingLevel: Float,
    outgoingLevel: Float,
    intensity: Float = 1.0f,
    afterDarkActive: Boolean = false,
    size: Dp = 210.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalNovaAccents.current
    val isAnimating = state == SphereState.LISTENING ||
        state == SphereState.THINKING ||
        state == SphereState.SPEAKING

    val breath: Float
    val orbitAngle: Float
    if (isAnimating) {
        val transition = rememberInfiniteTransition(label = "nova_orb_transition")
        val animBreath by transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (state == SphereState.THINKING) 850 else 2200,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb_breath"
        )
        val animOrbit by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        SphereState.THINKING -> 2200
                        SphereState.SPEAKING -> 3400
                        else -> 4200
                    },
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_angle"
        )
        breath = animBreath
        orbitAngle = animOrbit
    } else {
        breath = 1.0f
        orbitAngle = 28f
    }

    val activeLevel = maxOf(incomingLevel, outgoingLevel).coerceIn(0f, 1f)
    val smoothAudio by animateFloatAsState(
        targetValue = if (isAnimating) activeLevel else 0f,
        animationSpec = spring(stiffness = 380f),
        label = "audio_smooth"
    )

    val primaryGlow = when {
        state == SphereState.ERROR -> CoralError
        state == SphereState.INTERRUPTED -> Color(0xFFFBBF24)
        afterDarkActive -> VelvetCrimson
        state == SphereState.LISTENING -> EmeraldLive
        else -> accents.orbPrimary
    }
    val secondaryGlow = when {
        afterDarkActive -> Color(0xFF9333EA)
        state == SphereState.SPEAKING -> accents.orbTertiary
        else -> accents.orbSecondary
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "كرة NOVA الصوتية: ${state.labelAr}" }
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = (this.size.minDimension / 2f) * 0.56f
            val dynamicScale = (breath + smoothAudio * 0.22f * intensity).coerceIn(0.88f, 1.28f)
            val coreRadius = baseRadius * dynamicScale

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = (0.42f + smoothAudio * 0.24f).coerceAtMost(0.76f)),
                        secondaryGlow.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreRadius * 1.65f
                ),
                radius = coreRadius * 1.65f,
                center = center
            )

            val ringCount = if (state == SphereState.SPEAKING || state == SphereState.LISTENING) 2 else 1
            for (i in 0 until ringCount) {
                val ringScale = 1.14f + i * 0.16f + smoothAudio * 0.18f
                drawCircle(
                    color = primaryGlow.copy(alpha = (0.45f - i * 0.14f + smoothAudio * 0.18f).coerceIn(0.15f, 0.8f)),
                    radius = coreRadius * ringScale,
                    center = center,
                    style = Stroke(width = (1.5f + smoothAudio * 1.8f).dp.toPx())
                )
            }

            if (isAnimating) {
                for (nodeIdx in 0..2) {
                    val angleRad = ((orbitAngle + nodeIdx * 120f) * PI / 180.0).toFloat()
                    val orbitR = coreRadius * (1.24f + (nodeIdx % 2) * 0.12f)
                    val nodeOffset = Offset(
                        center.x + cos(angleRad) * orbitR,
                        center.y + sin(angleRad) * orbitR
                    )
                    drawCircle(
                        color = if (nodeIdx % 2 == 0) Color.White.copy(alpha = 0.85f) else NovaGlow.copy(alpha = 0.85f),
                        radius = (2.2f + smoothAudio * 1.6f).dp.toPx(),
                        center = nodeOffset
                    )
                }
            }

            val rad1 = (orbitAngle * PI / 180.0).toFloat()
            val offset1 = Offset(
                center.x + cos(rad1) * coreRadius * 0.30f,
                center.y + sin(rad1) * coreRadius * 0.30f
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.94f),
                        NovaLavender.copy(alpha = 0.90f),
                        primaryGlow.copy(alpha = 0.92f),
                        secondaryGlow.copy(alpha = 0.92f),
                        Color(0xFF14072E)
                    ),
                    center = Offset(center.x - coreRadius * 0.22f, center.y - coreRadius * 0.24f),
                    radius = coreRadius * 1.15f
                ),
                radius = coreRadius,
                center = center
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SkyCyan.copy(alpha = 0.36f), Color.Transparent),
                    center = offset1,
                    radius = coreRadius * 0.65f
                ),
                radius = coreRadius * 0.65f,
                center = offset1
            )

            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.65f),
                        NovaLavender.copy(alpha = 0.45f),
                        SoftRose.copy(alpha = 0.30f)
                    )
                ),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )
        }
    }
}

@Composable
fun NovaMiniLogo(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    NovaAvatarBadge(size = size, modifier = modifier)
}

/**
 * Clean semantic NOVA surface border brush (no milky white overlay).
 */
@Composable
fun liquidGlassBorderBrush(accentBorder: Color? = null): Brush {
    val novaColors = LocalNovaColors.current
    val edge = accentBorder ?: novaColors.borderPrimary
    return Brush.linearGradient(colors = listOf(edge, edge))
}

/**
 * Clean semantic NOVA surface fill brush (solid high-contrast Dark/Light surfaces, zero double white boxes).
 */
@Composable
fun crystalFillBrush(elevated: Boolean = false, accentTint: Color? = null): Brush {
    val novaColors = LocalNovaColors.current
    val base = if (elevated) novaColors.elevatedSurface else novaColors.surface
    val tinted = if (accentTint != null && elevated) {
        val alpha = if (novaColors.isDark) 0.12f else 0.08f
        Brush.linearGradient(
            colors = listOf(
                base,
                Color(
                    red = (base.red * (1f - alpha) + accentTint.red * alpha).coerceIn(0f, 1f),
                    green = (base.green * (1f - alpha) + accentTint.green * alpha).coerceIn(0f, 1f),
                    blue = (base.blue * (1f - alpha) + accentTint.blue * alpha).coerceIn(0f, 1f),
                    alpha = 1f
                )
            )
        )
    } else {
        Brush.linearGradient(colors = listOf(base, base))
    }
    return tinted
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    accentBorder: Color? = null,
    elevated: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val novaColors = LocalNovaColors.current
    val containerColor = if (elevated) novaColors.elevatedSurface else novaColors.surface
    val borderColor = accentBorder ?: novaColors.borderPrimary
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.clip(shape),
            content = content
        )
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accentBorder: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val novaColors = LocalNovaColors.current
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier,
        shape = shape,
        color = novaColors.surface,
        border = BorderStroke(1.dp, accentBorder ?: novaColors.borderPrimary),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

/**
 * Clean, calm, zero-blur NOVA canvas background using official #0B0718 (Dark) and #FAF9FF (Light).
 * Eliminates expensive RenderEffect 52.dp GPU blurs to keep frame times crisp and battery usage low.
 */
@Composable
fun CosmicBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val novaColors = LocalNovaColors.current
    Box(
        modifier = modifier.background(novaColors.backgroundPrimary)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        novaColors.purplePrimary.copy(alpha = if (novaColors.isDark) 0.11f else 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.08f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.5f, h * 0.08f)
            )
        }
        content()
    }
}
