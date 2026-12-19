package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.AppLanguage
import com.example.data.model.ProviderConfig

class ApiSettingsStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): ApiSettings {
        val activeProviderName = prefs.getString(KEY_ACTIVE_PROVIDER, AiProviderType.BUILT_IN_GEMINI.name)
        var activeProvider = runCatching {
            AiProviderType.valueOf(activeProviderName ?: AiProviderType.BUILT_IN_GEMINI.name)
        }.getOrDefault(AiProviderType.BUILT_IN_GEMINI)

        // If user previously failed with an empty manual Gemini key, switch smoothly to built-in keyless Gemini.
        val savedGeminiKey = prefs.getString(keyApiKey(AiProviderType.GEMINI), "").orEmpty()
        if (activeProvider == AiProviderType.GEMINI && savedGeminiKey.isBlank()) {
            activeProvider = AiProviderType.BUILT_IN_GEMINI
        }

        val configs = AiProviderType.entries.associateWith { provider ->
            ProviderConfig(
                apiKey = prefs.getString(keyApiKey(provider), "") ?: "",
                modelName = prefs.getString(keyModel(provider), provider.defaultModel)
                    ?.ifBlank { provider.defaultModel } ?: provider.defaultModel,
                baseUrl = prefs.getString(keyBaseUrl(provider), provider.defaultBaseUrl)
                    ?.ifBlank { provider.defaultBaseUrl } ?: provider.defaultBaseUrl
            )
        }

        val langCode = prefs.getString(KEY_APP_LANGUAGE, AppLanguage.AR.name)
        val appLanguage = runCatching {
            AppLanguage.valueOf(langCode ?: AppLanguage.AR.name)
        }.getOrDefault(AppLanguage.AR)

        return ApiSettings(
            activeProvider = activeProvider,
            configs = configs,
            maxChunkWords = prefs.getInt(KEY_MAX_CHUNK_WORDS, 2200).coerceIn(1000, 25000),
            delayBetweenRequestsSec = prefs.getInt(KEY_DELAY_SEC, 0).coerceIn(0, 30),
            summaryFontSizeSp = prefs.getFloat(KEY_FONT_SIZE, 15.5f).coerceIn(13f, 22f),
            appLanguage = appLanguage
        )
    }

    fun save(settings: ApiSettings) {
        prefs.edit().apply {
            putString(KEY_ACTIVE_PROVIDER, settings.activeProvider.name)
            settings.configs.forEach { (provider, config) ->
                putString(keyApiKey(provider), config.apiKey.trim())
                putString(keyModel(provider), config.modelName.trim())
                putString(keyBaseUrl(provider), config.baseUrl.trim())
            }
            putInt(KEY_MAX_CHUNK_WORDS, settings.maxChunkWords)
            putInt(KEY_DELAY_SEC, settings.delayBetweenRequestsSec)
            putFloat(KEY_FONT_SIZE, settings.summaryFontSizeSp)
            putString(KEY_APP_LANGUAGE, settings.appLanguage.name)
            apply()
        }
    }

    fun clearAllKeys() {
        prefs.edit().apply {
            AiProviderType.entries.forEach { provider ->
                putString(keyApiKey(provider), "")
            }
            apply()
        }
    }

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
    }
}
