package com.example.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.model.AiProviderType
import com.example.data.model.AppLanguage
import com.example.data.model.AppTab
import com.example.data.model.DocumentFormat
import com.example.data.model.GeminiVoice
import com.example.data.model.OutputMode
import com.example.data.model.PipelineStage
import com.example.data.model.ReadingTheme
import com.example.data.model.ScopeMode
import com.example.data.model.SummaryFontFamily
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.data.model.SummaryTextAlign
import com.example.data.model.TargetSizeUnit

data class ProviderStrings(
    val name: String,
    val subtitle: String,
    val freeHint: String
)

data class StyleStrings(
    val title: String,
    val shortTitle: String,
    val description: String
)

data class CommonStrings(
    val appName: String,
    val heroTitle: String,
    val heroSubtitle: String,
    val close: String,
    val cancel: String,
    val clear: String,
    val clearAll: String,
    val delete: String,
    val copy: String,
    val copiedOk: String,
    val copiedShort: String,
    val copyError: String,
    val quickLabel: String,
    val selectAll: String,
    val apply: String,
    val dismiss: String,
    val remove: String,
    val selected: String,
    val select: String,
    val openExternal: String,
    val openSite: String,
    val send: String,
    val apiSettings: String,
    val versionPrefix: String,
    val noKeyBadge: String,
    val readyBadge: String,
    val addKeyPromptBadge: String,
    val tabSummarize: String,
    val tabVideos: String,
    val tabWeb: String,
    val tabLibrary: String,
    val tabSettings: String,
    val languageSectionTitle: String,
    val languageHint: String,
    val allLanguagesBtn: (Int) -> String = { n -> "All $n languages" },
    val languageSearchPlaceholder: String = "Search language...",
    val noMatchingLanguage: String = "No matching languages found."
)

data class HomeStrings(
    val uploadBookTitle: String,
    val uploadAnotherBookTitle: String,
    val uploadFormatsHint: String,
    val pickImagesLabel: String,
    val pasteTextLabel: String,
    val trySampleLabel: String,
    val sampleAiLabel: String,
    val sampleHabitsLabel: String,
    val addedBookTitle: String,
    val addedBooksTitle: String,
    val addMoreBooksHint: String,
    val activeBooksCount: (Int, Int) -> String,
    val tocReadyBadge: String,
    val statImages: String,
    val statPages: String,
    val statParts: String,
    val statWords: String,
    val statTokens: String,
    val ocrResultLabel: (Int, Int, Int) -> String,
    val ocrImagesBtn: (Int) -> String,
    val ocrSingleImageBtn: String,
    val ocrPdfPagesBtn: (Int) -> String,
    val multiBookModeTitle: (Int) -> String,
    val multiBookModeDesc: String,
    val totalSummaryStats: (Int, String, String) -> String,
    val selectedSummaryStats: (Int, String, String) -> String,
    val directRequestBadge: String,
    val scopeSectionTitle: String,
    val detectChaptersBtn: String,
    val detectingChaptersBtn: String,
    val scopeAll: String,
    val scopeChapters: String,
    val scopeRange: String,
    val pickChaptersCount: (Int, Int) -> String,
    val quickFirstChapters: String,
    val firstNLabel: (Int) -> String,
    val firstNPagesLabel: (Int) -> String,
    val chapterCountFromStart: (Int) -> String,
    val pageShortPrefix: String,
    val wordsUnitShort: String,
    val tokensUnitShort: String,
    val pageRangeHint: (Int) -> String,
    val chunkRangeHint: (Int) -> String,
    val pageSpanBadge: (Int) -> String,
    val chunkSpanBadge: (Int) -> String,
    val fromPageLabel: String,
    val toPageLabel: String,
    val fromChunkLabel: String,
    val toChunkLabel: String
)

data class ConfigStrings(
    val styleSectionTitle: String,
    val lengthLabel: String,
    val lengthAutoLabel: String,
    val lengthShort: String,
    val lengthMedium: String,
    val lengthDetailed: String,
    val customInstructionsLabel: String,
    val customInstructionsPlaceholder: String,
    val outputModeTitle: String,
    val modeSummarize: String,
    val modeBalanced: String,
    val modeExpand: String,
    val modeSummarizeDesc: String,
    val modeBalancedDesc: String,
    val modeExpandDesc: String,
    val targetSizeTitle: String,
    val targetAuto: String,
    val targetWords: String,
    val targetChars: String,
    val targetPages: String,
    val targetBullets: String,
    val targetWordsHint: String,
    val targetCharsHint: String,
    val targetPagesHint: String,
    val targetBulletsHint: String,
    val targetWordsInput: String,
    val targetCharsInput: String,
    val targetPagesInput: String,
    val targetBulletsInput: String,
    val targetPagesNote: String,
    val targetBulletsExactNote: String,
    val targetBulletsListNote: String,
    val targetWordsNote: String,
    val targetCharsNote: String,
    val clearValueDesc: String,
    val pagePresetSuffix: String,
    val bulletPresetSuffix: String,
    val targetBadgeWords: (Int) -> String,
    val targetBadgeChars: (Int) -> String,
    val targetBadgePages: (Int) -> String,
    val targetBadgeBullets: (Int) -> String,
    val ctaUploadFirst: String,
    val ctaSelectBook: String,
    val ctaSetApiKey: String,
    val ctaSelectChapterOrOcr: String,
    val ctaExpandMultiBooks: (Int, Int) -> String,
    val ctaSummarizeMultiBooks: (Int, Int) -> String,
    val ctaExpandParts: (Int) -> String,
    val ctaSummarizeParts: (Int) -> String,
    val ctaExpandNow: String,
    val startSummarizeLabel: String,
    val pasteDialogTitle: String,
    val pasteDialogTitleField: String,
    val pasteDialogBodyField: String,
    val pasteDialogBodyPlaceholder: String,
    val pasteDialogConfirm: String
)

data class MediaStrings(
    val videosHeader: String,
    val videosSubtitle: String,
    val modeSearch: String,
    val modeLinks: String,
    val searchPlaceholder: String,
    val searchButton: String,
    val searchingLabel: String,
    val linksPlaceholder: String,
    val addLinksButton: String,
    val selectedQueueTitle: String,
    val summarizeVideosCta: (Int) -> String,
    val noResultsYet: String,
    val noResultsFound: String,
    val addVideoPrompt: String,
    val videoTimeRangeTitle: String,
    val videoFull: String,
    val videoCustomMin: String,
    val fromMin: String,
    val toMin: String,
    val minUnitShort: String,
    val webHeader: String,
    val webSubtitle: String,
    val webSearchPlaceholder: String,
    val webLinksPlaceholder: String,
    val selectedWebTitle: String,
    val summarizeWebCta: (Int) -> String,
    val noWebResultsYet: String,
    val checkWordCounts: String,
    val checkingWordCounts: String,
    val extractedWordsLabel: (Int) -> String,
    val totalExtractedWordsLabel: (Int) -> String,
    val queueWordSuffix: (Int) -> String,
    val pageIndicator: (Int) -> String,
    val resultsRangeLabel: (Int, Int, Int) -> String,
    val prevPage: String,
    val nextPage: String,
    val loadMoreResults: String,
    val directLinkDetected: String
)

data class ResultLibStrings(
    val exportMd: String,
    val exportTxt: String,
    val exportPdf: String,
    val exportImage: String,
    val resummarize: String,
    val exportedPdfOk: String,
    val exportedPngOk: String,
    val exportedMdOk: String,
    val exportedTxtOk: String,
    val exportFailed: String,
    val outputMetaBadge: (Int, String) -> String,
    val lessThanOnePage: String,
    val approxPagesShort: (String) -> String,
    val targetMetaBadge: (String) -> String,
    val sourceMetaBadge: (Int) -> String,
    val chunksMetaBadge: (Int) -> String,
    val decreaseFontDesc: String,
    val increaseFontDesc: String,
    val resummarizeSheetTitle: String,
    val resummarizeSheetSubtitle: (String) -> String,
    val extraInstructionsShort: String,
    val resummarizeNowBtn: String,
    val libraryTitle: String,
    val libraryEmpty: String,
    val librarySearchPlaceholder: String,
    val libraryEmptyDesc: String,
    val libraryNoMatchHint: String,
    val libraryEmptyCta: String,
    val libraryItemStats: (Int, Int) -> String,
    val deleteSummaryTitle: String,
    val deleteSummaryBody: (String) -> String
)

