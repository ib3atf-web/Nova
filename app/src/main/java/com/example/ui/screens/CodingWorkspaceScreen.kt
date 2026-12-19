package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.studio.CodeDiagnosticItem
import com.example.studio.CodingStackOption
import com.example.studio.CodingWorkspaceEngine
import com.example.studio.FileDiffSummary
import com.example.studio.StudioProjectFile
import com.example.studio.StudioProjectType
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NovaGradientButton
import com.example.ui.theme.EmeraldLive
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CodingWorkspaceScreen(
    viewModel: NovaViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val savedProjects by viewModel.savedProjects.collectAsStateWithLifecycle()
    val activeProjectId by viewModel.activeStudioProjectId.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var prompt by remember { mutableStateOf("") }
    var selectedStack by remember { mutableStateOf(CodingStackOption.ANDROID_COMPOSE) }
    var isWorking by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var currentProject by remember(activeProjectId, savedProjects) {
        mutableStateOf(
            savedProjects.firstOrNull {
                it.id == activeProjectId && (it.type == StudioProjectType.ANDROID_KOTLIN || it.type == StudioProjectType.WEB_APP)
            } ?: savedProjects.firstOrNull {
                it.type == StudioProjectType.ANDROID_KOTLIN || it.type == StudioProjectType.WEB_APP
            }
        )
    }
    var selectedFilePath by remember(currentProject?.id) {
        mutableStateOf(currentProject?.files?.firstOrNull()?.path.orEmpty())
    }

    var aiInstruction by remember { mutableStateOf("") }
    var lastExplanation by remember { mutableStateOf<String?>(null) }
    var lastDiffs by remember { mutableStateOf<List<FileDiffSummary>>(emptyList()) }
    var staticChecks by remember { mutableStateOf<List<CodeDiagnosticItem>>(emptyList()) }
    val jsConsoleLogs = remember { mutableStateListOf<String>() }
    var runJsSandbox by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFilePathDraft by remember { mutableStateOf("") }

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
                        modifier = Modifier.testTag("coding_workspace_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentProject?.title ?: "بيئة البرمجة بالذكاء الاصطناعي",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "مشاريع Kotlin/Compose & Web • فحص الأكواد • تصدير ZIP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("المحرر والملفات") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("إصلاح وفحص ذكي") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("تصدير ZIP") })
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

            when (selectedTab) {
                0 -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 900.dp)
                            .align(Alignment.CenterHorizontally)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassCard {
                            Text("إنشاء مشروع برمجي جديد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CodingStackOption.entries.forEach { stack ->
                                    FilterChip(
                                        selected = selectedStack == stack,
                                        onClick = { selectedStack = stack },
                                        label = { Text(stack.labelAr) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = prompt,
                                onValueChange = { prompt = it },
                                placeholder = { Text("مثال: شاشة تتبع مصاريف شهرية بـ Jetpack Compose مع Room وViewModel...") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("coding_prompt_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            NovaGradientButton(
                                text = if (isWorking) "جارٍ توليد الملفات البرمجية..." else "توليد المشروع البرمجي",
                                enabled = !isWorking && prompt.isNotBlank(),
                                onClick = {
                                    errorMessage = null
                                    isWorking = true
                                    scope.launch {
                                        val res = viewModel.generateCodeProject(prompt, selectedStack)
                                        isWorking = false
                                        if (res.isSuccess) {
                                            val proj = res.getOrThrow()
                                            currentProject = proj
                                            selectedFilePath = proj.files.firstOrNull()?.path.orEmpty()
                                            staticChecks = CodingWorkspaceEngine.runStaticCodeChecks(proj.files)
                                        } else {
                                            errorMessage = res.exceptionOrNull()?.localizedMessage ?: "تعذّر توليد المشروع."
                                        }
                                    }
                                },
                                leadingContent = {
                                    Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                },
                                modifier = Modifier.testTag("coding_generate_button")
                            )
                        }

                        if (isWorking) {
                            GlassCard {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                                    Text("يكتب NOVA بنية المشروع والملفات البرمجية...", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        if (errorMessage != null) {
                            GlassCard(accentBorder = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)) {
                                Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                            }
                        }

                        currentProject?.let { proj ->
                            val activeFile = proj.files.firstOrNull { it.path == selectedFilePath } ?: proj.files.firstOrNull()
                            var codeDraft by remember(activeFile?.path, proj.updatedAtMillis) {
                                mutableStateOf(activeFile?.content.orEmpty())
                            }
                            GlassCard {
                                Text("شجرة الملفات (${proj.files.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    proj.files.forEach { file ->
                                        FilterChip(
                                            selected = file.path == activeFile?.path,
                                            onClick = { selectedFilePath = file.path },
                                            label = { Text(file.path) }
                                        )
                                    }
                                    OutlinedButton(onClick = { showNewFileDialog = true }) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("ملف")
                                    }
                                }

                                if (activeFile != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            val updatedFiles = proj.files.map {
                                                if (it.path == activeFile.path) it.copy(content = codeDraft) else it
                                            }
                                            val updated = viewModel.saveStudioProject(proj.copy(files = updatedFiles))
                                            currentProject = updated
                                            staticChecks = CodingWorkspaceEngine.runStaticCodeChecks(updated.files)
                                        }) {
                                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("حفظ الملف")
                                        }
                                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(codeDraft)) }) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("نسخ")
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = codeDraft,
                                        onValueChange = { codeDraft = it },
                                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                        minLines = 12,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val proj = currentProject
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 900.dp)
                            .align(Alignment.CenterHorizontally)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (proj == null) {
                            GlassCard { Text("أنشئ أو افتح مشروعاً برمجياً أولاً لاستخدام أدوات الإصلاح والفحص.") }
                        } else {
                            GlassCard {
                                Text("أوامر الذكاء الاصطناعي للمشروع", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "إصلاح الأخطاء" to "افحص جميع الملفات وأصلح أي أخطاء برمجية أو ثغرات واذكر ما تم إصلاحه",
                                        "شرح البنية" to "اشرح بنية هذا المشروع ووظيفة كل ملف بالعربية دون تعديل الملفات",
                                        "تحسين الأداء" to "حسّن جودة الكود وإدارة الحالة ومعالجة الأخطاء",
                                        "إضافة اختبارات" to "أضف ملف اختبارات وحدة (Unit Tests) يغطي الوظائف الأساسية"
                                    ).forEach { (label, inst) ->
                                        FilterChip(
                                            selected = aiInstruction == inst,
                                            onClick = { aiInstruction = inst },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = aiInstruction,
                                    onValueChange = { aiInstruction = it },
                                    placeholder = { Text("اكتب تعليمات الإصلاح أو التعديل البرمجي...") },
                                    minLines = 2,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("coding_ai_instruction_input")
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                NovaGradientButton(
                                    text = if (isWorking) "جارٍ التحليل والتنفيذ..." else "تنفيذ على المشروع",
                                    enabled = !isWorking && aiInstruction.isNotBlank(),
                                    onClick = {
                                        errorMessage = null
                                        isWorking = true
                                        scope.launch {
                                            val res = viewModel.modifyOrExplainCodeProject(proj, selectedFilePath, aiInstruction)
                                            isWorking = false
                                            if (res.isSuccess) {
                                                val out = res.getOrThrow()
                                                currentProject = out.project
                                                lastExplanation = out.explanationAr
                                                lastDiffs = out.diffs
                                                staticChecks = CodingWorkspaceEngine.runStaticCodeChecks(out.project.files)
                                            } else {
                                                errorMessage = res.exceptionOrNull()?.localizedMessage ?: "تعذّر تنفيذ العملية."
                                            }
                                        }
                                    },
                                    leadingContent = {
                                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                )
                            }

                            if (!lastExplanation.isNullOrBlank() || lastDiffs.isNotEmpty()) {
                                GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                                    Text("ملخص التعديلات والفروقات (Diff)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    lastExplanation?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                    lastDiffs.forEach { diff ->
                                        Text(
                                            text = "• ${diff.path}: +${diff.addedLines} / -${diff.removedLines} سطر",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }

                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("الفحص الثابت للأكواد والاختبار", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    OutlinedButton(onClick = {
                                        staticChecks = CodingWorkspaceEngine.runStaticCodeChecks(proj.files)
                                        if (proj.type == StudioProjectType.WEB_APP) {
                                            jsConsoleLogs.clear()
                                            runJsSandbox = true
                                        }
                                    }) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("فحص وتشغيل")
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                val checks = staticChecks.ifEmpty { CodingWorkspaceEngine.runStaticCodeChecks(proj.files) }
                                checks.forEach { diag ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(vertical = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (diag.isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = if (diag.isError) MaterialTheme.colorScheme.error else EmeraldLive,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text("${diag.filePath}: ${diag.messageAr}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }

                                if (proj.type == StudioProjectType.ANDROID_KOTLIN) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "ملاحظة تقنية صادقة: ترجمة ملفات Android/Kotlin إلى APK تتطلب Android Studio + Gradle SDK على جهاز التطوير، لذلك يمكنك فحص البنية هنا ثم تصدير المشروع كاملاً كـ ZIP لبنائه مباشرة في Android Studio.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else if (runJsSandbox) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    val htmlContent = proj.files.firstOrNull { it.path.endsWith(".html") }?.content
                                        ?: "<html><body><script>${proj.files.filter { it.path.endsWith(".js") }.joinToString("\n") { it.content }}</script></body></html>"
                                    AndroidView(
                                        factory = { ctx ->
                                            WebView(ctx).apply {
                                                settings.javaScriptEnabled = true
                                                webChromeClient = object : WebChromeClient() {
                                                    override fun onConsoleMessage(cm: ConsoleMessage?): Boolean {
                                                        cm?.let {
                                                            jsConsoleLogs.add("[${it.messageLevel()}] ${it.message()} (line ${it.lineNumber()})")
                                                        }
                                                        return true
                                                    }
                                                }
                                            }
                                        },
                                        update = { wv ->
                                            wv.loadDataWithBaseURL("https://nova-sandbox.local/", htmlContent, "text/html", "UTF-8", null)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp)
                                    )
                                    if (jsConsoleLogs.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                                                .padding(8.dp)
                                        ) {
                                            Text(
                                                text = jsConsoleLogs.joinToString("\n"),
                                                color = Color(0xFF93E5AB),
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val proj = currentProject
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .align(Alignment.CenterHorizontally)
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (proj == null) {
                            GlassCard { Text("لا يوجد مشروع مفتوح حالياً للتصدير.") }
                        } else {
                            GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                                Text("تصدير المشروع البرمجي: ${proj.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("عدد الملفات: ${proj.files.size} • النوع: ${proj.type.labelAr}", style = MaterialTheme.typography.bodySmall)
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { viewModel.exportProjectZipToDevice(proj) }) {
                                        Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("حفظ ZIP بالجهاز")
                                    }
                                    OutlinedButton(onClick = { viewModel.shareProjectZip(proj) }) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("مشاركة ZIP")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFileDialog && currentProject != null) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("إضافة ملف برمجي", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newFilePathDraft,
                    onValueChange = { newFilePathDraft = it },
                    label = { Text("المسار (مثال: ui/Component.kt)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = newFilePathDraft.isNotBlank(),
                    onClick = {
                        val clean = newFilePathDraft.trim().removePrefix("/")
                        val proj = currentProject!!
                        if (proj.files.none { it.path.equals(clean, ignoreCase = true) }) {
                            val updated = viewModel.saveStudioProject(
                                proj.copy(files = proj.files + StudioProjectFile(clean, "// $clean\n"))
                            )
                            currentProject = updated
                            selectedFilePath = clean
                        }
                        newFilePathDraft = ""
                        showNewFileDialog = false
                    }
                ) { Text("إضافة") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("إلغاء") }
            }
        )
    }
}
