package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import android.util.Log
import com.example.data.ai.AiApiException
import com.example.data.ai.FirebaseAiService
import com.example.data.ai.SynthesizedAudio
import com.example.data.ai.isFirebaseInitialized
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.AppLanguage
import com.example.data.model.GeminiVoice
import com.example.data.model.PodcastTurn
import com.example.data.model.TtsEngine
import com.example.data.model.TtsUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.PI

private const val TAG = "SummaryTtsManager"
private const val GEMINI_TTS_REST_MODEL = "gemini-3.1-flash-tts-preview"
private const val MAX_CHUNK_CHARS = 550
private const val MAX_CACHE_ENTRIES = 24

class SummaryTtsManager(
    context: Context,
    private val firebaseAiProvider: (() -> FirebaseAiService)? = null
) {
    private val appContext = context.applicationContext
    private val firebaseAi: FirebaseAiService by lazy {
        firebaseAiProvider?.invoke() ?: FirebaseAiService(appContext)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(TtsUiState())
    val state: StateFlow<TtsUiState> = _state.asStateFlow()

    private val restClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private var chunks: List<String> = emptyList()
    private var turnVoices: List<GeminiVoice?> = emptyList()
    private var turnPitches: List<Float> = emptyList()
    private var turnSpeakers: List<Pair<String, Boolean>> = emptyList()
    private var isPodcastModeFlag = false
    private var currentSettings: ApiSettings = ApiSettings()
    private var playbackJob: Job? = null
    private var prefetchJob: Job? = null
    private val trackLock = Any()
    @Volatile
    private var activeTrack: AudioTrack? = null
    @Volatile
    private var isPausedFlag = false
    private var pausedSampleOffset = 0

    // Bounded LRU cache: key = "${voice.voiceName}|${lang.code}|$chunkIndex"
    private val audioCache = object : LinkedHashMap<String, SynthesizedAudio>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SynthesizedAudio>?): Boolean {
            return size > MAX_CACHE_ENTRIES
        }
    }

    private var deviceTts: TextToSpeech? = null
    private var deviceTtsReady = false

    init {
        TtsPlaybackService.onToggleCallback = { scope.launch { togglePlayPause() } }
        TtsPlaybackService.onNextCallback = { scope.launch { skipNext() } }
        TtsPlaybackService.onPrevCallback = { scope.launch { skipPrevious() } }
        TtsPlaybackService.onStopCallback = { scope.launch { stop() } }
    }

    private fun syncNotification(isPlaying: Boolean) {
        val st = _state.value
        if (!st.isActive) {
            TtsPlaybackService.stop(appContext)
            return
        }
        val subtitle = "${st.currentChunkIndex + 1}/${st.totalChunks.coerceAtLeast(1)}"
        TtsPlaybackService.startOrUpdate(
            context = appContext,
            title = st.activeTitle,
            subtitle = subtitle,
            isPlaying = isPlaying
        )
    }

    fun applySettings(settings: ApiSettings) {
        currentSettings = settings
        _state.update {
            it.copy(
                engine = settings.ttsSettings.engine,
                voice = settings.ttsSettings.voice,
                speed = settings.ttsSettings.speed.coerceIn(0.25f, 5.0f)
            )
        }
    }

    fun startReading(title: String, markdownContent: String, settings: ApiSettings) {
        currentSettings = settings
        val cleaned = cleanMarkdownForSpeech(markdownContent)
        val newChunks = splitIntoSpeechChunks(cleaned, MAX_CHUNK_CHARS)
        if (newChunks.isEmpty()) return

        stopInternal(clearActive = false)
        chunks = newChunks
        turnVoices = emptyList()
        turnPitches = emptyList()
        turnSpeakers = emptyList()
        isPodcastModeFlag = false
        pausedSampleOffset = 0
        isPausedFlag = false

        _state.update {
            TtsUiState(
                isActive = true,
                isPlaying = false,
                isLoading = true,
                activeTitle = title,
                activeSourceText = markdownContent,
                currentChunkIndex = 0,
                totalChunks = newChunks.size,
                currentChunkPreview = newChunks.first(),
                chunkProgress = 0f,
                engine = settings.ttsSettings.engine,
                voice = settings.ttsSettings.voice,
                speed = settings.ttsSettings.speed.coerceIn(0.25f, 5.0f),
                isPodcastMode = false,
                activeSpeakerName = "",
                activeSpeakerIsHostB = false,
                errorMessage = null
            )
        }
        playFromChunk(0, startOffsetSamples = 0)
        syncNotification(isPlaying = true)
    }

    /**
     * Plays a true two-host natural spoken Audio Podcast:
     * - Automatically alternates Gemini AI voices (male PUCK ↔ female KORE) per speaker turn
     * - Prefetches the next speaker's voice clip in parallel for gap-free dialogue
     * - Seamlessly uses Device TTS with distinct speaker pitch if Gemini TTS isn't available
     */
    fun startPodcast(
        title: String,
        turns: List<PodcastTurn>,
        rawTranscript: String,
        settings: ApiSettings
    ) {
        if (turns.isEmpty()) {
            startReading(title, rawTranscript, settings)
            return
        }
        currentSettings = settings
        val canUseGeminiTts = when (settings.activeProvider) {
            AiProviderType.BUILT_IN_GEMINI -> isFirebaseInitialized(appContext)
            AiProviderType.GEMINI -> settings.effectiveApiKey.isNotBlank()
            else -> false
        }
        val effectiveEngine = if (canUseGeminiTts && settings.ttsSettings.engine == TtsEngine.GEMINI_AI) {
            TtsEngine.GEMINI_AI
        } else {
            TtsEngine.DEVICE_TTS
        }

        stopInternal(clearActive = false)
        chunks = turns.map { it.text }
        turnVoices = turns.map { it.voice }
        turnPitches = turns.map { it.devicePitch }
        turnSpeakers = turns.map { it.speakerName to it.isHostB }
        isPodcastModeFlag = true
        pausedSampleOffset = 0
        isPausedFlag = false

        val firstTurn = turns.first()
        _state.update {
            TtsUiState(
                isActive = true,
                isPlaying = false,
                isLoading = true,
                activeTitle = title,
                activeSourceText = rawTranscript,
                currentChunkIndex = 0,
                totalChunks = turns.size,
                currentChunkPreview = firstTurn.text,
                chunkProgress = 0f,
                engine = effectiveEngine,
                voice = firstTurn.voice,
                speed = settings.ttsSettings.speed.coerceIn(0.25f, 5.0f),
                isPodcastMode = true,
                activeSpeakerName = firstTurn.speakerName,
                activeSpeakerIsHostB = firstTurn.isHostB,
                errorMessage = null
            )
        }
        playFromChunk(0, startOffsetSamples = 0)
        syncNotification(isPlaying = true)
    }

    fun togglePlayPause() {
        val st = _state.value
        if (!st.isActive || chunks.isEmpty()) return

        if (st.isPlaying) {
            pause()
        } else if (st.errorMessage != null) {
            _state.update { it.copy(errorMessage = null) }
            playFromChunk(st.currentChunkIndex, startOffsetSamples = 0)
            syncNotification(isPlaying = true)
        } else {
            isPausedFlag = false
            playFromChunk(st.currentChunkIndex, startOffsetSamples = pausedSampleOffset)
            syncNotification(isPlaying = true)
        }
    }

    fun pause() {
        isPausedFlag = true
        playbackJob?.cancel()
        playbackJob = null
        releaseActiveTrack()
        runCatching { deviceTts?.stop() }
        _state.update { it.copy(isPlaying = false, isLoading = false) }
        syncNotification(isPlaying = false)
    }

    fun stop() {
        stopInternal(clearActive = true)
        TtsPlaybackService.stop(appContext)
    }

    fun skipNext() {
        if (chunks.isEmpty()) return
        val next = (_state.value.currentChunkIndex + 1).coerceAtMost(chunks.lastIndex)
        if (next == _state.value.currentChunkIndex && _state.value.isPlaying) return
        pausedSampleOffset = 0
        isPausedFlag = false
        playFromChunk(next, startOffsetSamples = 0)
    }

    fun skipPrevious() {
        if (chunks.isEmpty()) return
        val prev = (_state.value.currentChunkIndex - 1).coerceAtLeast(0)
        pausedSampleOffset = 0
        isPausedFlag = false
        playFromChunk(prev, startOffsetSamples = 0)
    }

    fun seekToChunk(index: Int) {
        if (chunks.isEmpty()) return
        val safe = index.coerceIn(0, chunks.lastIndex)
        pausedSampleOffset = 0
        isPausedFlag = false
        playFromChunk(safe, startOffsetSamples = 0)
    }

    /**
     * Live-swaps both podcast host voices, speaker names, and Device-TTS fallback pitches
     * without regenerating the script. Restarts the current turn seamlessly if playing.
     */
    fun updatePodcastVoices(
        hostAVoice: GeminiVoice,
        hostBVoice: GeminiVoice,
        hostAPitch: Float,
        hostBPitch: Float,
        hostAName: String,
        hostBName: String
    ) {
        if (!isPodcastModeFlag || chunks.isEmpty()) return
        turnVoices = turnSpeakers.map { (_, isB) -> if (isB) hostBVoice else hostAVoice }
        turnPitches = turnSpeakers.map { (_, isB) -> if (isB) hostBPitch else hostAPitch }
        turnSpeakers = turnSpeakers.map { (_, isB) -> (if (isB) hostBName else hostAName) to isB }
        val idx = _state.value.currentChunkIndex.coerceIn(0, chunks.lastIndex)
        val activePair = turnSpeakers[idx]
        val activeVoice = turnVoices[idx] ?: _state.value.voice
        _state.update {
            it.copy(
                voice = activeVoice,
                activeSpeakerName = activePair.first,
                activeSpeakerIsHostB = activePair.second
            )
        }
        if (_state.value.isPlaying && !isPausedFlag) {
            playFromChunk(idx, startOffsetSamples = 0)
        } else {
            pausedSampleOffset = 0
        }
    }

    /**
     * Plays a brief standalone sample so users can audition any podcast voice before playing.
     */
    fun previewVoice(
        voice: GeminiVoice,
        pitch: Float,
        sampleText: String,
        settings: ApiSettings
    ) {
        if (sampleText.isBlank()) return
        currentSettings = settings
        val canUseGeminiTts = when (settings.activeProvider) {
            AiProviderType.BUILT_IN_GEMINI -> isFirebaseInitialized(appContext)
            AiProviderType.GEMINI -> settings.effectiveApiKey.isNotBlank()
            else -> false
        }
        val effectiveEngine = if (canUseGeminiTts && settings.ttsSettings.engine == TtsEngine.GEMINI_AI) {
            TtsEngine.GEMINI_AI
        } else {
            TtsEngine.DEVICE_TTS
        }
        stopInternal(clearActive = false)
        chunks = listOf(sampleText)
        turnVoices = listOf(voice)
        turnPitches = listOf(pitch)
        turnSpeakers = listOf(voice.voiceName to voice.isFemale)
        isPodcastModeFlag = true
        pausedSampleOffset = 0
        isPausedFlag = false
        _state.update {
            TtsUiState(
                isActive = true,
                isPlaying = false,
                isLoading = true,
                activeTitle = "🎙️ ${voice.voiceName}",
                activeSourceText = sampleText,
                currentChunkIndex = 0,
                totalChunks = 1,
                currentChunkPreview = sampleText,
                chunkProgress = 0f,
                engine = effectiveEngine,
                voice = voice,
                speed = settings.ttsSettings.speed.coerceIn(0.25f, 5.0f),
                isPodcastMode = true,
                activeSpeakerName = voice.voiceName,
                activeSpeakerIsHostB = voice.isFemale,
                errorMessage = null
            )
        }
        playFromChunk(0, startOffsetSamples = 0)
    }

    fun updateSpeed(speed: Float) {
        val safe = speed.coerceIn(0.25f, 5.0f)
        currentSettings = currentSettings.copy(
            ttsSettings = currentSettings.ttsSettings.copy(speed = safe)
        )
        _state.update { it.copy(speed = safe) }

        if (_state.value.engine == TtsEngine.DEVICE_TTS) {
            runCatching { deviceTts?.setSpeechRate(safe) }
            if (_state.value.isPlaying) {
                playFromChunk(_state.value.currentChunkIndex, startOffsetSamples = 0)
            }
        }
        // For GEMINI_AI, playPcmWithVariableSpeed reads _state.value.speed on its own loop thread
        // (avoiding cross-thread AudioTrack mutation / wrong speed during overlap-add stretching).
    }

    fun updateVoice(voice: GeminiVoice) {
        currentSettings = currentSettings.copy(
            ttsSettings = currentSettings.ttsSettings.copy(voice = voice)
        )
        _state.update { it.copy(voice = voice, errorMessage = null) }
        if (_state.value.isActive && _state.value.engine == TtsEngine.GEMINI_AI && (_state.value.isPlaying || _state.value.isLoading)) {
            pausedSampleOffset = 0
            playFromChunk(_state.value.currentChunkIndex, startOffsetSamples = 0)
        }
    }

    fun updateEngine(engine: TtsEngine) {
        currentSettings = currentSettings.copy(
            ttsSettings = currentSettings.ttsSettings.copy(engine = engine)
        )
        _state.update { it.copy(engine = engine, errorMessage = null) }
        if (_state.value.isActive && chunks.isNotEmpty()) {
            pausedSampleOffset = 0
            isPausedFlag = false
            playFromChunk(_state.value.currentChunkIndex, startOffsetSamples = 0)
        }
    }

    fun retryCurrentChunk() {
        if (chunks.isEmpty()) return
        _state.update { it.copy(errorMessage = null) }
        pausedSampleOffset = 0
        isPausedFlag = false
        playFromChunk(_state.value.currentChunkIndex, startOffsetSamples = 0)
    }

    fun release() {
        stopInternal(clearActive = true)
        audioCache.clear()
        runCatching { deviceTts?.shutdown() }
        deviceTts = null
        deviceTtsReady = false
        scope.cancel()
    }

    private fun stopInternal(clearActive: Boolean) {
        isPausedFlag = false
        pausedSampleOffset = 0
        playbackJob?.cancel()
        playbackJob = null
        prefetchJob?.cancel()
        prefetchJob = null
        releaseActiveTrack()
        runCatching { deviceTts?.stop() }
        if (clearActive) {
            chunks = emptyList()
            turnVoices = emptyList()
            turnPitches = emptyList()
            turnSpeakers = emptyList()
            isPodcastModeFlag = false
            _state.update {
                it.copy(
                    isActive = false,
                    isPlaying = false,
                    isLoading = false,
                    currentChunkIndex = 0,
                    totalChunks = 0,
                    currentChunkPreview = "",
                    chunkProgress = 0f,
                    isPodcastMode = false,
                    activeSpeakerName = "",
                    activeSpeakerIsHostB = false,
                    errorMessage = null
                )
            }
        } else {
            _state.update { it.copy(isPlaying = false, isLoading = false, errorMessage = null) }
        }
    }

    private fun playFromChunk(startIndex: Int, startOffsetSamples: Int) {
        playbackJob?.cancel()
        prefetchJob?.cancel()
        releaseActiveTrack()
        runCatching { deviceTts?.stop() }

        playbackJob = scope.launch {
            var idx = startIndex.coerceIn(0, (chunks.size - 1).coerceAtLeast(0))
            var offsetSamples = startOffsetSamples

            while (idx in chunks.indices && isActive && !isPausedFlag) {
                val chunkText = chunks[idx]
                val speakerPair = turnSpeakers.getOrNull(idx)
                val voiceOverride = turnVoices.getOrNull(idx)
                val isHostB = speakerPair?.second ?: false
                _state.update {
                    it.copy(
                        isActive = true,
                        isLoading = true,
                        isPlaying = false,
                        currentChunkIndex = idx,
                        totalChunks = chunks.size,
                        currentChunkPreview = chunkText,
                        chunkProgress = if (offsetSamples == 0) 0f else it.chunkProgress,
                        voice = voiceOverride ?: it.voice,
                        activeSpeakerName = speakerPair?.first.orEmpty(),
                        activeSpeakerIsHostB = isHostB,
                        errorMessage = null
                    )
                }

                try {
                    if (_state.value.engine == TtsEngine.GEMINI_AI) {
                        val audio = fetchOrGetCachedGeminiAudio(idx, chunkText, voiceOverride)
                        if (!isActive || isPausedFlag) return@launch

                        // Prefetch next chunk/turn with its actual speaker voice in parallel
                        if (idx + 1 in chunks.indices) {
                            prefetchChunk(idx + 1, chunks[idx + 1], turnVoices.getOrNull(idx + 1))
                        }

                        _state.update { it.copy(isLoading = false, isPlaying = true) }
                        syncNotification(isPlaying = true)
                        playPcmWithVariableSpeed(audio, offsetSamples)
                        offsetSamples = 0
                    } else {
                        val pitch = if (isPodcastModeFlag) (turnPitches.getOrNull(idx) ?: if (isHostB) 1.14f else 0.90f) else 1.0f
                        _state.update { it.copy(isLoading = false, isPlaying = true, chunkProgress = 0f) }
                        syncNotification(isPlaying = true)
                        speakWithDeviceTts(chunkText, _state.value.speed, currentSettings.appLanguage, pitch)
                        offsetSamples = 0
                        _state.update { it.copy(chunkProgress = 1f) }
                    }
                    idx++
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    // Seamless fallback: if Gemini AI TTS fails during podcast playback, switch automatically to Device TTS with distinct host pitches
                    if (isPodcastModeFlag && _state.value.engine == TtsEngine.GEMINI_AI) {
                        Log.w(TAG, "Gemini podcast TTS failed at turn $idx; falling back seamlessly to Device TTS", e)
                        _state.update { it.copy(engine = TtsEngine.DEVICE_TTS, errorMessage = null) }
                        offsetSamples = 0
                        continue
                    }
                    Log.e(TAG, "TTS playback failed at chunk $idx", e)
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isPlaying = false,
                            errorMessage = e.message ?: "تعذر تشغيل القراءة الصوتية."
                        )
                    }
                    syncNotification(isPlaying = false)
                    return@launch
                }
            }

            if (!isPausedFlag) {
                pausedSampleOffset = 0
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isLoading = false,
                        chunkProgress = 1f
                    )
                }
                syncNotification(isPlaying = false)
            }
        }
    }

    private fun prefetchChunk(index: Int, text: String, voiceOverride: GeminiVoice? = null) {
        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            runCatching {
                fetchOrGetCachedGeminiAudio(index, text, voiceOverride)
            }
        }
    }

    private suspend fun fetchOrGetCachedGeminiAudio(
        index: Int,
        text: String,
        voiceOverride: GeminiVoice? = null
    ): SynthesizedAudio {
        val voice = voiceOverride ?: _state.value.voice
        val lang = currentSettings.appLanguage
        val key = "${currentSettings.activeProvider.name}|${voice.voiceName}|${lang.code}|$index|${text.hashCode()}"
        synchronized(audioCache) {
            audioCache[key]?.let { return it }
        }

        val bcp47 = when (lang) {
            AppLanguage.AR -> "ar-EG"
            AppLanguage.EN -> "en-US"
            AppLanguage.FR -> "fr-FR"
            AppLanguage.DE -> "de-DE"
            AppLanguage.IT -> "it-IT"
            AppLanguage.ES -> "es-ES"
            AppLanguage.NL -> "nl-NL"
            AppLanguage.COP -> null
            AppLanguage.TR -> "tr-TR"
            AppLanguage.PT -> "pt-BR"
            AppLanguage.RU -> "ru-RU"
            AppLanguage.ID -> "id-ID"
            AppLanguage.ZH -> "zh-CN"
            AppLanguage.JA -> "ja-JP"
            AppLanguage.HI -> "hi-IN"
            AppLanguage.UR -> "ur-PK"
            AppLanguage.FA -> "fa-IR"
            AppLanguage.HE -> "he-IL"
            AppLanguage.KO -> "ko-KR"
            AppLanguage.VI -> "vi-VN"
            AppLanguage.TH -> "th-TH"
            AppLanguage.PL -> "pl-PL"
            AppLanguage.UK -> "uk-UA"
            AppLanguage.EL -> "el-GR"
            AppLanguage.SV -> "sv-SE"
            AppLanguage.DA -> "da-DK"
            AppLanguage.NO -> "nb-NO"
            AppLanguage.FI -> "fi-FI"
            AppLanguage.CS -> "cs-CZ"
            AppLanguage.RO -> "ro-RO"
            AppLanguage.HU -> "hu-HU"
            AppLanguage.BG -> "bg-BG"
            AppLanguage.SR -> "sr-RS"
            AppLanguage.HR -> "hr-HR"
            AppLanguage.MS -> "ms-MY"
            AppLanguage.TL -> "fil-PH"
            AppLanguage.BN -> "bn-BD"
            AppLanguage.SW -> "sw-KE"
            AppLanguage.AZ -> "az-AZ"
            AppLanguage.KK -> "kk-KZ"
            AppLanguage.UZ -> "uz-UZ"
            AppLanguage.KA -> "ka-GE"
            AppLanguage.HY -> "hy-AM"
            AppLanguage.SQ -> "sq-AL"
            AppLanguage.MK -> "mk-MK"
            AppLanguage.SL -> "sl-SI"
            AppLanguage.SK -> "sk-SK"
            AppLanguage.ET -> "et-EE"
            AppLanguage.LV -> "lv-LV"
            AppLanguage.LT -> "lt-LT"
            AppLanguage.IS -> "is-IS"
            AppLanguage.CA -> "ca-ES"
            AppLanguage.GL -> "gl-ES"
            AppLanguage.EU -> "eu-ES"
            AppLanguage.TA -> "ta-IN"
            AppLanguage.TE -> "te-IN"
            AppLanguage.ML -> "ml-IN"
            AppLanguage.AM -> "am-ET"
            else -> if (lang.isAncient) null else lang.code
        }

        val activeProvider = currentSettings.activeProvider
        val directApiKey = currentSettings.effectiveApiKey

        val result = withContext(Dispatchers.IO) {
            when (activeProvider) {
                AiProviderType.BUILT_IN_GEMINI -> {
                    if (!isFirebaseInitialized(appContext)) {
                        throw AiApiException(
                            "توليد الصوت عبر «Gemini المدمج» يتطلب تهيئة Firebase في النسخة. يمكنك التبديل إلى «صوت الجهاز» للعمل فوراً."
                        )
                    }
                    firebaseAi.synthesizeSpeech(
                        text = text,
                        voiceName = voice.voiceName,
                        languageCode = bcp47
                    )
                }
                AiProviderType.GEMINI -> {
                    if (directApiKey.isBlank()) {
                        throw AiApiException(
                            "أدخل مفتاح «Gemini API (مفتاح خاص)» في الإعدادات لتشغيل صوت Gemini، أو بدّل إلى «صوت الجهاز»."
                        )
                    }
                    synthesizeViaGeminiRest(
                        apiKey = directApiKey,
                        text = text,
                        voiceName = voice.voiceName,
                        languageCode = bcp47
                    )
                }
                else -> {
                    throw AiApiException(
                        "صوت Gemini بالذكاء الاصطناعي يعمل عند اختيار «Gemini المدمج» أو «Gemini API (مفتاح خاص)» في الإعدادات. يمكنك التبديل إلى «صوت الجهاز» للقراءة الفورية."
                    )
                }
            }
        }

        synchronized(audioCache) {
            audioCache[key] = result
        }
        return result
    }

    private fun synthesizeViaGeminiRest(
        apiKey: String,
        text: String,
        voiceName: String,
        languageCode: String?
    ): SynthesizedAudio {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_TTS_REST_MODEL:generateContent"
        val voiceConfig = JSONObject().put(
            "prebuiltVoiceConfig",
            JSONObject().put("voiceName", voiceName)
        )
        val speechConfig = JSONObject().put("voiceConfig", voiceConfig)
        if (!languageCode.isNullOrBlank()) {
            speechConfig.put("languageCode", languageCode)
        }
        val payload = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", text))
                    )
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put("speechConfig", speechConfig)
            )

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        restClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw AiApiException("فشل طلب Gemini TTS (${response.code}). تحقق من صلاحية المفتاح أو بدّل إلى صوت الجهاز.")
            }
            val json = JSONObject(bodyStr)
            val parts = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            var part: JSONObject? = null
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val candidate = parts.optJSONObject(i)?.optJSONObject("inlineData")
                    if (candidate != null && !candidate.isNull("data") && candidate.optString("data").isNotBlank()) {
                        part = candidate
                        break
                    }
                }
            }
            if (part == null) {
                throw AiApiException("لم يُعد خادم Gemini بيانات صوتية.")
            }
            val mime = part.optString("mimeType", "audio/L16;codec=pcm;rate=24000")
            val b64 = part.optString("data", "")
            if (b64.isBlank()) throw AiApiException("البيانات الصوتية المستلمة فارغة.")
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24_000
            return SynthesizedAudio(bytes, mime, rate)
        }
    }

    /**
     * Plays raw 16-bit mono PCM (strips 44-byte WAV header if present) with reliable
     * variable-speed playback across the full 0.25x - 5.0x range.
     * Uses native AudioTrack PlaybackParams when accepted by HAL, and seamlessly falls
     * back to pitch-preserving overlap-add time stretching in Kotlin for extreme speeds.
     */
    private suspend fun playPcmWithVariableSpeed(
        audio: SynthesizedAudio,
        startOffsetSamples: Int
    ) = withContext(Dispatchers.IO) {
        val raw = stripWavHeaderIfPresent(audio.pcmOrAudioBytes)
        val totalSamples = raw.size / 2
        if (totalSamples <= 0) return@withContext

        val sampleRate = audio.sampleRateHz.coerceIn(8_000, 48_000)
        val samples = ShortArray(totalSamples)
        ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        synchronized(trackLock) {
            activeTrack = track
        }

        try {
            val initialSpeed = _state.value.speed.coerceIn(0.25f, 5.0f)
            val nativeSpeedOk = runCatching {
                track.playbackParams = PlaybackParams().setSpeed(initialSpeed).setPitch(1.0f)
            }.isSuccess
            var lastAppliedNativeSpeed = if (nativeSpeedOk) initialSpeed else -1f
            var wasUsingOverlapAdd = false

            track.play()

            val windowSize = (sampleRate * 0.04).toInt().coerceIn(512, 2048) // 40ms window
            val hopOut = windowSize / 2
            val hann = FloatArray(windowSize) { i ->
                (0.5 * (1.0 - cos(2.0 * PI * i / (windowSize - 1)))).toFloat()
            }
            val outBuf = ShortArray(hopOut)
            val overlap = FloatArray(hopOut)

            var pos = startOffsetSamples.coerceIn(0, (totalSamples - 1).coerceAtLeast(0))
            val nativeChunk = ShortArray(min(hopOut * 2, 2048))

            while (pos < totalSamples && currentCoroutineContext().isActive && !isPausedFlag) {
                val speed = _state.value.speed.coerceIn(0.25f, 5.0f)

                if (nativeSpeedOk && speed in 0.5f..2.0f) {
                    wasUsingOverlapAdd = false
                    val count = min(nativeChunk.size, totalSamples - pos)
                    System.arraycopy(samples, pos, nativeChunk, 0, count)
                    if (kotlin.math.abs(speed - lastAppliedNativeSpeed) > 0.01f) {
                        runCatching {
                            track.playbackParams = PlaybackParams().setSpeed(speed).setPitch(1.0f)
                            lastAppliedNativeSpeed = speed
                        }
                    }
                    val written = track.write(nativeChunk, 0, count)
                    if (written <= 0) break
                    pos += written
                } else {
                    // Pitch-preserving overlap-add time-stretching for full 0.25x - 5.0x range
                    if (!wasUsingOverlapAdd) {
                        overlap.fill(0f)
                        wasUsingOverlapAdd = true
                    }
                    if (nativeSpeedOk && kotlin.math.abs(lastAppliedNativeSpeed - 1.0f) > 0.01f) {
                        runCatching {
                            track.playbackParams = PlaybackParams().setSpeed(1.0f).setPitch(1.0f)
                            lastAppliedNativeSpeed = 1.0f
                        }
                    }
                    for (i in 0 until hopOut) {
                        val s1 = if (pos + i < totalSamples) samples[pos + i] * hann[i] else 0f
                        val mixed = (overlap[i] + s1).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        outBuf[i] = mixed.toShort()
                        val s2 = if (pos + hopOut + i < totalSamples) samples[pos + hopOut + i] * hann[hopOut + i] else 0f
                        overlap[i] = s2
                    }
                    val written = track.write(outBuf, 0, hopOut)
                    if (written <= 0) break
                    val advance = (hopOut * speed).toInt().coerceAtLeast(1)
                    pos += advance
                }

                pausedSampleOffset = pos
                val progress = (pos.toFloat() / totalSamples.toFloat()).coerceIn(0f, 1f)
                _state.update { it.copy(chunkProgress = progress) }
            }

            // Drain tail briefly if completed naturally
            if (currentCoroutineContext().isActive && !isPausedFlag && pos >= totalSamples) {
                delay(120)
            }
        } finally {
            synchronized(trackLock) {
                if (activeTrack === track) {
                    activeTrack = null
                }
            }
            runCatching {
                track.pause()
                track.flush()
                track.release()
            }
        }
    }

    private fun stripWavHeaderIfPresent(bytes: ByteArray): ByteArray {
        if (bytes.size > 44 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        ) {
            return bytes.copyOfRange(44, bytes.size)
        }
        return bytes
    }

    private fun releaseActiveTrack() {
        val t = synchronized(trackLock) { activeTrack } ?: return
        // Only pause/flush here to unblock any concurrent write(); playPcmWithVariableSpeed's finally block releases the track safely.
        runCatching {
            t.pause()
            t.flush()
        }
    }

    private suspend fun ensureDeviceTtsReady(language: AppLanguage): TextToSpeech {
        val existing = deviceTts
        if (existing != null && deviceTtsReady) {
            applyDeviceLocale(existing, language)
            return existing
        }
        return suspendCancellableCoroutine { cont ->
            lateinit var tts: TextToSpeech
            var settled = false
            tts = TextToSpeech(appContext) { status ->
                settled = true
                if (status == TextToSpeech.SUCCESS) {
                    if (cont.isActive) {
                        deviceTts = tts
                        deviceTtsReady = true
                        applyDeviceLocale(tts, language)
                        cont.resume(tts)
                    } else {
                        runCatching { tts.shutdown() }
                    }
                } else {
                    runCatching { tts.shutdown() }
                    if (cont.isActive) {
                        cont.resumeWith(Result.failure(AiApiException("تعذر تهيئة محرك صوت الجهاز (TTS).")))
                    }
                }
            }
            cont.invokeOnCancellation {
                if (!settled) {
                    runCatching { tts.shutdown() }
                }
            }
        }
    }

    private fun applyDeviceLocale(tts: TextToSpeech, language: AppLanguage) {
        val locale = when (language) {
            AppLanguage.AR -> Locale.forLanguageTag("ar-EG")
            AppLanguage.EN -> Locale.US
            AppLanguage.FR -> Locale.FRANCE
            AppLanguage.DE -> Locale.GERMANY
            AppLanguage.IT -> Locale.ITALY
            AppLanguage.ES -> Locale.forLanguageTag("es-ES")
            AppLanguage.NL -> Locale.forLanguageTag("nl-NL")
            AppLanguage.COP -> Locale.forLanguageTag("ar-EG")
            AppLanguage.TR -> Locale.forLanguageTag("tr-TR")
            AppLanguage.PT -> Locale.forLanguageTag("pt-BR")
            AppLanguage.RU -> Locale.forLanguageTag("ru-RU")
            AppLanguage.ID -> Locale.forLanguageTag("id-ID")
            AppLanguage.ZH -> Locale.SIMPLIFIED_CHINESE
            AppLanguage.JA -> Locale.JAPAN
            AppLanguage.HI -> Locale.forLanguageTag("hi-IN")
            AppLanguage.UR -> Locale.forLanguageTag("ur-PK")
            AppLanguage.FA -> Locale.forLanguageTag("fa-IR")
            AppLanguage.HE -> Locale.forLanguageTag("he-IL")
            AppLanguage.KO -> Locale.KOREA
            AppLanguage.VI -> Locale.forLanguageTag("vi-VN")
            AppLanguage.TH -> Locale.forLanguageTag("th-TH")
            AppLanguage.PL -> Locale.forLanguageTag("pl-PL")
            AppLanguage.UK -> Locale.forLanguageTag("uk-UA")
            AppLanguage.EL -> Locale.forLanguageTag("el-GR")
            AppLanguage.SV -> Locale.forLanguageTag("sv-SE")
            AppLanguage.DA -> Locale.forLanguageTag("da-DK")
            AppLanguage.NO -> Locale.forLanguageTag("nb-NO")
            AppLanguage.FI -> Locale.forLanguageTag("fi-FI")
            AppLanguage.CS -> Locale.forLanguageTag("cs-CZ")
            AppLanguage.RO -> Locale.forLanguageTag("ro-RO")
            AppLanguage.HU -> Locale.forLanguageTag("hu-HU")
            AppLanguage.BG -> Locale.forLanguageTag("bg-BG")
            AppLanguage.SR -> Locale.forLanguageTag("sr-RS")
            AppLanguage.HR -> Locale.forLanguageTag("hr-HR")
            AppLanguage.MS -> Locale.forLanguageTag("ms-MY")
            AppLanguage.TL -> Locale.forLanguageTag("fil-PH")
            AppLanguage.BN -> Locale.forLanguageTag("bn-BD")
            AppLanguage.SW -> Locale.forLanguageTag("sw-KE")
            AppLanguage.AZ -> Locale.forLanguageTag("az-AZ")
            AppLanguage.KK -> Locale.forLanguageTag("kk-KZ")
            AppLanguage.UZ -> Locale.forLanguageTag("uz-UZ")
            AppLanguage.KA -> Locale.forLanguageTag("ka-GE")
            AppLanguage.HY -> Locale.forLanguageTag("hy-AM")
            AppLanguage.SQ -> Locale.forLanguageTag("sq-AL")
            AppLanguage.MK -> Locale.forLanguageTag("mk-MK")
            AppLanguage.SL -> Locale.forLanguageTag("sl-SI")
            AppLanguage.SK -> Locale.forLanguageTag("sk-SK")
            AppLanguage.ET -> Locale.forLanguageTag("et-EE")
            AppLanguage.LV -> Locale.forLanguageTag("lv-LV")
            AppLanguage.LT -> Locale.forLanguageTag("lt-LT")
            AppLanguage.IS -> Locale.forLanguageTag("is-IS")
            AppLanguage.CA -> Locale.forLanguageTag("ca-ES")
            AppLanguage.GL -> Locale.forLanguageTag("gl-ES")
            AppLanguage.EU -> Locale.forLanguageTag("eu-ES")
            AppLanguage.TA -> Locale.forLanguageTag("ta-IN")
            AppLanguage.TE -> Locale.forLanguageTag("te-IN")
            AppLanguage.ML -> Locale.forLanguageTag("ml-IN")
            AppLanguage.AM -> Locale.forLanguageTag("am-ET")
            AppLanguage.AR_EGY -> Locale.forLanguageTag("ar-EG")
            AppLanguage.AR_MAG -> Locale.forLanguageTag("ar-MA")
            AppLanguage.AR_LEV -> Locale.forLanguageTag("ar-LB")
            AppLanguage.AR_GULF -> Locale.forLanguageTag("ar-SA")
            AppLanguage.AR_CLA -> Locale.forLanguageTag("ar-SA")
            AppLanguage.ZH_HANT -> Locale.TRADITIONAL_CHINESE
            AppLanguage.YUE -> Locale.forLanguageTag("yue-HK")
            else -> if (language.isAncient) Locale.US else Locale.forLanguageTag(language.code)
        }
        val res = tts.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.getDefault())
        }
    }

    private suspend fun speakWithDeviceTts(
        text: String,
        speed: Float,
        language: AppLanguage,
        pitch: Float = 1.0f
    ) = withContext(Dispatchers.Main) {
        val tts = ensureDeviceTtsReady(language)
        tts.setSpeechRate(speed.coerceIn(0.25f, 5.0f))
        tts.setPitch(pitch.coerceIn(0.75f, 1.35f))
        val utteranceId = "mulakhis_${System.currentTimeMillis()}"
        suspendCancellableCoroutine { cont ->
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    if (id == utteranceId && cont.isActive) cont.resume(Unit)
                }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == utteranceId && cont.isActive) {
                        cont.resumeWith(Result.failure(AiApiException("حدث خطأ أثناء القراءة بصوت الجهاز.")))
                    }
                }
                override fun onError(id: String?, errorCode: Int) {
                    if (id == utteranceId && cont.isActive) {
                        cont.resumeWith(Result.failure(AiApiException("حدث خطأ أثناء القراءة بصوت الجهاز (رمز: $errorCode).")))
                    }
                }
            })
            val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (result != TextToSpeech.SUCCESS && cont.isActive) {
                cont.resumeWith(Result.failure(AiApiException("تعذر بدء القراءة بصوت الجهاز.")))
            }
            cont.invokeOnCancellation {
                runCatching { tts.stop() }
            }
        }
    }

    companion object {
        fun cleanMarkdownForSpeech(markdown: String): String {
            return markdown
                .replace(Regex("```[\\s\\S]*?```"), " ")
                .replace(Regex("^#{1,6}\\s+", RegexOption.MULTILINE), "")
                .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
                .replace(Regex("\\*([^*]+)\\*"), "$1")
                .replace(Regex("`([^`]+)`"), "$1")
                .replace(Regex("^>\\s*", RegexOption.MULTILINE), "")
                .replace(Regex("^[-*•]\\s+", RegexOption.MULTILINE), "")
                .replace(Regex("^-{3,}$", RegexOption.MULTILINE), " ")
                .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
                .replace(Regex("\\s{2,}"), " ")
                .replace(Regex("\n{2,}"), ".\n")
                .trim()
        }

        fun splitIntoSpeechChunks(text: String, maxChars: Int): List<String> {
            if (text.isBlank()) return emptyList()
            val sentences = text.split(Regex("(?<=[.!?؟۔\\n])\\s+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val out = mutableListOf<String>()
            val buf = StringBuilder()

            for (sentence in sentences) {
                if (sentence.length > maxChars) {
                    if (buf.isNotEmpty()) {
                        out.add(buf.toString().trim())
                        buf.clear()
                    }
                    var start = 0
                    while (start < sentence.length) {
                        val end = min(start + maxChars, sentence.length)
                        val cut = if (end < sentence.length) {
                            sentence.lastIndexOf(' ', end).takeIf { it > start + 120 } ?: end
                        } else end
                        out.add(sentence.substring(start, cut).trim())
                        start = cut
                    }
                } else if (buf.length + sentence.length + 1 > maxChars) {
                    if (buf.isNotEmpty()) {
                        out.add(buf.toString().trim())
                        buf.clear()
                    }
                    buf.append(sentence)
                } else {
                    if (buf.isNotEmpty()) buf.append(' ')
                    buf.append(sentence)
                }
            }
            if (buf.isNotEmpty()) {
                out.add(buf.toString().trim())
            }
            return out
        }
    }
}
