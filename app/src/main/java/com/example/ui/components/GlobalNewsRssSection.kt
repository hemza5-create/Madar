package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.GlobalLanguage
import com.example.news.NewsPriorityTier
import com.example.news.NewsPublisherSource
import com.example.news.NewsRegionGroup
import com.example.news.NewsRssUiState
import com.example.news.NewsSortOrder
import com.example.news.ProcessedNewsArticle
import com.example.news.RssNewsArticle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlobalNewsRssSection(
    rssState: NewsRssUiState,
    selectedRegion: NewsRegionGroup?,
    selectedSource: NewsPublisherSource?,
    selectedSortOrder: NewsSortOrder,
    language: GlobalLanguage,
    onSelectRegion: (NewsRegionGroup?) -> Unit,
    onSelectSource: (NewsPublisherSource?) -> Unit,
    onSelectSortOrder: (NewsSortOrder) -> Unit,
    onRefreshFeeds: () -> Unit,
    onOpenArticleUrl: (RssNewsArticle) -> Unit,
    onPublishArticle: (RssNewsArticle) -> Unit,
    onOpenArticleDetails: (RssNewsArticle) -> Unit,
    modifier: Modifier = Modifier
) {
    val isRtl = language.isRtl

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("global_news_rss_section")
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RssFeed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isRtl) {
                                "مصفوفة الأخبار العالمية والشرق أوسطية (RSS)"
                            } else {
                                "Global & Regional RSS News Matrix"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isRtl) {
                                "11 مصدراً حياً: بي بي سي • رويترز • سي إن إن • نيويورك تايمز • الجارديان • الجزيرة • العربية • فرانس 24 • DW • RT • NHK"
                            } else {
                                "11 Live Feeds: BBC • Reuters • CNN • NYT • Guardian • Al Jazeera • Al Arabiya • France 24 • DW • RT • NHK"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onRefreshFeeds,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("refresh_news_rss_button")
                ) {
                    val isBusy = rssState is NewsRssUiState.Loading ||
                        (rssState as? NewsRssUiState.Loaded)?.isRefreshing == true
                    if (isBusy) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = if (isRtl) "تحديث الأخبار" else "Refresh RSS feeds",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Region Filter Chips (All 11 / Global 5 / Middle East & World 6)
            val totalSources = NewsPublisherSource.entries.size
            val globalCount = NewsPublisherSource.entries.count { it.regionGroup == NewsRegionGroup.GLOBAL }
            val meWorldCount = NewsPublisherSource.entries.count { it.regionGroup == NewsRegionGroup.MIDDLE_EAST_WORLD }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedRegion == null,
                    onClick = { onSelectRegion(null) },
                    label = {
                        Text(
                            text = if (isRtl) "الكل ($totalSources)" else "All ($totalSources)",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedRegion == null,
                        borderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("rss_region_all")
                )

                NewsRegionGroup.entries.forEach { region ->
                    val count = if (region == NewsRegionGroup.GLOBAL) globalCount else meWorldCount
                    val emoji = if (region == NewsRegionGroup.GLOBAL) "🌍 " else "🌐 "
                    val isSelected = selectedRegion == region
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectRegion(if (isSelected) null else region) },
                        label = {
                            Text(
                                text = "$emoji${region.label(language)} ($count)",
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("rss_region_${region.id}")
                    )
                }
            }

            // Local Sort Algorithm Selector Chips (runs off-UI-thread via LocalNewsProcessor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isRtl) "الترتيب المحلي:" else "Local Sort:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NewsSortOrder.entries.forEach { order ->
                    val isSelected = selectedSortOrder == order
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectSortOrder(order) },
                        label = {
                            Text(
                                text = order.label(language),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("rss_sort_${order.id}")
                    )
                }
            }

            // Source Filter Chips
            val statusBySource = (rssState as? NewsRssUiState.Loaded)
                ?.sourceStatuses
                ?.associateBy { it.source }
                .orEmpty()
            val visibleSources = if (selectedRegion == null) {
                NewsPublisherSource.entries
            } else {
                NewsPublisherSource.entries.filter { it.regionGroup == selectedRegion }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val allCount = (rssState as? NewsRssUiState.Loaded)?.articles?.count {
                    selectedRegion == null || it.source.regionGroup == selectedRegion
                } ?: 0
                FilterChip(
                    selected = selectedSource == null,
                    onClick = { onSelectSource(null) },
                    label = {
                        Text(
                            text = if (isRtl) {
                                if (allCount > 0) "كل القنوات ($allCount)" else "كل القنوات"
                            } else {
                                if (allCount > 0) "All Outlets ($allCount)" else "All Outlets"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedSource == null,
                        borderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("rss_filter_all")
                )

                visibleSources.forEach { source ->
                    val count = statusBySource[source]?.articleCount ?: 0
                    val isSelected = selectedSource == source
                    val baseLabel = "${source.label(language)} • ${source.country(language)}"
                    val labelText = if (count > 0) {
                        "$baseLabel ($count)"
                    } else {
                        baseLabel
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onSelectSource(if (isSelected) null else source)
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(source.brandColorHex))
                            )
                        },
                        label = {
                            Text(
                                text = labelText,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("rss_filter_${source.id}")
                    )
                }
            }

            when (rssState) {
                is NewsRssUiState.Loading -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = if (isRtl) {
                                    "جارٍ جلب آخر الأخبار من خلاصات RSS العالمية..."
                                } else {
                                    "Fetching live headlines from global RSS feeds..."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                is NewsRssUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = rssState.message(language),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            OutlinedButton(
                                onClick = onRefreshFeeds,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("rss_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isRtl) "إعادة المحاولة" else "Retry Feeds")
                            }
                        }
                    }
                }

                is NewsRssUiState.Loaded -> {
                    val displayProcessed = if (rssState.processedArticles.isNotEmpty()) {
                        rssState.processedArticles
                    } else {
                        rssState.articles.map { art ->
                            ProcessedNewsArticle(
                                article = art,
                                topicCategory = com.example.model.TopicCategory.COMMUNITY,
                                priorityTier = NewsPriorityTier.STANDARD,
                                relevanceScore = 0.7,
                                originTag = "RSS",
                                cachedAtEpochMillis = rssState.lastUpdatedEpochMillis
                            )
                        }
                    }

                    val totalConfiguredSources = NewsPublisherSource.entries.size
                    val activeSourcesCount = rssState.sourceStatuses.count { it.isSuccess }
                    val timeLabel = formatRssTime(rssState.lastUpdatedEpochMillis, language)
                    val telemetry = rssState.telemetry

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isRtl) {
                                "متصل بـ $activeSourcesCount من $totalConfiguredSources مصدراً • عرض ${displayProcessed.size} خبر • $timeLabel"
                            } else {
                                "Connected $activeSourcesCount/$totalConfiguredSources feeds • ${displayProcessed.size} articles • $timeLabel"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = if (isRtl) {
                                "${telemetry.dataOrigin.label(language)} • مخزن محلياً (${telemetry.cachedArticleCount}) • معالجة ${telemetry.localProcessingMs}ms"
                            } else {
                                "${telemetry.dataOrigin.label(language)} • Cached (${telemetry.cachedArticleCount}) • Sorted in ${telemetry.localProcessingMs}ms"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("news_pipeline_telemetry")
                        )
                    }

                    if (displayProcessed.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Newspaper,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (isRtl) {
                                            "لم تصل أخبار من هذا المصدر حالياً. جرب تحديث الخلاصة أو اختر مصدراً آخر."
                                        } else {
                                            "No articles returned for this outlet right now. Retry or choose another source."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                OutlinedButton(onClick = onRefreshFeeds) {
                                    Text(if (isRtl) "تحديث الآن" else "Refresh Now")
                                }
                            }
                        }
                    } else {
                        val uniqueDisplayProcessed = displayProcessed.distinctBy { it.article.id }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uniqueDisplayProcessed, key = { it.article.id }) { processed ->
                                val article = processed.article
                                RssArticleCard(
                                    processed = processed,
                                    language = language,
                                    onOpenDetails = { onOpenArticleDetails(article) },
                                    onReadUrl = { onOpenArticleUrl(article) },
                                    onPublish = { onPublishArticle(article) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RssArticleCard(
    processed: ProcessedNewsArticle,
    language: GlobalLanguage,
    onOpenDetails: () -> Unit,
    onReadUrl: () -> Unit,
    onPublish: () -> Unit
) {
    val article = processed.article
    val isRtl = language.isRtl
    val sourceColor = Color(article.source.brandColorHex)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, sourceColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .width(292.dp)
            .clickable(onClick = onOpenDetails)
            .testTag("rss_article_card_${article.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(sourceColor)
            )
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = sourceColor
                    ) {
                        Text(
                            text = "${article.source.label(language)} • ${article.source.country(language)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    if (article.publishedAt.isNotBlank()) {
                        Text(
                            text = article.publishedAt,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }

                // Local Classification & Priority Badge Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (processed.priorityTier != NewsPriorityTier.STANDARD) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (processed.priorityTier == NewsPriorityTier.BREAKING) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ) {
                            Text(
                                text = processed.priorityTier.label(language),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (processed.priorityTier == NewsPriorityTier.BREAKING) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = processed.topicCategory.label(language),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = article.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = article.link.removePrefix("https://").removePrefix("http://").take(38),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onReadUrl)
                            .testTag("rss_read_${article.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = if (isRtl) "فتح المصدر" else "Open source",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isRtl) "المصدر" else "Source",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onPublish)
                            .testTag("rss_publish_${article.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Send,
                                contentDescription = if (isRtl) "نشر الخبر" else "Publish",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isRtl) "نشر" else "Publish",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatRssTime(epochMillis: Long, language: GlobalLanguage): String {
    if (epochMillis <= 0L) return ""
    val locale = Locale.forLanguageTag(language.code)
    return runCatching {
        SimpleDateFormat("HH:mm", locale).format(Date(epochMillis))
    }.getOrDefault("")
}
