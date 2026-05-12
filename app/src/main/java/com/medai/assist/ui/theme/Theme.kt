package com.medai.assist.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Primary palette – medical blue
private val primaryBlue = Color(0xFF1565C0)
private val primaryBlueDark = Color(0xFF003C8F)
private val primaryBlueLight = Color(0xFF5E92F3)
private val accentGreen = Color(0xFF4CAF50)
private val accentTeal = Color(0xFF00ACC1)
private val backgroundLight = Color(0xFFF5F7FA)
private val surfaceLight = Color.White
private val errorRed = Color(0xFFD32F2F)

private val LightColorScheme = lightColorScheme(
    primary = primaryBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBBDEFB),
    onPrimaryContainer = primaryBlueDark,
    secondary = accentTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB2EBF2),
    onSecondaryContainer = Color(0xFF006064),
    tertiary = accentGreen,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC8E6C9),
    onTertiaryContainer = Color(0xFF1B5E20),
    error = errorRed,
    onError = Color.White,
    background = backgroundLight,
    onBackground = Color(0xFF1C1B1F),
    surface = surfaceLight,
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE8EAF6),
    onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF79747E)
)

private val DarkColorScheme = darkColorScheme(
    primary = primaryBlueLight,
    onPrimary = primaryBlueDark,
    primaryContainer = primaryBlueDark,
    onPrimaryContainer = primaryBlueLight,
    secondary = Color(0xFF80DEEA),
    onSecondary = Color(0xFF00363D),
    background = Color(0xFF121212),
    onBackground = Color(0xFFE6E1E5),
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFE6E1E5)
)

@Composable
fun MedAITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MedAITypography,
        content = content
    )
}
