package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.example.data.model.AiChatMessage
import com.example.data.model.AiChatSourceRef
import com.example.data.model.SourceTrustTier
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "ai_chat_sessions")
data class AiChatSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val messagesJson: String,
    val messageCount: Int,
    val webSearchEnabled: Boolean = true,
    val verifiedOnly: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
    val deletedAtMillis: Long? = null
)

@Dao
interface AiChatSessionDao {
    @Query("SELECT * FROM ai_chat_sessions WHERE deletedAtMillis IS NULL ORDER BY isPinned DESC, updatedAtMillis DESC")
    fun observeAll(): Flow<List<AiChatSessionEntity>>

    @Query("SELECT * FROM ai_chat_sessions WHERE deletedAtMillis IS NULL ORDER BY isPinned DESC, updatedAtMillis DESC")
    suspend fun getAllOnce(): List<AiChatSessionEntity>

    @Query("SELECT * FROM ai_chat_sessions WHERE deletedAtMillis IS NOT NULL ORDER BY deletedAtMillis DESC")
    fun observeTrash(): Flow<List<AiChatSessionEntity>>

    @Query("SELECT * FROM ai_chat_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AiChatSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: AiChatSessionEntity): Long

    @Query("UPDATE ai_chat_sessions SET isPinned = :isPinned WHERE id = :id")
    suspend fun setPinned(id: Long, isPinned: Boolean)

    @Query("UPDATE ai_chat_sessions SET title = :title WHERE id = :id")
    suspend fun rename(id: Long, title: String)

    @Query("UPDATE ai_chat_sessions SET deletedAtMillis = :deletedAtMillis WHERE id = :id")
    suspend fun moveToTrash(id: Long, deletedAtMillis: Long)

    @Query("UPDATE ai_chat_sessions SET deletedAtMillis = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: Long)

    @Query("DELETE FROM ai_chat_sessions WHERE deletedAtMillis IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM ai_chat_sessions WHERE deletedAtMillis IS NOT NULL AND deletedAtMillis < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("DELETE FROM ai_chat_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM ai_chat_sessions WHERE deletedAtMillis IS NULL")
    suspend fun deleteAll()
}

class AiChatHistoryRepository(private val dao: AiChatSessionDao) {
    val sessions: Flow<List<AiChatSessionEntity>> = dao.observeAll()
    val trashedSessions: Flow<List<AiChatSessionEntity>> = dao.observeTrash()

    suspend fun getAllOnce(): List<AiChatSessionEntity> = dao.getAllOnce()

    suspend fun saveSession(
        existingId: Long?,
        messages: List<AiChatMessage>,
        webSearchEnabled: Boolean,
        verifiedOnly: Boolean
    ): Long {
        if (messages.isEmpty()) return existingId ?: 0L
        val now = System.currentTimeMillis()
        val existing = if (existingId != null && existingId > 0L) dao.getById(existingId) else null
        val firstUser = messages.firstOrNull { it.isUser && it.text.isNotBlank() }?.text?.trim().orEmpty()
        val autoTitle = firstUser.replace(Regex("\\s+"), " ").take(64).ifBlank { "AI Chat" }
        val entity = AiChatSessionEntity(
            id = existing?.id ?: (existingId ?: 0L),
            title = existing?.title?.ifBlank { autoTitle } ?: autoTitle,
            messagesJson = AiChatSerializer.encode(messages),
            messageCount = messages.size,
            webSearchEnabled = webSearchEnabled,
            verifiedOnly = verifiedOnly,
            createdAtMillis = existing?.createdAtMillis ?: (messages.firstOrNull()?.timestampMillis ?: now),
            updatedAtMillis = now,
            isPinned = existing?.isPinned ?: false
        )
        return dao.upsert(entity)
    }

    suspend fun setPinned(id: Long, isPinned: Boolean) = dao.setPinned(id, isPinned)

    suspend fun renameSession(id: Long, newTitle: String) {
        val clean = newTitle.trim().take(80)
        if (clean.isNotEmpty()) dao.rename(id, clean)
    }

    suspend fun importSession(session: AiChatSessionEntity): Long = dao.upsert(session.copy(id = 0L))

    suspend fun deleteSession(id: Long) = dao.deleteById(id)

    suspend fun moveToTrash(id: Long) = dao.moveToTrash(id, System.currentTimeMillis())

    suspend fun restoreFromTrash(id: Long) = dao.restoreFromTrash(id)

    suspend fun emptyTrash() = dao.emptyTrash()

    suspend fun purgeExpiredTrash(cutoffMillis: Long) = dao.purgeExpiredTrash(cutoffMillis)

    suspend fun clearAll() = dao.deleteAll()
}

object AiChatSerializer {
    fun encode(messages: List<AiChatMessage>): String {
        val arr = JSONArray()
        messages.forEach { msg ->
            val obj = JSONObject()
                .put("id", msg.id)
                .put("isUser", msg.isUser)
                .put("text", msg.text)
                .put("ts", msg.timestampMillis)
                .put("err", msg.isError)
                .put("web", msg.usedWebSearch)
                .put("ms", msg.responseTimeMs)
                .put("mode", msg.modeTag)
            if (msg.sources.isNotEmpty()) {
                val srcArr = JSONArray()
                msg.sources.forEach { s ->
                    srcArr.put(
                        JSONObject()
                            .put("idx", s.index)
                            .put("title", s.title)
                            .put("url", s.url)
                            .put("domain", s.domain)
                            .put("snippet", s.snippet)
                            .put("tier", s.trustTier.name)
                    )
                }
                obj.put("sources", srcArr)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decode(json: String): List<AiChatMessage> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val sourcesArr = obj.optJSONArray("sources")
                    val sources = if (sourcesArr != null) {
                        buildList(sourcesArr.length()) {
                            for (j in 0 until sourcesArr.length()) {
                                val sObj = sourcesArr.optJSONObject(j) ?: continue
                                val tierName = sObj.optString("tier", SourceTrustTier.GENERAL_WEB.name)
                                val tier = runCatching { SourceTrustTier.valueOf(tierName) }
                                    .getOrDefault(SourceTrustTier.GENERAL_WEB)
                                add(
                                    AiChatSourceRef(
                                        index = sObj.optInt("idx", j + 1),
                                        title = sObj.optString("title", ""),
                                        url = sObj.optString("url", ""),
                                        domain = sObj.optString("domain", ""),
                                        snippet = sObj.optString("snippet", ""),
                                        trustTier = tier
                                    )
                                )
                            }
                        }
                    } else {
                        emptyList()
                    }
                    add(
                        AiChatMessage(
                            id = obj.optString("id", "m_$i"),
                            isUser = obj.optBoolean("isUser", false),
                            text = obj.optString("text", ""),
                            timestampMillis = obj.optLong("ts", 0L),
                            isError = obj.optBoolean("err", false),
                            usedWebSearch = obj.optBoolean("web", false),
                            sources = sources,
                            responseTimeMs = obj.optLong("ms", 0L),
                            modeTag = obj.optString("mode", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
