package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.NovaVoice
import com.example.domain.PersonalityMode
import com.example.ui.theme.LocalNovaAccents
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaGlow
import com.example.ui.theme.NovaLavender
import com.example.ui.theme.NovaPurpleDeep
import com.example.ui.theme.NovaPurplePrimary
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SoftRose
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Custom NOVA Brand Logo: Flowing geometric "N" ribbon + purple orbital ring + 4-point star sparkle.
 * Static by default (zero idle GPU burn); enable [animated] only on Splash or active states.
 */
@Composable
fun NovaBrandLogo(
    size: Dp = 56.dp,
    animated: Boolean = false,
    modifier: Modifier = Modifier
) {
    val novaColors = LocalNovaColors.current
    val pulse = if (animated) {
        val transition = rememberInfiniteTransition(label = "nova_brand_pulse")
        val value by transition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "brand_pulse_val"
        )
        value
    } else {
        1f
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val minDim = this.size.minDimension

        // Soft purple aura glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    novaColors.purplePrimary.copy(alpha = if (novaColors.isDark) 0.28f else 0.16f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = minDim * 0.52f * pulse
            ),
            radius = minDim * 0.52f * pulse,
            center = Offset(cx, cy)
        )

        // Subtle orbital ring
        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(
                    novaColors.glow.copy(alpha = 0.78f),
                    novaColors.purplePrimary.copy(alpha = 0.35f),
                    novaColors.purpleDeep.copy(alpha = 0.72f)
                )
            ),
            startAngle = -38f,
            sweepAngle = 292f,
            useCenter = false,
            topLeft = Offset(w * 0.10f, h * 0.10f),
            size = Size(w * 0.80f, h * 0.80f),
            style = Stroke(width = minDim * 0.055f, cap = StrokeCap.Round)
        )

        // Flowing geometric 'N' ribbon
        val nStrokeWidth = minDim * 0.125f
        val nPath = Path().apply {
            moveTo(w * 0.30f, h * 0.71f)
            lineTo(w * 0.30f, h * 0.33f)
            cubicTo(
                w * 0.30f, h * 0.27f,
                w * 0.36f, h * 0.27f,
                w * 0.41f, h * 0.34f
            )
            lineTo(w * 0.59f, h * 0.66f)
            cubicTo(
                w * 0.64f, h * 0.73f,
                w * 0.70f, h * 0.73f,
                w * 0.70f, h * 0.67f
            )
            lineTo(w * 0.70f, h * 0.36f)
        }
        drawPath(
            path = nPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    if (novaColors.isDark) NovaGlow else NovaPurplePrimary,
                    novaColors.purplePrimary,
                    novaColors.purpleDeep
                ),
                start = Offset(w * 0.26f, h * 0.26f),
                end = Offset(w * 0.74f, h * 0.74f)
            ),
            style = Stroke(
                width = nStrokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // 4-point star sparkle at upper-right orbit gap
        val sx = w * 0.74f
        val sy = h * 0.24f
        val sr = minDim * 0.145f * pulse
        val si = sr * 0.24f
        val sparkPath = Path().apply {
            moveTo(sx, sy - sr)
            quadraticTo(sx + si * 0.4f, sy - si * 0.4f, sx + sr, sy)
            quadraticTo(sx + si * 0.4f, sy + si * 0.4f, sx, sy + sr)
            quadraticTo(sx - si * 0.4f, sy + si * 0.4f, sx - sr, sy)
            quadraticTo(sx - si * 0.4f, sy - si * 0.4f, sx, sy - sr)
            close()
        }
        drawPath(
            path = sparkPath,
            brush = Brush.radialGradient(
                colors = listOf(Color.White, NovaLavender, NovaPurplePrimary),
                center = Offset(sx, sy),
                radius = sr
            )
        )
    }
}

/**
 * Signature 4-point glowing NOVA star emblem. Static unless [animated] = true.
 */
@Composable
fun NovaFourPointStarEmblem(
    size: Dp = 84.dp,
    animated: Boolean = false,
    modifier: Modifier = Modifier
) {
    NovaBrandLogo(
        size = size,
        animated = animated,
        modifier = modifier
    )
}

