package com.example.ai

import com.example.domain.NovaAiMode
import com.google.firebase.ai.type.ThinkingLevel

enum class NovaTextModelOption(
    val apiKey: String,
    val modelId: String?,
    val labelAr: String,
    val subtitleAr: String,
    val thinkingLevel: ThinkingLevel,
    val inputUsdPerMillion: Double,
    val outputUsdPerMillion: Double,
    val requiresBlazeWarning: Boolean = false
) {
    AUTO(
        apiKey = "AUTO",
        modelId = null,
        labelAr = "توجيه تلقائي ذكي (Auto)",
        subtitleAr = "يختار أفضل نموذج تلقائياً حسب سرعة أو تعقيد المهمة",
        thinkingLevel = ThinkingLevel.MINIMAL,
        inputUsdPerMillion = 0.15,
        outputUsdPerMillion = 0.60
    ),
    GEMINI_3_5_FLASH_LITE(
        apiKey = "GEMINI_3_5_FLASH_LITE",
        modelId = "gemini-3.5-flash-lite",
        labelAr = "Gemini 3.5 Flash-Lite",
        subtitleAr = "الأسرع للمحادثات اليومية والصوت والردود الفورية",
        thinkingLevel = ThinkingLevel.MINIMAL,
        inputUsdPerMillion = 0.10,
        outputUsdPerMillion = 0.40
    ),
    GEMINI_4_HYDROGEN(
        apiKey = "GEMINI_4_HYDROGEN",
        modelId = "gemini-4-hydrogen",
        labelAr = "Gemini 4 Hydrogen",
        subtitleAr = "متوازن وقوي للتفكير التحليلي والملفات والبرمجة",
        thinkingLevel = ThinkingLevel.LOW,
        inputUsdPerMillion = 0.30,
        outputUsdPerMillion = 1.20
    ),
    GEMINI_3_8_FLASH(
        apiKey = "GEMINI_3_8_FLASH",
        modelId = "gemini-3.8-flash",
        labelAr = "Gemini 3.8 Flash",
        subtitleAr = "سريع وعالي الدقة للبحث، البرمجة، وتنسيق المواقع",
        thinkingLevel = ThinkingLevel.LOW,
        inputUsdPerMillion = 0.25,
        outputUsdPerMillion = 1.00
    ),
    GEMINI_4_ARGON(
        apiKey = "GEMINI_4_ARGON",
        modelId = "gemini-4-argon",
        labelAr = "Gemini 4 Argon (Pro)",
        subtitleAr = "أقوى نموذج للتحليل المعقد والمشاريع الكبرى (قد يتطلب خطة Blaze)",
        thinkingLevel = ThinkingLevel.LOW,
        inputUsdPerMillion = 1.25,
        outputUsdPerMillion = 5.00,
        requiresBlazeWarning = true
    );

    companion object {
        fun fromKey(raw: String?): NovaTextModelOption =
            entries.firstOrNull {
                it.apiKey.equals(raw, ignoreCase = true) ||
                    (it.modelId != null && it.modelId.equals(raw, ignoreCase = true))
            } ?: AUTO

        fun pricingForModelId(modelId: String): Pair<Double, Double> {
            val found = entries.firstOrNull { it.modelId.equals(modelId, ignoreCase = true) }
            return if (found != null) {
                found.inputUsdPerMillion to found.outputUsdPerMillion
            } else {
                0.25 to 1.00
            }
        }
    }
}

