package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.MapReduceSummarizer
import com.example.data.ai.MultiProviderAiClient
import com.example.data.local.ApiSettingsStore
import com.example.data.local.MulakhisDatabase
import com.example.data.local.SummaryEntity
import com.example.data.model.ActiveSummaryResult
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.AppTab
import com.example.data.model.ConnectionTestState
import com.example.data.model.DocumentChunk
import com.example.data.model.DocumentFormat
import com.example.data.model.ParsedDocument
import com.example.data.model.PipelineProgress
import com.example.data.model.PipelineStage
import com.example.data.model.ProviderConfig
import com.example.data.model.ScopeMode
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import com.example.data.parser.DocumentParser
import com.example.data.parser.TextChunker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val activeTab: AppTab = AppTab.SUMMARIZE,
    val settings: ApiSettings = ApiSettings(),
    val connectionTestState: ConnectionTestState = ConnectionTestState.Idle,
    val showSettingsSheet: Boolean = false,
    val document: ParsedDocument? = null,
    val scopeMode: ScopeMode = ScopeMode.FULL,
    val selectedChunkIndices: Set<Int> = emptySet(),
    val rangeStart: String = "1",
    val rangeEnd: String = "1",
    val selectedStyle: SummaryStyle = SummaryStyle.BULLET_POINTS,
    val selectedLength: SummaryLength = SummaryLength.MEDIUM,
    val targetSizeUnit: TargetSizeUnit = TargetSizeUnit.AUTO,
    val targetSizeValue: String = "",
    val customInstructions: String = "",
    val pipelineProgress: PipelineProgress = PipelineProgress(),
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val activeResult: ActiveSummaryResult? = null,
    val snackbarMessage: String? = null
)

class MulakhisViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = ApiSettingsStore(application)
    private val parser = DocumentParser(application)
    private val aiClient = MultiProviderAiClient()
    private val summarizer = MapReduceSummarizer(aiClient)
    private val summaryDao = MulakhisDatabase.getInstance(application).summaryDao()

    private val _uiState = MutableStateFlow(
        MainUiState(settings = settingsStore.load())
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val savedSummaries: StateFlow<List<SummaryEntity>> = summaryDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var activeJob: Job? = null
    private var lastSummarizedChunks: List<DocumentChunk> = emptyList()
    private var lastSummarizedScopeLabel: String = ""

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab, activeResult = null) }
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
        _uiState.update { state ->
            val updated = transform(state.settings)
            settingsStore.save(updated)
            state.copy(settings = updated)
        }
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
        updateAndPersistSettings { it.copy(summaryFontSizeSp = sp.coerceIn(13f, 22f)) }
    }

    fun clearAllApiKeys() {
        settingsStore.clearAllKeys()
        _uiState.update { state ->
            val clearedConfigs = state.settings.configs.mapValues { (_, cfg) -> cfg.copy(apiKey = "") }
            state.copy(
                settings = state.settings.copy(configs = clearedConfigs),
                connectionTestState = ConnectionTestState.Idle,
                snackbarMessage = "تم مسح جميع المفاتيح المحفوظة محلياً."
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

    // --- Document Import & OCR ---

    fun handlePickedUri(uri: Uri) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isBusy = true,
                        errorMessage = null,
                        pipelineProgress = PipelineProgress(
                            stage = PipelineStage.EXTRACTING,
                            statusText = "جارٍ استخراج النص من الملف...",
                            fraction = 0.25f
                        )
                    )
                }

                val parsed = parser.parseUri(
                    uri = uri,
                    maxChunkWords = _uiState.value.settings.maxChunkWords,
                    onProgress = { msg ->
                        _uiState.update { state ->
                            val isChunking = msg.contains("تقسيم") || msg.contains("فصول")
                            state.copy(
                                pipelineProgress = PipelineProgress(
                                    stage = if (isChunking) PipelineStage.CHUNKING else PipelineStage.EXTRACTING,
                                    statusText = msg,
                                    fraction = if (isChunking) 0.78f else 0.42f
                                )
                            )
                        }
                    }
                )

                val defaultEnd = if (parsed.format == DocumentFormat.PDF && parsed.totalPages > 0) {
                    parsed.totalPages.toString()
                } else {
                    parsed.chunks.size.coerceAtLeast(1).toString()
                }

                _uiState.update {
                    it.copy(
                        document = parsed,
                        scopeMode = ScopeMode.FULL,
                        selectedChunkIndices = parsed.chunks.map { c -> c.index }.toSet(),
                        rangeStart = "1",
                        rangeEnd = defaultEnd,
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        snackbarMessage = if (parsed.chunks.isNotEmpty()) {
                            "تم التحليل: ${parsed.chunks.size} جزء • ${parsed.totalWords} كلمة"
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
                        errorMessage = "فشل استخراج الملف: ${e.localizedMessage ?: "خطأ غير متوقع"}"
                    )
                }
            }
        }
    }

    fun handleDirectText(title: String, body: String) {
        if (body.isBlank()) return
        val parsed = parser.parseDirectText(title, body, _uiState.value.settings.maxChunkWords)
        _uiState.update {
            it.copy(
                document = parsed,
                scopeMode = ScopeMode.FULL,
                selectedChunkIndices = parsed.chunks.map { c -> c.index }.toSet(),
                rangeStart = "1",
                rangeEnd = parsed.chunks.size.coerceAtLeast(1).toString(),
                errorMessage = null,
                snackbarMessage = "تم تقسيم النص إلى ${parsed.chunks.size} جزء (${parsed.totalWords} كلمة)"
            )
        }
    }

    fun loadSampleBook(sampleId: String) {
        val sample = com.example.data.parser.SampleDocuments.books.firstOrNull { it.id == sampleId } ?: return
        handleDirectText(sample.title, sample.rawText)
    }

    fun clearDocument() {
        _uiState.update {
            it.copy(
                document = null,
                selectedChunkIndices = emptySet(),
                errorMessage = null,
                pipelineProgress = PipelineProgress()
            )
        }
    }

    fun runVisionOcr() {
        val doc = _uiState.value.document ?: return
        val uriStr = doc.sourceUriString ?: return
        val settings = _uiState.value.settings

        if (!settings.hasValidKeyOrLocal || !settings.activeProvider.supportsVision) {
            _uiState.update {
                it.copy(
                    errorMessage = "قراءة الصور والملفات المصورة (OCR) باللغة العربية تتطلب تفعيل «Gemini المدمج (بدون مفتاح)» أو موديل رؤية من الإعدادات."
                )
            }
            return
        }

        val uri = Uri.parse(uriStr)
        val targets = doc.scannedPageIndices
        if (targets.isEmpty()) return

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                val updatedPages = if (doc.format == DocumentFormat.IMAGE) {
                    mutableListOf("")
                } else {
                    doc.pageTexts.toMutableList()
                }
                var failed = 0
                var attempted = 0

                targets.forEachIndexed { idx, pageIdx ->
                    attempted++
                    _uiState.update {
                        it.copy(
                            pipelineProgress = PipelineProgress(
                                stage = PipelineStage.OCR_PROCESSING,
                                statusText = "قراءة OCR للصفحة ${idx + 1} من ${targets.size}",
                                detailText = "باستخدام ${settings.effectiveModel}",
                                currentChunk = idx + 1,
                                totalChunks = targets.size,
                                fraction = (idx.toFloat() / targets.size.toFloat()).coerceIn(0.08f, 0.95f)
                            )
                        )
                    }

                    val jpeg = if (doc.format == DocumentFormat.IMAGE) {
                        parser.loadImageAsJpeg(uri)
                    } else {
                        parser.renderPdfPageToJpeg(uri, pageIdx)
                    }

                    if (jpeg == null) {
                        failed++
                    } else {
                        val extracted = runCatching {
                            aiClient.extractTextFromImage(settings, jpeg)
                        }.getOrNull()

                        if (extracted.isNullOrBlank()) {
                            failed++
                        } else {
                            if (doc.format == DocumentFormat.IMAGE) {
                                updatedPages[0] = extracted
                            } else if (pageIdx in updatedPages.indices) {
                                updatedPages[pageIdx] = extracted
                            }
                        }
                    }
                }

                val newWarnings = doc.warnings.toMutableList()
                val remainingScanned = doc.scannedPageIndices.filter { pIdx ->
                    val txt = updatedPages.getOrNull(pIdx).orEmpty()
                    txt.count { !it.isWhitespace() } < 25
                }

                val newChunks = if (doc.format == DocumentFormat.IMAGE) {
                    val (c, _) = TextChunker.splitTextIntoChunks(updatedPages.firstOrNull().orEmpty(), settings.maxChunkWords)
                    c
                } else {
                    TextChunker.splitPagesIntoChunks(updatedPages, emptyList(), settings.maxChunkWords)
                }

                val updatedDoc = doc.copy(
                    pageTexts = if (doc.format == DocumentFormat.IMAGE) emptyList() else updatedPages,
                    chunks = newChunks,
                    totalWords = newChunks.sumOf { it.wordCount },
                    totalEstimatedTokens = newChunks.sumOf { it.estimatedTokens },
                    scannedPageIndices = remainingScanned,
                    ocrAttempted = true,
                    ocrFailedCount = failed,
                    ocrTotalAttempted = attempted,
                    warnings = newWarnings
                )

                val failPct = updatedDoc.ocrFailurePercent
                _uiState.update {
                    it.copy(
                        document = updatedDoc,
                        selectedChunkIndices = newChunks.map { c -> c.index }.toSet(),
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        snackbarMessage = "اكتمل OCR: نجح ${attempted - failed}/$attempted (نسبة الفشل: $failPct%)"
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
        val doc = state.document ?: return emptyList<DocumentChunk>() to ""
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

    // --- Summarization Execution ---

    fun startSummarization() {
        val state = _uiState.value
        val doc = state.document ?: return
        val (chunks, scopeLabel) = computeEffectiveChunks(state)
        if (chunks.isEmpty()) {
            val rangeHint = if (state.scopeMode == ScopeMode.RANGE && doc.format == DocumentFormat.PDF) {
                "النطاق المحدد (${scopeLabel}) لا يحتوي على نص قابل للنسخ — قد تكون هذه الصفحات مصورة (جرّب زر OCR)."
            } else {
                "لا يوجد نص محدد في النطاق المختار للتلخيص."
            }
            _uiState.update { it.copy(errorMessage = rangeHint) }
            return
        }
        lastSummarizedChunks = chunks
        lastSummarizedScopeLabel = scopeLabel
        runSummarizerJob(
            doc = doc,
            chunks = chunks,
            scopeLabel = scopeLabel,
            style = state.selectedStyle,
            length = state.selectedLength,
            customInstructions = state.customInstructions.trim(),
            targetSizeUnit = state.targetSizeUnit,
            targetSizeValue = state.targetSizeValue.trim()
        )
    }

    fun resummarizeSameScope(
        style: SummaryStyle,
        length: SummaryLength,
        extraInstructions: String,
        targetSizeUnit: TargetSizeUnit = TargetSizeUnit.AUTO,
        targetSizeValue: String = ""
    ) {
        val doc = _uiState.value.document ?: return
        if (lastSummarizedChunks.isEmpty()) return
        val cleanTarget = targetSizeValue.filter(Char::isDigit).take(6)
        _uiState.update {
            it.copy(
                activeResult = null,
                activeTab = AppTab.SUMMARIZE,
                selectedStyle = style,
                selectedLength = length,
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
            targetSizeValue = cleanTarget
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
        targetSizeValue: String
    ) {
        val settings = _uiState.value.settings
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        isBusy = true,
                        errorMessage = null,
                        pipelineProgress = PipelineProgress(
                            stage = PipelineStage.SUMMARIZING_CHUNKS,
                            statusText = "جارٍ تجهيز ${chunks.size} جزء للتلخيص...",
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
                    onProgress = { prog ->
                        _uiState.update { it.copy(pipelineProgress = prog) }
                    }
                )

                val savedId = summaryDao.insert(
                    SummaryEntity(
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
                        createdAtMillis = result.createdAtMillis
                    )
                )

                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        activeResult = result.copy(localId = savedId),
                        snackbarMessage = "تم إنشاء الملخص وحفظه في المكتبة المحلية"
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        snackbarMessage = "تم إلغاء عملية التلخيص."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pipelineProgress = PipelineProgress(),
                        errorMessage = e.message ?: "حدث خطأ غير متوقع أثناء التلخيص."
                    )
                }
            }
        }
    }

    fun cancelActiveJob() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update { it.copy(isBusy = false, pipelineProgress = PipelineProgress()) }
    }

    fun openSavedSummary(entity: SummaryEntity) {
        val style = runCatching { SummaryStyle.valueOf(entity.styleName) }
            .getOrDefault(SummaryStyle.BULLET_POINTS)
        val length = runCatching { SummaryLength.valueOf(entity.lengthName) }
            .getOrDefault(SummaryLength.MEDIUM)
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
                    usedMapReduce = entity.usedMapReduce
                )
            )
        }
    }

    fun closeActiveResult() {
        _uiState.update { it.copy(activeResult = null) }
    }

    fun deleteSavedSummary(entity: SummaryEntity) {
        viewModelScope.launch {
            summaryDao.delete(entity)
            _uiState.update { it.copy(snackbarMessage = "تم حذف الملخص من المكتبة") }
        }
    }

    fun canResummarizeSameScope(): Boolean {
        return _uiState.value.document != null && lastSummarizedChunks.isNotEmpty()
    }
}
