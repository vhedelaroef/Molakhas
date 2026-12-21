package com.example.data.ai

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.util.Locale

private const val TAG = "FirebaseAiService"
private const val FAST_PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 40_000L
private const val TEST_TIMEOUT_MS = 15_000L

// Ultra-fast Flash-Lite as primary eliminates 15–45s thinking stalls and delivers near-instant Arabic streaming.
private const val PRIMARY_FAST_MODEL = "gemini-3.5-flash-lite"
private const val FALLBACK_QUALITY_MODEL = "gemini-4-hydrogen"
private const val GEMINI_TTS_MODEL = "gemini-3.1-flash-tts-preview"

data class SynthesizedAudio(
    val pcmOrAudioBytes: ByteArray,
    val mimeType: String,
    val sampleRateHz: Int
)

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class FirebaseAiService(
    private val appContext: Context? = null
) {

    private fun ensureFirebaseInitialized() {
        val ctx = appContext?.applicationContext
        if (ctx != null) {
            if (!isFirebaseInitialized(ctx)) {
                throw AiApiException(
                    message = "هذه النسخة (APK) تم بناؤها بدون ملف إعدادات Firebase (app/google-services.json)، لذلك «Gemini المدمج» غير مهيّأ فيها.\n" +
                        "الحل الفوري المضمون: افتح «الإعدادات» واختر «Gemini API (مفتاح خاص)» وضع مفتاحك الشخصي من aistudio.google.com/apikey (يعمل مباشرة بدون Firebase).\n" +
                        "أو لبناء APK يدعم المدمج: أضف app/google-services.json أو السر GOOGLE_SERVICES_JSON في GitHub ثم أعد البناء.",
                    isQuotaOrAuth = true
                )
            }
        } else if (runCatching { FirebaseApp.getInstance() }.isFailure) {
            throw AiApiException(
                message = "هذه النسخة (APK) تم بناؤها بدون ملف إعدادات Firebase (app/google-services.json)، لذلك «Gemini المدمج» غير مهيّأ فيها.\n" +
                    "الحل الفوري المضمون: افتح «الإعدادات» واختر «Gemini API (مفتاح خاص)» وضع مفتاحك الشخصي.",
                isQuotaOrAuth = true
            )
        }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String?,
        maxOutputTokens: Int
    ): GenerativeModel {
        ensureFirebaseInitialized()
        return Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemInstructionText?.takeIf { it.isNotBlank() }?.let {
                content { text(it) }
            },
            generationConfig = generationConfig {
                this.maxOutputTokens = maxOutputTokens.coerceIn(1024, 16384)
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )
    }

    private val defaultPrimaryModel by lazy {
        createModel(PRIMARY_FAST_MODEL, ThinkingLevel.MINIMAL, null, 4096)
    }

    private val defaultFallbackModel by lazy {
        createModel(FALLBACK_QUALITY_MODEL, ThinkingLevel.LOW, null, 4096)
    }

    private fun isNonTransient(e: Throwable): Boolean {
        val msg = buildCauseSummary(e).lowercase()
        return "app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (isNonTransient(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException || e is UnknownException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun buildCauseSummary(e: Throwable): String {
        val parts = mutableListOf<String>()
        var current: Throwable? = e
        var depth = 0
        while (current != null && depth < 5) {
            val detail = current.message?.takeIf { it.isNotBlank() }
                ?: current.localizedMessage?.takeIf { it.isNotBlank() }
                ?: current.javaClass.simpleName
            parts.add("${current.javaClass.simpleName}: $detail")
            current = current.cause
            depth++
        }
        return parts.joinToString(" <- ")
    }

    companion object {
        @Volatile
        private var lastTokenWarmupOkAtMs: Long = 0L

        @Volatile
        private var lastAttestationFailAtMs: Long = 0L
        private const val ATTESTATION_FAIL_COOLDOWN_MS = 3 * 60_000L

        fun isInAttestationCooldown(): Boolean {
            val failAt = lastAttestationFailAtMs
            return failAt > 0L && (System.currentTimeMillis() - failAt) < ATTESTATION_FAIL_COOLDOWN_MS
        }
    }

    private fun isAppCheckFailure(e: Throwable): Boolean {
        val lower = buildCauseSummary(e).lowercase()
        return "app check" in lower || "recaptcha" in lower || "attestation" in lower ||
            "integrity" in lower || "attest" in lower ||
            ("403" in lower && ("token" in lower || "permission" in lower || "denied" in lower || "forbidden" in lower))
    }

    private suspend fun <T> withAppCheckRetry(
        forceBypassCooldown: Boolean = false,
        block: suspend () -> T
    ): T {
        ensureFirebaseInitialized()
        if (forceBypassCooldown) {
            lastAttestationFailAtMs = 0L
        }
        val now = System.currentTimeMillis()
        // If attestation just failed with 403 (e.g., sideloaded debug APK), skip stalling 8s probing again on every page.
        val inAttestationCooldown = !forceBypassCooldown && lastAttestationFailAtMs > 0L &&
            (now - lastAttestationFailAtMs) < ATTESTATION_FAIL_COOLDOWN_MS
        if (!inAttestationCooldown && (lastTokenWarmupOkAtMs == 0L || now - lastTokenWarmupOkAtMs > 15 * 60_000L)) {
            val warm = probeAppCheckToken(forceRefresh = forceBypassCooldown, timeoutMs = 6_000L)
            if (warm.isSuccess) {
                lastTokenWarmupOkAtMs = System.currentTimeMillis()
                lastAttestationFailAtMs = 0L
            } else {
                val msg = warm.exceptionOrNull()?.message.orEmpty().lowercase()
                val switched = appContext?.let { trySwitchAppCheckFallbackProvider(it) } == true
                if (switched) {
                    val retriedWarm = probeAppCheckToken(forceRefresh = true, timeoutMs = 7_000L)
                    if (retriedWarm.isSuccess) {
                        lastTokenWarmupOkAtMs = System.currentTimeMillis()
                        lastAttestationFailAtMs = 0L
                    } else {
                        lastAttestationFailAtMs = System.currentTimeMillis()
                    }
                } else if ("403" in msg || "attestation" in msg || "integrity" in msg) {
                    lastAttestationFailAtMs = System.currentTimeMillis()
                }
                Log.w(TAG, "Initial App Check warm-up failed: ${warm.exceptionOrNull()?.message}")
            }
        }
        return try {
            val value = block()
            lastTokenWarmupOkAtMs = System.currentTimeMillis()
            lastAttestationFailAtMs = 0L
            value
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isAppCheckFailure(e)) throw e
            val switchedProvider = appContext?.let { trySwitchAppCheckFallbackProvider(it) } == true
            if (switchedProvider) {
                lastAttestationFailAtMs = 0L
            } else if (inAttestationCooldown) {
                lastAttestationFailAtMs = System.currentTimeMillis()
                throw e
            }
            Log.w(TAG, "App Check error detected; forcing token refresh (switched=$switchedProvider) and retrying once: ${buildCauseSummary(e)}")
            val refresh = probeAppCheckToken(forceRefresh = true, timeoutMs = 8_000L)
            if (refresh.isFailure) {
                lastAttestationFailAtMs = System.currentTimeMillis()
                val refreshErr = refresh.exceptionOrNull()
                Log.e(TAG, "Forced App Check refresh failed: ${refreshErr?.message}", refreshErr)
                throw e
            }
            lastTokenWarmupOkAtMs = System.currentTimeMillis()
            lastAttestationFailAtMs = 0L
            block()
        }
    }

    suspend fun testConnection(): String {
        try {
            return withAppCheckRetry(forceBypassCooldown = true) {
                try {
                    val primary = createModel(
                        modelName = PRIMARY_FAST_MODEL,
                        level = ThinkingLevel.MINIMAL,
                        systemInstructionText = "أجب بكلمة واحدة فقط.",
                        maxOutputTokens = 1024
                    )
                    withTimeout(TEST_TIMEOUT_MS) {
                        val response = primary.generateContent("قل: متصل")
                        response.text?.trim().orEmpty().ifEmpty { "متصل" }
                    }
                } catch (e: CancellationException) {
                    if (e !is TimeoutCancellationException) throw e
                    currentCoroutineContext().ensureActive()
                    Log.w(TAG, "Connection test timed out on $PRIMARY_FAST_MODEL; retrying $FALLBACK_QUALITY_MODEL")
                    val fallback = createModel(
                        modelName = FALLBACK_QUALITY_MODEL,
                        level = ThinkingLevel.LOW,
                        systemInstructionText = "أجب بكلمة واحدة فقط.",
                        maxOutputTokens = 1024
                    )
                    withTimeout(TEST_TIMEOUT_MS) {
                        val response = fallback.generateContent("قل: متصل")
                        response.text?.trim().orEmpty().ifEmpty { "متصل" }
                    }
                } catch (e: Exception) {
                    if (!isTransientAiFailure(e)) throw e
                    Log.w(TAG, "Connection test transient failure on $PRIMARY_FAST_MODEL; retrying $FALLBACK_QUALITY_MODEL")
                    val fallback = createModel(
                        modelName = FALLBACK_QUALITY_MODEL,
                        level = ThinkingLevel.LOW,
                        systemInstructionText = "أجب بكلمة واحدة فقط.",
                        maxOutputTokens = 1024
                    )
                    withTimeout(TEST_TIMEOUT_MS) {
                        val response = fallback.generateContent("قل: متصل")
                        response.text?.trim().orEmpty().ifEmpty { "متصل" }
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Connection test timed out after ${TEST_TIMEOUT_MS}ms", e)
            throw AiApiException("انتهت مهلة اختبار الاتصال (${TEST_TIMEOUT_MS / 1000} ث). تحقق من الشبكة وأعد المحاولة.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiApiException) {
            throw e
        } catch (e: Exception) {
            val cause = buildCauseSummary(e)
            Log.e(TAG, "Connection test failed: $cause", e)
            throw mapToAiApiException(e, cause)
        }
    }

    private suspend fun runStreamWithUnaryFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long,
        fallbackTimeoutMs: Long,
        streamCall: suspend (GenerativeModel) -> String,
        unaryFallbackCall: suspend (GenerativeModel) -> String
    ): String {
        var primaryError: Throwable? = null
        try {
            return withTimeout(primaryTimeoutMs) {
                streamCall(primary)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            primaryError = e
            Log.w(TAG, "Fast primary ($PRIMARY_FAST_MODEL) timed out after ${primaryTimeoutMs}ms; trying $FALLBACK_QUALITY_MODEL (unary)")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            primaryError = e
            Log.w(TAG, "Fast primary ($PRIMARY_FAST_MODEL) failed (${buildCauseSummary(e)}); trying $FALLBACK_QUALITY_MODEL (unary)")
        }

        return try {
            withTimeout(fallbackTimeoutMs) {
                unaryFallbackCall(fallback)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            val primaryNote = primaryError?.let { " | السبب الأول: ${buildCauseSummary(it)}" }.orEmpty()
            Log.e(TAG, "Fallback model ($FALLBACK_QUALITY_MODEL) timed out after ${fallbackTimeoutMs}ms$primaryNote", e)
            throw AiApiException(
                "انتهت مهلة انتظار Gemini المدمج. جرّب تحديد نطاق أصغر أو التحقق من سرعة الإنترنت."
            )
        }
    }

    suspend fun generateText(
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int = 4096,
        onStreamDelta: (String) -> Unit = {}
    ): String {
        val safeMaxTokens = maxOutputTokens.coerceIn(1024, 16384)
        val trimmedUserPrompt = userPrompt.trim()
        if (trimmedUserPrompt.isEmpty()) {
            throw AiApiException("النص المرسل للتلخيص فارغ.")
        }

        val primaryTimeout = when {
            safeMaxTokens >= 16384 -> 95_000L
            safeMaxTokens >= 8192 -> 65_000L
            else -> FAST_PRIMARY_TIMEOUT_MS
        }
        val fallbackTimeout = when {
            safeMaxTokens >= 16384 -> 115_000L
            safeMaxTokens >= 8192 -> 85_000L
            else -> FALLBACK_TIMEOUT_MS
        }

        try {
            return withAppCheckRetry {
                val primary = if (systemPrompt.isBlank() && safeMaxTokens == 4096) {
                    defaultPrimaryModel
                } else {
                    createModel(PRIMARY_FAST_MODEL, ThinkingLevel.MINIMAL, systemPrompt, safeMaxTokens)
                }
                val fallback = if (systemPrompt.isBlank() && safeMaxTokens == 4096) {
                    defaultFallbackModel
                } else {
                    createModel(FALLBACK_QUALITY_MODEL, ThinkingLevel.LOW, systemPrompt, safeMaxTokens)
                }
                runStreamWithUnaryFallback(
                    primary = primary,
                    fallback = fallback,
                    primaryTimeoutMs = primaryTimeout,
                    fallbackTimeoutMs = fallbackTimeout,
                    streamCall = { model ->
                        val accumulated = StringBuilder()
                        model.generateContentStream(trimmedUserPrompt).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                accumulated.append(delta)
                                onStreamDelta(accumulated.toString())
                            }
                        }
                        accumulated.toString().trim().ifEmpty {
                            throw AiApiException("أعاد النموذج استجابة فارغة.")
                        }
                    },
                    unaryFallbackCall = { model ->
                        val response = model.generateContent(trimmedUserPrompt)
                        val text = response.text?.trim().orEmpty().ifEmpty {
                            throw AiApiException("أعاد النموذج البديل استجابة فارغة.")
                        }
                        onStreamDelta(text)
                        text
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiApiException) {
            throw e
        } catch (e: Exception) {
            val causeSummary = buildCauseSummary(e)
            Log.e(TAG, "Firebase AI generation failed: $causeSummary", e)
            throw mapToAiApiException(e, causeSummary)
        }
    }

    suspend fun chatWithContext(
        systemPrompt: String,
        history: List<Pair<Boolean, String>>,
        userMessage: String,
        maxOutputTokens: Int = 4096,
        onStreamDelta: (String) -> Unit = {}
    ): String {
        val trimmedMessage = userMessage.trim()
        if (trimmedMessage.isEmpty()) {
            throw AiApiException("الرسالة فارغة.")
        }
        val chatHistory = history
            .filter { it.second.isNotBlank() }
            .map { (isUser, text) ->
                content(role = if (isUser) "user" else "model") {
                    text(text)
                }
            }
        val safeMaxTokens = maxOutputTokens.coerceIn(1024, 8192)

        try {
            return withAppCheckRetry {
                val primary = createModel(PRIMARY_FAST_MODEL, ThinkingLevel.MINIMAL, systemPrompt, safeMaxTokens)
                val fallback = createModel(FALLBACK_QUALITY_MODEL, ThinkingLevel.LOW, systemPrompt, safeMaxTokens)
                runStreamWithUnaryFallback(
                    primary = primary,
                    fallback = fallback,
                    primaryTimeoutMs = FAST_PRIMARY_TIMEOUT_MS + 10_000L,
                    fallbackTimeoutMs = FALLBACK_TIMEOUT_MS + 10_000L,
                    streamCall = { model ->
                        val chat = model.startChat(history = chatHistory)
                        val accumulated = StringBuilder()
                        chat.sendMessageStream(trimmedMessage).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                accumulated.append(delta)
                                onStreamDelta(accumulated.toString())
                            }
                        }
                        accumulated.toString().trim().ifEmpty {
                            throw AiApiException("أعاد النموذج استجابة فارغة.")
                        }
                    },
                    unaryFallbackCall = { model ->
                        val chat = model.startChat(history = chatHistory)
                        val response = chat.sendMessage(trimmedMessage)
                        val text = response.text?.trim().orEmpty().ifEmpty {
                            throw AiApiException("أعاد النموذج البديل استجابة فارغة.")
                        }
                        onStreamDelta(text)
                        text
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiApiException) {
            throw e
        } catch (e: Exception) {
            val causeSummary = buildCauseSummary(e)
            Log.e(TAG, "Firebase AI chat failed: $causeSummary", e)
            throw mapToAiApiException(e, causeSummary)
        }
    }

    suspend fun extractTextFromImage(jpegBytes: ByteArray): String {
        val bitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
            ?: throw AiApiException("تعذر قراءة بيانات الصورة لاستخراج النص.")
        val sys = "أنت أداة OCR دقيقة للغة العربية والإنجليزية. استخرج كل النص الموجود في الصورة حرفياً وبنفس الترتيب دون شرح أو إضافة."
        try {
            return withAppCheckRetry {
                val primary = createModel(PRIMARY_FAST_MODEL, ThinkingLevel.MINIMAL, sys, 4096)
                val fallback = createModel(FALLBACK_QUALITY_MODEL, ThinkingLevel.LOW, sys, 4096)
                val prompt: Content = content {
                    image(bitmap)
                    text("استخرج جميع النصوص الموجودة في هذه الصفحة بدقة تامة. إن كانت الصفحة فارغة تماماً أعد نصاً فارغاً.")
                }
                runStreamWithUnaryFallback(
                    primary = primary,
                    fallback = fallback,
                    primaryTimeoutMs = 15_000L,
                    fallbackTimeoutMs = 28_000L,
                    streamCall = { model ->
                        model.generateContent(prompt).text?.trim().orEmpty()
                    },
                    unaryFallbackCall = { model ->
                        model.generateContent(prompt).text?.trim().orEmpty()
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiApiException) {
            throw e
        } catch (e: Exception) {
            val causeSummary = buildCauseSummary(e)
            Log.e(TAG, "Firebase AI OCR failed: $causeSummary", e)
            throw mapToAiApiException(e, causeSummary)
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Extracts text from 2-4 scanned page images in a single multimodal Gemini request using
     * strict `===PAGE_<1-based>===` markers so requests and App Check overhead are cut significantly.
     * Falls back cleanly if the caller receives missing markers for any page.
     */
    suspend fun extractTextFromImagesBatch(pages: List<Pair<Int, ByteArray>>): Map<Int, String> {
        if (pages.isEmpty()) return emptyMap()
        if (pages.size == 1) {
            val (idx, bytes) = pages.first()
            val text = extractTextFromImage(bytes)
            return if (text.isBlank()) emptyMap() else mapOf(idx to text)
        }
        val decoded = mutableListOf<Pair<Int, android.graphics.Bitmap>>()
        try {
            for ((idx, bytes) in pages) {
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
                decoded.add(idx to bmp)
            }
            if (decoded.isEmpty()) {
                throw AiApiException("تعذر قراءة بيانات صور الدفعة لاستخراج النص.")
            }
            val markerGuide = decoded.joinToString("\n") { (idx, _) -> "===PAGE_${idx + 1}===" }
            val sys = "أنت أداة OCR دقيقة للغة العربية والإنجليزية. استخرج كل النص من كل صورة حرفياً وبنفس الترتيب دون شرح أو حذف. افصل كل صفحة باستخدام العلامة المحددة بالضبط."
            val prompt: Content = content {
                text(
                    "أرفقت لك ${decoded.size} صفحات من مستند بالترتيب. استخرج كل النص داخل كل صفحة وضع قبل نص كل صفحة العلامة المطابقة لها في سطر مستقل:\n$markerGuide\nلا تكتب أي مقدمة أو شرح."
                )
                decoded.forEach { (idx, bmp) ->
                    text("الصورة التالية هي الصفحة ===PAGE_${idx + 1}===:")
                    image(bmp)
                }
            }
            val raw = withAppCheckRetry {
                val primary = createModel(PRIMARY_FAST_MODEL, ThinkingLevel.MINIMAL, sys, 8192)
                val fallback = createModel(FALLBACK_QUALITY_MODEL, ThinkingLevel.LOW, sys, 8192)
                runStreamWithUnaryFallback(
                    primary = primary,
                    fallback = fallback,
                    primaryTimeoutMs = 26_000L,
                    fallbackTimeoutMs = 42_000L,
                    streamCall = { model -> model.generateContent(prompt).text?.trim().orEmpty() },
                    unaryFallbackCall = { model -> model.generateContent(prompt).text?.trim().orEmpty() }
                )
            }
            return com.example.data.parser.ParallelPageProcessor.parseBatchedPageOutput(
                raw = raw,
                requestedZeroBasedIndices = decoded.map { it.first }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiApiException) {
            throw e
        } catch (e: Exception) {
            val causeSummary = buildCauseSummary(e)
            Log.e(TAG, "Firebase AI batch OCR failed: $causeSummary", e)
            throw mapToAiApiException(e, causeSummary)
        } finally {
            decoded.forEach { (_, bmp) -> runCatching { bmp.recycle() } }
        }
    }

    private fun buildTimeRangeInstruction(startMinute: Int?, endMinute: Int?): String {
        val s = startMinute?.coerceAtLeast(0)
        val e = endMinute?.coerceAtLeast(0)
        return when {
            s != null && e != null && e > s ->
                " IMPORTANT: Transcribe ONLY the segment from [${"%02d:00".format(Locale.US, s)}] to [${"%02d:00".format(Locale.US, e)}]. Skip everything outside this window."
            e != null && e > 0 ->
                " IMPORTANT: Transcribe ONLY from the start [00:00] up to [${"%02d:00".format(Locale.US, e)}]. Stop after minute $e."
            s != null && s > 0 ->
                " IMPORTANT: Start transcribing ONLY from [${"%02d:00".format(Locale.US, s)}] onward to the end of the media."
            else -> ""
        }
    }

    suspend fun transcribeAudio(
        audioBytes: ByteArray,
        mimeType: String,
        languageName: String = "Arabic",
        startMinute: Int? = null,
        endMinute: Int? = null
    ): String {
        if (audioBytes.isEmpty()) return ""
        val rangeHint = buildTimeRangeInstruction(startMinute, endMinute)
        val sys = "You are a precise verbatim speech-to-text transcriber. Transcribe all spoken words accurately with approximate timestamps [MM:SS] every ~30 seconds. Do not summarize or invent words. Preserve the original spoken language (hint: often $languageName or English).$rangeHint"
        try {
            return withAppCheckRetry {
                val primary = createModel(PRIMARY_FAST_MODEL, ThinkingLevel.MINIMAL, sys, 16384)
                val fallback = createModel(FALLBACK_QUALITY_MODEL, ThinkingLevel.LOW, sys, 16384)
                val prompt: Content = content {
                    inlineData(audioBytes, mimeType)
                    text("Transcribe all spoken speech from this audio track verbatim with periodic [MM:SS] timestamps.$rangeHint If there is no speech at all, return an empty string.")
                }
                runStreamWithUnaryFallback(
                    primary = primary,
                    fallback = fallback,
                    primaryTimeoutMs = 95_000L,
                    fallbackTimeoutMs = 115_000L,
                    streamCall = { model ->
                        val accumulated = StringBuilder()
                        model.generateContentStream(prompt).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) accumulated.append(delta)
                        }
                        accumulated.toString().trim()
                    },
                    unaryFallbackCall = { model ->
                        model.generateContent(prompt).text?.trim().orEmpty()
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiApiException) {
            throw e
        } catch (e: Exception) {
            val causeSummary = buildCauseSummary(e)
            Log.e(TAG, "Firebase AI audio transcription failed: $causeSummary", e)
            throw mapToAiApiException(e, causeSummary)
        }
    }

    suspend fun transcribeVideoUrl(
        videoUrl: String,
        mimeType: String = "video/mp4",
        languageName: String = "Arabic",
        startMinute: Int? = null,
        endMinute: Int? = null
    ): String {
        if (videoUrl.isBlank()) return ""
        val rangeHint = buildTimeRangeInstruction(startMinute, endMinute)
        val sys = "You are a precise video transcript extractor. Produce a complete verbatim transcript of the spoken content in the video with approximate timestamps [MM:SS] every ~30 seconds, plus key on-screen text if essential. Do not summarize.$rangeHint"
        try {
            return withAppCheckRetry {
                val primary = createModel(PRIMARY_FAST_MODEL, ThinkingLevel.MINIMAL, sys, 16384)
                val fallback = createModel(FALLBACK_QUALITY_MODEL, ThinkingLevel.LOW, sys, 16384)
                val prompt: Content = content {
                    fileData(videoUrl, mimeType)
                    text("Extract a full verbatim transcript of everything spoken in this video in its original spoken language (user language: $languageName). Include [MM:SS] timestamps.$rangeHint")
                }
                runStreamWithUnaryFallback(
                    primary = primary,
                    fallback = fallback,
                    primaryTimeoutMs = 80_000L,
                    fallbackTimeoutMs = 100_000L,
                    streamCall = { model ->
                        val accumulated = StringBuilder()
                        model.generateContentStream(prompt).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) accumulated.append(delta)
                        }
                        accumulated.toString().trim()
                    },
                    unaryFallbackCall = { model ->
                        model.generateContent(prompt).text?.trim().orEmpty()
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiApiException) {
            throw e
        } catch (e: Exception) {
            val causeSummary = buildCauseSummary(e)
            Log.e(TAG, "Firebase AI video URL transcription failed: $causeSummary", e)
            throw mapToAiApiException(e, causeSummary)
        }
    }

    private fun mapToAiApiException(e: Exception, causeSummary: String): AiApiException {
        val lower = causeSummary.lowercase()
        val isRate = e is QuotaExceededException || lower.contains("429") || lower.contains("quota")
        val isAppCheck = lower.contains("403") || lower.contains("app check") || lower.contains("attestation") || lower.contains("recaptcha") || lower.contains("permission")
        val isMissingConfig = lower.contains("default firebaseapp") || lower.contains("firebase app") || lower.contains("not initialized")
        val isNetwork = lower.contains("unable to resolve host") || lower.contains("failed to connect") || lower.contains("network") || lower.contains("firewall") || lower.contains("ssl")
        val displayCause = e.cause?.localizedMessage?.takeIf { it.isNotBlank() }
            ?: e.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "تعذر الاتصال بخدمة Gemini المدمجة."
        return AiApiException(
            message = when {
                isRate -> "خادم Gemini أعاد حد طلبات مؤقت (429). انتظر قليلاً وأعد المحاولة أو استخدم مفتاحك الشخصي من الإعدادات."
                isAppCheck -> "حجب خادم Firebase الطلب عبر App Check (403) — يحدث هذا غالباً في نسخ APK المثبتة خارج AI Studio أو عند عدم تطابق شهادة التوقيع.\nالسبب: $displayCause\nالحل المضمون: افتح «الإعدادات» واختر «Gemini API (مفتاح خاص)» وضع مفتاحك الشخصي لتجاوز Firebase تماماً."
                isMissingConfig -> "هذه النسخة (APK) تم بناؤها بدون ملف إعدادات Firebase (app/google-services.json).\nالسبب: $displayCause\nالحل الفوري: افتح «الإعدادات» واختر «Gemini API (مفتاح خاص)» وضع مفتاحك الشخصي من aistudio.google.com/apikey."
                isNetwork -> "مشكلة اتصال أو جدار حماية/شبكة تمنع الوصول إلى خادم Firebase ($displayCause). تحقق من الإنترنت أو جرّب إيقاف مانع الإعلانات/VPN."
                else -> "خطأ في Gemini المدمج: $displayCause"
            },
            isRateLimit = isRate,
            isQuotaOrAuth = isAppCheck || isMissingConfig
        )
    }

    @OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)
    suspend fun synthesizeSpeech(
        text: String,
        voiceName: String = "Kore",
        languageCode: String? = null
    ): SynthesizedAudio {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            throw AiApiException("النص المرسل للقراءة الصوتية فارغ.")
        }
        try {
            return withAppCheckRetry {
                val speechCfg = if (!languageCode.isNullOrBlank()) {
                    SpeechConfig(voice = Voice(voiceName), languageCode = languageCode)
                } else {
                    SpeechConfig(voice = Voice(voiceName))
                }
                val model = Firebase.ai.generativeModel(
                    modelName = GEMINI_TTS_MODEL,
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.AUDIO)
                        speechConfig = speechCfg
                    }
                )
                withTimeout(45_000L) {
                    val response = model.generateContent(cleanText)
                    val part = response.candidates
                        .firstOrNull()
                        ?.content
                        ?.parts
                        ?.filterIsInstance<InlineDataPart>()
                        ?.firstOrNull { it.inlineData.isNotEmpty() }
                        ?: throw AiApiException("لم يُعد نموذج الصوت (Gemini TTS) بيانات صوتية.")
                    val mime = part.mimeType
                    val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24_000
                    SynthesizedAudio(
                        pcmOrAudioBytes = part.inlineData,
                        mimeType = mime,
                        sampleRateHz = rate
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini TTS timed out", e)
            throw AiApiException("انتهت مهلة توليد الصوت بـ Gemini. أعد المحاولة أو بدّل إلى صوت الجهاز.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiApiException) {
            throw e
        } catch (e: Exception) {
            val cause = buildCauseSummary(e)
            Log.e(TAG, "Gemini TTS failed: $cause", e)
            throw mapToAiApiException(e, cause)
        }
    }

    val activeModelLabel: String
        get() = "$PRIMARY_FAST_MODEL (فائق السرعة)"
}
