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
    fun `settings store defaults to keyless built-in gemini when key provider has no key`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ApiSettingsStore(context)

        store.save(ApiSettings(activeProvider = AiProviderType.OPENROUTER))
        val reloaded = store.load()

        assertEquals(AiProviderType.BUILT_IN_GEMINI, reloaded.activeProvider)
        assertTrue(reloaded.hasValidKeyOrLocal)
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
