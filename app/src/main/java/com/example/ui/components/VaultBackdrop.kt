package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun VaultBackdrop(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val background = MaterialTheme.colorScheme.background
    val primaryGlow = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.14f else 0.08f)
    val secondaryGlow = MaterialTheme.colorScheme.secondary.copy(alpha = if (isDark) 0.10f else 0.06f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.20f else 0.30f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background)
            .drawBehind {
                // Top-right radial emerald vault glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow, background.copy(alpha = 0f)),
                        center = Offset(size.width * 0.85f, size.height * 0.12f),
                        radius = size.minDimension * 0.85f
                    ),
                    radius = size.minDimension * 0.85f,
                    center = Offset(size.width * 0.85f, size.height * 0.12f)
                )

                // Bottom-left subtle cyan atmospheric sweep
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryGlow, background.copy(alpha = 0f)),
                        center = Offset(size.width * 0.12f, size.height * 0.88f),
                        radius = size.minDimension * 0.75f
                    ),
                    radius = size.minDimension * 0.75f,
                    center = Offset(size.width * 0.12f, size.height * 0.88f)
                )

                // Architectural precision grid lines
                val step = 44.dp.toPx()
                var x = 0f
                while (x <= size.width) {
                    drawLine(
                        color = gridColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 0.75f
                    )
                    x += step
                }
                var y = 0f
                while (y <= size.height) {
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 0.75f
                    )
                    y += step
                }

                // Subtle orbital identity ring
                drawCircle(
                    color = primaryGlow,
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.88f, size.height * 0.10f),
                    style = Stroke(width = 1.5f)
                )
            }
    )
}
