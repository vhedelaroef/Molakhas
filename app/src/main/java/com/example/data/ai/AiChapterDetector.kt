package com.example.data.ai

import com.example.data.model.ApiSettings
import com.example.data.model.DocumentChunk
import com.example.data.model.DocumentFormat
import com.example.data.model.ParsedDocument
import com.example.data.parser.TextChunker
import org.json.JSONArray
import kotlin.math.ceil

class AiChapterDetector(private val aiClient: MultiProviderAiClient) {

    private data class ChapterSpec(
        val title: String,
        val start: Int,
        val end: Int
    )

    private val headingHintRegex = Regex(
        pattern = """(?:الفصل|الباب|المبحث|الوحدة|القسم|الجزء|المقدمة|الخاتمة|تمهيد|فهرس|المحتويات|Chapter|Part|Section|Contents|Table of Contents|Introduction|Conclusion)\b""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    suspend fun detectChapters(
        document: ParsedDocument,
        settings: ApiSettings,
        onStatus: (String) -> Unit = {}
    ): List<DocumentChunk> {
        val isPdfPages = document.format == DocumentFormat.PDF && document.pageTexts.isNotEmpty()
        return if (isPdfPages) {
            detectPdfChapters(document, settings, onStatus)
        } else {
            detectTextChapters(document, settings, onStatus)
        }
    }

    private suspend fun detectPdfChapters(
        document: ParsedDocument,
        settings: ApiSettings,
        onStatus: (String) -> Unit
    ): List<DocumentChunk> {
        val pages = document.pageTexts
        val totalPages = pages.size
        if (totalPages == 0) {
            throw AiApiException("لا يوجد نص مستخرج في ملف PDF لتحديد الفصول.")
        }

        onStatus("جارٍ فحص بنية الصفحات والفهرس (${totalPages} صفحة)...")
        val preview = buildPdfIndexPreview(pages)

        val systemPrompt = PromptSafety.hardenSystemPrompt(
            """
            أنت خبير تحليل بنية الكتب والمراجع العربية والإنجليزية.
            مهمتك استخراج تقسيم منطقي دقيق لفصول الكتاب بالاعتماد على الفهرس أو عناوين الصفحات المعطاة داخل <${PromptSafety.DATA_TAG}>.
            أعد النتيجة بصيغة JSON Array صالحة فقط بدون أي نص قبلها أو بعدها وبدون شرح:
            [{"title":"عنوان الفصل","start":1,"end":12}]
            القواعد:
            - استخدم أرقام الصفحات الفعلية (من 1 إلى $totalPages).
            - غطّ الكتاب كاملاً دون فجوات أو تداخلات قدر الإمكان وبترتيب تصاعدي.
            - احتفظ بعناوين الفصول الحقيقية الموجودة في النص/الفهرس واكتبها باختصار واضح بالعربية (أو بلغة الكتاب إن كان إنجليزياً).
            - إذا لم يوجد فهرس واضح، اقسم الكتاب منطقياً إلى أقسام موضوعية متوازنة (يفضل من 4 إلى 25 قسماً).
            """.trimIndent()
        )

        val userPrompt = """
            عنوان الكتاب: ${PromptSafety.sanitizeAttribute(document.title, 140)}
            إجمالي الصفحات: $totalPages

            ${PromptSafety.wrapUntrustedSource("pdf_pages_preview", preview)}
        """.trimIndent()

        onStatus("جارٍ تحديد الفصول بالذكاء الاصطناعي...")
        val raw = aiClient.generateText(
            settings = settings,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            maxOutputTokens = 2048
        )

        val specs = parseChapterSpecs(raw, totalUnits = totalPages)
        if (specs.isEmpty()) {
            throw AiApiException("لم يتمكن الذكاء الاصطناعي من استخراج قائمة فصول صالحة. جرّب موديل آخر أو استخدم التقسيم التلقائي.")
        }

        val normalized = normalizeSpecs(specs, totalPages)
        val result = mutableListOf<DocumentChunk>()
        var chunkIdx = 1

        normalized.forEach { spec ->
            val joined = (spec.start..spec.end).mapNotNull { page1 ->
                val txt = pages.getOrNull(page1 - 1)?.trim().orEmpty()
                if (txt.isBlank()) null else "[صفحة $page1]\n$txt"
            }.joinToString("\n\n")

            if (joined.isBlank()) return@forEach

            val wc = TextChunker.countWords(joined)
            if (wc <= settings.maxChunkWords * 1.4) {
                result.add(
                    DocumentChunk(
                        index = chunkIdx++,
                        title = spec.title,
                        text = joined,
                        wordCount = wc,
                        estimatedTokens = TextChunker.estimateTokens(joined, wc),
                        startPage = spec.start,
                        endPage = spec.end
                    )
                )
            } else {
                val parts = TextChunker.splitByWords(joined, settings.maxChunkWords)
                parts.forEachIndexed { idx, partText ->
                    val pw = TextChunker.countWords(partText)
                    result.add(
                        DocumentChunk(
                            index = chunkIdx++,
                            title = "${spec.title} (جزء ${idx + 1}/${parts.size})",
                            text = partText,
                            wordCount = pw,
                            estimatedTokens = TextChunker.estimateTokens(partText, pw),
                            startPage = spec.start,
                            endPage = spec.end
                        )
                    )
                }
            }
        }

        if (result.isEmpty()) {
            throw AiApiException("الفصول المكتشفة لم تحتوي على نص قابل للتلخيص (قد تكون الصفحات مصورة — جرّب OCR أولاً).")
        }
        return result
    }

    private suspend fun detectTextChapters(
        document: ParsedDocument,
        settings: ApiSettings,
        onStatus: (String) -> Unit
    ): List<DocumentChunk> {
        val fullText = document.chunks.joinToString("\n\n") { it.text }.trim()
        if (fullText.isBlank()) {
            throw AiApiException("لا يوجد نص في هذا المستند لتحديد الفصول.")
        }

        onStatus("جارٍ تجهيز فقرات المستند للتحليل...")
        val blocks = buildParagraphBlocks(fullText)
        val totalBlocks = blocks.size
        if (totalBlocks == 0) {
            throw AiApiException("المستند فارغ.")
        }

        val preview = buildBlockPreview(blocks)
        val systemPrompt = PromptSafety.hardenSystemPrompt(
            """
            أنت خبير تحليل بنية الكتب والمقالات.
            أمامك مقاطع مرقمة من مستند (من 1 إلى $totalBlocks) داخل <${PromptSafety.DATA_TAG}>.
            حدد الفصول والأقسام المنطقية وأعد JSON Array صالحة فقط بدون أي كلام إضافي:
            [{"title":"عنوان القسم أو الفصل","start":1,"end":8}]
            القواعد:
            - الأرقام start و end تمثل أرقام المقاطع (من 1 إلى $totalBlocks).
            - رتبها تصاعدياً بدون تداخل وغطّ كامل المستند قدر الإمكان.
            - استنتج عناوين واضحة ومعبرة لكل قسم.
            """.trimIndent()
        )

        val userPrompt = """
            عنوان المستند: ${PromptSafety.sanitizeAttribute(document.title, 140)}
            عدد المقاطع: $totalBlocks

            ${PromptSafety.wrapUntrustedSource("document_blocks_preview", preview)}
        """.trimIndent()

        onStatus("جارٍ تحليل وتقسيم الفصول بالذكاء الاصطناعي...")
        val raw = aiClient.generateText(
            settings = settings,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            maxOutputTokens = 2048
        )

        val specs = parseChapterSpecs(raw, totalUnits = totalBlocks)
        if (specs.isEmpty()) {
            throw AiApiException("لم يُعد الذكاء الاصطناعي قائمة فصول مفهومة. يمكنك المحاولة مرة أخرى أو اختيار الأجزاء يدوياً.")
        }

        val normalized = normalizeSpecs(specs, totalBlocks)
        val result = mutableListOf<DocumentChunk>()
        var chunkIdx = 1

        normalized.forEach { spec ->
            val joined = (spec.start..spec.end)
                .mapNotNull { b -> blocks.getOrNull(b - 1) }
                .joinToString("\n\n")
                .trim()
            if (joined.isBlank()) return@forEach

            val wc = TextChunker.countWords(joined)
            if (wc <= settings.maxChunkWords * 1.4) {
                result.add(
                    DocumentChunk(
                        index = chunkIdx++,
                        title = spec.title,
                        text = joined,
                        wordCount = wc,
                        estimatedTokens = TextChunker.estimateTokens(joined, wc)
                    )
                )
            } else {
                val parts = TextChunker.splitByWords(joined, settings.maxChunkWords)
                parts.forEachIndexed { idx, partText ->
                    val pw = TextChunker.countWords(partText)
                    result.add(
                        DocumentChunk(
                            index = chunkIdx++,
                            title = "${spec.title} (جزء ${idx + 1}/${parts.size})",
                            text = partText,
                            wordCount = pw,
                            estimatedTokens = TextChunker.estimateTokens(partText, pw)
                        )
                    )
                }
            }
        }

        if (result.isEmpty()) {
            throw AiApiException("تعذر بناء الفصول من الاستجابة المستلمة.")
        }
        return result
    }

    private fun buildPdfIndexPreview(pages: List<String>): String {
        val total = pages.size
        val selectedIndices = linkedSetOf<Int>()

        if (total <= 160) {
            for (i in 0 until total) selectedIndices.add(i)
        } else {
            // Always keep front matter (first 15 pages often hold Table of Contents)
            for (i in 0 until minOf(15, total)) selectedIndices.add(i)
            // Keep pages with explicit chapter/TOC heading signals
            pages.forEachIndexed { idx, txt ->
                if (selectedIndices.size < 130 && txt.isNotBlank()) {
                    val head = txt.take(260)
                    if (headingHintRegex.containsMatchIn(head)) {
                        selectedIndices.add(idx)
                    }
                }
            }
            // Fill remaining budget with evenly spaced pages
            val step = ceil(total / 120.0).toInt().coerceAtLeast(1)
            var idx = 0
            while (idx < total && selectedIndices.size < 170) {
                selectedIndices.add(idx)
                idx += step
            }
            // Keep last 3 pages
            for (i in (total - 3).coerceAtLeast(0) until total) selectedIndices.add(i)
        }

        return selectedIndices.sorted().joinToString("\n") { idx ->
            val raw = pages[idx].trim()
            if (raw.isBlank()) {
                "ص${idx + 1}: [فارغة/مصورة]"
            } else {
                // Give more room for likely TOC pages at the beginning
                val limit = if (idx < 12 && (raw.contains("فهرس") || raw.contains("المحتويات") || raw.contains("Contents", true))) {
                    420
                } else {
                    130
                }
                val snippet = raw.replace("\n", " | ").replace(Regex("\\s+"), " ").take(limit)
                "ص${idx + 1}: $snippet"
            }
        }.take(24_000)
    }

    private fun buildParagraphBlocks(fullText: String): List<String> {
        val rawParas = fullText.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
        if (rawParas.size <= 1) {
            return fullText.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        }
        // Group tiny consecutive lines so block count stays reasonable (target <= 180 blocks)
        val targetBlockWords = (TextChunker.countWords(fullText) / 110).coerceIn(45, 450)
        val blocks = mutableListOf<String>()
        val cur = StringBuilder()
        var curWords = 0

        for (p in rawParas) {
            val pw = TextChunker.countWords(p)
            val looksHeading = p.length in 3..90 && (p.startsWith("#") || headingHintRegex.containsMatchIn(p))
            if (looksHeading && curWords > 0) {
                blocks.add(cur.toString().trim())
                cur.clear()
                curWords = 0
            }
            if (cur.isNotEmpty()) cur.append("\n\n")
            cur.append(p)
            curWords += pw
            if (curWords >= targetBlockWords) {
                blocks.add(cur.toString().trim())
                cur.clear()
                curWords = 0
            }
        }
        if (cur.isNotBlank()) blocks.add(cur.toString().trim())
        return blocks
    }

    private fun buildBlockPreview(blocks: List<String>): String {
        val total = blocks.size
        val step = if (total > 150) ceil(total / 140.0).toInt() else 1
        val indices = (0 until total step step).toMutableSet().apply { add(total - 1) }
        return indices.sorted().joinToString("\n") { idx ->
            val snippet = blocks[idx].replace("\n", " | ").replace(Regex("\\s+"), " ").take(140)
            "مقطع ${idx + 1}: $snippet"
        }.take(24_000)
    }

    private fun parseChapterSpecs(raw: String, totalUnits: Int): List<ChapterSpec> {
        val stripped = raw
            .replace(Regex("(?is)```json\\s*"), "")
            .replace("```", "")
            .trim()
        val startIdx = stripped.indexOf('[')
        val endIdx = stripped.lastIndexOf(']')
        if (startIdx < 0 || endIdx <= startIdx) return emptyList()

        val jsonSlice = stripped.substring(startIdx, endIdx + 1)
        val arr = runCatching { JSONArray(jsonSlice) }.getOrNull() ?: return emptyList()

        val list = mutableListOf<ChapterSpec>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = obj.optString("title").trim()
                .ifBlank { obj.optString("name").trim() }
                .ifBlank { "فصل ${i + 1}" }
                .take(85)
            val start = obj.optInt("start", -1)
                .takeIf { it > 0 }
                ?: obj.optInt("startPage", -1)
            val end = obj.optInt("end", -1)
                .takeIf { it > 0 }
                ?: obj.optInt("endPage", start)
            if (start in 1..totalUnits) {
                val safeEnd = end.coerceIn(start, totalUnits)
                list.add(ChapterSpec(title = title, start = start, end = safeEnd))
            }
        }
        return list
    }

    private fun normalizeSpecs(rawSpecs: List<ChapterSpec>, totalUnits: Int): List<ChapterSpec> {
        val sorted = rawSpecs.sortedBy { it.start }
        val normalized = mutableListOf<ChapterSpec>()

        if (sorted.first().start > 1) {
            normalized.add(
                ChapterSpec(
                    title = "المقدمة والتمهيد",
                    start = 1,
                    end = (sorted.first().start - 1).coerceAtLeast(1)
                )
            )
        }

        sorted.forEachIndexed { idx, spec ->
            val prevEnd = normalized.lastOrNull()?.end ?: 0
            val start = maxOf(spec.start, prevEnd + 1)
            if (start > totalUnits) return@forEachIndexed
            val nextStart = sorted.getOrNull(idx + 1)?.start ?: (totalUnits + 1)
            val end = if (nextStart > start) {
                minOf(nextStart - 1, totalUnits)
            } else {
                minOf(spec.end, totalUnits).coerceAtLeast(start)
            }
            normalized.add(ChapterSpec(title = spec.title, start = start, end = end))
        }

        val lastEnd = normalized.lastOrNull()?.end ?: 0
        if (lastEnd < totalUnits) {
            normalized.add(
                ChapterSpec(
                    title = "الخاتمة والملاحق",
                    start = lastEnd + 1,
                    end = totalUnits
                )
            )
        }
        return normalized
    }
}
