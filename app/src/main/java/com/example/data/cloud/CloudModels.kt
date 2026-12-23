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
        /** Safe ceiling below Firestore's 1 MiB (1,048,576 bytes) per-document limit. */
        const val MAX_SAFE_DOCUMENT_BYTES = 920_000

        /**
         * Truncates [input] so its UTF-8 byte length is strictly <= [maxBytes],
         * never splitting multi-byte code points or UTF-16 surrogate pairs.
         */
        fun truncateUtf8Bytes(input: String, maxBytes: Int): String {
            if (maxBytes <= 0 || input.isEmpty()) return ""
            if (input.toByteArray(Charsets.UTF_8).size <= maxBytes) return input

            var byteCount = 0
            var index = 0
            while (index < input.length) {
                val cp = input.codePointAt(index)
                val cpBytes = when {
                    cp <= 0x7F -> 1
                    cp <= 0x7FF -> 2
                    cp <= 0xFFFF -> 3
                    else -> 4
                }
                if (byteCount + cpBytes > maxBytes) break
                byteCount += cpBytes
                index += Character.charCount(cp)
            }
            return input.substring(0, index)
        }

        /**
         * Conservative UTF-8 byte-size estimate matching Firestore's document size accounting
         * (key UTF-8 bytes + 1 + value bytes + 32-byte structural margin).
         */
        fun estimateDocumentUtf8Bytes(fields: Map<String, Any>): Int {
            var total = 64
            fields.forEach { (key, value) ->
                total += key.toByteArray(Charsets.UTF_8).size + 1
                total += when (value) {
                    is String -> value.toByteArray(Charsets.UTF_8).size + 1
                    is Long, is Int, is Double, is Float -> 8
                    is Boolean -> 1
                    else -> 16
                }
            }
            return total
        }

        fun deterministicCloudId(entity: SummaryEntity): String {
            if (entity.cloudId.isNotBlank()) return entity.cloudId
            val titleHash = Integer.toHexString(entity.documentTitle.hashCode())
            return "sum_${entity.createdAtMillis}_$titleHash"
        }

        private fun buildBoundedFields(entity: SummaryEntity): MutableMap<String, Any> {
            val baseFields = linkedMapOf<String, Any>(
                "documentTitle" to truncateUtf8Bytes(entity.documentTitle.trim(), 290).ifBlank { "Untitled Summary" },
                "formatLabel" to truncateUtf8Bytes(entity.formatLabel.trim(), 58).ifBlank { "TXT" },
                "scopeLabel" to truncateUtf8Bytes(entity.scopeLabel.trim(), 155),
                "styleName" to truncateUtf8Bytes(entity.styleName.trim(), 38).ifBlank { "BULLET_POINTS" },
                "lengthName" to truncateUtf8Bytes(entity.lengthName.trim(), 38).ifBlank { "MEDIUM" },
                "customInstructions" to truncateUtf8Bytes(entity.customInstructions, 3900),
                "providerLabel" to truncateUtf8Bytes(entity.providerLabel, 115),
                "modelName" to truncateUtf8Bytes(entity.modelName, 115),
                "markdownContent" to truncateUtf8Bytes(entity.markdownContent.trim(), 340_000).ifBlank { "-" },
                "sourceWords" to entity.sourceWords.coerceIn(0, 9_999_999).toLong(),
                "chunksProcessed" to entity.chunksProcessed.coerceIn(0, 4_999).toLong(),
                "usedMapReduce" to entity.usedMapReduce,
                "sourceContext" to truncateUtf8Bytes(entity.sourceContext, 64_000),
                "favorite" to entity.isFavorite
            )

            // Ensure overall document estimate stays comfortably below Firestore's 1 MiB limit.
            val currentSize = estimateDocumentUtf8Bytes(baseFields)
            if (currentSize > MAX_SAFE_DOCUMENT_BYTES) {
                val overflow = currentSize - MAX_SAFE_DOCUMENT_BYTES
                val currentCtx = baseFields["sourceContext"] as? String ?: ""
                val ctxBytes = currentCtx.toByteArray(Charsets.UTF_8).size
                val targetCtxBytes = (ctxBytes - overflow).coerceAtLeast(0)
                baseFields["sourceContext"] = truncateUtf8Bytes(currentCtx, targetCtxBytes)
            }
            return baseFields
        }

        fun toCreateMap(entity: SummaryEntity): Map<String, Any> =
            buildBoundedFields(entity).apply {
                put("createdAtMillis", entity.createdAtMillis.coerceAtLeast(0L))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

        fun toUpdateMap(entity: SummaryEntity): Map<String, Any> =
            buildBoundedFields(entity).apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
    }
}
