package com.example

import com.example.model.GlobalLanguage
import com.example.model.SocialPlatform
import com.example.sync.GlobalAutoPublishFormatter
import com.example.trends.GlobalCountryTrend
import com.example.trends.GlobalTrendParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalTrendsParserTest {

    @Test
    fun parseGoogleTrendsRss_extractsTopTitleAndApproxTraffic() {
        val sampleRss = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <rss xmlns:ht="https://trends.google.com/trending/rss" version="2.0">
              <channel>
                <title>Daily Search Trends</title>
                <item>
                  <title>FIFA World Cup</title>
                  <ht:approx_traffic>500K+</ht:approx_traffic>
                </item>
                <item>
                  <title>Google Gemini</title>
                  <ht:approx_traffic>200K+</ht:approx_traffic>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val entry = GlobalTrendParsers.parseGoogleTrendsRss(sampleRss)
        assertNotNull(entry)
        assertEquals("FIFA World Cup", entry?.topic)
        assertEquals("500K+", entry?.approxTraffic)
    }

    @Test
    fun parseGoogleTrendsRss_returnsNullOnBlankOrMalformedXml() {
        assertNull(GlobalTrendParsers.parseGoogleTrendsRss(""))
        assertNull(GlobalTrendParsers.parseGoogleTrendsRss("<not-rss"))
    }

    @Test
    fun parseWikimediaTopArticle_skipsMainPageAndFormatsReadableTopic() {
        val sampleJson = """
            {
              "items": [
                {
                  "articles": [
                    {"article": "Main_Page", "views": 5000000, "rank": 1},
                    {"article": "Special:Search", "views": 900000, "rank": 2},
                    {"article": "Artificial_intelligence", "views": 325000, "rank": 3}
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = GlobalTrendParsers.parseWikimediaTopArticle(sampleJson)
        assertNotNull(result)
        assertEquals("Artificial intelligence", result?.first)
        assertEquals(325000L, result?.second)
    }

    @Test
    fun buildGlobalCaption_respectsXCharacterLimitAndIncludesSources() {
        val trends = listOf(
            GlobalCountryTrend(
                countryCode = "SA",
                flagEmoji = "🇸🇦",
                countryNameAr = "السعودية",
                countryNameEn = "Saudi Arabia",
                topTopic = "Google Gemini",
                approxTraffic = "200K+",
                dataSourceName = "Google Trends RSS",
                sourceUrl = "https://trends.google.com/trending/rss?geo=SA",
                fetchedAtEpochMillis = 123456L
            ),
            GlobalCountryTrend(
                countryCode = "US",
                flagEmoji = "🇺🇸",
                countryNameAr = "الولايات المتحدة",
                countryNameEn = "United States",
                topTopic = "FIFA World Cup",
                approxTraffic = "500K+",
                dataSourceName = "Google Trends RSS",
                sourceUrl = "https://trends.google.com/trending/rss?geo=US",
                fetchedAtEpochMillis = 123456L
            )
        )

        val xCaption = GlobalAutoPublishFormatter.buildGlobalCaption(
            trends = trends,
            platform = SocialPlatform.TWITTER,
            language = GlobalLanguage.ARABIC
        )
        assertTrue(xCaption.length <= 280)
        assertTrue(xCaption.contains("#Madar"))

        val fbCaption = GlobalAutoPublishFormatter.buildGlobalCaption(
            trends = trends,
            platform = SocialPlatform.FACEBOOK,
            language = GlobalLanguage.ENGLISH
        )
        assertTrue(fbCaption.contains("Saudi Arabia: Google Gemini"))
        assertTrue(fbCaption.contains("Google Trends RSS"))
    }
}
