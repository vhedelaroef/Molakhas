package com.example.data.export

import com.example.data.local.FlashcardReviewEntity
import com.example.data.model.AiChatSourceRef
import com.example.data.model.BibliographyStyle
import com.example.data.model.FlashcardItem
import java.util.concurrent.TimeUnit

data class Sm2Update(
    val easeFactor: Float,
    val intervalDays: Int,
    val repetitions: Int,
    val nextReviewAtMillis: Long
)

/**
 * Simplified SM-2 spaced repetition algorithm.
 * quality: 1 = Again, 3 = Hard, 4 = Good, 5 = Easy.
 */
object SpacedRepetitionMath {
    fun computeNext(
        easeFactor: Float,
        intervalDays: Int,
        repetitions: Int,
        quality: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Sm2Update {
        val q = quality.coerceIn(0, 5)
        if (q < 3) {
            return Sm2Update(
                easeFactor = (easeFactor - 0.2f).coerceAtLeast(1.3f),
                intervalDays = 0,
                repetitions = 0,
                nextReviewAtMillis = nowMillis + TimeUnit.MINUTES.toMillis(10)
            )
        }
        val nextReps = repetitions + 1
        val nextInterval = when {
            nextReps == 1 -> if (q == 5) 3 else 1
            nextReps == 2 -> if (q == 3) 3 else if (q == 5) 8 else 6
            else -> {
                val mult = when (q) {
                    3 -> 1.2f
                    5 -> easeFactor * 1.3f
                    else -> easeFactor
                }
                (intervalDays.coerceAtLeast(1) * mult).toInt().coerceAtLeast(1)
            }
        }
        val diff = 5 - q
        val nextEase = (easeFactor + (0.1f - diff * (0.08f + diff * 0.02f))).coerceAtLeast(1.3f)
        return Sm2Update(
            easeFactor = nextEase,
            intervalDays = nextInterval,
            repetitions = nextReps,
            nextReviewAtMillis = nowMillis + TimeUnit.DAYS.toMillis(nextInterval.toLong())
        )
    }

    fun computeNext(entity: FlashcardReviewEntity, quality: Int, nowMillis: Long = System.currentTimeMillis()): Sm2Update =
        computeNext(
            easeFactor = entity.easeFactor,
            intervalDays = entity.intervalDays,
            repetitions = entity.repetitions,
            quality = quality,
            nowMillis = nowMillis
        )
}

/**
 * Exports flashcards to an Anki-compatible UTF-8 CSV (Front, Back, Tags).
 */
object AnkiExporter {
    fun toCsv(cards: List<FlashcardItem>, deckTag: String = "ArtificialSummarizer"): String {
        val safeTag = sanitizeTag(deckTag)
        val sb = StringBuilder()
        sb.appendLine("#separator:Comma")
        sb.appendLine("#html:false")
        sb.appendLine("#tags column:3")
        cards.forEach { card ->
            sb.append(csvEscape(card.front))
            sb.append(',')
            sb.append(csvEscape(card.back))
            sb.append(',')
            sb.appendLine(csvEscape(safeTag))
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val cleaned = value.replace("\r\n", "\n").replace("\r", "\n").trim()
        return if (cleaned.contains(',') || cleaned.contains('"') || cleaned.contains('\n')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    private fun sanitizeTag(tag: String): String =
        tag.trim().replace(Regex("\\s+"), "_").replace(Regex("[^\\p{L}\\p{N}_-]"), "").ifBlank { "StudyDeck" }
}

/**
 * Formats research/chat citations into APA, MLA, or IEEE bibliography entries.
 */
object BibliographyGenerator {
    fun format(sources: List<AiChatSourceRef>, style: BibliographyStyle): String {
        if (sources.isEmpty()) return ""
        return sources.mapIndexed { idx, src ->
            val title = src.title.trim().ifBlank { src.domain.ifBlank { "Untitled source" } }
            val site = src.domain.trim().ifBlank { extractHost(src.url) }
            val url = src.url.trim()
            when (style) {
                BibliographyStyle.APA ->
                    "$site. (n.d.). $title. $url"
                BibliographyStyle.MLA ->
                    "\"$title.\" $site, $url."
                BibliographyStyle.IEEE ->
                    "[${idx + 1}] \"$title,\" $site. [Online]. Available: $url"
            }
        }.joinToString("\n\n")
    }

    private fun extractHost(url: String): String =
        url.removePrefix("https://").removePrefix("http://").substringBefore("/").removePrefix("www.")
}
