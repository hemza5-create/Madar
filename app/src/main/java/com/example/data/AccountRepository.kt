package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.auth.AppWipeSessionCleaner
import com.example.auth.FirebaseAuthCoordinator
import com.example.auth.SessionTokenManager
import com.example.auth.findHostActivity
import com.example.model.GlobalLanguage
import com.example.news.cache.NewsCacheDatabase
import com.example.social.queue.PublishQueueDatabase
import com.example.sync.BackgroundSyncScheduler
import com.example.sync.GlobalAutoPublishScheduler
import com.example.sync.SocialAutomationScheduler
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

enum class AccountIdentityChallenge {
    PASSWORD,
    EMAIL_CODE,
    GOOGLE_CREDENTIAL
}

enum class AccountDeletionStep {
    IDLE,
    REAUTHENTICATING,
    DELETING_STORAGE_FILES,
    DELETING_DATABASE_RECORDS,
    REVOKING_SESSIONS_AND_AUTH,
    COMPLETED
}

sealed interface AccountVerificationInput {
    data class Password(val password: String) : AccountVerificationInput
    data class EmailVerificationCode(val codeOrLink: String) : AccountVerificationInput
    data object GoogleCredential : AccountVerificationInput
}

data class AccountProfileUpdateInput(
    val displayName: String,
    val bio: String,
    val location: String,
    val newAvatarUri: Uri? = null,
    val removeAvatar: Boolean = false
)

data class AccountUserMetadataSnapshot(
    val uid: String = "",
    val email: String = "",
    val isEmailVerified: Boolean = false,
    val authDisplayName: String = "",
    val photoUrl: String? = null,
    val providerIds: List<String> = emptyList(),
    val createdAtEpochMs: Long? = null,
    val lastSignInAtEpochMs: Long? = null
)

data class AccountManagementUiState(
    val isAccountSheetOpen: Boolean = false,
    val isUpdatingProfile: Boolean = false,
    val profileErrorMessage: String? = null,
    val isProfileEditUnlocked: Boolean = false,
    val isSendingProfileEditEmailCode: Boolean = false,
    val isVerifyingProfileEditCode: Boolean = false,
    val profileEditEmailSentTo: String? = null,
    val profileEditVerificationError: String? = null,
    val isWipingAllLocalSessions: Boolean = false,
    val deletionStep: AccountDeletionStep = AccountDeletionStep.IDLE,
    val isSendingDeletionEmailCode: Boolean = false,
    val deletionEmailSentTo: String? = null,
    val deletionErrorMessage: String? = null
)

/**
 * Orchestrates the strict safe-deletion pipeline:
 * 1) Re-authenticate identity
 * 2) Permanently delete ALL storage files first (verify removal; abort if failed)
 * 3) Permanently delete ALL cloud + local database records & cancel queued workers
 * 4) Revoke all sessions, delete auth user, and sign out automatically
 */
