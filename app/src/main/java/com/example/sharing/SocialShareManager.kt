package com.example.sharing

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.core.content.FileProvider
import com.example.model.GlobalLanguage
import com.example.model.MediaContentItem
import com.example.model.SocialPlatform
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

sealed class ShareLaunchOutcome {
    data class LaunchedNativeApp(val platform: SocialPlatform) : ShareLaunchOutcome()
    data class LaunchedFallback(val platform: SocialPlatform, val viaWeb: Boolean) : ShareLaunchOutcome()
    data object LaunchedSystemSheet : ShareLaunchOutcome()
}

object SocialShareManager {

    fun formatCaptionForPlatform(
        item: MediaContentItem,
        platform: SocialPlatform,
        language: GlobalLanguage,
        includeBilingualBridge: Boolean
    ): String {
        val primaryTitle = item.title.get(language)
        val primarySummary = item.summary.get(language)
        val bridgeLine = if (includeBilingualBridge) {
            val secondaryLang = if (language == GlobalLanguage.ARABIC) GlobalLanguage.ENGLISH else GlobalLanguage.ARABIC
            "\n\n🌐 ${item.title.get(secondaryLang)}"
        } else {
            ""
        }
        val tags = item.hashtags.joinToString(" ")

        return formatCustomCaption(
            title = primaryTitle,
            body = primarySummary + bridgeLine,
            hashtags = tags,
            platform = platform
        )
    }

