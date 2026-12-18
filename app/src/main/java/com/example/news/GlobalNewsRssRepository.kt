package com.example.news

import com.example.R
import com.example.model.ContentType
import com.example.model.GlobalLanguage
import com.example.model.MediaContentItem
import com.example.model.MultilingualText
import com.example.model.TopicCategory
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
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs

enum class NewsRegionGroup(
    val id: String,
    val labelAr: String,
    val labelEn: String
) {
    GLOBAL(
        id = "global",
        labelAr = "مصادر الأخبار العالمية",
        labelEn = "Global News"
    ),
    MIDDLE_EAST_WORLD(
        id = "middle_east_world",
        labelAr = "الشرق الأوسط والعالم",
        labelEn = "Middle East & World"
    );

    fun label(language: GlobalLanguage): String = if (language.isRtl) labelAr else labelEn
}

enum class NewsPublisherSource(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val countryAr: String,
    val countryEn: String,
    val regionGroup: NewsRegionGroup,
    val rssUrl: String,
    val fallbackRssUrls: List<String>,
    val editorialSubmissionUrl: String,
    val homeUrl: String,
    val brandColorHex: Long,
    val isRtlFeed: Boolean = false
) {
    BBC(
        id = "bbc",
        labelAr = "بي بي سي",
        labelEn = "BBC News",
        countryAr = "بريطانيا",
        countryEn = "UK",
        regionGroup = NewsRegionGroup.GLOBAL,
        rssUrl = "https://feeds.bbci.co.uk/news/rss.xml",
        fallbackRssUrls = listOf("https://feeds.bbci.co.uk/news/world/rss.xml"),
        editorialSubmissionUrl = "https://www.bbc.com/news/have_your_say",
        homeUrl = "https://www.bbc.com/news",
        brandColorHex = 0xFFBB1919
    ),
    REUTERS(
        id = "reuters",
        labelAr = "رويترز",
        labelEn = "Reuters",
        countryAr = "عالمي",
        countryEn = "Global",
        regionGroup = NewsRegionGroup.GLOBAL,
        rssUrl = "https://feeds.reuters.com/reuters/topNews",
        fallbackRssUrls = listOf(
            "https://www.reuters.com/rssFeed/topNews",
            "https://news.google.com/rss/search?q=site:reuters.com&hl=en-US&gl=US&ceid=US:en"
        ),
        editorialSubmissionUrl = "https://www.reuters.com/info-pages/contact-us/",
        homeUrl = "https://www.reuters.com",
        brandColorHex = 0xFFFF6D00
    ),
    CNN(
        id = "cnn",
        labelAr = "سي إن إن",
        labelEn = "CNN",
        countryAr = "أمريكا",
        countryEn = "USA",
        regionGroup = NewsRegionGroup.GLOBAL,
        rssUrl = "https://rss.cnn.com/rss/edition.rss",
        fallbackRssUrls = listOf(
            "https://rss.cnn.com/rss/edition_world.rss",
            "https://news.google.com/rss/search?q=site:cnn.com&hl=en-US&gl=US&ceid=US:en"
        ),
        editorialSubmissionUrl = "https://edition.cnn.com/feedback/",
        homeUrl = "https://edition.cnn.com",
        brandColorHex = 0xFFCC0000
    ),
    NYT(
        id = "nytimes",
        labelAr = "نيويورك تايمز",
        labelEn = "New York Times",
        countryAr = "أمريكا",
        countryEn = "USA",
        regionGroup = NewsRegionGroup.GLOBAL,
        rssUrl = "https://rss.nytimes.com/services/xml/rss/nyt/HomePage.xml",
        fallbackRssUrls = listOf("https://rss.nytimes.com/services/xml/rss/nyt/World.xml"),
        editorialSubmissionUrl = "https://www.nytimes.com/tips",
        homeUrl = "https://www.nytimes.com",
        brandColorHex = 0xFF1F2937
    ),
    GUARDIAN(
        id = "guardian",
        labelAr = "الجارديان",
        labelEn = "The Guardian",
        countryAr = "بريطانيا",
        countryEn = "UK",
        regionGroup = NewsRegionGroup.GLOBAL,
        rssUrl = "https://www.theguardian.com/world/rss",
        fallbackRssUrls = listOf("https://www.theguardian.com/international/rss"),
        editorialSubmissionUrl = "https://www.theguardian.com/community-faqs",
        homeUrl = "https://www.theguardian.com/world",
        brandColorHex = 0xFF052962
    ),
    AL_JAZEERA(
        id = "aljazeera",
        labelAr = "الجزيرة",
        labelEn = "Al Jazeera",
        countryAr = "قطر",
        countryEn = "Qatar",
        regionGroup = NewsRegionGroup.MIDDLE_EAST_WORLD,
        rssUrl = "https://www.aljazeera.net/opensite/rss/all-articles",
        fallbackRssUrls = listOf(
            "https://www.aljazeera.net/aljazeerarss/a7c186be-1baa-4bd4-9d80-a84db769f779/73d0e1b4-532f-45ef-b135-bfdff8b8cab9",
            "https://www.aljazeera.net/opensite/rss/allarticles",
            "https://news.google.com/rss/search?q=site:aljazeera.net&hl=ar&gl=QA&ceid=QA:ar"
        ),
        editorialSubmissionUrl = "https://www.aljazeera.net/contact-us",
        homeUrl = "https://www.aljazeera.net",
        brandColorHex = 0xFFD28E2A,
        isRtlFeed = true
    ),
    AL_ARABIYA(
        id = "alarabiya",
        labelAr = "العربية",
        labelEn = "Al Arabiya",
        countryAr = "الإمارات",
        countryEn = "UAE",
        regionGroup = NewsRegionGroup.MIDDLE_EAST_WORLD,
        rssUrl = "https://www.alarabiya.net/rss/recent-articles",
        fallbackRssUrls = listOf(
            "https://www.alarabiya.net/tools/mrss",
            "https://english.alarabiya.net/tools/mrss",
            "https://news.google.com/rss/search?q=site:alarabiya.net&hl=ar&gl=AE&ceid=AE:ar"
        ),
        editorialSubmissionUrl = "https://www.alarabiya.net/tools/contact-us",
        homeUrl = "https://www.alarabiya.net",
        brandColorHex = 0xFF7B1FA2,
        isRtlFeed = true
    ),
    FRANCE_24(
        id = "france24",
        labelAr = "فرانس 24",
        labelEn = "France 24",
        countryAr = "فرنسا",
        countryEn = "France",
        regionGroup = NewsRegionGroup.MIDDLE_EAST_WORLD,
        rssUrl = "https://www.france24.com/en/rss",
        fallbackRssUrls = listOf("https://www.france24.com/ar/rss"),
        editorialSubmissionUrl = "https://www.france24.com/en/contact-us",
        homeUrl = "https://www.france24.com/en/",
        brandColorHex = 0xFF009EE0
    ),
    DW(
        id = "dw",
        labelAr = "دويتشه فيله",
        labelEn = "Deutsche Welle",
        countryAr = "ألمانيا",
        countryEn = "Germany",
        regionGroup = NewsRegionGroup.MIDDLE_EAST_WORLD,
        rssUrl = "https://rss.dw.com/rdf/rss-en-inter",
        fallbackRssUrls = listOf(
            "https://rss.dw.com/rdf/rss-ar-all",
            "https://rss.dw.com/xml/rss-en-all"
        ),
        editorialSubmissionUrl = "https://www.dw.com/en/contact-dw/a-17254642",
        homeUrl = "https://www.dw.com",
        brandColorHex = 0xFF004B87
    ),
    RT(
        id = "rt",
        labelAr = "آر تي",
        labelEn = "RT News",
        countryAr = "روسيا",
        countryEn = "Russia",
        regionGroup = NewsRegionGroup.MIDDLE_EAST_WORLD,
        rssUrl = "https://www.rt.com/rss/news/",
        fallbackRssUrls = listOf("https://arabic.rt.com/rss/"),
        editorialSubmissionUrl = "https://www.rt.com/about-us/contact-info/",
        homeUrl = "https://www.rt.com",
        brandColorHex = 0xFF4CAF50
    ),
    NHK(
        id = "nhk",
        labelAr = "إن إتش كي",
        labelEn = "NHK World",
        countryAr = "اليابان",
        countryEn = "Japan",
        regionGroup = NewsRegionGroup.MIDDLE_EAST_WORLD,
        rssUrl = "https://www3.nhk.or.jp/nhkworld/rss/news/rss.xml",
        fallbackRssUrls = listOf(
            "https://www3.nhk.or.jp/nhkworld/en/news/rss.xml",
            "https://news.google.com/rss/search?q=site:nhk.or.jp+nhkworld&hl=en-US&gl=US&ceid=US:en",
            "https://www3.nhk.or.jp/rss/news/cat0.xml"
        ),
        editorialSubmissionUrl = "https://www3.nhk.or.jp/nhkworld/en/contact/",
        homeUrl = "https://www3.nhk.or.jp/nhkworld/",
        brandColorHex = 0xFF0055AA
    );

    fun label(language: GlobalLanguage): String =
        if (language.isRtl) labelAr else labelEn

    fun country(language: GlobalLanguage): String =
        if (language.isRtl) countryAr else countryEn
}

