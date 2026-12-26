package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.SummaryEntity
import com.example.data.model.AppLanguage
import com.example.data.model.SummaryStyle
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.neonCyanAccent
import java.io.File
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MARKDOWN_STRIP_REGEX = Regex("[#*_>`]")

private data class LibraryCardUi(
    val entity: SummaryEntity,
    val style: SummaryStyle,
    val plainSnippet: String,
    val formattedDate: String,
    val tags: List<String>,
    val linkDomain: String
)

@Composable
fun LibraryScreen(
    summaries: List<SummaryEntity>,
    onOpenSummary: (SummaryEntity) -> Unit,
    onToggleFavorite: (SummaryEntity) -> Unit,
    onShareSummary: (SummaryEntity) -> Unit,
    onDeleteSummary: (SummaryEntity) -> Unit,
    onUpdateOrganization: (Long, String, String) -> Unit = { _, _, _ -> },
    onUpdateMetadata: (Long, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onSaveCoverImage: (Long, Uri, (String) -> Unit) -> Unit = { _, _, _ -> },
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onOpenTranscript: (SummaryEntity) -> Unit = {},
    studyStats: com.example.data.model.StudyStatsSnapshot? = null,
    trashCount: Int = 0,
    onOpenGlobalSearch: () -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onSynthesizeSelected: (List<SummaryEntity>) -> Unit = {},
    onGoToSummarize: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val isArabic = language.usesArabicUi
    val context = LocalContext.current
    val cyanAccent = neonCyanAccent()
    var query by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var selectedFolder by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<SummaryEntity?>(null) }
    var pendingOrganize by remember { mutableStateOf<SummaryEntity?>(null) }
    var pendingEdit by remember { mutableStateOf<SummaryEntity?>(null) }
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }

    val favoriteCount = remember(summaries) { summaries.count { it.isFavorite } }
    val folders = remember(summaries) {
        summaries.mapNotNull { it.folder.trim().takeIf { f -> f.isNotEmpty() } }.distinct().sorted()
    }

    val filtered = remember(summaries, query, favoritesOnly, selectedFolder) {
        val q = query.trim().lowercase()
        summaries.filter { item ->
            (!favoritesOnly || item.isFavorite) &&
                (selectedFolder.isEmpty() || item.folder.equals(selectedFolder, ignoreCase = true)) &&
                (q.isEmpty() ||
                    item.documentTitle.lowercase().contains(q) ||
                    item.nickname.lowercase().contains(q) ||
                    item.customLink.lowercase().contains(q) ||
                    item.markdownContent.lowercase().contains(q) ||
                    item.scopeLabel.lowercase().contains(q) ||
                    item.folder.lowercase().contains(q) ||
                    item.tags.lowercase().contains(q))
        }
    }

    // Pre-compute regex/date/style/domain once per list change so scrolling stays 120fps
    val cardItems = remember(filtered, language) {
        val locale = if (language.isAncient) Locale.US else Locale.forLanguageTag(language.code)
        val dateFmt = runCatching { SimpleDateFormat("d MMM yyyy • HH:mm", locale) }.getOrNull()
        filtered.map { entity ->
            val st = runCatching { SummaryStyle.valueOf(entity.styleName) }
                .getOrDefault(SummaryStyle.BULLET_POINTS)
            val snippet = entity.markdownContent.replace(MARKDOWN_STRIP_REGEX, "").take(160)
            val formatted = runCatching { dateFmt?.format(Date(entity.createdAtMillis)).orEmpty() }.getOrDefault("")
            val tags = entity.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(2)
            val domain = extractSafeLinkDomain(entity.customLink)
            LibraryCardUi(entity, st, snippet, formatted, tags, domain)
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.libraryTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row {
                    IconButton(
                        onClick = onOpenGlobalSearch,
                        modifier = Modifier.testTag("library_global_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = strings.extra.globalSearchTitle,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenTrash,
                        modifier = Modifier.testTag("library_trash_button")
                    ) {
                        androidx.compose.material3.BadgedBox(
                            badge = {
                                if (trashCount > 0) {
                                    androidx.compose.material3.Badge { Text("$trashCount") }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = strings.extra.trashTitle,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (summaries.size >= 2) {
                        IconButton(
                            onClick = {
                                isMultiSelectMode = !isMultiSelectMode
                                if (!isMultiSelectMode) selectedIds = emptySet()
                            },
                            modifier = Modifier.testTag("library_multiselect_toggle")
                        ) {
                            Icon(
                                imageVector = if (isMultiSelectMode) Icons.Rounded.Close else Icons.Rounded.Checklist,
                                contentDescription = strings.extra.selectMultipleBtn,
                                tint = if (isMultiSelectMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onExportBackup,
                        modifier = Modifier.testTag("library_export_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Backup,
                            contentDescription = strings.backupExportBtn,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onImportBackup,
                        modifier = Modifier.testTag("library_import_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = strings.backupImportBtn,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            if (studyStats != null && (studyStats.totalSummaries > 0 || studyStats.totalQuizzesTaken > 0 || studyStats.totalFlashcardsReviewed > 0)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "🔥 ${studyStats.currentStreakDays}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(strings.extra.statsStreakDays(studyStats.currentStreakDays), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${studyStats.totalSummaries}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(strings.extra.statsSummariesLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${studyStats.averageQuizPercent}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(strings.extra.statsQuizAvgLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${studyStats.totalFlashcardsReviewed}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(strings.extra.statsReviewedLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (isMultiSelectMode) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${selectedIds.size} ${strings.selected}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Button(
                            onClick = {
                                val chosen = summaries.filter { it.id in selectedIds }
                                if (chosen.size >= 2) {
                                    onSynthesizeSelected(chosen)
                                    isMultiSelectMode = false
                                    selectedIds = emptySet()
                                }
                            },
                            enabled = selectedIds.size >= 2,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("library_synthesize_button")
                        ) {
                            Text(strings.extra.synthesizeBtn)
                        }
                    }
                }
            }

            if (summaries.isNotEmpty()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(strings.librarySearchPlaceholder) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !favoritesOnly && selectedFolder.isEmpty(),
                        onClick = {
                            favoritesOnly = false
                            selectedFolder = ""
                        },
                        label = { Text(strings.libraryFilterAll(summaries.size)) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("library_filter_all"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        leadingIcon = {
                            Icon(
                                imageVector = if (favoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(strings.libraryFilterFavorites(favoriteCount)) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("library_filter_favorites"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                    folders.forEach { folder ->
                        FilterChip(
                            selected = selectedFolder == folder,
                            onClick = { selectedFolder = if (selectedFolder == folder) "" else folder },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (selectedFolder == folder) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(folder, maxLines = 1) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Icon(
                                imageVector = if (favoritesOnly && query.isBlank()) Icons.Rounded.StarOutline else Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(22.dp)
                                    .size(44.dp)
                            )
                        }
                        Text(
                            text = when {
                                summaries.isEmpty() -> strings.libraryEmpty
                                favoritesOnly && query.isBlank() -> strings.libraryFavoritesEmpty
                                else -> strings.noResultsFound
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                summaries.isEmpty() -> strings.libraryEmptyDesc
                                favoritesOnly && query.isBlank() -> strings.libraryFavoritesEmptyDesc
                                else -> strings.libraryNoMatchHint
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (summaries.isEmpty()) {
                            Button(
                                onClick = onGoToSummarize,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("library_empty_cta"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(strings.libraryEmptyCta)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(cardItems, key = { it.entity.id }, contentType = { "summary_card" }) { card ->
                        val item = card.entity
                        val style = card.style
                        val isSelectedItem = item.id in selectedIds
                        val imageModel: Any? = remember(item.imageUri) { resolveCoverImageModel(item.imageUri) }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isMultiSelectMode) {
                                        selectedIds = if (isSelectedItem) selectedIds - item.id else selectedIds + item.id
                                    } else {
                                        onOpenSummary(item)
                                    }
                                }
                                .testTag("library_item_${item.id}"),
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelectedItem) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = if (isSelectedItem || item.isFavorite) 1.5.dp else 1.dp,
                                color = when {
                                    isSelectedItem -> MaterialTheme.colorScheme.primary
                                    item.isFavorite -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (imageModel != null) {
                                        AsyncImage(
                                            model = imageModel,
                                            contentDescription = item.documentTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(58.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        if (item.nickname.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = cyanAccent.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, cyanAccent.copy(alpha = 0.45f))
                                            ) {
                                                Text(
                                                    text = item.nickname,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = cyanAccent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.documentTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.formatLabel} • ${item.scopeLabel} • ${card.formattedDate}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                // Compact action row (keeps title wide & prevents crowded overlap)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (card.linkDomain.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                            modifier = Modifier
                                                .clickable {
                                                    runCatching {
                                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.customLink))
                                                        context.startActivity(intent)
                                                    }
                                                }
                                                .testTag("open_link_summary_${item.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Link,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = card.linkDomain,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.OpenInNew,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.width(1.dp))
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onOpenTranscript(item) },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("transcript_summary_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Description,
                                                contentDescription = strings.extra.transcriptOpenBtn,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingEdit = item },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("edit_summary_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = if (isArabic) "تعديل الاسم والصورة والرابط" else "Rename & customize",
                                                tint = cyanAccent,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingOrganize = item },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("organize_summary_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Folder,
                                                contentDescription = strings.folderEditTitle,
                                                tint = if (item.folder.isNotBlank()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onToggleFavorite(item) },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("favorite_summary_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                                contentDescription = if (item.isFavorite) strings.removeFromFavorites else strings.addToFavorites,
                                                tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onShareSummary(item) },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("share_summary_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = strings.share,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { pendingDelete = item },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("delete_summary_${item.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = strings.delete,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = card.plainSnippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = strings.styleShortTitle(style),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = strings.libraryItemStats(item.chunksProcessed, item.sourceWords),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (item.folder.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = "📁 ${item.folder}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    card.tags.forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Text(
                                                text = "#$tag",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    if (item.cloudId.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CloudDone,
                                                    contentDescription = strings.auth.cloudProtectedBadge,
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = strings.auth.cloudProtectedBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    maxLines = 1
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
        }
    }

    pendingEdit?.let { target ->
        var titleDraft by remember(target.id) { mutableStateOf(target.documentTitle) }
        var nicknameDraft by remember(target.id) { mutableStateOf(target.nickname) }
        var imageUriDraft by remember(target.id) { mutableStateOf(target.imageUri) }
        var linkDraft by remember(target.id) { mutableStateOf(target.customLink) }
        val coverPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { pickedUri ->
            if (pickedUri != null) {
                onSaveCoverImage(target.id, pickedUri) { savedPath ->
                    imageUriDraft = savedPath
                }
            }
        }
        val previewModel = remember(imageUriDraft) { resolveCoverImageModel(imageUriDraft) }
        val isLinkInvalid = linkDraft.isNotBlank() &&
            !(linkDraft.trim().startsWith("https://", true) || linkDraft.trim().startsWith("http://", true))
        val isImageUrlInvalid = imageUriDraft.isNotBlank() &&
            previewModel == null

        AlertDialog(
            onDismissRequest = { pendingEdit = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    if (isArabic) "تخصيص العنصر (اسم / لقب / صورة / رابط)" else "Customize Item",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text(if (isArabic) "الاسم (Rename)" else "Title (Rename)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_edit_title_input")
                    )
                    OutlinedTextField(
                        value = nicknameDraft,
                        onValueChange = { nicknameDraft = it },
                        label = { Text(if (isArabic) "لقب أو اسم مختصر (Nickname)" else "Nickname / Short Tag") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_edit_nickname_input")
                    )
                    if (previewModel != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = previewModel,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                            )
                            TextButton(onClick = { imageUriDraft = "" }) {
                                Text(if (isArabic) "إزالة الصورة" else "Remove photo")
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            coverPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .testTag("library_pick_cover_button")
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isArabic) "اختيار صورة من المعرض" else "Pick cover image from Gallery")
                    }
                    OutlinedTextField(
                        value = if (imageUriDraft.startsWith("/")) "" else imageUriDraft,
                        onValueChange = { imageUriDraft = it },
                        label = { Text(if (isArabic) "أو رابط صورة (https://...)" else "Or image URL (https://...)") },
                        singleLine = true,
                        isError = isImageUrlInvalid,
                        supportingText = if (isImageUrlInvalid) {
                            { Text(if (isArabic) "استخدم رابط http/https صحيح" else "Enter a valid http/https image URL") }
                        } else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = linkDraft,
                        onValueChange = { linkDraft = it },
                        label = { Text(if (isArabic) "رابط مخصص (https://...)" else "Custom link (https://...)") },
                        singleLine = true,
                        isError = isLinkInvalid,
                        supportingText = if (isLinkInvalid) {
                            { Text(if (isArabic) "يجب أن يبدأ الرابط بـ http:// أو https://" else "Link must start with http:// or https://") }
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_edit_link_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = titleDraft.trim().isNotEmpty() && !isLinkInvalid && !isImageUrlInvalid,
                    onClick = {
                        onUpdateMetadata(
                            target.id,
                            titleDraft.trim(),
                            nicknameDraft.trim(),
                            imageUriDraft.trim(),
                            linkDraft.trim()
                        )
                        pendingEdit = null
                    },
                    modifier = Modifier.testTag("library_edit_save_button")
                ) {
                    Text(if (isArabic) "حفظ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingEdit = null }) { Text(strings.cancel) }
            }
        )
    }

    pendingOrganize?.let { target ->
        var folderDraft by remember(target.id) { mutableStateOf(target.folder) }
        var tagsDraft by remember(target.id) { mutableStateOf(target.tags) }
        AlertDialog(
            onDismissRequest = { pendingOrganize = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(strings.folderEditTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = folderDraft,
                        onValueChange = { folderDraft = it },
                        label = { Text(strings.folderInputLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tagsDraft,
                        onValueChange = { tagsDraft = it },
                        label = { Text(strings.tagsInputLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateOrganization(target.id, folderDraft, tagsDraft)
                        pendingOrganize = null
                    }
                ) {
                    Text(strings.apply)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingOrganize = null }) { Text(strings.cancel) }
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(strings.deleteSummaryTitle) },
            text = { Text(strings.deleteSummaryBody(target.documentTitle)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSummary(target)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(strings.cancel) }
            }
        )
    }
}

private fun resolveCoverImageModel(raw: String): Any? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    if (value.startsWith("https://", true) || value.startsWith("http://", true)) return value
    if (value.startsWith("/")) {
        val file = File(value)
        return if (file.exists()) file else null
    }
    if (value.startsWith("file://")) {
        val path = runCatching { Uri.parse(value).path }.getOrNull() ?: return null
        val file = File(path)
        return if (file.exists()) file else null
    }
    return null
}

private fun extractSafeLinkDomain(raw: String): String {
    val v = raw.trim()
    if (!(v.startsWith("https://", true) || v.startsWith("http://", true))) return ""
    return runCatching {
        URI(v).host?.removePrefix("www.").orEmpty().ifBlank { v.take(24) }
    }.getOrDefault(v.take(24))
}

private fun formatLocalizedDate(millis: Long, language: AppLanguage): String {
    val locale = if (language.isAncient) Locale.US else Locale.forLanguageTag(language.code)
    return runCatching {
        SimpleDateFormat("d MMM yyyy • HH:mm", locale).format(Date(millis))
    }.getOrDefault("")
}
