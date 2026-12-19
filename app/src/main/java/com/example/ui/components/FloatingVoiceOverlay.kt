package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.ActiveVoiceEngine
import com.example.domain.HybridCallHudState
import com.example.domain.HybridConnectionState
import com.example.domain.PersonalityMode
import com.example.domain.SignalQuality
import com.example.domain.SphereState
import com.example.screen_analysis.ScreenCaptureHolder
import com.example.ui.NovaViewModel
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.LocalNovaAccents
import com.example.ui.theme.VelvetCrimson
import com.example.voice.HybridVoiceManager

@Composable
fun FloatingVoiceOverlay(
    visible: Boolean,
    viewModel: NovaViewModel,
    onMinimize: () -> Unit,
    onOpenVoiceStudio: () -> Unit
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
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val isScreenSharing by ScreenCaptureHolder.isSharing.collectAsStateWithLifecycle()

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && !isLiveActive) {
            viewModel.toggleLiveVoiceSession()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 4 },
        exit = fadeOut() + slideOutVertically { it / 4 }
    ) {
        CosmicBackground(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Reference Panel 2 Top Bar: Back + NOVA Avatar & Subtitle + Voice Picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier.testTag("overlay_minimize_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "العودة للمحادثة النصية"
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NovaAvatarBadge(size = 38.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "NOVA",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "مساعدك الذكي",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accents.glassSurface,
                        border = BorderStroke(1.dp, accents.glassBorder),
                        modifier = Modifier
                            .clickable { onOpenVoiceStudio() }
                            .testTag("overlay_voice_picker")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RecordVoiceOver,
                                contentDescription = "إعدادات الصوت",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = settings.dialect.labelAr.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                // Compact Hybrid Call HUD Strip (Engine badge, signal bars, MM:SS duration, mic, optional notices)
                Spacer(modifier = Modifier.height(8.dp))
                HybridCallStatusStrip(
                    hud = hybridHud,
                    isLiveActive = isLiveActive,
                    isMicMuted = isMicMuted
                )

                // Quick Personality + Voice Isolation Switcher
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PersonalityMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.personality == mode,
                            onClick = { viewModel.updateSettings { it.copy(personality = mode) } },
                            label = { Text(mode.labelAr) }
                        )
                    }
                    FilterChip(
                        selected = !settings.continuousConversation,
                        onClick = {
                            viewModel.setVoiceInterruptionAllowed(!settings.continuousConversation)
                        },
                        label = {
                            Text(
                                if (!settings.continuousConversation) "عزل صوتها عن المايك ✓" else "مقاطعة فورية (للسماعات)"
                            )
                        }
                    )
                }

                // Show last 2 real turns cleanly if conversation exists
                val recentTurns = messages.takeLast(2)
                if (recentTurns.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        recentTurns.forEach { turn ->
                            val isUser = turn.role == "user"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isUser) Arrangement.Start else Arrangement.End
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isUser) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    } else {
                                        accents.glassSurface
                                    },
                                    border = BorderStroke(1.dp, accents.glassBorder),
                                    modifier = Modifier.widthIn(max = 280.dp)
                                ) {
                                    Text(
                                        text = turn.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Reactive NOVA Sphere + Violet Audio Spectrum Waveform (matching Reference Panel 2)
                NovaOrbSphere(
                    state = sphereState,
                    incomingLevel = incoming,
                    outgoingLevel = outgoing,
                    intensity = settings.orbIntensity,
                    afterDarkActive = settings.afterDarkEnabled && settings.ageVerified,
                    size = 166.dp,
                    onClick = {
                        val hasMic = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasMic) viewModel.toggleLiveVoiceSession()
                        else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier.testTag("overlay_nova_orb")
                )

                Spacer(modifier = Modifier.height(10.dp))

                NovaVoiceWaveform(
                    level = maxOf(incoming, outgoing),
                    isActive = isLiveActive && (sphereState == SphereState.LISTENING || sphereState == SphereState.SPEAKING),
                    modifier = Modifier.fillMaxWidth(0.86f)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = when {
                        isLiveActive && sphereState == SphereState.LISTENING -> "جاري الاستماع..."
                        else -> sphereState.labelAr
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = subtitle ?: "تحدث بحرية — NOVA تسمعك وترد فوراً بلهجتك المختارة",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.weight(1f))

                if (isScreenSharing) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accents.glassSurface,
                        border = BorderStroke(1.dp, accents.glassBorder),
                        modifier = Modifier
                            .clickable {
                                viewModel.attachCurrentScreenFrame()
                                onMinimize()
                            }
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ScreenShare,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تحليل الشاشة الحالية الآن", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Reference Panel 2 Bottom 3-Button Dock: كتابة | المايك الدائري المتوهج | إيقاف
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoiceDockSideTile(
                        icon = Icons.Filled.Keyboard,
                        label = "كتابة",
                        onClick = onMinimize,
                        modifier = Modifier.testTag("overlay_keyboard_btn")
                    )

                    // Glowing Center Mic Halo Button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        accents.orbPrimary.copy(alpha = 0.45f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .clickable {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) viewModel.toggleLiveVoiceSession()
                                else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                            .testTag("overlay_mic_toggle")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isLiveActive) {
                                        Brush.linearGradient(listOf(accents.buttonGradientStart, accents.buttonGradientEnd))
                                    } else {
                                        Brush.linearGradient(listOf(accents.glassSurface, accents.glassSurface))
                                    }
                                )
                                .border(
                                    width = 1.8.dp,
                                    color = if (isLiveActive) LavenderGlow else accents.glassBorder,
                                    shape = CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = if (isLiveActive) Icons.Filled.Mic else Icons.Filled.MicOff,
                                contentDescription = "تشغيل أو إيقاف الصوت المباشر",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    VoiceDockSideTile(
                        icon = Icons.Filled.Pause,
                        label = "إيقاف",
                        onClick = {
                            if (isLiveActive) viewModel.toggleLiveVoiceSession()
                            onMinimize()
                        },
                        modifier = Modifier.testTag("overlay_close_end")
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceDockSideTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalNovaAccents.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = accents.glassSurface,
        border = BorderStroke(1.dp, accents.glassBorder),
        modifier = modifier
            .width(88.dp)
            .height(64.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun HybridCallStatusStrip(
    hud: HybridCallHudState,
    isLiveActive: Boolean,
    isMicMuted: Boolean,
    modifier: Modifier = Modifier
) {
    val accents = LocalNovaAccents.current
    val dotColor = when {
        hud.connectionState == HybridConnectionState.LIMIT_REACHED ||
            hud.connectionState == HybridConnectionState.DISCONNECTED -> CoralError
        hud.isReconnecting || hud.connectionState == HybridConnectionState.PROBING_PRIMARY -> LavenderGlow
        hud.activeEngine == ActiveVoiceEngine.FALLBACK_PIPELINE -> AmberWarn
        isLiveActive -> EmeraldLive
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = accents.glassSurface.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
            modifier = Modifier.testTag("hybrid_call_status_strip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(dotColor, CircleShape)
                )
                Text(
                    text = if (isLiveActive) hud.activeEngine.labelAr else hud.connectionState.labelAr,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isLiveActive || hud.callDurationSec > 0L) {
                    Text(
                        text = "• ${HybridVoiceManager.formatCallDuration(hud.callDurationSec)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SignalBarsIndicator(quality = hud.signalQuality, activeColor = dotColor)
                Text(
                    text = if (isMicMuted) "مايك مكتوم" else "مايك نشط",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMicMuted) VelvetCrimson else EmeraldLive
                )
            }
        }

        if (hud.isReconnecting || hud.connectionState == HybridConnectionState.PROBING_PRIMARY) {
            Text(
                text = hud.statusTextAr,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (hud.isUsingSubstituteVoice && !hud.substituteVoiceNoticeAr.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AmberWarn.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.4f))
            ) {
                Text(
                    text = hud.substituteVoiceNoticeAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarn,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun SignalBarsIndicator(
    quality: SignalQuality,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val barsFilled = quality.bars
        for (i in 1..3) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((4 + i * 3).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (i <= barsFilled) activeColor
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                    )
            )
        }
    }
}

@Composable
fun FloatingLiveVoiceMiniPill(
    viewModel: NovaViewModel,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalNovaAccents.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sphereState by viewModel.effectiveSphereState.collectAsStateWithLifecycle()
    val isLiveActive by viewModel.isLiveSessionActive.collectAsStateWithLifecycle()
    val hybridHud by viewModel.hybridHudState.collectAsStateWithLifecycle()

    val badgeColor = when {
        hybridHud.isReconnecting -> LavenderGlow
        hybridHud.activeEngine == ActiveVoiceEngine.FALLBACK_PIPELINE -> AmberWarn
        else -> EmeraldLive
    }

    AnimatedVisibility(
        visible = isLiveActive,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = modifier
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(50),
            elevated = true,
            accentBorder = badgeColor.copy(alpha = 0.7f),
            modifier = Modifier
                .clickable(onClick = onExpand)
                .testTag("floating_voice_mini_pill")
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(badgeColor, CircleShape)
                )
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${hybridHud.activeEngine.labelAr} • ${HybridVoiceManager.formatCallDuration(hybridHud.callDurationSec)} • ${settings.voice.displayNameAr} • ${sphereState.labelAr}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                IconButton(
                    onClick = { viewModel.toggleLiveVoiceSession() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "إيقاف الجلسة الصوتية",
                        tint = VelvetCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
