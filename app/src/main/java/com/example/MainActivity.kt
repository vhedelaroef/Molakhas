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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.configureAppCheck
import com.example.data.export.SummaryExporter
import com.example.data.export.SummaryShareHelper
import com.example.data.model.ActiveSummaryResult
import com.example.data.model.AppTab
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.ui.MulakhisViewModel
import com.example.ui.components.AiChatBotSheet
import com.example.ui.components.AudioPlayerSheet
import com.example.ui.components.ChatBottomSheet
import com.example.ui.components.CitationsSheet
import com.example.ui.components.GlobalSearchSheet
import com.example.ui.components.HighlightsNotesSheet
import com.example.ui.components.LectureRecorderSheet
import com.example.ui.components.RewriteLevelSheet
import com.example.ui.components.SavedPromptsSheet
import com.example.ui.components.SettingsContent
import com.example.ui.components.ShareSummarySheet
import com.example.ui.components.SpeedReaderSheet
import com.example.ui.components.StudyToolTab
import com.example.ui.components.StudyToolsSheet
import com.example.ui.components.TrashSheet
import com.example.data.model.AiChatSourceRef
import com.example.data.model.FlashcardItem
import com.example.data.model.ReadingLevel
import com.example.security.BiometricLockHelper
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.screens.WebScreen
import com.example.ui.theme.MulakhisTheme
import com.example.widget.QuickActionWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private var pendingWidgetAction by mutableStateOf<String?>(null)
    private var pendingSharedText by mutableStateOf<String?>(null)
    private var pendingSharedUri by mutableStateOf<android.net.Uri?>(null)

    private fun extractIncomingIntent(intent: android.content.Intent?) {
        if (intent == null) return
        val widgetAction = intent.getStringExtra(QuickActionWidgetProvider.EXTRA_LAUNCH_ACTION)
        if (widgetAction != null) {
            pendingWidgetAction = widgetAction
            intent.removeExtra(QuickActionWidgetProvider.EXTRA_LAUNCH_ACTION)
        }
        if (intent.action == android.content.Intent.ACTION_SEND) {
            val type = intent.type.orEmpty()
            if (type.startsWith("text/")) {
                val shared = intent.getStringExtra(android.content.Intent.EXTRA_TEXT)?.trim()
                if (!shared.isNullOrEmpty()) pendingSharedText = shared
            } else if (type == "application/pdf") {
                val streamUri = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM)
                }
                if (streamUri != null) pendingSharedUri = streamUri
            }
            intent.action = android.content.Intent.ACTION_MAIN
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run with launch intent before any UI, ViewModel, or Firebase AI/Firestore operations.
        configureAppCheck(this, intent)
        extractIncomingIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            val viewModel: MulakhisViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        MulakhisViewModel(appContext = applicationContext)
                    }
                }
            )
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val readingTheme = state.settings.formatConfig.readingTheme
            val isLightTheme = readingTheme.isLight
            val isAmoled = readingTheme == com.example.data.model.ReadingTheme.AMOLED
            LaunchedEffect(isLightTheme, isAmoled) {
                val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = isLightTheme
                controller.isAppearanceLightNavigationBars = isLightTheme
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = isLightTheme && !isAmoled
                }
            }
            MulakhisTheme(
                language = state.settings.appLanguage,
                readingTheme = readingTheme,
                fontOption = state.settings.formatConfig.fontOption,
                appFontScale = state.settings.formatConfig.appFontScale
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    MulakhisApp(
                        viewModel = viewModel,
                        pendingWidgetAction = pendingWidgetAction,
                        onWidgetActionConsumed = { pendingWidgetAction = null },
                        pendingSharedText = pendingSharedText,
                        onSharedTextConsumed = { pendingSharedText = null },
                        pendingSharedUri = pendingSharedUri,
                        onSharedUriConsumed = { pendingSharedUri = null }
                    )
                    val dimLevel = state.settings.formatConfig.nightDimLevel
                    if (dimLevel > 0.01f) {
                        val dimBase = if (isAmoled) {
                            androidx.compose.ui.graphics.Color.Black
                        } else {
                            androidx.compose.ui.graphics.Color(0xFF140D04)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(dimBase.copy(alpha = dimLevel))
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncomingIntent(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MulakhisApp(
    viewModel: MulakhisViewModel,
    pendingWidgetAction: String? = null,
    onWidgetActionConsumed: () -> Unit = {},
    pendingSharedText: String? = null,
    onSharedTextConsumed: () -> Unit = {},
    pendingSharedUri: android.net.Uri? = null,
    onSharedUriConsumed: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedSummaries by viewModel.savedSummaries.collectAsStateWithLifecycle()
    val savedAiChats by viewModel.savedAiChats.collectAsStateWithLifecycle()
    val libraryListState = rememberLazyListState()
    val settingsScrollState = rememberScrollState()
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    // Pending content to write for SAF export or Share sheet
    var pendingExportText by remember { mutableStateOf("") }
    var pendingExportResult by remember { mutableStateOf<ActiveSummaryResult?>(null) }
    var pendingAnkiCards by remember { mutableStateOf<List<FlashcardItem>>(emptyList()) }
    var pendingAnkiDeckTag by remember { mutableStateOf("StudyDeck") }
    var shareSheetTarget by remember { mutableStateOf<ActiveSummaryResult?>(null) }
    var isSharingFile by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showStudyToolsSheet by remember { mutableStateOf(false) }
    var studyInitialTab by remember { mutableStateOf(StudyToolTab.FLASHCARDS) }
    var lastStudyResultKey by remember { mutableStateOf("") }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showSpeedReaderSheet by remember { mutableStateOf(false) }
    var showRewriteSheet by remember { mutableStateOf(false) }
    var rewriteLevel by remember { mutableStateOf(ReadingLevel.SIMPLE) }
    var showGlobalSearchSheet by remember { mutableStateOf(false) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var showPromptsSheet by remember { mutableStateOf(false) }
    var citationsTarget by remember { mutableStateOf<List<AiChatSourceRef>?>(null) }
    var showRecorderSheet by remember { mutableStateOf(false) }
    var isUnlocked by remember { mutableStateOf(false) }

    // Trigger Biometric App Lock prompt on launch only after persisted settings finish loading
    LaunchedEffect(state.isSettingsLoaded, state.settings.biometricLockEnabled) {
        if (!state.isSettingsLoaded) return@LaunchedEffect
        if (!state.settings.biometricLockEnabled) {
            isUnlocked = true
        } else if (!isUnlocked) {
            val activity = context as? android.app.Activity
            if (activity != null && BiometricLockHelper.isDeviceAuthAvailable(context)) {
                BiometricLockHelper.authenticate(
                    activity = activity,
                    title = strings.extra.biometricTitle,
                    subtitle = strings.extra.lockScreenSubtitle,
                    cancelLabel = strings.cancel,
                    onSuccess = { isUnlocked = true },
                    onError = { /* keep locked with manual Unlock button */ }
                )
            } else {
                isUnlocked = true
            }
        }
    }

    // Handle Home Screen Widget & App Shortcuts deep-link launch action
    LaunchedEffect(pendingWidgetAction) {
        when (pendingWidgetAction) {
            QuickActionWidgetProvider.LAUNCH_AI_CHAT -> {
                viewModel.openAiChat()
                onWidgetActionConsumed()
            }
            QuickActionWidgetProvider.LAUNCH_SUMMARIZE -> {
                viewModel.selectTab(AppTab.SUMMARIZE)
                onWidgetActionConsumed()
            }
            "open_library" -> {
                viewModel.selectTab(AppTab.LIBRARY)
                onWidgetActionConsumed()
            }
        }
    }

    // Handle incoming Android Share Sheet (ACTION_SEND) text/URL/PDF
    LaunchedEffect(pendingSharedText) {
        val text = pendingSharedText
        if (!text.isNullOrBlank()) {
            if (text.startsWith("http://") || text.startsWith("https://")) {
                viewModel.selectTab(AppTab.WEB)
                viewModel.updateWebLinksInput(text)
            } else {
                viewModel.selectTab(AppTab.SUMMARIZE)
                viewModel.handleDirectText("Shared Note", text)
            }
            onSharedTextConsumed()
        }
    }
    LaunchedEffect(pendingSharedUri) {
        val uri = pendingSharedUri
        if (uri != null) {
            viewModel.selectTab(AppTab.SUMMARIZE)
            viewModel.handlePickedUris(listOf(uri))
            onSharedUriConsumed()
        }
    }

    // Anki CSV Flashcards Export Launcher
    val exportAnkiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null && pendingAnkiCards.isNotEmpty()) {
            viewModel.exportAnkiCsvToUri(uri, pendingAnkiCards, pendingAnkiDeckTag)
        }
    }

    // Wait for persisted settings before rendering content to prevent flashing locked data
    if (!state.isSettingsLoaded) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {}
        return
    }

    if (state.settings.biometricLockEnabled && !isUnlocked) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(14.dp))
                Text(strings.extra.lockScreenTitle, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    strings.extra.lockScreenSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(22.dp))
                androidx.compose.material3.Button(
                    onClick = {
                        val activity = context as? android.app.Activity
                        if (activity != null) {
                            BiometricLockHelper.authenticate(
                                activity = activity,
                                title = strings.extra.biometricTitle,
                                subtitle = strings.extra.lockScreenSubtitle,
                                cancelLabel = strings.cancel,
                                onSuccess = { isUnlocked = true },
                                onError = { }
                            )
                        }
                    },
                    modifier = Modifier.testTag("biometric_unlock_button")
                ) {
                    Text(strings.extra.unlockButton)
                }
            }
        }
        return
    }

    // Manual JSON Backup Export / Restore launchers (offline, zero account needed)
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackupFromUri(uri)
    }

    // AI Chat Attachment launchers
    val attachChatDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.attachDocumentToAiChat(uri)
    }

    val attachChatImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.attachImageToAiChat(uri)
    }

    // Runtime notification permission for background TTS playback on Android 13+
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* playback still runs cleanly whether granted or denied */ }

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
        val textToWrite = pendingExportText
        if (uri != null && textToWrite.isNotEmpty()) {
            coroutineScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(textToWrite.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot open output stream")
                    }.isSuccess
                }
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
        val textToWrite = pendingExportText
        if (uri != null && textToWrite.isNotEmpty()) {
            coroutineScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(textToWrite.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot open output stream")
                    }.isSuccess
                }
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

    val focusManager = LocalFocusManager.current
    val saveableStateHolder = rememberSaveableStateHolder()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp && state.activeResult == null

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(com.example.ui.theme.LuxuryTokens.ambientBackdropBrush),
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (state.activeResult == null && state.activeTab != AppTab.SETTINGS) {
                    ExtendedFloatingActionButton(
                        onClick = { viewModel.openAiChat() },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.SmartToy,
                                contentDescription = strings.aiChat.openAssistantFab
                            )
                        },
                        text = {
                            Text(
                                text = strings.aiChat.openAssistantFab,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("open_ai_chat_fab")
                    )
                }
            },
            bottomBar = {
                if (!useRail && state.activeResult == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp),
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.2.dp,
                                brush = com.example.ui.theme.LuxuryTokens.neonBorderBrush
                            )
                        ) {
                            NavigationBar(
                                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets(0, 0, 0, 0)
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = state.activeTab == tab
                                    val iconScale by animateFloatAsState(
                                        targetValue = if (selected) 1.12f else 1.0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessHigh
                                        ),
                                        label = "nav_icon_scale"
                                    )
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (!selected) {
                                                focusManager.clearFocus()
                                                viewModel.selectTab(tab)
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = strings.tabLabel(tab),
                                                modifier = Modifier.graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                }
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = strings.tabLabel(tab),
                                                maxLines = 1,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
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
                                onClick = {
                                    if (!selected) {
                                        focusManager.clearFocus()
                                        viewModel.selectTab(tab)
                                    }
                                },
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

                // Active screen switcher with smooth transitions
                val isShowingResult = state.activeResult != null
                AnimatedContent(
                    targetState = isShowingResult,
                    transitionSpec = {
                        if (targetState) {
                            (fadeIn(tween(160)) + slideInHorizontally(tween(170)) { it / 14 })
                                .togetherWith(fadeOut(tween(120)))
                        } else {
                            fadeIn(tween(140))
                                .togetherWith(fadeOut(tween(130)) + slideOutHorizontally(tween(150)) { it / 16 })
                        }
                    },
                    modifier = Modifier.weight(1f),
                    label = "screen_root_transition"
                ) { showResult ->
                val activeResult = state.activeResult
                if (showResult && activeResult != null) {
                    val resultTtsState by viewModel.ttsState.collectAsStateWithLifecycle()
                    ResultScreen(
                        result = activeResult,
                        fontSizeSp = state.settings.summaryFontSizeSp,
                        formatConfig = state.settings.formatConfig,
                        canResummarizeSameScope = viewModel.canResummarizeSameScope(),
                        onBack = { viewModel.closeActiveResult() },
                        onToggleFavorite = { viewModel.toggleActiveResultFavorite() },
                        onShare = { shareSheetTarget = activeResult },
                        onCopy = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Artificial Summarizer", activeResult.markdownContent))
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(strings.copiedOk)
                            }
                        },
                        onExportMarkdown = {
                            val sizeSuffix = if (activeResult.targetSizeLabel.isNotBlank()) " | ${activeResult.targetSizeLabel}" else ""
                            val header = "# ${activeResult.documentTitle}\n> ${activeResult.scopeLabel} | ${strings.styleTitle(activeResult.style)}$sizeSuffix\n\n"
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
                        onFormatConfigChange = { viewModel.updateFormatConfig(it) },
                        onResetFormat = { viewModel.resetFormatConfig() },
                        onResummarize = { style, len, extra, targetUnit, targetValue, mode ->
                            viewModel.resummarizeSameScope(style, len, extra, targetUnit, targetValue, mode)
                        },
                        onOpenChat = { viewModel.openChat() },
                        onOpenStudyTools = {
                            val currentKey = state.activeResult?.let { "${it.localId ?: 0L}|${it.createdAtMillis}|${it.documentTitle}" }.orEmpty()
                            if (currentKey != lastStudyResultKey) {
                                viewModel.clearStudyToolsCache()
                                lastStudyResultKey = currentKey
                            }
                            studyInitialTab = StudyToolTab.FLASHCARDS
                            showStudyToolsSheet = true
                        },
                        onOpenStudyTool = { targetTab ->
                            val currentKey = state.activeResult?.let { "${it.localId ?: 0L}|${it.createdAtMillis}|${it.documentTitle}" }.orEmpty()
                            if (currentKey != lastStudyResultKey) {
                                viewModel.clearStudyToolsCache()
                                lastStudyResultKey = currentKey
                            }
                            studyInitialTab = targetTab
                            showStudyToolsSheet = true
                        },
                        onOpenNotes = { showNotesSheet = true },
                        onOpenSpeedReader = { showSpeedReaderSheet = true },
                        onOpenRewriteLevel = {
                            viewModel.clearRewriteState()
                            rewriteLevel = ReadingLevel.SIMPLE
                            showRewriteSheet = true
                            viewModel.rewriteActiveSummary(ReadingLevel.SIMPLE)
                        },
                        isRetryingExpansion = state.isRetryingExpansion,
                        onRetryExpansion = { viewModel.retryActiveExpansion() },
                        ttsState = resultTtsState,
                        onReadAloud = {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                runCatching {
                                    notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            viewModel.startReadAloud(activeResult.documentTitle, activeResult.markdownContent)
                            showAudioSheet = true
                        },
                        onToggleTtsPlayPause = { viewModel.toggleReadAloudPlayPause() },
                        onExpandTtsSheet = { showAudioSheet = true },
                        onCloseTts = {
                            showAudioSheet = false
                            viewModel.stopReadAloud()
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val activeTab = state.activeTab
                    saveableStateHolder.SaveableStateProvider(activeTab.name) {
                        when (activeTab) {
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
                            onOpenRecorder = { showRecorderSheet = true },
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
                            onUpdateNotebookPersona = { viewModel.updateNotebookPersona(it) },
                            modifier = Modifier.fillMaxSize()
                        )

                        AppTab.VIDEOS -> VideosScreen(
                            settings = state.settings,
                            selectedPlatform = state.videoPlatform,
                            searchQuery = state.videoSearchQuery,
                            searchResults = state.videoSearchResults,
                            currentPage = state.videoSearchPage,
                            maxVisitedPage = state.videoMaxVisitedPage,
                            hasNextPage = state.videoHasNextPage,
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
                            onSearch = { viewModel.searchVideos(page = 1) },
                            onSelectPage = { viewModel.goToVideoSearchPage(it) },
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
                            modifier = Modifier.fillMaxSize()
                        )

                        AppTab.WEB -> WebScreen(
                            settings = state.settings,
                            searchQuery = state.webSearchQuery,
                            searchResults = state.webSearchResults,
                            currentPage = state.webSearchPage,
                            maxVisitedPage = state.webMaxVisitedPage,
                            hasNextPage = state.webHasNextPage,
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
                            researchTopic = state.researchTopic,
                            researchDepth = state.researchDepth,
                            researchStrictVerified = state.researchStrictVerified,
                            onSearchQueryChange = { viewModel.updateWebSearchQuery(it) },
                            onSearch = { viewModel.searchWeb(page = 1) },
                            onSelectPage = { viewModel.goToWebSearchPage(it) },
                            onLinksInputChange = { viewModel.updateWebLinksInput(it) },
                            onAddLinks = { viewModel.addWebLinks() },
                            onToggleInQueue = { viewModel.toggleWebInQueue(it) },
                            onRemoveFromQueue = { viewModel.removeWebFromQueue(it) },
                            onClearQueue = { viewModel.clearWebQueue() },
                            onCheckWordCounts = { viewModel.checkSelectedWebWordCounts() },
                            onDismissError = { viewModel.dismissWebError() },
                            onOpenSettingsSheet = { viewModel.openSettingsSheet() },
                            onSummarizeWeb = { viewModel.summarizeSelectedWebPages() },
                            onResearchTopicChange = { viewModel.updateResearchTopic(it) },
                            onResearchDepthChange = { viewModel.setResearchDepth(it) },
                            onResearchStrictVerifiedChange = { viewModel.setResearchStrictVerified(it) },
                            onStartDeepResearch = { viewModel.startDeepResearch() },
                            onCancelPipeline = { viewModel.cancelActiveJob() },
                            onOutputModeChange = { viewModel.setOutputMode(it) },
                            onTargetSizeUnitChange = { viewModel.setTargetSizeUnit(it) },
                            onTargetSizeValueChange = { viewModel.setTargetSizeValue(it) },
                            modifier = Modifier.fillMaxSize()
                        )

                        AppTab.LIBRARY -> {
                            val localStudyStats by viewModel.studyStats.collectAsStateWithLifecycle()
                            val localTrashedSummaries by viewModel.trashedSummaries.collectAsStateWithLifecycle()
                            val localTrashedChats by viewModel.trashedAiChats.collectAsStateWithLifecycle()
                            LibraryScreen(
                                summaries = savedSummaries,
                                onOpenSummary = { viewModel.openSavedSummary(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onShareSummary = { entity ->
                                    val st = runCatching { SummaryStyle.valueOf(entity.styleName) }
                                        .getOrDefault(SummaryStyle.BULLET_POINTS)
                                    val ln = runCatching { SummaryLength.valueOf(entity.lengthName) }
                                        .getOrDefault(SummaryLength.MEDIUM)
                                    shareSheetTarget = ActiveSummaryResult(
                                        localId = entity.id,
                                        documentTitle = entity.documentTitle,
                                        formatLabel = entity.formatLabel,
                                        scopeLabel = entity.scopeLabel,
                                        style = st,
                                        length = ln,
                                        customInstructions = entity.customInstructions,
                                        providerLabel = entity.providerLabel,
                                        modelName = entity.modelName,
                                        markdownContent = entity.markdownContent,
                                        sourceWords = entity.sourceWords,
                                        chunksProcessed = entity.chunksProcessed,
                                        createdAtMillis = entity.createdAtMillis,
                                        usedMapReduce = entity.usedMapReduce,
                                        sourceContext = entity.sourceContext,
                                        isFavorite = entity.isFavorite
                                    )
                                },
                                onDeleteSummary = { viewModel.deleteSavedSummary(it) },
                                onUpdateOrganization = { id, folder, tags -> viewModel.updateSummaryOrganization(id, folder, tags) },
                                onUpdateMetadata = { id, title, nickname, imageUri, customLink ->
                                    viewModel.updateSummaryMetadata(id, title, nickname, imageUri, customLink)
                                },
                                onSaveCoverImage = { id, uri, onSaved ->
                                    viewModel.saveLibraryCoverImage(id, uri, onSaved)
                                },
                                onExportBackup = { exportBackupLauncher.launch("artificial_summarizer_backup.json") },
                                onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                studyStats = localStudyStats,
                                trashCount = localTrashedSummaries.size + localTrashedChats.size,
                                onOpenGlobalSearch = { showGlobalSearchSheet = true },
                                onOpenTrash = { showTrashSheet = true },
                                onSynthesizeSelected = { selected -> viewModel.synthesizeSelectedSummaries(selected) },
                                onGoToSummarize = { viewModel.selectTab(AppTab.SUMMARIZE) },
                                listState = libraryListState,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        AppTab.SETTINGS -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize(),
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
                                    onUpdateFormatConfig = { viewModel.updateFormatConfig(it) },
                                    onUpdateLanguage = { viewModel.updateLanguage(it) },
                                    onUpdateSearchSpeedMode = { viewModel.updateSearchSpeedMode(it) },
                                    onUpdateAutoFallback = { viewModel.updateAutoFallbackEnabled(it) },
                                    onUpdateSearchApiProvider = { viewModel.updateSearchApiProvider(it) },
                                    onUpdateSearchApiKey = { viewModel.updateSearchApiKey(it) },
                                    onUpdateNotebookPersona = { viewModel.updateNotebookPersona(it) },
                                    onUpdateChatSpeedMode = { viewModel.updateChatSpeedMode(it) },
                                    onExportBackup = { exportBackupLauncher.launch("artificial_summarizer_backup.json") },
                                    onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                    onToggleBiometricLock = { enabled -> viewModel.updateBiometricLockEnabled(enabled) },
                                    onTestConnection = { viewModel.testConnection() },
                                    onClearAllKeys = { viewModel.clearAllApiKeys() },
                                    showHeader = true,
                                    modifier = Modifier
                                        .widthIn(max = 720.dp)
                                        .verticalScroll(settingsScrollState)
                                        .padding(PaddingValues(horizontal = 16.dp, vertical = 14.dp))
                                )
                            }
                        }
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp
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
                onUpdateFormatConfig = { viewModel.updateFormatConfig(it) },
                onUpdateLanguage = { viewModel.updateLanguage(it) },
                onUpdateSearchSpeedMode = { viewModel.updateSearchSpeedMode(it) },
                onUpdateAutoFallback = { viewModel.updateAutoFallbackEnabled(it) },
                onUpdateSearchApiProvider = { viewModel.updateSearchApiProvider(it) },
                onUpdateSearchApiKey = { viewModel.updateSearchApiKey(it) },
                onUpdateNotebookPersona = { viewModel.updateNotebookPersona(it) },
                onUpdateChatSpeedMode = { viewModel.updateChatSpeedMode(it) },
                onExportBackup = { exportBackupLauncher.launch("artificial_summarizer_backup.json") },
                onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                onToggleBiometricLock = { enabled -> viewModel.updateBiometricLockEnabled(enabled) },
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

    // Standalone Gemini AI Chatbot Sheet (Talk + Live Web Search + Saved History + Attachments + Voice)
    if (state.showAiChatSheet) {
        AiChatBotSheet(
            messages = state.aiChatMessages,
            inputText = state.aiChatInput,
            webSearchEnabled = state.aiChatWebSearch,
            verifiedOnly = state.aiChatVerifiedOnly,
            isBusy = state.isAiChatBusy,
            statusText = state.aiChatStatusText,
            fontSizeSp = state.settings.summaryFontSizeSp,
            onInputChange = { viewModel.updateAiChatInput(it) },
            onToggleWebSearch = { viewModel.toggleAiChatWebSearch(it) },
            onToggleVerifiedOnly = { viewModel.toggleAiChatVerifiedOnly(it) },
            onSend = { prompt -> viewModel.sendAiChatMessage(prompt) },
            onStop = { viewModel.stopAiChat() },
            onCopyMessage = { msgText ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Gemini AI Chat", msgText))
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(strings.copiedOk)
                }
            },
            onClearChat = { viewModel.clearAiChat() },
            savedSessions = savedAiChats,
            activeSessionId = state.activeAiChatSessionId,
            onOpenSession = { session -> viewModel.openSavedAiChat(session) },
            onDeleteSession = { id -> viewModel.deleteSavedAiChat(id) },
            onClearAllSessions = { viewModel.clearAllSavedAiChats() },
            onTogglePinSession = { id, pinned -> viewModel.togglePinAiChat(id, pinned) },
            onRenameSession = { id, title -> viewModel.renameAiChat(id, title) },
            onExportChat = {
                pendingExportText = viewModel.exportAiChatMarkdown()
                exportMdLauncher.launch("ai_chat_conversation.md")
            },
            onRegenerateLast = { viewModel.regenerateLastAiChatMessage() },
            pendingAttachment = state.pendingChatAttachment,
            isExtractingAttachment = state.isExtractingChatAttachment,
            onAttachImage = {
                attachChatImageLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onAttachDocument = {
                attachChatDocLauncher.launch(
                    arrayOf(
                        "application/pdf",
                        "application/epub+zip",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "text/plain",
                        "text/markdown"
                    )
                )
            },
            onClearAttachment = { viewModel.clearChatAttachment() },
            onOpenPrompts = { showPromptsSheet = true },
            onOpenCitations = { srcs -> citationsTarget = srcs },
            chatSpeedMode = state.settings.chatSpeedMode,
            onChangeChatSpeedMode = { viewModel.updateChatSpeedMode(it) },
            notebookPersona = state.settings.notebookPersona,
            onChangeNotebookPersona = { viewModel.updateNotebookPersona(it) },
            onDeepResearchTopic = { topic -> viewModel.deepResearchFromChat(topic) },
            onDismiss = { viewModel.closeAiChat() }
        )
    }

    // Study Tools Sheet (Flashcards, Quiz, Mind Map, Compare)
    val studyResult = state.activeResult
    if (showStudyToolsSheet && studyResult != null) {
        val otherSummaries = remember(savedSummaries, studyResult.localId) {
            savedSummaries.filter { it.id != studyResult.localId }
        }
        val studyKey = remember(studyResult.localId, studyResult.documentTitle) {
            studyResult.localId?.toString() ?: studyResult.documentTitle.take(64)
        }
        val sheetDueFlashcardsCount by viewModel.dueFlashcardsCount.collectAsStateWithLifecycle()
        val sheetTtsState by viewModel.ttsState.collectAsStateWithLifecycle()
        StudyToolsSheet(
            initialTab = studyInitialTab,
            summaryTitle = studyResult.documentTitle,
            flashcards = state.studyFlashcards,
            quizQuestions = state.studyQuiz,
            mindMap = state.studyMindMap,
            glossaryEntries = state.studyGlossary,
            dueFlashcardsCount = sheetDueFlashcardsCount,
            comparisonMarkdown = state.studyComparisonMarkdown,
            audioOverviewMarkdown = state.studyAudioOverviewMarkdown,
            briefingDocMarkdown = state.studyBriefingDocMarkdown,
            studyGuideMarkdown = state.studyGuideMarkdown,
            faqMarkdown = state.studyFaqMarkdown,
            timelineMarkdown = state.studyTimelineMarkdown,
            otherSummaries = otherSummaries,
            isLoading = state.isStudyToolLoading,
            errorMessage = state.studyToolError,
            fontSizeSp = state.settings.summaryFontSizeSp,
            onSelectTab = { studyInitialTab = it },
            onGenerateFlashcards = {
                viewModel.generateFlashcards(studyResult.documentTitle, studyResult.markdownContent)
            },
            onGenerateQuiz = {
                viewModel.generateQuiz(studyResult.documentTitle, studyResult.markdownContent)
            },
            onGenerateMindMap = {
                viewModel.generateMindMap(studyResult.documentTitle, studyResult.markdownContent)
            },
            onGenerateGlossary = {
                viewModel.generateGlossary(studyResult.documentTitle, studyResult.markdownContent)
            },
            onGenerateAudioOverview = {
                viewModel.generateAudioOverview(studyResult.documentTitle, studyResult.markdownContent)
            },
            onGenerateBriefingDoc = {
                viewModel.generateBriefingDoc(studyResult.documentTitle, studyResult.markdownContent)
            },
            onGenerateStudyGuide = {
                viewModel.generateStudyGuide(studyResult.documentTitle, studyResult.markdownContent)
            },
            onGenerateFaq = {
                viewModel.generateFaq(studyResult.documentTitle, studyResult.markdownContent)
            },
            onGenerateTimeline = {
                viewModel.generateTimeline(studyResult.documentTitle, studyResult.markdownContent)
            },
            onListenMarkdown = { md ->
                if (md.isNotBlank()) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        runCatching {
                            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    viewModel.startReadAloud(studyResult.documentTitle, md)
                    showStudyToolsSheet = false
                    showAudioSheet = true
                }
            },
            ttsState = sheetTtsState,
            podcastConfig = state.podcastConfig,
            onUpdatePodcastConfig = { viewModel.updatePodcastConfig(it) },
            onPreviewPodcastVoice = { voice, isHostB -> viewModel.previewPodcastVoice(voice, isHostB) },
            onPlayPodcast = {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    runCatching {
                        notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                viewModel.generateAndPlayAudioPodcast(
                    title = studyResult.documentTitle,
                    markdown = studyResult.markdownContent,
                    forceRegenerate = false
                )
            },
            onRegeneratePodcast = {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    runCatching {
                        notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                viewModel.generateAndPlayAudioPodcast(
                    title = studyResult.documentTitle,
                    markdown = studyResult.markdownContent,
                    forceRegenerate = true
                )
            },
            onTogglePodcastPlayPause = { viewModel.toggleReadAloudPlayPause() },
            onPodcastPrev = { viewModel.prevReadAloudChunk() },
            onPodcastNext = { viewModel.nextReadAloudChunk() },
            onOpenFullAudioPlayer = {
                showStudyToolsSheet = false
                showAudioSheet = true
            },
            onCompareWith = { other ->
                viewModel.compareActiveWith(studyResult.documentTitle, studyResult.markdownContent, other)
            },
            onSaveFlashcardsToDeck = { cards ->
                viewModel.saveFlashcardsToDeck(studyKey, cards)
            },
            onRateFlashcard = { card, q ->
                viewModel.rateFlashcard(studyKey, card, q)
            },
            onExportAnkiCsv = { cards ->
                pendingAnkiCards = cards
                pendingAnkiDeckTag = studyResult.documentTitle.take(30)
                exportAnkiLauncher.launch("flashcards_anki.csv")
            },
            onQuizCompleted = { ok, total ->
                viewModel.recordQuizCompleted(ok, total)
            },
            onDismiss = { showStudyToolsSheet = false }
        )
    }

    // Speed Reader Sheet (Bionic & RSVP)
    val speedTarget = state.activeResult
    if (showSpeedReaderSheet && speedTarget != null) {
        SpeedReaderSheet(
            title = speedTarget.documentTitle,
            markdownText = speedTarget.markdownContent,
            onDismiss = { showSpeedReaderSheet = false }
        )
    }

    // Reading Level Rewrite Sheet (Simple / Standard / Academic)
    if (showRewriteSheet && state.activeResult != null) {
        RewriteLevelSheet(
            currentLevel = rewriteLevel,
            rewrittenMarkdown = state.rewriteMarkdown,
            isLoading = state.isRewritingLevel,
            errorMessage = state.rewriteError,
            onSelectLevel = { level ->
                rewriteLevel = level
                viewModel.rewriteActiveSummary(level)
            },
            onCopy = { text ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Rewritten Summary", text))
                coroutineScope.launch { snackbarHostState.showSnackbar(strings.copiedOk) }
            },
            onSaveCopy = { level, md ->
                viewModel.saveRewrittenSummaryCopy(level, md)
                showRewriteSheet = false
            },
            onDismiss = { showRewriteSheet = false }
        )
    }

    // Global Search Sheet (Unified across summaries, chats, highlights)
    if (showGlobalSearchSheet) {
        val localHighlights by viewModel.allHighlights.collectAsStateWithLifecycle()
        GlobalSearchSheet(
            summaries = savedSummaries,
            chats = savedAiChats,
            highlights = localHighlights,
            onOpenSummary = { viewModel.openSavedSummary(it) },
            onOpenChat = {
                viewModel.openSavedAiChat(it)
                viewModel.openAiChat()
            },
            onDismiss = { showGlobalSearchSheet = false }
        )
    }

    // Trash / Undo Delete Sheet (30-day recovery)
    if (showTrashSheet) {
        val localTrashedSummaries by viewModel.trashedSummaries.collectAsStateWithLifecycle()
        val localTrashedChats by viewModel.trashedAiChats.collectAsStateWithLifecycle()
        TrashSheet(
            trashedSummaries = localTrashedSummaries,
            trashedChats = localTrashedChats,
            onRestoreSummary = { viewModel.restoreSummaryFromTrash(it) },
            onDeleteSummaryForever = { viewModel.deleteSummaryForever(it) },
            onRestoreChat = { viewModel.restoreAiChatFromTrash(it) },
            onDeleteChatForever = { viewModel.deleteAiChatForever(it) },
            onEmptyTrash = { viewModel.emptyTrash() },
            onDismiss = { showTrashSheet = false }
        )
    }

    // Saved Prompts Sheet (Custom reusable AI instructions)
    if (showPromptsSheet) {
        val localPrompts by viewModel.savedPrompts.collectAsStateWithLifecycle()
        SavedPromptsSheet(
            prompts = localPrompts,
            onApplyPrompt = { promptText -> viewModel.updateAiChatInput(promptText) },
            onAddPrompt = { t, b -> viewModel.addSavedPrompt(t, b) },
            onDeletePrompt = { id -> viewModel.deleteSavedPrompt(id) },
            onDismiss = { showPromptsSheet = false }
        )
    }

    // Academic Citations Sheet (APA / MLA / IEEE)
    val citeSources = citationsTarget
    if (citeSources != null) {
        CitationsSheet(
            sources = citeSources,
            onCopy = { formatted ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Citations", formatted))
                citationsTarget = null
                coroutineScope.launch { snackbarHostState.showSnackbar(strings.copiedOk) }
            },
            onDismiss = { citationsTarget = null }
        )
    }

    // Lecture Audio Recorder & Transcription Sheet
    if (showRecorderSheet) {
        LectureRecorderSheet(
            isTranscribing = state.isTranscribingLecture,
            errorMessage = state.lectureError,
            onRecordedAudioReady = { bytes ->
                viewModel.transcribeRecordedLecture(bytes) {
                    showRecorderSheet = false
                }
            },
            onDismiss = { showRecorderSheet = false }
        )
    }

    // Highlights & Personal Notes Sheet
    val notesResult = state.activeResult
    if (showNotesSheet && notesResult != null) {
        val summaryKey = remember(notesResult.localId, notesResult.documentTitle) {
            notesResult.localId?.toString() ?: notesResult.documentTitle.take(64)
        }
        val highlights by remember(summaryKey) {
            viewModel.observeHighlights(summaryKey)
        }.collectAsStateWithLifecycle(initialValue = emptyList())
        HighlightsNotesSheet(
            highlights = highlights,
            onAddHighlight = { excerpt, note -> viewModel.addHighlight(summaryKey, excerpt, note) },
            onDeleteHighlight = { id -> viewModel.deleteHighlight(id) },
            onDismiss = { showNotesSheet = false }
        )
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
            onStop = { viewModel.stopChat() },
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

    // Share Summary Modal Sheet (Text, Markdown, PDF, PNG)
    val sharingTarget = shareSheetTarget
    if (sharingTarget != null) {
        val styleTitle = strings.styleTitle(sharingTarget.style)
        val isRtl = state.settings.appLanguage.isRtl
        ShareSummarySheet(
            summaryTitle = sharingTarget.documentTitle,
            isSharingFile = isSharingFile,
            onShareText = {
                val text = SummaryShareHelper.buildPlainText(sharingTarget, styleTitle)
                val ok = SummaryShareHelper.shareText(
                    context = context,
                    title = sharingTarget.documentTitle,
                    text = text,
                    chooserTitle = strings.shareChooserTitle
                )
                shareSheetTarget = null
                if (!ok) {
                    coroutineScope.launch { snackbarHostState.showSnackbar(strings.shareFailed) }
                }
            },
            onShareMarkdown = {
                val md = SummaryShareHelper.buildMarkdownText(sharingTarget, styleTitle)
                val ok = SummaryShareHelper.shareText(
                    context = context,
                    title = sharingTarget.documentTitle,
                    text = md,
                    chooserTitle = strings.shareChooserTitle
                )
                shareSheetTarget = null
                if (!ok) {
                    coroutineScope.launch { snackbarHostState.showSnackbar(strings.shareFailed) }
                }
            },
            onSharePdf = {
                isSharingFile = true
                coroutineScope.launch {
                    val ok = SummaryShareHelper.sharePdf(
                        context = context,
                        result = sharingTarget,
                        isRtl = isRtl,
                        chooserTitle = strings.shareChooserTitle
                    )
                    isSharingFile = false
                    shareSheetTarget = null
                    if (!ok) snackbarHostState.showSnackbar(strings.shareFailed)
                }
            },
            onShareImage = {
                isSharingFile = true
                coroutineScope.launch {
                    val ok = SummaryShareHelper.sharePng(
                        context = context,
                        result = sharingTarget,
                        isRtl = isRtl,
                        chooserTitle = strings.shareChooserTitle
                    )
                    isSharingFile = false
                    shareSheetTarget = null
                    if (!ok) snackbarHostState.showSnackbar(strings.shareFailed)
                }
            },
            onDismiss = {
                if (!isSharingFile) shareSheetTarget = null
            }
        )
    }

    // Gemini AI Read Aloud Modal Player Sheet
    if (showAudioSheet) {
        val playerTtsState by viewModel.ttsState.collectAsStateWithLifecycle()
        if (playerTtsState.isActive) {
            AudioPlayerSheet(
                ttsState = playerTtsState,
                onTogglePlayPause = { viewModel.toggleReadAloudPlayPause() },
                onStop = { viewModel.stopReadAloud() },
                onPrev = { viewModel.prevReadAloudChunk() },
                onNext = { viewModel.nextReadAloudChunk() },
                onSeekChunk = { viewModel.seekReadAloudChunk(it) },
                onSpeedChange = { viewModel.updateTtsSpeed(it) },
                onVoiceChange = { viewModel.updateTtsVoice(it) },
                onEngineChange = { viewModel.updateTtsEngine(it) },
                onRetry = { viewModel.retryReadAloud() },
                onDismiss = { showAudioSheet = false }
            )
        }
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.SUMMARIZE -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
    AppTab.VIDEOS -> if (selected) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary
    AppTab.WEB -> if (selected) Icons.Rounded.Public else Icons.Outlined.Public
    AppTab.LIBRARY -> if (selected) Icons.Rounded.Bookmarks else Icons.Outlined.Bookmarks
    AppTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
