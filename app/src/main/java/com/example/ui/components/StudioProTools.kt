package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOff
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HdrStrong
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.MediaEnhancementSettings
import com.example.media.MediaSourceMetadata
import com.example.media.StudioMediaKind
import com.example.media.VideoUpscaleTarget
import com.example.model.FontLibrary
import com.example.model.FontStyleCategory
import com.example.model.StudioFontSpec
import kotlin.math.roundToInt

@Composable
fun BeforeAfterComparisonStage(
    sourceBitmap: Bitmap?,
    enhancedBitmap: Bitmap?,
    metadata: MediaSourceMetadata?,
    settings: MediaEnhancementSettings,
    overlayHeadline: String,
    isProcessing: Boolean,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    var splitPosition by remember { mutableFloatStateOf(0.55f) }
    val selectedFont = FontLibrary.findById(settings.selectedFontId)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(236.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF0B131C))
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    val delta = dragAmount / size.width.toFloat().coerceAtLeast(1f)
                    splitPosition = (splitPosition + delta).coerceIn(0.05f, 0.95f)
                }
            }
            .testTag("studio_before_after_stage")
    ) {
        val totalWidthPx = with(LocalDensity.current) { maxWidth.toPx() }

        // Original ("Before") on full layer underneath
        if (sourceBitmap != null) {
            Image(
                bitmap = sourceBitmap.asImageBitmap(),
                contentDescription = if (isArabic) "قبل المعالجة" else "Original before enhancement",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Enhanced ("After") clipped to left side up to splitPosition
        if (enhancedBitmap != null) {
            val clipShape = GenericShape { size, _ ->
                val splitX = size.width * splitPosition
                moveTo(0f, 0f)
                lineTo(splitX, 0f)
                lineTo(splitX, size.height)
                lineTo(0f, size.height)
                close()
            }
            Image(
                bitmap = enhancedBitmap.asImageBitmap(),
                contentDescription = if (isArabic) "بعد التحسين" else "Enhanced output",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(clipShape)
            )
        }

        // Live Typography Overlay Preview using selected FontLibrary font
        if (settings.overlayTextEnabled && overlayHeadline.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xEA050D16))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = overlayHeadline,
                    style = TextStyle(
                        fontFamily = selectedFont.fontFamily,
                        fontSize = settings.overlayFontSizeSp.coerceIn(16f, 30f).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.92f),
                            offset = Offset(0f, 2f),
                            blurRadius = 10f
                        )
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Split Divider Line + Drag Handle
        val dividerX = (totalWidthPx * splitPosition).roundToInt()
        Box(
            modifier = Modifier
                .offset { IntOffset(dividerX - 1, 0) }
                .width(2.dp)
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.9f))
        )

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset((dividerX - 18).coerceAtLeast(0), 0) }
                .size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Compare,
                    contentDescription = if (isArabic) "اسحب للمقارنة" else "Drag to compare",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Top Labels: After / Before & Resolution Upscale Badge
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = if (isArabic) "بعد التحسين" else "ENHANCED",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            if (settings.mediaKind == StudioMediaKind.VIDEO && metadata != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xE806192B),
                    border = BorderStroke(1.dp, Color(0xFF5EEAD4).copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "${metadata.height}p → ${settings.upscaleTarget.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF5EEAD4),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
            ) {
                Text(
                    text = if (isArabic) "الأصل" else "ORIGINAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        if (isProcessing) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ProEnhancerControlPanel(
    settings: MediaEnhancementSettings,
    isArabic: Boolean,
    onSelectMediaKind: (StudioMediaKind) -> Unit,
    onSettingsChange: (MediaEnhancementSettings) -> Unit,
    onApplyAutoEnhance: () -> Unit,
    onApplyUltraDenoise: () -> Unit,
    onApplyCinemaHdr: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "مختبر التحسين الاحترافي" else "Pro Enhancement & Upscale Lab",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                IconButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("enhancer_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = if (isArabic) "إعادة ضبط" else "Reset",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Photo Pro vs Video Upscale Mode Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = settings.mediaKind == StudioMediaKind.PHOTO,
                    onClick = { onSelectMediaKind(StudioMediaKind.PHOTO) },
                    label = { Text(if (isArabic) "تحسين الصور Pro" else "Photo Pro", fontWeight = FontWeight.Bold) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        iconColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("studio_mode_photo")
                )
                FilterChip(
                    selected = settings.mediaKind == StudioMediaKind.VIDEO,
                    onClick = { onSelectMediaKind(StudioMediaKind.VIDEO) },
                    label = { Text(if (isArabic) "رفع دقة الفيديو 4K" else "Video 4K Upscale", fontWeight = FontWeight.Bold) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        iconColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("studio_mode_video")
                )
            }

            // Smart 1-Tap Pro Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PresetActionChip(
                    icon = Icons.Filled.AutoFixHigh,
                    label = if (isArabic) "تحسين تلقائي" else "Auto Pro",
                    onClick = onApplyAutoEnhance,
                    modifier = Modifier.testTag("preset_auto_enhance")
                )
                PresetActionChip(
                    icon = Icons.Filled.BlurOff,
                    label = if (isArabic) "إزالة تشويش فائقة" else "Ultra Denoise",
                    onClick = onApplyUltraDenoise,
                    modifier = Modifier.testTag("preset_ultra_denoise")
                )
                PresetActionChip(
                    icon = Icons.Filled.HdrStrong,
                    label = if (isArabic) "تباين HDR سينمائي" else "Cinema HDR",
                    onClick = onApplyCinemaHdr,
                    modifier = Modifier.testTag("preset_cinema_hdr")
                )
            }

            // Video Upscale Target + Audio Voice Denoise (when in Video mode)
            if (settings.mediaKind == StudioMediaKind.VIDEO) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.HighQuality,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isArabic) "رفع دقة الفيديو المستهدفة:" else "Target Video Upscale Resolution:",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VideoUpscaleTarget.entries.forEach { target ->
                                FilterChip(
                                    selected = settings.upscaleTarget == target,
                                    onClick = { onSettingsChange(settings.copy(upscaleTarget = target)) },
                                    label = { Text("${target.label} • ${target.fpsLabel}", fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        labelColor = MaterialTheme.colorScheme.onSurface,
                                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    modifier = Modifier.testTag("upscale_target_${target.name.lowercase()}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (isArabic) "إزالة ضوضاء الصوت وعزل الكلام" else "Audio Noise Removal & Voice Clarity",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = if (isArabic) "تنقية المسار الصوتي للنشر على تيك توك وريلز" else "Clears background hiss for Reels & TikTok",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.audioVoiceDenoise,
                                onCheckedChange = { onSettingsChange(settings.copy(audioVoiceDenoise = it)) },
                                modifier = Modifier.testTag("video_audio_denoise_switch")
                            )
                        }
                    }
                }
            }

            // Precision Sliders
            EnhancerSliderRow(
                label = if (isArabic) "إزالة التشويش (Denoise)" else "Noise Reduction (Denoise)",
                valueText = "${(settings.denoiseStrength * 100).roundToInt()}%",
                value = settings.denoiseStrength,
                valueRange = 0f..1f,
                onValueChange = { onSettingsChange(settings.copy(denoiseStrength = it)) },
                testTag = "slider_denoise"
            )

            EnhancerSliderRow(
                label = if (isArabic) "الحدة واستعادة التفاصيل" else "Detail & Sharpen",
                valueText = "${(settings.sharpness * 100).roundToInt()}%",
                value = settings.sharpness,
                valueRange = 0f..1f,
                onValueChange = { onSettingsChange(settings.copy(sharpness = it)) },
                testTag = "slider_sharpness"
            )

            EnhancerSliderRow(
                label = if (isArabic) "التباين والإضاءة الديناميكية" else "Dynamic Contrast",
                valueText = "${((settings.contrast - 1f) * 100).roundToInt()}%",
                value = settings.contrast,
                valueRange = 0.8f..1.5f,
                onValueChange = { onSettingsChange(settings.copy(contrast = it)) },
                testTag = "slider_contrast"
            )

            EnhancerSliderRow(
                label = if (isArabic) "حيوية وتشبع الألوان" else "Color Vibrance",
                valueText = "${(settings.saturation * 100).roundToInt()}%",
                value = settings.saturation,
                valueRange = 0.6f..1.6f,
                onValueChange = { onSettingsChange(settings.copy(saturation = it)) },
                testTag = "slider_saturation"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "تعزيز المدى الديناميكي HDR+" else "HDR+ Tone Boost",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (isArabic) "يوازن الظلال والإضاءة الساطعة تلقائيًا" else "Balances deep shadows and sunlit highlights",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.hdrBoost,
                    onCheckedChange = { onSettingsChange(settings.copy(hdrBoost = it)) },
                    modifier = Modifier.testTag("hdr_boost_switch")
                )
            }
        }
    }
}

