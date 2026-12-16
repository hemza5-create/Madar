package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.AppStrings
import com.example.model.GlobalLanguage
import com.example.model.SocialPlatform
import com.example.social.PlatformIntegrationStatus
import com.example.social.queue.PublishJobEntity
import com.example.social.queue.PublishJobStatus

@Composable
fun SocialAutomationPanel(
    integrations: List<PlatformIntegrationStatus>,
    publishQueue: List<PublishJobEntity>,
    language: GlobalLanguage,
    onAutomatePublish: (List<SocialPlatform>) -> Unit,
    onRetryJob: (String) -> Unit,
    onCancelJob: (String) -> Unit,
    onClearFinished: () -> Unit,
    onDispatchInteractiveFallback: (PublishJobEntity) -> Unit,
    globalAutoPublishEnabled: Boolean = true,
    globalAutoPublishIntervalHours: Int = 6,
    globalAutoPublishPlatforms: Set<SocialPlatform> = SocialPlatform.entries.toSet(),
    lastGlobalPublishTopic: String = "",
    lastGlobalPublishEpochMillis: Long = 0L,
    onToggleGlobalAutoPublish: (Boolean) -> Unit = {},
    onSelectGlobalIntervalHours: (Int) -> Unit = {},
    onUpdateGlobalPlatforms: (Set<SocialPlatform>) -> Unit = {},
    onRunGlobalAutoPublishNow: () -> Unit = {},
    pushNotificationsEnabled: Boolean = true,
    hasFcmToken: Boolean = false,
    onTogglePushNotifications: (Boolean) -> Unit = {},
    onSendInstantGlobalAlert: () -> Unit = {},
    onNotificationPermissionDenied: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isArabic = language == GlobalLanguage.ARABIC
    val strings = AppStrings.of(language)
    val context = LocalContext.current
    var selectedPlatforms by remember(globalAutoPublishPlatforms) {
        mutableStateOf(globalAutoPublishPlatforms.ifEmpty { SocialPlatform.entries.toSet() })
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onTogglePushNotifications(true)
        } else {
            onTogglePushNotifications(false)
            onNotificationPermissionDenied()
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("social_automation_panel")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.automationPanelTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.automationPanelSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // SDK & API Status Matrix Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                integrations.forEach { info ->
                    val readyBadge = if (info.isCloudApiConfigured) {
                        if (isArabic) "API متصل" else "API Ready"
                    } else if (info.isNativeSdkReady) {
                        if (isArabic) "SDK جاهز" else "SDK Ready"
                    } else {
                        if (isArabic) "توجيه آمن" else "Intent Bridge"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = info.platform.brandIcon(),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = info.platform.label(language),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = info.sdkName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${info.apiEndpointName} • $readyBadge",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Platform Selection Chips for Multi-Platform Async Campaign
            Text(
                text = if (isArabic) "اختر المنصات للنشر التلقائي غير المتزامن:" else "Target platforms for background campaign:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SocialPlatform.entries.forEach { platform ->
                    val selected = platform in selectedPlatforms
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val updated = if (selected && selectedPlatforms.size > 1) {
                                selectedPlatforms - platform
                            } else {
                                selectedPlatforms + platform
                            }
                            selectedPlatforms = updated
                            onUpdateGlobalPlatforms(updated)
                        },
                        label = { Text(platform.label(language), fontWeight = FontWeight.SemiBold) },
                        leadingIcon = {
                            Icon(
                                imageVector = platform.brandIcon(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("automation_chip_${platform.id}")
                    )
                }
            }

            Button(
                onClick = { onAutomatePublish(selectedPlatforms.toList()) },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("studio_async_automate_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ScheduleSend,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isArabic) {
                        "جدولة النشر بالخلفية (${selectedPlatforms.size} منصات)"
                    } else {
                        "Automate Async Background Publish (${selectedPlatforms.size})"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            // Global Worldwide Periodic Auto-Publish Configuration
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("global_autopublish_config_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = strings.globalAutoPublishTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = strings.globalAutoPublishSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = globalAutoPublishEnabled,
                            onCheckedChange = onToggleGlobalAutoPublish,
                            modifier = Modifier.testTag("global_autopublish_switch")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(1, 6, 12, 24).forEach { hours ->
                            val isSelectedInterval = globalAutoPublishIntervalHours == hours
                            val label = if (isArabic) "كل ${hours}س" else "Every ${hours}h"
                            FilterChip(
                                selected = isSelectedInterval,
                                onClick = { onSelectGlobalIntervalHours(hours) },
                                label = { Text(label, fontWeight = FontWeight.SemiBold) },
                                enabled = globalAutoPublishEnabled,
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("global_interval_${hours}h")
                            )
                        }
                    }

                    if (lastGlobalPublishTopic.isNotBlank() && lastGlobalPublishEpochMillis > 0L) {
                        Text(
                            text = if (isArabic) {
                                "آخر نشر عالمي: $lastGlobalPublishTopic"
                            } else {
                                "Last global dispatch: $lastGlobalPublishTopic"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onRunGlobalAutoPublishNow,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("run_global_autopublish_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RocketLaunch,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.globalAutoPublishRunNow,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Instant Global Push Notifications & FCM Broadcast Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.48f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("push_notifications_config_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = strings.notificationsTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = strings.notificationsSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = pushNotificationsEnabled,
                            onCheckedChange = { requestedEnable ->
                                if (requestedEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onTogglePushNotifications(true)
                                    } else {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    onTogglePushNotifications(requestedEnable)
                                }
                            },
                            modifier = Modifier.testTag("push_notifications_switch")
                        )
                    }

                    Text(
                        text = if (isArabic) {
                            val tokenTag = if (hasFcmToken) "FCM Token جاهز" else "جارٍ ربط FCM"
                            "القنوات المشتركة: madar_global_all + اللغة والاهتمامات • $tokenTag"
                        } else {
                            val tokenTag = if (hasFcmToken) "FCM Token Active" else "Syncing FCM"
                            "Subscribed Topics: madar_global_all + Locale/Interests • $tokenTag"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSendInstantGlobalAlert()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("send_instant_global_alert_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.notificationsSendNow,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (publishQueue.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Api,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isArabic) {
                                "طابور المهام الخلفية (${publishQueue.size})"
                            } else {
                                "Background Publish Queue (${publishQueue.size})"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(
                        onClick = onClearFinished,
                        modifier = Modifier.testTag("clear_publish_queue_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ClearAll,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isArabic) "تنظيف المكتمل" else "Clear Done")
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    publishQueue.take(6).forEach { job ->
                        PublishQueueJobCard(
                            job = job,
                            language = language,
                            onRetry = { onRetryJob(job.id) },
                            onCancel = { onCancelJob(job.id) },
                            onDispatchInteractive = { onDispatchInteractiveFallback(job) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PublishQueueJobCard(
    job: PublishJobEntity,
    language: GlobalLanguage,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDispatchInteractive: () -> Unit
) {
    val isArabic = language == GlobalLanguage.ARABIC
    val platform = SocialPlatform.entries.firstOrNull { it.id == job.platformId } ?: SocialPlatform.FACEBOOK

    val statusIcon = when (job.status) {
        PublishJobStatus.PUBLISHED_API -> Icons.Filled.CheckCircle
        PublishJobStatus.AWAITING_CREDENTIALS -> Icons.Filled.Key
        PublishJobStatus.FAILED -> Icons.Filled.ErrorOutline
        PublishJobStatus.RUNNING -> Icons.Filled.CloudUpload
        else -> Icons.Filled.HourglassTop
    }

    val statusTint = when (job.status) {
        PublishJobStatus.PUBLISHED_API -> MaterialTheme.colorScheme.primary
        PublishJobStatus.FAILED -> MaterialTheme.colorScheme.error
        PublishJobStatus.AWAITING_CREDENTIALS -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("queue_job_${job.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = job.status,
                        tint = statusTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${platform.label(language)} • ${job.title}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onCancel
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = if (isArabic) "إزالة المهمة" else "Remove job",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = job.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (job.status == PublishJobStatus.AWAITING_CREDENTIALS || job.status == PublishJobStatus.FAILED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDispatchInteractive,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = if (isArabic) "إرسال عبر SDK/التطبيق" else "Send via SDK/App",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    OutlinedButton(
                        onClick = onRetry,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isArabic) "إعادة" else "Retry",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}
