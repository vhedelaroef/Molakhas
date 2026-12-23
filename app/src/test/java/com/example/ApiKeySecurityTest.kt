package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ApiSettingsStore
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.ProviderConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ApiKeySecurityTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(ApiSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun legacy_plaintext_keys_are_migrated_to_encrypted_storage_and_scrubbed() {
        val prefs = context.getSharedPreferences(ApiSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        val legacyGeminiKey = "AIzaTestLegacySecret12345"
        val legacyDeepSeekKey = "sk-legacy-deepseek-secret-987"
        prefs.edit()
            .putString("api_key_${AiProviderType.GEMINI.name}", legacyGeminiKey)
            .putString("api_key_${AiProviderType.DEEPSEEK.name}", legacyDeepSeekKey)
            .putString("active_provider", AiProviderType.GEMINI.name)
            .commit()

        val store = ApiSettingsStore(context)
        val loaded = store.load()

        assertEquals(legacyGeminiKey, loaded.configs[AiProviderType.GEMINI]?.apiKey)
        assertEquals(legacyDeepSeekKey, loaded.configs[AiProviderType.DEEPSEEK]?.apiKey)

        // Plaintext keys must have been scrubbed from SharedPreferences
        assertNull(prefs.getString("api_key_${AiProviderType.GEMINI.name}", null))
        assertNull(prefs.getString("api_key_${AiProviderType.DEEPSEEK.name}", null))

        // Encrypted blobs must be present and must never contain raw key text
        val encGemini = prefs.getString("enc_api_key_${AiProviderType.GEMINI.name}", null)
        val encDeepSeek = prefs.getString("enc_api_key_${AiProviderType.DEEPSEEK.name}", null)
        assertTrue(encGemini != null && encGemini.startsWith("enc_v1:"))
        assertTrue(encDeepSeek != null && encDeepSeek.startsWith("enc_v1:"))
        assertFalse(encGemini!!.contains(legacyGeminiKey))
        assertFalse(encDeepSeek!!.contains(legacyDeepSeekKey))

        // Subsequent loads must preserve keys across app restarts
        val reloaded = ApiSettingsStore(context).load()
        assertEquals(legacyGeminiKey, reloaded.configs[AiProviderType.GEMINI]?.apiKey)
        assertEquals(legacyDeepSeekKey, reloaded.configs[AiProviderType.DEEPSEEK]?.apiKey)
    }

    @Test
    fun saving_and_clearing_keys_encrypts_at_rest_and_wipes_all_entries() {
        val store = ApiSettingsStore(context)
        val prefs = context.getSharedPreferences(ApiSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        val openRouterSecret = "sk-or-secret-abcdef123456"

        val updatedSettings = ApiSettings(
            activeProvider = AiProviderType.OPENROUTER,
            configs = mapOf(
                AiProviderType.OPENROUTER to ProviderConfig(apiKey = openRouterSecret, modelName = "google/gemma-3-27b-it:free")
            )
        )
        store.save(updatedSettings)

        assertNull(prefs.getString("api_key_${AiProviderType.OPENROUTER.name}", null))
        val storedCipher = prefs.getString("enc_api_key_${AiProviderType.OPENROUTER.name}", null)
        assertTrue(storedCipher != null && storedCipher.startsWith("enc_v1:"))
        assertFalse(storedCipher!!.contains(openRouterSecret))

        val loaded = store.load()
        assertEquals(openRouterSecret, loaded.configs[AiProviderType.OPENROUTER]?.apiKey)

        store.clearAllKeys()
        val afterClear = store.load()
        assertEquals("", afterClear.configs[AiProviderType.OPENROUTER]?.apiKey)
        assertNull(prefs.getString("enc_api_key_${AiProviderType.OPENROUTER.name}", null))
        assertNull(prefs.getString("api_key_${AiProviderType.OPENROUTER.name}", null))
    }
}
