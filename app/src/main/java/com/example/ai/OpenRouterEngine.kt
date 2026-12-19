package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * محرك OpenRouter الموحّد لكل NOVA: الشات العادي والمهام النصية والبحث
 * والتفريغ والتشخيص والاستوديوهات النصية، بنفس مفتاح ونموذج وضع
 * «أقصى درجة» (نفس مخزن التفضيلات)، فمفتاح واحد يدخله المستخدم داخل
 * التطبيق يكفي لكل شيء. المفتاح يُحفظ حفظًا دائمًا محليًا على الجهاز
 * في SharedPreferences، فيبقى بعد إغلاق التطبيق وإعادة فتحه وتحديثه
 * فوق النسخة الحالية، ولا يتغير أو يُحذف إلا بطلب المستخدم.
 * لا مفاتيح في الكود أبدًا.
 */
object OpenRouterEngine {
    private const val BASE = "https://openrouter.ai/api/v1"
    // نفس مخزن وضع أقصى درجة: مفتاح واحد ونموذج واحد لكل التطبيق.
    private const val PREFS = "nova_private_openrouter"
    const val DEFAULT_MODEL = "deepseek/deepseek-v3.2"
    // نموذج متعدد الوسائط على OpenRouter نفسه للصور والصوت المرفق.
    const val MULTIMODAL_MODEL = "google/gemini-3.8-flash"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun apiKey(context: Context): String =
        prefs(context).getString("key", "")?.trim().orEmpty()

    fun hasKey(context: Context): Boolean = apiKey(context).isNotBlank()

    /** المفتاح مقنّعًا للعرض في الإعدادات، دون كشف قيمته. */
    fun maskedKey(context: Context): String {
        val k = apiKey(context)
        if (k.isBlank()) return ""
        return if (k.length <= 8) "••••••••" else k.take(4) + "••••••••" + k.takeLast(4)
    }

    /** حفظ دائم محلي؛ لا يُستدعى إلا عندما يدخل المستخدم مفتاحًا جديدًا. */
    fun saveKey(context: Context, key: String) {
        val trimmed = key.trim()
        if (trimmed.isBlank()) return
        prefs(context).edit().putString("key", trimmed).apply()
    }

    /** حذف المفتاح فقط عندما يطلب المستخدم ذلك صراحة. */
    fun clearKey(context: Context) {
        prefs(context).edit().remove("key").apply()
    }

    fun model(context: Context): String =
        prefs(context).getString("model", DEFAULT_MODEL)?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL

    fun saveModel(context: Context, id: String) {
        if (id.isNotBlank()) prefs(context).edit().putString("model", id).apply()
    }

    fun modelName(context: Context): String = model(context)

    private fun arabicError(code: Int): String = when (code) {
        401, 403 -> "مفتاح OpenRouter غير صالح أو مرفوض. تأكد من المفتاح المدخل في الإعدادات داخل التطبيق."
        402 -> "رصيد OpenRouter غير كافٍ. اشحن رصيدًا ثم حاول مرة أخرى."
        404 -> "النموذج المختار غير متاح حاليًا على OpenRouter. اختر نموذجًا آخر من الإعدادات."
        429 -> "تم تجاوز حد طلبات OpenRouter مؤقتًا. انتظر قليلًا وحاول مرة أخرى."
        in 500..599 -> "خدمة OpenRouter غير متاحة مؤقتًا. حاول مرة أخرى."
        else -> "تعذّر الاتصال بـ OpenRouter (رمز $code). تأكد من الإنترنت والمفتاح."
    }

    private fun audioFormat(mime: String): String = when {
        mime.contains("wav") -> "wav"
        mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
        mime.contains("ogg") -> "ogg"
        mime.contains("flac") -> "flac"
        mime.contains("m4a") || mime.contains("mp4") || mime.contains("aac") -> "m4a"
        else -> "mp3"
    }

