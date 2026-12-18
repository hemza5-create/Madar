package com.example.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.data.ContentCatalog
import com.example.data.PreferencesRepository
import com.example.model.GlobalLanguage
import com.example.model.SocialPlatform
import com.example.notifications.GlobalNotificationManager
import com.example.sharing.SocialShareManager
import com.example.trends.GlobalCountryTrend
import com.example.trends.GlobalTrendsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object GlobalAutoPublishFormatter {

    fun buildDigestTitle(
        trends: List<GlobalCountryTrend>,
        language: GlobalLanguage
    ): String {
        val lead = trends.firstOrNull()
        return if (lead != null) {
            when (language) {
                GlobalLanguage.ARABIC -> "ترند عالمي (${lead.flagEmoji} ${lead.countryNameAr}): ${lead.topTopic}"
                GlobalLanguage.PERSIAN -> "ترند جهانی (${lead.flagEmoji} ${lead.countryNameAr}): ${lead.topTopic}"
                else -> "Global Trend (${lead.flagEmoji} ${lead.countryNameEn}): ${lead.topTopic}"
            }
        } else {
            val featured = ContentCatalog.items.firstOrNull()
            featured?.title?.get(language) ?: "Madar Global Pulse"
        }
    }

    fun buildGlobalCaption(
        trends: List<GlobalCountryTrend>,
        platform: SocialPlatform,
        language: GlobalLanguage
    ): String {
        val title = buildDigestTitle(trends, language)
        val body = if (trends.isNotEmpty()) {
            val summaryRows = trends.take(5).joinToString("\n") { row ->
                val traffic = row.approxTraffic?.let { " ($it)" } ?: ""
                "${row.flagEmoji} ${row.countryName(language)}: ${row.topTopic}$traffic — ${row.dataSourceName}"
            }
            val bilingualFooter = if (language == GlobalLanguage.ARABIC || language == GlobalLanguage.PERSIAN) {
                "🌍 نبض البحث العالمي المصنف حسب الدول عبر Madar\nGlobal Search Pulse via Madar"
            } else {
                "🌍 Live Global Search Trends by Country via Madar\nنبض البحث العالمي عبر مدار"
            }
            "$summaryRows\n\n$bilingualFooter"
        } else {
            val featured = ContentCatalog.items.firstOrNull()
            featured?.summary?.get(language)
                ?: "Sharing cross-cultural stories globally via Madar."
        }

        val hashtags = buildString {
            append("#Madar #GlobalTrends #WorldPulse")
            trends.take(3).forEach { row ->
                val sanitized = row.topTopic
                    .replace(Regex("[^\\p{L}\\p{N}]"), "")
                    .take(24)
                if (sanitized.length >= 2) {
                    append(" #").append(sanitized)
                }
            }
        }

        return SocialShareManager.formatCustomCaption(
            title = title,
            body = body,
            hashtags = hashtags,
            platform = platform
        )
    }

    fun buildSingleTrendCaption(
        trend: GlobalCountryTrend,
        platform: SocialPlatform,
        language: GlobalLanguage
    ): String {
        val isRtl = language == GlobalLanguage.ARABIC || language == GlobalLanguage.PERSIAN
        val title = if (isRtl) {
            "${trend.flagEmoji} الأكثر بحثاً في ${trend.countryNameAr}: ${trend.topTopic}"
        } else {
            "${trend.flagEmoji} Most Searched in ${trend.countryNameEn}: ${trend.topTopic}"
        }
        val trafficSuffix = trend.approxTraffic?.let { " • $it" } ?: ""
        val body = if (isRtl) {
            "المصدر: ${trend.dataSourceName}$trafficSuffix\n🌍 نشر عالمي تلقائي عبر تطبيق Madar\nLive global discovery via Madar"
        } else {
            "Source: ${trend.dataSourceName}$trafficSuffix\n🌍 Auto-published globally via Madar"
        }
        val topicTag = trend.topTopic.replace(Regex("[^\\p{L}\\p{N}]"), "").take(24)
        val hashtags = buildString {
            append("#Madar #GlobalTrends #${trend.countryCode}")
            if (topicTag.length >= 2) append(" #$topicTag")
        }
        return SocialShareManager.formatCustomCaption(
            title = title,
            body = body,
            hashtags = hashtags,
            platform = platform
        )
    }
}

class GlobalAutoPublishWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefsRepo = PreferencesRepository(applicationContext)
        val persisted = prefsRepo.userState.first()
        val isManualTrigger = inputData.getBoolean(KEY_MANUAL_TRIGGER, false)

        if (!isManualTrigger && !persisted.globalAutoPublishEnabled) {
            return@withContext Result.success()
        }

        val trendsResult = GlobalTrendsRepository().fetchGlobalCountryTrends()
        val trends = trendsResult.getOrDefault(emptyList())

        val platforms = persisted.globalAutoPublishPlatforms.toList()
            .ifEmpty { SocialPlatform.entries }

        val title = GlobalAutoPublishFormatter.buildDigestTitle(trends, persisted.language)
        val mediaUri = SocialShareManager.exportDrawableToUri(
            context = applicationContext,
            drawableRes = R.drawable.img_hero_global,
            fileNamePrefix = "madar_global_autopublish"
        )

        SocialAutomationScheduler.enqueueCampaign(
            context = applicationContext,
            platforms = platforms,
            title = title,
            captionProvider = { platform ->
                GlobalAutoPublishFormatter.buildGlobalCaption(
                    trends = trends,
                    platform = platform,
                    language = persisted.language
                )
            },
            mediaUrl = trends.firstOrNull()?.sourceUrl ?: "https://trends.google.com",
            localMediaUri = mediaUri,
            mimeType = "image/*"
        )

        val now = System.currentTimeMillis()
        prefsRepo.updateGlobalPublishTelemetry(
            epochMillis = now,
            topic = title,
            countriesCount = trends.size
        )

        if (persisted.pushNotificationsEnabled) {
            GlobalNotificationManager.notifyGlobalPublishDispatched(
                context = applicationContext,
                topicTitle = title,
                platformCount = platforms.size,
                language = persisted.language
            )
        }

        Result.success(
            workDataOf(
                KEY_PUBLISHED_TOPIC to title,
                KEY_COUNTRIES_COUNT to trends.size,
                KEY_PUBLISHED_AT to now
            )
        )
    }

    companion object {
        const val KEY_MANUAL_TRIGGER = "global_autopublish_manual"
        const val KEY_PUBLISHED_TOPIC = "global_published_topic"
        const val KEY_COUNTRIES_COUNT = "global_countries_count"
        const val KEY_PUBLISHED_AT = "global_published_at"
    }
}

object GlobalAutoPublishScheduler {
    private const val PERIODIC_GLOBAL_PUBLISH_WORK = "madar_global_autopublish_periodic"
    private const val IMMEDIATE_GLOBAL_PUBLISH_WORK = "madar_global_autopublish_immediate"

    private val connectedConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun schedulePeriodicGlobalPublish(
        context: Context,
        enabled: Boolean,
        intervalHours: Int = 6
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(PERIODIC_GLOBAL_PUBLISH_WORK)
            return
        }
        val hours = intervalHours.coerceIn(1, 24).toLong()
        val request = PeriodicWorkRequestBuilder<GlobalAutoPublishWorker>(
            hours, TimeUnit.HOURS
        )
            .setConstraints(connectedConstraints)
            .setInputData(workDataOf(GlobalAutoPublishWorker.KEY_MANUAL_TRIGGER to false))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .addTag("global_autopublish")
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_GLOBAL_PUBLISH_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerImmediateGlobalPublish(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val request = OneTimeWorkRequestBuilder<GlobalAutoPublishWorker>()
            .setConstraints(connectedConstraints)
            .setInputData(workDataOf(GlobalAutoPublishWorker.KEY_MANUAL_TRIGGER to true))
            .addTag("global_autopublish")
            .build()

        workManager.enqueueUniqueWork(
            IMMEDIATE_GLOBAL_PUBLISH_WORK,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelAllWork(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        workManager.cancelUniqueWork(PERIODIC_GLOBAL_PUBLISH_WORK)
        workManager.cancelUniqueWork(IMMEDIATE_GLOBAL_PUBLISH_WORK)
        workManager.cancelAllWorkByTag("global_autopublish")
    }
}
