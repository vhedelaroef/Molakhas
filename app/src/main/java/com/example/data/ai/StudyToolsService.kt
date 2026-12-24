package com.example.data.ai

import com.example.data.model.ApiSettings
import com.example.data.model.FlashcardItem
import com.example.data.model.GeminiVoice
import com.example.data.model.GlossaryEntry
import com.example.data.model.MindMapNode
import com.example.data.model.PodcastConfig
import com.example.data.model.PodcastTurn
import com.example.data.model.QuizQuestion
import com.example.data.model.ReadingLevel
import org.json.JSONArray
import org.json.JSONObject

/**
 * Generates interactive study aids directly from a summary via the active AI provider:
 * - Flashcards (Q/A pairs)
 * - Multiple-choice Quiz (with explanations)
 * - Hierarchical Mind Map tree
 * - Structured comparison between two summaries/documents
 */
class StudyToolsService(private val aiClient: MultiProviderAiClient) {

    suspend fun generateFlashcards(
        title: String,
        summaryMarkdown: String,
        settings: ApiSettings,
        count: Int = 8
    ): List<FlashcardItem> {
        val lang = settings.appLanguage.aiLanguageName
        val system = PromptSafety.hardenSystemPrompt(
            """
            You are an expert study coach. Create clear, high-retention flashcards in $lang from the data inside <${PromptSafety.DATA_TAG}>.
            Respond with ONLY a valid JSON array (no markdown fences, no commentary).
            Schema: [{"front":"concise question or concept","back":"clear, concise answer"}]
            """.trimIndent()
        )
        val prompt = """
            Create $count flashcards covering the most important facts, concepts, and takeaways from this content.
            Title: ${PromptSafety.sanitizeAttribute(title, 140)}
            ${PromptSafety.wrapUntrustedSource("summary_content", summaryMarkdown.take(9000))}
        """.trimIndent()

        val raw = aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = prompt,
            maxOutputTokens = 2400
        )
        return parseFlashcards(raw)
    }

    suspend fun generateQuiz(
        title: String,
        summaryMarkdown: String,
        settings: ApiSettings,
        count: Int = 6
    ): List<QuizQuestion> {
        val lang = settings.appLanguage.aiLanguageName
        val system = PromptSafety.hardenSystemPrompt(
            """
            You are an expert educator. Create accurate multiple-choice quiz questions in $lang based strictly on the content inside <${PromptSafety.DATA_TAG}>.
            Respond with ONLY a valid JSON array (no markdown fences, no commentary).
            Schema: [{"question":"...","options":["A","B","C","D"],"correctIndex":0,"explanation":"brief reason"}]
            """.trimIndent()
        )
        val prompt = """
            Create $count multiple-choice questions (exactly 4 options each, 0-based correctIndex) testing understanding of:
            Title: ${PromptSafety.sanitizeAttribute(title, 140)}
            ${PromptSafety.wrapUntrustedSource("summary_content", summaryMarkdown.take(9000))}
        """.trimIndent()

        val raw = aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = prompt,
            maxOutputTokens = 2800
        )
        return parseQuiz(raw)
    }

    suspend fun generateMindMap(
        title: String,
        summaryMarkdown: String,
        settings: ApiSettings
    ): MindMapNode {
        val lang = settings.appLanguage.aiLanguageName
        val system = PromptSafety.hardenSystemPrompt(
            """
            You are a knowledge architect. Build a crisp hierarchical mind map in $lang from the data inside <${PromptSafety.DATA_TAG}>.
            Respond with ONLY a valid JSON object (no markdown fences, no commentary).
            Schema: {"title":"Root topic","children":[{"title":"Branch 1","children":[{"title":"Sub-point"}]}]}
            Keep branch titles short (2-6 words), max depth 3, 4-6 main branches with 2-4 sub-points each.
            """.trimIndent()
        )
        val prompt = """
            Build a mind map representing the core structure and key ideas of:
            Title: ${PromptSafety.sanitizeAttribute(title, 140)}
            ${PromptSafety.wrapUntrustedSource("summary_content", summaryMarkdown.take(9000))}
        """.trimIndent()

        val raw = aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = prompt,
            maxOutputTokens = 2200
        )
        return parseMindMap(raw, fallbackTitle = title)
    }

    suspend fun compareSummaries(
        firstTitle: String,
        firstMarkdown: String,
        secondTitle: String,
        secondMarkdown: String,
        settings: ApiSettings
    ): String {
        val lang = settings.appLanguage.aiLanguageName
        val system = PromptSafety.hardenSystemPrompt(
            """
            You are an analytical researcher. Compare the two documents inside <${PromptSafety.DATA_TAG}> rigorously in $lang using clean Markdown.
            Include:
            1. Executive verdict (2-3 lines)
            2. A Markdown comparison table covering core thesis, scope, key arguments, strengths, and limitations
            3. Key similarities (bullets)
            4. Key differences (bullets)
            5. Practical takeaway: when to rely on each source
            """.trimIndent()
        )
        val prompt = """
            ${PromptSafety.wrapUntrustedSource("source_a_${firstTitle}", firstMarkdown.take(6000))}

            ${PromptSafety.wrapUntrustedSource("source_b_${secondTitle}", secondMarkdown.take(6000))}
        """.trimIndent()

        return aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = prompt,
            maxOutputTokens = 2800
        )
    }

    suspend fun generateGlossary(
        title: String,
        summaryMarkdown: String,
        settings: ApiSettings,
        count: Int = 12
    ): List<GlossaryEntry> {
        val lang = settings.appLanguage.aiLanguageName
        val system = PromptSafety.hardenSystemPrompt(
            """
            You are an expert reference editor. Extract key terms, concepts, people, and dates from the text inside <${PromptSafety.DATA_TAG}> in $lang.
            Respond with ONLY a valid JSON array (no markdown fences, no commentary).
            Schema: [{"term":"...","definition":"clear 1-2 sentence definition","category":"Term|Person|Date|Concept"}]
            """.trimIndent()
        )
        val prompt = """
            Extract up to $count important glossary entries and key entities from:
            Title: ${PromptSafety.sanitizeAttribute(title, 140)}
            ${PromptSafety.wrapUntrustedSource("summary_content", summaryMarkdown.take(9000))}
        """.trimIndent()
        val raw = aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = prompt,
            maxOutputTokens = 2600
        )
        return parseGlossary(raw)
    }

    suspend fun rewriteAtLevel(
        title: String,
        summaryMarkdown: String,
        level: ReadingLevel,
        settings: ApiSettings
    ): String {
        val lang = settings.appLanguage.aiLanguageName
        val levelDirective = when (level) {
            ReadingLevel.SIMPLE ->
                "Rewrite so a 10-year-old or complete beginner understands effortlessly. Use everyday words, short sentences, friendly analogies, and zero jargon."
            ReadingLevel.STANDARD ->
                "Rewrite in clear, balanced, professional prose suitable for general educated readers."
            ReadingLevel.ACADEMIC ->
                "Rewrite in rigorous academic register with precise terminology, analytical framing, structured thesis, and clear logical transitions."
        }
        val system = PromptSafety.hardenSystemPrompt(
            "You are a master editor. Output clean Markdown in $lang. Preserve all facts accurately from the content inside <${PromptSafety.DATA_TAG}> without inventing details. $levelDirective"
        )
        val prompt = """
            Title: ${PromptSafety.sanitizeAttribute(title, 140)}
            ${PromptSafety.wrapUntrustedSource("summary_content", summaryMarkdown.take(10_000))}
        """.trimIndent()
        return aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = prompt,
            maxOutputTokens = 3200
        )
    }

    suspend fun synthesizeSummaries(
        sources: List<Pair<String, String>>,
        settings: ApiSettings
    ): String {
        require(sources.size >= 2) { "Select at least 2 summaries to synthesize." }
        val lang = settings.appLanguage.aiLanguageName
        val system = PromptSafety.hardenSystemPrompt(
            """
            You are a senior research synthesizer. Merge the sources inside <${PromptSafety.DATA_TAG}> into ONE unified, cohesive Markdown report in $lang.
            Cite source numbers inline using [1], [2], etc.
            Include:
            1. Unified Executive Summary
            2. Cross-Source Themes & Consensus
            3. Contrasts, Gaps & Tensions
            4. Key Actionable Insights
            5. Sources Index listing [1]..[N]
            """.trimIndent()
        )
        val perSourceBudget = (14_000 / sources.size).coerceIn(1500, 5000)
        val body = sources.mapIndexed { idx, (t, md) ->
            "SOURCE [${idx + 1}]: ${PromptSafety.sanitizeAttribute(t, 120)}\n" +
                PromptSafety.wrapUntrustedSource("source_${idx + 1}", md.take(perSourceBudget))
        }.joinToString("\n\n")
        return aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = body,
            maxOutputTokens = 4096
        )
    }

    // ── NotebookLM Studio Generators ────────────────────────────────────────

    suspend fun generateAudioOverviewPodcast(
        title: String,
        summaryMarkdown: String,
        settings: ApiSettings,
        config: PodcastConfig = PodcastConfig()
    ): String {
        val lang = settings.appLanguage.aiLanguageName
        val isAr = settings.appLanguage.usesArabicUi
        val (hostALabel, hostBLabel) = config.hostNames(isAr)
        val hostAGenderDesc = if (config.genderMode.hostAIsFemale) "female host" else "male host"
        val hostBGenderDesc = if (config.genderMode.hostBIsFemale) "female host" else "male host"
        val durationLabel = if (isAr) "${config.duration.labelAr} (~${config.duration.minutesAr})" else "${config.duration.labelEn} (~${config.duration.minutesEn})"
        val system = PromptSafety.hardenSystemPrompt(
            """
            You are the producer of a top-tier NotebookLM-style Deep Dive Audio Overview podcast.
            Write a lively, warm, completely natural spoken dialogue between two hosts in $lang strictly grounded in <${PromptSafety.DATA_TAG}>.
            Hosts:
            - $hostALabel ($hostAGenderDesc — curious, energetic strategist who asks sharp questions)
            - $hostBLabel ($hostBGenderDesc — insightful, warm co-host who unpacks ideas clearly with vivid analogies)
            Match grammatical gender accurately to each host ($hostALabel is $hostAGenderDesc, $hostBLabel is $hostBGenderDesc).
            Target length: $durationLabel — write strictly ${config.duration.turnRange} alternating spoken turns.
            Style: ${settings.notebookPersona.promptDirective}
            CRITICAL SPEECH RULES:
            - Output ONLY alternating spoken lines strictly formatted as:
              $hostALabel: <natural spoken line>
              $hostBLabel: <natural spoken line>
            - Do NOT include headings, titles, bullet points, stage directions, emojis, asterisks, sound effects like [music], or brackets.
            - Keep each turn punchy (1–3 natural spoken sentences, or 2–4 in Deep Dive mode) with smooth back-and-forth reactions and a warm closing takeaway.
            """.trimIndent()
        )
        val prompt = """
            Title: ${PromptSafety.sanitizeAttribute(title, 140)}
            ${PromptSafety.wrapUntrustedSource("summary_content", summaryMarkdown.take(12_000))}
        """.trimIndent()
        return aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = prompt,
            maxOutputTokens = config.duration.maxTokens
        )
    }

    suspend fun generateBriefingDoc(
        title: String,
        summaryMarkdown: String,
        settings: ApiSettings
    ): String {
        val lang = settings.appLanguage.aiLanguageName
        val system = PromptSafety.hardenSystemPrompt(
            """
            You are an executive analyst creating a NotebookLM Briefing Document in $lang from <${PromptSafety.DATA_TAG}>.
            Style: ${settings.notebookPersona.promptDirective}
            Structure cleanly in Markdown:
            1. ## Executive Overview (sharp 3-4 line synthesis)
            2. ## Core Themes & Evidence (bullets with bold lead-ins)
            3. ## Key Claims, Numbers & Quotes
            4. ## Strategic Implications & Takeaways
            5. ## Open Questions & Gaps
            """.trimIndent()
        )
        val prompt = """
            Title: ${PromptSafety.sanitizeAttribute(title, 140)}
            ${PromptSafety.wrapUntrustedSource("summary_content", summaryMarkdown.take(10_000))}
        """.trimIndent()
        return aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = prompt,
            maxOutputTokens = 3200
        )
    }

    suspend fun generateStudyGuide(
        title: String,
        summaryMarkdown: String,
        settings: ApiSettings
    ): String {
        val lang = settings.appLanguage.aiLanguageName
        val system = PromptSafety.hardenSystemPrompt(
            """
            You are a master university instructor writing a complete NotebookLM Study Guide in $lang strictly from <${PromptSafety.DATA_TAG}>.
            Style: ${settings.notebookPersona.promptDirective}
            Include in clean Markdown:
            1. ## Short-Answer Review Questions (8 questions)
            2. ## Answer Key (concise 1-2 line answers matching 1–8)
            3. ## Essay & Deep-Thinking Prompts (3 prompts)
            4. ## Essential Vocabulary Table (Markdown table: Term | Meaning)
            5. ## Mastery Checklist (5 concrete checkboxes `- [ ]`)
            """.trimIndent()
        )
        val prompt = """
            Title: ${PromptSafety.sanitizeAttribute(title, 140)}
            ${PromptSafety.wrapUntrustedSource("summary_content", summaryMarkdown.take(10_000))}
        """.trimIndent()
        return aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = prompt,
            maxOutputTokens = 3600
        )
    }

    suspend fun generateFaq(
        title: String,
        summaryMarkdown: String,
        settings: ApiSettings
    ): String {
        val lang = settings.appLanguage.aiLanguageName
        val system = PromptSafety.hardenSystemPrompt(
            """
            Create a crisp NotebookLM-style FAQ document (8–10 high-value Q&A pairs) in $lang strictly from <${PromptSafety.DATA_TAG}>.
            Format each item clearly as `### Q1: ...` followed by a sharp, direct answer grounded in the source.
            Cover foundational questions, misconceptions, practical applications, and nuances.
            """.trimIndent()
        )
        val prompt = """
            Title: ${PromptSafety.sanitizeAttribute(title, 140)}
            ${PromptSafety.wrapUntrustedSource("summary_content", summaryMarkdown.take(10_000))}
        """.trimIndent()
        return aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = prompt,
            maxOutputTokens = 3000
        )
    }

    suspend fun generateTimeline(
        title: String,
        summaryMarkdown: String,
        settings: ApiSettings
    ): String {
        val lang = settings.appLanguage.aiLanguageName
        val system = PromptSafety.hardenSystemPrompt(
            """
            Create a structured NotebookLM-style Timeline & Cast of Key Actors in $lang strictly from <${PromptSafety.DATA_TAG}>.
            Include:
            1. ## Timeline / Logical Sequence (chronological events, stages, or progression steps as bold bullets)
            2. ## Key People, Organizations & Entities (Markdown table: Entity | Role / Significance)
            If no dates are present, organize strictly by causal or structural sequence. Never invent dates.
            """.trimIndent()
        )
        val prompt = """
            Title: ${PromptSafety.sanitizeAttribute(title, 140)}
            ${PromptSafety.wrapUntrustedSource("summary_content", summaryMarkdown.take(10_000))}
        """.trimIndent()
        return aiClient.generateText(
            settings = settings,
            systemPrompt = system,
            userPrompt = prompt,
            maxOutputTokens = 2800
        )
    }

    companion object {
        private val GENERIC_SPEAKER_PREFIX = Regex(
            "^\\s*(?:[-*•]+\\s*)?(?:\\*\\*|__)?\\s*([^:：\\n]{1,28}?)(?:\\s*\\([^)]*\\))?\\s*(?:\\*\\*|__)?\\s*[:：]\\s*(?:\\*\\*|__)?\\s*"
        )
        private val HOST_A_PREFIX = Regex(
            "^\\s*(?:[-*•]+\\s*)?(?:\\*\\*|__)?\\s*(?:host\\s*[a1]|speaker\\s*[a1]|alex|jordan|sam|tariq|tarek|karim|omar|طارق|كريم|عمر|المضيف\\s*أ|المضيف\\s*الأول|المذيع\\s*الأول)(?:\\s*\\([^)]*\\))?\\s*(?:\\*\\*|__)?\\s*[:：\\-–]\\s*(?:\\*\\*|__)?\\s*",
            RegexOption.IGNORE_CASE
        )
        private val HOST_B_PREFIX = Regex(
            "^\\s*(?:[-*•]+\\s*)?(?:\\*\\*|__)?\\s*(?:host\\s*[b2]|speaker\\s*[b2]|maya|zoe|chloe|salma|layla|noor|سلمى|ليلى|نور|المضيف\\s*ب|المضيفة|المذيعة\\s*الثانية|المضيف\\s*الثاني)(?:\\s*\\([^)]*\\))?\\s*(?:\\*\\*|__)?\\s*[:：\\-–]\\s*(?:\\*\\*|__)?\\s*",
            RegexOption.IGNORE_CASE
        )

        private fun cleanSpokenTurnText(raw: String): String {
            return raw
                .replace(Regex("\\[[^\\]]{1,40}\\]"), " ")
                .replace(Regex("^#{1,6}\\s+"), "")
                .replace("**", "")
                .replace("__", "")
                .replace("*", "")
                .replace("`", "")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        private fun splitLongTurn(text: String, maxChars: Int = 520): List<String> {
            if (text.length <= maxChars) return listOf(text)
            val result = mutableListOf<String>()
            var remaining = text
            while (remaining.length > maxChars) {
                val slice = remaining.substring(0, maxChars)
                val splitAt = maxOf(
                    slice.lastIndexOf(". "),
                    slice.lastIndexOf("؟ "),
                    slice.lastIndexOf("! "),
                    slice.lastIndexOf("، "),
                    slice.lastIndexOf(", "),
                    slice.lastIndexOf(' ')
                ).let { if (it < maxChars / 3) maxChars else it + 1 }
                val chunk = remaining.substring(0, splitAt).trim()
                if (chunk.isNotEmpty()) result.add(chunk)
                remaining = remaining.substring(splitAt).trim()
            }
            if (remaining.isNotEmpty()) result.add(remaining)
            return result
        }

        fun parsePodcastTurns(
            scriptMarkdown: String,
            hostAName: String,
            hostBName: String,
            hostAVoice: GeminiVoice = GeminiVoice.PUCK,
            hostBVoice: GeminiVoice = GeminiVoice.KORE,
            hostAPitch: Float = 0.90f,
            hostBPitch: Float = 1.14f
        ): List<PodcastTurn> {
            val rawLines = scriptMarkdown
                .replace("\r\n", "\n")
                .lines()
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("---") }

            val labeledTurns = mutableListOf<PodcastTurn>()
            val discoveredLabels = LinkedHashMap<String, Boolean>() // label -> isHostB (for Two Males / Two Females!)
            var sawAnyLabel = false
            var lastIsHostB = false

            for (line in rawLines) {
                val genericMatch = GENERIC_SPEAKER_PREFIX.find(line)
                val matchA = HOST_A_PREFIX.find(line)
                val matchB = HOST_B_PREFIX.find(line)
                val isB: Boolean
                val stripped: String
                when {
                    genericMatch != null && genericMatch.range.first == 0 &&
                        genericMatch.groupValues[1].trim().split(Regex("\\s+")).size <= 3 -> {
                        val rawLabel = genericMatch.groupValues[1].trim().lowercase()
                        sawAnyLabel = true
                        isB = discoveredLabels.getOrPut(rawLabel) {
                            when {
                                discoveredLabels.isEmpty() && matchB != null -> true
                                discoveredLabels.isEmpty() -> false
                                discoveredLabels.size == 1 -> !discoveredLabels.values.first()
                                else -> !lastIsHostB
                            }
                        }
                        stripped = line.substring(genericMatch.range.last + 1)
                    }
                    matchA != null && matchA.range.first == 0 -> {
                        sawAnyLabel = true
                        isB = false
                        stripped = line.substring(matchA.range.last + 1)
                    }
                    matchB != null && matchB.range.first == 0 -> {
                        sawAnyLabel = true
                        isB = true
                        stripped = line.substring(matchB.range.last + 1)
                    }
                    else -> {
                        if (!sawAnyLabel && rawLines.size > 1 && line.length < 90 && line == rawLines.first()) {
                            continue
                        }
                        isB = if (sawAnyLabel) lastIsHostB else !lastIsHostB
                        stripped = line
                    }
                }
                val clean = cleanSpokenTurnText(stripped)
                if (clean.length < 2) continue
                lastIsHostB = isB
                val speaker = if (isB) hostBName else hostAName
                val voice = if (isB) hostBVoice else hostAVoice
                val pitch = if (isB) hostBPitch else hostAPitch
                splitLongTurn(clean).forEach { part ->
                    labeledTurns.add(
                        PodcastTurn(
                            speakerName = speaker,
                            text = part,
                            voice = voice,
                            isHostB = isB,
                            devicePitch = pitch
                        )
                    )
                }
            }

            if (labeledTurns.isNotEmpty()) return labeledTurns

            // Fallback: split raw cleaned text and alternate hosts cleanly
            val fallbackText = cleanSpokenTurnText(scriptMarkdown)
            if (fallbackText.isBlank()) return emptyList()
            return splitLongTurn(fallbackText, 400).mapIndexed { idx, part ->
                val isB = idx % 2 == 1
                PodcastTurn(
                    speakerName = if (isB) hostBName else hostAName,
                    text = part,
                    voice = if (isB) hostBVoice else hostAVoice,
                    isHostB = isB,
                    devicePitch = if (isB) hostBPitch else hostAPitch
                )
            }
        }

        private fun JSONObject.optNonNullString(key: String, fallback: String = ""): String =
            if (isNull(key)) fallback else optString(key, fallback)

        fun parseGlossary(raw: String): List<GlossaryEntry> {
            val cleaned = extractJsonArray(raw)
            val arr = runCatching { JSONArray(cleaned) }.getOrNull() ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val term = obj.optNonNullString("term", "").trim()
                    val def = obj.optNonNullString("definition", "").trim()
                    val cat = obj.optNonNullString("category", "Concept").trim().ifBlank { "Concept" }
                    if (term.isNotEmpty() && def.isNotEmpty()) {
                        add(GlossaryEntry(term = term, definition = def, category = cat))
                    }
                }
            }
        }

        fun parseFlashcards(raw: String): List<FlashcardItem> {
            val cleaned = extractJsonArray(raw)
            val arr = runCatching { JSONArray(cleaned) }.getOrNull() ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val front = obj.optNonNullString("front", "").trim()
                    val back = obj.optNonNullString("back", "").trim()
                    if (front.isNotEmpty() && back.isNotEmpty()) {
                        add(FlashcardItem(front = front, back = back))
                    }
                }
            }
        }

        fun parseQuiz(raw: String): List<QuizQuestion> {
            val cleaned = extractJsonArray(raw)
            val arr = runCatching { JSONArray(cleaned) }.getOrNull() ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val q = obj.optNonNullString("question", "").trim()
                    val optsArr = obj.optJSONArray("options") ?: continue
                    val options = buildList {
                        for (j in 0 until optsArr.length()) {
                            val opt = if (optsArr.isNull(j)) "" else optsArr.optString(j, "").trim()
                            if (opt.isNotEmpty()) add(opt)
                        }
                    }
                    if (q.isEmpty() || options.size < 2) continue
                    val idx = obj.optInt("correctIndex", 0).coerceIn(0, options.lastIndex)
                    val exp = obj.optNonNullString("explanation", "").trim()
                    add(QuizQuestion(question = q, options = options, correctIndex = idx, explanation = exp))
                }
            }
        }

        fun parseMindMap(raw: String, fallbackTitle: String): MindMapNode {
            val cleaned = extractJsonObject(raw)
            val obj = runCatching { JSONObject(cleaned) }.getOrNull()
                ?: return MindMapNode(title = fallbackTitle)
            return parseNode(obj, depth = 0) ?: MindMapNode(title = fallbackTitle)
        }

        private fun parseNode(obj: JSONObject, depth: Int): MindMapNode? {
            val title = obj.optNonNullString("title", "").trim()
            if (title.isEmpty()) return null
            if (depth >= 3) return MindMapNode(title = title)
            val arr = obj.optJSONArray("children") ?: return MindMapNode(title = title)
            val children = buildList {
                for (i in 0 until arr.length()) {
                    val childObj = arr.optJSONObject(i) ?: continue
                    parseNode(childObj, depth + 1)?.let { add(it) }
                }
            }
            return MindMapNode(title = title, children = children)
        }

        private fun extractJsonArray(raw: String): String {
            val stripped = raw
                .replace(Regex("```json", RegexOption.IGNORE_CASE), "")
                .replace("```", "")
                .trim()
            val start = stripped.indexOf('[')
            val end = stripped.lastIndexOf(']')
            return if (start >= 0 && end > start) stripped.substring(start, end + 1) else stripped
        }

        private fun extractJsonObject(raw: String): String {
            val stripped = raw
                .replace(Regex("```json", RegexOption.IGNORE_CASE), "")
                .replace("```", "")
                .trim()
            val start = stripped.indexOf('{')
            val end = stripped.lastIndexOf('}')
            return if (start >= 0 && end > start) stripped.substring(start, end + 1) else stripped
        }
    }
}
