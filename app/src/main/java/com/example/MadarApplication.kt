package com.example

import android.app.Application
import com.example.social.SocialSdkDispatcher

class MadarApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SocialSdkDispatcher.initializeOfficialSdksSafely(this)
    }
}
