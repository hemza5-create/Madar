package com.example

import com.example.model.GlobalLanguage
import com.example.model.TopicCategory
import com.example.news.GlobalNewsRssRepository
import com.example.news.NewsPlatformCredentialsConfig
import com.example.news.NewsPlatformPublisher
import com.example.news.NewsPublishOutcome
import com.example.news.NewsPublishRequest
import com.example.news.NewsPublisherSource
import com.example.news.NewsRegionGroup
import com.example.news.NewsRssParser
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalNewsRssAndPublisherTest {

    @Test
    fun newsSourcesContainAllElevenRequestedOutletsAcrossBothRegions() {
        val entries = NewsPublisherSource.entries
        assertEquals(11, entries.size)
        assertEquals(5, entries.count { it.regionGroup == NewsRegionGroup.GLOBAL })
        assertEquals(6, entries.count { it.regionGroup == NewsRegionGroup.MIDDLE_EAST_WORLD })

        assertEquals("https://feeds.bbci.co.uk/news/rss.xml", NewsPublisherSource.BBC.rssUrl)
        assertEquals("https://feeds.reuters.com/reuters/topNews", NewsPublisherSource.REUTERS.rssUrl)
        assertEquals("https://rss.cnn.com/rss/edition.rss", NewsPublisherSource.CNN.rssUrl)
        assertEquals("https://rss.nytimes.com/services/xml/rss/nyt/HomePage.xml", NewsPublisherSource.NYT.rssUrl)
        assertEquals("https://www.theguardian.com/world/rss", NewsPublisherSource.GUARDIAN.rssUrl)

        assertEquals("https://www.aljazeera.net/opensite/rss/all-articles", NewsPublisherSource.AL_JAZEERA.rssUrl)
        assertEquals("https://www.alarabiya.net/rss/recent-articles", NewsPublisherSource.AL_ARABIYA.rssUrl)
        assertEquals("https://www.france24.com/en/rss", NewsPublisherSource.FRANCE_24.rssUrl)
        assertEquals("https://rss.dw.com/rdf/rss-en-inter", NewsPublisherSource.DW.rssUrl)
        assertEquals("https://www.rt.com/rss/news/", NewsPublisherSource.RT.rssUrl)
        assertEquals("https://www3.nhk.or.jp/nhkworld/rss/news/rss.xml", NewsPublisherSource.NHK.rssUrl)
    }

    @Test
    fun rssParserHandlesRss2AndRdfWithHtmlStrippingAndEntities() {
        val sampleRss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
              <channel>
                <title>Al Jazeera</title>
                <item>
                  <title><![CDATA[تطورات الذكاء الاصطناعي &amp; الاقتصاد العالمي]]></title>
                  <link>https://www.aljazeera.net/news/2026/01/01/ai-economy</link>
                  <description><![CDATA[<p>تقرير خاص حول <b>التكنولوجيا</b> &quot;الحديثة&quot;.</p>]]></description>
                  <pubDate>Tue, 16 Dec 2026 12:00:00 +0000</pubDate>
                  <category>تكنولوجيا</category>
                  <media:thumbnail url="https://www.aljazeera.net/img/thumb.jpg" />
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val articles = NewsRssParser.parseFeedXml(sampleRss, NewsPublisherSource.AL_JAZEERA)
        assertEquals(1, articles.size)
        val first = articles.first()
        assertEquals("تطورات الذكاء الاصطناعي & الاقتصاد العالمي", first.title)
        assertEquals("تقرير خاص حول التكنولوجيا \"الحديثة\".", first.summary)
        assertEquals("https://www.aljazeera.net/news/2026/01/01/ai-economy", first.link)
        assertEquals("https://www.aljazeera.net/img/thumb.jpg", first.imageUrl)
        assertTrue(first.publishedAt.contains("GMT"))

        val mapped = NewsRssParser.toMediaContentItem(first)
        assertEquals(TopicCategory.INNOVATION, mapped.category)
        assertEquals(first.link, mapped.externalSourceUrl)
        assertTrue(mapped.location.ar.contains("قطر"))

        // RSS 1.0 RDF format (as used by Deutsche Welle)
        val sampleRdf = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rdf:RDF
              xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"
              xmlns="http://purl.org/rss/1.0/"
              xmlns:dc="http://purl.org/dc/elements/1.1/">
              <item rdf:about="https://www.dw.com/en/europe-grid/a-1">
                <title>European Grid Innovation</title>
                <link>https://www.dw.com/en/europe-grid/a-1</link>
                <description>Clean energy infrastructure expands across Germany.</description>
                <dc:date>2026-12-17T08:15:00Z</dc:date>
                <dc:creator>DW Berlin</dc:creator>
              </item>
            </rdf:RDF>
        """.trimIndent()

        val rdfArticles = NewsRssParser.parseFeedXml(sampleRdf, NewsPublisherSource.DW)
        assertEquals(1, rdfArticles.size)
        assertEquals("European Grid Innovation", rdfArticles.first().title)
        assertEquals("DW Berlin", rdfArticles.first().author)
    }

    @Test
    fun rssParserHandlesAtomFeedAndRejectsMalformedXmlSafely() {
        val sampleAtom = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>World Feed</title>
              <entry>
                <title>Climate Summit Accord</title>
                <link rel="alternate" href="https://www.theguardian.com/world/climate-accord" />
                <summary>Global leaders agree on clean energy targets.</summary>
                <published>2026-12-16T09:30:00Z</published>
                <author><name>Guardian Desk</name></author>
              </entry>
            </feed>
        """.trimIndent()

        val atomArticles = NewsRssParser.parseFeedXml(sampleAtom, NewsPublisherSource.GUARDIAN)
        assertEquals(1, atomArticles.size)
        assertEquals("Climate Summit Accord", atomArticles.first().title)
        assertEquals("Guardian Desk", atomArticles.first().author)
        assertEquals("https://www.theguardian.com/world/climate-accord", atomArticles.first().link)

        assertTrue(NewsRssParser.parseFeedXml("", NewsPublisherSource.BBC).isEmpty())
        assertTrue(NewsRssParser.parseFeedXml("not xml at all", NewsPublisherSource.CNN).isEmpty())
    }

    @Test
    fun repositoryFetchesAndInterleavesAllElevenFeedsWithPartialFailureResilience() = runBlocking {
        val repo = GlobalNewsRssRepository(
            fetchFeedText = { url ->
                when {
                    url.contains("reuters") -> throw IllegalStateException("Temporary timeout")
                    else -> """
                        <rss version="2.0"><channel>
                          <item>
                            <title>Headline from $url</title>
                            <link>$url/article-1</link>
                            <description>Summary 1</description>
                          </item>
                          <item>
                            <title>Second from $url</title>
                            <link>$url/article-2</link>
                            <description>Summary 2</description>
                          </item>
                        </channel></rss>
                    """.trimIndent()
                }
            }
        )

        val result = repo.fetchAllFeeds()
        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()
        assertEquals(11, payload.statuses.size)
        assertEquals(10, payload.statuses.count { it.isSuccess })
        assertFalse(payload.statuses.first { it.source == NewsPublisherSource.REUTERS }.isSuccess)
        assertEquals(20, payload.articles.size)
        assertEquals(10, payload.articles.take(10).map { it.source }.distinct().size)
    }

    @Test
    fun publisherFormatsEditorialDispatchAndPostsToConfiguredApiAcrossAllElevenPlatforms() = runBlocking {
        var capturedAuthHeader: String? = null
        var capturedJsonBody: String? = null
        var capturedUrl: String? = null

        val mockHttpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                capturedUrl = req.url.toString()
                capturedAuthHeader = req.header("Authorization")
                val buffer = Buffer()
                req.body?.writeTo(buffer)
                capturedJsonBody = buffer.readUtf8()
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(202)
                    .message("Accepted")
                    .body("{\"status\":\"queued\"}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val publisher = NewsPlatformPublisher(
            httpClient = mockHttpClient,
            webhookResolver = { source ->
                if (source == NewsPublisherSource.AL_ARABIYA) {
                    "https://cms.example.org/alarabiya/publish" to "secret-alarabiya-token"
                } else {
                    "" to ""
                }
            }
        )

        val requestTemplate: (NewsPublisherSource) -> NewsPublishRequest = { source ->
            NewsPublishRequest(
                source = source,
                title = "تغطية عالمية عاجلة",
                summary = "ملخص موجز للخبر العالمي",
                body = "تفاصيل موسعة للحدث المنشور عبر مدار.",
                author = "مراسل مدار",
                hashtags = listOf("#Madar", "#GlobalNews"),
                languageCode = "ar",
                referenceUrl = "https://madar.global/story/99"
            )
        }

        val outcomes = publisher.publishToMultiplePlatforms(
            context = null,
            sources = listOf(NewsPublisherSource.AL_ARABIYA, NewsPublisherSource.NHK),
            requestTemplate = requestTemplate,
            language = GlobalLanguage.ARABIC
        )

        assertEquals(2, outcomes.size)
        val arabiyaOutcome = outcomes.first { it is NewsPublishOutcome.PublishedViaWebhook }
            as NewsPublishOutcome.PublishedViaWebhook
        assertEquals(NewsPublisherSource.AL_ARABIYA, arabiyaOutcome.source)
        assertEquals(202, arabiyaOutcome.statusCode)
        assertEquals("https://cms.example.org/alarabiya/publish", capturedUrl)
        assertEquals("Bearer secret-alarabiya-token", capturedAuthHeader)
        assertNotNull(capturedJsonBody)
        assertTrue(capturedJsonBody!!.contains("\"publisher_id\":\"alarabiya\""))
        assertTrue(capturedJsonBody!!.contains("\"country\":\"UAE\""))

        val nhkOutcome = outcomes.first { it is NewsPublishOutcome.DispatchedViaEditorialBridge }
            as NewsPublishOutcome.DispatchedViaEditorialBridge
        assertEquals(NewsPublisherSource.NHK, nhkOutcome.source)
        assertTrue(nhkOutcome.dispatchText.contains("إن إتش كي"))

        assertEquals(11, NewsPlatformCredentialsConfig.integrationStatuses().size)
        assertFalse(NewsPlatformCredentialsConfig.isValidWebhookUrl("YOUR_NHK_PUBLISH_WEBHOOK_URL"))
        assertTrue(NewsPlatformCredentialsConfig.isValidWebhookUrl("https://hooks.example.com/ingest"))
    }
}
