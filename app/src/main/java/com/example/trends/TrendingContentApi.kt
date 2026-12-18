package com.example.trends

import com.example.R
import com.example.model.ContentType
import com.example.model.MediaContentItem
import com.example.model.MultilingualText
import com.example.model.TopicCategory
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class DevToArticleDto(
    val id: Long,
    val title: String? = null,
    val description: String? = null,
    val url: String? = null,
    @Json(name = "positive_reactions_count") val reactionsCount: Int = 0,
    @Json(name = "comments_count") val commentsCount: Int = 0,
    @Json(name = "reading_time_minutes") val readingTimeMinutes: Int = 3,
    @Json(name = "tag_list") val tagList: List<String> = emptyList(),
    val user: DevToUserDto? = null
)

data class DevToUserDto(
    val name: String? = null,
    val username: String? = null
)

data class HackerNewsItemDto(
    val id: Long,
    val title: String? = null,
    val url: String? = null,
    val by: String? = null,
    val score: Int = 0,
    val descendants: Int = 0,
    val type: String? = null
)

interface DevToTrendingApiService {
    @GET("api/articles")
    suspend fun getTopTrendingArticles(
        @Query("top") topDays: Int = 1,
        @Query("per_page") perPage: Int = 6
    ): List<DevToArticleDto>
}

interface HackerNewsApiService {
    @GET("v0/topstories.json")
    suspend fun getTopStoryIds(): List<Long>

    @GET("v0/item/{id}.json")
    suspend fun getStoryItem(@Path("id") id: Long): HackerNewsItemDto
}

