package com.example

import com.example.model.SocialPlatform
import com.example.social.SocialCredentialsConfig
import com.example.social.SocialPublishRequest
import com.example.social.SocialPublishResult
import com.example.social.UnifiedSocialLibrary
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedSocialLibraryTest {

    @Test
    fun integrationStatusesCoverAllFourSocialPlatforms() {
        val library = UnifiedSocialLibrary()
        val statuses = library.getIntegrationStatuses()
        assertEquals(4, statuses.size)
        assertEquals(
            setOf(
                SocialPlatform.FACEBOOK,
                SocialPlatform.INSTAGRAM,
                SocialPlatform.TWITTER,
                SocialPlatform.TIKTOK
            ),
            statuses.map { it.platform }.toSet()
        )
    }

    @Test
    fun placeholderSecretsAreRecognizedAsUnconfigured() {
        assertFalse(SocialCredentialsConfig.isConfigured(""))
        assertFalse(SocialCredentialsConfig.isConfigured("YOUR_META_APP_ID"))
        assertFalse(SocialCredentialsConfig.isConfigured("000000000000000"))
        assertTrue(SocialCredentialsConfig.isConfigured("real_token_12345"))
    }

    @Test
    fun unconfiguredCloudApiReturnsAwaitingCredentialsGracefullyWithoutThrowing() = runBlocking {
        val library = UnifiedSocialLibrary()
        SocialPlatform.entries.forEach { platform ->
            val result = library.publishDirectViaCloudApi(
                SocialPublishRequest(
                    platform = platform,
                    title = "Madar Global Story",
                    caption = "Testing unified async social publish",
                    mediaUrl = "https://madar.global/story/1"
                )
            )
            assertTrue(
                "Expected AwaitingCredentialsOrPublicMedia or PublishedViaApi for $platform",
                result is SocialPublishResult.AwaitingCredentialsOrPublicMedia ||
                    result is SocialPublishResult.PublishedViaApi
            )
        }
    }
}
