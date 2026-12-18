package com.example.trends

import com.example.model.GlobalLanguage
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class TargetCountrySpec(
    val countryCode: String,
    val flagEmoji: String,
    val nameAr: String,
    val nameEn: String,
    val wikiProject: String
) {
    fun displayName(language: GlobalLanguage): String = when (language) {
        GlobalLanguage.ARABIC, GlobalLanguage.PERSIAN -> nameAr
        else -> nameEn
    }
}

data class GlobalCountryTrend(
    val countryCode: String,
    val flagEmoji: String,
    val countryNameAr: String,
    val countryNameEn: String,
    val topTopic: String,
    val approxTraffic: String?,
    val dataSourceName: String,
    val sourceUrl: String,
    val fetchedAtEpochMillis: Long
) {
    fun countryName(language: GlobalLanguage): String = when (language) {
        GlobalLanguage.ARABIC, GlobalLanguage.PERSIAN -> countryNameAr
        else -> countryNameEn
    }
}

sealed interface GlobalTrendsUiState {
    data object Loading : GlobalTrendsUiState
    data class Loaded(
        val trends: List<GlobalCountryTrend>,
        val lastUpdatedEpochMillis: Long
    ) : GlobalTrendsUiState
    data class Error(val messageAr: String, val messageEn: String) : GlobalTrendsUiState {
        fun message(language: GlobalLanguage): String =
            if (language == GlobalLanguage.ARABIC || language == GlobalLanguage.PERSIAN) messageAr else messageEn
    }
}

data class WikimediaTopResponse(
    val items: List<WikimediaTopDayItem>? = null
)

data class WikimediaTopDayItem(
    val articles: List<WikimediaArticleEntry>? = null
)

data class WikimediaArticleEntry(
    val article: String? = null,
    val views: Long? = null,
    val rank: Int? = null
)

object GlobalTrendParsers {
    private val ignoredWikiTitles = setOf(
        "Main_Page",
        "الصفحة_الرئيسية",
        "Wikipédia:Accueil_principal",
        "Wikipedia:Hauptseite",
        "Wikipedia:Portada",
        "Википедия:Заглавная_страница",
        "メインページ",
        "-"
    )

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val wikimediaAdapter by lazy {
        moshi.adapter(WikimediaTopResponse::class.java)
    }

    data class RssTopEntry(
        val topic: String,
        val approxTraffic: String?
    )

    fun parseGoogleTrendsRss(xml: String): RssTopEntry? {
        if (xml.isBlank()) return null
        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                isNamespaceAware = true
            }
            val builder = factory.newDocumentBuilder()
            val document = builder.parse(InputSource(StringReader(xml.trim())))
            val items = document.getElementsByTagName("item")
            for (i in 0 until items.length) {
                val itemNode = items.item(i)
                if (itemNode.nodeType != Node.ELEMENT_NODE) continue
                val element = itemNode as Element
                val title = firstChildText(element, "title")?.trim().orEmpty()
                if (title.isNotEmpty()) {
                    val traffic = firstChildText(element, "approx_traffic")?.trim()
                        ?.takeIf { it.isNotEmpty() }
                    return@runCatching RssTopEntry(topic = title, approxTraffic = traffic)
                }
            }
            null
        }.getOrNull()
    }

    private fun firstChildText(parent: Element, localTagName: String): String? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE) {
                val local = child.localName ?: child.nodeName.substringAfter(':')
                if (local.equals(localTagName, ignoreCase = true)) {
                    return child.textContent
                }
            }
        }
        return null
    }

    fun parseWikimediaTopArticle(json: String): Pair<String, Long?>? {
        if (json.isBlank()) return null
        return runCatching {
            val parsed = wikimediaAdapter.fromJson(json) ?: return@runCatching null
            val articles = parsed.items?.firstOrNull()?.articles.orEmpty()
            val top = articles.firstOrNull { entry ->
                val title = entry.article?.trim().orEmpty()
                title.isNotEmpty() &&
                    title !in ignoredWikiTitles &&
                    !title.startsWith("Special:") &&
                    !title.startsWith("خاص:") &&
                    !title.startsWith("Wikipedia:") &&
                    !title.startsWith("File:")
            } ?: return@runCatching null
            val readableTitle = top.article!!.replace('_', ' ').trim()
            readableTitle to top.views
        }.getOrNull()
    }
}

