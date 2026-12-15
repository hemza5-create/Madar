package com.example.social

import android.content.Context
import android.net.Uri
import com.example.model.SocialPlatform
import com.example.sharing.ShareLaunchOutcome
import com.example.sharing.SocialShareManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException

data class SocialPublishRequest(
    val platform: SocialPlatform,
    val title: String,
    val caption: String,
    val mediaUrl: String? = null,
    val localMediaUri: Uri? = null,
    val localMediaPath: String? = null,
    val mimeType: String = "image/*"
)

sealed class SocialPublishResult {
    data class PublishedViaApi(
        val platform: SocialPlatform,
        val remotePostId: String,
        val details: String
    ) : SocialPublishResult()

    data class AwaitingCredentialsOrPublicMedia(
        val platform: SocialPlatform,
        val reasonAr: String,
        val reasonEn: String
    ) : SocialPublishResult()

    data class TransientFailure(
        val platform: SocialPlatform,
        val errorMessage: String
    ) : SocialPublishResult()

    data class PermanentFailure(
        val platform: SocialPlatform,
        val errorMessage: String
    ) : SocialPublishResult()
}

/**
 * Comprehensive unified social media library uniting:
 * - Official Cloud REST APIs (Meta Graph API v21.0, IG Graph API, X API v2, TikTok Content Posting API v2)
 * - Official Native Android SDKs (Facebook Android SDK 19.0.1, TikTok Open SDK 2.4.0)
 * - Direct Native/Web Share Fallbacks
 */
