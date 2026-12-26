package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.AppFontOption
import com.example.data.model.AppLanguage
import com.example.data.model.GeminiVoice
import com.example.data.model.ProviderConfig
import com.example.data.model.ReadingTheme
import com.example.data.model.SearchApiProvider
import com.example.data.model.SearchSpeedMode
import com.example.data.model.SummaryFontFamily
import com.example.data.model.SummaryFormatConfig
import com.example.data.model.SummaryTextAlign
import com.example.data.model.TtsEngine
import com.example.data.model.TtsSettings

class ApiSettingsStore(
    context: Context,
    private val keyCipher: ApiKeyCipher = AndroidKeystoreApiKeyCipher()
) {
    private val prefs: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): ApiSettings {
        migrateLegacyPlaintextKeysIfNeeded()
        val activeProviderName = prefs.getString(KEY_ACTIVE_PROVIDER, AiProviderType.BUILT_IN_GEMINI.name)
        var activeProvider = runCatching {
            AiProviderType.valueOf(activeProviderName ?: AiProviderType.BUILT_IN_GEMINI.name)
        }.getOrDefault(AiProviderType.BUILT_IN_GEMINI)

        val configs = AiProviderType.entries.associateWith { provider ->
            ProviderConfig(
                apiKey = readApiKey(provider),
                modelName = prefs.getString(keyModel(provider), provider.defaultModel)
                    ?.ifBlank { provider.defaultModel } ?: provider.defaultModel,
                baseUrl = prefs.getString(keyBaseUrl(provider), provider.defaultBaseUrl)
                    ?.ifBlank { provider.defaultBaseUrl } ?: provider.defaultBaseUrl
            )
        }

        // Fresh installs (when KEY_ACTIVE_PROVIDER is unset) default to BUILT_IN_GEMINI above.
        // Once the user explicitly picks a provider (e.g., GEMINI API Key), preserve that choice strictly.

        val langCode = prefs.getString(KEY_APP_LANGUAGE, AppLanguage.AR.name)
        val appLanguage = runCatching {
            AppLanguage.valueOf(langCode ?: AppLanguage.AR.name)
        }.getOrDefault(AppLanguage.AR)

        val readingTheme = runCatching {
            ReadingTheme.valueOf(prefs.getString(KEY_READING_THEME, ReadingTheme.DARK.name) ?: ReadingTheme.DARK.name)
        }.getOrDefault(ReadingTheme.DARK)
        val fontFamily = runCatching {
            SummaryFontFamily.valueOf(prefs.getString(KEY_SUMMARY_FONT_FAMILY, SummaryFontFamily.SANS.name) ?: SummaryFontFamily.SANS.name)
        }.getOrDefault(SummaryFontFamily.SANS)
        val savedFontOptionName = prefs.getString(KEY_FONT_OPTION, null)
        val fontOption = if (savedFontOptionName != null) {
            runCatching { AppFontOption.valueOf(savedFontOptionName) }.getOrDefault(AppFontOption.IBM_PLEX_ARABIC)
        } else {
            when (fontFamily) {
                SummaryFontFamily.SANS -> AppFontOption.IBM_PLEX_ARABIC
                SummaryFontFamily.SERIF -> AppFontOption.AMIRI
                SummaryFontFamily.MONO -> AppFontOption.JETBRAINS_MONO
            }
        }
        val textAlign = runCatching {
            SummaryTextAlign.valueOf(prefs.getString(KEY_SUMMARY_TEXT_ALIGN, SummaryTextAlign.START.name) ?: SummaryTextAlign.START.name)
        }.getOrDefault(SummaryTextAlign.START)

        val formatConfig = SummaryFormatConfig(
            readingTheme = readingTheme,
            fontFamily = fontFamily,
            fontOption = fontOption,
            appFontScale = prefs.getFloat(KEY_APP_FONT_SCALE, 1.0f).coerceIn(0.85f, 1.40f),
            lineSpacingMultiplier = prefs.getFloat(KEY_LINE_SPACING, 1.68f).coerceIn(1.35f, 2.2f),
            paragraphSpacingDp = prefs.getInt(KEY_PARAGRAPH_SPACING, 10).coerceIn(6, 20),
            textAlignment = textAlign,
            contentPaddingDp = prefs.getInt(KEY_CONTENT_PADDING, 18).coerceIn(10, 28),
            showSectionDividers = prefs.getBoolean(KEY_SECTION_DIVIDERS, false),
            nightDimLevel = prefs.getFloat(KEY_NIGHT_DIM_LEVEL, 0f).coerceIn(0f, 0.45f)
        )

        val ttsEngine = runCatching {
            TtsEngine.valueOf(prefs.getString(KEY_TTS_ENGINE, TtsEngine.GEMINI_AI.name) ?: TtsEngine.GEMINI_AI.name)
        }.getOrDefault(TtsEngine.GEMINI_AI)
        val ttsVoice = runCatching {
            GeminiVoice.valueOf(prefs.getString(KEY_TTS_VOICE, GeminiVoice.KORE.name) ?: GeminiVoice.KORE.name)
        }.getOrDefault(GeminiVoice.KORE)
        val ttsSettings = TtsSettings(
            engine = ttsEngine,
            voice = ttsVoice,
            speed = prefs.getFloat(KEY_TTS_SPEED, 1.0f).coerceIn(0.25f, 5.0f)
        )

        val searchSpeedMode = runCatching {
            SearchSpeedMode.valueOf(
                prefs.getString(KEY_SEARCH_SPEED_MODE, SearchSpeedMode.FAST.name)
                    ?: SearchSpeedMode.FAST.name
            )
        }.getOrDefault(SearchSpeedMode.FAST)

        val searchApiProvider = runCatching {
            SearchApiProvider.valueOf(
                prefs.getString(KEY_SEARCH_API_PROVIDER, SearchApiProvider.AUTO_FREE.name)
                    ?: SearchApiProvider.AUTO_FREE.name
            )
        }.getOrDefault(SearchApiProvider.AUTO_FREE)
        val encSearchKey = prefs.getString(KEY_ENC_SEARCH_API_KEY, null).orEmpty()
        val searchApiKey = if (encSearchKey.isNotBlank() && keyCipher.isEncryptedPayload(encSearchKey)) {
            runCatching { keyCipher.decrypt(encSearchKey) }.getOrDefault("")
        } else {
            ""
        }
        val notebookPersona = runCatching {
            com.example.data.model.NotebookPersona.valueOf(
                prefs.getString(KEY_NOTEBOOK_PERSONA, com.example.data.model.NotebookPersona.STANDARD.name)
                    ?: com.example.data.model.NotebookPersona.STANDARD.name
            )
        }.getOrDefault(com.example.data.model.NotebookPersona.STANDARD)
        val chatSpeedMode = runCatching {
            com.example.data.model.ChatSpeedMode.valueOf(
                prefs.getString(KEY_CHAT_SPEED_MODE, com.example.data.model.ChatSpeedMode.AUTO.name)
                    ?: com.example.data.model.ChatSpeedMode.AUTO.name
            )
        }.getOrDefault(com.example.data.model.ChatSpeedMode.AUTO)

        return ApiSettings(
            activeProvider = activeProvider,
            configs = configs,
            maxChunkWords = prefs.getInt(KEY_MAX_CHUNK_WORDS, 2200).coerceIn(1000, 25000),
            delayBetweenRequestsSec = prefs.getInt(KEY_DELAY_SEC, 0).coerceIn(0, 30),
            summaryFontSizeSp = prefs.getFloat(KEY_FONT_SIZE, 15.5f).coerceIn(12f, 30f),
            appLanguage = appLanguage,
            formatConfig = formatConfig,
            ttsSettings = ttsSettings,
            searchSpeedMode = searchSpeedMode,
            biometricLockEnabled = prefs.getBoolean(KEY_BIOMETRIC_LOCK_ENABLED, false),
            autoFallbackEnabled = prefs.getBoolean(KEY_AUTO_FALLBACK_ENABLED, false),
            searchApiProvider = searchApiProvider,
            searchApiKey = searchApiKey,
            notebookPersona = notebookPersona,
            chatSpeedMode = chatSpeedMode
        )
    }

    fun save(settings: ApiSettings) {
        val editor = prefs.edit()
        editor.putString(KEY_ACTIVE_PROVIDER, settings.activeProvider.name)
        settings.configs.forEach { (provider, config) ->
            val trimmedKey = config.apiKey.trim()
            if (trimmedKey.isEmpty()) {
                editor.remove(keyEncryptedApiKey(provider))
                editor.remove(keyApiKey(provider))
            } else {
                val encrypted = runCatching { keyCipher.encrypt(trimmedKey) }.getOrNull()
                if (!encrypted.isNullOrBlank()) {
                    editor.putString(keyEncryptedApiKey(provider), encrypted)
                    editor.remove(keyApiKey(provider))
                }
            }
            editor.putString(keyModel(provider), config.modelName.trim())
            editor.putString(keyBaseUrl(provider), config.baseUrl.trim())
        }
        editor.putInt(KEY_MAX_CHUNK_WORDS, settings.maxChunkWords)
        editor.putInt(KEY_DELAY_SEC, settings.delayBetweenRequestsSec)
        editor.putFloat(KEY_FONT_SIZE, settings.summaryFontSizeSp)
        editor.putString(KEY_APP_LANGUAGE, settings.appLanguage.name)
        editor.putString(KEY_READING_THEME, settings.formatConfig.readingTheme.name)
        editor.putString(KEY_SUMMARY_FONT_FAMILY, settings.formatConfig.fontOption.legacyFamily.name)
        editor.putString(KEY_FONT_OPTION, settings.formatConfig.fontOption.name)
        editor.putFloat(KEY_APP_FONT_SCALE, settings.formatConfig.appFontScale.coerceIn(0.85f, 1.40f))
        editor.putFloat(KEY_LINE_SPACING, settings.formatConfig.lineSpacingMultiplier)
        editor.putInt(KEY_PARAGRAPH_SPACING, settings.formatConfig.paragraphSpacingDp)
        editor.putString(KEY_SUMMARY_TEXT_ALIGN, settings.formatConfig.textAlignment.name)
        editor.putInt(KEY_CONTENT_PADDING, settings.formatConfig.contentPaddingDp)
        editor.putBoolean(KEY_SECTION_DIVIDERS, settings.formatConfig.showSectionDividers)
        editor.putFloat(KEY_NIGHT_DIM_LEVEL, settings.formatConfig.nightDimLevel)
        editor.putString(KEY_TTS_ENGINE, settings.ttsSettings.engine.name)
        editor.putString(KEY_TTS_VOICE, settings.ttsSettings.voice.name)
        editor.putFloat(KEY_TTS_SPEED, settings.ttsSettings.speed.coerceIn(0.25f, 5.0f))
        editor.putString(KEY_SEARCH_SPEED_MODE, settings.searchSpeedMode.name)
        editor.putBoolean(KEY_BIOMETRIC_LOCK_ENABLED, settings.biometricLockEnabled)
        editor.putBoolean(KEY_AUTO_FALLBACK_ENABLED, settings.autoFallbackEnabled)
        editor.putString(KEY_SEARCH_API_PROVIDER, settings.searchApiProvider.name)
        editor.putString(KEY_NOTEBOOK_PERSONA, settings.notebookPersona.name)
        editor.putString(KEY_CHAT_SPEED_MODE, settings.chatSpeedMode.name)
        val trimmedSearchKey = settings.searchApiKey.trim()
        if (trimmedSearchKey.isEmpty()) {
            editor.remove(KEY_ENC_SEARCH_API_KEY)
        } else {
            val encSearch = runCatching { keyCipher.encrypt(trimmedSearchKey) }.getOrNull()
            if (!encSearch.isNullOrBlank()) {
                editor.putString(KEY_ENC_SEARCH_API_KEY, encSearch)
            }
        }
        editor.apply()
    }

    fun clearAllKeys() {
        prefs.edit().apply {
            AiProviderType.entries.forEach { provider ->
                remove(keyEncryptedApiKey(provider))
                remove(keyApiKey(provider))
            }
            remove(KEY_ENC_SEARCH_API_KEY)
            apply()
        }
    }

    private fun readApiKey(provider: AiProviderType): String {
        val encValue = prefs.getString(keyEncryptedApiKey(provider), null).orEmpty()
        if (encValue.isNotBlank() && keyCipher.isEncryptedPayload(encValue)) {
            return runCatching { keyCipher.decrypt(encValue) }.getOrDefault("")
        }
        return ""
    }

    private fun migrateLegacyPlaintextKeysIfNeeded() {
        val editor = prefs.edit()
        var hasChanges = false
        AiProviderType.entries.forEach { provider ->
            val legacyKey = keyApiKey(provider)
            if (!prefs.contains(legacyKey)) return@forEach
            val rawLegacy = prefs.getString(legacyKey, null)?.trim().orEmpty()
            val encKey = keyEncryptedApiKey(provider)
            if (rawLegacy.isEmpty()) {
                editor.remove(legacyKey)
                hasChanges = true
                return@forEach
            }
            val existingEnc = prefs.getString(encKey, null).orEmpty()
            if (existingEnc.isBlank()) {
                val encrypted = runCatching { keyCipher.encrypt(rawLegacy) }.getOrNull()
                if (!encrypted.isNullOrBlank()) {
                    editor.putString(encKey, encrypted)
                    editor.remove(legacyKey)
                    hasChanges = true
                }
            } else {
                editor.remove(legacyKey)
                hasChanges = true
            }
        }
        if (hasChanges) {
            editor.commit()
        }
    }

    private fun keyEncryptedApiKey(p: AiProviderType) = "enc_api_key_${p.name}"
    private fun keyApiKey(p: AiProviderType) = "api_key_${p.name}"
    private fun keyModel(p: AiProviderType) = "model_${p.name}"
    private fun keyBaseUrl(p: AiProviderType) = "base_url_${p.name}"

    companion object {
        const val PREFS_NAME = "mulakhis_api_prefs"
        private const val KEY_ACTIVE_PROVIDER = "active_provider"
        private const val KEY_MAX_CHUNK_WORDS = "max_chunk_words"
        private const val KEY_DELAY_SEC = "delay_between_requests_sec"
        private const val KEY_FONT_SIZE = "summary_font_size_sp"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_READING_THEME = "reading_theme"
        private const val KEY_SUMMARY_FONT_FAMILY = "summary_font_family"
        private const val KEY_FONT_OPTION = "summary_font_option"
        private const val KEY_APP_FONT_SCALE = "app_font_scale"
        private const val KEY_LINE_SPACING = "summary_line_spacing"
        private const val KEY_PARAGRAPH_SPACING = "summary_paragraph_spacing"
        private const val KEY_SUMMARY_TEXT_ALIGN = "summary_text_align"
        private const val KEY_CONTENT_PADDING = "summary_content_padding"
        private const val KEY_SECTION_DIVIDERS = "summary_section_dividers"
        private const val KEY_NIGHT_DIM_LEVEL = "summary_night_dim_level"
        private const val KEY_TTS_ENGINE = "tts_engine"
        private const val KEY_TTS_VOICE = "tts_voice"
        private const val KEY_TTS_SPEED = "tts_speed"
        private const val KEY_SEARCH_SPEED_MODE = "search_speed_mode"
        private const val KEY_BIOMETRIC_LOCK_ENABLED = "biometric_lock_enabled"
        private const val KEY_AUTO_FALLBACK_ENABLED = "auto_fallback_enabled"
        private const val KEY_SEARCH_API_PROVIDER = "search_api_provider"
        private const val KEY_ENC_SEARCH_API_KEY = "enc_search_api_key"
        private const val KEY_NOTEBOOK_PERSONA = "notebook_persona"
        private const val KEY_CHAT_SPEED_MODE = "chat_speed_mode"
    }
}
