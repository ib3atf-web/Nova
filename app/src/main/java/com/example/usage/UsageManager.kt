package com.example.usage

import com.example.ai.NovaImageModelOption
import com.example.ai.NovaTextModelOption
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

data class PlatformUsageSnapshot(
    val requestsToday: Int = 0,
    val requestsMonth: Int = 0,
    val inputTokensToday: Long = 0L,
    val outputTokensToday: Long = 0L,
    val inputTokensMonth: Long = 0L,
    val outputTokensMonth: Long = 0L,
    val imagesGeneratedToday: Int = 0,
    val imagesGeneratedMonth: Int = 0,
    val audioOpsToday: Int = 0,
    val documentsExportedToday: Int = 0,
    val estimatedCostUsdToday: Double = 0.0,
    val estimatedCostUsdMonth: Double = 0.0,
    val lastModelUsed: String = "gemini-3.5-flash-lite",
    val lastEstimatedTokens: Int = 0,
    val dayStamp: String = "",
    val monthStamp: String = ""
)

data class PlatformQuotaPolicy(
    val maxRequestsPerDay: Int = 0, // 0 = unlimited
    val maxMonthlyBudgetUsd: Float = 0f, // 0 = unlimited
    val imageGenerationEnabled: Boolean = true,
    val duplicateGuardWindowMs: Long = 1_500L
)

sealed interface QuotaCheckResult {
    data object Allowed : QuotaCheckResult
    data class Blocked(val reasonAr: String) : QuotaCheckResult
}

object TokenCostEstimator {

    fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        val arabicChars = text.count { it in '\u0600'..'\u06FF' }
        val nonArabicChars = (text.length - arabicChars).coerceAtLeast(0)
        // Arabic script averages ~2.2 chars/token; Latin/code ~4 chars/token
        val est = (arabicChars / 2.2) + (nonArabicChars / 4.0)
        return ceil(est).toInt().coerceAtLeast(1)
    }

    fun estimateTextCostUsd(modelId: String, inputTokens: Int, outputTokens: Int): Double {
        val (inPerMillion, outPerMillion) = NovaTextModelOption.pricingForModelId(modelId)
        val inCost = (inputTokens.coerceAtLeast(0) / 1_000_000.0) * inPerMillion
        val outCost = (outputTokens.coerceAtLeast(0) / 1_000_000.0) * outPerMillion
        return inCost + outCost
    }

    fun estimateImageCostUsd(modelId: String): Double =
        NovaImageModelOption.costForModelId(modelId)

    fun classifyAiErrorAr(error: Throwable): String {
        if (error is QuotaExceededException) {
            return "تم تجاوز حد الحصة (Quota/429) مؤقتاً. انتظر لحظة أو اختر نموذج Flash-Lite الأوفر."
        }
        if (error is RequestTimeoutException) {
            return "انتهت مهلة الاتصال بالخادم. تحقّق من سرعة الإنترنت وحاول مرة أخرى."
        }
        val msg = error.message.orEmpty().lowercase()
        return when {
            "app check" in msg || "403" in msg ->
                "فشل التحقق الأمني (App Check / 403). تأكد من إعدادات Firebase App Check للنسخة الحالية."
            "429" in msg || "resource_exhausted" in msg || "quota" in msg || "rate limit" in msg ->
                "تم بلوغ الحد المؤقت للطلبات (429 / Rate Limit). يرجى الانتظار بضع ثوانٍ ثم المحاولة."
            "blaze" in msg || "billing" in msg ->
                "توليد الصور أو هذا النموذج يتطلب تفعيل خطة الدفع (Blaze) في مشروع Firebase."
            "not found" in msg || "not enabled" in msg || "permission_denied" in msg ->
                "النموذج المطلوب غير مفعّل أو غير متاح على مشروع Firebase الحالي (تحقق من خطة Blaze وتفعيل الخدمة)."
            "503" in msg || "504" in msg || "unavailable" in msg || "overloaded" in msg ->
                "الخادم مشغول مؤقتاً (503). جارٍ المحاولة على المسار الاحتياطي أو أعد المحاولة بعد قليل."
            error is ServerException ->
                error.localizedMessage ?: "خطأ من خادم الذكاء الاصطناعي."
            else ->
                error.localizedMessage ?: "حدث خطأ غير متوقع أثناء تنفيذ الطلب."
        }
    }
}

