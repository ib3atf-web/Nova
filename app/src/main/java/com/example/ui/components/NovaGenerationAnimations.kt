package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.GenerationProgressState
import com.example.domain.GenerationTaskKind
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LocalNovaAccents
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.SkyCyan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NovaGenerationProgressCard(
    state: GenerationProgressState,
    modifier: Modifier = Modifier
) {
    val animatedPercent by animateIntAsState(
        targetValue = state.progressPercent.coerceIn(0, 100),
        animationSpec = spring(stiffness = 180f, dampingRatio = 0.85f),
        label = "gen_percent"
    )
    val animatedFraction by animateFloatAsState(
        targetValue = (state.progressPercent.coerceIn(0, 100)) / 100f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "gen_fraction"
    )

    AnimatedContent(
        targetState = state.kind,
        transitionSpec = {
            fadeIn(tween(240)) togetherWith fadeOut(tween(180))
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag("generation_progress_card_${state.kind.name.lowercase()}"),
        label = "gen_kind_transition"
    ) { kind ->
        when (kind) {
            GenerationTaskKind.IMAGE, GenerationTaskKind.IMAGE_EDIT -> {
                ImageGenerationCanvasCard(
                    state = state,
                    percent = animatedPercent,
                    fraction = animatedFraction
                )
            }
            GenerationTaskKind.DOCUMENT -> {
                DocumentGenerationSkeletonCard(
                    state = state,
                    percent = animatedPercent,
                    fraction = animatedFraction
                )
            }
            GenerationTaskKind.TABLE -> {
                TableGenerationSkeletonCard(
                    state = state,
                    percent = animatedPercent,
                    fraction = animatedFraction
                )
            }
            GenerationTaskKind.CODE -> {
                CodeGenerationSkeletonCard(
                    state = state,
                    percent = animatedPercent,
                    fraction = animatedFraction
                )
            }
            GenerationTaskKind.SEARCH -> {
                SearchGenerationSkeletonCard(
                    state = state,
                    percent = animatedPercent,
                    fraction = animatedFraction
                )
            }
            GenerationTaskKind.VOICE_TRANSCRIBE -> {
                VoiceTranscribeSkeletonCard(
                    state = state,
                    percent = animatedPercent,
                    fraction = animatedFraction
                )
            }
            GenerationTaskKind.THINKING -> {
                ThinkingGenerationCard(
                    state = state,
                    fraction = animatedFraction
                )
            }
        }
    }
}

@Composable
private fun GenerationCardHeader(
    icon: ImageVector,
    title: String,
    badge: String,
    elapsed: String,
    percent: Int?,
    accent: Color
) {
    val novaColors = LocalNovaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = novaColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = novaColors.elevatedSurface,
                border = BorderStroke(1.dp, novaColors.borderPrimary)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = null,
                        tint = novaColors.textSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = elapsed,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum"
                        ),
                        color = novaColors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (percent != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum"
                        ),
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedStageFooter(
    stageAr: String,
    fraction: Float,
    accent: Color
) {
    val novaColors = LocalNovaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AnimatedContent(
            targetState = stageAr,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "stage_text"
        ) { stage ->
            Text(
                text = stage,
                style = MaterialTheme.typography.bodySmall,
                color = novaColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0.03f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50)),
            color = accent,
            trackColor = accent.copy(alpha = 0.15f)
        )
    }
}

/**
 * ChatGPT / Gemini style animated image canvas skeleton with drifting iridescent mesh blobs,
 * crystalline shimmer wave, viewfinder brackets, circular percentage ring, and live timer.
 */
