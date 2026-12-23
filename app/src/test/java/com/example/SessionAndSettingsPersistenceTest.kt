package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ApiSettingsStore
import com.example.data.local.AuthSessionStore
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.ProviderConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SessionAndSettingsPersistenceTest {

    @Test
    fun `settings store defaults to built-in gemini on fresh install`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ApiSettingsStore(context)
        store.clearAllKeys()

        val initial = store.load()

        assertEquals(AiProviderType.BUILT_IN_GEMINI, initial.activeProvider)
        assertTrue(initial.hasValidKeyOrLocal)
        assertEquals("", initial.effectiveApiKey)
    }

    @Test
    fun `settings store preserves explicit key provider selection even without api key`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ApiSettingsStore(context)

        store.save(ApiSettings(activeProvider = AiProviderType.GEMINI))
        val reloadedGemini = store.load()
        assertEquals(AiProviderType.GEMINI, reloadedGemini.activeProvider)
        assertFalse(reloadedGemini.hasValidKeyOrLocal)

        store.save(ApiSettings(activeProvider = AiProviderType.OPENROUTER))
        val reloadedOpenRouter = store.load()
        assertEquals(AiProviderType.OPENROUTER, reloadedOpenRouter.activeProvider)
        assertFalse(reloadedOpenRouter.hasValidKeyOrLocal)
    }

    @Test
    fun `gemini api key config stays independent from built-in gemini selection`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ApiSettingsStore(context)
        val updatedConfigs = ApiSettings().configs + (
            AiProviderType.GEMINI to ProviderConfig(
                apiKey = "AIzaTestPersonalKey123",
                modelName = "gemini-3.8-flash",
                baseUrl = AiProviderType.GEMINI.defaultBaseUrl
            )
        )

        store.save(
            ApiSettings(
                activeProvider = AiProviderType.BUILT_IN_GEMINI,
                configs = updatedConfigs
            )
        )

        val reloaded = store.load()
        assertEquals(AiProviderType.BUILT_IN_GEMINI, reloaded.activeProvider)
        assertEquals("", reloaded.effectiveApiKey)
        assertEquals("AIzaTestPersonalKey123", reloaded.configs[AiProviderType.GEMINI]?.apiKey)
        assertEquals("gemini-3.8-flash", reloaded.configs[AiProviderType.GEMINI]?.modelName)
    }

    @Test
    fun `settings store preserves local custom endpoint without key`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ApiSettingsStore(context)
        val defaultConfigs = ApiSettings().configs
        store.save(
            ApiSettings(
                activeProvider = AiProviderType.CUSTOM,
                configs = defaultConfigs + (
                    AiProviderType.CUSTOM to ProviderConfig(
                        apiKey = "",
                        modelName = "llama3",
                        baseUrl = "http://127.0.0.1:11434/v1"
                    )
                )
            )
        )

        val reloaded = store.load()
        assertEquals(AiProviderType.CUSTOM, reloaded.activeProvider)
        assertTrue(reloaded.hasValidKeyOrLocal)
    }

    @Test
    fun `auth session store persists restorable session until explicit sign out`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AuthSessionStore(context)

        assertFalse(store.hasRestorableSession())

        // Simulate saved session via SharedPreferences contract
        val prefs = context.getSharedPreferences(AuthSessionStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("uid", "user-123")
            .putString("email", "reader@example.com")
            .putString("display_name", "Reader")
            .putBoolean("explicitly_signed_out", false)
            .commit()

        assertTrue(store.hasRestorableSession())
        assertFalse(store.wasExplicitlySignedOut())
        assertEquals("reader@example.com", store.load().email)

        store.markExplicitSignOut()
        assertFalse(store.hasRestorableSession())
        assertTrue(store.wasExplicitlySignedOut())
    }
}