enum class NovaImageModelOption(
    val apiKey: String,
    val modelId: String?,
    val labelAr: String,
    val subtitleAr: String,
    val estCostPerImageUsd: Double
) {
    AUTO(
        apiKey = "AUTO",
        modelId = null,
        labelAr = "توجيه تلقائي للصور",
        subtitleAr = "Nano Banana 2.1 للتصاميم العامة و3.1 Lite كاحتياطي سريع",
        estCostPerImageUsd = 0.039
    ),
    NANO_BANANA_2_1(
        apiKey = "NANO_BANANA_2_1",
        modelId = "gemini-nano-banana-2.1",
        labelAr = "Nano Banana 2.1",
        subtitleAr = "جودة متوازنة سريعة للصور والتعديلات",
        estCostPerImageUsd = 0.039
    ),
    GEMINI_3_PRO_IMAGE(
        apiKey = "GEMINI_3_PRO_IMAGE",
        modelId = "gemini-3-pro-image",
        labelAr = "Gemini 3 Pro Image (Studio)",
        subtitleAr = "جودة استوديو فائقة للشعارات والهوية التجارية و4K",
        estCostPerImageUsd = 0.080
    ),
    GEMINI_3_1_FLASH_LITE_IMAGE(
        apiKey = "GEMINI_3_1_FLASH_LITE_IMAGE",
        modelId = "gemini-3.1-flash-lite-image",
        labelAr = "Gemini 3.1 Flash-Lite Image",
        subtitleAr = "الأسرع والأخف للمسودات والأفكار السريعة",
        estCostPerImageUsd = 0.020
    );

    companion object {
        fun fromKey(raw: String?): NovaImageModelOption =
            entries.firstOrNull {
                it.apiKey.equals(raw, ignoreCase = true) ||
                    (it.modelId != null && it.modelId.equals(raw, ignoreCase = true))
            } ?: AUTO

        fun costForModelId(modelId: String): Double =
            entries.firstOrNull { it.modelId.equals(modelId, ignoreCase = true) }?.estCostPerImageUsd ?: 0.039
    }
}

enum class NovaTaskType {
    CHAT,
    VOICE_TRANSCRIPTION,
    DEEP_THINKING,
    CODING,
    WEBSITE_BUILDER,
    WEB_SEARCH,
    DOCUMENT_GENERATION,
    MULTIMODAL_ANALYSIS
}

data class TextModelRoutePlan(
    val primaryModelId: String,
    val fallbackModelId: String,
    val primaryThinkingLevel: ThinkingLevel,
    val fallbackThinkingLevel: ThinkingLevel,
    val reasonAr: String
)

data class ImageModelRoutePlan(
    val primaryModelId: String,
    val fallbackModelId: String,
    val reasonAr: String
)

object NovaModelRouter {

    const val MODEL_FLASH_LITE = "gemini-3.5-flash-lite"
    const val MODEL_HYDROGEN = "gemini-4-hydrogen"
    const val MODEL_FLASH_3_8 = "gemini-3.8-flash"
    const val MODEL_ARGON = "gemini-4-argon"

    const val IMG_NANO_BANANA = "gemini-nano-banana-2.1"
    const val IMG_PRO_3 = "gemini-3-pro-image"
    const val IMG_FLASH_LITE_3_1 = "gemini-3.1-flash-lite-image"

    const val MODEL_TTS_PREVIEW = "gemini-3.1-flash-tts-preview"

    fun resolveTaskType(
        aiMode: NovaAiMode,
        hasImagesOrVideo: Boolean,
        hasDocumentContext: Boolean,
        wantsStructuredDocument: Boolean
    ): NovaTaskType = when {
        aiMode == NovaAiMode.CODING -> NovaTaskType.CODING
        aiMode == NovaAiMode.PRO_THINKING -> NovaTaskType.DEEP_THINKING
        aiMode == NovaAiMode.WEB_SEARCH -> NovaTaskType.WEB_SEARCH
        hasImagesOrVideo -> NovaTaskType.MULTIMODAL_ANALYSIS
        hasDocumentContext || wantsStructuredDocument -> NovaTaskType.DOCUMENT_GENERATION
        else -> NovaTaskType.CHAT
    }

