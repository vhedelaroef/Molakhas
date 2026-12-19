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
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import com.example.data.model.DocumentChunk
import com.example.data.model.DocumentFormat
import com.example.data.model.ParsedDocument
import com.example.data.model.PipelineProgress
import com.example.data.model.PipelineStage
import com.example.data.model.ScopeMode
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import com.example.data.parser.DocumentParser
import com.example.ui.components.PipelineProgressCard
import com.example.ui.components.TargetSizeSelector

@Composable
fun HomeScreen(
    settings: ApiSettings,
    document: ParsedDocument?,
    scopeMode: ScopeMode,
    selectedChunkIndices: Set<Int>,
    rangeStart: String,
    rangeEnd: String,
    selectedStyle: SummaryStyle,
    selectedLength: SummaryLength,
    targetSizeUnit: TargetSizeUnit,
    targetSizeValue: String,
    customInstructions: String,
    pipelineProgress: PipelineProgress,
    errorMessage: String?,
    isBusy: Boolean,
    effectiveSelectedChunks: List<DocumentChunk>,
    onPickFile: () -> Unit,
    onPickImage: () -> Unit,
    onPasteText: (title: String, body: String) -> Unit,
    onLoadSample: (String) -> Unit,
    onClearDocument: () -> Unit,
    onRunOcr: () -> Unit,
    onScopeModeChange: (ScopeMode) -> Unit,
    onToggleChunk: (Int) -> Unit,
    onSelectAllChunks: () -> Unit,
    onClearSelectedChunks: () -> Unit,
    onSelectFirstNChunks: (Int) -> Unit,
    onRangeChange: (String, String) -> Unit,
    onStyleChange: (SummaryStyle) -> Unit,
    onLengthChange: (SummaryLength) -> Unit,
    onTargetSizeUnitChange: (TargetSizeUnit) -> Unit,
    onTargetSizeValueChange: (String) -> Unit,
    onCustomInstructionsChange: (String) -> Unit,
    onStartSummarize: () -> Unit,
    onCancelPipeline: () -> Unit,
    onDismissError: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                    onOpenSettings = onOpenSettingsSheet
                )
            }

            // 2. Upload Action Bar + Instant Preview Samples
            item {
                UploadActionsCard(
                    hasDocument = document != null,
                    enabled = !isBusy,
                    onPickFile = onPickFile,
                    onPickImage = onPickImage,
                    onOpenPaste = { showPasteDialog = true },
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

            // 5. Loaded Document Card + Honest Technical Warnings + OCR button
            if (document != null) {
                item {
                    DocumentInfoCard(
                        document = document,
                        enabled = !isBusy,
                        onClear = onClearDocument,
                        onRunOcr = onRunOcr
                    )
                }

                // 6. Scope Selector (Full / Chapters / Custom Range)
                if (document.chunks.isNotEmpty() || document.totalPages > 0) {
                    item {
                        ScopeSelectorCard(
                            document = document,
                            scopeMode = scopeMode,
                            selectedChunkIndices = selectedChunkIndices,
                            rangeStart = rangeStart,
                            rangeEnd = rangeEnd,
                            effectiveChunks = effectiveSelectedChunks,
                            maxChunkWords = settings.maxChunkWords,
                            onScopeModeChange = onScopeModeChange,
                            onToggleChunk = onToggleChunk,
                            onSelectAll = onSelectAllChunks,
                            onClearAll = onClearSelectedChunks,
                            onSelectFirstN = onSelectFirstNChunks,
                            onRangeChange = onRangeChange
                        )
                    }
                }
            }

            // 7. Summary Styles & Custom Instructions
            item {
                StyleConfiguratorCard(
                    selectedStyle = selectedStyle,
                    selectedLength = selectedLength,
                    targetSizeUnit = targetSizeUnit,
                    targetSizeValue = targetSizeValue,
                    customInstructions = customInstructions,
                    onStyleChange = onStyleChange,
                    onLengthChange = onLengthChange,
                    onTargetSizeUnitChange = onTargetSizeUnitChange,
                    onTargetSizeValueChange = onTargetSizeValueChange,
                    onCustomInstructionsChange = onCustomInstructionsChange
                )
            }

            // 8. Primary Summarize CTA
            item {
                val canSummarize = document != null && effectiveSelectedChunks.isNotEmpty() && !isBusy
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
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("start_summarize_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                            document == null -> "ارفع كتاباً أو ملفاً للبدء"
                            !settings.hasValidKeyOrLocal -> "اضبط مفتاح API للبدء"
                            effectiveSelectedChunks.isEmpty() -> "حدد فصلاً أو نطاقاً واحداً على الأقل"
                            effectiveSelectedChunks.size > 1 -> "ابدأ التلخيص المرحلي (${effectiveSelectedChunks.size} أجزاء)"
                            else -> "ابدأ التلخيص الآن"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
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
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_library_1797611170585),
                contentDescription = stringResource(id = R.string.cd_hero_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Scrim tuned for RTL Arabic text legibility on the start/right side
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF0D1117).copy(alpha = 0.25f),
                                Color(0xFF0D1117).copy(alpha = 0.80f),
                                Color(0xFF0D1117).copy(alpha = 0.96f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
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
                                    !settings.activeProvider.requiresApiKey -> "Gemini المدمج • بدون مفتاح"
                                    settings.hasValidKeyOrLocal -> "${settings.activeProvider.displayNameAr} • جاهز"
                                    else -> "أضف مفتاح API أو فعّل المدمج"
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

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "مُلَخِّص الكتب الذكي",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "اقرأ خلاصة أي كتاب مهما طال حجمه عبر تقنية التلخيص المرحلي (Map-Reduce) ومفاتيحك المجانية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(0.78f),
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
    onLoadSample: (String) -> Unit
) {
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
                        text = if (hasDocument) "تغيير الكتاب أو رفع ملف آخر" else "ارفع كتاباً أو مستنداً",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "يدعم PDF • EPUB • DOCX • TXT • MD (أي حجم)",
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
                Text("صورة (OCR)", maxLines = 1)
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
                Text("لصق نص", maxLines = 1)
            }
        }

        // Quick clearly-labeled demo books for instant preview testing (no upload required)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "أو جرّب فوراً بنموذج جاهز للمعاينة (بدون رفع ملف):",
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
                        label = { Text(sample.shortLabel, maxLines = 1) },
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
private fun DocumentInfoCard(
    document: ParsedDocument,
    enabled: Boolean,
    onClear: () -> Unit,
    onRunOcr: () -> Unit
) {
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
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Icon(
                            imageVector = when (document.format) {
                                DocumentFormat.PDF -> Icons.AutoMirrored.Rounded.MenuBook
                                DocumentFormat.IMAGE -> Icons.Rounded.DocumentScanner
                                else -> Icons.Rounded.Description
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = document.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${document.format.labelAr} • ${DocumentParser.formatBytes(document.fileSizeBytes)}" +
                                if (document.hasTocFromFile) " • تم استخراج الفهرس" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onClear,
                    enabled = enabled,
                    modifier = Modifier.testTag("clear_document_button")
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "إزالة الملف",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Stats Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (document.totalPages > 0) {
                    MiniStatChip("الصفحات", "${document.totalPages}", Modifier.weight(1f))
                }
                MiniStatChip("الأجزاء", "${document.chunks.size}", Modifier.weight(1f))
                MiniStatChip("الكلمات", formatCompactNumber(document.totalWords), Modifier.weight(1f))
                MiniStatChip("≈ التوكنات", formatCompactNumber(document.totalEstimatedTokens), Modifier.weight(1f))
            }

            // OCR Failure Report if attempted
            if (document.ocrAttempted && document.ocrTotalAttempted > 0) {
                val failPct = document.ocrFailurePercent
                val isHighFail = failPct >= 40
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isHighFail) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    }
                ) {
                    Text(
                        text = "نتيجة OCR: نجح استخراج ${document.ocrTotalAttempted - document.ocrFailedCount} من ${document.ocrTotalAttempted} صفحة • نسبة الفشل: $failPct%",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (isHighFail) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Honest Technical Warnings
            if (document.warnings.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    document.warnings.forEach { warning ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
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

            // Offer Vision OCR button when scanned PDF pages or image are present
            if (document.scannedPageIndices.isNotEmpty() && document.sourceUriString != null) {
                Button(
                    onClick = onRunOcr,
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("run_ocr_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (document.format == DocumentFormat.IMAGE) {
                            "استخراج النص من الصورة (Vision OCR)"
                        } else {
                            "محاولة قراءة ${document.scannedPageIndices.size} صفحة مصورة (OCR)"
                        }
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
    onScopeModeChange: (ScopeMode) -> Unit,
    onToggleChunk: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onSelectFirstN: (Int) -> Unit,
    onRangeChange: (String, String) -> Unit
) {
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
                text = "نطاق التلخيص (عدد الصفحات أو الفصول)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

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
                        Text(mode.titleAr, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            "اختر الفصول أو الأجزاء (${selectedChunkIndices.size}/${document.chunks.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row {
                            TextButton(onClick = onSelectAll) {
                                Text("تحديد الكل", style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(onClick = onClearAll) {
                                Text("إلغاء", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    // Quick "first N chapters" picker
                    if (document.chunks.size > 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "تحديد سريع لأول عدة فصول:",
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
                                            label = { Text("أول $count") },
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
                                    label = { Text("عدد فصول من البداية (حتى ${document.chunks.size})") },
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
                                    Text("تحديد")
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
                                        "ص ${chunk.startPage}–${chunk.endPage} • "
                                    } else ""
                                    Text(
                                        text = "${pageLabel}${chunk.wordCount} كلمة • ≈${chunk.estimatedTokens} توكن",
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
                                "حدد نطاق الصفحات (من 1 إلى $maxNum)"
                            } else {
                                "حدد نطاق الأجزاء/الفصول (من 1 إلى $maxNum)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = if (isPdfPages) "$spanCount صفحة" else "$spanCount جزء",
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
                                text = "سريع:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            presets.forEach { count ->
                                val selected = lo == 1 && hi == count
                                FilterChip(
                                    selected = selected,
                                    onClick = { onRangeChange("1", count.toString()) },
                                    label = {
                                        Text(if (isPdfPages) "أول $count ص" else "أول $count")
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
                            label = { Text(if (isPdfPages) "من صفحة" else "من جزء") },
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
                            label = { Text(if (isPdfPages) "إلى صفحة" else "إلى جزء") },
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
                    text = "المحدد: ${effectiveChunks.size} جزء • ${formatCompactNumber(selectedWords)} كلمة • ≈${formatCompactNumber(selectedTokens)} توكن",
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
                        text = if (willMapReduce) "Map-Reduce" else "طلب مباشر",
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
    targetSizeUnit: TargetSizeUnit,
    targetSizeValue: String,
    customInstructions: String,
    onStyleChange: (SummaryStyle) -> Unit,
    onLengthChange: (SummaryLength) -> Unit,
    onTargetSizeUnitChange: (TargetSizeUnit) -> Unit,
    onTargetSizeValueChange: (String) -> Unit,
    onCustomInstructionsChange: (String) -> Unit
) {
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
                text = "شكل وطريقة التلخيص",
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
                        label = { Text(style.shortTitleAr) },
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

            Text(
                text = selectedStyle.descriptionAr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Summary Length Selector
            val hasCustomTarget = targetSizeUnit != TargetSizeUnit.AUTO &&
                (targetSizeValue.toIntOrNull() ?: 0) > 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (hasCustomTarget) "الطول (تلقائي):" else "الطول:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SummaryLength.entries.forEach { length ->
                    val sel = length == selectedLength && !hasCustomTarget
                    FilterChip(
                        selected = sel,
                        onClick = {
                            if (hasCustomTarget) {
                                onTargetSizeUnitChange(TargetSizeUnit.AUTO)
                            }
                            onLengthChange(length)
                        },
                        label = { Text(length.titleAr) },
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
                tagPrefix = "home_target_size"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Custom Instructions
            OutlinedTextField(
                value = customInstructions,
                onValueChange = onCustomInstructionsChange,
                label = { Text("تعليمات إضافية (اختياري)") },
                placeholder = { Text("مثال: ركّز على التعريفات والتواريخ والأمثلة العملية فقط...") },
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
                        val report = "[مُلَخِّص v${com.example.BuildConfig.VERSION_NAME}]\n$message"
                        cb.setPrimaryClip(android.content.ClipData.newPlainText("Mulakhis Error", report))
                        copied = true
                    },
                    modifier = Modifier.testTag("copy_error_button")
                ) {
                    Text(
                        if (copied) "تم النسخ ✓" else "نسخ الخطأ",
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("إغلاق", color = MaterialTheme.colorScheme.onErrorContainer)
                }
                TextButton(onClick = onOpenSettings) {
                    Text(
                        "إعدادات API",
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
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text("لصق نص للتلخيص المباشر", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان (اختياري)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("النص أو المقال أو الفصل") },
                    placeholder = { Text("الصق هنا أي نص عربي أو إنجليزي مهما كان طوله...") },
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
                Text("تحليل وتقسيم")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

fun styleIcon(style: SummaryStyle): ImageVector = when (style) {
    SummaryStyle.BULLET_POINTS -> Icons.AutoMirrored.Rounded.FormatListBulleted
    SummaryStyle.NARRATIVE -> Icons.Rounded.Subject
    SummaryStyle.DETAILED_BY_CHAPTER -> Icons.Rounded.Psychology
    SummaryStyle.MIND_MAP -> Icons.Rounded.AccountTree
    SummaryStyle.QA_REVIEW -> Icons.Rounded.Quiz
}

private fun formatCompactNumber(n: Int): String = when {
    n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000f)
    n >= 10_000 -> String.format("%.1fK", n / 1_000f)
    else -> n.toString()
}
