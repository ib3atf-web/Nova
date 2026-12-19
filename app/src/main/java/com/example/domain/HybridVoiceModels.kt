package com.example.domain

enum class ActiveVoiceEngine(val labelAr: String) {
    NONE("متوقف"),
    GEMINI_LIVE("الأساسي"),
    FALLBACK_PIPELINE("الاحتياطي")
}

enum class HybridConnectionState(val labelAr: String) {
    IDLE("جاهز"),
    CONNECTING("جارٍ الاتصال..."),
    CONNECTED("متصل"),
    RECONNECTING("جارٍ استعادة الاتصال..."),
    FALLBACK_ACTIVE("المحرك الاحتياطي نشط"),
    PROBING_PRIMARY("جارٍ فحص عودة المحرك الأساسي"),
    DISCONNECTED("انقطع الاتصال"),
    LIMIT_REACHED("تم بلوغ حد الاستخدام المحدد")
}

enum class SignalQuality(val labelAr: String, val bars: Int) {
    EXCELLENT("ممتاز", 3),
    GOOD("جيد", 2),
    FAIR("متوسط", 1),
    POOR("ضعيف", 0)
}

data class QueuedUserTurn(
    val id: String,
    val text: String,
    val timestampMs: Long,
    val clientIndex: Int,
    val acknowledged: Boolean = false
)

data class UnifiedConversationContext(
    val conversationId: String = "",
    val personaName: String = "نوفا",
    val personaDescription: String = "رفيقة ذكية طبيعية وودودة",
    val dialectLabel: String = "اللبنانية",
    val voiceId: String = NovaVoice.SULAFAT.voiceId,
    val voiceDisplayNameAr: String = NovaVoice.SULAFAT.displayNameAr,
    val toneLabel: String = "متوسطة",
    val spontaneityLevel: Int = 2,
    val dialogueStyleLabel: String = "حوار عفوي طبيعي",
    val rollingSummary: String = "",
    val recentExchanges: List<Pair<String, String>> = emptyList(),
    val lastUserMessage: String = "",
    val lastCompletedAssistantReply: String = "",
    val currentPartialAssistantText: String = "",
    val spokenCompleteSentences: List<String> = emptyList(),
    val unacknowledgedTurns: List<QueuedUserTurn> = emptyList(),
    val resumptionHandle: String? = null,
    val isSessionResumable: Boolean = false,
    val lastConsumedClientIndex: Int = 0,
    val isEphemeral: Boolean = false,
    val afterDarkActive: Boolean = false
)

data class HybridUsageLimits(
    val maxSessionsPerDay: Int = 0,
    val maxMonthlyCostUsd: Float = 0f,
    val allowBackgroundPrimaryProbe: Boolean = true,
    val primaryProbeIntervalSec: Int = 45,
    val geminiLiveCostPerMinuteUsd: Float = 0.015f,
    val fallbackCostPerMinuteUsd: Float = 0.004f
)

data class HybridUsageSnapshot(
    val geminiLiveSecondsToday: Long = 0L,
    val geminiLiveSecondsMonth: Long = 0L,
    val fallbackSecondsToday: Long = 0L,
    val fallbackSecondsMonth: Long = 0L,
    val sessionsCountToday: Int = 0,
    val sessionsCountMonth: Int = 0,
    val reconnectCountTotal: Int = 0,
    val failoverCountTotal: Int = 0,
    val recoveryToPrimaryCount: Int = 0,
    val geminiLiveEstCostUsdToday: Double = 0.0,
    val fallbackEstCostUsdToday: Double = 0.0,
    val geminiLiveEstCostUsdMonth: Double = 0.0,
    val fallbackEstCostUsdMonth: Double = 0.0,
    val lastSessionSeconds: Long = 0L,
    val lastSessionCostUsd: Double = 0.0,
    val geminiLastRttMs: Long? = null,
    val fallbackLastRttMs: Long? = null,
    val dayStamp: String = "",
    val monthStamp: String = ""
) {
    val totalSecondsToday: Long get() = geminiLiveSecondsToday + fallbackSecondsToday
    val totalSecondsMonth: Long get() = geminiLiveSecondsMonth + fallbackSecondsMonth
    val totalCostTodayUsd: Double get() = geminiLiveEstCostUsdToday + fallbackEstCostUsdToday
    val totalCostMonthUsd: Double get() = geminiLiveEstCostUsdMonth + fallbackEstCostUsdMonth
}

data class HybridCallHudState(
    val activeEngine: ActiveVoiceEngine = ActiveVoiceEngine.NONE,
    val connectionState: HybridConnectionState = HybridConnectionState.IDLE,
    val signalQuality: SignalQuality = SignalQuality.GOOD,
    val callDurationSec: Long = 0L,
    val isReconnecting: Boolean = false,
    val isUsingSubstituteVoice: Boolean = false,
    val substituteVoiceNoticeAr: String? = null,
    val statusTextAr: String = "جاهز للاتصال",
    val reconnectAttemptsInSession: Int = 0,
    val failoverCountInSession: Int = 0
)

/**
 * Clean abstraction for an external WebRTC LiveKit Agents backend when deployed.
 * IMPORTANT: Access tokens must ALWAYS be minted on your backend server using server-side keys.
 * Never store LiveKit API keys/secrets inside this Android app.
 */
interface ExternalLiveKitBridge {
    val isConfigured: Boolean
    suspend fun requestSessionJoinToken(
        serverEndpointUrl: String,
        roomId: String,
        identity: String,
        voiceId: String,
        dialect: String
    ): Result<String>
}