    fun routeTextModel(
        taskType: NovaTaskType,
        manualSelection: NovaTextModelOption = NovaTextModelOption.AUTO
    ): TextModelRoutePlan {
        if (manualSelection != NovaTextModelOption.AUTO && manualSelection.modelId != null) {
            val primary = manualSelection.modelId
            val fallback = if (primary == MODEL_FLASH_LITE) MODEL_HYDROGEN else MODEL_FLASH_LITE
            return TextModelRoutePlan(
                primaryModelId = primary,
                fallbackModelId = fallback,
                primaryThinkingLevel = thinkingLevelFor(primary),
                fallbackThinkingLevel = thinkingLevelFor(fallback),
                reasonAr = "اختيار يدوي: ${manualSelection.labelAr}"
            )
        }

        return when (taskType) {
            NovaTaskType.DEEP_THINKING -> TextModelRoutePlan(
                primaryModelId = MODEL_HYDROGEN,
                fallbackModelId = MODEL_FLASH_3_8,
                primaryThinkingLevel = ThinkingLevel.LOW,
                fallbackThinkingLevel = ThinkingLevel.LOW,
                reasonAr = "توجيه تلقائي للتفكير العميق عبر Gemini 4 Hydrogen"
            )
            NovaTaskType.CODING, NovaTaskType.WEBSITE_BUILDER -> TextModelRoutePlan(
                primaryModelId = MODEL_HYDROGEN,
                fallbackModelId = MODEL_FLASH_3_8,
                primaryThinkingLevel = ThinkingLevel.LOW,
                fallbackThinkingLevel = ThinkingLevel.LOW,
                reasonAr = "توجيه تلقائي للبرمجة والمواقع عبر Gemini 4 Hydrogen"
            )
            NovaTaskType.MULTIMODAL_ANALYSIS, NovaTaskType.DOCUMENT_GENERATION -> TextModelRoutePlan(
                primaryModelId = MODEL_FLASH_3_8,
                fallbackModelId = MODEL_HYDROGEN,
                primaryThinkingLevel = ThinkingLevel.LOW,
                fallbackThinkingLevel = ThinkingLevel.LOW,
                reasonAr = "توجيه تلقائي لتحليل الوسائط والمستندات عبر Gemini 3.8 Flash"
            )
            NovaTaskType.WEB_SEARCH -> TextModelRoutePlan(
                primaryModelId = MODEL_FLASH_LITE,
                fallbackModelId = MODEL_FLASH_3_8,
                primaryThinkingLevel = ThinkingLevel.MINIMAL,
                fallbackThinkingLevel = ThinkingLevel.LOW,
                reasonAr = "توجيه تلقائي للبحث السريع عبر Gemini 3.5 Flash-Lite"
            )
            NovaTaskType.VOICE_TRANSCRIPTION, NovaTaskType.CHAT -> TextModelRoutePlan(
                primaryModelId = MODEL_FLASH_LITE,
                fallbackModelId = MODEL_HYDROGEN,
                primaryThinkingLevel = ThinkingLevel.MINIMAL,
                fallbackThinkingLevel = ThinkingLevel.LOW,
                reasonAr = "توجيه تلقائي سريع عبر Gemini 3.5 Flash-Lite"
            )
        }
    }

    fun routeImageModel(
        highQualityStudio: Boolean = false,
        manualSelection: NovaImageModelOption = NovaImageModelOption.AUTO
    ): ImageModelRoutePlan {
        if (manualSelection != NovaImageModelOption.AUTO && manualSelection.modelId != null) {
            val primary = manualSelection.modelId
            val fallback = if (primary == IMG_FLASH_LITE_3_1) IMG_NANO_BANANA else IMG_FLASH_LITE_3_1
            return ImageModelRoutePlan(
                primaryModelId = primary,
                fallbackModelId = fallback,
                reasonAr = "اختيار يدوي: ${manualSelection.labelAr}"
            )
        }

        return if (highQualityStudio) {
            ImageModelRoutePlan(
                primaryModelId = IMG_PRO_3,
                fallbackModelId = IMG_NANO_BANANA,
                reasonAr = "توجيه تلقائي لجودة الاستوديو عبر Gemini 3 Pro Image"
            )
        } else {
            ImageModelRoutePlan(
                primaryModelId = IMG_NANO_BANANA,
                fallbackModelId = IMG_FLASH_LITE_3_1,
                reasonAr = "توجيه تلقائي متوازن عبر Nano Banana 2.1"
            )
        }
    }

    fun thinkingLevelFor(modelId: String): ThinkingLevel =
        when (modelId) {
            MODEL_FLASH_LITE -> ThinkingLevel.MINIMAL
            else -> ThinkingLevel.LOW
        }
}
