package com.example.data

import android.util.Log
import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.example.model.ContentType
import com.example.model.MediaContentItem
import com.example.model.MultilingualText
import com.example.model.TopicCategory
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class AccountProfile(
    @DocumentId val id: String = "main",
    val userId: String = "",
    val displayName: String = "",
    val bio: String = "",
    val location: String = "",
    val avatarPath: String? = null,
    val avatarMimeType: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val location: String = "",
    val title: String = "",
    val summary: String = "",
    val fullStory: String = "",
    val culturalInsight: String = "",
    val contentType: String = ContentType.ITEM.name,
    val topicCategory: String = TopicCategory.CULTURE.name,
    val templateKey: String = "hero_global",
    val hashtags: List<String> = emptyList(),
    val likesCount: Long = 0L,
    val sharesCount: Long = 0L,
    val durationSeconds: Long = 60L,
    val readMinutes: Long = 3L,
    val mediaPath: String? = null,
    val mediaMimeType: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncStatusRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val source: String = "periodic_worker",
    val status: String = "SUCCESS",
    val syncedCount: Long = 0L,
    val autoRefreshEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SubmissionInput(
    val authorName: String,
    val location: String,
    val title: String,
    val summary: String,
    val fullStory: String,
    val culturalInsight: String,
    val contentType: ContentType,
    val topicCategory: TopicCategory,
    val templateKey: String,
    val hashtags: List<String>,
    val durationSeconds: Int = 60,
    val readMinutes: Int = 3,
    val mediaPath: String? = null,
    val mediaMimeType: String? = null
)

enum class CoverTemplateOption(
    val key: String,
    @DrawableRes val drawableRes: Int,
    val labelAr: String,
    val labelEn: String
) {
    HERO_GLOBAL("hero_global", R.drawable.img_hero_global, "آفاق المدن", "Global Bridges"),
    STORY_CULTURE("story_culture", R.drawable.img_story_culture, "تراث وحرف", "Living Heritage"),
    TECH_FUTURE("tech_future", R.drawable.img_tech_future, "ابتكار أخضر", "Green Future"),
    OCEAN_NATURE("ocean_nature", R.drawable.img_ocean_nature, "طبيعة ومحيطات", "Ocean & Earth");

    companion object {
        fun drawableForKey(key: String): Int =
            entries.firstOrNull { it.key == key }?.drawableRes ?: R.drawable.img_hero_global

        fun keyForDrawable(@DrawableRes resId: Int): String =
            entries.firstOrNull { it.drawableRes == resId }?.key ?: HERO_GLOBAL.key
    }
}

fun UserSubmission.toMediaContentItem(): MediaContentItem {
    val resolvedType = enumValues<ContentType>()
        .firstOrNull { it.name == contentType }
        ?.takeIf { it != ContentType.ALL }
        ?: ContentType.ITEM

    val resolvedCategory = enumValues<TopicCategory>()
        .firstOrNull { it.name == topicCategory }
        ?.takeIf { it != TopicCategory.ALL }
        ?: TopicCategory.COMMUNITY

    val insightText = culturalInsight.ifBlank {
        "إضافة مجتمعية حديثة في مدار • Community Story"
    }

    return MediaContentItem(
        id = id,
        type = resolvedType,
        category = resolvedCategory,
        title = uniformMultilingualText(title),
        summary = uniformMultilingualText(summary),
        fullStory = uniformMultilingualText(fullStory),
        culturalInsight = uniformMultilingualText(insightText),
        author = uniformMultilingualText(authorName),
        location = uniformMultilingualText(location),
        imageRes = CoverTemplateOption.drawableForKey(templateKey),
        durationSeconds = if (resolvedType == ContentType.VIDEO) durationSeconds.toInt().coerceIn(15, 3600) else null,
        readMinutes = if (resolvedType == ContentType.ITEM) readMinutes.toInt().coerceIn(1, 60) else null,
        baseLikes = likesCount.toInt().coerceAtLeast(0),
        baseShares = sharesCount.toInt().coerceAtLeast(0),
        hashtags = hashtags.ifEmpty { listOf("#Madar", "#مدار") },
        isFeatured = false,
        isUserSubmitted = true,
        localMediaPath = mediaPath?.takeIf { it.isNotBlank() },
        localMediaMimeType = mediaMimeType?.takeIf { it.isNotBlank() }
    )
}

private fun uniformMultilingualText(value: String): MultilingualText = MultilingualText(
    ar = value,
    en = value,
    fr = value,
    es = value,
    ru = value,
    zh = value,
    pt = value,
    hi = value,
    id = value,
    tr = value,
    de = value,
    it = value,
    fa = value
)
