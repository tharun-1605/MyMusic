package com.tharun.mymusic.core.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Spotify-inspired Dark Theme Colors
val CharcoalDark = Color(0xFF121212)
val CharcoalSurface = Color(0xFF181818)
val CharcoalSurfaceVariant = Color(0xFF282828)
val CharcoalCard = Color(0xFF242424)
val CharcoalBorder = Color(0xFF333333)

val AccentPrimary = Color(0xFF1DB954)      // Spotify Green
val AccentSecondary = Color(0xFF1ED760)    // Spotify Bright Green
val AccentTertiary = Color(0xFF14833B)     // Deep Spotify Green
val AccentCyan = Color(0xFF2EBD85)         // Emerald Accent
val AccentGreen = Color(0xFF1DB954)

val TextPrimaryDark = Color(0xFFFFFFFF)
val TextSecondaryDark = Color(0xFFB3B3B3)
val TextMutedDark = Color(0xFF7F7F7F)

// Light Theme Colors (Optional Setting)
val LightBackground = Color(0xFFF8F9FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F3F5)
val LightCard = Color(0xFFFFFFFF)
val LightBorder = Color(0xFFE4E7EB)

val TextPrimaryLight = Color(0xFF18181B)
val TextSecondaryLight = Color(0xFF52525B)
val TextMutedLight = Color(0xFFA1A1AA)

// Brand Gradients
val PrimaryGradient = Brush.horizontalGradient(
    colors = listOf(AccentPrimary, AccentSecondary)
)

val GlowGradient = Brush.radialGradient(
    colors = listOf(AccentPrimary.copy(alpha = 0.30f), Color.Transparent)
)

val GlassSurfaceGradient = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF2A2A2A).copy(alpha = 0.92f),
        Color(0xFF181818).copy(alpha = 0.96f)
    )
)
