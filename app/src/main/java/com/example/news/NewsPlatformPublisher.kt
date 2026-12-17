package com.example.news

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.example.BuildConfig
import com.example.model.GlobalLanguage
import com.example.sharing.SocialShareManager
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class NewsPlatformIntegrationStatus(
    val source: NewsPublisherSource,
    val isWebhookConfigured: Boolean,
    val protocolLabelAr: String,
    val protocolLabelEn: String
)

data class NewsPublishRequest(
    val source: NewsPublisherSource,
    val title: String,
    val summary: String = "",
    val body: String,
    val author: String = "Madar Contributor",
    val hashtags: List<String> = emptyList(),
    val languageCode: String = "ar",
    val referenceUrl: String? = null
)

data class NewsWebhookPayload(
    @Json(name = "publisher_id") val publisherId: String,
    @Json(name = "publisher_name") val publisherName: String,
    val country: String,
    val region: String,
    val title: String,
    val summary: String,
    val body: String,
    val author: String,
    val language: String,
    val hashtags: List<String>,
    @Json(name = "reference_url") val referenceUrl: String?,
    @Json(name = "dispatched_at_epoch_ms") val dispatchedAtEpochMs: Long
)

data class NewsPublishRecord(
    val id: String,
    val source: NewsPublisherSource,
    val title: String,
    val viaWebhookApi: Boolean,
    val statusDetailAr: String,
    val statusDetailEn: String,
    val timestampEpochMillis: Long
) {
    fun statusDetail(language: GlobalLanguage): String =
        if (language.isRtl) statusDetailAr else statusDetailEn
}

sealed class NewsPublishOutcome {
    data class PublishedViaWebhook(
        val source: NewsPublisherSource,
        val statusCode: Int,
        val messageAr: String,
        val messageEn: String
    ) : NewsPublishOutcome()

    data class DispatchedViaEditorialBridge(
        val source: NewsPublisherSource,
        val dispatchText: String,
        val portalOpened: Boolean,
        val messageAr: String,
        val messageEn: String
    ) : NewsPublishOutcome()

    data class Failed(
        val source: NewsPublisherSource,
        val errorMessage: String
    ) : NewsPublishOutcome()
}

object NewsPlatformCredentialsConfig {

    fun isConfiguredValue(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return false
        if (trimmed.startsWith("YOUR_", ignoreCase = true)) return false
        if (trimmed.equals("configure_in_secrets_panel", ignoreCase = true)) return false
        return true
    }

    fun isValidWebhookUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        return isConfiguredValue(trimmed) &&
            (trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true))
    }

    fun webhookUrlFor(source: NewsPublisherSource): String = when (source) {
        NewsPublisherSource.BBC -> BuildConfig.BBC_PUBLISH_WEBHOOK_URL.trim()
        NewsPublisherSource.REUTERS -> BuildConfig.REUTERS_PUBLISH_WEBHOOK_URL.trim()
        NewsPublisherSource.CNN -> BuildConfig.CNN_PUBLISH_WEBHOOK_URL.trim()
        NewsPublisherSource.NYT -> BuildConfig.NYT_PUBLISH_WEBHOOK_URL.trim()
        NewsPublisherSource.GUARDIAN -> BuildConfig.GUARDIAN_PUBLISH_WEBHOOK_URL.trim()
        NewsPublisherSource.AL_JAZEERA -> BuildConfig.ALJAZEERA_PUBLISH_WEBHOOK_URL.trim()
        NewsPublisherSource.AL_ARABIYA -> BuildConfig.ALARABIYA_PUBLISH_WEBHOOK_URL.trim()
        NewsPublisherSource.FRANCE_24 -> BuildConfig.FRANCE24_PUBLISH_WEBHOOK_URL.trim()
        NewsPublisherSource.DW -> BuildConfig.DW_PUBLISH_WEBHOOK_URL.trim()
        NewsPublisherSource.RT -> BuildConfig.RT_PUBLISH_WEBHOOK_URL.trim()
        NewsPublisherSource.NHK -> BuildConfig.NHK_PUBLISH_WEBHOOK_URL.trim()
    }

    fun apiKeyFor(source: NewsPublisherSource): String = when (source) {
        NewsPublisherSource.BBC -> BuildConfig.BBC_PUBLISH_API_KEY.trim()
        NewsPublisherSource.REUTERS -> BuildConfig.REUTERS_PUBLISH_API_KEY.trim()
        NewsPublisherSource.CNN -> BuildConfig.CNN_PUBLISH_API_KEY.trim()
        NewsPublisherSource.NYT -> BuildConfig.NYT_PUBLISH_API_KEY.trim()
        NewsPublisherSource.GUARDIAN -> BuildConfig.GUARDIAN_PUBLISH_API_KEY.trim()
        NewsPublisherSource.AL_JAZEERA -> BuildConfig.ALJAZEERA_PUBLISH_API_KEY.trim()
        NewsPublisherSource.AL_ARABIYA -> BuildConfig.ALARABIYA_PUBLISH_API_KEY.trim()
        NewsPublisherSource.FRANCE_24 -> BuildConfig.FRANCE24_PUBLISH_API_KEY.trim()
        NewsPublisherSource.DW -> BuildConfig.DW_PUBLISH_API_KEY.trim()
        NewsPublisherSource.RT -> BuildConfig.RT_PUBLISH_API_KEY.trim()
        NewsPublisherSource.NHK -> BuildConfig.NHK_PUBLISH_API_KEY.trim()
    }

    fun integrationStatuses(): List<NewsPlatformIntegrationStatus> = NewsPublisherSource.entries.map { source ->
        val webhookReady = isValidWebhookUrl(webhookUrlFor(source))
        NewsPlatformIntegrationStatus(
            source = source,
            isWebhookConfigured = webhookReady,
            protocolLabelAr = if (webhookReady) "API متصل" else "تفعيل API / تحريري",
            protocolLabelEn = if (webhookReady) "API Connected" else "API / Editorial Ready"
        )
    }
}

