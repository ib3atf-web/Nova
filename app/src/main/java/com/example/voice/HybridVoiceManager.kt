package com.example.voice

import android.util.Log
import com.example.adult_mode.AfterDarkManager
import com.example.domain.ActiveVoiceEngine
import com.example.domain.HybridCallHudState
import com.example.domain.HybridConnectionState
import com.example.domain.HybridUsageLimits
import com.example.domain.HybridUsageSnapshot
import com.example.domain.MemoryDoc
import com.example.domain.NovaSettingsState
import com.example.domain.SignalQuality
import com.example.domain.SphereState
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Tool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "HybridVoiceManager"
private const val MAX_PRIMARY_RECONNECT_ATTEMPTS = 2
private const val MAX_PROBES_PER_OUTAGE = 6
private const val SENTENCE_WAIT_MAX_MS = 2_800L

private fun safeLogI(msg: String) {
    runCatching { Log.i(TAG, msg) }
}

private fun safeLogW(msg: String) {
    runCatching { Log.w(TAG, msg) }
}

/**
 * Smart orchestrator coordinating Gemini Live (Primary) and the independent
 * STT -> LLM -> TTS pipeline (Fallback) with unified context, proactive GoAway handling,
 * bounded retries, safe mid-sentence protection, and background primary recovery.
 */