data class RssNewsArticle(
    val id: String,
    val source: NewsPublisherSource,
    val title: String,
    val summary: String,
    val link: String,
    val publishedAt: String,
    val author: String,
    val categories: List<String> = emptyList(),
    val imageUrl: String? = null,
    val publishedAtMs: Long = 0L
)

data class NewsSourceFeedStatus(
    val source: NewsPublisherSource,
    val activeFeedUrl: String,
    val articleCount: Int,
    val isSuccess: Boolean,
    val errorMessage: String? = null,
    val fetchedAtEpochMillis: Long = System.currentTimeMillis()
)

sealed interface NewsRssUiState {
    data object Loading : NewsRssUiState
    data class Loaded(
        val articles: List<RssNewsArticle>,
        val sourceStatuses: List<NewsSourceFeedStatus>,
        val lastUpdatedEpochMillis: Long,
        val isRefreshing: Boolean = false,
        val processedArticles: List<ProcessedNewsArticle> = emptyList(),
        val telemetry: NewsPipelineTelemetry = NewsPipelineTelemetry()
    ) : NewsRssUiState

    data class Error(
        val messageAr: String,
        val messageEn: String,
        val sourceStatuses: List<NewsSourceFeedStatus> = emptyList()
    ) : NewsRssUiState {
        fun message(language: GlobalLanguage): String =
            if (language.isRtl) messageAr else messageEn
    }
}