data class SettingsStrings(
    val settingsTitle: String,
    val settingsSubtitle: String,
    val selectProviderTitle: String,
    val visionBadge: String,
    val firebaseNotReadyCd: String,
    val readyNoKeyCd: String,
    val keySavedCd: String,
    val missingFirebaseBanner: String,
    val switchToGeminiApiBtn: String,
    val apiKeyLabel: (String) -> String,
    val customKeyPlaceholder: String,
    val toggleKeyVisibilityCd: String,
    val presetModelsTitle: String,
    val modelNameLabel: String,
    val testConnectionBtn: String,
    val testingConnectionBtn: String,
    val responseLatency: (Long) -> String,
    val appCheckDiagTitle: String,
    val appCheckProjectLine: (String, String) -> String,
    val appCheckRecaptchaLine: (Boolean, String) -> String,
    val appCheckProbeBtn: String,
    val appCheckProbingBtn: String,
    val appCheckProbeOk: String,
    val appCheckProbeFail: (String) -> String,
    val perfSectionTitle: String,
    val maxChunkLabel: String,
    val maxChunkDesc: String,
    val delayLabel: String,
    val delayNone: String,
    val delaySeconds: (Int) -> String,
    val delayDesc: String,
    val readingFontSizeLabel: String,
    val clearKeysBtn: String,
    val confirmClearKeysTitle: String,
    val confirmClearKeysYes: String,
    val keysClearedSnack: String,
    val connMissingKeyError: String,
    val connNoInternetError: String,
    val connSuccessMsg: (String, String) -> String,
    val connReplyFallback: String,
    val connFailPrefix: (String) -> String,
    val pipelineExtractStep: String,
    val pipelineChunkStep: String,
    val pipelineOcrStep: String,
    val pipelineSummarizeStep: String,
    val pipelineMergeStep: String,
    val pipelineDoneStep: String,
    val pipelineErrorStep: String,
    val pipelineCancelCd: String,
    val pipelineLivePreview: String,
    val chatButton: String,
    val chatTitle: String,
    val chatPlaceholder: String,
    val chatEmptyHint: String,
    val chatGroundedFull: String,
    val chatGroundedSummaryOnly: String,
    val chatThinking: String,
    val chatClear: String,
    val chatSuggestion1: String,
    val chatSuggestion2: String,
    val chatSuggestion3: String
)

data class ReadingStrings(
    val share: String,
    val shareSummaryTitle: String,
    val shareAsText: String,
    val shareAsTextDesc: String,
    val shareAsMarkdown: String,
    val shareAsMarkdownDesc: String,
    val shareAsPdf: String,
    val shareAsPdfDesc: String,
    val shareAsImage: String,
    val shareAsImageDesc: String,
    val shareFailed: String,
    val shareChooserTitle: String,
    val addToFavorites: String,
    val removeFromFavorites: String,
    val addedToFavoritesSnack: String,
    val removedFromFavoritesSnack: String,
    val libraryFilterAll: (Int) -> String,
    val libraryFilterFavorites: (Int) -> String,
    val libraryFavoritesEmpty: String,
    val libraryFavoritesEmptyDesc: String,
    val appearanceSectionTitle: String,
    val readingThemeTitle: String,
    val themeDark: String,
    val themeAmoled: String,
    val themeSepia: String,
    val themeLight: String,
    val nightDimLabel: String,
    val nightDimOff: String,
    val formatSheetTitle: String,
    val formatSheetSubtitle: String,
    val formatPreviewLabel: String,
    val formatPreviewSample: String,
    val fontFamilyTitle: String,
    val fontSans: String,
    val fontSerif: String,
    val fontMono: String,
    val lineSpacingTitle: String,
    val spacingCompact: String,
    val spacingBalanced: String,
    val spacingAiry: String,
    val paragraphSpacingTitle: String,
    val textAlignTitle: String,
    val alignStart: String,
    val alignJustify: String,
    val alignCenter: String,
    val readingMarginsTitle: String,
    val marginNarrow: String,
    val marginNormal: String,
    val marginWide: String,
    val sectionDividersLabel: String,
    val resetFormatBtn: String,
    val formatResetSnack: String,
    val summarySavedSnack: String,
    val summaryDeletedSnack: String,
    val nightReadingToggleCd: String,
    val appTextScaleLabel: String,
    val fontGroupAll: String,
    val fontGroupArabic: String,
    val fontGroupLatin: String,
    val fontGroupCoptic: String,
    val copticFontNote: String,
    val sizeSmall: String,
    val sizeDefault: String,
    val sizeLarge: String,
    val sizeExtraLarge: String,
    val fontCountBadge: (Int) -> String
)

data class TtsStrings(
    val readAloud: String,
    val listeningNow: String,
    val generatingAudio: String,
    val paused: String,
    val play: String,
    val pause: String,
    val stop: String,
    val previousPart: String,
    val nextPart: String,
    val speedLabel: String,
    val engineTitle: String,
    val engineGeminiAi: String,
    val engineDeviceTts: String,
    val voiceTitle: String,
    val voiceDescKore: String,
    val voiceDescCharon: String,
    val voiceDescZephyr: String,
    val voiceDescPuck: String,
    val voiceDescAoede: String,
    val voiceDescOrus: String,
    val partProgress: (Int, Int) -> String,
    val retryAudio: String,
    val switchToDeviceVoice: String,
    val audioPlayerTitle: String,
    val audioPlayerSubtitle: String,
    val noAudioError: String,
    val voiceFemale: String,
    val voiceMale: String
)

data class ResearchStrings(
    val modeLabel: String,
    val cardTitle: String,
    val cardSubtitle: String,
    val topicLabel: String,
    val topicPlaceholder: String,
    val depthLabel: String,
    val depthQuick: String,
    val depthStandard: String,
    val depthDeep: String,
    val focusHint: String,
    val startCta: String,
    val phasePlanningTitle: String,
    val phaseSearchingTitle: String,
    val phaseReadingTitle: String,
    val phaseSynthesizingTitle: String,
    val completedStatus: String,
    val readingProgressDetail: (Int, Int) -> String,
    val synthesizingDetail: (Int) -> String,
    val scopeSourcesLabel: (Int) -> String,
    val resultFormatBadge: String,
    val referencesHeading: String,
    val emptyTopicError: String,
    val noSourcesFoundError: String,
    val strictVerifiedToggle: String = "Verified Sources Only",
    val verifiedPriorityDesc: String = "Prioritizes .edu, .gov, peer-reviewed journals & official encyclopedias",
    val tierAcademic: String = "Peer-Reviewed / Academic",
    val tierOfficial: String = "Official",
    val tierReference: String = "Reference",
    val tierPreprint: String = "Preprint",
    val tierTrusted: String = "Trusted Media",
    val tierWeb: String = "Web",
    val filterAllLabel: (Int) -> String = { n -> "All ($n)" },
    val tierAcademicDesc: String = "Peer-reviewed journals, universities & .edu/.ac domains",
    val tierOfficialDesc: String = "Government agencies, international bodies & .gov",
    val tierReferenceDesc: String = "Encyclopedias, standards & curated reference hubs",
    val tierPreprintDesc: String = "Preliminary manuscripts before peer review (arXiv, bioRxiv, SSRN)",
    val tierTrustedDesc: String = "Established newsrooms & verified publications",
    val tierWebDesc: String = "General web pages, indexers & independent blogs",
    val groupedByTrustHint: String = "Results grouped by source reliability",
    val groupCountLabel: (Int) -> String = { n -> if (n == 1) "1 source" else "$n sources" }
)

