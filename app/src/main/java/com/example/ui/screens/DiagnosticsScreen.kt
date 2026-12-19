package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.DiagnosticStatus
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldLive
import com.example.voice.HybridVoiceManager
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(
    viewModel: NovaViewModel,
    onBack: () -> Unit
) {
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val metrics by viewModel.voiceMetrics.collectAsStateWithLifecycle()
    val hybridUsage by viewModel.hybridUsageSnapshot.collectAsStateWithLifecycle()
    val hybridLimits by viewModel.hybridUsageLimits.collectAsStateWithLifecycle()
    val hybridHud by viewModel.hybridHudState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.runFullDiagnostics(runVoiceLoopTest = false)
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            TopAppBar(
                title = { Text("تشخيص النظام", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("diagnostics_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.runFullDiagnostics(runVoiceLoopTest = false) },
                        modifier = Modifier.testTag("diagnostics_refresh")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "تحديث الفحص")
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("مؤشرات الصوت المباشر والأداء", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("المحرك: ${metrics.activeEngineLabel}", style = MaterialTheme.typography.bodyMedium)
                        Text("النموذج الفعلي الأخير: ${metrics.lastModelUsed}${if (metrics.lastFallbackTriggered) " (احتياطي)" else ""}", style = MaterialTheme.typography.bodyMedium)
                        Text("الصوت المختار: ${metrics.selectedVoiceName}", style = MaterialTheme.typography.bodyMedium)
                        Text("وضع المقاطعة: ${metrics.vadMode}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "وصول أول جزء نصي (TTFT): ${metrics.lastFirstTextTokenMs?.let { "${it}ms" } ?: "غير مقاس بعد"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "اكتمال النص: ${metrics.lastTextCompleteMs?.let { "${it}ms" } ?: "غير مقاس بعد"}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "بدء تشغيل الصوت: ${(metrics.lastAudioStartMs ?: metrics.firstResponseLatencyMs)?.let { "${it}ms" } ?: "غير مقاس بعد"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "اكتمال الصوت: ${metrics.lastAudioCompleteMs?.let { "${it}ms" } ?: "غير مقاس بعد"}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.runFullDiagnostics(runVoiceLoopTest = true) },
                                modifier = Modifier.weight(1f).testTag("run_full_audio_diagnostic_btn")
                            ) { Text("اختبار الصوت المباشر الكامل") }
                            OutlinedButton(
                                onClick = { viewModel.runFullDiagnostics(runVoiceLoopTest = false) },
                                modifier = Modifier.weight(1f)
                            ) { Text("إعادة فحص النظام") }
                        }
                    }
                }

                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = EmeraldLive)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("لوحة مراقبة وحدود المحرك الهجين (للمدير)", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "حالة الاتصال الآن: ${hybridHud.connectionState.labelAr} (${hybridHud.activeEngine.labelAr})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldLive
                        )
                        Text(
                            text = "استخدام اليوم: الأساسي ${HybridVoiceManager.formatCallDuration(hybridUsage.geminiLiveSecondsToday)} • الاحتياطي ${HybridVoiceManager.formatCallDuration(hybridUsage.fallbackSecondsToday)} • الجلسات: ${hybridUsage.sessionsCountToday}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "استخدام الشهر: الأساسي ${HybridVoiceManager.formatCallDuration(hybridUsage.geminiLiveSecondsMonth)} • الاحتياطي ${HybridVoiceManager.formatCallDuration(hybridUsage.fallbackSecondsMonth)} • الجلسات: ${hybridUsage.sessionsCountMonth}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "التكلفة التقديرية: اليوم \$${String.format(Locale.US, "%.3f", hybridUsage.totalCostTodayUsd)} • الشهر \$${String.format(Locale.US, "%.3f", hybridUsage.totalCostMonthUsd)} • آخر جلسة \$${String.format(Locale.US, "%.3f", hybridUsage.lastSessionCostUsd)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "استمرارية الجلسات: إعادة اتصال (${hybridUsage.reconnectCountTotal}) • تحويل احتياطي (${hybridUsage.failoverCountTotal}) • عودة للأساسي (${hybridUsage.recoveryToPrimaryCount})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "زمن استجابة الأساسي: ${hybridUsage.geminiLastRttMs?.let { "${it}ms" } ?: "—"} • الاحتياطي: ${hybridUsage.fallbackLastRttMs?.let { "${it}ms" } ?: "—"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Text("حد الجلسات اليومي الاختياري", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0 to "غير محدود", 5 to "5", 15 to "15", 30 to "30").forEach { (cap, label) ->
                                FilterChip(
                                    selected = hybridLimits.maxSessionsPerDay == cap,
                                    onClick = { viewModel.updateHybridLimits { it.copy(maxSessionsPerDay = cap) } },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text("الحد الشهري التقديري للتكلفة (USD)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0f to "مفتوح", 2f to "$2", 5f to "$5", 15f to "$15").forEach { (cap, label) ->
                                FilterChip(
                                    selected = hybridLimits.maxMonthlyCostUsd == cap,
                                    onClick = { viewModel.updateHybridLimits { it.copy(maxMonthlyCostUsd = cap) } },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "فحص تلقائي للعودة إلى Gemini Live أثناء المكالمة",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = hybridLimits.allowBackgroundPrimaryProbe,
                                onCheckedChange = { allow ->
                                    viewModel.updateHybridLimits { it.copy(allowBackgroundPrimaryProbe = allow) }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.resetHybridUsage() },
                            modifier = Modifier.fillMaxWidth().testTag("reset_hybrid_usage_btn")
                        ) {
                            Text("تصفير عدادات الاستهلاك")
                        }
                    }
                }

                items(diagnostics, key = { it.id }) { item ->
                    val (icon, tint) = when (item.status) {
                        DiagnosticStatus.PASS -> Icons.Filled.CheckCircle to EmeraldLive
                        DiagnosticStatus.WARNING -> Icons.Filled.Warning to AmberWarn
                        DiagnosticStatus.FAIL -> Icons.Filled.Error to CoralError
                        DiagnosticStatus.CHECKING -> Icons.Filled.Refresh to MaterialTheme.colorScheme.primary
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, contentDescription = null, tint = tint)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.titleAr, fontWeight = FontWeight.Bold)
                                Text(
                                    text = item.detailAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
