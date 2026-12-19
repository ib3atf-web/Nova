package com.example.ai

import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.example.adult_mode.AfterDarkManager
import com.example.domain.GenerationTaskDetector
import com.example.domain.MemoryDoc
import com.example.domain.NovaAiMode
import com.example.domain.NovaSettingsState
import com.example.domain.SearchSource
import com.example.personality.NovaPersonaEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "GeminiTextEngine"
private const val PRIMARY_MODEL = "gemini-3.5-flash-lite"
private const val FALLBACK_MODEL = "gemini-4-hydrogen"
private const val FIRST_TOKEN_TIMEOUT_MS = 8_000L
private const val FULL_STREAM_TIMEOUT_MS = 24_000L
private const val DOCUMENT_STREAM_TIMEOUT_MS = 45_000L

internal val TOOL_INTENT_REGEX = Regex(
    "(تذكير|ذكرني|ذكّرني|فكرني|منبه|اضبط الساعة|موعد|تقويم|افتح\\s+(تطبيق|برنامج|موقع|واتس|يوتيوب|انستا|تيليجرام|اعدادات|إعدادات|جوجل|كروم|خرائط|سبوتيفاي|كاميرا)|شغل\\s+(تطبيق|موسيقى|اغنية|أغنية|فلاش|كشاف)|https?://|ابحث\\s+(في|عن)|دور\\s+على|اخبار اليوم|أخبار اليوم|الطقس\\s*(اليوم|الآن|غدا|بكرة)?|سعر\\s+.*(اليوم|الآن)|احفظ\\s+(في|ان|أن)|تذكر\\s+ان|اتصل\\s+ب|مكالمة|ارسل\\s+رسالة|أرسل\\s+رسالة|اقرأ\\s+الشاشة|اقرئي\\s+الشاشة|حلل\\s+الشاشة|فلاش|كشاف|واي فاي|بلوتوث|لقطة شاشة|اضغط\\s+على|انزل\\s+لتحت|اطلع\\s+لفوق|اكتب\\s+في|الإشعارات|اشعاراتي|ارفع\\s+الصوت|وطي\\s+الصوت|اخفض\\s+الصوت|pdf|csv|excel|word|doc|ملف|مستند|دراسة\\s*جدوى|تقرير|اكسل|إكسل|وورد|ابعت.*ملف|ارسل.*ملف|أرسل.*ملف|صدر|تصدير|عد\\u0651?ل(?:ي|وا)?\\s*(?:لي|على)?\\s*(?:ال)?صور|تعديل\\s*(?:على\\s*)?(?:ال)?صور|غي\\u0651?ر(?:ي)?\\s*(?:خلفي|لون|إضاءة|اضاءة|شكل|في)?\\s*(?:ال)?صور|حس\\u0651?ن(?:ي)?\\s*(?:ال)?صور|ارسم|صمم\\s*(?:لي)?\\s*(?:صور|شعار|لوجو|بوستر)|توليد\\s*صور|انشئ\\s*صور|أنشئ\\s*صور|generate\\s*image|create\\s*image|edit\\s*(?:this\\s*)?(?:image|photo)|export\\s*(?:pdf|csv|doc|file)|remind me|set alarm|add calendar|open\\s+\\w+|launch\\s+\\w+|search\\s+web|weather\\s+today|latest\\s+news|call\\s+\\w+|send\\s+sms|read\\s+screen|scroll\\s+(?:up|down)|tap\\s+\\w+|flashlight|torch|wifi|bluetooth|screenshot|notifications)",
    RegexOption.IGNORE_CASE
)

private val WEB_SEARCH_QUERY_REGEX = Regex(
    "(ابحث\\s+(في|عن)|دور\\s+على|اخبار\\s*(اليوم|العالم|مصر|السعودية)?|أخبار\\s*(اليوم|العالم|مصر|السعودية)?|الطقس\\s*(اليوم|الآن|غدا|بكرة)?|درجة الحرارة|سعر\\s+.*(اليوم|الآن|الدولار|الذهب|العملات)?|اسعار\\s+|أسعار\\s+|مباراة|نتيجة\\s+مباراة|من\\s+فاز|احدث\\s+اصدار|أحدث\\s+إصدار|search\\s+(web|google|for)|latest\\s+news|weather\\s+today|price\\s+of|who\\s+won)",
    RegexOption.IGNORE_CASE
)