    private fun buildBody(
        context: Context,
        systemPrompt: String?,
        history: List<Pair<String, String>>,
        userText: String,
        images: List<Bitmap>,
        audio: Pair<ByteArray, String>?,
        maxTokens: Int,
        temperature: Float,
        stream: Boolean
    ): JSONObject {
        val messages = JSONArray()
        if (!systemPrompt.isNullOrBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        for ((role, text) in history.takeLast(30)) {
            if (text.isBlank()) continue
            messages.put(
                JSONObject()
                    .put("role", if (role == "model" || role == "assistant") "assistant" else "user")
                    .put("content", text)
            )
        }
        val multimodal = images.isNotEmpty() || audio != null
        if (!multimodal) {
            messages.put(JSONObject().put("role", "user").put("content", userText))
        } else {
            val parts = JSONArray()
            for (bmp in images.take(6)) {
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                parts.put(
                    JSONObject().put("type", "image_url").put(
                        "image_url",
                        JSONObject().put("url", "data:image/jpeg;base64,$b64")
                    )
                )
            }
            if (audio != null) {
                parts.put(
                    JSONObject().put("type", "input_audio").put(
                        "input_audio",
                        JSONObject()
                            .put("data", Base64.encodeToString(audio.first, Base64.NO_WRAP))
                            .put("format", audioFormat(audio.second))
                    )
                )
            }
            parts.put(JSONObject().put("type", "text").put("text", userText))
            messages.put(JSONObject().put("role", "user").put("content", parts))
        }
        return JSONObject()
            .put("model", if (multimodal) MULTIMODAL_MODEL else model(context))
            .put("messages", messages)
            .put("stream", stream)
            .put("temperature", temperature.toDouble())
            .put("max_tokens", maxTokens)
    }

    private fun open(context: Context, path: String, post: Boolean): HttpURLConnection {
        val c = URL(BASE + path).openConnection() as HttpURLConnection
        c.connectTimeout = 20_000
        c.readTimeout = 120_000
        c.requestMethod = if (post) "POST" else "GET"
        c.setRequestProperty("Authorization", "Bearer ${apiKey(context)}")
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.setRequestProperty("X-Title", "NOVA")
        if (post) c.doOutput = true
        return c
    }

    private fun requireKey(context: Context) {
        if (!hasKey(context)) throw IllegalStateException(
            "التطبيق يعمل الآن بمفتاح OpenRouter واحد. أدخله مرة واحدة من الإعدادات داخل التطبيق وسيُحفظ على جهازك."
        )
    }

    /** بث الرد نصًا متراكمًا عبر onPartial، ويعيد النص الكامل. */
    suspend fun streamReply(
        context: Context,
        systemPrompt: String?,
        history: List<Pair<String, String>>,
        userText: String,
        images: List<Bitmap> = emptyList(),
        audio: Pair<ByteArray, String>? = null,
        maxTokens: Int = 2048,
        temperature: Float = 0.65f,
        onPartial: suspend (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        requireKey(context)
        val conn = open(context, "/chat/completions", post = true)
        try {
            val body = buildBody(context, systemPrompt, history, userText, images, audio, maxTokens, temperature, stream = true)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException(arabicError(code))
            val full = StringBuilder()
            conn.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) {
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val payload = trimmed.removePrefix("data:").trim()
                    if (payload.isBlank() || payload == "[DONE]") continue
                    val delta = runCatching {
                        JSONObject(payload).optJSONArray("choices")?.optJSONObject(0)
                            ?.optJSONObject("delta")?.optString("content").orEmpty()
                    }.getOrDefault("")
                    if (delta.isNotEmpty()) {
                        full.append(delta)
                        onPartial(full.toString())
                    }
                }
            }
            if (full.isBlank()) throw IllegalStateException("لم يرجع OpenRouter ردًا نصيًا. حاول مرة أخرى.")
            full.toString()
        } finally {
            conn.disconnect()
        }
    }

    /** توليد نصي غير متدفق للمهام الداخلية (بحث/استوديو/تشخيص/تفريغ صوت). */
    suspend fun generate(
        context: Context,
        systemPrompt: String?,
        userText: String,
        images: List<Bitmap> = emptyList(),
        audio: Pair<ByteArray, String>? = null,
        maxTokens: Int = 4096,
        temperature: Float = 0.4f
    ): String = withContext(Dispatchers.IO) {
        requireKey(context)
        val conn = open(context, "/chat/completions", post = true)
        try {
            val body = buildBody(context, systemPrompt, emptyList(), userText, images, audio, maxTokens, temperature, stream = false)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException(arabicError(code))
            val json = JSONObject(conn.inputStream.bufferedReader(Charsets.UTF_8).readText())
            val text = json.optJSONArray("choices")?.optJSONObject(0)
                ?.optJSONObject("message")?.optString("content").orEmpty()
            if (text.isBlank()) throw IllegalStateException("لم يرجع OpenRouter نتيجة نصية.")
            text
        } finally {
            conn.disconnect()
        }
    }

    /** اختبار المفتاح المحفوظ. يعيد null عند النجاح أو رسالة خطأ عربية. */
    suspend fun testKey(context: Context): String? = withContext(Dispatchers.IO) {
        if (!hasKey(context)) return@withContext "أدخل مفتاح OpenRouter أولًا داخل التطبيق."
        try {
            val auth = open(context, "/auth/key", post = false)
            val code = auth.responseCode
            auth.disconnect()
            if (code !in 200..299) return@withContext arabicError(code)
            null
        } catch (e: Exception) {
            "تعذّر اختبار المفتاح، تأكد من الإنترنت وحاول مرة أخرى."
        }
    }
}
