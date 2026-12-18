package com.example.sync

import android.content.Context
import android.net.Uri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.PreferencesRepository
import com.example.model.SocialPlatform
import com.example.social.SocialPublishRequest
import com.example.social.SocialPublishResult
import com.example.social.UnifiedSocialLibrary
import com.example.social.queue.PublishJobEntity
import com.example.social.queue.PublishJobStatus
import com.example.social.queue.PublishQueueDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.TimeUnit

class SocialPublishWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val jobId = inputData.getString(KEY_JOB_ID) ?: return@withContext Result.failure()
        val db = PublishQueueDatabase.getInstance(applicationContext)
        val dao = db.publishJobDao()
        val job = dao.getJobById(jobId) ?: return@withContext Result.failure()

        if (job.status == PublishJobStatus.CANCELLED) {
            return@withContext Result.success()
        }

        val platform = SocialPlatform.entries.firstOrNull { it.id == job.platformId }
            ?: return@withContext Result.failure()

        dao.updateProgress(
            id = jobId,
            status = PublishJobStatus.RUNNING,
            statusMessage = "جاري النشر غير المتزامن عبر ${platform.labelAr}...",
            remotePostId = job.remotePostId,
            attemptCount = runAttemptCount + 1,
            updatedAtEpochMillis = System.currentTimeMillis()
        )

        val library = UnifiedSocialLibrary()
        val outcome = library.publishDirectViaCloudApi(
            SocialPublishRequest(
                platform = platform,
                title = job.title,
                caption = job.caption,
                mediaUrl = job.mediaUrl,
                localMediaUri = job.localMediaUri?.let { runCatching { Uri.parse(it) }.getOrNull() },
                mimeType = job.mimeType
            )
        )

        val now = System.currentTimeMillis()
        when (outcome) {
            is SocialPublishResult.PublishedViaApi -> {
                dao.updateProgress(
                    id = jobId,
                    status = PublishJobStatus.PUBLISHED_API,
                    statusMessage = outcome.details,
                    remotePostId = outcome.remotePostId,
                    attemptCount = runAttemptCount + 1,
                    updatedAtEpochMillis = now
                )
                PreferencesRepository(applicationContext).incrementShare(platform)
                Result.success(
                    workDataOf(
                        KEY_JOB_ID to jobId,
                        KEY_REMOTE_POST_ID to outcome.remotePostId
                    )
                )
            }

            is SocialPublishResult.AwaitingCredentialsOrPublicMedia -> {
                dao.updateProgress(
                    id = jobId,
                    status = PublishJobStatus.AWAITING_CREDENTIALS,
                    statusMessage = outcome.reasonAr,
                    remotePostId = null,
                    attemptCount = runAttemptCount + 1,
                    updatedAtEpochMillis = now
                )
                Result.success(workDataOf(KEY_JOB_ID to jobId))
            }

            is SocialPublishResult.TransientFailure -> {
                if (runAttemptCount < 2) {
                    dao.updateProgress(
                        id = jobId,
                        status = PublishJobStatus.RETRYING,
                        statusMessage = "إعادة محاولة تلقائية (${runAttemptCount + 1}/3): ${outcome.errorMessage}",
                        remotePostId = null,
                        attemptCount = runAttemptCount + 1,
                        updatedAtEpochMillis = now
                    )
                    Result.retry()
                } else {
                    dao.updateProgress(
                        id = jobId,
                        status = PublishJobStatus.FAILED,
                        statusMessage = outcome.errorMessage,
                        remotePostId = null,
                        attemptCount = runAttemptCount + 1,
                        updatedAtEpochMillis = now
                    )
                    Result.failure()
                }
            }

            is SocialPublishResult.PermanentFailure -> {
                dao.updateProgress(
                    id = jobId,
                    status = PublishJobStatus.FAILED,
                    statusMessage = outcome.errorMessage,
                    remotePostId = null,
                    attemptCount = runAttemptCount + 1,
                    updatedAtEpochMillis = now
                )
                Result.failure()
            }
        }
    }

    companion object {
        const val KEY_JOB_ID = "social_publish_job_id"
        const val KEY_REMOTE_POST_ID = "social_remote_post_id"
    }
}

