package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = CoralBright,
    onPrimary = Color(0xFF1F0601),
    primaryContainer = CoralDarkContainer.copy(alpha = 0.64f),
    onPrimaryContainer = Color(0xFFFFF2EF),
    secondary = TealBright,
    onSecondary = Color(0xFF00231F),
    secondaryContainer = TealDarkContainer.copy(alpha = 0.64f),
    onSecondaryContainer = Color(0xFFE6FFF9),
    tertiary = AmberGold,
    onTertiary = Color(0xFF1F1300),
    tertiaryContainer = Color(0xFF4B3200).copy(alpha = 0.68f),
    onTertiaryContainer = Color(0xFFFFF6D6),
    background = Color.Transparent,
    onBackground = IvoryText,
    surface = ObsidianSurface.copy(alpha = 0.48f),
    onSurface = IvoryText,
    surfaceVariant = ObsidianElevated.copy(alpha = 0.46f),
    onSurfaceVariant = SilverMutedText,
    outline = Color(0xFF93C5FD).copy(alpha = 0.42f)
)

private val LightColorScheme = lightColorScheme(
    primary = TerracottaCoral,
    onPrimary = Color.White,
    primaryContainer = TerracottaContainer.copy(alpha = 0.74f),
    onPrimaryContainer = Color(0xFF2B0600),
    secondary = GlobalTeal,
    onSecondary = Color.White,
    secondaryContainer = TealContainer.copy(alpha = 0.74f),
    onSecondaryContainer = Color(0xFF011F1B),
    tertiary = DeepMidnightOcean,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD6E7F8).copy(alpha = 0.74f),
    onTertiaryContainer = Color(0xFF021221),
    background = Color.Transparent,
    onBackground = IvoryText,
    surface = PureCardSurface.copy(alpha = 0.62f),
    onSurface = SlateInk,
    surfaceVariant = WarmSandSurface.copy(alpha = 0.58f),
    onSurfaceVariant = MutedInk,
    outline = Color.White.copy(alpha = 0.60f)
)

private val MadarShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MadarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MadarTypography,
        shapes = MadarShapes,
        content = content
    )
}
