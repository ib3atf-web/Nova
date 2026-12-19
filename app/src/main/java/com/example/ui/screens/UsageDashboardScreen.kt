package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.NovaImageModelOption
import com.example.ai.NovaTextModelOption
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.EmeraldLive
import com.example.voice.HybridVoiceManager
import java.util.Locale

@Composable
fun UsageDashboardScreen(
    viewModel: NovaViewModel,
    onBack: () -> Unit
) {
    val usage by viewModel.platformUsageSnapshot.collectAsStateWithLifecycle()
    val policy by viewModel.platformQuotaPolicy.collectAsStateWithLifecycle()
    val hybridUsage by viewModel.hybridUsageSnapshot.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val entitlement by viewModel.platformController.entitlement.collectAsStateWithLifecycle()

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
                        modifier = Modifier.testTag("usage_dashboard_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("إدارة الاستخدام والتكلفة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("الرموز (Tokens)، الحدود الذكية، واختيار النماذج", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    Text(statusBanner.orEmpty(), modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (entitlement.isAdmin) {
                    GlassCard(accentBorder = EmeraldLive.copy(alpha = 0.65f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = EmeraldLive)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "حساب مسؤول — توكن بلا حدود ∞",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldLive
                                )
                                Text(
                                    text = "جميع العمليات (الدردشة، الصور، التعديل، الشعارات، المواقع، البرمجة، البحث، المستندات، والصوت) مفعّلة بالكامل دون قيود.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 1. Text & Tokens KPI Card
                GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("استهلاك النصوص والرموز التقديري", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        UsageMetricBox(
                            title = "طلبات اليوم",
                            value = usage.requestsToday.toString(),
                            subtitle = "الشهر: ${usage.requestsMonth}",
                            modifier = Modifier.weight(1f)
                        )
                        UsageMetricBox(
                            title = "تكلفة اليوم",
                            value = "$${String.format(Locale.US, "%.4f", usage.estimatedCostUsdToday)}",
                            subtitle = "الشهر: $${String.format(Locale.US, "%.4f", usage.estimatedCostUsdMonth)}",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "رموز اليوم: إدخال ${usage.inputTokensToday} • إخراج ${usage.outputTokensToday}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "رموز الشهر: إدخال ${usage.inputTokensMonth} • إخراج ${usage.outputTokensMonth}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "آخر نموذج مستخدم: ${usage.lastModelUsed} (~${usage.lastEstimatedTokens} رمز)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // 2. Media, Voice & Documents Card
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = EmeraldLive)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("الصور، الصوت، والمستندات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        UsageMetricBox(
                            title = "الصور اليوم",
                            value = usage.imagesGeneratedToday.toString(),
                            subtitle = "الشهر: ${usage.imagesGeneratedMonth}",
                            modifier = Modifier.weight(1f)
                        )
                        UsageMetricBox(
                            title = "المستندات",
                            value = usage.documentsExportedToday.toString(),
                            subtitle = "عمليات صوتية: ${usage.audioOpsToday}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "مكالمات الصوت المباشر اليوم: ${HybridVoiceManager.formatCallDuration(hybridUsage.geminiLiveSecondsToday)} • الجلسات: ${hybridUsage.sessionsCountToday}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "تكلفة الصوت الهجين الشهرية التقديرية: $${String.format(Locale.US, "%.3f", hybridUsage.totalCostMonthUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 3. Quota Policies & Protections
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("سياسات الحماية والحدود اليومية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تفعيل توليد وتعديل الصور", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("يمكنك إيقاف توليد الصور مؤقتاً لتوفير الحصة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = policy.imageGenerationEnabled && settings.imageGenerationEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.updatePlatformQuotaPolicy { it.copy(imageGenerationEnabled = enabled) }
                            },
                            modifier = Modifier.testTag("usage_image_gen_switch")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Text("الحد الأقصى للطلبات اليومية", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "غير محدود", 50 to "50 / يوم", 150 to "150 / يوم", 300 to "300 / يوم").forEach { (cap, label) ->
                            FilterChip(
                                selected = policy.maxRequestsPerDay == cap,
                                onClick = { viewModel.updatePlatformQuotaPolicy { it.copy(maxRequestsPerDay = cap) } },
                                label = { Text(label) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text("سقف الميزانية الشهرية التقديري (USD)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0f to "مفتوح", 2f to "$2", 5f to "$5", 15f to "$15").forEach { (cap, label) ->
                            FilterChip(
                                selected = policy.maxMonthlyBudgetUsd == cap,
                                onClick = { viewModel.updatePlatformQuotaPolicy { it.copy(maxMonthlyBudgetUsd = cap) } },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                // 4. Default Model Routing Selection
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تفضيل النماذج الذكية الافتراضية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("النموذج النصي الافتراضي", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NovaTextModelOption.entries.forEach { opt ->
                            FilterChip(
                                selected = settings.selectedTextModel == opt,
                                onClick = { viewModel.updateSettings { it.copy(selectedTextModel = opt) } },
                                label = { Text(opt.labelAr) }
                            )
                        }
                    }
                    Text(
                        text = settings.selectedTextModel.subtitleAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (settings.selectedTextModel.requiresBlazeWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("نموذج الصور الافتراضي", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NovaImageModelOption.entries.forEach { opt ->
                            FilterChip(
                                selected = settings.selectedImageModel == opt,
                                onClick = { viewModel.updateSettings { it.copy(selectedImageModel = opt) } },
                                label = { Text(opt.labelAr) }
                            )
                        }
                    }
                    Text(
                        text = settings.selectedImageModel.subtitleAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 5. Reset Button
                OutlinedButton(
                    onClick = { viewModel.resetPlatformUsage() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("usage_reset_button")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تصفير عدادات استخدام المنصة")
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun UsageMetricBox(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
