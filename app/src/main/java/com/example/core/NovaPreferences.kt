package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.NovaImageModelOption
import com.example.ai.NovaTextModelOption
import com.example.domain.AfterDarkDialect
import com.example.domain.AfterDarkLevel
import com.example.domain.AfterDarkPersona
import com.example.domain.AfterDarkVocalStyle
import com.example.domain.Dialect
import com.example.domain.HybridUsageLimits
import com.example.domain.HybridUsageSnapshot
import com.example.domain.NovaSettingsState
import com.example.domain.NovaVoice
import com.example.domain.PersonalityMode
import com.example.domain.ProactiveFrequency
import com.example.domain.ResponseLength
import com.example.domain.SavedAccountCodec
import com.example.domain.SavedAccountRecord
import com.example.domain.ThemeMode
import com.example.domain.ThemePalette
import com.example.usage.PlatformQuotaPolicy
import com.example.usage.PlatformUsageSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.novaDataStore by preferencesDataStore(name = "nova_preferences")

class NovaPreferences(private val context: Context) {

    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val DIALECT = stringPreferencesKey("dialect")
        val VOICE = stringPreferencesKey("voice")
        val PERSONALITY = stringPreferencesKey("personality")
        val RESPONSE_LENGTH = stringPreferencesKey("response_length")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val VOLUME_LEVEL = floatPreferencesKey("volume_level")
        val CONTINUOUS_CONVERSATION = booleanPreferencesKey("continuous_conversation")
        val HIGH_QUALITY_AUDIO = booleanPreferencesKey("high_quality_audio")
        val AUTO_VOICE_REPLY = booleanPreferencesKey("auto_voice_reply")
        val PROACTIVE_ENABLED = booleanPreferencesKey("proactive_enabled")
        val PROACTIVE_ON_OPEN = booleanPreferencesKey("proactive_on_open")
        val PROACTIVE_DURING_VOICE = booleanPreferencesKey("proactive_during_voice")
        val PROACTIVE_FREQUENCY = stringPreferencesKey("proactive_frequency")
        val PROACTIVE_BOLDNESS = intPreferencesKey("proactive_boldness")
        val PREFERRED_TOPICS = stringPreferencesKey("preferred_topics")
        val DO_NOT_DISTURB = booleanPreferencesKey("do_not_disturb")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val AFTER_DARK_ENABLED = booleanPreferencesKey("after_dark_enabled")
        val AFTER_DARK_LEVEL = stringPreferencesKey("after_dark_level")
        val AFTER_DARK_PERSONA = stringPreferencesKey("after_dark_persona")
        val AFTER_DARK_DIALECT = stringPreferencesKey("after_dark_dialect")
        val AFTER_DARK_VOCAL_STYLE = stringPreferencesKey("after_dark_vocal_style")
        val AFTER_DARK_USE_PERSONA_VOICE = booleanPreferencesKey("after_dark_use_persona_voice")
        val AFTER_DARK_EPHEMERAL_CALL = booleanPreferencesKey("after_dark_ephemeral_call")
        val AFTER_DARK_PROACTIVE = booleanPreferencesKey("after_dark_proactive")
        val AGE_VERIFIED = booleanPreferencesKey("age_verified")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val ORB_INTENSITY = floatPreferencesKey("orb_intensity")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val AUTO_EXECUTE_DEVICE_ACTIONS = booleanPreferencesKey("auto_execute_device_actions")
        val GUEST_MODE_ACTIVE = booleanPreferencesKey("guest_mode_active")
        val ACTIVE_ACCOUNT_SCOPE = stringPreferencesKey("active_account_scope")
        val SAVED_ACCOUNTS_JSON = stringPreferencesKey("saved_accounts_json")
        val ACCOUNT_SETTINGS_MAP_JSON = stringPreferencesKey("account_settings_map_json")

        val HYBRID_MAX_SESSIONS_DAY = intPreferencesKey("hybrid_max_sessions_day")
        val HYBRID_MAX_MONTHLY_COST = floatPreferencesKey("hybrid_max_monthly_cost")
        val HYBRID_ALLOW_PROBE = booleanPreferencesKey("hybrid_allow_probe")
        val HYBRID_PROBE_INTERVAL_SEC = intPreferencesKey("hybrid_probe_interval_sec")
        val HYBRID_GEMINI_COST_PER_MIN = floatPreferencesKey("hybrid_gemini_cost_per_min")
        val HYBRID_FALLBACK_COST_PER_MIN = floatPreferencesKey("hybrid_fallback_cost_per_min")

        val USAGE_GEMINI_SEC_DAY = longPreferencesKey("usage_gemini_sec_day")
        val USAGE_GEMINI_SEC_MONTH = longPreferencesKey("usage_gemini_sec_month")
        val USAGE_FALLBACK_SEC_DAY = longPreferencesKey("usage_fallback_sec_day")
        val USAGE_FALLBACK_SEC_MONTH = longPreferencesKey("usage_fallback_sec_month")
        val USAGE_SESSIONS_DAY = intPreferencesKey("usage_sessions_day")
        val USAGE_SESSIONS_MONTH = intPreferencesKey("usage_sessions_month")
        val USAGE_RECONNECTS = intPreferencesKey("usage_reconnects")
        val USAGE_FAILOVERS = intPreferencesKey("usage_failovers")
        val USAGE_RECOVERIES = intPreferencesKey("usage_recoveries")
        val USAGE_GEMINI_COST_DAY = doublePreferencesKey("usage_gemini_cost_day")
        val USAGE_FALLBACK_COST_DAY = doublePreferencesKey("usage_fallback_cost_day")
        val USAGE_GEMINI_COST_MONTH = doublePreferencesKey("usage_gemini_cost_month")
        val USAGE_FALLBACK_COST_MONTH = doublePreferencesKey("usage_fallback_cost_month")
        val USAGE_LAST_SEC = longPreferencesKey("usage_last_sec")
        val USAGE_LAST_COST = doublePreferencesKey("usage_last_cost")
        val USAGE_GEMINI_RTT_MS = longPreferencesKey("usage_gemini_rtt_ms")
        val USAGE_FALLBACK_RTT_MS = longPreferencesKey("usage_fallback_rtt_ms")
        val USAGE_DAY_STAMP = stringPreferencesKey("usage_day_stamp")
        val USAGE_MONTH_STAMP = stringPreferencesKey("usage_month_stamp")

