package com.example

import com.example.model.TopicCategory
import com.example.news.GlobalNewsRssRepository
import com.example.news.LocalNewsProcessor
import com.example.news.NewsDataOrigin
import com.example.news.NewsPriorityTier
import com.example.news.NewsPublisherSource
import com.example.news.NewsRegionGroup
import com.example.news.NewsRepositoryCoordinator
import com.example.news.NewsSortOrder
import com.example.news.ProcessedNewsArticle
import com.example.news.RssNewsArticle
import com.example.news.ServerNewsApiClient
import com.example.news.cache.CachedNewsArticleEntity
import com.example.news.cache.CachedNewsDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalNewsPipelineTest {

    private class FakeCachedNewsDao : CachedNewsDao {
        private val items = linkedMapOf<String, CachedNewsArticleEntity>()
        private val flow = MutableStateFlow<List<CachedNewsArticleEntity>>(emptyList())

        override fun observeCachedArticles(): Flow<List<CachedNewsArticleEntity>> = flow

        override suspend fun getSnapshot(): List<CachedNewsArticleEntity> =
            items.values.sortedWith(
                compareByDescending<CachedNewsArticleEntity> { it.relevanceScore }
                    .thenByDescending { it.publishedAtMs }
            )

        override suspend fun upsertAll(items: List<CachedNewsArticleEntity>) {
            items.forEach { this.items[it.id] = it }
            flow.value = getSnapshot()
        }

        override suspend fun pruneExpired(cutoffEpochMillis: Long) {
            val toRemove = items.values.filter { it.cachedAtEpochMillis < cutoffEpochMillis }.map { it.id }
            toRemove.forEach { items.remove(it) }
            flow.value = getSnapshot()
        }

        override suspend fun trimToCapacity(maxKeep: Int) {
            if (items.size <= maxKeep) return
            val keepIds = items.values
                .sortedWith(
                    compareByDescending<CachedNewsArticleEntity> { it.publishedAtMs }
                        .thenByDescending { it.cachedAtEpochMillis }
                )
                .take(maxKeep)
                .map { it.id }
                .toSet()
            items.keys.retainAll(keepIds)
            flow.value = getSnapshot()
        }

        override suspend fun clearAll() {
            items.clear()
            flow.value = emptyList()
        }
    }

    @Test
    fun serverNewsApiClientRejectsPlaceholderAndParsesServerJsonPayload() = runBlocking {
        val unconfigured = ServerNewsApiClient(serverUrlProvider = { "YOUR_MADAR_NEWS_SERVER_URL" })
        assertFalse(unconfigured.isServerEndpointConfigured())
        assertTrue(unconfigured.fetchProcessedArticles().isFailure)

        val sampleServerJson = """
            {
              "status": "ok",
              "generatedAtMs": 1765980000000,
              "count": 2,
              "articles": [
                {
                  "id": "srv_1",
                  "title": "عاجل: قمة الذكاء الاصطناعي والابتكار التقني",
                  "link": "https://www.aljazeera.net/news/tech/1",
                  "summary": "مناقشات موسعة حول مستقبل التكنولوجيا والاقتصاد الرقمي.",
                  "publishedAtIso": "2026-12-17T09:10:00.000Z",
                  "publishedAtMs": 1765980600000,
                  "sourceId": "aljazeera",
                  "sourceName": "Al Jazeera",
                  "country": "Qatar",
                  "region": "middle_east_world"
                },
                {
                  "id": "srv_2",
                  "title": "Ocean Solar Clean Energy Milestone",
                  "link": "https://www.theguardian.com/world/energy-2",
                  "summary": "Renewable climate accord reaches record ocean energy output.",
                  "publishedAtIso": "2026-12-17T08:00:00.000Z",
                  "publishedAtMs": 1765976400000,
                  "sourceId": "guardian",
                  "sourceName": "The Guardian",
                  "country": "UK",
                  "region": "global"
                }
              ]
            }
        """.trimIndent()

        var capturedUrl = ""
        val client = ServerNewsApiClient(
            serverUrlProvider = { "https://europe-west2-madar.cloudfunctions.net/getProcessedNewsFeed" },
            fetchJsonOverride = { url ->
                capturedUrl = url
                sampleServerJson
            }
        )

        assertTrue(client.isServerEndpointConfigured())
        val result = client.fetchProcessedArticles(region = NewsRegionGroup.GLOBAL, limit = 20)
        assertTrue(result.isSuccess)
        assertTrue(capturedUrl.contains("region=global"))
        assertTrue(capturedUrl.contains("limit=20"))

        val articles = result.getOrThrow()
        assertEquals(2, articles.size)
        assertEquals(NewsPublisherSource.AL_JAZEERA, articles[0].source)
        assertEquals(1765980600000L, articles[0].publishedAtMs)
    }

    @Test
    fun localNewsProcessorClassifiesDeduplicatesAndSortsOffUiThread() = runBlocking {
        val nowMs = 1_766_000_000_000L
        val raw = listOf(
            RssNewsArticle(
                id = "a1",
                source = NewsPublisherSource.BBC,
                title = "New AI Chip Breakthrough",
                summary = "Tech markets surge after science lab announcement.",
                link = "https://www.bbc.com/news/tech-1",
                publishedAt = "1h ago",
                author = "BBC",
                publishedAtMs = nowMs - 2 * 3_600_000L
            ),
            RssNewsArticle(
                id = "a1_dup",
                source = NewsPublisherSource.BBC,
                title = "New AI Chip Breakthrough Duplicate",
                summary = "Duplicate link should be skipped locally.",
                link = "https://www.bbc.com/news/tech-1",
                publishedAt = "1h ago",
                author = "BBC",
                publishedAtMs = nowMs - 2 * 3_600_000L
            ),
            RssNewsArticle(
                id = "a2",
                source = NewsPublisherSource.AL_JAZEERA,
                title = "عاجل: مبادرة المناخ والطاقة النظيفة",
                summary = "قمة حول البيئة والطقس والمحيطات.",
                link = "https://www.aljazeera.net/climate-2",
                publishedAt = "10m ago",
                author = "Al Jazeera",
                publishedAtMs = nowMs - 600_000L
            ),
            RssNewsArticle(
                id = "a3",
                source = NewsPublisherSource.NHK,
                title = "Traditional Art Festival Opens in Kyoto",
                summary = "Cultural heritage museum celebrates music and cinema.",
                link = "https://www3.nhk.or.jp/culture-3",
                publishedAt = "20h ago",
                author = "NHK",
                publishedAtMs = nowMs - 20 * 3_600_000L
            )
        )

        val processed = LocalNewsProcessor.classifyAndScoreBatch(
            articles = raw,
            originTag = NewsDataOrigin.SERVER_API.id,
            preferredTopics = setOf(TopicCategory.NATURE),
            nowMs = nowMs
        )

        assertEquals(3, processed.size)
        val bbc = processed.first { it.article.source == NewsPublisherSource.BBC }
        val aj = processed.first { it.article.source == NewsPublisherSource.AL_JAZEERA }
        val nhk = processed.first { it.article.source == NewsPublisherSource.NHK }

        assertEquals(TopicCategory.INNOVATION, bbc.topicCategory)
        assertEquals(TopicCategory.NATURE, aj.topicCategory)
        assertEquals(NewsPriorityTier.BREAKING, aj.priorityTier)
        assertEquals(TopicCategory.CULTURE, nhk.topicCategory)

        val smartSorted = LocalNewsProcessor.filterAndSort(
            items = processed,
            sortOrder = NewsSortOrder.SMART_RANKED,
            preferredTopics = setOf(TopicCategory.NATURE),
            nowMs = nowMs
        )
        assertEquals("a2", smartSorted.first().article.id)

        val regionFiltered = LocalNewsProcessor.filterAndSort(
            items = processed,
            sortOrder = NewsSortOrder.LATEST,
            selectedRegion = NewsRegionGroup.MIDDLE_EAST_WORLD,
            nowMs = nowMs
        )
        assertEquals(2, regionFiltered.size)
        assertEquals("a2", regionFiltered[0].article.id)
        assertEquals("a3", regionFiltered[1].article.id)
    }

    @Test
    fun repositoryCoordinatorPrefersServerFeedCachesLocallyAndSupportsInstantCacheRead() = runBlocking {
        val dao = FakeCachedNewsDao()
        val serverClient = ServerNewsApiClient(
            serverUrlProvider = { "https://europe-west2-madar.cloudfunctions.net/getProcessedNewsFeed" },
            fetchJsonOverride = {
                """
                {
                  "status": "ok",
                  "generatedAtMs": 1766000000000,
                  "count": 1,
                  "articles": [
                    {
                      "id": "srv_dw_1",
                      "title": "Germany Clean Energy Grid",
                      "link": "https://www.dw.com/en/energy-1",
                      "summary": "Solar and wind output reaches new milestone.",
                      "publishedAtIso": "2026-12-17T09:00:00.000Z",
                      "publishedAtMs": 1766000000000,
                      "sourceId": "dw",
                      "sourceName": "Deutsche Welle",
                      "country": "Germany",
                      "region": "middle_east_world"
                    }
                  ]
                }
                """.trimIndent()
            }
        )
        val fallbackRss = GlobalNewsRssRepository(
            fetchFeedText = { throw AssertionError("Direct RSS should not be called when Server endpoint succeeds") }
        )

        val coordinator = NewsRepositoryCoordinator(
            cachedNewsDao = dao,
            serverApiClient = serverClient,
            fallbackRssRepo = fallbackRss
        )

        val syncResult = coordinator.refreshAndCache(preferredTopics = setOf(TopicCategory.NATURE))
        assertTrue(syncResult.isSuccess)
        val payload = syncResult.getOrThrow()
        assertEquals(NewsDataOrigin.SERVER_API, payload.telemetry.dataOrigin)
        assertEquals(1, payload.processedArticles.size)
        assertEquals(TopicCategory.NATURE, payload.processedArticles.first().topicCategory)

        // Instant snapshot reads from local cache without network calls
        val cachedSnapshot = coordinator.loadInitialCacheSnapshot()
        assertEquals(1, cachedSnapshot.size)
        assertEquals("srv_dw_1", cachedSnapshot.first().article.id)
    }
}
