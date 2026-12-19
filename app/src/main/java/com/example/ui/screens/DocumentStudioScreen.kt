package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.ChatArtifactKind
import com.example.file_analysis.ProcessedAttachment
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MarkdownFormattedText
import com.example.ui.components.NovaGradientButton
import kotlinx.coroutines.launch

@Composable
fun DocumentStudioScreen(
    viewModel: NovaViewModel,
    initialTab: Int = 0,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    // Tab 0: Document Studio State
    val docTypes = listOf(
        "دراسة جدوى شاملة",
        "عرض تقديمي شرائح (PowerPoint)",
        "جدول بيانات وميزانية (Excel)",
        "تقرير تنفيذي احترافي",
        "سيرة ذاتية (CV)",
        "خطاب أو عقد رسمي"
    )
    var selectedDocType by remember { mutableStateOf(docTypes.first()) }
    var docTopic by remember { mutableStateOf("") }
    var docDraftMarkdown by remember { mutableStateOf("") }

    // Tab 1: Multi-file & Video Analyzer State
    val attachedFiles = remember { mutableStateListOf<ProcessedAttachment>() }
    var filePrompt by remember { mutableStateOf("حلّل الملفات المرفقة ولخّص أهم النقاط والأرقام، وأنشئ جدول مقارنة عند وجود أكثر من ملف.") }
    var analysisResult by remember { mutableStateOf("") }

    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val multiFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                uris.take(4).forEach { uri ->
                    val res = viewModel.processFileForStudio(uri)
                    if (res.isSuccess) {
                        attachedFiles.add(res.getOrThrow())
                        errorMessage = null
                    } else {
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "تعذّر قراءة أحد الملفات."
                    }
                }
            }
        }
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("document_studio_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("استوديو المستندات وتحليل الملفات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("PDF • Word (.docx) • Excel (.xlsx) • PowerPoint (.pptx)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("إنشاء وتصدير المستندات") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("تحليل ومقارنة الملفات (${attachedFiles.size})") })
            }

            if (statusBanner != null) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(statusBanner.orEmpty(), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { viewModel.dismissStatusBanner() }) {
                            Icon(Icons.Filled.Close, contentDescription = "إغلاق", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 860.dp)
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedTab == 0) {
                    GlassCard {
                        Text("نوع المستند المطلوب", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            docTypes.forEach { t ->
                                FilterChip(
                                    selected = selectedDocType == t,
                                    onClick = { selectedDocType = t },
                                    label = { Text(t) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = docTopic,
                            onValueChange = { docTopic = it },
                            placeholder = { Text("اكتب موضوع المستند أو التفاصيل المطلوبة...") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("document_studio_topic_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        NovaGradientButton(
                            text = if (isBusy) "جارٍ إنشاء المحتوى..." else "إنشاء المستند بالذكاء الاصطناعي",
                            enabled = !isBusy && docTopic.isNotBlank(),
                            onClick = {
                                errorMessage = null
                                isBusy = true
                                scope.launch {
                                    val res = viewModel.generateStudioDocumentDraft(selectedDocType, docTopic)
                                    isBusy = false
                                    if (res.isSuccess) docDraftMarkdown = res.getOrThrow().first
                                    else errorMessage = res.exceptionOrNull()?.localizedMessage ?: "تعذّر إنشاء المستند."
                                }
                            },
                            leadingContent = {
                                Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            },
                            modifier = Modifier.testTag("document_studio_generate_button")
                        )
                    }

                    if (docDraftMarkdown.isNotBlank()) {
                        GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                            Text("معاينة وتصدير الملف", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            MarkdownFormattedText(text = docDraftMarkdown)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val exportTitle = docTopic.take(36).ifBlank { selectedDocType }
                                Button(onClick = { viewModel.exportTextAsFile(exportTitle, docDraftMarkdown, ChatArtifactKind.PDF) }) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("PDF")
                                }
                                OutlinedButton(onClick = { viewModel.exportTextAsFile(exportTitle, docDraftMarkdown, ChatArtifactKind.DOCX) }) {
                                    Text("Word (.docx)")
                                }
                                OutlinedButton(onClick = { viewModel.exportTextAsFile(exportTitle, docDraftMarkdown, ChatArtifactKind.XLSX) }) {
                                    Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Excel (.xlsx)")
                                }
                                OutlinedButton(onClick = { viewModel.exportTextAsFile(exportTitle, docDraftMarkdown, ChatArtifactKind.PPTX) }) {
                                    Icon(Icons.Filled.Slideshow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("PowerPoint (.pptx)")
                                }
                                OutlinedButton(onClick = { viewModel.exportTextAsFile(exportTitle, docDraftMarkdown, ChatArtifactKind.CSV) }) {
                                    Text("CSV")
                                }
                                OutlinedButton(onClick = { viewModel.exportTextAsFile(exportTitle, docDraftMarkdown, ChatArtifactKind.MD) }) {
                                    Text("Markdown")
                                }
                            }
                        }
                    }
                } else {
                    // Multi-File & Video Analyzer Tab
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("رفع الملفات للتحليل والمقارنة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("يدعم PDF، Word (.docx)، Excel (.xlsx)، PowerPoint (.pptx)، CSV، صور، فيديو، وأكواد", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(
                                onClick = { multiFileLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.testTag("file_analyzer_pick_button")
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("إضافة ملفات")
                            }
                        }

                        if (attachedFiles.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            attachedFiles.forEachIndexed { idx, att ->
                                LiquidGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(att.displayName, style = MaterialTheme.typography.labelLarge)
                                            Text(
                                                text = if (att.bitmaps.isNotEmpty()) "${att.bitmaps.size} صفحات/إطارات • نص مستخرج: ${att.extractedText?.length ?: 0} حرف"
                                                else "نص مستخرج: ${att.extractedText?.length ?: 0} حرف",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { attachedFiles.removeAt(idx) }) {
                                            Icon(Icons.Filled.Close, contentDescription = "إزالة الملف", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = filePrompt,
                            onValueChange = { filePrompt = it },
                            label = { Text("سؤال أو مهمة التحليل") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        NovaGradientButton(
                            text = if (isBusy) "جارٍ تحليل الملفات..." else "تحليل الملفات المرفقة",
                            enabled = !isBusy && attachedFiles.isNotEmpty() && filePrompt.isNotBlank(),
                            onClick = {
                                errorMessage = null
                                isBusy = true
                                scope.launch {
                                    val res = viewModel.analyzeAttachmentsInStudio(attachedFiles.toList(), filePrompt)
                                    isBusy = false
                                    if (res.isSuccess) analysisResult = res.getOrThrow().first
                                    else errorMessage = res.exceptionOrNull()?.localizedMessage ?: "تعذّر تحليل الملفات."
                                }
                            },
                            modifier = Modifier.testTag("file_analyzer_run_button")
                        )
                    }

                    if (analysisResult.isNotBlank()) {
                        GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                            Text("نتيجة التحليل والمقارنة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            MarkdownFormattedText(text = analysisResult)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(onClick = { viewModel.exportTextAsFile("تحليل_ملفات_NOVA", analysisResult, ChatArtifactKind.PDF) }) {
                                    Text("تصدير PDF")
                                }
                                OutlinedButton(onClick = { viewModel.exportTextAsFile("تحليل_ملفات_NOVA", analysisResult, ChatArtifactKind.DOCX) }) {
                                    Text("تصدير Word (.docx)")
                                }
                                OutlinedButton(onClick = { viewModel.exportTextAsFile("تحليل_ملفات_NOVA", analysisResult, ChatArtifactKind.XLSX) }) {
                                    Text("تصدير Excel (.xlsx)")
                                }
                            }
                        }
                    }
                }

                if (isBusy) {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                            Text("جارٍ المعالجة والتحليل...")
                        }
                    }
                }

                if (errorMessage != null) {
                    GlassCard(accentBorder = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)) {
                        Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