    fun formatCustomCaption(
        title: String,
        body: String,
        hashtags: String,
        platform: SocialPlatform
    ): String {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        val cleanTags = hashtags.trim()

        return when (platform) {
            SocialPlatform.TWITTER -> {
                val base = listOf(cleanTitle, cleanBody).filter { it.isNotEmpty() }.joinToString(" — ")
                val tagSuffix = if (cleanTags.isNotEmpty()) "\n$cleanTags" else ""
                val maxBodyLen = (275 - tagSuffix.length).coerceAtLeast(80)
                val clipped = if (base.length > maxBodyLen) base.take(maxBodyLen - 1) + "…" else base
                clipped + tagSuffix
            }
            SocialPlatform.TIKTOK -> {
                buildString {
                    if (cleanTitle.isNotEmpty()) append("🎬 $cleanTitle\n")
                    if (cleanBody.isNotEmpty()) append("$cleanBody\n")
                    if (cleanTags.isNotEmpty()) append("\n$cleanTags #FYP #GlobalVoices")
                }.trim()
            }
            SocialPlatform.INSTAGRAM -> {
                buildString {
                    if (cleanTitle.isNotEmpty()) append("✨ $cleanTitle\n\n")
                    if (cleanBody.isNotEmpty()) append("$cleanBody\n\n")
                    append("💬 شاركنا رأيك من مدينتك! / Share your perspective!\n")
                    if (cleanTags.isNotEmpty()) append("\n$cleanTags")
                }.trim()
            }
            SocialPlatform.FACEBOOK -> {
                buildString {
                    if (cleanTitle.isNotEmpty()) append("$cleanTitle\n\n")
                    if (cleanBody.isNotEmpty()) append("$cleanBody\n\n")
                    if (cleanTags.isNotEmpty()) append(cleanTags)
                }.trim()
            }
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun exportDrawableToUri(context: Context, @DrawableRes drawableRes: Int, fileNamePrefix: String): Uri? {
        return runCatching {
            val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
            val outFile = File(dir, "${fileNamePrefix}_share.png")
            if (!outFile.exists()) {
                val bitmap = BitmapFactory.decodeResource(context.resources, drawableRes)
                FileOutputStream(outFile).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
                }
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    fun isAppInstalled(context: Context, platform: SocialPlatform): Boolean {
        return findInstalledPackage(context, platform) != null
    }

    private fun findInstalledPackage(context: Context, platform: SocialPlatform): String? {
        val pm = context.packageManager
        return platform.packageNames.firstOrNull { pkg ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
        }
    }

    fun buildDirectShareUrl(
        platform: SocialPlatform,
        text: String,
        mediaUrl: String? = null
    ): String {
        val encodedText = runCatching { URLEncoder.encode(text, "UTF-8") }.getOrDefault("")
        val cleanMediaUrl = mediaUrl?.trim()?.takeIf { it.isNotEmpty() }
        val encodedMediaUrl = cleanMediaUrl?.let {
            runCatching { URLEncoder.encode(it, "UTF-8") }.getOrDefault("")
        }
        return when (platform) {
            SocialPlatform.TWITTER -> buildString {
                append("https://x.com/intent/tweet?text=$encodedText")
                if (!encodedMediaUrl.isNullOrEmpty()) append("&url=$encodedMediaUrl")
            }
            SocialPlatform.FACEBOOK -> buildString {
                val targetUrl = encodedMediaUrl ?: runCatching {
                    URLEncoder.encode("https://madar.global", "UTF-8")
                }.getOrDefault("")
                append("https://www.facebook.com/sharer/sharer.php?u=$targetUrl&quote=$encodedText")
            }
            SocialPlatform.TIKTOK -> "https://www.tiktok.com/upload"
            SocialPlatform.INSTAGRAM -> "https://www.instagram.com/"
        }
    }

    fun launchDirectWebShare(
        context: Context,
        platform: SocialPlatform,
        text: String,
        mediaUrl: String? = null
    ): Boolean {
        val fullCopy = if (!mediaUrl.isNullOrBlank()) "$text\n${mediaUrl.trim()}" else text
        copyToClipboard(context, "Madar ${platform.labelEn}", fullCopy)
        val webUrl = buildDirectShareUrl(platform = platform, text = text, mediaUrl = mediaUrl)
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }

    fun shareToPlatform(
        context: Context,
        platform: SocialPlatform,
        caption: String,
        mediaUri: Uri?,
        mimeType: String = if (mediaUri != null) "image/*" else "text/plain",
        mediaUrl: String? = null,
        preferWebLinkWhenMissingApp: Boolean = false
    ): ShareLaunchOutcome {
        val copyContent = if (!mediaUrl.isNullOrBlank()) "$caption\n${mediaUrl.trim()}" else caption
        copyToClipboard(context, "Madar ${platform.labelEn}", copyContent)

        val installedPackage = findInstalledPackage(context, platform)
        if (installedPackage != null) {
            val targetedIntent = Intent(Intent.ACTION_SEND).apply {
                type = if (mediaUri != null) mimeType else "text/plain"
                putExtra(Intent.EXTRA_TEXT, caption)
                if (mediaUri != null) {
                    putExtra(Intent.EXTRA_STREAM, mediaUri)
                    clipData = ClipData.newRawUri("Shared Media", mediaUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                setPackage(installedPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                context.startActivity(targetedIntent)
                true
            }.getOrDefault(false)
            if (started) {
                return ShareLaunchOutcome.LaunchedNativeApp(platform)
            }
        }

        // Direct web link fallback (for browsers / web sharing or when native client is unavailable)
        if (preferWebLinkWhenMissingApp || mediaUri == null) {
            if (launchDirectWebShare(context, platform, caption, mediaUrl)) {
                return ShareLaunchOutcome.LaunchedFallback(platform, viaWeb = true)
            }
        }

        val chooserOpened = openSystemChooser(context, caption, mediaUri, mimeType)
        if (!chooserOpened && launchDirectWebShare(context, platform, caption, mediaUrl)) {
            return ShareLaunchOutcome.LaunchedFallback(platform, viaWeb = true)
        }
        return ShareLaunchOutcome.LaunchedFallback(platform, viaWeb = false)
    }

    fun openSystemChooser(
        context: Context,
        caption: String,
        mediaUri: Uri?,
        mimeType: String = if (mediaUri != null) "image/*" else "text/plain"
    ): Boolean {
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = if (mediaUri != null) mimeType else "text/plain"
            putExtra(Intent.EXTRA_TEXT, caption)
            if (mediaUri != null) {
                putExtra(Intent.EXTRA_STREAM, mediaUri)
                clipData = ClipData.newRawUri("Shared Media", mediaUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val chooser = Intent.createChooser(baseIntent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