object NewsRssParser {

    fun parseFeedXml(
        xml: String,
        source: NewsPublisherSource,
        maxItems: Int = 6
    ): List<RssNewsArticle> {
        if (xml.isBlank()) return emptyList()
        val sanitizedXml = xml
            .trim()
            .removePrefix("\uFEFF")
        if (!sanitizedXml.startsWith("<")) return emptyList()

        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                isNamespaceAware = true
                isCoalescing = true
            }
            val builder = factory.newDocumentBuilder()
            val document = builder.parse(InputSource(StringReader(sanitizedXml)))

            val rssItems = document.getElementsByTagName("item").let { direct ->
                if (direct.length > 0) direct else document.getElementsByTagNameNS("*", "item")
            }
            if (rssItems.length > 0) {
                parseRss2Items(rssItems, source, maxItems)
            } else {
                val atomEntries = document.getElementsByTagName("entry").let { direct ->
                    if (direct.length > 0) direct else document.getElementsByTagNameNS("*", "entry")
                }
                parseAtomEntries(atomEntries, source, maxItems)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseRss2Items(
        items: org.w3c.dom.NodeList,
        source: NewsPublisherSource,
        maxItems: Int
    ): List<RssNewsArticle> {
        val parsed = mutableListOf<RssNewsArticle>()
        for (i in 0 until items.length) {
            if (parsed.size >= maxItems) break
            val node = items.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val element = node as Element

            val title = cleanText(childText(element, "title"))
            if (title.isBlank()) continue

            val link = cleanText(childText(element, "link"))
                .ifBlank { cleanText(childText(element, "guid")) }
                .ifBlank { source.homeUrl }

            val rawDesc = childText(element, "description")
                .ifBlank { childText(element, "encoded") }
                .ifBlank { childText(element, "summary") }
            val summary = cleanText(rawDesc)
                .ifBlank { "${source.labelEn} • $title" }

            val pubDate = cleanText(
                childText(element, "pubDate")
                    .ifBlank { childText(element, "date") }
                    .ifBlank { childText(element, "updated") }
            )

            val author = cleanText(
                childText(element, "creator")
                    .ifBlank { childText(element, "author") }
            ).ifBlank { source.labelEn }

            val categories = collectCategoryTexts(element)
            val mediaUrl = extractMediaUrl(element)

            parsed += RssNewsArticle(
                id = buildStableId(source, title, link),
                source = source,
                title = title,
                summary = summary,
                link = link,
                publishedAt = formatPublishedLabel(pubDate),
                author = author,
                categories = categories,
                imageUrl = mediaUrl,
                publishedAtMs = parseTimestampMs(pubDate)
            )
        }
        return parsed
    }

    private fun parseAtomEntries(
        entries: org.w3c.dom.NodeList,
        source: NewsPublisherSource,
        maxItems: Int
    ): List<RssNewsArticle> {
        val parsed = mutableListOf<RssNewsArticle>()
        for (i in 0 until entries.length) {
            if (parsed.size >= maxItems) break
            val node = entries.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val element = node as Element

            val title = cleanText(childText(element, "title"))
            if (title.isBlank()) continue

            val link = extractAtomLink(element).ifBlank { source.homeUrl }
            val summary = cleanText(
                childText(element, "summary")
                    .ifBlank { childText(element, "content") }
            ).ifBlank { "${source.labelEn} • $title" }

            val published = cleanText(
                childText(element, "published")
                    .ifBlank { childText(element, "updated") }
            )
            val author = extractAtomAuthor(element).ifBlank { source.labelEn }
            val categories = collectCategoryTexts(element)
            val mediaUrl = extractMediaUrl(element)

            parsed += RssNewsArticle(
                id = buildStableId(source, title, link),
                source = source,
                title = title,
                summary = summary,
                link = link,
                publishedAt = formatPublishedLabel(published),
                author = author,
                categories = categories,
                imageUrl = mediaUrl,
                publishedAtMs = parseTimestampMs(published)
            )
        }
        return parsed
    }

    private fun childText(parent: Element, localName: String): String {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE) {
                val local = child.localName ?: child.nodeName.substringAfter(':')
                if (local.equals(localName, ignoreCase = true)) {
                    return child.textContent.orEmpty()
                }
            }
        }
        return ""
    }

    private fun extractAtomLink(entry: Element): String {
        val children = entry.childNodes
        var fallbackHref = ""
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE) {
                val local = child.localName ?: child.nodeName.substringAfter(':')
                if (local.equals("link", ignoreCase = true)) {
                    val el = child as Element
                    val href = el.getAttribute("href").trim()
                    val rel = el.getAttribute("rel").trim()
                    if (href.isNotEmpty()) {
                        if (rel.isEmpty() || rel.equals("alternate", ignoreCase = true)) {
                            return href
                        }
                        if (fallbackHref.isEmpty()) fallbackHref = href
                    }
                    val text = el.textContent.trim()
                    if (text.startsWith("http")) return text
                }
            }
        }
        return fallbackHref
    }

    private fun extractAtomAuthor(entry: Element): String {
        val children = entry.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE) {
                val local = child.localName ?: child.nodeName.substringAfter(':')
                if (local.equals("author", ignoreCase = true)) {
                    val name = childText(child as Element, "name")
                    if (name.isNotBlank()) return cleanText(name)
                    if (!child.textContent.isNullOrBlank()) return cleanText(child.textContent)
                }
            }
        }
        return ""
    }

    private fun collectCategoryTexts(parent: Element): List<String> {
        val result = mutableListOf<String>()
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE) {
                val local = child.localName ?: child.nodeName.substringAfter(':')
                if (local.equals("category", ignoreCase = true)) {
                    val el = child as Element
                    val text = cleanText(el.getAttribute("term").ifBlank { el.textContent })
                    if (text.isNotBlank()) result += text
                }
            }
        }
        return result.distinct().take(4)
    }

    private fun extractMediaUrl(parent: Element): String? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE) {
                val local = child.localName ?: child.nodeName.substringAfter(':')
                if (local.equals("thumbnail", ignoreCase = true) ||
                    local.equals("content", ignoreCase = true) ||
                    local.equals("enclosure", ignoreCase = true)
                ) {
                    val url = (child as Element).getAttribute("url").trim()
                    if (url.startsWith("http")) return url
                }
            }
        }
        return null
    }

    fun cleanText(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace(Regex("&#(\\d+);")) { match ->
                val code = match.groupValues[1].toIntOrNull()
                if (code != null && code in 32..65535) code.toChar().toString() else " "
            }
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun formatPublishedLabel(rawDate: String): String {
        if (rawDate.isBlank()) return ""
        return rawDate
            .replace(" +0000", " GMT")
            .replace(Regex("T(\\d{2}:\\d{2}):\\d{2}.*"), " $1")
            .trim()
            .take(32)
    }

    fun parseTimestampMs(rawDate: String): Long {
        if (rawDate.isBlank()) return 0L
        val trimmed = rawDate.trim()
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss z",
            "dd MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                java.text.SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = true
                }.parse(trimmed)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }

    private fun buildStableId(source: NewsPublisherSource, title: String, link: String): String {
        val hash = abs((source.id + "|" + link + "|" + title).hashCode())
        return "rss_${source.id}_$hash"
    }

    fun toMediaContentItem(article: RssNewsArticle): MediaContentItem {
        val category = inferTopicCategory(article)
        val imageRes = when (category) {
            TopicCategory.NATURE -> R.drawable.img_ocean_nature
            TopicCategory.CULTURE -> R.drawable.img_story_culture
            TopicCategory.INNOVATION -> R.drawable.img_tech_future
            TopicCategory.COMMUNITY, TopicCategory.ALL -> R.drawable.img_hero_global
        }
        val cleanTags = article.categories
            .map { "#${it.replace(Regex("[^\\p{L}\\p{N}]"), "")}" }
            .filter { it.length > 2 }
            .ifEmpty { listOf("#${article.source.labelEn.replace(" ", "")}", "#WorldNews", "#RSS") }

        val timeNote = if (article.publishedAt.isNotBlank()) " • ${article.publishedAt}" else ""

        return MediaContentItem(
            id = article.id,
            type = ContentType.ITEM,
            category = category,
            title = MultilingualText(ar = article.title, en = article.title),
            summary = MultilingualText(ar = article.summary, en = article.summary),
            fullStory = MultilingualText(
                ar = "${article.summary}\n\nالمصدر المباشر (${article.source.labelAr}): ${article.link}",
                en = "${article.summary}\n\nDirect RSS Source (${article.source.labelEn}): ${article.link}"
            ),
            culturalInsight = MultilingualText(
                ar = "خبر مباشر عبر خلاصة RSS من ${article.source.labelAr}$timeNote",
                en = "Live RSS news dispatch from ${article.source.labelEn}$timeNote"
            ),
            author = MultilingualText(ar = article.author, en = article.author),
            location = MultilingualText(
                ar = "${article.source.labelAr} (${article.source.countryAr}) • RSS",
                en = "${article.source.labelEn} (${article.source.countryEn}) • RSS"
            ),
            imageRes = imageRes,
            readMinutes = 3,
            baseLikes = 24,
            baseShares = 12,
            hashtags = (cleanTags + "#MadarNews").distinct().take(5),
            isLiveTrending = true,
            externalSourceUrl = article.link
        )
    }

    private fun inferTopicCategory(article: RssNewsArticle): TopicCategory {
        val text = (article.title + " " + article.summary + " " + article.categories.joinToString(" "))
            .lowercase(Locale.US)
        return when {
            listOf("climate", "weather", "earth", "ocean", "environment", "energy", "مناخ", "بيئة", "طاقة")
                .any { it in text } -> TopicCategory.NATURE
            listOf("tech", "ai", "science", "space", "economy", "market", "business", "تكنولوجيا", "ذكاء", "اقتصاد")
                .any { it in text } -> TopicCategory.INNOVATION
            listOf("culture", "art", "film", "sport", "book", "history", "ثقافة", "فن", "تاريخ", "رياضة")
                .any { it in text } -> TopicCategory.CULTURE
            else -> TopicCategory.COMMUNITY
        }
    }
}

