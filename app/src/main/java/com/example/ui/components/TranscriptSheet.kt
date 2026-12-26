package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Subject
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.export.TranscriptExporter
import com.example.data.model.LoadedTranscript
import com.example.data.model.TranscriptExportFormat
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-text transcript viewer: lazy per-section reading, in-text search,
 * copy (all / section / AI-prompt), export to TXT/MD/HTML/DOCX/PDF files
 * (save via SAF or share), share with any app / external AI, and in-app AI actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranscriptSheet(
    loaded: LoadedTranscript?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSummarizeWithAi: () -> Unit,
    onAttachToAiChat: () -> Unit,
    onDeleteTranscript: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extra = strings.extra
    val isArabic = LocalAppLanguage.current.usesArabicUi
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isWorking by remember { mutableStateOf(false) }
    var exportMenuOpen by remember { mutableStateOf(false) }
    var shareMenuOpen by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf<TranscriptExportFormat?>(null) }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        toast(strings.copiedOk)
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val format = pendingExportFormat
        pendingExportFormat = null
        val current = loaded
        if (uri != null && format != null && current != null) {
            scope.launch {
                isWorking = true
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val out = context.contentResolver.openOutputStream(uri)
                            ?: return@runCatching false
                        out.use { TranscriptExporter.writeTo(it, current, format) }
                        true
                    }.getOrDefault(false)
                }
                isWorking = false
                toast(if (ok) extra.transcriptExportOk else extra.transcriptExportFailed)
            }
        }
    }

    // In-text search (debounced, off the main thread for huge books)
    val transcriptId = loaded?.meta?.id
    var query by remember(transcriptId) { mutableStateOf("") }
    var matchIndices by remember(transcriptId) { mutableStateOf<List<Int>>(emptyList()) }
    var isSearching by remember(transcriptId) { mutableStateOf(false) }
    LaunchedEffect(query, transcriptId) {
        val current = loaded
        val q = query.trim()
        if (current == null || q.isEmpty()) {
            matchIndices = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(250)
        val matches = withContext(Dispatchers.Default) {
            current.chunks.mapIndexedNotNull { index, chunk ->
                if (chunk.title.contains(q, ignoreCase = true) || chunk.text.contains(q, ignoreCase = true)) index else null
            }
        }
        matchIndices = matches
        isSearching = false
    }

    val listState = rememberLazyListState()
    val searching = query.trim().isNotEmpty()
    val visibleChunks: List<Pair<Int, com.example.data.model.TranscriptChunk>> = remember(loaded, searching, matchIndices) {
        val current = loaded ?: return@remember emptyList()
        if (searching) {
            matchIndices.mapNotNull { idx -> current.chunks.getOrNull(idx)?.let { idx to it } }
        } else {
            current.chunks.mapIndexed { idx, chunk -> idx to chunk }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = extra.transcriptTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = loaded?.meta?.title ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (loaded != null && !loaded.meta.isLegacyLimited && loaded.meta.id != "legacy") {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("transcript_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = extra.transcriptDelete,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (isWorking) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            val current = loaded
            when {
                isLoading -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = extra.transcriptPreparing,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                current == null -> {
                    Surface(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = extra.transcriptEmptyNotice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }

                else -> {
                    // Stats chips
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatPill(extra.transcriptWordsLabel(current.meta.wordCount))
                        StatPill(extra.transcriptChunksLabel(current.meta.chunkCount))
                        StatPill(extra.transcriptCharsLabel(current.meta.charCount))
                        if (current.meta.sourceLabel.isNotBlank()) {
                            StatPill(current.meta.sourceLabel)
                        }
                    }

                    if (current.meta.isLegacyLimited) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = extra.transcriptLegacyNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    // Search inside the book
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().testTag("transcript_search_field"),
                        placeholder = { Text(extra.transcriptSearchHint) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                        },
                        trailingIcon = {
                            if (isSearching) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    if (searching && !isSearching) {
                        Text(
                            text = extra.transcriptSearchResults(matchIndices.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Chapter/section index (normal mode only)
                    if (!searching && current.chunks.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            current.chunks.forEachIndexed { idx, chunk ->
                                val label = chunk.title.ifBlank { "${idx + 1}" }
                                Surface(
                                    modifier = Modifier
                                        .testTag("transcript_index_$idx")
                                        .clickable {
                                            scope.launch { listState.animateScrollToItem(idx) }
                                        },
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Lazy reading list (one item per section — safe for huge books)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth().testTag("transcript_list"),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(
                            items = visibleChunks,
                            key = { index, _ -> index },
                            contentType = { _, _ -> "transcript_chunk" }
                        ) { _, (originalIndex, chunk) ->
                            val words = remember(chunk.text) {
                                com.example.data.transcript.TranscriptStore.countWords(chunk.text)
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = chunk.title.ifBlank { "${originalIndex + 1}" },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = extra.transcriptWordsLabel(words),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        IconButton(
                                            onClick = { copyToClipboard(extra.transcriptCopyChunk, chunk.text) },
                                            modifier = Modifier.size(36.dp).testTag("transcript_copy_chunk_$originalIndex")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = extra.transcriptCopyChunk,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    SelectionContainer {
                                        Text(
                                            text = chunk.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Actions row 1: copy / export / share
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    isWorking = true
                                    val plain = withContext(Dispatchers.IO) { TranscriptExporter.buildPlainText(current) }
                                    isWorking = false
                                    copyToClipboard(extra.transcriptTitle, plain)
                                }
                            },
                            enabled = !isWorking,
                            modifier = Modifier.weight(1f).testTag("transcript_copy_all_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(extra.transcriptCopyAll, maxLines = 1)
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { exportMenuOpen = true },
                                enabled = !isWorking,
                                modifier = Modifier.fillMaxWidth().testTag("transcript_export_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(
                                    Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(extra.transcriptExport, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                            }
                            DropdownMenu(expanded = exportMenuOpen, onDismissRequest = { exportMenuOpen = false }) {
                                TranscriptExportFormat.entries.forEach { format ->
                                    DropdownMenuItem(
                                        text = { Text(format.label(isArabic)) },
                                        leadingIcon = { Icon(formatIcon(format), contentDescription = null) },
                                        onClick = {
                                            exportMenuOpen = false
                                            pendingExportFormat = format
                                            val fileName = "${TranscriptExporter.sanitizeFileName(current.meta.title)}_transcript.${format.extension}"
                                            saveLauncher.launch(fileName)
                                        }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { shareMenuOpen = true },
                                enabled = !isWorking,
                                modifier = Modifier.fillMaxWidth().testTag("transcript_share_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                            ) {
                                Icon(
                                    Icons.Rounded.Share,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(extra.transcriptShare, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
                            }
                            DropdownMenu(expanded = shareMenuOpen, onDismissRequest = { shareMenuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(extra.transcriptShareText) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Subject, contentDescription = null) },
                                    onClick = {
                                        shareMenuOpen = false
                                        scope.launch {
                                            isWorking = true
                                            val shared = withContext(Dispatchers.IO) {
                                                val plain = TranscriptExporter.buildPlainText(current)
                                                if (plain.length > 200_000) {
                                                    // Too large for an Intent extra — share as a Markdown file instead.
                                                    TranscriptExporter.shareFile(
                                                        context, current,
                                                        TranscriptExportFormat.MARKDOWN,
                                                        strings.shareChooserTitle
                                                    )
                                                } else {
                                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_SUBJECT, current.meta.title)
                                                        putExtra(Intent.EXTRA_TEXT, plain)
                                                    }
                                                    val chooser = Intent.createChooser(intent, strings.shareChooserTitle).apply {
                                                        if (context !is android.app.Activity) {
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        }
                                                    }
                                                    runCatching { context.startActivity(chooser) }.isSuccess
                                                }
                                            }
                                            isWorking = false
                                            if (!shared) toast(extra.transcriptExportFailed)
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(extra.transcriptShareFile) },
                                    leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                                    onClick = {
                                        shareMenuOpen = false
                                        scope.launch {
                                            isWorking = true
                                            val shared = withContext(Dispatchers.IO) {
                                                TranscriptExporter.shareFile(
                                                    context, current,
                                                    TranscriptExportFormat.MARKDOWN,
                                                    strings.shareChooserTitle
                                                )
                                            }
                                            isWorking = false
                                            if (!shared) toast(extra.transcriptExportFailed)
                                        }
                                    }
                                )
                                TranscriptExportFormat.entries.forEach { format ->
                                    DropdownMenuItem(
                                        text = { Text(format.label(isArabic)) },
                                        leadingIcon = { Icon(formatIcon(format), contentDescription = null) },
                                        onClick = {
                                            shareMenuOpen = false
                                            scope.launch {
                                                isWorking = true
                                                val shared = withContext(Dispatchers.IO) {
                                                    TranscriptExporter.shareFile(
                                                        context, current, format, strings.shareChooserTitle
                                                    )
                                                }
                                                isWorking = false
                                                if (!shared) toast(extra.transcriptExportFailed)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Actions row 2: AI — summarize in-app (full pipeline, no truncation)
                    Button(
                        onClick = onSummarizeWithAi,
                        enabled = !isWorking,
                        modifier = Modifier.fillMaxWidth().testTag("transcript_summarize_ai_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        )
                    ) {
                        Icon(Icons.Rounded.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(extra.transcriptSummarizeWithAi, maxLines = 1)
                    }

                    // Actions row 3: attach to in-app AI chat / copy ready prompt for external AI
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onAttachToAiChat,
                            enabled = !isWorking,
                            modifier = Modifier.weight(1f).testTag("transcript_attach_chat_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(extra.transcriptSendToAiChat, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isWorking = true
                                    val prompt = withContext(Dispatchers.IO) {
                                        extra.transcriptAiPromptIntro + TranscriptExporter.buildPlainText(current)
                                    }
                                    isWorking = false
                                    copyToClipboard(extra.transcriptCopyAiPrompt, prompt)
                                }
                            },
                            enabled = !isWorking,
                            modifier = Modifier.weight(1f).testTag("transcript_copy_ai_prompt_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(extra.transcriptCopyAiPrompt, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(extra.transcriptDelete) },
            text = { Text(extra.transcriptDeleteConfirm) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteTranscript()
                    }
                ) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun StatPill(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

private fun formatIcon(format: TranscriptExportFormat): ImageVector = when (format) {
    TranscriptExportFormat.TXT -> Icons.AutoMirrored.Rounded.Subject
    TranscriptExportFormat.MARKDOWN -> Icons.Rounded.Code
    TranscriptExportFormat.HTML -> Icons.Rounded.Language
    TranscriptExportFormat.PDF -> Icons.Rounded.PictureAsPdf
    TranscriptExportFormat.DOCX -> Icons.Rounded.Description
}
