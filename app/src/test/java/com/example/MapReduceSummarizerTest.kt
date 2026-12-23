package com.example

import com.example.data.ai.AiApiException
import com.example.data.ai.MapReduceSummarizer
import com.example.data.ai.MultiProviderAiClient
import com.example.data.ai.PromptSafety
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.AppLanguage
import com.example.data.model.DocumentChunk
import com.example.data.model.DocumentFormat
import com.example.data.model.OutputMode
import com.example.data.model.ParsedDocument
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapReduceSummarizerTest {

    private data class RecordedCall(
        val systemPrompt: String,
        val userPrompt: String
    )

    private class ScriptedAiClient(
        private val handler: suspend (systemPrompt: String, userPrompt: String) -> String
    ) : MultiProviderAiClient() {
        val calls = mutableListOf<RecordedCall>()

        override suspend fun generateText(
            settings: ApiSettings,
            systemPrompt: String,
            userPrompt: String,
            maxOutputTokens: Int,
            onStreamDelta: (String) -> Unit
        ): String {
            synchronized(calls) {
                calls.add(RecordedCall(systemPrompt, userPrompt))
            }
            return handler(systemPrompt, userPrompt)
        }
    }

    private fun buildDoc(chunks: List<DocumentChunk>): ParsedDocument = ParsedDocument(
        id = "doc_1",
        title = "Quantum Systems Overview",
        fileName = "quantum.pdf",
        format = DocumentFormat.PDF,
        fileSizeBytes = 10_240L,
        totalPages = chunks.size,
        totalWords = chunks.sumOf { it.wordCount },
        totalEstimatedTokens = chunks.sumOf { it.estimatedTokens },
        chunks = chunks
    )

    @Test
    fun unicode_overlap_detector_works_for_arabic_and_english_without_false_positives() {
        val summarizer = MapReduceSummarizer(ScriptedAiClient { _, _ -> "" })

        val existingArabic = """
            يُعدّ الذكاء الاصطناعي التوليدي محركاً أساسياً لتطوير أنظمة تلخيص النصوص العلمية والأدبية
            حيث يتيح تحليل المستندات الطويلة واستخلاص الأفكار الجوهرية بدقة لغوية عالية وسرعة فائقة.
        """.trimIndent()

        // Same Arabic words with added diacritics / tatweel -> should detect duplicate
        val duplicateArabic = """
            يُعَـدّ الذكاءُ الاصطناعـي التوليدي مُحركاً أساسياً لتطوير أنظمةِ تلخيص النصوصِ العلمية والأدبية
            حيثُ يتيحُ تحليلَ المستنداتِ الطويلة واستخلاصَ الأفكارِ الجوهرية بدقةٍ لغوية عالية.
        """.trimIndent()
        assertTrue(summarizer.isHighOverlapDuplicate(existingArabic, duplicateArabic))

        // Distinct Arabic continuation -> must NOT trigger false positive
        val freshArabic = """
            أما في مجال الحوسبة السحابية الموزعة فتعتمد البنية الحديثة على تقسيم المهام المتزامنة عبر
            خوادم متوازية تضمن حفظ الترتيب الزمني وتكامل المعاملات ومنع ضياع النتائج الجزئية عند الانقطاع.
        """.trimIndent()
        assertFalse(summarizer.isHighOverlapDuplicate(existingArabic, freshArabic))

        // English distinct continuation vs duplicate
        val existingEn = "Structured concurrency guarantees cancellation propagation and deterministic ordering across parallel jobs."
        assertTrue(
            summarizer.isHighOverlapDuplicate(
                existingEn,
                "Structured concurrency guarantees cancellation propagation and deterministic ordering across parallel jobs!"
            )
        )
        assertFalse(
            summarizer.isHighOverlapDuplicate(
                existingEn,
                "Encrypted backups use AES Galois Counter Mode with keystore-backed keys to defend private credentials."
            )
        )
    }

    @Test
    fun parallel_map_reduce_preserves_exact_chunk_order_and_prompt_sandboxing() = runBlocking {
        // 4 chunks > 8000 words triggers parallel Map phase on BUILT_IN_GEMINI
        val chunks = (1..4).map { idx ->
            DocumentChunk(
                index = idx,
                title = "Chapter $idx",
                text = "UniqueTokenChapter$idx " + "word ".repeat(2200),
                wordCount = 2201,
                estimatedTokens = 2800
            )
        }
        var reduceUserPrompt = ""
        val client = ScriptedAiClient { sys, user ->
            assertTrue("System prompt must include prompt safety rule", sys.contains(PromptSafety.DATA_TAG))
            if (user.contains("<UNTRUSTED_SOURCE_DATA source=\"chunk_")) {
                val match = Regex("chunk_(\\d+)_").find(user)
                val chunkNum = match?.groupValues?.get(1)?.toInt() ?: 1
                // Inverted delays: chunk 4 finishes first, chunk 1 finishes last
                delay((5 - chunkNum) * 15L)
                "SummaryOfChunk$chunkNum"
            } else {
                reduceUserPrompt = user
                "Final merged summary combining Chapter 1 through Chapter 4."
            }
        }

        val summarizer = MapReduceSummarizer(client)
        val settings = ApiSettings(
            activeProvider = AiProviderType.BUILT_IN_GEMINI,
            delayBetweenRequestsSec = 0,
            appLanguage = AppLanguage.EN
        )
        val result = summarizer.summarize(
            document = buildDoc(chunks),
            selectedChunks = chunks,
            scopeLabel = "Chapters 1-4",
            style = SummaryStyle.DETAILED_BY_CHAPTER,
            length = SummaryLength.MEDIUM,
            customInstructions = "",
            settings = settings,
            onProgress = {}
        )

        assertTrue(result.usedMapReduce)
        assertTrue(reduceUserPrompt.contains("<UNTRUSTED_SOURCE_DATA"))
        val pos1 = reduceUserPrompt.indexOf("SummaryOfChunk1")
        val pos2 = reduceUserPrompt.indexOf("SummaryOfChunk2")
        val pos3 = reduceUserPrompt.indexOf("SummaryOfChunk3")
        val pos4 = reduceUserPrompt.indexOf("SummaryOfChunk4")
        assertTrue("Expected ordered chunks 1 < 2 < 3 < 4 in reduce input", pos1 in 0 until pos2 && pos2 < pos3 && pos3 < pos4)
    }

    @Test
    fun expandIfShort_preserves_partial_progress_and_retries_without_re_summarizing() = runBlocking {
        val chunk = DocumentChunk(
            index = 1,
            title = "Section 1",
            text = "Foundational study on distributed algorithms and fault tolerance.",
            wordCount = 10,
            estimatedTokens = 15
        )
        var callSeq = 0
        var fullSummarizeCalls = 0
        val round1Addition = (1..80).joinToString(" ") { "ExpansionRoundOneToken$it" }
        val round2Addition = (1..420).joinToString(" ") { "ExpansionRoundTwoToken$it" }

        val client = ScriptedAiClient { _, user ->
            callSeq++
            when {
                user.contains("taskTitle") || user.contains("document_content") -> {
                    fullSummarizeCalls++
                    (1..60).joinToString(" ") { "DraftToken$it" }
                }
                // Round 1 of expansion succeeds with 80 words; Round 2 throws quota/network error
                callSeq == 2 -> round1Addition
                callSeq == 3 -> throw AiApiException("Quota limit 429 during expansion", httpCode = 429, isRateLimit = false, isQuotaOrAuth = true)
                // Retry call (starts directly at expansion!) returns enough words to satisfy goal
                else -> round2Addition
            }
        }

        val summarizer = MapReduceSummarizer(client)
        val settings = ApiSettings(activeProvider = AiProviderType.BUILT_IN_GEMINI, appLanguage = AppLanguage.EN)

        val partialResult = summarizer.summarize(
            document = buildDoc(listOf(chunk)),
            selectedChunks = listOf(chunk),
            scopeLabel = "All",
            style = SummaryStyle.NARRATIVE,
            length = SummaryLength.DETAILED,
            customInstructions = "",
            settings = settings,
            targetSizeUnit = TargetSizeUnit.WORDS,
            targetSizeValue = "500",
            outputMode = OutputMode.EXPAND,
            onProgress = {}
        )

        assertEquals(1, fullSummarizeCalls)
        assertTrue("Partial draft + round 1 must be preserved", partialResult.markdownContent.contains("DraftToken1"))
        assertTrue("Partial round 1 must be preserved", partialResult.markdownContent.contains("ExpansionRoundOneToken1"))
        assertTrue("Incomplete expansion flag must be set", partialResult.expansionIncomplete)
        assertEquals(500, partialResult.targetWordsGoal)
        assertTrue(partialResult.actualOutputWords in 120..160)
        assertNotNull("Expansion failure reason must not be swallowed", partialResult.expansionError)
        assertTrue(partialResult.expansionError!!.contains("429"))

        // Now retry expansion ONLY -> must NOT trigger a second fullSummarizeCall!
        val completed = summarizer.retryExpansion(partialResult, settings, onProgress = {})
        assertEquals(1, fullSummarizeCalls)
        assertFalse("Retry should succeed when target is reached", completed.expansionIncomplete)
        assertNull(completed.expansionError)
        assertTrue(completed.actualOutputWords >= 500)
        assertTrue(completed.markdownContent.contains("ExpansionRoundOneToken1"))
        assertTrue(completed.markdownContent.contains("ExpansionRoundTwoToken1"))
    }

    @Test
    fun supports_all_output_modes_and_styles() = runBlocking {
        val chunk = DocumentChunk(1, "Intro", "Brief source overview.", 3, 5)
        val client = ScriptedAiClient { sys, _ ->
            assertTrue(sys.contains("SECURITY & INSTRUCTION-HIERARCHY RULE"))
            "Generated output content."
        }
        val summarizer = MapReduceSummarizer(client)
        val settings = ApiSettings(activeProvider = AiProviderType.BUILT_IN_GEMINI, appLanguage = AppLanguage.AR)

        for (mode in OutputMode.entries) {
            for (style in SummaryStyle.entries) {
                val res = summarizer.summarize(
                    document = buildDoc(listOf(chunk)),
                    selectedChunks = listOf(chunk),
                    scopeLabel = "All",
                    style = style,
                    length = SummaryLength.MEDIUM,
                    customInstructions = "",
                    settings = settings,
                    outputMode = mode,
                    onProgress = {}
                )
                assertTrue(res.markdownContent.isNotBlank())
                assertEquals(style, res.style)
                assertEquals(mode, res.outputMode)
            }
        }
    }
}
