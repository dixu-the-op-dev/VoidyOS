package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val XosDarkColorScheme = darkColorScheme(
    primary = XosCyan,
    onPrimary = Color.Black,
    primaryContainer = XosBlue,
    onPrimaryContainer = Color.White,
    secondary = XosViolet,
    onSecondary = Color.White,
    tertiary = XosGreen,
    onTertiary = Color.Black,
    background = Color(0xFF0A0C12),
    onBackground = Color.White,
    surface = Color(0xFF121622),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E2433),
    onSurfaceVariant = Color(0xFFE2E4EC),
    outline = Color(0x33FFFFFF)
)

private val XosLightColorScheme = lightColorScheme(
    primary = XosBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF001A41),
    secondary = XosCyan,
    onSecondary = Color.Black,
    tertiary = XosOrange,
    onTertiary = Color.White,
    background = Color(0xFFF7F9FC),
    onBackground = Color(0xFF1A1C20),
    surface = Color.White,
    onSurface = Color(0xFF1A1C20),
    surfaceVariant = Color(0xFFE8EEF8),
    onSurfaceVariant = Color(0xFF424752),
    outline = Color(0x1F000000)
)

@Composable
fun XOSTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> XosDarkColorScheme
        else -> XosLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    XOSTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, content = content)
}
