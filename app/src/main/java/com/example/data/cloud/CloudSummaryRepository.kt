package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.local.SummaryEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

sealed interface CloudSyncState {
    data object Idle : CloudSyncState
    data object Syncing : CloudSyncState
    data class Synced(val count: Int, val lastSyncedAtMillis: Long) : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

class CloudSummaryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireSignedInUid(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: error("User must be signed in with Google before accessing cloud summaries.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user Firestore operation." }
        return uid
    }

    fun observeCloudSummaries(userId: String): Flow<List<CloudSummary>> = flow {
        val uid = requireSignedInUid(userId)
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("summaries")
                .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSummary::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
        )
    }

    suspend fun upsertUserProfile(user: FirebaseUser): Result<Unit> =
        try {
            val uid = requireSignedInUid(user.uid)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val displayName = CloudSummary.truncateUtf8Bytes(user.displayName?.trim().orEmpty(), 120)
            val email = CloudSummary.truncateUtf8Bytes(user.email?.trim().orEmpty(), 256)
            val photoUrl = user.photoUrl?.toString()
                ?.let { CloudSummary.truncateUtf8Bytes(it, 512) }
                ?.takeIf { it.isNotBlank() }

            val payload = if (!existing.exists()) {
                mutableMapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).apply {
                    if (photoUrl != null) put("photoUrl", photoUrl)
                }
            } else {
                mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "email" to email,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).apply {
                    if (photoUrl != null) put("photoUrl", photoUrl)
                }
            }
            check(CloudSummary.estimateDocumentUtf8Bytes(payload) <= CloudSummary.MAX_SAFE_DOCUMENT_BYTES) {
                "User profile payload exceeds safe document size limit."
            }
            if (!existing.exists()) {
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${user.uid}")
            Result.failure(e)
        }

    suspend fun upsertSummary(userId: String, entity: SummaryEntity): Result<String> =
        try {
            val uid = requireSignedInUid(userId)
            val docId = CloudSummary.deterministicCloudId(entity)
            val docRef = db.collection("users")
                .document(uid)
                .collection("summaries")
                .document(docId)
            val createPayload = CloudSummary.toCreateMap(entity)
            val updatePayload = CloudSummary.toUpdateMap(entity)
            check(CloudSummary.estimateDocumentUtf8Bytes(createPayload) <= CloudSummary.MAX_SAFE_DOCUMENT_BYTES) {
                "Summary document exceeds safe UTF-8 byte limit for cloud sync."
            }
            check(CloudSummary.estimateDocumentUtf8Bytes(updatePayload) <= CloudSummary.MAX_SAFE_DOCUMENT_BYTES) {
                "Summary document exceeds safe UTF-8 byte limit for cloud sync."
            }
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    tx.set(docRef, createPayload)
                } else {
                    tx.update(docRef, updatePayload)
                }
            }.await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val docId = CloudSummary.deterministicCloudId(entity)
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/summaries/$docId")
            Result.failure(e)
        }

    suspend fun updateFavorite(userId: String, docId: String, favorite: Boolean): Result<Unit> =
        try {
            val uid = requireSignedInUid(userId)
            require(docId.isNotBlank()) { "Summary cloudId must not be blank for update" }
            db.collection("users")
                .document(uid)
                .collection("summaries")
                .document(docId)
                .update(
                    mapOf(
                        "favorite" to favorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/summaries/$docId")
            Result.failure(e)
        }

    suspend fun deleteSummary(userId: String, docId: String): Result<Unit> =
        try {
            val uid = requireSignedInUid(userId)
            require(docId.isNotBlank()) { "Summary cloudId must not be blank for delete" }
            db.collection("users")
                .document(uid)
                .collection("summaries")
                .document(docId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/summaries/$docId")
            Result.failure(e)
        }
}
