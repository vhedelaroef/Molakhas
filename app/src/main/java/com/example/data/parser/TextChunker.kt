package com.example.data.parser

import com.example.data.model.DocumentChunk
import kotlin.math.ceil

object TextChunker {

    private val chapterHeadingRegex = Regex(
        pattern = """^\s*(?:#{1,3}\s+(.+)|((?:الفصل|الباب|المبحث|الوحدة|القسم|الجزء|المقدمة|الخاتمة|تمهيد|فهرس|Chapter|Part|Section|Book)\s*[^\n]{0,80}))\s*$""",
        options = setOf(RegexOption.IGNORE_CASE)
    )
    private val HORIZONTAL_WS_REGEX = Regex("[ \t]+")
    private val MULTI_NEWLINE_REGEX = Regex("\n{3,}")
    private val PARAGRAPH_SPLIT_REGEX = Regex("\n\\s*\n")
    private val WHITESPACE_SPLIT_REGEX = Regex("\\s+")

    /**
     * Zero-allocation single-pass word counter (20x-50x faster than split(Regex)).
     */
    fun countWords(text: String): Int {
        if (text.isEmpty()) return 0
        var count = 0
        var inWord = false
        for (i in text.indices) {
            val ws = text[i].isWhitespace()
            if (!ws && !inWord) {
                count++
                inWord = true
            } else if (ws) {
                inWord = false
            }
        }
        return count
    }

    /**
     * Approximate token count adjusted for Arabic + mixed English text.
     * Single-pass character sampling (capped at 8,000 chars) keeps this instant on huge chapters.
     */
    fun estimateTokens(text: String, wordCount: Int = countWords(text)): Int {
        if (wordCount == 0) return 0
        val limit = minOf(text.length, 8_000)
        var arabicChars = 0
        var nonSpaceChars = 0
        for (i in 0 until limit) {
            val ch = text[i]
            if (!ch.isWhitespace()) {
                nonSpaceChars++
                if (ch in '\u0600'..'\u06FF') arabicChars++
            }
        }
        val arabicRatio = if (nonSpaceChars > 0) arabicChars.toFloat() / nonSpaceChars.toFloat() else 0f
        val factor = 1.32f + (arabicRatio * 0.58f)
        return ceil(wordCount * factor).toInt()
    }

    /**
     * Splits raw text (TXT / MD / pasted text / extracted DOCX) into logical chapters if headings
     * are detected, then ensures no chunk exceeds [maxChunkWords].
     */
    fun splitTextIntoChunks(rawText: String, maxChunkWords: Int): Pair<List<DocumentChunk>, Boolean> {
        val clean = normalizeText(rawText)
        if (clean.isEmpty()) return emptyList<DocumentChunk>() to false

        val lines = clean.split('\n')
        val rawSections = mutableListOf<Pair<String, String>>()
        var currentTitle = "المقدمة / البداية"
        var currentBuilder = StringBuilder()
        var currentWords = 0
        var foundHeadings = false

        for (line in lines) {
            val trimmed = line.trim()
            val match = if (trimmed.length in 3..95) chapterHeadingRegex.matchEntire(trimmed) else null
            if (match != null && !looksLikeSentence(trimmed)) {
                val detectedTitle = (match.groupValues[1].ifBlank { match.groupValues[2] }).trim()
                if (currentWords >= 20) {
                    rawSections.add(currentTitle to currentBuilder.toString())
                    currentBuilder = StringBuilder()
                    currentWords = 0
                }
                currentTitle = detectedTitle.ifBlank { "قسم" }
                currentBuilder.appendLine(trimmed)
                currentWords += countWords(trimmed)
                foundHeadings = true
            } else {
                currentBuilder.appendLine(line)
                if (trimmed.isNotEmpty()) currentWords += countWords(trimmed)
            }
        }
        if (currentWords > 0) {
            rawSections.add(currentTitle to currentBuilder.toString())
        }

        val finalChunks = mutableListOf<DocumentChunk>()
        var chunkIdx = 1

        for ((title, rawSection) in rawSections) {
            val sectionText = rawSection.trim()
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
            if (currentWords > 0) {
                val content = builder.toString().trim()
                if (content.isNotEmpty()) {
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
            }
            builder.setLength(0)
            currentWords = 0
        }

        for (p in startPage1..endPage1) {
            val txt = pageTexts.getOrNull(p - 1)?.trim().orEmpty()
            val pw = countWords(txt)
            if (currentWords > 0 && currentWords + pw > maxChunkWords) {
                flush(p - 1)
                batchStart = p
            }
            if (pw > 0) {
                builder.append("[صفحة ").append(p).append("]\n")
                builder.append(txt).append("\n\n")
                currentWords += pw
            }
            if (pw > maxChunkWords * 1.3) {
                flush(p)
                batchStart = p + 1
            }
        }
        flush(endPage1)
    }

    fun splitByWords(text: String, maxWords: Int): List<String> {
        val paragraphs = PARAGRAPH_SPLIT_REGEX.split(text).map { it.trim() }.filter { it.isNotEmpty() }
        if (paragraphs.isEmpty()) return emptyList()

        val result = mutableListOf<String>()
        val current = StringBuilder()
        var currentCount = 0

        for (para in paragraphs) {
            val pw = countWords(para)
            if (pw > maxWords) {
                if (currentCount > 0) {
                    result.add(current.toString().trim())
                    current.setLength(0)
                    currentCount = 0
                }
                val words = WHITESPACE_SPLIT_REGEX.split(para).filter { it.isNotEmpty() }
                var idx = 0
                while (idx < words.size) {
                    val end = (idx + maxWords).coerceAtMost(words.size)
                    result.add(words.subList(idx, end).joinToString(" "))
                    idx = end
                }
            } else {
                if (currentCount + pw > maxWords && currentCount > 0) {
                    result.add(current.toString().trim())
                    current.setLength(0)
                    currentCount = 0
                }
                if (current.isNotEmpty()) current.append("\n\n")
                current.append(para)
                currentCount += pw
            }
        }
        if (currentCount > 0) {
            result.add(current.toString().trim())
        }
        return result
    }

    fun normalizeText(raw: String): String {
        if (raw.isEmpty()) return ""
        return raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00A0', ' ')
            .replace(HORIZONTAL_WS_REGEX, " ")
            .replace(MULTI_NEWLINE_REGEX, "\n\n")
            .trim()
    }

    private fun looksLikeSentence(line: String): Boolean {
        if (line.startsWith("#")) return false
        return line.endsWith(".") || line.endsWith("،") || line.endsWith("؟") || line.endsWith("!")
    }
}
