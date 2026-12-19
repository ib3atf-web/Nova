package com.example.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.adult_mode.AfterDarkManager
import com.example.domain.Dialect
import com.example.domain.MemoryDoc
import com.example.domain.NovaSettingsState
import com.example.domain.NovaVoice
import com.example.domain.PersonalityMode
import com.example.domain.SphereState
import com.example.personality.NovaPersonaEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ActivityDetectionConfig
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.ContextWindowCompressionConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerGoAway
import com.google.firebase.ai.type.LiveServerSetupComplete
import com.google.firebase.ai.type.LiveServerToolCall
import com.google.firebase.ai.type.LiveServerToolCallCancellation
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.LiveSessionResumptionUpdate
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.RealtimeInputConfig
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SessionResumptionConfig
import com.google.firebase.ai.type.SlidingWindow
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.realtimeInputConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt

private const val TAG = "GeminiLiveVoiceEngine"
private const val PRIMARY_LIVE_MODEL = "gemini-3.1-flash-live-preview"
private const val FALLBACK_LIVE_MODEL = "gemini-2.5-flash-native-audio-preview-12-2025"
private const val PRIMARY_TTS_MODEL = "gemini-3.8-flash-lite-tts"
private const val FALLBACK_TTS_MODEL = "gemini-3.8-flash-tts"

private const val LIVE_INPUT_SAMPLE_RATE = 16000
private const val LIVE_OUTPUT_SAMPLE_RATE = 24000
private const val CONTEXT_TRIGGER_TOKENS = 24_000
private const val CONTEXT_SLIDING_TARGET_TOKENS = 12_000

object NovaVoiceSessionBridge {
    private val _isLiveOrSpeaking = MutableStateFlow(false)
    val isLiveOrSpeaking: StateFlow<Boolean> = _isLiveOrSpeaking.asStateFlow()

    fun updateActive(active: Boolean) {
        _isLiveOrSpeaking.value = active
    }
}

