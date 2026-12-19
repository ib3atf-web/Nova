package com.example.file_analysis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

data class ProcessedAttachment(
    val displayName: String,
    val mimeType: String,
    val bitmaps: List<Bitmap>,
    val extractedText: String?,
    val videoBytes: ByteArray? = null,
    val isVideo: Boolean = false
)

object MediaFileProcessor {

    private const val MAX_INLINE_VIDEO_BYTES = 18 * 1024 * 1024 // 18MB inline safety cap

    fun createTempCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "nova_cam_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun processUri(context: Context, uri: Uri): Result<ProcessedAttachment> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri) ?: "application/octet-stream"
                val displayName = resolveDisplayName(context, uri)
                val lowerName = displayName.lowercase()

                when {
                    mimeType.startsWith("image/") -> {
                        val bmp = decodeScaledBitmap(context, uri, 1440)
                            ?: return@withContext Result.failure(IllegalStateException("تعذّر قراءة الصورة المختارة."))
                        Result.success(
                            ProcessedAttachment(
                                displayName = displayName,
                                mimeType = mimeType,
                                bitmaps = listOf(bmp),
                                extractedText = null
                            )
                        )
                    }
                    mimeType.startsWith("video/") || lowerName.endsWith(".mp4") || lowerName.endsWith(".mov") || lowerName.endsWith(".webm") -> {
                        val videoResult = extractVideoAttachment(context, uri, displayName, mimeType)
                        videoResult
                    }
                    mimeType == "application/pdf" || lowerName.endsWith(".pdf") -> {
                        val bitmaps = renderPdfPages(context, uri, maxPages = 6)
                        if (bitmaps.isEmpty()) {
                            Result.failure(IllegalStateException("تعذّر قراءة صفحات ملف PDF."))
                        } else {
                            Result.success(
                                ProcessedAttachment(
                                    displayName = displayName,
                                    mimeType = "application/pdf",
                                    bitmaps = bitmaps,
                                    extractedText = "تم تجهيز ${bitmaps.size} صفحات من ملف PDF ($displayName) للتحليل البصري واستخراج النصوص."
                                )
                            )
                        }
                    }
                    lowerName.endsWith(".docx") || mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> {
                        val extracted = resolver.openInputStream(uri)?.use { extractDocxText(it) }.orEmpty()
                        if (extracted.isBlank()) {
                            Result.failure(IllegalStateException("تعذّر استخراج نص من ملف Word (.docx)."))
                        } else {
                            Result.success(
                                ProcessedAttachment(
                                    displayName = displayName,
                                    mimeType = mimeType,
                                    bitmaps = emptyList(),
                                    extractedText = extracted.take(24_000)
                                )
                            )
                        }
                    }
                    lowerName.endsWith(".xlsx") || mimeType == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> {
                        val extracted = resolver.openInputStream(uri)?.use { extractXlsxText(it) }.orEmpty()
                        if (extracted.isBlank()) {
                            Result.failure(IllegalStateException("تعذّر قراءة جداول ملف Excel (.xlsx)."))
                        } else {
                            Result.success(
                                ProcessedAttachment(
                                    displayName = displayName,
                                    mimeType = mimeType,
                                    bitmaps = emptyList(),
                                    extractedText = extracted.take(24_000)
                                )
                            )
                        }
                    }
                    lowerName.endsWith(".pptx") || mimeType == "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> {
                        val extracted = resolver.openInputStream(uri)?.use { extractPptxText(it) }.orEmpty()
                        if (extracted.isBlank()) {
                            Result.failure(IllegalStateException("تعذّر قراءة شرائح PowerPoint (.pptx)."))
                        } else {
                            Result.success(
                                ProcessedAttachment(
                                    displayName = displayName,
                                    mimeType = mimeType,
                                    bitmaps = emptyList(),
                                    extractedText = extracted.take(24_000)
                                )
                            )
                        }
                    }
                    else -> {
                        val textContent = resolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                            reader.readText().take(24_000)
                        }.orEmpty()
                        if (textContent.isBlank()) {
                            Result.failure(IllegalStateException("الملف فارغ أو بصيغة غير نصية مدعومة."))
                        } else {
                            Result.success(
                                ProcessedAttachment(
                                    displayName = displayName,
                                    mimeType = mimeType,
                                    bitmaps = emptyList(),
                                    extractedText = textContent
                                )
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun extractVideoAttachment(
        context: Context,
        uri: Uri,
        displayName: String,
        mimeType: String
    ): Result<ProcessedAttachment> {
        val frames = mutableListOf<Bitmap>()
        var durationSec = 0L
        var width = 0
        var height = 0
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            durationSec = (durationMs / 1000L).coerceAtLeast(1L)
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val frameCount = if (durationMs > 0) 5 else 1
            for (i in 0 until frameCount) {
                val timeUs = if (durationMs > 0) (durationMs * 1000L * (i + 1)) / (frameCount + 1) else 0L
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    frames.add(scaleBitmap(raw, 960))
                }
            }
        } catch (_: Exception) {
            // Fall through to byte size check if retriever fails on format
        } finally {
            runCatching { retriever.release() }
        }

        val rawVideoBytes = runCatching {
            val size = queryFileSize(context, uri)
            if (size in 1L..MAX_INLINE_VIDEO_BYTES.toLong()) {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.takeIf { it.size <= MAX_INLINE_VIDEO_BYTES }
            } else {
                null
            }
        }.getOrNull()

        if (frames.isEmpty() && rawVideoBytes == null) {
            return Result.failure(IllegalStateException("تعذّر قراءة إطارات الفيديو أو حجمه أكبر من الحد المدعوم."))
        }
        val summary = buildString {
            append("فيديو مرفق: $displayName")
            if (durationSec > 0) append(" • المدة: ${durationSec}ث")
            if (width > 0 && height > 0) append(" • الأبعاد: ${width}×${height}")
            append(" • تم استخراج ${frames.size} إطارات رئيسية")
            if (rawVideoBytes != null) append(" مع إرسال المقطع الكامل للتحليل.")
        }
        return Result.success(
            ProcessedAttachment(
                displayName = displayName,
                mimeType = mimeType.ifBlank { "video/mp4" },
                bitmaps = frames,
                extractedText = summary,
                videoBytes = rawVideoBytes,
                isVideo = true
            )
        )
    }