object SocialAutomationScheduler {

    private val connectedConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun observeQueue(context: Context): Flow<List<PublishJobEntity>> {
        return PublishQueueDatabase.getInstance(context.applicationContext)
            .publishJobDao()
            .observeAllJobs()
    }

    suspend fun enqueuePublishJob(
        context: Context,
        platform: SocialPlatform,
        title: String,
        caption: String,
        mediaUrl: String?,
        localMediaUri: Uri?,
        mimeType: String
    ): String = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val jobId = "pub_${platform.id}_${UUID.randomUUID().toString().take(8)}"
        val workRequest = OneTimeWorkRequestBuilder<SocialPublishWorker>()
            .setConstraints(connectedConstraints)
            .setInputData(workDataOf(SocialPublishWorker.KEY_JOB_ID to jobId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag("social_publish_${platform.id}")
            .build()

        val now = System.currentTimeMillis()
        val entity = PublishJobEntity(
            id = jobId,
            workRequestId = workRequest.id.toString(),
            platformId = platform.id,
            title = title,
            caption = caption,
            mediaUrl = mediaUrl,
            localMediaUri = localMediaUri?.toString(),
            mimeType = mimeType,
            status = PublishJobStatus.QUEUED,
            remotePostId = null,
            statusMessage = "في قائمة الانتظار غير المتزامنة...",
            attemptCount = 0,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now
        )
        PublishQueueDatabase.getInstance(appContext).publishJobDao().upsert(entity)
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            jobId,
            ExistingWorkPolicy.REPLACE,
            workRequest
        )
        jobId
    }

    suspend fun enqueueCampaign(
        context: Context,
        platforms: List<SocialPlatform>,
        title: String,
        captionProvider: (SocialPlatform) -> String,
        mediaUrl: String?,
        localMediaUri: Uri?,
        mimeType: String
    ): List<String> = withContext(Dispatchers.IO) {
        platforms.map { platform ->
            enqueuePublishJob(
                context = context,
                platform = platform,
                title = title,
                caption = captionProvider(platform),
                mediaUrl = mediaUrl,
                localMediaUri = localMediaUri,
                mimeType = mimeType
            )
        }
    }

    suspend fun retryJob(context: Context, jobId: String) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val dao = PublishQueueDatabase.getInstance(appContext).publishJobDao()
        val existing = dao.getJobById(jobId) ?: return@withContext
        val workRequest = OneTimeWorkRequestBuilder<SocialPublishWorker>()
            .setConstraints(connectedConstraints)
            .setInputData(workDataOf(SocialPublishWorker.KEY_JOB_ID to jobId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        dao.upsert(
            existing.copy(
                workRequestId = workRequest.id.toString(),
                status = PublishJobStatus.QUEUED,
                statusMessage = "تمت إعادة الجدولة بالخلفية...",
                updatedAtEpochMillis = System.currentTimeMillis()
            )
        )
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            jobId,
            ExistingWorkPolicy.REPLACE,
            workRequest
        )
    }

    suspend fun cancelAndRemoveJob(context: Context, jobId: String) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        WorkManager.getInstance(appContext).cancelUniqueWork(jobId)
        PublishQueueDatabase.getInstance(appContext).publishJobDao().deleteById(jobId)
    }

    suspend fun clearFinishedJobs(context: Context) = withContext(Dispatchers.IO) {
        PublishQueueDatabase.getInstance(context.applicationContext)
            .publishJobDao()
            .clearFinished()
    }

    suspend fun cancelAllAndClearQueue(context: Context) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val workManager = WorkManager.getInstance(appContext)
        SocialPlatform.entries.forEach { platform ->
            workManager.cancelAllWorkByTag("social_publish_${platform.id}")
        }
        PublishQueueDatabase.getInstance(appContext).publishJobDao().deleteAll()
    }
}
