package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.adult_mode.AfterDarkManager
import com.example.adult_mode.OpenRouterAdultEngine
import com.example.ai.BrandIdentityGuide
import com.example.ai.ConversationContextManager
import com.example.ai.GeminiImageEngine
import com.example.ai.GeminiTextEngine
import com.example.ai.GroundedResearchOutcome
import com.example.ai.LogoLayoutType
import com.example.ai.NovaAspectRatio
import com.example.ai.NovaImageModelOption
import com.example.ai.NovaImageResolution
import com.example.ai.NovaImageStylePreset
import com.example.ai.NovaTaskType
import com.example.ai.StreamChunkEvent
import com.example.core.NovaPreferences
import com.example.data.local.LocalConversationEntity
import com.example.data.local.LocalMessageEntity
import com.example.data.local.LocalReminderEntity
import com.example.data.local.NovaDao
import com.example.data.remote.AdminSupportRepository
import com.example.data.remote.FirestoreRepository
import com.example.device_actions.AccessibilityBridge
import com.example.device_actions.DeviceToolsExecutor
import com.example.domain.ActiveVoiceEngine
import com.example.domain.AfterDarkLevel
import com.example.domain.AfterDarkPersona
import com.example.domain.AfterDarkVocalStyle
import com.example.domain.ChatArtifact
import com.example.domain.ChatArtifactCodec
import com.example.domain.ChatArtifactKind
import com.example.domain.ChatMessageDoc
import com.example.domain.CloudSyncStatus
import com.example.domain.ConversationDoc
import com.example.domain.DiagnosticItem
import com.example.domain.DiagnosticStatus
import com.example.domain.Dialect
import com.example.domain.GenerationProgressState
import com.example.domain.GenerationTaskDetector
import com.example.domain.GenerationTaskKind
import com.example.domain.HybridCallHudState
import com.example.domain.HybridUsageLimits
import com.example.domain.HybridUsageSnapshot
import com.example.domain.MemoryCategory
import com.example.domain.MemoryDoc
import com.example.domain.NovaAiMode
import com.example.domain.NovaSettingsState
import com.example.domain.NovaVoice
import com.example.domain.PendingDeviceAction
import com.example.domain.PersonalityMode
import com.example.domain.ReminderDoc
import com.example.domain.RepeatRule
import com.example.domain.SavedAccountRecord
import com.example.domain.SearchSource
import com.example.domain.SphereState
import com.example.domain.UiState
import com.example.domain.VoicePerformanceMetrics
import com.example.file_analysis.DocumentExportEngine
import com.example.file_analysis.MarkdownBlock
import com.example.file_analysis.MediaFileProcessor
import com.example.file_analysis.ProcessedAttachment
import com.example.memory.MemoryRepository
import com.example.notifications.NotificationBridge
import com.example.notifications.ReminderScheduler
import com.example.personality.NovaPersonaEngine
import com.example.screen_analysis.ScreenCaptureHolder
import com.example.screen_analysis.ScreenShareService
import com.example.search.WebSearchService
import com.example.studio.CodingModificationResult
import com.example.studio.CodingStackOption
import com.example.studio.CodingWorkspaceEngine
import com.example.studio.ProjectsRepository
import com.example.studio.StudioGalleryItem
import com.example.studio.StudioGalleryRepository
import com.example.studio.StudioProject
import com.example.studio.WebsiteBuilderEngine
import com.example.studio.WebsiteGenerationResult
import com.example.studio.WebsiteTemplatePreset
import com.example.usage.NovaPlatformController
import com.example.usage.PlatformQuotaPolicy
import com.example.usage.PlatformUsageSnapshot
import com.example.usage.QuotaCheckResult
import com.example.usage.TokenCostEstimator
import com.example.usage.UsageManager
import com.example.voice.FallbackVoicePipelineEngine
import com.example.voice.GeminiLiveVoiceEngine
import com.example.voice.HybridVoiceManager
import com.example.voice.LiveTranscriptEvent
import com.example.voice.SpeechChunker
import com.example.voice.UnifiedVoiceContextManager
import com.example.voice.VoiceEngine
import com.example.voice.VoiceNoteRecorder
import com.google.firebase.Firebase
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "NovaViewModel"

