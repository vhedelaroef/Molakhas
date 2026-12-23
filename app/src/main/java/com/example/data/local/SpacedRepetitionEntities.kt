package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "flashcard_reviews")
data class FlashcardReviewEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val summaryKey: String,
    val front: String,
    val back: String,
    val easeFactor: Float = 2.5f,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val nextReviewAtMillis: Long = System.currentTimeMillis(),
    val lastRatedAtMillis: Long = 0L
)

@Dao
interface FlashcardReviewDao {
    @Query("SELECT * FROM flashcard_reviews ORDER BY nextReviewAtMillis ASC")
    fun observeAll(): Flow<List<FlashcardReviewEntity>>

    @Query("SELECT * FROM flashcard_reviews ORDER BY nextReviewAtMillis ASC")
    suspend fun getAllOnce(): List<FlashcardReviewEntity>

    @Query("SELECT * FROM flashcard_reviews WHERE summaryKey = :summaryKey ORDER BY id ASC")
    suspend fun getForSummary(summaryKey: String): List<FlashcardReviewEntity>

    @Query("SELECT * FROM flashcard_reviews WHERE nextReviewAtMillis <= :nowMillis ORDER BY nextReviewAtMillis ASC")
    fun observeDue(nowMillis: Long): Flow<List<FlashcardReviewEntity>>

    @Query("SELECT COUNT(*) FROM flashcard_reviews WHERE nextReviewAtMillis <= :nowMillis")
    fun observeDueCount(nowMillis: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FlashcardReviewEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<FlashcardReviewEntity>)

    @Query(
        """
        UPDATE flashcard_reviews
        SET easeFactor = :easeFactor,
            intervalDays = :intervalDays,
            repetitions = :repetitions,
            nextReviewAtMillis = :nextReviewAtMillis,
            lastRatedAtMillis = :lastRatedAtMillis
        WHERE id = :id
        """
    )
    suspend fun updateSchedule(
        id: Long,
        easeFactor: Float,
        intervalDays: Int,
        repetitions: Int,
        nextReviewAtMillis: Long,
        lastRatedAtMillis: Long
    )

    @Query("DELETE FROM flashcard_reviews WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Entity(tableName = "saved_prompts")
data class SavedPromptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val promptText: String,
    val category: String = "General",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface SavedPromptDao {
    @Query("SELECT * FROM saved_prompts ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<SavedPromptEntity>>

    @Query("SELECT * FROM saved_prompts ORDER BY createdAtMillis DESC")
    suspend fun getAllOnce(): List<SavedPromptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedPromptEntity): Long

    @Query("DELETE FROM saved_prompts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
