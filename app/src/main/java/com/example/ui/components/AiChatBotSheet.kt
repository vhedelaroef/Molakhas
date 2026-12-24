package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import android.app.Activity
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiChatBotService
import com.example.data.local.AiChatSessionEntity
import com.example.data.model.AiChatMessage
import com.example.data.model.AiChatSourceRef
import com.example.data.model.ChatSpeedMode
import com.example.data.model.NotebookPersona
import com.example.data.model.SourceTrustTier
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.ResearchStrings
import com.example.ui.theme.LuxuryTokens
import com.example.ui.theme.NeonGlowBadge
import com.example.ui.theme.neonCyanAccent
import com.example.ui.theme.neonGoldAccent
import com.example.ui.theme.neonMintAccent
import com.example.ui.theme.neonVioletAccent
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatBotSheet(
    messages: List<AiChatMessage>,
    inputText: String,
    webSearchEnabled: Boolean,
    verifiedOnly: Boolean,
    isBusy: Boolean,
    statusText: String,
    fontSizeSp: Float,
    onInputChange: (String) -> Unit,
    onToggleWebSearch: (Boolean) -> Unit,
    onToggleVerifiedOnly: (Boolean) -> Unit,
    onSend: (String?) -> Unit,
    onStop: () -> Unit = {},
    onCopyMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    savedSessions: List<AiChatSessionEntity> = emptyList(),
    activeSessionId: Long? = null,
    onOpenSession: (AiChatSessionEntity) -> Unit = {},
    onDeleteSession: (Long) -> Unit = {},
    onClearAllSessions: () -> Unit = {},
    onTogglePinSession: (Long, Boolean) -> Unit = { _, _ -> },
    onRenameSession: (Long, String) -> Unit = { _, _ -> },
    onExportChat: () -> Unit = {},
    onRegenerateLast: () -> Unit = {},
    pendingAttachment: com.example.data.model.ChatAttachment? = null,
    isExtractingAttachment: Boolean = false,
    onAttachImage: () -> Unit = {},
    onAttachDocument: () -> Unit = {},
    onClearAttachment: () -> Unit = {},
    onOpenPrompts: () -> Unit = {},
    onOpenCitations: (List<AiChatSourceRef>) -> Unit = {},
    chatSpeedMode: ChatSpeedMode = ChatSpeedMode.AUTO,
    onChangeChatSpeedMode: (ChatSpeedMode) -> Unit = {},
    notebookPersona: NotebookPersona = NotebookPersona.STANDARD,
    onChangeNotebookPersona: (NotebookPersona) -> Unit = {},
    onDeepResearchTopic: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var showHistory by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }
    var pendingRename by remember { mutableStateOf<AiChatSessionEntity?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotEmpty()) {
                val combined = if (inputText.isBlank()) spoken else "$inputText $spoken"
                onInputChange(combined)
            }
        }
    }

    BackHandler(onBack = {
        if (showHistory) showHistory = false else onDismiss()
    })

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    val isNearBottom = remember {
        androidx.compose.runtime.derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            if (total == 0) true
            else (layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= total - 2
        }
    }

    LaunchedEffect(messages.size, showHistory) {
        if (!showHistory && messages.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(messages.lastOrNull()?.text?.length, isBusy, showHistory) {
        if (!showHistory && messages.isNotEmpty() && isNearBottom.value) {
            listState.scrollToItem(messages.lastIndex)
        }
    }

    val deleteTargetId = pendingDeleteId
    if (deleteTargetId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(strings.aiChat.deleteChatTitle) },
            text = { Text(strings.aiChat.deleteChatConfirm) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSession(deleteTargetId)
                        pendingDeleteId = null
                    },
                    modifier = Modifier.testTag("ai_chat_confirm_delete_button")
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    pendingRename?.let { target ->
        var titleDraft by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { pendingRename = null },
            title = { Text(strings.aiChat.renameChatTitle) },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameSession(target.id, titleDraft)
                        pendingRename = null
                    }
                ) {
                    Text(strings.apply)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRename = null }) { Text(strings.cancel) }
            }
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text(strings.aiChat.clearAllChats) },
            text = { Text(strings.aiChat.deleteChatConfirm) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllSessions()
                        confirmClearAll = false
                    },
                    modifier = Modifier.testTag("ai_chat_confirm_clear_all_button")
                ) {
                    Text(strings.clearAll, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showHistory) {
                    IconButton(
                        onClick = { showHistory = false },
                        modifier = Modifier.testTag("ai_chatbot_history_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.aiChat.backToChat,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, com.example.ui.theme.LuxuryTokens.subtleBorderBrush)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(9.dp)
                                .size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showHistory) strings.aiChat.savedChatsTitle else strings.aiChat.assistantTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (showHistory) strings.aiChat.messagesCountLabel(savedSessions.size)
                        else strings.aiChat.assistantSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showHistory) {
                    if (savedSessions.isNotEmpty()) {
                        IconButton(
                            onClick = { confirmClearAll = true },
                            modifier = Modifier.testTag("ai_chatbot_clear_all_sessions_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = strings.aiChat.clearAllChats,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = { showHistory = true },
                        modifier = Modifier.testTag("ai_chatbot_history_button")
                    ) {
                        if (savedSessions.isNotEmpty()) {
                            BadgedBox(
                                badge = {
                                    Badge {
                                        Text(
                                            text = if (savedSessions.size > 99) "99+" else savedSessions.size.toString()
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = strings.aiChat.savedChatsTitle,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = strings.aiChat.savedChatsTitle,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = onExportChat,
                            modifier = Modifier.testTag("ai_chatbot_export_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = strings.aiChat.exportChat,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier.testTag("ai_chatbot_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddComment,
                                contentDescription = strings.aiChat.newChatButton,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("ai_chatbot_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.close,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (showHistory) {
                SavedAiChatsPanel(
                    sessions = savedSessions,
                    activeSessionId = activeSessionId,
                    onNewChat = {
                        onClearChat()
                        showHistory = false
                    },
                    onOpenSession = { session ->
                        onOpenSession(session)
                        showHistory = false
                    },
                    onTogglePin = onTogglePinSession,
                    onRequestRename = { session -> pendingRename = session },
                    onRequestDelete = { id -> pendingDeleteId = id },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {

            // Live Web Search + Verified Only bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (webSearchEnabled) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = if (webSearchEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.aiChat.webSearchToggleLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (webSearchEnabled) strings.aiChat.webSearchOnHint else strings.aiChat.webSearchOffHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = webSearchEnabled,
                            onCheckedChange = onToggleWebSearch,
                            modifier = Modifier.testTag("ai_chatbot_web_search_toggle")
                        )
                    }
                    if (webSearchEnabled && chatSpeedMode != ChatSpeedMode.FAST) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start
                        ) {
                            FilterChip(
                                selected = verifiedOnly,
                                onClick = { onToggleVerifiedOnly(!verifiedOnly) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(strings.aiChat.verifiedOnlyToggle, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_chatbot_verified_toggle")
                            )
                        }
                    }

                    // Smart Speed Router: Fast / Auto / Deep
                    val isArabic = LocalAppLanguage.current.usesArabicUi
                    val mintAccent = neonMintAccent()
                    val cyanAccent = neonCyanAccent()
                    val violetAccent = neonVioletAccent()
                    val goldAccent = neonGoldAccent()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            Triple(ChatSpeedMode.FAST, if (isArabic) "⚡ سريع جداً" else "⚡ Fast", mintAccent),
                            Triple(ChatSpeedMode.AUTO, if (isArabic) "🧠 تلقائي ذكي" else "🧠 Smart Auto", cyanAccent),
                            Triple(ChatSpeedMode.DEEP, if (isArabic) "🔬 بحث عميق" else "🔬 Deep", violetAccent)
                        ).forEach { (mode, label, accent) ->
                            val isSelected = chatSpeedMode == mode
                            FilterChip(
                                selected = isSelected,
                                onClick = { onChangeChatSpeedMode(mode) },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent.copy(alpha = 0.20f),
                                    selectedLabelColor = accent
                                ),
                                modifier = Modifier.testTag("ai_chat_speed_${mode.name.lowercase()}")
                            )
                        }
                    }

                    // NotebookLM Persona quick pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NotebookPersona.entries.forEach { persona ->
                            val isSelected = notebookPersona == persona
                            FilterChip(
                                selected = isSelected,
                                onClick = { onChangeNotebookPersona(persona) },
                                label = {
                                    Text(
                                        text = if (isArabic) persona.labelAr else persona.labelEn,
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = goldAccent.copy(alpha = 0.18f),
                                    selectedLabelColor = goldAccent
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Messages area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (messages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (webSearchEnabled) strings.aiChat.webSearchOnHint else strings.aiChat.webSearchOffHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                strings.aiChat.suggestion1,
                                strings.aiChat.suggestion2,
                                strings.aiChat.suggestion3,
                                strings.aiChat.suggestion4
                            ).forEachIndexed { idx, suggestion ->
                                SuggestionChip(
                                    onClick = { onSend(suggestion) },
                                    label = {
                                        Text(
                                            text = suggestion,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("ai_chatbot_suggestion_$idx")
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(messages, key = { _, m -> m.id }) { idx, msg ->
                            val matchingUserTopic = if (!msg.isUser && !msg.isError) {
                                messages.take(idx).lastOrNull { it.isUser }?.text.orEmpty()
                            } else ""

                            val isStreamingThis = isBusy && idx == messages.lastIndex && !msg.isUser && !msg.isError
                            val isLastAssistant = !msg.isUser && !msg.isError && idx == messages.indexOfLast { !it.isUser && !it.isError }
                            AiChatBubble(
                                message = msg,
                                userTopicForResearch = matchingUserTopic,
                                isBusy = isBusy,
                                isStreaming = isStreamingThis,
                                showQuickActions = isLastAssistant && !isBusy,
                                fontSizeSp = fontSizeSp,
                                onCopy = { onCopyMessage(msg.text) },
                                onRegenerate = onRegenerateLast,
                                onShorter = { onSend(strings.aiChat.shorterPrompt) },
                                onExpand = { onSend(strings.aiChat.expandPrompt) },
                                onFollowUp = { prompt -> onSend(prompt) },
                                onOpenSource = { src ->
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url)))
                                    }
                                },
                                onOpenCitations = { onOpenCitations(msg.sources) },
                                onDeepResearch = {
                                    if (matchingUserTopic.isNotBlank()) {
                                        onDeepResearchTopic(matchingUserTopic)
                                    }
                                }
                            )
                        }

                        if (isBusy && (messages.lastOrNull()?.isUser == true || statusText.isNotBlank())) {
                            item(key = "ai_chatbot_typing_indicator") {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = statusText.ifBlank { strings.chatThinking },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Attachment preview chip if any
            if (isExtractingAttachment) {
                Row(
                    modifier = Modifier.padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        text = strings.aiChat.attachFileCd,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (pendingAttachment != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = pendingAttachment.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 200.dp)
                        )
                        IconButton(onClick = onClearAttachment) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.remove,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Input bar with Attach + Voice + Send/Stop
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box {
                    IconButton(
                        onClick = { showAttachMenu = true },
                        modifier = Modifier.testTag("ai_chatbot_attach_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = strings.aiChat.attachFileCd,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showAttachMenu,
                        onDismissRequest = { showAttachMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.aiChat.attachImage) },
                            onClick = {
                                showAttachMenu = false
                                onAttachImage()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.aiChat.attachDocument) },
                            onClick = {
                                showAttachMenu = false
                                onAttachDocument()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.extra.promptsTitle) },
                            onClick = {
                                showAttachMenu = false
                                onOpenPrompts()
                            }
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        }
                        runCatching { voiceLauncher.launch(intent) }
                            .onFailure {
                                android.widget.Toast.makeText(
                                    context,
                                    strings.aiChat.voiceUnavailable,
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                    },
                    modifier = Modifier.testTag("ai_chatbot_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = strings.aiChat.voiceInputCd,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    placeholder = {
                        Text(
                            strings.aiChat.inputPlaceholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = { if (inputText.isNotBlank() && !isBusy) onSend(null) }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("ai_chatbot_input_field")
                )

                FilledIconButton(
                    onClick = { if (isBusy) onStop() else onSend(null) },
                    enabled = isBusy || inputText.isNotBlank() || pendingAttachment != null,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isBusy) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        contentColor = if (isBusy) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag(if (isBusy) "ai_chatbot_stop_button" else "ai_chatbot_send_button")
                ) {
                    if (isBusy) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = strings.cancel
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = strings.send
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun SavedAiChatsPanel(
    sessions: List<AiChatSessionEntity>,
    activeSessionId: Long?,
    onNewChat: () -> Unit,
    onOpenSession: (AiChatSessionEntity) -> Unit,
    onTogglePin: (Long, Boolean) -> Unit,
    onRequestRename: (AiChatSessionEntity) -> Unit,
    onRequestDelete: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    val dateFormat = remember {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    }
    val filteredSessions = remember(sessions, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) sessions
        else sessions.filter {
            it.title.lowercase().contains(q) || it.messagesJson.lowercase().contains(q)
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onNewChat,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("ai_chatbot_new_session_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AddComment,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.aiChat.newChatButton)
        }

        if (sessions.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.aiChat.searchChatsPlaceholder) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_chatbot_history_search_input")
            )
        }

        if (filteredSessions.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = strings.aiChat.savedChatsEmpty,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.aiChat.savedChatsEmptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                itemsIndexed(filteredSessions, key = { _, s -> s.id }) { _, session ->
                    val isActive = session.id == activeSessionId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            width = if (isActive || session.isPinned) 1.5.dp else 1.dp,
                            color = when {
                                isActive -> MaterialTheme.colorScheme.primary
                                session.isPinned -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSession(session) }
                            .testTag("ai_chatbot_session_${session.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (session.isPinned) "📌 ${session.title}" else session.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = strings.aiChat.messagesCountLabel(session.messageCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (session.webSearchEnabled) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = strings.aiChat.webSearchToggleLabel,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = dateFormat.format(Date(session.updatedAtMillis)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onTogglePin(session.id, !session.isPinned) },
                                modifier = Modifier.testTag("ai_chatbot_pin_session_${session.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = if (session.isPinned) strings.aiChat.unpinChat else strings.aiChat.pinChat,
                                    tint = if (session.isPinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRequestRename(session) },
                                modifier = Modifier.testTag("ai_chatbot_rename_session_${session.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = strings.aiChat.renameChat,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRequestDelete(session.id) },
                                modifier = Modifier.testTag("ai_chatbot_delete_session_${session.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = strings.delete,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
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
private fun AiChatBubble(
    message: AiChatMessage,
    userTopicForResearch: String,
    isBusy: Boolean,
    isStreaming: Boolean,
    showQuickActions: Boolean = false,
    fontSizeSp: Float,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit = {},
    onShorter: () -> Unit = {},
    onExpand: () -> Unit = {},
    onFollowUp: (String) -> Unit = {},
    onOpenSource: (AiChatSourceRef) -> Unit,
    onOpenCitations: () -> Unit = {},
    onDeepResearch: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isArabic = LocalAppLanguage.current.usesArabicUi
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(if (message.isUser) 0.85f else 0.96f),
            shape = RoundedCornerShape(16.dp),
            color = when {
                message.isError -> MaterialTheme.colorScheme.errorContainer
                message.isUser -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainer
            },
            border = BorderStroke(
                1.dp,
                when {
                    message.isError -> MaterialTheme.colorScheme.error
                    message.isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (message.isError) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                } else if (message.isUser) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    if (message.text.isNotBlank()) {
                        if (isStreaming) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else {
                            MarkdownView(
                                markdown = message.text,
                                fontSizeSp = (fontSizeSp - 1f).coerceIn(13f, 18f)
                            )
                        }
                    }

                    // Cited web sources cards
                    if (message.sources.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.aiChat.sourcesUsedLabel(message.sources.size),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            TextButton(
                                onClick = onOpenCitations,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(strings.extra.citationsTitle, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            message.sources.forEach { src ->
                                SourceCitationChipCard(
                                    source = src,
                                    researchStrings = strings.research,
                                    onClick = { onOpenSource(src) }
                                )
                            }
                        }
                    }

                    // Actions footer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (userTopicForResearch.isNotBlank() && !isBusy) {
                            OutlinedButton(
                                onClick = onDeepResearch,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_chatbot_deep_research_${message.id.take(8)}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TravelExplore,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.aiChat.deepResearchTopicBtn,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(4.dp))
                        }

                        IconButton(
                            onClick = onCopy,
                            modifier = Modifier.testTag("ai_chatbot_copy_msg_${message.id.take(8)}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = strings.copy,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Mode & response speed badge
                    if (!message.isUser && !message.isError && (message.modeTag.isNotBlank() || message.responseTimeMs > 0L)) {
                        val badgeAccent = when (message.modeTag) {
                            "FAST", "CACHE" -> neonMintAccent()
                            "WEB" -> neonCyanAccent()
                            "DEEP" -> neonVioletAccent()
                            else -> MaterialTheme.colorScheme.primary
                        }
                        val timeLabel = if (message.responseTimeMs > 0L) {
                            if (message.responseTimeMs < 1000L) "${message.responseTimeMs}ms"
                            else String.format(java.util.Locale.US, "%.1fs", message.responseTimeMs / 1000f)
                        } else ""
                        val modeLabel = when (message.modeTag) {
                            "CACHE" -> if (isArabic) "💾 فوري من الذاكرة" else "💾 Cached"
                            "FAST" -> if (isArabic) "⚡ وضع سريع" else "⚡ Fast"
                            "WEB" -> if (isArabic) "🌐 بحث حي" else "🌐 Web"
                            "DEEP" -> if (isArabic) "🔬 بحث عميق" else "🔬 Deep"
                            else -> if (isArabic) "✨ ذكي" else "✨ Smart"
                        }
                        NeonGlowBadge(
                            label = if (timeLabel.isNotBlank()) "$modeLabel · $timeLabel" else modeLabel,
                            accent = badgeAccent
                        )
                    }

                    if (showQuickActions) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = onRegenerate,
                                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text(strings.aiChat.regenerateAction, maxLines = 1) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_chatbot_regenerate_button")
                            )
                            FilterChip(
                                selected = false,
                                onClick = onShorter,
                                leadingIcon = { Icon(Icons.Rounded.UnfoldLess, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text(strings.aiChat.shorterAction, maxLines = 1) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_chatbot_shorter_button")
                            )
                            FilterChip(
                                selected = false,
                                onClick = onExpand,
                                leadingIcon = { Icon(Icons.Rounded.UnfoldMore, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text(strings.aiChat.expandAction, maxLines = 1) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_chatbot_expand_button")
                            )
                        }

                        val followUps = remember(message.text, isArabic) {
                            AiChatBotService.suggestFollowUpPrompts(message.text, isArabic)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            followUps.forEach { prompt ->
                                SuggestionChip(
                                    onClick = { onFollowUp(prompt) },
                                    label = {
                                        Text(
                                            text = prompt,
                                            maxLines = 1,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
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
private fun SourceCitationChipCard(
    source: AiChatSourceRef,
    researchStrings: ResearchStrings,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .widthIn(min = 165.dp, max = 230.dp)
            .clickable(onClick = onClick)
            .testTag("ai_chatbot_source_${source.index}"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "[${source.index}]",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                val label = when (source.trustTier) {
                    SourceTrustTier.VERIFIED_ACADEMIC -> researchStrings.tierAcademic
                    SourceTrustTier.VERIFIED_OFFICIAL -> researchStrings.tierOfficial
                    SourceTrustTier.TRUSTED_ENCYCLOPEDIA -> researchStrings.tierReference
                    SourceTrustTier.ACADEMIC_PREPRINT -> researchStrings.tierPreprint
                    SourceTrustTier.REPUTABLE_MEDIA -> researchStrings.tierTrusted
                    SourceTrustTier.GENERAL_WEB -> researchStrings.tierWeb
                }
                val badgeBg = when (source.trustTier) {
                    SourceTrustTier.VERIFIED_ACADEMIC -> MaterialTheme.colorScheme.primaryContainer
                    SourceTrustTier.VERIFIED_OFFICIAL -> MaterialTheme.colorScheme.secondaryContainer
                    SourceTrustTier.TRUSTED_ENCYCLOPEDIA -> MaterialTheme.colorScheme.tertiaryContainer
                    SourceTrustTier.ACADEMIC_PREPRINT -> MaterialTheme.colorScheme.surfaceContainerHighest
                    SourceTrustTier.REPUTABLE_MEDIA -> MaterialTheme.colorScheme.surfaceContainerHighest
                    SourceTrustTier.GENERAL_WEB -> MaterialTheme.colorScheme.surfaceContainer
                }
                val badgeFg = when (source.trustTier) {
                    SourceTrustTier.VERIFIED_ACADEMIC -> MaterialTheme.colorScheme.onPrimaryContainer
                    SourceTrustTier.VERIFIED_OFFICIAL -> MaterialTheme.colorScheme.onSecondaryContainer
                    SourceTrustTier.TRUSTED_ENCYCLOPEDIA -> MaterialTheme.colorScheme.onTertiaryContainer
                    SourceTrustTier.ACADEMIC_PREPRINT -> MaterialTheme.colorScheme.tertiary
                    SourceTrustTier.REPUTABLE_MEDIA -> MaterialTheme.colorScheme.primary
                    SourceTrustTier.GENERAL_WEB -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = badgeFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = LocalAppStrings.current.openSite,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = source.title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = source.domain,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