@Composable
private fun ImageGenerationCanvasCard(
    state: GenerationProgressState,
    percent: Int,
    fraction: Float
) {
    val novaColors = LocalNovaColors.current
    val accents = LocalNovaAccents.current
    val infinite = rememberInfiniteTransition(label = "img_gen_canvas")
    val driftPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart),
        label = "drift"
    )
    val shimmerX by infinite.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "shimmer"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    val primary = novaColors.purplePrimary
    val secondary = accents.orbSecondary
    val tertiary = SkyCyan

    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        accentBorder = primary.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GenerationCardHeader(
                icon = Icons.Filled.Image,
                title = state.titleAr,
                badge = state.formatBadge,
                elapsed = state.formattedElapsed,
                percent = percent,
                accent = primary
            )

            // Image-shaped animated preview frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 216.dp, max = 256.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(novaColors.backgroundPrimary)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Base soft gradient wash
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.22f),
                                secondary.copy(alpha = 0.16f),
                                tertiary.copy(alpha = 0.18f)
                            ),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        )
                    )

                    // Drifting iridescent aurora blobs (clarity rises softly with progress)
                    val blobAlpha = (0.36f + fraction * 0.28f).coerceIn(0.32f, 0.68f)
                    val c1 = Offset(
                        x = w * (0.28f + 0.22f * cos(driftPhase)),
                        y = h * (0.32f + 0.18f * sin(driftPhase))
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = blobAlpha), Color.Transparent),
                            center = c1,
                            radius = w * 0.55f
                        ),
                        radius = w * 0.55f,
                        center = c1
                    )

                    val c2 = Offset(
                        x = w * (0.72f + 0.20f * sin(driftPhase * 0.85f)),
                        y = h * (0.62f + 0.22f * cos(driftPhase * 0.85f))
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(tertiary.copy(alpha = blobAlpha * 0.9f), Color.Transparent),
                            center = c2,
                            radius = w * 0.52f
                        ),
                        radius = w * 0.52f,
                        center = c2
                    )

                    val c3 = Offset(
                        x = w * (0.50f + 0.24f * cos(driftPhase * 1.25f + 1.4f)),
                        y = h * (0.45f + 0.24f * sin(driftPhase * 1.25f + 1.4f))
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(secondary.copy(alpha = blobAlpha * 0.85f), Color.Transparent),
                            center = c3,
                            radius = w * 0.44f
                        ),
                        radius = w * 0.44f,
                        center = c3
                    )

                    // Diagonal crystalline shimmer band
                    val sx = w * shimmerX
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.20f),
                                Color.Transparent
                            ),
                            start = Offset(sx - w * 0.22f, 0f),
                            end = Offset(sx + w * 0.22f, h)
                        )
                    )

                    // Faint progressive horizon silhouette (evokes a photo resolving into focus)
                    val horizonPath = Path().apply {
                        val base = h * 0.86f
                        moveTo(0f, h)
                        lineTo(0f, base - h * 0.14f)
                        lineTo(w * 0.22f, base - h * 0.26f)
                        lineTo(w * 0.44f, base - h * 0.10f)
                        lineTo(w * 0.68f, base - h * 0.30f)
                        lineTo(w, base - h * 0.08f)
                        lineTo(w, h)
                        close()
                    }
                    drawPath(
                        path = horizonPath,
                        color = Color.White.copy(alpha = 0.06f + fraction * 0.07f)
                    )

                    // Subtle camera viewfinder corner brackets
                    val pad = 16.dp.toPx()
                    val len = 18.dp.toPx()
                    val stroke = 2.dp.toPx()
                    val bc = Color.White.copy(alpha = 0.42f * pulse)
                    // Top-left
                    drawLine(bc, Offset(pad, pad), Offset(pad + len, pad), stroke, StrokeCap.Round)
                    drawLine(bc, Offset(pad, pad), Offset(pad, pad + len), stroke, StrokeCap.Round)
                    // Top-right
                    drawLine(bc, Offset(w - pad, pad), Offset(w - pad - len, pad), stroke, StrokeCap.Round)
                    drawLine(bc, Offset(w - pad, pad), Offset(w - pad, pad + len), stroke, StrokeCap.Round)
                    // Bottom-left
                    drawLine(bc, Offset(pad, h - pad), Offset(pad + len, h - pad), stroke, StrokeCap.Round)
                    drawLine(bc, Offset(pad, h - pad), Offset(pad, h - pad - len), stroke, StrokeCap.Round)
                    // Bottom-right
                    drawLine(bc, Offset(w - pad, h - pad), Offset(w - pad - len, h - pad), stroke, StrokeCap.Round)
                    drawLine(bc, Offset(w - pad, h - pad), Offset(w - pad, h - pad - len), stroke, StrokeCap.Round)
                }

                // Frosted center progress ring & percentage counter
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.34f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f)),
                        modifier = Modifier.size(86.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { fraction.coerceIn(0.03f, 1f) },
                                modifier = Modifier.size(72.dp),
                                strokeWidth = 4.5.dp,
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.20f)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$percent%",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = state.formattedElapsed,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    ),
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    if (state.promptHint.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.32f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f))
                        ) {
                            Text(
                                text = state.promptHint.take(44),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            AnimatedStageFooter(
                stageAr = state.stageAr,
                fraction = fraction,
                accent = primary
            )
        }
    }
}

