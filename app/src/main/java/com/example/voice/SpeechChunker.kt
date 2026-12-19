package com.example.voice

/**
 * Pure clause-level text-to-speech chunker shared by chat viewmodel, floating overlay, and tests.
 * Emits the first natural spoken clause early so audio starts before full text generation finishes.
 */
object SpeechChunker {

    private val CLAUSE_PUNCTUATION = charArrayOf('.', '،', ',', '!', '؟', '?', ':', ';', '\n')

    fun extractNextSpeakableChunk(pending: String, isFirstChunk: Boolean): String? {
        if (pending.isBlank()) return null
        val minPunctuationLen = if (isFirstChunk) 10 else 28
        val minSearchStart = if (isFirstChunk) 7 else 20
        val maxWordWrapLen = if (isFirstChunk) 70 else 125

        if (pending.length >= minPunctuationLen) {
            val endIdx = pending.indexOfAny(CLAUSE_PUNCTUATION, startIndex = minSearchStart)
            if (endIdx != -1) {
                return pending.substring(0, endIdx + 1)
            }
        }
        if (pending.length >= maxWordWrapLen) {
            val spaceIdx = pending.lastIndexOf(' ', startIndex = maxWordWrapLen - 1)
            if (spaceIdx >= minSearchStart) {
                return pending.substring(0, spaceIdx + 1)
            }
        }
        return null
    }
}
