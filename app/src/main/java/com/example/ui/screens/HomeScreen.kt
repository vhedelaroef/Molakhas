package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.automirrored.rounded.Subject
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ApiSettings
import com.example.data.model.AppLanguage
import com.example.data.model.DocumentChunk
import com.example.data.model.DocumentFormat
import com.example.data.model.OutputMode
import com.example.data.model.ParsedDocument
import com.example.data.model.PipelineProgress
import com.example.data.model.PipelineStage
import com.example.data.model.ScopeMode
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import com.example.data.parser.DocumentParser
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.components.OutputModeSelector
import com.example.ui.components.PipelineProgressCard
import com.example.ui.components.TargetSizeSelector
import com.example.ui.i18n.LocalAppStrings
import java.util.Locale

@Composable
fun HomeScreen(
    settings: ApiSettings,
    loadedDocuments: List<ParsedDocument>,
    activeDocumentIds: Set<String>,
    scopeMode: ScopeMode,
    selectedChunkIndices: Set<Int>,
    rangeStart: String,
    rangeEnd: String,
    selectedStyle: SummaryStyle,
    selectedLength: SummaryLength,
    outputMode: OutputMode,
    targetSizeUnit: TargetSizeUnit,
    targetSizeValue: String,
    customInstructions: String,
    pipelineProgress: PipelineProgress,
    errorMessage: String?,
    isBusy: Boolean,
    isDetectingChapters: Boolean,
    effectiveSelectedChunks: List<DocumentChunk>,
    onPickFile: () -> Unit,
    onPickImage: () -> Unit,
    onPasteText: (title: String, body: String) -> Unit,
    onOpenRecorder: () -> Unit = {},
    onLoadSample: (String) -> Unit,
    onToggleDocumentActive: (String) -> Unit,
    onRemoveDocument: (String) -> Unit,
    onClearDocument: () -> Unit,
    onRunOcrForDoc: (String) -> Unit,
    onDetectChaptersAi: (String) -> Unit,
    onScopeModeChange: (ScopeMode) -> Unit,
    onToggleChunk: (Int) -> Unit,
    onSelectAllChunks: () -> Unit,
    onClearSelectedChunks: () -> Unit,
    onSelectFirstNChunks: (Int) -> Unit,
    onRangeChange: (String, String) -> Unit,
    onStyleChange: (SummaryStyle) -> Unit,
    onLengthChange: (SummaryLength) -> Unit,
    onOutputModeChange: (OutputMode) -> Unit,
    onTargetSizeUnitChange: (TargetSizeUnit) -> Unit,
    onTargetSizeValueChange: (String) -> Unit,
    onCustomInstructionsChange: (String) -> Unit,
    onStartSummarize: () -> Unit,
    onCancelPipeline: () -> Unit,
    onDismissError: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdateNotebookPersona: (com.example.data.model.NotebookPersona) -> Unit = {},
    onOpenTranscript: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val activeDocuments = remember(loadedDocuments, activeDocumentIds) {
        loadedDocuments.filter { it.id in activeDocumentIds }
    }
    val singleDocument = activeDocuments.singleOrNull()
    var showPasteDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Hero Banner Card
            item {
                HeroBannerCard(
                    settings = settings,
                    onOpenSettings = onOpenSettingsSheet,
                    onUpdateLanguage = onUpdateLanguage
                )
            }

            // 2. Upload Action Bar + Instant Preview Samples
            item {
                UploadActionsCard(
                    hasDocument = loadedDocuments.isNotEmpty(),
                    enabled = !isBusy,
                    onPickFile = onPickFile,
                    onPickImage = onPickImage,
                    onOpenPaste = { showPasteDialog = true },
                    onOpenRecorder = onOpenRecorder,
                    onLoadSample = onLoadSample
                )
            }

            // 3. Active Pipeline Progress (Extracting / OCR / Summarizing / Merging)
            if (isBusy || pipelineProgress.stage == PipelineStage.OCR_PROCESSING) {
                item {
                    PipelineProgressCard(
                        progress = pipelineProgress,
                        onCancel = onCancelPipeline
                    )
                }
            }

            // 4. Error / Rate-Limit Banner
            if (!errorMessage.isNullOrBlank()) {
                item {
                    ErrorAlertBanner(
                        message = errorMessage,
                        onDismiss = onDismissError,
                        onOpenSettings = onOpenSettingsSheet
                    )
                }
            }

            // 5. Loaded Documents Card (1 or multiple books/image sets with selection checkboxes)
            if (loadedDocuments.isNotEmpty()) {
                item {
                    LoadedDocumentsCard(
                        loadedDocuments = loadedDocuments,
                        activeDocumentIds = activeDocumentIds,
                        enabled = !isBusy,
                        onToggleActive = onToggleDocumentActive,
                        onRemoveDoc = onRemoveDocument,
                        onClearAll = onClearDocument,
                        onRunOcrForDoc = onRunOcrForDoc
                    )
                }

                // 5b. Full-text transcript (النص الكامل) — extract complete book text without AI summarization
                if (activeDocuments.any { it.chunks.isNotEmpty() }) {
                    item(key = "home_full_transcript") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = strings.extra.transcriptCreateFromHome,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Text(
                                    text = strings.extra.transcriptCreateFromHomeDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = onOpenTranscript,
                                    enabled = !isBusy,
                                    modifier = Modifier.fillMaxWidth().testTag("home_open_transcript_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Subject,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.extra.transcriptTitle, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                // 6. Scope Selector (Single book: Full / Chapters / Range + AI Chapter Detection; Multi-book: combined card)
                if (singleDocument != null && (singleDocument.chunks.isNotEmpty() || singleDocument.totalPages > 0)) {
                    item {
                        ScopeSelectorCard(
                            document = singleDocument,
                            scopeMode = scopeMode,
                            selectedChunkIndices = selectedChunkIndices,
                            rangeStart = rangeStart,
                            rangeEnd = rangeEnd,
                            effectiveChunks = effectiveSelectedChunks,
                            maxChunkWords = settings.maxChunkWords,
                            isBusy = isBusy,
                            isDetectingChapters = isDetectingChapters,
                            onDetectChaptersAi = { onDetectChaptersAi(singleDocument.id) },
                            onScopeModeChange = onScopeModeChange,
                            onToggleChunk = onToggleChunk,
                            onSelectAll = onSelectAllChunks,
                            onClearAll = onClearSelectedChunks,
                            onSelectFirstN = onSelectFirstNChunks,
                            onRangeChange = onRangeChange
                        )
                    }
                } else if (activeDocuments.size >= 2) {
                    item {
                        MultiBookCombinedCard(
                            activeDocuments = activeDocuments,
                            effectiveChunks = effectiveSelectedChunks,
                            maxChunkWords = settings.maxChunkWords
                        )
                    }
                }
            }

            // 7. Summary Styles & Custom Instructions
            item {
                StyleConfiguratorCard(
                    selectedStyle = selectedStyle,
                    selectedLength = selectedLength,
                    outputMode = outputMode,
                    targetSizeUnit = targetSizeUnit,
                    targetSizeValue = targetSizeValue,
                    customInstructions = customInstructions,
                    onStyleChange = onStyleChange,
                    onLengthChange = onLengthChange,
                    onOutputModeChange = onOutputModeChange,
                    onTargetSizeUnitChange = onTargetSizeUnitChange,
                    onTargetSizeValueChange = onTargetSizeValueChange,
                    onCustomInstructionsChange = onCustomInstructionsChange
                )
            }

            // 7b. NotebookLM Persona & Tone Studio
            item(key = "home_notebook_persona") {
                val isArabic = com.example.ui.i18n.LocalAppLanguage.current.usesArabicUi
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, com.example.ui.theme.LuxuryTokens.subtleBorderBrush)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isArabic) "شخصية وأسلوب الاستوديو (NotebookLM)" else "NotebookLM Studio Persona",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            com.example.ui.theme.NeonGlowBadge(
                                label = "${AppLanguage.entries.size} " + if (isArabic) "لغة" else "langs",
                                accent = com.example.ui.theme.neonGoldAccent()
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            com.example.data.model.NotebookPersona.entries.forEach { persona ->
                                val isSelected = settings.notebookPersona == persona
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onUpdateNotebookPersona(persona) },
                                    label = {
                                        Text(
                                            text = if (isArabic) persona.labelAr else persona.labelEn,
                                            maxLines = 1,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 8. Primary Summarize CTA
            item {
                val canSummarize = activeDocuments.isNotEmpty() && effectiveSelectedChunks.isNotEmpty() && !isBusy
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            brush = if (canSummarize) {
                                com.example.ui.theme.LuxuryTokens.neonCtaBrush
                            } else {
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceContainerHigh,
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                )
                            }
                        )
                ) {
                    Button(
                        onClick = {
                            if (!settings.hasValidKeyOrLocal) {
                                onOpenSettingsSheet()
                            } else {
                                onStartSummarize()
                            }
                        },
                        enabled = canSummarize,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("start_summarize_button"),
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = Color.Transparent,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = when {
                                loadedDocuments.isEmpty() -> strings.ctaUploadFirst
                                activeDocuments.isEmpty() -> strings.ctaSelectBook
                                !settings.hasValidKeyOrLocal -> strings.ctaSetApiKey
                                effectiveSelectedChunks.isEmpty() -> strings.ctaSelectChapterOrOcr
                                activeDocuments.size >= 2 -> when (outputMode) {
                                    OutputMode.EXPAND -> strings.ctaExpandMultiBooks(activeDocuments.size, effectiveSelectedChunks.size)
                                    OutputMode.BALANCED -> if (com.example.ui.i18n.LocalAppLanguage.current.usesArabicUi) {
                                        "ابدأ التحليل الشامل لـ ${activeDocuments.size} كتب (${effectiveSelectedChunks.size} جزء)"
                                    } else {
                                        "Analyze ${activeDocuments.size} books (${effectiveSelectedChunks.size} parts)"
                                    }
                                    OutputMode.SUMMARIZE -> strings.ctaSummarizeMultiBooks(activeDocuments.size, effectiveSelectedChunks.size)
                                }
                                effectiveSelectedChunks.size > 1 -> when (outputMode) {
                                    OutputMode.EXPAND -> strings.ctaExpandParts(effectiveSelectedChunks.size)
                                    OutputMode.BALANCED -> if (com.example.ui.i18n.LocalAppLanguage.current.usesArabicUi) {
                                        "ابدأ التحليل الشامل (${effectiveSelectedChunks.size} أجزاء)"
                                    } else {
                                        "Start balanced analysis (${effectiveSelectedChunks.size} parts)"
                                    }
                                    OutputMode.SUMMARIZE -> strings.ctaSummarizeParts(effectiveSelectedChunks.size)
                                }
                                outputMode == OutputMode.EXPAND -> strings.ctaExpandNow
                                outputMode == OutputMode.BALANCED -> if (com.example.ui.i18n.LocalAppLanguage.current.usesArabicUi) {
                                    "ابدأ التحليل الشامل الآن"
                                } else {
                                    "Start Balanced Analysis"
                                }
                                else -> strings.startSummarizeLabel
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showPasteDialog) {
        PasteTextDialog(
            onDismiss = { showPasteDialog = false },
            onConfirm = { title, body ->
                showPasteDialog = false
                onPasteText(title, body)
            }
        )
    }
}

@Composable
private fun HeroBannerCard(
    settings: ApiSettings,
    onOpenSettings: () -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit
) {
    val strings = LocalAppStrings.current
    var showLangMenu by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 4.dp,
        border = BorderStroke(1.2.dp, com.example.ui.theme.LuxuryTokens.neonBorderBrush)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(192.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_library_1797611170585),
                contentDescription = stringResource(id = R.string.cd_hero_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Luxury multi-stop scrim with warm champagne ambient sheen
            val scrimBase = MaterialTheme.colorScheme.surfaceContainerLow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                scrimBase.copy(alpha = 0.20f),
                                scrimBase.copy(alpha = 0.78f),
                                scrimBase.copy(alpha = 0.96f)
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                Color.Transparent,
                                scrimBase.copy(alpha = 0.45f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (settings.hasValidKeyOrLocal) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                        },
                        modifier = Modifier
                            .clickable(onClick = onOpenSettings)
                            .testTag("hero_provider_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(id = R.string.cd_settings),
                                tint = if (settings.hasValidKeyOrLocal) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    !settings.activeProvider.requiresApiKey -> "${strings.providerName(settings.activeProvider)} • ${strings.noKeyBadge}"
                                    settings.hasValidKeyOrLocal -> "${strings.providerName(settings.activeProvider)} • ${strings.readyBadge}"
                                    else -> strings.addKeyPromptBadge
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (settings.hasValidKeyOrLocal) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { showLangMenu = true }
                                .testTag("hero_language_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = strings.languageSectionTitle,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = settings.appLanguage.code.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (showLangMenu) {
                            LanguagePickerSheet(
                                selectedLanguage = settings.appLanguage,
                                onSelectLanguage = onUpdateLanguage,
                                onDismiss = { showLangMenu = false }
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = "v${com.example.BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.heroTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.heroSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(0.84f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun UploadActionsCard(
    hasDocument: Boolean,
    enabled: Boolean,
    onPickFile: () -> Unit,
    onPickImage: () -> Unit,
    onOpenPaste: () -> Unit,
    onOpenRecorder: () -> Unit,
    onLoadSample: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Primary File Upload Tile
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pick_file_button")
                .clickable(enabled = enabled, onClick = onPickFile),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                width = 1.5.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (hasDocument) 0.35f else 0.7f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = stringResource(id = R.string.cd_pick_file),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasDocument) strings.uploadAnotherBookTitle else strings.uploadBookTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.uploadFormatsHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Secondary Actions: OCR Image & Paste Direct Text
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onPickImage,
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("pick_image_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = stringResource(id = R.string.cd_pick_image),
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.pickImagesLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            OutlinedButton(
                onClick = onOpenPaste,
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("paste_text_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.pasteTextLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        OutlinedButton(
            onClick = onOpenRecorder,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("lecture_recorder_button"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Rounded.Mic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.extra.recorderTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        // Quick clearly-labeled demo books for instant preview testing (no upload required)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = strings.trySampleLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                com.example.data.parser.SampleDocuments.books.forEach { sample ->
                    FilterChip(
                        selected = false,
                        enabled = enabled,
                        onClick = { onLoadSample(sample.id) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(strings.sampleBookLabel(sample.id, sample.shortLabel), maxLines = 1) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("load_sample_${sample.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadedDocumentsCard(
    loadedDocuments: List<ParsedDocument>,
    activeDocumentIds: Set<String>,
    enabled: Boolean,
    onToggleActive: (String) -> Unit,
    onRemoveDoc: (String) -> Unit,
    onClearAll: () -> Unit,
    onRunOcrForDoc: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val activeCount = loadedDocuments.count { it.id in activeDocumentIds }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (loadedDocuments.size == 1) strings.addedBookTitle else strings.addedBooksTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (loadedDocuments.size == 1) {
                            strings.addMoreBooksHint
                        } else {
                            strings.activeBooksCount(activeCount, loadedDocuments.size)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onClearAll,
                    enabled = enabled,
                    modifier = Modifier.testTag("clear_document_button")
                ) {
                    Text(strings.clearAll, color = MaterialTheme.colorScheme.error)
                }
            }

            loadedDocuments.forEach { doc ->
                val isActive = doc.id in activeDocumentIds
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = enabled) { onToggleActive(doc.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isActive,
                                onCheckedChange = { if (enabled) onToggleActive(doc.id) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("toggle_doc_${doc.id.take(6)}")
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Icon(
                                    imageVector = when (doc.format) {
                                        DocumentFormat.PDF -> Icons.AutoMirrored.Rounded.MenuBook
                                        DocumentFormat.IMAGE -> Icons.Rounded.DocumentScanner
                                        else -> Icons.Rounded.Description
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${strings.formatLabel(doc.format)} • ${DocumentParser.formatBytes(doc.fileSizeBytes)}" +
                                        if (doc.hasTocFromFile) " • ${strings.tocReadyBadge}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onRemoveDoc(doc.id) },
                                enabled = enabled,
                                modifier = Modifier.testTag("remove_doc_${doc.id.take(6)}")
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "${strings.remove} ${doc.title}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Compact stats row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (doc.totalPages > 0) {
                                MiniStatChip(
                                    if (doc.format == DocumentFormat.IMAGE) strings.statImages else strings.statPages,
                                    "${doc.totalPages}",
                                    Modifier.weight(1f)
                                )
                            }
                            MiniStatChip(strings.statParts, "${doc.chunks.size}", Modifier.weight(1f))
                            MiniStatChip(strings.statWords, formatCompactNumber(doc.totalWords), Modifier.weight(1f))
                            MiniStatChip(strings.statTokens, formatCompactNumber(doc.totalEstimatedTokens), Modifier.weight(1f))
                        }

                        // OCR Report
                        if (doc.ocrAttempted && doc.ocrTotalAttempted > 0) {
                            val failPct = doc.ocrFailurePercent
                            val isHighFail = failPct >= 40
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isHighFail) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                                }
                            ) {
                                Text(
                                    text = strings.ocrResultLabel(doc.ocrTotalAttempted - doc.ocrFailedCount, doc.ocrTotalAttempted, failPct),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (isHighFail) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        // Technical warnings
                        if (doc.warnings.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                doc.warnings.forEach { warning ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.68f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(9.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = warning,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Vision OCR button per doc (supports multiple images or scanned PDF pages)
                        if (doc.scannedPageIndices.isNotEmpty() && doc.allSourceUris.isNotEmpty()) {
                            Button(
                                onClick = { onRunOcrForDoc(doc.id) },
                                enabled = enabled,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("run_ocr_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                )
                            ) {
                                Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        doc.format == DocumentFormat.IMAGE && doc.allSourceUris.size > 1 ->
                                            strings.ocrImagesBtn(doc.scannedPageIndices.size)
                                        doc.format == DocumentFormat.IMAGE ->
                                            strings.ocrSingleImageBtn
                                        else ->
                                            strings.ocrPdfPagesBtn(doc.scannedPageIndices.size)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiBookCombinedCard(
    activeDocuments: List<ParsedDocument>,
    effectiveChunks: List<DocumentChunk>,
    maxChunkWords: Int
) {
    val strings = LocalAppStrings.current
    val totalWords = effectiveChunks.sumOf { it.wordCount }
    val totalTokens = effectiveChunks.sumOf { it.estimatedTokens }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = strings.multiBookModeTitle(activeDocuments.size),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = strings.multiBookModeDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.totalSummaryStats(effectiveChunks.size, formatCompactNumber(totalWords), formatCompactNumber(totalTokens)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = if (effectiveChunks.size > 1 || totalWords > maxChunkWords) "Map-Reduce" else strings.directRequestBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ScopeSelectorCard(
    document: ParsedDocument,
    scopeMode: ScopeMode,
    selectedChunkIndices: Set<Int>,
    rangeStart: String,
    rangeEnd: String,
    effectiveChunks: List<DocumentChunk>,
    maxChunkWords: Int,
    isBusy: Boolean,
    isDetectingChapters: Boolean,
    onDetectChaptersAi: () -> Unit,
    onScopeModeChange: (ScopeMode) -> Unit,
    onToggleChunk: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onSelectFirstN: (Int) -> Unit,
    onRangeChange: (String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val selectedWords = effectiveChunks.sumOf { it.wordCount }
    val selectedTokens = effectiveChunks.sumOf { it.estimatedTokens }
    val willMapReduce = effectiveChunks.size > 1 || selectedWords > maxChunkWords
    var customChapterCount by remember(document.id) { mutableStateOf("") }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.scopeSectionTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // AI Chapter Detection Button
            OutlinedButton(
                onClick = onDetectChaptersAi,
                enabled = !isBusy && !isDetectingChapters && (document.chunks.isNotEmpty() || document.pageTexts.isNotEmpty()),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("detect_chapters_ai_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
            ) {
                if (isDetectingChapters) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.detectingChaptersBtn)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.detectChaptersBtn)
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ScopeMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = scopeMode == mode,
                        onClick = { onScopeModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = ScopeMode.entries.size
                        ),
                        modifier = Modifier.testTag("scope_mode_${mode.name.lowercase()}")
                    ) {
                        Text(strings.scopeModeTitle(mode), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            AnimatedVisibility(visible = scopeMode == ScopeMode.CHAPTERS) {
                val chapterPresets = remember(document.chunks.size) {
                    listOf(1, 2, 3, 5, 10).filter { it < document.chunks.size }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            strings.pickChaptersCount(selectedChunkIndices.size, document.chunks.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row {
                            TextButton(onClick = onSelectAll) {
                                Text(strings.selectAll, style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(onClick = onClearAll) {
                                Text(strings.cancel, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    // Quick "first N chapters" picker
                    if (document.chunks.size > 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                strings.quickFirstChapters,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (chapterPresets.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    chapterPresets.forEach { count ->
                                        val isMatch = selectedChunkIndices == (1..count).toSet()
                                        FilterChip(
                                            selected = isMatch,
                                            onClick = { onSelectFirstN(count) },
                                            label = { Text(strings.firstNLabel(count)) },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("first_n_chapters_$count"),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = customChapterCount,
                                    onValueChange = { customChapterCount = it.filter(Char::isDigit).take(4) },
                                    label = { Text(strings.chapterCountFromStart(document.chunks.size)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("custom_chapter_count_input")
                                )
                                Button(
                                    onClick = {
                                        val n = customChapterCount.toIntOrNull() ?: return@Button
                                        if (n > 0) onSelectFirstN(n)
                                    },
                                    enabled = (customChapterCount.toIntOrNull() ?: 0) > 0,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("apply_chapter_count_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(strings.apply)
                                }
                            }
                        }
                    }

                    document.chunks.forEach { chunk ->
                        val checked = selectedChunkIndices.contains(chunk.index)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleChunk(chunk.index) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (checked) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { onToggleChunk(chunk.index) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${chunk.index}. ${chunk.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val pageLabel = if (chunk.startPage != null && chunk.endPage != null) {
                                        "${strings.pageShortPrefix} ${chunk.startPage}–${chunk.endPage} • "
                                    } else ""
                                    Text(
                                        text = "${pageLabel}${chunk.wordCount} ${strings.wordsUnitShort} • ≈${chunk.estimatedTokens} ${strings.tokensUnitShort}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = scopeMode == ScopeMode.RANGE) {
                val isPdfPages = document.format == DocumentFormat.PDF && document.pageTexts.isNotEmpty()
                val maxNum = if (isPdfPages) document.totalPages else document.chunks.size
                val presets = remember(isPdfPages, maxNum) {
                    val base = if (isPdfPages) listOf(5, 10, 20, 50, 100) else listOf(1, 2, 3, 5, 10)
                    base.filter { it in 1 until maxNum }
                }
                val sRaw = rangeStart.toIntOrNull() ?: 1
                val eRaw = rangeEnd.toIntOrNull() ?: sRaw
                val lo = minOf(sRaw, eRaw).coerceIn(1, maxNum.coerceAtLeast(1))
                val hi = maxOf(sRaw, eRaw).coerceIn(lo, maxNum.coerceAtLeast(1))
                val spanCount = (hi - lo + 1).coerceAtLeast(0)

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPdfPages) {
                                strings.pageRangeHint(maxNum)
                            } else {
                                strings.chunkRangeHint(maxNum)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = if (isPdfPages) strings.pageSpanBadge(spanCount) else strings.chunkSpanBadge(spanCount),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (presets.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.quickLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            presets.forEach { count ->
                                val selected = lo == 1 && hi == count
                                FilterChip(
                                    selected = selected,
                                    onClick = { onRangeChange("1", count.toString()) },
                                    label = {
                                        Text(if (isPdfPages) strings.firstNPagesLabel(count) else strings.firstNLabel(count))
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("range_preset_$count"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = rangeStart,
                            onValueChange = { onRangeChange(it.filter(Char::isDigit).take(5), rangeEnd) },
                            label = { Text(if (isPdfPages) strings.fromPageLabel else strings.fromChunkLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("range_start_input")
                        )
                        OutlinedTextField(
                            value = rangeEnd,
                            onValueChange = { onRangeChange(rangeStart, it.filter(Char::isDigit).take(5)) },
                            label = { Text(if (isPdfPages) strings.toPageLabel else strings.toChunkLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("range_end_input")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.selectedSummaryStats(effectiveChunks.size, formatCompactNumber(selectedWords), formatCompactNumber(selectedTokens)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (willMapReduce) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Text(
                        text = if (willMapReduce) "Map-Reduce" else strings.directRequestBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (willMapReduce) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StyleConfiguratorCard(
    selectedStyle: SummaryStyle,
    selectedLength: SummaryLength,
    outputMode: OutputMode,
    targetSizeUnit: TargetSizeUnit,
    targetSizeValue: String,
    customInstructions: String,
    onStyleChange: (SummaryStyle) -> Unit,
    onLengthChange: (SummaryLength) -> Unit,
    onOutputModeChange: (OutputMode) -> Unit,
    onTargetSizeUnitChange: (TargetSizeUnit) -> Unit,
    onTargetSizeValueChange: (String) -> Unit,
    onCustomInstructionsChange: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val isArabic = com.example.ui.i18n.LocalAppLanguage.current.usesArabicUi
    val modeBorderColor = when (outputMode) {
        OutputMode.EXPAND -> com.example.ui.theme.neonVioletAccent().copy(alpha = 0.65f)
        OutputMode.BALANCED -> com.example.ui.theme.neonCyanAccent().copy(alpha = 0.55f)
        OutputMode.SUMMARIZE -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(if (outputMode == OutputMode.SUMMARIZE) 1.dp else 1.2.dp, modeBorderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutputModeSelector(
                selectedMode = outputMode,
                onModeChange = onOutputModeChange,
                tagPrefix = "home_output_mode"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = strings.styleSectionTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryStyle.entries.forEach { style ->
                    val isSelected = style == selectedStyle
                    FilterChip(
                        selected = isSelected,
                        onClick = { onStyleChange(style) },
                        leadingIcon = {
                            Icon(
                                imageVector = styleIcon(style),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text(strings.styleShortTitle(style)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("style_chip_${style.name.lowercase()}")
                    )
                }
            }

            val rawStyleDesc = strings.styleDesc(selectedStyle)
            val modeAwareStyleDesc = when {
                outputMode == OutputMode.EXPAND && isArabic ->
                    rawStyleDesc
                        .replace("ملخص مقروء", "شرح موسّع مقروء")
                        .replace("تلخيص شامل", "توسيع وتفصيل شامل")
                        .replace("خلاصة حادة", "تفصيل منظم")
                        .replace("ملخص", "شرح موسّع")
                        .replace("تلخيص", "توسيع")
                outputMode == OutputMode.EXPAND && !isArabic ->
                    rawStyleDesc
                        .replace("Summary", "Expanded analysis")
                        .replace("summary", "expanded analysis")
                        .replace("Summarize", "Expand")
                        .replace("summarize", "expand")
                else -> rawStyleDesc
            }
            Text(
                text = modeAwareStyleDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Summary / Expansion Length Selector
            val hasCustomTarget = targetSizeUnit != TargetSizeUnit.AUTO &&
                (targetSizeValue.toIntOrNull() ?: 0) > 0
            val scaleRowLabel = when (outputMode) {
                OutputMode.EXPAND -> when {
                    hasCustomTarget -> if (isArabic) "التوسيع (تلقائي):" else "Expansion (Auto):"
                    else -> if (isArabic) "التوسيع:" else "Expansion:"
                }
                OutputMode.BALANCED -> when {
                    hasCustomTarget -> if (isArabic) "التغطية (تلقائي):" else "Coverage (Auto):"
                    else -> if (isArabic) "التغطية:" else "Coverage:"
                }
                OutputMode.SUMMARIZE -> if (hasCustomTarget) strings.lengthAutoLabel else strings.lengthLabel
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    scaleRowLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SummaryLength.entries.forEach { length ->
                    val sel = length == selectedLength && !hasCustomTarget
                    val chipText = when (outputMode) {
                        OutputMode.EXPAND -> when (length) {
                            SummaryLength.SHORT -> if (isArabic) "خفيف" else "Light"
                            SummaryLength.MEDIUM -> if (isArabic) "موسّع" else "Extended"
                            SummaryLength.DETAILED -> if (isArabic) "معمّق" else "Deep"
                        }
                        OutputMode.BALANCED -> when (length) {
                            SummaryLength.SHORT -> if (isArabic) "مركّز" else "Focused"
                            SummaryLength.MEDIUM -> if (isArabic) "متوازن" else "Balanced"
                            SummaryLength.DETAILED -> if (isArabic) "كامل" else "Full"
                        }
                        OutputMode.SUMMARIZE -> strings.lengthTitle(length)
                    }
                    FilterChip(
                        selected = sel,
                        onClick = {
                            if (hasCustomTarget) {
                                onTargetSizeUnitChange(TargetSizeUnit.AUTO)
                            }
                            onLengthChange(length)
                        },
                        label = { Text(chipText, maxLines = 1) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            TargetSizeSelector(
                selectedStyle = selectedStyle,
                selectedUnit = targetSizeUnit,
                valueText = targetSizeValue,
                onUnitChange = onTargetSizeUnitChange,
                onValueChange = onTargetSizeValueChange,
                outputMode = outputMode,
                tagPrefix = "home_target_size"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Custom Instructions
            OutlinedTextField(
                value = customInstructions,
                onValueChange = onCustomInstructionsChange,
                label = { Text(strings.customInstructionsLabel) },
                placeholder = {
                    Text(
                        when (outputMode) {
                            OutputMode.EXPAND -> if (isArabic) {
                                "مثال: توسّع في الشرح والأمثلة والتطبيقات العملية..."
                            } else {
                                "e.g. Expand explanations, examples, and practical applications..."
                            }
                            else -> strings.customInstructionsPlaceholder
                        }
                    )
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_instructions_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )
        }
    }
}

@Composable
private fun ErrorAlertBanner(
    message: String,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var copied by remember(message) { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val report = "[${strings.appName} v${com.example.BuildConfig.VERSION_NAME}]\n$message"
                        cb.setPrimaryClip(android.content.ClipData.newPlainText("Mulakhis Error", report))
                        copied = true
                    },
                    modifier = Modifier.testTag("copy_error_button")
                ) {
                    Text(
                        if (copied) strings.copiedShort else strings.copyError,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(strings.close, color = MaterialTheme.colorScheme.onErrorContainer)
                }
                TextButton(onClick = onOpenSettings) {
                    Text(
                        strings.apiSettings,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PasteTextDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(strings.pasteDialogTitle, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.pasteDialogTitleField) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(strings.pasteDialogBodyField) },
                    placeholder = { Text(strings.pasteDialogBodyPlaceholder) },
                    minLines = 5,
                    maxLines = 9,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paste_dialog_body_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title.trim(), body.trim()) },
                enabled = body.isNotBlank(),
                modifier = Modifier.testTag("paste_dialog_confirm_button")
            ) {
                Text(strings.pasteDialogConfirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

fun styleIcon(style: SummaryStyle): ImageVector = when (style) {
    SummaryStyle.BULLET_POINTS -> Icons.AutoMirrored.Rounded.FormatListBulleted
    SummaryStyle.NARRATIVE -> Icons.AutoMirrored.Rounded.Subject
    SummaryStyle.DETAILED_BY_CHAPTER -> Icons.Rounded.Psychology
    SummaryStyle.MIND_MAP -> Icons.Rounded.AccountTree
    SummaryStyle.QA_REVIEW -> Icons.Rounded.Quiz
}

private fun formatCompactNumber(n: Int): String = when {
    n >= 1_000_000 -> String.format(Locale.US, "%.1fM", n / 1_000_000f)
    n >= 10_000 -> String.format(Locale.US, "%.1fK", n / 1_000f)
    else -> n.toString()
}