/**
 * Document/PDF-shaped animated skeleton showing pages & text lines filling progressively.
 */
@Composable
private fun DocumentGenerationSkeletonCard(
    state: GenerationProgressState,
    percent: Int,
    fraction: Float
) {
    val novaColors = LocalNovaColors.current
    val accent = novaColors.info
    val pulse = rememberShimmerPhase()

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        accentBorder = accent.copy(alpha = 0.50f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GenerationCardHeader(
                icon = Icons.Filled.Description,
                title = state.titleAr,
                badge = state.formatBadge,
                elapsed = state.formattedElapsed,
                percent = percent,
                accent = accent
            )

            // Miniature page frame with lines revealing top-to-bottom
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = novaColors.backgroundPrimary.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, novaColors.borderPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val lineWidths = listOf(0.55f, 0.96f, 0.88f, 0.78f, 0.92f, 0.64f)
                    lineWidths.forEachIndexed { idx, targetWidth ->
                        val lineThreshold = idx.toFloat() / lineWidths.size.toFloat()
                        val filled = (fraction >= lineThreshold)
                        val barColor = if (filled) {
                            accent.copy(alpha = 0.28f + 0.14f * sin(pulse + idx).coerceAtLeast(0f))
                        } else {
                            novaColors.textTertiary.copy(alpha = 0.12f)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(targetWidth)
                                .height(if (idx == 0) 14.dp else 9.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(barColor)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    // Mini embedded table hint inside report
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(3) { col ->
                            val lit = fraction > (0.45f + col * 0.15f)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (lit) accent.copy(alpha = 0.22f)
                                        else novaColors.textTertiary.copy(alpha = 0.10f)
                                    )
                            )
                        }
                    }
                }
            }

            AnimatedStageFooter(stageAr = state.stageAr, fraction = fraction, accent = accent)
        }
    }
}

/**
 * Spreadsheet/Table-shaped animated grid skeleton with cells lighting up in a smooth wave.
 */
@Composable
private fun TableGenerationSkeletonCard(
    state: GenerationProgressState,
    percent: Int,
    fraction: Float
) {
    val novaColors = LocalNovaColors.current
    val accent = EmeraldLive
    val phase = rememberShimmerPhase()

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        accentBorder = accent.copy(alpha = 0.50f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GenerationCardHeader(
                icon = Icons.Filled.TableChart,
                title = state.titleAr,
                badge = state.formatBadge,
                elapsed = state.formattedElapsed,
                percent = percent,
                accent = accent
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = novaColors.backgroundPrimary.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, novaColors.borderPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(4) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(accent.copy(alpha = 0.36f))
                            )
                        }
                    }
                    // Animated Data Rows
                    val rows = 3
                    val cols = 4
                    repeat(rows) { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            repeat(cols) { c ->
                                val cellIndex = r * cols + c
                                val threshold = cellIndex.toFloat() / (rows * cols).toFloat()
                                val lit = fraction >= threshold
                                val wave = (0.5f + 0.5f * sin(phase - cellIndex * 0.45f))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (lit) accent.copy(alpha = 0.14f + 0.14f * wave)
                                            else novaColors.textTertiary.copy(alpha = 0.10f)
                                        )
                                )
                            }
                        }
                    }
                }
            }

            AnimatedStageFooter(stageAr = state.stageAr, fraction = fraction, accent = accent)
        }
    }
}

