package com.example.data.ai

import com.example.data.model.ApiSettings
import com.example.data.model.FlashcardItem
import com.example.data.model.GlossaryEntry
import com.example.data.model.MindMapNode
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

    companion object {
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
