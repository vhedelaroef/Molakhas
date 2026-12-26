package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "summaries")
data class SummaryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val documentTitle: String,
    val formatLabel: String,
    val scopeLabel: String,
    val styleName: String,
    val lengthName: String,
    val customInstructions: String,
    val providerLabel: String,
    val modelName: String,
    val markdownContent: String,
    val sourceWords: Int,
    val chunksProcessed: Int,
    val usedMapReduce: Boolean,
    val createdAtMillis: Long,
    val sourceContext: String = "",
    val isFavorite: Boolean = false,
    val cloudId: String = "",
    val folder: String = "",
    val tags: String = "",
    val notes: String = "",
    val nickname: String = "",
    val imageUri: String = "",
    val customLink: String = "",
    val deletedAtMillis: Long? = null
)