data class AuthStrings(
    val welcomeTitle: String = "Artificial Summarizer",
    val welcomeSubtitle: String = "Your cloud-synced library for books, web research, videos, and Gemini AI conversations.",
    val signInTab: String = "Sign In",
    val signUpTab: String = "Create Account",
    val signInDesc: String = "Sign in with Google to restore all your saved summaries and favorites.",
    val signUpDesc: String = "Create a cloud vault instantly with Google so your summaries survive uninstalls or device switches.",
    val continueWithGoogle: String = "Sign in with Google",
    val createAccountWithGoogle: String = "Create account with Google",
    val signingInLabel: String = "Signing in...",
    val cloudBenefit1: String = "Automatic cloud backup across uninstalls & new phones",
    val cloudBenefit2: String = "Instant Google One-Tap login — no passwords to lose",
    val cloudBenefit3: String = "Favorites, full summaries & research citations synced",
    val accountSectionTitle: String = "Account & Cloud Sync",
    val cloudSyncedCount: (Int) -> String = { n -> "Synced • $n summaries backed up" },
    val cloudSyncing: String = "Syncing with cloud...",
    val cloudSyncNow: String = "Sync Now",
    val signOut: String = "Sign Out",
    val signOutConfirmTitle: String = "Sign out of Google account?",
    val signOutConfirmBody: String = "Your summaries remain safely stored in your Google cloud account and can be restored anytime.",
    val cloudProtectedBadge: String = "Cloud Backed Up",
    val authFailedPrefix: String = "Google Sign-In failed",
    val restoringSessionTitle: String = "Restoring your session...",
    val restoringSessionSubtitle: String = "Loading your saved Google account and cloud library",
    val restoringManualFallback: String = "Sign in manually",
    val rememberedAccountLabel: (String) -> String = { acc -> "Saved account: $acc" }
)

data class AiChatStrings(
    val assistantTitle: String = "Gemini AI Chat & Search",
    val assistantSubtitle: String = "Converse naturally or enable live web search with verified citations",
    val openAssistantFab: String = "AI Chat",
    val webSearchToggleLabel: String = "Live Web Search",
    val webSearchOnHint: String = "Answers are grounded in live search & verified academic/official sources",
    val webSearchOffHint: String = "Direct Gemini conversation mode (no web search)",
    val verifiedOnlyToggle: String = "Verified Only",
    val searchingWebStatus: String = "Searching verified sources on the web...",
    val sourcesUsedLabel: (Int) -> String = { n -> "Sources ($n)" },
    val deepResearchTopicBtn: String = "Deep Research this topic",
    val suggestion1: String = "Latest breakthroughs in solid-state batteries 2026",
    val suggestion2: String = "Compare intermittent fasting scientific studies",
    val suggestion3: String = "Explain quantum error correction clearly",
    val suggestion4: String = "Build a 7-day focused deep work plan",
    val inputPlaceholder: String = "Ask Gemini anything or search the web...",
    val clearConversation: String = "New Chat",
    val savedChatsTitle: String = "Saved Chats",
    val savedChatsEmpty: String = "No saved conversations yet",
    val savedChatsEmptyHint: String = "Your AI chats are saved automatically on this device so you can continue anytime.",
    val newChatButton: String = "New Chat",
    val deleteChatTitle: String = "Delete conversation?",
    val deleteChatConfirm: String = "This saved conversation will be permanently removed from this device.",
    val messagesCountLabel: (Int) -> String = { n -> "$n messages" },
    val clearAllChats: String = "Clear all",
    val backToChat: String = "Back to chat",
    val searchChatsPlaceholder: String = "Search conversations...",
    val pinChat: String = "Pin chat",
    val unpinChat: String = "Unpin chat",
    val renameChat: String = "Rename chat",
    val renameChatTitle: String = "Rename conversation",
    val exportChat: String = "Export chat",
    val voiceInputCd: String = "Voice input",
    val voiceUnavailable: String = "Voice recognition is not available on this device",
    val attachFileCd: String = "Attach image or file",
    val attachImage: String = "Image (OCR)",
    val attachDocument: String = "Document (PDF/TXT/DOCX)",
    val regenerateAction: String = "Regenerate",
    val shorterAction: String = "Shorter",
    val expandAction: String = "Expand",
    val shorterPrompt: String = "Summarize your previous answer concisely into a few crisp bullet points.",
    val expandPrompt: String = "Expand on your previous answer with deeper details, examples, and structure."
)

data class ExtraFeatureStrings(
    val studyToolsTitle: String = "Study Tools",
    val studyFlashcardsTab: String = "Cards",
    val studyQuizTab: String = "Quiz",
    val studyMindMapTab: String = "Map",
    val studyCompareTab: String = "Compare",
    val studyGeneratingLabel: String = "Generating with AI...",
    val studyRetryLabel: String = "Retry",
    val studyGenerateBtn: String = "Generate now",
    val studyRegenerateBtn: String = "New set",
    val studyFlashcardsHint: String = "Turn this summary into interactive flip flashcards for fast revision.",
    val studyQuizHint: String = "Create a multiple-choice quiz with instant feedback and explanations.",
    val studyMindMapHint: String = "Build an interactive visual mind map of the main ideas and branches.",
    val studyComparePickHint: String = "Select another saved summary to generate a structured comparison table:",
    val studyCompareNeedMore: String = "Save at least one more summary in Library to compare them side by side.",
    val studyQuestionLabel: String = "Question",
    val studyAnswerLabel: String = "Answer",
    val studyTapToFlipHint: String = "Tap card to flip",
    val studyPrevLabel: String = "Prev",
    val studyNextLabel: String = "Next",
    val studyQuizScoreLabel: (Int, Int) -> String = { ok, total -> "Score: $ok / $total" },
    val studyMindMapVisual: String = "Visual",
    val studyMindMapOutline: String = "Outline",
    val notesSheetTitle: String = "Highlights & Notes",
    val notesExcerptLabel: String = "Highlighted quote or key line",
    val notesBodyLabel: String = "Your personal note (optional)",
    val notesSaveButton: String = "Save note",
    val notesEmptyHint: String = "Save key quotes and personal thoughts while reading this summary.",
    val folderAllLabel: String = "All Folders",
    val folderEditTitle: String = "Organize summary",
    val folderInputLabel: String = "Folder name",
    val tagsInputLabel: String = "Tags (comma-separated)",
    val backupSectionTitle: String = "Local Backup & Restore",
    val backupSectionDesc: String = "Export or restore all summaries, notes, and AI chats as a JSON file — no account needed.",
    val backupExportBtn: String = "Export Backup",
    val backupImportBtn: String = "Restore Backup",
    val backupExportOk: String = "Backup saved successfully",
    val backupImportOk: (Int, Int, Int) -> String = { s, c, h -> "Restored: $s summaries, $c chats, $h notes" },
    val backupFailed: String = "Backup operation failed",
    val speedModeTitle: String = "Search Speed & Data Mode",
    val speedModeFast: String = "Fast Mode",
    val speedModeFastDesc: String = "Top 5 engines, early exit, lighter data usage",
    val speedModeThorough: String = "Thorough Mode",
    val speedModeThoroughDesc: String = "Deeper sources & full-page extraction",
    val studyGlossaryTab: String = "Glossary",
    val studyGlossaryHint: String = "Extract key terms, definitions, people, and dates from this summary.",
    val exportAnkiBtn: String = "Anki CSV",
    val saveDeckBtn: String = "Save to Deck",
    val deckSavedSnack: (Int) -> String = { n -> "Saved $n flashcards for spaced review" },
    val srAgain: String = "Again",
    val srHard: String = "Hard",
    val srGood: String = "Good",
    val srEasy: String = "Easy",
    val srDueLabel: (Int) -> String = { n -> "$n due" },
    val levelSimple: String = "Simple",
    val levelStandard: String = "Standard",
    val levelAcademic: String = "Academic",
    val rewriteLevelTitle: String = "Reading Level",
    val rewriteSaveCopy: String = "Save copy",
    val speedReaderTitle: String = "Speed Reader",
    val bionicMode: String = "Bionic",
    val rsvpMode: String = "RSVP",
    val wpmLabel: (Int) -> String = { n -> "$n WPM" },
    val globalSearchTitle: String = "Global Search",
    val globalSearchHint: String = "Search summaries, notes, and AI chats...",
    val globalSearchEmpty: String = "Type a keyword to search across your entire library",
    val globalSearchNoResults: String = "No matching items found",
    val trashTitle: String = "Trash (30 days)",
    val trashEmpty: String = "Trash is empty",
    val trashEmptyHint: String = "Deleted summaries and AI chats stay here for 30 days before permanent removal.",
    val trashRestore: String = "Restore",
    val trashDeleteForever: String = "Delete",
    val trashEmptyAll: String = "Empty Trash",
    val movedToTrashSnack: String = "Moved to Trash",
    val undoAction: String = "Undo",
    val promptsTitle: String = "Saved Prompts",
    val promptsEmptyHint: String = "Save your favorite AI instructions for 1-tap reuse.",
    val promptNameLabel: String = "Short name",
    val promptBodyLabel: String = "Prompt instruction",
    val promptSaveBtn: String = "Save Prompt",
    val synthesizeBtn: String = "Synthesize",
    val selectMultipleBtn: String = "Select",
    val synthesizingSnack: String = "Synthesizing selected summaries...",
    val citationsTitle: String = "Academic Citations",
    val recorderTitle: String = "Lecture Recorder",
    val recorderStart: String = "Start Recording",
    val recorderStop: String = "Stop & Transcribe",
    val recorderRecording: String = "Recording lecture audio...",
    val recorderTranscribing: String = "Transcribing audio with Gemini...",
    val recorderMicDenied: String = "Microphone permission is required to record lectures.",
    val statsTitle: String = "Study Stats & Streak",
    val statsStreakDays: (Int) -> String = { n -> "$n day streak" },
    val statsSummariesLabel: String = "Summaries",
    val statsWordsLabel: String = "Words",
    val statsQuizAvgLabel: String = "Quiz Avg",
    val statsReviewedLabel: String = "Reviewed",
    val biometricTitle: String = "Biometric App Lock",
    val biometricDesc: String = "Lock your library, notes, and AI chats with fingerprint or device PIN",
    val biometricUnavailable: String = "No biometric or screen lock configured on this device",
    val lockScreenTitle: String = "Library Locked",
    val lockScreenSubtitle: String = "Authenticate to unlock your saved summaries and chats",
    val unlockButton: String = "Unlock",
    val ankiExportOk: String = "Anki CSV exported successfully",
    val expansionTargetIncompleteTitle: String = "Target length not fully reached",
    val expansionTargetStatus: (Int, Int) -> String = { actual, target -> "Actual: $actual words • Target: $target words" },
    val expansionRetryBtn: String = "Retry Expansion",
    val expansionRetryingLabel: String = "Expanding draft...",
    val expansionRetryOk: String = "Expansion completed",
    // Full-text transcript (النص الكامل)
    val transcriptTitle: String = "Full Text (Transcript)",
    val transcriptOpenBtn: String = "Full Text",
    val transcriptCreateFromHome: String = "Extract the full text of the book",
    val transcriptCreateFromHomeDesc: String = "Get the complete original text — copy it, export it as a file, or send it to AI — no summarization needed.",
    val transcriptPreparing: String = "Preparing full text...",
    val transcriptCopyAll: String = "Copy All",
    val transcriptCopyChunk: String = "Copy this section",
    val transcriptExport: String = "Export File",
    val transcriptShare: String = "Share",
    val transcriptShareText: String = "Share as Text",
    val transcriptShareFile: String = "Share as File",
    val transcriptSendToAiChat: String = "Attach to AI Chat",
    val transcriptSummarizeWithAi: String = "Summarize Full Text with AI",
    val transcriptCopyAiPrompt: String = "Copy AI Prompt",
    val transcriptSearchHint: String = "Search inside the full text...",
    val transcriptWordsLabel: (Int) -> String = { n -> "$n words" },
    val transcriptChunksLabel: (Int) -> String = { n -> "$n sections" },
    val transcriptCharsLabel: (Int) -> String = { n -> "$n characters" },
    val transcriptLegacyNotice: String = "This summary was created before full-text saving existed, so the text below may be limited (truncated reference text). New summaries keep the complete book text.",
    val transcriptEmptyNotice: String = "No saved full text was found for this item. Summarize the book once more (or extract the full text from the Summarize tab) to save its complete text here.",
    val transcriptExportOk: String = "File exported successfully",
    val transcriptExportFailed: String = "Export failed — please try again",
    val transcriptWorking: String = "Working...",
    val transcriptDelete: String = "Delete Saved Full Text",
    val transcriptDeleteConfirm: String = "Delete the saved full text of this book? The summary itself will not be affected.",
    val transcriptSearchResults: (Int) -> String = { n -> "$n matching sections" },
    val transcriptAttachPrompt: String = "Please read the attached full text and help me summarize / analyze it.",
    val transcriptAiPromptIntro: String = "You are an expert study assistant. Read the full book text below carefully and produce a complete, well-structured summary of it (main ideas, chapter-by-chapter breakdown, key terms and conclusions). Here is the full text:\n\n"
)