private val DEVICE_OR_MEDIA_ONLY_REGEX = Regex(
    "(تذكير|ذكرني|ذكّرني|فكرني|منبه|اضبط الساعة|موعد|تقويم|افتح\\s+|شغل\\s+|اتصل\\s+ب|مكالمة|ارسل\\s+رسالة|أرسل\\s+رسالة|اقرأ\\s+الشاشة|اقرئي\\s+الشاشة|حلل\\s+الشاشة|فلاش|كشاف|واي فاي|بلوتوث|لقطة شاشة|اضغط\\s+على|انزل\\s+لتحت|اطلع\\s+لفوق|اكتب\\s+في|الإشعارات|اشعاراتي|ارفع\\s+الصوت|وطي\\s+الصوت|اخفض\\s+الصوت|pdf|csv|excel|word|doc|ملف|مستند|دراسة\\s*جدوى|تقرير|اكسل|إكسل|وورد|ابعت.*ملف|ارسل.*ملف|أرسل.*ملف|صدر|تصدير|عد\\u0651?ل(?:ي|وا)?\\s*(?:لي|على)?\\s*(?:ال)?صور|تعديل\\s*(?:على\\s*)?(?:ال)?صور|غي\\u0651?ر(?:ي)?\\s*(?:خلفي|لون|إضاءة|اضاءة|شكل|في)?\\s*(?:ال)?صور|حس\\u0651?ن(?:ي)?\\s*(?:ال)?صور|ارسم|صمم\\s*(?:لي)?\\s*(?:صور|شعار|لوجو|بوستر)|توليد\\s*صور|انشئ\\s*صور|أنشئ\\s*صور|generate\\s*image|create\\s*image|edit\\s*(?:this\\s*)?(?:image|photo)|export\\s*(?:pdf|csv|doc|file)|remind me|set alarm|add calendar|open\\s+\\w+|launch\\s+\\w+|call\\s+\\w+|send\\s+sms|read\\s+screen|scroll\\s+(?:up|down)|tap\\s+\\w+|flashlight|torch|wifi|bluetooth|screenshot|notifications)",
    RegexOption.IGNORE_CASE
)

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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

private class FirstTokenStallException : RuntimeException("Primary stream stalled before first token")

sealed interface StreamChunkEvent {
    data class TextDelta(val accumulatedText: String) : StreamChunkEvent
    data class FirstToken(val elapsedMs: Long, val modelName: String, val fallbackTriggered: Boolean) : StreamChunkEvent
    data object ResetForToolFollowUp : StreamChunkEvent
    data class ToolCallStatus(val descriptionAr: String) : StreamChunkEvent
    data class SearchGroundedSources(val sources: List<SearchSource>) : StreamChunkEvent
    data class Completed(
        val fullText: String,
        val textCompleteMs: Long,
        val modelName: String,
        val fallbackTriggered: Boolean
    ) : StreamChunkEvent
}

data class GroundedResearchOutcome(
    val markdownText: String,
    val sources: List<SearchSource>,
    val modelUsed: String
)

