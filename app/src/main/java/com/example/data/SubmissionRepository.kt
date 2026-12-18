package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ContentType
import com.example.model.TopicCategory
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await

class SubmissionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must sign in with Google before accessing Firestore.")

    fun observeSubmissions(userId: String): Flow<List<UserSubmission>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/submissions"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("submissions")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        UserSubmission::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .retryWhen { error, attempt ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) {
                        false
                    } else {
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                        }
                        if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            false
                        } else {
                            delay(minOf(15_000L, 1_500L * (attempt + 1)))
                            true
                        }
                    }
                }
        )
    }

    fun observeSyncStatus(userId: String): Flow<SyncStatusRecord?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId/sync_status/latest"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("sync_status")
                .document("latest")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            SyncStatusRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .retryWhen { error, attempt ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) {
                        false
                    } else {
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                            handleFirestoreError(exceptionToLog, OperationType.GET, path)
                        }
                        if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            false
                        } else {
                            delay(minOf(15_000L, 1_500L * (attempt + 1)))
                            true
                        }
                    }
                }
        )
    }

    suspend fun fetchLatestSubmissions(userId: String): Result<List<UserSubmission>> {
        val path = "users/$userId/submissions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val snapshot = try {
                db.collection("users").document(uid).collection("submissions")
                    .get(Source.SERVER)
                    .await()
            } catch (_: Exception) {
                db.collection("users").document(uid).collection("submissions")
                    .get(Source.DEFAULT)
                    .await()
            }
            val items = snapshot.toObjects(
                UserSubmission::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun createSubmission(input: SubmissionInput): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/submissions"
        return try {
            val uid = requireUserId()
            val cleanAuthor = input.authorName.trim().take(80)
            val cleanLocation = input.location.trim().take(80)
            val cleanTitle = input.title.trim().take(140)
            val cleanSummary = input.summary.trim().take(400)
            val cleanFullStory = input.fullStory.trim().take(2000)
            val cleanInsight = input.culturalInsight.trim().take(300)

            require(cleanAuthor.isNotEmpty()) { "Author name is required" }
            require(cleanLocation.isNotEmpty()) { "Location is required" }
            require(cleanTitle.length >= 3) { "Title must be at least 3 characters" }
            require(cleanSummary.length >= 5) { "Summary must be at least 5 characters" }
            require(cleanFullStory.length >= 5) { "Story must be at least 5 characters" }

            val safeType = input.contentType.takeIf { it != ContentType.ALL } ?: ContentType.ITEM
            val safeCategory = input.topicCategory.takeIf { it != TopicCategory.ALL } ?: TopicCategory.COMMUNITY
            val safeTemplate = CoverTemplateOption.entries
                .firstOrNull { it.key == input.templateKey }
                ?.key ?: CoverTemplateOption.HERO_GLOBAL.key

            val cleanTags = input.hashtags
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { if (it.startsWith("#")) it else "#$it" }
                .map { it.take(40) }
                .distinct()
                .take(10)

            val cleanMediaPath = input.mediaPath?.trim()?.takeIf { it.isNotEmpty() && it.length <= 512 }
            val cleanMediaMime = if (cleanMediaPath != null) {
                input.mediaMimeType?.trim()?.takeIf { it.isNotEmpty() && it.length <= 100 }
            } else {
                null
            }

            val docRef = db.collection("users")
                .document(uid)
                .collection("submissions")
                .document()
            docPath = docRef.path

            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "authorName" to cleanAuthor,
                "location" to cleanLocation,
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "fullStory" to cleanFullStory,
                "culturalInsight" to cleanInsight.takeIf { it.isNotEmpty() },
                "contentType" to safeType.name,
                "topicCategory" to safeCategory.name,
                "templateKey" to safeTemplate,
                "hashtags" to cleanTags,
                "likesCount" to 0L,
                "sharesCount" to 0L,
                "durationSeconds" to input.durationSeconds.toLong().coerceIn(0L, 3600L),
                "readMinutes" to input.readMinutes.toLong().coerceIn(1L, 60L),
                "mediaPath" to cleanMediaPath,
                "mediaMimeType" to cleanMediaMime,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSubmission(
        userId: String,
        submissionId: String,
        input: SubmissionInput
    ): Result<Unit> {
        var docPath = "users/$userId/submissions/$submissionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(submissionId.isNotBlank()) { "Submission ID must not be blank" }

            val cleanAuthor = input.authorName.trim().take(80)
            val cleanLocation = input.location.trim().take(80)
            val cleanTitle = input.title.trim().take(140)
            val cleanSummary = input.summary.trim().take(400)
            val cleanFullStory = input.fullStory.trim().take(2000)
            val cleanInsight = input.culturalInsight.trim().take(300)

            require(cleanAuthor.isNotEmpty()) { "Author name is required" }
            require(cleanLocation.isNotEmpty()) { "Location is required" }
            require(cleanTitle.length >= 3) { "Title must be at least 3 characters" }
            require(cleanSummary.length >= 5) { "Summary must be at least 5 characters" }
            require(cleanFullStory.length >= 5) { "Story must be at least 5 characters" }

            val safeType = input.contentType.takeIf { it != ContentType.ALL } ?: ContentType.ITEM
            val safeCategory = input.topicCategory.takeIf { it != TopicCategory.ALL } ?: TopicCategory.COMMUNITY
            val safeTemplate = CoverTemplateOption.entries
                .firstOrNull { it.key == input.templateKey }
                ?.key ?: CoverTemplateOption.HERO_GLOBAL.key

            val cleanTags = input.hashtags
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { if (it.startsWith("#")) it else "#$it" }
                .map { it.take(40) }
                .distinct()
                .take(10)

            val cleanMediaPath = input.mediaPath?.trim()?.takeIf { it.isNotEmpty() && it.length <= 512 }
            val cleanMediaMime = if (cleanMediaPath != null) {
                input.mediaMimeType?.trim()?.takeIf { it.isNotEmpty() && it.length <= 100 }
            } else {
                null
            }

            val docRef = db.collection("users")
                .document(uid)
                .collection("submissions")
                .document(submissionId)
            docPath = docRef.path

            val updates = mapOf<String, Any?>(
                "authorName" to cleanAuthor,
                "location" to cleanLocation,
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "fullStory" to cleanFullStory,
                "culturalInsight" to cleanInsight.takeIf { it.isNotEmpty() },
                "contentType" to safeType.name,
                "topicCategory" to safeCategory.name,
                "templateKey" to safeTemplate,
                "hashtags" to cleanTags,
                "durationSeconds" to input.durationSeconds.toLong().coerceIn(0L, 3600L),
                "readMinutes" to input.readMinutes.toLong().coerceIn(1L, 60L),
                "mediaPath" to cleanMediaPath,
                "mediaMimeType" to cleanMediaMime,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementSubmissionStats(
        userId: String,
        submissionId: String,
        likesDelta: Long = 0L,
        sharesDelta: Long = 0L
    ): Result<Unit> {
        var docPath = "users/$userId/submissions/$submissionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(submissionId.isNotBlank()) { "Submission ID must not be blank" }
            val docRef = db.collection("users")
                .document(uid)
                .collection("submissions")
                .document(submissionId)
            docPath = docRef.path

            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (likesDelta != 0L) updates["likesCount"] = FieldValue.increment(likesDelta)
            if (sharesDelta != 0L) updates["sharesCount"] = FieldValue.increment(sharesDelta)
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSubmission(userId: String, submissionId: String): Result<Unit> {
        val docPath = "users/$userId/submissions/$submissionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(submissionId.isNotBlank()) { "Submission ID must not be blank" }
            db.collection("users")
                .document(uid)
                .collection("submissions")
                .document(submissionId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun refreshAndRecordSync(
        userId: String,
        source: String,
        autoRefreshEnabled: Boolean
    ): Result<Int> {
        val colPath = "users/$userId/submissions"
        val statusPath = "users/$userId/sync_status/latest"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }

            val snapshot = try {
                db.collection("users").document(uid).collection("submissions")
                    .get(Source.SERVER)
                    .await()
            } catch (_: Exception) {
                db.collection("users").document(uid).collection("submissions")
                    .get(Source.DEFAULT)
                    .await()
            }

            val count = snapshot.size()
            val safeSource = when (source) {
                "manual_refresh", "realtime_stream", "periodic_worker" -> source
                else -> "periodic_worker"
            }

            val statusRef = db.collection("users")
                .document(uid)
                .collection("sync_status")
                .document("latest")
            val existingStatus = statusRef.get().await()

            if (existingStatus.exists()) {
                statusRef.update(
                    mapOf(
                        "source" to safeSource,
                        "status" to "SUCCESS",
                        "syncedCount" to count.toLong(),
                        "autoRefreshEnabled" to autoRefreshEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                statusRef.set(
                    mapOf(
                        "userId" to uid,
                        "source" to safeSource,
                        "status" to "SUCCESS",
                        "syncedCount" to count.toLong(),
                        "autoRefreshEnabled" to autoRefreshEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$colPath / $statusPath")
            Result.failure(e)
        }
    }
}
