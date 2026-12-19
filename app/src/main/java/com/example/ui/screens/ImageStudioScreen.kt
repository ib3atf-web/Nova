package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.NovaAspectRatio
import com.example.ai.NovaImageModelOption
import com.example.ai.NovaImageResolution
import com.example.ai.NovaImageStylePreset
import com.example.studio.StudioGalleryItem
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NovaGradientButton
import com.example.ui.theme.LocalNovaAccents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ImageStudioScreen(
    viewModel: NovaViewModel,
    initialTab: Int = 0,
    onOpenInChat: () -> Unit = {},
    onBack: () -> Unit
) {
    val accents = LocalNovaAccents.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val galleryItems by viewModel.galleryItems.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var prompt by remember { mutableStateOf("") }
    val referenceImages = remember { mutableStateListOf<Bitmap>() }
    var selectedStyle by remember { mutableStateOf(NovaImageStylePreset.PHOTOREALISTIC) }
    var selectedRatio by remember { mutableStateOf(NovaAspectRatio.SQUARE_1_1) }
    var selectedRes by remember { mutableStateOf(NovaImageResolution.RES_1K) }
    var selectedModel by remember(settings.selectedImageModel) { mutableStateOf(settings.selectedImageModel) }

    var isGenerating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var latestItem by remember { mutableStateOf<StudioGalleryItem?>(null) }
    var previewDialogItem by remember { mutableStateOf<StudioGalleryItem?>(null) }
    var galleryFilter by remember { mutableStateOf("ALL") }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = viewModel.decodeImageFromUri(uri)
                if (bmp != null) {
                    if (referenceImages.size >= 3) referenceImages.removeAt(0)
                    referenceImages.add(bmp)
                    errorMessage = null
                } else {
                    errorMessage = "تعذّر قراءة الصورة المرجعية المختارة."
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
            // Top Capsule Bar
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
                        modifier = Modifier.testTag("image_studio_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedTab == 0) "استوديو الصور الاحترافي" else "معرض الصور والشعارات",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "توليد، تعديل صور مرجعية، دقة 1K–4K",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { selectedTab = if (selectedTab == 0) 1 else 0 },
                        modifier = Modifier.testTag("image_studio_gallery_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Collections,
                            contentDescription = "معرض الصور",
                            tint = MaterialTheme.colorScheme.primary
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
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("استوديو التوليد والتعديل") },
                    modifier = Modifier.testTag("image_studio_tab_create")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("المعرض (${galleryItems.size})") },
                    modifier = Modifier.testTag("image_studio_tab_gallery")
                )
            }

            if (statusBanner != null) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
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

            if (selectedTab == 0) {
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
                    if (!settings.imageGenerationEnabled) {
                        GlassCard(accentBorder = MaterialTheme.colorScheme.error.copy(alpha = 0.55f)) {
                            Text(
                                text = "توليد الصور معطّل حالياً من سياسة الاستخدام والإعدادات.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    viewModel.updatePlatformQuotaPolicy { it.copy(imageGenerationEnabled = true) }
                                },
                                modifier = Modifier.testTag("image_studio_enable_btn")
                            ) {
                                Text("تفعيل توليد الصور الآن")
                            }
                        }
                    }

                    // Reference Images & Quick Edit Presets
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("الصور المرجعية للتعديل (اختياري)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "أضف حتى 3 صور لتعديلها، دمجها، أو تغيير خلفيتها",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    imagePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("image_studio_pick_ref_button")
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إرفاق")
                            }
                        }

                        if (referenceImages.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                referenceImages.forEachIndexed { idx, bmp ->
                                    Box(modifier = Modifier.size(84.dp)) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "صورة مرجعية ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(14.dp))
                                        )
                                        IconButton(
                                            onClick = { referenceImages.removeAt(idx) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "إزالة الصورة", tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "تحسين احترافي" to "حسّن الإضاءة والألوان والحدة مع الحفاظ التام على الملامح الأصلية",
                                    "تغيير الخلفية" to "انقل العنصر الرئيسي إلى خلفية استوديو فاخرة بإضاءة ناعمة",
                                    "عزل الخلفية" to "اعزل العنصر الرئيسي على خلفية بيضاء نقية تماماً للتجارة الإلكترونية",
                                    "تحويل 3D" to "أعد تجسيد الصورة بأسلوب مجسم ثلاثي الأبعاد ناعم الإضاءة"
                                ).forEach { (chipLabel, editCue) ->
                                    FilterChip(
                                        selected = prompt.contains(editCue.take(15)),
                                        onClick = { prompt = editCue },
                                        label = { Text(chipLabel) }
                                    )
                                }
                            }
                        }
                    }

                    // Prompt & Controls Card
                    GlassCard {
                        Text("وصف الصورة أو التعديل", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            placeholder = { Text("مثال: زجاجة عطر فاخرة على رخام أسود مع إضاءة ذهبية دافئة...") },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("image_studio_prompt_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Text("الأسلوب الفني", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NovaImageStylePreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = selectedStyle == preset,
                                    onClick = { selectedStyle = preset },
                                    label = { Text(preset.labelAr) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("نسبة الأبعاد", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NovaAspectRatio.entries.forEach { ratio ->
                                FilterChip(
                                    selected = selectedRatio == ratio,
                                    onClick = { selectedRatio = ratio },
                                    label = { Text(ratio.labelAr) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("دقة الإخراج والمحرك", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NovaImageResolution.entries.forEach { res ->
                                FilterChip(
                                    selected = selectedRes == res,
                                    onClick = { selectedRes = res },
                                    label = { Text(res.labelAr) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NovaImageModelOption.entries.forEach { opt ->
                                FilterChip(
                                    selected = selectedModel == opt,
                                    onClick = { selectedModel = opt },
                                    label = { Text(opt.labelAr) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        NovaGradientButton(
                            text = if (isGenerating) "جارٍ إنشاء الصورة..." else if (referenceImages.isEmpty()) "إنشاء الصورة الآن" else "تطبيق التعديل بالذكاء الاصطناعي",
                            enabled = !isGenerating && prompt.isNotBlank() && settings.imageGenerationEnabled,
                            onClick = {
                                errorMessage = null
                                isGenerating = true
                                scope.launch {
                                    val result = viewModel.generateStudioImage(
                                        prompt = prompt,
                                        referenceImages = referenceImages.toList(),
                                        stylePreset = selectedStyle,
                                        aspectRatio = selectedRatio,
                                        resolution = selectedRes,
                                        modelOverride = selectedModel
                                    )
                                    isGenerating = false
                                    if (result.isSuccess) {
                                        latestItem = result.getOrThrow()
                                    } else {
                                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "تعذّر إنشاء الصورة."
                                    }
                                }
                            },
                            leadingContent = {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            },
                            modifier = Modifier.testTag("image_studio_generate_button")
                        )
                    }

                    if (isGenerating) {
                        GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                                Column {
                                    Text("جارٍ توليد الصورة عبر محرك Gemini...", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("قد تستغرق العملية 20–60 ثانية حسب الدقة المختارة.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    if (errorMessage != null) {
                        GlassCard(accentBorder = MaterialTheme.colorScheme.error.copy(alpha = 0.65f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(errorMessage.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    latestItem?.let { item ->
                        GalleryBitmapPreviewCard(
                            item = item,
                            onSave = { viewModel.saveGalleryItemToDevice(item) },
                            onShare = { viewModel.shareGalleryItem(item) },
                            onUseAsRef = {
                                scope.launch(Dispatchers.IO) {
                                    val bmp = BitmapFactory.decodeFile(item.filePath)
                                    withContext(Dispatchers.Main) {
                                        if (bmp != null) {
                                            referenceImages.clear()
                                            referenceImages.add(bmp)
                                        }
                                    }
                                }
                            },
                            onEditInChat = {
                                viewModel.openGalleryItemInChatEditor(item)
                                onOpenInChat()
                            }
                        )
                    }
                }
            } else {
                // Gallery Tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("ALL" to "الكل", "IMAGE" to "الصور", "LOGO" to "الشعارات").forEach { (key, label) ->
                            FilterChip(
                                selected = galleryFilter == key,
                                onClick = { galleryFilter = key },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val filtered = remember(galleryItems, galleryFilter) {
                        when (galleryFilter) {
                            "IMAGE" -> galleryItems.filter { it.kind == "IMAGE" }
                            "LOGO" -> galleryItems.filter { it.kind == "LOGO" }
                            else -> galleryItems
                        }
                    }
                    if (filtered.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "لا توجد صور محفوظة في المعرض بعد.\nابدأ بتوليد صورة أو شعار وسيتم حفظه هنا تلقائياً.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(158.dp),
                            contentPadding = PaddingValues(bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                GalleryGridTile(
                                    item = item,
                                    onClick = { previewDialogItem = item }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewDialogItem?.let { item ->
        var bmp by remember(item.filePath) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(item.filePath) {
            bmp = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(item.filePath) }
        }
        AlertDialog(
            onDismissRequest = { previewDialogItem = null },
            title = { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    bmp?.let { b ->
                        Image(
                            bitmap = b.asImageBitmap(),
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                    Text(
                        text = "${item.aspectRatioLabel} • ${item.resolutionLabel} • ${item.modelUsed}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(item.prompt, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { viewModel.saveGalleryItemToDevice(item) }) { Text("حفظ") }
                    OutlinedButton(onClick = { viewModel.shareGalleryItem(item) }) { Text("مشاركة") }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.deleteGalleryItem(item.id)
                        previewDialogItem = null
                    }) {
                        Text("حذف", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { previewDialogItem = null }) { Text("إغلاق") }
                }
            }
        )
    }
}

@Composable
private fun GalleryBitmapPreviewCard(
    item: StudioGalleryItem,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onUseAsRef: () -> Unit,
    onEditInChat: () -> Unit
) {
    var bmp by remember(item.filePath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.filePath) {
        bmp = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(item.filePath) }
    }
    GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
        Text("النتيجة النهائية (${item.resolutionLabel} • ${item.aspectRatioLabel})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        bmp?.let { b ->
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = item.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("النموذج المستخدم: ${item.modelUsed}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = onSave) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("حفظ بالجهاز")
            }
            OutlinedButton(onClick = onShare) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("مشاركة")
            }
            OutlinedButton(onClick = onUseAsRef) { Text("تعديل إضافي") }
            OutlinedButton(onClick = onEditInChat) { Text("إرسال للشات") }
        }
    }
}

@Composable
private fun GalleryGridTile(
    item: StudioGalleryItem,
    onClick: () -> Unit
) {
    var bmp by remember(item.filePath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.filePath) {
        bmp = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(item.filePath) }
    }
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center
            ) {
                bmp?.let { b ->
                    Image(
                        bitmap = b.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(item.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = "${if (item.kind == "LOGO") "شعار" else "صورة"} • ${item.resolutionLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
