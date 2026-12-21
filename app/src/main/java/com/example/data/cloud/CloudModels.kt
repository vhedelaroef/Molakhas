package com.example.data.cloud

import androidx.annotation.Keep
import com.example.data.local.SummaryEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSummary(
    @DocumentId val id: String = "",
    val documentTitle: String = "",
    val formatLabel: String = "",
    val scopeLabel: String = "",
    val styleName: String = "",
    val lengthName: String = "",
    val customInstructions: String = "",
    val providerLabel: String = "",
    val modelName: String = "",
    val markdownContent: String = "",
    val sourceWords: Long = 0L,
    val chunksProcessed: Long = 0L,
    val usedMapReduce: Boolean = false,
    val createdAtMillis: Long = 0L,
    val sourceContext: String = "",
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(existingLocalId: Long = 0L): SummaryEntity = SummaryEntity(
        id = existingLocalId,
        documentTitle = documentTitle.ifBlank { "Untitled" },
        formatLabel = formatLabel.ifBlank { "TXT" },
        scopeLabel = scopeLabel,
        styleName = styleName.ifBlank { "BULLET_POINTS" },
        lengthName = lengthName.ifBlank { "MEDIUM" },
        customInstructions = customInstructions,
        providerLabel = providerLabel,
        modelName = modelName,
        markdownContent = markdownContent,
        sourceWords = sourceWords.toInt().coerceAtLeast(0),
        chunksProcessed = chunksProcessed.toInt().coerceAtLeast(0),
        usedMapReduce = usedMapReduce,
        createdAtMillis = createdAtMillis.coerceAtLeast(0L),
        sourceContext = sourceContext,
        isFavorite = favorite,
        cloudId = id
    )

    companion object {
        fun deterministicCloudId(entity: SummaryEntity): String {
            if (entity.cloudId.isNotBlank()) return entity.cloudId
            val titleHash = Integer.toHexString(entity.documentTitle.hashCode())
            return "sum_${entity.createdAtMillis}_$titleHash"
        }

        fun toCreateMap(entity: SummaryEntity): Map<String, Any> = mapOf(
            "documentTitle" to entity.documentTitle.trim().take(290).ifBlank { "Untitled Summary" },
            "formatLabel" to entity.formatLabel.trim().take(58).ifBlank { "TXT" },
            "scopeLabel" to entity.scopeLabel.trim().take(155),
            "styleName" to entity.styleName.trim().take(38).ifBlank { "BULLET_POINTS" },
            "lengthName" to entity.lengthName.trim().take(38).ifBlank { "MEDIUM" },
            "customInstructions" to entity.customInstructions.take(3900),
            "providerLabel" to entity.providerLabel.take(115),
            "modelName" to entity.modelName.take(115),
            "markdownContent" to entity.markdownContent.trim().take(340_000).ifBlank { "-" },
            "sourceWords" to entity.sourceWords.coerceIn(0, 9_999_999).toLong(),
            "chunksProcessed" to entity.chunksProcessed.coerceIn(0, 4_999).toLong(),
            "usedMapReduce" to entity.usedMapReduce,
            "createdAtMillis" to entity.createdAtMillis.coerceAtLeast(0L),
            "sourceContext" to entity.sourceContext.take(64_000),
            "favorite" to entity.isFavorite,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(entity: SummaryEntity): Map<String, Any> = mapOf(
            "documentTitle" to entity.documentTitle.trim().take(290).ifBlank { "Untitled Summary" },
            "formatLabel" to entity.formatLabel.trim().take(58).ifBlank { "TXT" },
            "scopeLabel" to entity.scopeLabel.trim().take(155),
            "styleName" to entity.styleName.trim().take(38).ifBlank { "BULLET_POINTS" },
            "lengthName" to entity.lengthName.trim().take(38).ifBlank { "MEDIUM" },
            "customInstructions" to entity.customInstructions.take(3900),
            "providerLabel" to entity.providerLabel.take(115),
            "modelName" to entity.modelName.take(115),
            "markdownContent" to entity.markdownContent.trim().take(340_000).ifBlank { "-" },
            "sourceWords" to entity.sourceWords.coerceIn(0, 9_999_999).toLong(),
            "chunksProcessed" to entity.chunksProcessed.coerceIn(0, 4_999).toLong(),
            "usedMapReduce" to entity.usedMapReduce,
            "sourceContext" to entity.sourceContext.take(64_000),
            "favorite" to entity.isFavorite,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