/**
 * Code-editor-shaped animated skeleton with syntax bars typing out line-by-line & blinking cursor.
 */
@Composable
private fun CodeGenerationSkeletonCard(
    state: GenerationProgressState,
    percent: Int,
    fraction: Float
) {
    val novaColors = LocalNovaColors.current
    val accent = SkyCyan
    val phase = rememberShimmerPhase()
    val cursorAlpha = if (sin(phase * 2.2f) > 0f) 1f else 0.15f

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        accentBorder = accent.copy(alpha = 0.50f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GenerationCardHeader(
                icon = Icons.Filled.Code,
                title = state.titleAr,
                badge = state.formatBadge,
                elapsed = state.formattedElapsed,
                percent = percent,
                accent = accent
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0E111D),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Traffic light dots
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF5F56)))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFFBD2E)))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF27C93F)))
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val codeLines = listOf(
                        listOf(0.18f to Color(0xFFC084FC), 0.34f to Color(0xFF38BDF8)),
                        listOf(0.10f to Color.Transparent, 0.24f to Color(0xFF34D399), 0.32f to Color(0xFFFBBF24)),
                        listOf(0.10f to Color.Transparent, 0.42f to Color(0xFF60A5FA), 0.20f to Color(0xFFF472B6)),
                        listOf(0.18f to Color.Transparent, 0.46f to Color(0xFF94A3B8)),
                        listOf(0.28f to Color(0xFFC084FC), 0.22f to Color(0xFF34D399))
                    )
                    codeLines.forEachIndexed { idx, tokens ->
                        val activeLine = fraction >= (idx.toFloat() / codeLines.size.toFloat())
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                ),
                                color = Color.White.copy(alpha = 0.30f),
                                modifier = Modifier.width(14.dp)
                            )
                            tokens.forEach { (wFrac, color) ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(wFrac.coerceAtMost(0.6f))
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (color == Color.Transparent) Color.Transparent
                                            else color.copy(alpha = if (activeLine) 0.72f else 0.16f)
                                        )
                                )
                            }
                            if (idx == ((fraction * codeLines.lastIndex).toInt().coerceIn(0, codeLines.lastIndex))) {
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height(11.dp)
                                        .alpha(cursorAlpha)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedStageFooter(stageAr = state.stageAr, fraction = fraction, accent = accent)
        }
    }
}

/**
 * Web Search radar & shimmering source pill skeletons.
 */
@Composable
private fun SearchGenerationSkeletonCard(
    state: GenerationProgressState,
    percent: Int,
    fraction: Float
) {
    val novaColors = LocalNovaColors.current
    val accent = novaColors.info
    val infinite = rememberInfiniteTransition(label = "search_radar")
    val ringScale by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "ring"
    )

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        accentBorder = accent.copy(alpha = 0.50f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GenerationCardHeader(
                icon = Icons.Filled.Public,
                title = state.titleAr,
                badge = state.formatBadge,
                elapsed = state.formattedElapsed,
                percent = percent,
                accent = accent
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(56.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = (size.minDimension / 2f) * ringScale
                        drawCircle(
                            color = accent.copy(alpha = (1f - ringScale) * 0.65f),
                            radius = r,
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(
                            color = accent.copy(alpha = 0.14f),
                            radius = size.minDimension * 0.32f
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Public,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0.92f, 0.78f, 0.66f).forEachIndexed { i, wf ->
                        val active = fraction >= i * 0.28f
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(wf)
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (active) accent.copy(alpha = 0.28f)
                                    else novaColors.textTertiary.copy(alpha = 0.12f)
                                )
                        )
                    }
                }
            }

            AnimatedStageFooter(stageAr = state.stageAr, fraction = fraction, accent = accent)
        }
    }
}

