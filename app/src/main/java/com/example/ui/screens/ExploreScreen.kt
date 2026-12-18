package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppStrings
import com.example.model.ContentType
import com.example.model.GlobalLanguage
import com.example.model.MediaContentItem
import com.example.model.SocialPlatform
import com.example.model.TopicCategory
import com.example.news.NewsPublisherSource
import com.example.news.NewsRegionGroup
import com.example.news.NewsSortOrder
import com.example.news.RssNewsArticle
import com.example.trends.GlobalCountryTrend
import com.example.ui.MadarUiState
import com.example.ui.components.ContentTypeBadge
import com.example.ui.components.GlobalNewsRssSection
import com.example.ui.components.GlobalTrendsComparisonCard
import com.example.ui.components.LikeActionPill
import com.example.ui.components.MadarMediaImage
import com.example.ui.components.PlatformQuickButtonsRow
import com.example.ui.components.SmartRecommendationsSection
import com.example.ui.components.SyncAndSubmitBanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    uiState: MadarUiState,
    isWideScreen: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectType: (ContentType) -> Unit,
    onSelectCategory: (TopicCategory) -> Unit,
    onOpenItem: (MediaContentItem) -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onOpenShareSheet: (MediaContentItem) -> Unit,
    onQuickSharePlatform: (MediaContentItem, SocialPlatform) -> Unit,
    onManualRefresh: () -> Unit = {},
    onToggleAutoRefresh: (Boolean) -> Unit = {},
    onOpenSubmitContent: () -> Unit = {},
    onRefreshGlobalTrends: () -> Unit = {},
    onPublishTrendGlobally: (GlobalCountryTrend) -> Unit = {},
    onRunGlobalAutoPublishNow: () -> Unit = {},
    onTogglePreferredTopic: (TopicCategory) -> Unit = {},
    onRefreshLiveTrendingApi: () -> Unit = {},
    onSelectNewsRegion: (NewsRegionGroup?) -> Unit = {},
    onSelectNewsSource: (NewsPublisherSource?) -> Unit = {},
    onSelectNewsSortOrder: (NewsSortOrder) -> Unit = {},
    onRefreshNewsRss: () -> Unit = {},
    onOpenRssArticleUrl: (RssNewsArticle) -> Unit = {},
    onPublishRssArticle: (RssNewsArticle) -> Unit = {},
    onOpenRssArticleDetails: (RssNewsArticle) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val language = uiState.language
    val isArabic = uiState.isArabic
    val items = uiState.filteredItems
    val featured = uiState.allItems.firstOrNull { it.isFeatured }
    val pullRefreshState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = uiState.isPullRefreshing,
        onRefresh = onManualRefresh,
        state = pullRefreshState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullRefreshState,
                isRefreshing = uiState.isPullRefreshing,
                containerColor = MaterialTheme.colorScheme.surface,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("explore_refresh_indicator")
    ) {
        if (isWideScreen) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(span = { GridItemSpan(2) }) {
                    ExploreFilterHeader(
                        uiState = uiState,
                        featured = featured,
                        onSearchChange = onSearchChange,
                        onSelectType = onSelectType,
                        onSelectCategory = onSelectCategory,
                        onOpenItem = onOpenItem,
                        onOpenShareSheet = onOpenShareSheet,
                        onManualRefresh = onManualRefresh,
                        onToggleAutoRefresh = onToggleAutoRefresh,
                        onOpenSubmitContent = onOpenSubmitContent,
                        onRefreshGlobalTrends = onRefreshGlobalTrends,
                        onPublishTrendGlobally = onPublishTrendGlobally,
                        onRunGlobalAutoPublishNow = onRunGlobalAutoPublishNow,
                        onTogglePreferredTopic = onTogglePreferredTopic,
                        onRefreshLiveTrendingApi = onRefreshLiveTrendingApi,
                        onSelectNewsRegion = onSelectNewsRegion,
                        onSelectNewsSource = onSelectNewsSource,
                        onSelectNewsSortOrder = onSelectNewsSortOrder,
                        onRefreshNewsRss = onRefreshNewsRss,
                        onOpenRssArticleUrl = onOpenRssArticleUrl,
                        onPublishRssArticle = onPublishRssArticle,
                        onOpenRssArticleDetails = onOpenRssArticleDetails
                    )
                }
                if (items.isEmpty()) {
                    item(span = { GridItemSpan(2) }) {
                        EmptyFilterCard(strings = AppStrings.of(language), onReset = {
                            onSearchChange("")
                            onSelectType(ContentType.ALL)
                            onSelectCategory(TopicCategory.ALL)
                        })
                    }
                } else {
                    items(items, key = { it.id }) { item ->
                        MediaFeedCard(
                            item = item,
                            language = language,
                            isLiked = item.id in uiState.persisted.likedIds,
                            isSaved = item.id in uiState.persisted.savedIds,
                            onOpen = { onOpenItem(item) },
                            onToggleLike = { onToggleLike(item.id) },
                            onToggleSave = { onToggleSave(item.id) },
                            onOpenShareSheet = { onOpenShareSheet(item) },
                            onQuickPlatform = { platform -> onQuickSharePlatform(item, platform) }
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    ExploreFilterHeader(
                        uiState = uiState,
                        featured = featured,
                        onSearchChange = onSearchChange,
                        onSelectType = onSelectType,
                        onSelectCategory = onSelectCategory,
                        onOpenItem = onOpenItem,
                        onOpenShareSheet = onOpenShareSheet,
                        onManualRefresh = onManualRefresh,
                        onToggleAutoRefresh = onToggleAutoRefresh,
                        onOpenSubmitContent = onOpenSubmitContent,
                        onRefreshGlobalTrends = onRefreshGlobalTrends,
                        onPublishTrendGlobally = onPublishTrendGlobally,
                        onRunGlobalAutoPublishNow = onRunGlobalAutoPublishNow,
                        onTogglePreferredTopic = onTogglePreferredTopic,
                        onRefreshLiveTrendingApi = onRefreshLiveTrendingApi,
                        onSelectNewsRegion = onSelectNewsRegion,
                        onSelectNewsSource = onSelectNewsSource,
                        onSelectNewsSortOrder = onSelectNewsSortOrder,
                        onRefreshNewsRss = onRefreshNewsRss,
                        onOpenRssArticleUrl = onOpenRssArticleUrl,
                        onPublishRssArticle = onPublishRssArticle,
                        onOpenRssArticleDetails = onOpenRssArticleDetails
                    )
                }
                if (items.isEmpty()) {
                    item {
                        EmptyFilterCard(strings = AppStrings.of(language), onReset = {
                            onSearchChange("")
                            onSelectType(ContentType.ALL)
                            onSelectCategory(TopicCategory.ALL)
                        })
                    }
                } else {
                    items(items, key = { it.id }) { item ->
                        MediaFeedCard(
                            item = item,
                            language = language,
                            isLiked = item.id in uiState.persisted.likedIds,
                            isSaved = item.id in uiState.persisted.savedIds,
                            onOpen = { onOpenItem(item) },
                            onToggleLike = { onToggleLike(item.id) },
                            onToggleSave = { onToggleSave(item.id) },
                            onOpenShareSheet = { onOpenShareSheet(item) },
                            onQuickPlatform = { platform -> onQuickSharePlatform(item, platform) }
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun ExploreFilterHeader(
    uiState: MadarUiState,
    featured: MediaContentItem?,
    onSearchChange: (String) -> Unit,
    onSelectType: (ContentType) -> Unit,
    onSelectCategory: (TopicCategory) -> Unit,
    onOpenItem: (MediaContentItem) -> Unit,
    onOpenShareSheet: (MediaContentItem) -> Unit,
    onManualRefresh: () -> Unit,
    onToggleAutoRefresh: (Boolean) -> Unit,
    onOpenSubmitContent: () -> Unit,
    onRefreshGlobalTrends: () -> Unit,
    onPublishTrendGlobally: (GlobalCountryTrend) -> Unit,
    onRunGlobalAutoPublishNow: () -> Unit,
    onTogglePreferredTopic: (TopicCategory) -> Unit,
    onRefreshLiveTrendingApi: () -> Unit,
    onSelectNewsRegion: (NewsRegionGroup?) -> Unit,
    onSelectNewsSource: (NewsPublisherSource?) -> Unit,
    onSelectNewsSortOrder: (NewsSortOrder) -> Unit,
    onRefreshNewsRss: () -> Unit,
    onOpenRssArticleUrl: (RssNewsArticle) -> Unit,
    onPublishRssArticle: (RssNewsArticle) -> Unit,
    onOpenRssArticleDetails: (RssNewsArticle) -> Unit
) {
    val isArabic = uiState.isArabic
    val language = uiState.language
    val strings = AppStrings.of(language)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SyncAndSubmitBanner(
            syncState = uiState.syncState,
            userSubmissionCount = uiState.userSubmissionCount,
            language = language,
            onManualRefresh = onManualRefresh,
            onToggleAutoRefresh = onToggleAutoRefresh,
            onOpenSubmitContent = onOpenSubmitContent
        )

        if (featured != null && uiState.searchQuery.isBlank() && uiState.selectedType == ContentType.ALL && uiState.selectedCategory == TopicCategory.ALL) {
            HeroSpotlightCard(
                item = featured,
                language = language,
                onExploreClick = { onOpenItem(featured) },
                onShareClick = { onOpenShareSheet(featured) }
            )
        }

        if (uiState.searchQuery.isBlank() && uiState.selectedType == ContentType.ALL && uiState.selectedCategory == TopicCategory.ALL) {
            GlobalNewsRssSection(
                rssState = uiState.newsRssState,
                selectedRegion = uiState.selectedNewsRegion,
                selectedSource = uiState.selectedNewsSource,
                selectedSortOrder = uiState.selectedNewsSortOrder,
                language = language,
                onSelectRegion = onSelectNewsRegion,
                onSelectSource = onSelectNewsSource,
                onSelectSortOrder = onSelectNewsSortOrder,
                onRefreshFeeds = onRefreshNewsRss,
                onOpenArticleUrl = onOpenRssArticleUrl,
                onPublishArticle = onPublishRssArticle,
                onOpenArticleDetails = onOpenRssArticleDetails
            )

            GlobalTrendsComparisonCard(
                trendsState = uiState.globalTrendsState,
                language = language,
                onRefresh = onRefreshGlobalTrends,
                onPublishTrendGlobally = onPublishTrendGlobally,
                onRunGlobalAutoPublishNow = onRunGlobalAutoPublishNow
            )

            SmartRecommendationsSection(
                recommendations = uiState.recommendedItems,
                preferredTopics = uiState.persisted.preferredTopics,
                isFetchingTrendingApi = uiState.isFetchingTrendingApi,
                liveApiCount = uiState.liveTrendingCount,
                language = language,
                onTogglePreferredTopic = onTogglePreferredTopic,
                onRefreshLiveTrendingApi = onRefreshLiveTrendingApi,
                onOpenItem = onOpenItem,
                onShareItem = onOpenShareSheet
            )
        }

        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            placeholder = {
                Text(
                    strings.searchPlaceholder,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = strings.searchPlaceholder
                )
            },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = strings.clearSearchLabel
                        )
                    }
                }
            },
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
                unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("explore_search_input")
        )

        // Content Type Tabs (All, Videos, Items, Images)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ContentType.entries.forEach { type ->
                val label = when (type) {
                    ContentType.ALL -> strings.filterAll
                    ContentType.VIDEO -> strings.filterVideos
                    ContentType.ITEM -> strings.filterItems
                    ContentType.IMAGE -> strings.filterImages
                }
                val selected = uiState.selectedType == type
                FilterChip(
                    selected = selected,
                    onClick = { onSelectType(type) },
                    label = { Text(label, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("type_filter_${type.name.lowercase()}")
                )
            }
        }

        // Topic Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TopicCategory.entries.forEach { cat ->
                val label = when (cat) {
                    TopicCategory.ALL -> strings.topicAll
                    TopicCategory.CULTURE -> strings.topicCulture
                    TopicCategory.INNOVATION -> strings.topicInnovation
                    TopicCategory.NATURE -> strings.topicNature
                    TopicCategory.COMMUNITY -> strings.topicCommunity
                }
                val catSelected = uiState.selectedCategory == cat
                FilterChip(
                    selected = catSelected,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = catSelected,
                        borderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("topic_filter_${cat.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun HeroSpotlightCard(
    item: MediaContentItem,
    language: GlobalLanguage,
    onExploreClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val strings = AppStrings.of(language)

    Card(
        shape = RoundedCornerShape(26.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onExploreClick)
            .testTag("hero_spotlight_card")
    ) {
        Box(modifier = Modifier.height(248.dp)) {
            Image(
                painter = painterResource(id = item.imageRes),
                contentDescription = item.title.get(language),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x55040C16),
                                Color(0xE0040C16),
                                Color(0xFA040C16)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = strings.heroBadge,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Subtitles,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.languagesBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = item.title.get(language),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.summary.get(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.96f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onExploreClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("hero_watch_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.watchEngage)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.58f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.52f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onShareClick)
                                .testTag("hero_share_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = strings.directShare,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.directShare,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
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
private fun MediaFeedCard(
    item: MediaContentItem,
    language: GlobalLanguage,
    isLiked: Boolean,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onOpenShareSheet: () -> Unit,
    onQuickPlatform: (SocialPlatform) -> Unit
) {
    val isArabic = language == GlobalLanguage.ARABIC
    val strings = AppStrings.of(language)
    val displayLikes = item.baseLikes + if (isLiked) 1 else 0

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("media_card_${item.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            ) {
                MadarMediaImage(
                    localMediaPath = item.localMediaPath,
                    fallbackRes = item.imageRes,
                    contentDescription = item.title.get(language),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x55000000), Color.Transparent, Color(0x88000000))
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ContentTypeBadge(type = item.type, language = language)
                        if (item.isLiveTrending) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = strings.liveApiBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (item.isUserSubmitted) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = if (isArabic) "مُرسَل حديثاً" else "Submitted",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onToggleSave)
                            .testTag("save_button_${item.id}")
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = if (isArabic) "حفظ" else "Bookmark",
                                tint = if (isSaved) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Bottom media overlay indicator (play time, read minutes, or zoom badge)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (item.type) {
                        ContentType.VIDEO -> {
                            val sec = item.durationSeconds ?: 60
                            val formatted = String.format("%d:%02d", sec / 60, sec % 60)
                            OverlayChip(
                                icon = Icons.Filled.PlayArrow,
                                text = formatted
                            )
                            OverlayChip(
                                icon = Icons.Filled.Subtitles,
                                text = if (isArabic) "ترجمة متعددة" else "Multi-Sub"
                            )
                        }
                        ContentType.ITEM -> {
                            val mins = item.readMinutes ?: 3
                            OverlayChip(
                                icon = Icons.Filled.Poll,
                                text = if (isArabic) "$mins د قراءة + تصويت" else "$mins min + Poll"
                            )
                        }
                        ContentType.IMAGE -> {
                            OverlayChip(
                                icon = Icons.Filled.ZoomIn,
                                text = if (isArabic) "معاينة وتكبير HD" else "HD Zoom View"
                            )
                        }
                        ContentType.ALL -> Unit
                    }
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${item.author.get(language)} • ${item.location.get(language)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = item.title.get(language),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = item.summary.get(language),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                // Cultural Insight Tag
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.culturalInsight.get(language),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                // Engagement Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LikeActionPill(
                        isLiked = isLiked,
                        count = displayLikes,
                        onClick = onToggleLike,
                        modifier = Modifier.testTag("like_button_${item.id}")
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenShareSheet)
                            .testTag("open_share_sheet_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = strings.shareBtn,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${strings.shareBtn} (${item.baseShares})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Direct 1-tap share dock across Facebook, TikTok, Instagram, Twitter
                PlatformQuickButtonsRow(
                    language = language,
                    onPlatformClick = onQuickPlatform
                )
            }
        }
    }
}

@Composable
private fun OverlayChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.Black.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}

@Composable
private fun EmptyFilterCard(
    strings: com.example.model.LocalizedUiStrings,
    onReset: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = strings.emptyFilterTitle,
                style = MaterialTheme.typography.titleMedium
            )
            Button(onClick = onReset) {
                Text(strings.resetFiltersLabel)
            }
        }
    }
}
