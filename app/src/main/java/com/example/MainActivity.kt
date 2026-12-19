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
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Settings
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
import com.example.data.model.AppTab
import com.example.ui.MulakhisViewModel
import com.example.ui.components.SettingsContent
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.theme.MulakhisTheme
import kotlinx.coroutines.launch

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
            MulakhisTheme {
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
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    // Pending content to write for SAF export
    var pendingExportText by remember { mutableStateOf("") }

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
                    if (ok) "تم حفظ ملف Markdown بنجاح" else "تعذر حفظ الملف"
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
                    if (ok) "تم حفظ ملف TXT بنجاح" else "تعذر حفظ الملف"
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
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = { Text(tab.labelAr) },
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
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = { Text(tab.labelAr) },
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
                            clipboard.setPrimaryClip(ClipData.newPlainText("Mulakhis Summary", activeResult.markdownContent))
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("تم نسخ الملخص إلى الحافظة")
                            }
                        },
                        onExportMarkdown = {
                            val sizeSuffix = if (activeResult.targetSizeLabel.isNotBlank()) " | الحجم: ${activeResult.targetSizeLabel}" else ""
                            val header = "# ${activeResult.documentTitle}\n> النطاق: ${activeResult.scopeLabel} | الأسلوب: ${activeResult.style.titleAr}$sizeSuffix\n\n"
                            pendingExportText = header + activeResult.markdownContent
                            val safeName = activeResult.documentTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
                            exportMdLauncher.launch("${safeName}_ملخص.md")
                        },
                        onExportPlainText = {
                            val plain = "${activeResult.documentTitle}\n${activeResult.scopeLabel}\n\n" +
                                activeResult.markdownContent.replace(Regex("[#*`>]"), "")
                            pendingExportText = plain
                            val safeName = activeResult.documentTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
                            exportTxtLauncher.launch("${safeName}_ملخص.txt")
                        },
                        onAdjustFontSize = { viewModel.updateFontSize(it) },
                        onResummarize = { style, len, extra, targetUnit, targetValue ->
                            viewModel.resummarizeSameScope(style, len, extra, targetUnit, targetValue)
                        },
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
                            onTargetSizeUnitChange = { viewModel.setTargetSizeUnit(it) },
                            onTargetSizeValueChange = { viewModel.setTargetSizeValue(it) },
                            onCustomInstructionsChange = { viewModel.setCustomInstructions(it) },
                            onStartSummarize = { viewModel.startSummarization() },
                            onCancelPipeline = { viewModel.cancelActiveJob() },
                            onDismissError = { viewModel.dismissError() },
                            onOpenSettingsSheet = { viewModel.openSettingsSheet() },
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
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.SUMMARIZE -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
    AppTab.LIBRARY -> if (selected) Icons.Rounded.Bookmarks else Icons.Outlined.Bookmarks
    AppTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
