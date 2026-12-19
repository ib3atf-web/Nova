package com.example.voice

import com.example.adult_mode.AfterDarkManager
import com.example.domain.NovaSettingsState
import com.example.domain.QueuedUserTurn
import com.example.domain.UnifiedConversationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Unified conversation context & turn state shared seamlessly between
 * Gemini Live (Primary) and the independent Fallback STT->LLM->TTS engine.
 */
class UnifiedVoiceContextManager {

    private val _context = MutableStateFlow(UnifiedConversationContext())
    val context: StateFlow<UnifiedConversationContext> = _context.asStateFlow()

    private val lock = Any()
    private var clientCounter = 0

    fun resetForNewConversation(conversationId: String, settings: NovaSettingsState) {
        synchronized(lock) {
            clientCounter = 0
            val snapshot = buildMetadataFromSettings(conversationId, settings)
            _context.value = snapshot
        }
    }

    fun updateSettings(conversationId: String, settings: NovaSettingsState) {
        synchronized(lock) {
            val base = buildMetadataFromSettings(conversationId, settings)
            val prev = _context.value
            val sameConv = prev.conversationId == conversationId
            _context.value = if (sameConv) {
                base.copy(
                    rollingSummary = prev.rollingSummary,
                    recentExchanges = prev.recentExchanges,
                    lastUserMessage = prev.lastUserMessage,
                    lastCompletedAssistantReply = prev.lastCompletedAssistantReply,
                    currentPartialAssistantText = prev.currentPartialAssistantText,
                    spokenCompleteSentences = prev.spokenCompleteSentences,
                    unacknowledgedTurns = prev.unacknowledgedTurns,
                    resumptionHandle = prev.resumptionHandle,
                    isSessionResumable = prev.isSessionResumable,
                    lastConsumedClientIndex = prev.lastConsumedClientIndex
                )
            } else {
                clientCounter = 0
                base
            }
        }
    }

    fun seedFromPersistedMessages(
        conversationId: String,
        turns: List<Pair<String, String>>,
        settings: NovaSettingsState
    ) {
        synchronized(lock) {
            updateSettings(conversationId, settings)
            if (turns.isEmpty()) return
            val recent = turns.takeLast(8)
            val lastUser = recent.lastOrNull { it.first == "user" }?.second.orEmpty()
            val lastModel = recent.lastOrNull { it.first == "model" }?.second.orEmpty()
            val summary = summarizeExchanges(turns, _context.value.rollingSummary)
            _context.value = _context.value.copy(
                recentExchanges = recent,
                lastUserMessage = lastUser,
                lastCompletedAssistantReply = lastModel,
                rollingSummary = summary
            )
        }
    }

    fun recordUserTurn(text: String, acknowledgedImmediately: Boolean = false): QueuedUserTurn? {
        val clean = text.trim()
        if (clean.isBlank()) return null
        synchronized(lock) {
            clientCounter += 1
            val turn = QueuedUserTurn(
                id = "turn_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                text = clean,
                timestampMs = System.currentTimeMillis(),
                clientIndex = clientCounter,
                acknowledged = acknowledgedImmediately
            )
            val cur = _context.value
            val updatedRecent = (cur.recentExchanges + ("user" to clean)).takeLast(10)
            val updatedSummary = if (updatedRecent.size >= 8) {
                summarizeExchanges(updatedRecent, cur.rollingSummary)
            } else {
                cur.rollingSummary
            }
            val pending = if (acknowledgedImmediately) {
                cur.unacknowledgedTurns
            } else {
                (cur.unacknowledgedTurns + turn).takeLast(6)
            }
            _context.value = cur.copy(
                lastUserMessage = clean,
                recentExchanges = updatedRecent,
                rollingSummary = updatedSummary,
                unacknowledgedTurns = pending
            )
            return turn
        }
    }

    fun markTurnAcknowledged(turnId: String) {
        synchronized(lock) {
            val cur = _context.value
            _context.value = cur.copy(
                unacknowledgedTurns = cur.unacknowledgedTurns.filterNot { it.id == turnId }
            )
        }
    }

    fun markClientMessagesConsumedThrough(consumedIndex: Int) {
        synchronized(lock) {
            val cur = _context.value
            val effectiveIndex = maxOf(cur.lastConsumedClientIndex, consumedIndex)
            _context.value = cur.copy(
                lastConsumedClientIndex = effectiveIndex,
                unacknowledgedTurns = cur.unacknowledgedTurns.filter { it.clientIndex > effectiveIndex }
            )
        }
    }

