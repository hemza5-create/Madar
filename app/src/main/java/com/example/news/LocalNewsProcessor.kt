package com.example.news

import com.example.model.GlobalLanguage
import com.example.model.TopicCategory
import com.example.news.cache.CachedNewsArticleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.exp

enum class NewsSortOrder(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    SMART_RANKED("smart_ranked", "ترتيب ذكي", "Smart Rank"),
    LATEST("latest", "الأحدث", "Latest"),
    BALANCED("balanced", "توازن المصادر", "Balanced");

    fun label(language: GlobalLanguage): String =
        if (language.isRtl) labelAr else labelEn
}

enum class NewsPriorityTier(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val weightBonus: Double
) {
    BREAKING("BREAKING", "عاجل", "Breaking", 0.16),
    HIGHLIGHT("HIGHLIGHT", "مهم", "Featured", 0.08),
    STANDARD("STANDARD", "خبر", "News", 0.0);

    fun label(language: GlobalLanguage): String =
        if (language.isRtl) labelAr else labelEn

    companion object {
        fun fromId(raw: String): NewsPriorityTier =
            entries.firstOrNull { it.id == raw } ?: STANDARD
    }
}

enum class NewsDataOrigin(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    LOCAL_CACHE("CACHE", "ذاكرة مؤقتة فورية", "Instant Local Cache"),
    SERVER_API("SERVER", "بيانات السيرفر المعالجة", "Server-Processed Feed"),
    DIRECT_RSS("DIRECT_RSS", "مزامنة مباشرة احتياطية", "Direct RSS Sync");

    fun label(language: GlobalLanguage): String =
        if (language.isRtl) labelAr else labelEn
}

data class ProcessedNewsArticle(
    val article: RssNewsArticle,
    val topicCategory: TopicCategory,
    val priorityTier: NewsPriorityTier,
    val relevanceScore: Double,
    val originTag: String,
    val cachedAtEpochMillis: Long
) {
    fun toCacheEntity(): CachedNewsArticleEntity = CachedNewsArticleEntity(
        id = article.id,
        sourceId = article.source.id,
        title = article.title,
        summary = article.summary,
        link = article.link,
        publishedAt = article.publishedAt,
        publishedAtMs = article.publishedAtMs,
        author = article.author,
        categoriesCsv = article.categories.joinToString("|"),
        imageUrl = article.imageUrl,
        classifiedCategory = topicCategory.name,
        priorityTier = priorityTier.id,
        relevanceScore = relevanceScore,
        originTag = originTag,
        cachedAtEpochMillis = cachedAtEpochMillis
    )

    companion object {
        fun fromCacheEntity(entity: CachedNewsArticleEntity): ProcessedNewsArticle? {
            val source = NewsPublisherSource.entries.firstOrNull { it.id == entity.sourceId }
                ?: return null
            val category = TopicCategory.entries.firstOrNull { it.name == entity.classifiedCategory }
                ?: TopicCategory.COMMUNITY
            val article = RssNewsArticle(
                id = entity.id,
                source = source,
                title = entity.title,
                summary = entity.summary,
                link = entity.link,
                publishedAt = entity.publishedAt,
                author = entity.author,
                categories = entity.categoriesCsv.split("|").filter { it.isNotBlank() },
                imageUrl = entity.imageUrl,
                publishedAtMs = entity.publishedAtMs
            )
            return ProcessedNewsArticle(
                article = article,
                topicCategory = category,
                priorityTier = NewsPriorityTier.fromId(entity.priorityTier),
                relevanceScore = entity.relevanceScore,
                originTag = entity.originTag,
                cachedAtEpochMillis = entity.cachedAtEpochMillis
            )
        }
    }
}

/**
 * Pure local classification, scoring, and sorting algorithms running on Dispatchers.Default,
 * strictly decoupled from UI components and Compose rendering.
 */
object LocalNewsProcessor {

