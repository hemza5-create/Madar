package com.example.model

import androidx.annotation.DrawableRes

enum class ContentType {
    ALL,
    VIDEO,
    ITEM,
    IMAGE
}

enum class TopicCategory {
    ALL,
    CULTURE,
    INNOVATION,
    NATURE,
    COMMUNITY;

    fun label(language: GlobalLanguage): String = when (language) {
        GlobalLanguage.ARABIC -> when (this) {
            ALL -> "الكل"
            CULTURE -> "الثقافة والتراث"
            INNOVATION -> "الابتكار والتقنية"
            NATURE -> "الطبيعة والبيئة"
            COMMUNITY -> "التواصل العالمي"
        }
        GlobalLanguage.PERSIAN -> when (this) {
            ALL -> "همه"
            CULTURE -> "فرهنگ و میراث"
            INNOVATION -> "نوآوری و فناوری"
            NATURE -> "طبیعت و محیط‌زیست"
            COMMUNITY -> "جامعه جهانی"
        }
        else -> when (this) {
            ALL -> "All"
            CULTURE -> "Culture"
            INNOVATION -> "Innovation"
            NATURE -> "Nature"
            COMMUNITY -> "Community"
        }
    }
}

enum class GlobalLanguage(
    val code: String,
    val nativeLabel: String,
    val isRtl: Boolean = false
) {
    ARABIC("ar", "العربية", isRtl = true),
    ENGLISH("en", "English"),
    FRENCH("fr", "Français"),
    SPANISH("es", "Español"),
    RUSSIAN("ru", "Русский"),
    CHINESE("zh", "中文"),
    PORTUGUESE("pt", "Português"),
    HINDI("hi", "हिन्दी"),
    INDONESIAN("id", "Bahasa Indonesia"),
    TURKISH("tr", "Türkçe"),
    GERMAN("de", "Deutsch"),
    ITALIAN("it", "Italiano"),
    PERSIAN("fa", "فارسی", isRtl = true)
}

enum class SocialPlatform(
    val id: String,
    val labelAr: String,
    val labelFa: String,
    val labelEn: String,
    val packageNames: List<String>
) {
    FACEBOOK(
        id = "facebook",
        labelAr = "فيسبوك",
        labelFa = "فیسبوک",
        labelEn = "Facebook",
        packageNames = listOf("com.facebook.katana", "com.facebook.lite")
    ),
    TIKTOK(
        id = "tiktok",
        labelAr = "تيك توك",
        labelFa = "تیک‌تاک",
        labelEn = "TikTok",
        packageNames = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.zhiliaoapp.musically.go")
    ),
    INSTAGRAM(
        id = "instagram",
        labelAr = "إنستغرام",
        labelFa = "اینستاگرام",
        labelEn = "Instagram",
        packageNames = listOf("com.instagram.android", "com.instagram.lite")
    ),
    TWITTER(
        id = "twitter",
        labelAr = "إكس (تويتر)",
        labelFa = "ایکس (توییتر)",
        labelEn = "X (Twitter)",
        packageNames = listOf("com.twitter.android", "com.twitter.android.lite")
    );

    fun label(language: GlobalLanguage): String = when (language) {
        GlobalLanguage.ARABIC -> labelAr
        GlobalLanguage.PERSIAN -> labelFa
        else -> labelEn
    }

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

data class MultilingualText(
    val ar: String,
    val en: String,
    val fr: String = en,
    val es: String = en,
    val ru: String = en,
    val zh: String = en,
    val pt: String = en,
    val hi: String = en,
    val id: String = en,
    val tr: String = en,
    val de: String = en,
    val it: String = en,
    val fa: String = ar
) {
    fun get(language: GlobalLanguage): String = when (language) {
        GlobalLanguage.ARABIC -> ar
        GlobalLanguage.ENGLISH -> en
        GlobalLanguage.FRENCH -> fr
        GlobalLanguage.SPANISH -> es
        GlobalLanguage.RUSSIAN -> ru
        GlobalLanguage.CHINESE -> zh
        GlobalLanguage.PORTUGUESE -> pt
        GlobalLanguage.HINDI -> hi
        GlobalLanguage.INDONESIAN -> id
        GlobalLanguage.TURKISH -> tr
        GlobalLanguage.GERMAN -> de
        GlobalLanguage.ITALIAN -> it
        GlobalLanguage.PERSIAN -> fa
    }
}

data class VideoCaptionLine(
    val startSec: Int,
    val endSec: Int,
    val text: MultilingualText
)

data class MediaContentItem(
    val id: String,
    val type: ContentType,
    val category: TopicCategory,
    val title: MultilingualText,
    val summary: MultilingualText,
    val fullStory: MultilingualText,
    val culturalInsight: MultilingualText,
    val author: MultilingualText,
    val location: MultilingualText,
    @DrawableRes val imageRes: Int,
    val durationSeconds: Int? = null,
    val readMinutes: Int? = null,
    val baseLikes: Int,
    val baseShares: Int,
    val hashtags: List<String>,
    val captions: List<VideoCaptionLine> = emptyList(),
    val pollQuestion: MultilingualText? = null,
    val pollOptions: List<MultilingualText> = emptyList(),
    val pollBaseVotes: List<Int> = emptyList(),
    val isFeatured: Boolean = false,
    val isUserSubmitted: Boolean = false,
    val isLiveTrending: Boolean = false,
    val externalSourceUrl: String? = null,
    val localMediaPath: String? = null,
    val localMediaMimeType: String? = null
)

data class ShareRecord(
    val id: String,
    val itemTitle: String,
    val platform: SocialPlatform,
    val language: GlobalLanguage,
    val timestampLabel: String
)
