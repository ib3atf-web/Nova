package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.ChatArtifact
import com.example.domain.Dialect
import com.example.domain.NovaVoice
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.NovaCompanionPortrait
import com.example.ui.components.NovaGradientButton
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.LocalNovaAccents
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceStudioScreen(
    viewModel: NovaViewModel,
    onBack: () -> Unit
) {
    val accents = LocalNovaAccents.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val testingVoiceId by viewModel.testingVoiceId.collectAsStateWithLifecycle()
    val voiceMetrics by viewModel.voiceMetrics.collectAsStateWithLifecycle()
    var ttsScriptText by remember { mutableStateOf("") }
    var isExportingTts by remember { mutableStateOf(false) }
    var exportedTtsArtifact by remember { mutableStateOf<ChatArtifact?>(null) }
    var ttsError by remember { mutableStateOf<String?>(null) }

    val isTestingCurrent = testingVoiceId == settings.voice.voiceId

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            TopAppBar(
                title = { Text("إعدادات الصوت", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("voice_studio_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 16.dp)
                    )
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Reference Panel 4: Current Voice Card ("الصوت الحالي")
                GlassCard(
                    accentBorder = accents.orbPrimary.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NovaCompanionPortrait(
                            personality = settings.personality,
                            voice = settings.voice,
                            size = 66.dp,
                            circular = false,
                            selected = true
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الصوت الحالي",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = settings.voice.displayNameAr,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val pairTested = "${settings.voice.voiceId}:${settings.dialect.apiKey}" in voiceMetrics.testedVoiceDialectPairs
                            Text(
                                text = "اللهجة: ${settings.dialect.labelAr} • " +
                                    if (pairTested) "تم اختبار العينة" else "جرّب العينة للتحقق من النطق",
                                style = MaterialTheme.typography.labelSmall,
                                color = LavenderGlow
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(accents.buttonGradientStart, accents.buttonGradientEnd)
                                    )
                                )
                                .clickable(enabled = testingVoiceId == null) {
                                    viewModel.testVoiceSample(settings.voice)
                                }
                                .testTag("test_current_voice_fab")
                        ) {
                            if (isTestingCurrent) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "تشغيل عينة الصوت الحالي",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = settings.voice.personalityAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Choose Another Voice (Circular Portrait Avatars matching Panel 4)
                Text(
                    text = "اختر صوتاً آخر",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NovaVoice.entries.forEach { voice ->
                        val selected = settings.voice == voice
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(84.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { viewModel.updateSettings { it.copy(voice = voice) } }
                                .padding(vertical = 4.dp)
                                .testTag("select_voice_${voice.voiceId}")
                        ) {
                            NovaCompanionPortrait(
                                personality = settings.personality,
                                voice = voice,
                                size = 74.dp,
                                circular = true,
                                selected = selected
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = voice.displayNameAr.substringBefore(" "),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) LavenderGlow else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = voice.toneTagAr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Dialect Quick Chips
                Text(
                    text = "لهجة التحدث",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Dialect.entries.forEach { d ->
                        FilterChip(
                            selected = settings.dialect == d,
                            onClick = { viewModel.updateSettings { it.copy(dialect = d) } },
                            label = { Text(d.labelAr) }
                        )
                    }
                }

                // Full-width Gradient CTA: تجربه الصوت
                NovaGradientButton(
                    text = if (testingVoiceId != null) "جاري تشغيل العينة..." else "تجربة الصوت",
                    enabled = testingVoiceId == null,
                    onClick = { viewModel.testVoiceSample(settings.voice) },
                    leadingContent = {
                        Icon(
                            imageVector = if (testingVoiceId != null) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    },
                    modifier = Modifier.testTag("test_voice_${settings.voice.voiceId}")
                )

                // Volume & Speed Sliders (matching Panel 4)
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("مستوى الصوت", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        }
                        Text(
                            text = "${(settings.volumeLevel * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = LavenderGlow
                        )
                    }
                    Slider(
                        value = settings.volumeLevel,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(volumeLevel = v) } },
                        valueRange = 0.2f..1.0f
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("سرعة الكلام", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        }
                        Text(
                            text = "${(settings.speechRate * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = LavenderGlow
                        )
                    }
                    Slider(
                        value = settings.speechRate,
                        onValueChange = { r -> viewModel.updateSettings { it.copy(speechRate = r) } },
                        valueRange = 0.7f..1.4f
                    )
                }

                // Voice Interruption Toggle (matching Panel 4 bottom card + echo protection)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = accents.glassSurface,
                    border = BorderStroke(1.dp, accents.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "المقاطعة الصوتية",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "يمكنك مقاطعة NOVA في أي وقت (موصى به مع السماعات فقط لعزل الصدى)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = settings.continuousConversation,
                            onCheckedChange = { allow -> viewModel.setVoiceInterruptionAllowed(allow) }
                        )
                    }
                }

                // TTS to WAV Export Studio Card
                GlassCard(
                    accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "تحويل النص إلى مقطع صوتي (TTS -> WAV)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "اكتب أي نص لتوليد ملف صوتي حقيقي بصوت (${settings.voice.displayNameAr}) وحفظه أو مشاركته.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ttsScriptText,
                        onValueChange = { ttsScriptText = it },
                        placeholder = { Text("اكتب النص هنا...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_studio_tts_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    NovaGradientButton(
                        text = if (isExportingTts) "جارٍ توليد الملف الصوتي..." else "توليد ملف صوتي WAV",
                        enabled = !isExportingTts && ttsScriptText.isNotBlank(),
                        onClick = {
                            ttsError = null
                            isExportingTts = true
                            scope.launch {
                                val res = viewModel.synthesizeAndExportVoiceAudio(ttsScriptText)
                                isExportingTts = false
                                if (res.isSuccess) exportedTtsArtifact = res.getOrThrow()
                                else ttsError = res.exceptionOrNull()?.localizedMessage ?: "تعذّر توليد الصوت."
                            }
                        },
                        modifier = Modifier.testTag("voice_studio_export_wav_button")
                    )
                    if (ttsError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(ttsError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    exportedTtsArtifact?.let { art ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("${art.fileName} (${art.previewNote})", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { viewModel.saveArtifactToDevice(art) }) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("حفظ بالجهاز")
                            }
                            OutlinedButton(onClick = { viewModel.shareArtifact(art) }) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("مشاركة WAV")
                            }
                        }
                    }
                }

                // Live status metric footer
                Text(
                    text = "${voiceMetrics.activeEngineLabel} • ${voiceMetrics.lastTestSummary}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
