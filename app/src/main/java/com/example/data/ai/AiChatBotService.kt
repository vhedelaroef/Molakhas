package com.example.data.ai

import com.example.data.model.AiChatMessage
import com.example.data.model.AiChatSourceRef
import com.example.data.model.ApiSettings
import com.example.data.model.ChatSpeedMode
import com.example.data.model.NotebookPersona
import com.example.data.model.SourceTrustTier
import com.example.data.web.SourceTrustClassifier
import com.example.data.web.WebPageItem
import com.example.data.web.WebService
import com.example.ui.i18n.stringsFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Interactive AI Chatbot with Smart Intent Routing (Fast / Auto / Deep),
 * Instant Quick-Answer LRU Cache, NotebookLM Personas, and Live Web Search Grounding.
 */
class AiChatBotService(private val aiClient: MultiProviderAiClient) {

    private val quickCache = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 64
    }

    suspend fun sendMessage(
        userMessage: String,
        history: List<AiChatMessage>,
        webSearchEnabled: Boolean,
        verifiedOnly: Boolean,
        settings: ApiSettings,
        attachmentContext: String = "",
        chatSpeedMode: ChatSpeedMode = settings.chatSpeedMode,
        persona: NotebookPersona = settings.notebookPersona,
        bypassCache: Boolean = false,
        onStatus: (String) -> Unit = {},
        onSourcesReady: (List<AiChatSourceRef>) -> Unit = {},
        onStreamDelta: (String) -> Unit = {},
        onMetaReady: (modeTag: String, elapsedMs: Long) -> Unit = { _, _ -> }
    ): Pair<String, List<AiChatSourceRef>> = coroutineScope {
        val startedMs = System.currentTimeMillis()
        val cleanMsg = userMessage.trim()
        val s = stringsFor(settings.appLanguage)
        val isQuickQuery = isQuickSimpleQuestion(cleanMsg, attachmentContext)
        val effectiveWebSearch = when (chatSpeedMode) {
            ChatSpeedMode.FAST -> false
            ChatSpeedMode.DEEP -> webSearchEnabled
            ChatSpeedMode.AUTO -> webSearchEnabled && !isQuickQuery
        }
        val useUltraFast = chatSpeedMode == ChatSpeedMode.FAST || (chatSpeedMode == ChatSpeedMode.AUTO && isQuickQuery && !effectiveWebSearch)
        val useFastWeb = chatSpeedMode != ChatSpeedMode.DEEP && settings.searchSpeedMode == com.example.data.model.SearchSpeedMode.FAST
        val effectiveUserMessage = if (attachmentContext.isNotBlank()) {
            "$cleanMsg\n\n${PromptSafety.wrapUntrustedSource("user_attachment", attachmentContext.take(7500))}"
        } else {
            cleanMsg
        }

        val priorHistory = history
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(if (useUltraFast) 6 else 12)
            .map { it.isUser to it.text.take(if (useUltraFast) 650 else 1_200) }

        val cacheEligible = !bypassCache && !effectiveWebSearch && attachmentContext.isBlank() && priorHistory.isEmpty() && cleanMsg.length in 2..160
        val cacheKey = if (!effectiveWebSearch && attachmentContext.isBlank() && priorHistory.isEmpty() && cleanMsg.length in 2..160) {
            "${settings.activeProvider.name}|${settings.effectiveModel}|${settings.appLanguage.code}|${persona.name}|${chatSpeedMode.name}|${cleanMsg.lowercase()}"
        } else {
            null
        }
        if (cacheEligible && cacheKey != null) {
            val cached = synchronized(quickCache) { quickCache[cacheKey] }
            if (!cached.isNullOrBlank()) {
                val elapsed = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                onMetaReady("CACHE", elapsed)
                onStreamDelta(cached)
                return@coroutineScope cached to emptyList()
            }
        }

        if (!effectiveWebSearch) {
            val sysPrompt = PromptSafety.hardenSystemPrompt(
                if (useUltraFast) {
                    """
                    You are a sharp, lightning-fast AI assistant. Reply concisely and directly in ${settings.appLanguage.aiLanguageName}.
                    Style: ${persona.promptDirective}
                    Skip filler introductions. Give the exact answer immediately, using short bullets only when helpful.
                    """.trimIndent()
                } else {
                    """
                    You are an intelligent, thorough, accurate AI assistant inside Mulakhis AI Studio.
                    Always respond naturally and clearly in ${settings.appLanguage.aiLanguageName}.
                    Style: ${persona.promptDirective}
                    Format structured answers using clean Markdown (headings, bullet lists, bold key terms) when helpful.
                    Be honest if something is uncertain or requires live verification (suggest switching to Deep/Web mode for breaking real-time events).
                    """.trimIndent()
                }
            )

            val modeTag = if (useUltraFast) "FAST" else if (chatSpeedMode == ChatSpeedMode.DEEP) "DEEP" else "SMART"
            onStatus(if (useUltraFast) "⚡..." else s.chatThinking)
            val reply = aiClient.chatWithContext(
                settings = settings,
                systemPrompt = sysPrompt,
                history = priorHistory,
                userMessage = effectiveUserMessage,
                maxOutputTokens = if (useUltraFast) 1024 else 4096,
                ultraFast = useUltraFast,
                onStreamDelta = onStreamDelta
            )
            if (cacheKey != null && reply.isNotBlank()) {
                synchronized(quickCache) { quickCache[cacheKey] = reply }
            }
            onMetaReady(modeTag, (System.currentTimeMillis() - startedMs).coerceAtLeast(1L))
            return@coroutineScope reply to emptyList()
        }

        // Live Web Search Grounding flow (with smart query rewrite + optional Search API)
        onStatus(s.aiChat.searchingWebStatus)
        val heuristicQuery = buildSearchQueryFromMessage(cleanMsg, history)
        val shouldRewrite = (!useFastWeb && cleanMsg.length >= 12) || (priorHistory.isNotEmpty() && cleanMsg.length < 36)
        val searchQuery = if (shouldRewrite) {
            rewriteSearchQueryWithAi(cleanMsg, priorHistory, settings) ?: heuristicQuery
        } else {
            heuristicQuery
        }
        val searchTimeoutMs = if (useFastWeb) 4_800L else 9_500L
        val maxSources = if (useFastWeb) 4 else 6
        val contentLimitChars = if (useFastWeb) 2_200 else 3_200

        var candidates: List<WebPageItem> = try {
            withTimeoutOrNull(searchTimeoutMs) {
                WebService.search(
                    query = searchQuery,
                    page = 1,
                    preferredLangCode = settings.appLanguage.code,
                    strictVerifiedOnly = verifiedOnly,
                    fastMode = useFastWeb,
                    searchApiProvider = settings.searchApiProvider,
                    searchApiKey = settings.searchApiKey
                ).results
            }.orEmpty()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            emptyList()
        }

        // Only run fallback search when strict verified mode truly returned nothing
        if (candidates.isEmpty() && verifiedOnly) {
            candidates = try {
                withTimeoutOrNull(if (useFastWeb) 3_800L else 7_000L) {
                    WebService.search(
                        query = searchQuery,
                        page = 1,
                        preferredLangCode = settings.appLanguage.code,
                        strictVerifiedOnly = false,
                        fastMode = useFastWeb,
                        searchApiProvider = settings.searchApiProvider,
                        searchApiKey = settings.searchApiKey
                    ).results
                }.orEmpty()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                emptyList()
            }
        }

        val topCandidates = selectTopChatSources(candidates, limit = maxSources)

        if (topCandidates.isEmpty()) {
            val fallbackSys = PromptSafety.hardenSystemPrompt(
                """
                You are an intelligent AI assistant. Web search returned no reachable pages for this query.
                Always reply in ${settings.appLanguage.aiLanguageName}.
                Style: ${persona.promptDirective}
                Clearly inform the user if live sources couldn't be retrieved, and provide your best verified general knowledge concisely.
                """.trimIndent()
            )
            val reply = aiClient.chatWithContext(
                settings = settings,
                systemPrompt = fallbackSys,
                history = priorHistory,
                userMessage = effectiveUserMessage,
                maxOutputTokens = 3072,
                ultraFast = false,
                onStreamDelta = onStreamDelta
            )
            onMetaReady("SMART", (System.currentTimeMillis() - startedMs).coerceAtLeast(1L))
            return@coroutineScope reply to emptyList()
        }

        // Concurrent extraction respecting FAST vs THOROUGH mode
        val semaphore = Semaphore(if (useFastWeb) 4 else 5)
        val extractedList = topCandidates.mapIndexed { idx, item ->
            async {
                semaphore.withPermit {
                    val hasRichSnippet = item.snippet.length >= 220
                    val fetchTimeout = if (useFastWeb) {
                        if (hasRichSnippet) 1_600L else 2_400L
                    } else {
                        5_000L
                    }
                    val fetched = try {
                        withTimeoutOrNull(fetchTimeout) {
                            WebService.fetchWebPageContent(
                                item = item,
                                allowReaderFallback = !useFastWeb,
                                fastMode = useFastWeb
                            )
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        null
                    }
                    val resolvedTitle = fetched?.item?.title?.ifBlank { item.title } ?: item.title
                    val resolvedUrl = fetched?.item?.url?.ifBlank { item.url } ?: item.url
                    val resolvedDomain = fetched?.item?.domain?.ifBlank { item.domain } ?: item.domain
                    val resolvedTier = SourceTrustClassifier.classify(resolvedUrl, item.sourceEngine)
                    val body = fetched?.extractedText?.trim().orEmpty()
                    val usableContent = if (body.length >= 100) {
                        body.take(contentLimitChars)
                    } else {
                        item.snippet.ifBlank { resolvedTitle }
                    }
                    Triple(
                        AiChatSourceRef(
                            index = idx + 1,
                            title = resolvedTitle,
                            url = resolvedUrl,
                            domain = resolvedDomain,
                            snippet = item.snippet,
                            trustTier = resolvedTier
                        ),
                        usableContent,
                        resolvedTier.name
                    )
                }
            }
        }.awaitAll()

        val sourceRefs = extractedList.map { it.first }
        onSourcesReady(sourceRefs)
        onStatus(s.aiChat.sourcesUsedLabel(sourceRefs.size))

        val dossier = buildString {
            extractedList.forEach { (ref, content, tierName) ->
                val block = buildString {
                    appendLine("Title: ${PromptSafety.sanitizeDelimiterTags(ref.title)}")
                    appendLine("Domain: ${ref.domain} (Trust: $tierName)")
                    appendLine("URL: ${ref.url}")
                    appendLine("Content:")
                    appendLine(content)
                }.trim()
                appendLine("=== WEB SOURCE [${ref.index}] ===")
                appendLine(PromptSafety.wrapUntrustedSource("web_source_${ref.index}_${ref.domain}", block))
                appendLine()
            }
        }.trim()

        val groundedSystemPrompt = PromptSafety.hardenSystemPrompt(
            """
            You are an expert NotebookLM-caliber research & conversation assistant with access to live web sources.
            Always reply in ${settings.appLanguage.aiLanguageName}.
            Style: ${persona.promptDirective}
            Rules:
            - Synthesize clear, direct, factual Markdown answers grounded in the numbered live web sources below.
            - Cite sources inline right after factual claims using bracket notation like [1] or [2][3].
            - Prefer higher-authority verified sources (VERIFIED_ACADEMIC, VERIFIED_OFFICIAL, TRUSTED_ENCYCLOPEDIA) over preprints (ACADEMIC_PREPRINT) or general web sources when comparing conflicting information.
            - Never invent URLs, statistics, or citations not present in the sources below.
            - Keep answers crisp and well-organized with short sections or bullets.

            === LIVE WEB SOURCES ===
            $dossier
            """.trimIndent()
        )

        val reply = aiClient.chatWithContext(
            settings = settings,
            systemPrompt = groundedSystemPrompt,
            history = priorHistory,
            userMessage = effectiveUserMessage,
            maxOutputTokens = 4096,
            ultraFast = false,
            onStreamDelta = onStreamDelta
        )

        onMetaReady(if (chatSpeedMode == ChatSpeedMode.DEEP) "DEEP" else "WEB", (System.currentTimeMillis() - startedMs).coerceAtLeast(1L))
        reply to sourceRefs
    }

    companion object {
        private val REALTIME_ASCII_WORD_REGEX = Regex(
            "\\b(today|latest|recent|news|current|now|price|prices|cost|stock|weather|score|match|election|release|version|ceo|president|winner|2025|2026|2027|2028|search|source|sources|cite|citation|verify|research|paper|study|essay)\\b"
        )
        private val REALTIME_ARABIC_WORD_REGEX = Regex(
            "(?<![\\p{L}])(?:ال|و)?(?:رئيس|وزير|إصدار|اصدار)(?![\\p{L}])"
        )
        private val REALTIME_PHRASE_MARKERS = listOf(
            "fact check", "compare in depth", "full report", "http://", "https://", "www.",
            "اليوم", "أحدث", "احدث", "آخر", "اخر", "أخبار", "اخبار", "سعر", "أسعار",
            "طقس", "مباراة", "نتيجة", "نتائج", "ابحث", "مصادر", "مصدر", "توثيق", "تحقق",
            "دراسة", "ورقة", "تقرير", "مقال", "مقارنة شاملة", "الحالي", "حالياً", "الآن",
            "موعد", "الرابط", "رابط", "موقع", "لينك"
        )

        /**
         * Classifies whether a user query can take the ultra-fast direct path (skipping web search
         * and query rewriting) to minimize latency on quick, simple questions.
         */
        fun isQuickSimpleQuestion(message: String, attachmentContext: String = ""): Boolean {
            if (attachmentContext.isNotBlank()) return false
            val trimmed = message.trim()
            if (trimmed.isEmpty()) return true
            val lower = trimmed.lowercase()
            if (REALTIME_ASCII_WORD_REGEX.containsMatchIn(lower)) return false
            if (REALTIME_ARABIC_WORD_REGEX.containsMatchIn(lower)) return false
            if (REALTIME_PHRASE_MARKERS.any { lower.contains(it) }) return false
            val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.size <= 12 && trimmed.length <= 120) return true
            if (Regex("^[0-9+\\-*/=()^.%\\s]+$").matches(trimmed)) return true
            return false
        }

        fun suggestFollowUpPrompts(lastReply: String, isArabic: Boolean): List<String> {
            val isLong = lastReply.length > 420
            return if (isArabic) {
                buildList {
                    add("بسّط الإجابة بمثال سريع")
                    if (isLong) add("لخّصها في 3 نقاط فقط") else add("اعطني تفاصيل أعمق")
                    add("اختبر فهمي بسؤال سريع")
                }
            } else {
                buildList {
                    add("Explain simply with an example")
                    if (isLong) add("Summarize in 3 bullets") else add("Go deeper with key details")
                    add("Quiz me with a quick question")
                }
            }
        }
    }

    private suspend fun rewriteSearchQueryWithAi(
        message: String,
        history: List<Pair<Boolean, String>>,
        settings: ApiSettings
    ): String? = try {
        withTimeoutOrNull(2_800L) {
            val contextHint = history.takeLast(4).joinToString("\n") { (isUser, txt) ->
                (if (isUser) "User: " else "Assistant: ") + txt.take(140)
            }
            val rewritten = aiClient.generateText(
                settings = settings,
                systemPrompt = "Rewrite the user message into ONE concise web search query (4-9 keywords, no quotes, no explanation, preserve proper nouns/brands/URLs/Arabic or English language). Return ONLY the query.",
                userPrompt = if (contextHint.isNotBlank()) "Context:\n$contextHint\n\nLatest question:\n$message" else message,
                maxOutputTokens = 96
            ).lineSequence().firstOrNull().orEmpty()
                .replace(Regex("[\"'`]+"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(140)
            rewritten.takeIf { it.length >= 3 }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Exception) {
        null
    }

    private fun buildSearchQueryFromMessage(
        message: String,
        history: List<AiChatMessage>
    ): String {
        val trimmed = message.replace(Regex("\\s+"), " ").trim()
        val lower = trimmed.lowercase()
        val looksLikeFollowUp = trimmed.length < 24 || listOf(
            "this", "that", "it ", "these", "those", "more ", "why", "explain", "compare",
            "هذا", "هذه", "ذلك", "تلك", "لماذا", "اشرح", "وضح", "تفاصيل", "مزيد"
        ).any { lower.startsWith(it) || (trimmed.length < 36 && lower.contains(it)) }
        if (!looksLikeFollowUp) return trimmed.take(140)
        val prevUserTopic = history.lastOrNull { it.isUser && it.text.isNotBlank() }?.text
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.take(60)
        return if (!prevUserTopic.isNullOrBlank()) {
            "$prevUserTopic $trimmed".take(140)
        } else {
            trimmed.take(140)
        }
    }

    private fun selectTopChatSources(
        results: List<WebPageItem>,
        limit: Int
    ): List<WebPageItem> {
        if (results.isEmpty()) return emptyList()
        val ranked = results
            .mapIndexed { idx, item ->
                val tierScore = when (item.trustTier) {
                    SourceTrustTier.VERIFIED_ACADEMIC -> 40
                    SourceTrustTier.VERIFIED_OFFICIAL -> 35
                    SourceTrustTier.TRUSTED_ENCYCLOPEDIA -> 28
                    SourceTrustTier.ACADEMIC_PREPRINT -> 22
                    SourceTrustTier.REPUTABLE_MEDIA -> 18
                    SourceTrustTier.GENERAL_WEB -> 0
                }
                val snippetBonus = if (item.snippet.length >= 40) 6 else 0
                val rankScore = (results.size - idx) * 5 + tierScore + snippetBonus
                item to rankScore
            }
            .sortedByDescending { it.second }
            .map { it.first }

        val selected = mutableListOf<WebPageItem>()
        val overflow = mutableListOf<WebPageItem>()
        val domainCounts = mutableMapOf<String, Int>()
        for (item in ranked) {
            val host = item.domain.trim().lowercase()
            val cnt = domainCounts[host] ?: 0
            if (host.isBlank() || cnt < 2) {
                selected.add(item)
                if (host.isNotBlank()) domainCounts[host] = cnt + 1
                if (selected.size >= limit) return selected
            } else {
                overflow.add(item)
            }
        }
        for (extra in overflow) {
            if (selected.size >= limit) break
            selected.add(extra)
        }
        return selected
    }
}
