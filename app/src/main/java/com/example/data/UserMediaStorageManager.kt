package com.example.data

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

data class StoredMediaFile(
    val filePath: String,
    val mimeType: String,
    val sizeBytes: Long
)

object UserMediaStorageManager {
    private const val MAX_MEDIA_BYTES = 50L * 1024L * 1024L
    private const val USERS_DIR = "users"
    private const val SHARED_MEDIA_CACHE_DIR = "shared_media"
    private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

    internal fun userRootDir(context: Context, userId: String): File {
        val safeUid = sanitizeSegment(userId)
        return File(File(context.applicationContext.filesDir, USERS_DIR), safeUid)
    }

    internal fun avatarDir(context: Context, userId: String): File =
        File(userRootDir(context, userId), "avatar")

    internal fun submissionsDir(context: Context, userId: String): File =
        File(userRootDir(context, userId), "submissions")

    private fun sanitizeSegment(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty() && SAFE_ID_REGEX.matches(trimmed)) {
            "Invalid user identifier for storage path"
        }
        return trimmed
    }

    private fun resolveExtensionAndMime(context: Context, uri: Uri, defaultMime: String): Pair<String, String> {
        val resolver = context.applicationContext.contentResolver
        val detectedMime = runCatching { resolver.getType(uri) }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: defaultMime
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(detectedMime)
            ?.lowercase()
            ?.takeIf { it.matches(Regex("^[a-z0-9]{1,8}$")) }
            ?: when {
                detectedMime.startsWith("video/") -> "mp4"
                detectedMime == "image/png" -> "png"
                detectedMime == "image/webp" -> "webp"
                else -> "jpg"
            }
        return ext to detectedMime
    }

    private fun isInsideManagedStorage(context: Context, candidate: File): Boolean {
        val appContext = context.applicationContext
        val canonicalCandidate = runCatching { candidate.canonicalFile }.getOrNull() ?: return false
        val allowedRoots = listOf(appContext.filesDir, appContext.cacheDir)
            .mapNotNull { runCatching { it.canonicalFile }.getOrNull() }
        return allowedRoots.any { root ->
            canonicalCandidate.path == root.path ||
                canonicalCandidate.path.startsWith(root.path + File.separator)
        }
    }

    suspend fun saveAvatarImage(
        context: Context,
        userId: String,
        sourceUri: Uri,
        previousFilePath: String? = null
    ): Result<StoredMediaFile> = saveMediaToDir(
        context = context,
        targetDir = avatarDir(context, userId),
        prefix = "avatar",
        sourceUri = sourceUri,
        defaultMime = "image/jpeg",
        previousFilePath = previousFilePath
    )

    suspend fun saveSubmissionMedia(
        context: Context,
        userId: String,
        sourceUri: Uri,
        previousFilePath: String? = null
    ): Result<StoredMediaFile> = saveMediaToDir(
        context = context,
        targetDir = submissionsDir(context, userId),
        prefix = "media",
        sourceUri = sourceUri,
        defaultMime = "image/jpeg",
        previousFilePath = previousFilePath
    )

    private suspend fun saveMediaToDir(
        context: Context,
        targetDir: File,
        prefix: String,
        sourceUri: Uri,
        defaultMime: String,
        previousFilePath: String?
    ): Result<StoredMediaFile> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        var createdFile: File? = null
        try {
            if (!targetDir.exists() && !targetDir.mkdirs()) {
                return@withContext Result.failure(IOException("Unable to create storage directory"))
            }

            val (ext, mimeType) = resolveExtensionAndMime(appContext, sourceUri, defaultMime)
            val destination = File(targetDir, "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}.$ext")
            createdFile = destination

            val inputStream = appContext.contentResolver.openInputStream(sourceUri)
                ?: return@withContext Result.failure(IOException("Cannot open selected file"))

            var totalBytes = 0L
            inputStream.use { input ->
                destination.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        if (totalBytes > MAX_MEDIA_BYTES) {
                            throw IOException("Selected file exceeds 50 MB limit")
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }

            if (totalBytes <= 0L || !destination.exists()) {
                runCatching { destination.delete() }
                return@withContext Result.failure(IOException("Selected file is empty"))
            }

            if (!previousFilePath.isNullOrBlank() && previousFilePath != destination.absolutePath) {
                val deleteOld = deleteFilePermanently(appContext, previousFilePath)
                if (deleteOld.isFailure) {
                    runCatching { destination.delete() }
                    return@withContext Result.failure(
                        deleteOld.exceptionOrNull()
                            ?: IOException("Could not permanently delete replaced file")
                    )
                }
            }

            Result.success(
                StoredMediaFile(
                    filePath = destination.absolutePath,
                    mimeType = mimeType,
                    sizeBytes = totalBytes
                )
            )
        } catch (t: Throwable) {
            createdFile?.let { runCatching { if (it.exists()) it.delete() } }
            Result.failure(t)
        }
    }

    suspend fun deleteFilePermanently(context: Context, filePath: String?): Result<Boolean> =
        withContext(Dispatchers.IO) {
            if (filePath.isNullOrBlank()) return@withContext Result.success(false)
            try {
                val target = resolveSafeLocalFile(context, filePath)
                    ?: return@withContext Result.failure(
                        SecurityException("Refused to delete path outside app-managed storage")
                    )
                if (!target.exists()) {
                    return@withContext Result.success(false)
                }
                val deleted = if (target.isDirectory) {
                    target.deleteRecursively()
                } else {
                    target.delete()
                }
                if (!deleted || target.exists()) {
                    Result.failure(IOException("Failed to permanently delete file: ${target.name}"))
                } else {
                    Result.success(true)
                }
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

    internal fun resolveSafeLocalFile(context: Context, rawPath: String): File? {
        val parsed = runCatching {
            val trimmed = rawPath.trim()
            if (trimmed.startsWith("file://")) {
                File(requireNotNull(Uri.parse(trimmed).path))
            } else {
                File(trimmed)
            }
        }.getOrNull() ?: return null
        return if (isInsideManagedStorage(context, parsed)) parsed else null
    }

    suspend fun deleteAllUserFiles(
        context: Context,
        userId: String,
        additionalTrackedPaths: List<String> = emptyList()
    ): Result<Int> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        var deletedCount = 0
        try {
            // 1. Delete explicitly tracked local files (avatar, submissions, queued share attachments)
            additionalTrackedPaths
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .forEach { path ->
                    val target = resolveSafeLocalFile(appContext, path)
                    if (target != null && target.exists()) {
                        val removed = if (target.isDirectory) target.deleteRecursively() else target.delete()
                        if (!removed || target.exists()) {
                            throw IOException("Failed to delete tracked file: ${target.name}")
                        }
                        deletedCount++
                    }
                }

            // 2. Recursively delete entire per-user directory filesDir/users/{uid}/
            val userDir = userRootDir(appContext, userId)
            if (userDir.exists()) {
                val filesCount = userDir.walkBottomUp().count { it.isFile }
                val deletedDir = userDir.deleteRecursively()
                if (!deletedDir || userDir.exists()) {
                    throw IOException("Failed to delete user storage directory")
                }
                deletedCount += filesCount
            }

            // 3. Purge temporary exported share media cache directory
            val shareCacheDir = File(appContext.cacheDir, SHARED_MEDIA_CACHE_DIR)
            if (shareCacheDir.exists()) {
                val cacheFilesCount = shareCacheDir.walkBottomUp().count { it.isFile }
                if (!shareCacheDir.deleteRecursively() || shareCacheDir.exists()) {
                    throw IOException("Failed to clear temporary media cache")
                }
                deletedCount += cacheFilesCount
            }

            Result.success(deletedCount)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
