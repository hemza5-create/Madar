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

# Firebase & Firestore data models
-keepclassmembers class com.example.data.** { *; }
-dontwarn com.google.firebase.**

# Official Facebook & TikTok Open SDKs
-keep class com.facebook.** { *; }
-dontwarn com.facebook.**
-keep class com.tiktok.open.sdk.** { *; }
-dontwarn com.tiktok.open.sdk.**
