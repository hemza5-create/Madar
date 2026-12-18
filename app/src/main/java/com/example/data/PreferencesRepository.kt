package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.GlobalLanguage
import com.example.model.SocialPlatform
import com.example.model.TopicCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.madarDataStore: DataStore<Preferences> by preferencesDataStore(name = "madar_prefs")

data class PersistedUserState(
    val likedIds: Set<String> = emptySet(),
    val savedIds: Set<String> = emptySet(),
    val pollVotes: Map<String, Int> = emptyMap(),
    val platformShares: Map<SocialPlatform, Int> = SocialPlatform.entries.associateWith { 0 },
    val language: GlobalLanguage = GlobalLanguage.ARABIC,
    val darkTheme: Boolean? = null,
    val autoRefreshEnabled: Boolean = true,
    val lastSyncEpochMillis: Long = 0L,
    val lastSyncStatus: String = "IDLE",
    val lastSyncSource: String = "periodic_worker",
    val lastSyncedCount: Int = 0,
    val videoQualityId: String = "AUTO",
    val globalAutoPublishEnabled: Boolean = true,
    val globalAutoPublishIntervalHours: Int = 6,
    val globalAutoPublishPlatforms: Set<SocialPlatform> = SocialPlatform.entries.toSet(),
    val lastGlobalPublishEpochMillis: Long = 0L,
    val lastGlobalPublishTopic: String = "",
    val lastGlobalPublishCountriesCount: Int = 0,
    val preferredTopics: Set<TopicCategory> = emptySet(),
    val recentSearchKeywords: List<String> = emptyList(),
    val pushNotificationsEnabled: Boolean = true,
    val fcmToken: String = ""
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LIKED_IDS = stringSetPreferencesKey("liked_ids")
        val SAVED_IDS = stringSetPreferencesKey("saved_ids")
        val POLL_VOTES = stringSetPreferencesKey("poll_votes")
        val LANGUAGE = stringPreferencesKey("language_code")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val HAS_DARK_OVERRIDE = booleanPreferencesKey("has_dark_override")
        val AUTO_REFRESH_ENABLED = booleanPreferencesKey("auto_refresh_enabled")
        val LAST_SYNC_EPOCH_MS = longPreferencesKey("last_sync_epoch_ms")
        val LAST_SYNC_STATUS = stringPreferencesKey("last_sync_status")
        val LAST_SYNC_SOURCE = stringPreferencesKey("last_sync_source")
        val LAST_SYNC_COUNT = intPreferencesKey("last_sync_count")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality_id")
        val GLOBAL_AUTO_PUBLISH_ENABLED = booleanPreferencesKey("global_auto_publish_enabled")
        val GLOBAL_AUTO_PUBLISH_INTERVAL_H = intPreferencesKey("global_auto_publish_interval_h")
        val GLOBAL_AUTO_PUBLISH_PLATFORMS = stringSetPreferencesKey("global_auto_publish_platforms")
        val LAST_GLOBAL_PUBLISH_EPOCH_MS = longPreferencesKey("last_global_publish_epoch_ms")
        val LAST_GLOBAL_PUBLISH_TOPIC = stringPreferencesKey("last_global_publish_topic")
        val LAST_GLOBAL_PUBLISH_COUNTRIES = intPreferencesKey("last_global_publish_countries")
        val PREFERRED_TOPICS = stringSetPreferencesKey("preferred_topics")
        val RECENT_SEARCH_KEYWORDS = stringPreferencesKey("recent_search_keywords")
        val PUSH_NOTIFICATIONS_ENABLED = booleanPreferencesKey("push_notifications_enabled")
        val FCM_TOKEN = stringPreferencesKey("fcm_token")
        fun shareCount(platform: SocialPlatform) = intPreferencesKey("shares_${platform.id}")
    }

    val userState: Flow<PersistedUserState> = context.madarDataStore.data.map { prefs ->
        val voteMap = (prefs[Keys.POLL_VOTES] ?: emptySet())
            .mapNotNull { entry ->
                val parts = entry.split("::")
                if (parts.size == 2) parts[0] to (parts[1].toIntOrNull() ?: 0) else null
            }
            .toMap()

        val sharesMap = SocialPlatform.entries.associateWith { platform ->
            prefs[Keys.shareCount(platform)] ?: 0
        }

        val langCode = prefs[Keys.LANGUAGE] ?: GlobalLanguage.ARABIC.code
        val language = GlobalLanguage.entries.firstOrNull { it.code == langCode } ?: GlobalLanguage.ARABIC

        val darkOverride = if (prefs[Keys.HAS_DARK_OVERRIDE] == true) {
            prefs[Keys.DARK_THEME]
        } else {
            null
        }

        val savedPlatformIds = prefs[Keys.GLOBAL_AUTO_PUBLISH_PLATFORMS]
        val globalPlatforms = if (savedPlatformIds.isNullOrEmpty()) {
            SocialPlatform.entries.toSet()
        } else {
            savedPlatformIds.mapNotNull { id ->
                SocialPlatform.entries.firstOrNull { it.id == id }
            }.toSet().ifEmpty { SocialPlatform.entries.toSet() }
        }

        val savedTopics = (prefs[Keys.PREFERRED_TOPICS] ?: emptySet())
            .mapNotNull { name ->
                TopicCategory.entries.firstOrNull { it.name == name && it != TopicCategory.ALL }
            }
            .toSet()

        val recentKeywords = (prefs[Keys.RECENT_SEARCH_KEYWORDS] ?: "")
            .split("||")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        PersistedUserState(
            likedIds = prefs[Keys.LIKED_IDS] ?: emptySet(),
            savedIds = prefs[Keys.SAVED_IDS] ?: emptySet(),
            pollVotes = voteMap,
            platformShares = sharesMap,
            language = language,
            darkTheme = darkOverride,
            autoRefreshEnabled = prefs[Keys.AUTO_REFRESH_ENABLED] ?: true,
            lastSyncEpochMillis = prefs[Keys.LAST_SYNC_EPOCH_MS] ?: 0L,
            lastSyncStatus = prefs[Keys.LAST_SYNC_STATUS] ?: "IDLE",
            lastSyncSource = prefs[Keys.LAST_SYNC_SOURCE] ?: "periodic_worker",
            lastSyncedCount = prefs[Keys.LAST_SYNC_COUNT] ?: 0,
            videoQualityId = prefs[Keys.VIDEO_QUALITY] ?: "AUTO",
            globalAutoPublishEnabled = prefs[Keys.GLOBAL_AUTO_PUBLISH_ENABLED] ?: true,
            globalAutoPublishIntervalHours = (prefs[Keys.GLOBAL_AUTO_PUBLISH_INTERVAL_H] ?: 6).coerceIn(1, 24),
            globalAutoPublishPlatforms = globalPlatforms,
            lastGlobalPublishEpochMillis = prefs[Keys.LAST_GLOBAL_PUBLISH_EPOCH_MS] ?: 0L,
            lastGlobalPublishTopic = prefs[Keys.LAST_GLOBAL_PUBLISH_TOPIC] ?: "",
            lastGlobalPublishCountriesCount = prefs[Keys.LAST_GLOBAL_PUBLISH_COUNTRIES] ?: 0,
            preferredTopics = savedTopics,
            recentSearchKeywords = recentKeywords,
            pushNotificationsEnabled = prefs[Keys.PUSH_NOTIFICATIONS_ENABLED] ?: true,
            fcmToken = prefs[Keys.FCM_TOKEN] ?: ""
        )
    }

    suspend fun toggleLike(itemId: String) {
        context.madarDataStore.edit { prefs ->
            val current = prefs[Keys.LIKED_IDS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(itemId)) current.remove(itemId)
            prefs[Keys.LIKED_IDS] = current
        }
    }

    suspend fun toggleSave(itemId: String) {
        context.madarDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_IDS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(itemId)) current.remove(itemId)
            prefs[Keys.SAVED_IDS] = current
        }
    }

    suspend fun votePoll(itemId: String, optionIndex: Int) {
        context.madarDataStore.edit { prefs ->
            val current = prefs[Keys.POLL_VOTES]?.filterNot { it.startsWith("$itemId::") }?.toMutableSet()
                ?: mutableSetOf()
            current.add("$itemId::$optionIndex")
            prefs[Keys.POLL_VOTES] = current
        }
    }

    suspend fun incrementShare(platform: SocialPlatform) {
        context.madarDataStore.edit { prefs ->
            val key = Keys.shareCount(platform)
            prefs[key] = (prefs[key] ?: 0) + 1
        }
    }

    suspend fun setLanguage(language: GlobalLanguage) {
        context.madarDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.madarDataStore.edit { prefs ->
            prefs[Keys.HAS_DARK_OVERRIDE] = true
            prefs[Keys.DARK_THEME] = isDark
        }
    }

    suspend fun setAutoRefreshEnabled(enabled: Boolean) {
        context.madarDataStore.edit { prefs ->
            prefs[Keys.AUTO_REFRESH_ENABLED] = enabled
        }
    }

    suspend fun updateSyncTelemetry(
        epochMillis: Long,
        status: String,
        source: String,
        syncedCount: Int
    ) {
        context.madarDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_EPOCH_MS] = epochMillis
            prefs[Keys.LAST_SYNC_STATUS] = status
            prefs[Keys.LAST_SYNC_SOURCE] = source
            prefs[Keys.LAST_SYNC_COUNT] = syncedCount
        }
    }

    suspend fun setVideoQuality(qualityId: String) {
        context.madarDataStore.edit { prefs ->
            prefs[Keys.VIDEO_QUALITY] = qualityId
        }
    }

    suspend fun setGlobalAutoPublishEnabled(enabled: Boolean) {
        context.madarDataStore.edit { prefs ->
            prefs[Keys.GLOBAL_AUTO_PUBLISH_ENABLED] = enabled
        }
    }

    suspend fun setGlobalAutoPublishIntervalHours(hours: Int) {
        context.madarDataStore.edit { prefs ->
            prefs[Keys.GLOBAL_AUTO_PUBLISH_INTERVAL_H] = hours.coerceIn(1, 24)
        }
    }

    suspend fun setGlobalAutoPublishPlatforms(platforms: Set<SocialPlatform>) {
        if (platforms.isEmpty()) return
        context.madarDataStore.edit { prefs ->
            prefs[Keys.GLOBAL_AUTO_PUBLISH_PLATFORMS] = platforms.map { it.id }.toSet()
        }
    }

    suspend fun updateGlobalPublishTelemetry(
        epochMillis: Long,
        topic: String,
        countriesCount: Int
    ) {
        context.madarDataStore.edit { prefs ->
            prefs[Keys.LAST_GLOBAL_PUBLISH_EPOCH_MS] = epochMillis
            prefs[Keys.LAST_GLOBAL_PUBLISH_TOPIC] = topic
            prefs[Keys.LAST_GLOBAL_PUBLISH_COUNTRIES] = countriesCount
        }
    }

    suspend fun togglePreferredTopic(topic: TopicCategory) {
        if (topic == TopicCategory.ALL) return
        context.madarDataStore.edit { prefs ->
            val current = prefs[Keys.PREFERRED_TOPICS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(topic.name)) {
                current.remove(topic.name)
            }
            prefs[Keys.PREFERRED_TOPICS] = current
        }
    }

    suspend fun recordSearchKeyword(keyword: String) {
        val clean = keyword.trim()
        if (clean.length < 2) return
        context.madarDataStore.edit { prefs ->
            val existing = (prefs[Keys.RECENT_SEARCH_KEYWORDS] ?: "")
                .split("||")
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(clean, ignoreCase = true) }
            val updated = (listOf(clean) + existing).take(8)
            prefs[Keys.RECENT_SEARCH_KEYWORDS] = updated.joinToString("||")
        }
    }

    suspend fun setPushNotificationsEnabled(enabled: Boolean) {
        context.madarDataStore.edit { prefs ->
            prefs[Keys.PUSH_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setFcmToken(token: String) {
        context.madarDataStore.edit { prefs ->
            prefs[Keys.FCM_TOKEN] = token
        }
    }

    suspend fun clearAllUserData() {
        context.madarDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