    fun extractDocxText(inputStream: InputStream): String {
        val entries = readZipXmlEntries(inputStream) { name ->
            name == "word/document.xml" || name.startsWith("word/header") || name.startsWith("word/footer")
        }
        if (entries.isEmpty()) return ""
        val sb = StringBuilder()
        entries.values.forEach { bytes ->
            val doc = parseXmlDocument(bytes)
            val paragraphs = doc.getElementsByTagNameNS("*", "p")
            for (i in 0 until paragraphs.length) {
                val pElem = paragraphs.item(i) as? Element ?: continue
                val tNodes = pElem.getElementsByTagNameNS("*", "t")
                val line = buildString {
                    for (j in 0 until tNodes.length) {
                        append(tNodes.item(j).textContent.orEmpty())
                    }
                }
                if (line.isNotBlank()) {
                    sb.appendLine(line)
                }
            }
        }
        return sb.toString().replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    fun extractPptxText(inputStream: InputStream): String {
        val entries = readZipXmlEntries(inputStream) { name ->
            name.startsWith("ppt/slides/slide") && name.endsWith(".xml")
        }
        if (entries.isEmpty()) return ""
        val sortedKeys = entries.keys.sortedBy { key ->
            Regex("slide(\\d+)\\.xml").find(key)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 9999
        }
        val sb = StringBuilder()
        sortedKeys.forEachIndexed { idx, key ->
            val bytes = entries[key] ?: return@forEachIndexed
            sb.appendLine("### شريحة ${idx + 1}")
            val doc = parseXmlDocument(bytes)
            val tNodes = doc.getElementsByTagNameNS("*", "t")
            for (i in 0 until tNodes.length) {
                val txt = tNodes.item(i).textContent?.trim().orEmpty()
                if (txt.isNotBlank()) sb.appendLine("- $txt")
            }
            sb.appendLine()
        }
        return sb.toString().trim()
    }

    fun extractXlsxText(inputStream: InputStream): String {
        val entries = readZipXmlEntries(inputStream) { name ->
            name == "xl/sharedStrings.xml" || (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml"))
        }
        if (entries.isEmpty()) return ""
        val sharedStrings = mutableListOf<String>()
        entries["xl/sharedStrings.xml"]?.let { ssBytes ->
            val ssDoc = parseXmlDocument(ssBytes)
            val siList = ssDoc.getElementsByTagNameNS("*", "si")
            for (i in 0 until siList.length) {
                val siElem = siList.item(i) as? Element ?: continue
                val tNodes = siElem.getElementsByTagNameNS("*", "t")
                val combined = buildString {
                    for (j in 0 until tNodes.length) {
                        append(tNodes.item(j).textContent.orEmpty())
                    }
                }
                sharedStrings.add(combined)
            }
        }

        val sheetKeys = entries.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sorted()
        val sb = StringBuilder()
        sheetKeys.forEachIndexed { sheetIdx, key ->
            val bytes = entries[key] ?: return@forEachIndexed
            sb.appendLine("### ورقة عمل ${sheetIdx + 1}")
            val doc = parseXmlDocument(bytes)
            val rows = doc.getElementsByTagNameNS("*", "row")
            for (r in 0 until rows.length) {
                val rowElem = rows.item(r) as? Element ?: continue
                val currentRow = mutableListOf<String>()
                val children = rowElem.childNodes
                for (cIdx in 0 until children.length) {
                    val cNode = children.item(cIdx)
                    if (cNode.nodeType != Node.ELEMENT_NODE) continue
                    val cElem = cNode as Element
                    if (cElem.localName != "c" && !cElem.tagName.endsWith(":c") && cElem.tagName != "c") continue
                    val cellType = cElem.getAttribute("t")
                    val cellValue = if (cellType == "inlineStr") {
                        val tList = cElem.getElementsByTagNameNS("*", "t")
                        buildString {
                            for (k in 0 until tList.length) append(tList.item(k).textContent.orEmpty())
                        }.trim()
                    } else {
                        val vList = cElem.getElementsByTagNameNS("*", "v")
                        val raw = if (vList.length > 0) vList.item(0).textContent?.trim().orEmpty() else ""
                        if (cellType == "s") {
                            val idx = raw.toIntOrNull()
                            if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                        } else raw
                    }
                    currentRow.add(cellValue)
                }
                if (currentRow.any { it.isNotBlank() }) {
                    sb.appendLine("| ${currentRow.joinToString(" | ")} |")
                }
            }
            sb.appendLine()
        }
        return sb.toString().trim()
    }

    private fun readZipXmlEntries(inputStream: InputStream, filter: (String) -> Boolean): Map<String, ByteArray> {
        val result = LinkedHashMap<String, ByteArray>()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && filter(entry.name)) {
                    result[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return result
    }

    private fun parseXmlDocument(bytes: ByteArray): org.w3c.dom.Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    fun buildMultiFileComparisonContext(items: List<ProcessedAttachment>): String {
        return items.mapIndexed { idx, att ->
            buildString {
                appendLine("=== ملف ${idx + 1}: ${att.displayName} (${att.mimeType}) ===")
                if (!att.extractedText.isNullOrBlank()) {
                    appendLine(att.extractedText.take(8000))
                }
                if (att.bitmaps.isNotEmpty()) {
                    appendLine("[مرفق ${att.bitmaps.size} صورة/صفحة بصرية من هذا الملف]")
                }
            }
        }.joinToString("\n\n")
    }

    fun bitmapToJpegBytes(bitmap: Bitmap, quality: Int = 80): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0) return c.getLong(idx)
            }
        }
        return -1L
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx) ?: "ملف مرفق"
                }
            }
        return uri.lastPathSegment ?: "ملف مرفق"
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
    }

    private fun renderPdfPages(context: Context, uri: Uri, maxPages: Int): List<Bitmap> {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return emptyList()
        val result = mutableListOf<Bitmap>()
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val count = minOf(renderer.pageCount, maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val targetW = 1080
                        val targetH = ((page.height.toFloat() / page.width.coerceAtLeast(1)) * targetW)
                            .toInt().coerceIn(400, 1920)
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        result.add(bmp)
                    }
                }
            }
        }
        return result
    }
}
