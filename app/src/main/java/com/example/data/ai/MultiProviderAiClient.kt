package com.example.data.ai

import android.content.Context
import android.util.Base64
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.ConnectionTestState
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
        if (!settings.hasValidKeyOrLocal) {
            return@withContext ConnectionTestState.Error(
                "يرجى إدخال مفتاح API أولاً أو اختيار «Gemini المدمج (بدون مفتاح API)»."
            )
        }
        val net = networkStatusProvider()
        if (!net.isConnected) {
            return@withContext ConnectionTestState.Error(
                "لا يوجد اتصال بالإنترنت حالياً. شغّل Wi-Fi أو بيانات الهاتف وأعد اختبار الاتصال."
            )
        }
        val start = System.currentTimeMillis()
        try {
            val reply = if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
                firebaseAi.testConnection()
            } else {
                generateText(
                    settings = settings,
                    systemPrompt = "أجب بكلمة واحدة فقط.",
                    userPrompt = "قل: متصل",
                    maxOutputTokens = 1024
                )
            }
            val latency = System.currentTimeMillis() - start
            val preview = reply.trim().take(30).ifEmpty { "تمت الاستجابة بنجاح" }
            val modelLabel = if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
                "gemini-3.5-flash-lite / gemini-4-hydrogen"
            } else {
                settings.effectiveModel
            }
            ConnectionTestState.Success(
                message = "متصل بنجاح مع $modelLabel • الرد: «$preview»",
                latencyMs = latency
            )
        } catch (e: AiApiException) {
            ConnectionTestState.Error(
                message = e.message,
                isRateLimitOrQuota = e.isRateLimit || e.isQuotaOrAuth
            )
        } catch (e: Exception) {
            ConnectionTestState.Error("فشل الاتصال: ${e.localizedMessage ?: "خطأ غير متوقع"}")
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
                    when (fallbackProvider) {
                        AiProviderType.GEMINI -> callGemini(fbSettings, systemPrompt, userPrompt, null, maxOutputTokens)
                        else -> callOpenAiCompatible(fbSettings, systemPrompt, userPrompt, null, maxOutputTokens)
                    }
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

    suspend fun extractTextFromImage(
        settings: ApiSettings,
        jpegBytes: ByteArray
    ): String = withContext(Dispatchers.IO) {
        ensureNetworkAvailable()
        val sys = "أنت أداة OCR دقيقة للغة العربية والإنجليزية. استخرج كل النص الموجود في الصورة حرفياً وبنفس الترتيب دون شرح أو إضافة."
        val usr = "استخرج جميع النصوص الموجودة في هذه الصفحة بدقة تامة. إن كانت الصفحة فارغة تماماً أعد نصاً فارغاً."
        if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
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

    private fun executeRequest(
        request: Request,
        provider: AiProviderType,
        parseSuccess: (String) -> String
    ): String {
        val net = networkStatusProvider()
        return try {
            executeWithClient(client, request, provider, parseSuccess)
        } catch (e: AiApiException) {
            throw e
        } catch (e: Exception) {
            val shouldRetryHttp1 = e is SSLException ||
                e is ProtocolException ||
                e is EOFException ||
                e is SocketTimeoutException
            if (shouldRetryHttp1) {
                try {
                    executeWithClient(http1FallbackClient, request, provider, parseSuccess)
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
                    if (err is JSONObject) err.optString("message", body) else err.toString()
                }
                obj.has("message") -> obj.optString("message")
                else -> body
            }
        }.getOrDefault(body)
    }
}
