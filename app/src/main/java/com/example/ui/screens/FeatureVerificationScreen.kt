package com.example.ui.screens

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.FeatureVerificationEntry
import com.example.domain.VerificationStatus
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NovaGradientButton
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldLive
import kotlinx.coroutines.launch

@Composable
fun FeatureVerificationScreen(
    viewModel: NovaViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<FeatureVerificationEntry>>(emptyList()) }
    var isRunning by remember { mutableStateOf(false) }

    fun triggerVerification() {
        if (isRunning) return
        isRunning = true
        scope.launch {
            entries = viewModel.runPlatformFeatureVerification()
            isRunning = false
        }
    }

    LaunchedEffect(Unit) {
        triggerVerification()
    }

    val passCount = entries.count { it.status == VerificationStatus.PASS }
    val setupCount = entries.count { it.status == VerificationStatus.NEEDS_EXTERNAL_SETUP }
    val failCount = entries.count { it.status == VerificationStatus.FAIL }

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
                        modifier = Modifier.testTag("verification_lab_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("مختبر التحقق والاختبار الفعلي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("فحص حقيقي لوحدات NOVA دون نتائج وهمية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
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
                GlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ملخص جاهزية المنصة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (entries.isNotEmpty()) {
                        Text(
                            text = "ناجح: $passCount  •  إعداد خارجي/إذن: $setupCount  •  فشل: $failCount",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    NovaGradientButton(
                        text = if (isRunning) "جارٍ تشغيل الاختبارات الحقيقية..." else "إعادة الفحص الشامل للمنصة",
                        enabled = !isRunning,
                        onClick = { triggerVerification() },
                        leadingContent = {
                            if (isRunning) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        },
                        modifier = Modifier.testTag("verification_lab_run_button")
                    )
                }

                entries.forEach { item ->
                    val (icon, tint) = when (item.status) {
                        VerificationStatus.PASS -> Icons.Filled.CheckCircle to EmeraldLive
                        VerificationStatus.NEEDS_EXTERNAL_SETUP -> Icons.Filled.Warning to AmberWarn
                        VerificationStatus.FAIL -> Icons.Filled.Error to CoralError
                    }
                    GlassCard(accentBorder = tint.copy(alpha = 0.4f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, contentDescription = item.status.labelAr, tint = tint)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.titleAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(item.categoryAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = tint.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = item.status.labelAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tint,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(item.detailAr, style = MaterialTheme.typography.bodySmall)
                        if (item.actionHint == "ACCESSIBILITY") {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { viewModel.openSystemAccessibilitySettings() },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("فتح إعدادات إمكانية الوصول")
                            }
                        }
                    }
                }
            }
        }
    }
}
