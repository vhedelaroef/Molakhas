package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.configureAppCheck
import com.example.data.export.SummaryExporter
import com.example.data.model.ActiveSummaryResult
import com.example.data.model.AppTab
import com.example.ui.MulakhisViewModel
import com.example.ui.components.ChatBottomSheet
import com.example.ui.components.SettingsContent
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.screens.WebScreen
import com.example.ui.theme.MulakhisTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val viewModel: MulakhisViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run with launch intent before any UI, ViewModel, or Firebase AI operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            MulakhisTheme(language = state.settings.appLanguage) {
                MulakhisApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MulakhisApp(viewModel: MulakhisViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedSummaries by viewModel.savedSummaries.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    // Pending content to write for SAF export
    var pendingExportText by remember { mutableStateOf("") }
    var pendingExportResult by remember { mutableStateOf<ActiveSummaryResult?>(null) }

    // Zero-permission SAF Multi-Document Picker (PDF, EPUB, DOCX, TXT, MD)
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.handlePickedUris(uris)
        }
    }

    // Zero-permission Android Multi-Photo Picker for batch OCR images
    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.handlePickedImages(uris)
        }
    }

    // Export Markdown (.md)
    val exportMdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null && pendingExportText.isNotEmpty()) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingExportText.toByteArray(Charsets.UTF_8))
                }
            }.isSuccess
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (ok) strings.exportedMdOk else strings.exportFailed
                )
            }
        }
    }

    // Export Plain Text (.txt)
    val exportTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null && pendingExportText.isNotEmpty()) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingExportText.toByteArray(Charsets.UTF_8))
                }
            }.isSuccess
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (ok) strings.exportedTxtOk else strings.exportFailed
                )
            }
        }
    }

    // Export PDF (.pdf)
    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val res = pendingExportResult
        if (uri != null && res != null) {
            val isRtl = state.settings.appLanguage.isRtl
            coroutineScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            SummaryExporter.exportPdf(out, res, isRtl)
                        } ?: error("Cannot open output stream")
                    }.isSuccess
                }
                snackbarHostState.showSnackbar(
                    if (ok) strings.exportedPdfOk else strings.exportFailed
                )
            }
        }
    }

    // Export PNG Image (.png)
    val exportPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val res = pendingExportResult
        if (uri != null && res != null) {
            val isRtl = state.settings.appLanguage.isRtl
            coroutineScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            SummaryExporter.exportPng(out, res, isRtl)
                        } ?: error("Cannot open output stream")
                    }.isSuccess
                }
                snackbarHostState.showSnackbar(
                    if (ok) strings.exportedPngOk else strings.exportFailed
                )
            }
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val effectiveChunks = remember(
        state.loadedDocuments,
        state.activeDocumentIds,
        state.scopeMode,
        state.selectedChunkIndices,
        state.rangeStart,
        state.rangeEnd,
        state.settings.maxChunkWords
    ) {
        viewModel.computeEffectiveChunks(state).first
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp && state.activeResult == null

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && state.activeResult == null) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = strings.tabLabel(tab)
                                    )
                                },
                                label = { Text(strings.tabLabel(tab), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = strings.tabLabel(tab)
                                    )
                                },
                                label = { Text(strings.tabLabel(tab), maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                // Active screen switcher
                val activeResult = state.activeResult
                if (activeResult != null) {
                    ResultScreen(
                        result = activeResult,
                        fontSizeSp = state.settings.summaryFontSizeSp,
                        canResummarizeSameScope = viewModel.canResummarizeSameScope(),
                        onBack = { viewModel.closeActiveResult() },
                        onCopy = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Artificial Summarizer", activeResult.markdownContent))
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(strings.copiedOk)
                            }
                        },
                        onExportMarkdown = {
                            val sizeSuffix = if (activeResult.targetSizeLabel.isNotBlank()) " | ${activeResult.targetSizeLabel}" else ""
                            val header = "# ${activeResult.documentTitle}\n> ${activeResult.scopeLabel} | ${activeResult.style.titleAr}$sizeSuffix\n\n"
                            pendingExportText = header + activeResult.markdownContent
                            val safeName = activeResult.documentTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
                            exportMdLauncher.launch("${safeName}_summary.md")
                        },
                        onExportPlainText = {
                            val plain = "${activeResult.documentTitle}\n${activeResult.scopeLabel}\n\n" +
                                activeResult.markdownContent.replace(Regex("[#*`>]"), "")
                            pendingExportText = plain
                            val safeName = activeResult.documentTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
                            exportTxtLauncher.launch("${safeName}_summary.txt")
                        },
                        onExportPdf = {
                            pendingExportResult = activeResult
                            val safeName = activeResult.documentTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
                            exportPdfLauncher.launch("${safeName}_summary.pdf")
                        },
                        onExportPng = {
                            pendingExportResult = activeResult
                            val safeName = activeResult.documentTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
                            exportPngLauncher.launch("${safeName}_summary.png")
                        },
                        onAdjustFontSize = { viewModel.updateFontSize(it) },
                        onResummarize = { style, len, extra, targetUnit, targetValue, mode ->
                            viewModel.resummarizeSameScope(style, len, extra, targetUnit, targetValue, mode)
                        },
                        onOpenChat = { viewModel.openChat() },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    when (state.activeTab) {
                        AppTab.SUMMARIZE -> HomeScreen(
                            settings = state.settings,
                            loadedDocuments = state.loadedDocuments,
                            activeDocumentIds = state.activeDocumentIds,
                            scopeMode = state.scopeMode,
                            selectedChunkIndices = state.selectedChunkIndices,
                            rangeStart = state.rangeStart,
                            rangeEnd = state.rangeEnd,
                            selectedStyle = state.selectedStyle,
                            selectedLength = state.selectedLength,
                            outputMode = state.outputMode,
                            targetSizeUnit = state.targetSizeUnit,
                            targetSizeValue = state.targetSizeValue,
                            customInstructions = state.customInstructions,
                            pipelineProgress = state.pipelineProgress,
                            errorMessage = state.errorMessage,
                            isBusy = state.isBusy,
                            isDetectingChapters = state.isDetectingChapters,
                            effectiveSelectedChunks = effectiveChunks,
                            onPickFile = {
                                openDocumentLauncher.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "application/epub+zip",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "text/plain",
                                        "text/markdown",
                                        "application/octet-stream"
                                    )
                                )
                            },
                            onPickImage = {
                                pickImageLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onPasteText = { title, body -> viewModel.handleDirectText(title, body) },
                            onLoadSample = { sampleId -> viewModel.loadSampleBook(sampleId) },
                            onToggleDocumentActive = { docId -> viewModel.toggleDocumentActive(docId) },
                            onRemoveDocument = { docId -> viewModel.removeDocument(docId) },
                            onClearDocument = { viewModel.clearDocument() },
                            onRunOcrForDoc = { docId -> viewModel.runVisionOcr(docId) },
                            onDetectChaptersAi = { docId -> viewModel.detectChaptersWithAi(docId) },
                            onScopeModeChange = { viewModel.setScopeMode(it) },
                            onToggleChunk = { viewModel.toggleChunkSelection(it) },
                            onSelectAllChunks = { viewModel.selectAllChunks() },
                            onClearSelectedChunks = { viewModel.clearSelectedChunks() },
                            onSelectFirstNChunks = { viewModel.selectFirstNChunks(it) },
                            onRangeChange = { s, e -> viewModel.setRange(s, e) },
                            onStyleChange = { viewModel.setStyle(it) },
                            onLengthChange = { viewModel.setLength(it) },
                            onOutputModeChange = { viewModel.setOutputMode(it) },
                            onTargetSizeUnitChange = { viewModel.setTargetSizeUnit(it) },
                            onTargetSizeValueChange = { viewModel.setTargetSizeValue(it) },
                            onCustomInstructionsChange = { viewModel.setCustomInstructions(it) },
                            onStartSummarize = { viewModel.startSummarization() },
                            onCancelPipeline = { viewModel.cancelActiveJob() },
                            onDismissError = { viewModel.dismissError() },
                            onOpenSettingsSheet = { viewModel.openSettingsSheet() },
                            onUpdateLanguage = { viewModel.updateLanguage(it) },
                            modifier = Modifier.weight(1f)
                        )

                        AppTab.VIDEOS -> VideosScreen(
                            settings = state.settings,
                            selectedPlatform = state.videoPlatform,
                            searchQuery = state.videoSearchQuery,
                            searchResults = state.videoSearchResults,
                            hasSearched = state.videoHasSearched,
                            isSearching = state.isSearchingVideos,
                            linksInput = state.videoLinksInput,
                            videoQueue = state.videoQueue,
                            videoError = state.videoError,
                            isBusy = state.isBusy,
                            pipelineProgress = state.pipelineProgress,
                            outputMode = state.outputMode,
                            selectedStyle = state.selectedStyle,
                            targetSizeUnit = state.targetSizeUnit,
                            targetSizeValue = state.targetSizeValue,
                            useTimeRange = state.videoUseTimeRange,
                            startMin = state.videoStartMin,
                            endMin = state.videoEndMin,
                            videoWordCounts = state.videoWordCounts,
                            videoSourceNotes = state.videoSourceNotes,
                            isCheckingWordCounts = state.isCheckingVideoWords,
                            onSelectPlatform = { viewModel.selectVideoPlatform(it) },
                            onSearchQueryChange = { viewModel.updateVideoSearchQuery(it) },
                            onSearch = { viewModel.searchVideos() },
                            onLinksInputChange = { viewModel.updateVideoLinksInput(it) },
                            onAddLinks = { viewModel.addVideoLinks() },
                            onToggleVideoInQueue = { viewModel.toggleVideoInQueue(it) },
                            onRemoveFromQueue = { viewModel.removeVideoFromQueue(it) },
                            onClearQueue = { viewModel.clearVideoQueue() },
                            onCheckWordCounts = { viewModel.checkSelectedVideoWordCounts() },
                            onDismissError = { viewModel.dismissVideoError() },
                            onOpenSettingsSheet = { viewModel.openSettingsSheet() },
                            onSummarizeVideos = { viewModel.summarizeSelectedVideos() },
                            onCancelPipeline = { viewModel.cancelActiveJob() },
                            onOutputModeChange = { viewModel.setOutputMode(it) },
                            onTargetSizeUnitChange = { viewModel.setTargetSizeUnit(it) },
                            onTargetSizeValueChange = { viewModel.setTargetSizeValue(it) },
                            onUseTimeRangeChange = { viewModel.setVideoUseTimeRange(it) },
                            onStartMinChange = { viewModel.setVideoStartMin(it) },
                            onEndMinChange = { viewModel.setVideoEndMin(it) },
                            onApplyTimePreset = { viewModel.applyVideoTimePreset(it) },
                            modifier = Modifier.weight(1f)
                        )

                        AppTab.WEB -> WebScreen(
                            settings = state.settings,
                            searchQuery = state.webSearchQuery,
                            searchResults = state.webSearchResults,
                            hasSearched = state.webHasSearched,
                            isSearching = state.isSearchingWeb,
                            linksInput = state.webLinksInput,
                            webQueue = state.webQueue,
                            webError = state.webError,
                            isBusy = state.isBusy,
                            pipelineProgress = state.pipelineProgress,
                            outputMode = state.outputMode,
                            selectedStyle = state.selectedStyle,
                            targetSizeUnit = state.targetSizeUnit,
                            targetSizeValue = state.targetSizeValue,
                            webWordCounts = state.webWordCounts,
                            webSourceNotes = state.webSourceNotes,
                            isCheckingWordCounts = state.isCheckingWebWords,
                            onSearchQueryChange = { viewModel.updateWebSearchQuery(it) },
                            onSearch = { viewModel.searchWeb() },
                            onLinksInputChange = { viewModel.updateWebLinksInput(it) },
                            onAddLinks = { viewModel.addWebLinks() },
                            onToggleInQueue = { viewModel.toggleWebInQueue(it) },
                            onRemoveFromQueue = { viewModel.removeWebFromQueue(it) },
                            onClearQueue = { viewModel.clearWebQueue() },
                            onCheckWordCounts = { viewModel.checkSelectedWebWordCounts() },
                            onDismissError = { viewModel.dismissWebError() },
                            onOpenSettingsSheet = { viewModel.openSettingsSheet() },
                            onSummarizeWeb = { viewModel.summarizeSelectedWebPages() },
                            onCancelPipeline = { viewModel.cancelActiveJob() },
                            onOutputModeChange = { viewModel.setOutputMode(it) },
                            onTargetSizeUnitChange = { viewModel.setTargetSizeUnit(it) },
                            onTargetSizeValueChange = { viewModel.setTargetSizeValue(it) },
                            modifier = Modifier.weight(1f)
                        )

                        AppTab.LIBRARY -> LibraryScreen(
                            summaries = savedSummaries,
                            onOpenSummary = { viewModel.openSavedSummary(it) },
                            onDeleteSummary = { viewModel.deleteSavedSummary(it) },
                            onGoToSummarize = { viewModel.selectTab(AppTab.SUMMARIZE) },
                            modifier = Modifier.weight(1f)
                        )

                        AppTab.SETTINGS -> {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                SettingsContent(
                                    settings = state.settings,
                                    connectionTestState = state.connectionTestState,
                                    onSelectProvider = { viewModel.selectProvider(it) },
                                    onUpdateKey = { p, v -> viewModel.updateApiKey(p, v) },
                                    onUpdateModel = { p, v -> viewModel.updateModelName(p, v) },
                                    onUpdateBaseUrl = { p, v -> viewModel.updateBaseUrl(p, v) },
                                    onUpdateMaxChunkWords = { viewModel.updateMaxChunkWords(it) },
                                    onUpdateDelaySeconds = { viewModel.updateDelaySeconds(it) },
                                    onUpdateFontSize = { viewModel.updateFontSize(it) },
                                    onUpdateLanguage = { viewModel.updateLanguage(it) },
                                    onTestConnection = { viewModel.testConnection() },
                                    onClearAllKeys = { viewModel.clearAllApiKeys() },
                                    showHeader = true,
                                    modifier = Modifier
                                        .widthIn(max = 720.dp)
                                        .verticalScroll(rememberScrollState())
                                        .padding(PaddingValues(horizontal = 16.dp, vertical = 14.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Quick API Settings Modal Sheet (accessible from Home hero badge & error banner)
    if (state.showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeSettingsSheet() },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            SettingsContent(
                settings = state.settings,
                connectionTestState = state.connectionTestState,
                onSelectProvider = { viewModel.selectProvider(it) },
                onUpdateKey = { p, v -> viewModel.updateApiKey(p, v) },
                onUpdateModel = { p, v -> viewModel.updateModelName(p, v) },
                onUpdateBaseUrl = { p, v -> viewModel.updateBaseUrl(p, v) },
                onUpdateMaxChunkWords = { viewModel.updateMaxChunkWords(it) },
                onUpdateDelaySeconds = { viewModel.updateDelaySeconds(it) },
                onUpdateFontSize = { viewModel.updateFontSize(it) },
                onUpdateLanguage = { viewModel.updateLanguage(it) },
                onTestConnection = { viewModel.testConnection() },
                onClearAllKeys = { viewModel.clearAllApiKeys() },
                showHeader = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 32.dp)
            )
        }
    }

    // Grounded Chat Sheet (with Summary & Extracted Sources)
    val chatResult = state.activeResult
    if (state.showChatSheet && chatResult != null) {
        ChatBottomSheet(
            result = chatResult,
            messages = state.chatMessages,
            inputText = state.chatInput,
            isStreaming = state.isChatStreaming,
            fontSizeSp = state.settings.summaryFontSizeSp,
            onInputChange = { viewModel.updateChatInput(it) },
            onSend = { prompt -> viewModel.sendChatMessage(prompt) },
            onCopyMessage = { msgText ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Chat Reply", msgText))
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(strings.copiedOk)
                }
            },
            onClearChat = { viewModel.clearChat() },
            onDismiss = { viewModel.closeChat() }
        )
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.SUMMARIZE -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
    AppTab.VIDEOS -> if (selected) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary
    AppTab.WEB -> if (selected) Icons.Rounded.Public else Icons.Outlined.Public
    AppTab.LIBRARY -> if (selected) Icons.Rounded.Bookmarks else Icons.Outlined.Bookmarks
    AppTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