class NewsPlatformPublisher(
    private val httpClient: OkHttpClient = defaultHttpClient,
    private val webhookResolver: (NewsPublisherSource) -> Pair<String, String> = { source ->
        NewsPlatformCredentialsConfig.webhookUrlFor(source) to NewsPlatformCredentialsConfig.apiKeyFor(source)
    }
) {

    fun formatEditorialDispatch(
        request: NewsPublishRequest,
        language: GlobalLanguage
    ): String {
        val isRtl = language.isRtl || request.source.isRtlFeed
        val tagsText = request.hashtags
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")

        return buildString {
            if (isRtl) {
                append("📰 نشرة تحريرية عبر تطبيق Madar\n")
                append("الجهة المستهدفة: ${request.source.labelAr} (${request.source.labelEn})\n")
                append("━━━━━━━━━━━━━━━━━━━━\n")
                append("العنوان: ${request.title.trim()}\n\n")
                if (request.summary.isNotBlank()) {
                    append("الملخص: ${request.summary.trim()}\n\n")
                }
                append("${request.body.trim()}\n\n")
                append("المُرسل: ${request.author.ifBlank { "فريق مدار العالمي" }}\n")
                if (!request.referenceUrl.isNullOrBlank()) {
                    append("المرجع: ${request.referenceUrl.trim()}\n")
                }
            } else {
                append("📰 MADAR GLOBAL NEWS WIRE\n")
                append("Target Outlet: ${request.source.labelEn}\n")
                append("━━━━━━━━━━━━━━━━━━━━\n")
                append("HEADLINE: ${request.title.trim()}\n\n")
                if (request.summary.isNotBlank()) {
                    append("LEAD: ${request.summary.trim()}\n\n")
                }
                append("${request.body.trim()}\n\n")
                append("Author: ${request.author.ifBlank { "Madar Contributor" }}\n")
                if (!request.referenceUrl.isNullOrBlank()) {
                    append("Reference: ${request.referenceUrl.trim()}\n")
                }
            }
            if (tagsText.isNotBlank()) {
                append("\n$tagsText")
            }
        }.trim()
    }

    suspend fun publishToNewsPlatform(
        context: Context?,
        request: NewsPublishRequest,
        language: GlobalLanguage,
        openPortalIfNoWebhook: Boolean = true
    ): NewsPublishOutcome = withContext(Dispatchers.IO) {
        val (webhookUrl, apiKey) = webhookResolver(request.source)
        val dispatchText = formatEditorialDispatch(request, language)

        if (NewsPlatformCredentialsConfig.isValidWebhookUrl(webhookUrl)) {
            return@withContext postToWebhook(
                webhookUrl = webhookUrl,
                apiKey = apiKey,
                request = request
            )
        }

        var openedPortal = false
        if (context != null) {
            withContext(Dispatchers.Main) {
                SocialShareManager.copyToClipboard(
                    context = context,
                    label = "Madar Press Wire (${request.source.labelEn})",
                    text = dispatchText
                )
                if (openPortalIfNoWebhook) {
                    openedPortal = openExternalUrl(context, request.source.editorialSubmissionUrl)
                    if (!openedPortal) {
                        openedPortal = SocialShareManager.openSystemChooser(
                            context = context,
                            caption = dispatchText,
                            mediaUri = null,
                            mimeType = "text/plain"
                        )
                    }
                }
            }
        }

        val labelAr = request.source.labelAr
        val labelEn = request.source.labelEn
        NewsPublishOutcome.DispatchedViaEditorialBridge(
            source = request.source,
            dispatchText = dispatchText,
            portalOpened = openedPortal,
            messageAr = if (openedPortal) {
                "تم نسخ الصياغة التحريرية وفتح بوابة النشر لـ $labelAr"
            } else {
                "تم تجهيز ونسخ الصياغة التحريرية جاهزة للإرسال إلى $labelAr"
            },
            messageEn = if (openedPortal) {
                "Editorial dispatch copied & submission portal opened for $labelEn"
            } else {
                "Editorial dispatch formatted and copied for $labelEn"
            }
        )
    }

    suspend fun publishToMultiplePlatforms(
        context: Context?,
        sources: List<NewsPublisherSource>,
        requestTemplate: (NewsPublisherSource) -> NewsPublishRequest,
        language: GlobalLanguage,
        openPortalForPrimaryFallback: Boolean = false
    ): List<NewsPublishOutcome> {
        if (sources.isEmpty()) return emptyList()
        val outcomes = coroutineScope {
            sources.mapIndexed { idx, source ->
                async {
                    publishToNewsPlatform(
                        context = context,
                        request = requestTemplate(source),
                        language = language,
                        openPortalIfNoWebhook = openPortalForPrimaryFallback && idx == 0
                    )
                }
            }.awaitAll()
        }
        return outcomes
    }

    private fun postToWebhook(
        webhookUrl: String,
        apiKey: String,
        request: NewsPublishRequest
    ): NewsPublishOutcome {
        return try {
            val payload = NewsWebhookPayload(
                publisherId = request.source.id,
                publisherName = request.source.labelEn,
                country = request.source.countryEn,
                region = request.source.regionGroup.id,
                title = request.title,
                summary = request.summary.ifBlank { request.body.take(180) },
                body = request.body,
                author = request.author,
                language = request.languageCode,
                hashtags = request.hashtags,
                referenceUrl = request.referenceUrl,
                dispatchedAtEpochMs = System.currentTimeMillis()
            )
            val json = payloadAdapter.toJson(payload)
            val builder = Request.Builder()
                .url(webhookUrl)
                .header("Content-Type", "application/json; charset=utf-8")
                .header("User-Agent", "MadarGlobalPublisher/1.0")
                .post(json.toRequestBody("application/json; charset=utf-8".toMediaType()))
            if (NewsPlatformCredentialsConfig.isConfiguredValue(apiKey)) {
                builder.header("Authorization", "Bearer $apiKey")
            }

            httpClient.newCall(builder.build()).execute().use { response ->
                if (response.isSuccessful) {
                    NewsPublishOutcome.PublishedViaWebhook(
                        source = request.source,
                        statusCode = response.code,
                        messageAr = "تم الإرسال مباشرةً عبر Webhook API إلى ${request.source.labelAr} (${response.code})",
                        messageEn = "Published directly via Webhook API to ${request.source.labelEn} (${response.code})"
                    )
                } else {
                    NewsPublishOutcome.Failed(
                        source = request.source,
                        errorMessage = "HTTP ${response.code}"
                    )
                }
            }
        } catch (e: Exception) {
            NewsPublishOutcome.Failed(
                source = request.source,
                errorMessage = e.localizedMessage ?: "Webhook request failed"
            )
        }
    }

    companion object {
        private val moshi: Moshi by lazy {
            Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
        }

        private val payloadAdapter by lazy {
            moshi.adapter(NewsWebhookPayload::class.java)
        }

        private val defaultHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()
        }

        fun openExternalUrl(context: Context, url: String): Boolean {
            val clean = url.trim()
            if (!clean.startsWith("http")) return false
            val uri = Uri.parse(clean)
            val customTabLaunched = runCatching {
                val customTabsIntent = CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                customTabsIntent.launchUrl(context, uri)
                true
            }.getOrDefault(false)
            if (customTabLaunched) return true

            return runCatching {
                val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
                true
            }.getOrDefault(false)
        }
    }
}
