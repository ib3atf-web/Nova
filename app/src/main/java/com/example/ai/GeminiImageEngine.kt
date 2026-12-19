package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiImageEngine"
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_IMG_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_IMG_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_IMG_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class NovaAspectRatio(
    val labelAr: String,
    val ratioTag: String,
    val sdkValue: AspectRatio?
) {
    SQUARE_1_1("مربع 1:1", "1:1", AspectRatio.SQUARE_1x1),
    LANDSCAPE_16_9("عريض 16:9", "16:9", AspectRatio.LANDSCAPE_16x9),
    PORTRAIT_9_16("طولي 9:16", "9:16", AspectRatio.PORTRAIT_9x16),
    LANDSCAPE_4_3("أفقي 4:3", "4:3", AspectRatio.LANDSCAPE_4x3),
    PORTRAIT_3_4("عمودي 3:4", "3:4", AspectRatio.PORTRAIT_3x4)
}

enum class NovaImageResolution(
    val labelAr: String,
    val sizeTag: String,
    val sdkValue: ImageSize
) {
    RES_1K("دقة قياسية 1K", "1K", ImageSize.SIZE_1K),
    RES_2K("دقة عالية 2K", "2K", ImageSize.SIZE_2K),
    RES_4K("استوديو 4K", "4K", ImageSize.SIZE_4K)
}

enum class NovaImageStylePreset(
    val labelAr: String,
    val promptSuffix: String
) {
    NONE("تلقائي", ""),
    PHOTOREALISTIC("تصوير واقعي", "ultra-realistic DSLR photography, natural studio lighting, sharp lens focus, 8k detail"),
    CINEMATIC("سينمائي", "cinematic dramatic lighting, rich color grading, shallow depth of field, movie still"),
    ANIME("أنمي / رسم", "refined modern anime illustration, clean lineart, vibrant shading"),
    RENDER_3D("ثلاثي الأبعاد 3D", "clean 3D Octane render, soft studio reflections, tactile materials"),
    VECTOR_MINIMAL("فيكتور وتصميم مسطح", "clean flat vector illustration, balanced geometric shapes, crisp edges"),
    PRODUCT_STUDIO("تصوير منتجات", "commercial studio product photography, clean pedestal, soft rim lighting")
}

enum class LogoLayoutType(
    val labelAr: String,
    val promptCue: String
) {
    ICON_EMBLEM("أيقونة / رمز", "iconic standalone geometric emblem mark, centered, clean silhouette, scalable vector logo"),
    HORIZONTAL("شعار أفقي", "horizontal lockup brand logo with balanced icon on left and crisp clean wordmark"),
    VERTICAL("شعار عمودي", "vertical stacked brand logo with icon mark above clean balanced typography"),
    ISOLATED_BG("خلفية نقية معزولة", "clean isolated flat pure white background, no mockups, no shadows, crisp vector brand mark")
}

data class BrandIdentityGuide(
    val brandName: String,
    val taglineAr: String,
    val paletteHexes: List<String>,
    val typographyNotesAr: String,
    val usageMarkdownAr: String
)

data class GeneratedImageOutcome(
    val bitmap: Bitmap,
    val captionText: String?,
    val modelUsed: String,
    val wasEdit: Boolean
)

class GeminiImageEngine {

