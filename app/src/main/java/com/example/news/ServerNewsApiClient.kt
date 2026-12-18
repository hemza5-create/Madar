package com.example.news

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class ServerProcessedArticleDto(
    val id: String = "",
    val title: String = "",
    val link: String = "",
    val summary: String = "",
    val publishedAtIso: String = "",
    val publishedAtMs: Long = 0L,
    val sourceId: String = "",
    val sourceName: String = "",
    val country: String = "",
    val region: String = ""
)

data class ServerProcessedNewsResponse(
    val status: String = "",
    @Json(name = "generatedAtMs") val generatedAtMs: Long = 0L,
    val count: Int = 0,
    val articles: List<ServerProcessedArticleDto> = emptyList()
)

class ServerNewsApiClient(
    private val httpClient: OkHttpClient = defaultHttpClient,
    private val serverUrlProvider: () -> String = { BuildConfig.MADAR_NEWS_SERVER_URL.trim() },
    private val fetchJsonOverride: ((String) -> String?)? = null
) {

    fun isServerEndpointConfigured(): Boolean {
        val url = serverUrlProvider().trim()
        if (url.isBlank()) return false
        if (url.startsWith("YOUR_", ignoreCase = true)) return false
        if (url.equals("configure_in_secrets_panel", ignoreCase = true)) return false
        return url.startsWith("https://", ignoreCase = true) ||
            url.startsWith("http://", ignoreCase = true)
    }

    suspend fun fetchProcessedArticles(
        region: NewsRegionGroup? = null,
        source: NewsPublisherSource? = null,
        limit: Int = 44
    ): Result<List<RssNewsArticle>> = withContext(Dispatchers.IO) {
        val baseUrl = serverUrlProvider().trim()
        if (!isServerEndpointConfigured()) {
            return@withContext Result.failure(
                IllegalStateException("MADAR_NEWS_SERVER_URL is not configured")
            )
        }

        val requestUrl = buildRequestUrl(baseUrl, region, source, limit)
        try {
            val rawJson = if (fetchJsonOverride != null) {
                fetchJsonOverride.invoke(requestUrl)
            } else {
                executeGet(requestUrl)
            }
            if (rawJson.isNullOrBlank()) {
                return@withContext Result.failure(IllegalStateException("Empty server feed response"))
            }

            val parsed = responseAdapter.fromJson(rawJson)
                ?: return@withContext Result.failure(IllegalStateException("Invalid server JSON"))

            if (parsed.articles.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Server feed returned zero articles"))
            }

            val sourceById = NewsPublisherSource.entries.associateBy { it.id }
            val mapped = parsed.articles.mapNotNull { dto ->
                val outlet = sourceById[dto.sourceId.lowercase()] ?: return@mapNotNull null
                val cleanTitle = NewsRssParser.cleanText(dto.title)
                if (cleanTitle.isBlank()) return@mapNotNull null

                val cleanSummary = NewsRssParser.cleanText(dto.summary)
                    .ifBlank { "${outlet.labelEn} • $cleanTitle" }
                val readableTime = dto.publishedAtIso
                    .replace("T", " ")
                    .substringBefore(".")
                    .take(16)
                    .ifBlank { "" }

                RssNewsArticle(
                    id = dto.id.ifBlank { "srv_${outlet.id}_${cleanTitle.hashCode()}" },
                    source = outlet,
                    title = cleanTitle,
                    summary = cleanSummary,
                    link = dto.link.ifBlank { outlet.homeUrl },
                    publishedAt = readableTime,
                    publishedAtMs = dto.publishedAtMs,
                    author = outlet.labelEn,
                    categories = listOf(outlet.countryEn, outlet.regionGroup.labelEn),
                    imageUrl = null
                )
            }

            if (mapped.isEmpty()) {
                Result.failure(IllegalStateException("No valid mapped articles from server payload"))
            } else {
                Result.success(mapped)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildRequestUrl(
        baseUrl: String,
        region: NewsRegionGroup?,
        source: NewsPublisherSource?,
        limit: Int
    ): String {
        val separator = if ("?" in baseUrl) "&" else "?"
        val params = buildList {
            add("limit=${limit.coerceIn(1, 100)}")
            if (region != null) add("region=${region.id}")
            if (source != null) add("sourceId=${source.id}")
        }.joinToString("&")
        return "$baseUrl$separator$params"
    }

    private fun executeGet(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "MadarAndroidClient/1.0")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Server HTTP ${response.code}")
            }
            return response.body?.string()
        }
    }

    companion object {
        private val moshi: Moshi by lazy {
            Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
        }

        private val responseAdapter by lazy {
            moshi.adapter(ServerProcessedNewsResponse::class.java)
        }

        private val defaultHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(12, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
        }
    }
}
