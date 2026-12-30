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

private val SkrityLightColorScheme = lightColorScheme(
    primary = SkrityPink,
    onPrimary = Color.White,
    primaryContainer = SkrityPinkSoft,
    onPrimaryContainer = SkrityPinkDeep,
    secondary = SkritySkyBlue,
    onSecondary = Color.White,
    secondaryContainer = SkritySkyBlueSoft,
    onSecondaryContainer = SkritySkyBlueDeep,
    tertiary = SkrityPeriwinkle,
    onTertiary = Color.White,
    tertiaryContainer = SkrityPeriwinkleSoft,
    onTertiaryContainer = Color(0xFF392B9E),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFDFAFE),
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFFE0D9EC),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ErrorLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF410011),
)

private val SkrityDarkColorScheme = darkColorScheme(
    primary = SkrityPinkBright,
    onPrimary = Color(0xFF4A0322),
    primaryContainer = SkrityPinkContainerDark,
    onPrimaryContainer = Color(0xFFFFD8E8),
    secondary = SkritySkyBlueBright,
    onSecondary = Color(0xFF003252),
    secondaryContainer = SkritySkyBlueContainerDark,
    onSecondaryContainer = Color(0xFFCDEAFF),
    tertiary = Color(0xFFB9AEFF),
    onTertiary = Color(0xFF231173),
    tertiaryContainer = Color(0xFF382A94),
    onTertiaryContainer = Color(0xFFE6E1FF),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF070A16),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = Color(0xFF161B33),
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF2F3862),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ErrorDark,
    onError = Color(0xFF66001E),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD9DF),
)

val SkrityShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun SkrityTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) SkrityDarkColorScheme else SkrityLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SkrityTypography,
        shapes = SkrityShapes,
        content = content,
    )
}
