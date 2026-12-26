package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiChatBotService
import com.example.data.ai.AiChapterDetector
import com.example.data.ai.DeepResearchEngine
import com.example.data.ai.MapReduceSummarizer
import com.example.data.ai.MultiProviderAiClient
import com.example.data.ai.NetworkHelper
import com.example.data.ai.PromptSafety
import com.example.data.ai.StudyToolsService
import com.example.data.audio.SummaryTtsManager
import com.example.data.local.AiChatHistoryRepository
import com.example.data.local.AiChatSerializer
import com.example.data.local.AiChatSessionEntity
import com.example.data.local.ApiSettingsStore
import com.example.data.local.FlashcardReviewEntity
import com.example.data.local.HighlightNoteEntity
import com.example.data.local.LocalBackupManager
import com.example.data.local.MulakhisDatabase
import com.example.data.local.SavedPromptEntity
import com.example.data.local.StudyStatsStore
import com.example.data.local.SummaryEntity
import com.example.data.model.ChatAttachment
import com.example.data.model.FlashcardItem
import com.example.data.model.GlossaryEntry
import com.example.data.model.MindMapNode
import com.example.data.model.QuizQuestion
import com.example.data.model.ReadingLevel
import com.example.data.model.SearchSpeedMode
import com.example.data.model.StudyStatsSnapshot
import com.example.data.model.ActiveSummaryResult
import com.example.data.model.AiChatMessage
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.AppLanguage
import com.example.data.model.AppTab
import com.example.data.model.ChatMessage
import com.example.data.model.ConnectionTestState
import com.example.data.model.DocumentChunk
import com.example.data.model.DocumentFormat
import com.example.data.model.GeminiVoice
import com.example.data.model.OutputMode
import com.example.data.model.ParsedDocument
import com.example.data.model.PipelineProgress
import com.example.data.model.PipelineStage
import com.example.data.model.ProviderConfig
import com.example.data.model.ReadingTheme
import com.example.data.model.ResearchDepth
import com.example.data.model.ScopeMode
import com.example.data.model.SummaryFormatConfig
import com.example.data.model.LoadedTranscript
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import com.example.data.model.TranscriptChunk
import com.example.data.model.TtsEngine
import com.example.data.model.TtsUiState
import com.example.data.transcript.TranscriptStore
import com.example.data.parser.DocumentParser
import com.example.data.parser.SampleDocuments
import com.example.data.parser.TextChunker
import com.example.data.video.VideoItem
import com.example.data.video.VideoPlatform
import com.example.data.video.VideoService
import com.example.data.web.WebPageItem
import com.example.data.web.WebService
import com.example.ui.i18n.stringsFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

data class MainUiState(
    val activeTab: AppTab = AppTab.SUMMARIZE,
    val settings: ApiSettings = ApiSettings(),
    val isSettingsLoaded: Boolean = false,
    val connectionTestState: ConnectionTestState = ConnectionTestState.Idle,
    val showSettingsSheet: Boolean = false,
    val loadedDocuments: List<ParsedDocument> = emptyList(),
    val activeDocumentIds: Set<String> = emptySet(),
    val scopeMode: ScopeMode = ScopeMode.FULL,
    val selectedChunkIndices: Set<Int> = emptySet(),
    val rangeStart: String = "1",
    val rangeEnd: String = "1",
    val selectedStyle: SummaryStyle = SummaryStyle.BULLET_POINTS,
    val selectedLength: SummaryLength = SummaryLength.MEDIUM,
    val outputMode: OutputMode = OutputMode.SUMMARIZE,
    val targetSizeUnit: TargetSizeUnit = TargetSizeUnit.AUTO,
    val targetSizeValue: String = "",
    val customInstructions: String = "",
    val pipelineProgress: PipelineProgress = PipelineProgress(),
    val isBusy: Boolean = false,
    val isRetryingExpansion: Boolean = false,
    val isDetectingChapters: Boolean = false,
    val errorMessage: String? = null,
    val activeResult: ActiveSummaryResult? = null,
    val snackbarMessage: String? = null,
    // Video summarization state (YouTube, TikTok, Instagram, Facebook, X)
    val videoPlatform: VideoPlatform = VideoPlatform.YOUTUBE,
    val videoSearchQuery: String = "",
    val videoSearchResults: List<VideoItem> = emptyList(),
    val videoSearchPage: Int = 1,
    val videoMaxVisitedPage: Int = 1,
    val videoHasNextPage: Boolean = false,
    val videoHasSearched: Boolean = false,
    val isSearchingVideos: Boolean = false,
    val videoLinksInput: String = "",
    val videoQueue: List<VideoItem> = emptyList(),
    val videoError: String? = null,
    val videoUseTimeRange: Boolean = false,
    val videoStartMin: String = "",
    val videoEndMin: String = "",
    val videoWordCounts: Map<String, Int> = emptyMap(),
    val videoSourceNotes: Map<String, String> = emptyMap(),
    val videoHasRealTranscript: Map<String, Boolean> = emptyMap(),
    val isCheckingVideoWords: Boolean = false,
    // Web summarization state (single or multiple websites)
    val webSearchQuery: String = "",
    val webSearchResults: List<WebPageItem> = emptyList(),
    val webSearchPage: Int = 1,
    val webMaxVisitedPage: Int = 1,
    val webHasNextPage: Boolean = false,
    val webHasSearched: Boolean = false,
    val isSearchingWeb: Boolean = false,
    val webLinksInput: String = "",
    val webQueue: List<WebPageItem> = emptyList(),
    val webError: String? = null,
    val webWordCounts: Map<String, Int> = emptyMap(),
    val webSourceNotes: Map<String, String> = emptyMap(),
    val isCheckingWebWords: Boolean = false,
    // Deep Research state
    val researchTopic: String = "",
    val researchDepth: ResearchDepth = ResearchDepth.STANDARD,
    val researchStrictVerified: Boolean = false,
    // Grounded Chat with Summary & Sources
    val showChatSheet: Boolean = false,
    val chatMessages: List<ChatMessage> = emptyList(),
    val chatInput: String = "",
    val isChatStreaming: Boolean = false,
    val chatError: String? = null,
    // Standalone Google Gemini AI Chatbot with Live Web Search
    val showAiChatSheet: Boolean = false,
    val aiChatMessages: List<AiChatMessage> = emptyList(),
    val aiChatInput: String = "",
    val aiChatWebSearch: Boolean = true,
    val aiChatVerifiedOnly: Boolean = false,
    val isAiChatBusy: Boolean = false,
    val aiChatStatusText: String = "",
    val activeAiChatSessionId: Long? = null,
    val pendingChatAttachment: ChatAttachment? = null,
    val isExtractingChatAttachment: Boolean = false,
    // Study Tools & NotebookLM Studio
    val studyFlashcards: List<FlashcardItem> = emptyList(),
    val studyQuiz: List<QuizQuestion> = emptyList(),
    val studyMindMap: MindMapNode? = null,
    val studyGlossary: List<GlossaryEntry> = emptyList(),
    val studyComparisonMarkdown: String = "",
    val studyAudioOverviewMarkdown: String = "",
    val studyBriefingDocMarkdown: String = "",
    val studyGuideMarkdown: String = "",
    val studyFaqMarkdown: String = "",
    val studyTimelineMarkdown: String = "",
    val podcastConfig: com.example.data.model.PodcastConfig = com.example.data.model.PodcastConfig(),
    val isStudyToolLoading: Boolean = false,
    val studyToolError: String? = null,
    val rewriteMarkdown: String = "",
    val isRewritingLevel: Boolean = false,
    val rewriteError: String? = null,
    val isTranscribingLecture: Boolean = false,
    val lectureError: String? = null,
    // Full-text transcript viewer (النص الكامل)
    val showTranscriptSheet: Boolean = false,
    val transcript: LoadedTranscript? = null,
    val isTranscriptLoading: Boolean = false,
    val transcriptError: String? = null
) {
    val activeDocuments: List<ParsedDocument>
        get() = loadedDocuments.filter { it.id in activeDocumentIds }

    val document: ParsedDocument?
        get() = activeDocuments.singleOrNull()
}

