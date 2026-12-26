package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.data.model.ApiSettings
import com.example.data.model.OutputMode
import com.example.data.model.PipelineProgress
import com.example.data.model.ResearchDepth
import com.example.data.model.SourceTrustTier
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import com.example.data.web.WebPageItem
import com.example.data.web.WebService
import com.example.ui.components.CompactOutputConfiguratorCard
import com.example.ui.components.PipelineProgressCard
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.LuxuryTokens
import com.example.ui.theme.NeonGlowBadge
import com.example.ui.theme.NeonLiveDot
import com.example.ui.theme.neonCyanAccent
import com.example.ui.theme.neonMintAccent
import com.example.ui.theme.neonVioletAccent
import com.example.ui.components.SearchPaginationBar
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.ResearchStrings

@Composable
fun WebScreen(
    settings: ApiSettings,
    searchQuery: String,
    searchResults: List<WebPageItem>,
    currentPage: Int = 1,
    maxVisitedPage: Int = 1,
    hasNextPage: Boolean = false,
    hasSearched: Boolean,
    isSearching: Boolean,
    linksInput: String,
    webQueue: List<WebPageItem>,
    webError: String?,
    isBusy: Boolean,
    pipelineProgress: PipelineProgress,
    outputMode: OutputMode,
    selectedStyle: SummaryStyle,
    targetSizeUnit: TargetSizeUnit,
    targetSizeValue: String,
    webWordCounts: Map<String, Int>,
    webSourceNotes: Map<String, String>,
    isCheckingWordCounts: Boolean,
    researchTopic: String = "",
    researchDepth: ResearchDepth = ResearchDepth.STANDARD,
    researchStrictVerified: Boolean = false,
    onSearchQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSelectPage: (Int) -> Unit = {},
    onLinksInputChange: (String) -> Unit,
    onAddLinks: () -> Unit,
    onToggleInQueue: (WebPageItem) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    onClearQueue: () -> Unit,
    onCheckWordCounts: () -> Unit,
    onDismissError: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    onSummarizeWeb: () -> Unit,
    onResearchTopicChange: (String) -> Unit = {},
    onResearchDepthChange: (ResearchDepth) -> Unit = {},
    onResearchStrictVerifiedChange: (Boolean) -> Unit = {},
    onStartDeepResearch: () -> Unit = {},
    onCancelPipeline: () -> Unit,
    onOutputModeChange: (OutputMode) -> Unit,
    onTargetSizeUnitChange: (TargetSizeUnit) -> Unit,
    onTargetSizeValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isArabic = LocalAppLanguage.current.usesArabicUi
    val cyanAccent = neonCyanAccent()
    val mintAccent = neonMintAccent()
    val violetAccent = neonVioletAccent()
    val context = LocalContext.current
    var inputMode by rememberSaveable { mutableIntStateOf(0) } // 0 = search, 1 = links, 2 = deep research
    var selectedTrustFilter by rememberSaveable { mutableStateOf<SourceTrustTier?>(null) }
    var sortMode by rememberSaveable { mutableIntStateOf(0) } // 0 = trust grouped, 1 = search order, 2 = richest snippet

    val orderedTiers = remember {
        listOf(
            SourceTrustTier.VERIFIED_ACADEMIC,
            SourceTrustTier.VERIFIED_OFFICIAL,
            SourceTrustTier.TRUSTED_ENCYCLOPEDIA,
            SourceTrustTier.ACADEMIC_PREPRINT,
            SourceTrustTier.REPUTABLE_MEDIA,
            SourceTrustTier.GENERAL_WEB
        )
    }

    val groupedResults = remember(searchResults) {
        val byTier = searchResults.groupBy { it.trustTier }
        orderedTiers.mapNotNull { tier ->
            val list = byTier[tier]
            if (list.isNullOrEmpty()) null else tier to list
        }
    }

    val filteredFlatResults = remember(searchResults, selectedTrustFilter, sortMode) {
        val base = if (selectedTrustFilter == null) searchResults else searchResults.filter { it.trustTier == selectedTrustFilter }
        when (sortMode) {
            2 -> base.sortedByDescending { it.snippet.length }
            else -> base
        }
    }

    LaunchedEffect(searchResults) {
        if (selectedTrustFilter != null && searchResults.none { it.trustTier == selectedTrustFilter }) {
            selectedTrustFilter = null
        }
    }

    val queuedUrls = remember(webQueue) { webQueue.map { it.url }.toSet() }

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
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, com.example.ui.theme.LuxuryTokens.subtleBorderBrush)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.webHeader,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = strings.webSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Search vs Paste URLs vs Deep Research toggle
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = inputMode == 0,
                        onClick = { inputMode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 3),
                        icon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("web_mode_search")
                    ) {
                        Text(strings.modeSearch, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = inputMode == 1,
                        onClick = { inputMode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 3),
                        icon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("web_mode_links")
                    ) {
                        Text(strings.modeLinks, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = inputMode == 2,
                        onClick = {
                            if (researchTopic.isBlank() && searchQuery.isNotBlank()) {
                                onResearchTopicChange(searchQuery)
                            }
                            inputMode = 2
                        },
                        shape = SegmentedButtonDefaults.itemShape(2, 3),
                        icon = { Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("web_mode_deep_research")
                    ) {
                        Text(strings.research.modeLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            item {
                CompactOutputConfiguratorCard(
                    selectedMode = outputMode,
                    selectedStyle = selectedStyle,
                    selectedUnit = targetSizeUnit,
                    valueText = targetSizeValue,
                    onModeChange = onOutputModeChange,
                    onUnitChange = onTargetSizeUnitChange,
                    onValueChange = onTargetSizeValueChange,
                    tagPrefix = "web_output"
                )
            }

            if (isBusy) {
                item {
                    PipelineProgressCard(
                        progress = pipelineProgress,
                        onCancel = onCancelPipeline
                    )
                }
            }

            if (!webError.isNullOrBlank()) {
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
                                text = webError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissError,
                                modifier = Modifier.testTag("web_dismiss_error")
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

            // Selected queue card + Summarize CTA
            if (webQueue.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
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
                                    text = "${strings.selectedWebTitle} (${webQueue.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                TextButton(
                                    onClick = onClearQueue,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("web_clear_queue")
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
                                webQueue.forEach { page ->
                                    val wc = webWordCounts[page.url]
                                    val note = webSourceNotes[page.url].orEmpty()
                                    val suffix = if (wc != null) strings.queueWordSuffix(wc) else ""
                                    InputChip(
                                        selected = true,
                                        onClick = { if (!isBusy) onRemoveFromQueue(page.url) },
                                        label = {
                                            Text(
                                                text = page.domain.ifBlank { page.title }.take(22) + suffix +
                                                    if (note.isNotBlank() && wc != null) " ($note)" else "",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(Icons.Rounded.Close, contentDescription = strings.remove, modifier = Modifier.size(16.dp))
                                        },
                                        colors = InputChipDefaults.inputChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }

                            val totalWebWords = remember(webQueue, webWordCounts) {
                                webQueue.sumOf { webWordCounts[it.url] ?: 0 }
                            }
                            val hasAnyWebCount = remember(webQueue, webWordCounts) {
                                webQueue.any { webWordCounts.containsKey(it.url) }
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
                                        .testTag("web_check_word_counts_button")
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
                                if (hasAnyWebCount) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = strings.totalExtractedWordsLabel(totalWebWords),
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
                                        else onSummarizeWeb()
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("summarize_web_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        disabledContainerColor = Color.Transparent,
                                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                ) {
                                    val webCtaText = when (outputMode) {
                                        OutputMode.EXPAND -> if (isArabic) {
                                            if (webQueue.size == 1) "توسيع الموقع المحدد" else "توسيع ${webQueue.size} مواقع معاً"
                                        } else {
                                            if (webQueue.size == 1) "Expand Selected Page" else "Expand ${webQueue.size} Pages Together"
                                        }
                                        OutputMode.BALANCED -> if (isArabic) {
                                            if (webQueue.size == 1) "تحليل شامل للموقع المحدد" else "تحليل شامل لـ ${webQueue.size} مواقع"
                                        } else {
                                            if (webQueue.size == 1) "Analyze Selected Page" else "Analyze ${webQueue.size} Pages Together"
                                        }
                                        OutputMode.SUMMARIZE -> strings.summarizeWebCta(webQueue.size)
                                    }
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = webCtaText,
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
                            placeholder = { Text(strings.webSearchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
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
                                focusedBorderColor = MaterialTheme.colorScheme.secondary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("web_search_input")
                        )

                        Button(
                            onClick = onSearch,
                            enabled = searchQuery.isNotBlank() && !isSearching,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("web_search_button")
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

                // Smart quick-research topic chips
                item(key = "web_quick_topics") {
                    val quickTopics = remember(isArabic) {
                        if (isArabic) {
                            listOf("أحدث أبحاث الذكاء الاصطناعي", "تاريخ الحضارات القديمة", "مقارنة علمية", "الاقتصاد العالمي", "مقالات طبية موثقة")
                        } else {
                            listOf("Latest AI research", "Ancient history review", "Peer-reviewed science", "Global economics", "Medical overview")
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
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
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
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = if (hasSearched) strings.noResultsFound else strings.noWebResultsYet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    item(key = "web_trust_filter_bar") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    NeonLiveDot(color = mintAccent)
                                    NeonGlowBadge(
                                        label = if (isArabic) "${filteredFlatResults.size} مصدر" else "${filteredFlatResults.size} sources",
                                        accent = cyanAccent
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        filteredFlatResults.take(6).forEach { page ->
                                            if (page.url !in queuedUrls) onToggleInQueue(page)
                                        }
                                    },
                                    enabled = !isBusy && filteredFlatResults.any { it.url !in queuedUrls }
                                ) {
                                    Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isArabic) "إضافة أول 6" else "Queue top 6", maxLines = 1)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    0 to if (isArabic) "مرتب بالثقة" else "By trust",
                                    1 to if (isArabic) "ترتيب البحث" else "Search order",
                                    2 to if (isArabic) "الأغنى نصاً" else "Richest text"
                                ).forEach { (id, label) ->
                                    FilterChip(
                                        selected = sortMode == id,
                                        onClick = { sortMode = id },
                                        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = violetAccent.copy(alpha = 0.20f),
                                            selectedLabelColor = violetAccent
                                        ),
                                        modifier = Modifier.height(36.dp)
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.research.groupedByTrustHint,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedTrustFilter == null,
                                    onClick = { selectedTrustFilter = null },
                                    label = {
                                        Text(
                                            text = strings.research.filterAllLabel(searchResults.size),
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("trust_filter_all")
                                )
                                groupedResults.forEach { (tier, tierItems) ->
                                    val isSelected = selectedTrustFilter == tier
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedTrustFilter = if (isSelected) null else tier
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = trustTierIcon(tier),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "${resolveTrustTierLabel(tier, strings.research)} (${tierItems.size})",
                                                maxLines = 1
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = trustTierContainerColor(tier),
                                            selectedLabelColor = trustTierContentColor(tier),
                                            selectedLeadingIconColor = trustTierContentColor(tier)
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("trust_filter_${tier.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    if (sortMode == 0) {
                        val visibleGroups = if (selectedTrustFilter == null) {
                            groupedResults
                        } else {
                            groupedResults.filter { it.first == selectedTrustFilter }
                        }

                        visibleGroups.forEach { (tier, tierPages) ->
                            item(key = "trust_header_${tier.name}") {
                                TrustTierGroupHeader(
                                    tier = tier,
                                    count = tierPages.size,
                                    researchStrings = strings.research
                                )
                            }
                            items(tierPages, key = { it.url }) { page ->
                                val selected = page.url in queuedUrls
                                WebResultCard(
                                    page = page,
                                    selected = selected,
                                    openLabel = strings.openSite,
                                    selectedLabel = strings.selected,
                                    selectLabel = strings.select,
                                    onToggle = { onToggleInQueue(page) },
                                    onOpenExternal = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page.url)))
                                        }
                                    }
                                )
                            }
                        }
                    } else {
                        items(filteredFlatResults, key = { it.url }) { page ->
                            val selected = page.url in queuedUrls
                            WebResultCard(
                                page = page,
                                selected = selected,
                                openLabel = strings.openSite,
                                selectedLabel = strings.selected,
                                selectLabel = strings.select,
                                onToggle = { onToggleInQueue(page) },
                                onOpenExternal = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page.url)))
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
                            tagPrefix = "web_pagination"
                        )
                    }
                }
            } else if (inputMode == 1) {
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
                                placeholder = { Text(strings.webLinksPlaceholder) },
                                minLines = 4,
                                maxLines = 8,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("web_links_input")
                            )
                            Button(
                                onClick = onAddLinks,
                                enabled = linksInput.isNotBlank() && !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("web_add_links_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.addLinksButton)
                            }
                        }
                    }
                }
            } else {
                // Deep Research mode
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.TravelExplore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(8.dp)
                                            .size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.research.cardTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = strings.research.cardSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = researchTopic,
                                onValueChange = onResearchTopicChange,
                                label = { Text(strings.research.topicLabel) },
                                placeholder = { Text(strings.research.topicPlaceholder) },
                                trailingIcon = {
                                    if (researchTopic.isNotEmpty()) {
                                        IconButton(onClick = { onResearchTopicChange("") }) {
                                            Icon(Icons.Rounded.Close, contentDescription = strings.clear, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                },
                                minLines = 2,
                                maxLines = 4,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    if (!isBusy && researchTopic.isNotBlank()) {
                                        if (!settings.hasValidKeyOrLocal) onOpenSettingsSheet()
                                        else onStartDeepResearch()
                                    }
                                }),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("research_topic_input")
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = strings.research.depthLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ResearchDepth.entries.forEach { depth ->
                                        val label = when (depth) {
                                            ResearchDepth.QUICK -> strings.research.depthQuick
                                            ResearchDepth.STANDARD -> strings.research.depthStandard
                                            ResearchDepth.DEEP -> strings.research.depthDeep
                                        }
                                        val selected = researchDepth == depth
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onResearchDepthChange(depth) },
                                            label = { Text(label, maxLines = 1) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("research_depth_${depth.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            // Strict Verified Sources Only toggle
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (researchStrictVerified) MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onResearchStrictVerifiedChange(!researchStrictVerified) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = if (researchStrictVerified) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.research.strictVerifiedToggle,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = strings.research.verifiedPriorityDesc,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = researchStrictVerified,
                                        onCheckedChange = onResearchStrictVerifiedChange,
                                        modifier = Modifier.testTag("research_strict_verified_switch")
                                    )
                                }
                            }

                            Text(
                                text = strings.research.focusHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = {
                                    if (!settings.hasValidKeyOrLocal) onOpenSettingsSheet()
                                    else onStartDeepResearch()
                                },
                                enabled = researchTopic.isNotBlank() && !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("start_deep_research_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.research.startCta,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
private fun WebResultCard(
    page: WebPageItem,
    selected: Boolean,
    openLabel: String,
    selectedLabel: String,
    selectLabel: String,
    onToggle: () -> Unit,
    onOpenExternal: () -> Unit
) {
    var favicon by remember(page.faviconUrl) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(page.faviconUrl) {
        if (page.faviconUrl.isNotBlank()) {
            favicon = WebService.loadFavicon(page.faviconUrl)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .testTag("web_result_${page.id.take(8)}"),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = favicon
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = page.domain,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = page.domain,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        val tierLabel = resolveTrustTierLabel(page.trustTier, LocalAppStrings.current.research)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = trustTierContainerColor(page.trustTier)
                        ) {
                            Text(
                                text = tierLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = trustTierContentColor(page.trustTier),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = if (page.sourceEngine.isNotBlank()) "${page.sourceEngine} • ${page.url}" else page.url,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (selected) selectedLabel else selectLabel,
                    tint = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }

            Text(
                text = page.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = page.snippet.ifBlank { page.url },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onOpenExternal,
                    modifier = Modifier.testTag("open_web_${page.id.take(8)}")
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
private fun TrustTierGroupHeader(
    tier: SourceTrustTier,
    count: Int,
    researchStrings: ResearchStrings
) {
    val container = trustTierContainerColor(tier)
    val content = trustTierContentColor(tier)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("trust_group_header_${tier.name.lowercase()}"),
        shape = RoundedCornerShape(14.dp),
        color = container.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, content.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = container
            ) {
                Icon(
                    imageVector = trustTierIcon(tier),
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier
                        .padding(6.dp)
                        .size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resolveTrustTierLabel(tier, researchStrings),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = resolveTrustTierDescription(tier, researchStrings),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = container
            ) {
                Text(
                    text = researchStrings.groupCountLabel(count),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = content,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private fun trustTierIcon(tier: SourceTrustTier) = when (tier) {
    SourceTrustTier.VERIFIED_ACADEMIC -> Icons.Rounded.School
    SourceTrustTier.VERIFIED_OFFICIAL -> Icons.Rounded.VerifiedUser
    SourceTrustTier.TRUSTED_ENCYCLOPEDIA -> Icons.AutoMirrored.Rounded.MenuBook
    SourceTrustTier.ACADEMIC_PREPRINT -> Icons.Rounded.Analytics
    SourceTrustTier.REPUTABLE_MEDIA -> Icons.Rounded.Newspaper
    SourceTrustTier.GENERAL_WEB -> Icons.Rounded.Public
}

@Composable
private fun trustTierContainerColor(tier: SourceTrustTier) = when (tier) {
    SourceTrustTier.VERIFIED_ACADEMIC -> MaterialTheme.colorScheme.primaryContainer
    SourceTrustTier.VERIFIED_OFFICIAL -> MaterialTheme.colorScheme.secondaryContainer
    SourceTrustTier.TRUSTED_ENCYCLOPEDIA -> MaterialTheme.colorScheme.tertiaryContainer
    SourceTrustTier.ACADEMIC_PREPRINT -> MaterialTheme.colorScheme.surfaceContainerHighest
    SourceTrustTier.REPUTABLE_MEDIA -> MaterialTheme.colorScheme.surfaceContainerHighest
    SourceTrustTier.GENERAL_WEB -> MaterialTheme.colorScheme.surfaceContainerHigh
}

@Composable
private fun trustTierContentColor(tier: SourceTrustTier) = when (tier) {
    SourceTrustTier.VERIFIED_ACADEMIC -> MaterialTheme.colorScheme.onPrimaryContainer
    SourceTrustTier.VERIFIED_OFFICIAL -> MaterialTheme.colorScheme.onSecondaryContainer
    SourceTrustTier.TRUSTED_ENCYCLOPEDIA -> MaterialTheme.colorScheme.onTertiaryContainer
    SourceTrustTier.ACADEMIC_PREPRINT -> MaterialTheme.colorScheme.tertiary
    SourceTrustTier.REPUTABLE_MEDIA -> MaterialTheme.colorScheme.primary
    SourceTrustTier.GENERAL_WEB -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun resolveTrustTierLabel(tier: SourceTrustTier, research: ResearchStrings): String = when (tier) {
    SourceTrustTier.VERIFIED_ACADEMIC -> research.tierAcademic
    SourceTrustTier.VERIFIED_OFFICIAL -> research.tierOfficial
    SourceTrustTier.TRUSTED_ENCYCLOPEDIA -> research.tierReference
    SourceTrustTier.ACADEMIC_PREPRINT -> research.tierPreprint
    SourceTrustTier.REPUTABLE_MEDIA -> research.tierTrusted
    SourceTrustTier.GENERAL_WEB -> research.tierWeb
}

private fun resolveTrustTierDescription(tier: SourceTrustTier, research: ResearchStrings): String = when (tier) {
    SourceTrustTier.VERIFIED_ACADEMIC -> research.tierAcademicDesc
    SourceTrustTier.VERIFIED_OFFICIAL -> research.tierOfficialDesc
    SourceTrustTier.TRUSTED_ENCYCLOPEDIA -> research.tierReferenceDesc
    SourceTrustTier.ACADEMIC_PREPRINT -> research.tierPreprintDesc
    SourceTrustTier.REPUTABLE_MEDIA -> research.tierTrustedDesc
    SourceTrustTier.GENERAL_WEB -> research.tierWebDesc
}
