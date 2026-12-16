package com.example.notifications

import com.example.data.PreferencesRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MadarMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val prefs = PreferencesRepository(applicationContext)
        serviceScope.launch {
            prefs.setFcmToken(token)
            val state = prefs.userState.first()
            GlobalNotificationManager.syncGlobalFcmSubscriptions(
                enabled = state.pushNotificationsEnabled,
                language = state.language,
                preferredTopics = state.preferredTopics
            )
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Madar Global Pulse"
        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: return

        val channelId = if (remoteMessage.data["type"] == "recommendation") {
            GlobalNotificationManager.CHANNEL_SMART_RECOMMENDATIONS
        } else {
            GlobalNotificationManager.CHANNEL_GLOBAL_BROADCAST
        }

        GlobalNotificationManager.postNotification(
            context = applicationContext,
            channelId = channelId,
            title = title,
            body = body
        )
    }
}
