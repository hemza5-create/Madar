package com.example

import android.app.Application
import com.example.auth.AppWipeSessionCleaner
import com.example.notifications.GlobalNotificationManager
import com.example.social.SocialSdkDispatcher

class MadarApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppWipeSessionCleaner.checkSentinelOnAppStart(this)
        GlobalNotificationManager.ensureNotificationChannels(this)
        SocialSdkDispatcher.initializeOfficialSdksSafely(this)
    }
}