    fun updateResumptionState(newHandle: String?, resumable: Boolean, consumedClientIdx: Int? = null) {
        synchronized(lock) {
            val cur = _context.value
            val effectiveIdx = consumedClientIdx?.let { maxOf(cur.lastConsumedClientIndex, it) }
                ?: cur.lastConsumedClientIndex
            val cleanedUnack = if (consumedClientIdx != null) {
                cur.unacknowledgedTurns.filter { it.clientIndex > effectiveIdx }
            } else {
                cur.unacknowledgedTurns
            }
            _context.value = cur.copy(
                resumptionHandle = newHandle?.takeIf { it.isNotBlank() } ?: cur.resumptionHandle,
                isSessionResumable = resumable,
                lastConsumedClientIndex = effectiveIdx,
                unacknowledgedTurns = cleanedUnack
            )
        }
    }

    fun clearResumptionHandle() {
        synchronized(lock) {
            _context.value = _context.value.copy(
                resumptionHandle = null,
                isSessionResumable = false
            )
        }
    }

    fun appendAssistantDelta(delta: String) {
        if (delta.isEmpty()) return
        synchronized(lock) {
            val cur = _context.value
            val merged = mergeStreamingDelta(cur.currentPartialAssistantText, delta)
            val completedSentences = splitCompletedArabicOrEnglishSentences(merged)
            _context.value = cur.copy(
                currentPartialAssistantText = merged,
                spokenCompleteSentences = completedSentences
            )
        }
    }

    fun markAssistantSentenceSpoken(sentence: String) {
        val clean = sentence.trim()
        if (clean.isBlank()) return
        synchronized(lock) {
            val cur = _context.value
            if (cur.spokenCompleteSentences.lastOrNull() == clean) return
            _context.value = cur.copy(
                spokenCompleteSentences = (cur.spokenCompleteSentences + clean).takeLast(12)
            )
        }
    }

    fun finalizeAssistantTurn(interrupted: Boolean = false): String {
        synchronized(lock) {
            val cur = _context.value
            val raw = cur.currentPartialAssistantText.trim()
            if (raw.isBlank()) {
                return ""
            }
            val effectiveFinal = if (interrupted) {
                val delivered = cur.spokenCompleteSentences.joinToString(" ").trim()
                if (delivered.isNotBlank()) "$delivered (تمت المقاطعة)" else raw.take(120)
            } else {
                raw
            }
            val updatedRecent = (cur.recentExchanges + ("model" to effectiveFinal)).takeLast(10)
            val compressedSummary = summarizeExchanges(updatedRecent, cur.rollingSummary)
            _context.value = cur.copy(
                lastCompletedAssistantReply = effectiveFinal,
                recentExchanges = updatedRecent,
                rollingSummary = compressedSummary,
                currentPartialAssistantText = "",
                // Any turn before assistant replied has now been consumed
                unacknowledgedTurns = emptyList()
            )
            return effectiveFinal
        }
    }

    fun recordSyncedAssistantTurn(replyText: String) {
        val clean = replyText.trim()
        if (clean.isBlank()) return
        synchronized(lock) {
            val cur = _context.value
            val updatedRecent = (cur.recentExchanges + ("model" to clean)).takeLast(10)
            val compressedSummary = summarizeExchanges(updatedRecent, cur.rollingSummary)
            _context.value = cur.copy(
                lastCompletedAssistantReply = clean,
                recentExchanges = updatedRecent,
                rollingSummary = compressedSummary,
                currentPartialAssistantText = "",
                unacknowledgedTurns = emptyList()
            )
        }
    }

    /**
     * Trims already-spoken complete sentences from a recovered/restarted reply so
     * engine handoff or resume never replays heard audio twice.
     */
    fun stripAlreadySpokenPrefix(candidateReply: String): String {
        val cur = _context.value
        val heard = cur.spokenCompleteSentences
        if (heard.isEmpty() || candidateReply.isBlank()) return candidateReply.trim()
        var trimmed = candidateReply.trim()
        for (sentence in heard) {
            val cleanSentence = sentence.trim()
            if (cleanSentence.length >= 6 && trimmed.startsWith(cleanSentence)) {
                trimmed = trimmed.removePrefix(cleanSentence).trimStart(' ', '،', '.', '؟', '!')
            }
        }
        return trimmed
    }

