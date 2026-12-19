package com.example.ai

import com.example.domain.ChatMessageDoc
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content

data class BuiltConversationContext(
    val history: List<Content>,
    val compactedOlderTurnsCount: Int,
    val totalChars: Int
)

object ConversationContextManager {

    /**
     * Preserves the most recent turns verbatim while compressing older turns in the same
     * conversation into a structured memory-continuity digest so long sessions never lose
     * earlier context or overflow the context window.
     */
    fun buildContextHistory(
        messages: List<ChatMessageDoc>,
        conversationId: String,
        recentTurnsCount: Int = 10,
        maxTotalChars: Int = 14_000
    ): BuiltConversationContext {
        val scoped = messages.filter {
            it.conversationId.isBlank() || it.conversationId == conversationId
        }
        if (scoped.isEmpty()) {
            return BuiltConversationContext(emptyList(), compactedOlderTurnsCount = 0, totalChars = 0)
        }

        val splitIndex = (scoped.size - recentTurnsCount).coerceAtLeast(0)
        val older = scoped.subList(0, splitIndex)
        val recent = scoped.subList(splitIndex, scoped.size)

        val result = mutableListOf<Content>()
        var charBudgetUsed = 0

        if (older.isNotEmpty()) {
            val digest = buildCompactedDigest(older, maxDigestChars = 2_400)
            if (digest.isNotBlank()) {
                result.add(
                    content("user") {
                        text("ملخص السياق السابق في هذه المحادثة (${older.size} رسائل سابقة):\n$digest")
                    }
                )
                result.add(
                    content("model") {
                        text("تمت قراءة ملخص السياق السابق لهذه المحادثة وسأبني عليه بدقة.")
                    }
                )
                charBudgetUsed += digest.length
            }
        }

        val perMessageLimit = when {
            recent.size <= 4 -> 2_400
            recent.size <= 8 -> 1_400
            else -> 900
        }

        for (msg in recent) {
            if (charBudgetUsed >= maxTotalChars) break
            val role = if (msg.role == "model") "model" else "user"
            val trimmed = msg.text.trim()
            if (trimmed.isBlank()) continue
            val remaining = (maxTotalChars - charBudgetUsed).coerceAtLeast(120)
            val slice = trimmed.take(minOf(perMessageLimit, remaining))
            result.add(content(role) { text(slice) })
            charBudgetUsed += slice.length
        }

        return BuiltConversationContext(
            history = result,
            compactedOlderTurnsCount = older.size,
            totalChars = charBudgetUsed
        )
    }

    internal fun buildCompactedDigest(olderMessages: List<ChatMessageDoc>, maxDigestChars: Int): String {
        val sb = StringBuilder()
        for (msg in olderMessages) {
            val clean = msg.text.replace(Regex("\\s+"), " ").trim()
            if (clean.isBlank()) continue
            val prefix = if (msg.role == "model") "NOVA: " else "المستخدم: "
            val snippet = clean.take(180)
            val line = "• $prefix$snippet\n"
            if (sb.length + line.length > maxDigestChars) break
            sb.append(line)
        }
        return sb.toString().trim()
    }
}
