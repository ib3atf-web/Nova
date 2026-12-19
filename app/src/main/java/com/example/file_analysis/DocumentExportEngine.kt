package com.example.file_analysis

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.ChatArtifact
import com.example.domain.ChatArtifactKind
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface MarkdownBlock {
    data class ProseOrCode(val rawText: String) : MarkdownBlock
    data class Table(
        val headers: List<String>,
        val rows: List<List<String>>
    ) : MarkdownBlock
}

object MarkdownTableParser {

    private val SEPARATOR_CELL_REGEX = Regex("^:?-{2,}:?$")

    fun splitBlocks(markdown: String): List<MarkdownBlock> {
        val out = mutableListOf<MarkdownBlock>()
        val lines = markdown.lines()
        val proseBuffer = StringBuilder()
        var inCodeFence = false
        var i = 0

        fun flushProse() {
            val text = proseBuffer.toString().trim('\n', '\r')
            if (text.isNotBlank()) {
                out.add(MarkdownBlock.ProseOrCode(text))
            }
            proseBuffer.clear()
        }

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
                proseBuffer.append(line).append('\n')
                i++
                continue
            }

            if (!inCodeFence && i + 1 < lines.size && isPotentialTableRow(trimmed) && isTableSeparatorLine(lines[i + 1].trim())) {
                flushProse()
                val headers = parseCells(trimmed)
                i += 2 // skip header and separator
                val rows = mutableListOf<List<String>>()
                while (i < lines.size) {
                    val rowTrimmed = lines[i].trim()
                    if (!isPotentialTableRow(rowTrimmed) || isTableSeparatorLine(rowTrimmed)) {
                        break
                    }
                    val parsed = parseCells(rowTrimmed)
                    if (parsed.isNotEmpty()) {
                        val normalized = if (parsed.size < headers.size) {
                            parsed + List(headers.size - parsed.size) { "" }
                        } else {
                            parsed.take(headers.size)
                        }
                        rows.add(normalized)
                    }
                    i++
                }
                if (headers.isNotEmpty()) {
                    out.add(MarkdownBlock.Table(headers = headers, rows = rows))
                }
                continue
            }

            proseBuffer.append(line).append('\n')
            i++
        }
        flushProse()
        return out
    }

    fun extractAllTables(markdown: String): List<MarkdownBlock.Table> =
        splitBlocks(markdown).filterIsInstance<MarkdownBlock.Table>()

    fun tableToCsv(table: MarkdownBlock.Table): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for proper Arabic rendering in Excel
        fun escapeCsv(value: String): String {
            val cleaned = cleanInlineFormatting(value)
            val escaped = cleaned.replace("\"", "\"\"")
            return "\"$escaped\""
        }
        sb.append(table.headers.joinToString(",") { escapeCsv(it) }).append("\r\n")
        table.rows.forEach { row ->
            sb.append(row.joinToString(",") { escapeCsv(it) }).append("\r\n")
        }
        return sb.toString()
    }

    fun tableToTsvForClipboard(table: MarkdownBlock.Table): String {
        val sb = StringBuilder()
        sb.append(table.headers.joinToString("\t") { cleanInlineFormatting(it) }).append('\n')
        table.rows.forEach { row ->
            sb.append(row.joinToString("\t") { cleanInlineFormatting(it) }).append('\n')
        }
        return sb.toString().trimEnd()
    }

    fun cleanInlineFormatting(text: String): String =
        text.replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .trim()

    internal fun isPotentialTableRow(line: String): Boolean {
        val pipeCount = line.count { it == '|' }
        return pipeCount >= 2 || (line.contains('|') && line.split('|').count { it.trim().isNotEmpty() } >= 2)
    }

    internal fun isTableSeparatorLine(line: String): Boolean {
        if (!line.contains('|') || !line.contains('-')) return false
        val cells = parseCells(line)
        return cells.isNotEmpty() && cells.all { SEPARATOR_CELL_REGEX.matches(it.trim()) }
    }

    internal fun parseCells(line: String): List<String> {
        val stripped = line.trim().removePrefix("|").removeSuffix("|")
        return stripped.split('|').map { it.trim() }
    }
}

