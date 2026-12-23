package com.example.data.ai

import com.example.data.model.ActiveSummaryResult
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.OutputMode
import com.example.data.model.PipelineProgress
import com.example.data.model.PipelineStage
import com.example.data.model.ResearchDepth
import com.example.data.model.SourceTrustTier
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import com.example.data.model.buildTargetSizeInstruction
import com.example.data.model.formatTargetSizeLabel
import com.example.data.model.resolveTargetMaxOutputTokens
import com.example.data.web.SearchEngineHelper
import com.example.data.web.SourceTrustClassifier
import com.example.data.web.WebPageItem
import com.example.data.web.WebService
import com.example.ui.i18n.ResearchStrings
import com.example.ui.i18n.stringsFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import java.net.URI
import java.util.concurrent.atomic.AtomicInteger

data class ResearchSource(
    val index: Int,
    val title: String,
    val url: String,
    val domain: String,
    val snippet: String,
    val extractedText: String,
    val wordCount: Int,
    val trustTier: SourceTrustTier = SourceTrustTier.GENERAL_WEB,
    val sourceEngine: String = ""
)

/**
 * Multi-stage Deep Research orchestrator:
 * 1) Query decomposition into complementary search angles via AI (+ deterministic fallback)
 * 2) Concurrent multi-engine discovery and domain-diverse source selection
 * 3) Semaphore-bounded parallel full-page extraction (`WebService.fetchWebPageContent`)
 * 4) Cross-source evidence-grounded Markdown synthesis with inline `[1]` citations & clickable References
 */
class DeepResearchEngine(private val aiClient: MultiProviderAiClient) {

