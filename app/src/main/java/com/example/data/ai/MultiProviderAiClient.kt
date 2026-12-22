package com.example.data.ai

import android.content.Context
import android.util.Base64
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.ConnectionTestState
import com.example.ui.i18n.stringsFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.EOFException
import java.io.IOException
import java.net.ProtocolException
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

class AiApiException(
    override val message: String,
    val httpCode: Int? = null,
    val isRateLimit: Boolean = false,
    val isContextLimit: Boolean = false,
    val isQuotaOrAuth: Boolean = false
) : IOException(message)

class MultiProviderAiClient(
    appContext: Context? = null,
    private val networkStatusProvider: () -> NetworkStatus = { NetworkStatus(isConnected = true) }
) {

    private val firebaseAi = FirebaseAiService(appContext)

    private val sharedPool = ConnectionPool(5, 5, TimeUnit.MINUTES)

    private val client = OkHttpClient.Builder()
        .connectionPool(sharedPool)
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .retryOnConnectionFailure(true)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    // Secondary HTTP/1.1-only client used automatically if carrier/router firewalls stall HTTP/2 or TLS ALPN
    private val http1FallbackClient = OkHttpClient.Builder()
        .connectionPool(sharedPool)
        .protocols(listOf(Protocol.HTTP_1_1))
        .retryOnConnectionFailure(true)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    // Dedicated faster client for interactive chat replies
    private val chatClient = OkHttpClient.Builder()
        .connectionPool(sharedPool)
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .retryOnConnectionFailure(true)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val chatHttp1FallbackClient = OkHttpClient.Builder()
        .connectionPool(sharedPool)
        .protocols(listOf(Protocol.HTTP_1_1))
        .retryOnConnectionFailure(true)
        .connectTimeout(14, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun ensureNetworkAvailable() {
        val status = networkStatusProvider()
        if (!status.isConnected) {
            throw AiApiException(
                "لا يوجد اتصال بالإنترنت حالياً على الجهاز. تأكد من تشغيل Wi-Fi أو بيانات الهاتف ثم أعد المحاولة."
            )
        }
    }

    private fun shouldTryFallbackProvider(error: AiApiException): Boolean {
        if (error.isQuotaOrAuth || error.isRateLimit) return true
        val msg = error.message
        return msg.contains("App Check", ignoreCase = true) ||
            msg.contains("403") ||
            msg.contains("جدار الحماية") ||
            msg.contains("firewall", ignoreCase = true) ||
            msg.contains("SSL", ignoreCase = true)
    }

    suspend fun testConnection(settings: ApiSettings): ConnectionTestState = withContext(Dispatchers.IO) {
        val s = stringsFor(settings.appLanguage)
        if (!settings.hasValidKeyOrLocal) {
            return@withContext ConnectionTestState.Error(s.connMissingKeyError)
        }
        val net = networkStatusProvider()
        if (!net.isConnected) {
            return@withContext ConnectionTestState.Error(s.connNoInternetError)
        }
        val start = System.currentTimeMillis()
        try {
            val reply = if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
                firebaseAi.testConnection()
            } else {
                generateText(
                    settings = settings,
                    systemPrompt = "Reply with one short word only.",
                    userPrompt = "Say: connected",
                    maxOutputTokens = 1024
                )
            }
            val latency = System.currentTimeMillis() - start
            val preview = reply.trim().take(30).ifEmpty { s.connReplyFallback }
            val modelLabel = if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
                "gemini-3.5-flash-lite / gemini-4-hydrogen"
            } else {
                settings.effectiveModel
            }
            ConnectionTestState.Success(
                message = s.connSuccessMsg(modelLabel, preview),
                latencyMs = latency
            )
        } catch (e: AiApiException) {
            ConnectionTestState.Error(
                message = e.message,
                isRateLimitOrQuota = e.isRateLimit || e.isQuotaOrAuth
            )
        } catch (e: Exception) {
            ConnectionTestState.Error(
                s.connFailPrefix(e.localizedMessage ?: "unexpected error")
            )
        }
    }

    private fun findSavedFallbackProvider(
        settings: ApiSettings,
        requireVision: Boolean = false
    ): AiProviderType? {
        val candidates = listOf(
            AiProviderType.GEMINI,
            AiProviderType.OPENROUTER,
            AiProviderType.DEEPSEEK,
            AiProviderType.CUSTOM
        )
        return candidates.firstOrNull { provider ->
            if (requireVision && !provider.supportsVision) return@firstOrNull false
            val cfg = settings.configs[provider] ?: return@firstOrNull false
            val url = cfg.baseUrl.ifBlank { provider.defaultBaseUrl }
            cfg.apiKey.isNotBlank() ||
                (provider == AiProviderType.CUSTOM &&
                    (url.contains("localhost") || url.contains("127.0.0.1") || url.contains("10.0.2.2")))
        }
    }

    suspend fun generateText(
        settings: ApiSettings,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int = 4096,
        onStreamDelta: (String) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        ensureNetworkAvailable()
        if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
            val instantFallback = if (FirebaseAiService.isInAttestationCooldown()) {
                findSavedFallbackProvider(settings, requireVision = false)
            } else null
            if (instantFallback != null) {
                val fbSettings = settings.copy(activeProvider = instantFallback)
                val reply = when (instantFallback) {
                    AiProviderType.GEMINI -> callGemini(fbSettings, systemPrompt, userPrompt, null, maxOutputTokens)
                    else -> callOpenAiCompatible(fbSettings, systemPrompt, userPrompt, null, maxOutputTokens)
                }
                onStreamDelta(reply)
                return@withContext reply
            }
            return@withContext try {
                firebaseAi.generateText(
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    maxOutputTokens = maxOutputTokens,
                    onStreamDelta = onStreamDelta
                )
            } catch (e: AiApiException) {
                val fallbackProvider = if (shouldTryFallbackProvider(e)) {
                    findSavedFallbackProvider(settings, requireVision = false)
                } else null
                if (fallbackProvider != null) {
                    val fbSettings = settings.copy(activeProvider = fallbackProvider)
                    val reply = when (fallbackProvider) {
                        AiProviderType.GEMINI -> callGemini(fbSettings, systemPrompt, userPrompt, null, maxOutputTokens)
                        else -> callOpenAiCompatible(fbSettings, systemPrompt, userPrompt, null, maxOutputTokens)
                    }
                    onStreamDelta(reply)
                    reply
                } else {
                    throw e
                }
            }
        }
        if (!settings.hasValidKeyOrLocal) {
            throw AiApiException(
                "لم يتم ضبط مفتاح API للمزود ${settings.activeProvider.displayNameAr}. أضف مفتاحك في الإعدادات أو فعّل «Gemini المدمج».",
                isQuotaOrAuth = true
            )
        }
        when (settings.activeProvider) {
            AiProviderType.BUILT_IN_GEMINI -> firebaseAi.generateText(
                systemPrompt,
                userPrompt,
                maxOutputTokens,
                onStreamDelta
            )
            AiProviderType.GEMINI -> callGemini(settings, systemPrompt, userPrompt, null, maxOutputTokens)
            AiProviderType.OPENROUTER,
            AiProviderType.DEEPSEEK,
            AiProviderType.CUSTOM -> callOpenAiCompatible(settings, systemPrompt, userPrompt, null, maxOutputTokens)
        }
    }

    suspend fun chatWithContext(
        settings: ApiSettings,
        systemPrompt: String,
        history: List<Pair<Boolean, String>>,
        userMessage: String,
        maxOutputTokens: Int = 4096,
        onStreamDelta: (String) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        ensureNetworkAvailable()
        if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
            val instantFallback = if (FirebaseAiService.isInAttestationCooldown()) {
                findSavedFallbackProvider(settings, requireVision = false)
            } else null
            if (instantFallback != null) {
                val fbSettings = settings.copy(activeProvider = instantFallback)
                val reply = when (instantFallback) {
                    AiProviderType.GEMINI -> callGeminiChat(fbSettings, systemPrompt, history, userMessage, maxOutputTokens)
                    else -> callOpenAiCompatibleChat(fbSettings, systemPrompt, history, userMessage, maxOutputTokens)
                }
                onStreamDelta(reply)
                return@withContext reply
            }
            return@withContext try {
                firebaseAi.chatWithContext(
                    systemPrompt = systemPrompt,
                    history = history,
                    userMessage = userMessage,
                    maxOutputTokens = maxOutputTokens,
                    onStreamDelta = onStreamDelta
                )
            } catch (e: AiApiException) {
                val fallbackProvider = if (shouldTryFallbackProvider(e)) {
                    findSavedFallbackProvider(settings, requireVision = false)
                } else null
                if (fallbackProvider != null) {
                    val fbSettings = settings.copy(activeProvider = fallbackProvider)
                    val reply = when (fallbackProvider) {
                        AiProviderType.GEMINI -> callGeminiChat(fbSettings, systemPrompt, history, userMessage, maxOutputTokens)
                        else -> callOpenAiCompatibleChat(fbSettings, systemPrompt, history, userMessage, maxOutputTokens)
                    }
                    onStreamDelta(reply)
                    reply
                } else {
                    throw e
                }
            }
        }
        if (!settings.hasValidKeyOrLocal) {
            throw AiApiException(
                "لم يتم ضبط مفتاح API للمزود ${settings.activeProvider.displayNameAr}. أضف مفتاحك في الإعدادات أو فعّل «Gemini المدمج».",
                isQuotaOrAuth = true
            )
        }
        val reply = when (settings.activeProvider) {
            AiProviderType.BUILT_IN_GEMINI -> firebaseAi.chatWithContext(
                systemPrompt,
                history,
                userMessage,
                maxOutputTokens,
                onStreamDelta
            )
            AiProviderType.GEMINI -> callGeminiChat(settings, systemPrompt, history, userMessage, maxOutputTokens)
            AiProviderType.OPENROUTER,
            AiProviderType.DEEPSEEK,
            AiProviderType.CUSTOM -> callOpenAiCompatibleChat(settings, systemPrompt, history, userMessage, maxOutputTokens)
        }
        if (settings.activeProvider != AiProviderType.BUILT_IN_GEMINI) {
            onStreamDelta(reply)
        }
        reply
    }

    suspend fun extractTextFromImage(
        settings: ApiSettings,
        jpegBytes: ByteArray
    ): String = withContext(Dispatchers.IO) {
        ensureNetworkAvailable()
        val sys = "أنت أداة OCR دقيقة للغة العربية والإنجليزية. استخرج كل النص الموجود في الصورة حرفياً وبنفس الترتيب دون شرح أو إضافة."
        val usr = "استخرج جميع النصوص الموجودة في هذه الصفحة بدقة تامة. إن كانت الصفحة فارغة تماماً أعد نصاً فارغاً."
        if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
            val instantFallback = if (FirebaseAiService.isInAttestationCooldown()) {
                findSavedFallbackProvider(settings, requireVision = true)
            } else null
            if (instantFallback != null) {
                val fbSettings = settings.copy(activeProvider = instantFallback)
                return@withContext if (instantFallback == AiProviderType.GEMINI) {
                    callGemini(fbSettings, sys, usr, jpegBytes, 8192)
                } else {
                    callOpenAiCompatible(fbSettings, sys, usr, jpegBytes, 8192)
                }
            }
            return@withContext try {
                firebaseAi.extractTextFromImage(jpegBytes)
            } catch (e: AiApiException) {
                val fallbackProvider = if (shouldTryFallbackProvider(e)) {
                    findSavedFallbackProvider(settings, requireVision = true)
                } else null
                if (fallbackProvider != null) {
                    val fbSettings = settings.copy(activeProvider = fallbackProvider)
                    if (fallbackProvider == AiProviderType.GEMINI) {
                        callGemini(fbSettings, sys, usr, jpegBytes, 8192)
                    } else {
                        callOpenAiCompatible(fbSettings, sys, usr, jpegBytes, 8192)
                    }
                } else {
                    throw e
                }
            }
        }
        if (!settings.hasValidKeyOrLocal) {
            throw AiApiException(
                "يتطلب OCR عبر الذكاء الاصطناعي تفعيل «Gemini المدمج» أو إدخال مفتاح رؤية في الإعدادات.",
                isQuotaOrAuth = true
            )
        }
        if (!settings.activeProvider.supportsVision) {
            throw AiApiException(
                "المزود الحالي (${settings.activeProvider.displayNameAr}) لا يدعم قراءة الصور (Vision OCR). حوّل إلى Gemini API أو Gemini المدمج."
            )
        }
        when (settings.activeProvider) {
            AiProviderType.BUILT_IN_GEMINI -> firebaseAi.extractTextFromImage(jpegBytes)
            AiProviderType.GEMINI -> callGemini(settings, sys, usr, jpegBytes, 8192)
            else -> callOpenAiCompatible(settings, sys, usr, jpegBytes, 8192)
        }
    }

    /**
     * Multi-page OCR batch call (2-4 pages per request) using strict `===PAGE_<1-based>===` markers.
     * Supports BUILT_IN_GEMINI (Firebase AI Logic) and GEMINI (direct key).
     */
    suspend fun extractTextFromImagesBatch(
        settings: ApiSettings,
        pages: List<Pair<Int, ByteArray>>
    ): Map<Int, String> = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) return@withContext emptyMap()
        if (pages.size == 1) {
            val (idx, bytes) = pages.first()
            val text = extractTextFromImage(settings, bytes)
            return@withContext if (text.isBlank()) emptyMap() else mapOf(idx to text)
        }
        ensureNetworkAvailable()
        val markerGuide = pages.joinToString("\n") { (idx, _) -> "===PAGE_${idx + 1}===" }
        val sys = "أنت أداة OCR دقيقة للغة العربية والإنجليزية. استخرج كل النص من كل صورة حرفياً وبنفس الترتيب دون شرح أو حذف. افصل كل صفحة بالعلامة المحددة."
        val usr = "أرفقت لك ${pages.size} صفحات بالترتيب. ضع قبل نص كل صفحة العلامة المطابقة في سطر مستقل:\n$markerGuide"

        if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
            val instantFallback = if (FirebaseAiService.isInAttestationCooldown()) {
                findSavedFallbackProvider(settings, requireVision = true)
            } else null
            if (instantFallback == AiProviderType.GEMINI) {
                return@withContext callGeminiMultiImage(
                    settings.copy(activeProvider = AiProviderType.GEMINI),
                    sys,
                    usr,
                    pages,
                    8192
                )
            }
            return@withContext try {
                firebaseAi.extractTextFromImagesBatch(pages)
            } catch (e: AiApiException) {
                val fallbackProvider = if (shouldTryFallbackProvider(e)) {
                    findSavedFallbackProvider(settings, requireVision = true)
                } else null
                if (fallbackProvider == AiProviderType.GEMINI) {
                    callGeminiMultiImage(
                        settings.copy(activeProvider = AiProviderType.GEMINI),
                        sys,
                        usr,
                        pages,
                        8192
                    )
                } else {
                    throw e
                }
            }
        }

        if (settings.activeProvider == AiProviderType.GEMINI && settings.hasValidKeyOrLocal) {
            return@withContext callGeminiMultiImage(settings, sys, usr, pages, 8192)
        }

        throw AiApiException("المزود الحالي لا يدعم دمج عدة صور في طلب واحد.")
    }

    companion object {
        const val SAFE_INLINE_AUDIO_BYTES = 14 * 1024 * 1024 // Stays safely under 20MB Base64 HTTP limit
    }

    private fun buildTimeRangeInstruction(startMinute: Int?, endMinute: Int?): String {
        val s = startMinute?.coerceAtLeast(0)
        val e = endMinute?.coerceAtLeast(0)
        return when {
            s != null && e != null && e > s ->
                " IMPORTANT: Transcribe ONLY the segment from [${"%02d:00".format(Locale.US, s)}] to [${"%02d:00".format(Locale.US, e)}]. Skip everything outside this window."
            e != null && e > 0 ->
                " IMPORTANT: Transcribe ONLY from [00:00] up to [${"%02d:00".format(Locale.US, e)}]. Stop after minute $e."
            s != null && s > 0 ->
                " IMPORTANT: Start transcribing ONLY from [${"%02d:00".format(Locale.US, s)}] onward to the end."
            else -> ""
        }
    }

    suspend fun transcribeAudio(
        settings: ApiSettings,
        audioBytes: ByteArray,
        mimeType: String,
        languageName: String = "Arabic",
        startMinute: Int? = null,
        endMinute: Int? = null,
        onStatus: (String) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        ensureNetworkAvailable()
        val rangeHint = buildTimeRangeInstruction(startMinute, endMinute)
        val sys = "You are a precise verbatim speech-to-text transcriber. Transcribe all spoken words accurately with approximate timestamps [MM:SS] every ~30 seconds. Do not summarize or invent words.$rangeHint"
        val usr = "Transcribe all spoken speech from this media track verbatim with periodic [MM:SS] timestamps in its original spoken language (user language: $languageName).$rangeHint"

        val isLargePayload = audioBytes.size > (SAFE_INLINE_AUDIO_BYTES + 3 * 1024 * 1024)
        val gemKey = if (settings.activeProvider == AiProviderType.GEMINI) {
            settings.effectiveApiKey
        } else {
            settings.configs[AiProviderType.GEMINI]?.apiKey?.trim().orEmpty()
        }

        // Large audio (>17MB up to 64MB): use Gemini Files API resumable upload when a key exists, or pass through
        if (isLargePayload) {
            if (gemKey.isNotEmpty()) {
                val fbSettings = settings.copy(activeProvider = AiProviderType.GEMINI)
                onStatus("حجم الصوت كبير (${audioBytes.size / (1024 * 1024)} MB) — جارٍ الرفع عبر Gemini Files API...")
                return@withContext transcribeViaGeminiFilesApi(
                    settings = fbSettings,
                    bytes = audioBytes,
                    mimeType = mimeType,
                    sys = sys,
                    usr = usr,
                    onStatus = onStatus
                )
            }
            throw AiApiException(
                "حجم الصوت (${audioBytes.size / (1024 * 1024)} MB) أكبر من حد الإرسال المباشر (17 MB)؛ جرّب تحديد نطاق دقائق أصغر (مثلاً من 0 إلى 15 دقيقة).",
                isContextLimit = true
            )
        }

        if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
            return@withContext try {
                firebaseAi.transcribeAudio(audioBytes, mimeType, languageName, startMinute, endMinute)
            } catch (e: AiApiException) {
                if (gemKey.isNotEmpty() && shouldTryFallbackProvider(e)) {
                    val fbSettings = settings.copy(activeProvider = AiProviderType.GEMINI)
                    callGeminiMedia(fbSettings, sys, usr, audioBytes, mimeType, null, 16384)
                } else {
                    throw e
                }
            }
        }

        if (settings.activeProvider == AiProviderType.GEMINI && settings.effectiveApiKey.isNotEmpty()) {
            return@withContext callGeminiMedia(settings, sys, usr, audioBytes, mimeType, null, 16384)
        }

        if (gemKey.isNotEmpty()) {
            val fbSettings = settings.copy(activeProvider = AiProviderType.GEMINI)
            return@withContext callGeminiMedia(fbSettings, sys, usr, audioBytes, mimeType, null, 16384)
        }

        throw AiApiException(
            "تفريغ صوت الفيديو تلقائياً يتطلب «Gemini المدمج» أو مفتاح «Gemini API» محفوظاً في الإعدادات.",
            isQuotaOrAuth = true
        )
    }

    private suspend fun transcribeViaGeminiFilesApi(
        settings: ApiSettings,
        bytes: ByteArray,
        mimeType: String,
        sys: String,
        usr: String,
        onStatus: (String) -> Unit
    ): String {
        val uploadClient = OkHttpClient.Builder()
            .connectionPool(sharedPool)
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .build()

        val apiKey = settings.effectiveApiKey
        val hostBase = settings.effectiveBaseUrl
            .replace("/v1beta", "")
            .replace("/v1", "")
            .trimEnd('/')
            .ifEmpty { "https://generativelanguage.googleapis.com" }

        // Step 1: Start resumable upload session
        val metaJson = JSONObject().put(
            "file",
            JSONObject().put("display_name", "audio_${System.currentTimeMillis()}")
        )
        val initReq = Request.Builder()
            .url("$hostBase/upload/v1beta/files")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("X-Goog-Upload-Protocol", "resumable")
            .addHeader("X-Goog-Upload-Command", "start")
            .addHeader("X-Goog-Upload-Header-Content-Length", bytes.size.toString())
            .addHeader("X-Goog-Upload-Header-Content-Type", mimeType)
            .addHeader("Content-Type", "application/json")
            .post(metaJson.toString().toRequestBody(jsonMediaType))
            .build()

        val uploadUrl = uploadClient.newCall(initReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw AiApiException("فشل بدء رفع الصوت عبر Gemini Files API (${resp.code}).", httpCode = resp.code)
            }
            resp.header("X-Goog-Upload-URL")
                ?: throw AiApiException("لم يُرجع Gemini Files API رابط الرفع.")
        }

        // Step 2: Upload raw bytes
        val putReq = Request.Builder()
            .url(uploadUrl)
            .addHeader("Content-Length", bytes.size.toString())
            .addHeader("X-Goog-Upload-Offset", "0")
            .addHeader("X-Goog-Upload-Command", "upload, finalize")
            .post(bytes.toRequestBody(mimeType.toMediaType()))
            .build()

        val fileObj = uploadClient.newCall(putReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw AiApiException("فشل رفع ملف الصوت إلى Gemini Files API (${resp.code}): ${body.take(160)}", httpCode = resp.code)
            }
            JSONObject(body).optJSONObject("file")
                ?: throw AiApiException("استجابة غير مكتملة من Gemini Files API.")
        }

        val fileUri = fileObj.optString("uri").trim()
        val resourceName = fileObj.optString("name").trim()
        var state = fileObj.optString("state").trim()

        if (fileUri.isBlank()) {
            throw AiApiException("لم يُرجع Gemini Files API معرف الملف.")
        }

        try {
            // Step 3: Poll until ACTIVE (usually instant for audio, a few seconds for large mp4)
            var polls = 0
            while (state.equals("PROCESSING", ignoreCase = true) && polls < 24 && resourceName.isNotBlank()) {
                onStatus("جارٍ معالجة الملف الصوتي على خادم Gemini (${polls * 2}ث)...")
                kotlinx.coroutines.delay(2000L)
                val pollReq = Request.Builder()
                    .url("$hostBase/v1beta/$resourceName")
                    .addHeader("x-goog-api-key", apiKey)
                    .get()
                    .build()
                state = runCatching {
                    uploadClient.newCall(pollReq).execute().use { r ->
                        if (r.isSuccessful) JSONObject(r.body?.string().orEmpty()).optString("state") else state
                    }
                }.getOrDefault(state)
                polls++
            }
            if (state.equals("FAILED", ignoreCase = true)) {
                throw AiApiException("فشلت معالجة ملف الصوت على خادم Gemini.")
            }

            onStatus("جارٍ تفريغ الصوت بالكامل عبر الذكاء الاصطناعي...")
            return callGeminiMedia(settings, sys, usr, null, mimeType, fileUri, 16384)
        } finally {
            // Step 4: Clean up uploaded temporary file immediately
            if (resourceName.isNotBlank()) {
                runCatching {
                    val delReq = Request.Builder()
                        .url("$hostBase/v1beta/$resourceName")
                        .addHeader("x-goog-api-key", apiKey)
                        .delete()
                        .build()
                    uploadClient.newCall(delReq).execute().close()
                }
            }
        }
    }

    suspend fun transcribeYouTubeUrl(
        settings: ApiSettings,
        youtubeUrl: String,
        languageName: String = "Arabic",
        startMinute: Int? = null,
        endMinute: Int? = null
    ): String = withContext(Dispatchers.IO) {
        ensureNetworkAvailable()
        val rangeHint = buildTimeRangeInstruction(startMinute, endMinute)
        val sys = "You are a precise video transcript extractor. Produce a complete verbatim transcript of the spoken content in the video with approximate timestamps [MM:SS] every ~30 seconds. Do not summarize.$rangeHint"
        val usr = "Extract a full verbatim transcript of everything spoken in this YouTube video in its original spoken language (user language: $languageName). Include [MM:SS] timestamps.$rangeHint"

        if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
            return@withContext try {
                firebaseAi.transcribeVideoUrl(youtubeUrl, "video/mp4", languageName, startMinute, endMinute)
            } catch (e: AiApiException) {
                val gemKey = settings.configs[AiProviderType.GEMINI]?.apiKey?.trim().orEmpty()
                if (gemKey.isNotEmpty() && shouldTryFallbackProvider(e)) {
                    val fbSettings = settings.copy(activeProvider = AiProviderType.GEMINI)
                    callGeminiMedia(fbSettings, sys, usr, null, "video/mp4", youtubeUrl, 16384)
                } else {
                    throw e
                }
            }
        }

        if (settings.activeProvider == AiProviderType.GEMINI && settings.effectiveApiKey.isNotEmpty()) {
            return@withContext callGeminiMedia(settings, sys, usr, null, "video/mp4", youtubeUrl, 16384)
        }

        val gemKey = settings.configs[AiProviderType.GEMINI]?.apiKey?.trim().orEmpty()
        if (gemKey.isNotEmpty()) {
            val fbSettings = settings.copy(activeProvider = AiProviderType.GEMINI)
            return@withContext callGeminiMedia(fbSettings, sys, usr, null, "video/mp4", youtubeUrl, 16384)
        }

        throw AiApiException(
            "استخراج نص فيديو يوتيوب تلقائياً يتطلب «Gemini المدمج» أو مفتاح «Gemini API» محفوظاً في الإعدادات.",
            isQuotaOrAuth = true
        )
    }

    private fun callGeminiMedia(
        settings: ApiSettings,
        systemPrompt: String,
        userPrompt: String,
        inlineBytes: ByteArray?,
        mimeType: String,
        fileUri: String?,
        maxOutputTokens: Int
    ): String {
        val model = settings.effectiveModel.removePrefix("models/")
        val base = settings.effectiveBaseUrl.trimEnd('/')
        val url = "$base/models/$model:generateContent"

        val parts = JSONArray().apply {
            if (inlineBytes != null) {
                val b64 = Base64.encodeToString(inlineBytes, Base64.NO_WRAP)
                put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", mimeType)
                            .put("data", b64)
                    )
                )
            } else if (!fileUri.isNullOrBlank()) {
                put(
                    JSONObject().put(
                        "file_data",
                        JSONObject()
                            .put("mime_type", mimeType)
                            .put("file_uri", fileUri)
                    )
                )
            }
            put(JSONObject().put("text", userPrompt))
        }

        val payload = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "system_instruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
            }
            put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.2)
                    .put("maxOutputTokens", maxOutputTokens)
            )
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", settings.effectiveApiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return executeRequest(request, settings.activeProvider) { bodyStr ->
            val root = JSONObject(bodyStr)
            val candidates = root.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                if (blockReason.isNotBlank()) {
                    throw AiApiException("رفض Gemini تفريغ هذا الفيديو بسبب سياسات الأمان ($blockReason).")
                }
                throw AiApiException("لم يُعد Gemini أي نص تفريغي لهذا الفيديو.")
            }
            val contentParts = candidates.getJSONObject(0)
                .optJSONObject("content")
                ?.optJSONArray("parts")
            val sb = StringBuilder()
            if (contentParts != null) {
                for (i in 0 until contentParts.length()) {
                    val part = contentParts.getJSONObject(i)
                    if (part.optBoolean("thought", false)) continue
                    sb.append(part.optString("text", ""))
                }
            }
            sb.toString().trim()
        }
    }

    private fun callGeminiMultiImage(
        settings: ApiSettings,
        systemPrompt: String,
        userPrompt: String,
        pages: List<Pair<Int, ByteArray>>,
        maxOutputTokens: Int
    ): Map<Int, String> {
        val model = settings.effectiveModel.removePrefix("models/")
        val base = settings.effectiveBaseUrl.trimEnd('/')
        val url = "$base/models/$model:generateContent"

        val parts = JSONArray().apply {
            put(JSONObject().put("text", userPrompt))
            pages.forEach { (idx, bytes) ->
                put(JSONObject().put("text", "الصورة التالية هي الصفحة ===PAGE_${idx + 1}===:"))
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", b64)
                    )
                )
            }
        }

        val payload = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "system_instruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
            }
            put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.1)
                    .put("maxOutputTokens", maxOutputTokens)
            )
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", settings.effectiveApiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val raw = executeRequest(request, settings.activeProvider) { bodyStr ->
            val root = JSONObject(bodyStr)
            val candidates = root.optJSONArray("candidates")
            val contentParts = candidates?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            val sb = StringBuilder()
            if (contentParts != null) {
                for (i in 0 until contentParts.length()) {
                    val part = contentParts.getJSONObject(i)
                    if (part.optBoolean("thought", false)) continue
                    sb.append(part.optString("text", ""))
                }
            }
            sb.toString().trim()
        }
        return com.example.data.parser.ParallelPageProcessor.parseBatchedPageOutput(
            raw = raw,
            requestedZeroBasedIndices = pages.map { it.first }
        )
    }

    private fun callGemini(
        settings: ApiSettings,
        systemPrompt: String,
        userPrompt: String,
        jpegBytes: ByteArray?,
        maxOutputTokens: Int
    ): String {
        val model = settings.effectiveModel.removePrefix("models/")
        val base = settings.effectiveBaseUrl.trimEnd('/')
        val url = "$base/models/$model:generateContent"

        val parts = JSONArray().apply {
            put(JSONObject().put("text", userPrompt))
            if (jpegBytes != null) {
                val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", b64)
                    )
                )
            }
        }

        val payload = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "system_instruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
            }
            put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.35)
                    .put("maxOutputTokens", maxOutputTokens)
            )
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", settings.effectiveApiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return executeRequest(request, settings.activeProvider) { bodyStr ->
            val root = JSONObject(bodyStr)
            val candidates = root.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                if (blockReason.isNotBlank()) {
                    throw AiApiException("رفض المزود معالجة هذا الجزء بسبب سياسات الأمان ($blockReason).")
                }
                throw AiApiException("لم يُعد Gemini أي نص لهذا الطلب.")
            }
            val contentParts = candidates.getJSONObject(0)
                .optJSONObject("content")
                ?.optJSONArray("parts")
            val sb = StringBuilder()
            if (contentParts != null) {
                for (i in 0 until contentParts.length()) {
                    val part = contentParts.getJSONObject(i)
                    if (part.optBoolean("thought", false)) continue
                    sb.append(part.optString("text", ""))
                }
            }
            sb.toString().trim().ifEmpty {
                throw AiApiException("لم يُعد Gemini أي نص لهذا الطلب.")
            }
        }
    }

    private fun callOpenAiCompatible(
        settings: ApiSettings,
        systemPrompt: String,
        userPrompt: String,
        jpegBytes: ByteArray?,
        maxOutputTokens: Int
    ): String {
        val base = settings.effectiveBaseUrl.trimEnd('/')
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"

        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }

        if (jpegBytes != null) {
            val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
            val contentArr = JSONArray()
                .put(JSONObject().put("type", "text").put("text", userPrompt))
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put(
                            "image_url",
                            JSONObject().put("url", "data:image/jpeg;base64,$b64")
                        )
                )
            messages.put(JSONObject().put("role", "user").put("content", contentArr))
        } else {
            messages.put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val payload = JSONObject().apply {
            put("model", settings.effectiveModel)
            put("messages", messages)
            put("temperature", 0.35)
            put("max_tokens", maxOutputTokens)
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))

        if (settings.effectiveApiKey.isNotEmpty()) {
            reqBuilder.addHeader("Authorization", "Bearer ${settings.effectiveApiKey}")
        }
        if (settings.activeProvider == AiProviderType.OPENROUTER) {
            reqBuilder.addHeader("HTTP-Referer", "https://mulakhis.app")
            reqBuilder.addHeader("X-Title", "Mulakhis Book Summarizer")
        }

        return executeRequest(reqBuilder.build(), settings.activeProvider) { bodyStr ->
            val root = JSONObject(bodyStr)
            val choices = root.optJSONArray("choices")
            if (choices == null || choices.length() == 0) {
                throw AiApiException("استجابة فارغة من الخادم (${settings.effectiveModel}).")
            }
            val msgObj = choices.getJSONObject(0).optJSONObject("message")
            val content = msgObj?.optString("content", "").orEmpty().trim()
            if (content.isEmpty()) {
                val reasoning = msgObj?.optString("reasoning_content", "").orEmpty().trim()
                if (reasoning.isNotEmpty()) return@executeRequest reasoning
                throw AiApiException("لم يُعد الموديل نصاً في حقل الاستجابة.")
            }
            content
        }
    }

    private fun callGeminiChat(
        settings: ApiSettings,
        systemPrompt: String,
        history: List<Pair<Boolean, String>>,
        userMessage: String,
        maxOutputTokens: Int
    ): String {
        val model = settings.effectiveModel.removePrefix("models/")
        val base = settings.effectiveBaseUrl.trimEnd('/')
        val url = "$base/models/$model:generateContent"

        val contents = JSONArray()
        history.filter { it.second.isNotBlank() }.takeLast(8).forEach { (isUser, text) ->
            contents.put(
                JSONObject()
                    .put("role", if (isUser) "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", text.take(900))))
            )
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
        )

        val payload = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "system_instruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
            }
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.35)
                    .put("maxOutputTokens", maxOutputTokens)
            )
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", settings.effectiveApiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return executeRequest(request, settings.activeProvider, useChatClient = true) { bodyStr ->
            val root = JSONObject(bodyStr)
            val candidates = root.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                if (blockReason.isNotBlank()) {
                    throw AiApiException("رفض المزود معالجة هذه الرسالة بسبب سياسات الأمان ($blockReason).")
                }
                throw AiApiException("لم يُعد Gemini أي رد لهذه الرسالة.")
            }
            val contentParts = candidates.getJSONObject(0)
                .optJSONObject("content")
                ?.optJSONArray("parts")
            val sb = StringBuilder()
            if (contentParts != null) {
                for (i in 0 until contentParts.length()) {
                    val part = contentParts.getJSONObject(i)
                    if (part.optBoolean("thought", false)) continue
                    sb.append(part.optString("text", ""))
                }
            }
            sb.toString().trim().ifEmpty {
                throw AiApiException("لم يُعد Gemini أي رد لهذه الرسالة.")
            }
        }
    }

    private fun callOpenAiCompatibleChat(
        settings: ApiSettings,
        systemPrompt: String,
        history: List<Pair<Boolean, String>>,
        userMessage: String,
        maxOutputTokens: Int
    ): String {
        val base = settings.effectiveBaseUrl.trimEnd('/')
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"

        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        history.filter { it.second.isNotBlank() }.takeLast(8).forEach { (isUser, text) ->
            messages.put(JSONObject().put("role", if (isUser) "user" else "assistant").put("content", text.take(900)))
        }
        messages.put(JSONObject().put("role", "user").put("content", userMessage))

        val payload = JSONObject().apply {
            put("model", settings.effectiveModel)
            put("messages", messages)
            put("temperature", 0.35)
            put("max_tokens", maxOutputTokens)
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))

        if (settings.effectiveApiKey.isNotEmpty()) {
            reqBuilder.addHeader("Authorization", "Bearer ${settings.effectiveApiKey}")
        }
        if (settings.activeProvider == AiProviderType.OPENROUTER) {
            reqBuilder.addHeader("HTTP-Referer", "https://mulakhis.app")
            reqBuilder.addHeader("X-Title", "Mulakhis Book Summarizer")
        }

        return executeRequest(reqBuilder.build(), settings.activeProvider, useChatClient = true) { bodyStr ->
            val root = JSONObject(bodyStr)
            val choices = root.optJSONArray("choices")
            if (choices == null || choices.length() == 0) {
                throw AiApiException("استجابة فارغة من الخادم (${settings.effectiveModel}).")
            }
            val msgObj = choices.getJSONObject(0).optJSONObject("message")
            val content = msgObj?.optString("content", "").orEmpty().trim()
            if (content.isEmpty()) {
                val reasoning = msgObj?.optString("reasoning_content", "").orEmpty().trim()
                if (reasoning.isNotEmpty()) return@executeRequest reasoning
                throw AiApiException("لم يُعد الموديل نصاً في حقل الاستجابة.")
            }
            content
        }
    }

    private fun executeRequest(
        request: Request,
        provider: AiProviderType,
        useChatClient: Boolean = false,
        parseSuccess: (String) -> String
    ): String {
        val net = networkStatusProvider()
        val primaryHttp = if (useChatClient) chatClient else client
        val fallbackHttp = if (useChatClient) chatHttp1FallbackClient else http1FallbackClient
        return try {
            executeWithClient(primaryHttp, request, provider, parseSuccess)
        } catch (e: AiApiException) {
            throw e
        } catch (e: Exception) {
            val shouldRetryHttp1 = e is SSLException ||
                e is ProtocolException ||
                e is EOFException ||
                e is SocketTimeoutException
            if (shouldRetryHttp1) {
                try {
                    executeWithClient(fallbackHttp, request, provider, parseSuccess)
                } catch (retryEx: AiApiException) {
                    throw retryEx
                } catch (_: SocketTimeoutException) {
                    val netHint = if (net.isVpnActive) " (ملاحظة: اتصال VPN نشط حالياً — جرّب إيقافه مؤقتاً)." else ""
                    throw AiApiException("انتهت مهلة انتظار الرد من الخادم حتى عبر HTTP/1.1$netHint. جرب تقليل حجم الجزء أو موديل أسرع.")
                } catch (retryIo: IOException) {
                    val netHint = if (net.transportLabelAr.isNotBlank()) " [الشبكة: ${net.transportLabelAr}]" else ""
                    throw AiApiException("تعذر الاتصال بالخادم بعد المحاولة عبر HTTP/2 و HTTP/1.1$netHint: ${retryIo.localizedMessage ?: "قد يكون جدار الحماية أو الشبكة تعيق الاتصال"}")
                }
            } else {
                val netHint = if (net.transportLabelAr.isNotBlank()) " [الشبكة: ${net.transportLabelAr}]" else ""
                throw AiApiException("تعذر الاتصال بالإنترنت أو الخادم$netHint: ${e.localizedMessage ?: "تحقق من الشبكة"}")
            }
        }
    }

    private fun executeWithClient(
        httpClient: OkHttpClient,
        request: Request,
        provider: AiProviderType,
        parseSuccess: (String) -> String
    ): String {
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val serverMsg = extractErrorMessage(body)
                val lower = serverMsg.lowercase()
                when (response.code) {
                    401, 403 -> throw AiApiException(
                        "مفتاح API غير صالح أو مرفوض الصلاحية (${response.code}). تأكد من نسخ المفتاح الصحيح للمزود ${provider.displayNameAr}.",
                        httpCode = response.code,
                        isQuotaOrAuth = true
                    )
                    404 -> throw AiApiException(
                        "الموديل أو الرابط غير موجود (404). تحقق من اسم الموديل و Base URL.\n${serverMsg.take(180)}",
                        httpCode = 404
                    )
                    429 -> throw AiApiException(
                        "الخادم أعاد حد طلبات مؤقت (HTTP 429). التطبيق لا يضع أي حد، لكن المزود نفسه يحدد عدد الطلبات في الدقيقة حسب خطتك — انتظر ثوانٍ أو زِد «الانتظار بين الأجزاء».",
                        httpCode = 429,
                        isRateLimit = true,
                        isQuotaOrAuth = true
                    )
                    413 -> throw AiApiException(
                        "حجم النص تجاوز نافذة السياق المسموح بها (413 Payload Too Large). صغّر «الحد الأقصى للجزء» في الإعدادات.",
                        httpCode = 413,
                        isContextLimit = true
                    )
                    400 -> {
                        val isCtx = lower.contains("context") || lower.contains("token") ||
                            lower.contains("too long") || lower.contains("maximum")
                        throw AiApiException(
                            if (isCtx) {
                                "تجاوز النص نافذة السياق للموديل (Context Window). قلل حجم الجزء في الإعدادات وأعد المحاولة.\n${serverMsg.take(140)}"
                            } else {
                                "طلب غير مقبول (400): ${serverMsg.take(220)}"
                            },
                            httpCode = 400,
                            isContextLimit = isCtx
                        )
                    }
                    else -> throw AiApiException(
                        "خطأ من الخادم (${response.code}): ${serverMsg.take(220)}",
                        httpCode = response.code
                    )
                }
            }
            return parseSuccess(body)
        }
    }

    private fun extractErrorMessage(body: String): String {
        if (body.isBlank()) return ""
        return runCatching {
            val obj = JSONObject(body)
            when {
                obj.has("error") -> {
                    val err = obj.opt("error")
                    if (err is JSONObject) err.optString("message", body) else err?.toString() ?: body
                }
                obj.has("message") -> obj.optString("message")
                else -> body
            }
        }.getOrDefault(body)
    }
}
