package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ChatArtifactKind
import com.example.file_analysis.LatexMathFormatter
import com.example.file_analysis.MarkdownBlock
import com.example.file_analysis.MarkdownTableParser
import com.example.file_analysis.ProseMathSegment
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LocalNovaAccents

@Composable
fun MarkdownFormattedText(
    text: String,
    modifier: Modifier = Modifier,
    onExportTable: ((MarkdownBlock.Table, ChatArtifactKind) -> Unit)? = null
) {
    val accents = LocalNovaAccents.current
    val clipboard = LocalClipboardManager.current
    val topBlocks = remember(text) { MarkdownTableParser.splitBlocks(text) }

    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            topBlocks.forEach { block ->
                when (block) {
                    is MarkdownBlock.Table -> {
                        MarkdownTableCard(
                            table = block,
                            onCopyTable = {
                                clipboard.setText(AnnotatedString(MarkdownTableParser.tableToTsvForClipboard(block)))
                            },
                            onExportTable = onExportTable
                        )
                    }

                    is MarkdownBlock.ProseOrCode -> {
                        val segments = remember(block.rawText) { block.rawText.split("```") }
                        segments.forEachIndexed { idx, rawSegment ->
                            if (idx % 2 == 1) {
                                val lines = rawSegment.lines()
                                val firstLine = lines.firstOrNull()?.trim().orEmpty()
                                val hasLang = firstLine.isNotEmpty() && firstLine.length <= 20 && !firstLine.contains(' ')
                                val language = if (hasLang) firstLine else "code"
                                val codeBody = if (hasLang) lines.drop(1).joinToString("\n").trim() else rawSegment.trim()
                                var copied by remember(codeBody) { mutableStateOf(false) }

                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0xE60B1022),
                                    border = BorderStroke(1.dp, liquidGlassBorderBrush()),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color.White.copy(alpha = 0.12f), Color(0xFF131932).copy(alpha = 0.85f))
                                                    )
                                                )
                                                .padding(horizontal = 12.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = language,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            TextButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(codeBody))
                                                    copied = true
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                                    contentDescription = "نسخ الكود",
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (copied) "تم النسخ" else "نسخ",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = accents.glassBorder)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(12.dp)
                                        ) {
                                            Text(
                                                text = codeBody,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 13.sp,
                                                lineHeight = 20.sp,
                                                color = Color(0xFFE6EDF7)
                                            )
                                        }
                                    }
                                }
                            } else {
                                val mathSegments = remember(rawSegment) {
                                    LatexMathFormatter.splitBlockFormulas(rawSegment)
                                }
                                mathSegments.forEach { seg ->
                                    when (seg) {
                                        is ProseMathSegment.BlockFormula -> {
                                            MathFormulaCard(
                                                formattedFormula = seg.formatted,
                                                rawLatex = seg.rawLatex,
                                                onCopy = {
                                                    clipboard.setText(AnnotatedString(seg.rawLatex))
                                                }
                                            )
                                        }
                                        is ProseMathSegment.PlainProse -> MarkdownProseBlock(seg.text)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownTableCard(
    table: MarkdownBlock.Table,
    onCopyTable: () -> Unit,
    onExportTable: ((MarkdownBlock.Table, ChatArtifactKind) -> Unit)?
) {
    val accents = LocalNovaAccents.current
    var copied by remember(table) { mutableStateOf(false) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeChipBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    val colCount = table.headers.size.coerceAtLeast(1)
    val tableShape = RoundedCornerShape(16.dp)
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Normal ChatGPT / Gemini-style full-width Markdown table
        Surface(
            shape = tableShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(tableShape)
                    .background(crystalFillBrush(elevated = false))
            ) {
                val availableWidth = maxWidth
                val useFullStretch = colCount <= 3
                val stretchedColWidth = availableWidth / colCount
                val wideColMinWidth = maxOf(availableWidth / colCount, 128.dp)

                val tableContentMod = if (useFullStretch) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier
                        .widthIn(min = availableWidth)
                        .horizontalScroll(rememberScrollState())
                }

                Column(modifier = tableContentMod) {
                    // Header Row (clean ChatGPT/Gemini style with full Light/Dark contrast)
                    Row(
                        modifier = Modifier
                            .then(if (useFullStretch) Modifier.fillMaxWidth() else Modifier)
                            .height(IntrinsicSize.Min)
                            .background(primaryColor.copy(alpha = 0.13f))
                    ) {
                        table.headers.forEachIndexed { colIdx, header ->
                            val cellMod = if (useFullStretch) {
                                Modifier
                                    .width(stretchedColWidth)
                                    .fillMaxHeight()
                            } else {
                                Modifier
                                    .widthIn(min = wideColMinWidth, max = 230.dp)
                                    .fillMaxHeight()
                            }
                            Box(
                                modifier = cellMod.padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = parseInlineMarkdown(
                                        MarkdownTableParser.cleanInlineFormatting(header),
                                        primaryColor,
                                        codeChipBg
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Start
                                )
                            }
                            if (colIdx < table.headers.lastIndex) {
                                VerticalDivider(color = borderColor)
                            }
                        }
                    }
                    HorizontalDivider(color = borderColor)

                    // Data Rows
                    table.rows.forEachIndexed { rIdx, row ->
                        val rowBg = if (rIdx % 2 == 1) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.035f)
                        } else {
                            Color.Transparent
                        }
                        Row(
                            modifier = Modifier
                                .then(if (useFullStretch) Modifier.fillMaxWidth() else Modifier)
                                .height(IntrinsicSize.Min)
                                .background(rowBg)
                        ) {
                            for (cIdx in table.headers.indices) {
                                val cell = row.getOrNull(cIdx).orEmpty()
                                val cellMod = if (useFullStretch) {
                                    Modifier
                                        .width(stretchedColWidth)
                                        .fillMaxHeight()
                                } else {
                                    Modifier
                                        .widthIn(min = wideColMinWidth, max = 230.dp)
                                        .fillMaxHeight()
                                }
                                Box(
                                    modifier = cellMod.padding(horizontal = 12.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = parseInlineMarkdown(cell.ifBlank { "—" }, primaryColor, codeChipBg),
                                        style = MaterialTheme.typography.bodyMedium,
                                        lineHeight = 21.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (cIdx < table.headers.lastIndex) {
                                    VerticalDivider(color = borderColor.copy(alpha = 0.65f))
                                }
                            }
                        }
                        if (rIdx < table.rows.lastIndex) {
                            HorizontalDivider(color = borderColor.copy(alpha = 0.55f))
                        }
                    }
                }
            }
        }

        // Clean compact table actions bar below table (like ChatGPT / Gemini)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                border = BorderStroke(1.dp, accents.glassBorder),
                shadowElevation = 0.dp,
                modifier = Modifier.minimumInteractiveComponentSize(),
                onClick = {
                    onCopyTable()
                    copied = true
                }
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(crystalFillBrush(elevated = false))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                        contentDescription = "نسخ الجدول",
                        tint = primaryColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (copied) "تم نسخ الجدول" else "نسخ الجدول",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (onExportTable != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EmeraldLive.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldLive.copy(alpha = 0.45f)),
                    shadowElevation = 0.dp,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    onClick = { onExportTable(table, ChatArtifactKind.CSV) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TableChart,
                            contentDescription = "تصدير Excel",
                            tint = EmeraldLive,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Excel",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldLive,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = primaryColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.40f)),
                    shadowElevation = 0.dp,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    onClick = { onExportTable(table, ChatArtifactKind.PDF) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = "تصدير PDF",
                            tint = primaryColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "PDF",
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownProseBlock(raw: String) {
    val lines = remember(raw) { raw.trim().lines() }
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeChipBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)

    // Group consecutive plain text lines into one smooth paragraph instead of putting each sentence on a separate line
    val blocks = remember(lines) {
        val out = mutableListOf<String>()
        val para = StringBuilder()
        fun flushPara() {
            if (para.isNotEmpty()) {
                out.add(para.toString())
                para.clear()
            }
        }
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            val isSpecial = trimmed.isBlank() ||
                trimmed.startsWith("#") ||
                trimmed.startsWith("- ") ||
                trimmed.startsWith("* ") ||
                trimmed.startsWith("• ") ||
                trimmed == "---" ||
                trimmed == "***" ||
                Regex("^\\d+\\.\\s+.*").matches(trimmed)
            if (isSpecial) {
                flushPara()
                if (trimmed.isNotBlank()) out.add(trimmed)
            } else {
                if (para.isNotEmpty()) para.append(' ')
                para.append(trimmed)
            }
        }
        flushPara()
        out
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { trimmed ->
            when {
                trimmed.startsWith("### ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("### "), primaryColor, codeChipBg),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                trimmed.startsWith("## ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("## "), primaryColor, codeChipBg),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                trimmed.startsWith("# ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("# "), primaryColor, codeChipBg),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            color = primaryColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 8.dp, top = 1.dp)
                        )
                        Text(
                            text = parseInlineMarkdown(trimmed.drop(2).trimStart(), primaryColor, codeChipBg),
                            style = MaterialTheme.typography.bodyLarge,
                            lineHeight = 25.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Regex("^\\d+\\.\\s+.*").matches(trimmed) -> {
                    val dotIdx = trimmed.indexOf('.')
                    val prefix = trimmed.substring(0, dotIdx + 1)
                    val body = trimmed.substring(dotIdx + 1).trimStart()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = prefix,
                            color = primaryColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 8.dp, top = 1.dp)
                        )
                        Text(
                            text = parseInlineMarkdown(body, primaryColor, codeChipBg),
                            style = MaterialTheme.typography.bodyLarge,
                            lineHeight = 25.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                trimmed == "---" || trimmed == "***" -> {
                    HorizontalDivider(
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    )
                }
                else -> {
                    Text(
                        text = parseInlineMarkdown(trimmed, primaryColor, codeChipBg),
                        style = MaterialTheme.typography.bodyLarge,
                        lineHeight = 26.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun MathFormulaCard(
    formattedFormula: String,
    rawLatex: String,
    onCopy: () -> Unit
) {
    val accents = LocalNovaAccents.current
    var copied by remember(rawLatex) { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, liquidGlassBorderBrush(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(crystalFillBrush(elevated = true, accentTint = MaterialTheme.colorScheme.primary))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "معادلة رياضية",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, accents.glassBorder),
                    onClick = {
                        onCopy()
                        copied = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            contentDescription = "نسخ الصيغة",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (copied) "تم النسخ" else "LaTeX",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formattedFormula,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun parseInlineMarkdown(
    rawInput: String,
    accentColor: Color,
    codeBg: Color
): AnnotatedString = buildAnnotatedString {
    val input = LatexMathFormatter.formatInlineMath(rawInput)
    var i = 0
    while (i < input.length) {
        when {
            input.startsWith("**", i) -> {
                val end = input.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(input.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(input[i])
                    i++
                }
            }
            input.startsWith("`", i) -> {
                val end = input.indexOf('`', i + 1)
                if (end != -1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBg,
                            color = accentColor,
                            fontSize = 14.sp
                        )
                    ) {
                        append(" ${input.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append(input[i])
                    i++
                }
            }
            else -> {
                append(input[i])
                i++
            }
        }
    }
}
