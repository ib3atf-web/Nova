package com.example

import com.example.domain.ActiveVoiceEngine
import com.example.domain.AfterDarkDialect
import com.example.domain.AfterDarkLevel
import com.example.domain.AfterDarkPersona
import com.example.domain.AfterDarkVocalStyle
import com.example.domain.Dialect
import com.example.domain.HybridConnectionState
import com.example.domain.HybridUsageLimits
import com.example.domain.HybridUsageSnapshot
import com.example.domain.MemoryDoc
import com.example.domain.NovaSettingsState
import com.example.domain.NovaVoice
import com.example.domain.PersonalityMode
import com.example.domain.SignalQuality
import com.example.domain.SphereState
import com.example.voice.HybridVoiceManager
import com.example.voice.LiveTranscriptEvent
import com.example.voice.TtsPlaybackTimings
import com.example.voice.UnifiedVoiceContextManager
import com.example.voice.VoiceEngine
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Tool
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HybridVoiceAcceptanceTest {

    private class ScriptedVoiceEngine(override val engineName: String) : VoiceEngine {
        private val _sphereState = MutableStateFlow(SphereState.READY)
        override val sphereState: StateFlow<SphereState> = _sphereState.asStateFlow()

        private val _incomingAudioLevel = MutableStateFlow(0f)
        override val incomingAudioLevel: StateFlow<Float> = _incomingAudioLevel.asStateFlow()

        private val _outgoingAudioLevel = MutableStateFlow(0f)
        override val outgoingAudioLevel: StateFlow<Float> = _outgoingAudioLevel.asStateFlow()

        private val _isLiveSessionActive = MutableStateFlow(false)
        override val isLiveSessionActive: StateFlow<Boolean> = _isLiveSessionActive.asStateFlow()

        private val _isSpeaking = MutableStateFlow(false)
        override val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

        private val _isMicMuted = MutableStateFlow(false)
        override val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

        private val _isSubstituteVoiceActive = MutableStateFlow(false)
        override val isSubstituteVoiceActive: StateFlow<Boolean> = _isSubstituteVoiceActive.asStateFlow()

        private val _events = MutableSharedFlow<LiveTranscriptEvent>(extraBufferCapacity = 64)
        override val events: SharedFlow<LiveTranscriptEvent> = _events.asSharedFlow()

        var startAttempts = 0
        var stopCalls = 0
        var resumeCalls = 0
        var probeCalls = 0
        var lastStartResumptionHandle: String? = null
        var lastCarryoverPrompt: String? = null
        var lastStartedSettings: NovaSettingsState? = null
        val sentTextTurns = mutableListOf<String>()

        var nextStartResults: ArrayDeque<Result<Unit>> = ArrayDeque()
        var nextResumeResult: Result<Unit> = Result.success(Unit)
        var nextProbeResults: ArrayDeque<Result<Long>> = ArrayDeque()

        override suspend fun startLiveSession(
            settings: NovaSettingsState,
            memories: List<MemoryDoc>,
            tools: List<Tool>,
            resumptionHandle: String?,
            carryoverContextPrompt: String?,
            onToolCall: suspend (FunctionCallPart) -> FunctionResponsePart
        ): Result<Unit> {
            startAttempts++
            lastStartedSettings = settings
            lastStartResumptionHandle = resumptionHandle
            lastCarryoverPrompt = carryoverContextPrompt
            val res = nextStartResults.removeFirstOrNull() ?: Result.success(Unit)
            if (res.isSuccess) {
                _isLiveSessionActive.value = true
                _sphereState.value = SphereState.LISTENING
            } else {
                _isLiveSessionActive.value = false
                _sphereState.value = SphereState.ERROR
            }
            return res
        }

        override suspend fun resumeActiveSessionWithHandle(resumptionHandle: String): Result<Unit> {
            resumeCalls++
            lastStartResumptionHandle = resumptionHandle
            return nextResumeResult
        }

        override suspend fun probeConnectivity(): Result<Long> {
            probeCalls++
            return nextProbeResults.removeFirstOrNull() ?: Result.success(320L)
        }

        override suspend fun stopLiveSession() {
            stopCalls++
            _isLiveSessionActive.value = false
            _isSpeaking.value = false
            _isMicMuted.value = false
            _sphereState.value = SphereState.READY
        }

        override fun setMicrophoneMuted(muted: Boolean) {
            _isMicMuted.value = muted
        }

        override suspend fun sendTextTurn(text: String) {
            sentTextTurns.add(text)
        }

        override suspend fun sendImageFrame(jpegBytes: ByteArray) = Unit

        override suspend fun playVoiceSample(
            voice: NovaVoice,
            dialect: Dialect,
            personality: PersonalityMode,
            speechRate: Float,
            volumeLevel: Float
        ): Result<Long> = Result.success(100L)

        override suspend fun speakText(
            text: String,
            voice: NovaVoice,
            dialect: Dialect,
            personality: PersonalityMode,
            speechRate: Float,
            volumeLevel: Float,
            afterDarkToneHint: String?
        ): Result<Long> = Result.success(120L)

        override suspend fun speakStreamedSentences(
            sentences: Flow<String>,
            voice: NovaVoice,
            dialect: Dialect,
            personality: PersonalityMode,
            speechRate: Float,
            volumeLevel: Float,
            afterDarkToneHint: String?,
            onPlaybackTimings: ((TtsPlaybackTimings) -> Unit)?
        ): Result<Long> = Result.success(120L)

        override suspend fun prewarmSpeechSession(
            voice: NovaVoice,
            dialect: Dialect,
            personality: PersonalityMode
        ) = Unit

        override fun stopSpeaking() {
            _isSpeaking.value = false
        }

        override suspend fun runAudioDiagnosticTest(voice: NovaVoice): Result<Long> = Result.success(150L)

        fun emitEvent(event: LiveTranscriptEvent) {
            _events.tryEmit(event)
        }

        fun setSpeaking(speaking: Boolean) {
            _isSpeaking.value = speaking
            _sphereState.value = if (speaking) SphereState.SPEAKING else SphereState.LISTENING
        }
    }

    @Test
    fun `normal live call starts on Gemini Live, tracks duration, handles mute and clean shutdown`() = runTest {
        val primary = ScriptedVoiceEngine("GeminiLive")
        val fallback = ScriptedVoiceEngine("Fallback")
        val ctxMgr = UnifiedVoiceContextManager()
        var limits = HybridUsageLimits()
        var snapshot = HybridUsageSnapshot()
        var lastRecordedSessionSec = 0L

        val manager = HybridVoiceManager(
            primaryEngine = primary,
            fallbackEngine = fallback,
            contextManager = ctxMgr,
            limitsProvider = { limits },
            usageProvider = { snapshot },
            onRecordUsageDelta = { gSec, fSec, newSess, rec, fail, recov, gRtt, fRtt ->
                snapshot = snapshot.copy(
                    geminiLiveSecondsToday = snapshot.geminiLiveSecondsToday + gSec,
                    fallbackSecondsToday = snapshot.fallbackSecondsToday + fSec,
                    sessionsCountToday = snapshot.sessionsCountToday + if (newSess) 1 else 0,
                    reconnectCountTotal = snapshot.reconnectCountTotal + rec,
                    failoverCountTotal = snapshot.failoverCountTotal + fail,
                    recoveryToPrimaryCount = snapshot.recoveryToPrimaryCount + recov,
                    geminiLastRttMs = gRtt ?: snapshot.geminiLastRttMs,
                    fallbackLastRttMs = fRtt ?: snapshot.fallbackLastRttMs
                )
            },
            onRecordSessionSummary = { totalSec, _ ->
                lastRecordedSessionSec = totalSec
            },
            scope = backgroundScope,
            nowMsProvider = { testScheduler.currentTime }
        )

        val settings = NovaSettingsState(dialect = Dialect.EGYPTIAN, voice = NovaVoice.AOEDE)
        val started = manager.startHybridSession(
            conversationId = "conv_1",
            settings = settings,
            memories = emptyList(),
            tools = emptyList(),
            onToolCall = { FunctionResponsePart(it.name, kotlinx.serialization.json.JsonObject(emptyMap())) }
        )
        assertTrue(started.isSuccess)
        runCurrent()

        assertEquals(ActiveVoiceEngine.GEMINI_LIVE, manager.hudState.value.activeEngine)
        assertEquals(HybridConnectionState.CONNECTED, manager.hudState.value.connectionState)
        assertTrue(manager.isSessionActive.value)
        assertEquals(1, primary.startAttempts)
        assertEquals(0, fallback.startAttempts)

        manager.setMicrophoneMuted(true)
        assertTrue(manager.isMicMuted.value)
        assertTrue(primary.isMicMuted.value)

        // Advance virtual clock 16s to verify timer ticks and 15s flush
        advanceTimeBy(16_000L)
        runCurrent()
        assertTrue(manager.hudState.value.callDurationSec >= 15L)
        assertTrue(snapshot.geminiLiveSecondsToday >= 15L)

        manager.stopSession()
        runCurrent()
        assertFalse(manager.isSessionActive.value)
        assertFalse(manager.isMicMuted.value)
        assertEquals(ActiveVoiceEngine.NONE, manager.hudState.value.activeEngine)
        assertTrue(lastRecordedSessionSec >= 16L)
    }

    @Test
    fun `proactive GoAway uses latest resumption handle and updates unified context seamlessly`() = runTest {
        val primary = ScriptedVoiceEngine("GeminiLive")
        val fallback = ScriptedVoiceEngine("Fallback")
        val ctxMgr = UnifiedVoiceContextManager()
        var snapshot = HybridUsageSnapshot()

        val manager = HybridVoiceManager(
            primaryEngine = primary,
            fallbackEngine = fallback,
            contextManager = ctxMgr,
            limitsProvider = { HybridUsageLimits() },
            usageProvider = { snapshot },
            onRecordUsageDelta = { _, _, _, rec, _, _, _, _ ->
                snapshot = snapshot.copy(reconnectCountTotal = snapshot.reconnectCountTotal + rec)
            },
            scope = backgroundScope,
            nowMsProvider = { testScheduler.currentTime }
        )

        manager.startHybridSession(
            conversationId = "conv_goaway",
            settings = NovaSettingsState(dialect = Dialect.LEBANESE),
            memories = emptyList(),
            tools = emptyList(),
            onToolCall = { FunctionResponsePart(it.name, kotlinx.serialization.json.JsonObject(emptyMap())) }
        )
        runCurrent()

        primary.emitEvent(LiveTranscriptEvent.UserSpeech("بدي اسألك عن السفر"))
        primary.emitEvent(
            LiveTranscriptEvent.ResumptionTokenUpdated(
                handle = "resume_token_xyz_99",
                resumable = true,
                lastConsumedClientIndex = 1
            )
        )
        runCurrent()

        assertEquals("resume_token_xyz_99", ctxMgr.context.value.resumptionHandle)
        assertTrue(ctxMgr.context.value.unacknowledgedTurns.isEmpty())

        // Trigger server GoAway with 6 seconds remaining
        primary.emitEvent(LiveTranscriptEvent.GoAwayReceived(timeLeftMs = 6_000L))
        runCurrent()
        assertEquals(HybridConnectionState.RECONNECTING, manager.hudState.value.connectionState)

        // Safe lead time (~2.5s) elapses -> resumeActiveSessionWithHandle called
        advanceTimeBy(3_000L)
        runCurrent()
        assertEquals(1, primary.resumeCalls)
        assertEquals("resume_token_xyz_99", primary.lastStartResumptionHandle)
        assertEquals(HybridConnectionState.CONNECTED, manager.hudState.value.connectionState)
        assertEquals(ActiveVoiceEngine.GEMINI_LIVE, manager.hudState.value.activeEngine)
        assertEquals(1, snapshot.reconnectCountTotal)
    }

    @Test
    fun `bounded primary retries fail over cleanly to fallback engine preserving persona, dialect, and pending user turns`() = runTest {
        val primary = ScriptedVoiceEngine("GeminiLive")
        val fallback = ScriptedVoiceEngine("Fallback")
        val ctxMgr = UnifiedVoiceContextManager()
        var snapshot = HybridUsageSnapshot()

        val manager = HybridVoiceManager(
            primaryEngine = primary,
            fallbackEngine = fallback,
            contextManager = ctxMgr,
            limitsProvider = { HybridUsageLimits(allowBackgroundPrimaryProbe = false) },
            usageProvider = { snapshot },
            onRecordUsageDelta = { _, _, _, rec, fail, _, _, _ ->
                snapshot = snapshot.copy(
                    reconnectCountTotal = snapshot.reconnectCountTotal + rec,
                    failoverCountTotal = snapshot.failoverCountTotal + fail
                )
            },
            scope = backgroundScope,
            nowMsProvider = { testScheduler.currentTime }
        )

        val privateSettings = NovaSettingsState(
            voice = NovaVoice.VINDEMIATRIX,
            ageVerified = true,
            afterDarkEnabled = true,
            afterDarkLevel = AfterDarkLevel.BOLD,
            afterDarkPersona = AfterDarkPersona.LEBANESE_CHIC,
            afterDarkDialect = AfterDarkDialect.SAUDI,
            afterDarkVocalStyle = AfterDarkVocalStyle.PLAYFUL_TEASING
        )

        // Initial start succeeds; next 2 reconnect attempts fail
        primary.nextStartResults = ArrayDeque(
            listOf(
                Result.success(Unit),
                Result.failure(IllegalStateException("Network drop 1")),
                Result.failure(IllegalStateException("Network drop 2"))
            )
        )

        manager.startHybridSession(
            conversationId = "conv_failover",
            settings = privateSettings,
            memories = emptyList(),
            tools = emptyList(),
            onToolCall = { FunctionResponsePart(it.name, kotlinx.serialization.json.JsonObject(emptyMap())) }
        )
        runCurrent()

        // User spoke right as socket dropped before server replied
        primary.emitEvent(LiveTranscriptEvent.UserSpeech("كمل معي هذا الموضوع المهم"))
        primary.emitEvent(LiveTranscriptEvent.SessionDropped("انقطع الاتصال بالشبكة", isNonTransientConfigError = false))
        runCurrent()

        // Bounded retries take 350ms + 950ms -> total <= 1500ms, never infinite loop
        advanceTimeBy(1_600L)
        runCurrent()

        // Initial start (1) + max 2 reconnect retries = 3 total primary attempts
        assertEquals(3, primary.startAttempts)
        assertEquals(1, fallback.startAttempts)
        assertEquals(ActiveVoiceEngine.FALLBACK_PIPELINE, manager.hudState.value.activeEngine)
        assertEquals(HybridConnectionState.FALLBACK_ACTIVE, manager.hudState.value.connectionState)
        assertEquals(1, snapshot.failoverCountTotal)

        // Verify unified context carryover reached Fallback intact
        val carryover = fallback.lastCarryoverPrompt.orEmpty()
        assertTrue(carryover.contains(AfterDarkPersona.LEBANESE_CHIC.labelAr))
        assertTrue(carryover.contains(AfterDarkDialect.SAUDI.labelAr))
        assertTrue(carryover.contains("كمل معي هذا الموضوع المهم"))
    }

    @Test
    fun `mid-sentence protection waits for boundary and strips already-spoken sentences`() = runTest {
        val ctxMgr = UnifiedVoiceContextManager()
        ctxMgr.appendAssistantDelta("أهلاً يا صديقي. السماء صافية اليوم. سأخبرك بالتفاصيل الآن")
        // Completed sentences before interruption are recorded
        val candidateDuplicate = "أهلاً يا صديقي. السماء صافية اليوم. الخطوة القادمة هي تجهيز الحقيبة."
        val deduped = ctxMgr.stripAlreadySpokenPrefix(candidateDuplicate)
        assertEquals("الخطوة القادمة هي تجهيز الحقيبة.", deduped)

        // Also test manager waits while engine is mid-sentence before switching over
        val primary = ScriptedVoiceEngine("GeminiLive")
        val fallback = ScriptedVoiceEngine("Fallback")
        primary.nextStartResults = ArrayDeque(
            listOf(
                Result.success(Unit),
                Result.failure(IllegalStateException("drop 1")),
                Result.failure(IllegalStateException("drop 2"))
            )
        )
        val manager = HybridVoiceManager(
            primaryEngine = primary,
            fallbackEngine = fallback,
            contextManager = ctxMgr,
            limitsProvider = { HybridUsageLimits(allowBackgroundPrimaryProbe = false) },
            usageProvider = { HybridUsageSnapshot() },
            onRecordUsageDelta = { _, _, _, _, _, _, _, _ -> },
            scope = backgroundScope,
            nowMsProvider = { testScheduler.currentTime }
        )
        manager.startHybridSession(
            conversationId = "conv_mid",
            settings = NovaSettingsState(),
            memories = emptyList(),
            tools = emptyList(),
            onToolCall = { FunctionResponsePart(it.name, kotlinx.serialization.json.JsonObject(emptyMap())) }
        )
        runCurrent()

        primary.setSpeaking(true)
        primary.emitEvent(LiveTranscriptEvent.SessionDropped("drop", isNonTransientConfigError = false))
        advanceTimeBy(300L)
        runCurrent()
        // Should still be on Primary waiting cleanly at sentence boundary, not cutting mid-word
        assertEquals(0, fallback.startAttempts)

        primary.setSpeaking(false)
        advanceTimeBy(1_700L)
        runCurrent()
        assertEquals(1, fallback.startAttempts)
        assertEquals(ActiveVoiceEngine.FALLBACK_PIPELINE, manager.hudState.value.activeEngine)
    }

    @Test
    fun `background primary probe recovers smoothly from fallback back to Gemini Live`() = runTest {
        val primary = ScriptedVoiceEngine("GeminiLive")
        val fallback = ScriptedVoiceEngine("Fallback")
        val ctxMgr = UnifiedVoiceContextManager()
        var snapshot = HybridUsageSnapshot()

        // First primary attempt fails so call opens on fallback
        primary.nextStartResults = ArrayDeque(
            listOf(
                Result.failure(IllegalStateException("Temporary Live outage")),
                Result.success(Unit)
            )
        )
        // First probe fails, second probe succeeds with 240ms RTT
        primary.nextProbeResults = ArrayDeque(
            listOf(
                Result.failure(IllegalStateException("Still down")),
                Result.success(240L)
            )
        )

        val manager = HybridVoiceManager(
            primaryEngine = primary,
            fallbackEngine = fallback,
            contextManager = ctxMgr,
            limitsProvider = { HybridUsageLimits(allowBackgroundPrimaryProbe = true, primaryProbeIntervalSec = 20) },
            usageProvider = { snapshot },
            onRecordUsageDelta = { _, _, _, _, fail, recov, gRtt, _ ->
                snapshot = snapshot.copy(
                    failoverCountTotal = snapshot.failoverCountTotal + fail,
                    recoveryToPrimaryCount = snapshot.recoveryToPrimaryCount + recov,
                    geminiLastRttMs = gRtt ?: snapshot.geminiLastRttMs
                )
            },
            scope = backgroundScope,
            nowMsProvider = { testScheduler.currentTime }
        )

        manager.startHybridSession(
            conversationId = "conv_recover",
            settings = NovaSettingsState(),
            memories = emptyList(),
            tools = emptyList(),
            onToolCall = { FunctionResponsePart(it.name, kotlinx.serialization.json.JsonObject(emptyMap())) }
        )
        runCurrent()
        assertEquals(ActiveVoiceEngine.FALLBACK_PIPELINE, manager.hudState.value.activeEngine)

        // Probe 1 at 20s fails -> stays on fallback
        advanceTimeBy(20_500L)
        runCurrent()
        assertEquals(1, primary.probeCalls)
        assertEquals(ActiveVoiceEngine.FALLBACK_PIPELINE, manager.hudState.value.activeEngine)

        // Probe 2 at 40s succeeds -> recovers seamlessly back to Primary
        advanceTimeBy(20_500L)
        runCurrent()
        assertEquals(2, primary.probeCalls)
        assertEquals(ActiveVoiceEngine.GEMINI_LIVE, manager.hudState.value.activeEngine)
        assertEquals(HybridConnectionState.CONNECTED, manager.hudState.value.connectionState)
        assertEquals(1, snapshot.recoveryToPrimaryCount)
        assertEquals(240L, snapshot.geminiLastRttMs)
    }

    @Test
    fun `daily session cap, monthly spend cap, and voice substitute status are enforced accurately`() = runTest {
        val primary = ScriptedVoiceEngine("GeminiLive")
        val fallback = ScriptedVoiceEngine("Fallback")
        val ctxMgr = UnifiedVoiceContextManager()

        var limits = HybridUsageLimits(maxSessionsPerDay = 3, maxMonthlyCostUsd = 1.0f)
        var usage = HybridUsageSnapshot(sessionsCountToday = 3)

        // Daily limit reached
        val manager = HybridVoiceManager(
            primaryEngine = primary,
            fallbackEngine = fallback,
            contextManager = ctxMgr,
            limitsProvider = { limits },
            usageProvider = { usage },
            onRecordUsageDelta = { _, _, _, _, _, _, _, _ -> },
            scope = backgroundScope,
            nowMsProvider = { testScheduler.currentTime }
        )

        val blockedDaily = manager.startHybridSession(
            conversationId = "c_day",
            settings = NovaSettingsState(),
            memories = emptyList(),
            tools = emptyList(),
            onToolCall = { FunctionResponsePart(it.name, kotlinx.serialization.json.JsonObject(emptyMap())) }
        )
        assertTrue(blockedDaily.isFailure)
        assertEquals(HybridConnectionState.LIMIT_REACHED, manager.hudState.value.connectionState)
        assertEquals(0, primary.startAttempts)

        // Monthly cost limit reached
        usage = HybridUsageSnapshot(sessionsCountToday = 1, geminiLiveEstCostUsdMonth = 0.70, fallbackEstCostUsdMonth = 0.35)
        val blockedCost = manager.startHybridSession(
            conversationId = "c_cost",
            settings = NovaSettingsState(),
            memories = emptyList(),
            tools = emptyList(),
            onToolCall = { FunctionResponsePart(it.name, kotlinx.serialization.json.JsonObject(emptyMap())) }
        )
        assertTrue(blockedCost.isFailure)
        assertEquals(HybridConnectionState.LIMIT_REACHED, manager.hudState.value.connectionState)

        // Valid session measures RTT -> SignalQuality + substitute notice propagates transparently
        limits = HybridUsageLimits(maxSessionsPerDay = 0, maxMonthlyCostUsd = 0f)
        usage = HybridUsageSnapshot()
        val ok = manager.startHybridSession(
            conversationId = "c_ok",
            settings = NovaSettingsState(),
            memories = emptyList(),
            tools = emptyList(),
            onToolCall = { FunctionResponsePart(it.name, kotlinx.serialization.json.JsonObject(emptyMap())) }
        )
        assertTrue(ok.isSuccess)
        runCurrent()

        primary.emitEvent(LiveTranscriptEvent.SignalMeasured(rttMs = 380L))
        primary.emitEvent(LiveTranscriptEvent.VoiceSubstituteStatus(isSubstitute = true, noticeAr = "الصوت البديل نشط مؤقتاً"))
        runCurrent()

        assertEquals(SignalQuality.EXCELLENT, manager.hudState.value.signalQuality)
        assertTrue(manager.hudState.value.isUsingSubstituteVoice)
        assertNotNull(manager.hudState.value.substituteVoiceNoticeAr)

        // Cost formula verification
        val (gCost, fCost) = HybridVoiceManager.computeSessionCostUsd(120L, 60L, HybridUsageLimits())
        assertEquals(0.030, gCost, 0.0001)
        assertEquals(0.004, fCost, 0.0001)
        assertEquals("02:05", HybridVoiceManager.formatCallDuration(125L))

        manager.stopSession()
        runCurrent()
        assertNull(manager.hudState.value.substituteVoiceNoticeAr)
    }
}
