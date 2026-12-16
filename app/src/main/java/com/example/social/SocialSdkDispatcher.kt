package com.example.social

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.model.SocialPlatform
import com.example.sharing.ShareLaunchOutcome
import com.example.sharing.SocialShareManager
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.FacebookSdk
import com.facebook.appevents.AppEventsLogger
import com.facebook.share.Sharer
import com.facebook.share.model.ShareLinkContent
import com.facebook.share.model.SharePhoto
import com.facebook.share.model.SharePhotoContent
import com.facebook.share.model.ShareVideo
import com.facebook.share.model.ShareVideoContent
import com.facebook.share.widget.ShareDialog
import com.tiktok.open.sdk.share.Format
import com.tiktok.open.sdk.share.MediaType
import com.tiktok.open.sdk.share.ShareApi
import com.tiktok.open.sdk.share.ShareRequest
import com.tiktok.open.sdk.share.model.MediaContent

object SocialSdkDispatcher {
    private const val TAG = "SocialSdkDispatcher"

    @Volatile
    private var metaInitialized = false

    val facebookCallbackManager: CallbackManager by lazy {
        CallbackManager.Factory.create()
    }

    @Synchronized
    fun initializeOfficialSdksSafely(context: Context) {
        val appContext = context.applicationContext
        if (SocialCredentialsConfig.isMetaSdkConfigured && !metaInitialized) {
            runCatching {
                FacebookSdk.setApplicationId(SocialCredentialsConfig.metaAppId)
                FacebookSdk.setClientToken(SocialCredentialsConfig.metaClientToken)
                FacebookSdk.setAutoInitEnabled(true)
                @Suppress("DEPRECATION")
                FacebookSdk.sdkInitialize(appContext)
                FacebookSdk.fullyInitialize()
                (appContext as? Application)?.let { application ->
                    AppEventsLogger.activateApp(application)
                }
                metaInitialized = true
                Log.i(TAG, "Meta Facebook Android SDK initialized safely (sdkInitialize -> fullyInitialize)")
            }.onFailure { err ->
                Log.w(TAG, "Meta SDK init skipped: ${err.message}")
            }
        }
    }

