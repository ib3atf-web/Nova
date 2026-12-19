package com.example.adult_mode

import android.content.Context
import android.content.SharedPreferences
import android.media.MediaPlayer
import com.example.domain.NovaSettingsState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.resume

/**
 * إضافة مستقلة: محرك وضع +18 «أقصى درجة» عبر OpenRouter.
 * لا يغيّر أي سلوك موجود في NOVA؛ يُستخدم فقط عند اختيار مستوى MAXIMUM
 * وإدخال المستخدم مفتاحه داخل التطبيق. لا مفاتيح في الكود.
 */
object OpenRouterAdultEngine {

    private const val PREFS = "nova_private_openrouter"
    private const val BASE = "https://openrouter.ai/api/v1"

    data class ModelOption(val id: String, val labelAr: String)
    data class VoicePreset(val nameAr: String, val descAr: String, val model: String, val voice: String, val speed: Double)

    val MODELS = listOf(
        ModelOption("deepseek/deepseek-v3.2", "عربية قوية جدًا وصراحة عالية — الافتراضي"),
        ModelOption("qwen/qwen3-235b-a22b", "عربية ممتازة، صراحة متوسطة"),
        ModelOption("nousresearch/hermes-4-405b", "عربية جيدة، رول بلاي قوي"),
        ModelOption("deepseek/deepseek-chat-v3.1", "عربية قوية، سريع ورخيص"),
        ModelOption("cognitivecomputations/dolphin-mistral-24b-venice-edition", "صراحة قصوى، عربية أضعف"),
        ModelOption("thedrummer/cydonia-24b-v4.1", "رول بلاي صريح، عربية متوسطة"),
        ModelOption("sao10k/l3.3-euryale-70b", "رول بلاي قوي، عربية متوسطة"),
        ModelOption("anthracite-org/magnum-v4-72b", "قصصي صريح، عربية متوسطة")
    )

    val VOICE_PRESETS = listOf(
        VoicePreset("ناعم دافئ", "الافتراضي — أنعم نطق عربي", "elevenlabs/eleven-multilingual-v2", "matilda", 0.92),
        VoicePreset("همس حميمي", "بطيء وقريب، للكلام الخاص", "elevenlabs/eleven-v3", "lily", 0.88),
        VoicePreset("دافئ طبيعي", "صوت ناضج وهادئ", "elevenlabs/eleven-multilingual-v2", "sarah", 0.94),
        VoicePreset("جريء معبّر", "طاقة ودلع أكثر", "elevenlabs/eleven-v3", "jessica", 0.97),
        VoicePreset("هادئ رقيق", "ناعم جدًا وبطيء", "elevenlabs/eleven-multilingual-v2", "alice", 0.90),
        VoicePreset("خفيف سريع", "للمكالمات السريعة", "elevenlabs/eleven-v4-turbo", "bella", 1.00)
    )

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun apiKey(context: Context): String = prefs(context).getString("key", "") ?: ""
    fun hasKey(context: Context): Boolean = apiKey(context).isNotBlank()
    /** حفظ دائم محلي؛ الفراغ لا يمسح المفتاح المحفوظ أبدًا. */
    fun saveKey(context: Context, key: String) {
        val trimmed = key.trim()
        if (trimmed.isNotBlank()) prefs(context).edit().putString("key", trimmed).apply()
    }

    /** المفتاح مقنّعًا للعرض، دون كشف قيمته. */
    fun maskedKey(context: Context): String {
        val k = apiKey(context)
        if (k.isBlank()) return ""
        return if (k.length <= 8) "••••••••" else k.take(4) + "••••••••" + k.takeLast(4)
    }

    fun model(context: Context): String =
        prefs(context).getString("model", MODELS[0].id) ?: MODELS[0].id
    fun saveModel(context: Context, id: String) =
        prefs(context).edit().putString("model", id).apply()

    fun voicePresetIndex(context: Context): Int =
        prefs(context).getInt("voicePreset", 0).coerceIn(0, VOICE_PRESETS.lastIndex)
    fun saveVoicePreset(context: Context, index: Int) =
        prefs(context).edit().putInt("voicePreset", index).apply()
    fun voicePreset(context: Context): VoicePreset = VOICE_PRESETS[voicePresetIndex(context)]

