package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.BrandIdentityGuide
import com.example.ai.LogoLayoutType
import com.example.ai.NovaImageModelOption
import com.example.ai.NovaImageResolution
import com.example.studio.StudioGalleryItem
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MarkdownFormattedText
import com.example.ui.components.NovaGradientButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LogoStudioScreen(
    viewModel: NovaViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var brandName by remember { mutableStateOf("") }
    var industry by remember { mutableStateOf("") }
    var preferredColors by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf("Minimal فاخر") }
    var selectedLayout by remember { mutableStateOf(LogoLayoutType.ICON_EMBLEM) }
    var selectedRes by remember { mutableStateOf(NovaImageResolution.RES_2K) }
    var selectedModel by remember(settings.selectedImageModel) { mutableStateOf(settings.selectedImageModel) }

    var isGenerating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var resultPair by remember { mutableStateOf<Pair<StudioGalleryItem, BrandIdentityGuide>?>(null) }

    fun triggerGeneration(layoutOverride: LogoLayoutType = selectedLayout) {
        if (brandName.isBlank()) {
            errorMessage = "يرجى إدخال اسم العلامة التجارية أولاً."
            return
        }
        errorMessage = null
        isGenerating = true
        selectedLayout = layoutOverride
        scope.launch {
            val res = viewModel.generateBrandLogoAndGuide(
                brandName = brandName.trim(),
                industry = industry.trim().ifBlank { "التقنية والخدمات الحديثة" },
                preferredColors = preferredColors.trim(),
                styleNotes = selectedStyle,
                layoutType = layoutOverride,
                resolution = selectedRes,
                modelOverride = selectedModel
            )
            isGenerating = false
            if (res.isSuccess) {
                resultPair = res.getOrThrow()
            } else {
                errorMessage = res.exceptionOrNull()?.localizedMessage ?: "تعذّر توليد الشعار."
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
                        modifier = Modifier.testTag("logo_studio_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("استوديو الشعارات والهوية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "تصميم شعار + لوحة ألوان HEX + دليل هوية PDF",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (statusBanner != null) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = statusBanner.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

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
                GlassCard {
                    Text("بيانات العلامة التجارية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = brandName,
                        onValueChange = { brandName = it },
                        label = { Text("اسم العلامة التجارية") },
                        placeholder = { Text("مثال: نجم، NOVA Cafe، مدار...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("logo_brand_name_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = industry,
                        onValueChange = { industry = it },
                        label = { Text("المجال / النشاط") },
                        placeholder = { Text("مثال: قهوة مختصة، شركة برمجيات، عطور فاخرة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = preferredColors,
                        onValueChange = { preferredColors = it },
                        label = { Text("الألوان المفضلة (اختياري)") },
                        placeholder = { Text("مثال: كحلي عميق وذهبي مطفأ") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("نمط الشعار", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Minimal فاخر", "تقني حديث", "خط عربي معاصر", "هندسي حاد", "أيقوني كلاسيكي").forEach { style ->
                            FilterChip(
                                selected = selectedStyle == style,
                                onClick = { selectedStyle = style },
                                label = { Text(style) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("تكوين الشعار (Layout Variant)", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LogoLayoutType.entries.forEach { layout ->
                            FilterChip(
                                selected = selectedLayout == layout,
                                onClick = { selectedLayout = layout },
                                label = { Text(layout.labelAr) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("دقة الشعار", style = MaterialTheme.typography.labelLarge)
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

                    Spacer(modifier = Modifier.height(14.dp))
                    NovaGradientButton(
                        text = if (isGenerating) "جارٍ تصميم الشعار والدليل..." else "توليد الشعار + دليل الهوية",
                        enabled = !isGenerating && brandName.isNotBlank() && settings.imageGenerationEnabled,
                        onClick = { triggerGeneration(selectedLayout) },
                        leadingContent = {
                            Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        },
                        modifier = Modifier.testTag("logo_studio_generate_button")
                    )
                }

                if (isGenerating) {
                    GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                            Column {
                                Text("جارٍ تصميم الشعار وبناء دليل الهوية...", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("نولد الشعار بدقة عالية مع لوحة الألوان الرسمية.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    GlassCard(accentBorder = MaterialTheme.colorScheme.error.copy(alpha = 0.65f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                resultPair?.let { (logoItem, guide) ->
                    var bmp by remember(logoItem.filePath) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(logoItem.filePath) {
                        bmp = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(logoItem.filePath) }
                    }

                    GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
                        Text(logoItem.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        bmp?.let { b ->
                            Image(
                                bitmap = b.asImageBitmap(),
                                contentDescription = logoItem.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(onClick = { viewModel.saveGalleryItemToDevice(logoItem) }) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("حفظ PNG")
                            }
                            OutlinedButton(onClick = { viewModel.shareGalleryItem(logoItem) }) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("مشاركة")
                            }
                            OutlinedButton(
                                onClick = { viewModel.exportBrandGuidePdf(guide) },
                                modifier = Modifier.testTag("logo_export_brand_pdf_button")
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تصدير دليل الهوية PDF")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text("إنشاء نسخة أخرى من الشعار:", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LogoLayoutType.entries.forEach { variant ->
                                OutlinedButton(
                                    enabled = !isGenerating,
                                    onClick = { triggerGeneration(variant) }
                                ) {
                                    Text(variant.labelAr)
                                }
                            }
                        }
                    }

                    GlassCard {
                        Text("دليل الهوية البصرية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(guide.taglineAr, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("لوحة الألوان المعتمدة", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            guide.paletteHexes.forEach { hex ->
                                val parsed = runCatching { Color(android.graphics.Color.parseColor(hex)) }
                                    .getOrDefault(MaterialTheme.colorScheme.primary)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(parsed)
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(hex, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("الخطوط: ${guide.typographyNotesAr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(10.dp))
                        MarkdownFormattedText(text = guide.usageMarkdownAr)
                    }
                }
            }
        }
    }
}
