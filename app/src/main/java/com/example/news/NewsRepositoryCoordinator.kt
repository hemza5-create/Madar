package com.example.news

import android.content.Context
import com.example.model.TopicCategory
import com.example.news.cache.CachedNewsDao
import com.example.news.cache.NewsCacheDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class NewsPipelineTelemetry(
    val dataOrigin: NewsDataOrigin = NewsDataOrigin.LOCAL_CACHE,
    val cachedArticleCount: Int = 0,
    val localProcessingMs: Long = 0L,
    val lastSyncedEpochMillis: Long = 0L
)

data class NewsRefreshSyncResult(
    val processedArticles: List<ProcessedNewsArticle>,
    val sourceStatuses: List<NewsSourceFeedStatus>,
    val telemetry: NewsPipelineTelemetry
)

/**
 * Decoupled repository coordinator connecting:
 * 1) Server-processed JSON endpoint (Firebase Cloud Function / Firestore store)
 * 2) Direct RSS fallback when the server URL is not yet configured
 * 3) Room SQLite local cache for instant zero-latency UI startup
 * 4) LocalNewsProcessor for off-main-thread classification & ranking
 */
class NewsRepositoryCoordinator(
    private val cachedNewsDao: CachedNewsDao,
    private val serverApiClient: ServerNewsApiClient = ServerNewsApiClient(),
    private val fallbackRssRepo: GlobalNewsRssRepository = GlobalNewsRssRepository()
) {
    constructor(context: Context) : this(
        cachedNewsDao = NewsCacheDatabase.getInstance(context).cachedNewsDao()
    )

    fun observeCachedProcessedArticles(): Flow<List<ProcessedNewsArticle>> =
        cachedNewsDao.observeCachedArticles().map { entities ->
            entities.mapNotNull { ProcessedNewsArticle.fromCacheEntity(it) }
        }

    suspend fun loadInitialCacheSnapshot(): List<ProcessedNewsArticle> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cutoff = now - CACHE_TTL_MS
        cachedNewsDao.pruneExpired(cutoff)
        cachedNewsDao.getSnapshot().mapNotNull { ProcessedNewsArticle.fromCacheEntity(it) }
    }

    suspend fun refreshAndCache(
        preferredTopics: Set<TopicCategory> = emptySet(),
        searchKeywords: List<String> = emptyList(),
        maxItemsPerSource: Int = 4
    ): Result<NewsRefreshSyncResult> {
        val startNs = System.nanoTime()

        // Step 1: Prefer compact server-processed JSON articles (zero on-device XML load)
        val serverResult = serverApiClient.fetchProcessedArticles(limit = maxItemsPerSource * NewsPublisherSource.entries.size)
        val rawArticles: List<RssNewsArticle>
        val statuses: List<NewsSourceFeedStatus>
        val origin: NewsDataOrigin

        if (serverResult.isSuccess) {
            rawArticles = serverResult.getOrDefault(emptyList())
            val countsBySource = rawArticles.groupingBy { it.source }.eachCount()
            statuses = NewsPublisherSource.entries.map { src ->
                val count = countsBySource[src] ?: 0
                NewsSourceFeedStatus(
                    source = src,
                    activeFeedUrl = "server://getProcessedNewsFeed",
                    articleCount = count,
                    isSuccess = count > 0
                )
            }
            origin = NewsDataOrigin.SERVER_API
        } else {
            // Step 2: Transparently fall back to direct RSS matrix when server URL isn't configured/reachable
            val fallbackResult = fallbackRssRepo.fetchAllFeeds(maxItemsPerSource = maxItemsPerSource)
            if (fallbackResult.isFailure) {
                return Result.failure(
                    fallbackResult.exceptionOrNull()
                        ?: IllegalStateException("Both server feed and direct RSS feeds unavailable")
                )
            }
            val payload = fallbackResult.getOrThrow()
            rawArticles = payload.articles
            statuses = payload.statuses
            origin = NewsDataOrigin.DIRECT_RSS
        }

        // Step 3: Classify, score, and deduplicate locally off the UI thread (Dispatchers.Default)
        val nowMs = System.currentTimeMillis()
        val processed = LocalNewsProcessor.classifyAndScoreBatch(
            articles = rawArticles,
            originTag = origin.id,
            preferredTopics = preferredTopics,
            searchKeywords = searchKeywords,
            nowMs = nowMs
        )

        // Step 4: Persist locally to Room SQLite cache & evict stale/excess records
        withContext(Dispatchers.IO) {
            cachedNewsDao.upsertAll(processed.map { it.toCacheEntity() })
            cachedNewsDao.pruneExpired(nowMs - CACHE_TTL_MS)
            cachedNewsDao.trimToCapacity(MAX_CACHED_ARTICLES)
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return Result.success(
            NewsRefreshSyncResult(
                processedArticles = processed,
                sourceStatuses = statuses,
                telemetry = NewsPipelineTelemetry(
                    dataOrigin = origin,
                    cachedArticleCount = processed.size,
                    localProcessingMs = elapsedMs,
                    lastSyncedEpochMillis = nowMs
                )
            )
        )
    }

    companion object {
        const val CACHE_TTL_MS = 48L * 3_600_000L
        const val MAX_CACHED_ARTICLES = 120
    }
}
