package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.media.MediaEnhancementSettings
import com.example.media.StudioMediaKind
import com.example.model.AppStrings
import com.example.model.FontLibrary
import com.example.model.SocialPlatform
import com.example.news.NewsPublisherSource
import com.example.social.queue.PublishJobEntity
import com.example.trends.GlobalCountryTrend
import com.example.ui.MadarUiState
import com.example.ui.components.BeforeAfterComparisonStage
import com.example.ui.components.FontLibraryPickerSheet
import com.example.ui.components.FontLibraryStudioSection
import com.example.ui.components.GlobalTrendsComparisonCard
import com.example.ui.components.NewsPlatformPublishingCard
import com.example.ui.components.ProEnhancerControlPanel
import com.example.ui.components.SocialAutomationPanel
import com.example.ui.components.brandColor
import com.example.ui.components.brandIcon

@Composable
fun ShareStudioScreen(
    uiState: MadarUiState,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onHashtagsChange: (String) -> Unit,
    onSelectTemplate: (Int) -> Unit,
    onPickImageUri: (Uri?) -> Unit,
    onPickVideoUri: (Uri?) -> Unit,
    onSelectMediaKind: (StudioMediaKind) -> Unit,
    onEnhancementChange: (MediaEnhancementSettings) -> Unit,
    onApplyAutoEnhance: () -> Unit,
    onApplyUltraDenoise: () -> Unit,
    onApplyCinemaHdr: () -> Unit,
    onResetEnhancement: () -> Unit,
    onSelectFont: (String) -> Unit,
    onToggleFontOverlay: (Boolean) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onToggleBilingual: (Boolean) -> Unit,
    onApplyStarter: () -> Unit,
    onPublishToPlatform: (SocialPlatform) -> Unit,
    onPublishViaWebLink: (SocialPlatform) -> Unit = {},
    onAutomateBackgroundCampaign: (List<SocialPlatform>) -> Unit = {},
    onRetryPublishJob: (String) -> Unit = {},
    onCancelPublishJob: (String) -> Unit = {},
    onClearFinishedPublishJobs: () -> Unit = {},
    onDispatchQueuedJobInteractive: (PublishJobEntity) -> Unit = {},
    onRefreshGlobalTrends: () -> Unit = {},
    onPublishTrendGlobally: (GlobalCountryTrend) -> Unit = {},
    onToggleGlobalAutoPublish: (Boolean) -> Unit = {},
    onSelectGlobalIntervalHours: (Int) -> Unit = {},
    onUpdateGlobalPlatforms: (Set<SocialPlatform>) -> Unit = {},
    onRunGlobalAutoPublishNow: () -> Unit = {},
    onTogglePushNotifications: (Boolean) -> Unit = {},
    onSendInstantGlobalAlert: () -> Unit = {},
    onNotificationPermissionDenied: () -> Unit = {},
    onPublishToNewsPlatform: (NewsPublisherSource) -> Unit = {},
    onPublishToSelectedNewsPlatforms: (List<NewsPublisherSource>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val language = uiState.language
    val strings = AppStrings.of(language)
    val draft = uiState.studioDraft
    val selectedFont = FontLibrary.findById(draft.enhancement.selectedFontId)
    var showFontLibrarySheet by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickImageUri(uri)
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickVideoUri(uri)
    }

    val templates = listOf(
        R.drawable.img_hero_global,
        R.drawable.img_story_culture,
        R.drawable.img_tech_future,
        R.drawable.img_ocean_nature
    )

    val engagementScore = buildScore(
        hasTitle = draft.title.isNotBlank(),
        hasBody = draft.body.length >= 15,
        hasTags = draft.hashtags.contains("#"),
        hasBilingual = draft.includeBilingualTag,
        hasProEnhancement = draft.enhancement.denoiseStrength > 0.1f || draft.enhancement.sharpness > 0.1f
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 780.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Engagement & Quality Score Banner
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.RocketLaunch,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.studioQualityTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = "${(engagementScore * 100).toInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { engagementScore },
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = if (isArabic) {
                            "استخدم مختبر تحسين الصور ورفع دقة الفيديو 4K وإزالة التشويش مع مكتبة الخطوط لإنتاج منشور احترافي."
                        } else {
                            "Use the Pro Enhancer, 4K Video Upscaler, Denoise, and Font Library to craft studio-grade posts."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            // Media Source + Interactive Before/After Stage
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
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
                        Text(
                            text = strings.studioPreviewTitle,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("studio_pick_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isArabic) "صورة" else "Photo")
                            }
                            OutlinedButton(
                                onClick = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("studio_pick_video_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VideoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isArabic) "فيديو" else "Video")
                            }
                        }
                    }

                    BeforeAfterComparisonStage(
                        sourceBitmap = draft.sourceBitmap,
                        enhancedBitmap = draft.enhancedBitmap,
                        metadata = draft.mediaMetadata,
                        settings = draft.enhancement,
                        overlayHeadline = draft.title.ifBlank {
                            if (isArabic) "Madar • محتوى عالمي عالي الدقة" else "Madar • Ultra-Crisp Global Story"
                        },
                        isProcessing = draft.isProcessingMedia,
                        isArabic = isArabic
                    )

                    Text(
                        text = if (isArabic) "اسحب الفاصل للمقارنة بين الأصل والمعالجة • أو اختر قالبًا:" else "Drag slider to compare original vs enhanced • Or pick a template:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        templates.forEachIndexed { index, resId ->
                            val isSelected = draft.pickedImageUri == null &&
                                draft.pickedVideoUri == null &&
                                draft.selectedTemplateRes == resId
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .size(74.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectTemplate(resId) }
                                    .testTag("studio_template_$index")
                            ) {
                                Image(
                                    painter = painterResource(id = resId),
                                    contentDescription = "Template $index",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            // Pro Image Enhancement, 4K Video Upscaling & Noise Reduction Panel
            ProEnhancerControlPanel(
                settings = draft.enhancement,
                isArabic = isArabic,
                onSelectMediaKind = onSelectMediaKind,
                onSettingsChange = onEnhancementChange,
                onApplyAutoEnhance = onApplyAutoEnhance,
                onApplyUltraDenoise = onApplyUltraDenoise,
                onApplyCinemaHdr = onApplyCinemaHdr,
                onReset = onResetEnhancement
            )

            // Comprehensive Diverse-Style Font Library Section
            FontLibraryStudioSection(
                settings = draft.enhancement,
                isArabic = isArabic,
                onSelectFont = onSelectFont,
                onToggleOverlay = onToggleFontOverlay,
                onFontSizeChange = onFontSizeChange,
                onOpenFullFontLibrary = { showFontLibrarySheet = true }
            )

            // Post Composer Fields styled with the chosen Font
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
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
                        Text(
                            text = if (isArabic) "صياغة الرسالة العالمية" else "Craft Global Message",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onApplyStarter)
                                .testTag("studio_starter_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isArabic) "تعبئة ذكية" else "Smart Fill",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    val studioFieldColors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = onTitleChange,
                        label = { Text(if (isArabic) "العنوان الجاذب (يعرض فوق الغلاف)" else "Headline Hook (Rendered on Cover)") },
                        textStyle = TextStyle(fontFamily = selectedFont.fontFamily, fontWeight = FontWeight.Bold),
                        colors = studioFieldColors,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_title_input")
                    )

                    OutlinedTextField(
                        value = draft.body,
                        onValueChange = onBodyChange,
                        label = { Text(if (isArabic) "نص القصة أو الفكرة" else "Story or Perspective") },
                        textStyle = TextStyle(fontFamily = selectedFont.fontFamily, fontWeight = FontWeight.Medium),
                        colors = studioFieldColors,
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_body_input")
                    )

                    OutlinedTextField(
                        value = draft.hashtags,
                        onValueChange = onHashtagsChange,
                        label = { Text(if (isArabic) "الوسوم العالمية (Hashtags)" else "Global Hashtags") },
                        textStyle = TextStyle(fontWeight = FontWeight.SemiBold),
                        colors = studioFieldColors,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_hashtags_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) "إرفاق سطر ثنائي اللغة تلقائيًا" else "Attach Bilingual Global Line",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (isArabic) "يساعد القراء من ثقافات أخرى على التفاعل" else "Helps international audiences connect instantly",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = draft.includeBilingualTag,
                            onCheckedChange = onToggleBilingual,
                            modifier = Modifier.testTag("studio_bilingual_switch")
                        )
                    }
                }
            }

            // Direct Multi-Platform Publish Matrix
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text(
                    text = strings.studioPublishTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioPublishButton(
                        platform = SocialPlatform.FACEBOOK,
                        isArabic = isArabic,
                        onClick = { onPublishToPlatform(SocialPlatform.FACEBOOK) },
                        modifier = Modifier.weight(1f)
                    )
                    StudioPublishButton(
                        platform = SocialPlatform.TIKTOK,
                        isArabic = isArabic,
                        onClick = { onPublishToPlatform(SocialPlatform.TIKTOK) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioPublishButton(
                        platform = SocialPlatform.INSTAGRAM,
                        isArabic = isArabic,
                        onClick = { onPublishToPlatform(SocialPlatform.INSTAGRAM) },
                        modifier = Modifier.weight(1f)
                    )
                    StudioPublishButton(
                        platform = SocialPlatform.TWITTER,
                        isArabic = isArabic,
                        onClick = { onPublishToPlatform(SocialPlatform.TWITTER) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Direct Web Share Links for Unrestricted Browser / Cross-Platform Publishing
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isArabic) "روابط النشر المباشر عبر الويب (بدون قيود):" else "Direct Web Publish Links (Unrestricted):",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SocialPlatform.entries.forEach { platform ->
                            OutlinedButton(
                                onClick = { onPublishViaWebLink(platform) },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("studio_web_publish_${platform.id}")
                            ) {
                                Icon(
                                    imageVector = platform.brandIcon(),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = platform.label(language),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            NewsPlatformPublishingCard(
                integrations = uiState.newsPlatformIntegrations,
                recentDispatches = uiState.recentNewsDispatches,
                language = language,
                onPublishSingleSource = onPublishToNewsPlatform,
                onPublishSelectedSources = onPublishToSelectedNewsPlatforms
            )

            GlobalTrendsComparisonCard(
                trendsState = uiState.globalTrendsState,
                language = language,
                onRefresh = onRefreshGlobalTrends,
                onPublishTrendGlobally = onPublishTrendGlobally,
                onRunGlobalAutoPublishNow = onRunGlobalAutoPublishNow
            )

            SocialAutomationPanel(
                integrations = uiState.platformIntegrations,
                publishQueue = uiState.publishQueue,
                language = language,
                onAutomatePublish = onAutomateBackgroundCampaign,
                onRetryJob = onRetryPublishJob,
                onCancelJob = onCancelPublishJob,
                onClearFinished = onClearFinishedPublishJobs,
                onDispatchInteractiveFallback = onDispatchQueuedJobInteractive,
                globalAutoPublishEnabled = uiState.persisted.globalAutoPublishEnabled,
                globalAutoPublishIntervalHours = uiState.persisted.globalAutoPublishIntervalHours,
                globalAutoPublishPlatforms = uiState.persisted.globalAutoPublishPlatforms,
                lastGlobalPublishTopic = uiState.persisted.lastGlobalPublishTopic,
                lastGlobalPublishEpochMillis = uiState.persisted.lastGlobalPublishEpochMillis,
                onToggleGlobalAutoPublish = onToggleGlobalAutoPublish,
                onSelectGlobalIntervalHours = onSelectGlobalIntervalHours,
                onUpdateGlobalPlatforms = onUpdateGlobalPlatforms,
                onRunGlobalAutoPublishNow = onRunGlobalAutoPublishNow,
                pushNotificationsEnabled = uiState.persisted.pushNotificationsEnabled,
                hasFcmToken = uiState.persisted.fcmToken.isNotBlank(),
                onTogglePushNotifications = onTogglePushNotifications,
                onSendInstantGlobalAlert = onSendInstantGlobalAlert,
                onNotificationPermissionDenied = onNotificationPermissionDenied
            )

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showFontLibrarySheet) {
        FontLibraryPickerSheet(
            selectedFontId = draft.enhancement.selectedFontId,
            isArabic = isArabic,
            onSelectFont = onSelectFont,
            onDismiss = { showFontLibrarySheet = false }
        )
    }
}

@Composable
private fun StudioPublishButton(
    platform: SocialPlatform,
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = platform.brandColor(),
            contentColor = Color.White
        ),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 14.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("studio_publish_${platform.id}")
    ) {
        Icon(
            imageVector = platform.brandIcon(),
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (isArabic) "نشر على ${platform.labelAr}" else "Post to ${platform.labelEn}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun buildScore(
    hasTitle: Boolean,
    hasBody: Boolean,
    hasTags: Boolean,
    hasBilingual: Boolean,
    hasProEnhancement: Boolean
): Float {
    var score = 0.20f
    if (hasTitle) score += 0.18f
    if (hasBody) score += 0.22f
    if (hasTags) score += 0.12f
    if (hasBilingual) score += 0.13f
    if (hasProEnhancement) score += 0.15f
    return score.coerceIn(0f, 1f)
}