class UnifiedSocialLibrary(
    private val metaGraphApi: MetaGraphApiService = SocialRetrofitClients.metaGraphApi,
    private val xApiV2: XApiV2Service = SocialRetrofitClients.xApiV2,
    private val tikTokApi: TikTokOpenApiService = SocialRetrofitClients.tikTokOpenApi
) {
    fun getIntegrationStatuses(): List<PlatformIntegrationStatus> =
        SocialCredentialsConfig.platformStatuses()

    fun dispatchInteractive(
        context: Context,
        request: SocialPublishRequest
    ): ShareLaunchOutcome {
        return SocialSdkDispatcher.dispatchViaOfficialSdk(
            context = context,
            platform = request.platform,
            caption = request.caption,
            mediaUri = request.localMediaUri,
            mimeType = request.mimeType,
            mediaUrl = request.mediaUrl
        )
    }

    suspend fun publishDirectViaCloudApi(request: SocialPublishRequest): SocialPublishResult =
        withContext(Dispatchers.IO) {
            try {
                when (request.platform) {
                    SocialPlatform.FACEBOOK -> publishToFacebookGraph(request)
                    SocialPlatform.INSTAGRAM -> publishToInstagramGraph(request)
                    SocialPlatform.TWITTER -> publishToXApiV2(request)
                    SocialPlatform.TIKTOK -> publishToTikTokApiV2(request)
                }
            } catch (io: IOException) {
                SocialPublishResult.TransientFailure(
                    platform = request.platform,
                    errorMessage = io.localizedMessage ?: "Network I/O error"
                )
            } catch (e: Exception) {
                SocialPublishResult.PermanentFailure(
                    platform = request.platform,
                    errorMessage = e.localizedMessage ?: "Unexpected publish error"
                )
            }
        }

    private suspend fun publishToFacebookGraph(request: SocialPublishRequest): SocialPublishResult {
        if (!SocialCredentialsConfig.isFacebookApiConfigured) {
            return SocialPublishResult.AwaitingCredentialsOrPublicMedia(
                platform = SocialPlatform.FACEBOOK,
                reasonAr = "جاهز لـ Meta Graph API — أضف FACEBOOK_PAGE_ID و TOKEN في Secrets",
                reasonEn = "Ready for Meta Graph API — configure FACEBOOK_PAGE_ID & token in Secrets"
            )
        }
        val pageId = SocialCredentialsConfig.facebookPageId
        val token = SocialCredentialsConfig.facebookPageAccessToken
        val publicImage = request.mediaUrl?.takeIf { it.isPublicImageOrVideoUrl() && !request.mimeType.startsWith("video") }

        val response = if (publicImage != null) {
            metaGraphApi.publishFacebookPagePhoto(
                pageId = pageId,
                imageUrl = publicImage,
                caption = request.caption,
                accessToken = token
            )
        } else {
            metaGraphApi.publishFacebookPagePost(
                pageId = pageId,
                message = request.caption,
                link = request.mediaUrl?.takeIf { it.startsWith("http") },
                accessToken = token
            )
        }

        return if (response.isSuccessful) {
            val remoteId = response.body()?.postId ?: response.body()?.id ?: "fb_published"
            SocialPublishResult.PublishedViaApi(
                platform = SocialPlatform.FACEBOOK,
                remotePostId = remoteId,
                details = "Published via Facebook Graph API v21.0 ($remoteId)"
            )
        } else {
            classifyHttpFailure(SocialPlatform.FACEBOOK, response.code(), response.errorBody()?.string())
        }
    }

    private suspend fun publishToInstagramGraph(request: SocialPublishRequest): SocialPublishResult {
        if (!SocialCredentialsConfig.isInstagramApiConfigured) {
            return SocialPublishResult.AwaitingCredentialsOrPublicMedia(
                platform = SocialPlatform.INSTAGRAM,
                reasonAr = "جاهز لـ Instagram Graph API — أضف INSTAGRAM_BUSINESS_ACCOUNT_ID و TOKEN في Secrets",
                reasonEn = "Ready for Instagram Graph API — configure IG Business ID & token in Secrets"
            )
        }
        val publicMedia = request.mediaUrl?.takeIf { it.isPublicImageOrVideoUrl() }
            ?: return SocialPublishResult.AwaitingCredentialsOrPublicMedia(
                platform = SocialPlatform.INSTAGRAM,
                reasonAr = "يتطلب Instagram Graph API رابط وسائط عاماً (HTTPS) أو مشاركة عبر تطبيق إنستغرام",
                reasonEn = "Instagram Graph API requires a public HTTPS media URL or direct app dispatch"
            )

        val igUserId = SocialCredentialsConfig.instagramAccountId
        val token = SocialCredentialsConfig.instagramAccessToken
        val isVideo = request.mimeType.startsWith("video")

        val containerResp = metaGraphApi.createInstagramMediaContainer(
            igUserId = igUserId,
            imageUrl = if (isVideo) null else publicMedia,
            videoUrl = if (isVideo) publicMedia else null,
            mediaType = if (isVideo) "REELS" else null,
            caption = request.caption,
            accessToken = token
        )
        if (!containerResp.isSuccessful || containerResp.body()?.id == null) {
            return classifyHttpFailure(SocialPlatform.INSTAGRAM, containerResp.code(), containerResp.errorBody()?.string())
        }
        val creationId = containerResp.body()!!.id!!

        if (isVideo) {
            repeat(5) {
                delay(1500)
                val statusResp = metaGraphApi.getInstagramContainerStatus(creationId, accessToken = token)
                val code = statusResp.body()?.statusCode
                if (code == "FINISHED") return@repeat
                if (code == "ERROR") {
                    return SocialPublishResult.PermanentFailure(
                        platform = SocialPlatform.INSTAGRAM,
                        errorMessage = "Instagram media processing failed for container $creationId"
                    )
                }
            }
        }

        val publishResp = metaGraphApi.publishInstagramMediaContainer(
            igUserId = igUserId,
            creationId = creationId,
            accessToken = token
        )
        return if (publishResp.isSuccessful && publishResp.body()?.id != null) {
            val mediaId = publishResp.body()!!.id!!
            SocialPublishResult.PublishedViaApi(
                platform = SocialPlatform.INSTAGRAM,
                remotePostId = mediaId,
                details = "Published via Instagram Graph API v21.0 ($mediaId)"
            )
        } else {
            classifyHttpFailure(SocialPlatform.INSTAGRAM, publishResp.code(), publishResp.errorBody()?.string())
        }
    }

    private suspend fun publishToXApiV2(request: SocialPublishRequest): SocialPublishResult {
        if (!SocialCredentialsConfig.isXApiConfigured) {
            return SocialPublishResult.AwaitingCredentialsOrPublicMedia(
                platform = SocialPlatform.TWITTER,
                reasonAr = "جاهز لـ X API v2 — أضف X_USER_ACCESS_TOKEN في Secrets",
                reasonEn = "Ready for X API v2 — configure X_USER_ACCESS_TOKEN in Secrets"
            )
        }
        val tweetText = SocialShareManager.formatCustomCaption(
            title = request.title,
            body = request.caption,
            hashtags = "",
            platform = SocialPlatform.TWITTER
        ).take(280)

        val response = xApiV2.createTweet(
            bearerAuth = "Bearer ${SocialCredentialsConfig.xUserAccessToken}",
            body = XCreateTweetRequest(text = tweetText)
        )
        return if (response.isSuccessful && response.body()?.data?.id != null) {
            val tweetId = response.body()!!.data!!.id!!
            SocialPublishResult.PublishedViaApi(
                platform = SocialPlatform.TWITTER,
                remotePostId = tweetId,
                details = "Published via X API v2 ($tweetId)"
            )
        } else {
            classifyHttpFailure(SocialPlatform.TWITTER, response.code(), response.errorBody()?.string())
        }
    }

    private suspend fun publishToTikTokApiV2(request: SocialPublishRequest): SocialPublishResult {
        if (!SocialCredentialsConfig.isTikTokApiConfigured) {
            return SocialPublishResult.AwaitingCredentialsOrPublicMedia(
                platform = SocialPlatform.TIKTOK,
                reasonAr = "جاهز لـ TikTok Open API v2 — أضف TIKTOK_ACCESS_TOKEN في Secrets",
                reasonEn = "Ready for TikTok Open API v2 — configure TIKTOK_ACCESS_TOKEN in Secrets"
            )
        }
        val publicMedia = request.mediaUrl?.takeIf { it.isPublicImageOrVideoUrl() }
            ?: return SocialPublishResult.AwaitingCredentialsOrPublicMedia(
                platform = SocialPlatform.TIKTOK,
                reasonAr = "يتطلب النشر السحابي لتيك توك رابط فيديو/صورة عاماً أو الإرسال عبر TikTok Open SDK",
                reasonEn = "TikTok Content Posting API requires a public HTTPS asset URL or TikTok Open SDK dispatch"
            )

        val bearer = "Bearer ${SocialCredentialsConfig.tiktokAccessToken}"
        val postInfo = TikTokPostInfo(title = request.caption.take(150))
        val isVideo = request.mimeType.startsWith("video")

        val response = if (isVideo) {
            tikTokApi.initVideoPublish(
                bearerAuth = bearer,
                body = TikTokVideoPublishInitRequest(
                    postInfo = postInfo,
                    sourceInfo = TikTokSourceInfo(videoUrl = publicMedia)
                )
            )
        } else {
            tikTokApi.initPhotoPublish(
                bearerAuth = bearer,
                body = TikTokPhotoPublishInitRequest(
                    postInfo = postInfo,
                    sourceInfo = TikTokSourceInfo(
                        photoImages = listOf(publicMedia),
                        photoCoverIndex = 0
                    )
                )
            )
        }

        return if (response.isSuccessful && response.body()?.data?.publishId != null) {
            val publishId = response.body()!!.data!!.publishId!!
            SocialPublishResult.PublishedViaApi(
                platform = SocialPlatform.TIKTOK,
                remotePostId = publishId,
                details = "Queued via TikTok Content Posting API v2 ($publishId)"
            )
        } else {
            classifyHttpFailure(
                SocialPlatform.TIKTOK,
                response.code(),
                response.body()?.error?.message ?: response.errorBody()?.string()
            )
        }
    }

    private fun classifyHttpFailure(
        platform: SocialPlatform,
        httpCode: Int,
        rawError: String?
    ): SocialPublishResult {
        val message = "HTTP $httpCode${rawError?.take(120)?.let { ": $it" } ?: ""}"
        return if (httpCode == 429 || httpCode >= 500) {
            SocialPublishResult.TransientFailure(platform, message)
        } else {
            SocialPublishResult.PermanentFailure(platform, message)
        }
    }

    private fun String.isPublicImageOrVideoUrl(): Boolean {
        val lower = trim().lowercase()
        return lower.startsWith("https://") &&
            (lower.endsWith(".jpg") ||
                lower.endsWith(".jpeg") ||
                lower.endsWith(".png") ||
                lower.endsWith(".mp4") ||
                lower.endsWith(".mov") ||
                lower.contains("media") ||
                lower.contains("cdn"))
    }
}