class GlobalTrendsRepository(
    private val httpClient: OkHttpClient = defaultHttpClient,
    private val googleTrendsBaseUrl: String = "https://trends.google.com",
    private val wikimediaBaseUrl: String = "https://wikimedia.org"
) {

    suspend fun fetchGlobalCountryTrends(
        countries: List<TargetCountrySpec> = defaultCountries
    ): Result<List<GlobalCountryTrend>> = withContext(Dispatchers.IO) {
        val fetched = coroutineScope {
            countries.map { spec ->
                async { fetchSingleCountryTrend(spec) }
            }.awaitAll().filterNotNull()
        }

        if (fetched.isEmpty()) {
            Result.failure(
                IllegalStateException("Unable to reach live Google Trends or Wikimedia endpoints.")
            )
        } else {
            Result.success(fetched)
        }
    }

    private fun fetchSingleCountryTrend(spec: TargetCountrySpec): GlobalCountryTrend? {
        val rssUrl = "${googleTrendsBaseUrl.trimEnd('/')}/trending/rss?geo=${spec.countryCode}"
        val rssResult = executeGet(rssUrl)
        if (rssResult != null) {
            val entry = GlobalTrendParsers.parseGoogleTrendsRss(rssResult)
            if (entry != null) {
                return GlobalCountryTrend(
                    countryCode = spec.countryCode,
                    flagEmoji = spec.flagEmoji,
                    countryNameAr = spec.nameAr,
                    countryNameEn = spec.nameEn,
                    topTopic = entry.topic,
                    approxTraffic = entry.approxTraffic,
                    dataSourceName = "Google Trends RSS (trends.google.com)",
                    sourceUrl = rssUrl,
                    fetchedAtEpochMillis = System.currentTimeMillis()
                )
            }
        }

        val (yyyy, mm, dd) = yesterdayUtcDateParts()
        val wikiUrl = "${wikimediaBaseUrl.trimEnd('/')}/api/rest_v1/metrics/pageviews/top/${spec.wikiProject}/all-access/$yyyy/$mm/$dd"
        val wikiResult = executeGet(wikiUrl)
        if (wikiResult != null) {
            val topArticle = GlobalTrendParsers.parseWikimediaTopArticle(wikiResult)
            if (topArticle != null) {
                val (topic, views) = topArticle
                val trafficText = views?.let { formatViewsCompact(it) }
                return GlobalCountryTrend(
                    countryCode = spec.countryCode,
                    flagEmoji = spec.flagEmoji,
                    countryNameAr = spec.nameAr,
                    countryNameEn = spec.nameEn,
                    topTopic = topic,
                    approxTraffic = trafficText,
                    dataSourceName = "Wikimedia Pageviews API (${spec.wikiProject})",
                    sourceUrl = wikiUrl,
                    fetchedAtEpochMillis = System.currentTimeMillis()
                )
            }
        }

        return null
    }

    private fun executeGet(url: String): String? {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "MadarGlobalApp/1.0 (https://madar.global)")
                .header("Accept", "application/rss+xml, application/xml, application/json")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.string()
            }
        }.getOrNull()
    }

    private fun yesterdayUtcDateParts(): Triple<String, String, String> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            add(Calendar.DAY_OF_MONTH, -1)
        }
        val yearFmt = SimpleDateFormat("yyyy", Locale.US).apply { timeZone = cal.timeZone }
        val monthFmt = SimpleDateFormat("MM", Locale.US).apply { timeZone = cal.timeZone }
        val dayFmt = SimpleDateFormat("dd", Locale.US).apply { timeZone = cal.timeZone }
        return Triple(
            yearFmt.format(cal.time),
            monthFmt.format(cal.time),
            dayFmt.format(cal.time)
        )
    }

    private fun formatViewsCompact(views: Long): String = when {
        views >= 1_000_000 -> "${views / 1_000_000}M+ views"
        views >= 1_000 -> "${views / 1_000}K+ views"
        else -> "$views views"
    }

    companion object {
        private val defaultHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(7, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(14, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }

        val defaultCountries: List<TargetCountrySpec> = listOf(
            TargetCountrySpec("US", "🇺🇸", "الولايات المتحدة", "United States", "en.wikipedia"),
            TargetCountrySpec("SA", "🇸🇦", "السعودية", "Saudi Arabia", "ar.wikipedia"),
            TargetCountrySpec("EG", "🇪🇬", "مصر", "Egypt", "ar.wikipedia"),
            TargetCountrySpec("AE", "🇦🇪", "الإمارات", "United Arab Emirates", "ar.wikipedia"),
            TargetCountrySpec("MA", "🇲🇦", "المغرب", "Morocco", "ar.wikipedia"),
            TargetCountrySpec("GB", "🇬🇧", "المملكة المتحدة", "United Kingdom", "en.wikipedia"),
            TargetCountrySpec("FR", "🇫🇷", "فرنسا", "France", "fr.wikipedia"),
            TargetCountrySpec("DE", "🇩🇪", "ألمانيا", "Germany", "de.wikipedia"),
            TargetCountrySpec("ES", "🇪🇸", "إسبانيا", "Spain", "es.wikipedia"),
            TargetCountrySpec("BR", "🇧🇷", "البرازيل", "Brazil", "pt.wikipedia"),
            TargetCountrySpec("IN", "🇮🇳", "الهند", "India", "hi.wikipedia"),
            TargetCountrySpec("ID", "🇮🇩", "إندونيسيا", "Indonesia", "id.wikipedia"),
            TargetCountrySpec("TR", "🇹🇷", "تركيا", "Turkey", "tr.wikipedia"),
            TargetCountrySpec("JP", "🇯🇵", "اليابان", "Japan", "ja.wikipedia")
        )
    }
}
