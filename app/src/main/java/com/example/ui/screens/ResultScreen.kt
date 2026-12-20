package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ActiveSummaryResult
import com.example.data.model.OutputMode
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import com.example.ui.components.MarkdownView
import com.example.ui.components.OutputModeSelector
import com.example.ui.components.TargetSizeSelector
import com.example.ui.i18n.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(
    result: ActiveSummaryResult,
    fontSizeSp: Float,
    canResummarizeSameScope: Boolean,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onExportMarkdown: () -> Unit,
    onExportPlainText: () -> Unit,
    onExportPdf: () -> Unit,
    onExportPng: () -> Unit,
    onAdjustFontSize: (Float) -> Unit,
    onResummarize: (SummaryStyle, SummaryLength, String, TargetSizeUnit, String, OutputMode) -> Unit,
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val strings = LocalAppStrings.current
    var showResummarizeSheet by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Sticky Top Header
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("result_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.cd_back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.documentTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${result.style.titleAr} • ${result.scopeLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { onAdjustFontSize((fontSizeSp - 1f).coerceAtLeast(13f)) }) {
                    Icon(Icons.Rounded.TextDecrease, contentDescription = "تصغير الخط", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { onAdjustFontSize((fontSizeSp + 1f).coerceAtMost(22f)) }) {
                    Icon(Icons.Rounded.TextIncrease, contentDescription = "تكبير الخط", modifier = Modifier.size(20.dp))
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Metadata Chips
                item {
                    val outputWords = remember(result.markdownContent) {
                        result.markdownContent.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                    }
                    val outputPagesTenths = ((outputWords / 450f) * 10).toInt()
                    val outputPagesLabel = if (outputPagesTenths < 10) {
                        "أقل من صفحة"
                    } else {
                        "≈ ${outputPagesTenths / 10}.${outputPagesTenths % 10} ص"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetaPill("الناتج: $outputWords كلمة ($outputPagesLabel)", highlight = true)
                        if (result.targetSizeLabel.isNotBlank()) {
                            MetaPill("المطلوب: ${result.targetSizeLabel}", highlight = true)
                        }
                        MetaPill(result.formatLabel)
                        MetaPill("المصدر: ${result.sourceWords} كلمة")
                        MetaPill("${result.chunksProcessed} جزء")
                        if (result.usedMapReduce) {
                            MetaPill("Map-Reduce")
                        }
                        MetaPill(result.modelName)
                    }
                }

                // Action Toolbar: Copy / MD / TXT / Re-summarize
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenChat,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_chat_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                )
                            ) {
                                Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.chatButton)
                            }

                            Button(
                                onClick = onCopy,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("copy_summary_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.copy)
                            }

                            OutlinedButton(
                                onClick = onExportPdf,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("export_pdf_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(
                                    Icons.Rounded.PictureAsPdf,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.exportPdf, color = MaterialTheme.colorScheme.primary)
                            }

                            OutlinedButton(
                                onClick = onExportPng,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("export_png_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                            ) {
                                Icon(
                                    Icons.Rounded.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.exportImage, color = MaterialTheme.colorScheme.secondary)
                            }

                            OutlinedButton(
                                onClick = onExportMarkdown,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("export_md_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.exportMd)
                            }

                            OutlinedButton(
                                onClick = onExportPlainText,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("export_txt_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.exportTxt)
                            }

                            if (canResummarizeSameScope) {
                                OutlinedButton(
                                    onClick = { showResummarizeSheet = true },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("resummarize_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                                ) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.resummarize, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                }

                // Formatted Markdown Reading Surface
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        MarkdownView(
                            markdown = result.markdownContent,
                            fontSizeSp = fontSizeSp,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    if (showResummarizeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var pickedStyle by remember { mutableStateOf(result.style) }
        var pickedLength by remember { mutableStateOf(result.length) }
        var pickedMode by remember { mutableStateOf(result.outputMode) }
        var pickedUnit by remember { mutableStateOf(result.targetSizeUnit) }
        var pickedValue by remember { mutableStateOf(result.targetSizeValue) }
        var extraInstr by remember { mutableStateOf(result.customInstructions) }

        ModalBottomSheet(
            onDismissRequest = { showResummarizeSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "إعادة التلخيص بنفس النطاق",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    "اختر أسلوباً أو وضعاً (تلخيص/توسيع) أو حجماً جديداً لـ «${result.scopeLabel}» دون إعادة رفع الملف.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutputModeSelector(
                    selectedMode = pickedMode,
                    onModeChange = { pickedMode = it },
                    tagPrefix = "sheet_output_mode"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryStyle.entries.forEach { st ->
                        FilterChip(
                            selected = st == pickedStyle,
                            onClick = { pickedStyle = st },
                            label = { Text(st.shortTitleAr) },
                            leadingIcon = {
                                Icon(styleIcon(st), contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.height(48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                val hasCustomTarget = pickedUnit != TargetSizeUnit.AUTO &&
                    (pickedValue.toIntOrNull() ?: 0) > 0
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SummaryLength.entries.forEach { len ->
                        FilterChip(
                            selected = len == pickedLength && !hasCustomTarget,
                            onClick = {
                                if (hasCustomTarget) {
                                    pickedUnit = TargetSizeUnit.AUTO
                                    pickedValue = ""
                                }
                                pickedLength = len
                            },
                            label = { Text(len.titleAr) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                TargetSizeSelector(
                    selectedStyle = pickedStyle,
                    selectedUnit = pickedUnit,
                    valueText = pickedValue,
                    onUnitChange = { newUnit ->
                        pickedValue = when {
                            newUnit == TargetSizeUnit.AUTO -> ""
                            pickedUnit != newUnit -> newUnit.defaultValue
                            else -> pickedValue
                        }
                        pickedUnit = newUnit
                    },
                    onValueChange = { pickedValue = it.filter(Char::isDigit).take(6) },
                    tagPrefix = "sheet_target_size"
                )

                OutlinedTextField(
                    value = extraInstr,
                    onValueChange = { extraInstr = it },
                    label = { Text("تعليمات إضافية") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        showResummarizeSheet = false
                        onResummarize(
                            pickedStyle,
                            pickedLength,
                            extraInstr.trim(),
                            pickedUnit,
                            pickedValue.trim(),
                            pickedMode
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_resummarize_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("إعادة التلخيص الآن", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MetaPill(text: String, highlight: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (highlight) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (highlight) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