class TrendingContentRepository(
    private val devToApi: DevToTrendingApiService = defaultDevToApi,
    private val hackerNewsApi: HackerNewsApiService = defaultHackerNewsApi
) {

    suspend fun fetchLiveTrendingContent(): Result<List<MediaContentItem>> = withContext(Dispatchers.IO) {
        val devToDeferred = async {
            runCatching { devToApi.getTopTrendingArticles(topDays = 1, perPage = 5) }
                .getOrDefault(emptyList())
                .mapNotNull { mapDevToArticle(it) }
        }

        val hnDeferred = async {
            runCatching {
                val topIds = hackerNewsApi.getTopStoryIds().take(5)
                coroutineScope {
                    topIds.map { id ->
                        async { runCatching { hackerNewsApi.getStoryItem(id) }.getOrNull() }
                    }.awaitAll().filterNotNull()
                }
            }.getOrDefault(emptyList())
                .mapNotNull { mapHackerNewsItem(it) }
        }

        val merged = devToDeferred.await() + hnDeferred.await()
        if (merged.isEmpty()) {
            Result.failure(IllegalStateException("Unable to fetch live trending content APIs"))
        } else {
            Result.success(merged)
        }
    }

    private fun mapDevToArticle(dto: DevToArticleDto): MediaContentItem? {
        val title = dto.title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val summary = dto.description?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Trending global technical & innovation story on DEV Community"
        val authorName = dto.user?.name?.trim()?.takeIf { it.isNotEmpty() } ?: "DEV Global Author"
        val tags = dto.tagList
            .map { "#${it.trim().replace(" ", "_")}" }
            .filter { it.length > 1 }
            .ifEmpty { listOf("#Innovation", "#GlobalTech", "#MadarTrending") }
        val category = inferCategory(title, dto.tagList)
        val imageRes = imageForCategory(category)

        return MediaContentItem(
            id = "live_devto_${dto.id}",
            type = ContentType.ITEM,
            category = category,
            title = MultilingualText(ar = title, en = title),
            summary = MultilingualText(ar = summary, en = summary),
            fullStory = MultilingualText(
                ar = "$summary\n\nالمصدر المباشر (DEV Trending API): ${dto.url.orEmpty()}",
                en = "$summary\n\nLive Source (DEV Trending API): ${dto.url.orEmpty()}"
            ),
            culturalInsight = MultilingualText(
                ar = "تم جلب هذا المحتوى الرائج مباشرةً عبر واجهة DEV.to Trending API (${dto.reactionsCount} تفاعل).",
                en = "Fetched live from DEV.to Trending API (${dto.reactionsCount} reactions)."
            ),
            author = MultilingualText(ar = authorName, en = authorName),
            location = MultilingualText(ar = "مصدر عالمي • DEV API", en = "Global Feed • DEV API"),
            imageRes = imageRes,
            readMinutes = dto.readingTimeMinutes.coerceIn(1, 20),
            baseLikes = dto.reactionsCount.coerceAtLeast(12),
            baseShares = (dto.commentsCount + dto.reactionsCount / 4).coerceAtLeast(4),
            hashtags = (tags + "#MadarLive").distinct().take(5),
            isLiveTrending = true,
            externalSourceUrl = dto.url
        )
    }

    private fun mapHackerNewsItem(dto: HackerNewsItemDto): MediaContentItem? {
        val title = dto.title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val targetUrl = dto.url?.trim()?.takeIf { it.startsWith("http") }
            ?: "https://news.ycombinator.com/item?id=${dto.id}"
        val authorName = dto.by?.trim()?.takeIf { it.isNotEmpty() } ?: "HN Contributor"
        val category = inferCategory(title, emptyList())
        val imageRes = imageForCategory(category)

        return MediaContentItem(
            id = "live_hn_${dto.id}",
            type = ContentType.ITEM,
            category = category,
            title = MultilingualText(ar = title, en = title),
            summary = MultilingualText(
                ar = "موضوع رائج عالمياً (${dto.score} نقطة • ${dto.descendants} تعليق) عبر Hacker News Top API",
                en = "Globally trending discussion (${dto.score} points • ${dto.descendants} comments) via Hacker News API"
            ),
            fullStory = MultilingualText(
                ar = "تصدر هذا الموضوع قائمة المناقشات العالمية على Hacker News API بـ ${dto.score} نقطة و${dto.descendants} مشاركة.\n\nالرابط: $targetUrl",
                en = "Top trending story on Hacker News API with ${dto.score} points and ${dto.descendants} comments.\n\nSource: $targetUrl"
            ),
            culturalInsight = MultilingualText(
                ar = "محتوى تقني وابتكاري مستخرج لحظياً عبر واجهة Hacker News REST API.",
                en = "Real-time innovation & community topic fetched from Hacker News REST API."
            ),
            author = MultilingualText(ar = authorName, en = authorName),
            location = MultilingualText(ar = "عالمي • Hacker News API", en = "Global • Hacker News API"),
            imageRes = imageRes,
            readMinutes = 4,
            baseLikes = dto.score.coerceAtLeast(15),
            baseShares = dto.descendants.coerceAtLeast(5),
            hashtags = listOf("#TrendingNow", "#GlobalInnovation", "#MadarAPI"),
            isLiveTrending = true,
            externalSourceUrl = targetUrl
        )
    }

    private fun inferCategory(title: String, tags: List<String>): TopicCategory {
        val text = (title + " " + tags.joinToString(" ")).lowercase()
        return when {
            listOf("climate", "earth", "ocean", "solar", "forest", "green", "nature", "water")
                .any { it in text } -> TopicCategory.NATURE
            listOf("culture", "history", "art", "music", "design", "language", "heritage")
                .any { it in text } -> TopicCategory.CULTURE
            listOf("community", "people", "global", "open-source", "opensource", "team", "society")
                .any { it in text } -> TopicCategory.COMMUNITY
            else -> TopicCategory.INNOVATION
        }
    }

    private fun imageForCategory(category: TopicCategory): Int = when (category) {
        TopicCategory.CULTURE -> R.drawable.img_story_culture
        TopicCategory.INNOVATION -> R.drawable.img_tech_future
        TopicCategory.NATURE -> R.drawable.img_ocean_nature
        TopicCategory.COMMUNITY, TopicCategory.ALL -> R.drawable.img_hero_global
    }

    companion object {
        private val moshi: Moshi by lazy {
            Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
        }

        private val httpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(7, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(14, TimeUnit.SECONDS)
                .build()
        }

        private val defaultDevToApi: DevToTrendingApiService by lazy {
            Retrofit.Builder()
                .baseUrl("https://dev.to/")
                .client(httpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(DevToTrendingApiService::class.java)
        }

        private val defaultHackerNewsApi: HackerNewsApiService by lazy {
            Retrofit.Builder()
                .baseUrl("https://hacker-news.firebaseio.com/")
                .client(httpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(HackerNewsApiService::class.java)
        }
    }
}