class GeminiTextEngine(
    private val appContext: android.content.Context? = null,
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() }
) {
    private fun directContext(): android.content.Context? =
        appContext?.takeIf { OpenRouterEngine.hasKey(it) }

    val novaFunctionDeclarations: List<FunctionDeclaration> = listOf(
        FunctionDeclaration(
            name = "create_reminder",
            description = "Create and schedule a reminder with a notification for the user.",
            parameters = mapOf(
                "title" to Schema.string("Short reminder title in the user's language"),
                "delayMinutes" to Schema.integer("Minutes from now until the reminder triggers (minimum 1)."),
                "repeatRule" to Schema.string("Repeat rule: NONE, DAILY, WEEKLY, or MONTHLY")
            )
        ),
        FunctionDeclaration(
            name = "set_alarm",
            description = "Set a clock alarm on the user's Android device at a specific hour and minute.",
            parameters = mapOf(
                "hour" to Schema.integer("Hour in 24-hour format (0 to 23)"),
                "minute" to Schema.integer("Minute (0 to 59)"),
                "label" to Schema.string("Optional label for the alarm")
            )
        ),
        FunctionDeclaration(
            name = "add_calendar_event",
            description = "Open the calendar with a pre-filled event.",
            parameters = mapOf(
                "title" to Schema.string("Title of the event"),
                "description" to Schema.string("Optional event notes"),
                "delayMinutes" to Schema.integer("Minutes from now when event starts")
            )
        ),
        FunctionDeclaration(
            name = "open_app",
            description = "Open ANY installed Android application by its Arabic or English name (e.g. واتساب، يوتيوب، تيليجرام، انستغرام، كاميرا، إعدادات، متصفح، خرائط، آلة حاسبة، إلخ).",
            parameters = mapOf(
                "appName" to Schema.string("App name in Arabic or English")
            )
        ),
        FunctionDeclaration(
            name = "open_website",
            description = "Open a valid https:// website URL in the browser.",
            parameters = mapOf(
                "url" to Schema.string("Full https:// URL to open")
            )
        ),
        FunctionDeclaration(
            name = "web_search",
            description = "Search the real web and Wikipedia for live facts, news, products, or verified source links.",
            parameters = mapOf(
                "query" to Schema.string("Search query")
            )
        ),
        FunctionDeclaration(
            name = "save_memory",
            description = "Save a personal fact, preference, interest, project, or task to NOVA's long-term memory.",
            parameters = mapOf(
                "category" to Schema.string("PREFERENCE, COMMUNICATION, INTEREST, PROJECT, TASK, or FACT"),
                "content" to Schema.string("Concise summary of what to remember")
            )
        ),
        FunctionDeclaration(
            name = "dial_number",
            description = "Open the Android phone dialer with a phone number.",
            parameters = mapOf(
                "phoneNumber" to Schema.string("Phone number digits")
            )
        ),
        FunctionDeclaration(
            name = "draft_message",
            description = "Open SMS or share sheet with a pre-written draft message.",
            parameters = mapOf(
                "recipient" to Schema.string("Phone number or empty if sharing generally"),
                "body" to Schema.string("Message draft text")
            )
        ),
        FunctionDeclaration(
            name = "control_device_ui",
            description = "Control the Android phone UI using AccessibilityService: HOME, BACK, RECENTS, NOTIFICATIONS, QUICK_SETTINGS, SCREENSHOT, SCROLL_DOWN, SCROLL_UP, CLICK_TEXT, TYPE_TEXT, or READ_SCREEN.",
            parameters = mapOf(
                "action" to Schema.string("One of: HOME, BACK, RECENTS, NOTIFICATIONS, QUICK_SETTINGS, SCREENSHOT, SCROLL_DOWN, SCROLL_UP, CLICK_TEXT, TYPE_TEXT, READ_SCREEN"),
                "target" to Schema.string("Optional button/label text for CLICK_TEXT"),
                "text" to Schema.string("Optional text to type for TYPE_TEXT")
            )
        ),
        FunctionDeclaration(
            name = "device_shortcut",
            description = "Trigger quick hardware or system shortcuts: FLASHLIGHT_ON, FLASHLIGHT_OFF, WIFI_SETTINGS, BLUETOOTH_SETTINGS, DISPLAY_SETTINGS, SOUND_SETTINGS, MEDIA_PLAY_PAUSE, MEDIA_NEXT, MEDIA_PREV, VOLUME_UP, VOLUME_DOWN.",
            parameters = mapOf(
                "shortcut" to Schema.string("Shortcut key: FLASHLIGHT_ON, FLASHLIGHT_OFF, WIFI_SETTINGS, BLUETOOTH_SETTINGS, DISPLAY_SETTINGS, SOUND_SETTINGS, MEDIA_PLAY_PAUSE, MEDIA_NEXT, MEDIA_PREV, VOLUME_UP, VOLUME_DOWN")
            )
        ),
        FunctionDeclaration(
            name = "analyze_screen",
            description = "Inspect what is currently displayed on the user's screen using active screen share frame or UI text.",
            parameters = mapOf(
                "focus" to Schema.string("What the user wants to know or summarize from the screen")
            )
        ),
        FunctionDeclaration(
            name = "read_notifications",
            description = "Read the latest captured device notifications.",
            parameters = mapOf(
                "limit" to Schema.integer("Max number of notifications to return (default 5)")
            )
        ),
        FunctionDeclaration(
            name = "create_document_file",
            description = "Create a real downloadable file (PDF, Excel CSV, Word DOC, MD, or TXT) containing full structured reports, feasibility studies, tables, or guides, and send it directly in chat.",
            parameters = mapOf(
                "title" to Schema.string("Clear Arabic or English document title"),
                "format" to Schema.string("File format: PDF, CSV, DOC, MD, or TXT"),
                "content" to Schema.string("Full structured Markdown content including headings (#, ##) and standard Markdown tables (| col1 | col2 |) so the exported file is complete and comprehensive.")
            )
        ),
        FunctionDeclaration(
            name = "generate_or_edit_image",
            description = "Generate a brand new AI image OR edit the user's attached/latest conversation image (change background, lighting, style, remove/add elements, enhance photo) and return it directly in chat.",
            parameters = mapOf(
                "instruction" to Schema.string("Detailed visual prompt or edit instruction describing the desired image or image modification"),
                "useAttachedImage" to Schema.string("true if editing the attached or most recent conversation image, false if generating a brand new image from scratch")
            )
        )
    )

    private val novaTool: Tool = Tool.functionDeclarations(novaFunctionDeclarations)
    private val googleSearchTool: Tool = Tool.googleSearch()
    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    fun needsDeviceOrSearchTools(text: String): Boolean =
        TOOL_INTENT_REGEX.containsMatchIn(text) ||
            GenerationTaskDetector.isExplicitImageGenerationOrEdit(text)

    fun shouldUseNativeGoogleSearch(text: String, aiMode: NovaAiMode): Boolean {
        if (GenerationTaskDetector.isExplicitImageGenerationOrEdit(text)) return false
        val hasDeviceOrMediaAction = DEVICE_OR_MEDIA_ONLY_REGEX.containsMatchIn(text)
        if (hasDeviceOrMediaAction) return false
        return aiMode == NovaAiMode.WEB_SEARCH || WEB_SEARCH_QUERY_REGEX.containsMatchIn(text)
    }

    private fun supportedThinkingLevelFor(modelName: String): ThinkingLevel =
        NovaModelRouter.thinkingLevelFor(modelName)

    private enum class ActiveToolMode {
        NONE, FUNCTION_DECLARATIONS, GOOGLE_SEARCH
    }

    private fun getOrBuildModel(
        modelName: String,
        systemPrompt: String,
        toolMode: ActiveToolMode,
        maxTokens: Int,
        temperatureValue: Float = 0.65f
    ): GenerativeModel {
        val level = supportedThinkingLevelFor(modelName)
        val key = "${modelName}_${level.hashCode()}_${toolMode.name}_${maxTokens}_${temperatureValue}_${systemPrompt.hashCode()}"
        return modelCache.getOrPut(key) {
            if (modelCache.size > 24) modelCache.clear()
            val selectedTools = when (toolMode) {
                ActiveToolMode.NONE -> null
                ActiveToolMode.FUNCTION_DECLARATIONS -> listOf(novaTool)
                ActiveToolMode.GOOGLE_SEARCH -> listOf(googleSearchTool)
            }
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = level
                    }
                    temperature = temperatureValue
                    maxOutputTokens = maxTokens
                },
                systemInstruction = content { text(systemPrompt) },
                tools = selectedTools
            )
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is FirstTokenStallException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(FIRST_TOKEN_TIMEOUT_MS + 3_000L) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient error; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FULL_STREAM_TIMEOUT_MS) { block(fallback) }
    }

    fun streamChatTurn(
        userText: String,
        history: List<Content>,
        settings: NovaSettingsState,
        memories: List<MemoryDoc>,
        images: List<Bitmap> = emptyList(),
        extraDocumentContext: String? = null,
        audioAttachment: Pair<ByteArray, String>? = null,
        aiMode: NovaAiMode = NovaAiMode.AUTO,
        selectedModelOverride: NovaTextModelOption = NovaTextModelOption.AUTO,
        onExecuteTool: suspend (name: String, args: Map<String, String>) -> JsonObject
    ): Flow<StreamChunkEvent> = flow {
        val requestStartMs = clockMs()
        val systemPrompt = NovaPersonaEngine.buildSystemInstruction(
            settings = settings,
            memories = memories,
            isVoiceLive = false,
            userText = userText,
            aiMode = aiMode
        )
        val isDocumentOrTable = NovaPersonaEngine.wantsStructuredDocumentOrTable(userText)
        val useGoogleSearch = shouldUseNativeGoogleSearch(userText, aiMode)
        val useFunctionTools = !useGoogleSearch && (needsDeviceOrSearchTools(userText) || images.isNotEmpty())
        val toolMode = when {
            useGoogleSearch -> ActiveToolMode.GOOGLE_SEARCH
            useFunctionTools -> ActiveToolMode.FUNCTION_DECLARATIONS
            else -> ActiveToolMode.NONE
        }

        val detailed = NovaPersonaEngine.wantsDetailedReply(userText, settings) ||
            images.isNotEmpty() ||
            !extraDocumentContext.isNullOrBlank() ||
            aiMode == NovaAiMode.PRO_THINKING ||
            aiMode == NovaAiMode.CODING ||
            aiMode == NovaAiMode.STUDY

        val maxTokens = when {
            aiMode == NovaAiMode.PRO_THINKING || aiMode == NovaAiMode.CODING || selectedModelOverride == NovaTextModelOption.GEMINI_4_ARGON -> 4096
            isDocumentOrTable || useFunctionTools -> 3200
            aiMode == NovaAiMode.STUDY || aiMode == NovaAiMode.WEB_SEARCH -> 2048
            detailed -> 1600
            else -> 680
        }
        val streamTimeoutMs = if (isDocumentOrTable || aiMode == NovaAiMode.PRO_THINKING || aiMode == NovaAiMode.CODING || selectedModelOverride == NovaTextModelOption.GEMINI_4_ARGON) {
            DOCUMENT_STREAM_TIMEOUT_MS
        } else {
            FULL_STREAM_TIMEOUT_MS
        }
        val temp = when {
            AfterDarkManager.isAllowed(settings) -> 0.84f
            aiMode == NovaAiMode.CODING || aiMode == NovaAiMode.PRO_THINKING -> 0.45f
            else -> 0.65f
        }

        // التطبيق كله على OpenRouter بمفتاح واحد محفوظ داخل التطبيق:
        // الشات العادي وكل المهام النصية تعمل عبر OpenRouterEngine،
        // وبدون مفتاح يبقى مسار Firebase الحالي كما هو.
        val directCtx = directContext()
        if (directCtx != null) {
            val historyPairs = history.mapNotNull { c ->
                val text = c.parts.filterIsInstance<TextPart>().joinToString("") { it.text }
                if (text.isBlank()) null else (c.role ?: "user") to text
            }
            val combinedText = buildString {
                if (!extraDocumentContext.isNullOrBlank()) {
                    append("محتوى الملف/المستند المرفق:\n")
                    append(extraDocumentContext.take(10_000))
                    append("\n\n")
                }
                append(userText)
            }
            var firstEmitted = false
            val partialChannel = kotlinx.coroutines.channels.Channel<Result<String>>(kotlinx.coroutines.channels.Channel.UNLIMITED)
            val directJob = kotlinx.coroutines.CoroutineScope(currentCoroutineContext()).launch {
                try {
                    val reply = OpenRouterEngine.streamReply(
                        context = directCtx,
                        systemPrompt = systemPrompt,
                        history = historyPairs,
                        userText = combinedText,
                        images = images,
                        audio = audioAttachment,
                        maxTokens = maxTokens,
                        temperature = temp
                    ) { partial -> partialChannel.trySend(Result.success(partial)) }
                    partialChannel.trySend(Result.success(reply))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    partialChannel.trySend(Result.failure(e))
                } finally {
                    partialChannel.close()
                }
            }
            var finalReply = ""
            try {
                for (result in partialChannel) {
                    val partial = result.getOrThrow()
                    finalReply = partial
                    if (!firstEmitted) {
                        firstEmitted = true
                        emit(
                            StreamChunkEvent.FirstToken(
                                elapsedMs = (clockMs() - requestStartMs).coerceAtLeast(0L),
                                modelName = OpenRouterEngine.modelName(directCtx),
                                fallbackTriggered = false
                            )
                        )
                    }
                    emit(StreamChunkEvent.TextDelta(partial))
                }
            } finally {
                directJob.cancel()
            }
            emit(
                StreamChunkEvent.Completed(
                    fullText = finalReply,
                    textCompleteMs = (clockMs() - requestStartMs).coerceAtLeast(0L),
                    modelName = OpenRouterEngine.modelName(directCtx),
                    fallbackTriggered = false
                )
            )
            return@flow
        }

        val taskType = NovaModelRouter.resolveTaskType(
            aiMode = aiMode,
            hasImagesOrVideo = images.isNotEmpty() || audioAttachment != null,
            hasDocumentContext = !extraDocumentContext.isNullOrBlank(),
            wantsStructuredDocument = isDocumentOrTable
        )
        val routePlan = NovaModelRouter.routeTextModel(taskType, selectedModelOverride)
        val useSlowPrimary = routePlan.primaryModelId != NovaModelRouter.MODEL_FLASH_LITE
        val firstModelName = routePlan.primaryModelId
        val secondModelName = routePlan.fallbackModelId

        val primary = getOrBuildModel(firstModelName, systemPrompt, toolMode = toolMode, maxTokens = maxTokens, temperatureValue = temp)
        val fallback = getOrBuildModel(secondModelName, systemPrompt, toolMode = toolMode, maxTokens = maxTokens, temperatureValue = temp)

        val userContent = content("user") {
            images.forEach { bmp -> image(bmp) }
            if (audioAttachment != null) {
                inlineData(audioAttachment.first, audioAttachment.second)
            }
            val combinedText = buildString {
                if (!extraDocumentContext.isNullOrBlank()) {
                    append("محتوى الملف/المستند المرفق:\n")
                    append(extraDocumentContext.take(10_000))
                    append("\n\n")
                }
                append(userText)
            }
            text(combinedText)
        }

        val firstPassText = StringBuilder()
        val collectedGroundedSources = LinkedHashMap<String, SearchSource>()
        var pendingCalls: List<com.google.firebase.ai.type.FunctionCallPart> = emptyList()
        var firstTokenEmitted = false
        var fallbackUsed = false

        suspend fun streamPass(model: GenerativeModel, modelName: String, isFallback: Boolean): Pair<GenerativeModel, String> {
            val chat = model.startChat(history = history)
            val calls = mutableListOf<com.google.firebase.ai.type.FunctionCallPart>()
            var receivedFirst = false

            withTimeout(streamTimeoutMs) {
                coroutineScope {
                    val watchdogJob = if (!isFallback) {
                        launch {
                            delay(if (useSlowPrimary) 12_000L else FIRST_TOKEN_TIMEOUT_MS)
                            if (!receivedFirst) {
                                throw FirstTokenStallException()
                            }
                        }
                    } else null

                    try {
                        chat.sendMessageStream(userContent).collect { chunk ->
                            val groundingChunks = chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks
                            if (!groundingChunks.isNullOrEmpty()) {
                                var addedAny = false
                                groundingChunks.forEach { gChunk ->
                                    val web = gChunk.web
                                    val uri = web?.uri.orEmpty()
                                    val title = web?.title.orEmpty().ifBlank { uri }
                                    if (uri.isNotBlank() && !collectedGroundedSources.containsKey(uri)) {
                                        collectedGroundedSources[uri] = SearchSource(
                                            title = title,
                                            url = uri,
                                            snippet = "نتيجة بحث مباشرة من Google"
                                        )
                                        addedAny = true
                                    }
                                }
                                if (addedAny) {
                                    emit(StreamChunkEvent.SearchGroundedSources(collectedGroundedSources.values.take(6)))
                                }
                            }

                            val fnCalls = chunk.functionCalls
                            if (fnCalls.isNotEmpty()) {
                                receivedFirst = true
                                watchdogJob?.cancel()
                                calls.addAll(fnCalls)
                            }
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                receivedFirst = true
                                watchdogJob?.cancel()
                                if (!firstTokenEmitted) {
                                    firstTokenEmitted = true
                                    emit(
                                        StreamChunkEvent.FirstToken(
                                            elapsedMs = (clockMs() - requestStartMs).coerceAtLeast(0L),
                                            modelName = modelName,
                                            fallbackTriggered = isFallback
                                        )
                                    )
                                }
                                firstPassText.append(delta)
                                emit(StreamChunkEvent.TextDelta(firstPassText.toString()))
                            }
                        }
                    } finally {
                        watchdogJob?.cancel()
                    }
                }
            }
            pendingCalls = calls
            return model to modelName
        }

        val (activeModelUsed, activeModelName) = try {
            streamPass(primary, firstModelName, isFallback = false)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (firstPassText.isNotEmpty() || pendingCalls.isNotEmpty()) {
                primary to firstModelName
            } else {
                fallbackUsed = true
                Log.w(TAG, "Primary model timed out before emitting text; falling back to $secondModelName", e)
                streamPass(fallback, secondModelName, isFallback = true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e) || firstPassText.isNotEmpty() || pendingCalls.isNotEmpty()) {
                throw e
            }
            fallbackUsed = true
            Log.w(TAG, "Primary model transient/stall error before text; falling back to $secondModelName", e)
            streamPass(fallback, secondModelName, isFallback = true)
        }

        if (pendingCalls.isNotEmpty()) {
            emit(StreamChunkEvent.ToolCallStatus("جارٍ التنفيذ..."))
            val responseParts = coroutineScope {
                pendingCalls.map { call ->
                    async {
                        val argMap = call.args.mapValues { (_, v) ->
                            v.toString().trim('"')
                        }
                        val resultJson = onExecuteTool(call.name, argMap)
                        FunctionResponsePart(call.name, resultJson)
                    }
                }.awaitAll()
            }
            if (firstPassText.isNotEmpty()) {
                emit(StreamChunkEvent.ResetForToolFollowUp)
            }
            val followUpContent = content("function") {
                responseParts.forEach { part(it) }
            }
            val finalBuilder = StringBuilder()
            val toolHistory = history.toMutableList().apply {
                add(userContent)
                add(content("model") {
                    pendingCalls.forEach { part(it) }
                })
            }
            val followChat = activeModelUsed.startChat(history = toolHistory)
            withTimeout(streamTimeoutMs) {
                followChat.sendMessageStream(followUpContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        if (!firstTokenEmitted) {
                            firstTokenEmitted = true
                            emit(
                                StreamChunkEvent.FirstToken(
                                    elapsedMs = (clockMs() - requestStartMs).coerceAtLeast(0L),
                                    modelName = activeModelName,
                                    fallbackTriggered = fallbackUsed
                                )
                            )
                        }
                        finalBuilder.append(delta)
                        emit(StreamChunkEvent.TextDelta(finalBuilder.toString()))
                    }
                }
            }
            val result = finalBuilder.toString().ifBlank { firstPassText.toString() }
            emit(
                StreamChunkEvent.Completed(
                    fullText = result,
                    textCompleteMs = (clockMs() - requestStartMs).coerceAtLeast(0L),
                    modelName = activeModelName,
                    fallbackTriggered = fallbackUsed
                )
            )
        } else {
            emit(
                StreamChunkEvent.Completed(
                    fullText = firstPassText.toString(),
                    textCompleteMs = (clockMs() - requestStartMs).coerceAtLeast(0L),
                    modelName = activeModelName,
                    fallbackTriggered = fallbackUsed
                )
            )
        }
    }

    suspend fun transcribeAudioNote(
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4"
    ): Result<String> {
        directContext()?.let { ctx ->
            return try {
                val text = OpenRouterEngine.generate(
                    ctx, null,
                    "Transcribe this voice recording verbatim in its spoken language (Arabic, English, or mixed) with proper punctuation. Output ONLY the clean transcription text with no commentary or quotes.",
                    audio = audioBytes to mimeType, maxTokens = 1024, temperature = 0.1f
                )
                if (text.isBlank()) Result.failure(IllegalStateException("لم يُسمع كلام واضح في التسجيل الصوتي."))
                else Result.success(text.trim())
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Result.failure(e) }
        }
        return try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = PRIMARY_MODEL,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                    temperature = 0.1f
                    maxOutputTokens = 1024
                }
            )
            val prompt = content("user") {
                inlineData(audioBytes, mimeType)
                text(
                    "Transcribe this voice recording verbatim in its spoken language (Arabic, English, or mixed) with proper punctuation. Output ONLY the clean transcription text with no commentary or quotes."
                )
            }
            val response = withTimeout(22_000L) {
                model.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isBlank()) {
                Result.failure(IllegalStateException("لم يُسمع كلام واضح في التسجيل الصوتي."))
            } else {
                Result.success(text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Audio note transcription failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "تعذّر تحويل الصوت إلى نص."))
        }
    }

    suspend fun generateProactiveMessage(
        settings: NovaSettingsState,
        memories: List<MemoryDoc>
    ): String {
        val systemPrompt = NovaPersonaEngine.buildSystemInstruction(
            settings = settings,
            memories = memories,
            isVoiceLive = false
        )
        val temp = if (AfterDarkManager.isAllowed(settings)) 0.84f else 0.65f
        val primary = getOrBuildModel(PRIMARY_MODEL, systemPrompt, toolMode = ActiveToolMode.NONE, maxTokens = 256, temperatureValue = temp)
        val fallback = getOrBuildModel(FALLBACK_MODEL, systemPrompt, toolMode = ActiveToolMode.NONE, maxTokens = 256, temperatureValue = temp)
        val prompt = NovaPersonaEngine.buildProactivePrompt(settings, memories)
        directContext()?.let { ctx ->
            return OpenRouterEngine.generate(ctx, systemPrompt, prompt, maxTokens = 256, temperature = temp)
        }

        return runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) sb.append(delta)
            }
            sb.toString()
        }
    }

    suspend fun generateQuickDiagnosticPing(): Pair<Boolean, Long> {
        val start = clockMs()
        directContext()?.let { ctx ->
            val text = OpenRouterEngine.generate(ctx, null, "Reply with only: NOVA OK", maxTokens = 32, temperature = 0f)
            return text.isNotBlank() to (clockMs() - start).coerceAtLeast(0L)
        }
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                maxOutputTokens = 32
            }
        )
        val response = withTimeout(12_000L) {
            model.generateContent("Reply with only: NOVA OK")
        }
        val elapsed = (clockMs() - start).coerceAtLeast(0L)
        val ok = !response.text.isNullOrBlank()
        return ok to elapsed
    }

    suspend fun runGroundedResearch(
        prompt: String,
        selectedModelOverride: NovaTextModelOption = NovaTextModelOption.AUTO
    ): Result<GroundedResearchOutcome> {
        val route = NovaModelRouter.routeTextModel(
            taskType = NovaTaskType.WEB_SEARCH,
            manualSelection = selectedModelOverride
        )
        val sys = """
            أنت باحث ذكي ومحلل معلومات دقيق داخل منصة NOVA AI.
            استخدم أداة البحث الحية في Google لإعطاء إجابة حديثة موثقة بالمصادر، ومنسقة بوضوح بالعربية مع عناوين منظمة وجداول مقارنة بصيغة Markdown عند المفاضلة أو الأرقام.
        """.trimIndent()
        directContext()?.let { ctx ->
            return try {
                val text = OpenRouterEngine.generate(ctx, sys, prompt, maxTokens = 4096, temperature = 0.4f)
                if (text.isBlank()) Result.failure(IllegalStateException("لم يُرجع البحث نتيجة نصية."))
                else Result.success(GroundedResearchOutcome(text.trim(), emptyList(), OpenRouterEngine.modelName(ctx)))
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Result.failure(e) }
        }
        val primary = getOrBuildModel(
            modelName = route.primaryModelId,
            systemPrompt = sys,
            toolMode = ActiveToolMode.GOOGLE_SEARCH,
            maxTokens = 4096,
            temperatureValue = 0.4f
        )
        val fallback = getOrBuildModel(
            modelName = route.fallbackModelId,
            systemPrompt = sys,
            toolMode = ActiveToolMode.GOOGLE_SEARCH,
            maxTokens = 4096,
            temperatureValue = 0.4f
        )
        return try {
            var usedModel = route.primaryModelId
            val resp = try {
                withTimeout(28_000L) { primary.generateContent(prompt) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                usedModel = route.fallbackModelId
                withTimeout(28_000L) { fallback.generateContent(prompt) }
            }
            val text = resp.text?.trim().orEmpty()
            val sources = LinkedHashMap<String, SearchSource>()
            resp.candidates.firstOrNull()?.groundingMetadata?.groundingChunks.orEmpty().forEach { ch ->
                val web = ch.web
                val uri = web?.uri.orEmpty()
                val title = web?.title.orEmpty().ifBlank { uri }
                if (uri.isNotBlank() && !sources.containsKey(uri)) {
                    sources[uri] = SearchSource(title = title, url = uri, snippet = "مصدر بحث Google")
                }
            }
            if (text.isBlank()) {
                Result.failure(IllegalStateException("لم يُرجع البحث نتيجة نصية."))
            } else {
                Result.success(
                    GroundedResearchOutcome(
                        markdownText = text,
                        sources = sources.values.take(8),
                        modelUsed = usedModel
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun runStudioTask(
        prompt: String,
        systemInstruction: String,
        taskType: NovaTaskType,
        images: List<Bitmap> = emptyList(),
        videoAttachment: Pair<ByteArray, String>? = null,
        selectedModelOverride: NovaTextModelOption = NovaTextModelOption.AUTO
    ): Result<Pair<String, String>> {
        val effectiveTask = if (images.isNotEmpty() || videoAttachment != null) {
            NovaTaskType.MULTIMODAL_ANALYSIS
        } else {
            taskType
        }
        val route = NovaModelRouter.routeTextModel(
            taskType = effectiveTask,
            manualSelection = selectedModelOverride
        )
        val primary = getOrBuildModel(
            modelName = route.primaryModelId,
            systemPrompt = systemInstruction,
            toolMode = ActiveToolMode.NONE,
            maxTokens = 6144,
            temperatureValue = 0.4f
        )
        val fallback = getOrBuildModel(
            modelName = route.fallbackModelId,
            systemPrompt = systemInstruction,
            toolMode = ActiveToolMode.NONE,
            maxTokens = 6144,
            temperatureValue = 0.4f
        )
        directContext()?.let { ctx ->
            return try {
                val text = OpenRouterEngine.generate(
                    ctx, systemInstruction, prompt,
                    images = images.take(6), audio = videoAttachment,
                    maxTokens = 6144, temperature = 0.4f
                )
                if (text.isBlank()) Result.failure(IllegalStateException("لم يولّد النموذج مخرجات نصية لهذه المهمة."))
                else Result.success(text.trim() to OpenRouterEngine.modelName(ctx))
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Result.failure(e) }
        }
        val userContent = content("user") {
            images.take(6).forEach { image(it) }
            if (videoAttachment != null) {
                inlineData(videoAttachment.first, videoAttachment.second)
            }
            text(prompt)
        }
        return try {
            var used = route.primaryModelId
            val resp = try {
                withTimeout(50_000L) { primary.generateContent(userContent) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                used = route.fallbackModelId
                withTimeout(50_000L) { fallback.generateContent(userContent) }
            }
            val text = resp.text?.trim().orEmpty()
            if (text.isBlank()) {
                Result.failure(IllegalStateException("لم يولّد النموذج مخرجات نصية لهذه المهمة."))
            } else {
                Result.success(text to used)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