@Composable
fun NovaWordmark(
    fontSizeSp: Float = 28f,
    modifier: Modifier = Modifier
) {
    Text(
        text = "NOVA",
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = fontSizeSp.sp,
        letterSpacing = 4.sp,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
    )
}

@Composable
fun NovaAvatarBadge(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val novaColors = LocalNovaColors.current
    Surface(
        shape = CircleShape,
        color = novaColors.elevatedSurface,
        border = BorderStroke(1.dp, novaColors.borderPrimary),
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            NovaBrandLogo(size = size * 0.78f, animated = false)
        }
    }
}

/**
 * Reactive violet audio waveform bars for live listening / speaking feedback.
 * Only animates phase when [isActive] is true so idle state burns zero frames.
 */
@Composable
fun NovaVoiceWaveform(
    level: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val accents = LocalNovaAccents.current
    val phase = if (isActive) {
        val transition = rememberInfiniteTransition(label = "waveform")
        val animPhase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        )
        animPhase
    } else {
        0f
    }
    val smoothLevel by animateFloatAsState(
        targetValue = if (isActive) level.coerceIn(0.18f, 1f) else 0.14f,
        animationSpec = spring(stiffness = 420f),
        label = "wave_level"
    )

    Canvas(modifier = modifier.height(74.dp)) {
        val barCount = 33
        val centerIdx = barCount / 2f
        val barWidth = (size.width / (barCount * 1.9f)).coerceIn(2.5.dp.toPx(), 5.dp.toPx())
        val gap = (size.width - barCount * barWidth) / (barCount + 1)
        val centerY = size.height / 2f

        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, accents.orbPrimary.copy(alpha = 0.4f), Color.Transparent)
            ),
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = 1.2.dp.toPx()
        )

        for (i in 0 until barCount) {
            val distNorm = 1f - (abs(i - centerIdx) / centerIdx)
            val envelope = (distNorm * distNorm * 0.85f + 0.15f)
            val wave = if (isActive) {
                0.45f + 0.55f * abs(sin(phase + i * 0.48f))
            } else {
                0.35f + 0.2f * abs(sin(i * 0.6f))
            }
            val barHeight = (size.height * 0.86f * envelope * smoothLevel * wave)
                .coerceIn(4.dp.toPx(), size.height * 0.92f)
            val x = gap + i * (barWidth + gap)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(NovaLavender, accents.orbPrimary, NovaPurpleDeep)
                ),
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Stylized native Compose vector artwork representing NOVA's companion persona.
 */
