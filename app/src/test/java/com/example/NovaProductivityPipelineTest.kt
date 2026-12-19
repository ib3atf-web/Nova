package com.example

import com.example.ai.GeminiTextEngine
import com.example.domain.ChatArtifact
import com.example.domain.ChatArtifactCodec
import com.example.domain.ChatArtifactKind
import com.example.domain.NovaAiMode
import com.example.domain.NovaSettingsState
import com.example.domain.ResponseLength
import com.example.file_analysis.MarkdownBlock
import com.example.file_analysis.MarkdownTableParser
import com.example.personality.NovaPersonaEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaProductivityPipelineTest {

    @Test
    fun `markdown table parser splits Arabic feasibility study prose and tables`() {
        val sampleMarkdown = """
            # دراسة جدوى مشروع مقهى مختص

            مقدمة مختصرة عن السوق المستهدف.

            | البند | التكلفة المتوقعة | النسبة |
            | --- | --- | --- |
            | الإيجار السنوي | 45,000 ريال | 30% |
            | التجهيزات والديكور | 75,000 ريال | 50% |
            | التسويق الافتتاحي | 30,000 ريال | 20% |

            ## التوصيات النهائية
            يوصى بالبدء بخطة تشغيل تدريجية.
        """.trimIndent()

        val blocks = MarkdownTableParser.splitBlocks(sampleMarkdown)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.ProseOrCode)
        assertTrue(blocks[1] is MarkdownBlock.Table)
        assertTrue(blocks[2] is MarkdownBlock.ProseOrCode)

        val table = blocks[1] as MarkdownBlock.Table
        assertEquals(listOf("البند", "التكلفة المتوقعة", "النسبة"), table.headers)
        assertEquals(3, table.rows.size)
        assertEquals("التجهيزات والديكور", table.rows[1][0])
        assertEquals("50%", table.rows[1][2])
    }

    @Test
    fun `markdown table parser generates UTF-8 BOM CSV with escaped quotes`() {
        val table = MarkdownBlock.Table(
            headers = listOf("العنصر", "ملاحظة"),
            rows = listOf(
                listOf("باقة \"النخبة\"", "مناسبة جداً"),
                listOf("خطة شهرية", "100 ريال")
            )
        )

        val csv = MarkdownTableParser.tableToCsv(table)
        assertTrue("CSV must start with UTF-8 BOM for Arabic Excel", csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"العنصر\",\"ملاحظة\""))
        assertTrue(csv.contains("\"باقة \"\"النخبة\"\"\",\"مناسبة جداً\""))
    }

    @Test
    fun `chat artifact codec encodes and decodes PDF CSV DOC and IMAGE artifacts cleanly`() {
        val original = listOf(
            ChatArtifact(
                id = "art_pdf_1",
                kind = ChatArtifactKind.PDF,
                fileName = "feasibility_study.pdf",
                filePath = "/data/user/0/com.example/files/exports/feasibility_study.pdf",
                mimeType = "application/pdf",
                sizeBytes = 24_500L,
                previewNote = "دراسة جدوى شاملة"
            ),
            ChatArtifact(
                id = "art_img_2",
                kind = ChatArtifactKind.IMAGE,
                fileName = "nova_edit.png",
                filePath = "/data/user/0/com.example/files/exports/nova_edit.png",
                mimeType = "image/png",
                sizeBytes = 128_000L,
                previewNote = "تعديل الخلفية إلى ليل نيون"
            )
        )

        val encoded = ChatArtifactCodec.encode(original)
        val decoded = ChatArtifactCodec.decode(encoded)

        assertEquals(2, decoded.size)
        assertEquals(ChatArtifactKind.PDF, decoded[0].kind)
        assertEquals("feasibility_study.pdf", decoded[0].fileName)
        assertEquals(24_500L, decoded[0].sizeBytes)
        assertEquals(ChatArtifactKind.IMAGE, decoded[1].kind)
        assertEquals("nova_edit.png", decoded[1].fileName)
    }

    @Test
    fun `persona engine detects long-form feasibility studies tables and document exports`() {
        val conciseSettings = NovaSettingsState(responseLength = ResponseLength.CONCISE)

        assertTrue(NovaPersonaEngine.wantsDetailedReply("اعمل لي دراسة جدوى لمشروع متجر إلكتروني", conciseSettings))
        assertTrue(NovaPersonaEngine.wantsStructuredDocumentOrTable("ابغى جدول مقارنة بين الخطط وارسلها PDF"))
        assertTrue(NovaPersonaEngine.wantsStructuredDocumentOrTable("جهز ملف excel للرواتب"))
        assertFalse(NovaPersonaEngine.wantsStructuredDocumentOrTable("مرحبا كيف حالك اليوم؟"))
    }

    @Test
    fun `text engine activates tool routing for PDF Excel feasibility and image edit prompts`() {
        val engine = GeminiTextEngine(clockMs = { 0L })

        assertTrue(engine.needsDeviceOrSearchTools("اعمل دراسة جدوى وأرسلها لي PDF"))
        assertTrue(engine.needsDeviceOrSearchTools("صمم جدول مقارنة وصدره Excel"))
        assertTrue(engine.needsDeviceOrSearchTools("عدّل الصورة المرفقة واجعل الخلفية غروب"))
        assertTrue(engine.needsDeviceOrSearchTools("ارسم لي شعار عصري لمقهى"))
        assertFalse(engine.needsDeviceOrSearchTools("صباح الخير يا نوفا كيفك"))
    }

    @Test
    fun `native Google Search grounding activates for live queries and WEB_SEARCH mode without mixing device tools`() {
        val engine = GeminiTextEngine(clockMs = { 0L })

        assertTrue(engine.shouldUseNativeGoogleSearch("ما هو سعر الذهب اليوم؟", NovaAiMode.AUTO))
        assertTrue(engine.shouldUseNativeGoogleSearch("أخبار التكنولوجيا اليوم", NovaAiMode.AUTO))
        assertTrue(engine.shouldUseNativeGoogleSearch("لخص لي موضوع الذكاء الاصطناعي", NovaAiMode.WEB_SEARCH))

        // Must never override PDF/Image/Device action prompts
        assertFalse(engine.shouldUseNativeGoogleSearch("اعمل دراسة جدوى وأرسلها PDF", NovaAiMode.WEB_SEARCH))
        assertFalse(engine.shouldUseNativeGoogleSearch("عدّل الصورة المرفقة", NovaAiMode.WEB_SEARCH))
        assertFalse(engine.shouldUseNativeGoogleSearch("افتح تطبيق واتساب", NovaAiMode.WEB_SEARCH))
    }

    @Test
    fun `persona engine injects specialized instructions for Pro Thinking, Coding, and Study modes`() {
        val base = NovaSettingsState()
        val proPrompt = NovaPersonaEngine.buildSystemInstruction(base, emptyList(), isVoiceLive = false, userText = "حلل الخطة", aiMode = NovaAiMode.PRO_THINKING)
        val codingPrompt = NovaPersonaEngine.buildSystemInstruction(base, emptyList(), isVoiceLive = false, userText = "اكتب كود", aiMode = NovaAiMode.CODING)
        val studyPrompt = NovaPersonaEngine.buildSystemInstruction(base, emptyList(), isVoiceLive = false, userText = "اشرح لي", aiMode = NovaAiMode.STUDY)

        assertTrue(proPrompt.contains("التفكير العميق Pro"))
        assertTrue(codingPrompt.contains("البرمجة"))
        assertTrue(studyPrompt.contains("الشرح والتبسيط"))
        assertEquals(NovaAiMode.PRO_THINKING, NovaAiMode.fromKey("pro_thinking"))
    }

    @Test
    fun `chat artifact codec preserves AUDIO voice recording artifacts`() {
        val voiceArt = ChatArtifact(
            id = "aud_voice_1",
            kind = ChatArtifactKind.AUDIO,
            fileName = "voice_1700000.m4a",
            filePath = "/data/user/0/com.example/files/exports/voice_1700000.m4a",
            mimeType = "audio/mp4",
            sizeBytes = 42_100L,
            previewNote = "00:14"
        )
        val decoded = ChatArtifactCodec.decode(ChatArtifactCodec.encode(listOf(voiceArt)))
        assertEquals(1, decoded.size)
        assertEquals(ChatArtifactKind.AUDIO, decoded[0].kind)
        assertEquals("audio/mp4", decoded[0].mimeType)
        assertEquals("00:14", decoded[0].previewNote)
    }
}
