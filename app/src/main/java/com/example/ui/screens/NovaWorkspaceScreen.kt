package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ai.NovaTextModelOption
import com.example.device_actions.AccessibilityBridge
import com.example.domain.ChatMessageDoc
import com.example.domain.Dialect
import com.example.domain.NovaVoice
import com.example.domain.PersonalityMode
import com.example.screen_analysis.ScreenCaptureHolder
import com.example.screen_analysis.ScreenShareService
import com.example.ui.NovaViewModel
import com.example.ui.components.AiModeSelectorBar
import com.example.ui.components.CosmicBackground
import com.example.ui.components.EditorialChatMessageItem
import com.example.ui.components.FloatingChatComposer
import com.example.ui.components.FloatingLiveVoiceMiniPill
import com.example.ui.components.FloatingVoiceOverlay
import com.example.ui.components.FollowUpSuggestionsRow
import com.example.ui.components.GeneratingMediaIndicatorCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NovaAccountSwitcherSheet
import com.example.ui.components.NovaBrandLogo
import com.example.ui.components.NovaDrawerContent
import com.example.ui.components.NovaGenerationProgressCard
import com.example.ui.components.NovaGradientButton
import com.example.ui.components.SearchSourcesRow
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.VelvetCrimson
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NovaWorkspaceScreen(
    viewModel: NovaViewModel,
    onNavigateToVoiceStudio: () -> Unit,
    onNavigateToPersonality: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToMemory: () -> Unit,
    onNavigateToImageStudio: () -> Unit = {},
    onNavigateToLogoStudio: () -> Unit = {},
    onNavigateToGallery: () -> Unit = {},
    onNavigateToWebsiteBuilder: () -> Unit = {},
    onNavigateToCodingWorkspace: () -> Unit = {},
    onNavigateToProjects: () -> Unit = {},
    onNavigateToSearchResearch: () -> Unit = {},
    onNavigateToDocumentStudio: () -> Unit = {},
    onNavigateToFileAnalyzer: () -> Unit = {},
    onNavigateToUsageDashboard: () -> Unit = {},
    onNavigateToVerificationLab: () -> Unit = {},
    onNavigateToSettings: () -> Unit,
    onNavigateToAfterDark: () -> Unit,
    onNavigateToDiagnostics: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToAdminDashboard: () -> Unit = {},
    onNavigateToSupport: () -> Unit = {},
    onSwitchToGuestMode: () -> Unit = {},
    onSignedOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val novaColors = LocalNovaColors.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val pendingImages by viewModel.pendingImages.collectAsStateWithLifecycle()
    val pendingLabel by viewModel.pendingAttachmentLabel.collectAsStateWithLifecycle()
    val searchSources by viewModel.searchSources.collectAsStateWithLifecycle()
    val proactivePrompt by viewModel.proactivePrompt.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isLiveActive by viewModel.isLiveSessionActive.collectAsStateWithLifecycle()
    val isVoiceOverlayOpen by viewModel.isVoiceOverlayOpen.collectAsStateWithLifecycle()
    val speakingMessageId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
    val isGeneratingMedia by viewModel.isGeneratingMedia.collectAsStateWithLifecycle()
    val generationProgress by viewModel.generationProgress.collectAsStateWithLifecycle()
    val aiMode by viewModel.aiMode.collectAsStateWithLifecycle()
    val followUpSuggestions by viewModel.followUpSuggestions.collectAsStateWithLifecycle()
    val isRecordingVoice by viewModel.isRecordingVoiceNote.collectAsStateWithLifecycle()
    val recordingDurationMs by viewModel.recordingDurationMs.collectAsStateWithLifecycle()
    val recordingAmplitude by viewModel.recordingAmplitude.collectAsStateWithLifecycle()
    val isTranscribingVoice by viewModel.isTranscribingVoiceNote.collectAsStateWithLifecycle()
    val isScreenSharing by ScreenCaptureHolder.isSharing.collectAsStateWithLifecycle()
    val isAccessibilityConnected by AccessibilityBridge.connected.collectAsStateWithLifecycle()
    val entitlement by viewModel.platformController.entitlement.collectAsStateWithLifecycle()

    var inputText by rememberSaveable { mutableStateOf("") }
    var showQuickControlSheet by remember { mutableStateOf(false) }
    var showPermissionsHubSheet by remember { mutableStateOf(false) }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val isEnglish = settings.dialect == Dialect.ENGLISH
    val primaryAccent = novaColors.purplePrimary
    val successAccent = novaColors.success

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.openVoiceOverlay()
            if (!isLiveActive) viewModel.toggleLiveVoiceSession()
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val quickDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.attachMediaFromUri(uri)
            if (inputText.isBlank()) {
                inputText = if (isEnglish) "Analyze and summarize this file: " else "حلّل ولخّص هذا الملف بالتفصيل: "
            }
        }
    }

    val screenShareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ScreenShareService.start(context, result.resultCode, result.data!!)
        }
    }

    val openLiveVoiceWithPerm: () -> Unit = {
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            viewModel.openVoiceOverlay()
            if (!isLiveActive) viewModel.toggleLiveVoiceSession()
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val toggleScreenShareAction: () -> Unit = {
        if (isScreenSharing) {
            viewModel.stopScreenShare()
        } else {
            val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            screenShareLauncher.launch(mpm.createScreenCaptureIntent())
        }
    }

    val isStreaming = streamingReply != null
    val hasActiveProgress = generationProgress != null || isGeneratingMedia
    LaunchedEffect(messages.size, isStreaming, hasActiveProgress) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val isHomeHub = messages.isEmpty() && streamingReply == null && generationProgress == null

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            NovaDrawerContent(
                settings = settings,
                activeConversationId = activeConvId,
                conversationsState = conversationsState,
                isCloudAuthenticated = viewModel.isCloudAuthenticated,
                userEmail = viewModel.userEmail,
                onNewChat = {
                    viewModel.startNewConversation()
                    scope.launch { drawerState.close() }
                },
                onSelectConversation = { id ->
                    viewModel.selectConversation(id)
                    scope.launch { drawerState.close() }
                },
                onDeleteConversation = { id -> viewModel.deleteConversation(id) },
                onRenameConversation = { id, newTitle -> viewModel.renameConversation(id, newTitle) },
                onOpenVoiceStudio = {
                    scope.launch { drawerState.close() }
                    onNavigateToVoiceStudio()
                },
                onOpenPersonality = {
                    scope.launch { drawerState.close() }
                    onNavigateToPersonality()
                },
                onOpenHistoryMemory = {
                    scope.launch { drawerState.close() }
                    onNavigateToMemory()
                },
                onOpenImageStudio = {
                    scope.launch { drawerState.close() }
                    onNavigateToImageStudio()
                },
                onOpenLogoStudio = {
                    scope.launch { drawerState.close() }
                    onNavigateToLogoStudio()
                },
                onOpenGallery = {
                    scope.launch { drawerState.close() }
                    onNavigateToGallery()
                },
                onOpenWebsiteBuilder = {
                    scope.launch { drawerState.close() }
                    onNavigateToWebsiteBuilder()
                },
                onOpenCodingWorkspace = {
                    scope.launch { drawerState.close() }
                    onNavigateToCodingWorkspace()
                },
                onOpenProjects = {
                    scope.launch { drawerState.close() }
                    onNavigateToProjects()
                },
                onOpenSearchResearch = {
                    scope.launch { drawerState.close() }
                    onNavigateToSearchResearch()
                },
                onOpenDocumentStudio = {
                    scope.launch { drawerState.close() }
                    onNavigateToDocumentStudio()
                },
                onOpenFileAnalyzer = {
                    scope.launch { drawerState.close() }
                    onNavigateToFileAnalyzer()
                },
                onOpenUsageDashboard = {
                    scope.launch { drawerState.close() }
                    onNavigateToUsageDashboard()
                },
                onOpenVerificationLab = {
                    scope.launch { drawerState.close() }
                    onNavigateToVerificationLab()
                },
                onOpenDiagnostics = {
                    scope.launch { drawerState.close() }
                    onNavigateToDiagnostics()
                },
                onOpenAfterDark = {
                    scope.launch { drawerState.close() }
                    onNavigateToAfterDark()
                },
                onOpenAbout = {
                    scope.launch { drawerState.close() }
                    onNavigateToAbout()
                },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    onNavigateToSettings()
                },
                onOpenAccountSwitcher = {
                    scope.launch { drawerState.close() }
                    showAccountSwitcher = true
                },
                isAdmin = entitlement.isAdmin,
                planBadge = if (entitlement.isAdmin) "مسؤول" else entitlement.effectivePlan.shortBadgeAr,
                onOpenAdminDashboard = {
                    scope.launch { drawerState.close() }
                    onNavigateToAdminDashboard()
                },
                onOpenSupport = {
                    scope.launch { drawerState.close() }
                    onNavigateToSupport()
                }
            )
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CosmicBackground(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Clean Chat-First Top Bar matching official NOVA palette
                    Surface(
                        color = novaColors.backgroundSecondary,
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.statusBarsPadding()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("workspace_drawer_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Menu,
                                            contentDescription = if (isEnglish) "Menu" else "القائمة الجانبية",
                                            tint = novaColors.textPrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = novaColors.elevatedSurface,
                                        border = BorderStroke(1.dp, novaColors.borderPrimary),
                                        onClick = { showQuickControlSheet = true },
                                        modifier = Modifier.testTag("nova_quick_selector_pill")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            NovaBrandLogo(size = 22.dp, animated = false)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "NOVA",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = novaColors.textPrimary
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = settings.selectedTextModel.labelAr.substringBefore(" "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = novaColors.purplePrimary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    IconButton(
                                        onClick = openLiveVoiceWithPerm,
                                        modifier = Modifier.testTag("live_status_pill")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.GraphicEq,
                                            contentDescription = if (isEnglish) "Live Voice" else "المحادثة الصوتية المباشرة",
                                            tint = if (isLiveActive || isScreenSharing) successAccent else primaryAccent
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            if (speakingMessageId != null) {
                                                viewModel.stopSpeaking()
                                            } else {
                                                viewModel.updateSettings { it.copy(autoVoiceReply = !it.autoVoiceReply) }
                                            }
                                        },
                                        modifier = Modifier.testTag("workspace_auto_voice_button")
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                speakingMessageId != null -> Icons.Filled.StopCircle
                                                settings.autoVoiceReply -> Icons.AutoMirrored.Filled.VolumeUp
                                                else -> Icons.AutoMirrored.Filled.VolumeOff
                                            },
                                            contentDescription = if (speakingMessageId != null) "إيقاف صوت NOVA" else "الرد الصوتي التلقائي",
                                            tint = if (speakingMessageId != null || settings.autoVoiceReply) {
                                                primaryAccent
                                            } else {
                                                novaColors.textTertiary
                                            }
                                        )
                                    }

                                    IconButton(
                                        onClick = { viewModel.startNewConversation() },
                                        modifier = Modifier.testTag("chat_new_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AddComment,
                                            contentDescription = if (isEnglish) "New chat" else "محادثة جديدة",
                                            tint = novaColors.textPrimary
                                        )
                                    }

                                    if (settings.afterDarkEnabled && settings.ageVerified) {
                                        IconButton(
                                            onClick = onNavigateToAfterDark,
                                            modifier = Modifier.testTag("home_after_dark_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.NightlightRound,
                                                contentDescription = "الوضع الليلي الخاص (+18)",
                                                tint = VelvetCrimson
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = novaColors.borderSecondary, thickness = 1.dp)
                        }
                    }

                    if (!isVoiceOverlayOpen) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            FloatingLiveVoiceMiniPill(
                                viewModel = viewModel,
                                onExpand = { viewModel.openVoiceOverlay() }
                            )
                        }
                    }

                    if (statusBanner != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = novaColors.elevatedSurface,
                            border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = statusBanner.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = novaColors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.dismissStatusBanner() }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "إغلاق",
                                        tint = novaColors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (isHomeHub) {
                        // Calm Chat-First Welcome Center (Disappears cleanly upon first message)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            NovaBrandLogo(size = 64.dp, animated = false)

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = if (isEnglish) "Welcome to NOVA" else "مرحبًا بك في NOVA",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = novaColors.textPrimary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = if (isEnglish) "How can I help you today?" else "كيف يمكنني مساعدتك اليوم؟",
                                style = MaterialTheme.typography.bodyLarge,
                                color = novaColors.textSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(26.dp))

                            // Maximum 4 calm, balanced starter suggestion chips
                            FlowRow(
                                modifier = Modifier.widthIn(max = 520.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                maxItemsInEachRow = 2
                            ) {
                                StarterSuggestionChip(
                                    icon = Icons.Filled.School,
                                    label = if (isEnglish) "Explain a topic" else "اشرح لي موضوعًا",
                                    onClick = {
                                        inputText = if (isEnglish) "Explain clearly: " else "اشرح لي موضوعًا بشكل مبسط ومنظم: "
                                    },
                                    modifier = Modifier.testTag("home_chip_explain")
                                )
                                StarterSuggestionChip(
                                    icon = Icons.Filled.Edit,
                                    label = if (isEnglish) "Help me write" else "ساعدني في كتابة شيء",
                                    onClick = {
                                        inputText = if (isEnglish) "Help me write: " else "ساعدني في كتابة وصياغة: "
                                    },
                                    modifier = Modifier.testTag("home_chip_write")
                                )
                                StarterSuggestionChip(
                                    icon = Icons.Filled.Description,
                                    label = if (isEnglish) "Analyze a file" else "حلل ملفًا",
                                    onClick = {
                                        quickDocLauncher.launch(
                                            arrayOf(
                                                "application/pdf",
                                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                "text/*",
                                                "*/*"
                                            )
                                        )
                                    },
                                    modifier = Modifier.testTag("home_chip_analyze_file")
                                )
                                StarterSuggestionChip(
                                    icon = Icons.Filled.Brush,
                                    label = if (isEnglish) "Create an image" else "أنشئ صورة",
                                    onClick = {
                                        inputText = if (isEnglish) "Create a detailed image of: " else "أنشئ صورة احترافية تصف: "
                                    },
                                    modifier = Modifier.testTag("home_chip_image_ai")
                                )
                            }

                            AnimatedVisibility(
                                visible = proactivePrompt != null,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                proactivePrompt?.let { prompt ->
                                    Spacer(modifier = Modifier.height(16.dp))
                                    GlassCard(
                                        accentBorder = primaryAccent.copy(alpha = 0.55f),
                                        modifier = Modifier.widthIn(max = 520.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.AutoAwesome,
                                                contentDescription = null,
                                                tint = primaryAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "اقتراح من NOVA",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = primaryAccent,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(prompt, style = MaterialTheme.typography.bodyMedium)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { viewModel.acceptProactiveTopic() }) { Text("نبدأ") }
                                            TextButton(onClick = { viewModel.dismissProactiveTopic() }) { Text("إغلاق") }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Active ChatGPT / Gemini Full-Page Stream
                        val lastModelIdx = remember(messages) {
                            messages.indexOfLast { it.role == "model" }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .widthIn(max = 880.dp)
                                .align(Alignment.CenterHorizontally),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(
                                items = messages,
                                key = { idx, item -> item.id.ifBlank { "msg_${idx}_${item.text.hashCode()}" } }
                            ) { idx, msg ->
                                EditorialChatMessageItem(
                                    msg = msg,
                                    voiceDisplayName = settings.voice.displayNameAr,
                                    isLastModelMessage = idx == lastModelIdx && streamingReply == null,
                                    isSpeakingThis = speakingMessageId == msg.id,
                                    onSpeak = { viewModel.speakMessage(msg.id, msg.text) },
                                    onRegenerate = { viewModel.regenerateLastReply() },
                                    onEditPrompt = { edited -> inputText = edited },
                                    onEditAndRegenerate = { updated -> viewModel.editUserMessageAndRegenerate(msg.id, updated) },
                                    onExportMessage = { kind ->
                                        val titleHint = msg.text.lines().firstOrNull().orEmpty()
                                            .replace("#", "").trim().take(40).ifBlank { "مستند NOVA" }
                                        viewModel.exportTextAsFile(titleHint, msg.text, kind)
                                    },
                                    onExportTable = { table, kind ->
                                        viewModel.exportTableAsFile("جدول NOVA", table, kind)
                                    },
                                    onOpenArtifact = { viewModel.openArtifact(it) },
                                    onShareArtifact = { viewModel.shareArtifact(it) },
                                    onSaveArtifact = { viewModel.saveArtifactToDevice(it) },
                                    onEditImageArtifact = { viewModel.prepareImageEditFromArtifact(it) }
                                )
                            }

                            if (!streamingReply.isNullOrBlank()) {
                                item(key = "streaming_reply_item") {
                                    EditorialChatMessageItem(
                                        msg = ChatMessageDoc(
                                            id = "streaming",
                                            role = "model",
                                            text = streamingReply!!,
                                            modality = "TEXT"
                                        ),
                                        voiceDisplayName = settings.voice.displayNameAr,
                                        isLastModelMessage = false,
                                        isSpeakingThis = false,
                                        onSpeak = {},
                                        onRegenerate = {}
                                    )
                                }
                            }

                            val activeProgress = generationProgress
                            if (activeProgress != null) {
                                item(key = "active_generation_progress") {
                                    NovaGenerationProgressCard(state = activeProgress)
                                }
                            } else if (isGeneratingMedia) {
                                item(key = "active_media_fallback") {
                                    GeneratingMediaIndicatorCard()
                                }
                            }

                            if (searchSources.isNotEmpty()) {
                                item { SearchSourcesRow(searchSources) }
                            }

                            if (followUpSuggestions.isNotEmpty() && streamingReply == null) {
                                item {
                                    FollowUpSuggestionsRow(
                                        suggestions = followUpSuggestions,
                                        onSelectSuggestion = { viewModel.sendChatMessage(it) }
                                    )
                                }
                            }
                        }
                    }

                    // Bottom AI Mode Selector + Unified Floating Composer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
                        AiModeSelectorBar(
                            selectedMode = aiMode,
                            onSelectMode = { viewModel.selectAiMode(it) }
                        )

                        FloatingChatComposer(
                            inputText = inputText,
                            onInputChange = { inputText = it },
                            pendingImages = pendingImages,
                            pendingAttachmentLabel = pendingLabel,
                            isLiveActive = isLiveActive,
                            isScreenSharing = isScreenSharing,
                            onClearAttachments = { viewModel.clearPendingAttachments() },
                            onSend = {
                                val toSend = inputText
                                if (viewModel.sendChatMessage(toSend)) {
                                    inputText = ""
                                }
                            },
                            onOpenVoiceMode = openLiveVoiceWithPerm,
                            onAttachMediaUri = { viewModel.attachMediaFromUri(it) },
                            onAttachScreenFrame = { viewModel.attachCurrentScreenFrame() },
                            onStopScreenShare = { viewModel.stopScreenShare() },
                            onQuickPromptTemplate = { template -> inputText = template },
                            isRecordingVoice = isRecordingVoice,
                            recordingDurationMs = recordingDurationMs,
                            recordingAmplitude = recordingAmplitude,
                            isTranscribingVoice = isTranscribingVoice,
                            onStartVoiceRecording = { viewModel.startVoiceRecording() },
                            onCancelVoiceRecording = { viewModel.cancelVoiceRecording() },
                            onTranscribeVoiceRecording = {
                                viewModel.finishVoiceRecordingAndTranscribe { transcribed ->
                                    inputText = if (inputText.isBlank()) transcribed else "$inputText $transcribed"
                                }
                            },
                            onSendVoiceNoteRecording = {
                                val caption = inputText
                                inputText = ""
                                viewModel.finishVoiceRecordingAndSendVoiceNote(caption)
                            },
                            isGenerating = streamingReply != null,
                            onStopGeneration = { viewModel.stopActiveGeneration() },
                            applyBottomInsets = false
                        )
                    }
                }
            }

            FloatingVoiceOverlay(
                visible = isVoiceOverlayOpen,
                viewModel = viewModel,
                onMinimize = { viewModel.closeVoiceOverlay() },
                onOpenVoiceStudio = {
                    viewModel.closeVoiceOverlay()
                    onNavigateToVoiceStudio()
                }
            )
        }
    }

    if (showQuickControlSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickControlSheet = false },
            containerColor = novaColors.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("تحكم سريع بالذكاء والصوت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                Text("نموذج الذكاء النصي", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NovaTextModelOption.entries.forEach { opt ->
                        FilterChip(
                            selected = settings.selectedTextModel == opt,
                            onClick = { viewModel.updateSettings { it.copy(selectedTextModel = opt) } },
                            label = { Text(opt.labelAr) }
                        )
                    }
                }
                if (settings.selectedTextModel.requiresBlazeWarning) {
                    Text(
                        text = "تنبيه: نموذج Argon قد يتطلب تفعيل خطة Blaze في مشروع Firebase.",
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.error
                    )
                }

                Text("الصوت المختار", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(NovaVoice.SULAFAT, NovaVoice.ACHERNAR, NovaVoice.VINDEMIATRIX, NovaVoice.AOEDE).forEach { v ->
                        FilterChip(
                            selected = settings.voice == v,
                            onClick = { viewModel.updateSettings { it.copy(voice = v) } },
                            label = { Text(v.displayNameAr) }
                        )
                    }
                }

                Text("الأسلوب والشخصية", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PersonalityMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.personality == mode,
                            onClick = { viewModel.updateSettings { it.copy(personality = mode) } },
                            label = { Text(mode.labelAr) }
                        )
                    }
                }

                Text("اللغة واللهجة", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Dialect.entries.forEach { d ->
                        FilterChip(
                            selected = settings.dialect == d,
                            onClick = { viewModel.updateSettings { it.copy(dialect = d) } },
                            label = { Text(d.labelAr) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("الرد الصوتي التلقائي", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text("تقرأ NOVA الردود صوتياً مباشرة بعد الظهور", style = MaterialTheme.typography.bodySmall, color = novaColors.textSecondary)
                    }
                    Switch(
                        checked = settings.autoVoiceReply,
                        onCheckedChange = { enabled ->
                            viewModel.updateSettings { it.copy(autoVoiceReply = enabled) }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            showQuickControlSheet = false
                            showPermissionsHubSheet = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("الصلاحيات")
                    }
                    OutlinedButton(
                        onClick = {
                            showQuickControlSheet = false
                            onNavigateToSettings()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("الإعدادات")
                    }
                }

                OutlinedButton(
                    onClick = {
                        showQuickControlSheet = false
                        showAccountSwitcher = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("quick_control_account_switcher_button")
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (viewModel.isCloudAuthenticated) {
                            "الحسابات والمزامنة (${viewModel.userEmail ?: settings.displayName})"
                        } else {
                            "تبديل الحساب / تسجيل الدخول السحابي"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                NovaGradientButton(
                    text = "استوديو الصوت والعينات",
                    onClick = {
                        showQuickControlSheet = false
                        onNavigateToVoiceStudio()
                    },
                    leadingContent = {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showPermissionsHubSheet) {
        val hasNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        ModalBottomSheet(
            onDismissRequest = { showPermissionsHubSheet = false },
            containerColor = novaColors.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("مركز الصلاحيات والتحكم", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "يعمل النظام أثناء فتح التطبيق فقط، وتبقى الشاشة نشطة فقط أثناء جلسة الصوت المباشر أو مشاركة الشاشة حفاظاً على البطارية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = novaColors.textSecondary
                )

                PermissionHubRow(
                    title = "التنفيذ التلقائي لأوامر الهاتف",
                    subtitle = if (settings.autoExecuteDeviceActions) "مفعّل" else "يدوي مع تأكيد",
                    granted = settings.autoExecuteDeviceActions,
                    onClick = {
                        viewModel.updateSettings { it.copy(autoExecuteDeviceActions = !it.autoExecuteDeviceActions) }
                    }
                )

                PermissionHubRow(
                    title = "التحكم بشاشة الهاتف (Accessibility)",
                    subtitle = if (isAccessibilityConnected) "متصلة ✓" else "اضغط لفتح الإعدادات وتفعيل خدمة NOVA",
                    granted = isAccessibilityConnected,
                    onClick = { viewModel.openSystemAccessibilitySettings() }
                )

                PermissionHubRow(
                    title = "مشاركة الشاشة المباشرة",
                    subtitle = if (isScreenSharing) "مشاركة الشاشة نشطة الآن ✓" else "اضغط لبدء مشاركة الشاشة مع NOVA",
                    granted = isScreenSharing,
                    onClick = {
                        showPermissionsHubSheet = false
                        toggleScreenShareAction()
                    }
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionHubRow(
                        title = "الإشعارات والتذكيرات",
                        subtitle = if (hasNotif) "مفعّلة ✓" else "اضغط لمنح إذن الإشعارات",
                        granted = hasNotif,
                        onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingAction() },
            title = { Text(action.titleAr, fontWeight = FontWeight.Bold) },
            text = {
                Text("${action.descriptionAr}\n\nيمكنك منح الموافقة لمرة واحدة فقط لتنفيذ أوامر الهاتف بعدها بسلاسة.")
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { viewModel.confirmPendingAction(alwaysAllowInFuture = true) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("سماح دائماً وتنفيذ")
                    }
                    OutlinedButton(
                        onClick = { viewModel.confirmPendingAction(alwaysAllowInFuture = false) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("تنفيذ هذه المرة فقط")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingAction() }) { Text("إلغاء") }
            }
        )
    }

    if (showAccountSwitcher) {
        NovaAccountSwitcherSheet(
            viewModel = viewModel,
            onDismiss = { showAccountSwitcher = false },
            onSwitchToGuestMode = onSwitchToGuestMode,
            onSignedOut = onSignedOut
        )
    }
}

@Composable
private fun StarterSuggestionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val novaColors = LocalNovaColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = novaColors.elevatedSurface,
        border = BorderStroke(1.dp, novaColors.borderPrimary),
        shadowElevation = 0.dp,
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = novaColors.purplePrimary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = novaColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionHubRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val novaColors = LocalNovaColors.current
    val accent = if (granted) novaColors.success else novaColors.purplePrimary
    val shape = RoundedCornerShape(16.dp)
    LiquidGlassSurface(
        shape = shape,
        elevated = granted,
        accentBorder = accent.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(accent, CircleShape)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = novaColors.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = novaColors.textSecondary)
            }
        }
    }
}
