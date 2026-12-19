package com.example.file_analysis

import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object OoxmlDocumentWriter {

    private fun xmlEscape(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                '\t', '\n', '\r' -> append(ch)
                else -> if (ch.code >= 0x20) append(ch)
            }
        }
    }

    private fun putTextEntry(zos: ZipOutputStream, path: String, content: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(content.trim().toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    fun writeDocx(title: String, markdown: String, outFile: File) {
        val bodyParagraphs = buildString {
            // Document Title
            append(docxParagraphXml(title, bold = true, fontSizeHalfPt = 36))
            MarkdownTableParser.splitBlocks(markdown).forEach { block ->
                when (block) {
                    is MarkdownBlock.ProseOrCode -> {
                        block.rawText.lines().forEach { line ->
                            val trimmed = line.trim()
                            when {
                                trimmed.isBlank() -> append(docxParagraphXml("", bold = false, fontSizeHalfPt = 22))
                                trimmed.startsWith("#") -> {
                                    val headingText = trimmed.trimStart('#').trim()
                                    append(docxParagraphXml(headingText, bold = true, fontSizeHalfPt = 28))
                                }
                                else -> {
                                    val clean = MarkdownTableParser.cleanInlineFormatting(trimmed)
                                    val isBold = trimmed.startsWith("**") && trimmed.endsWith("**")
                                    append(docxParagraphXml(clean, bold = isBold, fontSizeHalfPt = 24))
                                }
                            }
                        }
                    }
                    is MarkdownBlock.Table -> {
                        append(docxParagraphXml(block.headers.joinToString("  |  ") { MarkdownTableParser.cleanInlineFormatting(it) }, bold = true, fontSizeHalfPt = 22))
                        block.rows.forEach { row ->
                            append(docxParagraphXml(row.joinToString("  |  ") { MarkdownTableParser.cleanInlineFormatting(it) }, bold = false, fontSizeHalfPt = 22))
                        }
                    }
                }
            }
        }

        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
            </Relationships>
        """.trimIndent()

        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                $bodyParagraphs
                <w:sectPr>
                  <w:pgSz w:w="11906" w:h="16838"/>
                  <w:bidi/>
                </w:sectPr>
              </w:body>
            </w:document>
        """.trimIndent()

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            putTextEntry(zos, "[Content_Types].xml", contentTypes)
            putTextEntry(zos, "_rels/.rels", rootRels)
            putTextEntry(zos, "word/document.xml", documentXml)
        }
    }

    private fun docxParagraphXml(text: String, bold: Boolean, fontSizeHalfPt: Int): String {
        val bXml = if (bold) "<w:b/>" else ""
        return """
            <w:p>
              <w:pPr><w:bidi/></w:pPr>
              <w:r>
                <w:rPr>$bXml<w:rtl/><w:sz w:val="$fontSizeHalfPt"/><w:szCs w:val="$fontSizeHalfPt"/></w:rPr>
                <w:t xml:space="preserve">${xmlEscape(text)}</w:t>
              </w:r>
            </w:p>
        """.trimIndent()
    }

    fun writeXlsx(title: String, markdown: String, outFile: File) {
        val tables = MarkdownTableParser.extractAllTables(markdown)
        val rows = mutableListOf<List<String>>()
        if (tables.isNotEmpty()) {
            tables.forEachIndexed { idx, tbl ->
                if (idx > 0) rows.add(listOf(""))
                rows.add(tbl.headers.map { MarkdownTableParser.cleanInlineFormatting(it) })
                tbl.rows.forEach { r -> rows.add(r.map { MarkdownTableParser.cleanInlineFormatting(it) }) }
            }
        } else {
            rows.add(listOf(title, "المحتوى"))
            markdown.lines()
                .map { MarkdownTableParser.cleanInlineFormatting(it) }
                .filter { it.isNotBlank() }
                .forEachIndexed { idx, line ->
                    rows.add(listOf((idx + 1).toString(), line))
                }
        }

        val sheetRowsXml = buildString {
            rows.forEachIndexed { rowIndex, cells ->
                val rNum = rowIndex + 1
                append("<row r=\"$rNum\">")
                cells.forEachIndexed { colIndex, cellVal ->
                    val colRef = excelColLetter(colIndex) + rNum
                    val numVal = cellVal.trim().replace(",", "").toDoubleOrNull()
                    if (numVal != null && cellVal.trim().matches(Regex("^-?\\d+(\\.\\d+)?$"))) {
                        append("<c r=\"$colRef\"><v>$numVal</v></c>")
                    } else {
                        append("<c r=\"$colRef\" t=\"inlineStr\"><is><t>${xmlEscape(cellVal)}</t></is></c>")
                    }
                }
                append("</row>")
            }
        }

        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
              <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
            </Relationships>
        """.trimIndent()

        val workbookXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <sheets>
                <sheet name="NOVA_Sheet" sheetId="1" r:id="rId1"/>
              </sheets>
            </workbook>
        """.trimIndent()

        val workbookRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
            </Relationships>
        """.trimIndent()

        val sheet1Xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetViews><sheetView rightToLeft="1" workbookViewId="0"/></sheetViews>
              <sheetData>$sheetRowsXml</sheetData>
            </worksheet>
        """.trimIndent()

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            putTextEntry(zos, "[Content_Types].xml", contentTypes)
            putTextEntry(zos, "_rels/.rels", rootRels)
            putTextEntry(zos, "xl/workbook.xml", workbookXml)
            putTextEntry(zos, "xl/_rels/workbook.xml.rels", workbookRels)
            putTextEntry(zos, "xl/worksheets/sheet1.xml", sheet1Xml)
        }
    }

    private fun excelColLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    fun writePptx(title: String, markdown: String, outFile: File) {
        val slides = splitMarkdownIntoSlides(title, markdown)

        val slideContentOverrides = slides.indices.joinToString("\n") { i ->
            """<Override PartName="/ppt/slides/slide${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
        }
        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
              <Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>
              <Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>
              $slideContentOverrides
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
            </Relationships>
        """.trimIndent()

        val sldIdsXml = slides.indices.joinToString("\n") { i ->
            """<p:sldId id="${256 + i}" r:id="rId${i + 2}"/>"""
        }
        val presentationXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>
              <p:sldIdLst>$sldIdsXml</p:sldIdLst>
              <p:sldSz cx="9144000" cy="6858000" type="screen4x3"/>
              <p:notesSz cx="6858000" cy="9144000"/>
            </p:presentation>
        """.trimIndent()

        val presRelsEntries = slides.indices.joinToString("\n") { i ->
            """<Relationship Id="rId${i + 2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${i + 1}.xml"/>"""
        }
        val presentationRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>
              $presRelsEntries
            </Relationships>
        """.trimIndent()

        val slideMaster = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
              <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
              <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
            </p:sldMaster>
        """.trimIndent()

        val slideMasterRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
            </Relationships>
        """.trimIndent()

        val slideLayout = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank" preserve="1">
              <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
            </p:sldLayout>
        """.trimIndent()

        val slideLayoutRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
            </Relationships>
        """.trimIndent()

        val slideToLayoutRel = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
            </Relationships>
        """.trimIndent()

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            putTextEntry(zos, "[Content_Types].xml", contentTypes)
            putTextEntry(zos, "_rels/.rels", rootRels)
            putTextEntry(zos, "ppt/presentation.xml", presentationXml)
            putTextEntry(zos, "ppt/_rels/presentation.xml.rels", presentationRels)
            putTextEntry(zos, "ppt/slideMasters/slideMaster1.xml", slideMaster)
            putTextEntry(zos, "ppt/slideMasters/_rels/slideMaster1.xml.rels", slideMasterRels)
            putTextEntry(zos, "ppt/slideLayouts/slideLayout1.xml", slideLayout)
            putTextEntry(zos, "ppt/slideLayouts/_rels/slideLayout1.xml.rels", slideLayoutRels)

            slides.forEachIndexed { idx, (slideHeading, bullets) ->
                val num = idx + 1
                val bulletsXml = bullets.joinToString("\n") { line ->
                    "<a:p><a:pPr rtl=\"1\"/><a:r><a:rPr lang=\"ar-EG\" sz=\"2000\"/><a:t>${xmlEscape(line)}</a:t></a:r></a:p>"
                }
                val slideXml = """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
                      <p:cSld>
                        <p:spTree>
                          <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
                          <p:grpSpPr/>
                          <p:sp>
                            <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
                            <p:spPr><a:xfrm><a:off x="457200" y="365760"/><a:ext cx="8229600" cy="1100000"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
                            <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:pPr rtl="1"/><a:r><a:rPr lang="ar-EG" sz="3200" b="1"/><a:t>${xmlEscape(slideHeading)}</a:t></a:r></a:p></p:txBody>
                          </p:sp>
                          <p:sp>
                            <p:nvSpPr><p:cNvPr id="3" name="Body"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
                            <p:spPr><a:xfrm><a:off x="457200" y="1600000"/><a:ext cx="8229600" cy="4600000"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
                            <p:txBody><a:bodyPr/>$bulletsXml</p:txBody>
                          </p:sp>
                        </p:spTree>
                      </p:cSld>
                    </p:sld>
                """.trimIndent()
                putTextEntry(zos, "ppt/slides/slide$num.xml", slideXml)
                putTextEntry(zos, "ppt/slides/_rels/slide$num.xml.rels", slideToLayoutRel)
            }
        }
    }

    internal fun splitMarkdownIntoSlides(title: String, markdown: String): List<Pair<String, List<String>>> {
        val slides = mutableListOf<Pair<String, MutableList<String>>>()
        var currentHeading = title
        var currentLines = mutableListOf<String>()

        markdown.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("## ") || trimmed.startsWith("# ")) {
                if (currentLines.isNotEmpty() || slides.isEmpty()) {
                    slides.add(currentHeading to currentLines)
                }
                currentHeading = trimmed.trimStart('#').trim().ifBlank { title }
                currentLines = mutableListOf()
            } else if (trimmed.isNotBlank()) {
                val cleaned = MarkdownTableParser.cleanInlineFormatting(trimmed)
                if (cleaned.isNotBlank() && !MarkdownTableParser.isTableSeparatorLine(cleaned)) {
                    currentLines.add(cleaned)
                }
            }
        }
        if (currentLines.isNotEmpty() || slides.isEmpty()) {
            slides.add(currentHeading to currentLines)
        }
        return slides.map { it.first to it.second.take(10) }
    }
}
