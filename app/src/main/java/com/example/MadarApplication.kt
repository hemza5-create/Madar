package com.example

import android.app.Application
import com.example.notifications.GlobalNotificationManager
import com.example.social.SocialSdkDispatcher

class MadarApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        GlobalNotificationManager.ensureNotificationChannels(this)
        SocialSdkDispatcher.initializeOfficialSdksSafely(this)
    }
}
