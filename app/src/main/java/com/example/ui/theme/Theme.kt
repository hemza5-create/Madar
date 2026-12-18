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

private val DarkVaultColorScheme = darkColorScheme(
    primary = DarkVaultPrimary,
    onPrimary = Color(0xFF042215),
    primaryContainer = DarkVaultPrimaryContainer,
    onPrimaryContainer = Color(0xFFC4FFE5),
    secondary = DarkVaultSecondary,
    onSecondary = Color(0xFF03202D),
    secondaryContainer = DarkVaultSecondaryContainer,
    onSecondaryContainer = Color(0xFFD6F3FF),
    tertiary = DarkVaultTertiary,
    onTertiary = Color(0xFF281B00),
    tertiaryContainer = DarkVaultTertiaryContainer,
    onTertiaryContainer = Color(0xFFFFEEB8),
    error = DarkVaultError,
    onError = Color(0xFF31070A),
    errorContainer = DarkVaultErrorContainer,
    onErrorContainer = Color(0xFFFFD8D6),
    background = DarkVaultBackground,
    onBackground = DarkVaultInk,
    surface = DarkVaultSurface,
    onSurface = DarkVaultInk,
    surfaceVariant = DarkVaultSurfaceElevated,
    onSurfaceVariant = DarkVaultMutedInk,
    outline = DarkVaultHairline,
    outlineVariant = DarkVaultHairline.copy(alpha = 0.55f)
)

private val LightVaultColorScheme = lightColorScheme(
    primary = LightVaultPrimary,
    onPrimary = Color.White,
    primaryContainer = LightVaultPrimaryContainer,
    onPrimaryContainer = Color(0xFF042A1B),
    secondary = LightVaultSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightVaultSecondaryContainer,
    onSecondaryContainer = Color(0xFF052432),
    tertiary = LightVaultTertiary,
    onTertiary = Color.White,
    tertiaryContainer = LightVaultTertiaryContainer,
    onTertiaryContainer = Color(0xFF2D1900),
    error = LightVaultError,
    onError = Color.White,
    errorContainer = LightVaultErrorContainer,
    onErrorContainer = Color(0xFF4F0E0A),
    background = LightVaultBackground,
    onBackground = LightVaultInk,
    surface = LightVaultSurface,
    onSurface = LightVaultInk,
    surfaceVariant = LightVaultSurfaceElevated,
    onSurfaceVariant = LightVaultMutedInk,
    outline = LightVaultHairline,
    outlineVariant = LightVaultHairline.copy(alpha = 0.65f)
)

private val VaultShapes = Shapes(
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
    val colorScheme = if (darkTheme) DarkVaultColorScheme else LightVaultColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MadarTypography,
        shapes = VaultShapes,
        content = content
    )
}