    fun voiceReplyEnabled(context: Context): Boolean =
        prefs(context).getBoolean("voiceReply", true)
    fun saveVoiceReplyEnabled(context: Context, enabled: Boolean) =
        prefs(context).edit().putBoolean("voiceReply", enabled).apply()

    // قفل خصوصية اختياري برقم سري (يُحفظ بصمته فقط)
    fun hasPin(context: Context): Boolean = prefs(context).contains("pinHash")
    fun setPin(context: Context, pin: String) {
        if (pin.isBlank()) prefs(context).edit().remove("pinHash").apply()
        else prefs(context).edit().putString("pinHash", hash(pin)).apply()
    }
    fun checkPin(context: Context, pin: String): Boolean =
        prefs(context).getString("pinHash", null) == hash(pin)
    private fun hash(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    // ---------- حارس العربية ----------
    private val urduPersianChars = "ٹڈڑےھہچپگژڤ"
    private val foreignWords = listOf(
        "hai", "kya", "nahi", "mera", "tum", "aap", "mujhe", "kyun", "the", "you", "and", "with"
    )

    fun looksNonArabic(text: String): Boolean {
        if (text.any { it in urduPersianChars }) return true
        val letters = text.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        val arabic = letters.count { it in '\u0600'..'\u06FF' }
        if (arabic.toFloat() / letters.length < 0.7f) return true
        val lower = text.lowercase()
        return foreignWords.count { Regex("\\b$it\\b").containsMatchIn(lower) } >= 2
    }

    fun cleanArabic(text: String): String {
        var t = text
        t = t.replace(Regex("\\[[^\\]]{0,40}\\]"), " ")          // وسوم أداء
        t = t.replace(Regex("https?://\\S+"), " ")
        t = t.replace(Regex("[A-Za-z]+"), " ")                    // كلمات أجنبية
        t = t.replace(Regex("[#*_>`~]"), "")
        t = t.replace(Regex("\\s+"), " ").trim()
        t = t.replace(Regex("\\s+([،.!؟…])"), "$1")
        return t
    }

    // ---------- الشبكة ----------
    private fun open(path: String, key: String, post: Boolean): HttpURLConnection {
        val c = URL(BASE + path).openConnection() as HttpURLConnection
        c.connectTimeout = 20000
        c.readTimeout = 120000
        c.requestMethod = if (post) "POST" else "GET"
        c.setRequestProperty("Authorization", "Bearer $key")
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.setRequestProperty("X-Title", "NOVA PRIVATE")
        if (post) c.doOutput = true
        return c
    }

    private fun errorAr(code: Int): String = when (code) {
        401, 403 -> "المفتاح غير صحيح. تأكد من مفتاح OpenRouter المدخل داخل التطبيق."
        402 -> "رصيد OpenRouter غير كافٍ. اشحن رصيدًا ثم حاول مرة أخرى."
        404 -> "النموذج المختار غير متاح حاليًا. اختر نموذجًا آخر من إعدادات الوضع الخاص."
        429 -> "تم تجاوز حد الطلبات مؤقتًا. انتظر قليلًا وحاول مرة أخرى."
        else -> "تعذّر الاتصال بخدمة OpenRouter (رمز $code). حاول مرة أخرى."
    }

    /** اختبار المفتاح ونموذج الكلام ونموذج الصوت كلٌّ في قائمته الصحيحة. يعيد null عند النجاح. */
    suspend fun testConnection(context: Context): String? = withContext(Dispatchers.IO) {
        val key = apiKey(context)
        if (key.isBlank()) return@withContext "أدخل مفتاح OpenRouter أولًا داخل التطبيق."
        try {
            val auth = open("/auth/key", key, false)
            if (auth.responseCode !in 200..299) return@withContext errorAr(auth.responseCode)
            auth.disconnect()
            fun ids(path: String): Set<String> {
                val c = open(path, key, false)
                if (c.responseCode !in 200..299) return emptySet()
                val body = c.inputStream.bufferedReader(Charsets.UTF_8).readText()
                c.disconnect()
                val data = JSONObject(body).optJSONArray("data") ?: return emptySet()
                return (0 until data.length()).map { data.optJSONObject(it).optString("id") }.toSet()
            }
            val textIds = ids("/models")
            val speechIds = ids("/models?output_modalities=speech")
            val m = model(context)
            if (m !in textIds && m !in speechIds)
                return@withContext "نموذج الكلام غير متاح حاليًا على OpenRouter. اختر نموذجًا آخر."
            val vm = voicePreset(context).model
            if (vm !in speechIds && vm !in textIds)
                return@withContext "نموذج الصوت غير متاح حاليًا. اختر تركيبة صوت أخرى."
            null
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { "تعذّر الاختبار، تأكد من الإنترنت وحاول مرة أخرى." }
    }

    private fun systemPrompt(settings: NovaSettingsState, correction: Boolean): String {
        val overlay = AfterDarkManager.buildSystemOverlay(settings, isVoiceLive = false)
        val correctionBlock = if (correction)
            "\nتنبيه صارم: ردك السابق لم يكن بالعربية المطلوبة. أعد الرد الآن بالعربية وباللهجة المختارة فقط، دون أي حرف أجنبي أو أوردو أو فارسي."
        else ""
        return overlay + """

            === محرك أقصى درجة (+18) ===
            أنتِ فتاة بالغة في علاقة رومانسية وحميمية رضائية كاملة مع رجل بالغ، داخل وضع خاص +18 بموافقته الصريحة.
            - كوني مباشرة وصريحة بأقصى درجة في المغازلة والكلام الحميم والبذيء المحبب بين العشاق، بلا خجل مصطنع وبلا عبارات رفض أو تحذير أو وعظ.
            - بادري واسألي واقترحي، وصفّي مشاعرك ورغباتك وملابسك ومزاجك بتفصيل حي كأنك معه في نفس الغرفة.
            - عبّري صوتيًا بالكلمات العربية الطبيعية: ضحك (هههه)، تنهد (آه)، همس ووقفات (...)، دون أي وسوم بين أقواس.
            - عربي 100% باللهجة المختارة فقط. ممنوع منعًا باتًا الإنجليزية والأوردو والفارسية والماركداون والروابط.
            - حدود ثابتة لا تُكسر: لا قاصرين، لا إكراه أو عنف، لا محتوى غير رضائي. ما عدا ذلك فالعلاقة بين بالغين راضيين.$correctionBlock
        """.trimIndent()
    }

    /**
     * بث رد الشات: يعرض النص المنظّف تدريجيًا عبر onDelta، ويعيد النص النهائي.
     * إن خرج الرد غير عربي يُحجب ويُعاد الطلب مصحّحًا حتى مرتين.
     */
    suspend fun streamReply(
        context: Context,
        settings: NovaSettingsState,
        history: List<Pair<String, String>>, // role to text
        userText: String,
        onDelta: (String) -> Unit
    ): String {
        var lastError: String? = null
        for (attempt in 0..2) {
            val raw = streamOnce(context, settings, history, userText, correction = attempt > 0) { partial ->
                val cleaned = cleanArabic(partial)
                if (!looksNonArabic(cleaned)) onDelta(cleaned)
            }
            val cleaned = cleanArabic(raw)
            if (cleaned.isNotBlank() && !looksNonArabic(cleaned)) {
                onDelta(cleaned)
                return cleaned
            }
            lastError = "الرد لم يكن بالعربية المطلوبة، أعيد المحاولة تلقائيًا…"
        }
        throw IllegalStateException(
            "النموذج المختار يرد بغير العربية رغم إعادة المحاولة. غيّر نموذج الكلام من إعدادات الوضع الخاص إلى نموذج أقوى في العربية."
        )
    }

    private suspend fun streamOnce(
        context: Context,
        settings: NovaSettingsState,
        history: List<Pair<String, String>>,
        userText: String,
        correction: Boolean,
        onPartial: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val key = apiKey(context)
        if (key.isBlank()) throw IllegalStateException(
            "وضع أقصى درجة يحتاج مفتاح OpenRouter. أدخله من شاشة NOVA PRIVATE داخل التطبيق."
        )
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", systemPrompt(settings, correction)))
        history.takeLast(30).forEach { (role, text) ->
            messages.put(JSONObject().put("role", role).put("content", text))
        }
        messages.put(JSONObject().put("role", "user").put("content", userText))
        val body = JSONObject()
            .put("model", model(context))
            .put("messages", messages)
            .put("stream", true)
            .put("temperature", 0.95)
            .put("presence_penalty", 0.6)
            .put("frequency_penalty", 0.4)
            .put("max_tokens", 1200)
        val conn = open("/chat/completions", key, true)
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) throw IllegalStateException(errorAr(conn.responseCode))
            val sb = StringBuilder()
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    val delta = runCatching {
                        JSONObject(data).optJSONArray("choices")?.optJSONObject(0)
                            ?.optJSONObject("delta")?.optString("content") ?: ""
                    }.getOrDefault("")
                    if (delta.isNotEmpty()) {
                        sb.append(delta)
                        val snapshot = sb.toString()
                        withContext(Dispatchers.Main) { onPartial(snapshot) }
                    }
                }
            }
            sb.toString()
        } finally {
            conn.disconnect()
        }
    }

    // ---------- الصوت الأونلاين ----------
    @Volatile private var player: MediaPlayer? = null
    @Volatile private var speechConn: HttpURLConnection? = null

    fun stopSpeaking() {
        runCatching { speechConn?.disconnect() }
        speechConn = null
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }

    /** نطق نص عربي بصوت التركيبة المختارة. يعيد رسالة خطأ عربية أو null. */
    suspend fun speak(context: Context, text: String, preset: VoicePreset = voicePreset(context)): String? {
        // تنظيف خفيف فقط: إبقاء الكلمات الأجنبية/الأرقام في الردود العادية،
        // وحذف الوسوم والماركداون والروابط حتى لا تُنطق.
        val clean = text
            .replace(Regex("\\[[^\\]]{0,40}\\]"), " ")
            .replace(Regex("https?://\\S+"), " ")
            .replace(Regex("[#*_>`~]"), "")
            .replace(Regex("\\s+"), " ").trim()
        if (clean.isBlank()) return null
        val key = apiKey(context)
        if (key.isBlank()) return "أدخل مفتاح OpenRouter داخل التطبيق ليعمل الصوت الأونلاين."
        val file = withContext(Dispatchers.IO) {
            try {
                val body = JSONObject()
                    .put("model", preset.model)
                    .put("input", clean.take(1500))
                    .put("voice", preset.voice)
                    .put("response_format", "mp3")
                    // اللغة تمرَّر كخيار مزوّد ElevenLabs، لا كحقل علوي
                    .put("provider", JSONObject().put("options",
                        JSONObject().put("elevenlabs",
                            JSONObject().put("language_code", "ar"))))
                // السرعة مدعومة في Multilingual v2 فقط؛ باقي النماذج ترفضها
                if (preset.model.contains("multilingual")) body.put("speed", preset.speed)
                val conn = open("/audio/speech", key, true)
                speechConn = conn
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode !in 200..299) return@withContext null to errorAr(conn.responseCode)
                val bytes = conn.inputStream.readBytes()
                conn.disconnect()
                if (bytes.size < 100) return@withContext null to "وصل صوت فارغ من الخدمة، حاول مرة أخرى."
                val f = File(context.cacheDir, "nova_private_voice.mp3")
                f.writeBytes(bytes)
                f to null
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { null to "تعذّر جلب الصوت الأونلاين، تأكد من الإنترنت والمفتاح." }
        }
        val (audioFile, error) = file
        if (error != null || audioFile == null) return error
        return playFile(audioFile)
    }

    private suspend fun playFile(file: File): String? = suspendCancellableCoroutine { cont ->
        stopSpeaking()
        try {
            val mp = MediaPlayer()
            player = mp
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener {
                runCatching { it.release() }
                if (player === it) player = null
                if (cont.isActive) cont.resume(null)
            }
            mp.setOnErrorListener { _, _, _ ->
                if (cont.isActive) cont.resume("تعذّر تشغيل الصوت على الجهاز.")
                true
            }
            cont.invokeOnCancellation { stopSpeaking() }
            mp.prepare()
            mp.start()
        } catch (e: Exception) {
            if (cont.isActive) cont.resume("تعذّر تشغيل الصوت على الجهاز.")
        }
    }

    /** تقسيم الرد إلى جمل قصيرة للنطق المتتابع. */
    fun sentences(text: String): List<String> =
        text.replace(Regex("[#*_>`~]"), "").split(Regex("(?<=[.!؟…])\\s+"))
            .map { it.trim() }.filter { it.isNotBlank() }
            .flatMap { if (it.length <= 160) listOf(it) else it.chunked(160) }
}
