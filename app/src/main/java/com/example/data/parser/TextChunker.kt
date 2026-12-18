package com.example.data.parser

import com.example.data.model.DocumentChunk
import kotlin.math.ceil

object TextChunker {

    private val chapterHeadingRegex = Regex(
        pattern = """^\s*(?:#{1,3}\s+(.+)|((?:الفصل|الباب|المبحث|الوحدة|القسم|الجزء|المقدمة|الخاتمة|تمهيد|فهرس|Chapter|Part|Section|Book)\s*[^\n]{0,80}))\s*$""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    fun countWords(text: String): Int {
        if (text.isBlank()) return 0
        return text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    }

    /**
     * Approximate token count adjusted for Arabic + mixed English text.
     * Arabic words typically average ~1.6–2.0 tokens; English ~1.3 tokens.
     */
    fun estimateTokens(text: String, wordCount: Int = countWords(text)): Int {
        if (wordCount == 0) return 0
        val arabicChars = text.count { it in '\u0600'..'\u06FF' }
        val nonSpaceChars = text.count { !it.isWhitespace() }.coerceAtLeast(1)
        val arabicRatio = arabicChars.toFloat() / nonSpaceChars.toFloat()
        val factor = 1.32f + (arabicRatio * 0.58f)
        return ceil(wordCount * factor).toInt()
    }

    /**
     * Splits raw text (TXT / MD / pasted text / extracted DOCX) into logical chapters if headings
     * are detected, then ensures no chunk exceeds [maxChunkWords].
     */
    fun splitTextIntoChunks(rawText: String, maxChunkWords: Int): Pair<List<DocumentChunk>, Boolean> {
        val clean = normalizeText(rawText)
        if (clean.isBlank()) return emptyList<DocumentChunk>() to false

        val lines = clean.split("\n")
        val rawSections = mutableListOf<Pair<String, StringBuilder>>()
        var currentTitle = "المقدمة / البداية"
        var currentBuilder = StringBuilder()
        var foundHeadings = false

        for (line in lines) {
            val trimmed = line.trim()
            val match = if (trimmed.length in 3..95) chapterHeadingRegex.matchEntire(trimmed) else null
            if (match != null && !looksLikeSentence(trimmed)) {
                val detectedTitle = (match.groupValues[1].ifBlank { match.groupValues[2] }).trim()
                if (currentBuilder.toString().isNotBlank() && countWords(currentBuilder.toString()) >= 20) {
                    rawSections.add(currentTitle to currentBuilder)
                    currentBuilder = StringBuilder()
                }
                currentTitle = detectedTitle.ifBlank { "قسم" }
                currentBuilder.appendLine(trimmed)
                foundHeadings = true
            } else {
                currentBuilder.appendLine(line)
            }
        }
        if (currentBuilder.toString().isNotBlank()) {
            rawSections.add(currentTitle to currentBuilder)
        }

        val finalChunks = mutableListOf<DocumentChunk>()
        var chunkIdx = 1

        for ((title, sb) in rawSections) {
            val sectionText = sb.toString().trim()
            val sectionWords = countWords(sectionText)
            if (sectionWords == 0) continue

            if (sectionWords <= maxChunkWords) {
                finalChunks.add(
                    DocumentChunk(
                        index = chunkIdx++,
                        title = title,
                        text = sectionText,
                        wordCount = sectionWords,
                        estimatedTokens = estimateTokens(sectionText, sectionWords)
                    )
                )
            } else {
                val subParts = splitByWords(sectionText, maxChunkWords)
                subParts.forEachIndexed { subIdx, partText ->
                    val w = countWords(partText)
                    val partTitle = if (subParts.size > 1) "$title (جزء ${subIdx + 1}/${subParts.size})" else title
                    finalChunks.add(
                        DocumentChunk(
                            index = chunkIdx++,
                            title = partTitle,
                            text = partText,
                            wordCount = w,
                            estimatedTokens = estimateTokens(partText, w)
                        )
                    )
                }
            }
        }

        // Fallback if chapter splitting yielded only 1 giant section or nothing useful
        if (finalChunks.isEmpty()) {
            val parts = splitByWords(clean, maxChunkWords)
            parts.forEachIndexed { i, partText ->
                val w = countWords(partText)
                finalChunks.add(
                    DocumentChunk(
                        index = i + 1,
                        title = "الجزء ${i + 1}",
                        text = partText,
                        wordCount = w,
                        estimatedTokens = estimateTokens(partText, w)
                    )
                )
            }
        }

        return finalChunks to (foundHeadings && rawSections.size >= 2)
    }

    /**
     * Groups PDF page texts into chunks using optional TOC bookmarks (page number 1-based -> title),
     * or automatic balanced page batches respecting [maxChunkWords].
     */
    fun splitPagesIntoChunks(
        pageTexts: List<String>,
        tocEntries: List<Pair<Int, String>>, // 1-based page number to title
        maxChunkWords: Int
    ): List<DocumentChunk> {
        if (pageTexts.isEmpty()) return emptyList()
        val chunks = mutableListOf<DocumentChunk>()
        var chunkIndex = 1

        val sortedToc = tocEntries
            .filter { it.first in 1..pageTexts.size && it.second.isNotBlank() }
            .distinctBy { it.first }
            .sortedBy { it.first }

        if (sortedToc.size >= 2) {
            // Add front matter if first TOC item starts after page 1
            if (sortedToc.first().first > 1) {
                appendPageRangeChunks(
                    target = chunks,
                    startPage1 = 1,
                    endPage1 = sortedToc.first().first - 1,
                    baseTitle = "الغلاف والمقدمة",
                    pageTexts = pageTexts,
                    maxChunkWords = maxChunkWords,
                    nextIndex = { chunkIndex++ }
                )
            }
            sortedToc.forEachIndexed { idx, (startPage1, title) ->
                val endPage1 = if (idx < sortedToc.lastIndex) sortedToc[idx + 1].first - 1 else pageTexts.size
                if (endPage1 >= startPage1) {
                    appendPageRangeChunks(
                        target = chunks,
                        startPage1 = startPage1,
                        endPage1 = endPage1,
                        baseTitle = title.trim(),
                        pageTexts = pageTexts,
                        maxChunkWords = maxChunkWords,
                        nextIndex = { chunkIndex++ }
                    )
                }
            }
        } else {
            appendPageRangeChunks(
                target = chunks,
                startPage1 = 1,
                endPage1 = pageTexts.size,
                baseTitle = "قسم",
                pageTexts = pageTexts,
                maxChunkWords = maxChunkWords,
                nextIndex = { chunkIndex++ },
                autoLabel = true
            )
        }

        return chunks
    }

    private fun appendPageRangeChunks(
        target: MutableList<DocumentChunk>,
        startPage1: Int,
        endPage1: Int,
        baseTitle: String,
        pageTexts: List<String>,
        maxChunkWords: Int,
        nextIndex: () -> Int,
        autoLabel: Boolean = false
    ) {
        val builder = StringBuilder()
        var currentWords = 0
        var batchStart = startPage1
        var subCounter = 1

        fun flush(batchEnd: Int) {
            val content = builder.toString().trim()
            if (content.isNotBlank() && currentWords > 0) {
                val label = when {
                    autoLabel -> "صفحات $batchStart - $batchEnd"
                    batchStart == startPage1 && batchEnd == endPage1 -> baseTitle
                    else -> "$baseTitle (جزء $subCounter)"
                }
                target.add(
                    DocumentChunk(
                        index = nextIndex(),
                        title = label,
                        text = content,
                        wordCount = currentWords,
                        estimatedTokens = estimateTokens(content, currentWords),
                        startPage = batchStart,
                        endPage = batchEnd
                    )
                )
                subCounter++
            }
            builder.clear()
            currentWords = 0
        }

        for (p in startPage1..endPage1) {
            val txt = pageTexts.getOrNull(p - 1)?.trim().orEmpty()
            val pw = countWords(txt)
            if (currentWords > 0 && currentWords + pw > maxChunkWords) {
                flush(p - 1)
                batchStart = p
            }
            if (txt.isNotBlank()) {
                builder.appendLine("[صفحة $p]")
                builder.appendLine(txt)
                builder.appendLine()
                currentWords += pw
            }
            // If a single page itself is gigantic, split it
            if (pw > maxChunkWords * 1.3) {
                flush(p)
                batchStart = p + 1
            }
        }
        flush(endPage1)
    }

    fun splitByWords(text: String, maxWords: Int): List<String> {
        val paragraphs = text.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
        if (paragraphs.isEmpty()) return emptyList()

        val result = mutableListOf<String>()
        val current = StringBuilder()
        var currentCount = 0

        for (para in paragraphs) {
            val pw = countWords(para)
            if (pw > maxWords) {
                if (currentCount > 0) {
                    result.add(current.toString().trim())
                    current.clear()
                    currentCount = 0
                }
                val words = para.split(Regex("\\s+"))
                var idx = 0
                while (idx < words.size) {
                    val end = (idx + maxWords).coerceAtMost(words.size)
                    result.add(words.subList(idx, end).joinToString(" "))
                    idx = end
                }
            } else {
                if (currentCount + pw > maxWords && currentCount > 0) {
                    result.add(current.toString().trim())
                    current.clear()
                    currentCount = 0
                }
                if (current.isNotEmpty()) current.append("\n\n")
                current.append(para)
                currentCount += pw
            }
        }
        if (current.isNotBlank()) {
            result.add(current.toString().trim())
        }
        return result
    }

    fun normalizeText(raw: String): String {
        return raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace('\u00A0', ' ')
            .replace(Regex("[ \t]+"), " ")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun looksLikeSentence(line: String): Boolean {
        if (line.startsWith("#")) return false
        return line.endsWith(".") || line.endsWith("،") || line.endsWith("؟") || line.endsWith("!")
    }
}
