package com.example.data.local

import androidx.room.withTransaction
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

data class BackupImportReport(
    val summariesImported: Int,
    val chatsImported: Int,
    val highlightsImported: Int
)

class BackupValidationException(message: String) : IllegalArgumentException(message)

/**
 * Fully offline JSON backup & restore for saved summaries (with folders/tags/notes),
 * reading highlights, and saved AI chat conversations (with sources & pin status).
 */
object LocalBackupManager {
    const val EXPECTED_APP_ID = "ArtificialSummarizer"
    const val MIN_SUPPORTED_VERSION = 1
    const val BACKUP_FORMAT_VERSION = 1
    const val MAX_BACKUP_BYTES = 25 * 1024 * 1024 // 25 MB safety ceiling

    private val ALLOWED_STYLE_NAMES = SummaryStyle.entries.map { it.name }.toSet()
    private val ALLOWED_LENGTH_NAMES = SummaryLength.entries.map { it.name }.toSet()

    fun exportToStream(
        outputStream: OutputStream,
        summaries: List<SummaryEntity>,
        chats: List<AiChatSessionEntity>,
        highlights: List<HighlightNoteEntity>
    ) {
        val root = JSONObject()
            .put("app", EXPECTED_APP_ID)
            .put("version", BACKUP_FORMAT_VERSION)
            .put("exportedAtMillis", System.currentTimeMillis())

        val sumArr = JSONArray()
        summaries.forEach { s ->
            sumArr.put(
                JSONObject()
                    .put("documentTitle", s.documentTitle)
                    .put("formatLabel", s.formatLabel)
                    .put("scopeLabel", s.scopeLabel)
                    .put("styleName", s.styleName)
                    .put("lengthName", s.lengthName)
                    .put("customInstructions", s.customInstructions)
                    .put("providerLabel", s.providerLabel)
                    .put("modelName", s.modelName)
                    .put("markdownContent", s.markdownContent)
                    .put("sourceWords", s.sourceWords)
                    .put("chunksProcessed", s.chunksProcessed)
                    .put("usedMapReduce", s.usedMapReduce)
                    .put("createdAtMillis", s.createdAtMillis)
                    .put("sourceContext", s.sourceContext)
                    .put("isFavorite", s.isFavorite)
                    .put("folder", s.folder)
                    .put("tags", s.tags)
                    .put("notes", s.notes)
                    .put("nickname", s.nickname)
                    .put("imageUri", if (s.imageUri.startsWith("https://", true) || s.imageUri.startsWith("http://", true)) s.imageUri else "")
                    .put("customLink", s.customLink)
            )
        }
        root.put("summaries", sumArr)

        val chatArr = JSONArray()
        chats.forEach { c ->
            chatArr.put(
                JSONObject()
                    .put("title", c.title)
                    .put("messagesJson", c.messagesJson)
                    .put("messageCount", c.messageCount)
                    .put("webSearchEnabled", c.webSearchEnabled)
                    .put("verifiedOnly", c.verifiedOnly)
                    .put("createdAtMillis", c.createdAtMillis)
                    .put("updatedAtMillis", c.updatedAtMillis)
                    .put("isPinned", c.isPinned)
            )
        }
        root.put("aiChats", chatArr)

        val hlArr = JSONArray()
        highlights.forEach { h ->
            hlArr.put(
                JSONObject()
                    .put("summaryKey", h.summaryKey)
                    .put("excerpt", h.excerpt)
                    .put("note", h.note)
                    .put("colorIndex", h.colorIndex)
                    .put("createdAtMillis", h.createdAtMillis)
            )
        }
        root.put("highlights", hlArr)

        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(root.toString(2))
        }
    }

    /**
     * Validates and atomically imports a backup JSON stream inside a single Room database transaction.
     * Any validation failure or SQL error rolls back the entire import so no partial data is persisted.
     */
    suspend fun importFromStream(
        inputStream: InputStream,
        database: MulakhisDatabase,
        maxBackupBytes: Int = MAX_BACKUP_BYTES
    ): BackupImportReport {
        val raw = readBoundedUtf8(inputStream, maxBackupBytes)
        val parsed = parseAndValidateBackup(raw)
        val summaryDao = database.summaryDao()
        val chatRepo = AiChatHistoryRepository(database.aiChatSessionDao())
        val highlightDao = database.highlightNoteDao()

        return database.withTransaction {
            importValidatedIntoDaos(parsed, summaryDao, chatRepo, highlightDao)
        }
    }

    suspend fun importFromStream(
        inputStream: InputStream,
        summaryDao: SummaryDao,
        chatRepo: AiChatHistoryRepository,
        highlightDao: HighlightNoteDao,
        maxBackupBytes: Int = MAX_BACKUP_BYTES
    ): BackupImportReport {
        val raw = readBoundedUtf8(inputStream, maxBackupBytes)
        val parsed = parseAndValidateBackup(raw)
        return importValidatedIntoDaos(parsed, summaryDao, chatRepo, highlightDao)
    }

    internal fun readBoundedUtf8(inputStream: InputStream, maxBytes: Int = MAX_BACKUP_BYTES): String {
        val buffer = ByteArray(16 * 1024)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw BackupValidationException("Backup file exceeds maximum safe size limit (${maxBytes / (1024 * 1024)} MB).")
            }
            out.write(buffer, 0, read)
        }
        if (total == 0) {
            throw BackupValidationException("Backup file is empty.")
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private data class ParsedBackupPayload(
        val summaries: List<SummaryEntity>,
        val chats: List<AiChatSessionEntity>,
        val highlights: List<HighlightNoteEntity>
    )

    private fun parseAndValidateBackup(raw: String): ParsedBackupPayload {
        val root = try {
            JSONObject(raw)
        } catch (e: JSONException) {
            throw BackupValidationException("Corrupted backup JSON: ${e.message}")
        }

        val appId = root.optString("app", "")
        if (appId != EXPECTED_APP_ID) {
            throw BackupValidationException("Unrecognized backup file header (expected app='$EXPECTED_APP_ID').")
        }
        if (!root.has("version") || root.isNull("version")) {
            throw BackupValidationException("Missing backup format version.")
        }
        val version = root.optInt("version", -1)
        if (version < MIN_SUPPORTED_VERSION || version > BACKUP_FORMAT_VERSION) {
            throw BackupValidationException("Unsupported backup version: $version (supported: $MIN_SUPPORTED_VERSION..$BACKUP_FORMAT_VERSION).")
        }

        val hasAnySection = root.has("summaries") || root.has("aiChats") || root.has("highlights")
        if (!hasAnySection) {
            throw BackupValidationException("Backup file contains no recognizable data sections.")
        }

        val sumArr = requireOptionalArray(root, "summaries")
        val chatArr = requireOptionalArray(root, "aiChats")
        val hlArr = requireOptionalArray(root, "highlights")

        val nowFallback = System.currentTimeMillis()
        val parsedSummaries = mutableListOf<SummaryEntity>()
        val seenSummaryKeys = HashSet<String>()
        for (i in 0 until sumArr.length()) {
            val obj = sumArr.optJSONObject(i)
                ?: throw BackupValidationException("Invalid summary entry at index $i.")
            val title = obj.optString("documentTitle", "").trim()
            if (title.isBlank()) continue
            val created = obj.optLong("createdAtMillis", nowFallback).coerceAtLeast(0L)
            val dedupeKey = "$title|$created"
            if (!seenSummaryKeys.add(dedupeKey)) continue

            val rawStyle = obj.optString("styleName", SummaryStyle.BULLET_POINTS.name)
            val safeStyle = if (rawStyle in ALLOWED_STYLE_NAMES) rawStyle else SummaryStyle.BULLET_POINTS.name
            val rawLength = obj.optString("lengthName", SummaryLength.MEDIUM.name)
            val safeLength = if (rawLength in ALLOWED_LENGTH_NAMES) rawLength else SummaryLength.MEDIUM.name

            parsedSummaries.add(
                SummaryEntity(
                    id = 0L,
                    documentTitle = title.take(500),
                    formatLabel = obj.optString("formatLabel", "").take(64),
                    scopeLabel = obj.optString("scopeLabel", "").take(200),
                    styleName = safeStyle,
                    lengthName = safeLength,
                    customInstructions = obj.optString("customInstructions", "").take(8000),
                    providerLabel = obj.optString("providerLabel", "").take(128),
                    modelName = obj.optString("modelName", "").take(128),
                    markdownContent = obj.optString("markdownContent", ""),
                    sourceWords = obj.optInt("sourceWords", 0).coerceAtLeast(0),
                    chunksProcessed = obj.optInt("chunksProcessed", 1).coerceAtLeast(0),
                    usedMapReduce = obj.optBoolean("usedMapReduce", false),
                    createdAtMillis = created,
                    sourceContext = obj.optString("sourceContext", ""),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    folder = obj.optString("folder", "").take(120),
                    tags = obj.optString("tags", "").take(500),
                    notes = obj.optString("notes", "").take(10_000),
                    nickname = obj.optString("nickname", "").take(80),
                    imageUri = obj.optString("imageUri", "").take(600).let { raw ->
                        if (raw.startsWith("https://", true) || raw.startsWith("http://", true)) raw else ""
                    },
                    customLink = obj.optString("customLink", "").take(600).let { raw ->
                        if (raw.startsWith("https://", true) || raw.startsWith("http://", true)) raw else ""
                    }
                )
            )
        }

        val parsedChats = mutableListOf<AiChatSessionEntity>()
        val seenChatKeys = HashSet<String>()
        for (i in 0 until chatArr.length()) {
            val obj = chatArr.optJSONObject(i)
                ?: throw BackupValidationException("Invalid chat entry at index $i.")
            val title = obj.optString("title", "AI Chat").trim().ifBlank { "AI Chat" }.take(200)
            val created = obj.optLong("createdAtMillis", nowFallback).coerceAtLeast(0L)
            val dedupeKey = "$title|$created"
            if (!seenChatKeys.add(dedupeKey)) continue

            val messagesJson = obj.optString("messagesJson", "[]")
            val parsedArray = try {
                JSONArray(messagesJson)
            } catch (e: JSONException) {
                throw BackupValidationException("Invalid chat messages JSON at index $i: ${e.message}")
            }

            parsedChats.add(
                AiChatSessionEntity(
                    id = 0L,
                    title = title,
                    messagesJson = messagesJson,
                    messageCount = obj.optInt("messageCount", parsedArray.length()).coerceAtLeast(0),
                    webSearchEnabled = obj.optBoolean("webSearchEnabled", true),
                    verifiedOnly = obj.optBoolean("verifiedOnly", false),
                    createdAtMillis = created,
                    updatedAtMillis = obj.optLong("updatedAtMillis", created).coerceAtLeast(created),
                    isPinned = obj.optBoolean("isPinned", false)
                )
            )
        }

        val parsedHighlights = mutableListOf<HighlightNoteEntity>()
        val seenHighlightKeys = HashSet<String>()
        for (i in 0 until hlArr.length()) {
            val obj = hlArr.optJSONObject(i)
                ?: throw BackupValidationException("Invalid highlight entry at index $i.")
            val key = obj.optString("summaryKey", "").trim()
            val excerpt = obj.optString("excerpt", "").trim()
            if (key.isBlank() || excerpt.isBlank()) continue
            val dedupeKey = "$key|$excerpt"
            if (!seenHighlightKeys.add(dedupeKey)) continue

            parsedHighlights.add(
                HighlightNoteEntity(
                    id = 0L,
                    summaryKey = key.take(500),
                    excerpt = excerpt.take(10_000),
                    note = obj.optString("note", "").take(10_000),
                    colorIndex = obj.optInt("colorIndex", 0).coerceIn(0, 10),
                    createdAtMillis = obj.optLong("createdAtMillis", nowFallback).coerceAtLeast(0L)
                )
            )
        }

        return ParsedBackupPayload(
            summaries = parsedSummaries,
            chats = parsedChats,
            highlights = parsedHighlights
        )
    }

    private fun requireOptionalArray(root: JSONObject, key: String): JSONArray {
        if (!root.has(key) || root.isNull(key)) return JSONArray()
        return root.optJSONArray(key)
            ?: throw BackupValidationException("Expected JSON array for field '$key'.")
    }

    private suspend fun importValidatedIntoDaos(
        payload: ParsedBackupPayload,
        summaryDao: SummaryDao,
        chatRepo: AiChatHistoryRepository,
        highlightDao: HighlightNoteDao
    ): BackupImportReport {
        val existingTitles = summaryDao.getAllOnce()
            .map { "${it.documentTitle}|${it.createdAtMillis}" }
            .toHashSet()
        val newSummaries = mutableListOf<SummaryEntity>()
        for (summary in payload.summaries) {
            val key = "${summary.documentTitle}|${summary.createdAtMillis}"
            if (existingTitles.add(key)) {
                newSummaries.add(summary)
            }
        }
        if (newSummaries.isNotEmpty()) {
            summaryDao.insertAll(newSummaries)
        }

        val existingChatKeys = chatRepo.getAllOnce()
            .map { "${it.title}|${it.createdAtMillis}" }
            .toHashSet()
        var chatsImported = 0
        for (chat in payload.chats) {
            val key = "${chat.title}|${chat.createdAtMillis}"
            if (existingChatKeys.add(key)) {
                chatRepo.importSession(chat)
                chatsImported++
            }
        }

        val existingHighlights = highlightDao.getAllOnce()
            .map { "${it.summaryKey}|${it.excerpt}" }
            .toHashSet()
        var highlightsImported = 0
        for (highlight in payload.highlights) {
            val key = "${highlight.summaryKey}|${highlight.excerpt}"
            if (existingHighlights.add(key)) {
                highlightDao.insert(highlight)
                highlightsImported++
            }
        }

        return BackupImportReport(
            summariesImported = newSummaries.size,
            chatsImported = chatsImported,
            highlightsImported = highlightsImported
        )
    }
}