data class NewsRssFetchResult(
    val articles: List<RssNewsArticle>,
    val statuses: List<NewsSourceFeedStatus>
)

class GlobalNewsRssRepository(
    private val httpClient: OkHttpClient = defaultHttpClient,
    private val fetchFeedText: ((String) -> String?)? = null
) {

    suspend fun fetchAllFeeds(
        sources: List<NewsPublisherSource> = NewsPublisherSource.entries,
        maxItemsPerSource: Int = 5
    ): Result<NewsRssFetchResult> = withContext(Dispatchers.IO) {
        val perSourceResults = coroutineScope {
            sources.map { source ->
                async { fetchSingleSource(source, maxItemsPerSource) }
            }.awaitAll()
        }

        val statuses = perSourceResults.map { it.first }
        // Interleave articles across sources so all 6 outlets remain visible near the top
        val listsBySource = perSourceResults.map { it.second }
        val maxDepth = listsBySource.maxOfOrNull { it.size } ?: 0
        val interleaved = buildList {
            for (index in 0 until maxDepth) {
                for (sourceList in listsBySource) {
                    if (index < sourceList.size) {
                        add(sourceList[index])
                    }
                }
            }
        }

        if (interleaved.isEmpty()) {
            Result.failure(
                IllegalStateException("Unable to fetch any configured RSS news feeds.")
            )
        } else {
            Result.success(
                NewsRssFetchResult(
                    articles = interleaved,
                    statuses = statuses
                )
            )
        }
    }

    private fun fetchSingleSource(
        source: NewsPublisherSource,
        maxItems: Int
    ): Pair<NewsSourceFeedStatus, List<RssNewsArticle>> {
        val candidateUrls = listOf(source.rssUrl) + source.fallbackRssUrls
        var lastError: String? = null

        for (url in candidateUrls) {
            val xml = try {
                if (fetchFeedText != null) {
                    fetchFeedText.invoke(url)
                } else {
                    executeHttpGet(url)
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage ?: "Connection failed"
                null
            }

            if (!xml.isNullOrBlank()) {
                val parsed = NewsRssParser.parseFeedXml(xml, source, maxItems = maxItems)
                if (parsed.isNotEmpty()) {
                    return NewsSourceFeedStatus(
                        source = source,
                        activeFeedUrl = url,
                        articleCount = parsed.size,
                        isSuccess = true
                    ) to parsed
                } else {
                    lastError = "No valid RSS items in feed"
                }
            } else if (lastError == null) {
                lastError = "Empty HTTP response"
            }
        }

        return NewsSourceFeedStatus(
            source = source,
            activeFeedUrl = source.rssUrl,
            articleCount = 0,
            isSuccess = false,
            errorMessage = lastError ?: "Feed unavailable"
        ) to emptyList()
    }

    private fun executeHttpGet(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) MadarNewsReader/1.0"
            )
            .header(
                "Accept",
                "application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9, */*;q=0.8"
            )
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            return response.body?.string()
        }
    }

    companion object {
        private val defaultHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(14, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }
    }
}
