package com.example.social

import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class MetaIdResponse(
    val id: String? = null,
    @Json(name = "post_id") val postId: String? = null
)

data class InstagramContainerStatusResponse(
    val id: String? = null,
    @Json(name = "status_code") val statusCode: String? = null
)

data class XCreateTweetRequest(
    val text: String
)

data class XTweetData(
    val id: String? = null,
    val text: String? = null
)

data class XCreateTweetResponse(
    val data: XTweetData? = null
)

data class TikTokPostInfo(
    val title: String,
    @Json(name = "privacy_level") val privacyLevel: String = "PUBLIC_TO_EVERYONE",
    @Json(name = "disable_duet") val disableDuet: Boolean = false,
    @Json(name = "disable_comment") val disableComment: Boolean = false,
    @Json(name = "disable_stitch") val disableStitch: Boolean = false
)

data class TikTokSourceInfo(
    val source: String = "PULL_FROM_URL",
    @Json(name = "video_url") val videoUrl: String? = null,
    @Json(name = "photo_images") val photoImages: List<String>? = null,
    @Json(name = "photo_cover_index") val photoCoverIndex: Int? = null
)

data class TikTokVideoPublishInitRequest(
    @Json(name = "post_info") val postInfo: TikTokPostInfo,
    @Json(name = "source_info") val sourceInfo: TikTokSourceInfo
)

data class TikTokPhotoPublishInitRequest(
    @Json(name = "post_info") val postInfo: TikTokPostInfo,
    @Json(name = "source_info") val sourceInfo: TikTokSourceInfo,
    @Json(name = "post_mode") val postMode: String = "DIRECT_POST",
    @Json(name = "media_type") val mediaType: String = "PHOTO"
)

data class TikTokPublishData(
    @Json(name = "publish_id") val publishId: String? = null
)

data class TikTokErrorBlock(
    val code: String? = null,
    val message: String? = null
)

data class TikTokPublishResponse(
    val data: TikTokPublishData? = null,
    val error: TikTokErrorBlock? = null
)

data class TikTokStatusFetchRequest(
    @Json(name = "publish_id") val publishId: String
)

data class TikTokStatusData(
    val status: String? = null,
    @Json(name = "fail_reason") val failReason: String? = null
)

data class TikTokStatusResponse(
    val data: TikTokStatusData? = null,
    val error: TikTokErrorBlock? = null
)

interface MetaGraphApiService {
    @FormUrlEncoded
    @POST("{pageId}/feed")
    suspend fun publishFacebookPagePost(
        @Path("pageId") pageId: String,
        @Field("message") message: String,
        @Field("link") link: String?,
        @Field("access_token") accessToken: String
    ): Response<MetaIdResponse>

    @FormUrlEncoded
    @POST("{pageId}/photos")
    suspend fun publishFacebookPagePhoto(
        @Path("pageId") pageId: String,
        @Field("url") imageUrl: String,
        @Field("caption") caption: String,
        @Field("access_token") accessToken: String
    ): Response<MetaIdResponse>

    @POST("{igUserId}/media")
    suspend fun createInstagramMediaContainer(
        @Path("igUserId") igUserId: String,
        @Query("image_url") imageUrl: String?,
        @Query("video_url") videoUrl: String?,
        @Query("media_type") mediaType: String?,
        @Query("caption") caption: String,
        @Query("access_token") accessToken: String
    ): Response<MetaIdResponse>

    @GET("{containerId}")
    suspend fun getInstagramContainerStatus(
        @Path("containerId") containerId: String,
        @Query("fields") fields: String = "status_code",
        @Query("access_token") accessToken: String
    ): Response<InstagramContainerStatusResponse>

    @POST("{igUserId}/media_publish")
    suspend fun publishInstagramMediaContainer(
        @Path("igUserId") igUserId: String,
        @Query("creation_id") creationId: String,
        @Query("access_token") accessToken: String
    ): Response<MetaIdResponse>
}

interface XApiV2Service {
    @POST("2/tweets")
    suspend fun createTweet(
        @Header("Authorization") bearerAuth: String,
        @Body body: XCreateTweetRequest
    ): Response<XCreateTweetResponse>
}

interface TikTokOpenApiService {
    @POST("v2/post/publish/video/init/")
    suspend fun initVideoPublish(
        @Header("Authorization") bearerAuth: String,
        @Body body: TikTokVideoPublishInitRequest
    ): Response<TikTokPublishResponse>

    @POST("v2/post/publish/content/init/")
    suspend fun initPhotoPublish(
        @Header("Authorization") bearerAuth: String,
        @Body body: TikTokPhotoPublishInitRequest
    ): Response<TikTokPublishResponse>

    @POST("v2/post/publish/status/fetch/")
    suspend fun fetchPublishStatus(
        @Header("Authorization") bearerAuth: String,
        @Body body: TikTokStatusFetchRequest
    ): Response<TikTokStatusResponse>
}

object SocialRetrofitClients {
    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logger = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .addInterceptor(logger)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    val metaGraphApi: MetaGraphApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://graph.facebook.com/v21.0/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(MetaGraphApiService::class.java)
    }

    val xApiV2: XApiV2Service by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.x.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(XApiV2Service::class.java)
    }

    val tikTokOpenApi: TikTokOpenApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://open.tiktokapis.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(TikTokOpenApiService::class.java)
    }
}
