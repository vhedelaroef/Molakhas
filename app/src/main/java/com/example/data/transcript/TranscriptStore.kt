package com.example.data.transcript

import android.content.Context
import com.example.data.model.LoadedTranscript
import com.example.data.model.TranscriptChunk
import com.example.data.model.TranscriptChunkMeta
import com.example.data.model.TranscriptMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter

/**
 * Persists full extracted book/source texts ("transcripts") as plain files:
 *   filesDir/transcripts/<id>.txt   (chunk-sentinel delimited body)
 *   filesDir/transcripts/<id>.meta  (single-line key=value metadata)
 *
 * Keeping transcripts OUT of the Room `summaries` table is deliberate: the
 * Library list query (`SELECT *`) must stay light even with multi-MB books.
 * Summary-linked transcripts use the deterministic id `summary_<summaryId>`.
 */
object TranscriptStore {

    private const val DIR_NAME = "transcripts"
    private const val SENTINEL_PREFIX = "\u0001\u0001MULAKHIS_CHUNK\u0001"
    private const val META_HEADER = "MULAKHIS_TRANSCRIPT_META_V1"

    // ------------------------------------------------------------------ ids

    fun summaryIdFor(summaryId: Long): String = "summary_$summaryId"

    fun standaloneId(): String = "standalone_${System.currentTimeMillis()}"

    private fun dir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    private fun bodyFile(context: Context, id: String): File = File(dir(context), "$id.txt")

    private fun metaFile(context: Context, id: String): File = File(dir(context), "$id.meta")

    // ------------------------------------------------------------ pure utils

    fun sanitizeSingleLine(raw: String, maxLength: Int = 240): String =
        raw.replace('\n', ' ').replace('\r', ' ').trim().take(maxLength)

    /** Allocation-free word counter (scans once, no split lists). */
    fun countWords(text: String): Int {
        var count = 0
        var inWord = false
        for (ch in text) {
            if (ch.isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                count++
            }
        }
        return count
    }

    fun serializeChunks(chunks: List<TranscriptChunk>): String = buildString {
        for (chunk in chunks) {
            append(SENTINEL_PREFIX)
            append(sanitizeSingleLine(chunk.title, maxLength = 200))
            append('\n')
            append(chunk.text.trimEnd())
            append('\n')
        }
    }

    fun parseSerialized(body: String): List<TranscriptChunk> {
        if (body.isBlank()) return emptyList()
        val chunks = mutableListOf<TranscriptChunk>()
        var currentTitle = ""
        val currentBody = StringBuilder()
        var started = false

        fun flush() {
            if (started) {
                chunks.add(TranscriptChunk(title = currentTitle, text = currentBody.toString().trim()))
            }
        }

        for (rawLine in body.lineSequence()) {
            if (rawLine.startsWith(SENTINEL_PREFIX)) {
                flush()
                started = true
                currentTitle = rawLine.removePrefix(SENTINEL_PREFIX).trim()
                currentBody.setLength(0)
            } else {
                if (!started) {
                    // Any preamble before the first sentinel becomes an unnamed chunk.
                    started = true
                    currentTitle = ""
                }
                currentBody.append(rawLine).append('\n')
            }
        }
        flush()
        return chunks.filter { it.text.isNotBlank() || it.title.isNotBlank() }
    }

    // --------------------------------------------------------------- writing

    suspend fun save(
        context: Context,
        id: String,
        title: String,
        sourceLabel: String,
        chunks: List<TranscriptChunk>,
        linkedSummaryId: Long? = null,
        createdAtMillis: Long = System.currentTimeMillis()
    ): TranscriptMeta = withContext(Dispatchers.IO) {
        val cleanChunks = chunks
            .map { TranscriptChunk(sanitizeSingleLine(it.title, 200), it.text.trim()) }
            .filter { it.text.isNotBlank() }
        val chunkMetas = cleanChunks.map { chunk ->
            TranscriptChunkMeta(
                title = chunk.title,
                wordCount = countWords(chunk.text),
                charCount = chunk.text.length
            )
        }
        val meta = TranscriptMeta(
            id = id,
            title = sanitizeSingleLine(title).ifBlank { "Transcript" },
            sourceLabel = sanitizeSingleLine(sourceLabel),
            createdAtMillis = createdAtMillis,
            wordCount = chunkMetas.sumOf { it.wordCount },
            charCount = chunkMetas.sumOf { it.charCount },
            chunks = chunkMetas,
            linkedSummaryId = linkedSummaryId,
            isLegacyLimited = false
        )

        BufferedWriter(OutputStreamWriter(FileOutputStream(bodyFile(context, id)), Charsets.UTF_8)).use { writer ->
            for (chunk in cleanChunks) {
                writer.write(SENTINEL_PREFIX)
                writer.write(chunk.title)
                writer.write("\n")
                writer.write(chunk.text)
                writer.write("\n")
            }
        }
        writeMetaFile(context, meta)
        meta
    }

