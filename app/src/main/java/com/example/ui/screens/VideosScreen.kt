package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.model.ApiSettings
import com.example.data.model.OutputMode
import com.example.data.model.PipelineProgress
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import com.example.data.video.VideoItem
import com.example.data.video.VideoPlatform
import com.example.data.video.VideoService
import com.example.ui.components.CompactOutputConfiguratorCard
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.LuxuryTokens
import com.example.ui.theme.NeonGlowBadge
import com.example.ui.theme.NeonLiveDot
import com.example.ui.theme.neonCyanAccent
import com.example.ui.theme.neonMintAccent
import com.example.ui.theme.neonVioletAccent
import com.example.ui.components.PipelineProgressCard
import com.example.ui.components.SearchPaginationBar
import com.example.ui.i18n.LocalAppStrings

@Composable
fun VideosScreen(
    settings: ApiSettings,
    selectedPlatform: VideoPlatform,
    searchQuery: String,
    searchResults: List<VideoItem>,
    currentPage: Int = 1,
    maxVisitedPage: Int = 1,
    hasNextPage: Boolean = false,
    hasSearched: Boolean,
    isSearching: Boolean,
    linksInput: String,
    videoQueue: List<VideoItem>,
    videoError: String?,
    isBusy: Boolean,
    pipelineProgress: PipelineProgress,
    outputMode: OutputMode,
    selectedStyle: SummaryStyle,
    targetSizeUnit: TargetSizeUnit,
    targetSizeValue: String,
    useTimeRange: Boolean,
    startMin: String,
    endMin: String,
    videoWordCounts: Map<String, Int>,
    videoSourceNotes: Map<String, String>,
    isCheckingWordCounts: Boolean,
    onSelectPlatform: (VideoPlatform) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSelectPage: (Int) -> Unit = {},
    onLinksInputChange: (String) -> Unit,
    onAddLinks: () -> Unit,
    onToggleVideoInQueue: (VideoItem) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    onClearQueue: () -> Unit,
    onCheckWordCounts: () -> Unit,
    onDismissError: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    onSummarizeVideos: () -> Unit,
    onCancelPipeline: () -> Unit,
    onOutputModeChange: (OutputMode) -> Unit,
    onTargetSizeUnitChange: (TargetSizeUnit) -> Unit,
    onTargetSizeValueChange: (String) -> Unit,
    onUseTimeRangeChange: (Boolean) -> Unit,
    onStartMinChange: (String) -> Unit,
    onEndMinChange: (String) -> Unit,
    onApplyTimePreset: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isArabic = LocalAppLanguage.current.usesArabicUi
    val cyanAccent = neonCyanAccent()
    val mintAccent = neonMintAccent()
    val violetAccent = neonVioletAccent()
    val context = LocalContext.current
    var inputMode by remember { mutableIntStateOf(0) } // 0 = search, 1 = links
    var durationFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Short<=10m, 2=Mid 10-30m, 3=Long>30m

    val filteredResults = remember(searchResults, durationFilter) {
        if (durationFilter == 0) searchResults
        else searchResults.filter { item ->
            val sec = parseVideoDurationSeconds(item.duration) ?: return@filter false
            when (durationFilter) {
                1 -> sec <= 600
                2 -> sec in 601..1800
                3 -> sec > 1800
                else -> true
            }
        }
    }

    val queuedKeys = remember(videoQueue) {
        videoQueue.map { "${it.platform.name}:${it.id}" }.toSet()
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, com.example.ui.theme.LuxuryTokens.subtleBorderBrush)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.videosHeader,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = strings.videosSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Platform selector chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoPlatform.entries.forEach { platform ->
                        val isSelected = platform == selectedPlatform
                        val accent = Color(platform.badgeColorHex)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectPlatform(platform) },
                            label = {
                                Text(
                                    platform.displayName,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = when (platform) {
                                        VideoPlatform.YOUTUBE -> Icons.Rounded.PlayArrow
                                        VideoPlatform.TIKTOK -> Icons.Rounded.Movie
                                        VideoPlatform.INSTAGRAM -> Icons.Rounded.VideoLibrary
                                        VideoPlatform.FACEBOOK -> Icons.Rounded.Forum
                                        VideoPlatform.X -> Icons.Rounded.Tag
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                selectedBorderColor = accent,
                                selectedBorderWidth = 1.5.dp
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("video_platform_${platform.name.lowercase()}")
                        )
                    }
                }
            }

            // Search vs Paste Links toggle
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = inputMode == 0,
                        onClick = { inputMode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        icon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier.testTag("video_mode_search")
                    ) {
                        Text(strings.modeSearch, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = inputMode == 1,
                        onClick = { inputMode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        icon = {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier.testTag("video_mode_links")
                    ) {
                        Text(strings.modeLinks, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Video custom minutes range card
            item {
                VideoTimeRangeCard(
                    useTimeRange = useTimeRange,
                    startMin = startMin,
                    endMin = endMin,
                    onUseTimeRangeChange = onUseTimeRangeChange,
                    onStartMinChange = onStartMinChange,
                    onEndMinChange = onEndMinChange,
                    onApplyPreset = onApplyTimePreset
                )
            }

            // Output mode (Summarize / Balanced / Expand) + exact target size card
            item {
                CompactOutputConfiguratorCard(
                    selectedMode = outputMode,
                    selectedStyle = selectedStyle,
                    selectedUnit = targetSizeUnit,
                    valueText = targetSizeValue,
                    onModeChange = onOutputModeChange,
                    onUnitChange = onTargetSizeUnitChange,
                    onValueChange = onTargetSizeValueChange,
                    tagPrefix = "video_output"
                )
            }

            // Active Pipeline Progress
            if (isBusy) {
                item {
                    PipelineProgressCard(
                        progress = pipelineProgress,
                        onCancel = onCancelPipeline
                    )
                }
            }

            // Error Alert Banner
            if (!videoError.isNullOrBlank()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = videoError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissError,
                                modifier = Modifier.testTag("video_dismiss_error")
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = strings.dismiss,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Selected Queue Card + Primary Summarize CTA
            if (videoQueue.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${strings.selectedQueueTitle} (${videoQueue.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(
                                    onClick = onClearQueue,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("video_clear_queue")
                                ) {
                                    Text(strings.clearAll, color = MaterialTheme.colorScheme.error)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                videoQueue.forEach { queued ->
                                    val key = "${queued.platform.name}:${queued.id}"
                                    val wc = videoWordCounts[key]
                                    val srcNote = videoSourceNotes[key].orEmpty()
                                    val wordSuffix = if (wc != null) strings.queueWordSuffix(wc) else ""
                                    InputChip(
                                        selected = true,
                                        onClick = { if (!isBusy) onRemoveFromQueue(key) },
                                        label = {
                                            Text(
                                                text = "${queued.platform.displayName}: ${queued.title.take(20)}$wordSuffix" +
                                                    if (srcNote.isNotBlank() && wc != null) " ($srcNote)" else "",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = strings.remove,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = InputChipDefaults.inputChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }

                            val totalVideoWords = remember(videoQueue, videoWordCounts) {
                                videoQueue.sumOf { videoWordCounts["${it.platform.name}:${it.id}"] ?: 0 }
                            }
                            val hasAnyVideoCount = remember(videoQueue, videoWordCounts) {
                                videoQueue.any { videoWordCounts.containsKey("${it.platform.name}:${it.id}") }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onCheckWordCounts,
                                    enabled = !isBusy && !isCheckingWordCounts,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("video_check_word_counts_button")
                                ) {
                                    if (isCheckingWordCounts) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.checkingWordCounts, maxLines = 1)
                                    } else {
                                        Icon(Icons.Rounded.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.checkWordCounts, maxLines = 1)
                                    }
                                }
                                if (hasAnyVideoCount) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = strings.totalExtractedWordsLabel(totalVideoWords),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(LuxuryTokens.neonCtaBrush)
                            ) {
                                Button(
                                    onClick = {
                                        if (!settings.hasValidKeyOrLocal) onOpenSettingsSheet()
                                        else onSummarizeVideos()
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("summarize_videos_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        disabledContainerColor = Color.Transparent,
                                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                ) {
                                    val videoCtaText = when (outputMode) {
                                        OutputMode.EXPAND -> if (isArabic) {
                                            if (videoQueue.size == 1) "توسيع الفيديو المحدد" else "توسيع ${videoQueue.size} فيديوهات معاً"
                                        } else {
                                            if (videoQueue.size == 1) "Expand Selected Video" else "Expand ${videoQueue.size} Videos Together"
                                        }
                                        OutputMode.BALANCED -> if (isArabic) {
                                            if (videoQueue.size == 1) "تحليل شامل للفيديو المحدد" else "تحليل شامل لـ ${videoQueue.size} فيديوهات"
                                        } else {
                                            if (videoQueue.size == 1) "Analyze Selected Video" else "Analyze ${videoQueue.size} Videos Together"
                                        }
                                        OutputMode.SUMMARIZE -> strings.summarizeVideosCta(videoQueue.size)
                                    }
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = videoCtaText,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Input Panel (Search OR Links)
            if (inputMode == 0) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = {
                                Text(
                                    strings.searchPlaceholder,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = strings.clear, modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_search_input")
                        )

                        Button(
                            onClick = onSearch,
                            enabled = searchQuery.isNotBlank() && !isSearching,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("video_search_button")
                        ) {
                            if (isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text(strings.searchButton, maxLines = 1)
                            }
                        }
                    }
                }

                // Smart quick-discovery topic chips
                item(key = "video_quick_topics") {
                    val quickTopics = remember(isArabic) {
                        if (isArabic) {
                            listOf("شرح الذكاء الاصطناعي", "محاضرة تاريخ", "بودكاست تطوير الذات", "ملخص كتاب", "دورة برمجة")
                        } else {
                            listOf("AI explained", "History lecture", "Deep dive podcast", "Book summary", "Coding tutorial")
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        quickTopics.forEach { topic ->
                            FilterChip(
                                selected = searchQuery.trim().equals(topic, ignoreCase = true),
                                onClick = {
                                    onSearchQueryChange(topic)
                                    onSearch()
                                },
                                label = { Text(topic, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cyanAccent.copy(alpha = 0.18f),
                                    selectedLabelColor = cyanAccent
                                ),
                                modifier = Modifier.height(36.dp)
                            )
                        }
                    }
                }

                // Search results list (YouTube-style cards)
                if (isSearching) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = strings.searchingLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else if (searchResults.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = if (hasSearched) strings.noResultsFound else strings.noResultsYet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    item(key = "video_results_toolbar") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    NeonLiveDot(color = mintAccent)
                                    NeonGlowBadge(
                                        label = if (isArabic) "${filteredResults.size} / ${searchResults.size} فيديو" else "${filteredResults.size} / ${searchResults.size} videos",
                                        accent = cyanAccent
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        filteredResults.take(5).forEach { v ->
                                            val key = "${v.platform.name}:${v.id}"
                                            if (key !in queuedKeys) onToggleVideoInQueue(v)
                                        }
                                    },
                                    enabled = !isBusy && filteredResults.any { "${it.platform.name}:${it.id}" !in queuedKeys }
                                ) {
                                    Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isArabic) "إضافة أول 5" else "Queue top 5", maxLines = 1)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    0 to if (isArabic) "كل المدد" else "All lengths",
                                    1 to if (isArabic) "قصير ≤10د" else "Short ≤10m",
                                    2 to if (isArabic) "متوسط 10–30د" else "Mid 10–30m",
                                    3 to if (isArabic) "طويل >30د" else "Long >30m"
                                ).forEach { (id, label) ->
                                    val sel = durationFilter == id
                                    FilterChip(
                                        selected = sel,
                                        onClick = { durationFilter = id },
                                        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = violetAccent.copy(alpha = 0.20f),
                                            selectedLabelColor = violetAccent
                                        ),
                                        modifier = Modifier.height(36.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (filteredResults.isEmpty()) {
                        item(key = "video_duration_empty") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = if (isArabic) "لا توجد فيديوهات تطابق هذه المدة في الصفحة الحالية — اختر «كل المدد»." else "No videos match this duration filter on this page — choose \"All lengths\".",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredResults, key = { "${it.platform.name}:${it.id}" }) { video ->
                            val isSelected = "${video.platform.name}:${video.id}" in queuedKeys
                            VideoResultCard(
                                video = video,
                                selected = isSelected,
                                openLabel = strings.openExternal,
                                selectedLabel = strings.selected,
                                selectLabel = strings.select,
                                onToggle = { onToggleVideoInQueue(video) },
                                onOpenExternal = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(video.url)))
                                    }
                                }
                            )
                        }
                    }
                    item {
                        SearchPaginationBar(
                            currentPage = currentPage,
                            pageItemCount = searchResults.size,
                            hasNextPage = hasNextPage,
                            maxVisitedPage = maxVisitedPage,
                            isLoading = isSearching,
                            onSelectPage = onSelectPage,
                            tagPrefix = "video_pagination"
                        )
                    }
                }
            } else {
                // Direct links multiline paste mode
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = linksInput,
                                onValueChange = onLinksInputChange,
                                placeholder = { Text(strings.linksPlaceholder) },
                                minLines = 4,
                                maxLines = 8,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("video_links_input")
                            )
                            Button(
                                onClick = onAddLinks,
                                enabled = linksInput.isNotBlank() && !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("video_add_links_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.addLinksButton)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun VideoResultCard(
    video: VideoItem,
    selected: Boolean,
    openLabel: String,
    selectedLabel: String,
    selectLabel: String,
    onToggle: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val accent = Color(video.platform.badgeColorHex)
    var bitmap by remember(video.thumbnailUrl) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(video.thumbnailUrl) {
        if (video.thumbnailUrl.isNotBlank()) {
            bitmap = VideoService.loadThumbnail(video.thumbnailUrl)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .testTag("video_result_${video.id.take(8)}"),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column {
            // 16:9 YouTube-style thumbnail header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = when (video.platform) {
                            VideoPlatform.YOUTUBE -> Icons.Rounded.PlayArrow
                            VideoPlatform.TIKTOK -> Icons.Rounded.Movie
                            VideoPlatform.INSTAGRAM -> Icons.Rounded.VideoLibrary
                            VideoPlatform.FACEBOOK -> Icons.Rounded.Forum
                            VideoPlatform.X -> Icons.Rounded.Tag
                        },
                        contentDescription = video.platform.displayName,
                        tint = accent.copy(alpha = 0.7f),
                        modifier = Modifier.size(48.dp)
                    )
                }

                // Platform badge top-start
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC000000),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = video.platform.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // Selection checkmark top-end
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) MaterialTheme.colorScheme.primary else Color(0xAA000000),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Icon(
                        imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (selected) selectedLabel else selectLabel,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(22.dp)
                    )
                }

                // Duration badge bottom-end
                if (video.duration.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xDD000000),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = video.duration,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Card details
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        if (video.author.isNotBlank()) add(video.author)
                        if (video.viewCount.isNotBlank()) add(video.viewCount)
                        if (video.publishedTime.isNotBlank()) add(video.publishedTime)
                    }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    AnimatedVisibility(visible = video.snippet.isNotBlank()) {
                        Text(
                            text = video.snippet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onOpenExternal,
                    modifier = Modifier.testTag("open_video_${video.id.take(8)}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = openLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoTimeRangeCard(
    useTimeRange: Boolean,
    startMin: String,
    endMin: String,
    onUseTimeRangeChange: (Boolean) -> Unit,
    onStartMinChange: (String) -> Unit,
    onEndMinChange: (String) -> Unit,
    onApplyPreset: (Int?) -> Unit
) {
    val strings = LocalAppStrings.current
    val presets = listOf(5, 10, 15, 30, 60)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (useTimeRange) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = strings.videoTimeRangeTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !useTimeRange,
                    onClick = { onApplyPreset(null) },
                    label = { Text(strings.videoFull, maxLines = 1) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("video_time_full"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
                presets.forEach { min ->
                    val isPreset = useTimeRange && (startMin.isBlank() || startMin == "0") && endMin == min.toString()
                    FilterChip(
                        selected = isPreset,
                        onClick = { onApplyPreset(min) },
                        label = { Text("0–$min ${strings.minUnitShort}", maxLines = 1) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("video_time_preset_$min"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
                FilterChip(
                    selected = useTimeRange && presets.none { (startMin.isBlank() || startMin == "0") && endMin == it.toString() },
                    onClick = { onUseTimeRangeChange(true) },
                    label = { Text(strings.videoCustomMin, maxLines = 1) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("video_time_custom")
                )
            }

            AnimatedVisibility(visible = useTimeRange) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = startMin,
                        onValueChange = { onStartMinChange(it.filter(Char::isDigit).take(4)) },
                        label = { Text(strings.fromMin) },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_start_min_input")
                    )
                    OutlinedTextField(
                        value = endMin,
                        onValueChange = { onEndMinChange(it.filter(Char::isDigit).take(4)) },
                        label = { Text(strings.toMin) },
                        placeholder = { Text("15") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_end_min_input")
                    )
                }
            }
        }
    }
}

internal fun parseVideoDurationSeconds(duration: String): Int? {
    val clean = duration.trim()
    if (clean.isEmpty()) return null
    val parts = clean.split(":").mapNotNull { it.trim().toIntOrNull() }
    return when (parts.size) {
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> null
    }
}
