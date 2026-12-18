package com.example.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.PreferencesRepository
import com.example.data.SubmissionRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import java.util.concurrent.TimeUnit

data class SyncCompletionEvent(
    val timestampMillis: Long,
    val syncedCount: Int,
    val source: String
)

class DataRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = PreferencesRepository(applicationContext)
        val persisted = prefsRepo.userState.first()
        val source = inputData.getString(KEY_SOURCE) ?: SOURCE_PERIODIC

        if (source == SOURCE_PERIODIC && !persisted.autoRefreshEnabled) {
            return Result.success()
        }

        val currentUid = Firebase.auth.currentUser?.uid
        val now = System.currentTimeMillis()

        if (currentUid.isNullOrBlank()) {
            prefsRepo.updateSyncTelemetry(
                epochMillis = now,
                status = "CACHED",
                source = source,
                syncedCount = persisted.lastSyncedCount
            )
            return Result.success()
        }

        val submissionRepo = SubmissionRepository(applicationContext)
        val syncResult = submissionRepo.refreshAndRecordSync(
            userId = currentUid,
            source = source,
            autoRefreshEnabled = persisted.autoRefreshEnabled
        )

        return if (syncResult.isSuccess) {
            val count = syncResult.getOrDefault(0)
            prefsRepo.updateSyncTelemetry(
                epochMillis = now,
                status = "SUCCESS",
                source = source,
                syncedCount = count
            )
            Result.success(
                workDataOf(
                    KEY_SYNCED_COUNT to count,
                    KEY_SYNC_TIMESTAMP to now,
                    KEY_SOURCE to source
                )
            )
        } else {
            prefsRepo.updateSyncTelemetry(
                epochMillis = now,
                status = "CACHED",
                source = source,
                syncedCount = persisted.lastSyncedCount
            )
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }

    companion object {
        const val KEY_SOURCE = "sync_source"
        const val KEY_SYNCED_COUNT = "synced_count"
        const val KEY_SYNC_TIMESTAMP = "sync_timestamp"
        const val SOURCE_PERIODIC = "periodic_worker"
        const val SOURCE_MANUAL = "manual_refresh"
    }
}

object BackgroundSyncScheduler {
    private const val PERIODIC_WORK_NAME = "madar_periodic_data_refresh"
    private const val IMMEDIATE_WORK_NAME = "madar_immediate_data_refresh"

    private val networkConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun schedulePeriodicRefresh(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            return
        }
        val periodicRequest = PeriodicWorkRequestBuilder<DataRefreshWorker>(
            15, TimeUnit.MINUTES
        )
            .setConstraints(networkConstraints)
            .setInputData(workDataOf(DataRefreshWorker.KEY_SOURCE to DataRefreshWorker.SOURCE_PERIODIC))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicRequest
        )
    }

    fun triggerImmediateRefresh(
        context: Context,
        source: String = DataRefreshWorker.SOURCE_MANUAL
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val oneTimeRequest = OneTimeWorkRequestBuilder<DataRefreshWorker>()
            .setConstraints(networkConstraints)
            .setInputData(workDataOf(DataRefreshWorker.KEY_SOURCE to source))
            .build()

        workManager.enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            oneTimeRequest
        )
    }

    fun observeIsSyncing(context: Context): Flow<Boolean> {
        val workManager = WorkManager.getInstance(context.applicationContext)
        return combine(
            workManager.getWorkInfosForUniqueWorkFlow(IMMEDIATE_WORK_NAME),
            workManager.getWorkInfosForUniqueWorkFlow(PERIODIC_WORK_NAME)
        ) { immediateInfos, periodicInfos ->
            (immediateInfos + periodicInfos).any { it.state == WorkInfo.State.RUNNING }
        }.distinctUntilChanged()
    }

    fun observeSyncCompletions(context: Context): Flow<SyncCompletionEvent> {
        val workManager = WorkManager.getInstance(context.applicationContext)
        return combine(
            workManager.getWorkInfosForUniqueWorkFlow(IMMEDIATE_WORK_NAME),
            workManager.getWorkInfosForUniqueWorkFlow(PERIODIC_WORK_NAME)
        ) { immediateInfos, periodicInfos ->
            (immediateInfos + periodicInfos)
                .filter { it.state == WorkInfo.State.SUCCEEDED }
                .mapNotNull { info ->
                    val ts = info.outputData.getLong(DataRefreshWorker.KEY_SYNC_TIMESTAMP, 0L)
                    if (ts <= 0L) null
                    else SyncCompletionEvent(
                        timestampMillis = ts,
                        syncedCount = info.outputData.getInt(DataRefreshWorker.KEY_SYNCED_COUNT, 0),
                        source = info.outputData.getString(DataRefreshWorker.KEY_SOURCE)
                            ?: DataRefreshWorker.SOURCE_PERIODIC
                    )
                }
                .maxByOrNull { it.timestampMillis }
        }
            .mapNotNull { it }
            .distinctUntilChanged()
    }

    fun cancelAllWork(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
        workManager.cancelUniqueWork(IMMEDIATE_WORK_NAME)
    }
}
