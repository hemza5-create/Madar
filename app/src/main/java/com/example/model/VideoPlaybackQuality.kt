package com.example.model

enum class VideoPlaybackQuality(
    val id: String,
    val badge: String,
    val resolutionAr: String,
    val resolutionEn: String,
    val benefitAr: String,
    val benefitEn: String,
    val dataUsageMbPerMin: Float,
    val switchDelayMs: Long
) {
    AUTO(
        id = "AUTO",
        badge = "Auto",
        resolutionAr = "تلقائي (ذكي)",
        resolutionEn = "Auto (Adaptive)",
        benefitAr = "يتكيّف تلقائياً مع سرعة الإنترنت",
        benefitEn = "Adapts to your network speed",
        dataUsageMbPerMin = 6.5f,
        switchDelayMs = 180L
    ),
    UHD_4K(
        id = "UHD_4K",
        badge = "2160p 4K",
        resolutionAr = "2160p • فائقة الوضوح 4K",
        resolutionEn = "2160p • 4K Ultra HD",
        benefitAr = "أعلى دقة وتفاصيل سينمائية",
        benefitEn = "Maximum detail & cinema clarity",
        dataUsageMbPerMin = 45.0f,
        switchDelayMs = 520L
    ),
    FHD_1080(
        id = "FHD_1080",
        badge = "1080p HD",
        resolutionAr = "1080p • عالية الدقة",
        resolutionEn = "1080p • Full HD",
        benefitAr = "وضوح عالٍ لشاشات الهواتف والأجهزة",
        benefitEn = "Sharp HD for mobile & tablets",
        dataUsageMbPerMin = 18.0f,
        switchDelayMs = 300L
    ),
    HD_720(
        id = "HD_720",
        badge = "720p",
        resolutionAr = "720p • جودة قياسية متوازنة",
        resolutionEn = "720p • Standard HD",
        benefitAr = "توازن مثالي بين السرعة والوضوح",
        benefitEn = "Balanced clarity & fast load",
        dataUsageMbPerMin = 9.0f,
        switchDelayMs = 180L
    ),
    SD_480(
        id = "SD_480",
        badge = "480p",
        resolutionAr = "480p • توفير البيانات",
        resolutionEn = "480p • Data Saver",
        benefitAr = "يوفر حتى 65% من استهلاك البيانات",
        benefitEn = "Saves up to 65% mobile data",
        dataUsageMbPerMin = 4.0f,
        switchDelayMs = 110L
    ),
    LOW_360(
        id = "LOW_360",
        badge = "360p",
        resolutionAr = "360p • تشغيل فائق السرعة",
        resolutionEn = "360p • Fastest Playback",
        benefitAr = "أسرع بدء تشغيل للاتصالات الضعيفة",
        benefitEn = "Instant playback on slow networks",
        dataUsageMbPerMin = 2.0f,
        switchDelayMs = 60L
    );

    fun title(isArabic: Boolean): String = if (isArabic) resolutionAr else resolutionEn

    fun benefit(isArabic: Boolean): String = if (isArabic) benefitAr else benefitEn

    fun dataUsageLabel(isArabic: Boolean): String {
        val formatted = if (dataUsageMbPerMin % 1f == 0f) {
            dataUsageMbPerMin.toInt().toString()
        } else {
            dataUsageMbPerMin.toString()
        }
        return if (isArabic) "~$formatted م.ب/د" else "~$formatted MB/min"
    }

    fun badgeLabel(isArabic: Boolean): String = when {
        this == AUTO && isArabic -> "تلقائي"
        else -> badge
    }

    companion object {
        fun fromId(id: String?): VideoPlaybackQuality =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}
