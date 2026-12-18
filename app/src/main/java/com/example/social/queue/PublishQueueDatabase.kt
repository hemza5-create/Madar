package com.example.social.queue

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

object PublishJobStatus {
    const val QUEUED = "QUEUED"
    const val RUNNING = "RUNNING"
    const val RETRYING = "RETRYING"
    const val PUBLISHED_API = "PUBLISHED_API"
    const val AWAITING_CREDENTIALS = "AWAITING_CREDENTIALS"
    const val FAILED = "FAILED"
    const val CANCELLED = "CANCELLED"
}

@Entity(tableName = "social_publish_jobs")
data class PublishJobEntity(
    @androidx.room.PrimaryKey val id: String,
    val workRequestId: String,
    val platformId: String,
    val title: String,
    val caption: String,
    val mediaUrl: String?,
    val localMediaUri: String?,
    val mimeType: String,
    val status: String,
    val remotePostId: String?,
    val statusMessage: String,
    val attemptCount: Int,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

@Dao
interface PublishJobDao {
    @Query("SELECT * FROM social_publish_jobs ORDER BY createdAtEpochMillis DESC")
    fun observeAllJobs(): Flow<List<PublishJobEntity>>

    @Query("SELECT * FROM social_publish_jobs WHERE id = :id LIMIT 1")
    suspend fun getJobById(id: String): PublishJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: PublishJobEntity)

    @Query(
        """
        UPDATE social_publish_jobs
        SET status = :status,
            statusMessage = :statusMessage,
            remotePostId = :remotePostId,
            attemptCount = :attemptCount,
            updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE id = :id
        """
    )
    suspend fun updateProgress(
        id: String,
        status: String,
        statusMessage: String,
        remotePostId: String?,
        attemptCount: Int,
        updatedAtEpochMillis: Long
    )

    @Query("DELETE FROM social_publish_jobs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query(
        """
        DELETE FROM social_publish_jobs
        WHERE status IN ('PUBLISHED_API', 'FAILED', 'CANCELLED')
        """
    )
    suspend fun clearFinished()

    @Query("DELETE FROM social_publish_jobs")
    suspend fun deleteAll()

    @Query("SELECT localMediaUri FROM social_publish_jobs WHERE localMediaUri IS NOT NULL")
    suspend fun getAllLocalMediaUris(): List<String>
}

@Database(
    entities = [PublishJobEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PublishQueueDatabase : RoomDatabase() {
    abstract fun publishJobDao(): PublishJobDao

    companion object {
        @Volatile
        private var INSTANCE: PublishQueueDatabase? = null

        fun getInstance(context: Context): PublishQueueDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PublishQueueDatabase::class.java,
                    "madar_social_queue.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