class UsageManager(
    private val policyProvider: () -> PlatformQuotaPolicy = { PlatformQuotaPolicy() },
    private val snapshotProvider: (() -> PlatformUsageSnapshot)? = null,
    private val onPersistDelta: suspend (
        requestsDelta: Int,
        inputTokensDelta: Long,
        outputTokensDelta: Long,
        imagesDelta: Int,
        audioDelta: Int,
        docsDelta: Int,
        costUsdDelta: Double,
        modelUsed: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val isAdminProvider: () -> Boolean = { false }
) {
    private val _liveSnapshot = MutableStateFlow(PlatformUsageSnapshot())
    val liveSnapshot: StateFlow<PlatformUsageSnapshot> = _liveSnapshot.asStateFlow()

    private val recentRequestFingerprints = ConcurrentHashMap<String, Long>()

    fun syncFromStore(snapshot: PlatformUsageSnapshot) {
        _liveSnapshot.value = snapshot
    }

    fun checkBeforeTextRequest(promptKey: String? = null): QuotaCheckResult {
        if (isAdminProvider()) return QuotaCheckResult.Allowed
        val policy = policyProvider()
        val snap = snapshotProvider?.invoke() ?: _liveSnapshot.value
        if (policy.maxRequestsPerDay > 0 && snap.requestsToday >= policy.maxRequestsPerDay) {
            return QuotaCheckResult.Blocked("وصلت للحد اليومي للطلبات (${policy.maxRequestsPerDay} طلب). يمكنك تعديل الحد من إدارة الاستخدام.")
        }
        if (policy.maxMonthlyBudgetUsd > 0f && snap.estimatedCostUsdMonth >= policy.maxMonthlyBudgetUsd) {
            return QuotaCheckResult.Blocked("وصلت للحد الشهري التقديري للتكلفة (\$${policy.maxMonthlyBudgetUsd}).")
        }
        if (!promptKey.isNullOrBlank()) {
            val now = nowMs()
            val prev = recentRequestFingerprints[promptKey]
            if (prev != null && (now - prev) < policy.duplicateGuardWindowMs) {
                return QuotaCheckResult.Blocked("تم إرسال نفس الطلب للتو، انتظر انتهاء المعالجة الحالية.")
            }
            recentRequestFingerprints[promptKey] = now
            if (recentRequestFingerprints.size > 40) {
                recentRequestFingerprints.entries.removeIf { (now - it.value) > 10_000L }
            }
        }
        return QuotaCheckResult.Allowed
    }

    fun checkBeforeImageRequest(): QuotaCheckResult {
        if (isAdminProvider()) return QuotaCheckResult.Allowed
        val policy = policyProvider()
        if (!policy.imageGenerationEnabled) {
            return QuotaCheckResult.Blocked("توليد الصور معطّل حالياً من إعدادات النظام.")
        }
        return checkBeforeTextRequest(promptKey = null)
    }

    suspend fun recordTextTurn(
        modelId: String,
        inputText: String,
        outputText: String,
        extraImageCount: Int = 0
    ) {
        val inTok = TokenCostEstimator.estimateTokens(inputText) + (extraImageCount * 258)
        val outTok = TokenCostEstimator.estimateTokens(outputText)
        val cost = TokenCostEstimator.estimateTextCostUsd(modelId, inTok, outTok)
        applyDelta(
            requestsDelta = 1,
            inputTokensDelta = inTok.toLong(),
            outputTokensDelta = outTok.toLong(),
            imagesDelta = 0,
            audioDelta = 0,
            docsDelta = 0,
            costUsdDelta = cost,
            modelUsed = modelId
        )
    }

    suspend fun recordImageOperation(modelId: String, promptText: String = "") {
        val inTok = TokenCostEstimator.estimateTokens(promptText)
        val cost = TokenCostEstimator.estimateImageCostUsd(modelId)
        applyDelta(
            requestsDelta = 1,
            inputTokensDelta = inTok.toLong(),
            outputTokensDelta = 0L,
            imagesDelta = 1,
            audioDelta = 0,
            docsDelta = 0,
            costUsdDelta = cost,
            modelUsed = modelId
        )
    }

    suspend fun recordAudioOperation(modelId: String = "gemini-3.5-flash-lite", durationEstimateSec: Int = 10) {
        val estCost = (durationEstimateSec.coerceAtLeast(1) / 60.0) * 0.004
        applyDelta(
            requestsDelta = 1,
            inputTokensDelta = (durationEstimateSec * 32).toLong(),
            outputTokensDelta = 0L,
            imagesDelta = 0,
            audioDelta = 1,
            docsDelta = 0,
            costUsdDelta = estCost,
            modelUsed = modelId
        )
    }

    suspend fun recordDocumentExport() {
        applyDelta(
            requestsDelta = 0,
            inputTokensDelta = 0L,
            outputTokensDelta = 0L,
            imagesDelta = 0,
            audioDelta = 0,
            docsDelta = 1,
            costUsdDelta = 0.0,
            modelUsed = _liveSnapshot.value.lastModelUsed
        )
    }

    private suspend fun applyDelta(
        requestsDelta: Int,
        inputTokensDelta: Long,
        outputTokensDelta: Long,
        imagesDelta: Int,
        audioDelta: Int,
        docsDelta: Int,
        costUsdDelta: Double,
        modelUsed: String
    ) {
        val cur = _liveSnapshot.value
        _liveSnapshot.value = cur.copy(
            requestsToday = cur.requestsToday + requestsDelta,
            requestsMonth = cur.requestsMonth + requestsDelta,
            inputTokensToday = cur.inputTokensToday + inputTokensDelta,
            outputTokensToday = cur.outputTokensToday + outputTokensDelta,
            inputTokensMonth = cur.inputTokensMonth + inputTokensDelta,
            outputTokensMonth = cur.outputTokensMonth + outputTokensDelta,
            imagesGeneratedToday = cur.imagesGeneratedToday + imagesDelta,
            imagesGeneratedMonth = cur.imagesGeneratedMonth + imagesDelta,
            audioOpsToday = cur.audioOpsToday + audioDelta,
            documentsExportedToday = cur.documentsExportedToday + docsDelta,
            estimatedCostUsdToday = cur.estimatedCostUsdToday + costUsdDelta,
            estimatedCostUsdMonth = cur.estimatedCostUsdMonth + costUsdDelta,
            lastModelUsed = modelUsed,
            lastEstimatedTokens = (inputTokensDelta + outputTokensDelta).toInt()
        )
        onPersistDelta(
            requestsDelta,
            inputTokensDelta,
            outputTokensDelta,
            imagesDelta,
            audioDelta,
            docsDelta,
            costUsdDelta,
            modelUsed
        )
    }
}
