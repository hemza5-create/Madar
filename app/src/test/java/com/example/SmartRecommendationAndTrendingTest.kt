package com.example

import com.example.data.ContentCatalog
import com.example.data.PersistedUserState
import com.example.model.TopicCategory
import com.example.recommendations.SmartRecommendationEngine
import com.example.trends.DevToArticleDto
import com.example.trends.DevToTrendingApiService
import com.example.trends.DevToUserDto
import com.example.trends.HackerNewsApiService
import com.example.trends.HackerNewsItemDto
import com.example.trends.TrendingContentRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartRecommendationAndTrendingTest {

    @Test
    fun recommendItems_prioritizesExplicitAndImplicitInterests() {
        val persisted = PersistedUserState(
            preferredTopics = setOf(TopicCategory.COMMUNITY),
            likedIds = setOf("vid_bridges_2026"),
            savedIds = emptySet(),
            recentSearchKeywords = listOf("plazas", "bridges")
        )

        val recommendations = SmartRecommendationEngine.recommendItems(
            allItems = ContentCatalog.items,
            persisted = persisted,
            activeSearchQuery = "bridges",
            liveTrendTopics = listOf("Bridges of Culture"),
            maxResults = 5
        )

        assertTrue(recommendations.isNotEmpty())
        assertEquals(TopicCategory.COMMUNITY, recommendations.first().item.category)
        assertTrue(recommendations.all { it.matchScorePercent in 58..99 })
    }

    @Test
    fun recommendItems_marksTrendAlignedItemsAndRespectsMaxResults() {
        val recommendations = SmartRecommendationEngine.recommendItems(
            allItems = ContentCatalog.items,
            persisted = PersistedUserState(),
            liveTrendTopics = listOf("Bridges", "Culture"),
            maxResults = 3
        )

        assertEquals(3, recommendations.size)
        assertTrue(recommendations.any { it.isTrendAligned })
    }

    @Test
    fun trendingContentRepository_mergesDevToAndHackerNewsResults() = runBlocking {
        val fakeDevTo = object : DevToTrendingApiService {
            override suspend fun getTopTrendingArticles(topDays: Int, perPage: Int): List<DevToArticleDto> = listOf(
                DevToArticleDto(
                    id = 101L,
                    title = "Global Renewable Microgrids Scale Fast",
                    description = "Solar and wind storage break records worldwide.",
                    url = "https://dev.to/global/solar-101",
                    reactionsCount = 240,
                    commentsCount = 18,
                    readingTimeMinutes = 5,
                    tagList = listOf("climate", "solar"),
                    user = DevToUserDto(name = "Lina", username = "lina")
                )
            )
        }

        val fakeHn = object : HackerNewsApiService {
            override suspend fun getTopStoryIds(): List<Long> = listOf(555L)

            override suspend fun getStoryItem(id: Long): HackerNewsItemDto = HackerNewsItemDto(
                id = id,
                title = "Open-source Community Localization Standard",
                url = "https://example.org/l10n",
                by = "omar",
                score = 310,
                descendants = 42,
                type = "story"
            )
        }

        val repo = TrendingContentRepository(devToApi = fakeDevTo, hackerNewsApi = fakeHn)
        val result = repo.fetchLiveTrendingContent()

        assertTrue(result.isSuccess)
        val items = result.getOrThrow()
        assertEquals(2, items.size)
        assertTrue(items.all { it.isLiveTrending })
        assertEquals(TopicCategory.NATURE, items[0].category)
        assertEquals("https://dev.to/global/solar-101", items[0].externalSourceUrl)
        assertEquals(TopicCategory.COMMUNITY, items[1].category)
    }

    @Test
    fun trendingContentRepository_returnsRemainingSourceWhenOneApiFails() = runBlocking {
        val failingDevTo = object : DevToTrendingApiService {
            override suspend fun getTopTrendingArticles(topDays: Int, perPage: Int): List<DevToArticleDto> {
                error("Simulated network timeout")
            }
        }
        val workingHn = object : HackerNewsApiService {
            override suspend fun getTopStoryIds(): List<Long> = listOf(777L)
            override suspend fun getStoryItem(id: Long): HackerNewsItemDto = HackerNewsItemDto(
                id = id,
                title = "Design & Culture Archive Release",
                url = "https://example.org/archive",
                by = "sara",
                score = 120,
                descendants = 12
            )
        }

        val repo = TrendingContentRepository(devToApi = failingDevTo, hackerNewsApi = workingHn)
        val result = repo.fetchLiveTrendingContent()

        assertTrue(result.isSuccess)
        val items = result.getOrThrow()
        assertEquals(1, items.size)
        assertEquals("live_hn_777", items.first().id)
        assertEquals(TopicCategory.CULTURE, items.first().category)
    }
}
