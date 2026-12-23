package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "summary_highlights")
data class HighlightNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val summaryKey: String,
    val excerpt: String,
    val note: String = "",
    val colorIndex: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface HighlightNoteDao {
    @Query("SELECT * FROM summary_highlights WHERE summaryKey = :summaryKey ORDER BY createdAtMillis DESC")
    fun observeForSummary(summaryKey: String): Flow<List<HighlightNoteEntity>>

    @Query("SELECT * FROM summary_highlights ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<HighlightNoteEntity>>

    @Query("SELECT * FROM summary_highlights ORDER BY createdAtMillis DESC")
    suspend fun getAllOnce(): List<HighlightNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: HighlightNoteEntity): Long

    @Query("DELETE FROM summary_highlights WHERE id = :id")
    suspend fun deleteById(id: Long)
}
