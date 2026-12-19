package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.studio.StudioProject
import com.example.studio.StudioProjectFile
import com.example.studio.StudioProjectType
import com.example.studio.WebsiteTemplatePreset
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NovaGradientButton
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream

private const val PREVIEW_ORIGIN = "https://nova-preview.local"

@Composable
fun WebsiteBuilderScreen(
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
    var selectedTemplate by remember { mutableStateOf(WebsiteTemplatePreset.SAAS) }
    var arabicRtl by remember { mutableStateOf(true) }
    var isBuilding by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var currentProject by remember(activeProjectId, savedProjects) {
        mutableStateOf(
            savedProjects.firstOrNull { it.id == activeProjectId && it.type == StudioProjectType.WEBSITE }
                ?: savedProjects.firstOrNull { it.type == StudioProjectType.WEBSITE }
        )
    }
    var selectedFilePath by remember(currentProject?.id) {
        mutableStateOf(currentProject?.entryFilePath ?: "index.html")
    }
    var mobilePreview by remember { mutableStateOf(true) }
    var previewReloadVersion by remember { mutableIntStateOf(0) }
    var fullscreenPreview by remember { mutableStateOf(false) }

    var refineInstruction by remember { mutableStateOf("") }
    var lastChangedPaths by remember { mutableStateOf<List<String>>(emptyList()) }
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
                        modifier = Modifier.testTag("website_builder_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentProject?.title ?: "منشئ المواقع التفاعلي",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "HTML / CSS / JS متعددة الملفات + معاينة حية + تصدير ZIP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (currentProject != null) {
                        IconButton(
                            onClick = { fullscreenPreview = true },
                            modifier = Modifier.testTag("website_fullscreen_button")
                        ) {
                            Icon(Icons.Filled.Fullscreen, contentDescription = "معاينة ملء الشاشة")
                        }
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
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("البناء والمعاينة") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("الملفات (${currentProject?.files?.size ?: 0})") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("تعديل ذكي") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("التصدير والنشر") })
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
                            Text("صف الموقع المطلوب", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = prompt,
                                onValueChange = { prompt = it },
                                placeholder = { Text("مثال: موقع متجر إلكتروني لبيع القهوة المختصة مع سلة مشتريات وبحث تفاعلي...") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("website_prompt_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("نوع القالب", style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WebsiteTemplatePreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = selectedTemplate == preset,
                                        onClick = { selectedTemplate = preset },
                                        label = { Text(preset.labelAr) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("واجهة عربية من اليمين لليسار (RTL)", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = arabicRtl, onCheckedChange = { arabicRtl = it })
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            NovaGradientButton(
                                text = if (isBuilding) "جارٍ إنشاء الموقع وتجهيز المعاينة..." else "إنشاء الموقع الآن",
                                enabled = !isBuilding && prompt.isNotBlank(),
                                onClick = {
                                    errorMessage = null
                                    isBuilding = true
                                    scope.launch {
                                        val res = viewModel.generateWebsiteProject(prompt, selectedTemplate, arabicRtl)
                                        isBuilding = false
                                        if (res.isSuccess) {
                                            val out = res.getOrThrow()
                                            currentProject = out.project
                                            selectedFilePath = out.project.entryFilePath
                                            lastChangedPaths = out.changedPaths
                                            previewReloadVersion++
                                        } else {
                                            errorMessage = res.exceptionOrNull()?.localizedMessage ?: "تعذّر إنشاء الموقع."
                                        }
                                    }
                                },
                                leadingContent = {
                                    Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                },
                                modifier = Modifier.testTag("website_generate_button")
                            )
                        }

                        if (isBuilding) {
                            GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                                    Text("يكتب NOVA ملفات HTML وCSS وJavaScript الكاملة...", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        if (errorMessage != null) {
                            GlassCard(accentBorder = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        currentProject?.let { proj ->
                            GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("المعاينة الحية التفاعلية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(proj.summaryAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(onClick = { mobilePreview = true }) {
                                            Icon(
                                                Icons.Filled.PhoneAndroid,
                                                contentDescription = "عرض الهاتف",
                                                tint = if (mobilePreview) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { mobilePreview = false }) {
                                            Icon(
                                                Icons.Filled.DesktopWindows,
                                                contentDescription = "عرض سطح المكتب",
                                                tint = if (!mobilePreview) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { previewReloadVersion++ }) {
                                            Icon(Icons.Filled.Refresh, contentDescription = "تحديث المعاينة")
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val frameModifier = if (mobilePreview) {
                                        Modifier
                                            .widthIn(max = 390.dp)
                                            .fillMaxWidth()
                                            .height(470.dp)
                                    } else {
                                        Modifier
                                            .fillMaxWidth()
                                            .height(470.dp)
                                    }
                                    SandboxedProjectWebView(
                                        project = proj,
                                        reloadToken = previewReloadVersion,
                                        desktopViewport = !mobilePreview,
                                        modifier = frameModifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                            .testTag("website_preview_webview")
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Files & Code Editor Tab
                    val proj = currentProject
                    if (proj == null) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("أنشئ موقعاً أولاً لاستعراض وتعديل ملفاته.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        val activeFile = proj.files.firstOrNull { it.path == selectedFilePath } ?: proj.files.firstOrNull()
                        var codeDraft by remember(activeFile?.path, proj.updatedAtMillis) {
                            mutableStateOf(activeFile?.content.orEmpty())
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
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
                                    Text("ملف جديد")
                                }
                            }

                            if (activeFile != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            val updatedFiles = proj.files.map {
                                                if (it.path == activeFile.path) it.copy(content = codeDraft) else it
                                            }
                                            val updatedProj = viewModel.saveStudioProject(proj.copy(files = updatedFiles))
                                            currentProject = updatedProj
                                            previewReloadVersion++
                                        },
                                        modifier = Modifier.testTag("website_save_code_button")
                                    ) {
                                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("حفظ وتحديث المعاينة")
                                    }
                                    OutlinedButton(onClick = {
                                        clipboard.setText(AnnotatedString(codeDraft))
                                    }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("نسخ")
                                    }
                                }

                                OutlinedTextField(
                                    value = codeDraft,
                                    onValueChange = { codeDraft = it },
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // Conversational AI Refinement Tab
                    val proj = currentProject
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .align(Alignment.CenterHorizontally)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (proj == null) {
                            GlassCard {
                                Text("أنشئ موقعاً من التبويب الأول لتتمكن من تعديله بالذكاء الاصطناعي هنا.")
                            }
                        } else {
                            GlassCard {
                                Text("تعديل الموقع بالمحادثة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "اطلب تعديلاً وسيقوم NOVA بتحديث الملفات المتأثرة مع الحفاظ على باقي الموقع.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "تبديل ليلي/نهاري" to "أضف زر تبديل بين الوضع الليلي والنهاري في أعلى الصفحة",
                                        "قسم الأسعار" to "أضف قسم خطط أسعار احترافي من 3 باقات مع مقارنة المزايا",
                                        "نموذج تواصل" to "أضف نموذج تواصل متكامل مع تحقق فوري من البيانات وإشعار نجاح",
                                        "تحسين الجوال" to "حسّن تنسيق الهواتف والقائمة المنسدلة لتكون أكثر سلاسة"
                                    ).forEach { (chipTitle, cue) ->
                                        FilterChip(
                                            selected = refineInstruction == cue,
                                            onClick = { refineInstruction = cue },
                                            label = { Text(chipTitle) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = refineInstruction,
                                    onValueChange = { refineInstruction = it },
                                    placeholder = { Text("اكتب التعديل المطلوب...") },
                                    minLines = 3,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("website_refine_input")
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                NovaGradientButton(
                                    text = if (isBuilding) "جارٍ تطبيق التعديل..." else "تطبيق التعديل بالذكاء",
                                    enabled = !isBuilding && refineInstruction.isNotBlank(),
                                    onClick = {
                                        errorMessage = null
                                        isBuilding = true
                                        scope.launch {
                                            val res = viewModel.refineWebsiteProject(proj, refineInstruction)
                                            isBuilding = false
                                            if (res.isSuccess) {
                                                val out = res.getOrThrow()
                                                currentProject = out.project
                                                lastChangedPaths = out.changedPaths
                                                refineInstruction = ""
                                                previewReloadVersion++
                                                selectedTab = 0
                                            } else {
                                                errorMessage = res.exceptionOrNull()?.localizedMessage ?: "تعذّر تطبيق التعديل."
                                            }
                                        }
                                    },
                                    leadingContent = {
                                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                    },
                                    modifier = Modifier.testTag("website_refine_apply_button")
                                )
                            }
                            if (lastChangedPaths.isNotEmpty()) {
                                GlassCard {
                                    Text("آخر الملفات المعدّلة:", fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(lastChangedPaths.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // Export & Honest Hosting Tab
                    val proj = currentProject
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .align(Alignment.CenterHorizontally)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (proj != null) {
                            GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                                Text("تصدير مشروع الموقع (ZIP)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "يضم الملف المضغوط جميع ملفات الموقع (${proj.files.joinToString { it.path }}) جاهزة للرفع أو الفتح في أي متصفح.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { viewModel.exportProjectZipToDevice(proj) },
                                        modifier = Modifier.testTag("website_export_zip_button")
                                    ) {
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

                        GlassCard {
                            Text("إرشادات النشر الحقيقي على الإنترنت", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "يعمل الموقع حالياً في معاينة محلية معزولة داخل الهاتف، ولا يتم حجز رابط عام تلقائياً دون استضافة خارجية. لنشره برابط حقيقي:\n\n" +
                                    "1) احفظ ملف ZIP وقم بفك ضغطه.\n" +
                                    "2) ارفعه مباشرة إلى Firebase Hosting (`firebase deploy --only hosting`) أو Netlify Drop أو Vercel أو GitHub Pages.\n" +
                                    "3) ستحصل فوراً على رابط HTTPS عام يعمل من أي مكان.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }

    if (fullscreenPreview && currentProject != null) {
        Dialog(
            onDismissRequest = { fullscreenPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                SandboxedProjectWebView(
                    project = currentProject!!,
                    reloadToken = previewReloadVersion,
                    desktopViewport = false,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { fullscreenPreview = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق ملء الشاشة", tint = Color.White)
                }
            }
        }
    }

    if (showNewFileDialog && currentProject != null) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("إضافة ملف للموقع", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newFilePathDraft,
                    onValueChange = { newFilePathDraft = it },
                    label = { Text("اسم الملف (مثل: about.html أو data.js)") },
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
                                proj.copy(files = proj.files + StudioProjectFile(clean, "<!-- $clean -->\n"))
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SandboxedProjectWebView(
    project: StudioProject,
    reloadToken: Int,
    desktopViewport: Boolean,
    modifier: Modifier = Modifier
) {
    val fileMap = remember(project, project.updatedAtMillis, reloadToken) {
        project.files.associate { it.path.trimStart('/').lowercase() to it.content }
    }
    val entryPath = remember(project) { project.entryFilePath.trimStart('/').lowercase() }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.useWideViewPort = desktopViewport
                settings.loadWithOverviewMode = desktopViewport
            }
        },
        update = { webView ->
            webView.settings.useWideViewPort = desktopViewport
            webView.settings.loadWithOverviewMode = desktopViewport
            webView.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    if (!uri.toString().startsWith(PREVIEW_ORIGIN)) return super.shouldInterceptRequest(view, request)
                    val relPath = uri.encodedPath?.trimStart('/')?.ifBlank { entryPath }?.lowercase() ?: entryPath
                    val content = fileMap[relPath] ?: fileMap[entryPath] ?: return WebResourceResponse(
                        "text/plain",
                        "UTF-8",
                        ByteArrayInputStream("Not found".toByteArray())
                    )
                    val mime = when {
                        relPath.endsWith(".css") -> "text/css"
                        relPath.endsWith(".js") -> "application/javascript"
                        relPath.endsWith(".svg") -> "image/svg+xml"
                        relPath.endsWith(".json") -> "application/json"
                        else -> "text/html"
                    }
                    return WebResourceResponse(
                        mime,
                        "UTF-8",
                        ByteArrayInputStream(content.toByteArray(Charsets.UTF_8))
                    )
                }
            }
            webView.loadUrl("$PREVIEW_ORIGIN/$entryPath?v=$reloadToken")
        },
        modifier = modifier
    )
}
