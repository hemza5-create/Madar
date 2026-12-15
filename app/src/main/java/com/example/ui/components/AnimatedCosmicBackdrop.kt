package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class OrbitingAsset(
    @DrawableRes val resId: Int,
    val baseAngleDeg: Float,
    val glowColor: Color
)

private data class TwinkleStar(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val phaseOffset: Float,
    val tint: Color
)

@Composable
fun AnimatedCosmicBackdrop(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    // Lifecycle-bound monotonic clock: pauses on ON_PAUSE/ON_STOP and stays
    // completely immune to system ANIMATOR_DURATION_SCALE = 0f in Power Saving Mode.
    val elapsedClock = rememberPowerSafeAnimationClock(active = true)

    val orbitingIcons = remember {
        listOf(
            OrbitingAsset(
                resId = R.drawable.img_orbit_chat,
                baseAngleDeg = -90f,
                glowColor = Color(0xFF4ADE80)
            ),
            OrbitingAsset(
                resId = R.drawable.img_orbit_camera,
                baseAngleDeg = 30f,
                glowColor = Color(0xFFE2E8F0)
            ),
            OrbitingAsset(
                resId = R.drawable.img_orbit_video,
                baseAngleDeg = 150f,
                glowColor = Color(0xFF34D399)
            )
        )
    }

    val twinkleStars = remember {
        listOf(
            TwinkleStar(0.11f, 0.14f, 1.8f, 0.1f, Color(0xFFE0F2FE)),
            TwinkleStar(0.24f, 0.09f, 1.3f, 0.4f, Color(0xFFFDE68A)),
            TwinkleStar(0.41f, 0.19f, 2.0f, 0.7f, Color(0xFFBAE6FD)),
            TwinkleStar(0.67f, 0.12f, 1.6f, 0.2f, Color(0xFFFFFFFF)),
            TwinkleStar(0.84f, 0.17f, 2.1f, 0.85f, Color(0xFF93C5FD)),
            TwinkleStar(0.91f, 0.31f, 1.4f, 0.55f, Color(0xFFFDE68A)),
            TwinkleStar(0.08f, 0.36f, 1.7f, 0.3f, Color(0xFFFFFFFF)),
            TwinkleStar(0.17f, 0.58f, 1.5f, 0.65f, Color(0xFFBAE6FD)),
            TwinkleStar(0.86f, 0.54f, 1.9f, 0.15f, Color(0xFFE0F2FE)),
            TwinkleStar(0.14f, 0.79f, 2.0f, 0.5f, Color(0xFFFDE68A)),
            TwinkleStar(0.37f, 0.88f, 1.4f, 0.9f, Color(0xFFFFFFFF)),
            TwinkleStar(0.74f, 0.83f, 1.8f, 0.35f, Color(0xFFBAE6FD)),
            TwinkleStar(0.90f, 0.76f, 1.5f, 0.75f, Color(0xFFFFFFFF)),
            TwinkleStar(0.55f, 0.07f, 1.6f, 0.6f, Color(0xFF93C5FD))
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF020913))
    ) {
        val density = LocalDensity.current
        val minSide = minOf(maxWidth, maxHeight)
        val maxSide = maxOf(maxWidth, maxHeight)

        // Oversized square so rotating galaxy covers corners in any aspect ratio (portrait/tablet)
        val galaxySquareSize: Dp = maxSide * 1.52f
        val earthSize: Dp = (minSide * 0.47f).coerceIn(150.dp, 320.dp)
        val orbitRadiusDp: Dp = (minSide * 0.36f).coerceIn(112.dp, 248.dp)
        val iconSize: Dp = (minSide * 0.125f).coerceIn(42.dp, 68.dp)
        val centerYFraction = 0.46f

        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val centerX = widthPx * 0.5f
        val centerY = heightPx * centerYFraction
        val orbitRadiusPx = with(density) { orbitRadiusDp.toPx() }
        val earthRadiusPx = with(density) { (earthSize * 0.5f).toPx() }
        val iconHalfPx = with(density) { (iconSize * 0.5f).toPx() }

        // Layer 1: Hardware-accelerated rotating Milky Way starfield (read state inside graphicsLayer only)
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_madar_galaxy),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .requiredSize(galaxySquareSize)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        rotationZ = (elapsedClock.floatValue * (360f / 110f)) % 360f
                    }
            )
        }

        // Layer 2: Procedural twinkling stars, Earth atmospheric aura, & circular orbit rings
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Auto
                }
        ) {
            val seconds = elapsedClock.floatValue
            val orbitAngle = (seconds * (360f / 24f)) % 360f
            val twinklePhase = 0.5f + 0.5f * sin((seconds / 4.2f) * 2f * PI).toFloat()

            // Twinkling cosmic stars
            twinkleStars.forEach { star ->
                val wave = 0.5f + 0.5f * sin(((seconds / 4.2f) + star.phaseOffset) * 2f * PI).toFloat()
                val alpha = 0.32f + 0.65f * wave
                val pos = Offset(size.width * star.xFraction, size.height * star.yFraction)
                val r = star.radiusDp.dp.toPx()
                drawCircle(
                    color = star.tint.copy(alpha = alpha * 0.35f),
                    radius = r * 2.4f,
                    center = pos
                )
                drawCircle(
                    color = star.tint.copy(alpha = alpha),
                    radius = r,
                    center = pos
                )
            }

            val orbitCenter = Offset(centerX, centerY)

            // Soft radial atmosphere glow behind Earth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.36f + 0.08f * twinklePhase),
                        Color(0xFF1D4ED8).copy(alpha = 0.15f),
                        Color.Transparent
                    ),
                    center = orbitCenter,
                    radius = earthRadiusPx * 1.48f
                ),
                radius = earthRadiusPx * 1.48f,
                center = orbitCenter
            )

            // Primary circular orbit path (emerald green & cosmic blue gradient)
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.44f),
                        Color(0xFF4ADE80).copy(alpha = 0.34f),
                        Color(0xFF60A5FA).copy(alpha = 0.48f),
                        Color(0xFF38BDF8).copy(alpha = 0.44f)
                    ),
                    center = orbitCenter
                ),
                radius = orbitRadiusPx,
                center = orbitCenter,
                style = Stroke(
                    width = 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        intervals = floatArrayOf(12f, 10f),
                        phase = -orbitAngle * 1.4f
                    )
                )
            )

            // Subtle outer orbital echo ring
            drawCircle(
                color = Color(0xFF93C5FD).copy(alpha = 0.14f),
                radius = orbitRadiusPx * 1.07f,
                center = orbitCenter,
                style = Stroke(width = 1.dp.toPx())
            )

            // Small glowing satellite beacons orbiting along the circular ring
            for (i in 0 until 3) {
                val satRad = ((orbitAngle + 60f + i * 120f) * PI / 180.0)
                val sx = orbitCenter.x + (cos(satRad) * orbitRadiusPx).toFloat()
                val sy = orbitCenter.y + (sin(satRad) * orbitRadiusPx).toFloat()
                val satPos = Offset(sx, sy)
                drawCircle(
                    color = Color(0xFF4ADE80).copy(alpha = 0.34f),
                    radius = 7.dp.toPx(),
                    center = satPos
                )
                drawCircle(
                    color = Color(0xFFE0F2FE).copy(alpha = 0.92f),
                    radius = 2.6.dp.toPx(),
                    center = satPos
                )
            }
        }

        // Layer 3: Hardware-accelerated rotating Earth globe centered in orbit + 3D shading
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .graphicsLayer {
                    translationX = centerX - earthRadiusPx
                    translationY = centerY - earthRadiusPx
                }
                .size(earthSize)
                .clip(CircleShape)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_earth_globe),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        rotationZ = (elapsedClock.floatValue * (360f / 48f)) % 360f
                    }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFBAE6FD).copy(alpha = 0.08f),
                                Color.Transparent,
                                Color(0xFF020617).copy(alpha = 0.32f)
                            ),
                            center = Offset(earthRadiusPx * 0.65f, earthRadiusPx * 0.55f),
                            radius = earthRadiusPx * 1.45f
                        )
                    )
            )
        }

        // Layer 4: Icons revolving in a smooth GPU-accelerated circular orbit around Earth
        orbitingIcons.forEachIndexed { index, asset ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(iconSize)
                    .graphicsLayer {
                        val orbitAngle = (elapsedClock.floatValue * (360f / 24f)) % 360f
                        val currentDeg = asset.baseAngleDeg + orbitAngle
                        val rad = currentDeg * (PI / 180.0)
                        val iconCenterX = centerX + (cos(rad) * orbitRadiusPx).toFloat()
                        val iconCenterY = centerY + (sin(rad) * orbitRadiusPx).toFloat()
                        translationX = iconCenterX - iconHalfPx
                        translationY = iconCenterY - iconHalfPx
                        rotationZ = sin(((orbitAngle + index * 120f) * PI / 180.0)).toFloat() * 5f
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    asset.glowColor.copy(alpha = 0.36f),
                                    Color.Transparent
                                )
                            ),
                            shape = CircleShape
                        )
                )
                Image(
                    painter = painterResource(id = asset.resId),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(0.86f)
                )
            }
        }

        // Layer 5: Anchored golden "Madar" wordmark beneath the circular orbit
        val wordmarkY = centerY + orbitRadiusPx + with(density) { 42.dp.toPx() }
        if (wordmarkY < heightPx - with(density) { 90.dp.toPx() }) {
            Image(
                painter = painterResource(id = R.drawable.img_madar_wordmark),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .width((minSide * 0.54f).coerceIn(170.dp, 280.dp))
                    .graphicsLayer {
                        translationY = wordmarkY
                        val twinklePhase = 0.5f + 0.5f * sin((elapsedClock.floatValue / 4.2f) * 2f * PI).toFloat()
                        alpha = 0.80f + 0.14f * twinklePhase
                    }
            )
        }

        // Layer 6: Ultra-light adaptive scrim so cosmos shines clearly behind transparent glass frames
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Color(0xFF020913).copy(alpha = if (isDark) 0.10f else 0.03f)
                )
        )
    }
}
