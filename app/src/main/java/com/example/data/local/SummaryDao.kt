package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SummaryDao {
    @Query("SELECT * FROM summaries ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<SummaryEntity>>

    @Query("SELECT * FROM summaries ORDER BY createdAtMillis DESC")
    suspend fun getAllOnce(): List<SummaryEntity>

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

    @Query("DELETE FROM summaries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM summaries WHERE cloudId = :cloudId")
    suspend fun deleteByCloudId(cloudId: String)
}
