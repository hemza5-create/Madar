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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.GlobalLanguage
import com.example.news.NewsPlatformIntegrationStatus
import com.example.news.NewsPublishRecord
import com.example.news.NewsPublisherSource
import com.example.news.NewsRegionGroup

@Composable
fun NewsPlatformPublishingCard(
    integrations: List<NewsPlatformIntegrationStatus>,
    recentDispatches: List<NewsPublishRecord>,
    language: GlobalLanguage,
    onPublishSingleSource: (NewsPublisherSource) -> Unit,
    onPublishSelectedSources: (List<NewsPublisherSource>) -> Unit,
    modifier: Modifier = Modifier
) {
    val isRtl = language.isRtl
    var selectedSources by remember {
        mutableStateOf(NewsPublisherSource.entries.toSet())
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("news_platform_publishing_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isRtl) {
                                "النشر وتفعيل APIs للمنصات الإخبارية (11 منصة)"
                            } else {
                                "Publish & API Dispatch (11 Global Outlets)"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isRtl) {
                                "بي بي سي، رويترز، سي إن إن، نيويورك تايمز، الجارديان، الجزيرة، العربية، فرانس 24، DW، RT، وNHK"
                            } else {
                                "BBC, Reuters, CNN, NYT, Guardian, Al Jazeera, Al Arabiya, France 24, DW, RT & NHK"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick Group Selection Chips
            val allCount = NewsPublisherSource.entries.size
            val globalSources = NewsPublisherSource.entries.filter { it.regionGroup == NewsRegionGroup.GLOBAL }
            val regionalSources = NewsPublisherSource.entries.filter { it.regionGroup == NewsRegionGroup.MIDDLE_EAST_WORLD }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { selectedSources = NewsPublisherSource.entries.toSet() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("select_all_news_platforms_button")
                ) {
                    Text(if (isRtl) "الكل ($allCount)" else "All ($allCount)", fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = { selectedSources = globalSources.toSet() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("select_global_news_platforms_button")
                ) {
                    Text(if (isRtl) "🌍 العالمية (${globalSources.size})" else "🌍 Global (${globalSources.size})")
                }
                TextButton(
                    onClick = { selectedSources = regionalSources.toSet() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("select_regional_news_platforms_button")
                ) {
                    Text(if (isRtl) "🌐 الشرق الأوسط والعالم (${regionalSources.size})" else "🌐 ME & World (${regionalSources.size})")
                }
            }

            // Platform Readiness Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                integrations.forEach { info ->
                    val dotColor = Color(info.source.brandColorHex)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPublishSingleSource(info.source) }
                            .testTag("news_platform_quick_${info.source.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = "${info.source.label(language)} • ${info.source.country(language)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = if (isRtl) info.protocolLabelAr else info.protocolLabelEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (info.isWebhookConfigured) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Text(
                text = if (isRtl) {
                    "حدد المنصات لإرسال منشور الاستوديو دفعة واحدة، أو اضغط على أي منصة أعلاه للإرسال الفوري:"
                } else {
                    "Select outlets for batch newsroom dispatch, or tap any platform above for instant send:"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NewsPublisherSource.entries.forEach { source ->
                    val selected = source in selectedSources
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val updated = if (selected && selectedSources.size > 1) {
                                selectedSources - source
                            } else {
                                selectedSources + source
                            }
                            selectedSources = updated
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(source.brandColorHex))
                            )
                        },
                        label = {
                            Text(
                                text = "${source.label(language)} • ${source.country(language)}",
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
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("news_publish_chip_${source.id}")
                    )
                }
            }

            Button(
                onClick = { onPublishSelectedSources(selectedSources.toList()) },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("publish_selected_news_platforms_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRtl) {
                        "نشر المحتوى إلى المنصات الإخبارية (${selectedSources.size})"
                    } else {
                        "Publish Content to News Platforms (${selectedSources.size})"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (recentDispatches.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Text(
                    text = if (isRtl) "سجل الإرسال الإخباري الأخير:" else "Recent News Platform Dispatches:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    recentDispatches.take(6).forEach { record ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = if (record.viaWebhookApi) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${record.source.label(language)} • ${record.title}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = record.statusDetail(language),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewsPlatformsQuickPublishRow(
    language: GlobalLanguage,
    onSelectSource: (NewsPublisherSource) -> Unit,
    modifier: Modifier = Modifier
) {
    val isRtl = language.isRtl
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Public,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isRtl) {
                    "نشر مباشر إلى المنصات الإخبارية العالمية:"
                } else {
                    "Dispatch Directly to Global News Platforms:"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NewsPublisherSource.entries.forEach { source ->
                val brandColor = Color(source.brandColorHex)
                OutlinedButton(
                    onClick = { onSelectSource(source) },
                    border = BorderStroke(1.dp, brandColor.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sheet_news_publish_${source.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(brandColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = source.label(language),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
