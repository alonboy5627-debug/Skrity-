package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Skrity Brand Palette — Smart Aurora (Radiant Rose Pink + Airy Light Sky Blue)

val SkrityPink = Color(0xFFEC4082)
val SkrityPinkBright = Color(0xFFFF7BB4)
val SkrityPinkDeep = Color(0xFFB51E5B)
val SkrityPinkSoft = Color(0xFFFFE4F0)
val SkrityPinkContainerDark = Color(0xFF521633)

val SkritySkyBlue = Color(0xFF38A5F5)
val SkritySkyBlueBright = Color(0xFF7FD0FF)
val SkritySkyBlueDeep = Color(0xFF0D62A6)
val SkritySkyBlueSoft = Color(0xFFE0F3FF)
val SkritySkyBlueContainerDark = Color(0xFF0F3554)

val SkrityPeriwinkle = Color(0xFF7C6CF6)
val SkrityPeriwinkleSoft = Color(0xFFECE9FF)

val SkrityAqua = Color(0xFF26B8D8)

// Reusable Brand Gradients (Pink -> Periwinkle -> Light Sky Blue)
val SkrityBrandGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFFEC4082),
        Color(0xFF8C72F8),
        Color(0xFF4CB9FF),
    )
)

val SkrityDuoGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFFF04E98),
        Color(0xFF56C1FF),
    )
)

val SkritySoftGlowGradient = Brush.linearGradient(
    colors = listOf(
        Color(0x33EC4082),
        Color(0x3356C1FF),
    )
)

// Light Theme Surfaces (Clean Pearl-Blush with Soft Cool Undertone)
val LightBackground = Color(0xFFFBF8FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF2EEF8)
val LightSurfaceContainerHigh = Color(0xFFE9E4F4)
val LightOutline = Color(0xFFD0C9DF)
val LightOutlineVariant = Color(0xFFE6E0F0)
val LightOnSurface = Color(0xFF16162B)
val LightOnSurfaceVariant = Color(0xFF5C5873)

// Dark Theme Surfaces (Deep Midnight Aurora Navy)
val DarkBackground = Color(0xFF0B0E1D)
val DarkSurface = Color(0xFF12162A)
val DarkSurfaceVariant = Color(0xFF1C223D)
val DarkSurfaceContainerHigh = Color(0xFF252D4F)
val DarkOutline = Color(0xFF3A446E)
val DarkOutlineVariant = Color(0xFF252C4C)
val DarkOnSurface = Color(0xFFF6F3FA)
val DarkOnSurfaceVariant = Color(0xFFA9A9C9)

val ErrorLight = Color(0xFFBA1A3A)
val ErrorContainerLight = Color(0xFFFFD9DF)
val ErrorDark = Color(0xFFFFB2BE)
val ErrorContainerDark = Color(0xFF8F0D2B)

val SkrityAccentChoices = listOf(
    "#EC4082", // Rose Pink
    "#38A5F5", // Light Sky Blue
    "#7C6CF6", // Soft Periwinkle
    "#F06292", // Sakura Pink
    "#26B8D8", // Ice Aqua
    "#B845A8", // Berry Orchid
)
