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
 * محرك Gemini مباشر عبر واجهة Google الرسمية بمفتاح يدخله المستخدم داخل التطبيق.
 * يُستخدم في الوضع العادي عندما لا تتوفر إعدادات Firebase (google-services.json).
 * لا مفاتيح في الكود؛ المفتاح يُحفظ في تفضيلات التطبيق المحلية فقط.
 */
object GeminiDirectEngine {
    const val MODEL = "gemini-2.5-flash"
    private const val PREFS = "gemini_direct"
    private const val KEY = "api_key"

    fun apiKey(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "")?.trim().orEmpty()

    fun hasKey(context: Context): Boolean = apiKey(context).isNotBlank()

    fun saveKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, key.trim()).apply()
    }

    fun clearKey(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }

    private fun arabicError(code: Int, body: String): String = when {
        code == 400 && ("API key" in body || "API_KEY" in body) ->
            "مفتاح Gemini غير صالح. تأكد من المفتاح المدخل في الإعدادات داخل التطبيق."
        code == 401 || code == 403 ->
            "مفتاح Gemini مرفوض. تأكد أن المفتاح صحيح ومفعّلة له خدمة Gemini API."
        code == 429 -> "تم تجاوز حد استخدام مفتاح Gemini مؤقتًا. حاول بعد قليل."
        code == 404 -> "نموذج Gemini غير متاح لهذا المفتاح حاليًا."
        code >= 500 -> "خدمة Gemini غير متاحة مؤقتًا. حاول مرة أخرى."
        else -> "تعذّر الاتصال بـ Gemini (رمز $code). تأكد من الإنترنت والمفتاح."
    }

    private fun buildBody(
        systemPrompt: String?,
        history: List<Pair<String, String>>,
        userText: String,
        images: List<Bitmap>,
        audio: Pair<ByteArray, String>?,
        maxTokens: Int,
        temperature: Float
    ): JSONObject {
        val contents = JSONArray()
        for ((role, text) in history) {
            if (text.isBlank()) continue
            contents.put(JSONObject().apply {
                put("role", if (role == "model" || role == "assistant") "model" else "user")
                put("parts", JSONArray().put(JSONObject().put("text", text)))
            })
        }
        val parts = JSONArray()
        for (bmp in images.take(4)) {
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos)
            parts.put(JSONObject().put("inlineData", JSONObject().apply {
                put("mimeType", "image/jpeg")
                put("data", Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP))
            }))
        }
        if (audio != null) {
            parts.put(JSONObject().put("inlineData", JSONObject().apply {
                put("mimeType", audio.second)
                put("data", Base64.encodeToString(audio.first, Base64.NO_WRAP))
            }))
        }
        parts.put(JSONObject().put("text", userText))
        contents.put(JSONObject().apply {
            put("role", "user")
            put("parts", parts)
        })
        return JSONObject().apply {
            if (!systemPrompt.isNullOrBlank()) {
                put("systemInstruction", JSONObject().put(
                    "parts", JSONArray().put(JSONObject().put("text", systemPrompt))
                ))
            }
            put("contents", contents)
            put("generationConfig", JSONObject().apply {
                put("temperature", temperature.toDouble())
                put("maxOutputTokens", maxTokens)
            })
        }
    }

    private fun extractText(json: JSONObject): String {
        val candidates = json.optJSONArray("candidates") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until candidates.length()) {
            val parts = candidates.optJSONObject(i)?.optJSONObject("content")
                ?.optJSONArray("parts") ?: continue
            for (j in 0 until parts.length()) {
                sb.append(parts.optJSONObject(j)?.optString("text").orEmpty())
            }
        }
        return sb.toString()
    }

    private fun openConnection(context: Context, stream: Boolean): HttpURLConnection {
        val action = if (stream) "streamGenerateContent?alt=sse" else "generateContent"
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:$action")
        return (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 90_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey(context))
        }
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
        if (!hasKey(context)) {
            throw IllegalStateException(
                "الوضع العادي يحتاج مفتاح Gemini. أدخله من الإعدادات داخل التطبيق (خانة مفتاح Gemini API)."
            )
        }
        val conn = openConnection(context, stream = true)
        try {
            val body = buildBody(systemPrompt, history, userText, images, audio, maxTokens, temperature)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
                throw IllegalStateException(arabicError(code, err))
            }
            val full = StringBuilder()
            conn.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) {
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val payload = trimmed.removePrefix("data:").trim()
                    if (payload.isBlank() || payload == "[DONE]") continue
                    val delta = runCatching { extractText(JSONObject(payload)) }.getOrDefault("")
                    if (delta.isNotEmpty()) {
                        full.append(delta)
                        onPartial(full.toString())
                    }
                }
            }
            if (full.isBlank()) throw IllegalStateException("لم يرجع Gemini ردًا نصيًا. حاول مرة أخرى.")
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
        if (!hasKey(context)) {
            throw IllegalStateException(
                "هذه الميزة تحتاج مفتاح Gemini. أدخله من الإعدادات داخل التطبيق (خانة مفتاح Gemini API)."
            )
        }
        val conn = openConnection(context, stream = false)
        try {
            val body = buildBody(systemPrompt, emptyList(), userText, images, audio, maxTokens, temperature)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
                throw IllegalStateException(arabicError(code, err))
            }
            val text = extractText(JSONObject(conn.inputStream.bufferedReader(Charsets.UTF_8).readText()))
            if (text.isBlank()) throw IllegalStateException("لم يرجع Gemini نتيجة نصية.")
            text
        } finally {
            conn.disconnect()
        }
    }

    /** اختبار المفتاح المدخل. يعيد null عند النجاح أو رسالة خطأ عربية. */
    suspend fun testKey(context: Context): String? = try {
        generate(context, null, "Reply with only: OK", maxTokens = 16, temperature = 0f)
        null
    } catch (e: Exception) {
        e.message ?: "تعذّر اختبار مفتاح Gemini."
    }
}
