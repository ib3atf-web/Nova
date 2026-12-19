package com.example

import com.example.domain.GenerationProgressState
import com.example.domain.GenerationTaskDetector
import com.example.domain.GenerationTaskKind
import com.example.domain.NovaAiMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaGenerationAnimationsTest {

    @Test
    fun detectsTaskKindsAcrossArabicAndEnglishPrompts() {
        assertEquals(
            GenerationTaskKind.IMAGE,
            GenerationTaskDetector.detect("أنشئ صورة لمدينة مستقبلية في الليل", NovaAiMode.AUTO)
        )
        assertEquals(
            GenerationTaskKind.IMAGE_EDIT,
            GenerationTaskDetector.detect("عدّل الصورة وغير الخلفية إلى شاطئ", NovaAiMode.AUTO, hasAttachedImages = true)
        )
        assertEquals(
            GenerationTaskKind.IMAGE_EDIT,
            GenerationTaskDetector.detect("أضف إضاءة دافئة", NovaAiMode.AUTO, hasAttachedImages = true)
        )
        assertEquals(
            GenerationTaskKind.DOCUMENT,
            GenerationTaskDetector.detect("اعملي دراسة جدوى كاملة بصيغة PDF", NovaAiMode.AUTO)
        )
        assertEquals(
            GenerationTaskKind.TABLE,
            GenerationTaskDetector.detect("اعمل جدول مقارنة بين آيفون وسامسونج", NovaAiMode.AUTO)
        )
        assertEquals(
            GenerationTaskKind.CODE,
            GenerationTaskDetector.detect("اكتب كود Python لتحليل البيانات", NovaAiMode.AUTO)
        )
        assertEquals(
            GenerationTaskKind.SEARCH,
            GenerationTaskDetector.detect("ما هي أسعار الذهب اليوم؟", NovaAiMode.WEB_SEARCH)
        )
        assertEquals(
            GenerationTaskKind.THINKING,
            GenerationTaskDetector.detect("أهلاً بك، كيف حالك؟", NovaAiMode.AUTO)
        )
    }

    @Test
    fun progressCurveIsMonotonicAndCapsBelowHundredUntilRealCompletion() {
        val est = GenerationTaskKind.IMAGE.estimatedDurationMs
        val samples = listOf(0L, 1_000L, 3_000L, 6_000L, 12_000L, 25_000L, 60_000L)
            .map { GenerationTaskDetector.computeProgressPercent(it, est) }

        assertEquals(4, samples.first())
        for (i in 1 until samples.size) {
            assertTrue("Expected monotonic progress at index $i: $samples", samples[i] >= samples[i - 1])
        }
        assertTrue("Progress must stay <= 96 while running: $samples", samples.all { it <= 96 })
        assertTrue("Progress should advance meaningfully by estimated duration", samples[4] >= 70)
    }

    @Test
    fun stageLabelsAndBadgesAndTimerFormattingWorkProperly() {
        val early = GenerationTaskDetector.pickStageLabel(GenerationTaskKind.IMAGE, 10)
        val mid = GenerationTaskDetector.pickStageLabel(GenerationTaskKind.IMAGE, 45)
        val late = GenerationTaskDetector.pickStageLabel(GenerationTaskKind.IMAGE, 90)
        assertEquals(GenerationTaskKind.IMAGE.stagesAr.first(), early)
        assertEquals(GenerationTaskKind.IMAGE.stagesAr[1], mid)
        assertEquals(GenerationTaskKind.IMAGE.stagesAr.last(), late)

        assertEquals("00:00", GenerationTaskDetector.formatElapsed(0L))
        assertEquals("00:09", GenerationTaskDetector.formatElapsed(9_200L))
        assertEquals("01:05", GenerationTaskDetector.formatElapsed(65_000L))

        assertEquals("PDF", GenerationTaskDetector.formatBadgeForPrompt(GenerationTaskKind.DOCUMENT, "أرسل ملف pdf"))
        assertEquals("Word DOC", GenerationTaskDetector.formatBadgeForPrompt(GenerationTaskKind.DOCUMENT, "تقرير word"))
        assertEquals("Excel / CSV", GenerationTaskDetector.formatBadgeForPrompt(GenerationTaskKind.TABLE, "ملف excel"))
        assertEquals("جدول منظم", GenerationTaskDetector.formatBadgeForPrompt(GenerationTaskKind.TABLE, "اعمل جدول مقارنة"))

        val state = GenerationProgressState(kind = GenerationTaskKind.IMAGE, elapsedMs = 7_500L)
        assertEquals("00:07", state.formattedElapsed)
    }

    @Test
    fun normalizesArabicSpellingVariantsForImageDetection() {
        assertEquals(
            "انشاء صوره لقطه في الفضاء",
            GenerationTaskDetector.normalizeArabic("إنشاء صُورة لِقطّة في الفضاء")
        )
        assertEquals(
            "عدل علي الصوره",
            GenerationTaskDetector.normalizeArabic("عدِّل على الصّورة")
        )
    }

    @Test
    fun detectsExplicitImageCreateAndEditAcrossDialectsAndExcludesCode() {
        val createPrompts = listOf(
            "انشاء صوره لقطه",
            "إنشاء صورة سيارة رياضية",
            "اعملي صورة قهوة عربية",
            "ممكن تعملي صورة لغروب الشمس",
            "عاوز صوره غروب علي البحر",
            "سوي لي صورة جبل ثلجي",
            "ولّد لي صورة لمكتب أنيق",
            "صمم لي شعار لشركة تقنية",
            "صورة لمدينة مستقبلية ليلاً",
            "create an image of a desert oasis"
        )
        for (prompt in createPrompts) {
            assertTrue(
                "Expected image create/edit detection for: $prompt",
                GenerationTaskDetector.isExplicitImageGenerationOrEdit(prompt)
            )
        }

        val editPromptsNoAttachment = listOf(
            "عدل علي صوره",
            "تعديل الصورة غير الخلفية",
            "غيّر لي الخلفية إلى شاطئ",
            "شيل الخلفية من الصورة",
            "edit this photo make it bright"
        )
        for (prompt in editPromptsNoAttachment) {
            assertTrue(
                "Expected explicit image edit detection for: $prompt",
                GenerationTaskDetector.isExplicitImageEdit(prompt, hasAttachedImages = false)
            )
            assertTrue(
                "Expected image generation/edit routing for: $prompt",
                GenerationTaskDetector.isExplicitImageGenerationOrEdit(prompt, hasAttachedImages = false)
            )
        }

        assertTrue(
            GenerationTaskDetector.isExplicitImageEdit("أضف إضاءة دافئة", hasAttachedImages = true)
        )
        assertTrue(
            !GenerationTaskDetector.isExplicitImageEdit("ما المكتوب في هذه الصورة؟", hasAttachedImages = true)
        )
        assertTrue(
            !GenerationTaskDetector.isExplicitImageGenerationOrEdit("اشرح هذه الصورة", hasAttachedImages = true)
        )

        val codingPrompts = listOf(
            "اكتب كود SVG لرسم صورة قطة",
            "اشرح لي كود HTML لعرض صورة",
            "اكتب دالة Python لمعالجة الصور",
            "create an svg code for a mountain image"
        )
        for (prompt in codingPrompts) {
            assertTrue(
                "Expected coding prompt to be excluded from image engine: $prompt",
                !GenerationTaskDetector.isExplicitImageGenerationOrEdit(prompt)
            )
            assertEquals(
                GenerationTaskKind.CODE,
                GenerationTaskDetector.detect(prompt, NovaAiMode.AUTO)
            )
        }

        // Document attachments must never hijack into image generation
        assertTrue(
            !GenerationTaskDetector.isExplicitImageGenerationOrEdit(
                "اعملي صورة توضيحية",
                hasAttachedImages = false,
                hasAttachedDoc = true
            )
        )
    }

    @Test
    fun textEngineEnablesToolsAndBlocksNativeSearchForImagePrompts() {
        val textEngine = com.example.ai.GeminiTextEngine()
        assertTrue(textEngine.needsDeviceOrSearchTools("انشاء صوره لقطه"))
        assertTrue(textEngine.needsDeviceOrSearchTools("عدل علي الصوره وغير الخلفيه"))
        assertTrue(!textEngine.shouldUseNativeGoogleSearch("انشاء صوره لقطه", NovaAiMode.WEB_SEARCH))
        assertTrue(!textEngine.shouldUseNativeGoogleSearch("ممكن تعملي صورة لغروب الشمس", NovaAiMode.AUTO))
    }
}