internal class SafeAccountDeletionExecutor(
    private val verifyIdentity: suspend (AccountVerificationInput) -> Result<Unit>,
    private val deleteStorageFilesFirst: suspend () -> Result<Int>,
    private val deleteDatabaseRecordsSecond: suspend () -> Result<Unit>,
    private val revokeSessionsAndDeleteAuthLast: suspend () -> Result<Unit>
) {
    suspend fun execute(
        verification: AccountVerificationInput,
        onStepChanged: (AccountDeletionStep) -> Unit = {}
    ): Result<Unit> {
        onStepChanged(AccountDeletionStep.REAUTHENTICATING)
        val authCheck = verifyIdentity(verification)
        if (authCheck.isFailure) {
            onStepChanged(AccountDeletionStep.IDLE)
            return Result.failure(
                authCheck.exceptionOrNull() ?: IllegalStateException("Identity verification failed")
            )
        }

        // Phase 1: Files FIRST (must succeed before DB records are deleted)
        onStepChanged(AccountDeletionStep.DELETING_STORAGE_FILES)
        val storageResult = deleteStorageFilesFirst()
        if (storageResult.isFailure) {
            onStepChanged(AccountDeletionStep.IDLE)
            return Result.failure(
                storageResult.exceptionOrNull() ?: IllegalStateException("Failed to delete storage files")
            )
        }

        // Phase 2: Database records SECOND (cloud Firestore + local Room/DataStore/Workers)
        onStepChanged(AccountDeletionStep.DELETING_DATABASE_RECORDS)
        val dbResult = deleteDatabaseRecordsSecond()
        if (dbResult.isFailure) {
            onStepChanged(AccountDeletionStep.IDLE)
            return Result.failure(
                dbResult.exceptionOrNull() ?: IllegalStateException("Failed to delete database records")
            )
        }

        // Phase 3: Sessions & Firebase Auth LAST (while still inside NonCancellable cleanup)
        onStepChanged(AccountDeletionStep.REVOKING_SESSIONS_AND_AUTH)
        val authDeleteResult = withContext(NonCancellable) {
            revokeSessionsAndDeleteAuthLast()
        }
        if (authDeleteResult.isFailure) {
            onStepChanged(AccountDeletionStep.IDLE)
            return Result.failure(
                authDeleteResult.exceptionOrNull() ?: IllegalStateException("Failed to revoke auth session")
            )
        }

        onStepChanged(AccountDeletionStep.COMPLETED)
        return Result.success(Unit)
    }
}

