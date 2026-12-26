package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiApiException
import com.example.data.ai.FirebaseAiService
import com.example.data.ai.MultiProviderAiClient
import com.example.data.ai.NetworkStatus
import com.example.data.ai.configureAppCheck
import com.example.data.ai.getAppCheckDiagnostics
import com.example.data.ai.hasFirebaseConfigResources
import com.example.data.ai.isFirebaseInitialized
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.ProviderConfig
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GeminiModesIsolationTest {

    private class FakeFirebaseAiService(
        var failureToThrow: AiApiException? = null,
        var fixedResponse: String = "builtin-ok"
    ) : FirebaseAiService(appContext = null) {
        val calls = AtomicInteger(0)

        private fun handleCall(value: String = fixedResponse): String {
            calls.incrementAndGet()
            failureToThrow?.let { throw it }
            return value
        }

        override suspend fun testConnection(): String = handleCall()

        override suspend fun generateText(
            systemPrompt: String,
            userPrompt: String,
            maxOutputTokens: Int,
            onStreamDelta: (String) -> Unit
        ): String {
            val res = handleCall()
            onStreamDelta(res)
            return res
        }

        override suspend fun chatWithContext(
            systemPrompt: String,
            history: List<Pair<Boolean, String>>,
            userMessage: String,
            maxOutputTokens: Int,
            ultraFast: Boolean,
            onStreamDelta: (String) -> Unit
        ): String {
            val res = handleCall()
            onStreamDelta(res)
            return res
        }

        override suspend fun extractTextFromImage(jpegBytes: ByteArray): String = handleCall("builtin-ocr")

        override suspend fun extractTextFromImagesBatch(pages: List<Pair<Int, ByteArray>>): Map<Int, String> {
            handleCall()
            return pages.associate { (idx, _) -> idx to "builtin-page-$idx" }
        }

        override suspend fun transcribeAudio(
            audioBytes: ByteArray,
            mimeType: String,
            languageName: String,
            startMinute: Int?,
            endMinute: Int?
        ): String = handleCall("builtin-audio")

        override suspend fun transcribeVideoUrl(
            videoUrl: String,
            mimeType: String,
            languageName: String,
            startMinute: Int?,
            endMinute: Int?
        ): String = handleCall("builtin-video")
    }

    private fun startStubGeminiServer(
        statusCode: Int = 200,
        responseText: String = "rest-ok",
        hitCounter: AtomicInteger,
        lastApiKeyHeader: StringBuilder
    ): Pair<HttpServer, String> {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            hitCounter.incrementAndGet()
            lastApiKeyHeader.setLength(0)
            lastApiKeyHeader.append(exchange.requestHeaders.getFirst("x-goog-api-key").orEmpty())
            val body = if (statusCode in 200..299) {
                """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          { "text": "$responseText" }
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent().toByteArray(Charsets.UTF_8)
            } else {
                """{"error":{"code":$statusCode,"message":"rejected"}}""".toByteArray(Charsets.UTF_8)
            }
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(statusCode, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        return server to "http://127.0.0.1:${server.address.port}/v1beta"
    }

    private fun settingsWithBothConfigured(
        activeProvider: AiProviderType,
        geminiBaseUrl: String,
        geminiKey: String = "user-personal-gemini-key"
    ): ApiSettings {
        return ApiSettings(
            activeProvider = activeProvider,
            configs = ApiSettings().configs + (
                AiProviderType.GEMINI to ProviderConfig(
                    apiKey = geminiKey,
                    modelName = "gemini-3.5-flash-lite",
                    baseUrl = geminiBaseUrl
                )
            )
        )
    }

    @Test
    fun `built-in gemini uses Firebase AI Logic exclusively and ignores saved personal key`() = runBlocking {
        val restHits = AtomicInteger(0)
        val headerSeen = StringBuilder()
        val (server, baseUrl) = startStubGeminiServer(hitCounter = restHits, lastApiKeyHeader = headerSeen)
        try {
            val fakeFirebase = FakeFirebaseAiService()
            val client = MultiProviderAiClient(
                networkStatusProvider = { NetworkStatus(isConnected = true) },
                firebaseAiProvider = { fakeFirebase }
            )
            val settings = settingsWithBothConfigured(AiProviderType.BUILT_IN_GEMINI, baseUrl)

            assertEquals("builtin-ok", client.generateText(settings, "sys", "usr"))
            assertEquals("builtin-ok", client.chatWithContext(settings, "sys", emptyList(), "hi"))
            assertEquals("builtin-ocr", client.extractTextFromImage(settings, byteArrayOf(1, 2, 3)))
            assertEquals(
                mapOf(0 to "builtin-page-0", 1 to "builtin-page-1"),
                client.extractTextFromImagesBatch(settings, listOf(0 to byteArrayOf(1), 1 to byteArrayOf(2)))
            )
            assertEquals("builtin-audio", client.transcribeAudio(settings, byteArrayOf(1, 2, 3), "audio/mp4"))
            assertEquals("builtin-video", client.transcribeYouTubeUrl(settings, "https://www.youtube.com/watch?v=dQw4w9WgXcQ"))

            assertEquals(6, fakeFirebase.calls.get())
            assertEquals(0, restHits.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `built-in gemini never falls back to personal gemini key when Firebase fails`() = runBlocking {
        val restHits = AtomicInteger(0)
        val headerSeen = StringBuilder()
        val (server, baseUrl) = startStubGeminiServer(hitCounter = restHits, lastApiKeyHeader = headerSeen)
        try {
            val fakeFirebase = FakeFirebaseAiService(
                failureToThrow = AiApiException("Firebase App Check rejected", httpCode = 403, isQuotaOrAuth = true)
            )
            val client = MultiProviderAiClient(
                networkStatusProvider = { NetworkStatus(isConnected = true) },
                firebaseAiProvider = { fakeFirebase }
            )
            val settings = settingsWithBothConfigured(AiProviderType.BUILT_IN_GEMINI, baseUrl)

            val ops: List<suspend () -> Any> = listOf(
                { client.generateText(settings, "sys", "usr") },
                { client.chatWithContext(settings, "sys", emptyList(), "hi") },
                { client.extractTextFromImage(settings, byteArrayOf(1, 2, 3)) },
                { client.extractTextFromImagesBatch(settings, listOf(0 to byteArrayOf(1), 1 to byteArrayOf(2))) },
                { client.transcribeAudio(settings, byteArrayOf(1, 2, 3), "audio/mp4") },
                { client.transcribeYouTubeUrl(settings, "https://www.youtube.com/watch?v=dQw4w9WgXcQ") }
            )

            ops.forEach { op ->
                try {
                    op()
                    fail("Expected Built-in Gemini exception instead of silent fallback")
                } catch (expected: AiApiException) {
                    assertTrue(expected.message.contains("App Check"))
                }
            }

            assertEquals(6, fakeFirebase.calls.get())
            assertEquals(0, restHits.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `built-in gemini throws context limit for oversized audio instead of borrowing personal key`() = runBlocking {
        val restHits = AtomicInteger(0)
        val headerSeen = StringBuilder()
        val (server, baseUrl) = startStubGeminiServer(hitCounter = restHits, lastApiKeyHeader = headerSeen)
        try {
            val fakeFirebase = FakeFirebaseAiService()
            val client = MultiProviderAiClient(
                networkStatusProvider = { NetworkStatus(isConnected = true) },
                firebaseAiProvider = { fakeFirebase }
            )
            val settings = settingsWithBothConfigured(AiProviderType.BUILT_IN_GEMINI, baseUrl)
            val oversizedAudio = ByteArray(18 * 1024 * 1024)

            try {
                client.transcribeAudio(settings, oversizedAudio, "audio/mp4")
                fail("Expected AiApiException with isContextLimit = true")
            } catch (expected: AiApiException) {
                assertTrue(expected.isContextLimit)
            }
            assertEquals(0, restHits.get())
            assertEquals(0, fakeFirebase.calls.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `personal gemini api key mode executes via REST with user key and never calls built-in firebase`() = runBlocking {
        val restHits = AtomicInteger(0)
        val headerSeen = StringBuilder()
        val batchResponse = "===PAGE_1===\\nFirst\\n===PAGE_2===\\nSecond"
        val (server, baseUrl) = startStubGeminiServer(
            responseText = batchResponse,
            hitCounter = restHits,
            lastApiKeyHeader = headerSeen
        )
        try {
            val fakeFirebase = FakeFirebaseAiService()
            val client = MultiProviderAiClient(
                networkStatusProvider = { NetworkStatus(isConnected = true) },
                firebaseAiProvider = { fakeFirebase }
            )
            val settings = settingsWithBothConfigured(
                activeProvider = AiProviderType.GEMINI,
                geminiBaseUrl = baseUrl,
                geminiKey = "user-own-key-999"
            )

            assertEquals(batchResponse.replace("\\n", "\n"), client.generateText(settings, "sys", "usr"))
            assertEquals(batchResponse.replace("\\n", "\n"), client.chatWithContext(settings, "sys", emptyList(), "hi"))
            assertEquals(batchResponse.replace("\\n", "\n"), client.extractTextFromImage(settings, byteArrayOf(1, 2, 3)))
            val pages = client.extractTextFromImagesBatch(settings, listOf(0 to byteArrayOf(1), 1 to byteArrayOf(2)))
            assertEquals("First", pages[0])
            assertEquals("Second", pages[1])
            assertEquals(batchResponse.replace("\\n", "\n"), client.transcribeAudio(settings, byteArrayOf(1, 2, 3), "audio/mp4"))
            assertEquals(batchResponse.replace("\\n", "\n"), client.transcribeYouTubeUrl(settings, "https://www.youtube.com/watch?v=dQw4w9WgXcQ"))

            assertEquals(6, restHits.get())
            assertEquals("user-own-key-999", headerSeen.toString())
            assertEquals(0, fakeFirebase.calls.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `personal gemini api key never falls back to built-in gemini when key is blank or rejected`() = runBlocking {
        val restHits = AtomicInteger(0)
        val headerSeen = StringBuilder()
        val (server, baseUrl) = startStubGeminiServer(
            statusCode = 403,
            hitCounter = restHits,
            lastApiKeyHeader = headerSeen
        )
        try {
            val fakeFirebase = FakeFirebaseAiService()
            val client = MultiProviderAiClient(
                networkStatusProvider = { NetworkStatus(isConnected = true) },
                firebaseAiProvider = { fakeFirebase }
            )

            val blankKeySettings = settingsWithBothConfigured(
                activeProvider = AiProviderType.GEMINI,
                geminiBaseUrl = baseUrl,
                geminiKey = ""
            )
            try {
                client.generateText(blankKeySettings, "sys", "usr")
                fail("Expected missing key error")
            } catch (expected: AiApiException) {
                assertTrue(expected.isQuotaOrAuth)
            }
            assertEquals(0, fakeFirebase.calls.get())
            assertEquals(0, restHits.get())

            val rejectedKeySettings = settingsWithBothConfigured(
                activeProvider = AiProviderType.GEMINI,
                geminiBaseUrl = baseUrl,
                geminiKey = "bad-key"
            )
            try {
                client.generateText(rejectedKeySettings, "sys", "usr")
                fail("Expected HTTP 403 error")
            } catch (expected: AiApiException) {
                assertEquals(403, expected.httpCode)
            }
            assertEquals(1, restHits.get())
            assertEquals(0, fakeFirebase.calls.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `firebase config and app check initialize automatically without user login or key`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(hasFirebaseConfigResources(context))
        assertTrue(isFirebaseInitialized(context))

        val resourceOptions = com.google.firebase.FirebaseOptions.fromResource(context)
        assertEquals("core-result-386316", resourceOptions?.projectId)
        assertEquals("1:357151637180:android:72eebad8d26cf0b3945ab9", resourceOptions?.applicationId)

        val intent = Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "00000000-0000-0000-0000-000000000001")
        configureAppCheck(context, intent)

        val diag = getAppCheckDiagnostics(context)
        assertTrue(diag.isFirebaseInitialized)
        assertEquals("com.aistudio.mulakhis.kqvtrm", diag.packageName)
        assertTrue(diag.hasRecaptchaKey)
        assertTrue(diag.hasPersistedHarnessToken)
        assertEquals("00000000-0000-0000-0000-000000000001", diag.debugSecret)
    }
}
