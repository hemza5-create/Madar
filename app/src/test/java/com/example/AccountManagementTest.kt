package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.AccountDeletionStep
import com.example.data.AccountVerificationInput
import com.example.data.SafeAccountDeletionExecutor
import com.example.data.UserMediaStorageManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class AccountManagementTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `replacing or deleting user file permanently removes old file from storage`() = runTest {
        val uid = "user_test_replace"
        val tempInput1 = File(context.cacheDir, "pick_1.jpg").apply { writeText("image-v1-bytes") }
        val tempInput2 = File(context.cacheDir, "pick_2.jpg").apply { writeText("image-v2-bytes") }

        val firstSave = UserMediaStorageManager.saveAvatarImage(
            context = context,
            userId = uid,
            sourceUri = Uri.fromFile(tempInput1),
            previousFilePath = null
        )
        assertTrue(firstSave.isSuccess)
        val firstFile = File(firstSave.getOrThrow().filePath)
        assertTrue(firstFile.exists())

        // Replace with a second file -> old file must be permanently deleted
        val secondSave = UserMediaStorageManager.saveAvatarImage(
            context = context,
            userId = uid,
            sourceUri = Uri.fromFile(tempInput2),
            previousFilePath = firstFile.absolutePath
        )
        assertTrue(secondSave.isSuccess)
        val secondFile = File(secondSave.getOrThrow().filePath)
        assertTrue(secondFile.exists())
        assertFalse("Old avatar file must be permanently deleted on replacement", firstFile.exists())

        // Explicitly delete the remaining file -> must not exist anymore
        val deleted = UserMediaStorageManager.deleteFilePermanently(context, secondFile.absolutePath)
        assertTrue(deleted.isSuccess)
        assertFalse("File must be permanently deleted", secondFile.exists())

        UserMediaStorageManager.deleteAllUserFiles(context, uid)
    }

    @Test
    fun `deleteAllUserFiles permanently wipes user files and shared media cache`() = runTest {
        val uid = "user_test_wipe"
        val srcA = File(context.cacheDir, "src_a.jpg").apply { writeText("avatar") }
        val srcB = File(context.cacheDir, "src_b.mp4").apply { writeText("video") }
        val sharedCacheDir = File(context.cacheDir, "shared_media").apply { mkdirs() }
        val sharedCacheFile = File(sharedCacheDir, "export_1.png").apply { writeText("cached") }

        val avatar = UserMediaStorageManager.saveAvatarImage(context, uid, Uri.fromFile(srcA)).getOrThrow()
        val media = UserMediaStorageManager.saveSubmissionMedia(context, uid, Uri.fromFile(srcB)).getOrThrow()

        assertTrue(File(avatar.filePath).exists())
        assertTrue(File(media.filePath).exists())
        assertTrue(sharedCacheFile.exists())

        val result = UserMediaStorageManager.deleteAllUserFiles(
            context = context,
            userId = uid,
            additionalTrackedPaths = listOf(avatar.filePath, media.filePath)
        )
        assertTrue(result.isSuccess)
        assertFalse(File(avatar.filePath).exists())
        assertFalse(File(media.filePath).exists())
        assertFalse(sharedCacheFile.exists())
    }

    @Test
    fun `safe deletion order executes files first then database then auth and sessions`() = runTest {
        val executionLog = mutableListOf<String>()
        val steps = mutableListOf<AccountDeletionStep>()

        val executor = SafeAccountDeletionExecutor(
            verifyIdentity = {
                executionLog.add("verify")
                Result.success(Unit)
            },
            deleteStorageFilesFirst = {
                executionLog.add("files")
                Result.success(3)
            },
            deleteDatabaseRecordsSecond = {
                executionLog.add("database")
                Result.success(Unit)
            },
            revokeSessionsAndDeleteAuthLast = {
                executionLog.add("sessions_and_auth")
                Result.success(Unit)
            }
        )

        val outcome = executor.execute(
            verification = AccountVerificationInput.Password("secret123"),
            onStepChanged = { steps.add(it) }
        )

        assertTrue(outcome.isSuccess)
        assertEquals(listOf("verify", "files", "database", "sessions_and_auth"), executionLog)
        assertEquals(
            listOf(
                AccountDeletionStep.REAUTHENTICATING,
                AccountDeletionStep.DELETING_STORAGE_FILES,
                AccountDeletionStep.DELETING_DATABASE_RECORDS,
                AccountDeletionStep.REVOKING_SESSIONS_AND_AUTH,
                AccountDeletionStep.COMPLETED
            ),
            steps
        )
    }

    @Test
    fun `safe deletion aborts database and session cleanup when file deletion fails`() = runTest {
        val executionLog = mutableListOf<String>()

        val executor = SafeAccountDeletionExecutor(
            verifyIdentity = {
                executionLog.add("verify")
                Result.success(Unit)
            },
            deleteStorageFilesFirst = {
                executionLog.add("files_failed")
                Result.failure(IOException("Locked storage file"))
            },
            deleteDatabaseRecordsSecond = {
                executionLog.add("database")
                Result.success(Unit)
            },
            revokeSessionsAndDeleteAuthLast = {
                executionLog.add("sessions_and_auth")
                Result.success(Unit)
            }
        )

        val outcome = executor.execute(AccountVerificationInput.Password("secret123"))

        assertTrue(outcome.isFailure)
        assertEquals(listOf("verify", "files_failed"), executionLog)
    }

    @Test
    fun `safe deletion aborts files and database when identity verification fails`() = runTest {
        val executionLog = mutableListOf<String>()

        val executor = SafeAccountDeletionExecutor(
            verifyIdentity = {
                executionLog.add("verify_failed")
                Result.failure(IllegalArgumentException("Wrong password"))
            },
            deleteStorageFilesFirst = {
                executionLog.add("files")
                Result.success(0)
            },
            deleteDatabaseRecordsSecond = {
                executionLog.add("database")
                Result.success(Unit)
            },
            revokeSessionsAndDeleteAuthLast = {
                executionLog.add("sessions_and_auth")
                Result.success(Unit)
            }
        )

        val outcome = executor.execute(AccountVerificationInput.Password("bad"))

        assertTrue(outcome.isFailure)
        assertEquals(listOf("verify_failed"), executionLog)
    }
}