/**
 * Voice-to-text animated card morphing waveform bars into shimmering text lines.
 */
@Composable
private fun VoiceTranscribeSkeletonCard(
    state: GenerationProgressState,
    percent: Int,
    fraction: Float
) {
    val accent = SkyCyan
    val phase = rememberShimmerPhase()

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        accentBorder = accent.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GenerationCardHeader(
                icon = Icons.Filled.GraphicEq,
                title = state.titleAr,
                badge = state.formatBadge,
                elapsed = state.formattedElapsed,
                percent = percent,
                accent = accent
            )

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            ) {
                val bars = 26
                val gap = 4.dp.toPx()
                val barW = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(2.dp.toPx())
                for (i in 0 until bars) {
                    val x = i * (barW + gap)
                    val norm = i.toFloat() / bars.toFloat()
                    val wave = (0.35f + 0.65f * kotlin.math.abs(sin(phase * 1.8f + i * 0.42f)))
                    val h = (size.height * wave * (0.65f + 0.35f * sin(norm * PI.toFloat()))).coerceAtLeast(4.dp.toPx())
                    val lit = norm <= fraction
                    drawRoundRect(
                        color = if (lit) accent else accent.copy(alpha = 0.28f),
                        topLeft = Offset(x, (size.height - h) / 2f),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            AnimatedStageFooter(stageAr = state.stageAr, fraction = fraction, accent = accent)
        }
    }
}

/**
 * Refined thinking indicator with crystalline spark, pulsing dots, and elapsed timer.
 */
@Composable
private fun ThinkingGenerationCard(
    state: GenerationProgressState,
    fraction: Float
) {
    val novaColors = LocalNovaColors.current
    val accent = novaColors.purplePrimary
    val phase = rememberShimmerPhase()

    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        elevated = false,
        accentBorder = accent.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = state.stageAr,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = novaColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(3) { i ->
                            val dotAlpha = (0.3f + 0.7f * ((sin(phase * 1.9f - i * 0.9f) + 1f) / 2f))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = dotAlpha))
                            )
                        }
                    }
                    Text(
                        text = state.formattedElapsed,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = novaColors.textTertiary
                    )
                }
            }
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(50)),
                color = accent,
                trackColor = accent.copy(alpha = 0.12f)
            )
        }
    }
}

/**
 * Animated waveform-to-text placeholder displayed INSIDE the user's chat bubble
 * immediately after sending a voice note while it transcribes into live chat text.
 */
@Composable
fun VoiceTranscribingBubbleContent(modifier: Modifier = Modifier) {
    val novaColors = LocalNovaColors.current
    val phase = rememberShimmerPhase()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_transcribing_bubble"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = "جارٍ تحويل الصوت إلى نص",
                tint = SkyCyan,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "جارٍ تحويل رسالتك الصوتية إلى نص...",
                style = MaterialTheme.typography.labelMedium,
                color = SkyCyan,
                fontWeight = FontWeight.SemiBold
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            val bars = 18
            val gap = 3.dp.toPx()
            val barW = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(2.dp.toPx())
            for (i in 0 until bars) {
                val x = i * (barW + gap)
                val wave = 0.30f + 0.70f * kotlin.math.abs(sin(phase * 2.1f + i * 0.45f))
                val h = (size.height * wave).coerceAtLeast(3.dp.toPx())
                drawRoundRect(
                    color = SkyCyan.copy(alpha = 0.55f + 0.35f * wave),
                    topLeft = Offset(x, (size.height - h) / 2f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(novaColors.textTertiary.copy(alpha = 0.16f + 0.10f * sin(phase).coerceAtLeast(0f)))
        )
    }
}

@Composable
private fun rememberShimmerPhase(): Float {
    val infinite = rememberInfiniteTransition(label = "nova_shimmer_phase")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    return phase
}