    private val natureKeywords = listOf(
        "climate", "weather", "earth", "ocean", "environment", "energy", "warming", "carbon",
        "flood", "storm", "solar", "renewable", "مناخ", "بيئة", "طاقة", "طقس", "محيط", "فيضانات", "متجددة"
    )
    private val innovationKeywords = listOf(
        "tech", "ai", "science", "space", "economy", "market", "business", "chip", "cyber",
        "robot", "startup", "finance", "bank", "تكنولوجيا", "ذكاء", "اقتصاد", "أسواق", "فضاء", "تقنية", "استثمار"
    )
    private val cultureKeywords = listOf(
        "culture", "art", "film", "sport", "football", "world cup", "book", "history", "museum",
        "heritage", "music", "ثقافة", "فن", "تاريخ", "رياضة", "سينما", "تراث", "مهرجان"
    )
    private val breakingKeywords = listOf(
        "breaking", "urgent", "live:", "alert", "developing", "just in", "strike", "summit",
        "عاجل", "مباشر", "تحديث", "إنذار", "طوارئ", "قمة"
    )

    fun classifyTopic(
        title: String,
        summary: String,
        categories: List<String> = emptyList()
    ): TopicCategory {
        val text = buildString {
            append(title).append(' ')
            append(summary).append(' ')
            append(categories.joinToString(" "))
        }.lowercase(Locale.US)

        val scores = mapOf(
            TopicCategory.NATURE to natureKeywords.count { it in text },
            TopicCategory.INNOVATION to innovationKeywords.count { it in text },
            TopicCategory.CULTURE to cultureKeywords.count { it in text }
        )

        val best = scores.maxByOrNull { it.value }
        return if (best != null && best.value > 0) best.key else TopicCategory.COMMUNITY
    }

    fun detectPriorityTier(
        title: String,
        summary: String,
        publishedAtMs: Long,
        nowMs: Long
    ): NewsPriorityTier {
        val text = "$title $summary".lowercase(Locale.US)
        if (breakingKeywords.any { it in text }) {
            return NewsPriorityTier.BREAKING
        }
        if (publishedAtMs > 0L) {
            val ageMs = (nowMs - publishedAtMs).coerceAtLeast(0L)
            if (ageMs <= 3L * 3_600_000L) {
                return NewsPriorityTier.HIGHLIGHT
            }
        }
        return NewsPriorityTier.STANDARD
    }

    fun computeRelevanceScore(
        article: RssNewsArticle,
        classifiedTopic: TopicCategory,
        priorityTier: NewsPriorityTier,
        preferredTopics: Set<TopicCategory>,
        searchKeywords: List<String>,
        nowMs: Long
    ): Double {
        val effectiveTimeMs = article.publishedAtMs.takeIf { it > 0L } ?: nowMs
        val ageHours = ((nowMs - effectiveTimeMs).coerceAtLeast(0L)) / 3_600_000.0
        val recencyScore = exp(-ageHours / 24.0).coerceIn(0.05, 1.0)

        val topicAffinity = when {
            preferredTopics.isEmpty() -> 0.55
            classifiedTopic in preferredTopics -> 1.0
            else -> 0.25
        }

        val searchable = "${article.title} ${article.summary}".lowercase(Locale.US)
        val keywordMatch = if (searchKeywords.isEmpty()) {
            0.0
        } else {
            val hits = searchKeywords.count { kw -> kw.length >= 2 && kw in searchable }
            (hits.toDouble() / searchKeywords.size.coerceAtLeast(1)).coerceIn(0.0, 1.0)
        }

        val baseScore = (
            recencyScore * 0.44 +
                topicAffinity * 0.28 +
                keywordMatch * 0.14 +
                priorityTier.weightBonus
            )

        return baseScore.coerceIn(0.05, 1.0)
    }