class HybridVoiceManager(
    private val primaryEngine: VoiceEngine,
    private val fallbackEngine: VoiceEngine,
    val contextManager: UnifiedVoiceContextManager,
    private val limitsProvider: () -> HybridUsageLimits,
    private val usageProvider: () -> HybridUsageSnapshot,
    private val onRecordUsageDelta: suspend (
        geminiSecDelta: Long,
        fallbackSecDelta: Long,
        newSessionStarted: Boolean,
        reconnectDelta: Int,
        failoverDelta: Int,
        recoveryDelta: Int,
        geminiRttMs: Long?,
        fallbackRttMs: Long?
    ) -> Unit,
    private val onRecordSessionSummary: suspend (totalSec: Long, totalCostUsd: Double) -> Unit = { _, _ -> },
    private val preferStablePipeline: () -> Boolean = { false },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() }
) {

    private val _hudState = MutableStateFlow(HybridCallHudState())
    val hudState: StateFlow<HybridCallHudState> = _hudState.asStateFlow()

    private val _sphereState = MutableStateFlow(SphereState.READY)
    val sphereState: StateFlow<SphereState> = _sphereState.asStateFlow()

    private val _incomingAudioLevel = MutableStateFlow(0f)
    val incomingAudioLevel: StateFlow<Float> = _incomingAudioLevel.asStateFlow()

    private val _outgoingAudioLevel = MutableStateFlow(0f)
    val outgoingAudioLevel: StateFlow<Float> = _outgoingAudioLevel.asStateFlow()

    private val _isSessionActive = MutableStateFlow(false)
    val isSessionActive: StateFlow<Boolean> = _isSessionActive.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private val _events = MutableSharedFlow<LiveTranscriptEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<LiveTranscriptEvent> = _events.asSharedFlow()

    private val transitionMutex = Mutex()

    private var activeSettings: NovaSettingsState = NovaSettingsState()
    private var activeMemories: List<MemoryDoc> = emptyList()
    private var activeTools: List<Tool> = emptyList()
    private var activeToolHandler: (suspend (FunctionCallPart) -> FunctionResponsePart) =
        { FunctionResponsePart(it.name, kotlinx.serialization.json.JsonObject(emptyMap())) }

    private var sessionWanted = false
    private var callStartedAtMs = 0L
    private var lastUsageFlushAtMs = 0L
    private var pendingGeminiSec = 0L
    private var pendingFallbackSec = 0L
    private var sessionGeminiSec = 0L
    private var sessionFallbackSec = 0L
    private var lastGeminiRttMs: Long? = null
    private var lastFallbackRttMs: Long? = null
    private var primaryReconnecting = false
    private var probeFailuresInOutage = 0

    private var timerJob: Job? = null
    private var probeJob: Job? = null
    private var goAwayPrepareJob: Job? = null

    init {
        observeEngineStreams(primaryEngine, ActiveVoiceEngine.GEMINI_LIVE)
        observeEngineStreams(fallbackEngine, ActiveVoiceEngine.FALLBACK_PIPELINE)
    }

    private fun observeEngineStreams(engine: VoiceEngine, engineKind: ActiveVoiceEngine) {
        scope.launch {
            engine.sphereState.collect { st ->
                if (_hudState.value.activeEngine == engineKind && _isSessionActive.value) {
                    _sphereState.value = st
                }
            }
        }
        scope.launch {
            engine.incomingAudioLevel.collect { lvl ->
                if (_hudState.value.activeEngine == engineKind && _isSessionActive.value) {
                    _incomingAudioLevel.value = lvl
                }
            }
        }
        scope.launch {
            engine.outgoingAudioLevel.collect { lvl ->
                if (_hudState.value.activeEngine == engineKind && _isSessionActive.value) {
                    _outgoingAudioLevel.value = lvl
                }
            }
        }
        scope.launch {
            engine.isMicMuted.collect { muted ->
                if (_hudState.value.activeEngine == engineKind && _isSessionActive.value) {
                    _isMicMuted.value = muted
                }
            }
        }
        scope.launch {
            engine.isSubstituteVoiceActive.collect { sub ->
                if (_hudState.value.activeEngine == engineKind && _isSessionActive.value) {
                    _hudState.value = _hudState.value.copy(
                        isUsingSubstituteVoice = sub,
                        substituteVoiceNoticeAr = if (sub) {
                            "يعمل الصوت البديل للنظام مؤقتاً مع الحفاظ على اللهجة"
                        } else null
                    )
                }
            }
        }
        scope.launch {
            engine.events.collect { ev ->
                if (_hudState.value.activeEngine != engineKind && ev !is LiveTranscriptEvent.VoiceSubstituteStatus) {
                    return@collect
                }
                handleEngineEvent(engineKind, ev)
            }
        }
    }

    private fun handleEngineEvent(engineKind: ActiveVoiceEngine, ev: LiveTranscriptEvent) {
        when (ev) {
            is LiveTranscriptEvent.UserSpeech -> {
                contextManager.recordUserTurn(ev.text, acknowledgedImmediately = false)
                _events.tryEmit(ev)
            }
            is LiveTranscriptEvent.ModelSpeech -> {
                contextManager.appendAssistantDelta(ev.text)
                _events.tryEmit(ev)
            }
            is LiveTranscriptEvent.ModelTurnComplete -> {
                contextManager.finalizeAssistantTurn(interrupted = false)
                _events.tryEmit(ev)
            }
            is LiveTranscriptEvent.ModelInterrupted -> {
                contextManager.finalizeAssistantTurn(interrupted = true)
                _events.tryEmit(ev)
            }
            is LiveTranscriptEvent.ResumptionTokenUpdated -> {
                contextManager.updateResumptionState(
                    newHandle = ev.handle,
                    resumable = ev.resumable,
                    consumedClientIdx = ev.lastConsumedClientIndex
                )
            }
            is LiveTranscriptEvent.GoAwayReceived -> {
                if (engineKind == ActiveVoiceEngine.GEMINI_LIVE && sessionWanted) {
                    scheduleProactiveGoAwayRefresh(ev.timeLeftMs)
                }
            }
            is LiveTranscriptEvent.SignalMeasured -> {
                if (engineKind == ActiveVoiceEngine.GEMINI_LIVE) {
                    lastGeminiRttMs = ev.rttMs
                } else {
                    lastFallbackRttMs = ev.rttMs
                }
                val quality = when {
                    ev.rttMs < 950L -> SignalQuality.EXCELLENT
                    ev.rttMs < 2_200L -> SignalQuality.GOOD
                    ev.rttMs < 4_800L -> SignalQuality.FAIR
                    else -> SignalQuality.POOR
                }
                _hudState.value = _hudState.value.copy(signalQuality = quality)
                _events.tryEmit(ev)
            }
            is LiveTranscriptEvent.SessionDropped -> {
                if (sessionWanted && engineKind == ActiveVoiceEngine.GEMINI_LIVE && !primaryReconnecting) {
                    scope.launch {
                        recoverPrimaryOrFailover(
                            reason = ev.reason,
                            nonTransient = ev.isNonTransientConfigError
                        )
                    }
                } else if (sessionWanted && engineKind == ActiveVoiceEngine.FALLBACK_PIPELINE) {
                    _hudState.value = _hudState.value.copy(
                        signalQuality = SignalQuality.POOR,
                        statusTextAr = ev.reason
                    )
                    _events.tryEmit(LiveTranscriptEvent.Error(ev.reason))
                }
            }
            is LiveTranscriptEvent.VoiceSubstituteStatus -> {
                _hudState.value = _hudState.value.copy(
                    isUsingSubstituteVoice = ev.isSubstitute,
                    substituteVoiceNoticeAr = ev.noticeAr
                )
                _events.tryEmit(ev)
            }
            is LiveTranscriptEvent.SystemNotice,
            is LiveTranscriptEvent.Error -> _events.tryEmit(ev)
        }
    }

    fun canStartNewSession(): Pair<Boolean, String?> {
        val limits = limitsProvider()
        val usage = usageProvider()
        if (limits.maxSessionsPerDay > 0 && usage.sessionsCountToday >= limits.maxSessionsPerDay) {
            return false to "تم الوصول للحد اليومي للجلسات (${limits.maxSessionsPerDay} جلسات)."
        }
        if (limits.maxMonthlyCostUsd > 0f && usage.totalCostMonthUsd >= limits.maxMonthlyCostUsd) {
            return false to "تم الوصول للحد الشهري المقدر للاستهلاك (\$${String.format("%.2f", limits.maxMonthlyCostUsd)})."
        }
        return true to null
    }

    suspend fun startHybridSession(
        conversationId: String,
        settings: NovaSettingsState,
        memories: List<MemoryDoc>,
        tools: List<Tool>,
        persistedTurns: List<Pair<String, String>> = emptyList(),
        onToolCall: suspend (FunctionCallPart) -> FunctionResponsePart
    ): Result<Unit> = transitionMutex.withLock {
        val (allowed, denyMsg) = canStartNewSession()
        if (!allowed) {
            _hudState.value = HybridCallHudState(
                activeEngine = ActiveVoiceEngine.NONE,
                connectionState = HybridConnectionState.LIMIT_REACHED,
                statusTextAr = denyMsg ?: "تم تجاوز الحد المسموح به."
            )
            _events.tryEmit(LiveTranscriptEvent.Error(denyMsg ?: "تم تجاوز الحد المسموح به."))
            return@withLock Result.failure(IllegalStateException(denyMsg))
        }

        // Never start both engines at once; tear down any old run cleanly first
        stopEnginesInternal()

        activeSettings = settings
        activeMemories = memories
        activeTools = tools
        activeToolHandler = onToolCall
        sessionWanted = true
        primaryReconnecting = false
        probeFailuresInOutage = 0

        if (persistedTurns.isNotEmpty()) {
            contextManager.seedFromPersistedMessages(conversationId, persistedTurns, settings)
        } else {
            contextManager.updateSettings(conversationId, settings)
        }

        callStartedAtMs = nowMsProvider()
        lastUsageFlushAtMs = callStartedAtMs
        pendingGeminiSec = 0L
        pendingFallbackSec = 0L
        sessionGeminiSec = 0L
        sessionFallbackSec = 0L

        _hudState.value = HybridCallHudState(
            activeEngine = ActiveVoiceEngine.GEMINI_LIVE,
            connectionState = HybridConnectionState.CONNECTING,
            signalQuality = SignalQuality.GOOD,
            statusTextAr = "جارٍ الاتصال بالمحرك الأساسي..."
        )
        _sphereState.value = SphereState.THINKING

        val carryover = contextManager.context.value.rollingSummary
            .takeIf { it.isNotBlank() }
            ?.let { contextManager.buildContextCarryoverPrompt(includeUnacknowledged = false) }

        // عند وجود مفتاح OpenRouter نبدأ مباشرة بالمسار المستقر
        // (استماع الجهاز + رد + صوت Gemini على OpenRouter) بدل Gemini Live
        // عبر Firebase الذي ينفصل دون إعدادات Firebase الحقيقية.
        if (preferStablePipeline()) {
            val fbRes = activateFallbackLocked(
                reason = "المحادثة الصوتية تعمل بصوت Gemini عبر OpenRouter",
                failoverDeltaAlreadyLogged = true
            )
            if (fbRes.isSuccess) startCallTimerLoop()
            return@withLock fbRes
        }

        val primaryRes = primaryEngine.startLiveSession(
            settings = settings,
            memories = memories,
            tools = tools,
            resumptionHandle = contextManager.context.value.resumptionHandle,
            carryoverContextPrompt = carryover,
            onToolCall = onToolCall
        )

        if (primaryRes.isSuccess) {
            _isSessionActive.value = true
            _hudState.value = _hudState.value.copy(
                activeEngine = ActiveVoiceEngine.GEMINI_LIVE,
                connectionState = HybridConnectionState.CONNECTED,
                isReconnecting = false,
                isUsingSubstituteVoice = false,
                substituteVoiceNoticeAr = null,
                statusTextAr = "المحرك الأساسي متصل"
            )
            scope.launch {
                onRecordUsageDelta(0L, 0L, true, 0, 0, 0, lastGeminiRttMs, null)
            }
            startCallTimerLoop()
            return@withLock Result.success(Unit)
        }

        val err = primaryRes.exceptionOrNull()
        if (err is SecurityException) {
            sessionWanted = false
            _isSessionActive.value = false
            _hudState.value = HybridCallHudState(
                activeEngine = ActiveVoiceEngine.NONE,
                connectionState = HybridConnectionState.DISCONNECTED,
                statusTextAr = err.localizedMessage ?: "صلاحية الميكروفون مطلوبة"
            )
            return@withLock Result.failure(err)
        }

        // Immediate automatic failover to independent STT->LLM->TTS engine if Primary cannot open
        safeLogW("Primary Live start failed (${err?.message}); failing over to Fallback Engine")
        scope.launch {
            onRecordUsageDelta(0L, 0L, true, 0, 1, 0, null, null)
        }
        val fbRes = activateFallbackLocked(
            reason = "تعذّر المحرك الأساسي — يعمل البديل بنفس الهوية الصوتية",
            failoverDeltaAlreadyLogged = true
        )
        if (fbRes.isSuccess) {
            startCallTimerLoop()
        }
        fbRes
    }

    private fun scheduleProactiveGoAwayRefresh(timeLeftMs: Long) {
        goAwayPrepareJob?.cancel()
        goAwayPrepareJob = scope.launch {
            val safeLeadMs = (timeLeftMs - 3_500L).coerceIn(300L, 12_000L)
            safeLogI("Scheduling proactive GoAway refresh in ${safeLeadMs}ms (server timeLeft=${timeLeftMs}ms)")
            _hudState.value = _hudState.value.copy(
                isReconnecting = true,
                connectionState = HybridConnectionState.RECONNECTING,
                statusTextAr = "جارٍ تجهيز استمرارية الجلسة..."
            )
            delay(safeLeadMs)
            if (!sessionWanted) return@launch
            awaitSentenceBoundaryIfSpeaking()
            transitionMutex.withLock {
                if (!sessionWanted || _hudState.value.activeEngine != ActiveVoiceEngine.GEMINI_LIVE) return@withLock
                val handle = contextManager.context.value.resumptionHandle
                val resumed = if (!handle.isNullOrBlank()) {
                    primaryEngine.resumeActiveSessionWithHandle(handle).isSuccess
                } else false

                if (resumed) {
                    _hudState.value = _hudState.value.copy(
                        isReconnecting = false,
                        connectionState = HybridConnectionState.CONNECTED,
                        reconnectAttemptsInSession = _hudState.value.reconnectAttemptsInSession + 1,
                        statusTextAr = "تم استئناف الجلسة بسلاسة"
                    )
                    onRecordUsageDelta(0L, 0L, false, 1, 0, 0, lastGeminiRttMs, null)
                } else {
                    // Clean WebSocket swap using unified context carryover
                    val carryover = contextManager.buildContextCarryoverPrompt(includeUnacknowledged = true)
                    val restart = primaryEngine.startLiveSession(
                        settings = activeSettings,
                        memories = activeMemories,
                        tools = activeTools,
                        resumptionHandle = null,
                        carryoverContextPrompt = carryover,
                        onToolCall = activeToolHandler
                    )
                    if (restart.isSuccess) {
                        _hudState.value = _hudState.value.copy(
                            isReconnecting = false,
                            connectionState = HybridConnectionState.CONNECTED,
                            reconnectAttemptsInSession = _hudState.value.reconnectAttemptsInSession + 1,
                            statusTextAr = "تم تجديد اتصال المحرك الأساسي"
                        )
                        onRecordUsageDelta(0L, 0L, false, 1, 0, 0, lastGeminiRttMs, null)
                    } else {
                        activateFallbackLocked("تم التحويل التلقائي للمحرك الاحتياطي")
                    }
                }
            }
        }
    }

    private suspend fun recoverPrimaryOrFailover(reason: String, nonTransient: Boolean) {
        if (primaryReconnecting || !sessionWanted) return
        primaryReconnecting = true
        try {
            // Wait safely for any sentence still playing out of the local audio buffer to settle
            awaitSentenceBoundaryIfSpeaking()

            transitionMutex.withLock {
                if (!sessionWanted) return@withLock
                if (!nonTransient) {
                    val backoffsMs = listOf(350L, 950L)
                    for ((idx, waitMs) in backoffsMs.withIndex()) {
                        if (!sessionWanted) return@withLock
                        _hudState.value = _hudState.value.copy(
                            connectionState = HybridConnectionState.RECONNECTING,
                            isReconnecting = true,
                            reconnectAttemptsInSession = _hudState.value.reconnectAttemptsInSession + 1,
                            statusTextAr = "جارٍ استعادة المحرك الأساسي (${idx + 1}/${MAX_PRIMARY_RECONNECT_ATTEMPTS})..."
                        )
                        delay(waitMs)
                        if (!sessionWanted) return@withLock

                        val ctx = contextManager.context.value
                        val handle = if (ctx.isSessionResumable) ctx.resumptionHandle else null
                        val carryover = contextManager.buildContextCarryoverPrompt(includeUnacknowledged = true)
                        val attempt = primaryEngine.startLiveSession(
                            settings = activeSettings,
                            memories = activeMemories,
                            tools = activeTools,
                            resumptionHandle = handle,
                            carryoverContextPrompt = carryover,
                            onToolCall = activeToolHandler
                        )
                        if (attempt.isSuccess) {
                            onRecordUsageDelta(0L, 0L, false, idx + 1, 0, 0, lastGeminiRttMs, null)
                            // Flush any unacknowledged user turns manually when handle wasn't resumable
                            if (handle == null && ctx.unacknowledgedTurns.isNotEmpty()) {
                                val replay = ctx.unacknowledgedTurns.joinToString("\n") { it.text }
                                primaryEngine.sendTextTurn(replay)
                            }
                            _isSessionActive.value = true
                            _hudState.value = _hudState.value.copy(
                                activeEngine = ActiveVoiceEngine.GEMINI_LIVE,
                                connectionState = HybridConnectionState.CONNECTED,
                                isReconnecting = false,
                                statusTextAr = "تمت استعادة المحرك الأساسي"
                            )
                            _events.tryEmit(LiveTranscriptEvent.SystemNotice("تمت استعادة الاتصال بنفس السياق."))
                            return@withLock
                        }
                    }
                }
                activateFallbackLocked(reason = "تعذّر Gemini Live — يعمل المحرك الاحتياطي")
            }
        } finally {
            primaryReconnecting = false
        }
    }

    private suspend fun activateFallbackLocked(
        reason: String,
        failoverDeltaAlreadyLogged: Boolean = false
    ): Result<Unit> {
        runCatching { primaryEngine.stopLiveSession() }
        val carryover = contextManager.buildContextCarryoverPrompt(includeUnacknowledged = true)
        val fbRes = fallbackEngine.startLiveSession(
            settings = activeSettings,
            memories = activeMemories,
            tools = activeTools,
            resumptionHandle = null,
            carryoverContextPrompt = carryover,
            onToolCall = activeToolHandler
        )

        if (fbRes.isSuccess) {
            _isSessionActive.value = true
            _hudState.value = _hudState.value.copy(
                activeEngine = ActiveVoiceEngine.FALLBACK_PIPELINE,
                connectionState = HybridConnectionState.FALLBACK_ACTIVE,
                isReconnecting = false,
                failoverCountInSession = _hudState.value.failoverCountInSession + 1,
                statusTextAr = "المحرك الاحتياطي نشط"
            )
            _events.tryEmit(LiveTranscriptEvent.SystemNotice(reason))
            if (!failoverDeltaAlreadyLogged) {
                scope.launch {
                    onRecordUsageDelta(0L, 0L, false, 0, 1, 0, lastGeminiRttMs, lastFallbackRttMs)
                }
            }
            startBoundedPrimaryRecoveryProbeLoop()
        } else {
            _isSessionActive.value = false
            _hudState.value = _hudState.value.copy(
                activeEngine = ActiveVoiceEngine.NONE,
                connectionState = HybridConnectionState.DISCONNECTED,
                isReconnecting = false,
                statusTextAr = "انقطع الاتصال بكلا المحركين"
            )
            _events.tryEmit(LiveTranscriptEvent.Error(reason))
        }
        return fbRes
    }

    private fun startBoundedPrimaryRecoveryProbeLoop() {
        if (preferStablePipeline()) return
        probeJob?.cancel()
        val limits = limitsProvider()
        if (!limits.allowBackgroundPrimaryProbe) return

        probeJob = scope.launch {
            while (isActive && sessionWanted &&
                _hudState.value.activeEngine == ActiveVoiceEngine.FALLBACK_PIPELINE &&
                probeFailuresInOutage < MAX_PROBES_PER_OUTAGE
            ) {
                val intervalMs = limitsProvider().primaryProbeIntervalSec.coerceIn(20, 300) * 1000L
                delay(intervalMs)
                if (!sessionWanted || _hudState.value.activeEngine != ActiveVoiceEngine.FALLBACK_PIPELINE) break

                _hudState.value = _hudState.value.copy(
                    connectionState = HybridConnectionState.PROBING_PRIMARY
                )
                val probe = primaryEngine.probeConnectivity()
                if (probe.isFailure) {
                    probeFailuresInOutage++
                    _hudState.value = _hudState.value.copy(
                        connectionState = HybridConnectionState.FALLBACK_ACTIVE
                    )
                    continue
                }

                // Wait until fallback finishes any active spoken sentence before switching back!
                awaitSentenceBoundaryIfSpeaking()
                if (!sessionWanted) break

                val restored = transitionMutex.withLock {
                    if (!sessionWanted || _hudState.value.activeEngine != ActiveVoiceEngine.FALLBACK_PIPELINE) {
                        false
                    } else {
                        fallbackEngine.stopLiveSession()
                        val carryover = contextManager.buildContextCarryoverPrompt(includeUnacknowledged = true)
                        val startRes = primaryEngine.startLiveSession(
                            settings = activeSettings,
                            memories = activeMemories,
                            tools = activeTools,
                            resumptionHandle = contextManager.context.value.resumptionHandle,
                            carryoverContextPrompt = carryover,
                            onToolCall = activeToolHandler
                        )
                        if (startRes.isSuccess) {
                            probeFailuresInOutage = 0
                            _hudState.value = _hudState.value.copy(
                                activeEngine = ActiveVoiceEngine.GEMINI_LIVE,
                                connectionState = HybridConnectionState.CONNECTED,
                                isReconnecting = false,
                                isUsingSubstituteVoice = false,
                                substituteVoiceNoticeAr = null,
                                statusTextAr = "تمت العودة للمحرك الأساسي"
                            )
                            _events.tryEmit(
                                LiveTranscriptEvent.SystemNotice("استقر Gemini Live — تم الرجوع للصوت الأساسي بسلاسة.")
                            )
                            onRecordUsageDelta(0L, 0L, false, 0, 0, 1, probe.getOrNull(), lastFallbackRttMs)
                            true
                        } else {
                            // Resume fallback if primary start unexpectedly failed after probe
                            fallbackEngine.startLiveSession(
                                settings = activeSettings,
                                memories = activeMemories,
                                tools = activeTools,
                                resumptionHandle = null,
                                carryoverContextPrompt = carryover,
                                onToolCall = activeToolHandler
                            )
                            _hudState.value = _hudState.value.copy(
                                activeEngine = ActiveVoiceEngine.FALLBACK_PIPELINE,
                                connectionState = HybridConnectionState.FALLBACK_ACTIVE
                            )
                            false
                        }
                    }
                }
                if (restored) break
            }
        }
    }

    private suspend fun awaitSentenceBoundaryIfSpeaking() {
        val waitStart = nowMsProvider()
        while (sessionWanted &&
            (_sphereState.value == SphereState.SPEAKING ||
                primaryEngine.isSpeaking.value ||
                fallbackEngine.isSpeaking.value) &&
            (nowMsProvider() - waitStart) < SENTENCE_WAIT_MAX_MS
        ) {
            delay(120L)
        }
    }

    private fun startCallTimerLoop() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive && sessionWanted) {
                delay(1000L)
                if (!sessionWanted) break
                val elapsedSec = ((nowMsProvider() - callStartedAtMs) / 1000L).coerceAtLeast(0L)
                when (_hudState.value.activeEngine) {
                    ActiveVoiceEngine.GEMINI_LIVE -> {
                        pendingGeminiSec += 1L
                        sessionGeminiSec += 1L
                    }
                    ActiveVoiceEngine.FALLBACK_PIPELINE -> {
                        pendingFallbackSec += 1L
                        sessionFallbackSec += 1L
                    }
                    ActiveVoiceEngine.NONE -> Unit
                }
                _hudState.value = _hudState.value.copy(callDurationSec = elapsedSec)

                if ((nowMsProvider() - lastUsageFlushAtMs) >= 15_000L) {
                    flushAccumulatedUsage()
                }
            }
        }
    }

    private suspend fun flushAccumulatedUsage() {
        val gSec = pendingGeminiSec
        val fSec = pendingFallbackSec
        pendingGeminiSec = 0L
        pendingFallbackSec = 0L
        lastUsageFlushAtMs = nowMsProvider()
        if (gSec > 0L || fSec > 0L) {
            onRecordUsageDelta(gSec, fSec, false, 0, 0, 0, lastGeminiRttMs, lastFallbackRttMs)
        }
    }

    suspend fun sendTextTurn(text: String) {
        if (text.isBlank()) return
        contextManager.recordUserTurn(text, acknowledgedImmediately = false)
        when (_hudState.value.activeEngine) {
            ActiveVoiceEngine.GEMINI_LIVE -> primaryEngine.sendTextTurn(text)
            ActiveVoiceEngine.FALLBACK_PIPELINE -> fallbackEngine.sendTextTurn(text)
            ActiveVoiceEngine.NONE -> Unit
        }
    }

    suspend fun sendImageFrame(jpegBytes: ByteArray) {
        if (_hudState.value.activeEngine == ActiveVoiceEngine.GEMINI_LIVE) {
            primaryEngine.sendImageFrame(jpegBytes)
        }
    }

    fun setMicrophoneMuted(muted: Boolean) {
        primaryEngine.setMicrophoneMuted(muted)
        fallbackEngine.setMicrophoneMuted(muted)
        _isMicMuted.value = muted
    }

    suspend fun stopSession() {
        transitionMutex.withLock {
            stopEnginesInternal()
        }
    }

    private suspend fun stopEnginesInternal() {
        sessionWanted = false
        primaryReconnecting = false
        goAwayPrepareJob?.cancel()
        goAwayPrepareJob = null
        probeJob?.cancel()
        probeJob = null
        timerJob?.cancel()
        timerJob = null

        flushAccumulatedUsage()
        val totalSessionSec = sessionGeminiSec + sessionFallbackSec
        if (totalSessionSec > 0L) {
            val (gCost, fCost) = computeSessionCostUsd(sessionGeminiSec, sessionFallbackSec, limitsProvider())
            onRecordSessionSummary(totalSessionSec, gCost + fCost)
        }
        sessionGeminiSec = 0L
        sessionFallbackSec = 0L

        runCatching { primaryEngine.stopLiveSession() }
        runCatching { fallbackEngine.stopLiveSession() }
        contextManager.finalizeAssistantTurn(interrupted = false)

        _isMicMuted.value = false
        _isSessionActive.value = false
        _incomingAudioLevel.value = 0f
        _outgoingAudioLevel.value = 0f
        _sphereState.value = SphereState.READY
        _hudState.value = HybridCallHudState(
            activeEngine = ActiveVoiceEngine.NONE,
            connectionState = HybridConnectionState.IDLE,
            statusTextAr = "تم إنهاء المكالمة"
        )
    }

    fun updateActivePersonaSettings(conversationId: String, settings: NovaSettingsState) {
        activeSettings = settings
        contextManager.updateSettings(conversationId, settings)
    }

    companion object {
        fun computeSessionCostUsd(
            geminiSeconds: Long,
            fallbackSeconds: Long,
            limits: HybridUsageLimits
        ): Pair<Double, Double> {
            val gCost = (geminiSeconds / 60.0) * limits.geminiLiveCostPerMinuteUsd
            val fCost = (fallbackSeconds / 60.0) * limits.fallbackCostPerMinuteUsd
            return gCost to fCost
        }

        fun formatCallDuration(seconds: Long): String {
            val mins = seconds / 60L
            val secs = seconds % 60L
            return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        }
    }
}
