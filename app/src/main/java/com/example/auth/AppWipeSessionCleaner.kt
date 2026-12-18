package com.example.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.data.PreferencesRepository
import com.example.news.cache.NewsCacheDatabase
import com.example.sync.BackgroundSyncScheduler
import com.example.sync.GlobalAutoPublishScheduler
import com.example.sync.SocialAutomationScheduler
import com.google.firebase.auth.FirebaseAuth
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Automatically detects app wipe / uninstall+reinstall / cleared storage (via a
 * non-backed-up sentinel file inside `noBackupFilesDir`) and purges any leftover
 * Firebase Auth state, Credential Manager cached account selection, encrypted
 * session tokens, background workers, and local databases/files.
 */
object AppWipeSessionCleaner {

    private const val TAG = "AppWipeSessionCleaner"
    private const val SENTINEL_FILE_NAME = "madar_install_sentinel.v1"

    private val freshWipeInCurrentProcess = AtomicBoolean(false)
    private val startupCheckCompleted = AtomicBoolean(false)

    fun shouldSuppressSilentSignIn(): Boolean = freshWipeInCurrentProcess.get()

    fun clearSilentSignInSuppression() {
        freshWipeInCurrentProcess.set(false)
    }

    fun getOrCreateInstallSentinel(
        context: Context,
        sentinelDir: File = context.noBackupFilesDir
    ): String {
        val file = File(sentinelDir, SENTINEL_FILE_NAME)
        val existing = runCatching {
            if (file.exists()) file.readText().trim() else ""
        }.getOrDefault("")
        if (existing.isNotBlank()) return existing
        val created = UUID.randomUUID().toString()
        runCatching {
            sentinelDir.mkdirs()
            file.writeText(created)
        }
        return created
    }

    /**
     * Fast synchronous check executed inside Application.onCreate() before UI starts.
     * If no install sentinel exists yet (fresh install or app data wiped), any lingering
     * Firebase Auth session is signed out immediately and silent auto-sign-in is suppressed
     * for this launch so previously registered accounts are never auto-restored.
     */
    fun checkSentinelOnAppStart(
        context: Context,
        auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull(),
        sentinelDir: File = context.noBackupFilesDir
    ): Boolean {
        val sentinelFile = File(sentinelDir, SENTINEL_FILE_NAME)
        val sentinelMissing = !sentinelFile.exists() ||
            runCatching { sentinelFile.readText().trim().isBlank() }.getOrDefault(true)

        if (sentinelMissing) {
            freshWipeInCurrentProcess.set(true)
            runCatching {
                if (auth?.currentUser != null) {
                    auth.signOut()
                }
            }.onFailure { err ->
                Log.w(TAG, "Immediate signOut on fresh/wiped launch warning: ${err.message}")
            }
            return true
        }
        return false
    }

    /**
     * Complete asynchronous verification & cleanup run at root startup before silent auth.
     * Returns true if a wipe/reset purge was performed.
     */
    suspend fun ensureCleanSessionOnStartup(
        context: Context,
        auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull(),
        credentialManager: CredentialManager? = runCatching { CredentialManager.create(context) }.getOrNull(),
        sessionTokenManager: SessionTokenManager = SessionTokenManager(context.applicationContext),
        sentinelDir: File = context.noBackupFilesDir
    ): Boolean = withContext(Dispatchers.IO) {
        if (startupCheckCompleted.get()) {
            return@withContext freshWipeInCurrentProcess.get()
        }

        val sentinelFile = File(sentinelDir, SENTINEL_FILE_NAME)
        val existingSentinel = runCatching {
            if (sentinelFile.exists()) sentinelFile.readText().trim() else ""
        }.getOrDefault("")

        val storedSession = runCatching { sessionTokenManager.readSession() }.getOrNull()
        val hasStaleAuthUser = runCatching { auth?.currentUser != null }.getOrDefault(false)

        val needsWipe = when {
            existingSentinel.isBlank() -> true
            storedSession != null &&
                storedSession.installSentinelId.isNotBlank() &&
                storedSession.installSentinelId != existingSentinel -> true
            storedSession == null && hasStaleAuthUser -> true
            else -> false
        }

        if (needsWipe) {
            freshWipeInCurrentProcess.set(true)
            performFullLocalPurge(
                context = context.applicationContext,
                auth = auth,
                credentialManager = credentialManager,
                sessionTokenManager = sessionTokenManager,
                sentinelDir = sentinelDir
            )
        } else {
            // Ensure current user's saved session carries the active sentinel ID
            val currentUser = runCatching { auth?.currentUser }.getOrNull()
            if (currentUser != null && (storedSession == null || storedSession.installSentinelId.isBlank())) {
                runCatching {
                    sessionTokenManager.persistFirebaseUser(currentUser, existingSentinel)
                }
            }
        }

        startupCheckCompleted.set(true)
        needsWipe
    }

    /**
     * Explicitly wipes all local sessions, cached accounts, credentials, databases,
     * queued background jobs, and user cache files immediately.
     */
    suspend fun wipeAllLocalSessionsAndAppDataNow(
        context: Context,
        auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull(),
        credentialManager: CredentialManager? = runCatching { CredentialManager.create(context) }.getOrNull(),
        sessionTokenManager: SessionTokenManager = SessionTokenManager(context.applicationContext),
        sentinelDir: File = context.noBackupFilesDir
    ): Result<Unit> = withContext(NonCancellable + Dispatchers.IO) {
        try {
            freshWipeInCurrentProcess.set(true)
            performFullLocalPurge(
                context = context.applicationContext,
                auth = auth,
                credentialManager = credentialManager,
                sessionTokenManager = sessionTokenManager,
                sentinelDir = sentinelDir
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun performFullLocalPurge(
        context: Context,
        auth: FirebaseAuth?,
        credentialManager: CredentialManager?,
        sessionTokenManager: SessionTokenManager,
        sentinelDir: File
    ) {
        runCatching { auth?.signOut() }
            .onFailure { err -> Log.w(TAG, "Auth signOut warning during purge: ${err.message}") }

        runCatching { sessionTokenManager.clearSession() }
            .onFailure { err -> Log.w(TAG, "SessionTokenManager clear warning: ${err.message}") }

        runCatching { credentialManager?.clearCredentialState(ClearCredentialStateRequest()) }
            .onFailure { err -> Log.w(TAG, "CredentialManager clear warning: ${err.message}") }

        runCatching { BackgroundSyncScheduler.cancelAllWork(context) }
        runCatching { GlobalAutoPublishScheduler.cancelAllWork(context) }
        runCatching { SocialAutomationScheduler.cancelAllAndClearQueue(context) }

        runCatching { NewsCacheDatabase.getInstance(context).cachedNewsDao().clearAll() }
        runCatching { PreferencesRepository(context).clearAllUserData() }

        runCatching { File(context.filesDir, "users").deleteRecursively() }
        runCatching { File(context.cacheDir, "shared_media").deleteRecursively() }

        // Rotate install sentinel so this wiped state is recorded cleanly for future restarts
        val nextSentinel = UUID.randomUUID().toString()
        runCatching {
            sentinelDir.mkdirs()
            File(sentinelDir, SENTINEL_FILE_NAME).writeText(nextSentinel)
        }
    }

    internal fun resetProcessFlagsForTest() {
        freshWipeInCurrentProcess.set(false)
        startupCheckCompleted.set(false)
    }
}