class AccountRepository(
    private val appContext: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val prefsRepo: PreferencesRepository = PreferencesRepository(appContext),
    private val sessionTokenManager: SessionTokenManager = SessionTokenManager(appContext)
) {
    constructor(context: Context) : this(
        appContext = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireSignedInUser(expectedUserId: String): FirebaseUser {
        val user = auth.currentUser
            ?: throw IllegalStateException("Signed-in account session is required.")
        check(user.uid == expectedUserId) { "Signed-in account mismatch." }
        return user
    }

    fun currentAccountSnapshot(user: FirebaseUser? = auth.currentUser): AccountUserMetadataSnapshot {
        if (user == null) return AccountUserMetadataSnapshot()
        val providers = user.providerData
            .mapNotNull { it.providerId.takeIf { id -> id.isNotBlank() && id != "firebase" } }
            .distinct()
        return AccountUserMetadataSnapshot(
            uid = user.uid,
            email = user.email.orEmpty(),
            isEmailVerified = user.isEmailVerified,
            authDisplayName = user.displayName.orEmpty(),
            photoUrl = user.photoUrl?.toString(),
            providerIds = providers,
            createdAtEpochMs = user.metadata?.creationTimestamp?.takeIf { it > 0L },
            lastSignInAtEpochMs = user.metadata?.lastSignInTimestamp?.takeIf { it > 0L }
        )
    }

    fun availableIdentityChallenges(user: FirebaseUser? = auth.currentUser): List<AccountIdentityChallenge> {
        if (user == null) return emptyList()
        val providerIds = user.providerData.map { it.providerId }.toSet()
        val result = mutableListOf<AccountIdentityChallenge>()
        if (EmailAuthProvider.PROVIDER_ID in providerIds || !user.email.isNullOrBlank()) {
            if (EmailAuthProvider.PROVIDER_ID in providerIds) {
                result.add(AccountIdentityChallenge.PASSWORD)
            }
            if (!user.email.isNullOrBlank()) {
                result.add(AccountIdentityChallenge.EMAIL_CODE)
            }
        }
        if (GoogleAuthProvider.PROVIDER_ID in providerIds) {
            result.add(AccountIdentityChallenge.GOOGLE_CREDENTIAL)
        }
        if (result.isEmpty() && !user.email.isNullOrBlank()) {
            result.add(AccountIdentityChallenge.EMAIL_CODE)
        }
        return result.distinct()
    }

    fun observeProfile(userId: String): Flow<AccountProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId/profile/$PROFILE_DOC_ID"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("profile")
                .document(PROFILE_DOC_ID)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            AccountProfile::class.java,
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
                        if (firestoreError != null && auth.currentUser?.uid == userId) {
                            handleFirestoreError(firestoreError, OperationType.GET, path)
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

    suspend fun updateAccountProfile(
        userId: String,
        currentProfile: AccountProfile?,
        input: AccountProfileUpdateInput
    ): Result<AccountProfile> {
        val path = "users/$userId/profile/$PROFILE_DOC_ID"
        return try {
            val user = requireSignedInUser(userId)
            val cleanName = input.displayName.trim().take(80)
            val cleanBio = input.bio.trim().take(300)
            val cleanLocation = input.location.trim().take(80)
            require(cleanName.length >= 2) { "Display name must be at least 2 characters." }

            val oldAvatarPath = currentProfile?.avatarPath?.takeIf { it.isNotBlank() }
            var finalAvatarPath = oldAvatarPath
            var finalAvatarMime = currentProfile?.avatarMimeType?.takeIf { it.isNotBlank() }

            // Handle permanent file removal or replacement safely before committing profile record
            if (input.removeAvatar && input.newAvatarUri == null) {
                if (oldAvatarPath != null) {
                    val deleteRes = UserMediaStorageManager.deleteFilePermanently(appContext, oldAvatarPath)
                    if (deleteRes.isFailure) {
                        return Result.failure(
                            deleteRes.exceptionOrNull()
                                ?: IllegalStateException("Failed to permanently delete old profile photo")
                        )
                    }
                }
                finalAvatarPath = null
                finalAvatarMime = null
            } else if (input.newAvatarUri != null) {
                val saveRes = UserMediaStorageManager.saveAvatarImage(
                    context = appContext,
                    userId = userId,
                    sourceUri = input.newAvatarUri,
                    previousFilePath = oldAvatarPath
                )
                if (saveRes.isFailure) {
                    return Result.failure(
                        saveRes.exceptionOrNull()
                            ?: IllegalStateException("Failed to store new profile photo")
                    )
                }
                val saved = saveRes.getOrThrow()
                finalAvatarPath = saved.filePath
                finalAvatarMime = saved.mimeType
            }

            val profileRef = db.collection("users")
                .document(userId)
                .collection("profile")
                .document(PROFILE_DOC_ID)

            val existingDoc = runCatching { profileRef.get().await() }.getOrNull()
            if (existingDoc != null && existingDoc.exists()) {
                profileRef.update(
                    mapOf<String, Any?>(
                        "displayName" to cleanName,
                        "bio" to cleanBio,
                        "location" to cleanLocation,
                        "avatarPath" to finalAvatarPath,
                        "avatarMimeType" to finalAvatarMime,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf<String, Any?>(
                    "userId" to userId,
                    "displayName" to cleanName,
                    "bio" to cleanBio,
                    "location" to cleanLocation,
                    "avatarPath" to finalAvatarPath,
                    "avatarMimeType" to finalAvatarMime,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                profileRef.set(payload).await()
            }

            // Sync displayName to Firebase Auth and local encrypted session token
            withContext(NonCancellable) {
                runCatching {
                    val req = UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName)
                        .build()
                    user.updateProfile(req).await()
                }.onFailure { err ->
                    Log.w(TAG, "Auth display name sync warning: ${err.message}")
                }
                runCatching {
                    val sentinel = AppWipeSessionCleaner.getOrCreateInstallSentinel(appContext)
                    sessionTokenManager.persistFirebaseUser(user, sentinel)
                }
            }

            Result.success(
                AccountProfile(
                    id = PROFILE_DOC_ID,
                    userId = userId,
                    displayName = cleanName,
                    bio = cleanBio,
                    location = cleanLocation,
                    avatarPath = finalAvatarPath,
                    avatarMimeType = finalAvatarMime
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            handleFirestoreError(t, OperationType.WRITE, path)
            Result.failure(t)
        }
    }

    suspend fun sendVerificationEmailForProfileEdit(language: GlobalLanguage): Result<String> =
        sendVerificationEmailForDeletion(language)

    suspend fun verifyEmailCodeForProfileEdit(
        expectedUserId: String,
        codeOrLink: String,
        language: GlobalLanguage
    ): Result<Unit> {
        return try {
            val user = requireSignedInUser(expectedUserId)
            val email = user.email?.trim()?.takeIf { it.isNotEmpty() }
                ?: return Result.failure(
                    IllegalArgumentException(
                        localizedMessage(
                            language,
                            "لا يوجد بريد إلكتروني مسجل لتأكيد الرمز.",
                            "No registered email is associated with this account."
                        )
                    )
                )
            val resolvedLink = resolveEmailActionLink(codeOrLink, auth)
                ?: return Result.failure(
                    IllegalArgumentException(
                        localizedMessage(
                            language,
                            "يرجى إدخال رمز أو رابط التحقق المرسل إلى بريدك المسجّل.",
                            "Please enter the verification code or link sent to your email."
                        )
                    )
                )
            val cred = EmailAuthProvider.getCredentialWithLink(email, resolvedLink)
            user.reauthenticate(cred).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(mapIdentityErrorMessage(t, language), t))
        }
    }

    suspend fun wipeAllSessionsFromDevice(credentialManager: CredentialManager?): Result<Unit> {
        return AppWipeSessionCleaner.wipeAllLocalSessionsAndAppDataNow(
            context = appContext,
            auth = auth,
            credentialManager = credentialManager,
            sessionTokenManager = sessionTokenManager
        )
    }

    suspend fun sendVerificationEmailForDeletion(language: GlobalLanguage): Result<String> {
        return try {
            val user = auth.currentUser
                ?: return Result.failure(IllegalStateException(localizedMessage(language, "لا توجد جلسة نشطة حالياً.", "No active user session.")))
            val email = user.email?.trim()?.takeIf { it.isNotEmpty() }
                ?: return Result.failure(IllegalStateException(localizedMessage(language, "لا يوجد بريد إلكتروني مسجل لهذا الحساب.", "No registered email found on this account.")))

            val actionCodeSettings = ActionCodeSettings.newBuilder()
                .setUrl(emailActionContinueUrl(auth))
                .setHandleCodeInApp(true)
                .setAndroidPackageName(appContext.packageName, false, null)
                .build()

            auth.sendSignInLinkToEmail(email, actionCodeSettings).await()
            Result.success(email)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(mapIdentityErrorMessage(t, language), t))
        }
    }

    suspend fun deleteAccountPermanently(
        userId: String,
        verification: AccountVerificationInput,
        hostContext: Context,
        credentialManager: CredentialManager?,
        language: GlobalLanguage,
        trackedSubmissions: List<UserSubmission>,
        currentProfile: AccountProfile?,
        onStepChanged: (AccountDeletionStep) -> Unit = {}
    ): Result<Unit> {
        val executor = SafeAccountDeletionExecutor(
            verifyIdentity = { input ->
                reauthenticateUser(
                    expectedUserId = userId,
                    verification = input,
                    hostContext = hostContext,
                    credentialManager = credentialManager,
                    language = language
                )
            },
            deleteStorageFilesFirst = {
                deleteAllTrackedAndUserFiles(
                    userId = userId,
                    trackedSubmissions = trackedSubmissions,
                    currentProfile = currentProfile,
                    language = language
                )
            },
            deleteDatabaseRecordsSecond = {
                deleteAllCloudAndLocalDatabaseData(
                    userId = userId,
                    language = language
                )
            },
            revokeSessionsAndDeleteAuthLast = {
                revokeAllSessionsAndDeleteAuthUser(
                    expectedUserId = userId,
                    credentialManager = credentialManager,
                    language = language
                )
            }
        )
        return executor.execute(verification, onStepChanged)
    }

    private suspend fun reauthenticateUser(
        expectedUserId: String,
        verification: AccountVerificationInput,
        hostContext: Context,
        credentialManager: CredentialManager?,
        language: GlobalLanguage
    ): Result<Unit> {
        return try {
            val user = requireSignedInUser(expectedUserId)
            val email = user.email?.trim().orEmpty()

            when (verification) {
                is AccountVerificationInput.Password -> {
                    if (email.isBlank()) {
                        return Result.failure(
                            IllegalArgumentException(
                                localizedMessage(
                                    language,
                                    "هذا الحساب لا يمتلك بريداً إلكترونياً لكلمة المرور.",
                                    "This account has no registered email for password verification."
                                )
                            )
                        )
                    }
                    if (verification.password.length < 6) {
                        return Result.failure(
                            IllegalArgumentException(
                                localizedMessage(
                                    language,
                                    "أدخل كلمة المرور الصحيحة (6 أحرف على الأقل).",
                                    "Enter your valid password (at least 6 characters)."
                                )
                            )
                        )
                    }
                    val cred = EmailAuthProvider.getCredential(email, verification.password)
                    user.reauthenticate(cred).await()
                    Result.success(Unit)
                }

                is AccountVerificationInput.EmailVerificationCode -> {
                    if (email.isBlank()) {
                        return Result.failure(
                            IllegalArgumentException(
                                localizedMessage(
                                    language,
                                    "لا يوجد بريد إلكتروني مسجل لتأكيد الرمز.",
                                    "No registered email is associated with this account."
                                )
                            )
                        )
                    }
                    val resolvedLink = resolveEmailActionLink(verification.codeOrLink, auth)
                        ?: return Result.failure(
                            IllegalArgumentException(
                                localizedMessage(
                                    language,
                                    "يرجى لصق رمز أو رابط التحقق المرسل إلى بريدك المسجّل.",
                                    "Please paste the verification code or link sent to your email."
                                )
                            )
                        )
                    val cred = EmailAuthProvider.getCredentialWithLink(email, resolvedLink)
                    user.reauthenticate(cred).await()
                    Result.success(Unit)
                }

                AccountVerificationInput.GoogleCredential -> {
                    if (credentialManager == null) {
                        return Result.failure(
                            IllegalStateException(
                                localizedMessage(
                                    language,
                                    "خدمة التحقق من حساب Google غير متوفرة على هذا الجهاز.",
                                    "Google credential verification is unavailable on this device."
                                )
                            )
                        )
                    }
                    val activity = hostContext.findHostActivity()
                        ?.takeIf { !it.isFinishing && !it.isDestroyed }
                        ?: return Result.failure(
                            IllegalStateException(
                                localizedMessage(
                                    language,
                                    "تعذر فتح نافذة التحقق من الهوية.",
                                    "Unable to launch identity verification prompt."
                                )
                            )
                        )
                    val serverClientId = runCatching {
                        appContext.getString(R.string.default_web_client_id)
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: return Result.failure(
                            IllegalStateException(
                                localizedMessage(
                                    language,
                                    "إعدادات مصادقة Google غير مكتملة.",
                                    "Google authentication configuration missing."
                                )
                            )
                        )

                    val googleOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
                    val request = GetCredentialRequest.Builder()
                        .addCredentialOption(googleOption)
                        .build()
                    val response = credentialManager.getCredential(activity, request)
                    val cred = response.credential
                    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                        val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
                        user.reauthenticate(firebaseCred).await()
                        Result.success(Unit)
                    } else {
                        Result.failure(
                            IllegalStateException(
                                localizedMessage(
                                    language,
                                    "نوع بيانات التحقق غير مدعوم.",
                                    "Unsupported verification credential type."
                                )
                            )
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Result.failure(
                IllegalStateException(
                    localizedMessage(
                        language,
                        "تم إلغاء تأكيد الهوية. لم يتم حذف أي بيانات.",
                        "Identity confirmation cancelled. Nothing was deleted."
                    ),
                    e
                )
            )
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(mapIdentityErrorMessage(t, language), t))
        }
    }

    private suspend fun deleteAllTrackedAndUserFiles(
        userId: String,
        trackedSubmissions: List<UserSubmission>,
        currentProfile: AccountProfile?,
        language: GlobalLanguage
    ): Result<Int> {
        val trackedPaths = buildList {
            currentProfile?.avatarPath?.takeIf { it.isNotBlank() }?.let { add(it) }
            trackedSubmissions.mapNotNull { it.mediaPath?.takeIf { p -> p.isNotBlank() } }.forEach { add(it) }
            runCatching {
                PublishQueueDatabase.getInstance(appContext).publishJobDao().getAllLocalMediaUris()
            }.getOrDefault(emptyList()).forEach { uriStr ->
                if (uriStr.isNotBlank()) add(uriStr)
            }
        }
        val deleteResult = UserMediaStorageManager.deleteAllUserFiles(
            context = appContext,
            userId = userId,
            additionalTrackedPaths = trackedPaths
        )
        return deleteResult.fold(
            onSuccess = { Result.success(it) },
            onFailure = { err ->
                Result.failure(
                    IllegalStateException(
                        localizedMessage(
                            language,
                            "فشل حذف بعض الملفات من التخزين، لذا تم إيقاف حذف قاعدة البيانات حفاظاً على السلامة: ${err.localizedMessage ?: ""}",
                            "Failed to delete some files from storage; database deletion was aborted safely: ${err.localizedMessage ?: ""}"
                        ),
                        err
                    )
                )
            }
        )
    }

    private suspend fun deleteAllCloudAndLocalDatabaseData(
        userId: String,
        language: GlobalLanguage
    ): Result<Unit> {
        return try {
            requireSignedInUser(userId)

            // 1. Stop all background workers so nothing recreates synced records or caches
            BackgroundSyncScheduler.cancelAllWork(appContext)
            GlobalAutoPublishScheduler.cancelAllWork(appContext)
            SocialAutomationScheduler.cancelAllAndClearQueue(appContext)

            // 2. Permanently delete all Firestore user subcollections in safe batches
            val userDocRef = db.collection("users").document(userId)
            val refsToDelete = mutableListOf<DocumentReference>()
            val subCollections = listOf("submissions", "sync_status", "profile")
            for (subCol in subCollections) {
                val snapshot = try {
                    userDocRef.collection(subCol).get(Source.SERVER).await()
                } catch (_: Exception) {
                    userDocRef.collection(subCol).get(Source.DEFAULT).await()
                }
                snapshot.documents.forEach { doc ->
                    refsToDelete.add(doc.reference)
                }
            }

            if (refsToDelete.isNotEmpty()) {
                refsToDelete.chunked(BATCH_DELETE_LIMIT).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it) }
                    batch.commit().await()
                }
            }

            // 3. Clear local SQLite/Room caches & DataStore user preferences permanently
            NewsCacheDatabase.getInstance(appContext).cachedNewsDao().clearAll()
            prefsRepo.clearAllUserData()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            handleFirestoreError(t, OperationType.DELETE, "users/$userId")
            Result.failure(
                IllegalStateException(
                    localizedMessage(
                        language,
                        "تم مسح الملفات لكن تعذر إكمال حذف سجلات قاعدة البيانات. تحقق من الاتصال وأعد المحاولة.",
                        "Files were deleted, but database record removal failed. Check your connection and retry."
                    ),
                    t
                )
            )
        }
    }

    private suspend fun revokeAllSessionsAndDeleteAuthUser(
        expectedUserId: String,
        credentialManager: CredentialManager?,
        language: GlobalLanguage
    ): Result<Unit> {
        return try {
            val user = requireSignedInUser(expectedUserId)
            user.delete().await()
            FirebaseAuthCoordinator.signOutAndClearSession(
                credentialManager = credentialManager,
                sessionTokenManager = sessionTokenManager,
                auth = auth
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(
                IllegalStateException(
                    localizedMessage(
                        language,
                        "انتهت صلاحية الجلسة الحساسة. يرجى إعادة تأكيد هويتك لإتمام حذف الحساب.",
                        "Recent identity confirmation expired. Please re-verify your identity and retry."
                    ),
                    e
                )
            )
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(
                    localizedMessage(
                        language,
                        "تعذر إنهاء الحساب والجلسات: ${t.localizedMessage ?: "يرجى المحاولة مجدداً"}",
                        "Failed to delete auth account and revoke sessions: ${t.localizedMessage ?: "Please retry"}"
                    ),
                    t
                )
            )
        }
    }

    private fun mapIdentityErrorMessage(t: Throwable, language: GlobalLanguage): String {
        val code = (t as? FirebaseAuthException)?.errorCode
        return when {
            t is FirebaseNetworkException -> localizedMessage(
                language,
                "تعذر الاتصال بخادم التحقق. تحقق من اتصالك بالإنترنت وأعد المحاولة.",
                "Cannot reach verification server. Check your internet connection and retry."
            )
            code == "ERROR_WRONG_PASSWORD" || code == "ERROR_INVALID_CREDENTIAL" -> localizedMessage(
                language,
                "كلمة المرور أو رمز التحقق غير صحيح. يرجى التحقق والمحاولة مجدداً.",
                "Incorrect password or verification code. Please check and try again."
            )
            code == "ERROR_EXPIRED_ACTION_CODE" || code == "ERROR_INVALID_ACTION_CODE" -> localizedMessage(
                language,
                "رمز أو رابط التحقق غير صالح أو منتهي الصلاحية. اطلب رمزاً جديداً.",
                "Verification code or link is invalid or expired. Please request a new one."
            )
            code == "ERROR_TOO_MANY_REQUESTS" -> localizedMessage(
                language,
                "تم تجاوز عدد المحاولات المسموح به مؤقتاً. انتظر قليلاً ثم أعد المحاولة.",
                "Too many verification attempts. Please wait a moment and try again."
            )
            code == "ERROR_OPERATION_NOT_ALLOWED" -> localizedMessage(
                language,
                "خدمة التحقق عبر رابط البريد غير مفعّلة في إعدادات المشروع؛ استخدم كلمة المرور أو Google.",
                "Email-link verification is not enabled on the server; please confirm with password or Google."
            )
            else -> t.localizedMessage?.takeIf { it.isNotBlank() } ?: localizedMessage(
                language,
                "فشل تأكيد الهوية. لم يتم حذف أي بيانات.",
                "Identity verification failed. Nothing was deleted."
            )
        }
    }

    private fun localizedMessage(language: GlobalLanguage, ar: String, en: String): String =
        if (language.isRtl) ar else en

    companion object {
        private const val TAG = "AccountRepository"
        const val PROFILE_DOC_ID = "main"
        private const val BATCH_DELETE_LIMIT = 450

        internal fun emailActionContinueUrl(auth: FirebaseAuth): String {
            val projectId = auth.app.options.projectId?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Firebase project_id is missing from app/google-services.json")
            return "https://$projectId.firebaseapp.com/verify-account"
        }

        internal fun resolveEmailActionLink(rawInput: String, auth: FirebaseAuth): String? {
            val trimmed = rawInput.trim()
            if (trimmed.isBlank()) return null
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                return if (auth.isSignInWithEmailLink(trimmed)) trimmed else null
            }
            val cleanedCode = trimmed.replace(Regex("\\s+"), "")
            if (cleanedCode.length < 6) return null
            return "${emailActionContinueUrl(auth)}?mode=signIn&oobCode=${Uri.encode(cleanedCode)}"
        }
    }
}
