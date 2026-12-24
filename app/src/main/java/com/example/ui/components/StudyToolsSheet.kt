package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.GeminiVoice
import com.example.data.model.PodcastConfig
import com.example.data.model.PodcastDuration
import com.example.data.model.PodcastGenderMode
import com.example.data.model.TtsUiState
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.LuxuryTokens
import com.example.ui.theme.NeonGlowBadge
import com.example.ui.theme.NeonLiveDot
import com.example.ui.theme.neonCyanAccent
import com.example.ui.theme.neonGoldAccent
import com.example.ui.theme.neonMintAccent
import com.example.ui.theme.neonRoseAccent
import com.example.ui.theme.neonVioletAccent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SummaryEntity
import com.example.data.model.FlashcardItem
import com.example.data.model.GlossaryEntry
import com.example.data.model.MindMapNode
import com.example.data.model.QuizQuestion
import com.example.ui.i18n.LocalAppStrings
import kotlin.math.cos
import kotlin.math.sin

enum class StudyToolTab {
    AUDIO_OVERVIEW,
    BRIEFING_DOC,
    STUDY_GUIDE,
    FAQ,
    TIMELINE,
    FLASHCARDS,
    QUIZ,
    MIND_MAP,
    GLOSSARY,
    COMPARE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyToolsSheet(
    initialTab: StudyToolTab,
    summaryTitle: String,
    flashcards: List<FlashcardItem>,
    quizQuestions: List<QuizQuestion>,
    mindMap: MindMapNode?,
    glossaryEntries: List<GlossaryEntry> = emptyList(),
    dueFlashcardsCount: Int = 0,
    comparisonMarkdown: String,
    audioOverviewMarkdown: String = "",
    briefingDocMarkdown: String = "",
    studyGuideMarkdown: String = "",
    faqMarkdown: String = "",
    timelineMarkdown: String = "",
    otherSummaries: List<SummaryEntity>,
    isLoading: Boolean,
    errorMessage: String?,
    fontSizeSp: Float,
    onSelectTab: (StudyToolTab) -> Unit,
    onGenerateFlashcards: () -> Unit,
    onGenerateQuiz: () -> Unit,
    onGenerateMindMap: () -> Unit,
    onGenerateGlossary: () -> Unit = {},
    onGenerateAudioOverview: () -> Unit = {},
    onGenerateBriefingDoc: () -> Unit = {},
    onGenerateStudyGuide: () -> Unit = {},
    onGenerateFaq: () -> Unit = {},
    onGenerateTimeline: () -> Unit = {},
    onListenMarkdown: (String) -> Unit = {},
    ttsState: TtsUiState = TtsUiState(),
    podcastConfig: PodcastConfig = PodcastConfig(),
    onUpdatePodcastConfig: (PodcastConfig) -> Unit = {},
    onPreviewPodcastVoice: (GeminiVoice, Boolean) -> Unit = { _, _ -> },
    onPlayPodcast: () -> Unit = {},
    onRegeneratePodcast: () -> Unit = {},
    onTogglePodcastPlayPause: () -> Unit = {},
    onPodcastPrev: () -> Unit = {},
    onPodcastNext: () -> Unit = {},
    onOpenFullAudioPlayer: () -> Unit = {},
    onCompareWith: (SummaryEntity) -> Unit,
    onSaveFlashcardsToDeck: (List<FlashcardItem>) -> Unit = {},
    onRateFlashcard: (FlashcardItem, Int) -> Unit = { _, _ -> },
    onExportAnkiCsv: (List<FlashcardItem>) -> Unit = {},
    onQuizCompleted: (Int, Int) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val s = LocalAppStrings.current
    val isArabic = LocalAppLanguage.current.usesArabicUi
    val cyanAccent = neonCyanAccent()
    val violetAccent = neonVioletAccent()
    val mintAccent = neonMintAccent()
    val goldAccent = neonGoldAccent()
    val roseAccent = neonRoseAccent()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "استوديو NotebookLM الذكي" else "NotebookLM AI Studio",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = summaryTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("study_tools_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = s.close)
                }
            }

