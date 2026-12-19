package com.example.voice

import com.example.domain.Dialect
import com.example.domain.MemoryDoc
import com.example.domain.NovaSettingsState
import com.example.domain.NovaVoice
import com.example.domain.PersonalityMode
import com.example.domain.SphereState
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Tool
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface LiveTranscriptEvent {
    data class UserSpeech(val text: String) : LiveTranscriptEvent
    data class ModelSpeech(val text: String, val isCompleteTurn: Boolean = false) : LiveTranscriptEvent
    data object ModelTurnComplete : LiveTranscriptEvent
    data object ModelInterrupted : LiveTranscriptEvent
    data class ResumptionTokenUpdated(
        val handle: String?,
        val resumable: Boolean,
        val lastConsumedClientIndex: Int?
    ) : LiveTranscriptEvent
    data class GoAwayReceived(val timeLeftMs: Long) : LiveTranscriptEvent
    data class SessionDropped(
        val reason: String,
        val isNonTransientConfigError: Boolean = false
    ) : LiveTranscriptEvent
    data class SignalMeasured(val rttMs: Long) : LiveTranscriptEvent
    data class VoiceSubstituteStatus(val isSubstitute: Boolean, val noticeAr: String?) : LiveTranscriptEvent
    data class SystemNotice(val messageAr: String) : LiveTranscriptEvent
    data class Error(val messageAr: String) : LiveTranscriptEvent
}

data class TtsPlaybackTimings(
    val firstAudioStartElapsedMs: Long,
    val audioCompleteElapsedMs: Long
)

interface VoiceEngine {
    val engineName: String
    val sphereState: StateFlow<SphereState>
    val incomingAudioLevel: StateFlow<Float>
    val outgoingAudioLevel: StateFlow<Float>
    val isLiveSessionActive: StateFlow<Boolean>
    val isSpeaking: StateFlow<Boolean>
    val isMicMuted: StateFlow<Boolean>
    val isSubstituteVoiceActive: StateFlow<Boolean>
    val events: SharedFlow<LiveTranscriptEvent>

    suspend fun startLiveSession(
        settings: NovaSettingsState,
        memories: List<MemoryDoc>,
        tools: List<Tool>,
        resumptionHandle: String? = null,
        carryoverContextPrompt: String? = null,
        onToolCall: suspend (FunctionCallPart) -> FunctionResponsePart
    ): Result<Unit>

    suspend fun resumeActiveSessionWithHandle(resumptionHandle: String): Result<Unit>

    suspend fun probeConnectivity(): Result<Long>

    suspend fun stopLiveSession()

    fun setMicrophoneMuted(muted: Boolean)

    suspend fun sendTextTurn(text: String)

    suspend fun sendImageFrame(jpegBytes: ByteArray)

    suspend fun playVoiceSample(
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode,
        speechRate: Float = 1.0f,
        volumeLevel: Float = 1.0f
    ): Result<Long>

    suspend fun speakText(
        text: String,
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode,
        speechRate: Float = 1.0f,
        volumeLevel: Float = 1.0f,
        afterDarkToneHint: String? = null
    ): Result<Long>

    suspend fun speakStreamedSentences(
        sentences: Flow<String>,
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode,
        speechRate: Float = 1.0f,
        volumeLevel: Float = 1.0f,
        afterDarkToneHint: String? = null,
        onPlaybackTimings: ((TtsPlaybackTimings) -> Unit)? = null
    ): Result<Long>

    suspend fun prewarmSpeechSession(
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode
    )

    fun stopSpeaking()

    suspend fun synthesizeToWavBytes(
        text: String,
        voice: NovaVoice,
        dialect: Dialect,
        personality: PersonalityMode
    ): Result<ByteArray> = Result.failure(UnsupportedOperationException("تصدير الصوت غير متاح على هذا المحرك."))

    suspend fun runAudioDiagnosticTest(voice: NovaVoice): Result<Long>
}
