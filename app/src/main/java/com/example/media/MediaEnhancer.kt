package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.DrawableRes
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.model.FontLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

enum class StudioMediaKind {
    PHOTO,
    VIDEO
}

enum class VideoUpscaleTarget(
    val label: String,
    val widthPx: Int,
    val heightPx: Int,
    val fpsLabel: String
) {
    FHD_1080P("1080p Full HD", 1920, 1080, "60 fps"),
    QHD_2K("2K QHD", 2560, 1440, "60 fps"),
    UHD_4K("4K Ultra HD", 3840, 2160, "60 fps")
}

data class MediaEnhancementSettings(
    val mediaKind: StudioMediaKind = StudioMediaKind.PHOTO,
    val denoiseStrength: Float = 0.28f,      // 0f..1f
    val sharpness: Float = 0.35f,            // 0f..1f
    val contrast: Float = 1.08f,             // 0.7f..1.6f
    val brightness: Float = 4f,              // -40f..40f
    val saturation: Float = 1.12f,           // 0.4f..1.8f
    val hdrBoost: Boolean = false,
    val upscaleTarget: VideoUpscaleTarget = VideoUpscaleTarget.UHD_4K,
    val audioVoiceDenoise: Boolean = true,
    val selectedFontId: String = "cairo",
    val overlayTextEnabled: Boolean = true,
    val overlayFontSizeSp: Float = 24f
)

data class MediaSourceMetadata(
    val width: Int,
    val height: Int,
    val durationMs: Long? = null
)

object MediaEnhancer {

    private const val PREVIEW_MAX_EDGE = 760

