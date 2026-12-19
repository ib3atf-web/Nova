package com.example.search

import com.example.domain.SearchSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class WebSearchService {

    private data class CachedSearch(
        val timestampMs: Long,
        val results: List<SearchSource>
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()

    private val cache = ConcurrentHashMap<String, CachedSearch>()
    private val cacheTtlMs = 5 * 60_000L

    suspend fun search(query: String, preferArabic: Boolean = true): Result<List<SearchSource>> =
        withContext(Dispatchers.IO) {
            val cleanQuery = query.trim()
            if (cleanQuery.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("كلمة البحث فارغة"))
            }

            val cacheKey = "${preferArabic}:${cleanQuery.lowercase()}"
            val cached = cache[cacheKey]
            if (cached != null && (System.currentTimeMillis() - cached.timestampMs) <= cacheTtlMs) {
                return@withContext Result.success(cached.results)
            }

            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
            val langs = if (preferArabic) listOf("ar", "en") else listOf("en", "ar")

            val chunks = coroutineScope {
                val ddgJob = async { fetchDuckDuckGo(cleanQuery, encoded) }
                val wikiJobs = langs.map { lang -> async { fetchWikipedia(lang, encoded) } }
                (listOf(ddgJob) + wikiJobs).awaitAll()
            }

            val deduped = LinkedHashMap<String, SearchSource>()
            chunks.flatten().forEach { src ->
                if (src.url.isNotBlank() && !deduped.containsKey(src.url)) {
                    deduped[src.url] = src
                }
            }
            val finalResults = deduped.values.take(6)

            if (finalResults.isEmpty()) {
                Result.failure(IllegalStateException("لم يتم العثور على نتائج مباشرة أو تعذر الاتصال بخدمة البحث."))
            } else {
                if (cache.size > 40) cache.clear()
                cache[cacheKey] = CachedSearch(System.currentTimeMillis(), finalResults)
                Result.success(finalResults)
            }
        }

    private fun fetchDuckDuckGo(cleanQuery: String, encoded: String): List<SearchSource> {
        val out = mutableListOf<SearchSource>()
        try {
            val ddgReq = Request.Builder()
                .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
                .header("User-Agent", "NOVA-AI-Android/1.0")
                .build()
            client.newCall(ddgReq).execute().use { resp ->
                if (!resp.isSuccessful) return out
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return out
                val json = JSONObject(body)
                val abstractText = json.optString("AbstractText")
                val abstractUrl = json.optString("AbstractURL")
                val heading = json.optString("Heading")
                if (abstractText.isNotBlank() && abstractUrl.isNotBlank()) {
                    out.add(
                        SearchSource(
                            title = heading.ifBlank { cleanQuery },
                            url = abstractUrl,
                            snippet = abstractText
                        )
                    )
                }
                val related = json.optJSONArray("RelatedTopics")
                if (related != null) {
                    for (i in 0 until minOf(related.length(), 4)) {
                        val item = related.optJSONObject(i) ?: continue
                        val text = item.optString("Text")
                        val firstUrl = item.optString("FirstURL")
                        if (text.isNotBlank() && firstUrl.isNotBlank()) {
                            out.add(
                                SearchSource(
                                    title = text.substringBefore(" - ").take(80),
                                    url = firstUrl,
                                    snippet = text
                                )
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Non-fatal: parallel Wikipedia queries still resolve
        }
        return out
    }

    private fun fetchWikipedia(lang: String, encoded: String): List<SearchSource> {
        val out = mutableListOf<SearchSource>()
        try {
            val wikiUrl =
                "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&utf8=1&srlimit=4"
            val req = Request.Builder()
                .url(wikiUrl)
                .header("User-Agent", "NOVA-AI-Android/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return out
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val searchArr = json.optJSONObject("query")?.optJSONArray("search") ?: JSONArray()
                for (i in 0 until searchArr.length()) {
                    val obj = searchArr.optJSONObject(i) ?: continue
                    val title = obj.optString("title")
                    val snippetClean = obj.optString("snippet").replace(Regex("<[^>]*>"), "").trim()
                    val articleUrl = "https://$lang.wikipedia.org/wiki/${
                        URLEncoder.encode(title.replace(" ", "_"), "UTF-8")
                    }"
                    if (title.isNotBlank()) {
                        out.add(
                            SearchSource(
                                title = "$title (ويكيبيديا)",
                                url = articleUrl,
                                snippet = snippetClean.ifBlank { title }
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Non-fatal
        }
        return out
    }
}
