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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TextFormat
import androidx.compose.material.icons.rounded.Timeline
import com.example.ui.components.StudyToolTab
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.NeonStudioCard
import com.example.ui.theme.neonCyanAccent
import com.example.ui.theme.neonGoldAccent
import com.example.ui.theme.neonMintAccent
import com.example.ui.theme.neonRoseAccent
import com.example.ui.theme.neonVioletAccent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import com.example.data.model.SummaryFormatConfig
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import com.example.data.model.TtsUiState
import com.example.ui.components.AnimatedWaveformBars
import com.example.ui.components.MarkdownView
import com.example.ui.components.MiniAudioPlayerBar
import com.example.ui.components.OutputModeSelector
import com.example.ui.components.SummaryFormatSheet
import com.example.ui.components.TargetSizeSelector
import com.example.ui.i18n.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(
    result: ActiveSummaryResult,
    fontSizeSp: Float,
    formatConfig: SummaryFormatConfig,
    canResummarizeSameScope: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onExportMarkdown: () -> Unit,
    onExportPlainText: () -> Unit,
    onExportPdf: () -> Unit,
    onExportPng: () -> Unit,
    onAdjustFontSize: (Float) -> Unit,
    onFormatConfigChange: (SummaryFormatConfig) -> Unit,
    onResetFormat: () -> Unit,
    onResummarize: (SummaryStyle, SummaryLength, String, TargetSizeUnit, String, OutputMode) -> Unit,
    onOpenChat: () -> Unit,
    onOpenTranscript: () -> Unit = {},
    onOpenStudyTools: () -> Unit = {},
    onOpenStudyTool: (StudyToolTab) -> Unit = { onOpenStudyTools() },
    onOpenNotes: () -> Unit = {},
    onOpenSpeedReader: () -> Unit = {},
    onOpenRewriteLevel: () -> Unit = {},
    isRetryingExpansion: Boolean = false,
    onRetryExpansion: () -> Unit = {},
    ttsState: TtsUiState,
    onReadAloud: () -> Unit,
    onToggleTtsPlayPause: () -> Unit,
    onExpandTtsSheet: () -> Unit,
    onCloseTts: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val strings = LocalAppStrings.current
    var showResummarizeSheet by remember { mutableStateOf(false) }
    var showFormatSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val readingScrollProgress by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            if (totalItems == 0) {
                0f
            } else {
                val visible = layoutInfo.visibleItemsInfo
                if (visible.isEmpty()) 0f
                else {
                    val lastVisible = visible.last()
                    if (lastVisible.index >= totalItems - 1 &&
                        lastVisible.offset + lastVisible.size <= layoutInfo.viewportEndOffset + 24
                    ) {
                        1f
                    } else {
                        val approxTotal = totalItems.toFloat().coerceAtLeast(1f)
                        val offsetRatio = if (lastVisible.size > 0) {
                            ((layoutInfo.viewportEndOffset - lastVisible.offset).toFloat() / lastVisible.size.toFloat())
                                .coerceIn(0f, 1f)
                        } else 0f
                        ((lastVisible.index + offsetRatio) / approxTotal).coerceIn(0f, 1f)
                    }
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Sticky Top Header with luxury translucent tint & hairline gold-accent divider
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
            tonalElevation = 0.dp,
            shadowElevation = 4.dp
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
                        text = "${strings.styleTitle(result.style)} • ${result.scopeLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (result.localId != null) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("result_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (result.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = if (result.isFavorite) strings.removeFromFavorites else strings.addToFavorites,
                            tint = if (result.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { showFormatSheet = true },
                    modifier = Modifier.testTag("result_format_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TextFormat,
                        contentDescription = strings.formatSheetTitle,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("result_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = strings.share,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            LinearProgressIndicator(
                progress = { readingScrollProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = if (ttsState.isActive) 104.dp else 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Metadata Chips
                item {
                    val outputWords = remember(result.markdownContent) {
                        result.markdownContent.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                    }
                    val outputPagesTenths = ((outputWords / 450f) * 10).toInt()
                    val outputPagesLabel = if (outputPagesTenths < 10) {
                        strings.lessThanOnePage
                    } else {
                        strings.approxPagesShort("${outputPagesTenths / 10}.${outputPagesTenths % 10}")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetaPill(strings.outputMetaBadge(outputWords, outputPagesLabel), highlight = true)
                        if (result.targetSizeLabel.isNotBlank()) {
                            MetaPill(strings.targetMetaBadge(result.targetSizeLabel), highlight = true)
                        }
                        MetaPill(result.formatLabel)
                        MetaPill(strings.sourceMetaBadge(result.sourceWords))
                        MetaPill(strings.chunksMetaBadge(result.chunksProcessed))
                        if (result.usedMapReduce) {
                            MetaPill("Map-Reduce")
                        }
                        MetaPill(result.modelName)
                    }
                }

                val targetGoal = result.targetWordsGoal
                if (targetGoal != null && (result.expansionIncomplete || result.expansionError != null)) {
                    item {
                        val actualWords = remember(result.markdownContent, result.actualOutputWords) {
                            if (result.actualOutputWords > 0) {
                                result.actualOutputWords
                            } else {
                                result.markdownContent.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expansion_status_card"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.extra.expansionTargetIncompleteTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = strings.extra.expansionTargetStatus(actualWords, targetGoal),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                if (!result.expansionError.isNullOrBlank()) {
                                    Text(
                                        text = result.expansionError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                OutlinedButton(
                                    onClick = onRetryExpansion,
                                    enabled = !isRetryingExpansion,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("retry_expansion_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isRetryingExpansion) strings.extra.expansionRetryingLabel else strings.extra.expansionRetryBtn,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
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
                                onClick = {
                                    if (ttsState.isActive) onExpandTtsSheet() else onReadAloud()
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("read_aloud_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (ttsState.isPlaying || ttsState.isLoading) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    },
                                    contentColor = if (ttsState.isPlaying || ttsState.isLoading) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    }
                                )
                            ) {
                                if (ttsState.isPlaying || ttsState.isLoading) {
                                    AnimatedWaveformBars(
                                        isPlaying = ttsState.isPlaying,
                                        isLoading = ttsState.isLoading,
                                        barCount = 4,
                                        maxHeight = 16.dp,
                                        barWidth = 2.5.dp,
                                        barSpacing = 2.dp,
                                        activeColor = MaterialTheme.colorScheme.onPrimary,
                                        inactiveColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f)
                                    )
                                } else {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (ttsState.isPlaying) strings.listeningNow else strings.readAloud,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = onOpenChat,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_chat_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                )
                            ) {
                                Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.chatButton)
                            }

                            OutlinedButton(
                                onClick = onOpenStudyTools,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_study_tools_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Rounded.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.studyToolsTitle, color = MaterialTheme.colorScheme.primary)
                            }

                            OutlinedButton(
                                onClick = onOpenTranscript,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_transcript_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary)
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.extra.transcriptOpenBtn, color = MaterialTheme.colorScheme.tertiary)
                            }

                            OutlinedButton(
                                onClick = onOpenNotes,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_notes_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.notesSheetTitle, color = MaterialTheme.colorScheme.secondary)
                            }

                            OutlinedButton(
                                onClick = onOpenSpeedReader,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_speed_reader_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(strings.extra.speedReaderTitle)
                            }

                            OutlinedButton(
                                onClick = onOpenRewriteLevel,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_rewrite_level_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(strings.extra.rewriteLevelTitle)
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
                                onClick = onShare,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("toolbar_share_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(
                                    Icons.Rounded.Share,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.share, color = MaterialTheme.colorScheme.primary)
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

                // NotebookLM-style AI Studio Launchpad
                item(key = "notebook_studio_launchpad") {
                    val isArabic = LocalAppLanguage.current.usesArabicUi
                    val cyanAccent = neonCyanAccent()
                    val violetAccent = neonVioletAccent()
                    val mintAccent = neonMintAccent()
                    val goldAccent = neonGoldAccent()
                    val roseAccent = neonRoseAccent()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isArabic) "استوديو NotebookLM الذكي" else "NotebookLM AI Studio",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isArabic) "10 أدوات فورية" else "10 Studio Tools",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NeonStudioCard(
                                title = if (isArabic) "بودكاست صوتي" else "Audio Overview",
                                subtitle = if (isArabic) "حوار مذيعين" else "2-host podcast",
                                icon = Icons.Rounded.Podcasts,
                                accent = cyanAccent,
                                onClick = { onOpenStudyTool(StudyToolTab.AUDIO_OVERVIEW) },
                                modifier = Modifier.width(142.dp)
                            )
                            NeonStudioCard(
                                title = if (isArabic) "موجز تنفيذي" else "Briefing Doc",
                                subtitle = if (isArabic) "أهم المحاور" else "Key themes",
                                icon = Icons.Rounded.Description,
                                accent = violetAccent,
                                onClick = { onOpenStudyTool(StudyToolTab.BRIEFING_DOC) },
                                modifier = Modifier.width(142.dp)
                            )
                            NeonStudioCard(
                                title = if (isArabic) "دليل دراسة" else "Study Guide",
                                subtitle = if (isArabic) "مراجعة وإتقان" else "Q&A + checklist",
                                icon = Icons.Rounded.School,
                                accent = mintAccent,
                                onClick = { onOpenStudyTool(StudyToolTab.STUDY_GUIDE) },
                                modifier = Modifier.width(142.dp)
                            )
                            NeonStudioCard(
                                title = if (isArabic) "أسئلة شائعة" else "FAQ",
                                subtitle = if (isArabic) "سؤال وجواب" else "Quick answers",
                                icon = Icons.Rounded.HelpOutline,
                                accent = goldAccent,
                                onClick = { onOpenStudyTool(StudyToolTab.FAQ) },
                                modifier = Modifier.width(142.dp)
                            )
                            NeonStudioCard(
                                title = if (isArabic) "الخط الزمني" else "Timeline",
                                subtitle = if (isArabic) "المراحل والأحداث" else "Milestones",
                                icon = Icons.Rounded.Timeline,
                                accent = roseAccent,
                                onClick = { onOpenStudyTool(StudyToolTab.TIMELINE) },
                                modifier = Modifier.width(142.dp)
                            )
                            NeonStudioCard(
                                title = strings.studyFlashcardsTab,
                                subtitle = if (isArabic) "حفظ وتكرار" else "Spaced recall",
                                icon = Icons.Rounded.Style,
                                accent = cyanAccent,
                                onClick = { onOpenStudyTool(StudyToolTab.FLASHCARDS) },
                                modifier = Modifier.width(142.dp)
                            )
                            NeonStudioCard(
                                title = strings.studyQuizTab,
                                subtitle = if (isArabic) "اختبر نفسك" else "MCQ quiz",
                                icon = Icons.Rounded.Quiz,
                                accent = violetAccent,
                                onClick = { onOpenStudyTool(StudyToolTab.QUIZ) },
                                modifier = Modifier.width(142.dp)
                            )
                            NeonStudioCard(
                                title = strings.studyMindMapTab,
                                subtitle = if (isArabic) "خريطة بصرية" else "Visual map",
                                icon = Icons.Rounded.AccountTree,
                                accent = mintAccent,
                                onClick = { onOpenStudyTool(StudyToolTab.MIND_MAP) },
                                modifier = Modifier.width(142.dp)
                            )
                        }
                    }
                }

                // Formatted Markdown Reading Surface
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, com.example.ui.theme.LuxuryTokens.subtleBorderBrush)
                    ) {
                        MarkdownView(
                            markdown = result.markdownContent,
                            fontSizeSp = fontSizeSp,
                            formatConfig = formatConfig,
                            modifier = Modifier.padding(
                                horizontal = formatConfig.contentPaddingDp.dp,
                                vertical = 18.dp
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            MiniAudioPlayerBar(
                ttsState = ttsState,
                onTogglePlayPause = onToggleTtsPlayPause,
                onExpand = onExpandTtsSheet,
                onClose = onCloseTts,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 760.dp)
            )
        }
    }

    if (showFormatSheet) {
        SummaryFormatSheet(
            fontSizeSp = fontSizeSp,
            formatConfig = formatConfig,
            onFontSizeChange = onAdjustFontSize,
            onFormatConfigChange = onFormatConfigChange,
            onReset = onResetFormat,
            onDismiss = { showFormatSheet = false }
        )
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val isSheetArabic = LocalAppLanguage.current.usesArabicUi
                Text(
                    when (pickedMode) {
                        OutputMode.EXPAND -> if (isSheetArabic) "إعادة التوسيع بنفس النطاق" else "Re-expand Same Scope"
                        OutputMode.BALANCED -> if (isSheetArabic) "إعادة الإخراج الشامل بنفس النطاق" else "Re-run Balanced Output"
                        OutputMode.SUMMARIZE -> strings.resummarizeSheetTitle
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    strings.resummarizeSheetSubtitle(result.scopeLabel),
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
                            label = { Text(strings.styleShortTitle(st)) },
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
                            label = {
                                Text(
                                    when (pickedMode) {
                                        OutputMode.EXPAND -> when (len) {
                                            SummaryLength.SHORT -> if (isSheetArabic) "خفيف" else "Light"
                                            SummaryLength.MEDIUM -> if (isSheetArabic) "موسّع" else "Extended"
                                            SummaryLength.DETAILED -> if (isSheetArabic) "معمّق" else "Deep"
                                        }
                                        OutputMode.BALANCED -> when (len) {
                                            SummaryLength.SHORT -> if (isSheetArabic) "مركّز" else "Focused"
                                            SummaryLength.MEDIUM -> if (isSheetArabic) "متوازن" else "Balanced"
                                            SummaryLength.DETAILED -> if (isSheetArabic) "كامل" else "Full"
                                        }
                                        OutputMode.SUMMARIZE -> strings.lengthTitle(len)
                                    }
                                )
                            },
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
                    outputMode = pickedMode,
                    tagPrefix = "sheet_target_size"
                )

                OutlinedTextField(
                    value = extraInstr,
                    onValueChange = { extraInstr = it },
                    label = { Text(strings.extraInstructionsShort) },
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
                    Text(
                        when (pickedMode) {
                            OutputMode.EXPAND -> if (isSheetArabic) "إعادة التوسيع الآن" else "Re-expand Now"
                            OutputMode.BALANCED -> if (isSheetArabic) "إعادة الإخراج الشامل" else "Re-run Balanced"
                            OutputMode.SUMMARIZE -> strings.resummarizeNowBtn
                        },
                        fontWeight = FontWeight.Bold
                    )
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