    suspend fun conductResearch(
        topic: String,
        depth: ResearchDepth,
        style: SummaryStyle,
        length: SummaryLength,
        customInstructions: String,
        settings: ApiSettings,
        targetSizeUnit: TargetSizeUnit = TargetSizeUnit.AUTO,
        targetSizeValue: String = "",
        outputMode: OutputMode = OutputMode.BALANCED,
        strictVerifiedOnly: Boolean = false,
        onProgress: (PipelineProgress) -> Unit
    ): ActiveSummaryResult = coroutineScope {
        val cleanTopic = topic.trim()
        val s = stringsFor(settings.appLanguage)
        if (cleanTopic.length < 2) {
            throw AiApiException(s.research.emptyTopicError)
        }

        // Phase 1: Plan sub-queries
        onProgress(
            PipelineProgress(
                stage = PipelineStage.EXTRACTING,
                statusText = s.research.phasePlanningTitle,
                detailText = cleanTopic.take(70),
                fraction = 0.08f
            )
        )

        val directSeedUrl = SearchEngineHelper.detectDirectUrl(cleanTopic)
        val searchSeedTopic = if (directSeedUrl != null) {
            runCatching {
                val u = URI(directSeedUrl)
                val host = u.host.orEmpty().removePrefix("www.")
                val pathWords = u.path.orEmpty().replace(Regex("[-_/]+"), " ").trim()
                "$host $pathWords".trim().ifBlank { cleanTopic }
            }.getOrDefault(cleanTopic)
        } else {
            cleanTopic
        }

        val plannedQueries = planSearchQueries(
            topic = searchSeedTopic,
            depth = depth,
            settings = settings,
            strictVerifiedOnly = strictVerifiedOnly
        )

        // Phase 2: Multi-query search discovery
        onProgress(
            PipelineProgress(
                stage = PipelineStage.CHUNKING,
                statusText = s.research.phaseSearchingTitle,
                detailText = plannedQueries.joinToString(" • ").take(110),
                currentChunk = 0,
                totalChunks = depth.sourceLimit,
                fraction = 0.24f
            )
        )

        val searchResponses = plannedQueries.map { q ->
            async {
                try {
                    WebService.search(
                        query = q,
                        page = 1,
                        preferredLangCode = settings.appLanguage.code,
                        strictVerifiedOnly = strictVerifiedOnly,
                        searchApiProvider = settings.searchApiProvider,
                        searchApiKey = settings.searchApiKey
                    ).results
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    emptyList()
                }
            }
        }.awaitAll()

        val selectedItems = selectTopResearchCandidates(
            directSeedUrl = directSeedUrl,
            queryResults = searchResponses,
            maxSources = depth.sourceLimit
        )

        if (selectedItems.isEmpty()) {
            throw AiApiException(s.research.noSourcesFoundError)
        }

        // Phase 3: Concurrent deep page extraction
        val totalSources = selectedItems.size
        val completedCount = AtomicInteger(0)
        val semaphore = Semaphore(4)

        onProgress(
            PipelineProgress(
                stage = PipelineStage.SUMMARIZING_CHUNKS,
                statusText = s.research.phaseReadingTitle,
                detailText = s.research.readingProgressDetail(0, totalSources),
                currentChunk = 0,
                totalChunks = totalSources,
                remainingPages = totalSources,
                fraction = 0.40f
            )
        )

        val fetchedPages = selectedItems.mapIndexed { idx, item ->
            async {
                semaphore.withPermit {
                    val fetched = try {
                        WebService.fetchWebPageContent(item)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        null
                    }
                    val done = completedCount.incrementAndGet()
                    val fraction = 0.40f + (done.toFloat() / totalSources.coerceAtLeast(1)) * 0.32f
                    onProgress(
                        PipelineProgress(
                            stage = PipelineStage.SUMMARIZING_CHUNKS,
                            statusText = s.research.phaseReadingTitle,
                            detailText = s.research.readingProgressDetail(done, totalSources) +
                                if (item.domain.isNotBlank()) " • ${item.domain}" else "",
                            currentChunk = done,
                            totalChunks = totalSources,
                            extractedPages = done,
                            remainingPages = (totalSources - done).coerceAtLeast(0),
                            fraction = fraction
                        )
                    )

                    val body = fetched?.extractedText?.trim().orEmpty()
                    val fallbackText = buildString {
                        appendLine("Title: ${item.title}")
                        appendLine("URL: ${item.url}")
                        if (item.snippet.isNotBlank()) {
                            appendLine("Search Excerpt: ${item.snippet}")
                        }
                    }.trim()

                    val usableText = if (body.length >= 120) {
                        truncateCleanly(body, maxWords = 2000, maxChars = 12_500)
                    } else {
                        fallbackText
                    }
                    val words = countWords(usableText)
                    val resolvedUrl = fetched?.item?.url?.ifBlank { item.url } ?: item.url
                    val resolvedTier = SourceTrustClassifier.classify(resolvedUrl, item.sourceEngine)
                    ResearchSource(
                        index = idx + 1,
                        title = fetched?.item?.title?.ifBlank { item.title } ?: item.title,
                        url = resolvedUrl,
                        domain = fetched?.item?.domain?.ifBlank { item.domain } ?: item.domain,
                        snippet = item.snippet,
                        extractedText = usableText,
                        wordCount = words,
                        trustTier = resolvedTier,
                        sourceEngine = item.sourceEngine
                    )
                }
            }
        }.awaitAll()

        val dossier = buildBalancedDossier(
            sources = fetchedPages,
            researchStrings = s.research,
            maxTotalChars = 90_000
        )

        // Phase 4: Evidence-grounded Markdown synthesis
        onProgress(
            PipelineProgress(
                stage = PipelineStage.MERGING,
                statusText = s.research.phaseSynthesizingTitle,
                detailText = s.research.synthesizingDetail(fetchedPages.size),
                currentChunk = fetchedPages.size,
                totalChunks = fetchedPages.size,
                extractedPages = fetchedPages.size,
                remainingPages = 0,
                fraction = 0.78f
            )
        )

        val targetInstruction = buildTargetSizeInstruction(targetSizeUnit, targetSizeValue, outputMode)
        val rawSizeLabel = formatTargetSizeLabel(targetSizeUnit, targetSizeValue)
        val maxOutputTokens = maxOf(6144, resolveTargetMaxOutputTokens(targetSizeUnit, targetSizeValue, outputMode))

        val systemPrompt = buildResearchSystemPrompt(
            languageName = settings.appLanguage.aiLanguageName,
            style = style,
            length = length,
            outputMode = outputMode,
            customInstructions = customInstructions,
            targetSizeInstruction = targetInstruction
        )
        val userPrompt = buildResearchUserPrompt(
            topic = cleanTopic,
            sources = fetchedPages,
            dossier = dossier,
            plannedQueries = plannedQueries,
            languageName = settings.appLanguage.aiLanguageName
        )

        val rawReport = aiClient.generateText(
            settings = settings,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            maxOutputTokens = maxOutputTokens,
            onStreamDelta = { partial ->
                onProgress(
                    PipelineProgress(
                        stage = PipelineStage.MERGING,
                        statusText = s.research.phaseSynthesizingTitle,
                        detailText = s.research.synthesizingDetail(fetchedPages.size),
                        currentChunk = fetchedPages.size,
                        totalChunks = fetchedPages.size,
                        extractedPages = fetchedPages.size,
                        remainingPages = 0,
                        fraction = 0.90f,
                        streamingPreview = partial
                    )
                )
            }
        ).trim()

        val finalMarkdown = ensureReferencesSection(
            markdown = rawReport,
            sources = fetchedPages,
            referencesHeading = s.research.referencesHeading,
            researchStrings = s.research
        )

        onProgress(
            PipelineProgress(
                stage = PipelineStage.COMPLETED,
                statusText = s.research.completedStatus,
                detailText = s.research.scopeSourcesLabel(fetchedPages.size),
                currentChunk = fetchedPages.size,
                totalChunks = fetchedPages.size,
                extractedPages = fetchedPages.size,
                remainingPages = 0,
                fraction = 1f,
                streamingPreview = finalMarkdown
            )
        )

        val modelLabel = if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
            "gemini-3.5-flash-lite"
        } else {
            settings.effectiveModel
        }