            // Tab chips (scrollable so all 10 NotebookLM Studio tools stay roomy & 48dp accessible)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(StudyToolTab.AUDIO_OVERVIEW, if (isArabic) "بودكاست صوتي" else "Audio Podcast", Icons.Rounded.Podcasts),
                    Triple(StudyToolTab.BRIEFING_DOC, if (isArabic) "موجز تنفيذي" else "Briefing Doc", Icons.Rounded.Description),
                    Triple(StudyToolTab.STUDY_GUIDE, if (isArabic) "دليل دراسة" else "Study Guide", Icons.Rounded.School),
                    Triple(StudyToolTab.FAQ, if (isArabic) "أسئلة شائعة" else "FAQ", Icons.Rounded.HelpOutline),
                    Triple(StudyToolTab.TIMELINE, if (isArabic) "الخط الزمني" else "Timeline", Icons.Rounded.Timeline),
                    Triple(StudyToolTab.FLASHCARDS, s.studyFlashcardsTab, Icons.Rounded.Style),
                    Triple(StudyToolTab.QUIZ, s.studyQuizTab, Icons.Rounded.Quiz),
                    Triple(StudyToolTab.MIND_MAP, s.studyMindMapTab, Icons.Rounded.AccountTree),
                    Triple(StudyToolTab.GLOSSARY, s.extra.studyGlossaryTab, Icons.AutoMirrored.Rounded.MenuBook),
                    Triple(StudyToolTab.COMPARE, s.studyCompareTab, Icons.AutoMirrored.Rounded.CompareArrows)
                ).forEach { (tab, label, icon) ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = {
                            activeTab = tab
                            onSelectTab(tab)
                        },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            val badge = if (tab == StudyToolTab.FLASHCARDS && dueFlashcardsCount > 0) " ($dueFlashcardsCount)" else ""
                            Text("$label$badge", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("study_tab_${tab.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    isLoading -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = s.studyGeneratingLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    !errorMessage.isNullOrBlank() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = errorMessage,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    when (activeTab) {
                                        StudyToolTab.AUDIO_OVERVIEW -> onGenerateAudioOverview()
                                        StudyToolTab.BRIEFING_DOC -> onGenerateBriefingDoc()
                                        StudyToolTab.STUDY_GUIDE -> onGenerateStudyGuide()
                                        StudyToolTab.FAQ -> onGenerateFaq()
                                        StudyToolTab.TIMELINE -> onGenerateTimeline()
                                        StudyToolTab.FLASHCARDS -> onGenerateFlashcards()
                                        StudyToolTab.QUIZ -> onGenerateQuiz()
                                        StudyToolTab.MIND_MAP -> onGenerateMindMap()
                                        StudyToolTab.GLOSSARY -> onGenerateGlossary()
                                        StudyToolTab.COMPARE -> Unit
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(s.studyRetryLabel)
                            }
                        }
                    }

                    activeTab == StudyToolTab.AUDIO_OVERVIEW -> {
                        PodcastAudioPane(
                            summaryTitle = summaryTitle,
                            transcriptMarkdown = audioOverviewMarkdown,
                            fontSizeSp = fontSizeSp,
                            ttsState = ttsState,
                            podcastConfig = podcastConfig,
                            cyanAccent = cyanAccent,
                            violetAccent = violetAccent,
                            mintAccent = mintAccent,
                            onUpdateConfig = onUpdatePodcastConfig,
                            onPreviewVoice = onPreviewPodcastVoice,
                            onPlayOrGenerate = onPlayPodcast,
                            onRegenerate = onRegeneratePodcast,
                            onTogglePlayPause = onTogglePodcastPlayPause,
                            onPrev = onPodcastPrev,
                            onNext = onPodcastNext,
                            onOpenFullPlayer = onOpenFullAudioPlayer
                        )
                    }

                    activeTab == StudyToolTab.BRIEFING_DOC -> {
                        StudioMarkdownPane(
                            title = if (isArabic) "موجز تنفيذي شامل" else "Executive Briefing Doc",
                            description = if (isArabic) {
                                "ملخص تنفيذي منظم بالمحاور الرئيسية والأدلة والاقتباسات والآثار العملية والأسئلة المفتوحة."
                            } else {
                                "Structured briefing covering executive overview, core themes, evidence, implications, and open questions."
                            },
                            buttonLabel = if (isArabic) "توليد الموجز التنفيذي" else "Generate Briefing Doc",
                            markdown = briefingDocMarkdown,
                            fontSizeSp = fontSizeSp,
                            accentColor = violetAccent,
                            showListenButton = true,
                            onListen = { onListenMarkdown(briefingDocMarkdown) },
                            onGenerate = onGenerateBriefingDoc,
                            testTag = "studio_generate_briefing_doc"
                        )
                    }

                    activeTab == StudyToolTab.STUDY_GUIDE -> {
                        StudioMarkdownPane(
                            title = if (isArabic) "دليل الدراسة والمراجعة" else "Comprehensive Study Guide",
                            description = if (isArabic) {
                                "أسئلة مراجعة قصيرة مع نموذج إجابة، أسئلة مقالية، جدول مصطلحات أساسية، وقائمة إتقان."
                            } else {
                                "Short-answer review questions with answer key, essay prompts, key terms table, and mastery checklist."
                            },
                            buttonLabel = if (isArabic) "توليد دليل الدراسة" else "Generate Study Guide",
                            markdown = studyGuideMarkdown,
                            fontSizeSp = fontSizeSp,
                            accentColor = mintAccent,
                            showListenButton = true,
                            onListen = { onListenMarkdown(studyGuideMarkdown) },
                            onGenerate = onGenerateStudyGuide,
                            testTag = "studio_generate_study_guide"
                        )
                    }

                    activeTab == StudyToolTab.FAQ -> {
                        StudioMarkdownPane(
                            title = if (isArabic) "الأسئلة الشائعة (FAQ)" else "Frequently Asked Questions (FAQ)",
                            description = if (isArabic) {
                                "8–10 أسئلة وأجوبة مركّزة تغطي أهم المفاهيم والأخطاء الشائعة والتطبيقات العملية."
                            } else {
                                "8–10 sharp Q&A pairs covering core concepts, misconceptions, and practical takeaways."
                            },
                            buttonLabel = if (isArabic) "توليد الأسئلة الشائعة" else "Generate FAQ",
                            markdown = faqMarkdown,
                            fontSizeSp = fontSizeSp,
                            accentColor = goldAccent,
                            showListenButton = true,
                            onListen = { onListenMarkdown(faqMarkdown) },
                            onGenerate = onGenerateFaq,
                            testTag = "studio_generate_faq"
                        )
                    }

                    activeTab == StudyToolTab.TIMELINE -> {
                        StudioMarkdownPane(
                            title = if (isArabic) "الخط الزمني والشخصيات الرئيسية" else "Timeline & Key Actors",
                            description = if (isArabic) {
                                "ترتيب زمني أو منطقي للمراحل والأحداث مع جدول بالشخصيات والكيانات المؤثرة."
                            } else {
                                "Chronological or logical sequence of milestones paired with a key people & entities table."
                            },
                            buttonLabel = if (isArabic) "توليد الخط الزمني" else "Generate Timeline",
                            markdown = timelineMarkdown,
                            fontSizeSp = fontSizeSp,
                            accentColor = roseAccent,
                            showListenButton = false,
                            onListen = {},
                            onGenerate = onGenerateTimeline,
                            testTag = "studio_generate_timeline"
                        )
                    }

                    activeTab == StudyToolTab.FLASHCARDS -> {
                        FlashcardsPane(
                            cards = flashcards,
                            onGenerate = onGenerateFlashcards,
                            onSaveToDeck = { onSaveFlashcardsToDeck(flashcards) },
                            onRateCard = onRateFlashcard,
                            onExportAnki = { onExportAnkiCsv(flashcards) }
                        )
                    }

                    activeTab == StudyToolTab.QUIZ -> {
                        QuizPane(
                            questions = quizQuestions,
                            onGenerate = onGenerateQuiz,
                            onQuizCompleted = onQuizCompleted
                        )
                    }

                    activeTab == StudyToolTab.MIND_MAP -> {
                        MindMapPane(
                            root = mindMap,
                            onGenerate = onGenerateMindMap
                        )
                    }

                    activeTab == StudyToolTab.GLOSSARY -> {
                        GlossaryPane(
                            entries = glossaryEntries,
                            onGenerate = onGenerateGlossary
                        )
                    }

                    activeTab == StudyToolTab.COMPARE -> {
                        ComparePane(
                            otherSummaries = otherSummaries,
                            comparisonMarkdown = comparisonMarkdown,
                            fontSizeSp = fontSizeSp,
                            onSelectOther = onCompareWith
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardsPane(
    cards: List<FlashcardItem>,
    onGenerate: () -> Unit,
    onSaveToDeck: () -> Unit,
    onRateCard: (FlashcardItem, Int) -> Unit,
    onExportAnki: () -> Unit
) {
    val s = LocalAppStrings.current
    if (cards.isEmpty()) {
        EmptyStudyPane(
            description = s.studyFlashcardsHint,
            buttonLabel = s.studyGenerateBtn,
            onAction = onGenerate,
            testTag = "generate_flashcards_button"
        )
        return
    }
    var index by remember(cards) { mutableIntStateOf(0) }
    var flipped by remember(cards, index) { mutableStateOf(false) }
    val current = cards[index.coerceIn(0, cards.lastIndex)]

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LinearProgressIndicator(
            progress = { (index + 1).toFloat() / cards.size.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
        )
        Text(
            text = "${index + 1} / ${cards.size}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable { flipped = !flipped }
                .testTag("flashcard_surface"),
            shape = RoundedCornerShape(24.dp),
            color = if (flipped) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(
                1.5.dp,
                if (flipped) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(targetState = flipped, label = "flashcard_flip") { isBack ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = if (isBack) s.studyAnswerLabel else s.studyQuestionLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isBack) current.back else current.front,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = s.studyTapToFlipHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                1 to s.extra.srAgain,
                3 to s.extra.srHard,
                4 to s.extra.srGood,
                5 to s.extra.srEasy
            ).forEach { (q, label) ->
                OutlinedButton(
                    onClick = {
                        onRateCard(current, q)
                        if (index < cards.lastIndex) index++
                    },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onSaveToDeck,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_flashcards_deck_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(s.extra.saveDeckBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onExportAnki,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_anki_csv_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(s.extra.exportAnkiBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { if (index > 0) index-- },
                enabled = index > 0,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.studyPrevLabel)
            }
            OutlinedButton(
                onClick = onGenerate,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Button(
                onClick = { if (index < cards.lastIndex) index++ },
                enabled = index < cards.lastIndex,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(s.studyNextLabel)
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
            }
        }
    }
}

@Composable
private fun QuizPane(
    questions: List<QuizQuestion>,
    onGenerate: () -> Unit,
    onQuizCompleted: (Int, Int) -> Unit
) {
    val s = LocalAppStrings.current
    if (questions.isEmpty()) {
        EmptyStudyPane(
            description = s.studyQuizHint,
            buttonLabel = s.studyGenerateBtn,
            onAction = onGenerate,
            testTag = "generate_quiz_button"
        )
        return
    }
    var selectedAnswers by remember(questions) { mutableStateOf(mapOf<Int, Int>()) }
    var reportedScore by remember(questions) { mutableStateOf(false) }
    val correctCount = selectedAnswers.count { (qIdx, ansIdx) ->
        questions.getOrNull(qIdx)?.correctIndex == ansIdx
    }
    androidx.compose.runtime.LaunchedEffect(selectedAnswers.size, questions.size) {
        if (!reportedScore && questions.isNotEmpty() && selectedAnswers.size == questions.size) {
            reportedScore = true
            onQuizCompleted(correctCount, questions.size)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = s.studyQuizScoreLabel(correctCount, questions.size),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedButton(
                onClick = onGenerate,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.studyRegenerateBtn)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(questions.indices.toList()) { qIdx ->
                val q = questions[qIdx]
                val picked = selectedAnswers[qIdx]
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${qIdx + 1}. ${q.question}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        q.options.forEachIndexed { optIdx, optText ->
                            val isPicked = picked == optIdx
                            val isCorrect = q.correctIndex == optIdx
                            val bgColor = when {
                                picked != null && isCorrect -> MaterialTheme.colorScheme.primaryContainer
                                picked != null && isPicked && !isCorrect -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = bgColor,
                                border = BorderStroke(
                                    width = if (isPicked || (picked != null && isCorrect)) 1.5.dp else 1.dp,
                                    color = when {
                                        picked != null && isCorrect -> MaterialTheme.colorScheme.primary
                                        picked != null && isPicked -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        selectedAnswers = selectedAnswers + (qIdx to optIdx)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (picked != null && isCorrect) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = optText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        if (picked != null && q.explanation.isNotBlank()) {
                            Text(
                                text = q.explanation,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlossaryPane(
    entries: List<GlossaryEntry>,
    onGenerate: () -> Unit
) {
    val s = LocalAppStrings.current
    if (entries.isEmpty()) {
        EmptyStudyPane(
            description = s.extra.studyGlossaryHint,
            buttonLabel = s.studyGenerateBtn,
            onAction = onGenerate,
            testTag = "generate_glossary_button"
        )
        return
    }
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            OutlinedButton(onClick = onGenerate, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.studyRegenerateBtn)
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(entries) { entry ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = entry.term,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = entry.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = entry.definition,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MindMapPane(
    root: MindMapNode?,
    onGenerate: () -> Unit
) {
    val s = LocalAppStrings.current
    if (root == null) {
        EmptyStudyPane(
            description = s.studyMindMapHint,
            buttonLabel = s.studyGenerateBtn,
            onAction = onGenerate,
            testTag = "generate_mind_map_button"
        )
        return
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var showOutline by remember { mutableStateOf(false) }

    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val secondary = MaterialTheme.colorScheme.secondary
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val onSecondaryContainer = MaterialTheme.colorScheme.onSecondaryContainer
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val onSurface = MaterialTheme.colorScheme.onSurface
    val textMeasurer = rememberTextMeasurer()

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showOutline,
                    onClick = { showOutline = false },
                    label = { Text(s.studyMindMapVisual) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = showOutline,
                    onClick = { showOutline = true },
                    label = { Text(s.studyMindMapOutline) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            OutlinedButton(onClick = onGenerate, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }

        if (showOutline) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MindMapOutlineNode(node = root, level = 0)
            }
        } else {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, panChange, zoom, _ ->
                            scale = (scale * zoom).coerceIn(0.55f, 2.2f)
                            pan += panChange
                        }
                    },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f + pan.x
                    val cy = size.height / 2f + pan.y
                    val r1 = (minOf(size.width, size.height) * 0.28f) * scale
                    val r2 = (minOf(size.width, size.height) * 0.44f) * scale

                    val branches = root.children
                    branches.forEachIndexed { idx, branch ->
                        val angle = (2.0 * Math.PI * idx / branches.size.coerceAtLeast(1)) - Math.PI / 2.0
                        val bx = cx + (r1 * cos(angle)).toFloat()
                        val by = cy + (r1 * sin(angle)).toFloat()
                        val path = Path().apply {
                            moveTo(cx, cy)
                            quadraticTo(
                                (cx + bx) / 2f,
                                cy,
                                bx,
                                by
                            )
                        }
                        drawPath(path, color = primary.copy(alpha = 0.55f), style = Stroke(width = 3f * scale))

                        val subCount = branch.children.size
                        branch.children.forEachIndexed { sIdx, leaf ->
                            val spread = 0.42
                            val offset = if (subCount <= 1) 0.0 else (sIdx - (subCount - 1) / 2.0) * (spread / subCount.coerceAtLeast(1))
                            val lAngle = angle + offset
                            val lx = cx + (r2 * cos(lAngle)).toFloat()
                            val ly = cy + (r2 * sin(lAngle)).toFloat()
                            drawLine(
                                color = secondary.copy(alpha = 0.45f),
                                start = Offset(bx, by),
                                end = Offset(lx, ly),
                                strokeWidth = 2f * scale
                            )
                            val lw = 110f * scale
                            val lh = 34f * scale
                            drawRoundRect(
                                color = surfaceHigh,
                                topLeft = Offset(lx - lw / 2f, ly - lh / 2f),
                                size = Size(lw, lh),
                                cornerRadius = CornerRadius(10f * scale, 10f * scale)
                            )
                            val leafLayout = textMeasurer.measure(
                                text = leaf.title.take(18),
                                style = androidx.compose.ui.text.TextStyle(
                                    color = onSurface,
                                    fontSize = (9.5f * scale).coerceIn(7f, 16f).sp
                                ),
                                constraints = Constraints(maxWidth = (lw - 10f).toInt().coerceAtLeast(20)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            drawText(
                                leafLayout,
                                topLeft = Offset(lx - leafLayout.size.width / 2f, ly - leafLayout.size.height / 2f)
                            )
                        }

                        val bw = 136f * scale
                        val bh = 42f * scale
                        drawRoundRect(
                            color = secondaryContainer,
                            topLeft = Offset(bx - bw / 2f, by - bh / 2f),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(14f * scale, 14f * scale)
                        )
                        val bLayout = textMeasurer.measure(
                            text = branch.title.take(20),
                            style = androidx.compose.ui.text.TextStyle(
                                color = onSecondaryContainer,
                                fontSize = (10.5f * scale).coerceIn(8f, 18f).sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            constraints = Constraints(maxWidth = (bw - 12f).toInt().coerceAtLeast(20)),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        drawText(
                            bLayout,
                            topLeft = Offset(bx - bLayout.size.width / 2f, by - bLayout.size.height / 2f)
                        )
                    }

                    // Root node
                    val rw = 160f * scale
                    val rh = 52f * scale
                    drawRoundRect(
                        color = primaryContainer,
                        topLeft = Offset(cx - rw / 2f, cy - rh / 2f),
                        size = Size(rw, rh),
                        cornerRadius = CornerRadius(16f * scale, 16f * scale)
                    )
                    val rLayout = textMeasurer.measure(
                        text = root.title.take(24),
                        style = androidx.compose.ui.text.TextStyle(
                            color = onPrimaryContainer,
                            fontSize = (12f * scale).coerceIn(9f, 20f).sp,
                            fontWeight = FontWeight.Bold
                        ),
                        constraints = Constraints(maxWidth = (rw - 16f).toInt().coerceAtLeast(20)),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    drawText(
                        rLayout,
                        topLeft = Offset(cx - rLayout.size.width / 2f, cy - rLayout.size.height / 2f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MindMapOutlineNode(node: MindMapNode, level: Int) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (level * 16).dp),
        shape = RoundedCornerShape(12.dp),
        color = when (level) {
            0 -> MaterialTheme.colorScheme.primaryContainer
            1 -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
            else -> MaterialTheme.colorScheme.surfaceContainer
        }
    ) {
        Text(
            text = node.title,
            style = if (level == 0) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.bodySmall.copy(fontWeight = if (level == 1) FontWeight.SemiBold else FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
    node.children.forEach { child ->
        MindMapOutlineNode(node = child, level = level + 1)
    }
}

@Composable
private fun ComparePane(
    otherSummaries: List<SummaryEntity>,
    comparisonMarkdown: String,
    fontSizeSp: Float,
    onSelectOther: (SummaryEntity) -> Unit
) {
    val s = LocalAppStrings.current
    if (comparisonMarkdown.isNotBlank()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MarkdownView(markdown = comparisonMarkdown, fontSizeSp = fontSizeSp)
        }
        return
    }
    if (otherSummaries.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = s.studyCompareNeedMore,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp)
            )
        }
        return
    }
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = s.studyComparePickHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(otherSummaries, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable { onSelectOther(item) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = item.documentTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.formatLabel} • ${item.scopeLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioMarkdownPane(
    title: String,
    description: String,
    buttonLabel: String,
    markdown: String,
    fontSizeSp: Float,
    accentColor: androidx.compose.ui.graphics.Color,
    showListenButton: Boolean,
    onListen: () -> Unit,
    onGenerate: () -> Unit,
    testTag: String
) {
    val isArabic = LocalAppLanguage.current.usesArabicUi
    val context = LocalContext.current
    var copied by remember(markdown) { mutableStateOf(false) }

    if (markdown.isBlank()) {
        EmptyStudyPane(
            description = "$title\n\n$description",
            buttonLabel = buttonLabel,
            onAction = onGenerate,
            testTag = testTag
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = accentColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = accentColor,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showListenButton) {
                    IconButton(onClick = onListen, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = if (isArabic) "استماع" else "Listen",
                            tint = accentColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText(title, markdown))
                        copied = true
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                        contentDescription = if (isArabic) "نسخ" else "Copy",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onGenerate, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = if (isArabic) "إعادة توليد" else "Regenerate",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        MarkdownView(markdown = markdown, fontSizeSp = fontSizeSp)
        Spacer(modifier = Modifier.height(18.dp))
    }
}

@Composable
private fun EmptyStudyPane(
    description: String,
    buttonLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onAction,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTag),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(buttonLabel)
        }
    }
}

@Composable
private fun PodcastAudioPane(
    summaryTitle: String,
    transcriptMarkdown: String,
    fontSizeSp: Float,
    ttsState: TtsUiState,
    podcastConfig: PodcastConfig,
    cyanAccent: Color,
    violetAccent: Color,
    mintAccent: Color,
    onUpdateConfig: (PodcastConfig) -> Unit,
    onPreviewVoice: (GeminiVoice, Boolean) -> Unit,
    onPlayOrGenerate: () -> Unit,
    onRegenerate: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenFullPlayer: () -> Unit
) {
    val isArabic = LocalAppLanguage.current.usesArabicUi
    var showTranscript by remember(transcriptMarkdown) { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    val (hostAName, hostBName) = podcastConfig.hostNames(isArabic)
    val hostAGenderLabel = if (podcastConfig.genderMode.hostAIsFemale) {
        if (isArabic) "أنثى" else "Female"
    } else {
        if (isArabic) "ذكر" else "Male"
    }
    val hostBGenderLabel = if (podcastConfig.genderMode.hostBIsFemale) {
        if (isArabic) "أنثى" else "Female"
    } else {
        if (isArabic) "ذكر" else "Male"
    }
    val isThisPodcastActive = ttsState.isActive && ttsState.isPodcastMode
    val isHostASpeaking = isThisPodcastActive && !ttsState.activeSpeakerIsHostB
    val isHostBSpeaking = isThisPodcastActive && ttsState.activeSpeakerIsHostB
    val hasEpisode = transcriptMarkdown.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Luxury Two-Host Audio Podcast Studio Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.2.dp, LuxuryTokens.neonBorderBrush)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LuxuryTokens.auroraHeroBrush)
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeonLiveDot(color = if (isThisPodcastActive && ttsState.isPlaying) mintAccent else cyanAccent)
                    Text(
                        text = if (isArabic) "بودكاست صوتي حقيقي بحوار ثنائي" else "Real Two-Host Audio Podcast",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Dual Host Avatars reflecting real chosen names, genders, and voices
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PodcastHostChip(
                        name = hostAName,
                        role = "$hostAGenderLabel · ${podcastConfig.hostAVoice.voiceName}",
                        accent = cyanAccent,
                        isActive = isHostASpeaking
                    )
                    PodcastHostChip(
                        name = hostBName,
                        role = "$hostBGenderLabel · ${podcastConfig.hostBVoice.voiceName}",
                        accent = violetAccent,
                        isActive = isHostBSpeaking
                    )
                }

                // Live Waveform & Progress
                AnimatedWaveformBars(
                    isPlaying = isThisPodcastActive && ttsState.isPlaying,
                    isLoading = isThisPodcastActive && ttsState.isLoading,
                    barCount = 9,
                    maxHeight = 36.dp,
                    barWidth = 4.dp,
                    barSpacing = 5.dp,
                    activeColor = if (isHostBSpeaking) violetAccent else cyanAccent,
                    inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
                )

                if (isThisPodcastActive) {
                    NeonGlowBadge(
                        label = if (isArabic) {
                            "يتحدث الآن: ${ttsState.activeSpeakerName} (${ttsState.currentChunkIndex + 1}/${ttsState.totalChunks.coerceAtLeast(1)})"
                        } else {
                            "Speaking: ${ttsState.activeSpeakerName} (${ttsState.currentChunkIndex + 1}/${ttsState.totalChunks.coerceAtLeast(1)})"
                        },
                        accent = if (isHostBSpeaking) violetAccent else cyanAccent,
                        liveDot = ttsState.isPlaying
                    )
                } else {
                    Text(
                        text = if (isArabic) {
                            "${podcastConfig.duration.labelAr} (${podcastConfig.duration.minutesAr}) • ${podcastConfig.genderMode.labelAr} • $hostAName & $hostBName"
                        } else {
                            "${podcastConfig.duration.labelEn} (${podcastConfig.duration.minutesEn}) • ${podcastConfig.genderMode.labelEn} • $hostAName & $hostBName"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                // Primary Play / Pause / Generate & Play Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(LuxuryTokens.neonCtaBrush)
                ) {
                    Button(
                        onClick = {
                            if (isThisPodcastActive) onTogglePlayPause() else onPlayOrGenerate()
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("studio_play_audio_podcast"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = when {
                                isThisPodcastActive && ttsState.isPlaying -> Icons.Rounded.Pause
                                else -> Icons.Rounded.PlayArrow
                            },
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isThisPodcastActive && ttsState.isLoading -> if (isArabic) "جاري تحضير الصوت الطبيعي..." else "Preparing natural audio..."
                                isThisPodcastActive && ttsState.isPlaying -> if (isArabic) "إيقاف مؤقت" else "Pause Podcast"
                                isThisPodcastActive -> if (isArabic) "استكمال الاستماع" else "Resume Podcast"
                                hasEpisode -> if (isArabic) "تشغيل حلقة البودكاست" else "Play Podcast Episode"
                                else -> if (isArabic) "توليد وتشغيل البودكاست الصوتي" else "Generate & Play Audio Podcast"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Secondary transport bar when active or generated
                if (isThisPodcastActive || hasEpisode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onPrev,
                            enabled = isThisPodcastActive && ttsState.currentChunkIndex > 0
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = if (isArabic) "السابق" else "Previous")
                        }
                        TextButton(onClick = onOpenFullPlayer, enabled = isThisPodcastActive) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isArabic) "المشغّل الكامل" else "Full Player", maxLines = 1)
                        }
                        TextButton(onClick = onRegenerate) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isArabic) "حلقة جديدة" else "New Episode", maxLines = 1)
                        }
                        IconButton(
                            onClick = onNext,
                            enabled = isThisPodcastActive && ttsState.currentChunkIndex + 1 < ttsState.totalChunks
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = if (isArabic) "التالي" else "Next")
                        }
                    }
                }

                if (!ttsState.errorMessage.isNullOrBlank() && isThisPodcastActive) {
                    Text(
                        text = ttsState.errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Podcast Episode & Voice Studio Controls (Duration, Gender Pair, Per-Host Voices + Preview)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showControls = !showControls },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = cyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isArabic) "إعدادات المدة وجنس المتحاورين والأصوات" else "Duration, Host Gender & Voices",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (showControls) (if (isArabic) "إخفاء" else "Hide") else (if (isArabic) "تعديل" else "Edit"),
                        style = MaterialTheme.typography.labelSmall,
                        color = cyanAccent
                    )
                }

                if (showControls) {
                    // 1. Duration
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isArabic) "مدة الحلقة" else "Episode Duration",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PodcastDuration.entries.forEach { dur ->
                                val selected = podcastConfig.duration == dur
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateConfig(podcastConfig.copy(duration = dur)) },
                                    label = {
                                        Text(
                                            text = if (isArabic) "${dur.labelAr} (${dur.minutesAr})" else "${dur.labelEn} (${dur.minutesEn})",
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .testTag("podcast_duration_${dur.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // 2. Host Genders Pair
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isArabic) "جنس المتحاورين" else "Host Gender Pair",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PodcastGenderMode.entries.forEach { mode ->
                                val selected = podcastConfig.genderMode == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateConfig(podcastConfig.withGenderMode(mode)) },
                                    label = {
                                        Text(
                                            text = if (isArabic) mode.labelAr else mode.labelEn,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .testTag("podcast_gender_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // 3. Host A Voice Picker + Live Preview
                    PodcastVoicePickerRow(
                        label = if (isArabic) "صوت المحاور الأول ($hostAName — $hostAGenderLabel)" else "Host A voice ($hostAName — $hostAGenderLabel)",
                        selectedVoice = podcastConfig.hostAVoice,
                        accent = cyanAccent,
                        isArabic = isArabic,
                        onSelect = { v -> onUpdateConfig(podcastConfig.copy(hostAVoice = v)) },
                        onPreview = { v -> onPreviewVoice(v, false) }
                    )

                    // 4. Host B Voice Picker + Live Preview
                    PodcastVoicePickerRow(
                        label = if (isArabic) "صوت المحاور الثاني ($hostBName — $hostBGenderLabel)" else "Host B voice ($hostBName — $hostBGenderLabel)",
                        selectedVoice = podcastConfig.hostBVoice,
                        accent = violetAccent,
                        isArabic = isArabic,
                        onSelect = { v -> onUpdateConfig(podcastConfig.copy(hostBVoice = v)) },
                        onPreview = { v -> onPreviewVoice(v, true) }
                    )

                    if (hasEpisode) {
                        Text(
                            text = if (isArabic) {
                                "تغيير الأصوات يطبّق فوراً على الحلقة الحالية. لتطبيق مدة أو أدوار جديدة، اضغط «حلقة جديدة»."
                            } else {
                                "Voice changes apply live to this episode. Tap \"New Episode\" to apply a new duration or gender grammar."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Transcript stays collapsed by default so the experience is audio-first!
        if (hasEpisode) {
            TextButton(
                onClick = { showTranscript = !showTranscript },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = if (showTranscript) {
                        if (isArabic) "إخفاء نص الحوار" else "Hide transcript"
                    } else {
                        if (isArabic) "عرض نص الحوار (اختياري)" else "Show transcript (optional)"
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (showTranscript) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(modifier = Modifier.padding(12.dp)) {
                        MarkdownView(
                            markdown = transcriptMarkdown,
                            fontSizeSp = fontSizeSp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PodcastVoicePickerRow(
    label: String,
    selectedVoice: GeminiVoice,
    accent: Color,
    isArabic: Boolean,
    onSelect: (GeminiVoice) -> Unit,
    onPreview: (GeminiVoice) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(
                onClick = { onPreview(selectedVoice) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isArabic) "معاينة" else "Preview",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GeminiVoice.entries.forEach { voice ->
                val isSelected = selectedVoice == voice
                val genderTag = if (voice.isFemale) {
                    if (isArabic) "أنثى" else "F"
                } else {
                    if (isArabic) "ذكر" else "M"
                }
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(voice) },
                    label = {
                        Text(
                            text = "${voice.voiceName} · $genderTag",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.heightIn(min = 38.dp)
                )
            }
        }
    }
}

@Composable
private fun PodcastHostChip(
    name: String,
    role: String,
    accent: Color,
    isActive: Boolean
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) accent else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isActive) 0.30f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Podcasts,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (isActive) accent else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = role,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