class MulakhisViewModel(
    private val appContext: Context
) : ViewModel() {

    private val settingsStore = ApiSettingsStore(appContext)
    private val parser = DocumentParser(appContext)
    private val aiClient = MultiProviderAiClient(
        appContext = appContext,
        networkStatusProvider = { NetworkHelper.checkStatus(appContext) }
    )
    private val chapterDetector = AiChapterDetector(aiClient)
    private val summarizer = MapReduceSummarizer(aiClient)
    private val deepResearchEngine = DeepResearchEngine(aiClient)
    private val aiChatBotService = AiChatBotService(aiClient)
    private val studyToolsService = StudyToolsService(aiClient)
    private val database = MulakhisDatabase.getInstance(appContext)
    private val summaryDao = database.summaryDao()
    private val highlightDao = database.highlightNoteDao()
    private val flashcardReviewDao = database.flashcardReviewDao()
    private val savedPromptDao = database.savedPromptDao()
    private val studyStatsStore = StudyStatsStore(appContext)
    private val aiChatRepo = AiChatHistoryRepository(database.aiChatSessionDao())
    private val ttsManager = SummaryTtsManager(appContext)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()
    val ttsState: StateFlow<TtsUiState> = ttsManager.state
    private val _statsBump = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            val loadedSettings = withContext(kotlinx.coroutines.Dispatchers.IO) {
                val cutoff = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
                runCatching { summaryDao.purgeExpiredTrash(cutoff) }
                runCatching { aiChatRepo.purgeExpiredTrash(cutoff) }
                settingsStore.load()
            }
            _uiState.update { it.copy(settings = loadedSettings, isSettingsLoaded = true) }
            ttsManager.applySettings(loadedSettings)
        }
    }

    val savedSummaries: StateFlow<List<SummaryEntity>> = summaryDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val trashedSummaries: StateFlow<List<SummaryEntity>> = summaryDao.observeTrash()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedAiChats: StateFlow<List<AiChatSessionEntity>> = aiChatRepo.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val trashedAiChats: StateFlow<List<AiChatSessionEntity>> = aiChatRepo.trashedSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allHighlights: StateFlow<List<HighlightNoteEntity>> = highlightDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedPrompts: StateFlow<List<SavedPromptEntity>> = savedPromptDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dueFlashcardsCount: StateFlow<Int> = flashcardReviewDao.observeDueCount(System.currentTimeMillis())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val studyStats: StateFlow<StudyStatsSnapshot> = kotlinx.coroutines.flow.combine(
        savedSummaries,
        dueFlashcardsCount,
        _statsBump
    ) { summaries, dueCount, _ ->
        val p = studyStatsStore.load()
        val avg = if (p.totalQuizzesTaken > 0) p.totalQuizScorePercentSum / p.totalQuizzesTaken else 0
        StudyStatsSnapshot(
            totalSummaries = summaries.size,
            totalWordsSummarized = summaries.sumOf { it.sourceWords.toLong() },
            totalQuizzesTaken = p.totalQuizzesTaken,
            averageQuizPercent = avg,
            totalFlashcardsReviewed = p.totalFlashcardsReviewed,
            dueFlashcardsCount = dueCount,
            currentStreakDays = p.currentStreakDays,
            longestStreakDays = p.longestStreakDays
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StudyStatsSnapshot())

    private val aiChatPersistMutex = Mutex()
    private var activeJob: Job? = null
    private var chatJob: Job? = null
    private var aiChatBotJob: Job? = null
    private var videoSearchJob: Job? = null
    private var webSearchJob: Job? = null
    private val videoSearchSeq = AtomicInteger(0)
    private val webSearchSeq = AtomicInteger(0)
    private var lastSummarizedDoc: ParsedDocument? = null
    private var lastSummarizedChunks: List<DocumentChunk> = emptyList()
    private var lastSummarizedScopeLabel: String = ""
    private val videoPageCache = mutableMapOf<Int, Pair<List<VideoItem>, Boolean>>()
    private var cachedVideoSearchKey: String = ""
    private val webPageCache = mutableMapOf<Int, Pair<List<WebPageItem>, Boolean>>()
    private var cachedWebSearchKey: String = ""

    fun stopChat() {
        chatJob?.cancel()
        chatJob = null
        _uiState.update { it.copy(isChatStreaming = false) }
    }

    fun stopAiChat() {
        aiChatBotJob?.cancel()
        aiChatBotJob = null
        val snapshot = _uiState.updateAndGet {
            it.copy(isAiChatBusy = false, aiChatStatusText = "")
        }
        if (snapshot.aiChatMessages.isNotEmpty()) {
            persistCurrentAiChatAsync(
                sessionId = snapshot.activeAiChatSessionId,
                messages = snapshot.aiChatMessages,
                webSearchEnabled = snapshot.aiChatWebSearch,
                verifiedOnly = snapshot.aiChatVerifiedOnly
            )
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { current ->
            if (current.activeTab == tab && current.activeResult == null) current
            else current.copy(activeTab = tab, activeResult = null)
        }
    }

    fun openSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = true) }
    }

    fun closeSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = false) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    // --- Settings Mutations (persisted immediately to local SharedPreferences) ---

    private fun updateAndPersistSettings(transform: (ApiSettings) -> ApiSettings) {
        val nextState = _uiState.updateAndGet { state ->
            state.copy(settings = transform(state.settings))
        }
        settingsStore.save(nextState.settings)
        ttsManager.applySettings(nextState.settings)
    }

    fun selectProvider(provider: AiProviderType) {
        updateAndPersistSettings { it.copy(activeProvider = provider) }
        _uiState.update { it.copy(connectionTestState = ConnectionTestState.Idle) }
    }

    fun updateApiKey(provider: AiProviderType, value: String) {
        updateAndPersistSettings { settings ->
            val cur = settings.configs[provider] ?: ProviderConfig(
                modelName = provider.defaultModel,
                baseUrl = provider.defaultBaseUrl
            )
            settings.copy(configs = settings.configs + (provider to cur.copy(apiKey = value)))
        }
        _uiState.update { it.copy(connectionTestState = ConnectionTestState.Idle) }
    }

    fun updateModelName(provider: AiProviderType, value: String) {
        updateAndPersistSettings { settings ->
            val cur = settings.configs[provider] ?: ProviderConfig(
                modelName = provider.defaultModel,
                baseUrl = provider.defaultBaseUrl
            )
            settings.copy(configs = settings.configs + (provider to cur.copy(modelName = value)))
        }
        _uiState.update { it.copy(connectionTestState = ConnectionTestState.Idle) }
    }

    fun updateBaseUrl(provider: AiProviderType, value: String) {
        updateAndPersistSettings { settings ->
            val cur = settings.configs[provider] ?: ProviderConfig(
                modelName = provider.defaultModel,
                baseUrl = provider.defaultBaseUrl
            )
            settings.copy(configs = settings.configs + (provider to cur.copy(baseUrl = value)))
        }
        _uiState.update { it.copy(connectionTestState = ConnectionTestState.Idle) }
    }

    fun updateMaxChunkWords(words: Int) {
        val safe = words.coerceIn(1000, 25000)
        updateAndPersistSettings { it.copy(maxChunkWords = safe) }
    }

    fun updateDelaySeconds(sec: Int) {
        updateAndPersistSettings { it.copy(delayBetweenRequestsSec = sec.coerceIn(0, 30)) }
    }

    fun updateFontSize(sp: Float) {
        updateAndPersistSettings { it.copy(summaryFontSizeSp = sp.coerceIn(12f, 30f)) }
    }

    fun updateFormatConfig(config: SummaryFormatConfig) {
        updateAndPersistSettings {
            it.copy(
                formatConfig = config.copy(
                    appFontScale = config.appFontScale.coerceIn(0.85f, 1.40f),
                    lineSpacingMultiplier = config.lineSpacingMultiplier.coerceIn(1.35f, 2.2f),
                    paragraphSpacingDp = config.paragraphSpacingDp.coerceIn(6, 20),
                    contentPaddingDp = config.contentPaddingDp.coerceIn(10, 28),
                    nightDimLevel = config.nightDimLevel.coerceIn(0f, 0.45f)
                )
            )
        }
    }

    fun resetFormatConfig() {
        updateAndPersistSettings {
            it.copy(
                summaryFontSizeSp = 15.5f,
                formatConfig = SummaryFormatConfig(readingTheme = it.formatConfig.readingTheme)
            )
        }
        _uiState.update { state ->
            state.copy(snackbarMessage = stringsFor(state.settings.appLanguage).formatResetSnack)
        }
    }

    fun toggleNightReadingMode() {
        updateAndPersistSettings { settings ->
            val nextTheme = when (settings.formatConfig.readingTheme) {
                ReadingTheme.DARK -> ReadingTheme.AMOLED
                ReadingTheme.AMOLED -> ReadingTheme.SEPIA
                ReadingTheme.SEPIA -> ReadingTheme.LIGHT
                ReadingTheme.LIGHT -> ReadingTheme.DARK
            }
            settings.copy(formatConfig = settings.formatConfig.copy(readingTheme = nextTheme))
        }
    }

    fun updateLanguage(language: AppLanguage) {
        updateAndPersistSettings { it.copy(appLanguage = language) }
    }

    fun clearAllApiKeys() {
        settingsStore.clearAllKeys()
        _uiState.update { state ->
            val clearedConfigs = state.settings.configs.mapValues { (_, cfg) -> cfg.copy(apiKey = "") }
            state.copy(
                settings = state.settings.copy(configs = clearedConfigs),
                connectionTestState = ConnectionTestState.Idle,
                snackbarMessage = stringsFor(state.settings.appLanguage).keysClearedSnack
            )
        }
    }

    fun testConnection() {
        val currentSettings = _uiState.value.settings
        viewModelScope.launch {
            _uiState.update { it.copy(connectionTestState = ConnectionTestState.Testing) }
            val result = aiClient.testConnection(currentSettings)
            _uiState.update { it.copy(connectionTestState = result) }
        }
    }

    // --- Multi-Book & Multi-Image Document Import ---

    fun handlePickedUri(uri: Uri) = handlePickedUris(listOf(uri))

    fun handlePickedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isBusy = true,
                        errorMessage = null,
                        pipelineProgress = PipelineProgress(
                            stage = PipelineStage.EXTRACTING,
                            statusText = if (uris.size == 1) {
                                "جارٍ استخراج النص من الملف..."
                            } else {
                                "جارٍ قراءة ${uris.size} ملفات..."
                            },
                            fraction = 0.2f
                        )
                    )
                }

                val added = mutableListOf<ParsedDocument>()
                uris.forEachIndexed { idx, uri ->
                    val parsed = parser.parseUri(
                        uri = uri,
                        maxChunkWords = _uiState.value.settings.maxChunkWords,
                        onProgress = { msg ->
                            _uiState.update { state ->
                                val isChunking = msg.contains("تقسيم") || msg.contains("فصول")
                                val baseFraction = idx.toFloat() / uris.size.coerceAtLeast(1).toFloat()
                                val stepSpan = 1f / uris.size.coerceAtLeast(1).toFloat()
                                val prefix = if (uris.size > 1) "[${idx + 1}/${uris.size}] " else ""
                                state.copy(
                                    pipelineProgress = PipelineProgress(
                                        stage = if (isChunking) PipelineStage.CHUNKING else PipelineStage.EXTRACTING,
                                        statusText = "$prefix$msg",
                                        fraction = (baseFraction + stepSpan * (if (isChunking) 0.8f else 0.45f)).coerceIn(0.1f, 0.96f)
                                    )
                                )
                            }
                        }
                    )
                    added.add(parsed)
                }

                _uiState.update { state ->
                    val mergedDocs = state.loadedDocuments + added
                    val mergedActive = state.activeDocumentIds + added.map { it.id }
                    val singleDoc = mergedDocs.filter { it.id in mergedActive }.singleOrNull()
                    val defaultEnd = if (singleDoc != null) {
                        if (singleDoc.format == DocumentFormat.PDF && singleDoc.totalPages > 0) {
                            singleDoc.totalPages.toString()
                        } else {
                            singleDoc.chunks.size.coerceAtLeast(1).toString()
                        }
                    } else {
                        state.rangeEnd
                    }
                    val nextSelectedChunks = singleDoc?.chunks?.map { c -> c.index }?.toSet()
                        ?: state.selectedChunkIndices

                    val snackMsg = when (added.size) {
                        1 -> {
                            val d = added.first()
                            if (d.chunks.isNotEmpty()) {
                                "تم إضافة «${d.title.take(24)}»: ${d.chunks.size} جزء • ${d.totalWords} كلمة"
                            } else {
                                "تم إضافة «${d.title.take(24)}»"
                            }
                        }
                        else -> "تم إضافة ${added.size} كتب/ملفات بنجاح"
                    }

                    state.copy(
                        loadedDocuments = mergedDocs,
                        activeDocumentIds = mergedActive,
                        scopeMode = ScopeMode.FULL,
                        selectedChunkIndices = nextSelectedChunks,
                        rangeStart = if (singleDoc != null) "1" else state.rangeStart,
                        rangeEnd = defaultEnd,
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        snackbarMessage = snackMsg
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(isBusy = false, pipelineProgress = PipelineProgress()) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        errorMessage = "فشل استخراج الملف: ${e.localizedMessage ?: "خطأ غير متوقع"}"
                    )
                }
            }
        }
    }

    fun generateGlossary(title: String, markdown: String) {
        val settings = _uiState.value.settings
        viewModelScope.launch {
            _uiState.update { it.copy(isStudyToolLoading = true, studyToolError = null) }
            try {
                val entries = withContext(Dispatchers.IO) {
                    studyToolsService.generateGlossary(title, markdown, settings)
                }
                _uiState.update {
                    it.copy(
                        studyGlossary = entries,
                        isStudyToolLoading = false,
                        studyToolError = if (entries.isEmpty()) "Could not extract glossary entries. Please retry." else null
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isStudyToolLoading = false, studyToolError = e.localizedMessage ?: "Error") }
            }
        }
    }

    fun saveFlashcardsToDeck(summaryKey: String, cards: List<FlashcardItem>) {
        if (cards.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val existing = flashcardReviewDao.getForSummary(summaryKey).map { it.front }.toHashSet()
            val now = System.currentTimeMillis()
            val toInsert = cards.filter { it.front !in existing }.map { c ->
                FlashcardReviewEntity(
                    summaryKey = summaryKey,
                    front = c.front,
                    back = c.back,
                    nextReviewAtMillis = now
                )
            }
            if (toInsert.isNotEmpty()) flashcardReviewDao.insertAll(toInsert)
            studyStatsStore.saveCardsForWidget(cards)
            runCatching { com.example.widget.DailyFlashcardWidgetProvider.refreshAll(appContext) }
            _statsBump.value++
            _uiState.update { st ->
                st.copy(snackbarMessage = stringsFor(st.settings.appLanguage).extra.deckSavedSnack(toInsert.size.ifZero(cards.size)))
            }
        }
    }

    private fun Int.ifZero(fallback: Int): Int = if (this == 0) fallback else this

    fun rateFlashcard(summaryKey: String, card: FlashcardItem, quality: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val existing = flashcardReviewDao.getForSummary(summaryKey).firstOrNull { it.front == card.front }
            if (existing != null) {
                val upd = com.example.data.export.SpacedRepetitionMath.computeNext(existing, quality, now)
                flashcardReviewDao.updateSchedule(
                    id = existing.id,
                    easeFactor = upd.easeFactor,
                    intervalDays = upd.intervalDays,
                    repetitions = upd.repetitions,
                    nextReviewAtMillis = upd.nextReviewAtMillis,
                    lastRatedAtMillis = now
                )
            } else {
                val upd = com.example.data.export.SpacedRepetitionMath.computeNext(2.5f, 0, 0, quality, now)
                flashcardReviewDao.insert(
                    FlashcardReviewEntity(
                        summaryKey = summaryKey,
                        front = card.front,
                        back = card.back,
                        easeFactor = upd.easeFactor,
                        intervalDays = upd.intervalDays,
                        repetitions = upd.repetitions,
                        nextReviewAtMillis = upd.nextReviewAtMillis,
                        lastRatedAtMillis = now
                    )
                )
            }
            studyStatsStore.recordFlashcardReview()
            _statsBump.value++
        }
    }

    fun recordQuizCompleted(correct: Int, total: Int) {
        studyStatsStore.recordQuizResult(correct, total)
        _statsBump.value++
    }

    fun exportAnkiCsvToUri(uri: Uri, cards: List<FlashcardItem>, deckTag: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                val csv = com.example.data.export.AnkiExporter.toCsv(cards, deckTag)
                appContext.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(csv)
                }
            }.isSuccess
            _uiState.update { st ->
                val s = stringsFor(st.settings.appLanguage).extra
                st.copy(snackbarMessage = if (ok) s.ankiExportOk else s.backupFailed)
            }
        }
    }

    fun rewriteActiveSummary(level: ReadingLevel) {
        val active = _uiState.value.activeResult ?: return
        val settings = _uiState.value.settings
        viewModelScope.launch {
            _uiState.update { it.copy(isRewritingLevel = true, rewriteError = null, rewriteMarkdown = "") }
            try {
                val md = withContext(Dispatchers.IO) {
                    studyToolsService.rewriteAtLevel(active.documentTitle, active.markdownContent, level, settings)
                }
                _uiState.update { it.copy(rewriteMarkdown = md, isRewritingLevel = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isRewritingLevel = false, rewriteError = e.localizedMessage ?: "Error") }
            }
        }
    }

    fun saveRewrittenSummaryCopy(level: ReadingLevel, markdown: String) {
        val base = _uiState.value.activeResult ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val copyTitle = "${base.documentTitle} (${level.name.lowercase().replaceFirstChar { it.uppercase() }})"
            val id = summaryDao.insert(
                SummaryEntity(
                    documentTitle = copyTitle,
                    formatLabel = base.formatLabel,
                    scopeLabel = base.scopeLabel,
                    styleName = base.style.name,
                    lengthName = base.length.name,
                    customInstructions = base.customInstructions,
                    providerLabel = base.providerLabel,
                    modelName = base.modelName,
                    markdownContent = markdown,
                    sourceWords = base.sourceWords,
                    chunksProcessed = 1,
                    usedMapReduce = false,
                    createdAtMillis = System.currentTimeMillis(),
                    sourceContext = base.sourceContext
                )
            )
            studyStatsStore.recordStudyActivity()
            _statsBump.value++
            _uiState.update { st ->
                st.copy(snackbarMessage = stringsFor(st.settings.appLanguage).summarySavedSnack)
            }
        }
    }

    fun synthesizeSelectedSummaries(selected: List<SummaryEntity>) {
        if (selected.size < 2) return
        val settings = _uiState.value.settings
        viewModelScope.launch {
            _uiState.update {
                it.copy(snackbarMessage = stringsFor(settings.appLanguage).extra.synthesizingSnack)
            }
            try {
                val md = withContext(Dispatchers.IO) {
                    studyToolsService.synthesizeSummaries(
                        sources = selected.map { it.documentTitle to it.markdownContent },
                        settings = settings
                    )
                }
                val title = "Synthesis: ${selected.first().documentTitle.take(28)} +${selected.size - 1}"
                val now = System.currentTimeMillis()
                val newId = withContext(Dispatchers.IO) {
                    summaryDao.insert(
                        SummaryEntity(
                            documentTitle = title,
                            formatLabel = "Synthesis",
                            scopeLabel = "${selected.size} sources",
                            styleName = SummaryStyle.NARRATIVE.name,
                            lengthName = SummaryLength.MEDIUM.name,
                            customInstructions = "",
                            providerLabel = settings.activeProvider.displayNameAr,
                            modelName = settings.effectiveModel,
                            markdownContent = md,
                            sourceWords = selected.sumOf { it.sourceWords },
                            chunksProcessed = selected.size,
                            usedMapReduce = true,
                            createdAtMillis = now
                        )
                    )
                }
                studyStatsStore.recordStudyActivity()
                _statsBump.value++
                _uiState.update {
                    it.copy(
                        activeResult = ActiveSummaryResult(
                            localId = newId,
                            documentTitle = title,
                            formatLabel = "Synthesis",
                            scopeLabel = "${selected.size} sources",
                            style = SummaryStyle.NARRATIVE,
                            length = SummaryLength.MEDIUM,
                            customInstructions = "",
                            providerLabel = settings.activeProvider.displayNameAr,
                            modelName = settings.effectiveModel,
                            markdownContent = md,
                            sourceWords = selected.sumOf { s -> s.sourceWords },
                            chunksProcessed = selected.size,
                            createdAtMillis = now,
                            usedMapReduce = true
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackbarMessage = e.localizedMessage ?: "Synthesis failed") }
            }
        }
    }

    fun addSavedPrompt(title: String, promptText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            savedPromptDao.upsert(SavedPromptEntity(title = title.trim(), promptText = promptText.trim()))
        }
    }

    fun deleteSavedPrompt(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            savedPromptDao.deleteById(id)
        }
    }

    fun transcribeRecordedLecture(audioBytes: ByteArray, onSuccess: () -> Unit = {}) {
        val settings = _uiState.value.settings
        viewModelScope.launch {
            _uiState.update { it.copy(isTranscribingLecture = true, lectureError = null) }
            try {
                val transcript = withContext(Dispatchers.IO) {
                    aiClient.transcribeAudio(
                        settings = settings,
                        audioBytes = audioBytes,
                        mimeType = "audio/mp4",
                        languageName = settings.appLanguage.aiLanguageName
                    )
                }
                if (transcript.isBlank()) {
                    _uiState.update {
                        it.copy(isTranscribingLecture = false, lectureError = "No speech detected in recording.")
                    }
                } else {
                    _uiState.update { it.copy(isTranscribingLecture = false, lectureError = null) }
                    handleDirectText("Lecture Recording", transcript)
                    onSuccess()
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isTranscribingLecture = false, lectureError = e.localizedMessage ?: "Transcription failed")
                }
            }
        }
    }

    fun updateBiometricLockEnabled(enabled: Boolean) {
        updateAndPersistSettings { it.copy(biometricLockEnabled = enabled) }
    }

    fun clearRewriteState() {
        _uiState.update { it.copy(rewriteMarkdown = "", rewriteError = null, isRewritingLevel = false) }
    }

    fun handlePickedImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isBusy = true,
                        errorMessage = null,
                        pipelineProgress = PipelineProgress(
                            stage = PipelineStage.EXTRACTING,
                            statusText = "جارٍ تجهيز ${uris.size} صورة للـ OCR...",
                            fraction = 0.5f
                        )
                    )
                }
                val doc = parser.createMultiImageDocument(uris)
                _uiState.update { state ->
                    val mergedDocs = state.loadedDocuments + doc
                    val mergedActive = state.activeDocumentIds + doc.id
                    state.copy(
                        loadedDocuments = mergedDocs,
                        activeDocumentIds = mergedActive,
                        scopeMode = ScopeMode.FULL,
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        snackbarMessage = if (uris.size == 1) {
                            "تمت إضافة الصورة — اضغط «استخراج النص (OCR)» لقراءتها"
                        } else {
                            "تمت إضافة ${uris.size} صور معاً — اضغط «استخراج النص (OCR)» لقراءتها كلها"
                        }
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        errorMessage = "تعذر تجهيز الصور: ${e.localizedMessage ?: "خطأ غير متوقع"}"
                    )
                }
            }
        }
    }

    fun handleDirectText(title: String, body: String) {
        if (body.isBlank()) return
        val parsed = parser.parseDirectText(title, body, _uiState.value.settings.maxChunkWords)
        _uiState.update { state ->
            val mergedDocs = state.loadedDocuments + parsed
            val mergedActive = state.activeDocumentIds + parsed.id
            val singleDoc = mergedDocs.filter { it.id in mergedActive }.singleOrNull()
            state.copy(
                loadedDocuments = mergedDocs,
                activeDocumentIds = mergedActive,
                scopeMode = ScopeMode.FULL,
                selectedChunkIndices = singleDoc?.chunks?.map { c -> c.index }?.toSet() ?: emptySet(),
                rangeStart = "1",
                rangeEnd = (singleDoc?.chunks?.size ?: 1).coerceAtLeast(1).toString(),
                errorMessage = null,
                snackbarMessage = "تمت إضافة النص (${parsed.chunks.size} جزء • ${parsed.totalWords} كلمة)"
            )
        }
    }

    fun loadSampleBook(sampleId: String) {
        val sample = SampleDocuments.books.firstOrNull { it.id == sampleId } ?: return
        handleDirectText(sample.title, sample.rawText)
    }

    fun toggleDocumentActive(docId: String) {
        _uiState.update { state ->
            val nextActive = if (state.activeDocumentIds.contains(docId)) {
                state.activeDocumentIds - docId
            } else {
                state.activeDocumentIds + docId
            }
            val singleDoc = state.loadedDocuments.filter { it.id in nextActive }.singleOrNull()
            val nextEnd = if (singleDoc != null) {
                if (singleDoc.format == DocumentFormat.PDF && singleDoc.totalPages > 0) {
                    singleDoc.totalPages.toString()
                } else {
                    singleDoc.chunks.size.coerceAtLeast(1).toString()
                }
            } else {
                state.rangeEnd
            }
            state.copy(
                activeDocumentIds = nextActive,
                scopeMode = if (nextActive.size >= 2) ScopeMode.FULL else state.scopeMode,
                selectedChunkIndices = singleDoc?.chunks?.map { c -> c.index }?.toSet() ?: emptySet(),
                rangeStart = "1",
                rangeEnd = nextEnd,
                errorMessage = null
            )
        }
    }

    fun removeDocument(docId: String) {
        _uiState.update { state ->
            val remainingDocs = state.loadedDocuments.filterNot { it.id == docId }
            val remainingActive = state.activeDocumentIds - docId
            val finalActive = if (remainingActive.isEmpty() && remainingDocs.size == 1) {
                setOf(remainingDocs.first().id)
            } else {
                remainingActive
            }
            val singleDoc = remainingDocs.filter { it.id in finalActive }.singleOrNull()
            state.copy(
                loadedDocuments = remainingDocs,
                activeDocumentIds = finalActive,
                selectedChunkIndices = singleDoc?.chunks?.map { c -> c.index }?.toSet() ?: emptySet(),
                rangeStart = "1",
                rangeEnd = singleDoc?.let { d ->
                    if (d.format == DocumentFormat.PDF && d.totalPages > 0) d.totalPages.toString()
                    else d.chunks.size.coerceAtLeast(1).toString()
                } ?: "1",
                errorMessage = null
            )
        }
    }

    fun clearDocument() {
        _uiState.update {
            it.copy(
                loadedDocuments = emptyList(),
                activeDocumentIds = emptySet(),
                selectedChunkIndices = emptySet(),
                errorMessage = null,
                pipelineProgress = PipelineProgress()
            )
        }
    }

    // --- Vision OCR (supports multi-image & scanned PDFs) ---

    fun runVisionOcr(docId: String? = null) {
        val state = _uiState.value
        val doc = if (docId != null) {
            state.loadedDocuments.firstOrNull { it.id == docId }
        } else {
            state.activeDocuments.firstOrNull { it.scannedPageIndices.isNotEmpty() && it.allSourceUris.isNotEmpty() }
        } ?: return

        val uris = doc.allSourceUris.map { Uri.parse(it) }
        if (uris.isEmpty()) return
        val settings = state.settings

        if (!settings.hasValidKeyOrLocal || !settings.activeProvider.supportsVision) {
            _uiState.update {
                it.copy(
                    errorMessage = "قراءة الصور والملفات المصورة (OCR) باللغة العربية تتطلب تفعيل «Gemini المدمج (بدون مفتاح)» أو موديل رؤية من الإعدادات."
                )
            }
            return
        }

        val targets = doc.scannedPageIndices
        if (targets.isEmpty()) return

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            var pdfSession: DocumentParser.PdfRenderSession? = null
            try {
                _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                val requiredSize = if (doc.format == DocumentFormat.IMAGE) uris.size else doc.totalPages.coerceAtLeast(doc.pageTexts.size)
                val updatedPages = MutableList(requiredSize.coerceAtLeast(doc.pageTexts.size)) { idx ->
                    doc.pageTexts.getOrNull(idx).orEmpty()
                }
                val totalTargets = targets.size
                val supportsBatching = totalTargets >= 4 &&
                    (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI ||
                        settings.activeProvider == AiProviderType.GEMINI)
                val config = com.example.data.parser.PageExtractionConfig(
                    maxConcurrency = 4,
                    maxRetries = 3,
                    initialBackoffMs = 700L,
                    maxBackoffMs = 10_000L,
                    batchSize = if (supportsBatching) 2 else 1
                )

                if (doc.format != DocumentFormat.IMAGE) {
                    pdfSession = parser.openPdfRenderSession(uris.first())
                }

                suspend fun loadPageJpeg(pageIdx: Int): ByteArray? {
                    return if (doc.format == DocumentFormat.IMAGE) {
                        val imgUri = uris.getOrNull(pageIdx)
                        if (imgUri != null) parser.loadImageAsJpeg(imgUri) else null
                    } else {
                        pdfSession?.renderPageToJpeg(pageIdx)
                            ?: parser.renderPdfPageToJpeg(uris.first(), pageIdx)
                    }
                }

                val outcome = com.example.data.parser.ParallelPageProcessor.processPagesInParallel(
                    targetPageIndices = targets,
                    config = config,
                    extractBatch = if (supportsBatching) { batchIndices ->
                        val payloads = mutableListOf<Pair<Int, ByteArray>>()
                        for (idx in batchIndices) {
                            val jpeg = loadPageJpeg(idx)
                            if (jpeg != null) payloads.add(idx to jpeg)
                        }
                        if (payloads.isEmpty()) {
                            throw com.example.data.parser.PageProcessingError(
                                "تعذر قراءة بيانات الصور أو تحويل صفحات PDF."
                            )
                        }
                        try {
                            aiClient.extractTextFromImagesBatch(settings, payloads)
                        } catch (apiEx: com.example.data.ai.AiApiException) {
                            throw com.example.data.parser.PageProcessingError(
                                message = apiEx.message,
                                isRateLimit = apiEx.isRateLimit,
                                isAuthOrFatal = apiEx.isQuotaOrAuth,
                                cause = apiEx
                            )
                        }
                    } else null,
                    extractSinglePage = { pageIdx ->
                        val jpeg = loadPageJpeg(pageIdx)
                            ?: throw com.example.data.parser.PageProcessingError(
                                "تعذر قراءة ملف الصورة أو تحويل الصفحة ${pageIdx + 1} (قد يكون الملف تالفاً أو بدون صلاحية قراءة)."
                            )
                        try {
                            aiClient.extractTextFromImage(settings, jpeg)
                        } catch (apiEx: com.example.data.ai.AiApiException) {
                            throw com.example.data.parser.PageProcessingError(
                                message = apiEx.message,
                                isRateLimit = apiEx.isRateLimit,
                                isAuthOrFatal = apiEx.isQuotaOrAuth,
                                cause = apiEx
                            )
                        }
                    },
                    onProgress = { snap ->
                        val pct = (snap.fraction * 100f).toInt().coerceIn(0, 100)
                        _uiState.update {
                            it.copy(
                                pipelineProgress = PipelineProgress(
                                    stage = PipelineStage.OCR_PROCESSING,
                                    statusText = "OCR متوازي: ${snap.extracted}/$totalTargets ($pct%)",
                                    detailText = "قيد المعالجة: ${snap.processing} • متبقٍ: ${snap.remaining} • فشل: ${snap.failed} • ${settings.effectiveModel}",
                                    currentChunk = snap.extracted,
                                    totalChunks = totalTargets,
                                    extractedPages = snap.extracted,
                                    processingPages = snap.processing,
                                    remainingPages = snap.remaining,
                                    failedPages = snap.failed,
                                    fraction = snap.fraction.coerceIn(0.05f, 0.99f)
                                )
                            )
                        }
                    }
                )

                // Merge extracted results strictly by original page index.
                outcome.pageTextsByIndex.forEach { (pageIdx, text) ->
                    if (pageIdx in updatedPages.indices && text.isNotBlank()) {
                        updatedPages[pageIdx] = text
                    }
                }

                val remainingScanned = targets.filter { pIdx ->
                    val txt = updatedPages.getOrNull(pIdx).orEmpty()
                    txt.count { !it.isWhitespace() } < 25
                }

                val newChunks = if (doc.format == DocumentFormat.IMAGE) {
                    val joinedPages = updatedPages.mapIndexedNotNull { i, text ->
                        if (text.isBlank()) null else "[صفحة ${i + 1}]\n$text"
                    }.joinToString("\n\n")
                    val (c, _) = TextChunker.splitTextIntoChunks(joinedPages, settings.maxChunkWords)
                    c
                } else {
                    TextChunker.splitPagesIntoChunks(updatedPages, emptyList(), settings.maxChunkWords)
                }

                val updatedDoc = doc.copy(
                    // Preserve pageTexts for IMAGE documents too so retrying failed pages never wipes succeeded ones.
                    pageTexts = updatedPages,
                    chunks = newChunks,
                    totalWords = newChunks.sumOf { it.wordCount },
                    totalEstimatedTokens = newChunks.sumOf { it.estimatedTokens },
                    scannedPageIndices = remainingScanned,
                    ocrAttempted = true,
                    ocrFailedCount = outcome.failedIndices.size,
                    ocrTotalAttempted = totalTargets,
                    warnings = if (remainingScanned.isEmpty() && newChunks.isNotEmpty()) emptyList() else doc.warnings
                )

                val failPct = updatedDoc.ocrFailurePercent
                val surfacedError = if (outcome.extractedCount == 0 && !outcome.lastError.isNullOrBlank()) {
                    outcome.lastError
                } else {
                    null
                }
                _uiState.update { st ->
                    val updatedList = st.loadedDocuments.map { if (it.id == doc.id) updatedDoc else it }
                    val single = updatedList.filter { it.id in st.activeDocumentIds }.singleOrNull()
                    st.copy(
                        loadedDocuments = updatedList,
                        selectedChunkIndices = single?.chunks?.map { c -> c.index }?.toSet() ?: st.selectedChunkIndices,
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        errorMessage = surfacedError,
                        snackbarMessage = if (surfacedError == null) {
                            "اكتمل OCR: نجح ${outcome.extractedCount}/$totalTargets (فشل: ${outcome.failedIndices.size} • $failPct%)"
                        } else null
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(isBusy = false, pipelineProgress = PipelineProgress()) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        errorMessage = "فشل استخراج OCR: ${e.localizedMessage}"
                    )
                }
            } finally {
                runCatching { pdfSession?.close() }
            }
        }
    }

    // --- AI Chapter Detection ---

    fun detectChaptersWithAi(docId: String? = null) {
        val state = _uiState.value
        val doc = if (docId != null) {
            state.loadedDocuments.firstOrNull { it.id == docId }
        } else {
            state.document
        } ?: return

        val settings = state.settings
        if (!settings.hasValidKeyOrLocal) {
            _uiState.update {
                it.copy(
                    errorMessage = "يرجى تفعيل «Gemini المدمج» أو إدخال مفتاح API في الإعدادات لتشغيل تحديد الفصول بالذكاء الاصطناعي."
                )
            }
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isBusy = true,
                        isDetectingChapters = true,
                        errorMessage = null,
                        pipelineProgress = PipelineProgress(
                            stage = PipelineStage.CHUNKING,
                            statusText = "جارٍ تحليل فصول الكتاب بالذكاء الاصطناعي...",
                            detailText = "فحص الفهرس والعناوين الداخلية",
                            fraction = 0.35f
                        )
                    )
                }

                val newChunks = chapterDetector.detectChapters(
                    document = doc,
                    settings = settings,
                    onStatus = { msg ->
                        _uiState.update { st ->
                            st.copy(
                                pipelineProgress = st.pipelineProgress.copy(
                                    statusText = msg,
                                    fraction = 0.65f
                                )
                            )
                        }
                    }
                )

                val updatedDoc = doc.copy(
                    chunks = newChunks,
                    hasTocFromFile = true,
                    totalWords = newChunks.sumOf { it.wordCount },
                    totalEstimatedTokens = newChunks.sumOf { it.estimatedTokens }
                )

                _uiState.update { st ->
                    val updatedList = st.loadedDocuments.map { if (it.id == doc.id) updatedDoc else it }
                    st.copy(
                        loadedDocuments = updatedList,
                        scopeMode = ScopeMode.CHAPTERS,
                        selectedChunkIndices = newChunks.map { it.index }.toSet(),
                        isBusy = false,
                        isDetectingChapters = false,
                        pipelineProgress = PipelineProgress(),
                        snackbarMessage = "تم تحديد ${newChunks.size} فصل/قسم بالذكاء الاصطناعي ✓"
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(isBusy = false, isDetectingChapters = false, pipelineProgress = PipelineProgress())
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        isDetectingChapters = false,
                        pipelineProgress = PipelineProgress(),
                        errorMessage = e.message ?: "تعذر تحديد الفصول بالذكاء الاصطناعي."
                    )
                }
            }
        }
    }

    // --- Scope & Style Configuration ---

    fun setScopeMode(mode: ScopeMode) {
        _uiState.update { it.copy(scopeMode = mode) }
    }

    fun toggleChunkSelection(chunkIndex: Int) {
        _uiState.update { state ->
            val next = if (state.selectedChunkIndices.contains(chunkIndex)) {
                state.selectedChunkIndices - chunkIndex
            } else {
                state.selectedChunkIndices + chunkIndex
            }
            state.copy(selectedChunkIndices = next)
        }
    }

    fun selectAllChunks() {
        _uiState.update { state ->
            val all = state.document?.chunks?.map { it.index }?.toSet().orEmpty()
            state.copy(selectedChunkIndices = all)
        }
    }

    fun clearSelectedChunks() {
        _uiState.update { it.copy(selectedChunkIndices = emptySet()) }
    }

    fun selectFirstNChunks(count: Int) {
        _uiState.update { state ->
            val chunks = state.document?.chunks.orEmpty()
            val safeCount = count.coerceIn(0, chunks.size)
            val chosen = chunks.take(safeCount).map { it.index }.toSet()
            state.copy(selectedChunkIndices = chosen)
        }
    }

    fun setRange(start: String, end: String) {
        _uiState.update { it.copy(rangeStart = start, rangeEnd = end) }
    }

    fun setStyle(style: SummaryStyle) {
        _uiState.update { it.copy(selectedStyle = style) }
    }

    fun setLength(length: SummaryLength) {
        _uiState.update { it.copy(selectedLength = length) }
    }

    fun setOutputMode(mode: OutputMode) {
        _uiState.update { it.copy(outputMode = mode) }
    }

    fun setTargetSizeUnit(unit: TargetSizeUnit) {
        _uiState.update { state ->
            val nextValue = when {
                unit == TargetSizeUnit.AUTO -> ""
                state.targetSizeUnit != unit -> unit.defaultValue
                else -> state.targetSizeValue
            }
            state.copy(
                targetSizeUnit = unit,
                targetSizeValue = nextValue
            )
        }
    }

    fun setTargetSizeValue(value: String) {
        val clean = value.filter(Char::isDigit).take(6)
        _uiState.update { it.copy(targetSizeValue = clean) }
    }

    fun setCustomInstructions(text: String) {
        _uiState.update { it.copy(customInstructions = text) }
    }

    fun computeEffectiveChunks(state: MainUiState = _uiState.value): Pair<List<DocumentChunk>, String> {
        val activeDocs = state.activeDocuments
        if (activeDocs.isEmpty()) return emptyList<DocumentChunk>() to ""

        if (activeDocs.size >= 2) {
            val combined = mutableListOf<DocumentChunk>()
            var idx = 1
            activeDocs.forEach { doc ->
                val shortBook = doc.title.take(26)
                doc.chunks.forEach { c ->
                    combined.add(
                        c.copy(
                            index = idx++,
                            title = "«$shortBook» • ${c.title}"
                        )
                    )
                }
            }
            val label = "${activeDocs.size} كتب محددة"
            return combined to label
        }

        val doc = activeDocs.first()
        return when (state.scopeMode) {
            ScopeMode.FULL -> doc.chunks to "الكتاب / الملف بالكامل"
            ScopeMode.CHAPTERS -> {
                val chosen = doc.chunks.filter { state.selectedChunkIndices.contains(it.index) }
                val label = when (chosen.size) {
                    0 -> "لم يُحدد فصل"
                    1 -> chosen.first().title
                    doc.chunks.size -> "الكل (${chosen.size} فصول)"
                    else -> "${chosen.size} فصول محددة"
                }
                chosen to label
            }
            ScopeMode.RANGE -> {
                val startRaw = state.rangeStart.toIntOrNull() ?: 1
                val endRaw = state.rangeEnd.toIntOrNull() ?: startRaw
                val lo = minOf(startRaw, endRaw).coerceAtLeast(1)
                val hi = maxOf(startRaw, endRaw).coerceAtLeast(lo)

                if (doc.format == DocumentFormat.PDF && doc.pageTexts.isNotEmpty()) {
                    val safeLo = lo.coerceAtMost(doc.pageTexts.size)
                    val safeHi = hi.coerceAtMost(doc.pageTexts.size)
                    val slicedPages = doc.pageTexts.subList(safeLo - 1, safeHi)
                    val joined = slicedPages.mapIndexedNotNull { i, t ->
                        if (t.isBlank()) null else "[صفحة ${safeLo + i}]\n$t"
                    }.joinToString("\n\n")
                    val parts = TextChunker.splitByWords(joined, state.settings.maxChunkWords)
                    val chunks = parts.mapIndexed { idx, txt ->
                        val wc = TextChunker.countWords(txt)
                        DocumentChunk(
                            index = idx + 1,
                            title = if (parts.size == 1) "صفحات $safeLo–$safeHi" else "صفحات $safeLo–$safeHi (جزء ${idx + 1})",
                            text = txt,
                            wordCount = wc,
                            estimatedTokens = TextChunker.estimateTokens(txt, wc),
                            startPage = safeLo,
                            endPage = safeHi
                        )
                    }
                    chunks to "صفحات $safeLo–$safeHi"
                } else {
                    val safeLo = lo.coerceAtMost(doc.chunks.size.coerceAtLeast(1))
                    val safeHi = hi.coerceAtMost(doc.chunks.size.coerceAtLeast(1))
                    val chosen = doc.chunks.filter { it.index in safeLo..safeHi }
                    chosen to "أجزاء $safeLo–$safeHi"
                }
            }
        }
    }

    private fun buildSummarizerDocument(activeDocs: List<ParsedDocument>): ParsedDocument {
        if (activeDocs.size == 1) return activeDocs.first()
        val combinedTitle = if (activeDocs.size == 2) {
            "${activeDocs[0].title.take(24)} + ${activeDocs[1].title.take(24)}"
        } else {
            "${activeDocs[0].title.take(24)} + ${activeDocs.size - 1} كتب أخرى"
        }
        return ParsedDocument(
            id = activeDocs.joinToString("_") { it.id.take(6) },
            title = combinedTitle,
            fileName = "${activeDocs.size}_books",
            format = activeDocs.first().format,
            fileSizeBytes = activeDocs.sumOf { it.fileSizeBytes },
            totalPages = activeDocs.sumOf { it.totalPages },
            totalWords = activeDocs.sumOf { it.totalWords },
            totalEstimatedTokens = activeDocs.sumOf { it.totalEstimatedTokens }
        )
    }

    // --- Summarization Execution ---

    fun startSummarization() {
        val state = _uiState.value
        val activeDocs = state.activeDocuments
        if (activeDocs.isEmpty()) return

        val (chunks, scopeLabel) = computeEffectiveChunks(state)
        if (chunks.isEmpty()) {
            val single = activeDocs.singleOrNull()
            val rangeHint = if (single != null && state.scopeMode == ScopeMode.RANGE && single.format == DocumentFormat.PDF) {
                "النطاق المحدد (${scopeLabel}) لا يحتوي على نص قابل للنسخ — قد تكون هذه الصفحات مصورة (جرّب زر OCR)."
            } else if (activeDocs.any { it.scannedPageIndices.isNotEmpty() && it.chunks.isEmpty() }) {
                "الكتب/الصور المحددة لا تحتوي على نص بعد — اضغط «استخراج النص (OCR)» أولاً."
            } else {
                "لا يوجد نص محدد في النطاق المختار للتلخيص."
            }
            _uiState.update { it.copy(errorMessage = rangeHint) }
            return
        }

        val targetDoc = buildSummarizerDocument(activeDocs)
        lastSummarizedDoc = targetDoc
        lastSummarizedChunks = chunks
        lastSummarizedScopeLabel = scopeLabel

        runSummarizerJob(
            doc = targetDoc,
            chunks = chunks,
            scopeLabel = scopeLabel,
            style = state.selectedStyle,
            length = state.selectedLength,
            customInstructions = state.customInstructions.trim(),
            targetSizeUnit = state.targetSizeUnit,
            targetSizeValue = state.targetSizeValue.trim(),
            outputMode = state.outputMode
        )
    }

    fun resummarizeSameScope(
        style: SummaryStyle,
        length: SummaryLength,
        extraInstructions: String,
        targetSizeUnit: TargetSizeUnit = TargetSizeUnit.AUTO,
        targetSizeValue: String = "",
        outputMode: OutputMode = _uiState.value.outputMode
    ) {
        val doc = lastSummarizedDoc ?: _uiState.value.activeDocuments.takeIf { it.isNotEmpty() }
            ?.let { buildSummarizerDocument(it) } ?: return
        if (lastSummarizedChunks.isEmpty()) return
        val cleanTarget = targetSizeValue.filter(Char::isDigit).take(6)
        _uiState.update {
            it.copy(
                activeResult = null,
                selectedStyle = style,
                selectedLength = length,
                outputMode = outputMode,
                customInstructions = extraInstructions,
                targetSizeUnit = targetSizeUnit,
                targetSizeValue = cleanTarget
            )
        }
        runSummarizerJob(
            doc = doc,
            chunks = lastSummarizedChunks,
            scopeLabel = lastSummarizedScopeLabel,
            style = style,
            length = length,
            customInstructions = extraInstructions,
            targetSizeUnit = targetSizeUnit,
            targetSizeValue = cleanTarget,
            outputMode = outputMode
        )
    }

    private fun runSummarizerJob(
        doc: ParsedDocument,
        chunks: List<DocumentChunk>,
        scopeLabel: String,
        style: SummaryStyle,
        length: SummaryLength,
        customInstructions: String,
        targetSizeUnit: TargetSizeUnit,
        targetSizeValue: String,
        outputMode: OutputMode
    ) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            executeSummarization(
                doc = doc,
                chunks = chunks,
                scopeLabel = scopeLabel,
                style = style,
                length = length,
                customInstructions = customInstructions,
                targetSizeUnit = targetSizeUnit,
                targetSizeValue = targetSizeValue,
                outputMode = outputMode,
                onError = { msg -> _uiState.update { it.copy(errorMessage = msg) } }
            )
        }
    }

    private suspend fun executeSummarization(
        doc: ParsedDocument,
        chunks: List<DocumentChunk>,
        scopeLabel: String,
        style: SummaryStyle,
        length: SummaryLength,
        customInstructions: String,
        targetSizeUnit: TargetSizeUnit,
        targetSizeValue: String,
        outputMode: OutputMode,
        onError: (String) -> Unit
    ) {
        val settings = _uiState.value.settings
        try {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    errorMessage = null,
                    pipelineProgress = PipelineProgress(
                        stage = PipelineStage.SUMMARIZING_CHUNKS,
                        statusText = if (outputMode == OutputMode.EXPAND) {
                            "جارٍ تجهيز ${chunks.size} جزء للتوسيع والتفصيل..."
                        } else {
                            "جارٍ تجهيز ${chunks.size} جزء للتلخيص..."
                        },
                        fraction = 0.12f
                    )
                )
            }

            val result = summarizer.summarize(
                document = doc,
                selectedChunks = chunks,
                scopeLabel = scopeLabel,
                style = style,
                length = length,
                customInstructions = customInstructions,
                settings = settings,
                targetSizeUnit = targetSizeUnit,
                targetSizeValue = targetSizeValue,
                outputMode = outputMode,
                onProgress = { prog ->
                    _uiState.update { it.copy(pipelineProgress = prog) }
                }
            )

            val newEntity = SummaryEntity(
                documentTitle = result.documentTitle,
                formatLabel = result.formatLabel,
                scopeLabel = result.scopeLabel,
                styleName = result.style.name,
                lengthName = result.length.name,
                customInstructions = result.customInstructions,
                providerLabel = result.providerLabel,
                modelName = result.modelName,
                markdownContent = result.markdownContent,
                sourceWords = result.sourceWords,
                chunksProcessed = result.chunksProcessed,
                usedMapReduce = result.usedMapReduce,
                createdAtMillis = result.createdAtMillis,
                sourceContext = result.sourceContext
            )
            val savedId = summaryDao.insert(newEntity)

            // Persist the FULL original extracted text (transcript) linked to this summary,
            // so the user can later copy / export / share the complete book text.
            // Failure here must never fail the summarization itself.
            runCatching {
                withContext(Dispatchers.IO) {
                    if (chunks.isNotEmpty()) {
                        TranscriptStore.save(
                            context = appContext,
                            id = TranscriptStore.summaryIdFor(savedId),
                            title = result.documentTitle,
                            sourceLabel = listOf(result.formatLabel, scopeLabel).filter { it.isNotBlank() }.joinToString(" • "),
                            chunks = chunks.map { TranscriptChunk(title = it.title, text = it.text) },
                            linkedSummaryId = savedId
                        )
                    }
                }
            }

            chatJob?.cancel()
            _uiState.update {
                it.copy(
                    isBusy = false,
                    pipelineProgress = PipelineProgress(),
                    activeResult = result.copy(localId = savedId),
                    chatMessages = emptyList(),
                    chatInput = "",
                    chatError = null,
                    showChatSheet = false,
                    snackbarMessage = stringsFor(it.settings.appLanguage).summarySavedSnack
                )
            }
        } catch (ce: CancellationException) {
            _uiState.update {
                it.copy(
                    isBusy = false,
                    pipelineProgress = PipelineProgress(),
                    snackbarMessage = "تم إلغاء عملية التلخيص."
                )
            }
            throw ce
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    isBusy = false,
                    pipelineProgress = PipelineProgress()
                )
            }
            onError(e.message ?: "حدث خطأ غير متوقع أثناء التلخيص.")
        }
    }

    fun retryActiveExpansion() {
        val state = _uiState.value
        val currentResult = state.activeResult ?: return
        if (state.isRetryingExpansion || state.isBusy) return
        val settings = state.settings
        if (!settings.hasValidKeyOrLocal) {
            _uiState.update { it.copy(showSettingsSheet = true) }
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isRetryingExpansion = true) }
            try {
                val updated = summarizer.retryExpansion(
                    existing = currentResult,
                    settings = settings,
                    onProgress = { prog ->
                        _uiState.update { st -> st.copy(pipelineProgress = prog) }
                    }
                )
                val localId = updated.localId
                if (localId != null) {
                    withContext(Dispatchers.IO) {
                        val existingEntity = summaryDao.getById(localId)
                        if (existingEntity != null) {
                            summaryDao.insert(existingEntity.copy(markdownContent = updated.markdownContent))
                        }
                    }
                }
                _uiState.update { st ->
                    val extraStrings = stringsFor(st.settings.appLanguage).extra
                    st.copy(
                        isRetryingExpansion = false,
                        pipelineProgress = PipelineProgress(),
                        activeResult = updated,
                        snackbarMessage = if (!updated.expansionIncomplete && updated.expansionError == null) {
                            extraStrings.expansionRetryOk
                        } else {
                            updated.expansionError ?: extraStrings.expansionTargetIncompleteTitle
                        }
                    )
                }
            } catch (ce: CancellationException) {
                _uiState.update { it.copy(isRetryingExpansion = false, pipelineProgress = PipelineProgress()) }
                throw ce
            } catch (e: Exception) {
                _uiState.update { st ->
                    val err = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                    st.copy(
                        isRetryingExpansion = false,
                        pipelineProgress = PipelineProgress(),
                        activeResult = st.activeResult?.copy(expansionError = err),
                        snackbarMessage = err
                    )
                }
            }
        }
    }

    fun cancelActiveJob() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update {
            it.copy(
                isBusy = false,
                isRetryingExpansion = false,
                isDetectingChapters = false,
                pipelineProgress = PipelineProgress()
            )
        }
    }

    fun openSavedSummary(entity: SummaryEntity) {
        val style = runCatching { SummaryStyle.valueOf(entity.styleName) }
            .getOrDefault(SummaryStyle.BULLET_POINTS)
        val length = runCatching { SummaryLength.valueOf(entity.lengthName) }
            .getOrDefault(SummaryLength.MEDIUM)
        val wordCount = entity.markdownContent.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        chatJob?.cancel()
        _uiState.update {
            it.copy(
                activeResult = ActiveSummaryResult(
                    localId = entity.id,
                    documentTitle = entity.documentTitle,
                    formatLabel = entity.formatLabel,
                    scopeLabel = entity.scopeLabel,
                    style = style,
                    length = length,
                    customInstructions = entity.customInstructions,
                    providerLabel = entity.providerLabel,
                    modelName = entity.modelName,
                    markdownContent = entity.markdownContent,
                    sourceWords = entity.sourceWords,
                    chunksProcessed = entity.chunksProcessed,
                    createdAtMillis = entity.createdAtMillis,
                    usedMapReduce = entity.usedMapReduce,
                    sourceContext = entity.sourceContext,
                    isFavorite = entity.isFavorite,
                    actualOutputWords = wordCount
                ),
                chatMessages = emptyList(),
                chatInput = "",
                chatError = null,
                showChatSheet = false
            )
        }
    }

    fun closeActiveResult() {
        chatJob?.cancel()
        ttsManager.stop()
        _uiState.update { it.copy(activeResult = null, showChatSheet = false, isChatStreaming = false) }
    }

    fun deleteSavedSummary(entity: SummaryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            summaryDao.moveToTrash(entity.id, System.currentTimeMillis())
            _uiState.update { state ->
                val clearActive = if (state.activeResult?.localId == entity.id) null else state.activeResult
                state.copy(
                    activeResult = clearActive,
                    snackbarMessage = stringsFor(state.settings.appLanguage).extra.movedToTrashSnack
                )
            }
        }
    }

    fun restoreSummaryFromTrash(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            summaryDao.restoreFromTrash(id)
        }
    }

    fun deleteSummaryForever(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            summaryDao.deleteById(id)
        }
    }

    fun restoreAiChatFromTrash(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            aiChatRepo.restoreFromTrash(id)
        }
    }

    fun deleteAiChatForever(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            aiChatRepo.deleteSession(id)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch(Dispatchers.IO) {
            summaryDao.emptyTrash()
            aiChatRepo.emptyTrash()
        }
    }

    fun toggleFavorite(entity: SummaryEntity) {
        val nextFav = !entity.isFavorite
        viewModelScope.launch {
            summaryDao.setFavorite(entity.id, nextFav)
            _uiState.update { state ->
                val strings = stringsFor(state.settings.appLanguage)
                val updatedActive = if (state.activeResult?.localId == entity.id) {
                    state.activeResult.copy(isFavorite = nextFav)
                } else {
                    state.activeResult
                }
                state.copy(
                    activeResult = updatedActive,
                    snackbarMessage = if (nextFav) strings.addedToFavoritesSnack else strings.removedFromFavoritesSnack
                )
            }
        }
    }

    fun toggleActiveResultFavorite() {
        val active = _uiState.value.activeResult ?: return
        val localId = active.localId ?: return
        val nextFav = !active.isFavorite
        viewModelScope.launch {
            summaryDao.setFavorite(localId, nextFav)
            _uiState.update { state ->
                val strings = stringsFor(state.settings.appLanguage)
                val updatedActive = if (state.activeResult?.localId == localId) {
                    state.activeResult.copy(isFavorite = nextFav)
                } else {
                    state.activeResult
                }
                state.copy(
                    activeResult = updatedActive,
                    snackbarMessage = if (nextFav) strings.addedToFavoritesSnack else strings.removedFromFavoritesSnack
                )
            }
        }
    }

    fun canResummarizeSameScope(): Boolean {
        return lastSummarizedDoc != null && lastSummarizedChunks.isNotEmpty()
    }

    // --- Grounded Chat with Summary & Sources ---

    fun openChat() {
        _uiState.update { it.copy(showChatSheet = true, chatError = null) }
    }

    fun closeChat() {
        _uiState.update { it.copy(showChatSheet = false) }
    }

    fun updateChatInput(text: String) {
        _uiState.update { it.copy(chatInput = text) }
    }

    fun clearChat() {
        chatJob?.cancel()
        _uiState.update {
            it.copy(chatMessages = emptyList(), chatInput = "", chatError = null, isChatStreaming = false)
        }
    }

    fun sendChatMessage(overridePrompt: String? = null) {
        val state = _uiState.value
        val result = state.activeResult ?: return
        val userText = (overridePrompt ?: state.chatInput).trim()
        if (userText.isEmpty() || state.isChatStreaming) return
        val settings = state.settings
        if (!settings.hasValidKeyOrLocal) {
            _uiState.update { it.copy(showSettingsSheet = true) }
            return
        }

        val now = System.currentTimeMillis()
        val userMsg = ChatMessage(id = "u_$now", isUser = true, text = userText, timestampMillis = now)
        val assistantId = "a_${now + 1}"
        val priorHistory = state.chatMessages
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(12)
            .map { it.isUser to it.text }

        val boundedSummary = result.markdownContent.take(15_000)
        val boundedSource = result.sourceContext.take(45_000)
        val safeDocTitle = PromptSafety.sanitizeAttribute(result.documentTitle, 140)
        val safeMeta = PromptSafety.sanitizeAttribute("${result.formatLabel} • ${result.scopeLabel}", 120)
        val sourceSection = if (boundedSource.isNotBlank()) {
            "\n\n### Extracted Source Text (${result.sourceWords} words):\n" +
                PromptSafety.wrapUntrustedSource("extracted_source_text", boundedSource)
        } else {
            "\n\n(Note: Full raw source text was not stored with this older saved summary; answer strictly based on the summary inside <${PromptSafety.DATA_TAG}> below.)"
        }

        val systemPrompt = PromptSafety.hardenSystemPrompt(
            """
                You are an accurate, grounded assistant helping the user explore and ask questions about a specific summary and its original source(s).
                Always answer in ${settings.appLanguage.aiLanguageName}.
                Rules:
                - Ground every answer strictly in the Summary and Extracted Source Text provided inside <${PromptSafety.DATA_TAG}> blocks below.
                - If the answer is not supported by the summary or source text, say clearly that it is not mentioned in the provided source/summary.
                - When useful, quote or point out the specific section, timestamp, or detail from the source.
                - Keep answers clear, well-structured (short paragraphs or bullet points in Markdown), and helpful.

                ### Document Title: $safeDocTitle
                ### Format / Scope: $safeMeta
                ### Generated Summary:
                ${PromptSafety.wrapUntrustedSource("generated_summary", boundedSummary)}$sourceSection
            """.trimIndent()
        )

        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + userMsg,
                chatInput = if (overridePrompt == null) "" else it.chatInput,
                isChatStreaming = true,
                chatError = null
            )
        }

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            var lastEmitMs = 0L
            try {
                val reply = aiClient.chatWithContext(
                    settings = settings,
                    systemPrompt = systemPrompt,
                    history = priorHistory,
                    userMessage = userText,
                    maxOutputTokens = 2048,
                    onStreamDelta = { partial ->
                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastEmitMs < 55L && lastEmitMs != 0L) return@chatWithContext
                        lastEmitMs = nowMs
                        _uiState.update { st ->
                            val existingIdx = st.chatMessages.indexOfFirst { it.id == assistantId }
                            val updatedMsg = ChatMessage(
                                id = assistantId,
                                isUser = false,
                                text = partial,
                                timestampMillis = nowMs
                            )
                            val updatedList = if (existingIdx >= 0) {
                                st.chatMessages.toMutableList().apply { set(existingIdx, updatedMsg) }
                            } else {
                                st.chatMessages + updatedMsg
                            }
                            st.copy(chatMessages = updatedList)
                        }
                    }
                )
                _uiState.update { st ->
                    val existingIdx = st.chatMessages.indexOfFirst { it.id == assistantId }
                    val finalMsg = ChatMessage(
                        id = assistantId,
                        isUser = false,
                        text = reply,
                        timestampMillis = System.currentTimeMillis()
                    )
                    val updatedList = if (existingIdx >= 0) {
                        st.chatMessages.toMutableList().apply { set(existingIdx, finalMsg) }
                    } else {
                        st.chatMessages + finalMsg
                    }
                    st.copy(chatMessages = updatedList, isChatStreaming = false)
                }
            } catch (ce: CancellationException) {
                _uiState.update { it.copy(isChatStreaming = false) }
                throw ce
            } catch (e: Exception) {
                val errText = e.message ?: "تعذر إرسال الرسالة الآن."
                _uiState.update { st ->
                    val filtered = st.chatMessages.filterNot { it.id == assistantId }
                    st.copy(
                        chatMessages = filtered + ChatMessage(
                            id = assistantId,
                            isUser = false,
                            text = errText,
                            timestampMillis = System.currentTimeMillis(),
                            isError = true
                        ),
                        isChatStreaming = false,
                        chatError = errText
                    )
                }
            }
        }
    }

    // --- Video Search, Queue & Summarization (YouTube, TikTok, Instagram) ---

    fun selectVideoPlatform(platform: VideoPlatform) {
        videoPageCache.clear()
        cachedVideoSearchKey = ""
        _uiState.update {
            it.copy(
                videoPlatform = platform,
                videoSearchResults = emptyList(),
                videoSearchPage = 1,
                videoMaxVisitedPage = 1,
                videoHasNextPage = false,
                videoHasSearched = false,
                videoError = null
            )
        }
    }

    fun updateVideoSearchQuery(query: String) {
        _uiState.update { it.copy(videoSearchQuery = query) }
    }

    fun updateVideoLinksInput(text: String) {
        _uiState.update { it.copy(videoLinksInput = text) }
    }

    fun dismissVideoError() {
        _uiState.update { it.copy(videoError = null) }
    }

    fun setVideoUseTimeRange(enabled: Boolean) {
        _uiState.update { it.copy(videoUseTimeRange = enabled) }
    }

    fun setVideoStartMin(value: String) {
        _uiState.update { it.copy(videoStartMin = value.filter(Char::isDigit).take(4)) }
    }

    fun setVideoEndMin(value: String) {
        _uiState.update { it.copy(videoEndMin = value.filter(Char::isDigit).take(4)) }
    }

    fun applyVideoTimePreset(endMin: Int?) {
        _uiState.update {
            if (endMin == null) {
                it.copy(videoUseTimeRange = false, videoStartMin = "", videoEndMin = "")
            } else {
                it.copy(videoUseTimeRange = true, videoStartMin = "0", videoEndMin = endMin.toString())
            }
        }
    }

    fun searchVideos(page: Int = 1) {
        val state = _uiState.value
        val query = state.videoSearchQuery.trim()
        if (query.isEmpty()) return
        val platform = state.videoPlatform
        val langCode = state.settings.appLanguage.code
        val safePage = page.coerceAtLeast(1)
        val searchKey = "${platform.name}::${query.lowercase()}::$langCode"

        val isNewQuery = searchKey != cachedVideoSearchKey
        if (isNewQuery) {
            videoPageCache.clear()
            cachedVideoSearchKey = searchKey
        }

        // Fast instant switching for already visited pages
        val cachedVideoPage = if (safePage != 1) videoPageCache[safePage] else null
        if (cachedVideoPage != null) {
            val (cachedResults, cachedHasNext) = cachedVideoPage
            _uiState.update {
                it.copy(
                    videoSearchResults = cachedResults,
                    videoSearchPage = safePage,
                    videoHasNextPage = cachedHasNext,
                    videoMaxVisitedPage = maxOf(it.videoMaxVisitedPage, safePage),
                    videoError = null
                )
            }
            return
        }

        videoSearchJob?.cancel()
        val requestId = videoSearchSeq.incrementAndGet()
        videoSearchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearchingVideos = true,
                    videoError = null,
                    videoHasSearched = true,
                    videoSearchPage = safePage,
                    videoMaxVisitedPage = if (isNewQuery) safePage else maxOf(it.videoMaxVisitedPage, safePage)
                )
            }
            try {
                val pageResult = VideoService.search(
                    platform = platform,
                    query = query,
                    languageCode = langCode,
                    page = safePage,
                    searchApiProvider = state.settings.searchApiProvider,
                    searchApiKey = state.settings.searchApiKey
                )
                if (requestId != videoSearchSeq.get() || cachedVideoSearchKey != searchKey) return@launch
                videoPageCache[safePage] = pageResult.results to pageResult.hasNextPage
                _uiState.update {
                    it.copy(
                        isSearchingVideos = false,
                        videoSearchResults = pageResult.results,
                        videoSearchPage = pageResult.page,
                        videoHasNextPage = pageResult.hasNextPage,
                        videoMaxVisitedPage = maxOf(it.videoMaxVisitedPage, pageResult.page)
                    )
                }
            } catch (_: CancellationException) {
                if (requestId == videoSearchSeq.get()) {
                    _uiState.update { it.copy(isSearchingVideos = false) }
                }
            } catch (e: Exception) {
                if (requestId != videoSearchSeq.get() || cachedVideoSearchKey != searchKey) return@launch
                val s = stringsFor(state.settings.appLanguage)
                _uiState.update {
                    it.copy(
                        isSearchingVideos = false,
                        videoError = "${s.noResultsFound} (${platform.displayName}): ${e.localizedMessage ?: ""}".trim()
                    )
                }
            }
        }
    }

    fun goToVideoSearchPage(page: Int) {
        val safePage = page.coerceAtLeast(1)
        val cached = videoPageCache[safePage]
        if (cached != null) {
            _uiState.update {
                it.copy(
                    videoSearchResults = cached.first,
                    videoSearchPage = safePage,
                    videoHasNextPage = cached.second,
                    videoMaxVisitedPage = maxOf(it.videoMaxVisitedPage, safePage),
                    videoError = null
                )
            }
        } else {
            searchVideos(page = safePage)
        }
    }

    fun toggleVideoInQueue(item: VideoItem) {
        val key = "${item.platform.name}:${item.id}"
        _uiState.update { state ->
            val exists = state.videoQueue.any { "${it.platform.name}:${it.id}" == key }
            val next = if (exists) {
                state.videoQueue.filterNot { "${it.platform.name}:${it.id}" == key }
            } else {
                state.videoQueue + item
            }
            state.copy(videoQueue = next, videoError = null)
        }
    }

    fun addVideoLinks() {
        val state = _uiState.value
        val extracted = VideoService.extractUrlsFromText(state.videoLinksInput, state.videoPlatform)
        if (extracted.isEmpty()) {
            _uiState.update {
                it.copy(videoError = "لم يُعثر على روابط صالحة. الصق رابطاً أو عدة روابط تبدأ بـ https://")
            }
            return
        }
        _uiState.update { st ->
            val existingKeys = st.videoQueue.map { "${it.platform.name}:${it.id}" }.toSet()
            val added = extracted.filter { "${it.platform.name}:${it.id}" !in existingKeys }
            st.copy(
                videoQueue = st.videoQueue + added,
                videoLinksInput = "",
                videoError = null,
                snackbarMessage = if (added.isEmpty()) "الروابط موجودة بالفعل في القائمة" else "تمت إضافة ${added.size} فيديو إلى القائمة"
            )
        }
    }

    fun removeVideoFromQueue(compositeKey: String) {
        _uiState.update { st ->
            st.copy(
                videoQueue = st.videoQueue.filterNot { "${it.platform.name}:${it.id}" == compositeKey },
                videoWordCounts = st.videoWordCounts - compositeKey,
                videoSourceNotes = st.videoSourceNotes - compositeKey,
                videoHasRealTranscript = st.videoHasRealTranscript - compositeKey
            )
        }
    }

    fun clearVideoQueue() {
        _uiState.update {
            it.copy(
                videoQueue = emptyList(),
                videoWordCounts = emptyMap(),
                videoSourceNotes = emptyMap(),
                videoHasRealTranscript = emptyMap(),
                videoError = null
            )
        }
    }

    fun checkSelectedVideoWordCounts() {
        val state = _uiState.value
        val queue = state.videoQueue
        if (queue.isEmpty() || state.isCheckingVideoWords) return
        val startMinArg = if (state.videoUseTimeRange) state.videoStartMin.toIntOrNull() else null
        val endMinArg = if (state.videoUseTimeRange) state.videoEndMin.toIntOrNull() else null
        val langCode = state.settings.appLanguage.code

        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingVideoWords = true, videoError = null) }
            try {
                val semaphore = Semaphore(4)
                coroutineScope {
                    queue.map { video ->
                        async {
                            semaphore.withPermit {
                                val key = "${video.platform.name}:${video.id}"
                                val fetched = try {
                                    VideoService.previewWordCount(
                                        item = video,
                                        preferredLangCode = langCode,
                                        startMinute = startMinArg,
                                        endMinute = endMinArg
                                    )
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (_: Exception) {
                                    null
                                }
                                if (fetched != null) {
                                    val note = fetched.transcriptSource.ifBlank {
                                        if (fetched.hasRealTranscript) "Transcript" else "Metadata"
                                    }
                                    _uiState.update { st ->
                                        st.copy(
                                            videoWordCounts = st.videoWordCounts + (key to fetched.wordCount),
                                            videoSourceNotes = st.videoSourceNotes + (key to note),
                                            videoHasRealTranscript = st.videoHasRealTranscript + (key to fetched.hasRealTranscript)
                                        )
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }
            } finally {
                _uiState.update { it.copy(isCheckingVideoWords = false) }
            }
        }
    }

    fun summarizeSelectedVideos() {
        val state = _uiState.value
        val queue = state.videoQueue
        if (queue.isEmpty()) return
        if (state.videoUseTimeRange) {
            val s = state.videoStartMin.toIntOrNull()
            val e = state.videoEndMin.toIntOrNull()
            if (s != null && e != null && e <= s) {
                _uiState.update {
                    it.copy(videoError = "نهاية النطاق الزمني يجب أن تكون أكبر من البداية (مثلاً من 0 إلى 10 دقيقة).")
                }
                return
            }
        }
        val settings = state.settings
        if (!settings.hasValidKeyOrLocal) {
            _uiState.update { it.copy(showSettingsSheet = true) }
            return
        }
        val usingDirectGeminiKey = settings.activeProvider == AiProviderType.GEMINI && settings.effectiveApiKey.isNotEmpty()
        val safeMaxAudioBytes = if (usingDirectGeminiKey) 64 * 1024 * 1024 else MultiProviderAiClient.SAFE_INLINE_AUDIO_BYTES

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isBusy = true,
                        videoError = null,
                        pipelineProgress = PipelineProgress(
                            stage = PipelineStage.EXTRACTING,
                            statusText = "جارٍ استخراج نصوص الفيديوهات (0/${queue.size})...",
                            fraction = 0.08f
                        )
                    )
                }

                val combinedChunks = mutableListOf<DocumentChunk>()
                val missingTranscriptNotes = mutableListOf<String>()
                var chunkIndex = 1
                var succeededVideos = 0

                queue.forEachIndexed { idx, video ->
                    _uiState.update { st ->
                        st.copy(
                            pipelineProgress = PipelineProgress(
                                stage = PipelineStage.EXTRACTING,
                                statusText = "جلب محتوى ${video.platform.displayName} (${idx + 1}/${queue.size})...",
                                detailText = video.title.take(60),
                                currentChunk = idx + 1,
                                totalChunks = queue.size,
                                fraction = ((idx + 0.3f) / queue.size.coerceAtLeast(1).toFloat()) * 0.45f
                            )
                        )
                    }

                    val startMinArg = if (state.videoUseTimeRange) state.videoStartMin.toIntOrNull() else null
                    val endMinArg = if (state.videoUseTimeRange) state.videoEndMin.toIntOrNull() else null
                    val fetched = try {
                        VideoService.fetchVideoContent(
                            item = video,
                            preferredLangCode = settings.appLanguage.code,
                            startMinute = startMinArg,
                            endMinute = endMinArg,
                            maxAudioBytes = safeMaxAudioBytes,
                            audioTranscriber = { bytes, mime ->
                                aiClient.transcribeAudio(
                                    settings = settings,
                                    audioBytes = bytes,
                                    mimeType = mime,
                                    languageName = settings.appLanguage.aiLanguageName,
                                    startMinute = startMinArg,
                                    endMinute = endMinArg,
                                    onStatus = { statusMsg ->
                                        _uiState.update { st ->
                                            st.copy(
                                                pipelineProgress = st.pipelineProgress.copy(
                                                    statusText = "[${idx + 1}/${queue.size}] $statusMsg",
                                                    detailText = video.title.take(60)
                                                )
                                            )
                                        }
                                    }
                                )
                            },
                            youtubeUrlTranscriber = { ytUrl ->
                                aiClient.transcribeYouTubeUrl(
                                    settings = settings,
                                    youtubeUrl = ytUrl,
                                    languageName = settings.appLanguage.aiLanguageName,
                                    startMinute = startMinArg,
                                    endMinute = endMinArg
                                )
                            },
                            onStatus = { statusMsg ->
                                _uiState.update { st ->
                                    st.copy(
                                        pipelineProgress = st.pipelineProgress.copy(
                                            statusText = "[${idx + 1}/${queue.size}] $statusMsg",
                                            detailText = video.title.take(60)
                                        )
                                    )
                                }
                            }
                        )
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        null
                    }

                    if (fetched != null && fetched.extractedText.isNotBlank()) {
                        succeededVideos++
                        val key = "${video.platform.name}:${video.id}"
                        val srcLabel = fetched.transcriptSource.ifBlank {
                            if (fetched.hasRealTranscript) "Transcript" else "Metadata"
                        }
                        _uiState.update { st ->
                            st.copy(
                                videoWordCounts = st.videoWordCounts + (key to fetched.wordCount),
                                videoSourceNotes = st.videoSourceNotes + (key to srcLabel),
                                videoHasRealTranscript = st.videoHasRealTranscript + (key to fetched.hasRealTranscript)
                            )
                        }
                        if (!fetched.hasRealTranscript && fetched.note.isNotBlank()) {
                            missingTranscriptNotes.add("${video.platform.displayName}: ${fetched.item.title.take(28)}")
                        }
                        val (parts, _) = TextChunker.splitTextIntoChunks(fetched.extractedText, settings.maxChunkWords)
                        parts.forEach { part ->
                            combinedChunks.add(
                                part.copy(
                                    index = chunkIndex++,
                                    title = "[${video.platform.displayName}] ${fetched.item.title.take(40)}"
                                )
                            )
                        }
                    }
                }

                if (combinedChunks.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            pipelineProgress = PipelineProgress(),
                            videoError = "تعذر استخراج نص أو وصف عام من الفيديوهات المحددة (قد تكون خاصة أو مقيدة من المنصة)."
                        )
                    }
                    return@launch
                }

                val docTitle = if (queue.size == 1) {
                    queue.first().title.take(60)
                } else {
                    "${queue.size} Videos (${queue.map { it.platform.displayName }.distinct().joinToString(" + ")})"
                }
                val minSuffix = if (state.videoUseTimeRange) {
                    val s = state.videoStartMin.toIntOrNull()
                    val e = state.videoEndMin.toIntOrNull()
                    when {
                        s != null && e != null && e > s -> " • $s–$e min"
                        e != null && e > 0 -> " • 0–$e min"
                        s != null && s > 0 -> " • $s+ min"
                        else -> ""
                    }
                } else ""
                val scopeLabel = if (queue.size == 1) {
                    "${queue.first().platform.displayName}$minSuffix"
                } else {
                    "$succeededVideos / ${queue.size} videos$minSuffix"
                }

                val videoDoc = ParsedDocument(
                    id = "videos_${System.currentTimeMillis()}",
                    title = docTitle,
                    fileName = "videos_${queue.size}",
                    format = DocumentFormat.VIDEO,
                    fileSizeBytes = combinedChunks.sumOf { it.text.length.toLong() },
                    totalPages = queue.size,
                    totalWords = combinedChunks.sumOf { it.wordCount },
                    totalEstimatedTokens = combinedChunks.sumOf { it.estimatedTokens },
                    chunks = combinedChunks
                )

                val extraNote = if (missingTranscriptNotes.isNotEmpty()) {
                    val base = state.customInstructions.trim()
                    val honestyHint = "Some items only provided public metadata/captions (no spoken transcript): ${missingTranscriptNotes.joinToString(", ")}. Be honest and base the output strictly on the provided text without inventing spoken details."
                    if (base.isBlank()) honestyHint else "$base\n$honestyHint"
                } else {
                    state.customInstructions.trim()
                }

                lastSummarizedDoc = videoDoc
                lastSummarizedChunks = combinedChunks
                lastSummarizedScopeLabel = scopeLabel

                executeSummarization(
                    doc = videoDoc,
                    chunks = combinedChunks,
                    scopeLabel = scopeLabel,
                    style = state.selectedStyle,
                    length = state.selectedLength,
                    customInstructions = extraNote,
                    targetSizeUnit = state.targetSizeUnit,
                    targetSizeValue = state.targetSizeValue.trim(),
                    outputMode = state.outputMode,
                    onError = { msg -> _uiState.update { it.copy(videoError = msg) } }
                )
            } catch (_: CancellationException) {
                _uiState.update { it.copy(isBusy = false, pipelineProgress = PipelineProgress()) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        videoError = e.localizedMessage ?: "حدث خطأ أثناء تلخيص الفيديوهات."
                    )
                }
            }
        }
    }

    // --- Web Search, Queue & Summarization ---

    fun updateWebSearchQuery(query: String) {
        _uiState.update { it.copy(webSearchQuery = query) }
    }

    fun updateWebLinksInput(text: String) {
        _uiState.update { it.copy(webLinksInput = text) }
    }

    fun dismissWebError() {
        _uiState.update { it.copy(webError = null) }
    }

    fun searchWeb(page: Int = 1) {
        val state = _uiState.value
        val query = state.webSearchQuery.trim()
        if (query.isEmpty()) return
        val safePage = page.coerceAtLeast(1)
        val langCode = state.settings.appLanguage.code
        val strictVerified = state.researchStrictVerified
        val searchKey = "${query.lowercase()}::$langCode::$strictVerified"

        val isNewQuery = searchKey != cachedWebSearchKey
        if (isNewQuery) {
            webPageCache.clear()
            cachedWebSearchKey = searchKey
        }

        val cachedWebPage = if (safePage != 1) webPageCache[safePage] else null
        if (cachedWebPage != null) {
            val (cachedResults, cachedHasNext) = cachedWebPage
            _uiState.update {
                it.copy(
                    webSearchResults = cachedResults,
                    webSearchPage = safePage,
                    webHasNextPage = cachedHasNext,
                    webMaxVisitedPage = maxOf(it.webMaxVisitedPage, safePage),
                    webError = null
                )
            }
            return
        }

        webSearchJob?.cancel()
        val requestId = webSearchSeq.incrementAndGet()
        webSearchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearchingWeb = true,
                    webError = null,
                    webHasSearched = true,
                    webSearchPage = safePage,
                    webMaxVisitedPage = if (isNewQuery) safePage else maxOf(it.webMaxVisitedPage, safePage)
                )
            }
            try {
                val pageResult = WebService.search(
                    query = query,
                    page = safePage,
                    preferredLangCode = langCode,
                    strictVerifiedOnly = strictVerified,
                    searchApiProvider = state.settings.searchApiProvider,
                    searchApiKey = state.settings.searchApiKey
                )
                if (requestId != webSearchSeq.get() || cachedWebSearchKey != searchKey) return@launch
                webPageCache[safePage] = pageResult.results to pageResult.hasNextPage
                _uiState.update {
                    it.copy(
                        isSearchingWeb = false,
                        webSearchResults = pageResult.results,
                        webSearchPage = pageResult.page,
                        webHasNextPage = pageResult.hasNextPage,
                        webMaxVisitedPage = maxOf(it.webMaxVisitedPage, pageResult.page)
                    )
                }
            } catch (_: CancellationException) {
                if (requestId == webSearchSeq.get()) {
                    _uiState.update { it.copy(isSearchingWeb = false) }
                }
            } catch (e: Exception) {
                if (requestId != webSearchSeq.get() || cachedWebSearchKey != searchKey) return@launch
                val s = stringsFor(state.settings.appLanguage)
                _uiState.update {
                    it.copy(
                        isSearchingWeb = false,
                        webError = "${s.noResultsFound}: ${e.localizedMessage ?: ""}".trim()
                    )
                }
            }
        }
    }

    fun goToWebSearchPage(page: Int) {
        val safePage = page.coerceAtLeast(1)
        val cached = webPageCache[safePage]
        if (cached != null) {
            _uiState.update {
                it.copy(
                    webSearchResults = cached.first,
                    webSearchPage = safePage,
                    webHasNextPage = cached.second,
                    webMaxVisitedPage = maxOf(it.webMaxVisitedPage, safePage),
                    webError = null
                )
            }
        } else {
            searchWeb(page = safePage)
        }
    }

    fun toggleWebInQueue(page: WebPageItem) {
        _uiState.update { state ->
            val exists = state.webQueue.any { it.url == page.url }
            val next = if (exists) state.webQueue.filterNot { it.url == page.url } else state.webQueue + page
            state.copy(webQueue = next, webError = null)
        }
    }

    fun addWebLinks() {
        val extracted = WebService.extractUrlsFromText(_uiState.value.webLinksInput)
        if (extracted.isEmpty()) {
            _uiState.update {
                it.copy(webError = "لم يُعثر على روابط مواقع صالحة. الصق رابطاً مثل https://example.com")
            }
            return
        }
        _uiState.update { st ->
            val existing = st.webQueue.map { it.url }.toSet()
            val added = extracted.filter { it.url !in existing }
            st.copy(
                webQueue = st.webQueue + added,
                webLinksInput = "",
                webError = null,
                snackbarMessage = if (added.isEmpty()) "الروابط موجودة بالفعل في القائمة" else "تمت إضافة ${added.size} موقع إلى القائمة"
            )
        }
    }

    fun removeWebFromQueue(url: String) {
        _uiState.update { st ->
            st.copy(
                webQueue = st.webQueue.filterNot { it.url == url },
                webWordCounts = st.webWordCounts - url,
                webSourceNotes = st.webSourceNotes - url
            )
        }
    }

    fun clearWebQueue() {
        _uiState.update {
            it.copy(
                webQueue = emptyList(),
                webWordCounts = emptyMap(),
                webSourceNotes = emptyMap(),
                webError = null
            )
        }
    }

    fun checkSelectedWebWordCounts() {
        val state = _uiState.value
        val queue = state.webQueue
        if (queue.isEmpty() || state.isCheckingWebWords) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingWebWords = true, webError = null) }
            try {
                val semaphore = Semaphore(4)
                coroutineScope {
                    queue.map { page ->
                        async {
                            semaphore.withPermit {
                                val fetched = try {
                                    WebService.fetchWebPageContent(page)
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (_: Exception) {
                                    null
                                }
                                if (fetched != null) {
                                    val note = if (fetched.usedReaderFallback) "Reader" else "HTML"
                                    _uiState.update { st ->
                                        st.copy(
                                            webWordCounts = st.webWordCounts + (page.url to fetched.wordCount),
                                            webSourceNotes = st.webSourceNotes + (page.url to note)
                                        )
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }
            } finally {
                _uiState.update { it.copy(isCheckingWebWords = false) }
            }
        }
    }

    fun summarizeSelectedWebPages() {
        val state = _uiState.value
        val queue = state.webQueue
        if (queue.isEmpty()) return
        val settings = state.settings
        if (!settings.hasValidKeyOrLocal) {
            _uiState.update { it.copy(showSettingsSheet = true) }
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isBusy = true,
                        webError = null,
                        pipelineProgress = PipelineProgress(
                            stage = PipelineStage.EXTRACTING,
                            statusText = "جارٍ قراءة صفحات الويب (0/${queue.size})...",
                            fraction = 0.08f
                        )
                    )
                }

                val semaphore = Semaphore(4)
                val completedCounter = AtomicInteger(0)
                val fetchedResults = coroutineScope {
                    queue.map { page ->
                        async {
                            semaphore.withPermit {
                                val fetched = try {
                                    WebService.fetchWebPageContent(page)
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (_: Exception) {
                                    null
                                }
                                val done = completedCounter.incrementAndGet()
                                _uiState.update { st ->
                                    val updatedWords = if (fetched != null) {
                                        st.webWordCounts + (page.url to fetched.wordCount)
                                    } else st.webWordCounts
                                    val updatedNotes = if (fetched != null) {
                                        val note = if (fetched.usedReaderFallback) "Reader" else "HTML"
                                        st.webSourceNotes + (page.url to note)
                                    } else st.webSourceNotes
                                    st.copy(
                                        webWordCounts = updatedWords,
                                        webSourceNotes = updatedNotes,
                                        pipelineProgress = PipelineProgress(
                                            stage = PipelineStage.EXTRACTING,
                                            statusText = "قراءة صفحات الويب ($done/${queue.size})...",
                                            detailText = page.domain,
                                            currentChunk = done,
                                            totalChunks = queue.size,
                                            fraction = (done.toFloat() / queue.size.coerceAtLeast(1).toFloat()) * 0.45f
                                        )
                                    )
                                }
                                fetched
                            }
                        }
                    }.awaitAll()
                }

                val combinedChunks = mutableListOf<DocumentChunk>()
                var chunkIndex = 1
                var succeeded = 0
                fetchedResults.forEach { fetched ->
                    if (fetched != null && fetched.extractedText.isNotBlank()) {
                        succeeded++
                        val (parts, _) = TextChunker.splitTextIntoChunks(fetched.extractedText, settings.maxChunkWords)
                        parts.forEach { part ->
                            combinedChunks.add(
                                part.copy(
                                    index = chunkIndex++,
                                    title = "[${fetched.item.domain}] ${fetched.item.title.take(36)}"
                                )
                            )
                        }
                    }
                }

                if (combinedChunks.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            pipelineProgress = PipelineProgress(),
                            webError = "تعذر استخراج نص مقروء من المواقع المحددة (قد تتطلب تسجيل دخول أو تحمي محتواها)."
                        )
                    }
                    return@launch
                }

                val docTitle = if (queue.size == 1) {
                    queue.first().title.take(60)
                } else {
                    "${queue.size} Websites (${queue.map { it.domain }.distinct().take(2).joinToString(" + ")})"
                }
                val scopeLabel = if (queue.size == 1) {
                    queue.first().domain
                } else {
                    "$succeeded / ${queue.size} pages"
                }

                val webDoc = ParsedDocument(
                    id = "web_${System.currentTimeMillis()}",
                    title = docTitle,
                    fileName = "web_${queue.size}",
                    format = DocumentFormat.WEB,
                    fileSizeBytes = combinedChunks.sumOf { it.text.length.toLong() },
                    totalPages = queue.size,
                    totalWords = combinedChunks.sumOf { it.wordCount },
                    totalEstimatedTokens = combinedChunks.sumOf { it.estimatedTokens },
                    chunks = combinedChunks
                )

                lastSummarizedDoc = webDoc
                lastSummarizedChunks = combinedChunks
                lastSummarizedScopeLabel = scopeLabel

                executeSummarization(
                    doc = webDoc,
                    chunks = combinedChunks,
                    scopeLabel = scopeLabel,
                    style = state.selectedStyle,
                    length = state.selectedLength,
                    customInstructions = state.customInstructions.trim(),
                    targetSizeUnit = state.targetSizeUnit,
                    targetSizeValue = state.targetSizeValue.trim(),
                    outputMode = state.outputMode,
                    onError = { msg -> _uiState.update { it.copy(webError = msg) } }
                )
            } catch (_: CancellationException) {
                _uiState.update { it.copy(isBusy = false, pipelineProgress = PipelineProgress()) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        webError = e.localizedMessage ?: "حدث خطأ أثناء تلخيص المواقع."
                    )
                }
            }
        }
    }

    // --- Multi-Source Deep Research ---

    fun updateResearchTopic(topic: String) {
        _uiState.update { it.copy(researchTopic = topic, webError = null) }
    }

    fun setResearchDepth(depth: ResearchDepth) {
        _uiState.update { it.copy(researchDepth = depth) }
    }

    fun setResearchStrictVerified(enabled: Boolean) {
        _uiState.update { it.copy(researchStrictVerified = enabled) }
    }

    fun startDeepResearch() {
        val state = _uiState.value
        val s = stringsFor(state.settings.appLanguage)
        val topic = state.researchTopic.trim()
        if (topic.length < 2) {
            _uiState.update { it.copy(webError = s.research.emptyTopicError) }
            return
        }
        val settings = state.settings
        if (!settings.hasValidKeyOrLocal) {
            _uiState.update { it.copy(showSettingsSheet = true) }
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isBusy = true,
                        webError = null,
                        pipelineProgress = PipelineProgress(
                            stage = PipelineStage.EXTRACTING,
                            statusText = s.research.phasePlanningTitle,
                            detailText = topic.take(70),
                            fraction = 0.08f
                        )
                    )
                }

                val result = deepResearchEngine.conductResearch(
                    topic = topic,
                    depth = state.researchDepth,
                    style = state.selectedStyle,
                    length = state.selectedLength,
                    customInstructions = state.customInstructions.trim(),
                    settings = settings,
                    targetSizeUnit = state.targetSizeUnit,
                    targetSizeValue = state.targetSizeValue.trim(),
                    outputMode = if (state.outputMode == OutputMode.SUMMARIZE) OutputMode.BALANCED else state.outputMode,
                    strictVerifiedOnly = state.researchStrictVerified,
                    onProgress = { prog ->
                        _uiState.update { st -> st.copy(pipelineProgress = prog) }
                    }
                )

                val researchEntity = SummaryEntity(
                    documentTitle = result.documentTitle,
                    formatLabel = result.formatLabel,
                    scopeLabel = result.scopeLabel,
                    styleName = result.style.name,
                    lengthName = result.length.name,
                    customInstructions = result.customInstructions,
                    providerLabel = result.providerLabel,
                    modelName = result.modelName,
                    markdownContent = result.markdownContent,
                    sourceWords = result.sourceWords,
                    chunksProcessed = result.chunksProcessed,
                    usedMapReduce = result.usedMapReduce,
                    createdAtMillis = result.createdAtMillis,
                    sourceContext = result.sourceContext
                )
                val savedId = summaryDao.insert(researchEntity)

                chatJob?.cancel()
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        activeResult = result.copy(localId = savedId),
                        chatMessages = emptyList(),
                        chatInput = "",
                        chatError = null,
                        showChatSheet = false,
                        snackbarMessage = stringsFor(it.settings.appLanguage).summarySavedSnack
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(isBusy = false, pipelineProgress = PipelineProgress()) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        webError = e.localizedMessage ?: s.research.noSourcesFoundError
                    )
                }
            }
        }
    }

    // --- Standalone Gemini AI Chatbot with Live Web Search ---

    fun openAiChat() {
        _uiState.update { it.copy(showAiChatSheet = true) }
    }

    fun closeAiChat() {
        _uiState.update { it.copy(showAiChatSheet = false) }
    }

    fun updateAiChatInput(text: String) {
        _uiState.update { it.copy(aiChatInput = text) }
    }

    fun toggleAiChatWebSearch(enabled: Boolean) {
        _uiState.update { it.copy(aiChatWebSearch = enabled) }
    }

    fun toggleAiChatVerifiedOnly(enabled: Boolean) {
        _uiState.update { it.copy(aiChatVerifiedOnly = enabled) }
    }

    fun clearAiChat() {
        aiChatBotJob?.cancel()
        aiChatBotJob = null
        _uiState.update {
            it.copy(
                aiChatMessages = emptyList(),
                aiChatInput = "",
                isAiChatBusy = false,
                aiChatStatusText = "",
                activeAiChatSessionId = null
            )
        }
    }

    fun openSavedAiChat(session: AiChatSessionEntity) {
        aiChatBotJob?.cancel()
        aiChatBotJob = null
        val decoded = AiChatSerializer.decode(session.messagesJson)
        _uiState.update {
            it.copy(
                aiChatMessages = decoded,
                aiChatInput = "",
                isAiChatBusy = false,
                aiChatStatusText = "",
                aiChatWebSearch = session.webSearchEnabled,
                aiChatVerifiedOnly = session.verifiedOnly,
                activeAiChatSessionId = session.id
            )
        }
    }

    fun deleteSavedAiChat(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            aiChatRepo.moveToTrash(id)
        }
        _uiState.update { st ->
            if (st.activeAiChatSessionId == id) {
                st.copy(
                    aiChatMessages = emptyList(),
                    aiChatInput = "",
                    isAiChatBusy = false,
                    aiChatStatusText = "",
                    activeAiChatSessionId = null
                )
            } else {
                st
            }
        }
    }

    fun togglePinAiChat(id: Long, pinned: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            aiChatRepo.setPinned(id, pinned)
        }
    }

    fun renameAiChat(id: Long, newTitle: String) {
        viewModelScope.launch(Dispatchers.IO) {
            aiChatRepo.renameSession(id, newTitle)
        }
    }

    fun clearChatAttachment() {
        _uiState.update { it.copy(pendingChatAttachment = null, isExtractingChatAttachment = false) }
    }

    // ------------------------------------------------------------------
    // Full-text transcript (النص الكامل): open / create / summarize / attach
    // ------------------------------------------------------------------

    private var transcriptLoadJob: Job? = null

    fun openTranscriptForResult(result: ActiveSummaryResult) {
        _uiState.update {
            it.copy(showTranscriptSheet = true, isTranscriptLoading = true, transcriptError = null)
        }
        transcriptLoadJob?.cancel()
        transcriptLoadJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val fromStore = result.localId?.let { id ->
                    runCatching { TranscriptStore.loadForSummary(appContext, id) }.getOrNull()
                }
                fromStore ?: TranscriptStore.legacyFromSourceContext(
                    title = result.documentTitle,
                    sourceLabel = result.scopeLabel,
                    sourceContext = result.sourceContext,
                    createdAtMillis = result.createdAtMillis
                )
            }
            _uiState.update { it.copy(isTranscriptLoading = false, transcript = loaded) }
        }
    }

    fun openTranscriptForSummary(entity: SummaryEntity) {
        _uiState.update {
            it.copy(showTranscriptSheet = true, isTranscriptLoading = true, transcriptError = null)
        }
        transcriptLoadJob?.cancel()
        transcriptLoadJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val fromStore = runCatching {
                    TranscriptStore.loadForSummary(appContext, entity.id)
                }.getOrNull()
                fromStore ?: TranscriptStore.legacyFromSourceContext(
                    title = entity.documentTitle,
                    sourceLabel = entity.scopeLabel,
                    sourceContext = entity.sourceContext,
                    createdAtMillis = entity.createdAtMillis
                )
            }
            _uiState.update { it.copy(isTranscriptLoading = false, transcript = loaded) }
        }
    }

    /** Builds a standalone full-text transcript from currently loaded/active books (no AI call). */
    fun createTranscriptFromLoadedDocuments() {
        val state = _uiState.value
        val docs = state.activeDocuments.ifEmpty { state.loadedDocuments }
        val multi = docs.size > 1
        val transcriptChunks = docs.flatMap { doc ->
            doc.chunks.map { chunk ->
                val baseTitle = chunk.title.ifBlank { "Part ${chunk.index}" }
                TranscriptChunk(
                    title = if (multi) "${doc.title} — $baseTitle" else baseTitle,
                    text = chunk.text
                )
            }
        }.filter { it.text.isNotBlank() }

        _uiState.update {
            it.copy(
                showTranscriptSheet = true,
                isTranscriptLoading = true,
                transcriptError = null,
                transcript = null
            )
        }
        if (transcriptChunks.isEmpty()) {
            _uiState.update { it.copy(isTranscriptLoading = false) }
            return
        }
        transcriptLoadJob?.cancel()
        transcriptLoadJob = viewModelScope.launch {
            val targetDoc = buildSummarizerDocument(docs)
            val loaded = runCatching {
                val id = TranscriptStore.standaloneId()
                TranscriptStore.save(
                    context = appContext,
                    id = id,
                    title = targetDoc.title,
                    sourceLabel = docs.joinToString(" • ") { it.format.labelAr }.ifBlank { targetDoc.format.labelAr },
                    chunks = transcriptChunks,
                    linkedSummaryId = null
                )
                withContext(Dispatchers.IO) { TranscriptStore.load(appContext, id) }
            }.getOrNull()
            _uiState.update { it.copy(isTranscriptLoading = false, transcript = loaded) }
        }
    }

    fun closeTranscript() {
        _uiState.update { it.copy(showTranscriptSheet = false) }
    }

    fun deleteCurrentTranscript() {
        val loaded = _uiState.value.transcript ?: return
        if (!loaded.meta.isLegacyLimited && loaded.meta.id != "legacy") {
            val id = loaded.meta.id
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { TranscriptStore.delete(appContext, id) }
            }
        }
        _uiState.update { it.copy(showTranscriptSheet = false, transcript = null) }
    }

    /** Summarizes the ENTIRE transcript text through the normal Map-Reduce pipeline. */
    fun summarizeTranscriptWithAi() {
        val state = _uiState.value
        val loaded = state.transcript ?: return
        val chunks = loaded.chunks.mapIndexed { idx, chunk ->
            val words = TranscriptStore.countWords(chunk.text)
            DocumentChunk(
                index = idx + 1,
                title = chunk.title.ifBlank { "Part ${idx + 1}" },
                text = chunk.text,
                wordCount = words,
                estimatedTokens = (words * 1.5).toInt().coerceAtLeast(1)
            )
        }.filter { it.text.isNotBlank() }
        if (chunks.isEmpty()) return

        val doc = ParsedDocument(
            id = "transcript_${loaded.meta.id}",
            title = loaded.meta.title,
            fileName = "${loaded.meta.id}.txt",
            format = DocumentFormat.TXT,
            fileSizeBytes = loaded.meta.charCount.toLong(),
            totalPages = chunks.size,
            totalWords = loaded.meta.wordCount,
            totalEstimatedTokens = chunks.sumOf { it.estimatedTokens },
            chunks = chunks
        )
        lastSummarizedDoc = doc
        lastSummarizedChunks = chunks
        lastSummarizedScopeLabel = "النص الكامل"
        _uiState.update {
            it.copy(
                showTranscriptSheet = false,
                activeResult = null,
                activeTab = AppTab.SUMMARIZE
            )
        }
        runSummarizerJob(
            doc = doc,
            chunks = chunks,
            scopeLabel = "النص الكامل",
            style = state.selectedStyle,
            length = state.selectedLength,
            customInstructions = state.customInstructions.trim(),
            targetSizeUnit = state.targetSizeUnit,
            targetSizeValue = state.targetSizeValue.trim(),
            outputMode = state.outputMode
        )
    }

    /** Attaches the transcript (context-capped) to the standalone AI chat and opens it. */
    fun attachTranscriptToAiChat() {
        val state = _uiState.value
        val loaded = state.transcript ?: return
        val capChars = 60_000
        val builder = StringBuilder()
        var truncated = false
        for (chunk in loaded.chunks) {
            if (builder.length >= capChars) {
                truncated = true
                break
            }
            if (chunk.title.isNotBlank()) builder.append(chunk.title).append('\n')
            val remaining = capChars - builder.length
            if (chunk.text.length > remaining) {
                builder.append(chunk.text.substring(0, remaining.coerceAtLeast(0)))
                truncated = true
                break
            }
            builder.append(chunk.text).append("\n\n")
        }
        if (truncated) {
            builder.append("\n\n...(تم اختصار النص المرفق ليناسب سياق المحادثة — استخدم «تلخيص النص الكامل بالـ AI» للكتاب كاملاً بدون اختصار)")
        }
        val extra = stringsFor(state.settings.appLanguage).extra
        _uiState.update {
            it.copy(
                showTranscriptSheet = false,
                pendingChatAttachment = ChatAttachment(
                    name = loaded.meta.title,
                    isImage = false,
                    extractedText = builder.toString()
                ),
                aiChatInput = extra.transcriptAttachPrompt,
                showAiChatSheet = true
            )
        }
    }

    fun attachDocumentToAiChat(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExtractingChatAttachment = true) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val doc = parser.parseUri(uri, maxChunkWords = 1500)
                    val text = doc.chunks.joinToString("\n\n") { it.text }.take(12_000)
                    ChatAttachment(
                        name = doc.title.ifBlank { "Document" },
                        isImage = false,
                        extractedText = text
                    )
                }.getOrNull()
            }
            _uiState.update {
                it.copy(
                    pendingChatAttachment = result,
                    isExtractingChatAttachment = false,
                    snackbarMessage = if (result == null) "Unable to read attachment" else null
                )
            }
        }
    }

    fun attachImageToAiChat(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExtractingChatAttachment = true) }
            val settings = _uiState.value.settings
            val attachment = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = parser.loadImageAsJpeg(uri, maxDimPx = 1600)
                        ?: return@runCatching null
                    val ocr = runCatching {
                        aiClient.extractTextFromImage(settings, bytes)
                    }.getOrDefault("")
                    ChatAttachment(
                        name = "Image",
                        isImage = true,
                        extractedText = ocr,
                        imageBytes = bytes
                    )
                }.getOrNull()
            }
            _uiState.update {
                it.copy(
                    pendingChatAttachment = attachment,
                    isExtractingChatAttachment = false,
                    snackbarMessage = if (attachment == null) "Unable to read image" else null
                )
            }
        }
    }

    fun updateSearchSpeedMode(mode: SearchSpeedMode) {
        updateAndPersistSettings { it.copy(searchSpeedMode = mode) }
    }

    fun updateNotebookPersona(persona: com.example.data.model.NotebookPersona) {
        updateAndPersistSettings { it.copy(notebookPersona = persona) }
    }

    fun updateChatSpeedMode(mode: com.example.data.model.ChatSpeedMode) {
        updateAndPersistSettings { it.copy(chatSpeedMode = mode) }
    }

    fun updateAutoFallbackEnabled(enabled: Boolean) {
        updateAndPersistSettings { it.copy(autoFallbackEnabled = enabled) }
    }

    fun updateSearchApiProvider(provider: com.example.data.model.SearchApiProvider) {
        updateAndPersistSettings { it.copy(searchApiProvider = provider) }
    }

    fun updateSearchApiKey(key: String) {
        updateAndPersistSettings { it.copy(searchApiKey = key) }
    }

    fun updateSummaryOrganization(summaryId: Long, folder: String, tags: String) {
        viewModelScope.launch(Dispatchers.IO) {
            summaryDao.updateOrganization(summaryId, folder.trim(), tags.trim())
        }
    }

    fun updateSummaryMetadata(
        summaryId: Long,
        title: String,
        nickname: String,
        imageUri: String,
        customLink: String
    ) {
        val cleanTitle = title.trim().take(200)
        if (cleanTitle.isEmpty()) return
        val cleanNickname = nickname.trim().take(80)
        val cleanLink = customLink.trim().take(600).let { raw ->
            if (raw.startsWith("https://", true) || raw.startsWith("http://", true)) raw else ""
        }
        val coversDirPath = java.io.File(appContext.filesDir, "library_covers").absolutePath
        val cleanImage = imageUri.trim().take(600).let { raw ->
            when {
                raw.startsWith("https://", true) || raw.startsWith("http://", true) -> raw
                raw.startsWith(coversDirPath) -> raw
                raw.startsWith("file://$coversDirPath") -> raw
                else -> ""
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            summaryDao.updateMetadata(summaryId, cleanTitle, cleanNickname, cleanImage, cleanLink)
            _uiState.update { st ->
                val active = st.activeResult
                if (active != null && active.localId == summaryId) {
                    st.copy(activeResult = active.copy(documentTitle = cleanTitle))
                } else st
            }
        }
    }

    fun saveLibraryCoverImage(
        summaryId: Long,
        sourceUri: android.net.Uri,
        onSaved: (String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val savedPath = runCatching {
                val coversDir = java.io.File(appContext.filesDir, "library_covers")
                if (!coversDir.exists()) coversDir.mkdirs()
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(sourceUri)?.use { stream ->
                    android.graphics.BitmapFactory.decodeStream(stream, null, bounds)
                }
                val maxDim = 1024
                var sample = 1
                while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
                    sample *= 2
                }
                val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = appContext.contentResolver.openInputStream(sourceUri)?.use { stream ->
                    android.graphics.BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@runCatching null
                val outFile = java.io.File(coversDir, "cover_${summaryId}_${System.currentTimeMillis()}.jpg")
                // Remove older covers for the same summary id to keep storage tiny
                coversDir.listFiles()?.forEach { existing ->
                    if (existing.name.startsWith("cover_${summaryId}_") && existing.absolutePath != outFile.absolutePath) {
                        runCatching { existing.delete() }
                    }
                }
                java.io.FileOutputStream(outFile).use { fos ->
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 84, fos)
                }
                bmp.recycle()
                outFile.absolutePath
            }.getOrNull()
            if (!savedPath.isNullOrBlank()) {
                withContext(Dispatchers.Main) {
                    onSaved(savedPath)
                }
            }
        }
    }

    fun observeHighlights(summaryKey: String): kotlinx.coroutines.flow.Flow<List<HighlightNoteEntity>> =
        highlightDao.observeForSummary(summaryKey)

    fun addHighlight(summaryKey: String, excerpt: String, note: String) {
        viewModelScope.launch(Dispatchers.IO) {
            highlightDao.insert(
                HighlightNoteEntity(
                    summaryKey = summaryKey,
                    excerpt = excerpt.trim(),
                    note = note.trim()
                )
            )
        }
    }

    fun deleteHighlight(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            highlightDao.deleteById(id)
        }
    }

    fun exportBackupToUri(uri: Uri) {
        val s = stringsFor(_uiState.value.settings.appLanguage)
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                val sums = summaryDao.getAllOnce()
                val chats = aiChatRepo.getAllOnce()
                val hls = highlightDao.getAllOnce()
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    LocalBackupManager.exportToStream(out, sums, chats, hls)
                } ?: error("Cannot open stream")
            }.isSuccess
            _uiState.update {
                it.copy(snackbarMessage = if (ok) s.backupExportOk else s.backupFailed)
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        val s = stringsFor(_uiState.value.settings.appLanguage)
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    LocalBackupManager.importFromStream(input, database)
                } ?: error("Cannot open stream")
            }
            _uiState.update {
                val report = result.getOrNull()
                val errMsg = result.exceptionOrNull()?.message
                it.copy(
                    snackbarMessage = if (report != null) {
                        s.backupImportOk(report.summariesImported, report.chatsImported, report.highlightsImported)
                    } else if (!errMsg.isNullOrBlank()) {
                        "${s.backupFailed}: $errMsg"
                    } else {
                        s.backupFailed
                    }
                )
            }
        }
    }

    fun clearStudyToolsCache() {
        _uiState.update {
            it.copy(
                studyFlashcards = emptyList(),
                studyQuiz = emptyList(),
                studyMindMap = null,
                studyGlossary = emptyList(),
                studyComparisonMarkdown = "",
                studyAudioOverviewMarkdown = "",
                studyBriefingDocMarkdown = "",
                studyGuideMarkdown = "",
                studyFaqMarkdown = "",
                studyTimelineMarkdown = "",
                studyToolError = null,
                isStudyToolLoading = false
            )
        }
    }

    private fun runStudioMarkdownGenerator(
        block: suspend (com.example.data.model.ApiSettings) -> String,
        onSuccess: (MainUiState, String) -> MainUiState
    ) {
        val settings = _uiState.value.settings
        viewModelScope.launch {
            _uiState.update { it.copy(isStudyToolLoading = true, studyToolError = null) }
            try {
                val md = withContext(Dispatchers.IO) { block(settings) }
                if (md.isNotBlank()) {
                    studyStatsStore.recordStudyActivity()
                    _statsBump.value++
                }
                _uiState.update { st ->
                    onSuccess(st, md).copy(
                        isStudyToolLoading = false,
                        studyToolError = if (md.isBlank()) "Could not generate content. Please retry." else null
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isStudyToolLoading = false, studyToolError = e.localizedMessage ?: "Error")
                }
            }
        }
    }

    fun updatePodcastConfig(config: com.example.data.model.PodcastConfig) {
        val isAr = _uiState.value.settings.appLanguage.usesArabicUi
        _uiState.update { it.copy(podcastConfig = config) }
        val (hostA, hostB) = config.hostNames(isAr)
        val (pitchA, pitchB) = config.hostPitches()
        ttsManager.updatePodcastVoices(
            hostAVoice = config.hostAVoice,
            hostBVoice = config.hostBVoice,
            hostAPitch = pitchA,
            hostBPitch = pitchB,
            hostAName = hostA,
            hostBName = hostB
        )
    }

    fun previewPodcastVoice(voice: com.example.data.model.GeminiVoice, isHostB: Boolean) {
        val settings = _uiState.value.settings
        val isAr = settings.appLanguage.usesArabicUi
        val config = _uiState.value.podcastConfig
        val (pitchA, pitchB) = config.hostPitches()
        val pitch = if (isHostB) pitchB else pitchA
        val sample = if (isAr) {
            "أهلاً بك! هذا نموذج سريع لصوت ${voice.voiceName} في البودكاست الصوتي."
        } else {
            "Hi! This is a quick voice preview of ${voice.voiceName} for your podcast."
        }
        ttsManager.previewVoice(
            voice = voice,
            pitch = pitch,
            sampleText = sample,
            settings = settings
        )
    }

    fun generateAudioOverview(title: String, markdown: String) {
        val cfg = _uiState.value.podcastConfig
        runStudioMarkdownGenerator(
            block = { s -> studyToolsService.generateAudioOverviewPodcast(title, markdown, s, cfg) },
            onSuccess = { st, md -> st.copy(studyAudioOverviewMarkdown = md) }
        )
    }

    fun playPodcastAudio(title: String, scriptMarkdown: String) {
        if (scriptMarkdown.isBlank()) return
        val settings = _uiState.value.settings
        val cfg = _uiState.value.podcastConfig
        val isAr = settings.appLanguage.usesArabicUi
        val (hostA, hostB) = cfg.hostNames(isAr)
        val (pitchA, pitchB) = cfg.hostPitches()
        val turns = com.example.data.ai.StudyToolsService.parsePodcastTurns(
            scriptMarkdown = scriptMarkdown,
            hostAName = hostA,
            hostBName = hostB,
            hostAVoice = cfg.hostAVoice,
            hostBVoice = cfg.hostBVoice,
            hostAPitch = pitchA,
            hostBPitch = pitchB
        )
        ttsManager.startPodcast(
            title = if (isAr) "بودكاست: $title" else "Podcast: $title",
            turns = turns,
            rawTranscript = scriptMarkdown,
            settings = settings
        )
    }

    fun generateAndPlayAudioPodcast(
        title: String,
        markdown: String,
        forceRegenerate: Boolean = false,
        onPlaybackStarted: () -> Unit = {}
    ) {
        val existing = _uiState.value.studyAudioOverviewMarkdown
        if (!forceRegenerate && existing.isNotBlank()) {
            playPodcastAudio(title, existing)
            onPlaybackStarted()
            return
        }
        val settings = _uiState.value.settings
        val cfg = _uiState.value.podcastConfig
        viewModelScope.launch {
            _uiState.update { it.copy(isStudyToolLoading = true, studyToolError = null) }
            try {
                val script = withContext(Dispatchers.IO) {
                    studyToolsService.generateAudioOverviewPodcast(title, markdown, settings, cfg)
                }
                if (script.isNotBlank()) {
                    studyStatsStore.recordStudyActivity()
                    _statsBump.value++
                }
                _uiState.update {
                    it.copy(
                        studyAudioOverviewMarkdown = script,
                        isStudyToolLoading = false,
                        studyToolError = if (script.isBlank()) "Could not generate podcast. Please retry." else null
                    )
                }
                if (script.isNotBlank()) {
                    playPodcastAudio(title, script)
                    onPlaybackStarted()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isStudyToolLoading = false, studyToolError = e.localizedMessage ?: "Error")
                }
            }
        }
    }

    fun generateBriefingDoc(title: String, markdown: String) {
        runStudioMarkdownGenerator(
            block = { s -> studyToolsService.generateBriefingDoc(title, markdown, s) },
            onSuccess = { st, md -> st.copy(studyBriefingDocMarkdown = md) }
        )
    }

    fun generateStudyGuide(title: String, markdown: String) {
        runStudioMarkdownGenerator(
            block = { s -> studyToolsService.generateStudyGuide(title, markdown, s) },
            onSuccess = { st, md -> st.copy(studyGuideMarkdown = md) }
        )
    }

    fun generateFaq(title: String, markdown: String) {
        runStudioMarkdownGenerator(
            block = { s -> studyToolsService.generateFaq(title, markdown, s) },
            onSuccess = { st, md -> st.copy(studyFaqMarkdown = md) }
        )
    }

    fun generateTimeline(title: String, markdown: String) {
        runStudioMarkdownGenerator(
            block = { s -> studyToolsService.generateTimeline(title, markdown, s) },
            onSuccess = { st, md -> st.copy(studyTimelineMarkdown = md) }
        )
    }

    fun generateFlashcards(title: String, markdown: String) {
        val settings = _uiState.value.settings
        viewModelScope.launch {
            _uiState.update { it.copy(isStudyToolLoading = true, studyToolError = null) }
            try {
                val cards = withContext(Dispatchers.IO) {
                    studyToolsService.generateFlashcards(title, markdown, settings)
                }
                if (cards.isNotEmpty()) {
                    studyStatsStore.saveCardsForWidget(cards)
                    studyStatsStore.recordStudyActivity()
                    _statsBump.value++
                    runCatching { com.example.widget.DailyFlashcardWidgetProvider.refreshAll(appContext) }
                }
                _uiState.update {
                    it.copy(
                        studyFlashcards = cards,
                        isStudyToolLoading = false,
                        studyToolError = if (cards.isEmpty()) "Could not generate flashcards. Please retry." else null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isStudyToolLoading = false, studyToolError = e.localizedMessage ?: "Error")
                }
            }
        }
    }

    fun generateQuiz(title: String, markdown: String) {
        val settings = _uiState.value.settings
        viewModelScope.launch {
            _uiState.update { it.copy(isStudyToolLoading = true, studyToolError = null) }
            try {
                val qs = withContext(Dispatchers.IO) {
                    studyToolsService.generateQuiz(title, markdown, settings)
                }
                _uiState.update {
                    it.copy(
                        studyQuiz = qs,
                        isStudyToolLoading = false,
                        studyToolError = if (qs.isEmpty()) "Could not generate quiz. Please retry." else null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isStudyToolLoading = false, studyToolError = e.localizedMessage ?: "Error")
                }
            }
        }
    }

    fun generateMindMap(title: String, markdown: String) {
        val settings = _uiState.value.settings
        viewModelScope.launch {
            _uiState.update { it.copy(isStudyToolLoading = true, studyToolError = null) }
            try {
                val root = withContext(Dispatchers.IO) {
                    studyToolsService.generateMindMap(title, markdown, settings)
                }
                _uiState.update { it.copy(studyMindMap = root, isStudyToolLoading = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isStudyToolLoading = false, studyToolError = e.localizedMessage ?: "Error")
                }
            }
        }
    }

    fun compareActiveWith(firstTitle: String, firstMarkdown: String, other: SummaryEntity) {
        val settings = _uiState.value.settings
        viewModelScope.launch {
            _uiState.update { it.copy(isStudyToolLoading = true, studyToolError = null) }
            try {
                val md = withContext(Dispatchers.IO) {
                    studyToolsService.compareSummaries(
                        firstTitle = firstTitle,
                        firstMarkdown = firstMarkdown,
                        secondTitle = other.documentTitle,
                        secondMarkdown = other.markdownContent,
                        settings = settings
                    )
                }
                _uiState.update { it.copy(studyComparisonMarkdown = md, isStudyToolLoading = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isStudyToolLoading = false, studyToolError = e.localizedMessage ?: "Error")
                }
            }
        }
    }

    fun regenerateLastAiChatMessage() {
        val msgs = _uiState.value.aiChatMessages
        val lastUserIdx = msgs.indexOfLast { it.isUser }
        if (lastUserIdx < 0 || _uiState.value.isAiChatBusy) return
        val prompt = msgs[lastUserIdx].text
        val trimmedHistory = msgs.take(lastUserIdx)
        _uiState.update { it.copy(aiChatMessages = trimmedHistory) }
        sendAiChatMessage(overridePrompt = prompt, bypassCache = true)
    }

    fun exportAiChatMarkdown(): String {
        val msgs = _uiState.value.aiChatMessages
        return buildString {
            appendLine("# AI Chat Conversation")
            appendLine()
            msgs.forEach { m ->
                appendLine(if (m.isUser) "## User" else "## Assistant")
                appendLine(m.text)
                if (m.sources.isNotEmpty()) {
                    appendLine()
                    appendLine("**Sources:**")
                    m.sources.forEach { s ->
                        appendLine("- [${s.index}] [${s.title}](${s.url}) (${s.domain})")
                    }
                }
                appendLine()
            }
        }
    }

    fun clearAllSavedAiChats() {
        aiChatBotJob?.cancel()
        aiChatBotJob = null
        viewModelScope.launch(Dispatchers.IO) {
            aiChatRepo.clearAll()
        }
        _uiState.update {
            it.copy(
                aiChatMessages = emptyList(),
                aiChatInput = "",
                isAiChatBusy = false,
                aiChatStatusText = "",
                activeAiChatSessionId = null
            )
        }
    }

    private fun persistCurrentAiChatAsync(
        sessionId: Long?,
        messages: List<AiChatMessage>,
        webSearchEnabled: Boolean,
        verifiedOnly: Boolean
    ) {
        if (messages.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            aiChatPersistMutex.withLock {
                val effectiveId = sessionId ?: _uiState.value.activeAiChatSessionId
                val savedId = runCatching {
                    aiChatRepo.saveSession(
                        existingId = effectiveId,
                        messages = messages,
                        webSearchEnabled = webSearchEnabled,
                        verifiedOnly = verifiedOnly
                    )
                }.getOrNull()
                if (savedId != null && savedId > 0L && _uiState.value.activeAiChatSessionId == null && _uiState.value.aiChatMessages.isNotEmpty()) {
                    _uiState.update { st ->
                        if (st.activeAiChatSessionId == null) st.copy(activeAiChatSessionId = savedId) else st
                    }
                }
            }
        }
    }

    fun deepResearchFromChat(topic: String) {
        val clean = topic.trim()
        if (clean.isEmpty()) return
        _uiState.update {
            it.copy(
                showAiChatSheet = false,
                activeTab = AppTab.WEB,
                researchTopic = clean
            )
        }
        startDeepResearch()
    }

    fun sendAiChatMessage(overridePrompt: String? = null, bypassCache: Boolean = false) {
        val state = _uiState.value
        val userText = (overridePrompt ?: state.aiChatInput).trim()
        if (userText.isEmpty() || state.isAiChatBusy) return
        val settings = state.settings
        if (!settings.hasValidKeyOrLocal) {
            _uiState.update { it.copy(showSettingsSheet = true) }
            return
        }

        val now = System.currentTimeMillis()
        val attachment = state.pendingChatAttachment
        val attachmentContext = if (attachment != null) {
            "File: ${attachment.name}\n${attachment.extractedText}"
        } else ""
        val displayUserText = if (attachment != null) "📎 ${attachment.name}\n$userText" else userText
        val userMsg = AiChatMessage(
            id = "bot_u_$now",
            isUser = true,
            text = displayUserText,
            timestampMillis = now
        )
        val assistantId = "bot_a_${now + 1}"
        val historySnapshot = state.aiChatMessages
        val webEnabled = state.aiChatWebSearch
        val verifiedOnly = state.aiChatVerifiedOnly

        val afterUserState = _uiState.updateAndGet {
            it.copy(
                aiChatMessages = it.aiChatMessages + userMsg,
                aiChatInput = if (overridePrompt == null) "" else it.aiChatInput,
                pendingChatAttachment = null,
                isAiChatBusy = true,
                aiChatStatusText = ""
            )
        }
        val activeSessionIdAtStart = afterUserState.activeAiChatSessionId
        persistCurrentAiChatAsync(
            sessionId = activeSessionIdAtStart,
            messages = afterUserState.aiChatMessages,
            webSearchEnabled = webEnabled,
            verifiedOnly = verifiedOnly
        )

        aiChatBotJob?.cancel()
        aiChatBotJob = viewModelScope.launch {
            var lastEmitMs = 0L
            var earlySources: List<com.example.data.model.AiChatSourceRef> = emptyList()
            var responseModeTag = ""
            var responseElapsedMs = 0L
            try {
                val (reply, sources) = aiChatBotService.sendMessage(
                    userMessage = userText,
                    history = historySnapshot,
                    webSearchEnabled = webEnabled,
                    verifiedOnly = verifiedOnly,
                    settings = settings,
                    attachmentContext = attachmentContext,
                    chatSpeedMode = settings.chatSpeedMode,
                    persona = settings.notebookPersona,
                    bypassCache = bypassCache,
                    onStatus = { status ->
                        _uiState.update { st -> st.copy(aiChatStatusText = status) }
                    },
                    onSourcesReady = { readySources ->
                        earlySources = readySources
                        _uiState.update { st ->
                            val existingIdx = st.aiChatMessages.indexOfFirst { it.id == assistantId }
                            val msg = AiChatMessage(
                                id = assistantId,
                                isUser = false,
                                text = if (existingIdx >= 0) st.aiChatMessages[existingIdx].text else "",
                                timestampMillis = System.currentTimeMillis(),
                                usedWebSearch = readySources.isNotEmpty(),
                                sources = readySources,
                                modeTag = responseModeTag,
                                responseTimeMs = responseElapsedMs
                            )
                            val updatedList = if (existingIdx >= 0) {
                                st.aiChatMessages.toMutableList().apply { set(existingIdx, msg) }
                            } else {
                                st.aiChatMessages + msg
                            }
                            st.copy(aiChatMessages = updatedList)
                        }
                    },
                    onStreamDelta = { partial ->
                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastEmitMs < 40L && lastEmitMs != 0L) return@sendMessage
                        lastEmitMs = nowMs
                        _uiState.update { st ->
                            val existingIdx = st.aiChatMessages.indexOfFirst { it.id == assistantId }
                            val updatedMsg = AiChatMessage(
                                id = assistantId,
                                isUser = false,
                                text = partial,
                                timestampMillis = nowMs,
                                usedWebSearch = webEnabled && earlySources.isNotEmpty(),
                                sources = earlySources,
                                modeTag = responseModeTag,
                                responseTimeMs = responseElapsedMs
                            )
                            val updatedList = if (existingIdx >= 0) {
                                st.aiChatMessages.toMutableList().apply { set(existingIdx, updatedMsg) }
                            } else {
                                st.aiChatMessages + updatedMsg
                            }
                            st.copy(aiChatMessages = updatedList)
                        }
                    },
                    onMetaReady = { tag, elapsed ->
                        responseModeTag = tag
                        responseElapsedMs = elapsed
                    }
                )

                val finalState = _uiState.updateAndGet { st ->
                    val existingIdx = st.aiChatMessages.indexOfFirst { it.id == assistantId }
                    val finalMsg = AiChatMessage(
                        id = assistantId,
                        isUser = false,
                        text = reply,
                        timestampMillis = System.currentTimeMillis(),
                        usedWebSearch = sources.isNotEmpty(),
                        sources = sources,
                        responseTimeMs = responseElapsedMs,
                        modeTag = responseModeTag
                    )
                    val updatedList = if (existingIdx >= 0) {
                        st.aiChatMessages.toMutableList().apply { set(existingIdx, finalMsg) }
                    } else {
                        st.aiChatMessages + finalMsg
                    }
                    st.copy(
                        aiChatMessages = updatedList,
                        isAiChatBusy = false,
                        aiChatStatusText = ""
                    )
                }
                persistCurrentAiChatAsync(
                    sessionId = finalState.activeAiChatSessionId ?: activeSessionIdAtStart,
                    messages = finalState.aiChatMessages,
                    webSearchEnabled = webEnabled,
                    verifiedOnly = verifiedOnly
                )
            } catch (ce: CancellationException) {
                _uiState.update { it.copy(isAiChatBusy = false, aiChatStatusText = "") }
                throw ce
            } catch (e: Exception) {
                val errText = e.message ?: "Unable to send message right now."
                val errorState = _uiState.updateAndGet { st ->
                    val filtered = st.aiChatMessages.filterNot { it.id == assistantId }
                    st.copy(
                        aiChatMessages = filtered + AiChatMessage(
                            id = assistantId,
                            isUser = false,
                            text = errText,
                            timestampMillis = System.currentTimeMillis(),
                            isError = true
                        ),
                        isAiChatBusy = false,
                        aiChatStatusText = ""
                    )
                }
                persistCurrentAiChatAsync(
                    sessionId = errorState.activeAiChatSessionId ?: activeSessionIdAtStart,
                    messages = errorState.aiChatMessages,
                    webSearchEnabled = webEnabled,
                    verifiedOnly = verifiedOnly
                )
            }
        }
    }

    // --- Gemini AI Read Aloud (TTS) Controls ---

    fun startReadAloud(title: String, markdownContent: String) {
        if (markdownContent.isBlank()) return
        ttsManager.startReading(
            title = title,
            markdownContent = markdownContent,
            settings = _uiState.value.settings
        )
    }

    fun toggleReadAloudPlayPause() {
        ttsManager.togglePlayPause()
    }

    fun stopReadAloud() {
        ttsManager.stop()
    }

    fun nextReadAloudChunk() {
        ttsManager.skipNext()
    }

    fun prevReadAloudChunk() {
        ttsManager.skipPrevious()
    }

    fun seekReadAloudChunk(index: Int) {
        ttsManager.seekToChunk(index)
    }

    fun retryReadAloud() {
        ttsManager.retryCurrentChunk()
    }

    fun updateTtsSpeed(speed: Float) {
        val safe = speed.coerceIn(0.25f, 5.0f)
        updateAndPersistSettings { s ->
            s.copy(ttsSettings = s.ttsSettings.copy(speed = safe))
        }
        ttsManager.updateSpeed(safe)
    }

    fun updateTtsVoice(voice: GeminiVoice) {
        updateAndPersistSettings { s ->
            s.copy(ttsSettings = s.ttsSettings.copy(voice = voice))
        }
        ttsManager.updateVoice(voice)
    }

    fun updateTtsEngine(engine: TtsEngine) {
        updateAndPersistSettings { s ->
            s.copy(ttsSettings = s.ttsSettings.copy(engine = engine))
        }
        ttsManager.updateEngine(engine)
    }

    override fun onCleared() {
        ttsManager.release()
        super.onCleared()
    }
}
