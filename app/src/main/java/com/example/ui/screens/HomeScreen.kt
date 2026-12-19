package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.PersonalityMode
import com.example.file_analysis.MediaFileProcessor
import com.example.personality.NovaPersonaEngine
import com.example.screen_analysis.ScreenCaptureHolder
import com.example.screen_analysis.ScreenShareService
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.NovaMiniLogo
import com.example.ui.components.NovaOrbSphere
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LocalNovaAccents
import com.example.ui.theme.VelvetCrimson

@Composable
fun HomeScreen(
    viewModel: NovaViewModel,
    onNavigateToChat: () -> Unit,
    onNavigateToVoiceStudio: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAfterDark: () -> Unit
) {
    val context = LocalContext.current
    val accents = LocalNovaAccents.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sphereState by viewModel.effectiveSphereState.collectAsStateWithLifecycle()
    val incomingLevel by viewModel.incomingAudioLevel.collectAsStateWithLifecycle()
    val outgoingLevel by viewModel.outgoingAudioLevel.collectAsStateWithLifecycle()
    val isLiveActive by viewModel.isLiveSessionActive.collectAsStateWithLifecycle()
    val liveSubtitle by viewModel.liveSubtitle.collectAsStateWithLifecycle()
    val proactivePrompt by viewModel.proactivePrompt.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isScreenSharing by ScreenCaptureHolder.isSharing.collectAsStateWithLifecycle()

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showMediaSheet by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleLiveVoiceSession()
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            viewModel.attachMediaFromUri(uri)
            onNavigateToChat()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = MediaFileProcessor.createTempCameraUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachMediaFromUri(uri)
            onNavigateToChat()
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.attachMediaFromUri(uri)
            onNavigateToChat()
        }
    }

    val screenShareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ScreenShareService.start(context, result.resultCode, result.data!!)
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val greeting = remember(settings) { NovaPersonaEngine.buildGreeting(settings) }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NovaMiniLogo(size = 34.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "NOVA",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${settings.voice.displayName} • ${settings.dialect.labelEn}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (settings.afterDarkEnabled && settings.ageVerified) {
                        IconButton(
                            onClick = onNavigateToAfterDark,
                            modifier = Modifier.testTag("home_after_dark_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NightlightRound,
                                contentDescription = "NOVA After Dark",
                                tint = VelvetCrimson
                            )
                        }
                    }
                    IconButton(
                        onClick = onNavigateToHistory,
                        modifier = Modifier.testTag("home_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = stringResource(R.string.cd_history)
                        )
                    }
                    IconButton(
                        onClick = onNavigateToSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.cd_settings)
                        )
                    }
                }
            }

            // Active Service / Status Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accents.glassSurface,
                    border = BorderStroke(1.dp, accents.glassBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = if (isLiveActive) EmeraldLive else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = sphereState.labelAr,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                AssistChip(
                    onClick = onNavigateToVoiceStudio,
                    label = { Text("استوديو الصوت") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.RecordVoiceOver,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(containerColor = accents.glassSurface),
                    modifier = Modifier.testTag("home_voice_studio_chip")
                )

                if (isScreenSharing) {
                    AssistChip(
                        onClick = { viewModel.stopScreenShare() },
                        label = { Text("مشاركة الشاشة نشطة • إيقاف") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.StopScreenShare,
                                contentDescription = null,
                                tint = VelvetCrimson,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("stop_screen_share_chip")
                    )
                }
            }

            // Personality Quick Switcher on Home
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                PersonalityMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.personality == mode,
                        onClick = { viewModel.updateSettings { it.copy(personality = mode) } },
                        label = { Text(mode.labelAr, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("mood_${mode.apiKey.lowercase()}")
                    )
                }
            }

            // Centerpiece Scrollable Content + Interactive Sphere
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                NovaOrbSphere(
                    state = sphereState,
                    incomingLevel = incomingLevel,
                    outgoingLevel = outgoingLevel,
                    intensity = settings.orbIntensity,
                    afterDarkActive = settings.afterDarkEnabled && settings.ageVerified,
                    size = 228.dp,
                    onClick = {
                        val hasMic = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasMic) {
                            viewModel.toggleLiveVoiceSession()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.testTag("nova_energy_orb")
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = liveSubtitle ?: greeting,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                if (statusBanner != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusBanner.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.dismissStatusBanner() }) {
                                Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = proactivePrompt != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    proactivePrompt?.let { prompt ->
                        Spacer(modifier = Modifier.height(12.dp))
                        GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "مبادرة من NOVA",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        viewModel.acceptProactiveTopic()
                                        onNavigateToChat()
                                    },
                                    modifier = Modifier.testTag("proactive_accept_button")
                                ) {
                                    Text("خلينا نحكي فيها")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.requestProactiveTopic() }
                                ) {
                                    Text("موضوع آخر")
                                }
                                TextButton(onClick = { viewModel.dismissProactiveTopic() }) {
                                    Text("لاحقاً")
                                }
                            }
                        }
                    }
                }
            }

            // One-Handed Bottom Dock
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeDockIconButton(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        label = "نص",
                        contentDesc = stringResource(R.string.cd_text_chat),
                        testTag = "dock_text_chat",
                        onClick = onNavigateToChat
                    )

                    HomeDockIconButton(
                        icon = Icons.Filled.CameraAlt,
                        label = "كاميرا",
                        contentDesc = stringResource(R.string.cd_camera),
                        testTag = "dock_camera",
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                val uri = MediaFileProcessor.createTempCameraUri(context)
                                pendingCameraUri = uri
                                takePictureLauncher.launch(uri)
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                    )

                    // Primary Voice Live Orb Button
                    FilledIconButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            val hasMic = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) {
                                viewModel.toggleLiveVoiceSession()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isLiveActive) VelvetCrimson else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("dock_voice_live")
                    ) {
                        Icon(
                            imageVector = if (isLiveActive) Icons.Filled.MicOff else Icons.Filled.Mic,
                            contentDescription = stringResource(R.string.cd_voice_chat),
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    HomeDockIconButton(
                        icon = if (isScreenSharing) Icons.Filled.StopScreenShare else Icons.Filled.ScreenShare,
                        label = if (isScreenSharing) "إيقاف" else "شاشة",
                        contentDesc = stringResource(R.string.cd_screen_share),
                        testTag = "dock_screen_share",
                        tint = if (isScreenSharing) VelvetCrimson else MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            if (isScreenSharing) {
                                viewModel.stopScreenShare()
                            } else {
                                val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                screenShareLauncher.launch(mpm.createScreenCaptureIntent())
                            }
                        }
                    )

                    HomeDockIconButton(
                        icon = Icons.Filled.FolderOpen,
                        label = "ملفات",
                        contentDesc = stringResource(R.string.cd_files),
                        testTag = "dock_files",
                        onClick = { showMediaSheet = true }
                    )
                }

                if (isScreenSharing) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            viewModel.attachCurrentScreenFrame()
                            onNavigateToChat()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("تحليل الشاشة الحالية مع NOVA")
                    }
                }
            }
        }
    }

    if (showMediaSheet) {
        AlertDialog(
            onDismissRequest = { showMediaSheet = false },
            title = { Text("اختيار وسائط أو مستندات") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showMediaSheet = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                        Text("اختيار صورة (Photo Picker)")
                    }
                    OutlinedButton(
                        onClick = {
                            showMediaSheet = false
                            documentPickerLauncher.launch(arrayOf("application/pdf", "text/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                        Text("اختيار ملف PDF أو نصي")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMediaSheet = false }) { Text("إلغاء") }
            }
        )
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingAction() },
            title = { Text(action.titleAr) },
            text = { Text(action.descriptionAr) },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmPendingAction() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("موافقة وتنفيذ")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingAction() }) {
                    Text("رفض")
                }
            }
        )
    }
}

@Composable
private fun HomeDockIconButton(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    testTag: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = tint
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
