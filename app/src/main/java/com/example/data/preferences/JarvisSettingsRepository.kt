package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_settings")

enum class LanguageMode(val label: String, val speechLocale: String) {
    AUTO_TANGLISH("Auto (EN / TA / Tanglish)", "en-IN"),
    ENGLISH_IN("English (India)", "en-IN"),
    TAMIL_IN("Tamil (தமிழ்)", "ta-IN")
}

enum class PersonalityTone(val label: String, val description: String) {
    WITTY_BUTLER("Witty Butler", "Loyal, crisp, subtle dry wit"),
    FRIENDLY_BUDDY("Friendly Buddy", "Warm Tanglish companion"),
    FORMAL_PRO("Formal Pro", "Direct, concise, executive")
}

enum class AiProvider(val label: String) {
    GEMINI("Google Gemini API"),
    OPENAI_COMPATIBLE("OpenAI-Compatible Endpoint"),
    OFFLINE_ONLY("Offline Core Only")
}

enum class HudThemeAccent(val label: String) {
    ARC_CYAN("Arc Cyan"),
    STARK_GOLD("Stark Gold"),
    EMERALD_MATRIX("Emerald Matrix"),
    CRIMSON_CORE("Crimson Core")
}

data class JarvisSettings(
    val assistantName: String = "Jarvis",
    val aliases: List<String> = listOf("Friday"),
    val userName: String = "Boss",
    val personalityTone: PersonalityTone = PersonalityTone.WITTY_BUTLER,
    val languageMode: LanguageMode = LanguageMode.AUTO_TANGLISH,
    val wakeWordEnabled: Boolean = false,
    val wakeWordSensitivity: Float = 0.65f,
    val continuousMode: Boolean = false,
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val aiProvider: AiProvider = AiProvider.GEMINI,
    val geminiModel: String = "gemini-2.5-flash",
    val openAiBaseUrl: String = "https://api.openai.com/v1",
    val openAiModel: String = "gpt-4o-mini",
    val themeAccent: HudThemeAccent = HudThemeAccent.ARC_CYAN,
    val onboardingCompleted: Boolean = false,
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val dailyApiCalls: Int = 0,
    val dailyApiLimit: Int = 100
) {
    val wakePhrase: String
        get() = "Hey $assistantName"

    val allTriggerNames: List<String>
        get() = (listOf(assistantName) + aliases).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}

class JarvisSettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.jarvisDataStore

    val settingsFlow: Flow<JarvisSettings> = dataStore.data.map { prefs ->
        val rawAliases = prefs[Keys.ALIASES] ?: "Friday"
        val parsedAliases = rawAliases.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        JarvisSettings(
            assistantName = prefs[Keys.ASSISTANT_NAME]?.takeIf { it.isNotBlank() } ?: "Jarvis",
            aliases = parsedAliases,
            userName = prefs[Keys.USER_NAME]?.takeIf { it.isNotBlank() } ?: "Boss",
            personalityTone = enumValueOrDefault(prefs[Keys.PERSONALITY_TONE], PersonalityTone.WITTY_BUTLER),
            languageMode = enumValueOrDefault(prefs[Keys.LANGUAGE_MODE], LanguageMode.AUTO_TANGLISH),
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            wakeWordSensitivity = prefs[Keys.WAKE_WORD_SENSITIVITY] ?: 0.65f,
            continuousMode = prefs[Keys.CONTINUOUS_MODE] ?: false,
            voiceSpeed = prefs[Keys.VOICE_SPEED] ?: 1.0f,
            voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.0f,
            aiProvider = enumValueOrDefault(prefs[Keys.AI_PROVIDER], AiProvider.GEMINI),
            geminiModel = prefs[Keys.GEMINI_MODEL]?.takeIf { it.isNotBlank() } ?: "gemini-2.5-flash",
            openAiBaseUrl = prefs[Keys.OPENAI_BASE_URL]?.takeIf { it.isNotBlank() } ?: "https://api.openai.com/v1",
            openAiModel = prefs[Keys.OPENAI_MODEL]?.takeIf { it.isNotBlank() } ?: "gpt-4o-mini",
            themeAccent = enumValueOrDefault(prefs[Keys.THEME_ACCENT], HudThemeAccent.ARC_CYAN),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            emergencyContactName = prefs[Keys.EMERGENCY_NAME] ?: "",
            emergencyContactPhone = prefs[Keys.EMERGENCY_PHONE] ?: "",
            dailyApiCalls = prefs[Keys.DAILY_API_CALLS] ?: 0,
            dailyApiLimit = prefs[Keys.DAILY_API_LIMIT] ?: 100
        )
    }

    suspend fun setAssistantName(name: String) {
        val cleaned = name.trim().take(24)
        if (cleaned.isNotEmpty()) {
            dataStore.edit { it[Keys.ASSISTANT_NAME] = cleaned }
        }
    }

    suspend fun setAliases(aliasesCsv: String) {
        dataStore.edit { it[Keys.ALIASES] = aliasesCsv.trim() }
    }

    suspend fun setUserName(name: String) {
        val cleaned = name.trim().take(24)
        if (cleaned.isNotEmpty()) {
            dataStore.edit { it[Keys.USER_NAME] = cleaned }
        }
    }

    suspend fun setPersonalityTone(tone: PersonalityTone) {
        dataStore.edit { it[Keys.PERSONALITY_TONE] = tone.name }
    }

    suspend fun setLanguageMode(mode: LanguageMode) {
        dataStore.edit { it[Keys.LANGUAGE_MODE] = mode.name }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setWakeWordSensitivity(sensitivity: Float) {
        dataStore.edit { it[Keys.WAKE_WORD_SENSITIVITY] = sensitivity.coerceIn(0.2f, 1.0f) }
    }

    suspend fun setContinuousMode(enabled: Boolean) {
        dataStore.edit { it[Keys.CONTINUOUS_MODE] = enabled }
    }

    suspend fun setVoiceSpeed(speed: Float) {
        dataStore.edit { it[Keys.VOICE_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setVoicePitch(pitch: Float) {
        dataStore.edit { it[Keys.VOICE_PITCH] = pitch.coerceIn(0.5f, 1.8f) }
    }

    suspend fun setAiProvider(provider: AiProvider) {
        dataStore.edit { it[Keys.AI_PROVIDER] = provider.name }
    }

    suspend fun setGeminiModel(model: String) {
        dataStore.edit { it[Keys.GEMINI_MODEL] = model.trim() }
    }

    suspend fun setOpenAiConfig(baseUrl: String, model: String) {
        dataStore.edit {
            it[Keys.OPENAI_BASE_URL] = baseUrl.trim()
            it[Keys.OPENAI_MODEL] = model.trim()
        }
    }

    suspend fun setThemeAccent(accent: HudThemeAccent) {
        dataStore.edit { it[Keys.THEME_ACCENT] = accent.name }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setEmergencyContact(name: String, phone: String) {
        dataStore.edit {
            it[Keys.EMERGENCY_NAME] = name.trim()
            it[Keys.EMERGENCY_PHONE] = phone.trim()
        }
    }

    suspend fun incrementDailyApiCalls() {
        dataStore.edit { prefs ->
            prefs[Keys.DAILY_API_CALLS] = (prefs[Keys.DAILY_API_CALLS] ?: 0) + 1
        }
    }

    suspend fun setDailyApiLimit(limit: Int) {
        dataStore.edit { it[Keys.DAILY_API_LIMIT] = limit.coerceIn(10, 5000) }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    private object Keys {
        val ASSISTANT_NAME = stringPreferencesKey("assistant_name")
        val ALIASES = stringPreferencesKey("aliases")
        val USER_NAME = stringPreferencesKey("user_name")
        val PERSONALITY_TONE = stringPreferencesKey("personality_tone")
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_SENSITIVITY = floatPreferencesKey("wake_word_sensitivity")
        val CONTINUOUS_MODE = booleanPreferencesKey("continuous_mode")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val OPENAI_BASE_URL = stringPreferencesKey("openai_base_url")
        val OPENAI_MODEL = stringPreferencesKey("openai_model")
        val THEME_ACCENT = stringPreferencesKey("theme_accent")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val EMERGENCY_NAME = stringPreferencesKey("emergency_name")
        val EMERGENCY_PHONE = stringPreferencesKey("emergency_phone")
        val DAILY_API_CALLS = intPreferencesKey("daily_api_calls")
        val DAILY_API_LIMIT = intPreferencesKey("daily_api_limit")
    }
}
