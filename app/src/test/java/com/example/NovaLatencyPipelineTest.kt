package com.example

import com.example.adult_mode.AfterDarkManager
import com.example.ai.GeminiTextEngine
import com.example.domain.AfterDarkDialect
import com.example.domain.AfterDarkLevel
import com.example.domain.AfterDarkPersona
import com.example.domain.AfterDarkVocalStyle
import com.example.domain.Dialect
import com.example.domain.MemoryDoc
import com.example.domain.NovaSettingsState
import com.example.domain.NovaVoice
import com.example.domain.ResponseLength
import com.example.personality.NovaPersonaEngine
import com.example.voice.SpeechChunker
import com.example.voice.WakePhraseMatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NovaLatencyPipelineTest {

    @Test
    fun `speech chunker emits short first Arabic clause early`() {
        val shortFirstClause = "أهلاً بك يا صديقي، كيف أساعدك؟"
        val chunk = SpeechChunker.extractNextSpeakableChunk(shortFirstClause, isFirstChunk = true)
        assertNotNull("First short clause (>=16 chars) should flush at Arabic comma", chunk)
        assertEquals("أهلاً بك يا صديقي،", chunk)

        val tooShort = "أهلاً"
        assertNull(SpeechChunker.extractNextSpeakableChunk(tooShort, isFirstChunk = true))
    }

    @Test
    fun `persona engine defaults concise and expands on explicit user detail request`() {
        val defaultSettings = NovaSettingsState(dialect = Dialect.LEBANESE)
        assertEquals(ResponseLength.CONCISE, defaultSettings.responseLength)
        assertFalse(NovaPersonaEngine.wantsDetailedReply("ما هي عاصمة لبنان؟", defaultSettings))
        assertTrue(NovaPersonaEngine.wantsDetailedReply("اشرح لي الذكاء الاصطناعي بالتفصيل", defaultSettings))

        val concisePrompt = NovaPersonaEngine.buildSystemInstruction(
            settings = defaultSettings,
            memories = emptyList(),
            isVoiceLive = false,
            userText = "كيف الطقس في بيروت؟"
        )
        assertTrue(concisePrompt.contains("موجزة"))

        val detailedPrompt = NovaPersonaEngine.buildSystemInstruction(
            settings = defaultSettings,
            memories = emptyList(),
            isVoiceLive = false,
            userText = "اشرح لي الشبكات العصبية بالتفصيل"
        )
        assertTrue(detailedPrompt.contains("مفصلاً"))
    }

    @Test
    fun `wake phrase matcher recognizes Arabic, English, and transliterated NOVA triggers and extracts commands`() {
        val arWithCmd = WakePhraseMatcher.matchFromCandidates(listOf("يا نوفا افتح واتساب"))
        assertNotNull(arWithCmd)
        assertEquals("افتح واتساب", arWithCmd?.commandAfterWake)

        val enWithCmd = WakePhraseMatcher.matchFromCandidates(listOf("Hey NOVA what is the weather today"))
        assertNotNull(enWithCmd)
        assertEquals("what is the weather today", enWithCmd?.commandAfterWake)

        val arBare = WakePhraseMatcher.matchFromCandidates(listOf("يا نوڤا"))
        assertNotNull(arBare)
        assertNull(arBare?.commandAfterWake)

        val translit = WakePhraseMatcher.matchFromCandidates(listOf("هاي نوفا كم الساعة"))
        assertNotNull(translit)
        assertEquals("كم الساعة", translit?.commandAfterWake)

        val unrelated = WakePhraseMatcher.matchFromCandidates(listOf("مرحباً كيف الطقس اليوم", "open settings"))
        assertNull(unrelated)
    }

    @Test
    fun `persona engine enforces independent topic isolation and retains only registered memories`() {
        val registered = listOf(
            MemoryDoc(id = "m1", userId = "u1", category = "preference", content = "الاسم: أحمد")
        )
        val prompt = NovaPersonaEngine.buildSystemInstruction(
            settings = NovaSettingsState(displayName = "أحمد", memoryEnabled = true),
            memories = registered,
            isVoiceLive = false,
            userText = "مرحباً"
        )
        assertTrue(prompt.contains("كل محادثة جديدة موضوع مستقل تماماً"))
        assertTrue(prompt.contains("البيانات المسجلة للمستخدم"))
        assertTrue(prompt.contains("الاسم: أحمد"))
    }

    @Test
    fun `nova private personas, colloquial dialects including Saudi, boldness levels, and voice cues differ distinctly while preserving standard nova`() {
        // Normal mode stays clean and does not emit private voice/persona overlays
        val standardSettings = NovaSettingsState(ageVerified = false, afterDarkEnabled = true, afterDarkLevel = AfterDarkLevel.BOLD)
        assertFalse(AfterDarkManager.isAllowed(standardSettings))
        assertNull(AfterDarkManager.buildVoiceExpressionCue(standardSettings))
        assertEquals("", AfterDarkManager.buildSystemOverlay(standardSettings))

        // Distinct instructions, greetings, and voice tone cues across all 8 personas
        val prompts = AfterDarkPersona.entries.map { p ->
            val s = NovaSettingsState(
                ageVerified = true,
                afterDarkEnabled = true,
                afterDarkLevel = AfterDarkLevel.BOLD,
                afterDarkPersona = p
            )
            NovaPersonaEngine.buildSystemInstruction(s, emptyList(), isVoiceLive = false, userText = "جهزت نفسي للخروج")
        }.toSet()
        assertEquals("Each of the 8 personas should generate distinct system instructions", AfterDarkPersona.entries.size, prompts.size)

        val greetings = AfterDarkPersona.entries.map { p ->
            NovaPersonaEngine.buildGreeting(
                NovaSettingsState(
                    ageVerified = true,
                    afterDarkEnabled = true,
                    afterDarkLevel = AfterDarkLevel.ROMANTIC,
                    afterDarkPersona = p
                )
            )
        }.toSet()
        assertEquals("Each of the 8 personas should have a unique greeting", AfterDarkPersona.entries.size, greetings.size)

        // All 3 boldness levels change persona instruction & voice cue
        val levelInstructions = listOf(AfterDarkLevel.ROMANTIC, AfterDarkLevel.BOLD, AfterDarkLevel.MATURE).map { lvl ->
            AfterDarkManager.buildSystemOverlay(
                NovaSettingsState(
                    ageVerified = true,
                    afterDarkEnabled = true,
                    afterDarkLevel = lvl,
                    afterDarkPersona = AfterDarkPersona.EGYPTIAN_SPARK
                )
            )
        }.toSet()
        assertEquals(3, levelInstructions.size)

        val voiceCues = listOf(AfterDarkLevel.ROMANTIC, AfterDarkLevel.BOLD, AfterDarkLevel.MATURE).mapNotNull { lvl ->
            AfterDarkManager.buildVoiceExpressionCue(
                NovaSettingsState(
                    ageVerified = true,
                    afterDarkEnabled = true,
                    afterDarkLevel = lvl,
                    afterDarkPersona = AfterDarkPersona.LEBANESE_CHIC,
                    afterDarkDialect = AfterDarkDialect.SAUDI
                )
            )
        }.toSet()
        assertEquals(3, voiceCues.size)
        assertTrue(voiceCues.first().contains("Saudi Arabic accent"))

        // Saudi and Egyptian dialects lock colloquial speech and forbid auto-switching to MSA
        val saudiPrompt = NovaPersonaEngine.buildSystemInstruction(
            settings = NovaSettingsState(
                ageVerified = true,
                afterDarkEnabled = true,
                afterDarkLevel = AfterDarkLevel.MATURE,
                afterDarkPersona = AfterDarkPersona.GULF_CHARM,
                afterDarkDialect = AfterDarkDialect.SAUDI
            ),
            memories = emptyList(),
            isVoiceLive = true
        )
        assertTrue(saudiPrompt.contains("السعودية"))
        assertTrue(saudiPrompt.contains("لا تنتقلي للفصحى"))
    }

    @Test
    fun `nova private voice call pairs persona voices, differentiates all 5 vocal styles, and builds live expressive prompt`() {
        // Each persona resolves to its paired NovaVoice when afterDarkUsePersonaVoice is enabled
        AfterDarkPersona.entries.forEach { persona ->
            val paired = AfterDarkManager.effectivePrivateVoice(
                NovaSettingsState(
                    voice = NovaVoice.ERINOME,
                    ageVerified = true,
                    afterDarkEnabled = true,
                    afterDarkLevel = AfterDarkLevel.BOLD,
                    afterDarkPersona = persona,
                    afterDarkUsePersonaVoice = true
                )
            )
            assertEquals(persona.recommendedVoice, paired)
        }

        // Disabling persona voice override or leaving After Dark falls back to base settings.voice
        val fallbackManual = AfterDarkManager.effectivePrivateVoice(
            NovaSettingsState(
                voice = NovaVoice.ZEPHYR,
                ageVerified = true,
                afterDarkEnabled = true,
                afterDarkLevel = AfterDarkLevel.BOLD,
                afterDarkPersona = AfterDarkPersona.PARTY_GIRL,
                afterDarkUsePersonaVoice = false
            )
        )
        assertEquals(NovaVoice.ZEPHYR, fallbackManual)

        val fallbackStandard = AfterDarkManager.effectivePrivateVoice(
            NovaSettingsState(
                voice = NovaVoice.LEDA,
                ageVerified = false,
                afterDarkEnabled = true,
                afterDarkLevel = AfterDarkLevel.BOLD,
                afterDarkUsePersonaVoice = true
            )
        )
        assertEquals(NovaVoice.LEDA, fallbackStandard)

        // All 5 vocal styles generate distinct live overlays and distinct voice expression cues
        val liveOverlays = AfterDarkVocalStyle.entries.map { style ->
            AfterDarkManager.buildSystemOverlay(
                NovaSettingsState(
                    ageVerified = true,
                    afterDarkEnabled = true,
                    afterDarkLevel = AfterDarkLevel.BOLD,
                    afterDarkPersona = AfterDarkPersona.ROMANTIC_SOUL,
                    afterDarkVocalStyle = style
                ),
                isVoiceLive = true
            )
        }.toSet()
        assertEquals(5, liveOverlays.size)

        val styleCues = AfterDarkVocalStyle.entries.mapNotNull { style ->
            AfterDarkManager.buildVoiceExpressionCue(
                NovaSettingsState(
                    ageVerified = true,
                    afterDarkEnabled = true,
                    afterDarkLevel = AfterDarkLevel.ROMANTIC,
                    afterDarkPersona = AfterDarkPersona.NIGHT_MYSTERY,
                    afterDarkVocalStyle = style,
                    afterDarkDialect = AfterDarkDialect.EGYPTIAN
                )
            )
        }.toSet()
        assertEquals(5, styleCues.size)

        // Live instruction enforces natural pauses, whispers, laughs, non-sexual expressive sighs, and privacy
        val liveCallOverlay = liveOverlays.first()
        assertTrue(liveCallOverlay.contains("المحادثة الصوتية الخاصة"))
        assertTrue(liveCallOverlay.contains("همسات تمثيلية خفيفة"))
        assertTrue(liveCallOverlay.contains("تنهيدات تعبيرية خفيفة غير جنسية"))
        assertTrue(liveCallOverlay.contains("لا يتم حفظ التسجيلات الصوتية"))
        assertTrue(liveCallOverlay.contains("يُمنع أي محتوى جنسي إباحي صريح"))
    }

    @Test
    fun `tool intent regex avoids false positives on regular chat while matching real device actions`() {
        val engine = GeminiTextEngine()

        // Everyday conversational prompts should NOT upload all 13 tool schemas
        assertFalse(engine.needsDeviceOrSearchTools("اشرح لي نظرية النسبية اليوم ببساطة"))
        assertFalse(engine.needsDeviceOrSearchTools("اقرأ هذا البيت الشعري واشرحه الآن"))
        assertFalse(engine.needsDeviceOrSearchTools("ما رأيك في تطبيق هذه الفكرة؟"))

        // Explicit device/tool requests MUST attach function declarations
        assertTrue(engine.needsDeviceOrSearchTools("افتح واتساب الآن"))
        assertTrue(engine.needsDeviceOrSearchTools("اقرأ الشاشة الحالية"))
        assertTrue(engine.needsDeviceOrSearchTools("ذكرني بموعد الطبيب بعد 30 دقيقة"))
        assertTrue(engine.needsDeviceOrSearchTools("شغل الفلاش"))
        assertTrue(engine.needsDeviceOrSearchTools("ابحث عن أسعار الذهب"))
    }

    @Test
    fun `deterministic virtual-time comparison before vs after streaming and pipelined TTS`() = runTest {
        // Model & TTS schedule under controlled coroutine virtual clock (no live network in test env)
        val shortTokens = listOf("أهلاً بك، ", "الجو اليوم ", "مشمس ومعتدل.")
        val longTokens = listOf(
            "الذكاء الاصطناعي يعتمد على الشبكات العصبية، ",
            "حيث تتعلم النماذج من البيانات الضخمة. ",
            "بعد ذلك تستطيع فهم اللغة وتوليد الإجابات بسرعة، ",
            "مع إمكانية تنفيذ المهام اليومية بدقة عالية."
        )

        // --- SHORT QUESTION ---
        val shortBefore = simulateLegacyWaitThenSerialTts(
            tokens = shortTokens,
            ttftDelayMs = 350L,
            perTokenDelayMs = 120L,
            ttsSynthDelayMs = 450L,
            ttsPlayPerClauseMs = 600L
        )
        val shortAfter = simulateOptimizedStreamingAndPipelinedTts(
            tokens = shortTokens,
            ttftDelayMs = 350L,
            perTokenDelayMs = 120L,
            ttsSynthDelayMs = 450L,
            ttsPlayPerClauseMs = 600L
        )

        assertTrue(shortAfter.firstTextMs < shortBefore.firstTextMs)
        assertTrue(shortAfter.audioStartMs < shortBefore.audioStartMs)
        assertTrue(shortAfter.audioCompleteMs <= shortBefore.audioCompleteMs)

        // --- LONG QUESTION ---
        val longBefore = simulateLegacyWaitThenSerialTts(
            tokens = longTokens,
            ttftDelayMs = 400L,
            perTokenDelayMs = 150L,
            ttsSynthDelayMs = 480L,
            ttsPlayPerClauseMs = 700L
        )
        val longAfter = simulateOptimizedStreamingAndPipelinedTts(
            tokens = longTokens,
            ttftDelayMs = 400L,
            perTokenDelayMs = 150L,
            ttsSynthDelayMs = 480L,
            ttsPlayPerClauseMs = 700L
        )

        assertTrue(longAfter.firstTextMs < longBefore.firstTextMs)
        assertTrue(longAfter.audioStartMs < longBefore.audioStartMs)
        assertTrue(longAfter.audioCompleteMs < longBefore.audioCompleteMs)

        println(
            "PERF_BENCH_SHORT_BEFORE: firstText=${shortBefore.firstTextMs}ms textDone=${shortBefore.textCompleteMs}ms audioStart=${shortBefore.audioStartMs}ms audioDone=${shortBefore.audioCompleteMs}ms"
        )
        println(
            "PERF_BENCH_SHORT_AFTER:  firstText=${shortAfter.firstTextMs}ms textDone=${shortAfter.textCompleteMs}ms audioStart=${shortAfter.audioStartMs}ms audioDone=${shortAfter.audioCompleteMs}ms"
        )
        println(
            "PERF_BENCH_LONG_BEFORE:  firstText=${longBefore.firstTextMs}ms textDone=${longBefore.textCompleteMs}ms audioStart=${longBefore.audioStartMs}ms audioDone=${longBefore.audioCompleteMs}ms"
        )
        println(
            "PERF_BENCH_LONG_AFTER:   firstText=${longAfter.firstTextMs}ms textDone=${longAfter.textCompleteMs}ms audioStart=${longAfter.audioStartMs}ms audioDone=${longAfter.audioCompleteMs}ms"
        )
    }

    private data class SimMetrics(
        val firstTextMs: Long,
        val textCompleteMs: Long,
        val audioStartMs: Long,
        val audioCompleteMs: Long
    )

    private suspend fun kotlinx.coroutines.test.TestScope.simulateLegacyWaitThenSerialTts(
        tokens: List<String>,
        ttftDelayMs: Long,
        perTokenDelayMs: Long,
        ttsSynthDelayMs: Long,
        ttsPlayPerClauseMs: Long
    ): SimMetrics {
        val start = currentTime
        val sb = StringBuilder()
        delay(ttftDelayMs)
        tokens.forEachIndexed { idx, tok ->
            if (idx > 0) delay(perTokenDelayMs)
            sb.append(tok)
        }
        // Legacy waited until full text finished before showing/speaking
        val textDone = currentTime - start
        val firstText = textDone

        val clauses = sb.toString().split("، ", ". ").filter { it.isNotBlank() }
        var audioStart = -1L
        for (c in clauses) {
            delay(ttsSynthDelayMs)
            if (audioStart < 0) audioStart = currentTime - start
            delay(ttsPlayPerClauseMs)
        }
        val audioDone = currentTime - start
        return SimMetrics(firstText, textDone, audioStart, audioDone)
    }

    private suspend fun kotlinx.coroutines.test.TestScope.simulateOptimizedStreamingAndPipelinedTts(
        tokens: List<String>,
        ttftDelayMs: Long,
        perTokenDelayMs: Long,
        ttsSynthDelayMs: Long,
        ttsPlayPerClauseMs: Long
    ): SimMetrics {
        val start = currentTime
        var firstText = -1L
        var textDone = -1L
        var audioStart = -1L
        var audioDone = -1L

        val clauseChannel = Channel<String>(Channel.UNLIMITED)
        val prefetchedAudio = Channel<Channel<Long>>(capacity = 2)

        val producerJob = launch {
            try {
                for (clause in clauseChannel) {
                    val ready = Channel<Long>(1)
                    prefetchedAudio.send(ready)
                    launch {
                        delay(ttsSynthDelayMs)
                        ready.send(ttsPlayPerClauseMs)
                        ready.close()
                    }
                }
            } finally {
                prefetchedAudio.close()
            }
        }

        val playerJob = launch {
            for (ready in prefetchedAudio) {
                for (playMs in ready) {
                    if (audioStart < 0) audioStart = currentTime - start
                    delay(playMs)
                }
            }
            audioDone = currentTime - start
        }

        val accumulated = StringBuilder()
        var spokenLen = 0
        flow {
            delay(ttftDelayMs)
            tokens.forEachIndexed { idx, tok ->
                if (idx > 0) delay(perTokenDelayMs)
                emit(tok)
            }
        }.collect { delta ->
            if (firstText < 0) firstText = currentTime - start
            accumulated.append(delta)
            if (accumulated.length > spokenLen) {
                val slice = accumulated.substring(spokenLen)
                val ready = SpeechChunker.extractNextSpeakableChunk(slice, isFirstChunk = spokenLen == 0)
                if (ready != null) {
                    spokenLen += ready.length
                    clauseChannel.trySend(ready.trim())
                }
            }
        }
        textDone = currentTime - start
        val remaining = accumulated.substring(spokenLen).trim()
        if (remaining.isNotBlank()) clauseChannel.trySend(remaining)
        clauseChannel.close()

        producerJob.join()
        playerJob.join()
        return SimMetrics(firstText, textDone, audioStart, audioDone)
    }
}