@Composable
fun NovaCompanionPortrait(
    personality: PersonalityMode = PersonalityMode.BALANCED,
    voice: NovaVoice = NovaVoice.SULAFAT,
    size: Dp = 84.dp,
    circular: Boolean = false,
    selected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accents = LocalNovaAccents.current
    val novaColors = LocalNovaColors.current
    val hairColorPrimary = when (voice) {
        NovaVoice.SULAFAT, NovaVoice.VINDEMIATRIX -> Color(0xFF9333EA)
        NovaVoice.ACHERNAR, NovaVoice.DESPINA -> Color(0xFF7E22CE)
        NovaVoice.AOEDE, NovaVoice.LEDA -> Color(0xFFA855F7)
        NovaVoice.ERINOME, NovaVoice.ZEPHYR -> Color(0xFF6D28D9)
    }
    val cyberGlow = when (personality) {
        PersonalityMode.ENERGETIC -> SkyCyan
        PersonalityMode.BALANCED -> accents.orbPrimary
        PersonalityMode.LAZY -> SoftRose
    }

    val shape = if (circular) CircleShape else RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        hairColorPrimary.copy(alpha = 0.45f),
                        Color(0xFF190A36),
                        Color(0xFF0B0718)
                    )
                )
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) novaColors.purplePrimary else novaColors.borderPrimary,
                shape = shape
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cyberGlow.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.42f),
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = Offset(w * 0.5f, h * 0.42f)
            )

            val backHair = Path().apply {
                moveTo(w * 0.22f, h * 0.44f)
                quadraticTo(w * 0.14f, h * 0.72f, w * 0.18f, h)
                lineTo(w * 0.82f, h)
                quadraticTo(w * 0.86f, h * 0.72f, w * 0.78f, h * 0.44f)
                quadraticTo(w * 0.5f, h * 0.06f, w * 0.22f, h * 0.44f)
                close()
            }
            drawPath(
                path = backHair,
                brush = Brush.verticalGradient(
                    colors = listOf(NovaLavender, hairColorPrimary, Color(0xFF2E1065))
                )
            )

            val shoulders = Path().apply {
                moveTo(w * 0.16f, h)
                quadraticTo(w * 0.24f, h * 0.74f, w * 0.42f, h * 0.72f)
                lineTo(w * 0.58f, h * 0.72f)
                quadraticTo(w * 0.76f, h * 0.74f, w * 0.84f, h)
                close()
            }
            drawPath(
                path = shoulders,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF1E143B), Color(0xFF0B071C))
                )
            )
            drawLine(
                color = cyberGlow.copy(alpha = 0.9f),
                start = Offset(w * 0.34f, h * 0.78f),
                end = Offset(w * 0.5f, h * 0.90f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = cyberGlow.copy(alpha = 0.9f),
                start = Offset(w * 0.66f, h * 0.78f),
                end = Offset(w * 0.5f, h * 0.90f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            drawRoundRect(
                color = Color(0xFFE7C8DA),
                topLeft = Offset(w * 0.43f, h * 0.56f),
                size = Size(w * 0.14f, h * 0.19f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
            )

            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFF9E5EE), Color(0xFFE5BED3))
                ),
                topLeft = Offset(w * 0.33f, h * 0.25f),
                size = Size(w * 0.34f, h * 0.38f)
            )

            val eyeY = h * 0.43f
            when (personality) {
                PersonalityMode.LAZY -> {
                    drawArc(
                        color = Color(0xFF3B125E),
                        startAngle = 15f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(w * 0.38f, eyeY - h * 0.01f),
                        size = Size(w * 0.08f, h * 0.04f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFF3B125E),
                        startAngle = 15f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(w * 0.54f, eyeY - h * 0.01f),
                        size = Size(w * 0.08f, h * 0.04f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                else -> {
                    drawCircle(color = Color(0xFF3B125E), radius = w * 0.025f, center = Offset(w * 0.42f, eyeY))
                    drawCircle(color = Color(0xFF3B125E), radius = w * 0.025f, center = Offset(w * 0.58f, eyeY))
                    drawCircle(color = Color.White, radius = w * 0.008f, center = Offset(w * 0.415f, eyeY - h * 0.006f))
                    drawCircle(color = Color.White, radius = w * 0.008f, center = Offset(w * 0.575f, eyeY - h * 0.006f))
                }
            }
            drawArc(
                color = Color(0xFFB35C86),
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.45f, h * 0.50f),
                size = Size(w * 0.10f, h * 0.05f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )

            val bangs = Path().apply {
                moveTo(w * 0.30f, h * 0.36f)
                quadraticTo(w * 0.36f, h * 0.16f, w * 0.52f, h * 0.19f)
                quadraticTo(w * 0.68f, h * 0.21f, w * 0.70f, h * 0.38f)
                quadraticTo(w * 0.62f, h * 0.28f, w * 0.50f, h * 0.31f)
                quadraticTo(w * 0.38f, h * 0.28f, w * 0.30f, h * 0.36f)
                close()
            }
            drawPath(
                path = bangs,
                brush = Brush.horizontalGradient(
                    colors = listOf(hairColorPrimary, NovaLavender.copy(alpha = 0.9f), hairColorPrimary)
                )
            )
        }
    }
}

/**
 * Clean neon neural brain illustration for NOVA Memory screen (static by default).
 */