data class UiStrings(
    val common: CommonStrings,
    val home: HomeStrings,
    val config: ConfigStrings,
    val media: MediaStrings,
    val resultLib: ResultLibStrings,
    val settings: SettingsStrings,
    val reading: ReadingStrings,
    val tts: TtsStrings,
    val research: ResearchStrings,
    val auth: AuthStrings = AuthStrings(),
    val aiChat: AiChatStrings = AiChatStrings(),
    val extra: ExtraFeatureStrings = ExtraFeatureStrings(),
    val providers: Map<AiProviderType, ProviderStrings>,
    val styles: Map<SummaryStyle, StyleStrings>,
    val formatImage: String,
    val formatTextInput: String,
    val formatVideo: String,
    val formatWeb: String
) {
    // Common & Brand
    val appName: String get() = common.appName
    val heroTitle: String get() = common.heroTitle
    val heroSubtitle: String get() = common.heroSubtitle
    val close: String get() = common.close
    val cancel: String get() = common.cancel
    val clear: String get() = common.clear
    val clearAll: String get() = common.clearAll
    val delete: String get() = common.delete
    val copy: String get() = common.copy
    val copiedOk: String get() = common.copiedOk
    val copiedShort: String get() = common.copiedShort
    val copyError: String get() = common.copyError
    val quickLabel: String get() = common.quickLabel
    val selectAll: String get() = common.selectAll
    val apply: String get() = common.apply
    val dismiss: String get() = common.dismiss
    val remove: String get() = common.remove
    val selected: String get() = common.selected
    val select: String get() = common.select
    val openExternal: String get() = common.openExternal
    val openSite: String get() = common.openSite
    val send: String get() = common.send
    val apiSettings: String get() = common.apiSettings
    val versionPrefix: String get() = common.versionPrefix
    val noKeyBadge: String get() = common.noKeyBadge
    val readyBadge: String get() = common.readyBadge
    val addKeyPromptBadge: String get() = common.addKeyPromptBadge
    val tabSummarize: String get() = common.tabSummarize
    val tabVideos: String get() = common.tabVideos
    val tabWeb: String get() = common.tabWeb
    val tabLibrary: String get() = common.tabLibrary
    val tabSettings: String get() = common.tabSettings
    val languageSectionTitle: String get() = common.languageSectionTitle
    val languageHint: String get() = common.languageHint

    // Home / Upload / Books
    val uploadBookTitle: String get() = home.uploadBookTitle
    val uploadAnotherBookTitle: String get() = home.uploadAnotherBookTitle
    val uploadFormatsHint: String get() = home.uploadFormatsHint
    val pickImagesLabel: String get() = home.pickImagesLabel
    val pasteTextLabel: String get() = home.pasteTextLabel
    val trySampleLabel: String get() = home.trySampleLabel
    val sampleAiLabel: String get() = home.sampleAiLabel
    val sampleHabitsLabel: String get() = home.sampleHabitsLabel
    val addedBookTitle: String get() = home.addedBookTitle
    val addedBooksTitle: String get() = home.addedBooksTitle
    val addMoreBooksHint: String get() = home.addMoreBooksHint
    val activeBooksCount: (Int, Int) -> String get() = home.activeBooksCount
    val tocReadyBadge: String get() = home.tocReadyBadge
    val statImages: String get() = home.statImages
    val statPages: String get() = home.statPages
    val statParts: String get() = home.statParts
    val statWords: String get() = home.statWords
    val statTokens: String get() = home.statTokens
    val ocrResultLabel: (Int, Int, Int) -> String get() = home.ocrResultLabel
    val ocrImagesBtn: (Int) -> String get() = home.ocrImagesBtn
    val ocrSingleImageBtn: String get() = home.ocrSingleImageBtn
    val ocrPdfPagesBtn: (Int) -> String get() = home.ocrPdfPagesBtn
    val multiBookModeTitle: (Int) -> String get() = home.multiBookModeTitle
    val multiBookModeDesc: String get() = home.multiBookModeDesc
    val totalSummaryStats: (Int, String, String) -> String get() = home.totalSummaryStats
    val selectedSummaryStats: (Int, String, String) -> String get() = home.selectedSummaryStats
    val directRequestBadge: String get() = home.directRequestBadge
    val scopeSectionTitle: String get() = home.scopeSectionTitle
    val detectChaptersBtn: String get() = home.detectChaptersBtn
    val detectingChaptersBtn: String get() = home.detectingChaptersBtn
    val scopeAll: String get() = home.scopeAll
    val scopeChapters: String get() = home.scopeChapters
    val scopeRange: String get() = home.scopeRange
    val pickChaptersCount: (Int, Int) -> String get() = home.pickChaptersCount
    val quickFirstChapters: String get() = home.quickFirstChapters
    val firstNLabel: (Int) -> String get() = home.firstNLabel
    val firstNPagesLabel: (Int) -> String get() = home.firstNPagesLabel
    val chapterCountFromStart: (Int) -> String get() = home.chapterCountFromStart
    val pageShortPrefix: String get() = home.pageShortPrefix
    val wordsUnitShort: String get() = home.wordsUnitShort
    val tokensUnitShort: String get() = home.tokensUnitShort
    val pageRangeHint: (Int) -> String get() = home.pageRangeHint
    val chunkRangeHint: (Int) -> String get() = home.chunkRangeHint
    val pageSpanBadge: (Int) -> String get() = home.pageSpanBadge
    val chunkSpanBadge: (Int) -> String get() = home.chunkSpanBadge
    val fromPageLabel: String get() = home.fromPageLabel
    val toPageLabel: String get() = home.toPageLabel
    val fromChunkLabel: String get() = home.fromChunkLabel
    val toChunkLabel: String get() = home.toChunkLabel

    // Style / Output Mode / Target Size / CTA / Paste Dialog
    val styleSectionTitle: String get() = config.styleSectionTitle
    val lengthLabel: String get() = config.lengthLabel
    val lengthAutoLabel: String get() = config.lengthAutoLabel
    val lengthShort: String get() = config.lengthShort
    val lengthMedium: String get() = config.lengthMedium
    val lengthDetailed: String get() = config.lengthDetailed
    val customInstructionsLabel: String get() = config.customInstructionsLabel
    val customInstructionsPlaceholder: String get() = config.customInstructionsPlaceholder
    val outputModeTitle: String get() = config.outputModeTitle
    val modeSummarize: String get() = config.modeSummarize
    val modeBalanced: String get() = config.modeBalanced
    val modeExpand: String get() = config.modeExpand
    val modeSummarizeDesc: String get() = config.modeSummarizeDesc
    val modeBalancedDesc: String get() = config.modeBalancedDesc
    val modeExpandDesc: String get() = config.modeExpandDesc
    val targetSizeTitle: String get() = config.targetSizeTitle
    val targetAuto: String get() = config.targetAuto
    val targetWords: String get() = config.targetWords
    val targetChars: String get() = config.targetChars
    val targetPages: String get() = config.targetPages
    val targetBullets: String get() = config.targetBullets
    val targetWordsHint: String get() = config.targetWordsHint
    val targetCharsHint: String get() = config.targetCharsHint
    val targetPagesHint: String get() = config.targetPagesHint
    val targetBulletsHint: String get() = config.targetBulletsHint
    val targetWordsInput: String get() = config.targetWordsInput
    val targetCharsInput: String get() = config.targetCharsInput
    val targetPagesInput: String get() = config.targetPagesInput
    val targetBulletsInput: String get() = config.targetBulletsInput
    val targetPagesNote: String get() = config.targetPagesNote
    val targetBulletsExactNote: String get() = config.targetBulletsExactNote
    val targetBulletsListNote: String get() = config.targetBulletsListNote
    val targetWordsNote: String get() = config.targetWordsNote
    val targetCharsNote: String get() = config.targetCharsNote
    val clearValueDesc: String get() = config.clearValueDesc
    val pagePresetSuffix: String get() = config.pagePresetSuffix
    val bulletPresetSuffix: String get() = config.bulletPresetSuffix
    val targetBadgeWords: (Int) -> String get() = config.targetBadgeWords
    val targetBadgeChars: (Int) -> String get() = config.targetBadgeChars
    val targetBadgePages: (Int) -> String get() = config.targetBadgePages
    val targetBadgeBullets: (Int) -> String get() = config.targetBadgeBullets
    val ctaUploadFirst: String get() = config.ctaUploadFirst
    val ctaSelectBook: String get() = config.ctaSelectBook
    val ctaSetApiKey: String get() = config.ctaSetApiKey
    val ctaSelectChapterOrOcr: String get() = config.ctaSelectChapterOrOcr
    val ctaExpandMultiBooks: (Int, Int) -> String get() = config.ctaExpandMultiBooks
    val ctaSummarizeMultiBooks: (Int, Int) -> String get() = config.ctaSummarizeMultiBooks
    val ctaExpandParts: (Int) -> String get() = config.ctaExpandParts
    val ctaSummarizeParts: (Int) -> String get() = config.ctaSummarizeParts
    val ctaExpandNow: String get() = config.ctaExpandNow
    val startSummarizeLabel: String get() = config.startSummarizeLabel
    val pasteDialogTitle: String get() = config.pasteDialogTitle
    val pasteDialogTitleField: String get() = config.pasteDialogTitleField
    val pasteDialogBodyField: String get() = config.pasteDialogBodyField
    val pasteDialogBodyPlaceholder: String get() = config.pasteDialogBodyPlaceholder
    val pasteDialogConfirm: String get() = config.pasteDialogConfirm

    // Videos & Web Screens + Search Pagination
    val videosHeader: String get() = media.videosHeader
    val videosSubtitle: String get() = media.videosSubtitle
    val modeSearch: String get() = media.modeSearch
    val modeLinks: String get() = media.modeLinks
    val searchPlaceholder: String get() = media.searchPlaceholder
    val searchButton: String get() = media.searchButton
    val searchingLabel: String get() = media.searchingLabel
    val linksPlaceholder: String get() = media.linksPlaceholder
    val addLinksButton: String get() = media.addLinksButton
    val selectedQueueTitle: String get() = media.selectedQueueTitle
    val summarizeVideosCta: (Int) -> String get() = media.summarizeVideosCta
    val noResultsYet: String get() = media.noResultsYet
    val noResultsFound: String get() = media.noResultsFound
    val addVideoPrompt: String get() = media.addVideoPrompt
    val videoTimeRangeTitle: String get() = media.videoTimeRangeTitle
    val videoFull: String get() = media.videoFull
    val videoCustomMin: String get() = media.videoCustomMin
    val fromMin: String get() = media.fromMin
    val toMin: String get() = media.toMin
    val minUnitShort: String get() = media.minUnitShort
    val webHeader: String get() = media.webHeader
    val webSubtitle: String get() = media.webSubtitle
    val webSearchPlaceholder: String get() = media.webSearchPlaceholder
    val webLinksPlaceholder: String get() = media.webLinksPlaceholder
    val selectedWebTitle: String get() = media.selectedWebTitle
    val summarizeWebCta: (Int) -> String get() = media.summarizeWebCta
    val noWebResultsYet: String get() = media.noWebResultsYet
    val checkWordCounts: String get() = media.checkWordCounts
    val checkingWordCounts: String get() = media.checkingWordCounts
    val extractedWordsLabel: (Int) -> String get() = media.extractedWordsLabel
    val totalExtractedWordsLabel: (Int) -> String get() = media.totalExtractedWordsLabel
    val queueWordSuffix: (Int) -> String get() = media.queueWordSuffix
    val pageIndicator: (Int) -> String get() = media.pageIndicator
    val resultsRangeLabel: (Int, Int, Int) -> String get() = media.resultsRangeLabel
    val prevPage: String get() = media.prevPage
    val nextPage: String get() = media.nextPage
    val loadMoreResults: String get() = media.loadMoreResults
    val directLinkDetected: String get() = media.directLinkDetected

    // Result Screen & Library
    val exportMd: String get() = resultLib.exportMd
    val exportTxt: String get() = resultLib.exportTxt
    val exportPdf: String get() = resultLib.exportPdf
    val exportImage: String get() = resultLib.exportImage
    val resummarize: String get() = resultLib.resummarize
    val exportedPdfOk: String get() = resultLib.exportedPdfOk
    val exportedPngOk: String get() = resultLib.exportedPngOk
    val exportedMdOk: String get() = resultLib.exportedMdOk
    val exportedTxtOk: String get() = resultLib.exportedTxtOk
    val exportFailed: String get() = resultLib.exportFailed
    val outputMetaBadge: (Int, String) -> String get() = resultLib.outputMetaBadge
    val lessThanOnePage: String get() = resultLib.lessThanOnePage
    val approxPagesShort: (String) -> String get() = resultLib.approxPagesShort
    val targetMetaBadge: (String) -> String get() = resultLib.targetMetaBadge
    val sourceMetaBadge: (Int) -> String get() = resultLib.sourceMetaBadge
    val chunksMetaBadge: (Int) -> String get() = resultLib.chunksMetaBadge
    val decreaseFontDesc: String get() = resultLib.decreaseFontDesc
    val increaseFontDesc: String get() = resultLib.increaseFontDesc
    val resummarizeSheetTitle: String get() = resultLib.resummarizeSheetTitle
    val resummarizeSheetSubtitle: (String) -> String get() = resultLib.resummarizeSheetSubtitle
    val extraInstructionsShort: String get() = resultLib.extraInstructionsShort
    val resummarizeNowBtn: String get() = resultLib.resummarizeNowBtn
    val libraryTitle: String get() = resultLib.libraryTitle
    val libraryEmpty: String get() = resultLib.libraryEmpty
    val librarySearchPlaceholder: String get() = resultLib.librarySearchPlaceholder
    val libraryEmptyDesc: String get() = resultLib.libraryEmptyDesc
    val libraryNoMatchHint: String get() = resultLib.libraryNoMatchHint
    val libraryEmptyCta: String get() = resultLib.libraryEmptyCta
    val libraryItemStats: (Int, Int) -> String get() = resultLib.libraryItemStats
    val deleteSummaryTitle: String get() = resultLib.deleteSummaryTitle
    val deleteSummaryBody: (String) -> String get() = resultLib.deleteSummaryBody

    // Settings, Diagnostics, Pipeline, Chat
    val settingsTitle: String get() = settings.settingsTitle
    val settingsSubtitle: String get() = settings.settingsSubtitle
    val selectProviderTitle: String get() = settings.selectProviderTitle
    val visionBadge: String get() = settings.visionBadge
    val firebaseNotReadyCd: String get() = settings.firebaseNotReadyCd
    val readyNoKeyCd: String get() = settings.readyNoKeyCd
    val keySavedCd: String get() = settings.keySavedCd
    val missingFirebaseBanner: String get() = settings.missingFirebaseBanner
    val switchToGeminiApiBtn: String get() = settings.switchToGeminiApiBtn
    val apiKeyLabel: (String) -> String get() = settings.apiKeyLabel
    val customKeyPlaceholder: String get() = settings.customKeyPlaceholder
    val toggleKeyVisibilityCd: String get() = settings.toggleKeyVisibilityCd
    val presetModelsTitle: String get() = settings.presetModelsTitle
    val modelNameLabel: String get() = settings.modelNameLabel
    val testConnectionBtn: String get() = settings.testConnectionBtn
    val testingConnectionBtn: String get() = settings.testingConnectionBtn
    val responseLatency: (Long) -> String get() = settings.responseLatency
    val appCheckDiagTitle: String get() = settings.appCheckDiagTitle
    val appCheckProjectLine: (String, String) -> String get() = settings.appCheckProjectLine
    val appCheckRecaptchaLine: (Boolean, String) -> String get() = settings.appCheckRecaptchaLine
    val appCheckProbeBtn: String get() = settings.appCheckProbeBtn
    val appCheckProbingBtn: String get() = settings.appCheckProbingBtn
    val appCheckProbeOk: String get() = settings.appCheckProbeOk
    val appCheckProbeFail: (String) -> String get() = settings.appCheckProbeFail
    val perfSectionTitle: String get() = settings.perfSectionTitle
    val maxChunkLabel: String get() = settings.maxChunkLabel
    val maxChunkDesc: String get() = settings.maxChunkDesc
    val delayLabel: String get() = settings.delayLabel
    val delayNone: String get() = settings.delayNone
    val delaySeconds: (Int) -> String get() = settings.delaySeconds
    val delayDesc: String get() = settings.delayDesc
    val readingFontSizeLabel: String get() = settings.readingFontSizeLabel
    val clearKeysBtn: String get() = settings.clearKeysBtn
    val confirmClearKeysTitle: String get() = settings.confirmClearKeysTitle
    val confirmClearKeysYes: String get() = settings.confirmClearKeysYes
    val keysClearedSnack: String get() = settings.keysClearedSnack
    val connMissingKeyError: String get() = settings.connMissingKeyError
    val connNoInternetError: String get() = settings.connNoInternetError
    val connSuccessMsg: (String, String) -> String get() = settings.connSuccessMsg
    val connReplyFallback: String get() = settings.connReplyFallback
    val connFailPrefix: (String) -> String get() = settings.connFailPrefix
    val pipelineExtractStep: String get() = settings.pipelineExtractStep
    val pipelineChunkStep: String get() = settings.pipelineChunkStep
    val pipelineOcrStep: String get() = settings.pipelineOcrStep
    val pipelineSummarizeStep: String get() = settings.pipelineSummarizeStep
    val pipelineMergeStep: String get() = settings.pipelineMergeStep
    val pipelineDoneStep: String get() = settings.pipelineDoneStep
    val pipelineErrorStep: String get() = settings.pipelineErrorStep
    val pipelineCancelCd: String get() = settings.pipelineCancelCd
    val pipelineLivePreview: String get() = settings.pipelineLivePreview
    val chatButton: String get() = settings.chatButton
    val chatTitle: String get() = settings.chatTitle
    val chatPlaceholder: String get() = settings.chatPlaceholder
    val chatEmptyHint: String get() = settings.chatEmptyHint
    val chatGroundedFull: String get() = settings.chatGroundedFull
    val chatGroundedSummaryOnly: String get() = settings.chatGroundedSummaryOnly
    val chatThinking: String get() = settings.chatThinking
    val chatClear: String get() = settings.chatClear
    val chatSuggestion1: String get() = settings.chatSuggestion1
    val chatSuggestion2: String get() = settings.chatSuggestion2
    val chatSuggestion3: String get() = settings.chatSuggestion3

    // Share, Favorites, Reading Mode & Formatting
    val share: String get() = reading.share
    val shareSummaryTitle: String get() = reading.shareSummaryTitle
    val shareAsText: String get() = reading.shareAsText
    val shareAsTextDesc: String get() = reading.shareAsTextDesc
    val shareAsMarkdown: String get() = reading.shareAsMarkdown
    val shareAsMarkdownDesc: String get() = reading.shareAsMarkdownDesc
    val shareAsPdf: String get() = reading.shareAsPdf
    val shareAsPdfDesc: String get() = reading.shareAsPdfDesc
    val shareAsImage: String get() = reading.shareAsImage
    val shareAsImageDesc: String get() = reading.shareAsImageDesc
    val shareFailed: String get() = reading.shareFailed
    val shareChooserTitle: String get() = reading.shareChooserTitle
    val addToFavorites: String get() = reading.addToFavorites
    val removeFromFavorites: String get() = reading.removeFromFavorites
    val addedToFavoritesSnack: String get() = reading.addedToFavoritesSnack
    val removedFromFavoritesSnack: String get() = reading.removedFromFavoritesSnack
    val libraryFilterAll: (Int) -> String get() = reading.libraryFilterAll
    val libraryFilterFavorites: (Int) -> String get() = reading.libraryFilterFavorites
    val libraryFavoritesEmpty: String get() = reading.libraryFavoritesEmpty
    val libraryFavoritesEmptyDesc: String get() = reading.libraryFavoritesEmptyDesc
    val appearanceSectionTitle: String get() = reading.appearanceSectionTitle
    val readingThemeTitle: String get() = reading.readingThemeTitle
    val themeDark: String get() = reading.themeDark
    val themeAmoled: String get() = reading.themeAmoled
    val themeSepia: String get() = reading.themeSepia
    val themeLight: String get() = reading.themeLight
    val nightDimLabel: String get() = reading.nightDimLabel
    val nightDimOff: String get() = reading.nightDimOff
    val formatSheetTitle: String get() = reading.formatSheetTitle
    val formatSheetSubtitle: String get() = reading.formatSheetSubtitle
    val formatPreviewLabel: String get() = reading.formatPreviewLabel
    val formatPreviewSample: String get() = reading.formatPreviewSample
    val fontFamilyTitle: String get() = reading.fontFamilyTitle
    val fontSans: String get() = reading.fontSans
    val fontSerif: String get() = reading.fontSerif
    val fontMono: String get() = reading.fontMono
    val lineSpacingTitle: String get() = reading.lineSpacingTitle
    val spacingCompact: String get() = reading.spacingCompact
    val spacingBalanced: String get() = reading.spacingBalanced
    val spacingAiry: String get() = reading.spacingAiry
    val paragraphSpacingTitle: String get() = reading.paragraphSpacingTitle
    val textAlignTitle: String get() = reading.textAlignTitle
    val alignStart: String get() = reading.alignStart
    val alignJustify: String get() = reading.alignJustify
    val alignCenter: String get() = reading.alignCenter
    val readingMarginsTitle: String get() = reading.readingMarginsTitle
    val marginNarrow: String get() = reading.marginNarrow
    val marginNormal: String get() = reading.marginNormal
    val marginWide: String get() = reading.marginWide
    val sectionDividersLabel: String get() = reading.sectionDividersLabel
    val resetFormatBtn: String get() = reading.resetFormatBtn
    val formatResetSnack: String get() = reading.formatResetSnack
    val summarySavedSnack: String get() = reading.summarySavedSnack
    val summaryDeletedSnack: String get() = reading.summaryDeletedSnack
    val nightReadingToggleCd: String get() = reading.nightReadingToggleCd
    val appTextScaleLabel: String get() = reading.appTextScaleLabel
    val fontGroupAll: String get() = reading.fontGroupAll
    val fontGroupArabic: String get() = reading.fontGroupArabic
    val fontGroupLatin: String get() = reading.fontGroupLatin
    val fontGroupCoptic: String get() = reading.fontGroupCoptic
    val copticFontNote: String get() = reading.copticFontNote
    val sizeSmall: String get() = reading.sizeSmall
    val sizeDefault: String get() = reading.sizeDefault
    val sizeLarge: String get() = reading.sizeLarge
    val sizeExtraLarge: String get() = reading.sizeExtraLarge
    val fontCountBadge: (Int) -> String get() = reading.fontCountBadge

    // Gemini AI Read Aloud (TTS)
    val readAloud: String get() = tts.readAloud
    val listeningNow: String get() = tts.listeningNow
    val generatingAudio: String get() = tts.generatingAudio
    val paused: String get() = tts.paused
    val play: String get() = tts.play
    val pause: String get() = tts.pause
    val stop: String get() = tts.stop
    val previousPart: String get() = tts.previousPart
    val nextPart: String get() = tts.nextPart
    val speedLabel: String get() = tts.speedLabel
    val engineTitle: String get() = tts.engineTitle
    val engineGeminiAi: String get() = tts.engineGeminiAi
    val engineDeviceTts: String get() = tts.engineDeviceTts
    val voiceTitle: String get() = tts.voiceTitle
    val voiceDescKore: String get() = tts.voiceDescKore
    val voiceDescCharon: String get() = tts.voiceDescCharon
    val voiceDescZephyr: String get() = tts.voiceDescZephyr
    val voiceDescPuck: String get() = tts.voiceDescPuck
    val voiceDescAoede: String get() = tts.voiceDescAoede
    val voiceDescOrus: String get() = tts.voiceDescOrus
    val partProgress: (Int, Int) -> String get() = tts.partProgress
    val retryAudio: String get() = tts.retryAudio
    val switchToDeviceVoice: String get() = tts.switchToDeviceVoice
    val audioPlayerTitle: String get() = tts.audioPlayerTitle
    val audioPlayerSubtitle: String get() = tts.audioPlayerSubtitle
    val noAudioError: String get() = tts.noAudioError
    val voiceFemale: String get() = tts.voiceFemale
    val voiceMale: String get() = tts.voiceMale

    fun voicePersonaDesc(voice: GeminiVoice): String = when (voice) {
        GeminiVoice.KORE -> voiceDescKore
        GeminiVoice.CHARON -> voiceDescCharon
        GeminiVoice.ZEPHYR -> voiceDescZephyr
        GeminiVoice.PUCK -> voiceDescPuck
        GeminiVoice.AOEDE -> voiceDescAoede
        GeminiVoice.ORUS -> voiceDescOrus
    }

    fun readingThemeLabel(theme: ReadingTheme): String = when (theme) {
        ReadingTheme.DARK -> themeDark
        ReadingTheme.AMOLED -> themeAmoled
        ReadingTheme.SEPIA -> themeSepia
        ReadingTheme.LIGHT -> themeLight
    }

    fun fontFamilyLabel(family: SummaryFontFamily): String = when (family) {
        SummaryFontFamily.SANS -> fontSans
        SummaryFontFamily.SERIF -> fontSerif
        SummaryFontFamily.MONO -> fontMono
    }

    fun textAlignLabel(align: SummaryTextAlign): String = when (align) {
        SummaryTextAlign.START -> alignStart
        SummaryTextAlign.JUSTIFY -> alignJustify
        SummaryTextAlign.CENTER -> alignCenter
    }

    fun tabLabel(tab: AppTab): String = when (tab) {
        AppTab.SUMMARIZE -> tabSummarize
        AppTab.VIDEOS -> tabVideos
        AppTab.WEB -> tabWeb
        AppTab.LIBRARY -> tabLibrary
        AppTab.SETTINGS -> tabSettings
    }

    fun providerName(type: AiProviderType): String = providers[type]?.name ?: type.displayNameAr
    fun providerSubtitle(type: AiProviderType): String = providers[type]?.subtitle ?: type.subtitleAr
    fun providerFreeHint(type: AiProviderType): String = providers[type]?.freeHint ?: type.freeHintAr

    fun styleTitle(style: SummaryStyle): String = styles[style]?.title ?: style.titleAr
    fun styleShortTitle(style: SummaryStyle): String = styles[style]?.shortTitle ?: style.shortTitleAr
    fun styleDesc(style: SummaryStyle): String = styles[style]?.description ?: style.descriptionAr

    fun lengthTitle(length: SummaryLength): String = when (length) {
        SummaryLength.SHORT -> lengthShort
        SummaryLength.MEDIUM -> lengthMedium
        SummaryLength.DETAILED -> lengthDetailed
    }

    fun outputModeLabel(mode: OutputMode): String = when (mode) {
        OutputMode.SUMMARIZE -> modeSummarize
        OutputMode.BALANCED -> modeBalanced
        OutputMode.EXPAND -> modeExpand
    }

    fun outputModeDesc(mode: OutputMode): String = when (mode) {
        OutputMode.SUMMARIZE -> modeSummarizeDesc
        OutputMode.BALANCED -> modeBalancedDesc
        OutputMode.EXPAND -> modeExpandDesc
    }

    fun scopeModeTitle(mode: ScopeMode): String = when (mode) {
        ScopeMode.FULL -> scopeAll
        ScopeMode.CHAPTERS -> scopeChapters
        ScopeMode.RANGE -> scopeRange
    }

    fun formatLabel(format: DocumentFormat): String = when (format) {
        DocumentFormat.PDF -> "PDF"
        DocumentFormat.EPUB -> "EPUB"
        DocumentFormat.DOCX -> "DOCX"
        DocumentFormat.TXT -> "TXT"
        DocumentFormat.MD -> "Markdown"
        DocumentFormat.IMAGE -> formatImage
        DocumentFormat.TEXT_INPUT -> formatTextInput
        DocumentFormat.VIDEO -> formatVideo
        DocumentFormat.WEB -> formatWeb
    }

    fun pipelineStageLabel(stage: PipelineStage): String = when (stage) {
        PipelineStage.IDLE -> ""
        PipelineStage.EXTRACTING -> pipelineExtractStep
        PipelineStage.CHUNKING -> pipelineChunkStep
        PipelineStage.OCR_PROCESSING -> pipelineOcrStep
        PipelineStage.SUMMARIZING_CHUNKS -> pipelineSummarizeStep
        PipelineStage.MERGING -> pipelineMergeStep
        PipelineStage.COMPLETED -> pipelineDoneStep
        PipelineStage.ERROR -> pipelineErrorStep
    }

    fun targetUnitLabel(unit: TargetSizeUnit): String = when (unit) {
        TargetSizeUnit.AUTO -> targetAuto
        TargetSizeUnit.WORDS -> targetWords
        TargetSizeUnit.CHARACTERS -> targetChars
        TargetSizeUnit.PAGES -> targetPages
        TargetSizeUnit.BULLET_COUNT -> targetBullets
    }

    fun targetUnitHint(unit: TargetSizeUnit): String = when (unit) {
        TargetSizeUnit.AUTO -> ""
        TargetSizeUnit.WORDS -> targetWordsHint
        TargetSizeUnit.CHARACTERS -> targetCharsHint
        TargetSizeUnit.PAGES -> targetPagesHint
        TargetSizeUnit.BULLET_COUNT -> targetBulletsHint
    }

    fun targetUnitInputLabel(unit: TargetSizeUnit): String = when (unit) {
        TargetSizeUnit.AUTO -> ""
        TargetSizeUnit.WORDS -> targetWordsInput
        TargetSizeUnit.CHARACTERS -> targetCharsInput
        TargetSizeUnit.PAGES -> targetPagesInput
        TargetSizeUnit.BULLET_COUNT -> targetBulletsInput
    }

    fun targetUnitNote(unit: TargetSizeUnit, style: SummaryStyle): String = when (unit) {
        TargetSizeUnit.AUTO -> ""
        TargetSizeUnit.PAGES -> targetPagesNote
        TargetSizeUnit.BULLET_COUNT -> if (style == SummaryStyle.BULLET_POINTS) targetBulletsExactNote else targetBulletsListNote
        TargetSizeUnit.WORDS -> targetWordsNote
        TargetSizeUnit.CHARACTERS -> targetCharsNote
    }

    fun formatTargetBadge(unit: TargetSizeUnit, rawValue: String): String {
        val n = rawValue.trim().toIntOrNull() ?: return ""
        if (unit == TargetSizeUnit.AUTO || n <= 0) return ""
        return when (unit) {
            TargetSizeUnit.AUTO -> ""
            TargetSizeUnit.WORDS -> targetBadgeWords(n)
            TargetSizeUnit.CHARACTERS -> targetBadgeChars(n)
            TargetSizeUnit.PAGES -> targetBadgePages(n)
            TargetSizeUnit.BULLET_COUNT -> targetBadgeBullets(n)
        }
    }

    fun sampleBookLabel(sampleId: String, fallback: String): String = when (sampleId) {
        "sample_ai" -> sampleAiLabel
        "sample_habits" -> sampleHabitsLabel
        else -> fallback
    }

    val studyToolsTitle: String get() = extra.studyToolsTitle
    val studyFlashcardsTab: String get() = extra.studyFlashcardsTab
    val studyQuizTab: String get() = extra.studyQuizTab
    val studyMindMapTab: String get() = extra.studyMindMapTab
    val studyCompareTab: String get() = extra.studyCompareTab
    val studyGeneratingLabel: String get() = extra.studyGeneratingLabel
    val studyRetryLabel: String get() = extra.studyRetryLabel
    val studyGenerateBtn: String get() = extra.studyGenerateBtn
    val studyRegenerateBtn: String get() = extra.studyRegenerateBtn
    val studyFlashcardsHint: String get() = extra.studyFlashcardsHint
    val studyQuizHint: String get() = extra.studyQuizHint
    val studyMindMapHint: String get() = extra.studyMindMapHint
    val studyComparePickHint: String get() = extra.studyComparePickHint
    val studyCompareNeedMore: String get() = extra.studyCompareNeedMore
    val studyQuestionLabel: String get() = extra.studyQuestionLabel
    val studyAnswerLabel: String get() = extra.studyAnswerLabel
    val studyTapToFlipHint: String get() = extra.studyTapToFlipHint
    val studyPrevLabel: String get() = extra.studyPrevLabel
    val studyNextLabel: String get() = extra.studyNextLabel
    val studyQuizScoreLabel: (Int, Int) -> String get() = extra.studyQuizScoreLabel
    val studyMindMapVisual: String get() = extra.studyMindMapVisual
    val studyMindMapOutline: String get() = extra.studyMindMapOutline
    val notesSheetTitle: String get() = extra.notesSheetTitle
    val notesExcerptLabel: String get() = extra.notesExcerptLabel
    val notesBodyLabel: String get() = extra.notesBodyLabel
    val notesSaveButton: String get() = extra.notesSaveButton
    val notesEmptyHint: String get() = extra.notesEmptyHint
    val folderAllLabel: String get() = extra.folderAllLabel
    val folderEditTitle: String get() = extra.folderEditTitle
    val folderInputLabel: String get() = extra.folderInputLabel
    val tagsInputLabel: String get() = extra.tagsInputLabel
    val backupSectionTitle: String get() = extra.backupSectionTitle
    val backupSectionDesc: String get() = extra.backupSectionDesc
    val backupExportBtn: String get() = extra.backupExportBtn
    val backupImportBtn: String get() = extra.backupImportBtn
    val backupExportOk: String get() = extra.backupExportOk
    val backupImportOk: (Int, Int, Int) -> String get() = extra.backupImportOk
    val backupFailed: String get() = extra.backupFailed
    val speedModeTitle: String get() = extra.speedModeTitle
    val speedModeFast: String get() = extra.speedModeFast
    val speedModeFastDesc: String get() = extra.speedModeFastDesc
    val speedModeThorough: String get() = extra.speedModeThorough
    val speedModeThoroughDesc: String get() = extra.speedModeThoroughDesc
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.AR }
val LocalAppStrings = staticCompositionLocalOf { stringsFor(AppLanguage.AR) }