@OptIn(PublicPreviewAPI::class)
class GeminiLiveVoiceEngine(
    private val context: Context
) : VoiceEngine {

    override val engineName: String = "Gemini Live ($PRIMARY_LIVE_MODEL) + Flash-Lite TTS ($PRIMARY_TTS_MODEL)"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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

    @Volatile
    private var activeSession: LiveSession? = null

    @Volatile
    private var liveAudioRecord: AudioRecord? = null

    @Volatile
    private var liveAudioTrack: AudioTrack? = null

    private var aecEffect: AcousticEchoCanceler? = null
    private var nsEffect: NoiseSuppressor? = null

    private var micStreamJob: Job? = null
    private var receiveStreamJob: Job? = null
    private var envelopeDecayJob: Job? = null
    private val inFlightToolJobs = ConcurrentHashMap<String, Job>()

    private val intentionalStop = AtomicBoolean(false)
    private val sessionLock = Mutex()

    private var lastUserVoiceActivityMs: Long = 0L
    private var lastModelVoiceActivityMs: Long = 0L
    private var awaitingFirstTurnResponse = false

    private val ttsModelCache = ConcurrentHashMap<String, GenerativeModel>()
    private val ttsMutex = Mutex()
    private val playbackEpoch = AtomicLong(0L)

    @Volatile
    private var activeSpeechTrack: AudioTrack? = null

    @Volatile
    private var activeSpeechSession: LiveSession? = null

    private fun updateBridgeState() {
        NovaVoiceSessionBridge.updateActive(_isLiveSessionActive.value || _isSpeaking.value)
    }

    private fun getOrCreateTtsModel(modelName: String, voice: NovaVoice): GenerativeModel {
        val key = "${modelName}_${voice.voiceId}"
        return ttsModelCache.getOrPut(key) {
            if (ttsModelCache.size > 24) ttsModelCache.clear()
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(voice = Voice(voice.voiceId))
                }
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun configureVoiceCommunicationAudio(enable: Boolean) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        try {
            if (enable) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
                val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                val hasExternalHeadset = devices.any { dev ->
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        dev.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
                if (!hasExternalHeadset) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val speaker = am.availableCommunicationDevices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                        }
                        if (speaker != null) am.setCommunicationDevice(speaker)
                    } else {
                        am.isSpeakerphoneOn = true
                    }
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    am.clearCommunicationDevice()
                } else {
                    am.isSpeakerphoneOn = false
                }
                am.mode = AudioManager.MODE_NORMAL
            }
        } catch (e: Exception) {
            Log.w(TAG, "AudioManager routing warning: ${e.message}")
        }
    }

    private fun buildLiveModel(
        modelName: String,
        voiceId: String,
        systemPrompt: String,
        tools: List<Tool>? = null,
        includeTranscription: Boolean = true,
        allowInterruptions: Boolean = true
    ) = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
        modelName = modelName,
        generationConfig = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            speechConfig = SpeechConfig(voice = Voice(voiceId))
            if (includeTranscription) {
                inputAudioTranscription = AudioTranscriptionConfig()
                outputAudioTranscription = AudioTranscriptionConfig()
            }
            // Official context window compression for sustained long live calls
            contextWindowCompression = ContextWindowCompressionConfig(
                triggerTokens = CONTEXT_TRIGGER_TOKENS,
                slidingWindow = SlidingWindow(targetTokens = CONTEXT_SLIDING_TARGET_TOKENS)
            )
            realtimeInputConfig = realtimeInputConfig {
                activityHandling = if (allowInterruptions) {
                    RealtimeInputConfig.ActivityHandling.INTERRUPT
                } else {
                    RealtimeInputConfig.ActivityHandling.NO_INTERRUPT
                }
                automaticActivityDetection = ActivityDetectionConfig.builder()
                    .setStartSensitivity(ActivityDetectionConfig.Sensitivity.HIGH)
                    .setEndSensitivity(ActivityDetectionConfig.Sensitivity.LOW)
                    .setSilenceDurationMs(550)
                    .build()
            }
        },
        systemInstruction = content { text(systemPrompt) },
        tools = tools
    )

    private suspend fun connectWithLiveFallback(
        voiceId: String,
        systemPrompt: String,
        tools: List<Tool>? = null,
        includeTranscription: Boolean = false,
        allowInterruptions: Boolean = false,
        resumptionHandle: String? = null
    ): LiveSession {
        val resumptionCfg = if (!resumptionHandle.isNullOrBlank()) {
            SessionResumptionConfig(resumptionHandle)
        } else {
            SessionResumptionConfig()
        }

        val buildAndConnect: suspend (String, SessionResumptionConfig) -> LiveSession = { modelName, cfg ->
            val liveModel = buildLiveModel(
                modelName = modelName,
                voiceId = voiceId,
                systemPrompt = systemPrompt,
                tools = tools,
                includeTranscription = includeTranscription,
                allowInterruptions = allowInterruptions
            )
            withTimeout(9_500L) { liveModel.connect(cfg) }
        }

        return try {
            buildAndConnect(PRIMARY_LIVE_MODEL, resumptionCfg)
        } catch (e: CancellationException) {
            throw e
        } catch (firstErr: Exception) {
            if (!resumptionHandle.isNullOrBlank()) {
                Log.w(TAG, "Resumption with handle failed on primary, retrying clean primary connect: ${firstErr.message}")
                try {
                    return buildAndConnect(PRIMARY_LIVE_MODEL, SessionResumptionConfig())
                } catch (e: CancellationException) {
                    throw e
                } catch (secondErr: Exception) {
                    Log.w(TAG, "Primary Live unavailable ($PRIMARY_LIVE_MODEL), trying $FALLBACK_LIVE_MODEL", secondErr)
                }
            } else {
                Log.w(TAG, "Primary Live connect retry once: ${firstErr.message}")
                try {
                    delay(220L)
                    return buildAndConnect(PRIMARY_LIVE_MODEL, SessionResumptionConfig())
                } catch (e: CancellationException) {
                    throw e
                } catch (retryErr: Exception) {
                    Log.w(TAG, "Primary Live model $PRIMARY_LIVE_MODEL unavailable, using $FALLBACK_LIVE_MODEL", retryErr)
                }
            }
            buildAndConnect(FALLBACK_LIVE_MODEL, SessionResumptionConfig())
        }
    }

    @SuppressLint("MissingPermission")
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

        stopSpeaking()
        stopLiveSession()

        sessionLock.withLock {
            intentionalStop.set(false)
            try {
                _sphereState.value = SphereState.THINKING
                configureVoiceCommunicationAudio(true)

                val baseSystemPrompt = NovaPersonaEngine.buildSystemInstruction(
                    settings = settings,
                    memories = memories,
                    isVoiceLive = true
                )
                val fullSystemPrompt = buildString {
                    append(baseSystemPrompt)
                    if (!carryoverContextPrompt.isNullOrBlank()) {
                        append("\n\n")
                        append(carryoverContextPrompt)
                    }
                }
                val resolvedVoice = AfterDarkManager.effectivePrivateVoice(settings)

                val connectStartMs = SystemClock.elapsedRealtime()
                val session = connectWithLiveFallback(
                    voiceId = resolvedVoice.voiceId,
                    systemPrompt = fullSystemPrompt,
                    tools = tools,
                    includeTranscription = true,
                    allowInterruptions = settings.continuousConversation,
                    resumptionHandle = resumptionHandle
                )
                val connectRttMs = (SystemClock.elapsedRealtime() - connectStartMs).coerceAtLeast(1L)
                _events.tryEmit(LiveTranscriptEvent.SignalMeasured(connectRttMs))

                initLiveAudioHardware()

                activeSession = session
                _isSubstituteVoiceActive.value = false
                _isLiveSessionActive.value = true
                _sphereState.value = if (_isMicMuted.value) SphereState.READY else SphereState.LISTENING
                updateBridgeState()

                startLiveAudioRecordLoop(session)
                startLiveReceiveLoop(session, onToolCall)
                startEnvelopeDecayMonitor()

                // If restoring from dropped session without valid server resumption handle, trigger carryover smoothly
                if (!carryoverContextPrompt.isNullOrBlank() && resumptionHandle.isNullOrBlank()) {
                    Log.i(TAG, "Seeded fresh live WebSocket with unified carryover context (${carryoverContextPrompt.length} chars)")
                }

                val isPrivateCallNotice = AfterDarkManager.isAllowed(settings)
                _events.tryEmit(
                    LiveTranscriptEvent.SystemNotice(
                        if (isPrivateCallNotice) {
                            "المحادثة الصوتية الخاصة نشطة (${settings.afterDarkPersona.labelAr})"
                        } else {
                            "المحادثة الصوتية المباشرة نشطة بصوت ${resolvedVoice.displayNameAr}"
                        }
                    )
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start Gemini Live session", e)
                cleanupLiveHardwareAndJobs()
                activeSession = null
                _isLiveSessionActive.value = false
                _sphereState.value = SphereState.ERROR
                updateBridgeState()
                _events.tryEmit(
                    LiveTranscriptEvent.Error(
                        e.localizedMessage ?: "تعذّر فتح جلسة الصوت المباشر."
                    )
                )
                Result.failure(e)
            }
        }
    }

    override suspend fun resumeActiveSessionWithHandle(resumptionHandle: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val current = activeSession
                ?: return@withContext Result.failure(IllegalStateException("لا توجد جلسة نشطة للاستئناف."))
            try {
                val rttStart = SystemClock.elapsedRealtime()
                withTimeout(8_000L) {
                    current.resumeSession(SessionResumptionConfig(resumptionHandle))
                }
                val rtt = (SystemClock.elapsedRealtime() - rttStart).coerceAtLeast(1L)
                _events.tryEmit(LiveTranscriptEvent.SignalMeasured(rtt))
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "In-place LiveSession.resumeSession failed: ${e.message}")
                Result.failure(e)
            }
        }

    override suspend fun probeConnectivity(): Result<Long> = withContext(Dispatchers.IO) {
        val start = SystemClock.elapsedRealtime()
        var probeSession: LiveSession? = null
        try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                modelName = PRIMARY_LIVE_MODEL,
                generationConfig = liveGenerationConfig {
                    responseModality = ResponseModality.AUDIO
                }
            )
            probeSession = withTimeout(5_500L) { model.connect() }
            val elapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
            _events.tryEmit(LiveTranscriptEvent.SignalMeasured(elapsed))
            Result.success(elapsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { probeSession?.close() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun initLiveAudioHardware() {
        releaseLiveAudioHardware()

        val recMinBuf = AudioRecord.getMinBufferSize(
            LIVE_INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = AudioRecord.Builder()
            .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(LIVE_INPUT_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                    .build()
            )
            .setBufferSizeInBytes((recMinBuf * 2).coerceAtLeast(4096))
            .build()

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            throw IllegalStateException("تعذّر تهيئة الميكروفون للصوت المباشر.")
        }

        if (AcousticEchoCanceler.isAvailable()) {
            aecEffect = runCatching {
                AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }
        if (NoiseSuppressor.isAvailable()) {
            nsEffect = runCatching {
                NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }

        val playMinBuf = AudioTrack.getMinBufferSize(
            LIVE_OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(LIVE_OUTPUT_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes((playMinBuf * 3).coerceAtLeast(16384))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        track.play()
        recorder.startRecording()
        liveAudioRecord = recorder
        liveAudioTrack = track
    }

    private fun startLiveAudioRecordLoop(session: LiveSession) {
        micStreamJob?.cancel()
        micStreamJob = scope.launch {
            val buffer = ByteArray(1024) // 32ms @ 16kHz 16-bit mono
            while (isActive && !intentionalStop.get() && activeSession === session) {
                val rec = liveAudioRecord ?: break
                val readBytes = try {
                    rec.read(buffer, 0, buffer.size)
                } catch (_: Exception) {
                    break
                }
                if (readBytes > 0) {
                    if (_isMicMuted.value) {
                        _incomingAudioLevel.value = 0f
                        delay(20L)
                        continue
                    }
                    val packet = buffer.copyOf(readBytes)
                    val rms = computePcm16Rms(packet)
                    _incomingAudioLevel.value = (_incomingAudioLevel.value * 0.45f + rms * 0.55f)
                    if (rms > 0.08f) {
                        lastUserVoiceActivityMs = SystemClock.elapsedRealtime()
                        awaitingFirstTurnResponse = true
                    }
                    try {
                        session.sendAudioRealtime(InlineData(packet, "audio/pcm"))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "sendAudioRealtime ended: ${e.message}")
                        break
                    }
                } else {
                    delay(10L)
                }
            }
        }
    }

    private fun startLiveReceiveLoop(
        session: LiveSession,
        onToolCall: suspend (FunctionCallPart) -> FunctionResponsePart
    ) {
        receiveStreamJob?.cancel()
        receiveStreamJob = scope.launch {
            try {
                session.receive().collect { message ->
                    if (!isActive || intentionalStop.get() || activeSession !== session) return@collect

                    when (message) {
                        is LiveSessionResumptionUpdate -> {
                            _events.tryEmit(
                                LiveTranscriptEvent.ResumptionTokenUpdated(
                                    handle = message.newHandle,
                                    resumable = message.resumable ?: false,
                                    lastConsumedClientIndex = message.lastConsumedClientMessageIndex
                                )
                            )
                        }

                        is LiveServerGoAway -> {
                            val msLeft = message.timeLeft?.inWholeMilliseconds ?: 15_000L
                            Log.i(TAG, "LiveServerGoAway received (timeLeft=${msLeft}ms)")
                            _events.tryEmit(LiveTranscriptEvent.GoAwayReceived(msLeft))
                        }

                        is LiveServerSetupComplete -> {
                            Log.d(TAG, "Gemini Live setup complete")
                        }

                        is LiveServerContent -> {
                            if (message.interrupted) {
                                flushLiveAudioPlaybackTrack()
                                _outgoingAudioLevel.value = 0f
                                _sphereState.value = if (_isMicMuted.value) SphereState.READY else SphereState.LISTENING
                                _events.tryEmit(LiveTranscriptEvent.ModelInterrupted)
                            }

                            message.inputTranscription?.text?.takeIf { it.isNotBlank() }?.let { userText ->
                                lastUserVoiceActivityMs = SystemClock.elapsedRealtime()
                                awaitingFirstTurnResponse = true
                                if (!_isMicMuted.value) {
                                    _sphereState.value = SphereState.LISTENING
                                }
                                _events.tryEmit(LiveTranscriptEvent.UserSpeech(userText))
                            }

                            message.outputTranscription?.text?.takeIf { it.isNotBlank() }?.let { modelText ->
                                markModelTurnLatencyIfAwaiting()
                                _sphereState.value = SphereState.SPEAKING
                                _events.tryEmit(LiveTranscriptEvent.ModelSpeech(modelText))
                            }

                            val audioParts = message.content?.parts?.filterIsInstance<InlineDataPart>().orEmpty()
                            if (audioParts.isNotEmpty()) {
                                markModelTurnLatencyIfAwaiting()
                                val track = liveAudioTrack
                                audioParts.forEach { part ->
                                    val pcm = part.inlineData
                                    if (pcm.isNotEmpty() && !intentionalStop.get()) {
                                        _sphereState.value = SphereState.SPEAKING
                                        _outgoingAudioLevel.value = computePcm16Rms(pcm)
                                        try {
                                            track?.write(pcm, 0, pcm.size)
                                        } catch (_: Exception) { }
                                    }
                                }
                            }

                            if (message.turnComplete) {
                                _outgoingAudioLevel.value = 0f
                                _sphereState.value = if (_isMicMuted.value) SphereState.READY else SphereState.LISTENING
                                _events.tryEmit(LiveTranscriptEvent.ModelTurnComplete)
                            }
                        }

                        is LiveServerToolCall -> {
                            val calls = message.functionCalls
                            if (calls.isNotEmpty()) {
                                _sphereState.value = SphereState.THINKING
                                val callBatchId = calls.mapNotNull { it.id }.joinToString(",")
                                    .ifBlank { "batch_${SystemClock.elapsedRealtime()}" }
                                val job = launch {
                                    try {
                                        val responses = calls.map { call -> onToolCall(call) }
                                        session.sendFunctionResponse(responses)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Log.w(TAG, "Tool response send warning: ${e.message}")
                                    } finally {
                                        inFlightToolJobs.remove(callBatchId)
                                    }
                                }
                                inFlightToolJobs[callBatchId] = job
                            }
                        }

                        is LiveServerToolCallCancellation -> {
                            message.functionIds.forEach { id ->
                                inFlightToolJobs.remove(id)?.cancel()
                            }
                        }
                    }
                }

                // If WebSocket stream closes without explicit stopLiveSession(), notify HybridVoiceManager
                if (!intentionalStop.get() && activeSession === session) {
                    Log.w(TAG, "Gemini Live WebSocket ended unexpectedly")
                    handleUnexpectedSocketDrop("انتهى اتصال الجلسة الصوتية بالخادم.", isConfigFatal = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!intentionalStop.get() && activeSession === session) {
                    val msg = e.localizedMessage ?: "انقطع اتصال Gemini Live."
                    val lower = msg.lowercase()
                    val fatal = "app check" in lower || "403" in lower || "401" in lower
                    Log.w(TAG, "Gemini Live receive failed: $msg", e)
                    handleUnexpectedSocketDrop(msg, isConfigFatal = fatal)
                }
            }
        }
    }

    private fun markModelTurnLatencyIfAwaiting() {
        val now = SystemClock.elapsedRealtime()
        lastModelVoiceActivityMs = now
        if (awaitingFirstTurnResponse && lastUserVoiceActivityMs > 0L) {
            awaitingFirstTurnResponse = false
            val rtt = (now - lastUserVoiceActivityMs).coerceIn(1L, 30_000L)
            _events.tryEmit(LiveTranscriptEvent.SignalMeasured(rtt))
        }
    }

    private fun flushLiveAudioPlaybackTrack() {
        val track = liveAudioTrack ?: return
        runCatching {
            track.pause()
            track.flush()
            track.play()
        }
    }

    private fun handleUnexpectedSocketDrop(reason: String, isConfigFatal: Boolean) {
        cleanupLiveHardwareAndJobs()
        runCatching { activeSession?.stopReceiving() }
        activeSession = null
        _isLiveSessionActive.value = false
        _incomingAudioLevel.value = 0f
        _outgoingAudioLevel.value = 0f
        _sphereState.value = SphereState.THINKING
        updateBridgeState()
        _events.tryEmit(LiveTranscriptEvent.SessionDropped(reason, isNonTransientConfigError = isConfigFatal))
    }

    private fun startEnvelopeDecayMonitor() {
        envelopeDecayJob?.cancel()
        envelopeDecayJob = scope.launch {
            while (isActive && _isLiveSessionActive.value) {
                val idleMs = SystemClock.elapsedRealtime() - lastModelVoiceActivityMs
                if (idleMs > 1100L && _sphereState.value == SphereState.SPEAKING) {
                    _outgoingAudioLevel.value = (_outgoingAudioLevel.value * 0.55f)
                    if (_outgoingAudioLevel.value < 0.03f) {
                        _outgoingAudioLevel.value = 0f
                        _sphereState.value = if (_isMicMuted.value) SphereState.READY else SphereState.LISTENING
                    }
                } else {
                    _incomingAudioLevel.value = _incomingAudioLevel.value * 0.85f
                }
                delay(70L)
            }
        }
    }

    private fun cleanupLiveHardwareAndJobs() {
        micStreamJob?.cancel()
        micStreamJob = null
        receiveStreamJob?.cancel()
        receiveStreamJob = null
        envelopeDecayJob?.cancel()
        envelopeDecayJob = null
        inFlightToolJobs.values.forEach { it.cancel() }
        inFlightToolJobs.clear()
        releaseLiveAudioHardware()
        configureVoiceCommunicationAudio(false)
    }

    private fun releaseLiveAudioHardware() {
        runCatching { aecEffect?.release() }
        aecEffect = null
        runCatching { nsEffect?.release() }
        nsEffect = null
        runCatching {
            liveAudioRecord?.stop()
            liveAudioRecord?.release()
        }
        liveAudioRecord = null
        runCatching {
            liveAudioTrack?.pause()
            liveAudioTrack?.flush()
            liveAudioTrack?.stop()
            liveAudioTrack?.release()
        }
        liveAudioTrack = null
    }

    override suspend fun stopLiveSession() = withContext(Dispatchers.IO) {
        sessionLock.withLock {
            intentionalStop.set(true)
            cleanupLiveHardwareAndJobs()
            runCatching { activeSession?.stopReceiving() }
            runCatching { activeSession?.close() }
            activeSession = null
            setMicrophoneMuted(false)
            _isLiveSessionActive.value = false
            _isSubstituteVoiceActive.value = false
            _incomingAudioLevel.value = 0f
            _outgoingAudioLevel.value = 0f
            _sphereState.value = SphereState.READY
            updateBridgeState()
        }
    }

    override fun setMicrophoneMuted(muted: Boolean) {
        _isMicMuted.value = muted
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.isMicrophoneMute = muted
        }
        if (_isLiveSessionActive.value) {
            _sphereState.value = if (muted) SphereState.READY else SphereState.LISTENING
        }
    }

    override suspend fun sendTextTurn(text: String) {
        val session = activeSession ?: return
        try {
            lastUserVoiceActivityMs = SystemClock.elapsedRealtime()
            awaitingFirstTurnResponse = true
            _sphereState.value = SphereState.THINKING
            session.send(text)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send text turn to LiveSession", e)
            _events.tryEmit(LiveTranscriptEvent.Error(e.localizedMessage ?: "تعذّر إرسال النص للجلسة الصوتية."))
        }
    }

    override suspend fun sendImageFrame(jpegBytes: ByteArray) {
        val session = activeSession ?: return
        try {
            session.send(
                content("user") {
                    part(InlineDataPart(jpegBytes, "image/jpeg"))
                }
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to stream image frame to LiveSession: ${e.message}")
        }
    }

    override suspend fun prewarmSpeechSession(
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode
    ) {
        withContext(Dispatchers.IO) {
            getOrCreateTtsModel(PRIMARY_TTS_MODEL, voice)
            getOrCreateTtsModel(FALLBACK_TTS_MODEL, voice)
        }
    }

    override fun stopSpeaking() {
        playbackEpoch.incrementAndGet()
        runCatching { activeSpeechSession?.stopReceiving() }
        runCatching {
            activeSpeechTrack?.pause()
            activeSpeechTrack?.flush()
            activeSpeechTrack?.stop()
            activeSpeechTrack?.release()
        }
        activeSpeechTrack = null
        _isSpeaking.value = false
        _outgoingAudioLevel.value = 0f
        if (!_isLiveSessionActive.value) {
            _sphereState.value = SphereState.READY
        }
        updateBridgeState()
    }

    override suspend fun playVoiceSample(
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode,
        speechRate: Float,
        volumeLevel: Float
    ): Result<Long> {
        val sampleText = when (dialect) {
            Dialect.LEBANESE -> "أهلاً، أنا نوفا بصوت ${voice.displayNameAr.substringBefore(" ")}. كيفك اليوم؟ شو حابب نعمل سوا؟"
            Dialect.MSA -> "أهلاً بك، أنا نوفا بصوت ${voice.displayNameAr.substringBefore(" ")}. يسعدني جداً التحدث معك اليوم."
            Dialect.EGYPTIAN -> "أهلاً بيك، أنا نوفا بصوت ${voice.displayNameAr.substringBefore(" ")}. عامل إيه النهارده؟"
            Dialect.GULF -> "يا هلا وغلا، أنا نوفا بصوت ${voice.displayNameAr.substringBefore(" ")}. شلونك اليوم؟"
            Dialect.ENGLISH -> "Hey there! I'm NOVA speaking with the ${voice.displayName} voice. How's your day going?"
        }
        return speakText(sampleText, voice, dialect, personality, speechRate, volumeLevel)
    }

    override suspend fun speakText(
        text: String,
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode,
        speechRate: Float,
        volumeLevel: Float,
        afterDarkToneHint: String?
    ): Result<Long> = speakStreamedSentences(
        sentences = flowOf(text),
        voice = voice,
        dialect = dialect,
        personality = personality,
        speechRate = speechRate,
        volumeLevel = volumeLevel,
        afterDarkToneHint = afterDarkToneHint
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
    ): Result<Long> = withContext(Dispatchers.IO) {
        stopSpeaking()
        val myEpoch = playbackEpoch.incrementAndGet()

        ttsMutex.withLock {
            if (playbackEpoch.get() != myEpoch) {
                return@withContext Result.success(0L)
            }
            val startMs = SystemClock.elapsedRealtime()
            var firstAudioElapsedMs: Long? = null
            var audioTrack: AudioTrack? = null

            try {
                if (!_isLiveSessionActive.value) {
                    configureVoiceCommunicationAudio(false)
                }

                val minBuf = AudioTrack.getMinBufferSize(
                    LIVE_OUTPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(LIVE_OUTPUT_SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes((minBuf * 4).coerceAtLeast(32768))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                audioTrack.setVolume(volumeLevel.coerceIn(0.15f, 1.0f))
                val clampedSpeed = speechRate.coerceIn(0.75f, 1.35f)
                runCatching {
                    audioTrack.playbackParams = PlaybackParams().setSpeed(clampedSpeed)
                }

                activeSpeechTrack = audioTrack
                _isSpeaking.value = true
                updateBridgeState()
                audioTrack.play()

                val styleLabel = buildAnchoredTtsStyle(voice, dialect, personality, afterDarkToneHint)
                val prefetchedQueue = Channel<Channel<ByteArray>>(capacity = 2)

                coroutineScope {
                    val producerJob = launch {
                        try {
                            sentences.collect { rawSentence ->
                                if (playbackEpoch.get() != myEpoch) return@collect
                                val clean = sanitizeForSpeech(rawSentence)
                                if (clean.isBlank()) return@collect

                                val pcmChannel = Channel<ByteArray>(Channel.UNLIMITED)
                                prefetchedQueue.send(pcmChannel)
                                launch {
                                    try {
                                        synthesizeSentenceIntoChannel(
                                            text = clean,
                                            style = styleLabel,
                                            voice = voice,
                                            dialect = dialect,
                                            personality = personality,
                                            pcmChannel = pcmChannel,
                                            myEpoch = myEpoch
                                        )
                                    } finally {
                                        pcmChannel.close()
                                    }
                                }
                            }
                        } finally {
                            prefetchedQueue.close()
                        }
                    }

                    for (pcmChannel in prefetchedQueue) {
                        for (pcm in pcmChannel) {
                            if (playbackEpoch.get() != myEpoch) break
                            if (pcm.isNotEmpty()) {
                                if (firstAudioElapsedMs == null) {
                                    firstAudioElapsedMs = SystemClock.elapsedRealtime()
                                }
                                _sphereState.value = SphereState.SPEAKING
                                _outgoingAudioLevel.value = computePcm16Rms(pcm)
                                audioTrack.write(pcm, 0, pcm.size)
                            }
                        }
                        if (playbackEpoch.get() != myEpoch) {
                            producerJob.cancel()
                            prefetchedQueue.close()
                            break
                        }
                    }
                    if (playbackEpoch.get() != myEpoch) {
                        producerJob.cancel()
                    } else {
                        producerJob.join()
                    }
                }

                val endMs = SystemClock.elapsedRealtime()
                val firstLatency = ((firstAudioElapsedMs ?: endMs) - startMs).coerceAtLeast(0L)
                firstAudioElapsedMs?.let { audioStart ->
                    onPlaybackTimings?.invoke(
                        TtsPlaybackTimings(
                            firstAudioStartElapsedMs = audioStart,
                            audioCompleteElapsedMs = endMs
                        )
                    )
                }

                _isSpeaking.value = false
                _outgoingAudioLevel.value = 0f
                if (!_isLiveSessionActive.value) {
                    _sphereState.value = SphereState.READY
                }
                updateBridgeState()
                Result.success(firstLatency)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice playback failed", e)
                _isSpeaking.value = false
                _outgoingAudioLevel.value = 0f
                if (!_isLiveSessionActive.value) {
                    _sphereState.value = SphereState.ERROR
                }
                updateBridgeState()
                Result.failure(e)
            } finally {
                activeSpeechSession = null
                activeSpeechTrack = null
                _isSpeaking.value = false
                updateBridgeState()
                runCatching {
                    audioTrack?.stop()
                    audioTrack?.release()
                }
            }
        }
    }

    private suspend fun synthesizeSentenceIntoChannel(
        text: String,
        style: String,
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode,
        pcmChannel: Channel<ByteArray>,
        myEpoch: Long
    ) {
        val prompt = content {
            text(text = text, speechMetadata = SpeechMetadata(style = style))
        }

        suspend fun streamTtsModel(modelName: String): Boolean {
            var emitted = false
            val model = getOrCreateTtsModel(modelName, voice)
            withTimeout(14_000L) {
                model.generateContentStream(prompt).collect { chunk ->
                    if (playbackEpoch.get() != myEpoch) return@collect
                    chunk.candidates.firstOrNull()?.content?.parts
                        ?.filterIsInstance<InlineDataPart>()
                        ?.forEach { part ->
                            if (playbackEpoch.get() != myEpoch) return@forEach
                            val pcm = part.inlineData
                            if (pcm.isNotEmpty()) {
                                emitted = true
                                pcmChannel.trySend(pcm)
                            }
                        }
                }
            }
            return emitted
        }

        val primaryOk = try {
            streamTtsModel(PRIMARY_TTS_MODEL)
        } catch (e: CancellationException) {
            throw e
        } catch (firstErr: Exception) {
            Log.w(TAG, "Primary TTS ($PRIMARY_TTS_MODEL) retry after brief pause: ${firstErr.message}")
            try {
                delay(180L)
                if (playbackEpoch.get() != myEpoch) return
                streamTtsModel(PRIMARY_TTS_MODEL)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Primary TTS ($PRIMARY_TTS_MODEL) unavailable, using $FALLBACK_TTS_MODEL: ${e.message}")
                false
            }
        }
        if (primaryOk || playbackEpoch.get() != myEpoch) return

        val fallbackOk = try {
            streamTtsModel(FALLBACK_TTS_MODEL)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fallback TTS ($FALLBACK_TTS_MODEL) failed, using LiveSession: ${e.message}")
            false
        }
        if (fallbackOk || playbackEpoch.get() != myEpoch) return

        var liveSession: LiveSession? = null
        try {
            liveSession = connectWithLiveFallback(
                voiceId = voice.voiceId,
                systemPrompt = "Read the user's text aloud immediately and warmly in ${dialect.labelEn} (${personality.apiKey} tone) using your consistent ${voice.voiceId} feminine voice.",
                tools = null,
                includeTranscription = false
            )
            activeSpeechSession = liveSession
            liveSession.send(text)
            withTimeout(18_000L) {
                liveSession.receive().collect { response ->
                    if (playbackEpoch.get() != myEpoch) {
                        liveSession.stopReceiving()
                        return@collect
                    }
                    if (response is LiveServerContent) {
                        response.content?.parts?.filterIsInstance<InlineDataPart>()?.forEach { part ->
                            val pcm = part.inlineData
                            if (pcm.isNotEmpty() && playbackEpoch.get() == myEpoch) {
                                pcmChannel.trySend(pcm)
                            }
                        }
                        if (response.turnComplete) {
                            liveSession.stopReceiving()
                        }
                    }
                }
            }
        } finally {
            activeSpeechSession = null
            runCatching { liveSession?.close() }
        }
    }

    private fun buildAnchoredTtsStyle(
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode,
        afterDarkToneHint: String? = null
    ): String {
        if (!afterDarkToneHint.isNullOrBlank()) {
            return "Steady ${voice.displayName} vocal timbre with $afterDarkToneHint without shifting voice identity"
        }
        val tone = when (personality) {
            PersonalityMode.ENERGETIC -> "warm, upbeat, lively feminine"
            PersonalityMode.BALANCED -> "warm, natural, friendly feminine"
            PersonalityMode.LAZY -> "calm, gentle, relaxed feminine"
        }
        val accent = when (dialect) {
            Dialect.LEBANESE -> "Lebanese Arabic"
            Dialect.MSA -> "Modern Standard Arabic"
            Dialect.EGYPTIAN -> "Egyptian Arabic"
            Dialect.GULF -> "Gulf Arabic"
            Dialect.ENGLISH -> "natural English"
        }
        return "Steady ${voice.displayName} vocal timbre, $tone $accent companion speaking smoothly and naturally without changing pitch"
    }

    private fun sanitizeForSpeech(raw: String): String = raw
        .replace(Regex("```[\\s\\S]*?```"), " ")
        .replace(Regex("`[^`]+`"), " ")
        .replace(Regex("\\[([^\\]]+)\\]\\([^)]+\\)"), "$1")
        .replace("**", "")
        .replace("*", "")
        .replace("#", "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(900)

    override suspend fun runAudioDiagnosticTest(voice: NovaVoice): Result<Long> =
        playVoiceSample(voice, Dialect.LEBANESE, PersonalityMode.BALANCED)

    override suspend fun synthesizeToWavBytes(
        text: String,
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode
    ): Result<ByteArray> {
        val clean = sanitizeForSpeech(text)
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى كتابة النص المطلوب تحويله إلى صوت."))
        }
        return try {
            val myEpoch = playbackEpoch.incrementAndGet()
            val pcmChannel = Channel<ByteArray>(Channel.UNLIMITED)
            val style = buildAnchoredTtsStyle(voice, dialect, personality)
            synthesizeSentenceIntoChannel(
                text = clean,
                style = style,
                voice = voice,
                dialect = dialect,
                personality = personality,
                pcmChannel = pcmChannel,
                myEpoch = myEpoch
            )
            pcmChannel.close()
            val pcmStream = java.io.ByteArrayOutputStream()
            for (chunk in pcmChannel) {
                pcmStream.write(chunk)
            }
            val pcmBytes = pcmStream.toByteArray()
            if (pcmBytes.isEmpty()) {
                Result.failure(IllegalStateException("لم يُرجع محرك الصوت بيانات صوتية لهذا النص."))
            } else {
                Result.success(wrapPcm16MonoAsWav(pcmBytes, sampleRateHz = LIVE_OUTPUT_SAMPLE_RATE))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun wrapPcm16MonoAsWav(pcm: ByteArray, sampleRateHz: Int): ByteArray {
        val byteRate = sampleRateHz * 2
        val totalDataLen = pcm.size + 36
        val header = ByteArray(44)
        fun writeIntLE(offset: Int, v: Int) {
            header[offset] = (v and 0xff).toByte()
            header[offset + 1] = ((v shr 8) and 0xff).toByte()
            header[offset + 2] = ((v shr 16) and 0xff).toByte()
            header[offset + 3] = ((v shr 24) and 0xff).toByte()
        }
        fun writeShortLE(offset: Int, v: Short) {
            header[offset] = (v.toInt() and 0xff).toByte()
            header[offset + 1] = ((v.toInt() shr 8) and 0xff).toByte()
        }
        "RIFF".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
        writeIntLE(4, totalDataLen)
        "WAVEfmt ".toByteArray(Charsets.US_ASCII).copyInto(header, 8)
        writeIntLE(16, 16)
        writeShortLE(20, 1)
        writeShortLE(22, 1)
        writeIntLE(24, sampleRateHz)
        writeIntLE(28, byteRate)
        writeShortLE(32, 2)
        writeShortLE(34, 16)
        "data".toByteArray(Charsets.US_ASCII).copyInto(header, 36)
        writeIntLE(40, pcm.size)
        return header + pcm
    }

    private fun computePcm16Rms(pcm: ByteArray): Float {
        if (pcm.size < 2) return 0f
        var sumSq = 0.0
        var count = 0
        var i = 0
        while (i + 1 < pcm.size) {
            val sample = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)).toShort()
            val norm = sample / 32768.0
            sumSq += norm * norm
            count++
            i += 2
        }
        if (count == 0) return 0f
        return (sqrt(sumSq / count).toFloat() * 3.2f).coerceIn(0f, 1f)
    }
}
