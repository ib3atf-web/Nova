package com.example

import androidx.compose.ui.graphics.Color
import com.example.adult_mode.AfterDarkManager
import com.example.ai.ConversationContextManager
import com.example.domain.AfterDarkLevel
import com.example.domain.ChatMessageDoc
import com.example.domain.Dialect
import com.example.domain.NovaSettingsState
import com.example.domain.ThemeMode
import com.example.personality.NovaPersonaEngine
import com.example.ui.theme.NovaDarkBgPrimary
import com.example.ui.theme.NovaDarkTextPrimary
import com.example.ui.theme.NovaLightBgPrimary
import com.example.ui.theme.NovaLightPurplePrimary
import com.example.ui.theme.NovaLightTextPrimary
import com.example.ui.theme.NovaPurplePrimary
import com.example.usage.PlatformQuotaPolicy
import com.example.usage.PlatformUsageSnapshot
import com.example.usage.QuotaCheckResult
import com.example.usage.UsageManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaDesignAndLifecycleTest {

    @Test
    fun themeModeParsingAndBatterySafeDefaults() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("unknown"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("DARK"))

        val defaults = NovaSettingsState()
        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
        assertFalse(defaults.proactiveOnOpen)
        assertFalse(defaults.wakeWordEnabled)
        assertEquals(Dialect.LEBANESE, defaults.dialect)
    }

    @Test
    fun officialNovaDarkAndLightBrandTokensMatchSpec() {
        assertEquals(Color(0xFF0B0718), NovaDarkBgPrimary)
        assertEquals(Color(0xFFFFFFFF), NovaDarkTextPrimary)
        assertEquals(Color(0xFF8B5CF6), NovaPurplePrimary)

        assertEquals(Color(0xFFFAF9FF), NovaLightBgPrimary)
        assertEquals(Color(0xFF211936), NovaLightTextPrimary)
        assertEquals(Color(0xFF7541D8), NovaLightPurplePrimary)
    }

    @Test
    fun personaEngineReflectsAdultNonPreachyToneAndStrictAfterDarkGating() {
        val baseSettings = NovaSettingsState(
            displayName = "خالد",
            dialect = Dialect.EGYPTIAN,
            ageVerified = false,
            afterDarkEnabled = true,
            afterDarkLevel = AfterDarkLevel.BOLD
        )
        val standardPrompt = NovaPersonaEngine.buildSystemInstruction(
            settings = baseSettings,
            memories = emptyList(),
            isVoiceLive = false
        )
        assertTrue(standardPrompt.contains("للبالغين (+18)"))
        assertTrue(standardPrompt.contains("تجنبي الوعظ"))
        assertFalse(standardPrompt.contains("NOVA PRIVATE (+18)"))

        val verifiedSettings = baseSettings.copy(ageVerified = true)
        val privatePrompt = NovaPersonaEngine.buildSystemInstruction(
            settings = verifiedSettings,
            memories = emptyList(),
            isVoiceLive = false
        )
        assertTrue(privatePrompt.contains("NOVA PRIVATE (+18)"))
    }

    @Test
    fun afterDarkAgeGateEnforcesMinimumAge18() {
        assertTrue(AfterDarkManager.verifyAgeByBirthYear(birthYear = 2000, currentYear = 2026))
        assertTrue(AfterDarkManager.verifyAgeByBirthYear(birthYear = 2008, currentYear = 2026))
        assertFalse(AfterDarkManager.verifyAgeByBirthYear(birthYear = 2009, currentYear = 2026))
        assertFalse(AfterDarkManager.verifyAgeByBirthYear(birthYear = 1850, currentYear = 2026))
        assertFalse(AfterDarkManager.verifyAgeByBirthYear(birthYear = 2030, currentYear = 2026))
    }

    @Test
    fun contextCompactionAndDuplicateGuardPreserveStability() = runBlocking {
        val turns = (1..20).map { i ->
            ChatMessageDoc(
                id = "msg_$i",
                conversationId = "c_perf",
                role = if (i % 2 == 1) "user" else "model",
                text = "Turn $i content for context verification."
            )
        }
        val built = ConversationContextManager.buildContextHistory(
            messages = turns,
            conversationId = "c_perf",
            recentTurnsCount = 6
        )
        assertEquals(14, built.compactedOlderTurnsCount)
        assertEquals(8, built.history.size)

        var clock = 5000L
        val usage = UsageManager(
            policyProvider = { PlatformQuotaPolicy(maxRequestsPerDay = 10, duplicateGuardWindowMs = 1500L) },
            snapshotProvider = { PlatformUsageSnapshot(requestsToday = 0) },
            nowMs = { clock }
        )
        assertEquals(QuotaCheckResult.Allowed, usage.checkBeforeTextRequest("c_perf:hello"))
        assertTrue(usage.checkBeforeTextRequest("c_perf:hello") is QuotaCheckResult.Blocked)
        clock += 1600L
        assertEquals(QuotaCheckResult.Allowed, usage.checkBeforeTextRequest("c_perf:hello"))
    }
}
