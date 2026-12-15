package com.example

import com.example.data.ContentCatalog
import com.example.media.MediaEnhancementSettings
import com.example.media.StudioMediaKind
import com.example.media.VideoUpscaleTarget
import com.example.model.AppStrings
import com.example.model.FontLibrary
import com.example.model.FontStyleCategory
import com.example.model.GlobalLanguage
import com.example.model.SocialPlatform
import com.example.sharing.SocialShareManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialShareFormatterTest {

    @Test
    fun `twitter caption respects 280 char limit and includes hashtags`() {
        val item = ContentCatalog.items.first()
        val caption = SocialShareManager.formatCaptionForPlatform(
            item = item,
            platform = SocialPlatform.TWITTER,
            language = GlobalLanguage.ARABIC,
            includeBilingualBridge = true
        )
        assertTrue(caption.length <= 280)
        assertTrue(caption.contains("#"))
    }

    @Test
    fun `all 13 requested global languages are supported with RTL for ar and fa`() {
        val expectedCodes = setOf("ar", "en", "fr", "es", "ru", "zh", "pt", "hi", "id", "tr", "de", "it", "fa")
        val actualCodes = GlobalLanguage.entries.map { it.code }.toSet()
        assertEquals(expectedCodes, actualCodes)
        assertTrue(GlobalLanguage.ARABIC.isRtl)
        assertTrue(GlobalLanguage.PERSIAN.isRtl)
        assertFalse(GlobalLanguage.ENGLISH.isRtl)

        GlobalLanguage.entries.forEach { lang ->
            val strings = AppStrings.of(lang)
            assertEquals("Madar", strings.appName)
            assertFalse(strings.exploreNav.isBlank())
            assertFalse(strings.studioNav.isBlank())
            assertFalse(strings.impactNav.isBlank())
            assertFalse(strings.clearSearchLabel.isBlank())
            assertFalse(strings.emptyFilterTitle.isBlank())
            assertFalse(strings.resetFiltersLabel.isBlank())
            assertFalse(strings.emptySavedTitle.isBlank())
            assertFalse(strings.emptySavedBody.isBlank())
            assertFalse(strings.syncBannerTitle.isBlank())
            assertFalse(strings.syncRunning.isBlank())
            assertFalse(strings.syncPaused.isBlank())
            assertFalse(strings.syncActive.isBlank())
            assertFalse(strings.automationPanelTitle.isBlank())
            assertFalse(strings.automationPanelSubtitle.isBlank())
        }
    }

    @Test
    fun `catalog contains videos items and images across all 13 languages`() {
        assertTrue(ContentCatalog.items.any { it.type == com.example.model.ContentType.VIDEO })
        assertTrue(ContentCatalog.items.any { it.type == com.example.model.ContentType.ITEM })
        assertTrue(ContentCatalog.items.any { it.type == com.example.model.ContentType.IMAGE })
        ContentCatalog.items.forEach { item ->
            GlobalLanguage.entries.forEach { lang ->
                assertFalse(item.title.get(lang).isBlank())
                assertFalse(item.summary.get(lang).isBlank())
            }
        }
    }

    @Test
    fun `font library includes diverse styles and resolves fallback`() {
        assertTrue(FontLibrary.fonts.size >= 9)
        val categories = FontLibrary.fonts.map { it.styleCategory }.toSet()
        assertTrue(categories.contains(FontStyleCategory.MODERN))
        assertTrue(categories.contains(FontStyleCategory.CLASSIC))
        assertTrue(categories.contains(FontStyleCategory.KUFI))
        assertTrue(categories.contains(FontStyleCategory.ARTISTIC))
        assertTrue(categories.contains(FontStyleCategory.TECH))
        assertEquals("amiri", FontLibrary.findById("amiri").id)
        assertEquals("cairo", FontLibrary.findById("unknown_id").id)
    }

    @Test
    fun `default media enhancement settings target 4K video and denoise`() {
        val settings = MediaEnhancementSettings(mediaKind = StudioMediaKind.VIDEO)
        assertEquals(VideoUpscaleTarget.UHD_4K, settings.upscaleTarget)
        assertTrue(settings.denoiseStrength > 0f)
        assertTrue(settings.audioVoiceDenoise)
    }

    @Test
    fun `direct share URLs build cleanly for facebook tiktok instagram and x`() {
        val sampleText = "مرحبا بالعالم من تطبيق مدار #Madar"
        val sampleImage = "https://madar.global/media/aurora.png"

        val xUrl = SocialShareManager.buildDirectShareUrl(SocialPlatform.TWITTER, sampleText, sampleImage)
        assertTrue(xUrl.startsWith("https://x.com/intent/tweet?"))
        assertTrue(xUrl.contains("url="))

        val fbUrl = SocialShareManager.buildDirectShareUrl(SocialPlatform.FACEBOOK, sampleText, sampleImage)
        assertTrue(fbUrl.startsWith("https://www.facebook.com/sharer/sharer.php?"))
        assertTrue(fbUrl.contains("quote="))

        val ttUrl = SocialShareManager.buildDirectShareUrl(SocialPlatform.TIKTOK, sampleText, sampleImage)
        assertEquals("https://www.tiktok.com/upload", ttUrl)

        val igUrl = SocialShareManager.buildDirectShareUrl(SocialPlatform.INSTAGRAM, sampleText, sampleImage)
        assertEquals("https://www.instagram.com/", igUrl)
    }
}