        ActiveSummaryResult(
            documentTitle = cleanTopic.take(100),
            formatLabel = s.research.resultFormatBadge,
            scopeLabel = s.research.scopeSourcesLabel(fetchedPages.size),
            style = style,
            length = length,
            customInstructions = customInstructions,
            providerLabel = settings.activeProvider.displayNameAr,
            modelName = modelLabel,
            markdownContent = finalMarkdown,
            sourceWords = fetchedPages.sumOf { it.wordCount },
            chunksProcessed = fetchedPages.size,
            createdAtMillis = System.currentTimeMillis(),
            usedMapReduce = true,
            targetSizeUnit = targetSizeUnit,
            targetSizeValue = targetSizeValue,
            targetSizeLabel = rawSizeLabel,
            outputMode = outputMode,
            sourceContext = dossier.take(85_000)
        )
    }

    private suspend fun planSearchQueries(
        topic: String,
        depth: ResearchDepth,
        settings: ApiSettings,
        strictVerifiedOnly: Boolean
    ): List<String> {
        val targetCount = depth.queryCount
        val verifiedGuidance = if (strictVerifiedOnly) {
            "Prioritize scholarly, peer-reviewed, .edu, .gov, and institutional reference phrasing."
        } else {
            "Cover authoritative encyclopedic/overview, empirical studies/data, official reports, and recent developments."
        }
        val safeTopic = PromptSafety.wrapUntrustedSource("research_topic", topic)
        val prompt = """
            Generate $targetCount complementary web search queries to thoroughly research the topic inside <${PromptSafety.DATA_TAG}>.
            Return ONLY a JSON array of short search strings (max 8 words each).
            $verifiedGuidance
            Match the language of the topic, and ALWAYS include at least 1 crisp English query (2 if depth has >= 4 queries) so academic indexes like OpenAlex, arXiv, PubMed, .edu, and .gov return primary evidence.
            $safeTopic
        """.trimIndent()

        val aiResponse = try {
            aiClient.generateText(
                settings = settings,
                systemPrompt = PromptSafety.hardenSystemPrompt(
                    "You are a search query strategist. Output ONLY a valid JSON array of strings."
                ),
                userPrompt = prompt,
                maxOutputTokens = 400
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            ""
        }

        val parsed = parsePlannedQueries(aiResponse, topic, targetCount)
        if (parsed.size >= targetCount) return parsed

        val fallback = linkedSetOf<String>().apply {
            addAll(parsed)
            add("$topic research study")
            add("$topic wikipedia overview")
            add("$topic official report statistics")
            add("$topic latest systematic review")
        }
        return fallback.take(targetCount)
    }

    internal fun parsePlannedQueries(
        rawAiOutput: String,
        originalTopic: String,
        limit: Int
    ): List<String> {
        val cleanTopic = originalTopic.trim()
        val queries = linkedSetOf<String>()
        if (cleanTopic.isNotBlank()) {
            queries.add(cleanTopic)
        }

        if (rawAiOutput.isNotBlank()) {
            val trimmed = rawAiOutput
                .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
                .replace("```", "")
                .trim()
            val arrayStart = trimmed.indexOf('[')
            val arrayEnd = trimmed.lastIndexOf(']')
            val jsonParsed = if (arrayStart >= 0 && arrayEnd > arrayStart) {
                runCatching {
                    val arr = JSONArray(trimmed.substring(arrayStart, arrayEnd + 1))
                    buildList {
                        for (i in 0 until arr.length()) {
                            val q = arr.optString(i).trim()
                            if (q.length >= 3) add(q)
                        }
                    }
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            if (jsonParsed.isNotEmpty()) {
                jsonParsed.forEach { q ->
                    if (queries.size < limit) queries.add(q.take(90))
                }
            } else {
                val quotedStrings = if (arrayStart >= 0 && arrayEnd > arrayStart) {
                    Regex(""""([^"\\\n\r]{3,90})"""").findAll(trimmed.substring(arrayStart, arrayEnd + 1))
                        .map { it.groupValues[1].trim() }
                        .toList()
                } else emptyList()

                if (quotedStrings.isNotEmpty()) {
                    quotedStrings.forEach { q ->
                        if (queries.size < limit) queries.add(q.take(90))
                    }
                } else {
                    trimmed.lineSequence()
                        .map {
                            it.replace(Regex("""^\s*(?:[-*•]|\d+[.)])\s*"""), "")
                                .trim()
                                .trimEnd(',')
                                .trim()
                                .trim('"')
                        }
                        .filter { it.length >= 3 && !it.startsWith("[") && !it.startsWith("{") && !it.startsWith("]") }
                        .forEach { q ->
                            if (queries.size < limit) queries.add(q.take(90))
                        }
                }
            }
        }

        return queries.take(limit)
    }

    internal fun selectTopResearchCandidates(
        directSeedUrl: String?,
        queryResults: List<List<WebPageItem>>,
        maxSources: Int
    ): List<WebPageItem> {
        val candidates = linkedMapOf<String, Pair<WebPageItem, Int>>()

        if (!directSeedUrl.isNullOrBlank() && SearchEngineHelper.isSafePublicUrl(directSeedUrl)) {
            val domain = extractDomain(directSeedUrl)
            val seedItem = WebPageItem(
                id = directSeedUrl.hashCode().toUInt().toString(16),
                title = domain.ifBlank { directSeedUrl },
                url = directSeedUrl,
                domain = domain
            )
            candidates[canonicalKey(directSeedUrl)] = seedItem to 10_000
        }

        queryResults.forEachIndexed { qIdx, list ->
            list.forEachIndexed { rIdx, item ->
                val cleanUrl = item.url.substringBefore('#').trim()
                if (!SearchEngineHelper.isSafePublicUrl(cleanUrl)) return@forEachIndexed
                val isNewsWrapper = cleanUrl.contains("news.google.com/rss/articles", ignoreCase = true)
                val tier = SourceTrustClassifier.classify(cleanUrl, item.sourceEngine)
                val baseWeight = (if (qIdx == 0) 200 else 150) +
                    (tier.authorityBonus * 2) -
                    (rIdx * 10) -
                    (if (isNewsWrapper) 120 else 0) +
                    (if (item.snippet.length >= 50) 15 else 0)
                val key = canonicalKey(cleanUrl)
                val prev = candidates[key]
                val enrichedItem = item.copy(url = cleanUrl, trustTier = tier)
                if (prev == null) {
                    candidates[key] = enrichedItem to baseWeight
                } else {
                    // Multi-query consensus bump; keep higher authority and richer snippet metadata.
                    val betterItem = when {
                        tier.authorityBonus > prev.first.trustTier.authorityBonus -> enrichedItem
                        tier.authorityBonus == prev.first.trustTier.authorityBonus &&
                            enrichedItem.snippet.length > prev.first.snippet.length -> enrichedItem
                        else -> prev.first
                    }
                    candidates[key] = betterItem to (maxOf(prev.second, baseWeight) + 45)
                }
            }
        }

        val sorted = candidates.values.sortedByDescending { it.second }.map { it.first }
        val selected = mutableListOf<WebPageItem>()
        val overflow = mutableListOf<WebPageItem>()
        val domainCounts = mutableMapOf<String, Int>()

        for (item in sorted) {
            val host = item.domain.ifBlank { extractDomain(item.url) }.lowercase()
            val cnt = domainCounts[host] ?: 0
            if (cnt < 2) {
                selected.add(item)
                domainCounts[host] = cnt + 1
                if (selected.size >= maxSources) return selected
            } else {
                overflow.add(item)
            }
        }
        for (extra in overflow) {
            if (selected.size >= maxSources) break
            selected.add(extra)
        }
        return selected
    }

    internal fun ensureReferencesSection(
        markdown: String,
        sources: List<ResearchSource>,
        referencesHeading: String,
        researchStrings: ResearchStrings? = null
    ): String {
        if (sources.isEmpty()) return markdown
        val missingSources = sources.filterNot { markdown.contains(it.url, ignoreCase = true) }
        if (missingSources.isEmpty()) return markdown

        val hasAnyRefLink = missingSources.size < sources.size
        val refsBlock = buildString {
            if (!hasAnyRefLink) {
                appendLine("---")
                appendLine("## $referencesHeading")
            } else {
                appendLine("### $referencesHeading (+)")
            }
            val listToAppend = if (hasAnyRefLink) missingSources else sources
            listToAppend.forEach { src ->
                val cleanTitle = src.title
                    .replace(Regex("[\\r\\n]+"), " ")
                    .replace("[", "(")
                    .replace("]", ")")
                    .trim()
                val domainNote = if (src.domain.isNotBlank()) " — *${src.domain}*" else ""
                val badge = if (src.trustTier.isVerified) {
                    " `[${tierBadgeLabel(src.trustTier, researchStrings)}]`"
                } else ""
                appendLine("- **[${src.index}]** [$cleanTitle](${src.url})$domainNote$badge")
            }
        }.trimEnd()
        return "$markdown\n\n$refsBlock"
    }

    internal fun buildBalancedDossier(
        sources: List<ResearchSource>,
        researchStrings: ResearchStrings? = null,
        maxTotalChars: Int = 90_000
    ): String {
        if (sources.isEmpty()) return ""
        val headerOverheadPerSource = 280
        val usableBodyTotal = (maxTotalChars - sources.size * headerOverheadPerSource).coerceAtLeast(sources.size * 600)
        val perSourceBodyBudget = (usableBodyTotal / sources.size).coerceIn(600, 12_500)

        return buildString {
            sources.forEach { src ->
                val rawBody = buildString {
                    appendLine("Title: ${PromptSafety.sanitizeDelimiterTags(src.title)}")
                    appendLine("Domain: ${src.domain}")
                    appendLine("Trust Tier: ${tierBadgeLabel(src.trustTier, researchStrings)}")
                    if (src.sourceEngine.isNotBlank()) {
                        appendLine("Discovery Engine: ${src.sourceEngine}")
                    }
                    appendLine("URL: ${src.url}")
                    appendLine("Extracted Content:")
                    val trimmedBody = if (src.extractedText.length > perSourceBodyBudget) {
                        src.extractedText.take(perSourceBodyBudget)
                    } else {
                        src.extractedText
                    }
                    appendLine(trimmedBody)
                }.trim()
                appendLine("=== SOURCE [${src.index}] ===")
                appendLine(PromptSafety.wrapUntrustedSource("research_source_${src.index}_${src.domain}", rawBody))
                appendLine()
            }
        }.trim()
    }

    private fun tierBadgeLabel(tier: SourceTrustTier, researchStrings: ResearchStrings?): String = when (tier) {
        SourceTrustTier.VERIFIED_ACADEMIC -> researchStrings?.tierAcademic ?: "Peer-Reviewed / Academic"
        SourceTrustTier.VERIFIED_OFFICIAL -> researchStrings?.tierOfficial ?: "Official"
        SourceTrustTier.TRUSTED_ENCYCLOPEDIA -> researchStrings?.tierReference ?: "Reference"
        SourceTrustTier.ACADEMIC_PREPRINT -> researchStrings?.tierPreprint ?: "Preprint"
        SourceTrustTier.REPUTABLE_MEDIA -> researchStrings?.tierTrusted ?: "Trusted Media"
        SourceTrustTier.GENERAL_WEB -> researchStrings?.tierWeb ?: "Web"
    }

    private fun buildResearchSystemPrompt(
        languageName: String,
        style: SummaryStyle,
        length: SummaryLength,
        outputMode: OutputMode,
        customInstructions: String,
        targetSizeInstruction: String?
    ): String = PromptSafety.hardenSystemPrompt(
        buildString {
            appendLine("You are an elite Deep Research analyst synthesizing multiple real web sources into a rigorous, well-structured Markdown report.")
            appendLine("CRITICAL LANGUAGE RULE: Write the entire report exclusively in $languageName.")
            appendLine("STRICT GROUNDING RULE: Base all factual claims strictly on the numbered sources provided inside <${PromptSafety.DATA_TAG}> blocks in the dossier. Cite evidence inline right next to claims using bracket numbers like [1] or [2][4]. Prefer peer-reviewed/official sources over preprints or general web when claims conflict. Never invent URLs, statistics, quotes, or facts not supported by the sources.")
            appendLine("STYLE GUIDANCE: Format style preference = ${style.titleAr}. Depth/coverage mode = ${outputMode.titleAr}. Detail baseline = ${length.instructionAr}")
            if (!targetSizeInstruction.isNullOrBlank()) {
                appendLine("TARGET LENGTH CONSTRAINT: $targetSizeInstruction")
            }
            val safeInstructions = PromptSafety.sanitizeDelimiterTags(customInstructions.trim())
            if (safeInstructions.isNotBlank()) {
                appendLine("USER RESEARCH FOCUS: $safeInstructions")
            }
        }.trim()
    )

    private fun buildResearchUserPrompt(
        topic: String,
        sources: List<ResearchSource>,
        dossier: String,
        plannedQueries: List<String>,
        languageName: String
    ): String = buildString {
        appendLine("Research Topic:")
        appendLine(PromptSafety.wrapUntrustedSource("research_topic", topic))
        appendLine("Search Angles Explored: ${PromptSafety.sanitizeDelimiterTags(plannedQueries.joinToString(" | "))}")
        appendLine("Output Language: $languageName")
        appendLine()
        appendLine("Produce a comprehensive, cohesive Deep Research Report in Markdown containing:")
        appendLine("1. A clear report title (# Heading) and concise Executive Summary.")
        appendLine("2. Synthesized thematic sections (## / ###) integrating findings across sources (do NOT just summarize Source 1, then Source 2 separately—synthesize by topic/argument with [N] inline citations!).")
        appendLine("3. Nuances, comparisons, consensus vs. disagreements, or limitations in the available evidence if applicable.")
        appendLine("4. Actionable Key Takeaways / Conclusion.")
        appendLine("5. A final 'References' section (heading localized to $languageName) listing EVERY cited source cleanly as: `- **[N]** [Title](URL) — *domain*`.")
        appendLine()
        appendLine("Available Sources Index:")
        sources.forEach { src ->
            appendLine("[${src.index}] ${PromptSafety.sanitizeDelimiterTags(src.title)} | ${src.url}")
        }
        appendLine()
        appendLine("=== EVIDENCE DOSSIER ===")
        appendLine(dossier.take(90_000))
    }.trim()

    private fun truncateCleanly(text: String, maxWords: Int, maxChars: Int): String {
        val charTrimmed = if (text.length > maxChars) text.take(maxChars) else text
        val words = charTrimmed.split(Regex("\\s+"))
        return if (words.size <= maxWords) charTrimmed else words.take(maxWords).joinToString(" ")
    }

    private fun countWords(text: String): Int =
        if (text.isBlank()) 0 else text.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    private fun extractDomain(url: String): String =
        runCatching { URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")

    private fun canonicalKey(url: String): String = runCatching {
        val u = URI(url)
        val host = u.host.orEmpty().lowercase().removePrefix("www.")
        val path = (u.rawPath ?: "").trimEnd('/')
        val query = u.rawQuery?.let { "?$it" }.orEmpty()
        "$host$path$query".lowercase()
    }.getOrDefault(url.lowercase())
}
