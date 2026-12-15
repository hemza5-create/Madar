package com.example.model

import androidx.annotation.FontRes
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.R

enum class FontStyleCategory(val labelAr: String, val labelEn: String) {
    ALL("الكل", "All Styles"),
    MODERN("عصري وهندسي", "Modern Sans"),
    CLASSIC("كلاسيكي وتحريري", "Classic Serif"),
    KUFI("كوفي وزخرفي", "Kufi & Display"),
    ARTISTIC("فني وإبداعي", "Artistic"),
    TECH("تقني ورقمي", "Tech & Mono");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

data class StudioFontSpec(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val styleCategory: FontStyleCategory,
    val descriptionAr: String,
    val descriptionEn: String,
    @FontRes val fontRes: Int,
    val supportsArabic: Boolean = true
) {
    val fontFamily: FontFamily by lazy {
        FontFamily(
            Font(fontRes, FontWeight.Normal),
            Font(fontRes, FontWeight.Medium),
            Font(fontRes, FontWeight.SemiBold),
            Font(fontRes, FontWeight.Bold)
        )
    }

    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
    fun description(isArabic: Boolean): String = if (isArabic) descriptionAr else descriptionEn
}

object FontLibrary {

    val fonts: List<StudioFontSpec> = listOf(
        StudioFontSpec(
            id = "cairo",
            nameAr = "كايرو الهندسي",
            nameEn = "Cairo Geometric",
            styleCategory = FontStyleCategory.MODERN,
            descriptionAr = "خط هندسي متوازن للعناوين والمحتوى العالمي الثنائي اللغة",
            descriptionEn = "Balanced geometric sans ideal for bilingual headlines",
            fontRes = R.font.cairo
        ),
        StudioFontSpec(
            id = "amiri",
            nameAr = "أميري النسخي",
            nameEn = "Amiri Naskh",
            styleCategory = FontStyleCategory.CLASSIC,
            descriptionAr = "طراز نسخي كلاسيكي رفيع يناسب القصص الثقافية والمقالات الأدبية",
            descriptionEn = "Refined classical Naskh calligraphy for cultural storytelling",
            fontRes = R.font.amiri
        ),
        StudioFontSpec(
            id = "reem_kufi",
            nameAr = "ريم كوفي",
            nameEn = "Reem Kufi",
            styleCategory = FontStyleCategory.KUFI,
            descriptionAr = "خط كوفي حديث جريء مثالي لأغلفة الفيديو والملصقات البصرية",
            descriptionEn = "Bold contemporary Kufi display for video covers & posters",
            fontRes = R.font.reem_kufi
        ),
        StudioFontSpec(
            id = "tajawal",
            nameAr = "تجوّل العصري",
            nameEn = "Tajawal Clean",
            styleCategory = FontStyleCategory.MODERN,
            descriptionAr = "خط ناعم عالي الوضوح للشرح السريع والتفاعل على تيك توك وإنستجرام",
            descriptionEn = "Crisp, friendly sans tailored for TikTok & Instagram captions",
            fontRes = R.font.tajawal
        ),
        StudioFontSpec(
            id = "readex_pro",
            nameAr = "ريدكس برو",
            nameEn = "Readex Pro",
            styleCategory = FontStyleCategory.TECH,
            descriptionAr = "خط تحريري مصمم للشاشات عالية الدقة والإحصاءات العالمية",
            descriptionEn = "Precision editorial UI font built for clarity on high-DPI screens",
            fontRes = R.font.readex_pro
        ),
        StudioFontSpec(
            id = "marhey",
            nameAr = "مرحي الفني",
            nameEn = "Marhey Artistic",
            styleCategory = FontStyleCategory.ARTISTIC,
            descriptionAr = "طراز إبداعي مرح يضفي طابعًا حيويًا على القصص والمنشورات الشبابية",
            descriptionEn = "Expressive hand-crafted display style for vibrant social posts",
            fontRes = R.font.marhey
        ),
        StudioFontSpec(
            id = "playfair_display",
            nameAr = "بلاي فير الكلاسيكي",
            nameEn = "Playfair Display",
            styleCategory = FontStyleCategory.CLASSIC,
            descriptionAr = "خط مجلات عالمي عالي التباين للعناوين الإنجليزية والفرنسية الفاخرة",
            descriptionEn = "High-contrast editorial serif for global magazine headlines",
            fontRes = R.font.playfair_display,
            supportsArabic = false
        ),
        StudioFontSpec(
            id = "plus_jakarta_sans",
            nameAr = "جاكرتا العالمي",
            nameEn = "Plus Jakarta Sans",
            styleCategory = FontStyleCategory.MODERN,
            descriptionAr = "خط لاتيني معاصر فائق الأناقة للوسوم والمحتوى الدولي",
            descriptionEn = "Sleek international sans for tags, badges, and global copy",
            fontRes = R.font.plus_jakarta_sans,
            supportsArabic = false
        ),
        StudioFontSpec(
            id = "jetbrains_mono",
            nameAr = "جيت برينز الرقمي",
            nameEn = "JetBrains Mono",
            styleCategory = FontStyleCategory.TECH,
            descriptionAr = "خط تقني أحادي العرض مثالي لبيانات الدقة ومؤشرات الفيديو",
            descriptionEn = "Technical monospace font for resolution specs & creator tags",
            fontRes = R.font.jetbrains_mono,
            supportsArabic = false
        )
    )

    fun findById(id: String): StudioFontSpec =
        fonts.firstOrNull { it.id == id } ?: fonts.first()
}