object DocumentExportEngine {

    private const val PAGE_WIDTH = 595   // A4 points @72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 40
    private const val MARGIN_TOP = 56
    private const val MARGIN_BOTTOM = 50
    private val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_H * 2)

    private fun exportsDir(context: Context): File =
        File(context.filesDir, "exports").apply { mkdirs() }

    private fun sanitizeFileName(rawTitle: String, fallback: String): String {
        val clean = rawTitle.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\n\\r]+"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('_')
            .take(42)
        return if (clean.isBlank()) fallback else clean
    }

    fun saveImageArtifact(
        context: Context,
        bitmap: Bitmap,
        titleHint: String = "NOVA_Image"
    ): Result<ChatArtifact> {
        return try {
            val base = sanitizeFileName(titleHint, "NOVA_Image")
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "${base}_$stamp.png"
            val file = File(exportsDir(context), fileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            Result.success(
                ChatArtifact(
                    id = "art_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    kind = ChatArtifactKind.IMAGE,
                    fileName = fileName,
                    filePath = file.absolutePath,
                    mimeType = "image/png",
                    sizeBytes = file.length(),
                    previewNote = "${bitmap.width}×${bitmap.height}"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun saveAudioArtifact(
        context: Context,
        recordedFile: File,
        durationMs: Long
    ): Result<ChatArtifact> {
        return try {
            if (!recordedFile.exists() || recordedFile.length() == 0L) {
                return Result.failure(IllegalStateException("ملف التسجيل الصوتي غير موجود."))
            }
            val sec = (durationMs / 1000L).coerceAtLeast(1L)
            val mins = sec / 60L
            val remSec = sec % 60L
            val durationNote = String.format(Locale.US, "%02d:%02d", mins, remSec)
            Result.success(
                ChatArtifact(
                    id = "aud_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    kind = ChatArtifactKind.AUDIO,
                    fileName = recordedFile.name,
                    filePath = recordedFile.absolutePath,
                    mimeType = "audio/mp4",
                    sizeBytes = recordedFile.length(),
                    previewNote = durationNote
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportDocument(
        context: Context,
        title: String,
        markdownContent: String,
        kind: ChatArtifactKind
    ): Result<ChatArtifact> {
        return try {
            val safeTitle = title.trim().ifBlank { "مستند NOVA" }
            val base = sanitizeFileName(safeTitle, "NOVA_Document")
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val dir = exportsDir(context)

            val file: File
            val mimeType: String
            val note: String

            when (kind) {
                ChatArtifactKind.PDF -> {
                    file = File(dir, "${base}_$stamp.pdf")
                    writeRichRtlPdf(context, safeTitle, markdownContent, file)
                    mimeType = "application/pdf"
                    note = "مستند PDF جاهز للفتح والمشاركة"
                }
                ChatArtifactKind.DOCX -> {
                    file = File(dir, "${base}_$stamp.docx")
                    OoxmlDocumentWriter.writeDocx(safeTitle, markdownContent, file)
                    mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    note = "مستند Word حقيقي (.docx)"
                }
                ChatArtifactKind.XLSX -> {
                    file = File(dir, "${base}_$stamp.xlsx")
                    OoxmlDocumentWriter.writeXlsx(safeTitle, markdownContent, file)
                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    note = "مصنف Excel حقيقي (.xlsx)"
                }
                ChatArtifactKind.PPTX -> {
                    file = File(dir, "${base}_$stamp.pptx")
                    OoxmlDocumentWriter.writePptx(safeTitle, markdownContent, file)
                    mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                    note = "عرض PowerPoint حقيقي (.pptx)"
                }
                ChatArtifactKind.CSV -> {
                    file = File(dir, "${base}_$stamp.csv")
                    val tables = MarkdownTableParser.extractAllTables(markdownContent)
                    val csvText = if (tables.isNotEmpty()) {
                        buildString {
                            tables.forEachIndexed { index, tbl ->
                                if (index > 0) append("\r\n")
                                val raw = MarkdownTableParser.tableToCsv(tbl)
                                append(if (index == 0) raw else raw.removePrefix("\uFEFF"))
                            }
                        }
                    } else {
                        // Convert lines into structured 2-column CSV if no pipe table exists
                        buildString {
                            append('\uFEFF')
                            append("\"البند\",\"التفاصيل\"\r\n")
                            markdownContent.lines()
                                .map { MarkdownTableParser.cleanInlineFormatting(it) }
                                .filter { it.isNotBlank() }
                                .forEachIndexed { idx, line ->
                                    val escaped = line.replace("\"", "\"\"")
                                    append("\"${idx + 1}\",\"$escaped\"\r\n")
                                }
                        }
                    }
                    file.writeText(csvText, Charsets.UTF_8)
                    mimeType = "text/csv"
                    note = "جدول بيانات Excel (CSV)"
                }
                ChatArtifactKind.DOC -> {
                    file = File(dir, "${base}_$stamp.doc")
                    val html = renderWordCompatibleHtml(safeTitle, markdownContent)
                    file.writeText(html, Charsets.UTF_8)
                    mimeType = "application/msword"
                    note = "مستند Word منسّق (RTL)"
                }
                ChatArtifactKind.MD -> {
                    file = File(dir, "${base}_$stamp.md")
                    file.writeText("# $safeTitle\n\n$markdownContent", Charsets.UTF_8)
                    mimeType = "text/markdown"
                    note = "ملف Markdown"
                }
                ChatArtifactKind.TXT -> {
                    file = File(dir, "${base}_$stamp.txt")
                    file.writeText("$safeTitle\n${"=".repeat(24)}\n\n$markdownContent", Charsets.UTF_8)
                    mimeType = "text/plain"
                    note = "ملف نصي"
                }
                ChatArtifactKind.IMAGE -> {
                    return Result.failure(IllegalArgumentException("استخدم محرك الصور لحفظ الصور."))
                }
                ChatArtifactKind.AUDIO -> {
                    return Result.failure(IllegalArgumentException("استخدم مسجل الصوت لحفظ المقاطع الصوتية."))
                }
            }

            Result.success(
                ChatArtifact(
                    id = "art_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    kind = kind,
                    fileName = file.name,
                    filePath = file.absolutePath,
                    mimeType = mimeType,
                    sizeBytes = file.length(),
                    previewNote = note
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportTable(
        context: Context,
        title: String,
        table: MarkdownBlock.Table,
        kind: ChatArtifactKind
    ): Result<ChatArtifact> {
        val md = buildString {
            append("| ").append(table.headers.joinToString(" | ")).append(" |\n")
            append("| ").append(table.headers.joinToString(" | ") { "---" }).append(" |\n")
            table.rows.forEach { row ->
                append("| ").append(row.joinToString(" | ")).append(" |\n")
            }
        }
        return exportDocument(context, title, md, kind)
    }

    fun getShareUri(context: Context, artifact: ChatArtifact): Uri? {
        val file = File(artifact.filePath)
        if (!file.exists()) return null
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun openArtifactIntent(context: Context, artifact: ChatArtifact): Result<Unit> {
        val uri = getShareUri(context, artifact)
            ?: return Result.failure(IllegalStateException("الملف غير موجود على الجهاز."))
        return try {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, artifact.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(viewIntent, "فتح ${artifact.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            shareArtifactIntent(context, artifact)
        }
    }

    fun shareArtifactIntent(context: Context, artifact: ChatArtifact): Result<Unit> {
        val uri = getShareUri(context, artifact)
            ?: return Result.failure(IllegalStateException("الملف غير موجود على الجهاز."))
        return try {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = artifact.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, artifact.fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(share, "إرسال / مشاركة ${artifact.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun saveArtifactToDeviceDownloads(context: Context, artifact: ChatArtifact): Result<String> {
        val srcFile = File(artifact.filePath)
        if (!srcFile.exists()) {
            return Result.failure(IllegalStateException("الملف غير موجود على الجهاز."))
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                if (artifact.kind == ChatArtifactKind.IMAGE) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, artifact.fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, artifact.mimeType)
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NOVA")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return Result.failure(IllegalStateException("تعذّر حفظ الصورة في المعرض."))
                    resolver.openOutputStream(uri)?.use { out ->
                        srcFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    Result.success("تم حفظ الصورة في المعرض (Pictures/NOVA).")
                } else if (artifact.kind == ChatArtifactKind.AUDIO) {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, artifact.fileName)
                        put(MediaStore.Audio.Media.MIME_TYPE, artifact.mimeType)
                        put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/NOVA")
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return Result.failure(IllegalStateException("تعذّر حفظ التسجيل الصوتي."))
                    resolver.openOutputStream(uri)?.use { out ->
                        srcFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    Result.success("تم حفظ التسجيل الصوتي (Music/NOVA).")
                } else {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, artifact.fileName)
                        put(MediaStore.Downloads.MIME_TYPE, artifact.mimeType)
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/NOVA")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: return Result.failure(IllegalStateException("تعذّر حفظ الملف في التنزيلات."))
                    resolver.openOutputStream(uri)?.use { out ->
                        srcFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    Result.success("تم حفظ الملف في مجلد التنزيلات (Downloads/NOVA).")
                }
            } else {
                shareArtifactIntent(context, artifact).map {
                    "اختر مكان الحفظ أو المشاركة للملف ${artifact.fileName}."
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun loadBitmapFromArtifact(artifact: ChatArtifact): Bitmap? {
        if (artifact.kind != ChatArtifactKind.IMAGE) return null
        val file = File(artifact.filePath)
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    private fun writeRichRtlPdf(
        context: Context,
        title: String,
        markdownContent: String,
        outFile: File
    ) {
        val arabicTypeface = runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull()
            ?: Typeface.DEFAULT

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A1659")
            textSize = 18f
            typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
        }
        val h1Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3B1F7A")
            textSize = 14.5f
            typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
        }
        val h2Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4E2A9E")
            textSize = 12.5f
            typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D1D2B")
            textSize = 10.8f
            typeface = arabicTypeface
        }
        val tableHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
        }
        val tableCellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D1D2B")
            textSize = 9.2f
            typeface = arabicTypeface
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 8.5f
            typeface = arabicTypeface
        }
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5B21B6")
            style = Paint.Style.FILL
        }
        val zebraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F3FF")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
        }
        val accentRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7C3AED")
            strokeWidth = 1.6f
        }

        val doc = PdfDocument()
        var pageNumber = 1
        var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = currentPage.canvas
        var y = MARGIN_TOP.toFloat()

        fun drawPageChrome(c: Canvas, pNum: Int) {
            c.drawColor(Color.WHITE)
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            c.drawText("NOVA AI • $dateStr", MARGIN_H.toFloat(), 30f, metaPaint)
            c.drawLine(MARGIN_H.toFloat(), 36f, (PAGE_WIDTH - MARGIN_H).toFloat(), 36f, borderPaint)
            c.drawLine(MARGIN_H.toFloat(), (PAGE_HEIGHT - 34).toFloat(), (PAGE_WIDTH - MARGIN_H).toFloat(), (PAGE_HEIGHT - 34).toFloat(), borderPaint)
            c.drawText("صفحة $pNum", (PAGE_WIDTH / 2f) - 18f, (PAGE_HEIGHT - 18).toFloat(), metaPaint)
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                doc.finishPage(currentPage)
                pageNumber++
                currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = currentPage.canvas
                drawPageChrome(canvas, pageNumber)
                y = MARGIN_TOP.toFloat()
            }
        }

        fun buildRtlLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(40))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setLineSpacing(2.5f, 1.15f)
                .build()
        }

        fun drawTextBlock(text: String, paint: TextPaint, extraBottom: Float = 8f) {
            val cleaned = MarkdownTableParser.cleanInlineFormatting(text)
            if (cleaned.isBlank()) return
            val layout = buildRtlLayout(cleaned, paint, CONTENT_WIDTH)
            ensureSpace(layout.height + extraBottom)
            canvas.save()
            canvas.translate(MARGIN_H.toFloat(), y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + extraBottom
        }

        drawPageChrome(canvas, pageNumber)
        drawTextBlock(title, titlePaint, extraBottom = 6f)
        canvas.drawLine(MARGIN_H.toFloat(), y, (PAGE_WIDTH - MARGIN_H).toFloat(), y, accentRulePaint)
        y += 12f

        val blocks = MarkdownTableParser.splitBlocks(markdownContent)
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Table -> {
                    val colCount = block.headers.size.coerceAtLeast(1)
                    val colWidth = CONTENT_WIDTH.toFloat() / colCount
                    val cellPadH = 6f
                    val cellPadV = 6f
                    val innerColW = (colWidth - cellPadH * 2).toInt().coerceAtLeast(24)

                    fun drawRow(cells: List<String>, isHeader: Boolean, rowIndex: Int) {
                        // In RTL PDF tables, place column 0 on the right side
                        val layouts = (0 until colCount).map { idx ->
                            val raw = cells.getOrNull(idx).orEmpty()
                            val clean = MarkdownTableParser.cleanInlineFormatting(raw).ifBlank { "—" }
                            buildRtlLayout(clean, if (isHeader) tableHeaderPaint else tableCellPaint, innerColW)
                        }
                        val rowHeight = (layouts.maxOfOrNull { it.height } ?: 14) + cellPadV * 2
                        ensureSpace(rowHeight + 4f)

                        val rowTop = y
                        val rowBottom = y + rowHeight
                        val leftX = MARGIN_H.toFloat()
                        val rightX = (PAGE_WIDTH - MARGIN_H).toFloat()

                        if (isHeader) {
                            canvas.drawRect(leftX, rowTop, rightX, rowBottom, headerBgPaint)
                        } else if (rowIndex % 2 == 1) {
                            canvas.drawRect(leftX, rowTop, rightX, rowBottom, zebraPaint)
                        }
                        canvas.drawRect(leftX, rowTop, rightX, rowBottom, borderPaint)

                        for (idx in 0 until colCount) {
                            val cellRight = rightX - idx * colWidth
                            val cellLeft = cellRight - colWidth
                            if (idx > 0) {
                                canvas.drawLine(cellRight, rowTop, cellRight, rowBottom, borderPaint)
                            }
                            canvas.save()
                            canvas.translate(cellLeft + cellPadH, rowTop + cellPadV)
                            layouts[idx].draw(canvas)
                            canvas.restore()
                        }
                        y = rowBottom
                    }

                    drawRow(block.headers, isHeader = true, rowIndex = 0)
                    block.rows.forEachIndexed { rIdx, row ->
                        drawRow(row, isHeader = false, rowIndex = rIdx + 1)
                    }
                    y += 12f
                }

                is MarkdownBlock.ProseOrCode -> {
                    block.rawText.lines().forEach { rawLine ->
                        val t = rawLine.trim()
                        when {
                            t.isBlank() -> y += 5f
                            t == "---" || t == "***" -> {
                                ensureSpace(10f)
                                canvas.drawLine(MARGIN_H.toFloat(), y + 3f, (PAGE_WIDTH - MARGIN_H).toFloat(), y + 3f, borderPaint)
                                y += 10f
                            }
                            t.startsWith("### ") -> drawTextBlock(t.removePrefix("### "), h2Paint, extraBottom = 6f)
                            t.startsWith("## ") -> drawTextBlock(t.removePrefix("## "), h1Paint, extraBottom = 8f)
                            t.startsWith("# ") -> drawTextBlock(t.removePrefix("# "), titlePaint, extraBottom = 8f)
                            t.startsWith("- ") || t.startsWith("* ") || t.startsWith("• ") -> {
                                drawTextBlock("• " + t.drop(2).trimStart(), bodyPaint, extraBottom = 5f)
                            }
                            else -> drawTextBlock(t, bodyPaint, extraBottom = 6f)
                        }
                    }
                }
            }
        }

        doc.finishPage(currentPage)
        FileOutputStream(outFile).use { stream ->
            doc.writeTo(stream)
        }
        doc.close()
    }

    private fun renderWordCompatibleHtml(title: String, markdownContent: String): String {
        val blocks = MarkdownTableParser.splitBlocks(markdownContent)
        val body = buildString {
            blocks.forEach { block ->
                when (block) {
                    is MarkdownBlock.Table -> {
                        append("<table><thead><tr>")
                        block.headers.forEach { h ->
                            append("<th>").append(escapeHtml(MarkdownTableParser.cleanInlineFormatting(h))).append("</th>")
                        }
                        append("</tr></thead><tbody>")
                        block.rows.forEach { row ->
                            append("<tr>")
                            row.forEach { cell ->
                                append("<td>").append(escapeHtml(MarkdownTableParser.cleanInlineFormatting(cell))).append("</td>")
                            }
                            append("</tr>")
                        }
                        append("</tbody></table><br/>")
                    }
                    is MarkdownBlock.ProseOrCode -> {
                        block.rawText.lines().forEach { rawLine ->
                            val t = rawLine.trim()
                            when {
                                t.isBlank() -> Unit
                                t.startsWith("### ") -> append("<h3>").append(escapeHtml(MarkdownTableParser.cleanInlineFormatting(t.removePrefix("### ")))).append("</h3>")
                                t.startsWith("## ") -> append("<h2>").append(escapeHtml(MarkdownTableParser.cleanInlineFormatting(t.removePrefix("## ")))).append("</h2>")
                                t.startsWith("# ") -> append("<h1>").append(escapeHtml(MarkdownTableParser.cleanInlineFormatting(t.removePrefix("# ")))).append("</h1>")
                                t.startsWith("- ") || t.startsWith("* ") || t.startsWith("• ") -> {
                                    append("<p>• ").append(escapeHtml(MarkdownTableParser.cleanInlineFormatting(t.drop(2).trimStart()))).append("</p>")
                                }
                                else -> append("<p>").append(escapeHtml(MarkdownTableParser.cleanInlineFormatting(t))).append("</p>")
                            }
                        }
                    }
                }
            }
        }
        return """
            <!DOCTYPE html>
            <html dir="rtl" lang="ar">
            <head>
              <meta charset="UTF-8" />
              <title>${escapeHtml(title)}</title>
              <style>
                body { font-family: 'Cairo', 'Segoe UI', Tahoma, sans-serif; direction: rtl; color: #1b1b29; padding: 28px; line-height: 1.7; }
                h1 { color: #3B1F7A; border-bottom: 2px solid #7C3AED; padding-bottom: 8px; }
                h2 { color: #4E2A9E; margin-top: 22px; }
                h3 { color: #5B21B6; margin-top: 14px; }
                table { width: 100%; border-collapse: collapse; margin: 14px 0; }
                th { background: #5B21B6; color: #ffffff; padding: 10px; border: 1px solid #cbd5e1; text-align: right; }
                td { padding: 9px; border: 1px solid #cbd5e1; text-align: right; }
                tr:nth-child(even) td { background: #f5f3ff; }
              </style>
            </head>
            <body>
              <h1>${escapeHtml(title)}</h1>
              $body
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