class NovaViewModel(
    private val appContext: Context,
    private val dao: NovaDao,
    private val firestore: FirestoreRepository?,
    private val preferences: NovaPreferences,
    val userId: String,
    val isCloudAuthenticated: Boolean,
    val userEmail: String?
) : ViewModel() {

    private val memoryRepository = MemoryRepository(dao, firestore, userId, isCloudAuthenticated)
    private val textEngine = GeminiTextEngine(appContext)
    private val imageEngine = GeminiImageEngine()
    private val webSearchService = WebSearchService()
    private val voiceNoteRecorder = VoiceNoteRecorder()
    val galleryRepository = StudioGalleryRepository(appContext)
    val galleryItems: StateFlow<List<StudioGalleryItem>> = galleryRepository.items
    val projectsRepository = ProjectsRepository(appContext)
    val savedProjects: StateFlow<List<StudioProject>> = projectsRepository.projects
    private val websiteBuilderEngine = WebsiteBuilderEngine()
    private val codingWorkspaceEngine = CodingWorkspaceEngine()
    val voiceEngine: VoiceEngine = GeminiLiveVoiceEngine(appContext)
    private val voiceContextManager = UnifiedVoiceContextManager()
    private val fallbackVoiceEngine: VoiceEngine = FallbackVoicePipelineEngine(
        context = appContext,
        textEngine = textEngine,
        ttsDelegate = voiceEngine,
        contextManager = voiceContextManager
    )

    val settings: StateFlow<NovaSettingsState> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, NovaSettingsState())

    val savedAccounts: StateFlow<List<SavedAccountRecord>> = preferences.savedAccountsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _cloudSyncState = MutableStateFlow(CloudSyncStatus())
    val cloudSyncState: StateFlow<CloudSyncStatus> = _cloudSyncState.asStateFlow()

    val platformQuotaPolicy: StateFlow<PlatformQuotaPolicy> = preferences.platformQuotaPolicyFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlatformQuotaPolicy())

    val usageManager = UsageManager(
        policyProvider = { platformQuotaPolicy.value },
        onPersistDelta = { requestsDelta, inTokensDelta, outTokensDelta, imagesDelta, audioDelta, docsDelta, costDelta, modelUsed ->
            preferences.recordPlatformUsageDelta(
                requestsDelta = requestsDelta,
                inputTokensDelta = inTokensDelta,
                outputTokensDelta = outTokensDelta,
                imagesDelta = imagesDelta,
                audioDelta = audioDelta,
                docsDelta = docsDelta,
                costUsdDelta = costDelta,
                modelUsed = modelUsed
            )
        },
        isAdminProvider = {
            com.example.domain.NovaAdminConfig.isBootstrapAdminEmail(userEmail) ||
                platformController.entitlement.value.isAdmin
        }
    )

    val platformUsageSnapshot: StateFlow<PlatformUsageSnapshot> = usageManager.liveSnapshot

    val hybridUsageLimits: StateFlow<HybridUsageLimits> = preferences.hybridLimitsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, HybridUsageLimits())

    val hybridUsageSnapshot: StateFlow<HybridUsageSnapshot> = preferences.hybridUsageFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, HybridUsageSnapshot())

    val hybridVoiceManager = HybridVoiceManager(
        primaryEngine = voiceEngine,
        fallbackEngine = fallbackVoiceEngine,
        contextManager = voiceContextManager,
        limitsProvider = { hybridUsageLimits.value },
        usageProvider = { hybridUsageSnapshot.value },
        onRecordUsageDelta = { gSec, fSec, newSession, reconnectDelta, failoverDelta, recoveryDelta, gRtt, fRtt ->
            val limits = hybridUsageLimits.value
            val (gCost, fCost) = HybridVoiceManager.computeSessionCostUsd(gSec, fSec, limits)
            preferences.updateHybridUsage { cur ->
                cur.copy(
                    geminiLiveSecondsToday = cur.geminiLiveSecondsToday + gSec,
                    geminiLiveSecondsMonth = cur.geminiLiveSecondsMonth + gSec,
                    fallbackSecondsToday = cur.fallbackSecondsToday + fSec,
                    fallbackSecondsMonth = cur.fallbackSecondsMonth + fSec,
                    sessionsCountToday = cur.sessionsCountToday + if (newSession) 1 else 0,
                    sessionsCountMonth = cur.sessionsCountMonth + if (newSession) 1 else 0,
                    reconnectCountTotal = cur.reconnectCountTotal + reconnectDelta,
                    failoverCountTotal = cur.failoverCountTotal + failoverDelta,
                    recoveryToPrimaryCount = cur.recoveryToPrimaryCount + recoveryDelta,
                    geminiLiveEstCostUsdToday = cur.geminiLiveEstCostUsdToday + gCost,
                    fallbackEstCostUsdToday = cur.fallbackEstCostUsdToday + fCost,
                    geminiLiveEstCostUsdMonth = cur.geminiLiveEstCostUsdMonth + gCost,
                    fallbackEstCostUsdMonth = cur.fallbackEstCostUsdMonth + fCost,
                    geminiLastRttMs = gRtt ?: cur.geminiLastRttMs,
                    fallbackLastRttMs = fRtt ?: cur.fallbackLastRttMs
                )
            }
        },
        onRecordSessionSummary = { totalSec, totalCost ->
            preferences.updateHybridUsage { cur ->
                cur.copy(
                    lastSessionSeconds = totalSec,
                    lastSessionCostUsd = totalCost
                )
            }
        },
        preferStablePipeline = { OpenRouterAdultEngine.hasKey(appContext) },
        scope = viewModelScope
    )

    // Always start on a fresh empty conversation so the Home Screen appears first on every app open
    private val _activeConversationId = MutableStateFlow(newConversationId())
    val activeConversationId: StateFlow<String> = _activeConversationId.asStateFlow()

    // Detaches cloud snapshot listeners cleanly whenever the app enters background
    private val _isAppInForeground = MutableStateFlow(true)

    private val adminSupportRepository: AdminSupportRepository? =
        if (isCloudAuthenticated) AdminSupportRepository(appContext) else null

    val platformController = NovaPlatformController(
        firestore = firestore,
        adminRepo = adminSupportRepository,
        dao = dao,
        userId = userId,
        userEmail = userEmail,
        isCloudAuthenticated = isCloudAuthenticated,
        isForegroundFlow = _isAppInForeground.asStateFlow(),
        scope = viewModelScope,
        onStatusBanner = { msg -> _statusBanner.value = msg }
    )

    private fun newConversationId(): String =
        "conv_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    @Suppress("OPT_IN_USAGE")
    val conversationsState: StateFlow<UiState<List<ConversationDoc>>> = _isAppInForeground
        .flatMapLatest { fg ->
            if (!fg) {
                emptyFlow()
            } else if (isCloudAuthenticated && firestore != null) {
                firestore.observeConversations(userId)
                    .map<List<ConversationDoc>, UiState<List<ConversationDoc>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        val root = fsErr ?: error
                        Log.w(TAG, "observeConversations failed", root)
                        emit(UiState.Error(root.message ?: "تعذّر تحميل المحادثات السحابية"))
                    }
            } else {
                dao.observeConversations(userId)
                    .map<List<com.example.data.local.LocalConversationEntity>, UiState<List<ConversationDoc>>> { list ->
                        UiState.Success(
                            list.map {
                                ConversationDoc(
                                    id = it.id,
                                    userId = it.userId,
                                    title = it.title,
                                    dialect = it.dialect,
                                    lastMessagePreview = it.lastMessagePreview,
                                    messageCount = it.messageCount,
                                    archived = it.archived
                                )
                            }
                        )
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @Suppress("OPT_IN_USAGE")
    val messages: StateFlow<List<ChatMessageDoc>> = combine(_activeConversationId, _isAppInForeground) { convId, fg ->
        convId to fg
    }
        .flatMapLatest { (convId, fg) ->
            if (!fg) {
                return@flatMapLatest emptyFlow()
            }
            val flowForConv = if (isCloudAuthenticated && firestore != null) {
                firestore.observeMessages(userId, convId)
                    .map { list -> list.filter { it.conversationId.isBlank() || it.conversationId == convId } }
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            } else {
                dao.observeMessages(userId, convId).map { list ->
                    list.map {
                        ChatMessageDoc(
                            id = it.id,
                            userId = it.userId,
                            conversationId = it.conversationId,
                            role = it.role,
                            text = it.text,
                            modality = it.modality,
                            attachmentSummary = it.attachmentSummary,
                            sensitive = it.sensitive,
                            artifacts = ChatArtifactCodec.decode(it.artifactsJson)
                        )
                    }
                }
            }
            // Emit emptyList immediately on conversation switch so old topic messages never leak or display
            flowForConv.onStart { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @Suppress("OPT_IN_USAGE")
    val memories: StateFlow<List<MemoryDoc>> = _isAppInForeground
        .flatMapLatest { fg ->
            if (!fg) {
                emptyFlow()
            } else {
                memoryRepository.observeMemories()
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @Suppress("OPT_IN_USAGE")
    val reminders: StateFlow<List<ReminderDoc>> = _isAppInForeground
        .flatMapLatest { fg ->
            if (!fg) {
                emptyFlow()
            } else if (isCloudAuthenticated && firestore != null) {
                firestore.observeReminders(userId)
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            } else {
                dao.observeReminders(userId).map { list ->
                    list.map {
                        ReminderDoc(
                            id = it.id,
                            userId = it.userId,
                            title = it.title,
                            notes = it.notes,
                            dueAtMillis = it.dueAtMillis,
                            repeatRule = it.repeatRule,
                            completed = it.completed,
                            calendarSynced = it.calendarSynced
                        )
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val hybridHudState: StateFlow<HybridCallHudState> = hybridVoiceManager.hudState
    val sphereState: StateFlow<SphereState> = hybridVoiceManager.sphereState
    val incomingAudioLevel: StateFlow<Float> = hybridVoiceManager.incomingAudioLevel
    val outgoingAudioLevel: StateFlow<Float> = hybridVoiceManager.outgoingAudioLevel
    val isLiveSessionActive: StateFlow<Boolean> = hybridVoiceManager.isSessionActive
    val isMicMuted: StateFlow<Boolean> = hybridVoiceManager.isMicMuted

    private val _textBusyState = MutableStateFlow<SphereState?>(null)
    val effectiveSphereState: StateFlow<SphereState> = MutableStateFlow(SphereState.READY).also { combined ->
        viewModelScope.launch {
            sphereState.collect { live ->
                combined.value = _textBusyState.value ?: live
            }
        }
        viewModelScope.launch {
            _textBusyState.collect { busy ->
                combined.value = busy ?: sphereState.value
            }
        }
    }.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _liveSubtitle = MutableStateFlow<String?>(null)
    val liveSubtitle: StateFlow<String?> = _liveSubtitle.asStateFlow()

    private val _proactivePrompt = MutableStateFlow<String?>(null)
    val proactivePrompt: StateFlow<String?> = _proactivePrompt.asStateFlow()

    private val _pendingAction = MutableStateFlow<PendingDeviceAction?>(null)
    val pendingAction: StateFlow<PendingDeviceAction?> = _pendingAction.asStateFlow()

    private val _searchSources = MutableStateFlow<List<SearchSource>>(emptyList())
    val searchSources: StateFlow<List<SearchSource>> = _searchSources.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingImages = MutableStateFlow<List<Bitmap>>(emptyList())
    val pendingImages: StateFlow<List<Bitmap>> = _pendingImages.asStateFlow()

    private val _pendingAttachmentLabel = MutableStateFlow<String?>(null)
    val pendingAttachmentLabel: StateFlow<String?> = _pendingAttachmentLabel.asStateFlow()

    private val _pendingDocumentText = MutableStateFlow<String?>(null)
    private val _pendingVideoAttachment = MutableStateFlow<Pair<ByteArray, String>?>(null)

    private val _diagnostics = MutableStateFlow<List<DiagnosticItem>>(emptyList())
    val diagnostics: StateFlow<List<DiagnosticItem>> = _diagnostics.asStateFlow()

    private val _voiceMetrics = MutableStateFlow(VoicePerformanceMetrics())
    val voiceMetrics: StateFlow<VoicePerformanceMetrics> = _voiceMetrics.asStateFlow()

    private val _testingVoiceId = MutableStateFlow<String?>(null)
    val testingVoiceId: StateFlow<String?> = _testingVoiceId.asStateFlow()

    private val _exportedJson = MutableStateFlow<String?>(null)
    val exportedJson: StateFlow<String?> = _exportedJson.asStateFlow()

    private val _isVoiceOverlayOpen = MutableStateFlow(false)
    val isVoiceOverlayOpen: StateFlow<Boolean> = _isVoiceOverlayOpen.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    private val _isGeneratingMedia = MutableStateFlow(false)
    val isGeneratingMedia: StateFlow<Boolean> = _isGeneratingMedia.asStateFlow()

    private val _generationProgress = MutableStateFlow<GenerationProgressState?>(null)
    val generationProgress: StateFlow<GenerationProgressState?> = _generationProgress.asStateFlow()

    private var progressTickerJob: Job? = null
    private var progressStartedElapsedMs: Long = 0L

    private fun startGenerationProgress(
        kind: GenerationTaskKind,
        promptHint: String = "",
        formatBadge: String = kind.badgeAr,
        titleAr: String = kind.labelAr
    ) {
        progressTickerJob?.cancel()
        progressStartedElapsedMs = SystemClock.elapsedRealtime()
        _generationProgress.value = GenerationProgressState(
            kind = kind,
            titleAr = titleAr,
            stageAr = kind.stagesAr.first(),
            progressPercent = 4,
            elapsedMs = 0L,
            promptHint = promptHint.trim().take(72),
            formatBadge = formatBadge
        )
        progressTickerJob = viewModelScope.launch {
            while (true) {
                delay(150L)
                val current = _generationProgress.value ?: break
                val elapsed = (SystemClock.elapsedRealtime() - progressStartedElapsedMs).coerceAtLeast(0L)
                val pct = GenerationTaskDetector.computeProgressPercent(
                    elapsedMs = elapsed,
                    estimatedDurationMs = current.kind.estimatedDurationMs
                )
                val stage = GenerationTaskDetector.pickStageLabel(current.kind, pct)
                _generationProgress.value = current.copy(
                    elapsedMs = elapsed,
                    progressPercent = maxOf(current.progressPercent, pct),
                    stageAr = stage
                )
            }
        }
    }

    private fun stopGenerationProgress() {
        progressTickerJob?.cancel()
        progressTickerJob = null
        _generationProgress.value = null
    }

    private val _aiMode = MutableStateFlow(NovaAiMode.AUTO)
    val aiMode: StateFlow<NovaAiMode> = _aiMode.asStateFlow()

    private val _followUpSuggestions = MutableStateFlow<List<String>>(emptyList())
    val followUpSuggestions: StateFlow<List<String>> = _followUpSuggestions.asStateFlow()

    val isRecordingVoiceNote: StateFlow<Boolean> = voiceNoteRecorder.isRecording
    val recordingDurationMs: StateFlow<Long> = voiceNoteRecorder.elapsedMs
    val recordingAmplitude: StateFlow<Float> = voiceNoteRecorder.amplitudeNorm

    private val _isTranscribingVoiceNote = MutableStateFlow(false)
    val isTranscribingVoiceNote: StateFlow<Boolean> = _isTranscribingVoiceNote.asStateFlow()

    private val activeTurnArtifacts = java.util.Collections.synchronizedList(mutableListOf<ChatArtifact>())
    private var activeTurnInputImages: List<Bitmap> = emptyList()
    private var lastConversationBitmap: Bitmap? = null

    private val toolsExecutor = DeviceToolsExecutor(
        context = appContext,
        webSearchService = webSearchService,
        isAutoExecuteEnabled = { settings.value.autoExecuteDeviceActions },
        onSaveReminder = { title, delayMinutes, repeatRule ->
            val due = System.currentTimeMillis() + delayMinutes * 60_000L
            createReminder(title, null, due, repeatRule)
        },
        onSaveMemory = { categoryRaw, content ->
            val current = settings.value
            val cat = MemoryCategory.fromKey(categoryRaw)
            memoryRepository.saveMemory(
                category = cat,
                content = content,
                source = "USER_REQUEST",
                memoryEnabled = current.memoryEnabled,
                afterDarkActive = current.afterDarkEnabled
            )
        },
        onSearchResults = { list ->
            _searchSources.value = list
        },
        onRequestScreenFrameAnalysis = {
            ScreenCaptureHolder.captureLatestJpeg(maxDimension = 840, quality = 75)?.let { jpg ->
                viewModelScope.launch(Dispatchers.IO) {
                    hybridVoiceManager.sendImageFrame(jpg)
                }
            }
        },
        onStatusNotice = { notice ->
            _statusBanner.value = notice
        },
        onCreateDocumentFile = { title, format, content ->
            withContext(Dispatchers.IO) {
                val kind = ChatArtifactKind.fromKey(format)
                val progressKind = if (kind == ChatArtifactKind.CSV || kind == ChatArtifactKind.XLSX) {
                    GenerationTaskKind.TABLE
                } else {
                    GenerationTaskKind.DOCUMENT
                }
                startGenerationProgress(
                    kind = progressKind,
                    promptHint = title,
                    formatBadge = kind.badgeLabel
                )
                try {
                    val res = DocumentExportEngine.exportDocument(appContext, title, content, kind)
                    if (res.isSuccess) {
                        val artifact = res.getOrThrow()
                        activeTurnArtifacts.add(artifact)
                        usageManager.recordDocumentExport()
                        _statusBanner.value = "تم إنشاء ملف ${artifact.kind.badgeLabel}: ${artifact.fileName}"
                    }
                    res
                } finally {
                    stopGenerationProgress()
                }
            }
        },
        onGenerateOrEditImage = { instruction, useAttachedImage ->
            withContext(Dispatchers.IO) {
                val entCheck = platformController.checkCanGenerateImage()
                if (entCheck is QuotaCheckResult.Blocked) {
                    _statusBanner.value = entCheck.reasonAr
                    return@withContext Result.failure(IllegalStateException(entCheck.reasonAr))
                }
                val imgCheck = usageManager.checkBeforeImageRequest()
                if (imgCheck is QuotaCheckResult.Blocked) {
                    _statusBanner.value = imgCheck.reasonAr
                    return@withContext Result.failure(IllegalStateException(imgCheck.reasonAr))
                }
                _isGeneratingMedia.value = true
                try {
                    val sourceBitmaps = if (useAttachedImage) {
                        activeTurnInputImages.ifEmpty {
                            listOfNotNull(resolveLatestConversationBitmap())
                        }
                    } else {
                        emptyList()
                    }
                    val isEdit = sourceBitmaps.isNotEmpty()
                    startGenerationProgress(
                        kind = if (isEdit) GenerationTaskKind.IMAGE_EDIT else GenerationTaskKind.IMAGE,
                        promptHint = instruction
                    )
                    _statusBanner.value = if (isEdit) {
                        "جارٍ تعديل الصورة بالذكاء الاصطناعي..."
                    } else {
                        "جارٍ تصميم الصورة بالذكاء الاصطناعي..."
                    }
                    val genRes = imageEngine.generateOrEditImage(
                        instruction = instruction,
                        inputImages = sourceBitmaps,
                        modelOverride = settings.value.selectedImageModel
                    )
                    if (genRes.isSuccess) {
                        val outcome = genRes.getOrThrow()
                        lastConversationBitmap = outcome.bitmap
                        usageManager.recordImageOperation(outcome.modelUsed, instruction)
                        platformController.recordQuestionConsumed(
                            estimatedTokens = TokenCostEstimator.estimateTokens(instruction).toLong() + 1200L,
                            isImage = true
                        )
                        galleryRepository.saveGeneratedImage(
                            bitmap = outcome.bitmap,
                            title = instruction.take(40),
                            prompt = instruction,
                            kind = "IMAGE",
                            modelUsed = outcome.modelUsed
                        )
                        val saved = DocumentExportEngine.saveImageArtifact(
                            context = appContext,
                            bitmap = outcome.bitmap,
                            titleHint = if (outcome.wasEdit) "NOVA_Edited" else "NOVA_Art"
                        )
                        if (saved.isSuccess) {
                            val art = saved.getOrThrow()
                            activeTurnArtifacts.add(art)
                            _statusBanner.value = if (outcome.wasEdit) "تم تعديل الصورة بنجاح." else "تم إنشاء الصورة بنجاح."
                        }
                        saved
                    } else {
                        val err = genRes.exceptionOrNull() ?: IllegalStateException("تعذّر معالجة الصورة.")
                        _statusBanner.value = TokenCostEstimator.classifyAiErrorAr(err)
                        Result.failure(err)
                    }
                } finally {
                    _isGeneratingMedia.value = false
                    stopGenerationProgress()
                }
            }
        },
        onQueueConfirmation = { action ->
            _pendingAction.value = action
        }
    )

    private var chatJob: Job? = null
    private var speechJob: Job? = null
    private var screenLiveStreamJob: Job? = null

    private val liveUserBuffer = StringBuilder()
    private val liveModelBuffer = StringBuilder()
    private var liveUserFlushJob: Job? = null
    private var liveModelFlushJob: Job? = null

    init {
        observeLiveEvents()
        observeHybridHudTelemetry()
        syncProfileFromCloud()
        observeScreenShareDuringLive()
        viewModelScope.launch {
            preferences.platformUsageFlow.collect { snapshot ->
                usageManager.syncFromStore(snapshot)
            }
        }
        viewModelScope.launch {
            val s = runCatching { preferences.settingsFlow.first() }.getOrDefault(settings.value)
            if (s.wakeWordEnabled) {
                preferences.updateSettings { it.copy(wakeWordEnabled = false) }
            }
        }
    }

    fun onAppForegrounded() {
        _isAppInForeground.value = true
    }

    fun onAppBackgrounded() {
        _isAppInForeground.value = false
        chatJob?.cancel()
        chatJob = null
        stopGenerationProgress()
        voiceNoteRecorder.cancelAndDelete()
        stopSpeaking()
        if (isLiveSessionActive.value) {
            flushLiveUserTurn()
            flushLiveModelTurn()
            _liveSubtitle.value = null
            viewModelScope.launch {
                hybridVoiceManager.stopSession()
            }
        }
        if (ScreenCaptureHolder.isSharing.value) {
            ScreenShareService.stop(appContext)
        }
    }

    private fun observeHybridHudTelemetry() {
        viewModelScope.launch {
            hybridHudState.collect { hud ->
                val engineLabel = when (hud.activeEngine) {
                    ActiveVoiceEngine.GEMINI_LIVE -> "Gemini Live (الأساسي)"
                    ActiveVoiceEngine.FALLBACK_PIPELINE -> "المسار الاحتياطي (STT -> LLM -> TTS)"
                    ActiveVoiceEngine.NONE -> "Gemini Live (جاهز)"
                }
                _voiceMetrics.value = _voiceMetrics.value.copy(activeEngineLabel = engineLabel)
            }
        }
    }

    @Suppress("OPT_IN_USAGE")
    private fun observeScreenShareDuringLive() {
        screenLiveStreamJob?.cancel()
        screenLiveStreamJob = viewModelScope.launch(Dispatchers.IO) {
            var lastSentTs = 0L
            combine(isLiveSessionActive, ScreenCaptureHolder.isSharing) { live, sharing ->
                live && sharing
            }
                .distinctUntilChanged()
                .collectLatest { bothActive ->
                    if (!bothActive) return@collectLatest
                    while (isActive) {
                        val ts = ScreenCaptureHolder.lastCaptureTimestamp.value
                        if (ts > lastSentTs) {
                            val jpg = ScreenCaptureHolder.captureLatestJpeg(maxDimension = 720, quality = 68)
                            if (jpg != null) {
                                lastSentTs = ts
                                hybridVoiceManager.sendImageFrame(jpg)
                            }
                        }
                        delay(3_200L)
                    }
                }
        }
    }

    @Suppress("OPT_IN_USAGE")
    private fun syncProfileFromCloud() {
        viewModelScope.launch {
            val fbUser = Firebase.auth.currentUser
            preferences.activateAccountScope(
                accountKey = userId,
                displayNameHint = fbUser?.displayName,
                email = userEmail,
                photoUrl = fbUser?.photoUrl?.toString(),
                isCloudAccount = isCloudAuthenticated
            )
            refreshPendingGuestCount()

            if (!isCloudAuthenticated || firestore == null) return@launch

            _isAppInForeground
                .flatMapLatest { fg ->
                    if (!fg) emptyFlow() else firestore.observeUserProfile(userId)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { doc ->
                    val now = System.currentTimeMillis()
                    if (doc != null) {
                        preferences.updateSettings { cur ->
                            cur.copy(
                                displayName = doc.displayName.ifBlank { cur.displayName },
                                dialect = Dialect.fromKey(doc.preferredDialect),
                                voice = NovaVoice.fromId(doc.selectedVoice),
                                personality = PersonalityMode.fromKey(doc.personalityMode),
                                proactiveEnabled = doc.proactiveEnabled,
                                proactiveFrequency = com.example.domain.ProactiveFrequency.fromKey(doc.proactiveFrequency),
                                afterDarkEnabled = doc.afterDarkEnabled,
                                afterDarkLevel = AfterDarkLevel.fromKey(doc.afterDarkLevel),
                                ageVerified = doc.ageVerified,
                                themePalette = com.example.domain.ThemePalette.fromKey(doc.themePalette),
                                speechRate = doc.speechRate.toFloat().coerceIn(0.6f, 1.5f),
                                memoryEnabled = doc.memoryEnabled
                            )
                        }
                        preferences.markAccountCloudSynced(userId, now)
                        _cloudSyncState.value = _cloudSyncState.value.copy(lastSyncedAtMillis = now)
                    } else {
                        val currentSettings = preferences.settingsFlow.first()
                        val name = fbUser?.displayName?.takeIf { it.isNotBlank() } ?: currentSettings.displayName
                        val res = firestore.upsertUserProfile(userId, name, userEmail, currentSettings)
                        if (res.isSuccess) {
                            preferences.markAccountCloudSynced(userId, now)
                            _cloudSyncState.value = _cloudSyncState.value.copy(lastSyncedAtMillis = now)
                        }
                    }
                }
        }
    }

    fun refreshPendingGuestCount() {
        if (!isCloudAuthenticated) {
            _cloudSyncState.value = _cloudSyncState.value.copy(pendingGuestItemsCount = 0)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val guestConvs = dao.getConversationsOnce("guest_local").size
            val guestMems = dao.getMemoriesOnce("guest_local").size
            val guestRems = dao.getRemindersOnce("guest_local").size
            _cloudSyncState.value = _cloudSyncState.value.copy(
                pendingGuestItemsCount = guestConvs + guestMems + guestRems
            )
        }
    }

    fun syncAccountNow() {
        if (!isCloudAuthenticated || firestore == null) {
            _statusBanner.value = "سجّل الدخول بحساب Google أولاً لحفظ ومزامنة بياناتك سحابياً."
            return
        }
        viewModelScope.launch {
            _cloudSyncState.value = _cloudSyncState.value.copy(
                isSyncing = true,
                statusMessageAr = "جارٍ حفظ ومزامنة بيانات الحساب في السحابة..."
            )
            try {
                var syncedCount = 0
                val currentSettings = settings.value
                val name = Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: currentSettings.displayName
                if (firestore.upsertUserProfile(userId, name, userEmail, currentSettings).isSuccess) {
                    syncedCount++
                }

                withContext(Dispatchers.IO) {
                    val convs = dao.getConversationsOnce(userId)
                    for (conv in convs) {
                        val msgs = dao.getMessagesOnce(userId, conv.id).filter { !it.sensitive }
                        if (msgs.isEmpty() && conv.messageCount > 0) continue
                        val convRes = firestore.createOrUpdateConversation(
                            conversationId = conv.id,
                            title = conv.title,
                            dialect = conv.dialect,
                            lastPreview = conv.lastMessagePreview,
                            messageCount = msgs.size.toLong()
                        )
                        if (convRes.isSuccess) syncedCount++
                        for (msg in msgs) {
                            val msgRes = firestore.addMessage(
                                conversationId = conv.id,
                                messageId = msg.id,
                                role = msg.role,
                                text = msg.text,
                                modality = msg.modality,
                                attachmentSummary = msg.attachmentSummary,
                                sensitive = false
                            )
                            if (msgRes.isSuccess) syncedCount++
                        }
                    }

                    val mems = dao.getMemoriesOnce(userId)
                    for (mem in mems) {
                        val memRes = firestore.saveMemory(
                            memoryId = mem.id,
                            category = MemoryCategory.fromKey(mem.category),
                            content = mem.content,
                            source = mem.source
                        )
                        if (memRes.isSuccess) syncedCount++
                    }

                    val rems = dao.getRemindersOnce(userId)
                    for (rem in rems) {
                        val remRes = firestore.saveReminder(
                            reminderId = rem.id,
                            title = rem.title,
                            notes = rem.notes,
                            dueAtMillis = rem.dueAtMillis,
                            repeatRule = RepeatRule.fromKey(rem.repeatRule),
                            completed = rem.completed,
                            calendarSynced = rem.calendarSynced
                        )
                        if (remRes.isSuccess) syncedCount++
                    }
                }

                val now = System.currentTimeMillis()
                preferences.markAccountCloudSynced(userId, now)
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSyncing = false,
                    lastSyncedAtMillis = now,
                    statusMessageAr = "تم حفظ ومزامنة حسابك سحابياً ($syncedCount عنصر)"
                )
                _statusBanner.value = "تم حفظ ومزامنة بيانات حسابك في السحابة بنجاح."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "syncAccountNow failed", e)
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSyncing = false,
                    statusMessageAr = "تعذّرت المزامنة السحابية: ${e.localizedMessage ?: "خطأ غير متوقع"}"
                )
                _statusBanner.value = "تعذّر حفظ النسخة السحابية حالياً. تأكد من الإنترنت."
            }
        }
    }

    fun migrateGuestDataToCloudAccount() {
        if (!isCloudAuthenticated || firestore == null) {
            _statusBanner.value = "سجّل الدخول بحساب Google أولاً لنقل بيانات الضيف."
            return
        }
        viewModelScope.launch {
            _cloudSyncState.value = _cloudSyncState.value.copy(
                isSyncing = true,
                statusMessageAr = "جارٍ نقل بيانات الضيف المحلية إلى حسابك السحابي..."
            )
            try {
                var movedCount = 0
                withContext(Dispatchers.IO) {
                    val guestConvs = dao.getConversationsOnce("guest_local")
                    for (conv in guestConvs) {
                        val safeMsgs = dao.getMessagesOnce("guest_local", conv.id).filter { !it.sensitive }
                        if (safeMsgs.isNotEmpty()) {
                            dao.upsertConversation(conv.copy(userId = userId, messageCount = safeMsgs.size.toLong()))
                            firestore.createOrUpdateConversation(
                                conversationId = conv.id,
                                title = conv.title,
                                dialect = conv.dialect,
                                lastPreview = conv.lastMessagePreview,
                                messageCount = safeMsgs.size.toLong()
                            )
                            for (msg in safeMsgs) {
                                dao.upsertMessage(msg.copy(userId = userId))
                                firestore.addMessage(
                                    conversationId = conv.id,
                                    messageId = msg.id,
                                    role = msg.role,
                                    text = msg.text,
                                    modality = msg.modality,
                                    attachmentSummary = msg.attachmentSummary,
                                    sensitive = false
                                )
                            }
                            movedCount++
                        }
                        dao.deleteMessagesForConversation("guest_local", conv.id)
                        dao.deleteConversation("guest_local", conv.id)
                    }

                    val guestMems = dao.getMemoriesOnce("guest_local")
                    for (mem in guestMems) {
                        dao.upsertMemory(mem.copy(userId = userId))
                        firestore.saveMemory(
                            memoryId = mem.id,
                            category = MemoryCategory.fromKey(mem.category),
                            content = mem.content,
                            source = mem.source
                        )
                        dao.deleteMemory("guest_local", mem.id)
                        movedCount++
                    }

                    val guestRems = dao.getRemindersOnce("guest_local")
                    for (rem in guestRems) {
                        dao.upsertReminder(rem.copy(userId = userId))
                        firestore.saveReminder(
                            reminderId = rem.id,
                            title = rem.title,
                            notes = rem.notes,
                            dueAtMillis = rem.dueAtMillis,
                            repeatRule = RepeatRule.fromKey(rem.repeatRule),
                            completed = rem.completed,
                            calendarSynced = rem.calendarSynced
                        )
                        dao.deleteReminder("guest_local", rem.id)
                        movedCount++
                    }
                }

                val now = System.currentTimeMillis()
                preferences.markAccountCloudSynced(userId, now)
                _cloudSyncState.value = CloudSyncStatus(
                    isSyncing = false,
                    lastSyncedAtMillis = now,
                    pendingGuestItemsCount = 0,
                    statusMessageAr = "تم نقل $movedCount عنصر وحفظها في حسابك السحابي"
                )
                _statusBanner.value = if (movedCount > 0) {
                    "تم نقل $movedCount عنصر من بيانات الضيف وحفظها في حسابك السحابي."
                } else {
                    "لا توجد بيانات ضيف محلية للنقل."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "migrateGuestDataToCloudAccount failed", e)
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSyncing = false,
                    statusMessageAr = "تعذّر نقل بيانات الضيف."
                )
                _statusBanner.value = "حدث خطأ أثناء نقل بيانات الضيف."
            }
        }
    }

    fun removeSavedAccountFromDevice(uid: String) {
        viewModelScope.launch {
            preferences.removeSavedAccount(uid)
            _statusBanner.value = "تمت إزالة اختصار الحساب من هذا الجهاز فقط (بياناته السحابية محفوظة)."
        }
    }

    private fun appendTranscriptChunk(buffer: StringBuilder, incoming: String) {
        if (incoming.isBlank()) return
        val current = buffer.toString()
        val trimmedIncoming = incoming.trim()
        val trimmedCurrent = current.trim()
        if (trimmedCurrent.isEmpty()) {
            buffer.append(incoming.trimStart())
            return
        }
        when {
            trimmedIncoming.length >= 4 && (trimmedIncoming == trimmedCurrent || trimmedCurrent.endsWith(trimmedIncoming)) -> return
            trimmedIncoming.startsWith(trimmedCurrent) -> {
                buffer.clear()
                buffer.append(trimmedIncoming)
            }
            else -> {
                buffer.append(incoming)
            }
        }
    }

    private fun flushLiveUserTurn() {
        liveUserFlushJob?.cancel()
        liveUserFlushJob = null
        val text = liveUserBuffer.toString().trim()
        liveUserBuffer.clear()
        if (text.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                persistMessage("user", text, "VOICE", null)
            }
        }
    }

    private fun flushLiveModelTurn() {
        liveModelFlushJob?.cancel()
        liveModelFlushJob = null
        val text = liveModelBuffer.toString().trim()
        liveModelBuffer.clear()
        if (_streamingReply.value != null && !isLiveSessionActive.value) {
            _streamingReply.value = null
        } else if (text.isNotBlank()) {
            _streamingReply.value = null
        }
        if (text.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                persistMessage("model", text, "VOICE", null)
            }
        }
    }

    private fun observeLiveEvents() {
        viewModelScope.launch {
            hybridVoiceManager.events.collect { ev ->
                when (ev) {
                    is LiveTranscriptEvent.UserSpeech -> {
                        if (liveModelBuffer.isNotEmpty()) {
                            flushLiveModelTurn()
                        }
                        appendTranscriptChunk(liveUserBuffer, ev.text)
                        _liveSubtitle.value = "أنت: ${liveUserBuffer}"
                        liveUserFlushJob?.cancel()
                        liveUserFlushJob = viewModelScope.launch {
                            delay(1400L)
                            flushLiveUserTurn()
                        }
                    }
                    is LiveTranscriptEvent.ModelSpeech -> {
                        if (liveUserBuffer.isNotEmpty()) {
                            flushLiveUserTurn()
                        }
                        appendTranscriptChunk(liveModelBuffer, ev.text)
                        val aggregated = liveModelBuffer.toString()
                        _liveSubtitle.value = "NOVA: $aggregated"
                        _streamingReply.value = aggregated
                        liveModelFlushJob?.cancel()
                        liveModelFlushJob = viewModelScope.launch {
                            delay(1200L)
                            flushLiveModelTurn()
                        }
                    }
                    is LiveTranscriptEvent.ModelTurnComplete -> {
                        if (liveModelBuffer.isNotEmpty()) {
                            flushLiveModelTurn()
                        }
                    }
                    is LiveTranscriptEvent.ModelInterrupted -> {
                        liveModelFlushJob?.cancel()
                        if (liveModelBuffer.isNotEmpty()) {
                            flushLiveModelTurn()
                        }
                    }
                    is LiveTranscriptEvent.ResumptionTokenUpdated,
                    is LiveTranscriptEvent.GoAwayReceived,
                    is LiveTranscriptEvent.SessionDropped,
                    is LiveTranscriptEvent.SignalMeasured -> Unit
                    is LiveTranscriptEvent.VoiceSubstituteStatus -> {
                        ev.noticeAr?.let { _statusBanner.value = it }
                    }
                    is LiveTranscriptEvent.SystemNotice -> {
                        _statusBanner.value = ev.messageAr
                    }
                    is LiveTranscriptEvent.Error -> {
                        _statusBanner.value = ev.messageAr
                    }
                }
            }
        }
    }


    fun requestProactiveTopic() {
        val s = settings.value
        if (!s.proactiveEnabled || s.doNotDisturb) return
        viewModelScope.launch {
            try {
                val memSnapshot = memoryRepository.getMemoriesSnapshot()
                val text = textEngine.generateProactiveMessage(s, memSnapshot)
                if (text.isNotBlank()) {
                    _proactivePrompt.value = text
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Proactive topic error: ${e.message}")
            }
        }
    }

    fun acceptProactiveTopic() {
        val msg = _proactivePrompt.value ?: return
        _proactivePrompt.value = null
        viewModelScope.launch {
            persistMessage("model", msg, "PROACTIVE", null)
            if (isLiveSessionActive.value) {
                hybridVoiceManager.sendTextTurn("ابدئي بهذه المبادرة مع المستخدم الآن: $msg")
            } else if (settings.value.autoVoiceReply) {
                speakMessage("proactive_${System.currentTimeMillis()}", msg)
            }
        }
    }

    fun dismissProactiveTopic() {
        _proactivePrompt.value = null
    }

    fun toggleLiveVoiceSession() {
        viewModelScope.launch {
            if (isLiveSessionActive.value) {
                flushLiveUserTurn()
                flushLiveModelTurn()
                hybridVoiceManager.stopSession()
                _liveSubtitle.value = null
            } else {
                startLiveVoiceSessionWithSettings(settings.value)
            }
        }
    }

    fun setVoiceInterruptionAllowed(allowInterruptions: Boolean) {
        viewModelScope.launch {
            preferences.updateSettings { it.copy(continuousConversation = allowInterruptions) }
            val next = settings.value.copy(continuousConversation = allowInterruptions)
            if (isCloudAuthenticated && firestore != null) {
                val name = Firebase.auth.currentUser?.displayName ?: next.displayName
                firestore.upsertUserProfile(userId, name, userEmail, next)
            }
            if (isLiveSessionActive.value) {
                flushLiveUserTurn()
                flushLiveModelTurn()
                hybridVoiceManager.stopSession()
                startLiveVoiceSessionWithSettings(next)
            }
        }
    }

    private suspend fun startLiveVoiceSessionWithSettings(s: NovaSettingsState) {
        val convId = _activeConversationId.value
        val mems = memoryRepository.getMemoriesSnapshot()
        val tools = listOf(Tool.functionDeclarations(textEngine.novaFunctionDeclarations))
        val persistedTurns = messages.value
            .filter { it.conversationId.isBlank() || it.conversationId == convId }
            .takeLast(12)
            .map { it.role to it.text }
        val res = hybridVoiceManager.startHybridSession(
            conversationId = convId,
            settings = s,
            memories = mems,
            tools = tools,
            persistedTurns = persistedTurns
        ) { call ->
            val args = call.args.mapValues { (_, v) -> v.toString().trim('"') }
            val resultJson = toolsExecutor.handleToolCall(call.name, args)
            FunctionResponsePart(call.name, resultJson)
        }
        if (res.isFailure) {
            _statusBanner.value = res.exceptionOrNull()?.localizedMessage
                ?: "تعذّر بدء المحادثة الصوتية المباشرة."
        }
    }

    fun toggleMicMute() {
        val next = !isMicMuted.value
        hybridVoiceManager.setMicrophoneMuted(next)
    }

    fun startPrivateVoiceCall(persona: AfterDarkPersona? = null) {
        viewModelScope.launch {
            val current = settings.value
            val targetPersona = persona ?: current.afterDarkPersona
            val updated = current.copy(
                afterDarkEnabled = true,
                afterDarkLevel = if (current.afterDarkLevel == AfterDarkLevel.OFF) AfterDarkLevel.ROMANTIC else current.afterDarkLevel,
                afterDarkPersona = targetPersona,
                afterDarkVocalStyle = if (persona != null && persona != current.afterDarkPersona) {
                    persona.defaultVocalStyle
                } else {
                    current.afterDarkVocalStyle
                }
            )
            preferences.updateSettings { updated }
            if (isLiveSessionActive.value) {
                flushLiveUserTurn()
                flushLiveModelTurn()
                hybridVoiceManager.stopSession()
            }
            // Isolate private call into its own clean topic if switching from a regular non-private conversation
            val hasStandardMsgs = messages.value.any { !it.sensitive }
            if (hasStandardMsgs) {
                startNewConversation()
            }
            startLiveVoiceSessionWithSettings(updated)
        }
    }

    fun endPrivateVoiceCall() {
        viewModelScope.launch {
            flushLiveUserTurn()
            flushLiveModelTurn()
            hybridVoiceManager.stopSession()
            voiceContextManager.clearResumptionHandle()
            _liveSubtitle.value = null
            _streamingReply.value = null
            if (settings.value.afterDarkEphemeralCall) {
                val convId = _activeConversationId.value
                dao.deleteMessagesForConversation(userId, convId)
                dao.deleteConversation(userId, convId)
                startNewConversation()
            }
        }
    }

    private fun resetTopicStateForSwitch() {
        chatJob?.cancel()
        chatJob = null
        voiceNoteRecorder.cancelAndDelete()
        _isTranscribingVoiceNote.value = false
        stopSpeaking()
        liveUserFlushJob?.cancel()
        liveModelFlushJob?.cancel()
        liveUserBuffer.clear()
        liveModelBuffer.clear()
        _streamingReply.value = null
        _textBusyState.value = null
        _liveSubtitle.value = null
        _pendingAction.value = null
        _searchSources.value = emptyList()
        _followUpSuggestions.value = emptyList()
        _isGeneratingMedia.value = false
        stopGenerationProgress()
        activeTurnArtifacts.clear()
        activeTurnInputImages = emptyList()
        lastConversationBitmap = null
        clearPendingAttachments()
        voiceContextManager.clearResumptionHandle()
        if (isLiveSessionActive.value) {
            viewModelScope.launch { hybridVoiceManager.stopSession() }
        }
    }

    fun startNewConversation() {
        resetTopicStateForSwitch()
        val nextId = newConversationId()
        _activeConversationId.value = nextId
        voiceContextManager.resetForNewConversation(nextId, settings.value)
    }

    fun selectConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId) return
        resetTopicStateForSwitch()
        _activeConversationId.value = conversationId
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            val clean = newTitle.trim().take(120)
            if (clean.isBlank()) return@launch
            dao.renameConversation(userId, conversationId, clean, System.currentTimeMillis())
            if (isCloudAuthenticated && firestore != null) {
                firestore.renameConversation(conversationId, clean)
            }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            dao.deleteMessagesForConversation(userId, conversationId)
            dao.deleteConversation(userId, conversationId)
            if (isCloudAuthenticated && firestore != null) {
                firestore.deleteConversation(conversationId)
            }
            if (_activeConversationId.value == conversationId) {
                startNewConversation()
            }
        }
    }

    fun clearAllConversations() {
        viewModelScope.launch {
            val currentList = (conversationsState.value as? com.example.domain.UiState.Success)?.data.orEmpty()
            dao.clearMessages(userId)
            dao.clearConversations(userId)
            if (isCloudAuthenticated && firestore != null) {
                currentList.forEach { conv ->
                    firestore.deleteConversation(conv.id)
                }
            }
            startNewConversation()
            _statusBanner.value = "تم مسح جميع المحادثات السابقة."
        }
    }

    fun selectAiMode(mode: NovaAiMode) {
        _aiMode.value = mode
        _statusBanner.value = "الوضع النشط: ${mode.labelAr} • ${mode.subtitleAr}"
    }

    fun startVoiceRecording() {
        stopSpeaking()
        if (isLiveSessionActive.value) {
            flushLiveUserTurn()
            flushLiveModelTurn()
            viewModelScope.launch { hybridVoiceManager.stopSession() }
        }
        val res = voiceNoteRecorder.start(appContext)
        if (res.isFailure) {
            _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "تعذّر بدء التسجيل الصوتي."
        }
    }

    fun cancelVoiceRecording() {
        voiceNoteRecorder.cancelAndDelete()
    }

    fun finishVoiceRecordingAndTranscribe(onTranscribed: (String) -> Unit) {
        val recorded = voiceNoteRecorder.stopAndGetRecording()
        if (recorded == null) {
            _statusBanner.value = "التسجيل قصير جداً أو لم يلتقط صوتاً."
            return
        }
        viewModelScope.launch {
            _isTranscribingVoiceNote.value = true
            try {
                val transcriptRes = withContext(Dispatchers.IO) {
                    val bytes = recorded.file.readBytes()
                    recorded.file.delete()
                    textEngine.transcribeAudioNote(bytes, recorded.mimeType)
                }
                if (transcriptRes.isSuccess) {
                    val txt = transcriptRes.getOrThrow().trim()
                    if (txt.isNotBlank()) {
                        usageManager.recordAudioOperation(durationEstimateSec = ((recorded.durationMs / 1000L).toInt()).coerceAtLeast(3))
                        onTranscribed(txt)
                    } else {
                        _statusBanner.value = "لم يتم التعرف على كلام واضح في التسجيل."
                    }
                } else {
                    _statusBanner.value = transcriptRes.exceptionOrNull()?.localizedMessage
                        ?: "تعذّر تفريغ التسجيل الصوتي إلى نص."
                }
            } finally {
                _isTranscribingVoiceNote.value = false
            }
        }
    }

    fun finishVoiceRecordingAndSendVoiceNote(optionalPrompt: String = "") {
        val recorded = voiceNoteRecorder.stopAndGetRecording()
        if (recorded == null) {
            _statusBanner.value = "التسجيل قصير جداً أو لم يلتقط صوتاً."
            return
        }
        val targetConvId = _activeConversationId.value
        viewModelScope.launch {
            val savedPair = withContext(Dispatchers.IO) {
                val bytes = recorded.file.readBytes()
                val artifact = DocumentExportEngine.saveAudioArtifact(
                    context = appContext,
                    recordedFile = recorded.file,
                    durationMs = recorded.durationMs
                ).getOrNull()
                Triple(bytes, recorded.mimeType, artifact)
            }
            val durationNote = savedPair.third?.previewNote ?: "00:01"
            val audioBytes = savedPair.first
            val mimeType = savedPair.second
            val audioArtifact = savedPair.third

            // Drop an animated VOICE_TRANSCRIBING user bubble straight into chat immediately!
            val placeholderMsgId = withContext(Dispatchers.IO) {
                persistMessage(
                    role = "user",
                    text = optionalPrompt.trim().ifBlank { "جارٍ تحويل الرسالة الصوتية إلى نص..." },
                    modality = "VOICE_TRANSCRIBING",
                    attachmentSummary = "رسالة صوتية ($durationNote)",
                    conversationIdOverride = targetConvId,
                    artifacts = listOfNotNull(audioArtifact)
                )
            }

            _isTranscribingVoiceNote.value = true
            startGenerationProgress(
                kind = GenerationTaskKind.VOICE_TRANSCRIBE,
                promptHint = "رسالة صوتية ($durationNote)"
            )

            val transcriptText = try {
                val res = withContext(Dispatchers.IO) {
                    textEngine.transcribeAudioNote(audioBytes, mimeType)
                }
                if (res.isSuccess) {
                    val txt = res.getOrThrow().trim()
                    if (txt.isNotBlank()) {
                        usageManager.recordAudioOperation(
                            durationEstimateSec = ((recorded.durationMs / 1000L).toInt()).coerceAtLeast(3)
                        )
                        txt
                    } else null
                } else null
            } finally {
                _isTranscribingVoiceNote.value = false
                stopGenerationProgress()
            }

            val captionPrefix = optionalPrompt.trim()
            val finalUserDisplayText = when {
                !transcriptText.isNullOrBlank() && captionPrefix.isNotBlank() -> "$captionPrefix\n$transcriptText"
                !transcriptText.isNullOrBlank() -> transcriptText
                captionPrefix.isNotBlank() -> captionPrefix
                else -> "رسالة صوتية ($durationNote)"
            }
            val finalPromptForModel = when {
                !transcriptText.isNullOrBlank() && captionPrefix.isNotBlank() -> "$captionPrefix\n$transcriptText"
                !transcriptText.isNullOrBlank() -> transcriptText
                captionPrefix.isNotBlank() -> captionPrefix
                else -> "استمع لهذه الرسالة الصوتية ($durationNote) من المستخدم وأجب عليها مباشرة بوضوح وباللغة المناسبة."
            }

            // Seamlessly morph the voice placeholder bubble into the real transcribed text in-place
            withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                dao.updateMessageTextAndModality(userId, placeholderMsgId, finalUserDisplayText, "VOICE", now)
                if (isCloudAuthenticated && firestore != null && !settings.value.afterDarkEnabled) {
                    firestore.updateMessageText(targetConvId, placeholderMsgId, finalUserDisplayText)
                }
            }

            // Forward directly to NOVA so she responds to the transcribed text right away
            sendChatMessageInternal(
                userDisplayText = finalUserDisplayText,
                modelPromptText = finalPromptForModel,
                audioAttachment = if (transcriptText.isNullOrBlank()) (audioBytes to mimeType) else null,
                userAudioArtifact = audioArtifact,
                persistUserTurn = false
            )
        }
    }

    fun sendChatMessage(rawText: String): Boolean {
        val trimmed = rawText.trim()
        val images = _pendingImages.value
        val docText = _pendingDocumentText.value
        if (trimmed.isBlank() && images.isEmpty() && docText.isNullOrBlank()) return false
        val promptText = trimmed.ifBlank {
            if (images.isNotEmpty()) "حللي هذه الصور/اللقطات وأخبريني بالتفاصيل."
            else "لخصي وحللي هذا الملف المرفق."
        }
        return sendChatMessageInternal(
            userDisplayText = promptText,
            modelPromptText = promptText
        )
    }

    fun stopActiveGeneration() {
        chatJob?.cancel()
        chatJob = null
        OpenRouterAdultEngine.stopSpeaking()
        stopSpeaking()
        _streamingReply.value = null
        _textBusyState.value = null
        _isGeneratingMedia.value = false
        stopGenerationProgress()
        _statusBanner.value = "تم إيقاف التوليد."
    }

    fun editUserMessageAndRegenerate(messageId: String, newText: String) {
        val clean = newText.trim()
        if (clean.isBlank()) return
        val convId = _activeConversationId.value
        val currentList = messages.value.filter { it.conversationId.isBlank() || it.conversationId == convId }
        val idx = currentList.indexOfFirst { it.id == messageId }
        if (idx == -1) {
            sendChatMessage(clean)
            return
        }
        val toDeleteIds = currentList.drop(idx + 1).map { it.id }.filter { it.isNotBlank() }
        val isPrivateActive = AfterDarkManager.isAllowed(settings.value)
        val historyBefore = ConversationContextManager.buildContextHistory(
            messages = currentList.take(idx),
            conversationId = convId,
            recentTurnsCount = if (isPrivateActive) 14 else 10
        ).history

        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            dao.updateMessageText(userId, messageId, clean, now)
            if (toDeleteIds.isNotEmpty()) {
                dao.deleteMessagesByIds(userId, toDeleteIds)
            }
            if (isCloudAuthenticated && firestore != null && !settings.value.afterDarkEnabled) {
                firestore.updateMessageText(convId, messageId, clean)
                if (toDeleteIds.isNotEmpty()) {
                    firestore.deleteMessagesByIds(convId, toDeleteIds)
                }
            }
            withContext(Dispatchers.Main) {
                sendChatMessageInternal(
                    userDisplayText = clean,
                    modelPromptText = clean,
                    persistUserTurn = false,
                    historyOverride = historyBefore
                )
            }
        }
    }

    private fun sendChatMessageInternal(
        userDisplayText: String,
        modelPromptText: String,
        audioAttachment: Pair<ByteArray, String>? = null,
        userAudioArtifact: ChatArtifact? = null,
        persistUserTurn: Boolean = true,
        historyOverride: List<Content>? = null
    ): Boolean {
        val targetConversationId = _activeConversationId.value
        val entitlementCheck = platformController.checkCanSendQuestion()
        if (entitlementCheck is QuotaCheckResult.Blocked) {
            _statusBanner.value = entitlementCheck.reasonAr
            return false
        }
        val quotaCheck = usageManager.checkBeforeTextRequest(
            promptKey = if (persistUserTurn && audioAttachment == null) {
                "$targetConversationId:${modelPromptText.trim()}"
            } else null
        )
        if (quotaCheck is QuotaCheckResult.Blocked) {
            _statusBanner.value = quotaCheck.reasonAr
            return false
        }

        val images = _pendingImages.value
        val docText = _pendingDocumentText.value
        val attachLabel = _pendingAttachmentLabel.value ?: if (userAudioArtifact != null) "تسجيل صوتي" else null

        clearPendingAttachments()
        chatJob?.cancel()

        chatJob = viewModelScope.launch {
            stopSpeaking()
            val turnStartElapsedMs = SystemClock.elapsedRealtime()
            var measuredFirstTextMs: Long? = null
            var measuredTextCompleteMs: Long? = null
            var measuredModelName = "gemini-3.5-flash-lite"
            var measuredFallback = false

            _searchSources.value = emptyList()
            _followUpSuggestions.value = emptyList()

            if (persistUserTurn) {
                // Persist user turn in parallel so AI inference starts in 0ms without blocking on DB/cloud
                launch(Dispatchers.IO) {
                    persistMessage(
                        role = "user",
                        text = userDisplayText,
                        modality = when {
                            audioAttachment != null -> "VOICE"
                            images.isNotEmpty() || docText != null -> "MULTIMODAL"
                            else -> "TEXT"
                        },
                        attachmentSummary = attachLabel,
                        conversationIdOverride = targetConversationId,
                        artifacts = listOfNotNull(userAudioArtifact)
                    )
                }
            }

            // If live voice session is active and no PDF document or voice note is attached, route directly to HybridVoiceManager
            if (isLiveSessionActive.value && docText.isNullOrBlank() && audioAttachment == null) {
                val frameBytes = images.firstOrNull()?.let { MediaFileProcessor.bitmapToJpegBytes(it) }
                    ?: if (ScreenCaptureHolder.isSharing.value) ScreenCaptureHolder.captureLatestJpeg(840, 72) else null
                frameBytes?.let { hybridVoiceManager.sendImageFrame(it) }
                hybridVoiceManager.sendTextTurn(modelPromptText)
                return@launch
            }
            voiceContextManager.updateSettings(targetConversationId, settings.value)
            voiceContextManager.recordUserTurn(modelPromptText, acknowledgedImmediately = true)

            val currentSettings = settings.value
            val activeAiMode = _aiMode.value
            val isPrivateActive = AfterDarkManager.isAllowed(currentSettings)
            val currentHistory: List<Content> = historyOverride
                ?: ConversationContextManager.buildContextHistory(
                    messages = messages.value,
                    conversationId = targetConversationId,
                    recentTurnsCount = if (isPrivateActive) 14 else 10
                ).history
            val mems = memories.value

            // إضافة: مستوى «أقصى درجة» يعمل عبر OpenRouter بمفتاح المستخدم،
            // وباقي المستويات والمزايا تبقى على محركها الحالي دون أي تغيير.
            if (isPrivateActive && currentSettings.afterDarkLevel == AfterDarkLevel.MAXIMUM &&
                images.isEmpty() && docText.isNullOrBlank() && audioAttachment == null
            ) {
                _textBusyState.value = SphereState.THINKING
                _streamingReply.value = ""
                try {
                    val historyPairs = messages.value
                        .filter { it.conversationId.isBlank() || it.conversationId == targetConversationId }
                        .takeLast(24)
                        .filter { it.text.isNotBlank() }
                        .map { (if (it.role == "model") "assistant" else "user") to it.text }
                    val reply = OpenRouterAdultEngine.streamReply(
                        context = appContext,
                        settings = currentSettings,
                        history = historyPairs,
                        userText = modelPromptText
                    ) { partial ->
                        _textBusyState.value = SphereState.SPEAKING
                        _streamingReply.value = partial
                    }
                    withContext(Dispatchers.IO) {
                        persistMessage(
                            role = "model",
                            text = reply,
                            modality = "TEXT",
                            attachmentSummary = null,
                            conversationIdOverride = targetConversationId
                        )
                    }
                    if (OpenRouterAdultEngine.voiceReplyEnabled(appContext)) {
                        val privateVoiceId = "private_${System.currentTimeMillis()}"
                        _speakingMessageId.value = privateVoiceId
                        try {
                            for (sentence in OpenRouterAdultEngine.sentences(reply)) {
                                val voiceError = OpenRouterAdultEngine.speak(appContext, sentence, geminiVoice = AfterDarkManager.effectivePrivateVoice(settings.value).voiceId)
                                if (voiceError != null) {
                                    _statusBanner.value = "الصوت: $voiceError"
                                    break
                                }
                            }
                        } finally {
                            if (_speakingMessageId.value == privateVoiceId) {
                                _speakingMessageId.value = null
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    OpenRouterAdultEngine.stopSpeaking()
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "OpenRouter adult turn failed", e)
                    _textBusyState.value = SphereState.ERROR
                    _statusBanner.value = e.message ?: "تعذّر إكمال الرد، حاول مرة أخرى."
                } finally {
                    _streamingReply.value = null
                    _textBusyState.value = null
                    _isGeneratingMedia.value = false
                    stopGenerationProgress()
                    activeTurnInputImages = emptyList()
                }
                return@launch
            }

            val autoIncludeScreen = images.isEmpty() &&
                ScreenCaptureHolder.isSharing.value &&
                listOf("شاشة", "الشاشة", "اقر", "اشرح", "screen", "هنا").any {
                    modelPromptText.contains(it, ignoreCase = true)
                }
            val effectiveImages = if (autoIncludeScreen) {
                listOfNotNull(ScreenCaptureHolder.latestFrame.value)
            } else images

            activeTurnArtifacts.clear()
            activeTurnInputImages = effectiveImages
            if (effectiveImages.isNotEmpty()) {
                lastConversationBitmap = effectiveImages.first()
            }

            // Direct fast-path for explicit image creation or editing requests:
            // bypasses the text LLM completely so it NEVER emits SVG/HTML/Python code instead of a real image!
            val isDirectImageTurn = audioAttachment == null &&
                docText.isNullOrBlank() &&
                GenerationTaskDetector.isExplicitImageGenerationOrEdit(
                    prompt = modelPromptText,
                    hasAttachedImages = effectiveImages.isNotEmpty(),
                    hasAttachedDoc = false
                )
            if (isDirectImageTurn) {
                executeDirectImageChatTurn(
                    conversationId = targetConversationId,
                    instruction = modelPromptText,
                    attachedImages = effectiveImages
                )
                return@launch
            }

            val detectedKind = GenerationTaskDetector.detect(
                prompt = modelPromptText,
                aiMode = activeAiMode,
                hasAttachedImages = effectiveImages.isNotEmpty(),
                hasAttachedDoc = !docText.isNullOrBlank()
            )
            startGenerationProgress(
                kind = detectedKind,
                promptHint = modelPromptText,
                formatBadge = GenerationTaskDetector.formatBadgeForPrompt(detectedKind, modelPromptText)
            )
            _textBusyState.value = SphereState.THINKING
            _streamingReply.value = ""
            _voiceMetrics.value = _voiceMetrics.value.copy(
                lastRequestStartElapsedMs = turnStartElapsedMs,
                lastFirstTextTokenMs = null,
                lastTextCompleteMs = null,
                lastAudioStartMs = null,
                lastAudioCompleteMs = null
            )

            val useStreamTts = currentSettings.autoVoiceReply && !isLiveSessionActive.value
            val sentenceChannel = if (useStreamTts) Channel<String>(Channel.UNLIMITED) else null
            var spokenLength = 0
            val streamVoiceId = "stream_${System.currentTimeMillis()}"

            if (sentenceChannel != null) {
                _speakingMessageId.value = streamVoiceId
                speechJob?.cancel()
                speechJob = viewModelScope.launch {
                    // الصوت الأونلاين عبر OpenRouter بنفس المفتاح المحفوظ،
                    // لأن محرك صوت Gemini/Firebase لا يعمل دون إعدادات Firebase.
                    try {
                        for (sentence in sentenceChannel) {
                            if (sentence.isBlank()) continue
                            val voiceError = OpenRouterAdultEngine.speak(appContext, sentence, geminiVoice = AfterDarkManager.effectivePrivateVoice(settings.value).voiceId)
                            if (voiceError != null) {
                                _statusBanner.value = "الصوت: $voiceError"
                                break
                            }
                        }
                    } catch (e: CancellationException) {
                        OpenRouterAdultEngine.stopSpeaking()
                        throw e
                    } finally {
                        if (_speakingMessageId.value == streamVoiceId) {
                            _speakingMessageId.value = null
                        }
                    }
                }
            }

            try {
                var finalReply = ""

                textEngine.streamChatTurn(
                    userText = modelPromptText,
                    history = currentHistory,
                    settings = currentSettings,
                    memories = mems,
                    images = effectiveImages,
                    extraDocumentContext = docText,
                    audioAttachment = audioAttachment ?: _pendingVideoAttachment.value,
                    aiMode = activeAiMode,
                    selectedModelOverride = currentSettings.selectedTextModel,
                    onExecuteTool = { name, args ->
                        toolsExecutor.handleToolCall(name, args)
                    }
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.FirstToken -> {
                            measuredFirstTextMs = event.elapsedMs
                            measuredModelName = event.modelName
                            measuredFallback = event.fallbackTriggered
                            _voiceMetrics.value = _voiceMetrics.value.copy(
                                lastFirstTextTokenMs = event.elapsedMs,
                                lastModelUsed = event.modelName,
                                lastFallbackTriggered = event.fallbackTriggered
                            )
                        }
                        is StreamChunkEvent.ResetForToolFollowUp -> {
                            spokenLength = 0
                        }
                        is StreamChunkEvent.TextDelta -> {
                            _textBusyState.value = SphereState.SPEAKING
                            _streamingReply.value = event.accumulatedText
                            // Hide lightweight pre-stream skeletons once real text is streaming;
                            // keep image/edit progress cards visible until the tool finishes!
                            val curProg = _generationProgress.value
                            if (curProg != null &&
                                curProg.kind != GenerationTaskKind.IMAGE &&
                                curProg.kind != GenerationTaskKind.IMAGE_EDIT &&
                                !_isGeneratingMedia.value &&
                                event.accumulatedText.length >= 24
                            ) {
                                stopGenerationProgress()
                            }
                            if (sentenceChannel != null && event.accumulatedText.length > spokenLength) {
                                val deltaSlice = event.accumulatedText.substring(spokenLength)
                                val readyChunk = SpeechChunker.extractNextSpeakableChunk(
                                    pending = deltaSlice,
                                    isFirstChunk = spokenLength == 0
                                )
                                if (readyChunk != null) {
                                    spokenLength += readyChunk.length
                                    sentenceChannel.trySend(readyChunk.trim())
                                }
                            }
                        }
                        is StreamChunkEvent.ToolCallStatus -> {
                            _statusBanner.value = event.descriptionAr
                            val desc = event.descriptionAr
                            val cur = _generationProgress.value
                            if (cur != null && cur.kind != GenerationTaskKind.IMAGE && cur.kind != GenerationTaskKind.IMAGE_EDIT) {
                                _generationProgress.value = cur.copy(stageAr = desc)
                            }
                        }
                        is StreamChunkEvent.SearchGroundedSources -> {
                            _searchSources.value = event.sources
                        }
                        is StreamChunkEvent.Completed -> {
                            finalReply = event.fullText
                            measuredTextCompleteMs = event.textCompleteMs
                            measuredModelName = event.modelName
                            measuredFallback = event.fallbackTriggered
                            _voiceMetrics.value = _voiceMetrics.value.copy(
                                lastTextCompleteMs = event.textCompleteMs,
                                lastModelUsed = event.modelName,
                                lastFallbackTriggered = event.fallbackTriggered
                            )
                            viewModelScope.launch(Dispatchers.IO) {
                                usageManager.recordTextTurn(
                                    modelId = event.modelName,
                                    inputText = modelPromptText + docText.orEmpty(),
                                    outputText = event.fullText,
                                    extraImageCount = effectiveImages.size
                                )
                                val estTokens = (
                                    TokenCostEstimator.estimateTokens(modelPromptText + docText.orEmpty()) +
                                        TokenCostEstimator.estimateTokens(event.fullText) +
                                        (effectiveImages.size * 258)
                                ).toLong()
                                platformController.recordQuestionConsumed(
                                    estimatedTokens = estTokens,
                                    isImage = false
                                )
                            }
                            if (sentenceChannel == null) {
                                Log.i(
                                    "NovaPerf",
                                    "Text-only turn -> model=$measuredModelName fallback=$measuredFallback " +
                                        "TTFT=${measuredFirstTextMs}ms textDone=${event.textCompleteMs}ms"
                                )
                            }
                        }
                    }
                }

                if (sentenceChannel != null) {
                    val remaining = finalReply.drop(spokenLength).trim()
                    if (remaining.isNotBlank()) {
                        sentenceChannel.trySend(remaining)
                    }
                    sentenceChannel.close()
                }

                if (finalReply.isNotBlank()) {
                    // Auto-attach a real PDF/CSV/DOC if the user explicitly requested a file/PDF/feasibility export and no document was emitted yet
                    val existingDocArtifacts = synchronized(activeTurnArtifacts) {
                        activeTurnArtifacts.any { it.kind != ChatArtifactKind.IMAGE && it.kind != ChatArtifactKind.AUDIO }
                    }
                    if (!existingDocArtifacts && shouldAutoExportFileForPrompt(modelPromptText)) {
                        val targetKind = detectRequestedFileKind(modelPromptText)
                        val titleHint = deriveDocumentTitle(modelPromptText, finalReply)
                        startGenerationProgress(
                            kind = if (targetKind == ChatArtifactKind.CSV || targetKind == ChatArtifactKind.XLSX) {
                                GenerationTaskKind.TABLE
                            } else {
                                GenerationTaskKind.DOCUMENT
                            },
                            promptHint = titleHint,
                            formatBadge = targetKind.badgeLabel
                        )
                        try {
                            withContext(Dispatchers.IO) {
                                DocumentExportEngine.exportDocument(appContext, titleHint, finalReply, targetKind)
                            }.getOrNull()?.let { created ->
                                activeTurnArtifacts.add(created)
                            }
                        } finally {
                            stopGenerationProgress()
                        }
                    }

                    val finalArtifacts = synchronized(activeTurnArtifacts) { activeTurnArtifacts.toList() }
                    activeTurnArtifacts.clear()
                    voiceContextManager.recordSyncedAssistantTurn(finalReply)
                    withContext(Dispatchers.IO) {
                        persistMessage(
                            role = "model",
                            text = finalReply,
                            modality = "TEXT",
                            attachmentSummary = null,
                            conversationIdOverride = targetConversationId,
                            artifacts = finalArtifacts
                        )
                    }
                    _followUpSuggestions.value = buildSmartFollowUps(modelPromptText, finalReply, activeAiMode)
                } else {
                    val finalArtifacts = synchronized(activeTurnArtifacts) { activeTurnArtifacts.toList() }
                    activeTurnArtifacts.clear()
                    if (finalArtifacts.isNotEmpty()) {
                        withContext(Dispatchers.IO) {
                            persistMessage(
                                role = "model",
                                text = "تم تجهيز المرفق بنجاح.",
                                modality = "MULTIMODAL",
                                attachmentSummary = null,
                                conversationIdOverride = targetConversationId,
                                artifacts = finalArtifacts
                            )
                        }
                    } else {
                        sentenceChannel?.close()
                        _statusBanner.value = "لم يرجع النموذج نصاً. حاول مرة أخرى."
                    }
                }
            } catch (e: CancellationException) {
                sentenceChannel?.close()
                throw e
            } catch (e: Exception) {
                sentenceChannel?.close()
                Log.e(TAG, "Chat turn failed", e)
                _textBusyState.value = SphereState.ERROR
                _statusBanner.value = TokenCostEstimator.classifyAiErrorAr(e)
            } finally {
                _streamingReply.value = null
                _textBusyState.value = null
                _isGeneratingMedia.value = false
                stopGenerationProgress()
                activeTurnInputImages = emptyList()
            }
        }
        return true
    }

    private fun resolveLatestConversationBitmap(): Bitmap? {
        lastConversationBitmap?.let { return it }
        val lastImgArtifact = messages.value
            .asReversed()
            .flatMap { it.artifacts.asReversed() }
            .firstOrNull { it.kind == ChatArtifactKind.IMAGE && it.filePath.isNotBlank() }
            ?: return null
        return runCatching {
            val f = java.io.File(lastImgArtifact.filePath)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.also { lastConversationBitmap = it }
            else null
        }.getOrNull()
    }

    private suspend fun executeDirectImageChatTurn(
        conversationId: String,
        instruction: String,
        attachedImages: List<Bitmap>
    ) {
        val wantsEdit = GenerationTaskDetector.isExplicitImageEdit(instruction, attachedImages.isNotEmpty())
        val sourceBitmaps = when {
            attachedImages.isNotEmpty() -> attachedImages
            wantsEdit -> listOfNotNull(resolveLatestConversationBitmap())
            else -> emptyList()
        }
        if (wantsEdit && sourceBitmaps.isEmpty()) {
            val hintMsg = "للتعديل على صورة، أرفق الصورة أولاً من زر (+) ثم اكتب التعديل المطلوب (مثلاً: غيّر الخلفية إلى شاطئ)."
            _statusBanner.value = hintMsg
            withContext(Dispatchers.IO) {
                persistMessage(
                    role = "model",
                    text = hintMsg,
                    modality = "TEXT",
                    attachmentSummary = null,
                    conversationIdOverride = conversationId
                )
            }
            return
        }

        val entitlementImgCheck = platformController.checkCanGenerateImage()
        if (entitlementImgCheck is QuotaCheckResult.Blocked) {
            _statusBanner.value = entitlementImgCheck.reasonAr
            withContext(Dispatchers.IO) {
                persistMessage(
                    role = "model",
                    text = entitlementImgCheck.reasonAr,
                    modality = "TEXT",
                    attachmentSummary = null,
                    conversationIdOverride = conversationId
                )
            }
            return
        }
        val imgCheck = usageManager.checkBeforeImageRequest()
        if (imgCheck is QuotaCheckResult.Blocked) {
            _statusBanner.value = imgCheck.reasonAr
            withContext(Dispatchers.IO) {
                persistMessage(
                    role = "model",
                    text = imgCheck.reasonAr,
                    modality = "TEXT",
                    attachmentSummary = null,
                    conversationIdOverride = conversationId
                )
            }
            return
        }

        val isEdit = sourceBitmaps.isNotEmpty()
        _isGeneratingMedia.value = true
        _textBusyState.value = SphereState.THINKING
        startGenerationProgress(
            kind = if (isEdit) GenerationTaskKind.IMAGE_EDIT else GenerationTaskKind.IMAGE,
            promptHint = instruction
        )
        _statusBanner.value = if (isEdit) {
            "جارٍ تعديل الصورة بالذكاء الاصطناعي..."
        } else {
            "جارٍ إنشاء الصورة بالذكاء الاصطناعي..."
        }

        try {
            val genRes = withContext(Dispatchers.IO) {
                imageEngine.generateOrEditImage(
                    instruction = instruction,
                    inputImages = sourceBitmaps,
                    modelOverride = settings.value.selectedImageModel
                )
            }
            if (genRes.isSuccess) {
                val outcome = genRes.getOrThrow()
                lastConversationBitmap = outcome.bitmap
                usageManager.recordImageOperation(outcome.modelUsed, instruction)
                platformController.recordQuestionConsumed(
                    estimatedTokens = TokenCostEstimator.estimateTokens(instruction).toLong() + 1200L,
                    isImage = true
                )
                val savedArtifact = withContext(Dispatchers.IO) {
                    galleryRepository.saveGeneratedImage(
                        bitmap = outcome.bitmap,
                        title = instruction.take(40),
                        prompt = instruction,
                        kind = "IMAGE",
                        modelUsed = outcome.modelUsed
                    )
                    DocumentExportEngine.saveImageArtifact(
                        context = appContext,
                        bitmap = outcome.bitmap,
                        titleHint = if (outcome.wasEdit) "NOVA_Edited" else "NOVA_Art"
                    )
                }.getOrNull()

                if (savedArtifact != null) {
                    val replyText = if (outcome.wasEdit) {
                        "تم تعديل الصورة بنجاح وإرفاقها أدناه."
                    } else {
                        "تم إنشاء الصورة بنجاح وإرفاقها أدناه."
                    }
                    _statusBanner.value = if (outcome.wasEdit) "تم تعديل الصورة بنجاح." else "تم إنشاء الصورة بنجاح."
                    withContext(Dispatchers.IO) {
                        persistMessage(
                            role = "model",
                            text = replyText,
                            modality = "IMAGE",
                            attachmentSummary = null,
                            conversationIdOverride = conversationId,
                            artifacts = listOf(savedArtifact)
                        )
                    }
                    _followUpSuggestions.value = listOf(
                        "عدّل الألوان لتصبح أكثر دفئاً ووضوحاً",
                        "غيّر الخلفية إلى مشهد ليلي سينمائي",
                        "أنشئ نسخة أخرى بأسلوب فني مختلف"
                    )
                } else {
                    val saveErr = "تم توليد الصورة ولكن تعذّر حفظها على الجهاز. تأكد من المساحة المتاحة."
                    _statusBanner.value = saveErr
                    withContext(Dispatchers.IO) {
                        persistMessage(
                            role = "model",
                            text = saveErr,
                            modality = "TEXT",
                            attachmentSummary = null,
                            conversationIdOverride = conversationId
                        )
                    }
                }
            } else {
                val err = genRes.exceptionOrNull() ?: IllegalStateException("تعذّر معالجة الصورة.")
                val friendlyErr = TokenCostEstimator.classifyAiErrorAr(err)
                _statusBanner.value = friendlyErr
                withContext(Dispatchers.IO) {
                    persistMessage(
                        role = "model",
                        text = "تعذّر ${if (isEdit) "تعديل" else "إنشاء"} الصورة حالياً:\n$friendlyErr",
                        modality = "TEXT",
                        attachmentSummary = null,
                        conversationIdOverride = conversationId
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Direct image chat turn failed", e)
            val friendlyErr = TokenCostEstimator.classifyAiErrorAr(e)
            _statusBanner.value = friendlyErr
            withContext(Dispatchers.IO) {
                persistMessage(
                    role = "model",
                    text = "تعذّر ${if (isEdit) "تعديل" else "إنشاء"} الصورة حالياً:\n$friendlyErr",
                    modality = "TEXT",
                    attachmentSummary = null,
                    conversationIdOverride = conversationId
                )
            }
        } finally {
            _isGeneratingMedia.value = false
            _textBusyState.value = null
            stopGenerationProgress()
            activeTurnInputImages = emptyList()
        }
    }

    private fun buildSmartFollowUps(prompt: String, reply: String, mode: NovaAiMode): List<String> {
        val suggestions = mutableListOf<String>()
        val hasCode = "```" in reply || mode == NovaAiMode.CODING
        val hasTable = "|" in reply && "---" in reply
        val isLong = reply.length > 350

        when {
            hasCode -> {
                suggestions += "اشرح هذا الكود سطراً بسطر"
                suggestions += "حسّن الأداء وعالج الأخطاء المحتملة"
                suggestions += "أضف اختبارات جاهزة للكود"
            }
            hasTable -> {
                suggestions += "صدّر هذا الجدول كملف Excel"
                suggestions += "حوّل التحليل إلى ملف PDF كامل"
                suggestions += "لخّص أهم النتائج في 3 نقاط"
            }
            mode == NovaAiMode.STUDY -> {
                suggestions += "اختبرني بـ 3 أسئلة سريعة"
                suggestions += "أعطني مثالاً عملياً أبسط"
                suggestions += "لخّص الدرس في بطاقة مراجعة"
            }
            isLong -> {
                suggestions += "لخّص الرد في 5 نقاط مركزة"
                suggestions += "حوّل هذا الرد إلى ملف PDF"
                suggestions += "ما هي الخطوات العملية التالية؟"
            }
            else -> {
                suggestions += "وضّح لي بتفصيل أكبر مع أمثلة"
                suggestions += "اعمل مقارنة في جدول منظم"
                suggestions += "لخّص الفكرة باختصار"
            }
        }
        return suggestions.distinct().take(3)
    }

    private suspend fun persistMessage(
        role: String,
        text: String,
        modality: String,
        attachmentSummary: String?,
        conversationIdOverride: String? = null,
        artifacts: List<ChatArtifact> = emptyList()
    ): String {
        val convId = conversationIdOverride ?: _activeConversationId.value
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val isSensitive = settings.value.afterDarkEnabled

        dao.upsertMessage(
            LocalMessageEntity(
                id = msgId,
                userId = userId,
                conversationId = convId,
                role = role,
                text = text,
                modality = modality,
                attachmentSummary = attachmentSummary,
                sensitive = isSensitive,
                artifactsJson = ChatArtifactCodec.encode(artifacts),
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )

        val msgCount = dao.countMessages(userId, convId)
        val firstUserText = dao.getFirstUserMessageText(userId, convId)
        val firstCreatedAt = dao.getFirstMessageTimestamp(userId, convId) ?: now
        val convTitle = (firstUserText ?: text).take(48).ifBlank { "محادثة NOVA" }
        val preview = text.take(120)

        dao.upsertConversation(
            LocalConversationEntity(
                id = convId,
                userId = userId,
                title = convTitle,
                dialect = settings.value.dialect.apiKey,
                lastMessagePreview = preview,
                messageCount = msgCount,
                archived = false,
                createdAtMillis = firstCreatedAt,
                updatedAtMillis = now
            )
        )

        if (isCloudAuthenticated && firestore != null && !isSensitive) {
            viewModelScope.launch(Dispatchers.IO) {
                firestore.createOrUpdateConversation(
                    conversationId = convId,
                    title = convTitle,
                    dialect = settings.value.dialect.apiKey,
                    lastPreview = preview,
                    messageCount = msgCount
                )
                firestore.addMessage(
                    conversationId = convId,
                    messageId = msgId,
                    role = role,
                    text = text,
                    modality = modality,
                    attachmentSummary = attachmentSummary,
                    sensitive = false
                )
            }
        }
        return msgId
    }

    private fun shouldAutoExportFileForPrompt(prompt: String): Boolean {
        val lower = prompt.lowercase()
        return listOf(
            "pdf", "ملف", "ابعت", "ارسل لي", "أرسل لي", "صدر", "تصدير",
            "excel", "csv", "word", "doc", "اكسل", "إكسل", "وورد", "مستند", "دراسة جدوى"
        ).any { it in lower }
    }

    private fun detectRequestedFileKind(prompt: String): ChatArtifactKind {
        val lower = prompt.lowercase()
        return when {
            "csv" in lower || "excel" in lower || "اكسل" in lower || "إكسل" in lower -> ChatArtifactKind.CSV
            "word" in lower || "doc" in lower || "وورد" in lower -> ChatArtifactKind.DOC
            "txt" in lower -> ChatArtifactKind.TXT
            else -> ChatArtifactKind.PDF
        }
    }

    private fun deriveDocumentTitle(prompt: String, reply: String): String {
        val firstHeading = reply.lines()
            .firstOrNull { it.trim().startsWith("#") }
            ?.trim()?.trimStart('#', ' ')
        return (firstHeading ?: prompt.take(40)).ifBlank { "مستند NOVA" }
    }

    fun exportTextAsFile(titleHint: String, content: String, kind: ChatArtifactKind, openAfterCreate: Boolean = true) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                DocumentExportEngine.exportDocument(appContext, titleHint, content, kind)
            }
            if (res.isSuccess) {
                val artifact = res.getOrThrow()
                usageManager.recordDocumentExport()
                _statusBanner.value = "تم إنشاء ${artifact.kind.badgeLabel}: ${artifact.fileName}"
                if (openAfterCreate) {
                    DocumentExportEngine.openArtifactIntent(appContext, artifact)
                }
            } else {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "تعذّر تصدير الملف."
            }
        }
    }

    fun exportTableAsFile(titleHint: String, table: MarkdownBlock.Table, kind: ChatArtifactKind) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                DocumentExportEngine.exportTable(appContext, titleHint, table, kind)
            }
            if (res.isSuccess) {
                val artifact = res.getOrThrow()
                usageManager.recordDocumentExport()
                _statusBanner.value = "تم تصدير الجدول كـ ${artifact.kind.badgeLabel}: ${artifact.fileName}"
                DocumentExportEngine.openArtifactIntent(appContext, artifact)
            } else {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "تعذّر تصدير الجدول."
            }
        }
    }

    fun openArtifact(artifact: ChatArtifact) {
        val res = DocumentExportEngine.openArtifactIntent(appContext, artifact)
        if (res.isFailure) {
            _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "تعذّر فتح الملف."
        }
    }

    fun shareArtifact(artifact: ChatArtifact) {
        val res = DocumentExportEngine.shareArtifactIntent(appContext, artifact)
        if (res.isFailure) {
            _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "تعذّر مشاركة الملف."
        }
    }

    fun saveArtifactToDevice(artifact: ChatArtifact) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                DocumentExportEngine.saveArtifactToDeviceDownloads(appContext, artifact)
            }
            _statusBanner.value = res.getOrNull() ?: res.exceptionOrNull()?.localizedMessage ?: "تعذّر حفظ الملف."
        }
    }

    fun prepareImageEditFromArtifact(artifact: ChatArtifact) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                DocumentExportEngine.loadBitmapFromArtifact(artifact)
            }
            if (bmp != null) {
                _pendingImages.value = listOf(bmp)
                _pendingAttachmentLabel.value = "تعديل: ${artifact.fileName}"
                lastConversationBitmap = bmp
                _statusBanner.value = "اكتب التعديل المطلوب على الصورة ثم أرسل الرسالة."
            } else {
                _statusBanner.value = "تعذّر تحميل الصورة للتعديل."
            }
        }
    }

    suspend fun decodeImageFromUri(uri: Uri): Bitmap? {
        val res = MediaFileProcessor.processUri(appContext, uri)
        return res.getOrNull()?.bitmaps?.firstOrNull()
    }

    suspend fun generateStudioImage(
        prompt: String,
        referenceImages: List<Bitmap>,
        stylePreset: NovaImageStylePreset,
        aspectRatio: NovaAspectRatio,
        resolution: NovaImageResolution,
        modelOverride: NovaImageModelOption
    ): Result<StudioGalleryItem> {
        val isAdmin = platformController.entitlement.value.isAdmin
        if (!isAdmin && !settings.value.imageGenerationEnabled) {
            return Result.failure(IllegalStateException("توليد الصور معطّل حالياً من إعدادات النظام."))
        }
        val entCheck = platformController.checkCanGenerateImage()
        if (entCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(entCheck.reasonAr))
        }
        val check = usageManager.checkBeforeImageRequest()
        if (check is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(check.reasonAr))
        }
        val res = imageEngine.generateOrEditImage(
            instruction = prompt,
            inputImages = referenceImages,
            stylePreset = stylePreset,
            aspectRatio = aspectRatio,
            resolution = resolution,
            modelOverride = modelOverride,
            highQualityStudio = resolution != NovaImageResolution.RES_1K
        )
        if (res.isFailure) {
            return Result.failure(IllegalStateException(TokenCostEstimator.classifyAiErrorAr(res.exceptionOrNull()!!)))
        }
        val outcome = res.getOrThrow()
        usageManager.recordImageOperation(outcome.modelUsed, prompt)
        platformController.recordQuestionConsumed(
            estimatedTokens = TokenCostEstimator.estimateTokens(prompt).toLong() + 1200L,
            isImage = true
        )
        lastConversationBitmap = outcome.bitmap
        return galleryRepository.saveGeneratedImage(
            bitmap = outcome.bitmap,
            title = prompt.take(48),
            prompt = prompt,
            kind = "IMAGE",
            modelUsed = outcome.modelUsed,
            aspectRatioLabel = aspectRatio.ratioTag,
            resolutionLabel = resolution.sizeTag
        )
    }

    suspend fun generateBrandLogoAndGuide(
        brandName: String,
        industry: String,
        preferredColors: String,
        styleNotes: String,
        layoutType: LogoLayoutType,
        resolution: NovaImageResolution,
        modelOverride: NovaImageModelOption
    ): Result<Pair<StudioGalleryItem, BrandIdentityGuide>> {
        val isAdmin = platformController.entitlement.value.isAdmin
        if (!isAdmin && !settings.value.imageGenerationEnabled) {
            return Result.failure(IllegalStateException("توليد الصور معطّل حالياً من إعدادات النظام."))
        }
        val entCheck = platformController.checkCanGenerateImage()
        if (entCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(entCheck.reasonAr))
        }
        val imgCheck = usageManager.checkBeforeImageRequest()
        if (imgCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(imgCheck.reasonAr))
        }
        val guideRes = imageEngine.generateBrandIdentityGuide(
            brandName = brandName,
            industry = industry,
            styleNotes = styleNotes,
            preferredColors = preferredColors
        )
        val guide = guideRes.getOrElse {
            BrandIdentityGuide(
                brandName = brandName,
                taglineAr = "هوية بصرية احترافية لـ $brandName",
                paletteHexes = listOf("#6366F1", "#0EA5E9", "#0F172A", "#F8FAFC"),
                typographyNotesAr = "Cairo / Tajawal للعربية • Inter للإنجليزية",
                usageMarkdownAr = "## دليل الهوية — $brandName\n\n- النشاط: $industry\n- الأسلوب: $styleNotes"
            )
        }
        val logoPrompt = buildString {
            append("Design a world-class professional brand logo for '$brandName' in the '$industry' sector. ")
            append("Layout: ${layoutType.promptCue}. ")
            append("Style: $styleNotes. ")
            append("Color palette strictly centered on: ${guide.paletteHexes.joinToString(", ")}. ")
            append("Clean balanced composition, high-contrast emblem, studio vector crispness, zero extra clutter or watermarks.")
        }
        val logoRes = imageEngine.generateOrEditImage(
            instruction = logoPrompt,
            stylePreset = NovaImageStylePreset.VECTOR_MINIMAL,
            aspectRatio = NovaAspectRatio.SQUARE_1_1,
            resolution = resolution,
            modelOverride = modelOverride,
            highQualityStudio = true
        )
        if (logoRes.isFailure) {
            return Result.failure(IllegalStateException(TokenCostEstimator.classifyAiErrorAr(logoRes.exceptionOrNull()!!)))
        }
        val outcome = logoRes.getOrThrow()
        usageManager.recordImageOperation(outcome.modelUsed, logoPrompt)
        platformController.recordQuestionConsumed(
            estimatedTokens = TokenCostEstimator.estimateTokens(logoPrompt).toLong() + 1200L,
            isImage = true
        )
        val savedItem = galleryRepository.saveGeneratedImage(
            bitmap = outcome.bitmap,
            title = "شعار $brandName (${layoutType.labelAr})",
            prompt = logoPrompt,
            kind = "LOGO",
            modelUsed = outcome.modelUsed,
            aspectRatioLabel = "1:1",
            resolutionLabel = resolution.sizeTag,
            paletteHexes = guide.paletteHexes
        )
        return if (savedItem.isSuccess) {
            Result.success(savedItem.getOrThrow() to guide)
        } else {
            Result.failure(savedItem.exceptionOrNull() ?: IllegalStateException("تعذّر حفظ الشعار."))
        }
    }

    fun exportBrandGuidePdf(guide: BrandIdentityGuide) {
        val md = buildString {
            appendLine("# دليل الهوية البصرية — ${guide.brandName}")
            appendLine()
            appendLine("**الشعار اللفظي:** ${guide.taglineAr}")
            appendLine()
            appendLine("**لوحة الألوان المعتمدة:** ${guide.paletteHexes.joinToString(" • ")}")
            appendLine()
            appendLine("**الخطوط المقترحة:** ${guide.typographyNotesAr}")
            appendLine()
            appendLine(guide.usageMarkdownAr)
        }
        exportTextAsFile("دليل_هوية_${guide.brandName}", md, ChatArtifactKind.PDF)
    }

    fun saveGalleryItemToDevice(item: StudioGalleryItem) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { galleryRepository.saveToDevicePictures(item) }
            _statusBanner.value = res.getOrNull() ?: res.exceptionOrNull()?.localizedMessage ?: "تعذّر حفظ الصورة."
        }
    }

    fun shareGalleryItem(item: StudioGalleryItem) {
        val res = galleryRepository.shareItem(item)
        if (res.isFailure) {
            _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "تعذّر مشاركة الصورة."
        }
    }

    fun deleteGalleryItem(id: String) {
        galleryRepository.deleteItem(id)
        _statusBanner.value = "تم حذف العنصر من المعرض."
    }

    fun openGalleryItemInChatEditor(item: StudioGalleryItem) {
        prepareImageEditFromArtifact(item.toChatArtifact())
    }

    private val _activeStudioProjectId = MutableStateFlow<String?>(null)
    val activeStudioProjectId: StateFlow<String?> = _activeStudioProjectId.asStateFlow()

    fun selectStudioProject(projectId: String?) {
        _activeStudioProjectId.value = projectId
    }

    fun saveStudioProject(project: StudioProject): StudioProject {
        val saved = projectsRepository.saveOrUpdateProject(project)
        _activeStudioProjectId.value = saved.id
        return saved
    }

    fun deleteStudioProject(projectId: String) {
        projectsRepository.deleteProject(projectId)
        if (_activeStudioProjectId.value == projectId) _activeStudioProjectId.value = null
        _statusBanner.value = "تم حذف المشروع."
    }

    suspend fun generateWebsiteProject(
        prompt: String,
        template: WebsiteTemplatePreset,
        arabicRtl: Boolean
    ): Result<WebsiteGenerationResult> {
        val entCheck = platformController.checkCanSendQuestion()
        if (entCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(entCheck.reasonAr))
        }
        val check = usageManager.checkBeforeTextRequest("web:${prompt.take(60)}")
        if (check is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(check.reasonAr))
        }
        val projectId = projectsRepository.newProjectId("web")
        val res = websiteBuilderEngine.generateWebsite(
            prompt = prompt,
            template = template,
            arabicRtl = arabicRtl,
            projectId = projectId
        )
        if (res.isFailure) {
            return Result.failure(IllegalStateException(TokenCostEstimator.classifyAiErrorAr(res.exceptionOrNull()!!)))
        }
        val outcome = res.getOrThrow()
        val combinedOut = outcome.project.files.joinToString("\n") { it.content }
        usageManager.recordTextTurn(outcome.project.modelUsed, prompt, combinedOut)
        platformController.recordQuestionConsumed(
            (TokenCostEstimator.estimateTokens(prompt) + TokenCostEstimator.estimateTokens(combinedOut)).toLong()
        )
        val saved = saveStudioProject(outcome.project)
        return Result.success(outcome.copy(project = saved))
    }

    suspend fun refineWebsiteProject(
        project: StudioProject,
        instruction: String
    ): Result<WebsiteGenerationResult> {
        val entCheck = platformController.checkCanSendQuestion()
        if (entCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(entCheck.reasonAr))
        }
        val check = usageManager.checkBeforeTextRequest("webedit:${instruction.take(60)}")
        if (check is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(check.reasonAr))
        }
        val res = websiteBuilderEngine.refineWebsite(project, instruction)
        if (res.isFailure) {
            return Result.failure(IllegalStateException(TokenCostEstimator.classifyAiErrorAr(res.exceptionOrNull()!!)))
        }
        val outcome = res.getOrThrow()
        val combinedOut = outcome.project.files.joinToString("\n") { it.content }
        usageManager.recordTextTurn(outcome.project.modelUsed, instruction, combinedOut)
        platformController.recordQuestionConsumed(
            (TokenCostEstimator.estimateTokens(instruction) + TokenCostEstimator.estimateTokens(combinedOut)).toLong()
        )
        val saved = saveStudioProject(outcome.project)
        return Result.success(outcome.copy(project = saved))
    }

    fun exportProjectZipToDevice(project: StudioProject) {
        viewModelScope.launch {
            val zipRes = withContext(Dispatchers.IO) { projectsRepository.exportProjectAsZipArtifact(project) }
            if (zipRes.isFailure) {
                _statusBanner.value = zipRes.exceptionOrNull()?.localizedMessage ?: "تعذّر إنشاء ملف ZIP."
                return@launch
            }
            val saveRes = withContext(Dispatchers.IO) { projectsRepository.saveZipToDeviceDownloads(zipRes.getOrThrow()) }
            _statusBanner.value = saveRes.getOrNull() ?: saveRes.exceptionOrNull()?.localizedMessage ?: "تم تصدير ZIP."
        }
    }

    fun shareProjectZip(project: StudioProject) {
        viewModelScope.launch {
            val zipRes = withContext(Dispatchers.IO) { projectsRepository.exportProjectAsZipArtifact(project) }
            if (zipRes.isFailure) {
                _statusBanner.value = zipRes.exceptionOrNull()?.localizedMessage ?: "تعذّر إنشاء ملف ZIP."
                return@launch
            }
            val shareRes = projectsRepository.shareZipArtifact(zipRes.getOrThrow())
            if (shareRes.isFailure) {
                _statusBanner.value = shareRes.exceptionOrNull()?.localizedMessage ?: "تعذّر مشاركة المشروع."
            }
        }
    }

    suspend fun generateCodeProject(
        prompt: String,
        stack: CodingStackOption
    ): Result<StudioProject> {
        val entCheck = platformController.checkCanSendQuestion()
        if (entCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(entCheck.reasonAr))
        }
        val check = usageManager.checkBeforeTextRequest("code:${prompt.take(60)}")
        if (check is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(check.reasonAr))
        }
        val projectId = projectsRepository.newProjectId("code")
        val res = codingWorkspaceEngine.generateCodeProject(prompt, stack, projectId)
        if (res.isFailure) {
            return Result.failure(IllegalStateException(TokenCostEstimator.classifyAiErrorAr(res.exceptionOrNull()!!)))
        }
        val proj = res.getOrThrow()
        val combinedOut = proj.files.joinToString("\n") { it.content }
        usageManager.recordTextTurn(proj.modelUsed, prompt, combinedOut)
        platformController.recordQuestionConsumed(
            (TokenCostEstimator.estimateTokens(prompt) + TokenCostEstimator.estimateTokens(combinedOut)).toLong()
        )
        return Result.success(saveStudioProject(proj))
    }

    suspend fun modifyOrExplainCodeProject(
        project: StudioProject,
        activeFilePath: String,
        instruction: String
    ): Result<CodingModificationResult> {
        val entCheck = platformController.checkCanSendQuestion()
        if (entCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(entCheck.reasonAr))
        }
        val check = usageManager.checkBeforeTextRequest("codeedit:${instruction.take(60)}")
        if (check is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(check.reasonAr))
        }
        val res = codingWorkspaceEngine.modifyOrExplainProject(project, activeFilePath, instruction)
        if (res.isFailure) {
            return Result.failure(IllegalStateException(TokenCostEstimator.classifyAiErrorAr(res.exceptionOrNull()!!)))
        }
        val out = res.getOrThrow()
        val combinedOut = out.project.files.joinToString("\n") { it.content } + "\n" + out.explanationAr
        usageManager.recordTextTurn(out.project.modelUsed, instruction, combinedOut)
        platformController.recordQuestionConsumed(
            (TokenCostEstimator.estimateTokens(instruction) + TokenCostEstimator.estimateTokens(combinedOut)).toLong()
        )
        val saved = saveStudioProject(out.project)
        return Result.success(out.copy(project = saved))
    }

    suspend fun runGroundedResearchQuery(query: String): Result<GroundedResearchOutcome> {
        val entCheck = platformController.checkCanSendQuestion()
        if (entCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(entCheck.reasonAr))
        }
        val check = usageManager.checkBeforeTextRequest("search:${query.take(60)}")
        if (check is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(check.reasonAr))
        }
        val aiRes = textEngine.runGroundedResearch(
            prompt = "ابحث بعمق وقدم إجابة شاملة وموثقة باللغة العربية حول: $query",
            selectedModelOverride = settings.value.selectedTextModel
        )
        if (aiRes.isSuccess) {
            val out = aiRes.getOrThrow()
            val extraSources = if (out.sources.isEmpty()) {
                webSearchService.search(query, preferArabic = true).getOrDefault(emptyList())
            } else {
                out.sources
            }
            usageManager.recordTextTurn(out.modelUsed, query, out.markdownText)
            platformController.recordQuestionConsumed(
                (TokenCostEstimator.estimateTokens(query) + TokenCostEstimator.estimateTokens(out.markdownText)).toLong()
            )
            return Result.success(out.copy(sources = extraSources))
        }
        val fallbackErr = TokenCostEstimator.classifyAiErrorAr(aiRes.exceptionOrNull()!!)
        return Result.failure(IllegalStateException(fallbackErr))
    }

    suspend fun runTopicComparison(topicA: String, topicB: String): Result<GroundedResearchOutcome> {
        val query = "قارن بشكل تفصيلي واحترافي بين ($topicA) و($topicB) مع جدول مقارنة بصيغة Markdown يوضح المزايا، العيوب، التكلفة، والأنسب لكل استخدام، ثم الخلاصة."
        val entCheck = platformController.checkCanSendQuestion()
        if (entCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(entCheck.reasonAr))
        }
        val check = usageManager.checkBeforeTextRequest("cmp:${topicA.take(30)}:${topicB.take(30)}")
        if (check is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(check.reasonAr))
        }
        val res = textEngine.runGroundedResearch(
            prompt = query,
            selectedModelOverride = settings.value.selectedTextModel
        )
        if (res.isSuccess) {
            val out = res.getOrThrow()
            usageManager.recordTextTurn(out.modelUsed, query, out.markdownText)
            platformController.recordQuestionConsumed(
                (TokenCostEstimator.estimateTokens(query) + TokenCostEstimator.estimateTokens(out.markdownText)).toLong()
            )
            return Result.success(out)
        }
        return Result.failure(IllegalStateException(TokenCostEstimator.classifyAiErrorAr(res.exceptionOrNull()!!)))
    }

    suspend fun generateStudioDocumentDraft(docTypeLabel: String, topic: String): Result<Pair<String, String>> {
        val entCheck = platformController.checkCanSendQuestion()
        if (entCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(entCheck.reasonAr))
        }
        val check = usageManager.checkBeforeTextRequest("doc:${docTypeLabel}:${topic.take(40)}")
        if (check is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(check.reasonAr))
        }
        val sys = """
            أنت مستشار وخبير إعداد مستندات وتقارير وعروض احترافية باللغة العربية.
            نسّق المخرجات بعناوين Markdown واضحة (# و ##) وجداول Markdown دقيقة عند وجود بيانات أو مقارنة أو ميزانية.
            إذا كان المطلوب عرضاً تقديمياً، قسّم كل شريحة بعنوان ## الشريحة X: <العنوان> متبوعة بنقاط مختصرة واضحة.
        """.trimIndent()
        val res = textEngine.runStudioTask(
            prompt = "أنشئ $docTypeLabel متكامل واحترافي حول: $topic",
            systemInstruction = sys,
            taskType = NovaTaskType.DOCUMENT_GENERATION,
            selectedModelOverride = settings.value.selectedTextModel
        )
        if (res.isSuccess) {
            val (text, modelUsed) = res.getOrThrow()
            usageManager.recordTextTurn(modelUsed, topic, text)
            platformController.recordQuestionConsumed(
                (TokenCostEstimator.estimateTokens(topic) + TokenCostEstimator.estimateTokens(text)).toLong()
            )
            return Result.success(text to modelUsed)
        }
        return Result.failure(IllegalStateException(TokenCostEstimator.classifyAiErrorAr(res.exceptionOrNull()!!)))
    }

    suspend fun processFileForStudio(uri: Uri): Result<ProcessedAttachment> =
        MediaFileProcessor.processUri(appContext, uri)

    suspend fun analyzeAttachmentsInStudio(
        attachments: List<ProcessedAttachment>,
        instruction: String
    ): Result<Pair<String, String>> {
        if (attachments.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إرفاق ملف واحد على الأقل للتحليل."))
        }
        val entCheck = platformController.checkCanSendQuestion()
        if (entCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(entCheck.reasonAr))
        }
        val check = usageManager.checkBeforeTextRequest("file:${instruction.take(50)}")
        if (check is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(check.reasonAr))
        }
        val textCtx = MediaFileProcessor.buildMultiFileComparisonContext(attachments)
        val combinedBitmaps = attachments.flatMap { it.bitmaps }.take(6)
        val firstVideo = attachments.firstOrNull { it.videoBytes != null }?.let { it.videoBytes!! to it.mimeType }
        val prompt = """
            المطلوب من المستخدم: $instruction
            
            بيانات ومحتويات الملفات المرفقة:
            $textCtx
        """.trimIndent()
        val res = textEngine.runStudioTask(
            prompt = prompt,
            systemInstruction = "أنت محلل مستندات وملفات وبيانات محترف. استخرج الحقائق والأرقام بدقة وأنشئ جداول Markdown عند المقارنة دون اختلاق معلومات غير موجودة في المرفقات.",
            taskType = NovaTaskType.MULTIMODAL_ANALYSIS,
            images = combinedBitmaps,
            videoAttachment = firstVideo,
            selectedModelOverride = settings.value.selectedTextModel
        )
        if (res.isSuccess) {
            val (text, modelUsed) = res.getOrThrow()
            usageManager.recordTextTurn(modelUsed, prompt, text, extraImageCount = combinedBitmaps.size)
            platformController.recordQuestionConsumed(
                (TokenCostEstimator.estimateTokens(prompt) + TokenCostEstimator.estimateTokens(text) + (combinedBitmaps.size * 258)).toLong()
            )
            return Result.success(text to modelUsed)
        }
        return Result.failure(IllegalStateException(TokenCostEstimator.classifyAiErrorAr(res.exceptionOrNull()!!)))
    }

    suspend fun synthesizeAndExportVoiceAudio(scriptText: String): Result<ChatArtifact> {
        val entCheck = platformController.checkCanSendQuestion()
        if (entCheck is QuotaCheckResult.Blocked) {
            return Result.failure(IllegalStateException(entCheck.reasonAr))
        }
        val s = settings.value
        val wavRes = voiceEngine.synthesizeToWavBytes(
            text = scriptText,
            voice = s.voice,
            dialect = s.dialect,
            personality = s.personality
        )
        if (wavRes.isFailure) {
            return Result.failure(wavRes.exceptionOrNull() ?: IllegalStateException("تعذّر توليد الصوت."))
        }
        val wavBytes = wavRes.getOrThrow()
        val artifactRes = withContext(Dispatchers.IO) {
            val exportsDir = java.io.File(appContext.filesDir, "exports").apply { mkdirs() }
            val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
            val outFile = java.io.File(exportsDir, "NOVA_Voice_$stamp.wav")
            outFile.writeBytes(wavBytes)
            usageManager.recordAudioOperation(durationEstimateSec = (wavBytes.size / 48_000).coerceAtLeast(1))
            platformController.recordQuestionConsumed(
                estimatedTokens = ((wavBytes.size / 48_000).coerceAtLeast(1) * 32).toLong()
            )
            Result.success(
                ChatArtifact(
                    id = "tts_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    kind = ChatArtifactKind.AUDIO,
                    fileName = outFile.name,
                    filePath = outFile.absolutePath,
                    mimeType = "audio/wav",
                    sizeBytes = outFile.length(),
                    previewNote = "${s.voice.displayNameAr} • WAV"
                )
            )
        }
        if (artifactRes.isSuccess) {
            _statusBanner.value = "تم توليد ملف الصوت: ${artifactRes.getOrThrow().fileName}"
        }
        return artifactRes
    }

    fun attachMediaFromUri(uri: Uri) {
        viewModelScope.launch {
            val res = MediaFileProcessor.processUri(appContext, uri)
            if (res.isSuccess) {
                val processed = res.getOrThrow()
                _pendingImages.value = processed.bitmaps
                _pendingDocumentText.value = processed.extractedText
                _pendingVideoAttachment.value = if (processed.videoBytes != null) processed.videoBytes to processed.mimeType else null
                _pendingAttachmentLabel.value = processed.displayName
                _statusBanner.value = "تم إرفاق: ${processed.displayName}"
            } else {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "تعذّر قراءة الملف."
            }
        }
    }

    fun attachCurrentScreenFrame() {
        val frame = ScreenCaptureHolder.latestFrame.value
        if (frame == null) {
            _statusBanner.value = "فعّل مشاركة الشاشة أولاً لالتقاط الشاشة الحالية."
            return
        }
        _pendingImages.value = listOf(frame)
        _pendingVideoAttachment.value = null
        _pendingAttachmentLabel.value = "لقطة الشاشة المباشرة"
        _statusBanner.value = "تم إرفاق لقطة الشاشة لتحليلها مع NOVA."
    }

    fun clearPendingAttachments() {
        _pendingImages.value = emptyList()
        _pendingDocumentText.value = null
        _pendingVideoAttachment.value = null
        _pendingAttachmentLabel.value = null
    }

    fun confirmPendingAction(alwaysAllowInFuture: Boolean = false) {
        val action = _pendingAction.value ?: return
        _pendingAction.value = null
        if (alwaysAllowInFuture) {
            updateSettings { it.copy(autoExecuteDeviceActions = true) }
        }
        val res = toolsExecutor.executeConfirmedAction(action)
        _statusBanner.value = res.getOrNull() ?: res.exceptionOrNull()?.localizedMessage
    }

    fun dismissPendingAction() {
        _pendingAction.value = null
    }

    fun testVoiceSample(voice: NovaVoice) {
        viewModelScope.launch {
            _testingVoiceId.value = voice.voiceId
            val s = settings.value
            val sampleStart = SystemClock.elapsedRealtime()
            val sampleError = OpenRouterAdultEngine.speak(
                appContext,
                "أهلًا بيك، أنا نوفا. ده صوتي الأونلاين، وهنطق ردودي كده على طول.",
                geminiVoice = voice.voiceId
            )
            val res: Result<Long> = if (sampleError == null)
                Result.success(SystemClock.elapsedRealtime() - sampleStart)
            else Result.failure(IllegalStateException(sampleError))
            _testingVoiceId.value = null
            if (res.isSuccess) {
                val latency = res.getOrThrow()
                val pairKey = "${voice.voiceId}:${s.dialect.apiKey}"
                _voiceMetrics.value = _voiceMetrics.value.copy(
                    firstResponseLatencyMs = latency,
                    lastAudioStartMs = latency,
                    selectedVoiceName = voice.displayNameAr,
                    testedVoiceDialectPairs = _voiceMetrics.value.testedVoiceDialectPairs + pairKey,
                    lastTestSummary = "نجح تشغيل عينة ${voice.displayNameAr} (${s.dialect.labelAr}) بزمن استجابة $latency مللي ثانية"
                )
                _statusBanner.value = "تم تشغيل عينة ${voice.displayNameAr} ($latency مللي ثانية)"
            } else {
                val err = res.exceptionOrNull()?.localizedMessage ?: "تعذّر تشغيل العينة الصوتية"
                _voiceMetrics.value = _voiceMetrics.value.copy(
                    lastTestSummary = "فشل اختبار ${voice.displayNameAr}: $err"
                )
                _statusBanner.value = err
            }
        }
    }

    fun openVoiceOverlay() {
        _isVoiceOverlayOpen.value = true
    }

    fun closeVoiceOverlay() {
        _isVoiceOverlayOpen.value = false
    }

    fun speakMessage(messageId: String, text: String) {
        if (text.isBlank()) return
        if (_speakingMessageId.value == messageId) {
            stopSpeaking()
            return
        }
        speechJob?.cancel()
        speechJob = viewModelScope.launch {
            if (isLiveSessionActive.value) {
                hybridVoiceManager.sendTextTurn("اقرئي هذا الرد للمستخدم بصوتك الطبيعي: $text")
                return@launch
            }
            _speakingMessageId.value = messageId
            try {
                for (sentence in OpenRouterAdultEngine.sentences(text)) {
                    val voiceError = OpenRouterAdultEngine.speak(appContext, sentence, geminiVoice = AfterDarkManager.effectivePrivateVoice(settings.value).voiceId)
                    if (voiceError != null) {
                        _statusBanner.value = "الصوت: $voiceError"
                        break
                    }
                }
            } catch (e: CancellationException) {
                OpenRouterAdultEngine.stopSpeaking()
                throw e
            } finally {
                if (_speakingMessageId.value == messageId) {
                    _speakingMessageId.value = null
                }
            }
        }
    }

    fun stopSpeaking() {
        speechJob?.cancel()
        speechJob = null
        OpenRouterAdultEngine.stopSpeaking()
        voiceEngine.stopSpeaking()
        _speakingMessageId.value = null
    }

    fun regenerateLastReply() {
        val lastUserMsg = messages.value.lastOrNull { it.role == "user" }?.text ?: return
        sendChatMessage(lastUserMsg)
    }

    fun saveMemoryItem(category: MemoryCategory, content: String, existingId: String? = null) {
        viewModelScope.launch {
            val res = memoryRepository.saveMemory(
                category = category,
                content = content,
                existingId = existingId,
                memoryEnabled = settings.value.memoryEnabled,
                afterDarkActive = settings.value.afterDarkEnabled
            )
            _statusBanner.value = if (res.isSuccess) "تم حفظ المعلومة في الذاكرة." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteMemoryItem(id: String) {
        viewModelScope.launch { memoryRepository.deleteMemory(id) }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryRepository.clearAllMemories()
            _statusBanner.value = "تم مسح جميع عناصر الذاكرة."
        }
    }

    suspend fun createReminder(
        title: String,
        notes: String?,
        dueAtMillis: Long,
        repeatRule: RepeatRule
    ): Result<String> {
        val id = "rem_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        dao.upsertReminder(
            LocalReminderEntity(
                id = id,
                userId = userId,
                title = title,
                notes = notes,
                dueAtMillis = dueAtMillis,
                repeatRule = repeatRule.apiKey,
                completed = false,
                calendarSynced = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        ReminderScheduler.schedule(appContext, id, title, notes, dueAtMillis)
        if (isCloudAuthenticated && firestore != null) {
            val remote = firestore.saveReminder(id, title, notes, dueAtMillis, repeatRule, false, false)
            if (remote.isFailure) return Result.failure(remote.exceptionOrNull()!!)
        }
        return Result.success(id)
    }

    fun addReminderFromUi(title: String, notes: String?, delayMinutes: Long, repeatRule: RepeatRule) {
        viewModelScope.launch {
            val due = System.currentTimeMillis() + delayMinutes.coerceAtLeast(1L) * 60_000L
            val res = createReminder(title, notes, due, repeatRule)
            _statusBanner.value = if (res.isSuccess) "تم حفظ التذكير وجدولته." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun toggleReminderCompleted(item: ReminderDoc) {
        viewModelScope.launch {
            val nextDone = !item.completed
            val now = System.currentTimeMillis()
            dao.upsertReminder(
                LocalReminderEntity(
                    id = item.id,
                    userId = userId,
                    title = item.title,
                    notes = item.notes,
                    dueAtMillis = item.dueAtMillis,
                    repeatRule = item.repeatRule,
                    completed = nextDone,
                    calendarSynced = item.calendarSynced,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            if (nextDone) ReminderScheduler.cancel(appContext, item.id)
            if (isCloudAuthenticated && firestore != null) {
                firestore.saveReminder(
                    item.id,
                    item.title,
                    item.notes,
                    item.dueAtMillis,
                    RepeatRule.fromKey(item.repeatRule),
                    nextDone,
                    item.calendarSynced
                )
            }
        }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            ReminderScheduler.cancel(appContext, reminderId)
            dao.deleteReminder(userId, reminderId)
            if (isCloudAuthenticated && firestore != null) {
                firestore.deleteReminder(reminderId)
            }
        }
    }

    fun updateSettings(transform: (NovaSettingsState) -> NovaSettingsState) {
        viewModelScope.launch {
            preferences.updateSettings(transform)
            val next = settings.value.let(transform)
            hybridVoiceManager.updateActivePersonaSettings(_activeConversationId.value, next)
            if (isCloudAuthenticated && firestore != null) {
                val name = Firebase.auth.currentUser?.displayName ?: next.displayName
                firestore.upsertUserProfile(userId, name, userEmail, next)
            }
        }
    }

    fun updateHybridLimits(transform: (HybridUsageLimits) -> HybridUsageLimits) {
        viewModelScope.launch {
            preferences.updateHybridLimits(transform)
        }
    }

    fun resetHybridUsage() {
        viewModelScope.launch {
            preferences.resetHybridUsage()
            _statusBanner.value = "تم تصفير عدادات استهلاك المحرك الهجين."
        }
    }

    fun updatePlatformQuotaPolicy(transform: (PlatformQuotaPolicy) -> PlatformQuotaPolicy) {
        viewModelScope.launch {
            preferences.updatePlatformQuotaPolicy(transform)
            val updatedPolicy = preferences.platformQuotaPolicyFlow.first()
            preferences.updateSettings { it.copy(imageGenerationEnabled = updatedPolicy.imageGenerationEnabled) }
        }
    }

    fun resetPlatformUsage() {
        viewModelScope.launch {
            preferences.resetPlatformUsage()
            _statusBanner.value = "تم تصفير إحصائيات استخدام المنصة."
        }
    }

    fun stopScreenShare() {
        ScreenShareService.stop(appContext)
    }

    fun exportAllUserData() {
        viewModelScope.launch {
            if (isCloudAuthenticated && firestore != null) {
                val res = firestore.exportUserDataJson()
                _exportedJson.value = res.getOrNull() ?: res.exceptionOrNull()?.localizedMessage
            } else {
                val mems = dao.getMemoriesOnce(userId)
                val convs = messages.value
                _exportedJson.value = buildString {
                    append("{\n  \"mode\": \"local_guest\",\n")
                    append("  \"memoriesCount\": ${mems.size},\n")
                    append("  \"activeMessagesCount\": ${convs.size}\n}")
                }
            }
        }
    }

    fun clearExportedJson() {
        _exportedJson.value = null
    }

    fun deleteAllUserData(onComplete: () -> Unit) {
        viewModelScope.launch {
            dao.clearMessages(userId)
            dao.clearConversations(userId)
            dao.clearMemories(userId)
            dao.clearReminders(userId)
            if (isCloudAuthenticated && firestore != null) {
                firestore.deleteAllUserData()
            }
            preferences.clearActiveAccountDataOnly(userId)
            _statusBanner.value = "تم حذف جميع بيانات هذا الحساب بنجاح."
            onComplete()
        }
    }

    fun dismissStatusBanner() {
        _statusBanner.value = null
    }

    fun runFullDiagnostics(runVoiceLoopTest: Boolean = false) {
        viewModelScope.launch {
            val s = settings.value
            val items = mutableListOf<DiagnosticItem>()

            val online = isNetworkAvailable()
            items.add(
                DiagnosticItem(
                    id = "internet",
                    titleAr = "الاتصال بالإنترنت",
                    status = if (online) DiagnosticStatus.PASS else DiagnosticStatus.FAIL,
                    detailAr = if (online) "متصل بالشبكة بنجاح" else "لا يوجد اتصال إنترنت نشط"
                )
            )

            val micGranted = ContextCompat.checkSelfPermission(
                appContext, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            items.add(
                DiagnosticItem(
                    id = "mic",
                    titleAr = "صلاحية الميكروفون (الصوت الوارد)",
                    status = if (micGranted) DiagnosticStatus.PASS else DiagnosticStatus.FAIL,
                    detailAr = if (micGranted) "ممنوحة وجاهزة" else "غير ممنوحة — مطلوبة للمحادثة الصوتية"
                )
            )

            val camGranted = ContextCompat.checkSelfPermission(
                appContext, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            items.add(
                DiagnosticItem(
                    id = "camera",
                    titleAr = "صلاحية الكاميرا",
                    status = if (camGranted) DiagnosticStatus.PASS else DiagnosticStatus.WARNING,
                    detailAr = if (camGranted) "ممنوحة" else "تُطلب عند فتح الكاميرا"
                )
            )

            val notifGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    appContext, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            items.add(
                DiagnosticItem(
                    id = "notifications",
                    titleAr = "الإشعارات",
                    status = if (notifGranted) DiagnosticStatus.PASS else DiagnosticStatus.WARNING,
                    detailAr = if (notifGranted) "مفعّلة للتذكيرات والخدمات" else "غير مفعّلة على Android 13+"
                )
            )

            items.add(
                DiagnosticItem(
                    id = "voice_selected",
                    titleAr = "الصوت المختار واللهجة",
                    status = DiagnosticStatus.PASS,
                    detailAr = "${s.voice.displayNameAr} (${s.voice.toneTagAr}) • ${s.dialect.labelAr}"
                )
            )

            items.add(
                DiagnosticItem(
                    id = "firebase_auth",
                    titleAr = "حساب Google والمصادقة",
                    status = if (isCloudAuthenticated) DiagnosticStatus.PASS else DiagnosticStatus.WARNING,
                    detailAr = if (isCloudAuthenticated) "مسجّل عبر Google" else "وضع ضيف محلي فقط"
                )
            )

            val firestoreOk = withContext(Dispatchers.IO) {
                firestore?.checkFirestoreHealth() ?: false
            }
            items.add(
                DiagnosticItem(
                    id = "firestore",
                    titleAr = "المزامنة السحابية (Cloud Firestore)",
                    status = when {
                        !isCloudAuthenticated -> DiagnosticStatus.WARNING
                        firestoreOk -> DiagnosticStatus.PASS
                        else -> DiagnosticStatus.FAIL
                    },
                    detailAr = when {
                        !isCloudAuthenticated -> "غير مفعّل في وضع الضيف (تخزين محلي)"
                        firestoreOk -> "متصل ومزامن بنجاح"
                        else -> "فشل الاتصال أو رفض الصلاحيات"
                    }
                )
            )

            val memCount = memoryRepository.getMemoriesSnapshot().size
            items.add(
                DiagnosticItem(
                    id = "memory",
                    titleAr = "الذاكرة طويلة الأمد والتخزين المحلي",
                    status = DiagnosticStatus.PASS,
                    detailAr = if (s.memoryEnabled) "نشطة ($memCount عناصر محفوظة)" else "معطلة من الإعدادات"
                )
            )

            val screenSharing = ScreenCaptureHolder.isSharing.value
            items.add(
                DiagnosticItem(
                    id = "screen_share",
                    titleAr = "مشاركة الشاشة",
                    status = if (screenSharing) DiagnosticStatus.PASS else DiagnosticStatus.WARNING,
                    detailAr = if (screenSharing) "الجلسة نشطة حالياً" else "متوقفة (تعمل بموافقتك عند الطلب)"
                )
            )

            val fgStatus = buildString {
                append("التشغيل أثناء فتح التطبيق فقط (لا يعمل في الخلفية) • ")
                append("قارئ الإشعارات: ${if (NotificationBridge.connected.value) "مفعل" else "غير مفعل"} • ")
                append("خدمة المساعدة: ${if (AccessibilityBridge.connected.value) "مفعل" else "غير مفعل"}")
            }
            items.add(
                DiagnosticItem(
                    id = "foreground_only",
                    titleAr = "وضع التشغيل والأذونات",
                    status = DiagnosticStatus.PASS,
                    detailAr = fgStatus
                )
            )

            // Live Gemini API check
            val geminiRes = try {
                val (ok, ms) = textEngine.generateQuickDiagnosticPing()
                if (ok) DiagnosticStatus.PASS to "متصل بنجاح (${ms}ms)"
                else DiagnosticStatus.FAIL to "استجابة فارغة"
            } catch (e: Exception) {
                DiagnosticStatus.FAIL to (e.localizedMessage ?: "فشل الاتصال بالخادم")
            }
            items.add(
                DiagnosticItem(
                    id = "gemini_api",
                    titleAr = "نموذج الذكاء النصي (Gemini)",
                    status = geminiRes.first,
                    detailAr = geminiRes.second
                )
            )

            if (runVoiceLoopTest) {
                val audioRes = voiceEngine.runAudioDiagnosticTest(s.voice)
                val liveItem = if (audioRes.isSuccess) {
                    val ms = audioRes.getOrThrow()
                    _voiceMetrics.value = _voiceMetrics.value.copy(
                        firstResponseLatencyMs = ms,
                        selectedVoiceName = s.voice.displayNameAr,
                        lastTestSummary = "اختبار الصوت الكامل ناجح ($ms مللي ثانية)"
                    )
                    DiagnosticItem(
                        id = "gemini_live",
                        titleAr = "الصوت المباشر (Gemini Live)",
                        status = DiagnosticStatus.PASS,
                        detailAr = "${s.voice.displayNameAr} نشط • زمن بدء الرد $ms مللي ثانية"
                    )
                } else {
                    val err = audioRes.exceptionOrNull()?.localizedMessage ?: "فشل اختبار الصوت"
                    DiagnosticItem(
                        id = "gemini_live",
                        titleAr = "الصوت المباشر (Gemini Live)",
                        status = DiagnosticStatus.FAIL,
                        detailAr = err
                    )
                }
                items.add(liveItem)
            } else {
                items.add(
                    DiagnosticItem(
                        id = "gemini_live",
                        titleAr = "الصوت المباشر (Gemini Live)",
                        status = if (isLiveSessionActive.value) DiagnosticStatus.PASS else DiagnosticStatus.WARNING,
                        detailAr = _voiceMetrics.value.lastTestSummary
                    )
                )
            }

            val usageSnap = hybridUsageSnapshot.value
            val hudNow = hybridHudState.value
            items.add(
                DiagnosticItem(
                    id = "hybrid_voice",
                    titleAr = "النظام الهجين واستمرارية المكالمة",
                    status = DiagnosticStatus.PASS,
                    detailAr = "الحالة: ${hudNow.connectionState.labelAr} • إعادة اتصال: ${usageSnap.reconnectCountTotal} • تحويل احتياطي: ${usageSnap.failoverCountTotal} • عودة للأساسي: ${usageSnap.recoveryToPrimaryCount}"
                )
            )

            _diagnostics.value = items
        }
    }

    fun openSystemNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        appContext.startActivity(intent)
    }

    fun openSystemAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        appContext.startActivity(intent)
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun runPlatformFeatureVerification(): List<com.example.domain.FeatureVerificationEntry> =
        withContext(Dispatchers.IO) {
            val s = settings.value
            val results = mutableListOf<com.example.domain.FeatureVerificationEntry>()
            val online = isNetworkAvailable()

            // 1. Text Router & Gemini Ping
            val textCheck = if (!online) {
                com.example.domain.FeatureVerificationEntry(
                    id = "text_ai",
                    titleAr = "المحادثة النصية والموجّه الذكي (Router)",
                    categoryAr = "الذكاء النصي",
                    status = com.example.domain.VerificationStatus.NEEDS_EXTERNAL_SETUP,
                    detailAr = "لا يوجد اتصال إنترنت نشط للوصول إلى خوادم Gemini."
                )
            } else {
                try {
                    val (ok, ms) = textEngine.generateQuickDiagnosticPing()
                    if (ok) {
                        com.example.domain.FeatureVerificationEntry(
                            id = "text_ai",
                            titleAr = "المحادثة النصية والموجّه الذكي (Router)",
                            categoryAr = "الذكاء النصي",
                            status = com.example.domain.VerificationStatus.PASS,
                            detailAr = "استجابة فورية ناجحة خلال ${ms}ms • النموذج المختار: ${s.selectedTextModel.labelAr}."
                        )
                    } else {
                        com.example.domain.FeatureVerificationEntry(
                            id = "text_ai",
                            titleAr = "المحادثة النصية والموجّه الذكي (Router)",
                            categoryAr = "الذكاء النصي",
                            status = com.example.domain.VerificationStatus.FAIL,
                            detailAr = "أعاد النموذج استجابة فارغة."
                        )
                    }
                } catch (e: Exception) {
                    val msg = TokenCostEstimator.classifyAiErrorAr(e)
                    val ext = "app check" in msg.lowercase() || "blaze" in msg.lowercase() || "403" in msg
                    com.example.domain.FeatureVerificationEntry(
                        id = "text_ai",
                        titleAr = "المحادثة النصية والموجّه الذكي (Router)",
                        categoryAr = "الذكاء النصي",
                        status = if (ext) com.example.domain.VerificationStatus.NEEDS_EXTERNAL_SETUP else com.example.domain.VerificationStatus.FAIL,
                        detailAr = msg
                    )
                }
            }
            results += textCheck

            // 2. Web Search Service
            results += if (!online) {
                com.example.domain.FeatureVerificationEntry(
                    id = "web_search",
                    titleAr = "محرك البحث الموثق والمقارنة",
                    categoryAr = "البحث الحي",
                    status = com.example.domain.VerificationStatus.NEEDS_EXTERNAL_SETUP,
                    detailAr = "يلزم اتصال إنترنت للوصول إلى نتائج البحث الحية."
                )
            } else {
                val searchRes = webSearchService.search("Artificial Intelligence", preferArabic = false)
                if (searchRes.isSuccess) {
                    com.example.domain.FeatureVerificationEntry(
                        id = "web_search",
                        titleAr = "محرك البحث الموثق والمقارنة",
                        categoryAr = "البحث الحي",
                        status = com.example.domain.VerificationStatus.PASS,
                        detailAr = "تم جلب ${searchRes.getOrThrow().size} مصادر حية عبر الويب بنجاح."
                    )
                } else {
                    com.example.domain.FeatureVerificationEntry(
                        id = "web_search",
                        titleAr = "محرك البحث الموثق والمقارنة",
                        categoryAr = "البحث الحي",
                        status = com.example.domain.VerificationStatus.FAIL,
                        detailAr = searchRes.exceptionOrNull()?.localizedMessage ?: "تعذّر الوصول لمحرك البحث."
                    )
                }
            }

            // 3. Image & Logo Studio Readiness
            results += when {
                !platformController.entitlement.value.isAdmin &&
                    (!s.imageGenerationEnabled || !platformQuotaPolicy.value.imageGenerationEnabled) ->
                    com.example.domain.FeatureVerificationEntry(
                        id = "image_studio",
                        titleAr = "استوديو الصور والشعارات والمعرض",
                        categoryAr = "الإبداع البصري",
                        status = com.example.domain.VerificationStatus.NEEDS_EXTERNAL_SETUP,
                        detailAr = "توليد الصور معطّل حالياً من سياسة الاستخدام. فعّله من لوحة الاستخدام."
                    )
                !online ->
                    com.example.domain.FeatureVerificationEntry(
                        id = "image_studio",
                        titleAr = "استوديو الصور والشعارات والمعرض",
                        categoryAr = "الإبداع البصري",
                        status = com.example.domain.VerificationStatus.NEEDS_EXTERNAL_SETUP,
                        detailAr = "يلزم اتصال إنترنت للوصول إلى نماذج توليد الصور."
                    )
                else ->
                    com.example.domain.FeatureVerificationEntry(
                        id = "image_studio",
                        titleAr = "استوديو الصور والشعارات والمعرض",
                        categoryAr = "الإبداع البصري",
                        status = com.example.domain.VerificationStatus.PASS,
                        detailAr = "مفعّل وجاهز عبر ${s.selectedImageModel.labelAr} • عناصر المعرض الحالية: ${galleryItems.value.size}."
                    )
            }

            // 4. Website Builder + Coding Workspace + ZIP Export
            results += try {
                val sampleRaw = """
                    ===PROJECT_TITLE===
                    Nova Check
                    ===PROJECT_SUMMARY===
                    اختبار
                    ===FILE: index.html===
                    <!doctype html><html><body><h1>OK</h1></body></html>
                    ===END_FILE===
                    ===FILE: app.js===
                    function initNova() { return true; }
                    ===END_FILE===
                """.trimIndent()
                val parsed = WebsiteBuilderEngine.parseMultiFileProjectOutput(
                    raw = sampleRaw,
                    projectId = "verify_temp",
                    prompt = "verify",
                    modelUsed = "local-check"
                )
                val lintItems = CodingWorkspaceEngine.runStaticCodeChecks(parsed.files)
                val hasSyntaxErr = lintItems.any { it.isError }
                val zipRes = projectsRepository.exportProjectAsZipArtifact(parsed)
                val zipOk = zipRes.isSuccess && java.io.File(zipRes.getOrThrow().filePath).let { f ->
                    val valid = f.exists() && f.length() > 0L
                    runCatching { f.delete() }
                    valid
                }
                if (parsed.files.size == 2 && !hasSyntaxErr && zipOk) {
                    com.example.domain.FeatureVerificationEntry(
                        id = "web_code_zip",
                        titleAr = "منشئ المواقع وبيئة البرمجة وتصدير ZIP",
                        categoryAr = "الويب والبرمجة",
                        status = com.example.domain.VerificationStatus.PASS,
                        detailAr = "نجح تحليل المشاريع متعددة الملفات، الفحص الساكن للكود، وضغط ZIP • المشاريع المحفوظة: ${savedProjects.value.size}."
                    )
                } else {
                    com.example.domain.FeatureVerificationEntry(
                        id = "web_code_zip",
                        titleAr = "منشئ المواقع وبيئة البرمجة وتصدير ZIP",
                        categoryAr = "الويب والبرمجة",
                        status = com.example.domain.VerificationStatus.FAIL,
                        detailAr = "تعذّر اجتياز فحص بناء المشروع أو ضغط ZIP."
                    )
                }
            } catch (e: Exception) {
                com.example.domain.FeatureVerificationEntry(
                    id = "web_code_zip",
                    titleAr = "منشئ المواقع وبيئة البرمجة وتصدير ZIP",
                    categoryAr = "الويب والبرمجة",
                    status = com.example.domain.VerificationStatus.FAIL,
                    detailAr = e.localizedMessage ?: "فشل الفحص."
                )
            }

            // 5. OOXML & PDF Document Pipeline Round-Trip
            results += try {
                val tmpDocx = java.io.File(appContext.cacheDir, "verify_nova.docx")
                val tmpXlsx = java.io.File(appContext.cacheDir, "verify_nova.xlsx")
                val tmpPptx = java.io.File(appContext.cacheDir, "verify_nova.pptx")
                val sampleMd = "# تقرير التحقق\n\n| البند | القيمة |\n| --- | --- |\n| الحالة | 100 |"
                com.example.file_analysis.OoxmlDocumentWriter.writeDocx("اختبار", sampleMd, tmpDocx)
                com.example.file_analysis.OoxmlDocumentWriter.writeXlsx("اختبار", sampleMd, tmpXlsx)
                com.example.file_analysis.OoxmlDocumentWriter.writePptx("اختبار", sampleMd, tmpPptx)

                val docxRead = tmpDocx.inputStream().use { MediaFileProcessor.extractDocxText(it) }
                val xlsxRead = tmpXlsx.inputStream().use { MediaFileProcessor.extractXlsxText(it) }
                val pptxRead = tmpPptx.inputStream().use { MediaFileProcessor.extractPptxText(it) }
                listOf(tmpDocx, tmpXlsx, tmpPptx).forEach { runCatching { it.delete() } }

                if ("تقرير التحقق" in docxRead && "100" in xlsxRead && "تقرير التحقق" in pptxRead) {
                    com.example.domain.FeatureVerificationEntry(
                        id = "docs_ooxml",
                        titleAr = "استوديو المستندات (PDF / DOCX / XLSX / PPTX)",
                        categoryAr = "المستندات والملفات",
                        status = com.example.domain.VerificationStatus.PASS,
                        detailAr = "تم إنشاء وقراءة ملفات Word وExcel وPowerPoint فعلياً بنجاح."
                    )
                } else {
                    com.example.domain.FeatureVerificationEntry(
                        id = "docs_ooxml",
                        titleAr = "استوديو المستندات (PDF / DOCX / XLSX / PPTX)",
                        categoryAr = "المستندات والملفات",
                        status = com.example.domain.VerificationStatus.FAIL,
                        detailAr = "فشل التحقق من محتوى أحد ملفات Office."
                    )
                }
            } catch (e: Exception) {
                com.example.domain.FeatureVerificationEntry(
                    id = "docs_ooxml",
                    titleAr = "استوديو المستندات (PDF / DOCX / XLSX / PPTX)",
                    categoryAr = "المستندات والملفات",
                    status = com.example.domain.VerificationStatus.FAIL,
                    detailAr = e.localizedMessage ?: "فشل إنشاء ملفات المستندات."
                )
            }

            // 6. Voice & Mic Readiness
            val micGranted = ContextCompat.checkSelfPermission(
                appContext, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            results += if (!micGranted) {
                com.example.domain.FeatureVerificationEntry(
                    id = "voice_live",
                    titleAr = "المكالمة الصوتية (Gemini Live) وتسجيل الصوت",
                    categoryAr = "الصوت",
                    status = com.example.domain.VerificationStatus.NEEDS_EXTERNAL_SETUP,
                    detailAr = "صلاحية الميكروفون غير ممنوحة حالياً. امنح الإذن عند بدء المكالمة الصوتية."
                )
            } else if (!online) {
                com.example.domain.FeatureVerificationEntry(
                    id = "voice_live",
                    titleAr = "المكالمة الصوتية (Gemini Live) وتسجيل الصوت",
                    categoryAr = "الصوت",
                    status = com.example.domain.VerificationStatus.NEEDS_EXTERNAL_SETUP,
                    detailAr = "الميكروفون جاهز لكن الاتصال المباشر يتطلب إنترنت."
                )
            } else {
                val probe = voiceEngine.probeConnectivity()
                if (probe.isSuccess) {
                    com.example.domain.FeatureVerificationEntry(
                        id = "voice_live",
                        titleAr = "المكالمة الصوتية (Gemini Live) وتسجيل الصوت",
                        categoryAr = "الصوت",
                        status = com.example.domain.VerificationStatus.PASS,
                        detailAr = "متصل بمحرك Gemini Live (${probe.getOrThrow()}ms) • الصوت: ${s.voice.displayNameAr}."
                    )
                } else {
                    com.example.domain.FeatureVerificationEntry(
                        id = "voice_live",
                        titleAr = "المكالمة الصوتية (Gemini Live) وتسجيل الصوت",
                        categoryAr = "الصوت",
                        status = com.example.domain.VerificationStatus.FAIL,
                        detailAr = probe.exceptionOrNull()?.localizedMessage ?: "تعذّر الوصول لخادم الصوت المباشر."
                    )
                }
            }

            // 7. Accessibility & Device Control
            results += if (AccessibilityBridge.connected.value) {
                com.example.domain.FeatureVerificationEntry(
                    id = "accessibility_ctrl",
                    titleAr = "التحكم بالهاتف وخدمة إمكانية الوصول",
                    categoryAr = "التحكم بالنظام",
                    status = com.example.domain.VerificationStatus.PASS,
                    detailAr = "خدمة إمكانية الوصول متصلة وجاهزة لأوامر التمرير والنقر."
                )
            } else {
                com.example.domain.FeatureVerificationEntry(
                    id = "accessibility_ctrl",
                    titleAr = "التحكم بالهاتف وخدمة إمكانية الوصول",
                    categoryAr = "التحكم بالنظام",
                    status = com.example.domain.VerificationStatus.NEEDS_EXTERNAL_SETUP,
                    detailAr = "خدمة إمكانية الوصول NOVA غير مفعّلة بعد في إعدادات جهازك.",
                    actionHint = "ACCESSIBILITY"
                )
            }

            // 8. Cloud Auth & Firestore Security Sync
            results += if (!isCloudAuthenticated || firestore == null) {
                com.example.domain.FeatureVerificationEntry(
                    id = "cloud_sync",
                    titleAr = "حساب Google والمزامنة السحابية (Firestore)",
                    categoryAr = "الأمان والسحابة",
                    status = com.example.domain.VerificationStatus.NEEDS_EXTERNAL_SETUP,
                    detailAr = "أنت تستخدم وضع الضيف المحلي حالياً. سجّل الدخول بحساب Google للمزامنة السحابية."
                )
            } else {
                val fsOk = firestore.checkFirestoreHealth()
                if (fsOk) {
                    com.example.domain.FeatureVerificationEntry(
                        id = "cloud_sync",
                        titleAr = "حساب Google والمزامنة السحابية (Firestore)",
                        categoryAr = "الأمان والسحابة",
                        status = com.example.domain.VerificationStatus.PASS,
                        detailAr = "الحساب متصل (${userEmail ?: "Google"}) وقواعد Firestore تعمل بنجاح."
                    )
                } else {
                    com.example.domain.FeatureVerificationEntry(
                        id = "cloud_sync",
                        titleAr = "حساب Google والمزامنة السحابية (Firestore)",
                        categoryAr = "الأمان والسحابة",
                        status = com.example.domain.VerificationStatus.FAIL,
                        detailAr = "تعذّر الوصول لقاعدة بيانات Firestore أو رفضت الصلاحيات."
                    )
                }
            }

            results
        }

    override fun onCleared() {
        chatJob?.cancel()
        speechJob?.cancel()
        screenLiveStreamJob?.cancel()
        voiceNoteRecorder.cancelAndDelete()
        viewModelScope.launch {
            hybridVoiceManager.stopSession()
        }
        super.onCleared()
    }
}
