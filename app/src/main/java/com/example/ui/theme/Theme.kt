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

private val LightColorScheme = lightColorScheme(
    primary = AfghanNavy,
    onPrimary = PaperWhite,
    primaryContainer = AfghanNavyLight,
    onPrimaryContainer = AfghanNavyDark,
    secondary = AfghanCrimson,
    onSecondary = PaperWhite,
    secondaryContainer = AfghanCrimsonSoft,
    onSecondaryContainer = AfghanCrimsonDark,
    tertiary = AfghanNavyMedium,
    onTertiary = PaperWhite,
    background = PaperWhite,
    onBackground = InkPrimary,
    surface = PaperWhite,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = PaperBorder,
    outlineVariant = PaperBorder,
    error = AfghanCrimson,
    onError = PaperWhite,
    errorContainer = AfghanCrimsonSoft,
    onErrorContainer = AfghanCrimsonDark
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9EC5FE),
    onPrimary = AfghanNavyDark,
    primaryContainer = DarkSurfaceVariant,
    onPrimaryContainer = DarkTextPrimary,
    secondary = DarkCrimson,
    onSecondary = AfghanNavyDark,
    secondaryContainer = Color(0xFF4C111E),
    onSecondaryContainer = Color(0xFFFFD8DE),
    tertiary = Color(0xFFB8D0F0),
    onTertiary = AfghanNavyDark,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = DarkCrimson,
    onError = AfghanNavyDark
)

val AfghanNewsShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

@Composable
fun AfghanNewsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AfghanNewsShapes,
        content = content
    )
}
