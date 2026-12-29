package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldTint,
    onPrimaryContainer = EmeraldDark,
    secondary = TealPrimary,
    onSecondary = Color.White,
    secondaryContainer = TealTint,
    onSecondaryContainer = TealText,
    tertiary = GoldAccent,
    onTertiary = Color.White,
    tertiaryContainer = GoldPale,
    onTertiaryContainer = GoldDark,
    background = SurfaceBg,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceAlt,
    onSurfaceVariant = TextDim,
    outline = EmeraldBorder,
    outlineVariant = SlateBorder,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerBg,
    onErrorContainer = DangerDark,
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldGlow,
    onPrimary = MidnightBar,
    primaryContainer = HeroEmerald,
    onPrimaryContainer = EmeraldPale,
    secondary = EmeraldMint,
    onSecondary = MidnightBar,
    secondaryContainer = HeroTeal,
    onSecondaryContainer = TealSoft,
    tertiary = GoldLight,
    onTertiary = MidnightBar,
    tertiaryContainer = GoldDark,
    onTertiaryContainer = GoldPale,
    background = DarkBg,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextDim,
    outline = DarkBorder,
    outlineVariant = EmeraldPrimary,
    error = DangerSoft,
    onError = DangerDark,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = DangerBorder,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun ShadowVoterTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
