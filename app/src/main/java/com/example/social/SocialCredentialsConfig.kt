package com.example.social

import com.example.BuildConfig
import com.example.model.SocialPlatform

data class PlatformIntegrationStatus(
    val platform: SocialPlatform,
    val sdkName: String,
    val apiEndpointName: String,
    val isNativeSdkReady: Boolean,
    val isCloudApiConfigured: Boolean
) {
    val isFullyAutomated: Boolean
        get() = isCloudApiConfigured
}

object SocialCredentialsConfig {
    val metaAppId: String get() = BuildConfig.META_APP_ID.trim()
    val metaClientToken: String get() = BuildConfig.META_CLIENT_TOKEN.trim()
    val facebookPageId: String get() = BuildConfig.FACEBOOK_PAGE_ID.trim()
    val facebookPageAccessToken: String get() = BuildConfig.FACEBOOK_PAGE_ACCESS_TOKEN.trim()
    val instagramAccountId: String get() = BuildConfig.INSTAGRAM_BUSINESS_ACCOUNT_ID.trim()
    val instagramAccessToken: String get() = BuildConfig.INSTAGRAM_ACCESS_TOKEN.trim()
    val xClientId: String get() = BuildConfig.X_CLIENT_ID.trim()
    val xUserAccessToken: String get() = BuildConfig.X_USER_ACCESS_TOKEN.trim()
    val tiktokClientKey: String get() = BuildConfig.TIKTOK_CLIENT_KEY.trim()
    val tiktokAccessToken: String get() = BuildConfig.TIKTOK_ACCESS_TOKEN.trim()

    fun isConfigured(value: String): Boolean {
        if (value.isBlank()) return false
        if (value.startsWith("YOUR_", ignoreCase = true)) return false
        if (value == "000000000000000") return false
        if (value == "configure_in_secrets_panel") return false
        return true
    }

    val isMetaSdkConfigured: Boolean
        get() = isConfigured(metaAppId) && isConfigured(metaClientToken)

    val isFacebookApiConfigured: Boolean
        get() = isConfigured(facebookPageId) && isConfigured(facebookPageAccessToken)

    val isInstagramApiConfigured: Boolean
        get() = isConfigured(instagramAccountId) && isConfigured(instagramAccessToken)

    val isXApiConfigured: Boolean
        get() = isConfigured(xUserAccessToken)

    val isTikTokSdkConfigured: Boolean
        get() = isConfigured(tiktokClientKey)

    val isTikTokApiConfigured: Boolean
        get() = isConfigured(tiktokAccessToken)

    fun platformStatuses(): List<PlatformIntegrationStatus> = listOf(
        PlatformIntegrationStatus(
            platform = SocialPlatform.FACEBOOK,
            sdkName = "Meta Android SDK 19.0.1",
            apiEndpointName = "Graph API v21.0",
            isNativeSdkReady = isMetaSdkConfigured,
            isCloudApiConfigured = isFacebookApiConfigured
        ),
        PlatformIntegrationStatus(
            platform = SocialPlatform.INSTAGRAM,
            sdkName = "Meta Share & IG Protocol",
            apiEndpointName = "IG Graph API v21.0",
            isNativeSdkReady = true,
            isCloudApiConfigured = isInstagramApiConfigured
        ),
        PlatformIntegrationStatus(
            platform = SocialPlatform.TWITTER,
            sdkName = "OAuth 2.0 PKCE + X Bridge",
            apiEndpointName = "X API v2 (/2/tweets)",
            isNativeSdkReady = isConfigured(xClientId) || true,
            isCloudApiConfigured = isXApiConfigured
        ),
        PlatformIntegrationStatus(
            platform = SocialPlatform.TIKTOK,
            sdkName = "TikTok Open SDK 2.4.0",
            apiEndpointName = "Content Posting API v2",
            isNativeSdkReady = isTikTokSdkConfigured,
            isCloudApiConfigured = isTikTokApiConfigured
        )
    )
}