    fun buildContextCarryoverPrompt(includeUnacknowledged: Boolean = true): String {
        val ctx = _context.value
        return buildString {
            appendLine("=== استكمال السياق الموحّد للجلسة الصوتية ===")
            appendLine("الشخصية: ${ctx.personaName} (${ctx.personaDescription})")
            appendLine("اللهجة: ${ctx.dialectLabel} • الصوت: ${ctx.voiceDisplayNameAr} • النبرة: ${ctx.toneLabel}")
            if (ctx.rollingSummary.isNotBlank()) {
                appendLine("ملخص الجلسة حتى الآن: ${ctx.rollingSummary}")
            }
            if (ctx.recentExchanges.isNotEmpty()) {
                appendLine("آخر التبادلات:")
                ctx.recentExchanges.takeLast(6).forEach { (role, msg) ->
                    val tag = if (role == "user") "المستخدم" else ctx.personaName
                    appendLine("- $tag: ${msg.take(220)}")
                }
            }
            if (ctx.lastCompletedAssistantReply.isNotBlank()) {
                appendLine("آخر رد مكتمل لكِ: ${ctx.lastCompletedAssistantReply.take(220)}")
            }
            if (ctx.spokenCompleteSentences.isNotEmpty()) {
                appendLine("جمل سُمعت بالفعل (لا تكرريها أبداً): ${ctx.spokenCompleteSentences.takeLast(3).joinToString(" | ")}")
            }
            if (includeUnacknowledged && ctx.unacknowledgedTurns.isNotEmpty()) {
                appendLine("رسائل من المستخدم لم يصل رد عليها بعد:")
                ctx.unacknowledgedTurns.forEach { t ->
                    appendLine("- ${t.text}")
                }
            }
            appendLine("أكملي الحوار من نفس النقطة فوراً دون إعادة الترحيب أو طلب إعادة الشرح.")
        }.trim()
    }

    private fun buildMetadataFromSettings(
        conversationId: String,
        settings: NovaSettingsState
    ): UnifiedConversationContext {
        val isPrivate = AfterDarkManager.isAllowed(settings)
        val voice = AfterDarkManager.effectivePrivateVoice(settings)
        val personaName = if (isPrivate) settings.afterDarkPersona.labelAr else "نوفا"
        val personaDesc = if (isPrivate) {
            "${settings.afterDarkPersona.taglineAr} (${settings.afterDarkLevel.labelAr} • ${settings.afterDarkVocalStyle.labelAr})"
        } else {
            settings.personality.subtitleAr
        }
        val dialect = if (isPrivate) settings.afterDarkDialect.labelAr else settings.dialect.labelAr
        val tone = if (isPrivate) settings.afterDarkVocalStyle.labelAr else settings.personality.labelAr
        val spontaneity = if (isPrivate) {
            when (settings.afterDarkLevel) {
                com.example.domain.AfterDarkLevel.ROMANTIC -> 2
                com.example.domain.AfterDarkLevel.BOLD -> 3
                com.example.domain.AfterDarkLevel.MATURE -> 3
                com.example.domain.AfterDarkLevel.MAXIMUM -> 3
                com.example.domain.AfterDarkLevel.OFF -> settings.proactiveBoldness
            }
        } else {
            settings.proactiveBoldness
        }

        return UnifiedConversationContext(
            conversationId = conversationId,
            personaName = personaName,
            personaDescription = personaDesc,
            dialectLabel = dialect,
            voiceId = voice.voiceId,
            voiceDisplayNameAr = voice.displayNameAr,
            toneLabel = tone,
            spontaneityLevel = spontaneity,
            dialogueStyleLabel = "${settings.responseLength.labelAr} • $tone",
            isEphemeral = isPrivate && settings.afterDarkEphemeralCall,
            afterDarkActive = isPrivate
        )
    }

    private fun mergeStreamingDelta(current: String, delta: String): String {
        val dTrim = delta.trim()
        val cTrim = current.trim()
        if (cTrim.isEmpty()) return delta.trimStart()
        return when {
            dTrim.length >= 4 && (dTrim == cTrim || cTrim.endsWith(dTrim)) -> current
            dTrim.startsWith(cTrim) -> dTrim
            else -> current + delta
        }
    }

    private fun splitCompletedArabicOrEnglishSentences(text: String): List<String> {
        val terminators = setOf('.', '!', '?', '؟', '\n')
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        for (ch in text) {
            sb.append(ch)
            if (ch in terminators) {
                val sentence = sb.toString().trim()
                if (sentence.length >= 4) out.add(sentence)
                sb.clear()
            }
        }
        return out
    }

    private fun summarizeExchanges(
        exchanges: List<Pair<String, String>>,
        previousSummary: String
    ): String {
        val recentSnippet = exchanges.takeLast(6).joinToString(" / ") { (role, text) ->
            val tag = if (role == "user") "س" else "ج"
            "$tag: ${text.replace("\n", " ").trim().take(110)}"
        }
        val combined = if (previousSummary.isBlank()) {
            recentSnippet
        } else {
            val prevTail = previousSummary.takeLast(280)
            if (recentSnippet in prevTail) prevTail else "$prevTail | $recentSnippet"
        }
        return combined.takeLast(900).trimStart(' ', '|', '/')
    }
}
