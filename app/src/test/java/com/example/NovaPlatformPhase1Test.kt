package com.example

import com.example.ai.ConversationContextManager
import com.example.ai.NovaImageModelOption
import com.example.ai.NovaModelRouter
import com.example.ai.NovaTaskType
import com.example.ai.NovaTextModelOption
import com.example.domain.ChatMessageDoc
import com.example.domain.NovaAiMode
import com.example.file_analysis.LatexMathFormatter
import com.example.file_analysis.ProseMathSegment
import com.example.usage.PlatformQuotaPolicy
import com.example.usage.PlatformUsageSnapshot
import com.example.usage.QuotaCheckResult
import com.example.usage.TokenCostEstimator
import com.example.usage.UsageManager
import com.google.firebase.ai.type.ThinkingLevel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaPlatformPhase1Test {

    @Test
    fun modelRouterRoutesTasksAndEnforcesSafeThinkingLevels() {
        val chatPlan = NovaModelRouter.routeTextModel(NovaTaskType.CHAT)
        assertEquals(NovaModelRouter.MODEL_FLASH_LITE, chatPlan.primaryModelId)
        assertEquals(ThinkingLevel.MINIMAL, chatPlan.primaryThinkingLevel)

        val codingPlan = NovaModelRouter.routeTextModel(NovaTaskType.CODING)
        assertEquals(NovaModelRouter.MODEL_HYDROGEN, codingPlan.primaryModelId)
        assertEquals(ThinkingLevel.LOW, codingPlan.primaryThinkingLevel)

        val argonOverride = NovaModelRouter.routeTextModel(
            taskType = NovaTaskType.CHAT,
            manualSelection = NovaTextModelOption.GEMINI_4_ARGON
        )
        assertEquals(NovaModelRouter.MODEL_ARGON, argonOverride.primaryModelId)
        assertEquals(ThinkingLevel.LOW, argonOverride.primaryThinkingLevel)

        val resolvedMode = NovaModelRouter.resolveTaskType(
            aiMode = NovaAiMode.WEB_SEARCH,
            hasImagesOrVideo = false,
            hasDocumentContext = false,
            wantsStructuredDocument = false
        )
        assertEquals(NovaTaskType.WEB_SEARCH, resolvedMode)

        val studioImage = NovaModelRouter.routeImageModel(highQualityStudio = true)
        assertEquals(NovaModelRouter.IMG_PRO_3, studioImage.primaryModelId)

        val manualImage = NovaModelRouter.routeImageModel(
            highQualityStudio = false,
            manualSelection = NovaImageModelOption.GEMINI_3_1_FLASH_LITE_IMAGE
        )
        assertEquals(NovaModelRouter.IMG_FLASH_LITE_3_1, manualImage.primaryModelId)
    }

    @Test
    fun usageManagerEnforcesQuotasDuplicateGuardAndTracksTokens() = runBlocking {
        var fakeClock = 10_000L
        var policy = PlatformQuotaPolicy(
            maxRequestsPerDay = 2,
            maxMonthlyBudgetUsd = 1.0f,
            imageGenerationEnabled = false,
            duplicateGuardWindowMs = 1_500L
        )
        var snapshot = PlatformUsageSnapshot(requestsToday = 1, estimatedCostUsdMonth = 0.25)

        val manager = UsageManager(
            policyProvider = { policy },
            snapshotProvider = { snapshot },
            nowMs = { fakeClock }
        )

        // First call succeeds
        assertEquals(QuotaCheckResult.Allowed, manager.checkBeforeTextRequest("conv1:مرحبا"))
        // Immediate duplicate within 1.5s is blocked
        assertTrue(manager.checkBeforeTextRequest("conv1:مرحبا") is QuotaCheckResult.Blocked)
        // After window passes, allowed again
        fakeClock += 2_000L
        assertEquals(QuotaCheckResult.Allowed, manager.checkBeforeTextRequest("conv1:مرحبا"))

        // Daily limit hit
        snapshot = snapshot.copy(requestsToday = 2)
        assertTrue(manager.checkBeforeTextRequest("conv1:سؤال آخر") is QuotaCheckResult.Blocked)

        // Image disabled blocked
        assertTrue(manager.checkBeforeImageRequest() is QuotaCheckResult.Blocked)

        // Record text turn increments live snapshot & estimates Arabic/Latin tokens
        manager.recordTextTurn(
            modelId = NovaModelRouter.MODEL_HYDROGEN,
            inputText = "اكتب خطة عمل لمشروع تقني",
            outputText = "خطة العمل تشمل الدراسة والتحليل والتنفيذ",
            extraImageCount = 1
        )
        assertEquals(1, manager.liveSnapshot.value.requestsToday)
        assertTrue(manager.liveSnapshot.value.inputTokensToday > 258L)
        assertTrue(manager.liveSnapshot.value.estimatedCostUsdToday > 0.0)
    }

    @Test
    fun tokenCostEstimatorClassifiesQuotaAndAppCheckErrorsInArabic() {
        val rateLimitMsg = TokenCostEstimator.classifyAiErrorAr(
            IllegalStateException("HTTP 429 RESOURCE_EXHAUSTED quota exceeded")
        )
        assertTrue(rateLimitMsg.contains("429"))

        val appCheckMsg = TokenCostEstimator.classifyAiErrorAr(
            IllegalStateException("HTTP 403 App Check token rejected")
        )
        assertTrue(appCheckMsg.contains("App Check"))
    }

    @Test
    fun conversationContextManagerCompactsOlderTurnsIntoDigest() {
        val messages = (1..16).map { idx ->
            ChatMessageDoc(
                id = "m$idx",
                conversationId = "c_main",
                role = if (idx % 2 == 1) "user" else "model",
                text = "رسالة رقم $idx حول تصميم منصة الذكاء الاصطناعي المتكاملة."
            )
        }
        val built = ConversationContextManager.buildContextHistory(
            messages = messages,
            conversationId = "c_main",
            recentTurnsCount = 6
        )
        assertEquals(10, built.compactedOlderTurnsCount)
        // 2 digest turns (user summary + model ack) + 6 recent turns = 8
        assertEquals(8, built.history.size)
    }

    @Test
    fun latexMathFormatterParsesBlockAndInlineExpressionsWithoutBreakingCurrency() {
        val mixed = """
            قيمة السعر هي $15 تقريباً، أما المعادلة فهي:
            $$\frac{a + b}{2} = \sqrt{c^2}$$
            ومجموع الزاوية هو $\alpha + \beta \leq \pi$.
        """.trimIndent()

        val blocks = LatexMathFormatter.splitBlockFormulas(mixed)
        assertEquals(3, blocks.size)
        val formulaBlock = blocks[1] as ProseMathSegment.BlockFormula
        assertTrue(formulaBlock.formatted.contains("/"))
        assertTrue(formulaBlock.formatted.contains("√("))
        assertTrue(formulaBlock.formatted.contains("²"))

        val inlineOut = LatexMathFormatter.formatInlineMath("السعر $15 والزاوية $\\alpha + \\pi$")
        assertTrue(inlineOut.contains("$15"))
        assertTrue(inlineOut.contains("α + π"))
    }
}
