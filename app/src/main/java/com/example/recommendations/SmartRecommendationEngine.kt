package com.example.recommendations

import com.example.data.PersistedUserState
import com.example.model.ContentType
import com.example.model.GlobalLanguage
import com.example.model.MediaContentItem
import com.example.model.TopicCategory

data class RecommendedFeedItem(
    val item: MediaContentItem,
    val matchScorePercent: Int,
    val reasonAr: String,
    val reasonEn: String,
    val isTrendAligned: Boolean
) {
    fun reason(language: GlobalLanguage): String = when (language) {
        GlobalLanguage.ARABIC, GlobalLanguage.PERSIAN -> reasonAr
        else -> reasonEn
    }
}

object SmartRecommendationEngine {

    fun recommendItems(
        allItems: List<MediaContentItem>,
        persisted: PersistedUserState,
        activeSearchQuery: String = "",
        liveTrendTopics: List<String> = emptyList(),
        maxResults: Int = 8
    ): List<RecommendedFeedItem> {
        if (allItems.isEmpty()) return emptyList()

        val categoryWeights = mutableMapOf<TopicCategory, Double>()
        val typeWeights = mutableMapOf<ContentType, Double>()
        val preferredHashtags = mutableMapOf<String, Double>()

        fun boostCategory(cat: TopicCategory, delta: Double) {
            if (cat != TopicCategory.ALL) {
                categoryWeights[cat] = (categoryWeights[cat] ?: 0.0) + delta
            }
        }

        fun boostType(type: ContentType, delta: Double) {
            if (type != ContentType.ALL) {
                typeWeights[type] = (typeWeights[type] ?: 0.0) + delta
            }
        }

        fun boostTags(tags: List<String>, delta: Double) {
            tags.forEach { raw ->
                val clean = raw.lowercase().trim()
                if (clean.isNotEmpty()) {
                    preferredHashtags[clean] = (preferredHashtags[clean] ?: 0.0) + delta
                }
            }
        }

        // 1. Explicit user-selected interest categories
        persisted.preferredTopics.forEach { topic ->
            boostCategory(topic, 6.0)
        }

        // 2. Implicit signals from likes, bookmarks, and poll participation
        val byId = allItems.associateBy { it.id }
        persisted.likedIds.mapNotNull { byId[it] }.forEach { item ->
            boostCategory(item.category, 3.0)
            boostType(item.type, 1.5)
            boostTags(item.hashtags, 1.2)
        }
        persisted.savedIds.mapNotNull { byId[it] }.forEach { item ->
            boostCategory(item.category, 4.0)
            boostType(item.type, 2.0)
            boostTags(item.hashtags, 1.6)
        }
        persisted.pollVotes.keys.mapNotNull { byId[it] }.forEach { item ->
            boostCategory(item.category, 2.5)
        }

        // 3. Search keywords & live global trend keywords
        val interestKeywords = (persisted.recentSearchKeywords + activeSearchQuery)
            .map { it.trim().lowercase() }
            .filter { it.length >= 2 }
            .distinct()

        val normalizedTrendKeywords = liveTrendTopics
            .flatMap { it.lowercase().split(" ", "-", "_") }
            .map { it.trim() }
            .filter { it.length >= 3 }
            .distinct()

        val maxCategoryWeight = (categoryWeights.values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
        val maxTypeWeight = (typeWeights.values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
        val maxPopularity = allItems
            .maxOfOrNull { (it.baseLikes + it.baseShares * 2).toDouble() }
            ?.coerceAtLeast(1.0) ?: 1.0

        val scored = allItems.map { item ->
            val catAffinity = if (categoryWeights.isEmpty()) {
                0.55
            } else {
                ((categoryWeights[item.category] ?: 0.0) / maxCategoryWeight).coerceIn(0.0, 1.0)
            }

            val typeAffinity = if (typeWeights.isEmpty()) {
                0.5
            } else {
                ((typeWeights[item.type] ?: 0.0) / maxTypeWeight).coerceIn(0.0, 1.0)
            }

            val itemText = buildString {
                append(item.title.ar).append(' ')
                append(item.title.en).append(' ')
                append(item.summary.ar).append(' ')
                append(item.summary.en).append(' ')
                append(item.hashtags.joinToString(" "))
            }.lowercase()

            val tagMatches = item.hashtags.sumOf { preferredHashtags[it.lowercase().trim()] ?: 0.0 }
            val searchMatches = interestKeywords.count { kw -> itemText.contains(kw) }
            val resonance = ((tagMatches / 3.0) + (searchMatches * 0.45)).coerceIn(0.0, 1.0)

            val trendWordMatch = normalizedTrendKeywords.any { kw -> itemText.contains(kw) }
            val isTrendAligned = item.isLiveTrending || trendWordMatch
            val popularityScore = ((item.baseLikes + item.baseShares * 2).toDouble() / maxPopularity)
                .coerceIn(0.0, 1.0)
            val viralityAndTrend = (popularityScore * 0.6 + if (isTrendAligned) 0.4 else 0.0)
                .coerceIn(0.0, 1.0)

            val totalScore = (
                catAffinity * 0.40 +
                    resonance * 0.25 +
                    typeAffinity * 0.15 +
                    viralityAndTrend * 0.20
                ).coerceIn(0.0, 1.0)

            val matchPercent = (58 + (totalScore * 41)).toInt().coerceIn(58, 99)

            val (reasonAr, reasonEn) = buildReasonLabels(
                item = item,
                catAffinity = catAffinity,
                searchMatches = searchMatches,
                isTrendAligned = isTrendAligned
            )

            ScoredCandidate(
                recommended = RecommendedFeedItem(
                    item = item,
                    matchScorePercent = matchPercent,
                    reasonAr = reasonAr,
                    reasonEn = reasonEn,
                    isTrendAligned = isTrendAligned
                ),
                rawScore = totalScore
            )
        }

        return scored
            .sortedWith(
                compareByDescending<ScoredCandidate> { it.rawScore }
                    .thenByDescending { it.recommended.item.isLiveTrending }
                    .thenByDescending { it.recommended.item.baseLikes }
            )
            .take(maxResults)
            .map { it.recommended }
    }

    private fun buildReasonLabels(
        item: MediaContentItem,
        catAffinity: Double,
        searchMatches: Int,
        isTrendAligned: Boolean
    ): Pair<String, String> {
        val catAr = when (item.category) {
            TopicCategory.CULTURE -> "الثقافة والتراث"
            TopicCategory.INNOVATION -> "الابتكار والتقنية"
            TopicCategory.NATURE -> "الطبيعة والبيئة"
            TopicCategory.COMMUNITY -> "التواصل العالمي"
            TopicCategory.ALL -> "الاهتمامات العامة"
        }
        val catEn = when (item.category) {
            TopicCategory.CULTURE -> "Culture"
            TopicCategory.INNOVATION -> "Innovation"
            TopicCategory.NATURE -> "Nature"
            TopicCategory.COMMUNITY -> "Community"
            TopicCategory.ALL -> "Global Picks"
        }

        return when {
            searchMatches > 0 && isTrendAligned ->
                "يطابق بحثك ورائج الآن" to "Matches search & trending now"
            item.isLiveTrending && catAffinity >= 0.7 ->
                "رائج عبر API ويوافق اهتمامك ($catAr)" to "Live trending API + matches $catEn"
            item.isLiveTrending ->
                "محتوى رائج مستخرج لحظياً عبر API" to "Live trending from global APIs"
            catAffinity >= 0.6 ->
                "موصى به لاهتمامك بـ $catAr" to "Recommended for your $catEn interest"
            isTrendAligned ->
                "متوافق مع نبض البحث العالمي" to "Aligned with global search pulse"
            else ->
                "تفاعل عالمي مرتفع • $catAr" to "High global engagement • $catEn"
        }
    }

    private data class ScoredCandidate(
        val recommended: RecommendedFeedItem,
        val rawScore: Double
    )
}
