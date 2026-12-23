package com.example.data.local

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream

data class BackupImportReport(
    val summariesImported: Int,
    val chatsImported: Int,
    val highlightsImported: Int
)

/**
 * Fully offline JSON backup & restore for saved summaries (with folders/tags/notes),
 * reading highlights, and saved AI chat conversations (with sources & pin status).
 */
object LocalBackupManager {
    private const val BACKUP_FORMAT_VERSION = 1

    fun exportToStream(
        outputStream: OutputStream,
        summaries: List<SummaryEntity>,
        chats: List<AiChatSessionEntity>,
        highlights: List<HighlightNoteEntity>
    ) {
        val root = JSONObject()
            .put("app", "ArtificialSummarizer")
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

    suspend fun importFromStream(
        inputStream: InputStream,
        summaryDao: SummaryDao,
        chatRepo: AiChatHistoryRepository,
        highlightDao: HighlightNoteDao
    ): BackupImportReport {
        val raw = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(raw)

        val existingTitles = summaryDao.getAllOnce()
            .map { "${it.documentTitle}|${it.createdAtMillis}" }
            .toHashSet()
        val sumArr = root.optJSONArray("summaries") ?: JSONArray()
        val newSummaries = mutableListOf<SummaryEntity>()
        for (i in 0 until sumArr.length()) {
            val obj = sumArr.optJSONObject(i) ?: continue
            val title = obj.optString("documentTitle", "")
            val created = obj.optLong("createdAtMillis", System.currentTimeMillis())
            if (title.isBlank() || "$title|$created" in existingTitles) continue
            newSummaries.add(
                SummaryEntity(
                    id = 0L,
                    documentTitle = title,
                    formatLabel = obj.optString("formatLabel", ""),
                    scopeLabel = obj.optString("scopeLabel", ""),
                    styleName = obj.optString("styleName", "BULLET_POINTS"),
                    lengthName = obj.optString("lengthName", "MEDIUM"),
                    customInstructions = obj.optString("customInstructions", ""),
                    providerLabel = obj.optString("providerLabel", ""),
                    modelName = obj.optString("modelName", ""),
                    markdownContent = obj.optString("markdownContent", ""),
                    sourceWords = obj.optInt("sourceWords", 0),
                    chunksProcessed = obj.optInt("chunksProcessed", 1),
                    usedMapReduce = obj.optBoolean("usedMapReduce", false),
                    createdAtMillis = created,
                    sourceContext = obj.optString("sourceContext", ""),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    folder = obj.optString("folder", ""),
                    tags = obj.optString("tags", ""),
                    notes = obj.optString("notes", "")
                )
            )
        }
        if (newSummaries.isNotEmpty()) {
            summaryDao.insertAll(newSummaries)
        }

        val existingChatKeys = chatRepo.getAllOnce()
            .map { "${it.title}|${it.createdAtMillis}" }
            .toHashSet()
        val chatArr = root.optJSONArray("aiChats") ?: JSONArray()
        var chatsImported = 0
        for (i in 0 until chatArr.length()) {
            val obj = chatArr.optJSONObject(i) ?: continue
            val title = obj.optString("title", "AI Chat")
            val created = obj.optLong("createdAtMillis", System.currentTimeMillis())
            if ("$title|$created" in existingChatKeys) continue
            chatRepo.importSession(
                AiChatSessionEntity(
                    id = 0L,
                    title = title,
                    messagesJson = obj.optString("messagesJson", "[]"),
                    messageCount = obj.optInt("messageCount", 0),
                    webSearchEnabled = obj.optBoolean("webSearchEnabled", true),
                    verifiedOnly = obj.optBoolean("verifiedOnly", false),
                    createdAtMillis = created,
                    updatedAtMillis = obj.optLong("updatedAtMillis", created),
                    isPinned = obj.optBoolean("isPinned", false)
                )
            )
            chatsImported++
        }

        val existingHighlights = highlightDao.getAllOnce()
            .map { "${it.summaryKey}|${it.excerpt}" }
            .toHashSet()
        val hlArr = root.optJSONArray("highlights") ?: JSONArray()
        var highlightsImported = 0
        for (i in 0 until hlArr.length()) {
            val obj = hlArr.optJSONObject(i) ?: continue
            val key = obj.optString("summaryKey", "")
            val excerpt = obj.optString("excerpt", "")
            if (key.isBlank() || excerpt.isBlank() || "$key|$excerpt" in existingHighlights) continue
            highlightDao.insert(
                HighlightNoteEntity(
                    id = 0L,
                    summaryKey = key,
                    excerpt = excerpt,
                    note = obj.optString("note", ""),
                    colorIndex = obj.optInt("colorIndex", 0),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                )
            )
            highlightsImported++
        }

        return BackupImportReport(
            summariesImported = newSummaries.size,
            chatsImported = chatsImported,
            highlightsImported = highlightsImported
        )
    }
}