@Composable
private fun PresetActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun EnhancerSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun FontLibraryStudioSection(
    settings: MediaEnhancementSettings,
    isArabic: Boolean,
    onSelectFont: (String) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onOpenFullFontLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeFont = FontLibrary.findById(settings.selectedFontId)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.FontDownload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "مكتبة الخطوط الشاملة" else "Studio Font Library",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                OutlinedButton(
                    onClick = onOpenFullFontLibrary,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("open_font_library_button")
                ) {
                    Text(if (isArabic) "استعراض الكل (9)" else "Browse All (9)")
                }
            }

            // Quick Horizontal Font Style Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FontLibrary.fonts.forEach { fontSpec ->
                    val selected = fontSpec.id == settings.selectedFontId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectFont(fontSpec.id) }
                            .testTag("font_quick_chip_${fontSpec.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (fontSpec.supportsArabic) "أبجد • Aa" else "Aa Bb",
                                fontFamily = fontSpec.fontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = fontSpec.displayName(isArabic),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Active Font Live Specimen Box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${activeFont.displayName(isArabic)} — ${activeFont.styleCategory.label(isArabic)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = if (isArabic) {
                            "الخط المختار: قصة بصرية تجمع ثقافات العالم • Global Stories"
                        } else {
                            "Specimen: Visual stories uniting global cultures • مدار"
                        },
                        fontFamily = activeFont.fontFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = activeFont.description(isArabic),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.TextFields,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "دمج العنوان بالخط المختار فوق الصورة" else "Render title overlay on exported media",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                Switch(
                    checked = settings.overlayTextEnabled,
                    onCheckedChange = onToggleOverlay,
                    modifier = Modifier.testTag("font_overlay_switch")
                )
            }

            if (settings.overlayTextEnabled) {
                EnhancerSliderRow(
                    label = if (isArabic) "حجم الخط على الغلاف" else "Overlay Font Size",
                    valueText = "${settings.overlayFontSizeSp.roundToInt()} sp",
                    value = settings.overlayFontSizeSp,
                    valueRange = 16f..32f,
                    onValueChange = onFontSizeChange,
                    testTag = "slider_font_size"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontLibraryPickerSheet(
    selectedFontId: String,
    isArabic: Boolean,
    onSelectFont: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedStyle by remember { mutableStateOf(FontStyleCategory.ALL) }

    val filteredFonts = remember(selectedStyle) {
        if (selectedStyle == FontStyleCategory.ALL) {
            FontLibrary.fonts
        } else {
            FontLibrary.fonts.filter { it.styleCategory == selectedStyle }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "مكتبة الخطوط متنوعة الطراز" else "Diverse Typography Library",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = if (isArabic) "اختر الطراز المناسب لفيديوهاتك وصورك قبل النشر" else "Pick the ideal typographic voice for your media",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = if (isArabic) "إغلاق" else "Close"
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FontStyleCategory.entries.forEach { category ->
                    val isCatSelected = selectedStyle == category
                    FilterChip(
                        selected = isCatSelected,
                        onClick = { selectedStyle = category },
                        label = { Text(category.label(isArabic), fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("font_category_${category.name.lowercase()}")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredFonts, key = { it.id }) { fontSpec ->
                    val isSelected = fontSpec.id == selectedFontId
                    FontLibraryItemCard(
                        fontSpec = fontSpec,
                        isSelected = isSelected,
                        isArabic = isArabic,
                        onClick = {
                            onSelectFont(fontSpec.id)
                            onDismiss()
                        }
                    )
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isArabic) "تأكيد الخط المختار" else "Done")
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun FontLibraryItemCard(
    fontSpec: StudioFontSpec,
    isSelected: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("font_sheet_item_${fontSpec.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fontSpec.displayName(isArabic),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = fontSpec.styleCategory.label(isArabic),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = if (fontSpec.supportsArabic) {
                    "نص تجريبي: نصنع محتوى يقرّب العالم • Global Reach"
                } else {
                    "Specimen: Visual Stories That Connect The World"
                },
                fontFamily = fontSpec.fontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = fontSpec.description(isArabic),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