    private fun writeMetaFile(context: Context, meta: TranscriptMeta) {
        BufferedWriter(OutputStreamWriter(FileOutputStream(metaFile(context, meta.id)), Charsets.UTF_8)).use { w ->
            w.write(META_HEADER); w.newLine()
            w.write("id=${meta.id}"); w.newLine()
            w.write("title=${meta.title}"); w.newLine()
            w.write("source=${meta.sourceLabel}"); w.newLine()
            w.write("created=${meta.createdAtMillis}"); w.newLine()
            w.write("words=${meta.wordCount}"); w.newLine()
            w.write("chars=${meta.charCount}"); w.newLine()
            w.write("linked=${meta.linkedSummaryId?.toString() ?: ""}"); w.newLine()
            w.write("legacy=${if (meta.isLegacyLimited) "1" else "0"}"); w.newLine()
            for (chunk in meta.chunks) {
                w.write("chunk=${chunk.wordCount}\t${chunk.charCount}\t${sanitizeSingleLine(chunk.title, 200)}")
                w.newLine()
            }
        }
    }

    // --------------------------------------------------------------- reading

    suspend fun loadMeta(context: Context, id: String): TranscriptMeta? =
        withContext(Dispatchers.IO) { readMeta(context, id) }

    suspend fun load(context: Context, id: String): LoadedTranscript? =
        withContext(Dispatchers.IO) {
            val meta = readMeta(context, id) ?: return@withContext null
            val bodyFile = bodyFile(context, id)
            if (!bodyFile.exists()) return@withContext null
            val body = BufferedReader(InputStreamReader(FileInputStream(bodyFile), Charsets.UTF_8)).use { it.readText() }
            val chunks = parseSerialized(body)
            if (chunks.isEmpty()) return@withContext null
            LoadedTranscript(meta = meta, chunks = chunks)
        }

    suspend fun loadForSummary(context: Context, summaryId: Long): LoadedTranscript? =
        load(context, summaryIdFor(summaryId))

    suspend fun metaForSummary(context: Context, summaryId: Long): TranscriptMeta? =
        loadMeta(context, summaryIdFor(summaryId))

    suspend fun hasForSummary(context: Context, summaryId: Long): Boolean =
        metaForSummary(context, summaryId) != null

    suspend fun delete(context: Context, id: String): Boolean =
        withContext(Dispatchers.IO) {
            val a = runCatching { bodyFile(context, id).delete() }.getOrDefault(false)
            val b = runCatching { metaFile(context, id).delete() }.getOrDefault(false)
            a || b
        }

    private fun readMeta(context: Context, id: String): TranscriptMeta? {
        val file = metaFile(context, id)
        if (!file.exists()) return null
        return runCatching {
            val fields = mutableMapOf<String, String>()
            val chunkMetas = mutableListOf<TranscriptChunkMeta>()
            BufferedReader(InputStreamReader(FileInputStream(file), Charsets.UTF_8)).useLines { lines ->
                for (line in lines) {
                    when {
                        line == META_HEADER -> Unit
                        line.startsWith("chunk=") -> {
                            val rest = line.removePrefix("chunk=")
                            val parts = rest.split('\t', limit = 3)
                            if (parts.size == 3) {
                                chunkMetas.add(
                                    TranscriptChunkMeta(
                                        title = parts[2],
                                        wordCount = parts[0].toIntOrNull() ?: 0,
                                        charCount = parts[1].toIntOrNull() ?: 0
                                    )
                                )
                            }
                        }
                        line.contains('=') -> {
                            val idx = line.indexOf('=')
                            fields[line.substring(0, idx)] = line.substring(idx + 1)
                        }
                    }
                }
            }
            TranscriptMeta(
                id = fields["id"] ?: id,
                title = fields["title"] ?: "Transcript",
                sourceLabel = fields["source"].orEmpty(),
                createdAtMillis = fields["created"]?.toLongOrNull() ?: 0L,
                wordCount = fields["words"]?.toIntOrNull() ?: chunkMetas.sumOf { it.wordCount },
                charCount = fields["chars"]?.toIntOrNull() ?: chunkMetas.sumOf { it.charCount },
                chunks = chunkMetas,
                linkedSummaryId = fields["linked"]?.toLongOrNull(),
                isLegacyLimited = fields["legacy"] == "1"
            )
        }.getOrNull()
    }

    // ---------------------------------------------------- legacy (pre-feature)

    /**
     * Builds an in-memory transcript from a legacy bounded `sourceContext`.
     * Such text may be truncated (100k char cap) or, for large Map-Reduce
     * books, contain reduced intermediate summaries instead of the original.
     */
    fun legacyFromSourceContext(
        title: String,
        sourceLabel: String,
        sourceContext: String,
        createdAtMillis: Long = 0L
    ): LoadedTranscript? {
        val clean = sourceContext.trim()
        if (clean.isBlank()) return null
        val chunk = TranscriptChunk(title = "النص المرجعي المستخرج", text = clean)
        val meta = TranscriptMeta(
            id = "legacy",
            title = sanitizeSingleLine(title).ifBlank { "Transcript" },
            sourceLabel = sanitizeSingleLine(sourceLabel),
            createdAtMillis = createdAtMillis,
            wordCount = countWords(clean),
            charCount = clean.length,
            chunks = listOf(
                TranscriptChunkMeta(
                    title = chunk.title,
                    wordCount = countWords(clean),
                    charCount = clean.length
                )
            ),
            linkedSummaryId = null,
            isLegacyLimited = true
        )
        return LoadedTranscript(meta = meta, chunks = listOf(chunk))
    }
}
