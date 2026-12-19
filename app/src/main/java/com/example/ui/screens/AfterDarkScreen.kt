package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.example.adult_mode.AfterDarkManager
import com.example.adult_mode.OpenRouterAdultEngine
import kotlinx.coroutines.launch
import com.example.domain.AfterDarkDialect
import com.example.domain.AfterDarkLevel
import com.example.domain.AfterDarkPersona
import com.example.domain.AfterDarkVocalStyle
import com.example.ui.NovaViewModel
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalNovaAccents
import com.example.ui.theme.VelvetCrimson
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AfterDarkScreen(
    viewModel: NovaViewModel,
    onStartPrivateVoiceCall: () -> Unit = {},
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val accents = LocalNovaAccents.current
    // إضافة: قفل خصوصية اختياري برقم سري يضبطه المستخدم من بطاقة OpenRouter
    val pinContext = LocalContext.current
    var pinUnlocked by remember { mutableStateOf(!OpenRouterAdultEngine.hasPin(pinContext)) }
    if (!pinUnlocked) {
        var pinEntry by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }
        CosmicBackground(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Text("NOVA PRIVATE (+18) — مقفل", fontWeight = FontWeight.Bold)
                }
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("أدخل الرقم السري لفتح الوضع الخاص", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pinEntry,
                        onValueChange = { input ->
                            if (input.length <= 8 && input.all { it.isDigit() }) {
                                pinEntry = input
                                pinError = null
                            }
                        },
                        label = { Text("الرقم السري") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(pinError!!, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (OpenRouterAdultEngine.checkPin(pinContext, pinEntry)) {
                                pinUnlocked = true
                            } else {
                                pinError = "الرقم السري غير صحيح."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VelvetCrimson),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) { Text("فتح") }
                }
            }
        }
        return
    }
    var birthYearInput by remember { mutableStateOf("") }
    var consentChecked by remember { mutableStateOf(settings.afterDarkEnabled) }
    var verificationError by remember { mutableStateOf<String?>(null) }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.NightlightRound,
                            contentDescription = null,
                            tint = VelvetCrimson,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("NOVA PRIVATE (+18)", fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("after_dark_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassCard(accentBorder = VelvetCrimson.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = VelvetCrimson)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("وضع الشخصيات الحوارية الجريئة (+18)", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• وحدة مستقلة ومعزولة عن وضع NOVA الأساسي.\n" +
                            "• لكل شخصية أسلوبها الخاص، جرأتها، وسياقها المستقل دون حفظ تلقائي في الذاكرة طويلة الأمد.\n" +
                            "• حوار بالغ جريء ومشاكس دون وصف جنسي إباحي صريح أو أي محتوى غير رضائي.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!settings.ageVerified) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("التحقق من العمر (18+)", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = birthYearInput,
                            onValueChange = { input ->
                                if (input.length <= 4 && input.all { it.isDigit() }) {
                                    birthYearInput = input
                                    verificationError = null
                                }
                            },
                            label = { Text("سنة الميلاد (مثال: 1998)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("after_dark_birth_year_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "أؤكد أن عمري 18 عاماً فأكثر وأوافق على تفعيل هذا الوضع باختياري",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = consentChecked,
                                onCheckedChange = { consentChecked = it },
                                modifier = Modifier.testTag("after_dark_consent_switch")
                            )
                        }
                        if (verificationError != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(verificationError!!, color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val year = birthYearInput.toIntOrNull()
                                val currentYear = Calendar.getInstance().get(Calendar.YEAR)
                                when {
                                    year == null -> verificationError = "يرجى إدخال سنة ميلاد صحيحة."
                                    !AfterDarkManager.verifyAgeByBirthYear(year, currentYear) ->
                                        verificationError = "هذا الوضع مخصص لمن هم بعمر 18 سنة فما فوق فقط."
                                    !consentChecked ->
                                        verificationError = "يرجى تأكيد الموافقة الصريحة أولاً."
                                    else -> {
                                        viewModel.updateSettings {
                                            it.copy(
                                                ageVerified = true,
                                                afterDarkEnabled = true,
                                                afterDarkLevel = AfterDarkLevel.ROMANTIC
                                            )
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VelvetCrimson),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("after_dark_verify_button")
                        ) {
                            Text("تحقق وتفعيل NOVA PRIVATE")
                        }
                    }
                } else {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = VelvetCrimson)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("تفعيل NOVA PRIVATE", fontWeight = FontWeight.Bold)
                                    Text(
                                        "متحقق (+18) • التفعيل فوري ويمكن إخفاؤه بضغطة",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.afterDarkEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.updateSettings {
                                        it.copy(
                                            afterDarkEnabled = enabled,
                                            afterDarkLevel = if (enabled && it.afterDarkLevel == AfterDarkLevel.OFF) {
                                                AfterDarkLevel.ROMANTIC
                                            } else if (!enabled) {
                                                AfterDarkLevel.OFF
                                            } else {
                                                it.afterDarkLevel
                                            }
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("after_dark_enabled_switch")
                            )
                        }
                    }

                    // 1. Choose 1 of 8 Female Personas
                    GlassCard(
                        accentBorder = VelvetCrimson.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = VelvetCrimson, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("الشخصيات النسائية داخل NOVA PRIVATE", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "اختاري الشخصية؛ كل شخصية لها أسلوب كلام وطريقة مغازلة وسياق مستقل.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        AfterDarkPersona.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { persona ->
                                    val selected = settings.afterDarkPersona == persona
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) VelvetCrimson.copy(alpha = 0.18f) else accents.glassSurface,
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) VelvetCrimson else accents.glassBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 104.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                if (settings.afterDarkPersona != persona) {
                                                    viewModel.startNewConversation()
                                                }
                                                viewModel.updateSettings {
                                                    it.copy(
                                                        afterDarkEnabled = true,
                                                        afterDarkLevel = if (it.afterDarkLevel == AfterDarkLevel.OFF) AfterDarkLevel.ROMANTIC else it.afterDarkLevel,
                                                        afterDarkPersona = persona,
                                                        afterDarkVocalStyle = persona.defaultVocalStyle
                                                    )
                                                }
                                            }
                                            .testTag("after_dark_persona_${persona.apiKey.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = persona.labelAr,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = "مختارة",
                                                        tint = VelvetCrimson,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = persona.styleBadgeAr,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VelvetCrimson
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = persona.taglineAr,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        // Live style preview bubble for active persona
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VelvetCrimson.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, VelvetCrimson.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "نبرة ${settings.afterDarkPersona.labelAr}:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VelvetCrimson,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "«${settings.afterDarkPersona.sampleLineAr}»",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // 2. Three Boldness Levels
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("مستوى الجرأة والإيحاءات", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        listOf(
                            AfterDarkLevel.ROMANTIC,
                            AfterDarkLevel.BOLD,
                            AfterDarkLevel.MATURE,
                            AfterDarkLevel.MAXIMUM
                        ).forEach { level ->
                            val selected = settings.afterDarkLevel == level && settings.afterDarkEnabled
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        viewModel.updateSettings {
                                            it.copy(afterDarkEnabled = true, afterDarkLevel = level)
                                        }
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = {
                                        viewModel.updateSettings {
                                            it.copy(afterDarkEnabled = true, afterDarkLevel = level)
                                        }
                                    },
                                    modifier = Modifier.testTag("after_dark_level_${level.apiKey.lowercase()}")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(level.labelAr, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        level.descriptionAr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // 3. Colloquial Dialect Selector (Egyptian / Lebanese / Gulf / Saudi)
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = VelvetCrimson, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("لهجة الحوار والتعبير العامي", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "تحافظ الشخصية على هذه اللهجة العامية طوال المحادثة ولا تنتقل للفصحى إلا بطلبك.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AfterDarkDialect.entries.forEach { d ->
                                val isSelected = settings.afterDarkDialect == d
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        viewModel.updateSettings { it.copy(afterDarkDialect = d) }
                                    },
                                    label = { Text(d.labelAr) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VelvetCrimson.copy(alpha = 0.25f),
                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("after_dark_dialect_${d.apiKey.lowercase()}")
                                )
                            }
                        }
                    }

                    // 4. Vocal Performance Style + Persona-Matched Voice + Privacy Toggle
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("نمط الأداء الصوتي في المكالمة الخاصة", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "اختاري نبرة الإلقاء (تتغير سرعة الكلام، الهمس اللطيف، الضحكات، والوقفات الطبيعية حسب النمط).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AfterDarkVocalStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = settings.afterDarkVocalStyle == style,
                                    onClick = {
                                        viewModel.updateSettings { it.copy(afterDarkVocalStyle = style) }
                                    },
                                    label = { Text(style.labelAr) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VelvetCrimson.copy(alpha = 0.25f),
                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("after_dark_vocal_${style.apiKey.lowercase()}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("تطابق الصوت تلقائياً مع الشخصية", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "صوت الشخصية الحالي: ${AfterDarkManager.effectivePrivateVoice(settings).displayNameAr} (دون المساس بصوت NOVA الأساسي)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.afterDarkUsePersonaVoice,
                                onCheckedChange = { enabled ->
                                    viewModel.updateSettings { it.copy(afterDarkUsePersonaVoice = enabled) }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("حذف المكالمة تلقائياً عند الإنهاء", fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (settings.afterDarkEphemeralCall) {
                                        "جلسة مؤقتة — لا تُحفظ نصوص أو تسجيلات صوتية على الجهاز"
                                    } else {
                                        "حفظ اختياري محلي لنص المحادثة فقط بدون تسجيلات صوتية"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.afterDarkEphemeralCall,
                                onCheckedChange = { ephemeral ->
                                    viewModel.updateSettings { it.copy(afterDarkEphemeralCall = ephemeral) }
                                },
                                modifier = Modifier.testTag("after_dark_ephemeral_switch")
                            )
                        }
                    }

                    // إضافة: إعداد محرك أقصى درجة عبر OpenRouter (مفتاح داخل التطبيق فقط)
                    OpenRouterAdultSettingsCard()

                    // 5. Proactive teasing & greeting inside After Dark
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("مبادرة بالمغازلة والحديث", fontWeight = FontWeight.Bold)
                                Text(
                                    "تبدأ الشخصية الحوار والمشاكسة تلقائياً حسب شخصيتها ومستوى الجرأة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.afterDarkProactive,
                                onCheckedChange = { enabled ->
                                    viewModel.updateSettings { it.copy(afterDarkProactive = enabled) }
                                },
                                enabled = settings.afterDarkEnabled
                            )
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.updateSettings {
                                it.copy(
                                    afterDarkEnabled = true,
                                    afterDarkLevel = if (it.afterDarkLevel == AfterDarkLevel.OFF) AfterDarkLevel.ROMANTIC else it.afterDarkLevel
                                )
                            }
                            onStartPrivateVoiceCall()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VelvetCrimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("after_dark_start_private_voice")
                    ) {
                        Icon(Icons.Filled.PhoneInTalk, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                        Text("بدء المحادثة الصوتية الخاصة مع ${settings.afterDarkPersona.labelAr}")
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.updateSettings {
                                it.copy(
                                    afterDarkEnabled = true,
                                    afterDarkLevel = if (it.afterDarkLevel == AfterDarkLevel.OFF) AfterDarkLevel.ROMANTIC else it.afterDarkLevel
                                )
                            }
                            viewModel.startNewConversation()
                            onBack()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("after_dark_start_chat")
                    ) {
                        Text("ابدأ الحوار النصي الآن مع ${settings.afterDarkPersona.labelAr}")
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.updateSettings {
                                it.copy(
                                    afterDarkEnabled = false,
                                    afterDarkLevel = AfterDarkLevel.OFF,
                                    afterDarkProactive = false
                                )
                            }
                            onBack()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("after_dark_instant_hide")
                    ) {
                        Icon(Icons.Filled.VisibilityOff, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                        Text("إيقاف وإخفاء هذا الوضع فوراً")
                    }
                }
            }
        }
    }
}

/**
 * إضافة: إعداد محرك «أقصى درجة» عبر OpenRouter.
 * المفتاح يُدخل ويُحفظ داخل التطبيق فقط، ولا يُرسل لأي جهة غير OpenRouter.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun OpenRouterAdultSettingsCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var keyInput by remember { mutableStateOf("") }
    var selectedModel by remember { mutableStateOf(OpenRouterAdultEngine.model(context)) }
    var selectedVoice by remember { mutableStateOf(OpenRouterAdultEngine.voicePresetIndex(context)) }
    var voiceReply by remember { mutableStateOf(OpenRouterAdultEngine.voiceReplyEnabled(context)) }
    var pinInput by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    GlassCard(
        accentBorder = VelvetCrimson.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = VelvetCrimson, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("محرك أقصى درجة عبر OpenRouter", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "نفس مفتاح OpenRouter المحفوظ على جهازك يعمل للتطبيق كله، ويظهر مقنّعًا ولا تحتاج إدخاله كل مرة. الكلام والصوت الأونلاين يستهلكان رصيد OpenRouter.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = keyInput,
            onValueChange = { keyInput = it; status = null },
            label = { Text(if (OpenRouterAdultEngine.hasKey(context)) "المفتاح المحفوظ ${OpenRouterAdultEngine.maskedKey(context)} — اتركه فارغًا للإبقاء عليه" else "مفتاح OpenRouter") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("after_dark_openrouter_key")
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text("نموذج الكلام (قوي العربية)", fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OpenRouterAdultEngine.MODELS.forEach { option ->
                FilterChip(
                    selected = selectedModel == option.id,
                    onClick = {
                        selectedModel = option.id
                        OpenRouterAdultEngine.saveModel(context, option.id)
                    },
                    label = { Text(option.labelAr) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VelvetCrimson.copy(alpha = 0.25f),
                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text("تركيبة الصوت النسائية الأونلاين", fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(4.dp))
        OpenRouterAdultEngine.VOICE_PRESETS.forEachIndexed { index, preset ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                RadioButton(
                    selected = selectedVoice == index,
                    onClick = {
                        selectedVoice = index
                        OpenRouterAdultEngine.saveVoicePreset(context, index)
                    }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(preset.nameAr, fontWeight = FontWeight.SemiBold)
                    Text(
                        preset.descAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = {
                        OpenRouterAdultEngine.saveKey(context, keyInput)
                        busy = true
                        status = "جارٍ تجربة الصوت…"
                        scope.launch {
                            val error = OpenRouterAdultEngine.speak(
                                context,
                                "أهلاً يا حبيبي، أنا معاك الليلة ووحشتني أوي.",
                                preset
                            )
                            busy = false
                            status = error ?: "تمت تجربة صوت «${preset.nameAr}» بنجاح."
                        }
                    },
                    enabled = !busy
                ) { Text("تجربة") }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("رد صوتي أونلاين في الشات", fontWeight = FontWeight.SemiBold)
                Text(
                    "تنطق الردود بصوت التركيبة المختارة، وزر الإيقاف يوقفها فورًا",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = voiceReply,
                onCheckedChange = {
                    voiceReply = it
                    OpenRouterAdultEngine.saveVoiceReplyEnabled(context, it)
                }
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = pinInput,
            onValueChange = { input ->
                if (input.length <= 8 && input.all { it.isDigit() }) pinInput = input
            },
            label = {
                Text(
                    if (OpenRouterAdultEngine.hasPin(context))
                        "رقم سري جديد للخصوصية (اتركه فارغًا واحفظ للإلغاء)"
                    else "رقم سري اختياري لقفل هذا الوضع"
                )
            },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (status != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(status!!, style = MaterialTheme.typography.bodySmall, color = VelvetCrimson)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = {
                OpenRouterAdultEngine.saveKey(context, keyInput)
                keyInput = ""
                OpenRouterAdultEngine.saveModel(context, selectedModel)
                OpenRouterAdultEngine.saveVoicePreset(context, selectedVoice)
                OpenRouterAdultEngine.setPin(context, pinInput)
                pinInput = ""
                busy = true
                status = "جارٍ اختبار المفتاح والنموذج والصوت…"
                scope.launch {
                    val error = OpenRouterAdultEngine.testConnection(context)
                    busy = false
                    status = error
                        ?: "تم الحفظ والاختبار بنجاح. اختر «المستوى الرابع – أقصى درجة» وابدأ الحوار."
                }
            },
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = VelvetCrimson),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("after_dark_openrouter_save")
        ) {
            Text("حفظ واختبار الاتصال")
        }
    }
}
