package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SummaryDao {
    @Query("SELECT * FROM summaries WHERE deletedAtMillis IS NULL ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<SummaryEntity>>

    @Query("SELECT * FROM summaries WHERE deletedAtMillis IS NULL ORDER BY createdAtMillis DESC")
    suspend fun getAllOnce(): List<SummaryEntity>

    @Query("SELECT * FROM summaries WHERE deletedAtMillis IS NOT NULL ORDER BY deletedAtMillis DESC")
    fun observeTrash(): Flow<List<SummaryEntity>>

    @Query("SELECT * FROM summaries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SummaryEntity?

    @Query("SELECT * FROM summaries WHERE cloudId = :cloudId LIMIT 1")
    suspend fun getByCloudId(cloudId: String): SummaryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SummaryEntity): Long

    @Delete
    suspend fun delete(entity: SummaryEntity)

    @Query("UPDATE summaries SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE summaries SET cloudId = :cloudId WHERE id = :id")
    suspend fun setCloudId(id: Long, cloudId: String)

    @Query("UPDATE summaries SET folder = :folder, tags = :tags WHERE id = :id")
    suspend fun updateOrganization(id: Long, folder: String, tags: String)

    @Query("UPDATE summaries SET notes = :notes WHERE id = :id")
    suspend fun updateNotes(id: Long, notes: String)

    @Query("UPDATE summaries SET documentTitle = :title, nickname = :nickname, imageUri = :imageUri, customLink = :customLink WHERE id = :id")
    suspend fun updateMetadata(
        id: Long,
        title: String,
        nickname: String,
        imageUri: String,
        customLink: String
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SummaryEntity>)

    @Query("UPDATE summaries SET deletedAtMillis = :deletedAtMillis WHERE id = :id")
    suspend fun moveToTrash(id: Long, deletedAtMillis: Long)

    @Query("UPDATE summaries SET deletedAtMillis = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: Long)

    @Query("DELETE FROM summaries WHERE deletedAtMillis IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM summaries WHERE deletedAtMillis IS NOT NULL AND deletedAtMillis < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("DELETE FROM summaries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM summaries WHERE cloudId = :cloudId")
    suspend fun deleteByCloudId(cloudId: String)
}