    fun handleActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (!metaInitialized) return false
        return runCatching {
            facebookCallbackManager.onActivityResult(requestCode, resultCode, data)
        }.getOrDefault(false)
    }

    fun dispatchViaOfficialSdk(
        context: Context,
        platform: SocialPlatform,
        caption: String,
        mediaUri: Uri?,
        mimeType: String,
        mediaUrl: String?
    ): ShareLaunchOutcome {
        val activity = context.findActivity()
        when (platform) {
            SocialPlatform.FACEBOOK -> {
                if (activity != null && SocialCredentialsConfig.isMetaSdkConfigured) {
                    initializeOfficialSdksSafely(context)
                    val launchedWithSdk = launchFacebookShareDialog(
                        activity = activity,
                        caption = caption,
                        mediaUri = mediaUri,
                        mimeType = mimeType,
                        mediaUrl = mediaUrl
                    )
                    if (launchedWithSdk) {
                        return ShareLaunchOutcome.LaunchedNativeApp(SocialPlatform.FACEBOOK)
                    }
                }
            }

            SocialPlatform.TIKTOK -> {
                if (activity != null &&
                    SocialCredentialsConfig.isTikTokSdkConfigured &&
                    mediaUri != null
                ) {
                    val launchedWithSdk = launchTikTokShareSdk(
                        activity = activity,
                        mediaUri = mediaUri,
                        mimeType = mimeType
                    )
                    if (launchedWithSdk) {
                        return ShareLaunchOutcome.LaunchedNativeApp(SocialPlatform.TIKTOK)
                    }
                }
            }

            SocialPlatform.INSTAGRAM,
            SocialPlatform.TWITTER -> {
                // Instagram & X delegate cleanly to native app/web share intents below
            }
        }

        return SocialShareManager.shareToPlatform(
            context = context,
            platform = platform,
            caption = caption,
            mediaUri = mediaUri,
            mimeType = mimeType,
            mediaUrl = mediaUrl
        )
    }

    private fun launchFacebookShareDialog(
        activity: Activity,
        caption: String,
        mediaUri: Uri?,
        mimeType: String,
        mediaUrl: String?
    ): Boolean {
        if (!FacebookSdk.isInitialized() || !FacebookSdk.isFullyInitialized()) {
            return false
        }
        return runCatching {
            val shareDialog = ShareDialog(activity).apply {
                registerCallback(
                    facebookCallbackManager,
                    object : FacebookCallback<Sharer.Result> {
                        override fun onSuccess(result: Sharer.Result) {
                            Log.i(TAG, "Facebook ShareDialog succeeded: postId=${result.postId}")
                        }

                        override fun onCancel() {
                            Log.i(TAG, "Facebook ShareDialog cancelled")
                        }

                        override fun onError(error: FacebookException) {
                            Log.w(TAG, "Facebook ShareDialog error: ${error.message}")
                        }
                    }
                )
            }

            if (mediaUri != null && mimeType.startsWith("video") && ShareDialog.canShow(ShareVideoContent::class.java)) {
                val video = ShareVideo.Builder()
                    .setLocalUrl(mediaUri)
                    .build()
                val videoContent = ShareVideoContent.Builder()
                    .setVideo(video)
                    .setContentTitle(caption.take(80))
                    .build()
                SocialShareManager.copyToClipboard(activity, "Madar Facebook", caption)
                shareDialog.show(videoContent)
                return true
            }

            if (mediaUri != null && ShareDialog.canShow(SharePhotoContent::class.java)) {
                val bitmap = activity.contentResolver.openInputStream(mediaUri)?.use { input ->
                    BitmapFactory.decodeStream(input)
                }
                if (bitmap != null) {
                    val photo = SharePhoto.Builder()
                        .setBitmap(bitmap)
                        .build()
                    val photoContent = SharePhotoContent.Builder()
                        .addPhoto(photo)
                        .build()
                    SocialShareManager.copyToClipboard(activity, "Madar Facebook", caption)
                    shareDialog.show(photoContent)
                    return true
                }
            }

            if (ShareDialog.canShow(ShareLinkContent::class.java)) {
                val targetUri = Uri.parse(mediaUrl?.takeIf { it.isNotBlank() } ?: "https://madar.global")
                val linkContent = ShareLinkContent.Builder()
                    .setContentUrl(targetUri)
                    .setQuote(caption)
                    .build()
                SocialShareManager.copyToClipboard(activity, "Madar Facebook", caption)
                shareDialog.show(linkContent)
                true
            } else {
                false
            }
        }.getOrElse { err ->
            Log.w(TAG, "Facebook ShareDialog fallback to Intent: ${err.message}")
            false
        }
    }

    private fun launchTikTokShareSdk(
        activity: Activity,
        mediaUri: Uri,
        mimeType: String
    ): Boolean {
        return runCatching {
            val shareApi = ShareApi(activity)
            val sdkMediaType = if (mimeType.startsWith("video")) MediaType.VIDEO else MediaType.IMAGE
            val mediaContent = MediaContent(
                mediaType = sdkMediaType,
                mediaPaths = arrayListOf(mediaUri.toString())
            )
            val request = ShareRequest(
                clientKey = SocialCredentialsConfig.tiktokClientKey,
                mediaContent = mediaContent,
                shareFormat = Format.DEFAULT,
                packageName = activity.packageName,
                resultActivityFullPath = activity.javaClass.name
            )
            shareApi.share(request).result == 0
        }.getOrElse { err ->
            Log.w(TAG, "TikTok Open SDK fallback to Intent: ${err.message}")
            false
        }
    }

    private tailrec fun Context?.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