    private fun buildModel(
        modelName: String,
        aspectRatio: NovaAspectRatio = NovaAspectRatio.SQUARE_1_1,
        resolution: NovaImageResolution = NovaImageResolution.RES_1K,
        useCustomConfig: Boolean = false
    ): GenerativeModel {
        val config = if (useCustomConfig) {
            generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                val builder = ImageConfig.builder()
                aspectRatio.sdkValue?.let { builder.setAspectRatio(it) }
                builder.setImageSize(resolution.sdkValue)
                imageConfig = builder.build()
            }
        } else {
            // Safe zero-configuration baseline for Nano Banana 2.1 (never pass ThinkingLevel.LOW on Nano Banana 2.1)
            generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        }
        return Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = config
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_IMG_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_IMG_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_IMG_PHRASES.any { it in message }
        }
        return false
    }

    suspend fun generateOrEditImage(
        instruction: String,
        inputImages: List<Bitmap> = emptyList(),
        stylePreset: NovaImageStylePreset = NovaImageStylePreset.NONE,
        aspectRatio: NovaAspectRatio = NovaAspectRatio.SQUARE_1_1,
        resolution: NovaImageResolution = NovaImageResolution.RES_1K,
        modelOverride: NovaImageModelOption = NovaImageModelOption.AUTO,
        highQualityStudio: Boolean = resolution != NovaImageResolution.RES_1K
    ): Result<GeneratedImageOutcome> {
        val cleanInstruction = instruction.trim()
        if (cleanInstruction.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى كتابة وصف الصورة أو التعديل المطلوب."))
        }
        val isEdit = inputImages.isNotEmpty()
        val styledPrompt = buildString {
            if (isEdit) {
                append("Edit the provided image(s) carefully while preserving subject identity and natural quality: ")
            }
            append(cleanInstruction)
            if (stylePreset != NovaImageStylePreset.NONE && stylePreset.promptSuffix.isNotBlank()) {
                append(". Style: ").append(stylePreset.promptSuffix)
            }
        }

        val promptContent = content("user") {
            inputImages.take(3).forEach { bmp -> image(scaleBitmapIfNeeded(bmp, 1536)) }
            text(styledPrompt)
        }

        val route = NovaModelRouter.routeImageModel(
            highQualityStudio = highQualityStudio,
            manualSelection = modelOverride
        )
        val wantsCustomImageConfig = aspectRatio != NovaAspectRatio.SQUARE_1_1 || resolution != NovaImageResolution.RES_1K

        return try {
            val (response, modelUsed) = executeWithFallback(
                promptContent = promptContent,
                primaryModelId = route.primaryModelId,
                fallbackModelId = route.fallbackModelId,
                aspectRatio = aspectRatio,
                resolution = resolution,
                useCustomConfig = wantsCustomImageConfig
            )
            val candidateParts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
            val imagePart = candidateParts.filterIsInstance<ImagePart>().firstOrNull()
            val textCaption = candidateParts.filterIsInstance<TextPart>()
                .joinToString("\n") { it.text }
                .trim()
                .takeIf { it.isNotBlank() }

            val outputBitmap = imagePart?.image
            if (outputBitmap != null) {
                Result.success(
                    GeneratedImageOutcome(
                        bitmap = outputBitmap,
                        captionText = textCaption,
                        modelUsed = modelUsed,
                        wasEdit = isEdit
                    )
                )
            } else {
                val reason = textCaption ?: "لم يُرجع نموذج الصور صورة ناتجة لهذه المحاولة."
                Result.failure(IllegalStateException(reason))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation/edit timed out", e)
            Result.failure(IllegalStateException("انتهت مهلة معالجة الصورة (60 ثانية). حاول مرة أخرى بوصف أوضح."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation/edit failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateBrandIdentityGuide(
        brandName: String,
        industry: String,
        styleNotes: String,
        preferredColors: String
    ): Result<BrandIdentityGuide> {
        return try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = NovaModelRouter.MODEL_FLASH_LITE,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                    temperature = 0.4f
                    maxOutputTokens = 1200
                }
            )
            val prompt = """
                أنشئ دليل هوية بصرية احترافي بالعربية للعلامة التجارية التالية:
                - الاسم: $brandName
                - النشاط: $industry
                - الأسلوب المطلوب: $styleNotes
                - الألوان المقترحة من المستخدم: ${preferredColors.ifBlank { "اختر أنسب لوحة ألوان احترافية" }}

                أجب بالتنسيق الدقيق التالي فقط دون مقدمات:
                TAGLINE: <شعار لفظي قصير وجذاب>
                PALETTE: <#HEX1, #HEX2, #HEX3, #HEX4>
                FONTS: <توصية الخطوط العربية واللاتينية المناسبة>
                GUIDE:
                <دليل استخدام الهوية البصرية والألوان والمساحات الآمنة بصيغة Markdown مع جدول مقارنة الألوان>
            """.trimIndent()
            val response = withTimeout(25_000L) { model.generateContent(prompt) }
            val raw = response.text?.trim().orEmpty()
            if (raw.isBlank()) {
                return Result.failure(IllegalStateException("لم يُرجع النموذج دليل الهوية البصرية."))
            }
            val tagline = Regex("TAGLINE:\\s*(.+)").find(raw)?.groupValues?.getOrNull(1)?.trim()
                ?: "هوية بصرية احترافية لـ $brandName"
            val paletteLine = Regex("PALETTE:\\s*(.+)").find(raw)?.groupValues?.getOrNull(1).orEmpty()
            val hexes = Regex("#[0-9A-Fa-f]{6}").findAll(paletteLine)
                .map { it.value.uppercase() }
                .distinct()
                .take(5)
                .toList()
                .ifEmpty { listOf("#4F46E5", "#0EA5E9", "#0F172A", "#F8FAFC") }
            val fonts = Regex("FONTS:\\s*(.+)").find(raw)?.groupValues?.getOrNull(1)?.trim()
                ?: "Cairo / Tajawal للعربية • Inter / Montserrat للإنجليزية"
            val guideBody = raw.substringAfter("GUIDE:", missingDelimiterValue = raw).trim()
            Result.success(
                BrandIdentityGuide(
                    brandName = brandName,
                    taglineAr = tagline,
                    paletteHexes = hexes,
                    typographyNotesAr = fonts,
                    usageMarkdownAr = guideBody
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun executeWithFallback(
        promptContent: com.google.firebase.ai.type.Content,
        primaryModelId: String,
        fallbackModelId: String,
        aspectRatio: NovaAspectRatio,
        resolution: NovaImageResolution,
        useCustomConfig: Boolean
    ): Pair<com.google.firebase.ai.type.GenerateContentResponse, String> {
        val primary = buildModel(primaryModelId, aspectRatio, resolution, useCustomConfig)
        val fallback = buildModel(fallbackModelId, aspectRatio, resolution, useCustomConfig = false)
        try {
            val res = withTimeout(IMAGE_TIMEOUT_MS) {
                primary.generateContent(promptContent)
            }
            val hasImage = res.candidates.firstOrNull()?.content?.parts?.any { it is ImagePart } == true
            if (hasImage || (primaryModelId == fallbackModelId && !useCustomConfig)) {
                return res to primaryModelId
            }
            Log.w(TAG, "Primary image model ($primaryModelId) returned no ImagePart; retrying on $fallbackModelId")
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (primaryModelId == fallbackModelId && !useCustomConfig) throw e
            Log.w(TAG, "Primary image model ($primaryModelId) timed out; falling back to $fallbackModelId", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e) && !useCustomConfig) throw e
            if (primaryModelId == fallbackModelId && !useCustomConfig) throw e
            Log.w(TAG, "Primary image model ($primaryModelId) failed; falling back to $fallbackModelId", e)
        }
        val fallbackRes = withTimeout(IMAGE_TIMEOUT_MS) {
            fallback.generateContent(promptContent)
        }
        return fallbackRes to fallbackModelId
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).coerceAtLeast(1)
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