fun stringsFor(language: AppLanguage): UiStrings = when (language) {
    AppLanguage.AR -> stringsAr
    AppLanguage.EN -> stringsEn
    AppLanguage.FR -> stringsFr
    AppLanguage.DE -> stringsDe
    AppLanguage.IT -> stringsIt
    AppLanguage.ES -> stringsEs
    AppLanguage.NL -> stringsNl
    AppLanguage.COP -> stringsCop
    AppLanguage.TR -> stringsTr
    AppLanguage.PT -> stringsPt
    AppLanguage.RU -> stringsRu
    AppLanguage.ID -> stringsId
    AppLanguage.ZH -> stringsZh
    AppLanguage.JA -> stringsJa
    AppLanguage.HI -> stringsHi
    AppLanguage.UR -> stringsUr
    AppLanguage.FA -> stringsFa
    AppLanguage.HE -> stringsHe
    AppLanguage.KO -> stringsKo
    AppLanguage.VI -> stringsVi
    AppLanguage.TH -> stringsTh
    AppLanguage.PL -> stringsPl
    AppLanguage.UK -> stringsUk
    AppLanguage.EL -> stringsEl
    AppLanguage.SV -> stringsSv
    AppLanguage.DA -> stringsDa
    AppLanguage.NO -> stringsNo
    AppLanguage.FI -> stringsFi
    AppLanguage.CS -> stringsCs
    AppLanguage.RO -> stringsRo
    AppLanguage.HU -> stringsHu
    AppLanguage.BG -> stringsBg
    AppLanguage.SR -> stringsSr
    AppLanguage.HR -> stringsHr
    AppLanguage.MS -> stringsMs
    AppLanguage.TL -> stringsTl
    AppLanguage.BN -> stringsBn
    AppLanguage.SW -> stringsSw
    AppLanguage.AZ -> stringsAz
    AppLanguage.KK -> stringsKk
    AppLanguage.UZ -> stringsUz
    AppLanguage.KA -> stringsKa
    AppLanguage.HY -> stringsHy
    AppLanguage.SQ -> stringsSq
    AppLanguage.MK -> stringsMk
    AppLanguage.SL -> stringsSl
    AppLanguage.SK -> stringsSk
    AppLanguage.ET -> stringsEt
    AppLanguage.LV -> stringsLv
    AppLanguage.LT -> stringsLt
    AppLanguage.IS -> stringsIs
    AppLanguage.CA -> stringsCa
    AppLanguage.GL -> stringsGl
    AppLanguage.EU -> stringsEu
    AppLanguage.TA -> stringsTa
    AppLanguage.TE -> stringsTe
    AppLanguage.ML -> stringsMl
    AppLanguage.AM -> stringsAm
    AppLanguage.AR_EGY,
    AppLanguage.AR_MAG,
    AppLanguage.AR_LEV,
    AppLanguage.AR_GULF,
    AppLanguage.AR_CLA -> stringsAr
    AppLanguage.HBO -> stringsHe
    AppLanguage.OTA -> stringsTr
    AppLanguage.ZH_HANT,
    AppLanguage.YUE,
    AppLanguage.LZH -> stringsZh
    else -> stringsEn
}