    suspend fun loadSourcePreview(
        context: Context,
        mediaKind: StudioMediaKind,
        pickedUri: Uri?,
        @DrawableRes fallbackRes: Int
    ): Pair<Bitmap?, MediaSourceMetadata> = withContext(Dispatchers.IO) {
        if (pickedUri != null) {
            if (mediaKind == StudioMediaKind.VIDEO) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, pickedUri)
                    val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1280
                    val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
                    val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                    val scaled = frame?.let { downscaleForPreview(it, PREVIEW_MAX_EDGE) }
                    return@withContext scaled to MediaSourceMetadata(w, h, dur)
                } catch (_: Exception) {
                    // Fallback to template image below
                } finally {
                    runCatching { retriever.release() }
                }
            } else {
                val decoded = runCatching {
                    context.contentResolver.openInputStream(pickedUri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }.getOrNull()
                if (decoded != null) {
                    val meta = MediaSourceMetadata(decoded.width, decoded.height, null)
                    return@withContext downscaleForPreview(decoded, PREVIEW_MAX_EDGE) to meta
                }
            }
        }

        val fallback = BitmapFactory.decodeResource(context.resources, fallbackRes)
        val meta = if (mediaKind == StudioMediaKind.VIDEO) {
            MediaSourceMetadata(1280, 720, 96_000L)
        } else {
            MediaSourceMetadata(fallback.width, fallback.height, null)
        }
        downscaleForPreview(fallback, PREVIEW_MAX_EDGE) to meta
    }

    suspend fun processPreview(
        source: Bitmap,
        settings: MediaEnhancementSettings
    ): Bitmap = withContext(Dispatchers.Default) {
        var working = source.copy(Bitmap.Config.ARGB_8888, true)

        // 1. Edge-preserving spatial denoise (noise removal)
        if (settings.denoiseStrength > 0.03f) {
            working = applyEdgePreservingDenoise(working, settings.denoiseStrength)
        }

        // 2. Detail restoration & video/photo sharpening (or upscale boost in video mode)
        val effectiveSharpness = if (settings.mediaKind == StudioMediaKind.VIDEO) {
            val upscaleBonus = when (settings.upscaleTarget) {
                VideoUpscaleTarget.FHD_1080P -> 0.12f
                VideoUpscaleTarget.QHD_2K -> 0.22f
                VideoUpscaleTarget.UHD_4K -> 0.34f
            }
            (settings.sharpness + upscaleBonus).coerceIn(0f, 1.25f)
        } else {
            settings.sharpness
        }

        if (effectiveSharpness > 0.03f) {
            working = applyUnsharpMask(working, effectiveSharpness)
        }

        // 3. Tone, HDR Dynamic Range, Contrast & Saturation
        val contrast = if (settings.hdrBoost) (settings.contrast * 1.12f).coerceAtMost(1.7f) else settings.contrast
        val saturation = if (settings.hdrBoost) (settings.saturation * 1.15f).coerceAtMost(1.9f) else settings.saturation
        val brightness = if (settings.hdrBoost) settings.brightness + 6f else settings.brightness

        applyColorEnhancement(working, contrast, brightness, saturation)
    }

    suspend fun exportEnhancedForSharing(
        context: Context,
        source: Bitmap,
        settings: MediaEnhancementSettings,
        overlayHeadline: String
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val enhanced = processPreview(source, settings)
            val targetWidth = if (settings.mediaKind == StudioMediaKind.VIDEO) {
                minOf(settings.upscaleTarget.widthPx, 1920)
            } else {
                1600
            }
            val scale = targetWidth.toFloat() / enhanced.width.coerceAtLeast(1).toFloat()
            val targetHeight = (enhanced.height * scale).roundToInt().coerceAtLeast(1)
            val upscaled = Bitmap.createScaledBitmap(enhanced, targetWidth, targetHeight, true)
                .copy(Bitmap.Config.ARGB_8888, true)

            if (settings.overlayTextEnabled && overlayHeadline.isNotBlank()) {
                drawStyledTypographyOverlay(
                    context = context,
                    bitmap = upscaled,
                    text = overlayHeadline,
                    fontId = settings.selectedFontId,
                    fontSizeSp = settings.overlayFontSizeSp
                )
            }

            val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
            val outFile = File(dir, "madar_studio_enhanced_${System.currentTimeMillis()}.png")
            // Clean previous studio exports to keep cache lean
            dir.listFiles()?.filter { it.name.startsWith("madar_studio_enhanced_") }?.forEach { it.delete() }
            FileOutputStream(outFile).use { stream ->
                upscaled.compress(Bitmap.CompressFormat.PNG, 96, stream)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    private fun downscaleForPreview(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxEdge && h <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * ratio).roundToInt().coerceAtLeast(1)
        val newH = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun applyColorEnhancement(
        src: Bitmap,
        contrast: Float,
        brightness: Float,
        saturation: Float
    ): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val satMatrix = ColorMatrix().apply { setSaturation(saturation) }
        val translate = brightness + 128f * (1f - contrast)
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        satMatrix.postConcat(contrastMatrix)
        paint.colorFilter = ColorMatrixColorFilter(satMatrix)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /**
     * Edge-preserving bilateral-inspired spatial denoise filter:
     * Smooths grainy pixels with neighbors of similar luminance while preserving sharp edges.
     */
    private fun applyEdgePreservingDenoise(src: Bitmap, strength: Float): Bitmap {
        val w = src.width
        val h = src.height
        val inPixels = IntArray(w * h)
        val outPixels = IntArray(w * h)
        src.getPixels(inPixels, 0, w, 0, 0, w, h)

        val edgeThreshold = (18f + strength * 44f).toInt()
        val blend = strength.coerceIn(0f, 1f) * 0.85f

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val idx = rowOffset + x
                if (x == 0 || x == w - 1 || y == 0 || y == h - 1) {
                    outPixels[idx] = inPixels[idx]
                    continue
                }

                val c = inPixels[idx]
                val cR = (c shr 16) and 0xFF
                val cG = (c shr 8) and 0xFF
                val cB = c and 0xFF
                val cLum = (cR * 3 + cG * 6 + cB) / 10

                var sumR = cR * 2
                var sumG = cG * 2
                var sumB = cB * 2
                var weightSum = 2

                for (dy in -1..1) {
                    val nRow = (y + dy) * w
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val n = inPixels[nRow + x + dx]
                        val nR = (n shr 16) and 0xFF
                        val nG = (n shr 8) and 0xFF
                        val nB = n and 0xFF
                        val nLum = (nR * 3 + nG * 6 + nB) / 10
                        if (abs(nLum - cLum) <= edgeThreshold) {
                            sumR += nR
                            sumG += nG
                            sumB += nB
                            weightSum++
                        }
                    }
                }

                val avgR = sumR / weightSum
                val avgG = sumG / weightSum
                val avgB = sumB / weightSum

                val finalR = (cR + (avgR - cR) * blend).roundToInt().coerceIn(0, 255)
                val finalG = (cG + (avgG - cG) * blend).roundToInt().coerceIn(0, 255)
                val finalB = (cB + (avgB - cB) * blend).roundToInt().coerceIn(0, 255)
                outPixels[idx] = (0xFF shl 24) or (finalR shl 16) or (finalG shl 8) or finalB
            }
        }

        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * 3x3 Unsharp Mask convolution for crisp detail enhancement & upscaled frame clarity.
     */
    private fun applyUnsharpMask(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        val inPixels = IntArray(w * h)
        val outPixels = IntArray(w * h)
        src.getPixels(inPixels, 0, w, 0, 0, w, h)

        val k = amount.coerceIn(0f, 1.3f) * 0.9f

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val idx = rowOffset + x
                if (x == 0 || x == w - 1 || y == 0 || y == h - 1) {
                    outPixels[idx] = inPixels[idx]
                    continue
                }

                val c = inPixels[idx]
                val top = inPixels[(y - 1) * w + x]
                val bottom = inPixels[(y + 1) * w + x]
                val left = inPixels[rowOffset + x - 1]
                val right = inPixels[rowOffset + x + 1]

                val cR = (c shr 16) and 0xFF
                val cG = (c shr 8) and 0xFF
                val cB = c and 0xFF

                val avgR = (((top shr 16) and 0xFF) + ((bottom shr 16) and 0xFF) + ((left shr 16) and 0xFF) + ((right shr 16) and 0xFF)) / 4f
                val avgG = (((top shr 8) and 0xFF) + ((bottom shr 8) and 0xFF) + ((left shr 8) and 0xFF) + ((right shr 8) and 0xFF)) / 4f
                val avgB = ((top and 0xFF) + (bottom and 0xFF) + (left and 0xFF) + (right and 0xFF)) / 4f

                val outR = (cR + (cR - avgR) * k).roundToInt().coerceIn(0, 255)
                val outG = (cG + (cG - avgG) * k).roundToInt().coerceIn(0, 255)
                val outB = (cB + (cB - avgB) * k).roundToInt().coerceIn(0, 255)

                outPixels[idx] = (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
            }
        }

        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun drawStyledTypographyOverlay(
        context: Context,
        bitmap: Bitmap,
        text: String,
        fontId: String,
        fontSizeSp: Float
    ) {
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()

        // Bottom subtle cinematic gradient for legibility
        val gradPaint = Paint().apply {
            shader = LinearGradient(
                0f, h * 0.55f, 0f, h,
                Color.TRANSPARENT, Color.argb(215, 8, 16, 26),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, h * 0.55f, w, h, gradPaint)

        val spec = FontLibrary.findById(fontId)
        val typeface = runCatching { ResourcesCompat.getFont(context, spec.fontRes) }.getOrNull()
        val scaledTextPx = (w * (fontSizeSp / 420f)).coerceIn(28f, 96f)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = scaledTextPx
            this.typeface = typeface
            setShadowLayer(8f, 0f, 3f, Color.argb(180, 0, 0, 0))
        }

        val padding = (w * 0.055f).toInt()
        val maxTextWidth = (bitmap.width - padding * 2).coerceAtLeast(100)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, textPaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .build()

        canvas.save()
        canvas.translate(padding.toFloat(), h - layout.height - padding * 0.85f)
        layout.draw(canvas)
        canvas.restore()
    }
}
