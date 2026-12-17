package com.example.news.cache

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_news_articles")
data class CachedNewsArticleEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val title: String,
    val summary: String,
    val link: String,
    val publishedAt: String,
    val publishedAtMs: Long,
    val author: String,
    val categoriesCsv: String,
    val imageUrl: String?,
    val classifiedCategory: String,
    val priorityTier: String,
    val relevanceScore: Double,
    val originTag: String,
    val cachedAtEpochMillis: Long
)

@Dao
interface CachedNewsDao {
    @Query("SELECT * FROM cached_news_articles ORDER BY relevanceScore DESC, publishedAtMs DESC")
    fun observeCachedArticles(): Flow<List<CachedNewsArticleEntity>>

    @Query("SELECT * FROM cached_news_articles ORDER BY relevanceScore DESC, publishedAtMs DESC")
    suspend fun getSnapshot(): List<CachedNewsArticleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedNewsArticleEntity>)

    @Query("DELETE FROM cached_news_articles WHERE cachedAtEpochMillis < :cutoffEpochMillis")
    suspend fun pruneExpired(cutoffEpochMillis: Long)

    @Query(
        """
        DELETE FROM cached_news_articles
        WHERE id NOT IN (
            SELECT id FROM cached_news_articles
            ORDER BY publishedAtMs DESC, cachedAtEpochMillis DESC
            LIMIT :maxKeep
        )
        """
    )
    suspend fun trimToCapacity(maxKeep: Int = 120)

    @Query("DELETE FROM cached_news_articles")
    suspend fun clearAll()
}

@Database(
    entities = [CachedNewsArticleEntity::class],
    version = 1,
    exportSchema = false
)
abstract class NewsCacheDatabase : RoomDatabase() {
    abstract fun cachedNewsDao(): CachedNewsDao

    companion object {
        @Volatile
        private var INSTANCE: NewsCacheDatabase? = null

        fun getInstance(context: Context): NewsCacheDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NewsCacheDatabase::class.java,
                    "madar_news_cache.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
