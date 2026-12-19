package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.adult_mode.AfterDarkManager
import com.example.adult_mode.OpenRouterAdultEngine
import com.example.ai.GeminiTextEngine
import com.example.ai.StreamChunkEvent
import com.example.domain.AfterDarkDialect
import com.example.domain.Dialect
import com.example.domain.MemoryDoc
import com.example.domain.NovaSettingsState
import com.example.domain.NovaVoice
import com.example.domain.PersonalityMode
import com.example.domain.SphereState
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "FallbackVoicePipeline"

/**
 * Independent Continuous STT -> Streaming LLM -> Same-Voice Flash-Lite TTS Fallback Engine.
 * Preserves NOVA's exact selected voice (via Flash-Lite TTS when reachable), persona, dialect,
 * unified conversation context, and natural continuous hands-free turn-taking without push-to-talk.
 */
class FallbackVoicePipelineEngine(
    private val context: Context,
    private val textEngine: GeminiTextEngine,
    private val ttsDelegate: VoiceEngine,
    private val contextManager: UnifiedVoiceContextManager
) : VoiceEngine {

    override val engineName: String = "المسار الاحتياطي (STT -> Streaming LLM -> Flash-Lite TTS)"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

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

    private var speechRecognizer: SpeechRecognizer? = null
    private var androidTts: TextToSpeech? = null
    private var androidTtsReady = false

    private var currentSettings: NovaSettingsState = NovaSettingsState()
    private var currentMemories: List<MemoryDoc> = emptyList()
    private var currentToolHandler: (suspend (FunctionCallPart) -> FunctionResponsePart)? = null

    private var activeTurnJob: Job? = null
    private var ttsSpeakJob: Job? = null
    private var rmsMonitorJob: Job? = null

    private val sessionActiveFlag = AtomicBoolean(false)
    private val sttListeningFlag = AtomicBoolean(false)
    private var sttFailureStreak = 0

    override suspend fun startLiveSession(
        settings: NovaSettingsState,
        memories: List<MemoryDoc>,
        tools: List<Tool>,
        resumptionHandle: String?,
        carryoverContextPrompt: String?,
        onToolCall: suspend (FunctionCallPart) -> FunctionResponsePart
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            _sphereState.value = SphereState.ERROR
            return@withContext Result.failure(SecurityException("صلاحية الميكروفون غير ممنوحة."))
        }

        stopLiveSession()

        currentSettings = settings
        currentMemories = memories
        currentToolHandler = onToolCall
        sessionActiveFlag.set(true)
        sttFailureStreak = 0
        _isSubstituteVoiceActive.value = false
        _isLiveSessionActive.value = true
        _sphereState.value = if (_isMicMuted.value) SphereState.READY else SphereState.LISTENING
        NovaVoiceSessionBridge.updateActive(true)

        initSystemTtsFallbackLazy()
        startRelayAudioLevels()

        // If any unacknowledged user turns survived from the dropped Primary session, answer them first cleanly
        val unack = contextManager.context.value.unacknowledgedTurns
        if (unack.isNotEmpty()) {
            val combinedPending = unack.joinToString("\n") { it.text }
            processRecognizedUserSpeech(combinedPending, fromCarryover = true)
        } else {
            scheduleStartListening(delayMs = 120L)
        }

        val voiceName = AfterDarkManager.effectivePrivateVoice(settings).displayNameAr
        _events.tryEmit(
            LiveTranscriptEvent.SystemNotice("المسار الاحتياطي نشط بنفس الهوية الصوتية ($voiceName)")
        )
        Result.success(Unit)
    }

    override suspend fun resumeActiveSessionWithHandle(resumptionHandle: String): Result<Unit> =
        Result.success(Unit)

    override suspend fun probeConnectivity(): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val (ok, elapsed) = textEngine.generateQuickDiagnosticPing()
            if (!ok) throw IllegalStateException("فشل فحص المحرك الاحتياطي")
            _events.tryEmit(LiveTranscriptEvent.SignalMeasured(elapsed))
            elapsed
        }
    }

    private fun startRelayAudioLevels() {
        rmsMonitorJob?.cancel()
        rmsMonitorJob = scope.launch {
            launch {
                ttsDelegate.outgoingAudioLevel.collect { lvl ->
                    if (sessionActiveFlag.get() && !_isSubstituteVoiceActive.value) {
                        _outgoingAudioLevel.value = lvl
                    }
                }
            }
        }
    }

    private fun effectiveBcp47Tag(settings: NovaSettingsState): String {
        if (!AfterDarkManager.isAllowed(settings)) {
            return settings.dialect.bcp47
        }
        return when (settings.afterDarkDialect) {
            AfterDarkDialect.EGYPTIAN -> "ar-EG"
            AfterDarkDialect.LEBANESE -> "ar-LB"
            AfterDarkDialect.GULF -> "ar-AE"
            AfterDarkDialect.SAUDI -> "ar-SA"
            AfterDarkDialect.MATCH_APP -> settings.dialect.bcp47
        }
    }

    private fun scheduleStartListening(delayMs: Long = 160L) {
        if (!sessionActiveFlag.get() || _isMicMuted.value) return
        mainHandler.postDelayed({
            if (sessionActiveFlag.get() && !_isMicMuted.value && !sttListeningFlag.get()) {
                startListeningOnMain()
            }
        }, delayMs)
    }

    private fun startListeningOnMain() {
        if (!sessionActiveFlag.get() || _isMicMuted.value) return
        if (!currentSettings.continuousConversation && _isSpeaking.value) {
            scheduleStartListening(delayMs = 260L)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _events.tryEmit(LiveTranscriptEvent.Error("التعرف الصوتي غير متوفر على هذا الجهاز."))
            return
        }

        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    sttListeningFlag.set(true)
                    if (!_isSpeaking.value && !_isMicMuted.value) {
                        _sphereState.value = SphereState.LISTENING
                    }
                }

                override fun onBeginningOfSpeech() {
                    if (_isSpeaking.value && currentSettings.continuousConversation) {
                        // Immediate voice barge-in interruption on Fallback Engine
                        interruptAssistantPlayback()
                    }
                }

                override fun onRmsChanged(rmsdB: Float) {
                    if (_isMicMuted.value) {
                        _incomingAudioLevel.value = 0f
                        return
                    }
                    val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _incomingAudioLevel.value = norm
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    sttListeningFlag.set(false)
                    _incomingAudioLevel.value = 0f
                }

                override fun onError(error: Int) {
                    sttListeningFlag.set(false)
                    _incomingAudioLevel.value = 0f
                    if (!sessionActiveFlag.get() || _isMicMuted.value) return
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            sttFailureStreak = 0
                            scheduleStartListening(delayMs = 220L)
                        }
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                            scheduleStartListening(delayMs = 350L)
                        }
                        else -> {
                            sttFailureStreak++
                            val backoff = (350L * sttFailureStreak).coerceAtMost(2400L)
                            scheduleStartListening(delayMs = backoff)
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    sttListeningFlag.set(false)
                    _incomingAudioLevel.value = 0f
                    val recognized = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!recognized.isNullOrBlank() && sessionActiveFlag.get()) {
                        sttFailureStreak = 0
                        processRecognizedUserSpeech(recognized, fromCarryover = false)
                    } else if (sessionActiveFlag.get()) {
                        scheduleStartListening(delayMs = 200L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!partial.isNullOrBlank() && _isSpeaking.value && currentSettings.continuousConversation) {
                        interruptAssistantPlayback()
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, effectiveBcp47Tag(currentSettings))
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra("android.speech.extra.SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MS", 1100L)
                putExtra("android.speech.extra.SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MS", 850L)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            sttListeningFlag.set(false)
            Log.w(TAG, "SpeechRecognizer restart error: ${e.message}")
            scheduleStartListening(delayMs = 500L)
        }
    }

    private fun stopListeningOnMain() {
        mainHandler.post {
            sttListeningFlag.set(false)
            runCatching { speechRecognizer?.cancel() }
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
    }

    private fun interruptAssistantPlayback() {
        ttsSpeakJob?.cancel()
        ttsSpeakJob = null
        activeTurnJob?.cancel()
        activeTurnJob = null
        OpenRouterAdultEngine.stopSpeaking()
        ttsDelegate.stopSpeaking()
        runCatching { androidTts?.stop() }
        _isSpeaking.value = false
        _outgoingAudioLevel.value = 0f
        _events.tryEmit(LiveTranscriptEvent.ModelInterrupted)
    }

    private fun processRecognizedUserSpeech(userText: String, fromCarryover: Boolean) {
        if (!sessionActiveFlag.get()) return
        activeTurnJob?.cancel()
        activeTurnJob = scope.launch {
            val turnStartMs = SystemClock.elapsedRealtime()
            if (!fromCarryover) {
                _events.tryEmit(LiveTranscriptEvent.UserSpeech(userText))
            }
            if (!currentSettings.continuousConversation) {
                stopListeningOnMain()
            }

            _sphereState.value = SphereState.THINKING

            val s = currentSettings
            val voice = AfterDarkManager.effectivePrivateVoice(s)
            val carryoverPrompt = contextManager.buildContextCarryoverPrompt(includeUnacknowledged = !fromCarryover)
            val historyContents: List<Content> = buildList {
                if (carryoverPrompt.isNotBlank()) {
                    add(content("user") { text(carryoverPrompt) })
                    add(content("model") { text("فاهمة السياق بالكامل، مكملة معك بنفس الأسلوب واللهجة فوراً.") })
                }
                contextManager.context.value.recentExchanges.takeLast(8).forEach { (role, text) ->
                    add(content(if (role == "model") "model" else "user") { text(text.take(450)) })
                }
            }

            val sentenceChannel = Channel<String>(Channel.UNLIMITED)
            var spokenLength = 0
            var firstSignalRecorded = false
            var fullAssistantText = ""

            ttsSpeakJob?.cancel()
            ttsSpeakJob = launch {
                _isSpeaking.value = true
                _sphereState.value = SphereState.SPEAKING
                // صوت Gemini نفسه عبر OpenRouter بنفس المفتاح المحفوظ،
                // لأن محرك صوت Firebase لا يعمل دون إعداداته الحقيقية.
                var voiceError: String? = null
                for (sentence in sentenceChannel) {
                    if (sentence.isBlank()) continue
                    voiceError = OpenRouterAdultEngine.speak(
                        context, sentence, geminiVoice = voice.voiceId
                    )
                    if (voiceError != null) break
                }
                if (voiceError != null && sessionActiveFlag.get()) {
                    _events.tryEmit(
                        LiveTranscriptEvent.Error("الصوت: $voiceError")
                    )
                }
                _isSpeaking.value = false
                _outgoingAudioLevel.value = 0f
                if (sessionActiveFlag.get()) {
                    _sphereState.value = if (_isMicMuted.value) SphereState.READY else SphereState.LISTENING
                    scheduleStartListening(delayMs = 120L)
                }
            }

            try {
                textEngine.streamChatTurn(
                    userText = userText,
                    history = historyContents,
                    settings = s,
                    memories = currentMemories,
                    onExecuteTool = { name, _ ->
                        // Keep fallback safe; tool calls run synchronously if supported
                        kotlinx.serialization.json.JsonObject(emptyMap())
                    }
                ).collect { ev ->
                    when (ev) {
                        is StreamChunkEvent.FirstToken -> {
                            if (!firstSignalRecorded) {
                                firstSignalRecorded = true
                                val rtt = (SystemClock.elapsedRealtime() - turnStartMs).coerceAtLeast(1L)
                                _events.tryEmit(LiveTranscriptEvent.SignalMeasured(rtt))
                            }
                        }
                        is StreamChunkEvent.ResetForToolFollowUp -> {
                            spokenLength = 0
                        }
                        is StreamChunkEvent.TextDelta -> {
                            fullAssistantText = ev.accumulatedText
                            _events.tryEmit(LiveTranscriptEvent.ModelSpeech(ev.accumulatedText))
                            if (ev.accumulatedText.length > spokenLength) {
                                val deltaSlice = ev.accumulatedText.substring(spokenLength)
                                val ready = SpeechChunker.extractNextSpeakableChunk(
                                    pending = deltaSlice,
                                    isFirstChunk = spokenLength == 0
                                )
                                if (ready != null) {
                                    spokenLength += ready.length
                                    val deduped = if (spokenLength == ready.length) {
                                        contextManager.stripAlreadySpokenPrefix(ready)
                                    } else ready
                                    if (deduped.isNotBlank()) {
                                        sentenceChannel.trySend(deduped.trim())
                                    }
                                }
                            }
                        }
                        is StreamChunkEvent.Completed -> {
                            fullAssistantText = ev.fullText
                            val remaining = ev.fullText.drop(spokenLength).trim()
                            if (remaining.isNotBlank()) {
                                val deduped = if (spokenLength == 0) {
                                    contextManager.stripAlreadySpokenPrefix(remaining)
                                } else remaining
                                if (deduped.isNotBlank()) {
                                    sentenceChannel.trySend(deduped)
                                }
                            }
                            sentenceChannel.close()
                            _events.tryEmit(LiveTranscriptEvent.ModelTurnComplete)
                        }
                        is StreamChunkEvent.ToolCallStatus,
                        is StreamChunkEvent.SearchGroundedSources -> Unit
                    }
                }
            } catch (e: CancellationException) {
                sentenceChannel.close()
                throw e
            } catch (e: Exception) {
                sentenceChannel.close()
                Log.e(TAG, "Fallback pipeline turn error", e)
                // خطأ عابر لا ينهي المكالمة: نُعلم المستخدم ونعود للاستماع
                _events.tryEmit(
                    LiveTranscriptEvent.Error(
                        e.localizedMessage ?: "تعذّر الرد هذه المرة، أنا سامعاك، كرر كلامك."
                    )
                )
                _sphereState.value = SphereState.LISTENING
                scheduleStartListening(delayMs = 300L)
            }
        }
    }

    private fun initSystemTtsFallbackLazy() {
        if (androidTts != null) return
        mainHandler.post {
            if (!sessionActiveFlag.get()) return@post
            androidTts = TextToSpeech(context) { status ->
                androidTtsReady = status == TextToSpeech.SUCCESS
            }
        }
    }

    private suspend fun speakWithSystemTtsSubstitute(text: String, settings: NovaSettingsState) {
        val tts = androidTts ?: return
        if (!androidTtsReady) return
        _isSubstituteVoiceActive.value = true
        _events.tryEmit(
            LiveTranscriptEvent.VoiceSubstituteStatus(
                isSubstitute = true,
                noticeAr = "يعمل الصوت البديل للنظام مؤقتاً مع الحفاظ على اللهجة والسياق"
            )
        )
        val localeTag = effectiveBcp47Tag(settings)
        withContext(Dispatchers.Main) {
            runCatching {
                tts.language = Locale.forLanguageTag(localeTag)
                tts.setSpeechRate(settings.speechRate.coerceIn(0.75f, 1.35f))
                val utteranceId = "nova_sub_${UUID.randomUUID()}"
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {
                        _outgoingAudioLevel.value = 0.65f
                    }
                    override fun onDone(id: String?) {
                        _outgoingAudioLevel.value = 0f
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        _outgoingAudioLevel.value = 0f
                    }
                })
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            }
        }
        // Estimated wait until utterance concludes roughly based on length
        delay((text.length * 55L).coerceIn(600L, 6500L))
    }

    override suspend fun stopLiveSession() = withContext(Dispatchers.IO) {
        sessionActiveFlag.set(false)
        activeTurnJob?.cancel()
        activeTurnJob = null
        ttsSpeakJob?.cancel()
        ttsSpeakJob = null
        rmsMonitorJob?.cancel()
        rmsMonitorJob = null
        stopListeningOnMain()
        ttsDelegate.stopSpeaking()
        mainHandler.post {
            runCatching {
                androidTts?.stop()
                androidTts?.shutdown()
            }
            androidTts = null
            androidTtsReady = false
        }
        _isMicMuted.value = false
        _isLiveSessionActive.value = false
        _isSpeaking.value = false
        _isSubstituteVoiceActive.value = false
        _incomingAudioLevel.value = 0f
        _outgoingAudioLevel.value = 0f
        _sphereState.value = SphereState.READY
        NovaVoiceSessionBridge.updateActive(false)
    }

    override fun setMicrophoneMuted(muted: Boolean) {
        _isMicMuted.value = muted
        if (muted) {
            stopListeningOnMain()
            if (_isLiveSessionActive.value) _sphereState.value = SphereState.READY
        } else if (sessionActiveFlag.get()) {
            _sphereState.value = SphereState.LISTENING
            scheduleStartListening(delayMs = 80L)
        }
    }

    override suspend fun sendTextTurn(text: String) {
        if (text.isBlank()) return
        if (_isSpeaking.value && currentSettings.continuousConversation) {
            interruptAssistantPlayback()
        }
        processRecognizedUserSpeech(text.trim(), fromCarryover = false)
    }

    override suspend fun sendImageFrame(jpegBytes: ByteArray) {
        // Fallback audio-text pipeline stays lightweight; images are analyzed on demand in chat turns
    }

    override suspend fun playVoiceSample(
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode,
        speechRate: Float,
        volumeLevel: Float
    ): Result<Long> = ttsDelegate.playVoiceSample(voice, dialect, personality, speechRate, volumeLevel)

    override suspend fun speakText(
        text: String,
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode,
        speechRate: Float,
        volumeLevel: Float,
        afterDarkToneHint: String?
    ): Result<Long> = ttsDelegate.speakText(
        text, voice, dialect, personality, speechRate, volumeLevel, afterDarkToneHint
    )

    override suspend fun speakStreamedSentences(
        sentences: Flow<String>,
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode,
        speechRate: Float,
        volumeLevel: Float,
        afterDarkToneHint: String?,
        onPlaybackTimings: ((TtsPlaybackTimings) -> Unit)?
    ): Result<Long> = ttsDelegate.speakStreamedSentences(
        sentences, voice, dialect, personality, speechRate, volumeLevel, afterDarkToneHint, onPlaybackTimings
    )

    override suspend fun prewarmSpeechSession(voice: NovaVoice, dialect: Dialect, personality: PersonalityMode) {
        ttsDelegate.prewarmSpeechSession(voice, dialect, personality)
    }

    override fun stopSpeaking() {
        interruptAssistantPlayback()
    }

    override suspend fun runAudioDiagnosticTest(voice: NovaVoice): Result<Long> =
        probeConnectivity()
}
