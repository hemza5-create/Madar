package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.GlobalLanguage
import com.example.model.TopicCategory
import com.google.firebase.Firebase
import com.google.firebase.messaging.messaging
import java.util.concurrent.atomic.AtomicInteger

object GlobalNotificationManager {
    private const val TAG = "GlobalNotifications"
    const val CHANNEL_GLOBAL_BROADCAST = "madar_global_broadcast"
    const val CHANNEL_SMART_RECOMMENDATIONS = "madar_smart_recommendations"
    const val TOPIC_GLOBAL_ALL = "madar_global_all"

    private val notificationIds = AtomicInteger(2000)

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val broadcastChannel = NotificationChannel(
            CHANNEL_GLOBAL_BROADCAST,
            "Madar Global Broadcasts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant alerts when trending stories and posts are published worldwide"
            enableVibration(true)
        }

        val recommendationChannel = NotificationChannel(
            CHANNEL_SMART_RECOMMENDATIONS,
            "Smart Interest Recommendations",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Personalized trending topics matched to your selected interests"
        }

        manager.createNotificationChannel(broadcastChannel)
        manager.createNotificationChannel(recommendationChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val managerEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!managerEnabled) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun syncGlobalFcmSubscriptions(
        enabled: Boolean,
        language: GlobalLanguage,
        preferredTopics: Set<TopicCategory>
    ) {
        runCatching {
            val messaging = Firebase.messaging
            if (enabled) {
                messaging.subscribeToTopic(TOPIC_GLOBAL_ALL)
                messaging.subscribeToTopic("madar_lang_${language.code}")
                TopicCategory.entries.filter { it != TopicCategory.ALL }.forEach { category ->
                    val topicName = "madar_interest_${category.name.lowercase()}"
                    if (category in preferredTopics || preferredTopics.isEmpty()) {
                        messaging.subscribeToTopic(topicName)
                    } else {
                        messaging.unsubscribeFromTopic(topicName)
                    }
                }
            } else {
                messaging.unsubscribeFromTopic(TOPIC_GLOBAL_ALL)
                messaging.unsubscribeFromTopic("madar_lang_${language.code}")
            }
        }.onFailure { err ->
            Log.w(TAG, "FCM topic sync skipped: ${err.message}")
        }
    }

    fun requestFcmToken(onToken: (String) -> Unit) {
        runCatching {
            Firebase.messaging.token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    onToken(token)
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "FCM token lookup skipped: ${err.message}")
        }
    }

    fun notifyGlobalPublishDispatched(
        context: Context,
        topicTitle: String,
        platformCount: Int,
        language: GlobalLanguage
    ): Boolean {
        val isRtl = language == GlobalLanguage.ARABIC || language == GlobalLanguage.PERSIAN
        val title = if (isRtl) {
            "🌍 بث عالمي فوري من Madar"
        } else {
            "🌍 Madar Global Auto-Publish Live"
        }
        val body = if (isRtl) {
            "تم إرسال «$topicTitle» عبر $platformCount منصات لجمهور عالمي واسع."
        } else {
            "Dispatched \"$topicTitle\" across $platformCount platforms for worldwide reach."
        }
        return postNotification(
            context = context,
            channelId = CHANNEL_GLOBAL_BROADCAST,
            title = title,
            body = body
        )
    }

    fun notifySmartRecommendationMatch(
        context: Context,
        headline: String,
        matchPercent: Int,
        language: GlobalLanguage
    ): Boolean {
        val isRtl = language == GlobalLanguage.ARABIC || language == GlobalLanguage.PERSIAN
        val title = if (isRtl) {
            "✨ محتوى رائج يطابق اهتماماتك ($matchPercent%)"
        } else {
            "✨ Trending Match for Your Interests ($matchPercent%)"
        }
        return postNotification(
            context = context,
            channelId = CHANNEL_SMART_RECOMMENDATIONS,
            title = title,
            body = headline
        )
    }

    fun postNotification(
        context: Context,
        channelId: String,
        title: String,
        body: String
    ): Boolean {
        val appContext = context.applicationContext
        ensureNotificationChannels(appContext)
        if (!hasNotificationPermission(appContext)) {
            return false
        }

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(appContext, 0, launchIntent, pendingFlags)

        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_notification_madar)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (channelId == CHANNEL_GLOBAL_BROADCAST) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        return runCatching {
            NotificationManagerCompat.from(appContext)
                .notify(notificationIds.incrementAndGet(), builder.build())
            true
        }.getOrDefault(false)
    }
}
