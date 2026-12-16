# Project-specific R8 / ProGuard optimization rules for Madar release archives

# Preserve line numbers for readable crash stack traces without leaking file paths
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin Serialization / Coroutines / Flow
-keepclassmembers class kotlinx.coroutines.android.** { *; }
-dontwarn kotlinx.coroutines.**

# Moshi & Retrofit social API DTOs
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keep @com.squareup.moshi.JsonClass class * { *; }
-keepclassmembers class com.example.social.** {
    @com.squareup.moshi.Json <fields>;
    <init>(...);
}
-keep interface com.example.social.MetaGraphApiService { *; }
-keep interface com.example.social.XApiV2Service { *; }
-keep interface com.example.social.TikTokOpenApiService { *; }
-dontwarn retrofit2.**
-dontwarn okhttp3.**

# Room local publish queue database
-keep class com.example.social.queue.** { *; }

# Firebase, Notifications & Trending Content DTOs
-keepclassmembers class com.example.data.** { *; }
-keep class com.example.notifications.** { *; }
-keep class com.example.trends.** { *; }
-keep interface com.example.trends.DevToTrendingApiService { *; }
-keep interface com.example.trends.HackerNewsApiService { *; }
-dontwarn com.google.firebase.**

# Official Facebook & TikTok Open SDKs + AndroidX Custom Tabs
-keep class com.facebook.** { *; }
-keepclassmembers class com.facebook.** { *; }
-keepnames class com.facebook.**
-dontwarn com.facebook.**
-keep class androidx.browser.customtabs.** { *; }
-dontwarn androidx.browser.**
-keep class com.tiktok.open.sdk.** { *; }
-dontwarn com.tiktok.open.sdk.**
