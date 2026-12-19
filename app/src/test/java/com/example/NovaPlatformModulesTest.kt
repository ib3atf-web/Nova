package com.example

import com.example.domain.ChatArtifactKind
import com.example.file_analysis.MediaFileProcessor
import com.example.file_analysis.OoxmlDocumentWriter
import com.example.file_analysis.ProcessedAttachment
import com.example.studio.CodingWorkspaceEngine
import com.example.studio.StudioProjectFile
import com.example.studio.WebsiteBuilderEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

class NovaPlatformModulesTest {

    @Test
    fun `website multi-file marker parser extracts all files and preserves unmodified files on refinement`() {
        val raw = """
            ===PROJECT_TITLE===
            متجر النجوم
            ===PROJECT_SUMMARY===
            تم إنشاء متجر تفاعلي متكامل
            ===FILE: index.html===
            <!doctype html><html dir="rtl"><body><h1>متجر</h1></body></html>
            ===END_FILE===
            ===FILE: styles.css===
            body { margin: 0; }
            ===END_FILE===
            ===FILE: app.js===
            console.log('ready');
            ===END_FILE===
        """.trimIndent()

        val initial = WebsiteBuilderEngine.parseMultiFileProjectOutput(
            raw = raw,
            projectId = "web_1",
            prompt = "متجر إلكتروني",
            modelUsed = "gemini-4-hydrogen"
        )
        assertEquals("متجر النجوم", initial.title)
        assertEquals(3, initial.files.size)
        assertTrue(initial.files.any { it.path == "index.html" })

        val refineRaw = """
            ===PROJECT_TITLE===
            متجر النجوم المحدث
            ===PROJECT_SUMMARY===
            تم تحديث ملف التنسيقات فقط
            ===FILE: styles.css===
            body { margin: 0; background: #0f172a; }
            ===END_FILE===
        """.trimIndent()

        val refined = WebsiteBuilderEngine.parseMultiFileProjectOutput(
            raw = refineRaw,
            projectId = "web_1",
            prompt = "تحديث الخلفية",
            modelUsed = "gemini-4-hydrogen",
            existingProject = initial
        )
        assertEquals(3, refined.files.size)
        assertEquals("body { margin: 0; background: #0f172a; }", refined.files.first { it.path == "styles.css" }.content)
        assertTrue(refined.files.first { it.path == "index.html" }.content.contains("متجر"))
    }

    @Test
    fun `coding static checks detect unbalanced braces and compute file diffs`() {
        val broken = listOf(
            StudioProjectFile("Main.kt", "fun hello() { println(\"hi\")"),
            StudioProjectFile("data.json", "invalid json")
        )
        val diags = CodingWorkspaceEngine.runStaticCodeChecks(broken)
        assertTrue(diags.any { it.filePath == "Main.kt" && it.isError })
        assertTrue(diags.any { it.filePath == "data.json" && it.isError })

        val valid = listOf(StudioProjectFile("Main.kt", "fun hello() { println(\"hi\") }"))
        val okDiags = CodingWorkspaceEngine.runStaticCodeChecks(valid)
        assertFalse(okDiags.any { it.isError })

        val diffs = CodingWorkspaceEngine.computeFileDiffs(broken.take(1), valid)
        assertEquals(1, diffs.size)
        assertEquals("Main.kt", diffs.first().path)
    }

    @Test
    fun `ooxml docx xlsx pptx writers produce valid zip archives readable back with Arabic text`() {
        val tmpDir = kotlin.io.path.createTempDirectory("nova_ooxml_test").toFile()
        try {
            val md = """
                # دراسة جدوى مطعم سحابي
                
                ## الشريحة الأولى: الفكرة
                - تقليل التكاليف التشغيلية بنسبة 30%
                
                | البند | التكلفة |
                | --- | --- |
                | التجهيز | 15000 |
                | التسويق | 4500 |
            """.trimIndent()

            val docxFile = File(tmpDir, "report.docx")
            val xlsxFile = File(tmpDir, "sheet.xlsx")
            val pptxFile = File(tmpDir, "deck.pptx")

            OoxmlDocumentWriter.writeDocx("دراسة جدوى", md, docxFile)
            OoxmlDocumentWriter.writeXlsx("ميزانية المشروع", md, xlsxFile)
            OoxmlDocumentWriter.writePptx("عرض المشروع", md, pptxFile)

            assertTrue(docxFile.length() > 100)
            assertTrue(xlsxFile.length() > 100)
            assertTrue(pptxFile.length() > 100)

            ZipFile(docxFile).use { zip ->
                assertTrue(zip.getEntry("word/document.xml") != null)
            }
            ZipFile(xlsxFile).use { zip ->
                assertTrue(zip.getEntry("xl/worksheets/sheet1.xml") != null)
            }
            ZipFile(pptxFile).use { zip ->
                assertTrue(zip.getEntry("ppt/slides/slide1.xml") != null)
            }

            val docxText = docxFile.inputStream().use { MediaFileProcessor.extractDocxText(it) }
            val xlsxText = xlsxFile.inputStream().use { MediaFileProcessor.extractXlsxText(it) }
            val pptxText = pptxFile.inputStream().use { MediaFileProcessor.extractPptxText(it) }

            assertTrue(docxText.contains("مطعم سحابي"))
            assertTrue(xlsxText.contains("15000"))
            assertTrue(xlsxText.contains("التسويق"))
            assertTrue(pptxText.contains("الفكرة"))
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun `chat artifact kind resolves office formats and multi-file context formats cleanly`() {
        assertEquals(ChatArtifactKind.DOCX, ChatArtifactKind.fromKey("docx"))
        assertEquals(ChatArtifactKind.XLSX, ChatArtifactKind.fromKey("XLSX"))
        assertEquals(ChatArtifactKind.PPTX, ChatArtifactKind.fromKey("pptx"))

        val ctx = MediaFileProcessor.buildMultiFileComparisonContext(
            listOf(
                ProcessedAttachment("a.docx", "application/docx", emptyList(), "ملخص العقد الأول"),
                ProcessedAttachment("b.xlsx", "application/xlsx", emptyList(), "| السعر | 200 |")
            )
        )
        assertTrue(ctx.contains("a.docx"))
        assertTrue(ctx.contains("ملخص العقد الأول"))
        assertTrue(ctx.contains("200"))
    }
}
