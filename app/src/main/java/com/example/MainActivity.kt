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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.configureAppCheck
import com.example.data.ai.isFirebaseInitialized
import com.example.data.cloud.CloudSummaryRepository
import com.example.data.export.SummaryExporter
import com.example.data.export.SummaryShareHelper
import com.example.data.local.ApiSettingsStore
import com.example.data.local.AuthSessionStore
import com.example.data.model.ActiveSummaryResult
import com.example.data.model.AppTab
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.ui.MulakhisViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.SessionRestoringScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.isGoogleSignInConfigured
import com.example.ui.components.AiChatBotSheet
import com.example.ui.components.AudioPlayerSheet
import com.example.ui.components.ChatBottomSheet
import com.example.ui.components.SettingsContent
import com.example.ui.components.ShareSummarySheet
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.screens.WebScreen
import com.example.ui.theme.MulakhisTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run with launch intent before any UI, ViewModel, or Firebase AI/Firestore operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            val isFirebaseReady = remember { isFirebaseInitialized(applicationContext) }
            val hasGoogleSignIn = remember(isFirebaseReady) {
                isFirebaseReady && isGoogleSignInConfigured(applicationContext)
            }
            var localModeEnabled by rememberSaveable { mutableStateOf(false) }
            val authFlow = remember(isFirebaseReady) {
                if (isFirebaseReady) Firebase.auth.authStateFlow() else flowOf(null)
            }
            val currentUser by authFlow.collectAsStateWithLifecycle(
                initialValue = if (isFirebaseReady) Firebase.auth.currentUser else null
            )
            val settingsStore = remember { ApiSettingsStore(applicationContext) }
            val authSessionStore = remember { AuthSessionStore(applicationContext) }
            val initialSavedSession = remember { authSessionStore.load() }
            var isRestoringSession by remember {
                mutableStateOf(
                    hasGoogleSignIn &&
                        Firebase.auth.currentUser == null &&
                        initialSavedSession.hasRestorableSession
                )
            }
            val ioScope = androidx.compose.runtime.rememberCoroutineScope()
            var loggedOutSettings by remember {
                mutableStateOf(com.example.data.model.ApiSettings())
            }

            // Always persist valid FirebaseUser metadata to AuthSessionStore so subsequent launches remember the user.
            LaunchedEffect(currentUser?.uid) {
                val active = currentUser
                if (active != null) {
                    isRestoringSession = false
                    withContext(Dispatchers.IO) {
                        authSessionStore.saveSignedInUser(active)
                    }
                }
            }

            LaunchedEffect(isFirebaseReady) {
                val loaded = withContext(Dispatchers.IO) { settingsStore.load() }
                loggedOutSettings = loaded
                androidx.compose.runtime.withFrameNanos { }

                if (hasGoogleSignIn && Firebase.auth.currentUser == null) {
                    if (initialSavedSession.hasRestorableSession) {
                        // Give Firebase Auth disk persistence a brief window to emit the cached user before Credential Manager
                        val hydratedUser = withTimeoutOrNull(750L) {
                            authFlow.firstOrNull { it != null }
                        }
                        if (hydratedUser == null && !authSessionStore.wasExplicitlySignedOut()) {
                            attemptAutoSignIn(this@MainActivity)
                        }
                    } else if (!initialSavedSession.explicitlySignedOut) {
                        kotlinx.coroutines.delay(250)
                        if (Firebase.auth.currentUser == null) {
                            attemptAutoSignIn(this@MainActivity)
                        }
                    }
                }
                isRestoringSession = false
            }

            if (currentUser == null && !(localModeEnabled && !hasGoogleSignIn)) {
                val readingTheme = loggedOutSettings.formatConfig.readingTheme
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
                    language = loggedOutSettings.appLanguage,
                    readingTheme = readingTheme,
                    fontOption = loggedOutSettings.formatConfig.fontOption,
                    appFontScale = loggedOutSettings.formatConfig.appFontScale
                ) {
                    if (isRestoringSession) {
                        SessionRestoringScreen(
                            savedDisplayName = initialSavedSession.displayName,
                            savedEmail = initialSavedSession.email,
                            onManualSignInFallback = { isRestoringSession = false }
                        )
                    } else {
                        AuthScreen(
                            selectedLanguage = loggedOutSettings.appLanguage,
                            onSelectLanguage = { newLang ->
                                val updated = loggedOutSettings.copy(appLanguage = newLang)
                                loggedOutSettings = updated
                                ioScope.launch(Dispatchers.IO) {
                                    settingsStore.save(updated)
                                }
                            },
                            rememberedEmail = if (!initialSavedSession.explicitlySignedOut) initialSavedSession.email else "",
                            onContinueWithoutCloud = if (!hasGoogleSignIn) {
                                { localModeEnabled = true }
                            } else {
                                null
                            }
                        )
                    }
                }
            } else {
                val activeUser = currentUser
                val sessionKey = activeUser?.uid ?: "local_user"
                key(sessionKey) {
                    val viewModel: MulakhisViewModel = viewModel(
                        key = sessionKey,
                        factory = viewModelFactory {
                            initializer {
                                val repo = if (activeUser != null && isFirebaseReady) {
                                    val db = FirebaseFirestore.getInstance(
                                        applicationContext.getString(R.string.firestore_database_id)
                                    )
                                    CloudSummaryRepository(db)
                                } else {
                                    null
                                }
                                MulakhisViewModel(
                                    appContext = applicationContext,
                                    cloudRepo = repo,
                                    currentUserId = sessionKey
                                )
                            }
                        }
                    )
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(state.settings) {
                        loggedOutSettings = state.settings
                    }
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
                                currentUser = activeUser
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
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MulakhisApp(
    viewModel: MulakhisViewModel,
    currentUser: FirebaseUser?
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedSummaries by viewModel.savedSummaries.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    // Pending content to write for SAF export or Share sheet
    var pendingExportText by remember { mutableStateOf("") }
    var pendingExportResult by remember { mutableStateOf<ActiveSummaryResult?>(null) }
    var shareSheetTarget by remember { mutableStateOf<ActiveSummaryResult?>(null) }
    var isSharingFile by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }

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
                        text = { Text(strings.aiChat.openAssistantFab) },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.testTag("open_ai_chat_fab")
                    )
                }
            },
            bottomBar = {
                if (!useRail && state.activeResult == null) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 0.dp
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = state.activeTab == tab
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected) 1.12f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "nav_icon_scale"
                                )
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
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
                        ttsState = ttsState,
                        onReadAloud = {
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
                    AnimatedContent(
                        targetState = state.activeTab,
                        transitionSpec = {
                            fadeIn(tween(130)).togetherWith(fadeOut(tween(100)))
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "tab_content_transition"
                    ) { currentTab ->
                    when (currentTab) {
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

                        AppTab.LIBRARY -> LibraryScreen(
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
                            onGoToSummarize = { viewModel.selectTab(AppTab.SUMMARIZE) },
                            modifier = Modifier.fillMaxSize()
                        )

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
                                    onTestConnection = { viewModel.testConnection() },
                                    onClearAllKeys = { viewModel.clearAllApiKeys() },
                                    userEmail = currentUser?.email,
                                    userDisplayName = currentUser?.displayName,
                                    cloudSyncState = cloudSyncState,
                                    onSyncCloudNow = { viewModel.syncCloudNow() },
                                    onSignOut = { viewModel.signOut(context) },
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
                onTestConnection = { viewModel.testConnection() },
                onClearAllKeys = { viewModel.clearAllApiKeys() },
                userEmail = currentUser?.email,
                userDisplayName = currentUser?.displayName,
                cloudSyncState = cloudSyncState,
                onSyncCloudNow = { viewModel.syncCloudNow() },
                onSignOut = { viewModel.signOut(context) },
                showHeader = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 32.dp)
            )
        }
    }

    // Standalone Gemini AI Chatbot Sheet (Talk + Live Web Search)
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
            onCopyMessage = { msgText ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Gemini AI Chat", msgText))
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(strings.copiedOk)
                }
            },
            onClearChat = { viewModel.clearAiChat() },
            onDeepResearchTopic = { topic -> viewModel.deepResearchFromChat(topic) },
            onDismiss = { viewModel.closeAiChat() }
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
    if (showAudioSheet && ttsState.isActive) {
        AudioPlayerSheet(
            ttsState = ttsState,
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

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.SUMMARIZE -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
    AppTab.VIDEOS -> if (selected) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary
    AppTab.WEB -> if (selected) Icons.Rounded.Public else Icons.Outlined.Public
    AppTab.LIBRARY -> if (selected) Icons.Rounded.Bookmarks else Icons.Outlined.Bookmarks
    AppTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
