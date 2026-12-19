package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.foundation.layout.heightIn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.adult_mode.OpenRouterAdultEngine
import com.example.ai.OpenRouterEngine
import com.example.data.AuthController
import com.example.device_actions.AccessibilityBridge
import com.example.domain.Dialect
import com.example.domain.NovaAdminConfig
import com.example.domain.ProactiveFrequency
import com.example.domain.ResponseLength
import com.example.domain.ThemeMode
import com.example.domain.ThemePalette
import com.example.notifications.NotificationBridge
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NovaAccountSwitcherSheet
import com.example.ui.components.NovaAvatarBadge
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LocalNovaAccents
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.VelvetCrimson
import kotlin.math.roundToInt

private enum class SettingsPickerSheet {
    DIALECT, APPEARANCE, NOTIFICATIONS_PROACTIVE, PERMISSIONS, PRIVACY_ACCOUNT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: NovaViewModel,
    onNavigateToVoiceStudio: () -> Unit,
    onNavigateToPersonality: () -> Unit,
    onNavigateToMemory: () -> Unit,
    onNavigateToAfterDark: () -> Unit,
    onNavigateToDiagnostics: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToAdminDashboard: () -> Unit = {},
    onNavigateToSupport: () -> Unit = {},
    onSwitchToGoogleSignIn: () -> Unit,
    onSignedOutOrDeleted: () -> Unit,
    onSwitchToGuestMode: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accents = LocalNovaAccents.current
    val novaColors = LocalNovaColors.current
    val credentialManager = remember { CredentialManager.create(context) }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val exportedJson by viewModel.exportedJson.collectAsStateWithLifecycle()
    val entitlement by viewModel.platformController.entitlement.collectAsStateWithLifecycle()
    val platformConfig by viewModel.platformController.platformConfig.collectAsStateWithLifecycle()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var showAccountSwitcherSheet by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf<SettingsPickerSheet?>(null) }

    val micGranted = ContextCompat.checkSelfPermission(
        context, Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
    val accessibilityConnected by AccessibilityBridge.connected.collectAsStateWithLifecycle()
    val notifListenerConnected by NotificationBridge.connected.collectAsStateWithLifecycle()

    val primaryAccent = MaterialTheme.colorScheme.primary
    val cyanAccent = MaterialTheme.colorScheme.tertiary
    val permissionsHealthy = micGranted && accessibilityConnected

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Floating Crystalline Header Bar
            LiquidGlassSurface(
                shape = RoundedCornerShape(26.dp),
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("settings_back")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "الإعدادات والنظام",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "اختصارات سريعة وتحكم بلوري كامل",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    LiquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        accentBorder = primaryAccent.copy(alpha = 0.55f),
                        elevated = true,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Crystalline System Hero Card + Instant 1-Tap System Quick Toggles
                LiquidGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    elevated = true,
                    accentBorder = accents.orbPrimary.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                NovaAvatarBadge(size = 46.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = settings.displayName.ifBlank { "مستخدم NOVA" },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (entitlement.isAdmin) {
                                            "مسؤول • توكن بلا حدود ∞ • جميع العمليات مفعّلة"
                                        } else if (entitlement.hasUnlimitedQuestions) {
                                            "الخطة: ${entitlement.effectivePlan.shortBadgeAr} (غير محدود)"
                                        } else {
                                            "الخطة: ${entitlement.effectivePlan.shortBadgeAr} • ${entitlement.dailyQuestionsUsed}/${entitlement.dailyQuestionsLimit} سؤال اليوم"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            LiquidGlassSurface(
                                shape = RoundedCornerShape(50),
                                accentBorder = if (entitlement.isAdmin) EmeraldLive else primaryAccent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        if (entitlement.isAdmin) onNavigateToAdminDashboard()
                                        else activeSheet = SettingsPickerSheet.PRIVACY_ACCOUNT
                                    }
                            ) {
                                Text(
                                    text = if (entitlement.isAdmin) "مسؤول ✓" else entitlement.effectivePlan.shortBadgeAr,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (entitlement.isAdmin) EmeraldLive else primaryAccent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // 3 Large 1-Tap System Quick Toggles
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val nextThemeMode = when (settings.themeMode) {
                                ThemeMode.SYSTEM -> ThemeMode.LIGHT
                                ThemeMode.LIGHT -> ThemeMode.DARK
                                ThemeMode.DARK -> ThemeMode.SYSTEM
                            }
                            CrystalSystemQuickToggle(
                                icon = when (settings.themeMode) {
                                    ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                                    ThemeMode.LIGHT -> Icons.Filled.LightMode
                                    ThemeMode.DARK -> Icons.Filled.DarkMode
                                },
                                title = "المظهر",
                                stateLabel = when (settings.themeMode) {
                                    ThemeMode.SYSTEM -> "تلقائي"
                                    ThemeMode.LIGHT -> "فاتح"
                                    ThemeMode.DARK -> "داكن"
                                },
                                active = settings.themeMode != ThemeMode.SYSTEM,
                                accent = primaryAccent,
                                onClick = {
                                    viewModel.updateSettings {
                                        it.copy(
                                            themeMode = nextThemeMode,
                                            darkMode = nextThemeMode != ThemeMode.LIGHT
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_quick_theme_toggle")
                            )
                            CrystalSystemQuickToggle(
                                icon = if (settings.autoVoiceReply) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                title = "الرد الصوتي",
                                stateLabel = if (settings.autoVoiceReply) "مفعّل" else "صامت",
                                active = settings.autoVoiceReply,
                                accent = cyanAccent,
                                onClick = { viewModel.updateSettings { it.copy(autoVoiceReply = !it.autoVoiceReply) } },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_quick_voice_toggle")
                            )
                            CrystalSystemQuickToggle(
                                icon = if (settings.autoExecuteDeviceActions) Icons.Filled.TouchApp else Icons.Filled.PhoneAndroid,
                                title = "تحكم الهاتف",
                                stateLabel = if (settings.autoExecuteDeviceActions) "فوري" else "يدوي",
                                active = settings.autoExecuteDeviceActions,
                                accent = EmeraldLive,
                                onClick = {
                                    viewModel.updateSettings {
                                        it.copy(autoExecuteDeviceActions = !it.autoExecuteDeviceActions)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_quick_control_toggle")
                            )
                        }
                    }
                }


                // مفتاح OpenRouter واحد لكل التطبيق، محفوظ حفظًا دائمًا محليًا
                SectionHeaderLabel(title = "مفتاح OpenRouter")
                LiquidGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    var openRouterKeyInput by remember { mutableStateOf("") }
                    var openRouterKeyStatus by remember {
                        mutableStateOf(
                            if (OpenRouterEngine.hasKey(context))
                                "المفتاح محفوظ على جهازك (${OpenRouterEngine.maskedKey(context)}). التطبيق كله يعمل به، ولا تحتاج إدخاله كل مرة."
                            else "الصق مفتاح OpenRouter مرة واحدة هنا، وسيُحفظ على جهازك ويعمل به التطبيق كله."
                        )
                    }
                    var selectedOpenRouterModel by remember { mutableStateOf(OpenRouterEngine.model(context)) }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "مفتاح OpenRouter لكل التطبيق",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "يُحفظ حفظًا دائمًا على جهازك داخل التطبيق، ويبقى بعد إغلاق التطبيق وتحديثه، ويظهر مقنّعًا. لا يتغير ولا يُحذف إلا إذا طلبت ذلك هنا. لا تشاركه مع أي شخص.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = openRouterKeyInput,
                            onValueChange = { openRouterKeyInput = it },
                            label = { Text(if (OpenRouterEngine.hasKey(context)) "مفتاح جديد (اتركه فارغًا للإبقاء على المحفوظ)" else "مفتاح OpenRouter") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth().testTag("settings_openrouter_key")
                        )
                        Text(
                            text = "نموذج الكلام",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OpenRouterAdultEngine.MODELS.forEach { option ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedOpenRouterModel == option.id,
                                    onClick = {
                                        selectedOpenRouterModel = option.id
                                        OpenRouterEngine.saveModel(context, option.id)
                                    }
                                )
                                Text(
                                    text = option.labelAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    if (openRouterKeyInput.isNotBlank()) {
                                        OpenRouterEngine.saveKey(context, openRouterKeyInput)
                                        openRouterKeyInput = ""
                                    }
                                    openRouterKeyStatus = "جارٍ اختبار المفتاح..."
                                    scope.launch {
                                        val error = OpenRouterEngine.testKey(context)
                                        openRouterKeyStatus = error
                                            ?: "المفتاح صالح ✅ ومحفوظ على جهازك (${OpenRouterEngine.maskedKey(context)}). التطبيق كله يعمل به."
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("settings_openrouter_key_save")
                            ) { Text("حفظ واختبار") }
                            TextButton(
                                onClick = {
                                    OpenRouterEngine.clearKey(context)
                                    openRouterKeyInput = ""
                                    openRouterKeyStatus = "تم حذف المفتاح من التطبيق بناءً على طلبك."
                                },
                                modifier = Modifier.testTag("settings_openrouter_key_clear")
                            ) { Text("حذف") }
                        }
                        // الرد الصوتي الأونلاين عبر OpenRouter بنفس المفتاح
                        var selectedVoicePreset by remember {
                            mutableStateOf(OpenRouterAdultEngine.voicePresetIndex(context))
                        }
                        var voiceTestStatus by remember { mutableStateOf<String?>(null) }
                        Text(
                            text = "الصوت الأونلاين (OpenRouter)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "نطق الردود تلقائيًا في الشات العادي والخاص",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = settings.autoVoiceReply,
                                onCheckedChange = { v ->
                                    viewModel.updateSettings { it.copy(autoVoiceReply = v) }
                                    OpenRouterAdultEngine.saveVoiceReplyEnabled(context, v)
                                }
                            )
                        }
                        Text(
                            text = "تركيبة الصوت",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OpenRouterAdultEngine.VOICE_PRESETS.forEachIndexed { index, preset ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedVoicePreset == index,
                                    onClick = {
                                        selectedVoicePreset = index
                                        OpenRouterAdultEngine.saveVoicePreset(context, index)
                                    }
                                )
                                Text(
                                    text = "${preset.nameAr} — ${preset.descAr}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = {
                                voiceTestStatus = "جارٍ تجربة الصوت..."
                                scope.launch {
                                    val error = OpenRouterAdultEngine.speak(
                                        context,
                                        "أهلًا بيك، أنا نوفا. ده صوتي الأونلاين، وهنطق ردودي كده على طول."
                                    )
                                    voiceTestStatus = error?.let { "الصوت: $it" }
                                        ?: "الصوت يعمل ✅"
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("settings_voice_test")
                        ) { Text("تجربة الصوت") }
                        if (voiceTestStatus != null) {
                            Text(
                                text = voiceTestStatus.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "الشات العادي والمهام النصية والبحث والتفريغ ووضع أقصى درجة والصوت الأونلاين كلها بهذا المفتاح. المكالمة الصوتية الحية وتوليد الصور ما زالا على Firebase كما هما ويحتاجان إعداداته الحقيقية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = openRouterKeyStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Section 1: Big Crystal Shortcuts for Core System & Voice
                SectionHeaderLabel(title = "اختصارات النظام والذكاء")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CrystalBentoCard(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        title = "الصوت واللهجة",
                        subtitle = "${settings.voice.displayNameAr} • ${settings.dialect.labelAr}",
                        badge = if (settings.autoVoiceReply) "صوت تلقائي" else "نصي",
                        accent = primaryAccent,
                        onClick = onNavigateToVoiceStudio,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_voice_studio_btn")
                    )
                    CrystalBentoCard(
                        icon = Icons.Filled.Face,
                        title = "شخصية NOVA",
                        subtitle = "${settings.personality.labelAr} — ${settings.personality.subtitleAr}",
                        badge = settings.responseLength.labelAr,
                        accent = accents.orbSecondary,
                        onClick = onNavigateToPersonality,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_personality_btn")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CrystalBentoCard(
                        icon = Icons.Filled.Security,
                        title = "صلاحيات النظام",
                        subtitle = "تحكم: ${if (accessibilityConnected) "متصل ✓" else "غير مفعّل"} • مايك: ${if (micGranted) "✓" else "✗"}",
                        badge = if (permissionsHealthy) "مكتمل" else "ضبط",
                        accent = if (permissionsHealthy) EmeraldLive else primaryAccent,
                        onClick = { activeSheet = SettingsPickerSheet.PERMISSIONS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_permissions_btn")
                    )
                    CrystalBentoCard(
                        icon = Icons.Filled.Build,
                        title = "تشخيص النظام",
                        subtitle = "فحص المحرك الهجين، Gemini Live والاستهلاك",
                        badge = "مباشر",
                        accent = cyanAccent,
                        onClick = onNavigateToDiagnostics,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_diagnostics_btn")
                    )
                }

                // Section 2: Appearance, Memory, Proactive, Language
                SectionHeaderLabel(title = "التخصيص والذاكرة")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CrystalBentoCard(
                        icon = Icons.Filled.Palette,
                        title = "المظهر والألوان",
                        subtitle = "${settings.themeMode.labelAr} • ${settings.themePalette.labelAr}",
                        badge = "${(settings.orbIntensity * 100).roundToInt()}%",
                        accent = primaryAccent,
                        onClick = { activeSheet = SettingsPickerSheet.APPEARANCE },
                        modifier = Modifier.weight(1f)
                    )
                    CrystalBentoCard(
                        icon = Icons.Filled.Psychology,
                        title = "الذاكرة والتذكيرات",
                        subtitle = if (settings.memoryEnabled) "الذاكرة نشطة وتحفظ تفضيلاتك" else "الذاكرة متوقفة حالياً",
                        badge = if (settings.memoryEnabled) "نشطة" else "متوقفة",
                        accent = cyanAccent,
                        onClick = onNavigateToMemory,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CrystalBentoCard(
                        icon = Icons.Filled.Notifications,
                        title = "الإشعارات والمبادرة",
                        subtitle = if (settings.proactiveEnabled && !settings.doNotDisturb) {
                            "نشطة (${settings.proactiveFrequency.labelAr})"
                        } else {
                            "متوقفة أو عدم الإزعاج"
                        },
                        badge = if (settings.doNotDisturb) "هادئ" else "يدوي",
                        accent = accents.orbSecondary,
                        onClick = { activeSheet = SettingsPickerSheet.NOTIFICATIONS_PROACTIVE },
                        modifier = Modifier.weight(1f)
                    )
                    CrystalBentoCard(
                        icon = Icons.Filled.Language,
                        title = "اللغة واللهجة",
                        subtitle = "${settings.dialect.labelAr} • ${settings.responseLength.labelAr}",
                        badge = if (settings.dialect == Dialect.ENGLISH) "EN" else "عربي",
                        accent = primaryAccent,
                        onClick = { activeSheet = SettingsPickerSheet.DIALECT },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Section 3: Account, Admin, Support, Private Night Mode, Privacy & About
                SectionHeaderLabel(title = "الحساب والإدارة والدعم")

                if (entitlement.isAdmin) {
                    SettingsTileRow(
                        icon = Icons.Filled.AdminPanelSettings,
                        title = "لوحة إدارة المنصة والمسؤول",
                        subtitle = "إدارة جميع الحسابات، الاشتراكات، التوكن الإضافي، المحتوى، وإيميل الدعم",
                        tint = primaryAccent,
                        onClick = onNavigateToAdminDashboard,
                        modifier = Modifier.testTag("settings_admin_dashboard_btn")
                    )
                }

                SettingsTileRow(
                    icon = Icons.Filled.SupportAgent,
                    title = "الدعم الفني والملاحظات",
                    subtitle = "أرسل تذكرة أو ملاحظة مباشرة إلى ${platformConfig.supportEmail}",
                    tint = cyanAccent,
                    onClick = onNavigateToSupport,
                    modifier = Modifier.testTag("settings_support_btn")
                )

                SettingsTileRow(
                    icon = Icons.Filled.SwapHoriz,
                    title = "تبديل المستخدم وإضافة الحسابات",
                    subtitle = "إدارة الحسابات المحفوظة، إضافة حساب Google، والمزامنة السحابية",
                    tint = EmeraldLive,
                    onClick = { showAccountSwitcherSheet = true },
                    modifier = Modifier.testTag("settings_account_switcher_btn")
                )

                SettingsTileRow(
                    icon = Icons.Filled.Lock,
                    title = "الخصوصية والحساب",
                    subtitle = "متصل عبر Google • ${viewModel.userEmail ?: ""}",
                    tint = primaryAccent,
                    onClick = { activeSheet = SettingsPickerSheet.PRIVACY_ACCOUNT },
                    modifier = Modifier.testTag("settings_google_login_btn")
                )

                SettingsTileRow(
                    icon = Icons.Filled.PrivacyTip,
                    title = "سياسة الخصوصية وشروط الاستخدام",
                    subtitle = "معلومات الفئة (+18)، التخزين المحلي والسحابي، وحماية البيانات",
                    tint = novaColors.info,
                    onClick = { showPrivacyPolicyDialog = true },
                    modifier = Modifier.testTag("settings_privacy_policy_btn")
                )

                SettingsTileRow(
                    icon = Icons.Filled.NightlightRound,
                    title = "الوضع الليلي الخاص (+18)",
                    subtitle = if (settings.afterDarkEnabled) settings.afterDarkLevel.labelAr else "مخفي ومعطّل • وصول محمي",
                    tint = VelvetCrimson,
                    onClick = onNavigateToAfterDark,
                    modifier = Modifier.testTag("settings_after_dark_btn")
                )

                SettingsTileRow(
                    icon = Icons.Filled.Info,
                    title = "حول NOVA",
                    subtitle = "الإصدار 1.0.0 • ${NovaAdminConfig.CREATOR_SIGNATURE}",
                    tint = cyanAccent,
                    onClick = onNavigateToAbout,
                    modifier = Modifier.testTag("settings_about_btn")
                )

                Text(
                    text = NovaAdminConfig.CREATOR_SIGNATURE,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )

                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    if (activeSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (activeSheet) {
                    SettingsPickerSheet.DIALECT -> {
                        Text("اختيار اللغة واللهجة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Dialect.entries.forEach { d ->
                            SheetOptionRow(
                                title = d.labelAr,
                                subtitle = d.sampleGreetingAr,
                                selected = settings.dialect == d,
                                onClick = {
                                    viewModel.updateSettings { it.copy(dialect = d) }
                                    activeSheet = null
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("طول الردود", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ResponseLength.entries.forEach { len ->
                            SheetOptionRow(
                                title = len.labelAr,
                                subtitle = null,
                                selected = settings.responseLength == len,
                                onClick = { viewModel.updateSettings { it.copy(responseLength = len) } }
                            )
                        }
                    }

                    SettingsPickerSheet.APPEARANCE -> {
                        Text("وضع المظهر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ThemeMode.entries.forEach { mode ->
                            SheetOptionRow(
                                title = mode.labelAr,
                                subtitle = when (mode) {
                                    ThemeMode.SYSTEM -> "يتبع إعدادات النظام تلقائياً (فاتح أو داكن)"
                                    ThemeMode.LIGHT -> "خلفية ناصعة هادئة مريحة للقراءة النهارية"
                                    ThemeMode.DARK -> "خلفية داكنة بنفسجية عميقة مريحة للعين وتوفر البطارية"
                                },
                                selected = settings.themeMode == mode,
                                onClick = {
                                    viewModel.updateSettings {
                                        it.copy(
                                            themeMode = mode,
                                            darkMode = mode != ThemeMode.LIGHT
                                        )
                                    }
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("لوحة الألوان", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ThemePalette.entries.forEach { pal ->
                            SheetOptionRow(
                                title = pal.labelAr,
                                subtitle = null,
                                selected = settings.themePalette == pal,
                                onClick = { viewModel.updateSettings { it.copy(themePalette = pal) } }
                            )
                        }
                        Text("توهج الكرة الصوتية: ${(settings.orbIntensity * 100).roundToInt()}%")
                        Slider(
                            value = settings.orbIntensity,
                            onValueChange = { v -> viewModel.updateSettings { it.copy(orbIntensity = v) } },
                            valueRange = 0.4f..1.4f
                        )
                    }

                    SettingsPickerSheet.NOTIFICATIONS_PROACTIVE -> {
                        Text("الإشعارات والمبادرة الذكية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SettingsSwitchItem(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            title = "الرد الصوتي التلقائي",
                            subtitle = "تنطق NOVA كل رد مباشرة بصوتها فور ظهوره",
                            checked = settings.autoVoiceReply,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoVoiceReply = v) } }
                        )
                        SettingsSwitchItem(
                            icon = Icons.Filled.AutoAwesome,
                            title = "تفعيل المبادرة بالمحادثة",
                            subtitle = null,
                            checked = settings.proactiveEnabled,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(proactiveEnabled = v) } }
                        )
                        SettingsSwitchItem(
                            icon = Icons.Filled.NightlightRound,
                            title = "وضع عدم الإزعاج",
                            subtitle = null,
                            checked = settings.doNotDisturb,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(doNotDisturb = v) } }
                        )
                        Text("وتيرة المبادرة", style = MaterialTheme.typography.labelLarge)
                        ProactiveFrequency.entries.forEach { freq ->
                            SheetOptionRow(
                                title = freq.labelAr,
                                subtitle = "كل ${freq.intervalMinutes} دقيقة تقريباً",
                                selected = settings.proactiveFrequency == freq,
                                onClick = { viewModel.updateSettings { it.copy(proactiveFrequency = freq) } }
                            )
                        }
                        OutlinedTextField(
                            value = settings.preferredTopics,
                            onValueChange = { t -> viewModel.updateSettings { it.copy(preferredTopics = t) } },
                            label = { Text("المواضيع المفضلة") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    SettingsPickerSheet.PERMISSIONS -> {
                        Text("الصلاحيات والتحكم الكامل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "النظام يعمل فقط أثناء فتح التطبيق وتبقى الشاشة نشطة تلقائياً أثناء الصوت المباشر أو مشاركة الشاشة فقط حفاظاً على البطارية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SettingsSwitchItem(
                            icon = Icons.Filled.Security,
                            title = "التحكم السلس بالهاتف (إذن لمرة واحدة)",
                            subtitle = "تنفّذ NOVA أوامر الهاتف والتطبيقات مباشرة دون تأكيد متكرر",
                            checked = settings.autoExecuteDeviceActions,
                            onCheckedChange = { allow ->
                                viewModel.updateSettings { it.copy(autoExecuteDeviceActions = allow) }
                            }
                        )
                        SettingsTileRow(
                            icon = Icons.Filled.Security,
                            title = "خدمة التحكم بالهاتف (Accessibility)",
                            subtitle = if (accessibilityConnected) "مفعّلة ومتصلة ✓" else "مطلوبة للضغط والتمرير والرجوع وقراءة الشاشة",
                            tint = if (accessibilityConnected) EmeraldLive else primaryAccent,
                            onClick = { viewModel.openSystemAccessibilitySettings() }
                        )
                        SettingsTileRow(
                            icon = Icons.Filled.Notifications,
                            title = "أذونات قراءة الإشعارات",
                            subtitle = if (notifListenerConnected) "مفعّلة ✓" else "اختياري لتلخيص الإشعارات بموافقتك",
                            tint = if (notifListenerConnected) EmeraldLive else cyanAccent,
                            onClick = { viewModel.openSystemNotificationListenerSettings() }
                        )
                    }

                    SettingsPickerSheet.PRIVACY_ACCOUNT -> {
                        Text("الخصوصية والحساب", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SettingsTileRow(
                            icon = Icons.Filled.AccountCircle,
                            title = settings.displayName,
                            subtitle = if (viewModel.isCloudAuthenticated) {
                                "متصل عبر Google • ${viewModel.userEmail ?: ""}"
                            } else {
                                "وضع الضيف المحلي — اضغط للربط بحساب Google"
                            },
                            tint = if (viewModel.isCloudAuthenticated) EmeraldLive else primaryAccent,
                            onClick = {
                                if (!viewModel.isCloudAuthenticated) {
                                    activeSheet = null
                                    onSwitchToGoogleSignIn()
                                } else {
                                    activeSheet = null
                                    showAccountSwitcherSheet = true
                                }
                            }
                        )
                        SettingsTileRow(
                            icon = Icons.Filled.SwapHoriz,
                            title = "تبديل الحساب / إضافة حساب Google",
                            subtitle = "حفظ بيانات الحساب في السحابة والتبديل بين الحسابات",
                            tint = primaryAccent,
                            onClick = {
                                activeSheet = null
                                showAccountSwitcherSheet = true
                            },
                            modifier = Modifier.testTag("settings_sheet_switch_account_btn")
                        )
                        if (viewModel.isCloudAuthenticated) {
                            SettingsTileRow(
                                icon = Icons.AutoMirrored.Filled.Logout,
                                title = "تسجيل الخروج",
                                subtitle = "تبديل الحساب أو العودة لشاشة الدخول",
                                tint = primaryAccent,
                                onClick = {
                                    activeSheet = null
                                    AuthController.signOut(credentialManager, scope) {
                                        onSignedOutOrDeleted()
                                    }
                                },
                                modifier = Modifier.testTag("settings_signout_btn")
                            )
                        }
                        SettingsTileRow(
                            icon = Icons.Filled.Download,
                            title = "تصدير جميع بياناتي",
                            subtitle = "عرض نسخة احتياطية نصية من بياناتك",
                            tint = cyanAccent,
                            onClick = {
                                activeSheet = null
                                viewModel.exportAllUserData()
                            }
                        )
                        SettingsTileRow(
                            icon = Icons.Filled.DeleteForever,
                            title = "حذف الحساب وكل البيانات",
                            subtitle = "مسح دائم من الجهاز والسحابة",
                            tint = CoralError,
                            onClick = {
                                activeSheet = null
                                showDeleteConfirm = true
                            }
                        )
                    }
                    null -> Unit
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (exportedJson != null) {
        AlertDialog(
            onDismissRequest = { viewModel.clearExportedJson() },
            title = { Text("تصدير بياناتك") },
            text = { Text(exportedJson!!.take(2500), style = MaterialTheme.typography.bodySmall) },
            confirmButton = { Button(onClick = { viewModel.clearExportedJson() }) { Text("إغلاق") } }
        )
    }

    if (showPrivacyPolicyDialog) {
        NovaPrivacyPolicyDialog(onDismiss = { showPrivacyPolicyDialog = false })
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("حذف الحساب وكل البيانات؟") },
            text = { Text("سيتم حذف المحادثات والذاكرة والتذكيرات والإعدادات من الجهاز والسحابة نهائياً.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAllUserData {
                            AuthController.signOut(credentialManager, scope) {
                                onSignedOutOrDeleted()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("تأكيد الحذف النهائي") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("إلغاء") } }
        )
    }

    if (showAccountSwitcherSheet) {
        NovaAccountSwitcherSheet(
            viewModel = viewModel,
            onDismiss = { showAccountSwitcherSheet = false },
            onSwitchToGuestMode = onSwitchToGuestMode,
            onSignedOut = onSignedOutOrDeleted
        )
    }
}

@Composable
private fun SectionHeaderLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun CrystalSystemQuickToggle(
    icon: ImageVector,
    title: String,
    stateLabel: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    LiquidGlassSurface(
        shape = shape,
        elevated = active,
        accentBorder = if (active) accent.copy(alpha = 0.8f) else null,
        modifier = modifier
            .height(86.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) accent.copy(alpha = 0.20f)
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    )
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stateLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CrystalBentoCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(26.dp)
    LiquidGlassSurface(
        shape = shape,
        elevated = true,
        accentBorder = accent.copy(alpha = 0.52f),
        modifier = modifier
            .height(134.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
                    shadowElevation = 0.dp,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(0.9.dp, accent.copy(alpha = 0.35f)),
                    shadowElevation = 0.dp
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SettingsTileRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    LiquidGlassSurface(
        shape = shape,
        elevated = true,
        accentBorder = tint.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = tint.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, tint.copy(alpha = 0.40f)),
                shadowElevation = 0.dp,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSwitchItem(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SheetOptionRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val novaColors = LocalNovaColors.current
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = if (selected) novaColors.activeSurface else novaColors.surface,
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = if (selected) novaColors.purplePrimary else novaColors.borderPrimary
        ),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = novaColors.textPrimary
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.textSecondary
                    )
                }
            }
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = "مختار", tint = novaColors.purplePrimary)
            }
        }
    }
}
