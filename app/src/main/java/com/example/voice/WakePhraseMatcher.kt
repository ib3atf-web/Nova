package com.example.voice

/**
 * Pure phrase matcher for spoken NOVA wake triggers and inline commands.
 */
object WakePhraseMatcher {
    val WAKE_VARIANTS = listOf(
        "hey nova",
        "hi nova",
        "ok nova",
        "okay nova",
        "hello nova",
        "يا نوفا",
        "يا نوڤا",
        "يا نوفه",
        "يا نواف",
        "هاي نوفا",
        "هي نوفا",
        "اي نوفا",
        "أهلاً نوفا",
        "اهلا نوفا",
        "نوڤا",
        "نوفا",
        "نوفه",
        "nova"
    )

    data class WakeMatch(val heardPhrase: String, val commandAfterWake: String?)

    fun matchFromCandidates(candidates: List<String>): WakeMatch? {
        for (raw in candidates) {
            val clean = raw.trim()
            if (clean.isEmpty()) continue
            val lower = clean.lowercase()
            val matchedKey = WAKE_VARIANTS.firstOrNull { lower.contains(it) } ?: continue
            val idx = lower.indexOf(matchedKey)
            val after = clean.substring(idx + matchedKey.length)
                .trim(' ', '،', ',', '.', '!', '؟', ':')
                .takeIf { it.length >= 2 }
            return WakeMatch(heardPhrase = clean, commandAfterWake = after)
        }
        return null
    }
}
