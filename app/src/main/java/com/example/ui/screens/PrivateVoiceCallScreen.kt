package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.adult_mode.AfterDarkManager
import com.example.domain.ActiveVoiceEngine
import com.example.domain.AfterDarkVocalStyle
import com.example.domain.HybridConnectionState
import com.example.domain.SphereState
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.NovaOrbSphere
import com.example.ui.components.NovaVoiceWaveform
import com.example.ui.components.SignalBarsIndicator
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.LocalNovaAccents
import com.example.ui.theme.SoftRose
import com.example.ui.theme.VelvetCrimson
import com.example.ui.theme.VioletDeep
import com.example.voice.HybridVoiceManager

@Composable
fun PrivateVoiceCallScreen(
    viewModel: NovaViewModel,
    onSwitchToTextChat: () -> Unit,
    onEndCall: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val accents = LocalNovaAccents.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sphereState by viewModel.effectiveSphereState.collectAsStateWithLifecycle()
    val incoming by viewModel.incomingAudioLevel.collectAsStateWithLifecycle()
    val outgoing by viewModel.outgoingAudioLevel.collectAsStateWithLifecycle()
    val isLiveActive by viewModel.isLiveSessionActive.collectAsStateWithLifecycle()
    val isMicMuted by viewModel.isMicMuted.collectAsStateWithLifecycle()
    val hybridHud by viewModel.hybridHudState.collectAsStateWithLifecycle()
    val subtitle by viewModel.liveSubtitle.collectAsStateWithLifecycle()

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && !isLiveActive) {
            viewModel.startPrivateVoiceCall()
        }
    }

    // Auto-connect private call smoothly on entry if permission is already granted
    LaunchedEffect(Unit) {
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic && !isLiveActive) {
            viewModel.startPrivateVoiceCall()
        } else if (!hasMic) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val activeLevel = maxOf(incoming, outgoing).coerceIn(0f, 1f)
    val smoothAudio by animateFloatAsState(
        targetValue = if (isLiveActive) activeLevel else 0.12f,
        animationSpec = spring(stiffness = 280f),
        label = "private_call_audio"
    )
    val pulseTransition = rememberInfiniteTransition(label = "private_call_aura")
    val haloBreath by pulseTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_breath"
    )

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        // Subtle cinematic crimson + violet spotlight aura reactive to live audio
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.44f)
            val baseRadius = size.minDimension * (0.48f + smoothAudio * 0.25f) * haloBreath
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        VelvetCrimson.copy(alpha = 0.28f + smoothAudio * 0.22f),
                        accents.orbPrimary.copy(alpha = 0.16f + smoothAudio * 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius
                ),
                center = center,
                radius = baseRadius
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp)
                .widthIn(max = 580.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar: Back cleanly (keeps chat context) + Private Call Status + Privacy Lock Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("private_call_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "العودة لإعدادات الوضع الخاص"
                    )
                }

                val engineDotColor = when {
                    hybridHud.isReconnecting || hybridHud.connectionState == HybridConnectionState.PROBING_PRIMARY -> LavenderGlow
                    hybridHud.activeEngine == ActiveVoiceEngine.FALLBACK_PIPELINE -> AmberWarn
                    isLiveActive -> EmeraldLive
                    else -> SoftRose
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = VelvetCrimson.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, VelvetCrimson.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(engineDotColor, CircleShape)
                        )
                        Text(
                            text = if (isLiveActive) {
                                "${hybridHud.activeEngine.labelAr} • ${HybridVoiceManager.formatCallDuration(hybridHud.callDurationSec)}"
                            } else {
                                "المحادثة الصوتية الخاصة"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (isLiveActive) {
                            SignalBarsIndicator(quality = hybridHud.signalQuality, activeColor = engineDotColor)
                        }
                    }
                }

                IconButton(
                    onClick = {
                        viewModel.updateSettings { it.copy(afterDarkEphemeralCall = !it.afterDarkEphemeralCall) }
                    },
                    modifier = Modifier.testTag("private_call_ephemeral_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = if (settings.afterDarkEphemeralCall) "جلسة مؤقتة مفعلة" else "حفظ محلي اختياري",
                        tint = if (settings.afterDarkEphemeralCall) EmeraldLive else SoftRose
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Companion Name, 3D Avatar Medallion, Active Voice & Dialect Tags
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accents.glassSurface.copy(alpha = 0.72f), RoundedCornerShape(22.dp))
                    .border(1.dp, VelvetCrimson.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(listOf(VelvetCrimson, SoftRose, LavenderGlow)),
                            shape = CircleShape
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nova_private_avatar_1797442593107),
                        contentDescription = settings.afterDarkPersona.labelAr,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = settings.afterDarkPersona.labelAr,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.NightlightRound,
                            contentDescription = null,
                            tint = VelvetCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "${settings.afterDarkLevel.labelAr} • ${settings.afterDarkDialect.labelAr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftRose,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "الصوت: ${AfterDarkManager.effectivePrivateVoice(settings).displayNameAr} • ${settings.afterDarkVocalStyle.labelAr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Vocal Style Switcher during call
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AfterDarkVocalStyle.entries.forEach { style ->
                    val selected = settings.afterDarkVocalStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.updateSettings { it.copy(afterDarkVocalStyle = style) } },
                        label = { Text(style.labelAr) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VelvetCrimson.copy(alpha = 0.28f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Centerpiece: Reactive NOVA Orb Sphere synced with incoming & outgoing voice
            NovaOrbSphere(
                state = sphereState,
                incomingLevel = if (isMicMuted) 0f else incoming,
                outgoingLevel = outgoing,
                intensity = (settings.orbIntensity + 0.15f).coerceAtMost(1.3f),
                afterDarkActive = true,
                size = 196.dp,
                onClick = {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic) {
                        if (!isLiveActive) viewModel.startPrivateVoiceCall() else viewModel.toggleMicMute()
                    } else {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier.testTag("private_call_nova_orb")
            )

            Spacer(modifier = Modifier.height(10.dp))

            NovaVoiceWaveform(
                level = maxOf(if (isMicMuted) 0f else incoming, outgoing),
                isActive = isLiveActive && !isMicMuted &&
                    (sphereState == SphereState.LISTENING || sphereState == SphereState.SPEAKING),
                modifier = Modifier.fillMaxWidth(0.84f)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Clear Listening / Speaking / Muted Indicator
            Text(
                text = when {
                    !isLiveActive -> "اضغط اتصال لبدء المكالمة الخاصة"
                    isMicMuted -> "الميكروفون مكتوم مؤقتاً"
                    sphereState == SphereState.SPEAKING -> "${settings.afterDarkPersona.labelAr} تتحدث الآن..."
                    sphereState == SphereState.THINKING -> "تتفاعل معك لحظة..."
                    else -> "تستمع إليك الآن — تحدّث بحرية"
                },
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    isMicMuted -> VelvetCrimson
                    isLiveActive -> SoftRose
                    else -> MaterialTheme.colorScheme.primary
                },
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = when {
                    hybridHud.isReconnecting -> hybridHud.statusTextAr
                    subtitle != null -> subtitle!!
                    else -> "مكالمة عفوية فورية • لا يتم حفظ تسجيلات صوتية على الجهاز"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (hybridHud.isReconnecting) LavenderGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            if (hybridHud.isUsingSubstituteVoice && !hybridHud.substituteVoiceNoticeAr.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = hybridHud.substituteVoiceNoticeAr!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarn,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Privacy Mode Banner
            Text(
                text = if (settings.afterDarkEphemeralCall) {
                    "الخصوصية: جلسة مؤقتة — تُحذف رسائل المكالمة تلقائياً عند الإنهاء"
                } else {
                    "الخصوصية: حفظ محلي اختياري فقط — معزولة عن NOVA الأساسي والإشعارات"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Bottom Call Dock: Mute Mic | End Call (Crimson Circle) | Switch to Text Chat
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrivateCallActionTile(
                    icon = if (isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = if (isMicMuted) "إلغاء الكتم" else "كتم الصوت",
                    tint = if (isMicMuted) VelvetCrimson else SoftRose,
                    onClick = { viewModel.toggleMicMute() },
                    modifier = Modifier.testTag("private_call_mute_button")
                )

                // Primary End Call / Connect Glowing Crimson Button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                if (isLiveActive) listOf(VelvetCrimson, Color(0xFFE11D48))
                                else listOf(VioletDeep, VelvetCrimson)
                            )
                        )
                        .border(2.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                        .clickable {
                            if (isLiveActive) {
                                viewModel.endPrivateVoiceCall()
                                onEndCall()
                            } else {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) viewModel.startPrivateVoiceCall()
                                else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                        .testTag("private_call_end_button")
                ) {
                    Icon(
                        imageVector = if (isLiveActive) Icons.Filled.CallEnd else Icons.Filled.PhoneInTalk,
                        contentDescription = if (isLiveActive) "إنهاء المكالمة" else "بدء المكالمة",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                PrivateCallActionTile(
                    icon = Icons.Filled.Keyboard,
                    label = "كتابة",
                    tint = LavenderGlow,
                    onClick = onSwitchToTextChat,
                    modifier = Modifier.testTag("private_call_switch_text_button")
                )
            }
        }
    }
}

@Composable
private fun PrivateCallActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalNovaAccents.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = accents.glassSurface,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
        modifier = modifier
            .widthIn(min = 96.dp)
            .height(64.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
