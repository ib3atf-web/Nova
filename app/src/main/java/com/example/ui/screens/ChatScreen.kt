package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.ChatMessageDoc
import com.example.screen_analysis.ScreenCaptureHolder
import com.example.ui.NovaViewModel
import com.example.ui.components.AiModeSelectorBar
import com.example.ui.components.CosmicBackground
import com.example.ui.components.EditorialChatMessageItem
import com.example.ui.components.FloatingChatComposer
import com.example.ui.components.FloatingVoiceOverlay
import com.example.ui.components.FollowUpSuggestionsRow
import com.example.ui.components.GeneratingMediaIndicatorCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NovaGenerationProgressCard
import com.example.ui.components.SearchSourcesRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: NovaViewModel,
    onNavigateToVoiceStudio: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val pendingImages by viewModel.pendingImages.collectAsStateWithLifecycle()
    val pendingLabel by viewModel.pendingAttachmentLabel.collectAsStateWithLifecycle()
    val searchSources by viewModel.searchSources.collectAsStateWithLifecycle()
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
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.openVoiceOverlay()
            if (!isLiveActive) viewModel.toggleLiveVoiceSession()
        }
    }

    val isStreaming = streamingReply != null
    val hasActiveProgress = generationProgress != null || isGeneratingMedia
    LaunchedEffect(messages.size, isStreaming, hasActiveProgress) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CosmicBackground(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    TopAppBar(
                        title = { Text("NOVA • ${settings.voice.displayNameAr}", fontWeight = FontWeight.Bold) },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        navigationIcon = {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back)
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    if (speakingMessageId != null) {
                                        viewModel.stopSpeaking()
                                    } else {
                                        viewModel.updateSettings { it.copy(autoVoiceReply = !it.autoVoiceReply) }
                                    }
                                },
                                modifier = Modifier.testTag("chat_auto_voice_button")
                            ) {
                                Icon(
                                    imageVector = when {
                                        speakingMessageId != null -> Icons.Filled.StopCircle
                                        settings.autoVoiceReply -> Icons.AutoMirrored.Filled.VolumeUp
                                        else -> Icons.AutoMirrored.Filled.VolumeOff
                                    },
                                    contentDescription = if (speakingMessageId != null) "إيقاف الصوت" else "الرد الصوتي التلقائي",
                                    tint = if (speakingMessageId != null || settings.autoVoiceReply) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            IconButton(
                                onClick = {
                                    val transcript = messages.joinToString("\n\n") { m ->
                                        "${if (m.role == "model") "NOVA" else "أنت"}: ${m.text}"
                                    }
                                    if (transcript.isNotBlank()) {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, transcript)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "مشاركة المحادثة"))
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "مشاركة المحادثة")
                            }
                            IconButton(
                                onClick = {
                                    renameDraft = messages.firstOrNull { it.role == "user" }?.text?.take(48).orEmpty()
                                    showRenameDialog = true
                                },
                                modifier = Modifier.testTag("chat_rename_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "تغيير اسم المحادثة")
                            }
                            IconButton(
                                onClick = { viewModel.startNewConversation() },
                                modifier = Modifier.testTag("chat_new_button")
                            ) {
                                Icon(Icons.Filled.AddComment, contentDescription = "محادثة جديدة")
                            }
                        }
                    )
                }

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
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (messages.isEmpty() && streamingReply == null && generationProgress == null) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("مرحبًا بك في NOVA. اسأل أي شيء بالصوت أو النص، أو أرفق صورة أو ملف PDF.")
                            }
                        }
                    }

                    itemsIndexed(
                        items = messages,
                        key = { idx, item -> item.id.ifBlank { "c_${idx}_${item.text.hashCode()}" } }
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
                        item(key = "chat_streaming_reply") {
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
                        item(key = "chat_generation_progress") {
                            NovaGenerationProgressCard(state = activeProgress)
                        }
                    } else if (isGeneratingMedia) {
                        item(key = "chat_media_fallback") { GeneratingMediaIndicatorCard() }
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
                        onOpenVoiceMode = {
                            val hasMic = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) {
                                viewModel.openVoiceOverlay()
                                if (!isLiveActive) viewModel.toggleLiveVoiceSession()
                            } else {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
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

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingAction() },
            title = { Text(action.titleAr) },
            text = { Text(action.descriptionAr) },
            confirmButton = { Button(onClick = { viewModel.confirmPendingAction() }) { Text("تأكيد") } },
            dismissButton = { TextButton(onClick = { viewModel.dismissPendingAction() }) { Text("إلغاء") } }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("تغيير اسم المحادثة", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("اسم المحادثة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = renameDraft.trim()
                        if (clean.isNotBlank()) {
                            viewModel.renameConversation(activeConvId, clean)
                            showRenameDialog = false
                        }
                    },
                    enabled = renameDraft.isNotBlank()
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("إلغاء") }
            }
        )
    }
}
