package com.tharun.mymusic.core.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Liquid Glass + Spotify Dark Theme Colors
val CharcoalDark = Color(0xFF0B0D10)
val CharcoalSurface = Color(0xFF14171D)
val CharcoalSurfaceVariant = Color(0xFF1F242D)
val CharcoalCard = Color(0xFF1A1E26)
val CharcoalBorder = Color(0xFF2D3440)

val AccentPrimary = Color(0xFF1DB954)      // Spotify / Liquid Emerald
val AccentSecondary = Color(0xFF1ED760)    // Bright Emerald Highlight
val AccentTertiary = Color(0xFF0F6B4E)     // Deep Teal-Emerald
val AccentCyan = Color(0xFF38EFD0)         // Liquid Glass Aqua
val AccentGreen = Color(0xFF1DB954)

val TextPrimaryDark = Color(0xFFFFFFFF)
val TextSecondaryDark = Color(0xFFB8C0CC)
val TextMutedDark = Color(0xFF7D8694)

// Light Theme Colors (Optional Setting)
val LightBackground = Color(0xFFF8F9FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F3F5)
val LightCard = Color(0xFFFFFFFF)
val LightBorder = Color(0xFFE4E7EB)

val TextPrimaryLight = Color(0xFF18181B)
val TextSecondaryLight = Color(0xFF52525B)
val TextMutedLight = Color(0xFFA1A1AA)

// Brand & Liquid Glass Gradients (pre-allocated for zero per-frame allocation)
val PrimaryGradient = Brush.horizontalGradient(
    colors = listOf(AccentPrimary, AccentSecondary)
)

val GlowGradient = Brush.radialGradient(
    colors = listOf(AccentPrimary.copy(alpha = 0.28f), Color.Transparent)
)

val GlassSurfaceGradient = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFFFFFFF).copy(alpha = 0.11f),
        Color(0xFFFFFFFF).copy(alpha = 0.04f)
    )
)

val LiquidGlassFillDark = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF2B323D).copy(alpha = 0.72f),
        Color(0xFF161A21).copy(alpha = 0.86f)
    )
)

val LiquidGlassFillLight = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFFFFFFF).copy(alpha = 0.88f),
        Color(0xFFF1F5F9).copy(alpha = 0.78f)
    )
)

val LiquidGlassBorderDark = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.26f),
        Color.White.copy(alpha = 0.08f),
        Color.White.copy(alpha = 0.03f)
    )
)

val LiquidGlassBorderLight = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.90f),
        Color(0xFFCBD5E1).copy(alpha = 0.55f)
    )
)

val LiquidGlassActiveFill = Brush.horizontalGradient(
    colors = listOf(
        AccentPrimary.copy(alpha = 0.20f),
        AccentCyan.copy(alpha = 0.08f)
    )
)

val LiquidGlassActiveBorder = Brush.linearGradient(
    colors = listOf(
        AccentPrimary.copy(alpha = 0.60f),
        AccentCyan.copy(alpha = 0.28f)
    )
)

val LiquidGlassChromeFillDark = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF232933).copy(alpha = 0.92f),
        Color(0xFF12151B).copy(alpha = 0.96f)
    )
)

val LiquidGlassChromeFillLight = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFFFFFFF).copy(alpha = 0.94f),
        Color(0xFFF3F5F8).copy(alpha = 0.96f)
    )
)

val LiquidAmbientBackdropDark = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF143528),
        Color(0xFF0E1820),
        CharcoalDark
    )
)

val LiquidAmbientBackdropLight = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFDFF7E9),
        Color(0xFFEAF6F8),
        LightBackground
    )
)