        val SELECTED_TEXT_MODEL = stringPreferencesKey("selected_text_model")
        val SELECTED_IMAGE_MODEL = stringPreferencesKey("selected_image_model")
        val IMAGE_GENERATION_ENABLED = booleanPreferencesKey("image_generation_enabled")

        val PLAT_MAX_REQ_DAY = intPreferencesKey("plat_max_req_day")
        val PLAT_MAX_MONTHLY_USD = floatPreferencesKey("plat_max_monthly_usd")
        val PLAT_REQ_TODAY = intPreferencesKey("plat_req_today")
        val PLAT_REQ_MONTH = intPreferencesKey("plat_req_month")
        val PLAT_IN_TOK_TODAY = longPreferencesKey("plat_in_tok_today")
        val PLAT_OUT_TOK_TODAY = longPreferencesKey("plat_out_tok_today")
        val PLAT_IN_TOK_MONTH = longPreferencesKey("plat_in_tok_month")
        val PLAT_OUT_TOK_MONTH = longPreferencesKey("plat_out_tok_month")
        val PLAT_IMG_TODAY = intPreferencesKey("plat_img_today")
        val PLAT_IMG_MONTH = intPreferencesKey("plat_img_month")
        val PLAT_AUDIO_TODAY = intPreferencesKey("plat_audio_today")
        val PLAT_DOCS_TODAY = intPreferencesKey("plat_docs_today")
        val PLAT_COST_TODAY = doublePreferencesKey("plat_cost_today")
        val PLAT_COST_MONTH = doublePreferencesKey("plat_cost_month")
        val PLAT_LAST_MODEL = stringPreferencesKey("plat_last_model")
        val PLAT_LAST_TOK = intPreferencesKey("plat_last_tok")
        val PLAT_DAY_STAMP = stringPreferencesKey("plat_day_stamp")
        val PLAT_MONTH_STAMP = stringPreferencesKey("plat_month_stamp")
    }

    private fun resolveThemeMode(prefs: androidx.datastore.preferences.core.Preferences): ThemeMode {
        val rawMode = prefs[Keys.THEME_MODE]
        if (!rawMode.isNullOrBlank()) return ThemeMode.fromKey(rawMode)
        val legacyDark = prefs[Keys.DARK_MODE]
        return when (legacyDark) {
            true -> ThemeMode.DARK
            false -> ThemeMode.LIGHT
            null -> ThemeMode.SYSTEM
        }
    }

    private fun readSettingsState(prefs: androidx.datastore.preferences.core.Preferences): NovaSettingsState {
        val resolvedMode = resolveThemeMode(prefs)
        return NovaSettingsState(
            displayName = prefs[Keys.DISPLAY_NAME] ?: "صديق NOVA",
            dialect = Dialect.fromKey(prefs[Keys.DIALECT]),
            voice = NovaVoice.fromId(prefs[Keys.VOICE]),
            personality = PersonalityMode.fromKey(prefs[Keys.PERSONALITY]),
            responseLength = ResponseLength.fromKey(prefs[Keys.RESPONSE_LENGTH]),
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            volumeLevel = prefs[Keys.VOLUME_LEVEL] ?: 1.0f,
            continuousConversation = prefs[Keys.CONTINUOUS_CONVERSATION] ?: false,
            highQualityAudio = prefs[Keys.HIGH_QUALITY_AUDIO] ?: true,
            autoVoiceReply = prefs[Keys.AUTO_VOICE_REPLY] ?: true,
            proactiveEnabled = prefs[Keys.PROACTIVE_ENABLED] ?: true,
            proactiveOnOpen = prefs[Keys.PROACTIVE_ON_OPEN] ?: false,
            proactiveDuringVoice = prefs[Keys.PROACTIVE_DURING_VOICE] ?: true,
            proactiveFrequency = ProactiveFrequency.fromKey(prefs[Keys.PROACTIVE_FREQUENCY]),
            proactiveBoldness = prefs[Keys.PROACTIVE_BOLDNESS] ?: 2,
            preferredTopics = prefs[Keys.PREFERRED_TOPICS]
                ?: "التقنية، القهوة، الموسيقى، السفر، التطوير الذاتي",
            doNotDisturb = prefs[Keys.DO_NOT_DISTURB] ?: false,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            afterDarkEnabled = prefs[Keys.AFTER_DARK_ENABLED] ?: false,
            afterDarkLevel = AfterDarkLevel.fromKey(prefs[Keys.AFTER_DARK_LEVEL]),
            afterDarkPersona = AfterDarkPersona.fromKey(prefs[Keys.AFTER_DARK_PERSONA]),
            afterDarkDialect = AfterDarkDialect.fromKey(prefs[Keys.AFTER_DARK_DIALECT]),
            afterDarkVocalStyle = AfterDarkVocalStyle.fromKey(prefs[Keys.AFTER_DARK_VOCAL_STYLE]),
            afterDarkUsePersonaVoice = prefs[Keys.AFTER_DARK_USE_PERSONA_VOICE] ?: true,
            afterDarkEphemeralCall = prefs[Keys.AFTER_DARK_EPHEMERAL_CALL] ?: true,
            afterDarkProactive = prefs[Keys.AFTER_DARK_PROACTIVE] ?: false,
            ageVerified = prefs[Keys.AGE_VERIFIED] ?: false,
            themePalette = ThemePalette.fromKey(prefs[Keys.THEME_PALETTE]),
            themeMode = resolvedMode,
            darkMode = resolvedMode != ThemeMode.LIGHT,
            orbIntensity = prefs[Keys.ORB_INTENSITY] ?: 1.0f,
            wakeWordEnabled = false,
            autoExecuteDeviceActions = prefs[Keys.AUTO_EXECUTE_DEVICE_ACTIONS] ?: false,
            selectedTextModel = NovaTextModelOption.fromKey(prefs[Keys.SELECTED_TEXT_MODEL]),
            selectedImageModel = NovaImageModelOption.fromKey(prefs[Keys.SELECTED_IMAGE_MODEL]),
            imageGenerationEnabled = prefs[Keys.IMAGE_GENERATION_ENABLED] ?: true
        )
    }

    val settingsFlow: Flow<NovaSettingsState> = context.novaDataStore.data.map { prefs ->
        readSettingsState(prefs)
    }

    val isGuestModeFlow: Flow<Boolean> = context.novaDataStore.data.map { prefs ->
        prefs[Keys.GUEST_MODE_ACTIVE] ?: false
    }

    suspend fun setGuestMode(active: Boolean) {
        context.novaDataStore.edit { it[Keys.GUEST_MODE_ACTIVE] = active }
    }

    val savedAccountsFlow: Flow<List<SavedAccountRecord>> = context.novaDataStore.data.map { prefs ->
        SavedAccountCodec.decodeList(prefs[Keys.SAVED_ACCOUNTS_JSON])
    }

    private fun serializeAccountSettings(s: NovaSettingsState): JSONObject = JSONObject().apply {
        put("displayName", s.displayName)
        put("dialect", s.dialect.apiKey)
        put("voice", s.voice.voiceId)
        put("personality", s.personality.apiKey)
        put("responseLength", s.responseLength.apiKey)
        put("speechRate", s.speechRate.toDouble())
        put("volumeLevel", s.volumeLevel.toDouble())
        put("continuousConversation", s.continuousConversation)
        put("highQualityAudio", s.highQualityAudio)
        put("autoVoiceReply", s.autoVoiceReply)
        put("proactiveEnabled", s.proactiveEnabled)
        put("proactiveDuringVoice", s.proactiveDuringVoice)
        put("proactiveFrequency", s.proactiveFrequency.apiKey)
        put("proactiveBoldness", s.proactiveBoldness)
        put("preferredTopics", s.preferredTopics)
        put("doNotDisturb", s.doNotDisturb)
        put("memoryEnabled", s.memoryEnabled)
        put("afterDarkEnabled", s.afterDarkEnabled)
        put("afterDarkLevel", s.afterDarkLevel.apiKey)
        put("afterDarkPersona", s.afterDarkPersona.apiKey)
        put("afterDarkDialect", s.afterDarkDialect.apiKey)
        put("afterDarkVocalStyle", s.afterDarkVocalStyle.apiKey)
        put("afterDarkUsePersonaVoice", s.afterDarkUsePersonaVoice)
        put("afterDarkEphemeralCall", s.afterDarkEphemeralCall)
        put("afterDarkProactive", s.afterDarkProactive)
        put("ageVerified", s.ageVerified)
        put("orbIntensity", s.orbIntensity.toDouble())
        put("autoExecuteDeviceActions", s.autoExecuteDeviceActions)
        put("selectedTextModel", s.selectedTextModel.apiKey)
        put("selectedImageModel", s.selectedImageModel.apiKey)
        put("imageGenerationEnabled", s.imageGenerationEnabled)
    }

    private fun deserializeAccountSettings(
        obj: JSONObject,
        preservedThemeMode: ThemeMode,
        preservedPalette: ThemePalette
    ): NovaSettingsState = NovaSettingsState(
        displayName = obj.optString("displayName", "صديق NOVA").ifBlank { "صديق NOVA" },
        dialect = Dialect.fromKey(obj.optString("dialect", null)),
        voice = NovaVoice.fromId(obj.optString("voice", null)),
        personality = PersonalityMode.fromKey(obj.optString("personality", null)),
        responseLength = ResponseLength.fromKey(obj.optString("responseLength", null)),
        speechRate = obj.optDouble("speechRate", 1.0).toFloat().coerceIn(0.6f, 1.5f),
        volumeLevel = obj.optDouble("volumeLevel", 1.0).toFloat().coerceIn(0.2f, 1.5f),
        continuousConversation = obj.optBoolean("continuousConversation", false),
        highQualityAudio = obj.optBoolean("highQualityAudio", true),
        autoVoiceReply = obj.optBoolean("autoVoiceReply", true),
        proactiveEnabled = obj.optBoolean("proactiveEnabled", true),
        proactiveOnOpen = false,
        proactiveDuringVoice = obj.optBoolean("proactiveDuringVoice", true),
        proactiveFrequency = ProactiveFrequency.fromKey(obj.optString("proactiveFrequency", null)),
        proactiveBoldness = obj.optInt("proactiveBoldness", 2),
        preferredTopics = obj.optString("preferredTopics", "التقنية، القهوة، الموسيقى، السفر، التطوير الذاتي")
            .ifBlank { "التقنية، القهوة، الموسيقى، السفر، التطوير الذاتي" },
        doNotDisturb = obj.optBoolean("doNotDisturb", false),
        memoryEnabled = obj.optBoolean("memoryEnabled", true),
        afterDarkEnabled = obj.optBoolean("afterDarkEnabled", false),
        afterDarkLevel = AfterDarkLevel.fromKey(obj.optString("afterDarkLevel", null)),
        afterDarkPersona = AfterDarkPersona.fromKey(obj.optString("afterDarkPersona", null)),
        afterDarkDialect = AfterDarkDialect.fromKey(obj.optString("afterDarkDialect", null)),
        afterDarkVocalStyle = AfterDarkVocalStyle.fromKey(obj.optString("afterDarkVocalStyle", null)),
        afterDarkUsePersonaVoice = obj.optBoolean("afterDarkUsePersonaVoice", true),
        afterDarkEphemeralCall = obj.optBoolean("afterDarkEphemeralCall", true),
        afterDarkProactive = obj.optBoolean("afterDarkProactive", false),
        ageVerified = obj.optBoolean("ageVerified", false),
        themePalette = preservedPalette,
        themeMode = preservedThemeMode,
        darkMode = preservedThemeMode != ThemeMode.LIGHT,
        orbIntensity = obj.optDouble("orbIntensity", 1.0).toFloat().coerceIn(0.4f, 1.4f),
        wakeWordEnabled = false,
        autoExecuteDeviceActions = obj.optBoolean("autoExecuteDeviceActions", false),
        selectedTextModel = NovaTextModelOption.fromKey(obj.optString("selectedTextModel", null)),
        selectedImageModel = NovaImageModelOption.fromKey(obj.optString("selectedImageModel", null)),
        imageGenerationEnabled = obj.optBoolean("imageGenerationEnabled", true)
    )

    private fun writeSettingsToMutablePrefs(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        next: NovaSettingsState,
        effectiveMode: ThemeMode
    ) {
        prefs[Keys.DISPLAY_NAME] = next.displayName
        prefs[Keys.DIALECT] = next.dialect.apiKey
        prefs[Keys.VOICE] = next.voice.voiceId
        prefs[Keys.PERSONALITY] = next.personality.apiKey
        prefs[Keys.RESPONSE_LENGTH] = next.responseLength.apiKey
        prefs[Keys.SPEECH_RATE] = next.speechRate
        prefs[Keys.VOLUME_LEVEL] = next.volumeLevel
        prefs[Keys.CONTINUOUS_CONVERSATION] = next.continuousConversation
        prefs[Keys.HIGH_QUALITY_AUDIO] = next.highQualityAudio
        prefs[Keys.AUTO_VOICE_REPLY] = next.autoVoiceReply
        prefs[Keys.PROACTIVE_ENABLED] = next.proactiveEnabled
        prefs[Keys.PROACTIVE_ON_OPEN] = next.proactiveOnOpen
        prefs[Keys.PROACTIVE_DURING_VOICE] = next.proactiveDuringVoice
        prefs[Keys.PROACTIVE_FREQUENCY] = next.proactiveFrequency.apiKey
        prefs[Keys.PROACTIVE_BOLDNESS] = next.proactiveBoldness
        prefs[Keys.PREFERRED_TOPICS] = next.preferredTopics
        prefs[Keys.DO_NOT_DISTURB] = next.doNotDisturb
        prefs[Keys.MEMORY_ENABLED] = next.memoryEnabled
        prefs[Keys.AFTER_DARK_ENABLED] = next.afterDarkEnabled
        prefs[Keys.AFTER_DARK_LEVEL] = next.afterDarkLevel.apiKey
        prefs[Keys.AFTER_DARK_PERSONA] = next.afterDarkPersona.apiKey
        prefs[Keys.AFTER_DARK_DIALECT] = next.afterDarkDialect.apiKey
        prefs[Keys.AFTER_DARK_VOCAL_STYLE] = next.afterDarkVocalStyle.apiKey
        prefs[Keys.AFTER_DARK_USE_PERSONA_VOICE] = next.afterDarkUsePersonaVoice
        prefs[Keys.AFTER_DARK_EPHEMERAL_CALL] = next.afterDarkEphemeralCall
        prefs[Keys.AFTER_DARK_PROACTIVE] = next.afterDarkProactive
        prefs[Keys.AGE_VERIFIED] = next.ageVerified
        prefs[Keys.THEME_PALETTE] = next.themePalette.apiKey
        prefs[Keys.THEME_MODE] = effectiveMode.apiKey
        prefs[Keys.DARK_MODE] = effectiveMode != ThemeMode.LIGHT
        prefs[Keys.ORB_INTENSITY] = next.orbIntensity
        prefs[Keys.WAKE_WORD_ENABLED] = false
        prefs[Keys.AUTO_EXECUTE_DEVICE_ACTIONS] = next.autoExecuteDeviceActions
        prefs[Keys.SELECTED_TEXT_MODEL] = next.selectedTextModel.apiKey
        prefs[Keys.SELECTED_IMAGE_MODEL] = next.selectedImageModel.apiKey
        prefs[Keys.IMAGE_GENERATION_ENABLED] = next.imageGenerationEnabled
    }

    suspend fun activateAccountScope(
        accountKey: String,
        displayNameHint: String?,
        email: String?,
        photoUrl: String?,
        isCloudAccount: Boolean
    ) {
        val now = System.currentTimeMillis()
        context.novaDataStore.edit { prefs ->
            val currentSettings = readSettingsState(prefs)
            val prevScope = prefs[Keys.ACTIVE_ACCOUNT_SCOPE]
            val mapRoot = try {
                val raw = prefs[Keys.ACCOUNT_SETTINGS_MAP_JSON]
                if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
            } catch (_: Exception) {
                JSONObject()
            }

            if (prevScope != accountKey) {
                if (!prevScope.isNullOrBlank()) {
                    mapRoot.put(prevScope, serializeAccountSettings(currentSettings))
                }
                val savedObj = mapRoot.optJSONObject(accountKey)
                val targetSettings = if (savedObj != null) {
                    deserializeAccountSettings(
                        obj = savedObj,
                        preservedThemeMode = currentSettings.themeMode,
                        preservedPalette = currentSettings.themePalette
                    )
                } else {
                    NovaSettingsState(
                        displayName = displayNameHint?.trim()?.takeIf { it.isNotBlank() } ?: "صديق NOVA",
                        themeMode = currentSettings.themeMode,
                        themePalette = currentSettings.themePalette,
                        darkMode = currentSettings.themeMode != ThemeMode.LIGHT
                    )
                }
                writeSettingsToMutablePrefs(prefs, targetSettings, currentSettings.themeMode)
                mapRoot.put(accountKey, serializeAccountSettings(targetSettings))
                prefs[Keys.ACCOUNT_SETTINGS_MAP_JSON] = mapRoot.toString()
                prefs[Keys.ACTIVE_ACCOUNT_SCOPE] = accountKey
            } else {
                mapRoot.put(accountKey, serializeAccountSettings(currentSettings))
                prefs[Keys.ACCOUNT_SETTINGS_MAP_JSON] = mapRoot.toString()
            }

            if (isCloudAccount) {
                val latestList = SavedAccountCodec.decodeList(prefs[Keys.SAVED_ACCOUNTS_JSON])
                val effectiveName = readSettingsState(prefs).displayName.takeIf { it != "صديق NOVA" }
                    ?: displayNameHint?.trim()?.takeIf { it.isNotBlank() }
                    ?: email?.substringBefore("@")
                    ?: "مستخدم NOVA"
                val updated = SavedAccountCodec.upsertRecord(
                    existing = latestList,
                    incoming = SavedAccountRecord(
                        uid = accountKey,
                        email = email,
                        displayName = effectiveName,
                        photoUrl = photoUrl,
                        lastActiveAtMillis = now
                    )
                )
                prefs[Keys.SAVED_ACCOUNTS_JSON] = SavedAccountCodec.encodeList(updated)
            }
        }
    }

    suspend fun markAccountCloudSynced(uid: String, syncedAtMillis: Long = System.currentTimeMillis()) {
        if (uid.isBlank()) return
        context.novaDataStore.edit { prefs ->
            val currentList = SavedAccountCodec.decodeList(prefs[Keys.SAVED_ACCOUNTS_JSON])
            val updated = currentList.map { rec ->
                if (rec.uid == uid) rec.copy(lastCloudSyncAtMillis = syncedAtMillis) else rec
            }
            prefs[Keys.SAVED_ACCOUNTS_JSON] = SavedAccountCodec.encodeList(updated)
        }
    }

    suspend fun removeSavedAccount(uid: String) {
        if (uid.isBlank()) return
        context.novaDataStore.edit { prefs ->
            val currentList = SavedAccountCodec.decodeList(prefs[Keys.SAVED_ACCOUNTS_JSON])
            prefs[Keys.SAVED_ACCOUNTS_JSON] = SavedAccountCodec.encodeList(
                currentList.filterNot { it.uid == uid }
            )
            val mapRoot = try {
                val raw = prefs[Keys.ACCOUNT_SETTINGS_MAP_JSON]
                if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
            } catch (_: Exception) {
                JSONObject()
            }
            mapRoot.remove(uid)
            prefs[Keys.ACCOUNT_SETTINGS_MAP_JSON] = mapRoot.toString()
        }
    }

    suspend fun updateSettings(transform: (NovaSettingsState) -> NovaSettingsState) {
        context.novaDataStore.edit { prefs ->
            val current = readSettingsState(prefs)
            val next = transform(current)
            val effectiveMode = if (next.themeMode != current.themeMode) {
                next.themeMode
            } else if (next.darkMode != current.darkMode) {
                if (next.darkMode) ThemeMode.DARK else ThemeMode.LIGHT
            } else {
                next.themeMode
            }
            writeSettingsToMutablePrefs(prefs, next, effectiveMode)

            val activeScope = prefs[Keys.ACTIVE_ACCOUNT_SCOPE]
            if (!activeScope.isNullOrBlank()) {
                val mapRoot = try {
                    val raw = prefs[Keys.ACCOUNT_SETTINGS_MAP_JSON]
                    if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
                } catch (_: Exception) {
                    JSONObject()
                }
                mapRoot.put(activeScope, serializeAccountSettings(next))
                prefs[Keys.ACCOUNT_SETTINGS_MAP_JSON] = mapRoot.toString()

                val currentList = SavedAccountCodec.decodeList(prefs[Keys.SAVED_ACCOUNTS_JSON])
                if (currentList.any { it.uid == activeScope } && next.displayName.isNotBlank()) {
                    prefs[Keys.SAVED_ACCOUNTS_JSON] = SavedAccountCodec.encodeList(
                        currentList.map { rec ->
                            if (rec.uid == activeScope) rec.copy(displayName = next.displayName) else rec
                        }
                    )
                }
            }
        }
    }

    suspend fun clearActiveAccountDataOnly(accountKey: String) {
        context.novaDataStore.edit { prefs ->
            val currentTheme = resolveThemeMode(prefs)
            val currentPalette = ThemePalette.fromKey(prefs[Keys.THEME_PALETTE])
            val savedAccountsRaw = prefs[Keys.SAVED_ACCOUNTS_JSON]
            val currentList = SavedAccountCodec.decodeList(savedAccountsRaw).filterNot { it.uid == accountKey }
            val mapRoot = try {
                val raw = prefs[Keys.ACCOUNT_SETTINGS_MAP_JSON]
                if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
            } catch (_: Exception) {
                JSONObject()
            }
            mapRoot.remove(accountKey)
            val fresh = NovaSettingsState(
                themeMode = currentTheme,
                themePalette = currentPalette,
                darkMode = currentTheme != ThemeMode.LIGHT
            )
            writeSettingsToMutablePrefs(prefs, fresh, currentTheme)
            prefs[Keys.SAVED_ACCOUNTS_JSON] = SavedAccountCodec.encodeList(currentList)
            prefs[Keys.ACCOUNT_SETTINGS_MAP_JSON] = mapRoot.toString()
            prefs.remove(Keys.ACTIVE_ACCOUNT_SCOPE)
        }
    }

    suspend fun clearAll() {
        context.novaDataStore.edit { it.clear() }
    }

    val hybridLimitsFlow: Flow<HybridUsageLimits> = context.novaDataStore.data.map { prefs ->
        HybridUsageLimits(
            maxSessionsPerDay = prefs[Keys.HYBRID_MAX_SESSIONS_DAY] ?: 0,
            maxMonthlyCostUsd = prefs[Keys.HYBRID_MAX_MONTHLY_COST] ?: 0f,
            allowBackgroundPrimaryProbe = prefs[Keys.HYBRID_ALLOW_PROBE] ?: true,
            primaryProbeIntervalSec = prefs[Keys.HYBRID_PROBE_INTERVAL_SEC] ?: 45,
            geminiLiveCostPerMinuteUsd = prefs[Keys.HYBRID_GEMINI_COST_PER_MIN] ?: 0.015f,
            fallbackCostPerMinuteUsd = prefs[Keys.HYBRID_FALLBACK_COST_PER_MIN] ?: 0.004f
        )
    }

    val hybridUsageFlow: Flow<HybridUsageSnapshot> = context.novaDataStore.data.map { prefs ->
        val today = currentDayStamp()
        val month = currentMonthStamp()
        val storedDay = prefs[Keys.USAGE_DAY_STAMP] ?: today
        val storedMonth = prefs[Keys.USAGE_MONTH_STAMP] ?: month
        val sameDay = storedDay == today
        val sameMonth = storedMonth == month
        HybridUsageSnapshot(
            geminiLiveSecondsToday = if (sameDay) (prefs[Keys.USAGE_GEMINI_SEC_DAY] ?: 0L) else 0L,
            geminiLiveSecondsMonth = if (sameMonth) (prefs[Keys.USAGE_GEMINI_SEC_MONTH] ?: 0L) else 0L,
            fallbackSecondsToday = if (sameDay) (prefs[Keys.USAGE_FALLBACK_SEC_DAY] ?: 0L) else 0L,
            fallbackSecondsMonth = if (sameMonth) (prefs[Keys.USAGE_FALLBACK_SEC_MONTH] ?: 0L) else 0L,
            sessionsCountToday = if (sameDay) (prefs[Keys.USAGE_SESSIONS_DAY] ?: 0) else 0,
            sessionsCountMonth = if (sameMonth) (prefs[Keys.USAGE_SESSIONS_MONTH] ?: 0) else 0,
            reconnectCountTotal = prefs[Keys.USAGE_RECONNECTS] ?: 0,
            failoverCountTotal = prefs[Keys.USAGE_FAILOVERS] ?: 0,
            recoveryToPrimaryCount = prefs[Keys.USAGE_RECOVERIES] ?: 0,
            geminiLiveEstCostUsdToday = if (sameDay) (prefs[Keys.USAGE_GEMINI_COST_DAY] ?: 0.0) else 0.0,
            fallbackEstCostUsdToday = if (sameDay) (prefs[Keys.USAGE_FALLBACK_COST_DAY] ?: 0.0) else 0.0,
            geminiLiveEstCostUsdMonth = if (sameMonth) (prefs[Keys.USAGE_GEMINI_COST_MONTH] ?: 0.0) else 0.0,
            fallbackEstCostUsdMonth = if (sameMonth) (prefs[Keys.USAGE_FALLBACK_COST_MONTH] ?: 0.0) else 0.0,
            lastSessionSeconds = prefs[Keys.USAGE_LAST_SEC] ?: 0L,
            lastSessionCostUsd = prefs[Keys.USAGE_LAST_COST] ?: 0.0,
            geminiLastRttMs = prefs[Keys.USAGE_GEMINI_RTT_MS],
            fallbackLastRttMs = prefs[Keys.USAGE_FALLBACK_RTT_MS],
            dayStamp = today,
            monthStamp = month
        )
    }

    suspend fun updateHybridLimits(transform: (HybridUsageLimits) -> HybridUsageLimits) {
        context.novaDataStore.edit { prefs ->
            val current = HybridUsageLimits(
                maxSessionsPerDay = prefs[Keys.HYBRID_MAX_SESSIONS_DAY] ?: 0,
                maxMonthlyCostUsd = prefs[Keys.HYBRID_MAX_MONTHLY_COST] ?: 0f,
                allowBackgroundPrimaryProbe = prefs[Keys.HYBRID_ALLOW_PROBE] ?: true,
                primaryProbeIntervalSec = prefs[Keys.HYBRID_PROBE_INTERVAL_SEC] ?: 45,
                geminiLiveCostPerMinuteUsd = prefs[Keys.HYBRID_GEMINI_COST_PER_MIN] ?: 0.015f,
                fallbackCostPerMinuteUsd = prefs[Keys.HYBRID_FALLBACK_COST_PER_MIN] ?: 0.004f
            )
            val next = transform(current)
            prefs[Keys.HYBRID_MAX_SESSIONS_DAY] = next.maxSessionsPerDay.coerceAtLeast(0)
            prefs[Keys.HYBRID_MAX_MONTHLY_COST] = next.maxMonthlyCostUsd.coerceAtLeast(0f)
            prefs[Keys.HYBRID_ALLOW_PROBE] = next.allowBackgroundPrimaryProbe
            prefs[Keys.HYBRID_PROBE_INTERVAL_SEC] = next.primaryProbeIntervalSec.coerceIn(20, 300)
            prefs[Keys.HYBRID_GEMINI_COST_PER_MIN] = next.geminiLiveCostPerMinuteUsd.coerceAtLeast(0f)
            prefs[Keys.HYBRID_FALLBACK_COST_PER_MIN] = next.fallbackCostPerMinuteUsd.coerceAtLeast(0f)
        }
    }

    suspend fun updateHybridUsage(transform: (HybridUsageSnapshot) -> HybridUsageSnapshot) {
        context.novaDataStore.edit { prefs ->
            val today = currentDayStamp()
            val month = currentMonthStamp()
            val storedDay = prefs[Keys.USAGE_DAY_STAMP] ?: today
            val storedMonth = prefs[Keys.USAGE_MONTH_STAMP] ?: month
            val sameDay = storedDay == today
            val sameMonth = storedMonth == month
            val current = HybridUsageSnapshot(
                geminiLiveSecondsToday = if (sameDay) (prefs[Keys.USAGE_GEMINI_SEC_DAY] ?: 0L) else 0L,
                geminiLiveSecondsMonth = if (sameMonth) (prefs[Keys.USAGE_GEMINI_SEC_MONTH] ?: 0L) else 0L,
                fallbackSecondsToday = if (sameDay) (prefs[Keys.USAGE_FALLBACK_SEC_DAY] ?: 0L) else 0L,
                fallbackSecondsMonth = if (sameMonth) (prefs[Keys.USAGE_FALLBACK_SEC_MONTH] ?: 0L) else 0L,
                sessionsCountToday = if (sameDay) (prefs[Keys.USAGE_SESSIONS_DAY] ?: 0) else 0,
                sessionsCountMonth = if (sameMonth) (prefs[Keys.USAGE_SESSIONS_MONTH] ?: 0) else 0,
                reconnectCountTotal = prefs[Keys.USAGE_RECONNECTS] ?: 0,
                failoverCountTotal = prefs[Keys.USAGE_FAILOVERS] ?: 0,
                recoveryToPrimaryCount = prefs[Keys.USAGE_RECOVERIES] ?: 0,
                geminiLiveEstCostUsdToday = if (sameDay) (prefs[Keys.USAGE_GEMINI_COST_DAY] ?: 0.0) else 0.0,
                fallbackEstCostUsdToday = if (sameDay) (prefs[Keys.USAGE_FALLBACK_COST_DAY] ?: 0.0) else 0.0,
                geminiLiveEstCostUsdMonth = if (sameMonth) (prefs[Keys.USAGE_GEMINI_COST_MONTH] ?: 0.0) else 0.0,
                fallbackEstCostUsdMonth = if (sameMonth) (prefs[Keys.USAGE_FALLBACK_COST_MONTH] ?: 0.0) else 0.0,
                lastSessionSeconds = prefs[Keys.USAGE_LAST_SEC] ?: 0L,
                lastSessionCostUsd = prefs[Keys.USAGE_LAST_COST] ?: 0.0,
                geminiLastRttMs = prefs[Keys.USAGE_GEMINI_RTT_MS],
                fallbackLastRttMs = prefs[Keys.USAGE_FALLBACK_RTT_MS],
                dayStamp = today,
                monthStamp = month
            )
            val next = transform(current)
            prefs[Keys.USAGE_GEMINI_SEC_DAY] = next.geminiLiveSecondsToday
            prefs[Keys.USAGE_GEMINI_SEC_MONTH] = next.geminiLiveSecondsMonth
            prefs[Keys.USAGE_FALLBACK_SEC_DAY] = next.fallbackSecondsToday
            prefs[Keys.USAGE_FALLBACK_SEC_MONTH] = next.fallbackSecondsMonth
            prefs[Keys.USAGE_SESSIONS_DAY] = next.sessionsCountToday
            prefs[Keys.USAGE_SESSIONS_MONTH] = next.sessionsCountMonth
            prefs[Keys.USAGE_RECONNECTS] = next.reconnectCountTotal
            prefs[Keys.USAGE_FAILOVERS] = next.failoverCountTotal
            prefs[Keys.USAGE_RECOVERIES] = next.recoveryToPrimaryCount
            prefs[Keys.USAGE_GEMINI_COST_DAY] = next.geminiLiveEstCostUsdToday
            prefs[Keys.USAGE_FALLBACK_COST_DAY] = next.fallbackEstCostUsdToday
            prefs[Keys.USAGE_GEMINI_COST_MONTH] = next.geminiLiveEstCostUsdMonth
            prefs[Keys.USAGE_FALLBACK_COST_MONTH] = next.fallbackEstCostUsdMonth
            prefs[Keys.USAGE_LAST_SEC] = next.lastSessionSeconds
            prefs[Keys.USAGE_LAST_COST] = next.lastSessionCostUsd
            next.geminiLastRttMs?.let { prefs[Keys.USAGE_GEMINI_RTT_MS] = it }
            next.fallbackLastRttMs?.let { prefs[Keys.USAGE_FALLBACK_RTT_MS] = it }
            prefs[Keys.USAGE_DAY_STAMP] = today
            prefs[Keys.USAGE_MONTH_STAMP] = month
        }
    }

    suspend fun resetHybridUsage() {
        context.novaDataStore.edit { prefs ->
            prefs.remove(Keys.USAGE_GEMINI_SEC_DAY)
            prefs.remove(Keys.USAGE_GEMINI_SEC_MONTH)
            prefs.remove(Keys.USAGE_FALLBACK_SEC_DAY)
            prefs.remove(Keys.USAGE_FALLBACK_SEC_MONTH)
            prefs.remove(Keys.USAGE_SESSIONS_DAY)
            prefs.remove(Keys.USAGE_SESSIONS_MONTH)
            prefs.remove(Keys.USAGE_RECONNECTS)
            prefs.remove(Keys.USAGE_FAILOVERS)
            prefs.remove(Keys.USAGE_RECOVERIES)
            prefs.remove(Keys.USAGE_GEMINI_COST_DAY)
            prefs.remove(Keys.USAGE_FALLBACK_COST_DAY)
            prefs.remove(Keys.USAGE_GEMINI_COST_MONTH)
            prefs.remove(Keys.USAGE_FALLBACK_COST_MONTH)
            prefs.remove(Keys.USAGE_LAST_SEC)
            prefs.remove(Keys.USAGE_LAST_COST)
            prefs.remove(Keys.USAGE_GEMINI_RTT_MS)
            prefs.remove(Keys.USAGE_FALLBACK_RTT_MS)
        }
    }

    val platformQuotaPolicyFlow: Flow<PlatformQuotaPolicy> = context.novaDataStore.data.map { prefs ->
        PlatformQuotaPolicy(
            maxRequestsPerDay = prefs[Keys.PLAT_MAX_REQ_DAY] ?: 0,
            maxMonthlyBudgetUsd = prefs[Keys.PLAT_MAX_MONTHLY_USD] ?: 0f,
            imageGenerationEnabled = prefs[Keys.IMAGE_GENERATION_ENABLED] ?: true
        )
    }

    val platformUsageFlow: Flow<PlatformUsageSnapshot> = context.novaDataStore.data.map { prefs ->
        val today = currentDayStamp()
        val month = currentMonthStamp()
        val sameDay = (prefs[Keys.PLAT_DAY_STAMP] ?: today) == today
        val sameMonth = (prefs[Keys.PLAT_MONTH_STAMP] ?: month) == month
        PlatformUsageSnapshot(
            requestsToday = if (sameDay) (prefs[Keys.PLAT_REQ_TODAY] ?: 0) else 0,
            requestsMonth = if (sameMonth) (prefs[Keys.PLAT_REQ_MONTH] ?: 0) else 0,
            inputTokensToday = if (sameDay) (prefs[Keys.PLAT_IN_TOK_TODAY] ?: 0L) else 0L,
            outputTokensToday = if (sameDay) (prefs[Keys.PLAT_OUT_TOK_TODAY] ?: 0L) else 0L,
            inputTokensMonth = if (sameMonth) (prefs[Keys.PLAT_IN_TOK_MONTH] ?: 0L) else 0L,
            outputTokensMonth = if (sameMonth) (prefs[Keys.PLAT_OUT_TOK_MONTH] ?: 0L) else 0L,
            imagesGeneratedToday = if (sameDay) (prefs[Keys.PLAT_IMG_TODAY] ?: 0) else 0,
            imagesGeneratedMonth = if (sameMonth) (prefs[Keys.PLAT_IMG_MONTH] ?: 0) else 0,
            audioOpsToday = if (sameDay) (prefs[Keys.PLAT_AUDIO_TODAY] ?: 0) else 0,
            documentsExportedToday = if (sameDay) (prefs[Keys.PLAT_DOCS_TODAY] ?: 0) else 0,
            estimatedCostUsdToday = if (sameDay) (prefs[Keys.PLAT_COST_TODAY] ?: 0.0) else 0.0,
            estimatedCostUsdMonth = if (sameMonth) (prefs[Keys.PLAT_COST_MONTH] ?: 0.0) else 0.0,
            lastModelUsed = prefs[Keys.PLAT_LAST_MODEL] ?: "gemini-3.5-flash-lite",
            lastEstimatedTokens = prefs[Keys.PLAT_LAST_TOK] ?: 0,
            dayStamp = today,
            monthStamp = month
        )
    }

    suspend fun updatePlatformQuotaPolicy(transform: (PlatformQuotaPolicy) -> PlatformQuotaPolicy) {
        context.novaDataStore.edit { prefs ->
            val current = PlatformQuotaPolicy(
                maxRequestsPerDay = prefs[Keys.PLAT_MAX_REQ_DAY] ?: 0,
                maxMonthlyBudgetUsd = prefs[Keys.PLAT_MAX_MONTHLY_USD] ?: 0f,
                imageGenerationEnabled = prefs[Keys.IMAGE_GENERATION_ENABLED] ?: true
            )
            val next = transform(current)
            prefs[Keys.PLAT_MAX_REQ_DAY] = next.maxRequestsPerDay.coerceAtLeast(0)
            prefs[Keys.PLAT_MAX_MONTHLY_USD] = next.maxMonthlyBudgetUsd.coerceAtLeast(0f)
            prefs[Keys.IMAGE_GENERATION_ENABLED] = next.imageGenerationEnabled
        }
    }

    suspend fun recordPlatformUsageDelta(
        requestsDelta: Int,
        inputTokensDelta: Long,
        outputTokensDelta: Long,
        imagesDelta: Int,
        audioDelta: Int,
        docsDelta: Int,
        costUsdDelta: Double,
        modelUsed: String
    ) {
        context.novaDataStore.edit { prefs ->
            val today = currentDayStamp()
            val month = currentMonthStamp()
            val sameDay = (prefs[Keys.PLAT_DAY_STAMP] ?: today) == today
            val sameMonth = (prefs[Keys.PLAT_MONTH_STAMP] ?: month) == month

            prefs[Keys.PLAT_REQ_TODAY] = (if (sameDay) (prefs[Keys.PLAT_REQ_TODAY] ?: 0) else 0) + requestsDelta
            prefs[Keys.PLAT_REQ_MONTH] = (if (sameMonth) (prefs[Keys.PLAT_REQ_MONTH] ?: 0) else 0) + requestsDelta
            prefs[Keys.PLAT_IN_TOK_TODAY] = (if (sameDay) (prefs[Keys.PLAT_IN_TOK_TODAY] ?: 0L) else 0L) + inputTokensDelta
            prefs[Keys.PLAT_OUT_TOK_TODAY] = (if (sameDay) (prefs[Keys.PLAT_OUT_TOK_TODAY] ?: 0L) else 0L) + outputTokensDelta
            prefs[Keys.PLAT_IN_TOK_MONTH] = (if (sameMonth) (prefs[Keys.PLAT_IN_TOK_MONTH] ?: 0L) else 0L) + inputTokensDelta
            prefs[Keys.PLAT_OUT_TOK_MONTH] = (if (sameMonth) (prefs[Keys.PLAT_OUT_TOK_MONTH] ?: 0L) else 0L) + outputTokensDelta
            prefs[Keys.PLAT_IMG_TODAY] = (if (sameDay) (prefs[Keys.PLAT_IMG_TODAY] ?: 0) else 0) + imagesDelta
            prefs[Keys.PLAT_IMG_MONTH] = (if (sameMonth) (prefs[Keys.PLAT_IMG_MONTH] ?: 0) else 0) + imagesDelta
            prefs[Keys.PLAT_AUDIO_TODAY] = (if (sameDay) (prefs[Keys.PLAT_AUDIO_TODAY] ?: 0) else 0) + audioDelta
            prefs[Keys.PLAT_DOCS_TODAY] = (if (sameDay) (prefs[Keys.PLAT_DOCS_TODAY] ?: 0) else 0) + docsDelta
            prefs[Keys.PLAT_COST_TODAY] = (if (sameDay) (prefs[Keys.PLAT_COST_TODAY] ?: 0.0) else 0.0) + costUsdDelta
            prefs[Keys.PLAT_COST_MONTH] = (if (sameMonth) (prefs[Keys.PLAT_COST_MONTH] ?: 0.0) else 0.0) + costUsdDelta
            prefs[Keys.PLAT_LAST_MODEL] = modelUsed
            prefs[Keys.PLAT_LAST_TOK] = (inputTokensDelta + outputTokensDelta).toInt()
            prefs[Keys.PLAT_DAY_STAMP] = today
            prefs[Keys.PLAT_MONTH_STAMP] = month
        }
    }

    suspend fun resetPlatformUsage() {
        context.novaDataStore.edit { prefs ->
            prefs.remove(Keys.PLAT_REQ_TODAY)
            prefs.remove(Keys.PLAT_REQ_MONTH)
            prefs.remove(Keys.PLAT_IN_TOK_TODAY)
            prefs.remove(Keys.PLAT_OUT_TOK_TODAY)
            prefs.remove(Keys.PLAT_IN_TOK_MONTH)
            prefs.remove(Keys.PLAT_OUT_TOK_MONTH)
            prefs.remove(Keys.PLAT_IMG_TODAY)
            prefs.remove(Keys.PLAT_IMG_MONTH)
            prefs.remove(Keys.PLAT_AUDIO_TODAY)
            prefs.remove(Keys.PLAT_DOCS_TODAY)
            prefs.remove(Keys.PLAT_COST_TODAY)
            prefs.remove(Keys.PLAT_COST_MONTH)
            prefs.remove(Keys.PLAT_LAST_TOK)
        }
    }

    private fun currentDayStamp(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun currentMonthStamp(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
}