    suspend fun classifyAndScoreBatch(
        articles: List<RssNewsArticle>,
        originTag: String,
        preferredTopics: Set<TopicCategory> = emptySet(),
        searchKeywords: List<String> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): List<ProcessedNewsArticle> = withContext(Dispatchers.Default) {
        if (articles.isEmpty()) return@withContext emptyList()

        // Deduplicate by normalized link / ID before classification
        val deduplicated = linkedMapOf<String, RssNewsArticle>()
        for (item in articles) {
            val dedupeKey = item.link.trim().lowercase(Locale.US).ifBlank { item.id }
            if (!deduplicated.containsKey(dedupeKey)) {
                deduplicated[dedupeKey] = item
            }
        }

        deduplicated.values.map { article ->
            val effectiveTs = article.publishedAtMs.takeIf { it > 0L } ?: nowMs
            val normalizedArticle = if (article.publishedAtMs == effectiveTs) {
                article
            } else {
                article.copy(publishedAtMs = effectiveTs)
            }
            val topic = classifyTopic(normalizedArticle.title, normalizedArticle.summary, normalizedArticle.categories)
            val priority = detectPriorityTier(normalizedArticle.title, normalizedArticle.summary, effectiveTs, nowMs)
            val score = computeRelevanceScore(
                article = normalizedArticle,
                classifiedTopic = topic,
                priorityTier = priority,
                preferredTopics = preferredTopics,
                searchKeywords = searchKeywords,
                nowMs = nowMs
            )
            ProcessedNewsArticle(
                article = normalizedArticle,
                topicCategory = topic,
                priorityTier = priority,
                relevanceScore = score,
                originTag = originTag,
                cachedAtEpochMillis = nowMs
            )
        }
    }

    suspend fun filterAndSort(
        items: List<ProcessedNewsArticle>,
        sortOrder: NewsSortOrder,
        selectedRegion: NewsRegionGroup? = null,
        selectedSource: NewsPublisherSource? = null,
        preferredTopics: Set<TopicCategory> = emptySet(),
        searchKeywords: List<String> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): List<ProcessedNewsArticle> = withContext(Dispatchers.Default) {
        val filtered = items.filter { entry ->
            val matchesRegion = selectedRegion == null || entry.article.source.regionGroup == selectedRegion
            val matchesSource = selectedSource == null || entry.article.source == selectedSource
            matchesRegion && matchesSource
        }

        if (filtered.isEmpty()) return@withContext emptyList()

        // Refresh dynamic affinity if user preferences changed since initial caching
        val rescored = if (preferredTopics.isNotEmpty() || searchKeywords.isNotEmpty()) {
            filtered.map { entry ->
                val updatedScore = computeRelevanceScore(
                    article = entry.article,
                    classifiedTopic = entry.topicCategory,
                    priorityTier = entry.priorityTier,
                    preferredTopics = preferredTopics,
                    searchKeywords = searchKeywords,
                    nowMs = nowMs
                )
                entry.copy(relevanceScore = updatedScore)
            }
        } else {
            filtered
        }

        when (sortOrder) {
            NewsSortOrder.LATEST -> rescored.sortedWith(
                compareByDescending<ProcessedNewsArticle> { it.article.publishedAtMs }
                    .thenByDescending { it.relevanceScore }
            )

            NewsSortOrder.SMART_RANKED -> rescored.sortedWith(
                compareByDescending<ProcessedNewsArticle> { it.relevanceScore }
                    .thenByDescending { it.article.publishedAtMs }
            )

            NewsSortOrder.BALANCED -> {
                val grouped = rescored
                    .sortedByDescending { it.relevanceScore }
                    .groupBy { it.article.source }
                val queues = NewsPublisherSource.entries.mapNotNull { grouped[it] }
                val maxDepth = queues.maxOfOrNull { it.size } ?: 0
                buildList(rescored.size) {
                    for (depth in 0 until maxDepth) {
                        for (list in queues) {
                            if (depth < list.size) {
                                add(list[depth])
                            }
                        }
                    }
                }
            }
        }
    }
}