@Composable
fun NovaNeonBrainArt(
    size: Dp = 128.dp,
    animated: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accents = LocalNovaAccents.current
    val glowPulse = if (animated) {
        val transition = rememberInfiniteTransition(label = "brain_glow")
        val animVal by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "brain_pulse"
        )
        animVal
    } else {
        1f
    }

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.36f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accents.orbPrimary.copy(alpha = 0.35f * glowPulse),
                    accents.orbSecondary.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r * 1.5f
            ),
            radius = r * 1.5f,
            center = Offset(cx, cy)
        )

        val leftHemi = Path().apply {
            moveTo(cx - r * 0.05f, cy - r * 0.72f)
            cubicTo(cx - r * 0.85f, cy - r * 0.82f, cx - r * 1.1f, cy - r * 0.05f, cx - r * 0.82f, cy + r * 0.45f)
            cubicTo(cx - r * 0.55f, cy + r * 0.85f, cx - r * 0.1f, cy + r * 0.65f, cx - r * 0.05f, cy + r * 0.45f)
            close()
        }
        val rightHemi = Path().apply {
            moveTo(cx + r * 0.05f, cy - r * 0.72f)
            cubicTo(cx + r * 0.85f, cy - r * 0.82f, cx + r * 1.1f, cy - r * 0.05f, cx + r * 0.82f, cy + r * 0.45f)
            cubicTo(cx + r * 0.55f, cy + r * 0.85f, cx + r * 0.1f, cy + r * 0.65f, cx + r * 0.05f, cy + r * 0.45f)
            close()
        }

        val brainFill = Brush.radialGradient(
            colors = listOf(NovaLavender.copy(alpha = 0.88f), accents.orbPrimary.copy(alpha = 0.78f), NovaPurpleDeep),
            center = Offset(cx, cy - r * 0.1f),
            radius = r * 1.1f
        )
        drawPath(leftHemi, brush = brainFill)
        drawPath(rightHemi, brush = brainFill)
        drawPath(leftHemi, color = NovaLavender, style = Stroke(width = 1.8.dp.toPx()))
        drawPath(rightHemi, color = NovaLavender, style = Stroke(width = 1.8.dp.toPx()))

        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = Color.White.copy(alpha = 0.75f),
            startAngle = 150f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(cx - r * 0.75f, cy - r * 0.42f),
            size = Size(r * 0.55f, r * 0.55f),
            style = stroke
        )
        drawArc(
            color = Color.White.copy(alpha = 0.75f),
            startAngle = -100f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(cx + r * 0.2f, cy - r * 0.42f),
            size = Size(r * 0.55f, r * 0.55f),
            style = stroke
        )

        listOf(
            Offset(cx - r * 0.45f, cy - r * 0.15f),
            Offset(cx + r * 0.45f, cy - r * 0.15f),
            Offset(cx - r * 0.35f, cy + r * 0.25f),
            Offset(cx + r * 0.35f, cy + r * 0.25f),
            Offset(cx, cy - r * 0.28f)
        ).forEach { node ->
            drawCircle(color = Color.White, radius = 2.8.dp.toPx(), center = node)
        }
    }
}

/**
 * Primary purple CTA pill button matching NOVA brand identity.
 */
@Composable
fun NovaGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingContent: (@Composable RowScope.() -> Unit)? = null
) {
    val accents = LocalNovaAccents.current
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = Color.White.copy(alpha = 0.55f)
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
                brush = Brush.horizontalGradient(
                    colors = if (enabled) {
                        listOf(accents.buttonGradientStart, accents.buttonGradientEnd)
                    } else {
                        listOf(
                            accents.buttonGradientStart.copy(alpha = 0.42f),
                            accents.buttonGradientEnd.copy(alpha = 0.42f)
                        )
                    }
                )
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            if (leadingContent != null) {
                leadingContent()
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
fun NovaStatusPill(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val novaColors = LocalNovaColors.current
    val shape = RoundedCornerShape(50)
    Surface(
        shape = shape,
        color = novaColors.elevatedSurface,
        border = BorderStroke(1.dp, novaColors.borderPrimary),
        shadowElevation = 0.dp,
        modifier = if (onClick != null) modifier.clip(shape).clickable(onClick = onClick) else modifier.clip(shape)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(dotColor, CircleShape)
            )
            Text(
                text = "  $label",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = novaColors.textPrimary
            )
        }
    }
}
