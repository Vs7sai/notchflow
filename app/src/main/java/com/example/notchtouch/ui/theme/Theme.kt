package com.example.notchtouch.ui.theme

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

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFD8B46A),
    onPrimary = Color(0xFF15110A),
    secondary = Color(0xFFC8B79A),
    onSecondary = Color(0xFF171410),
    tertiary = Color(0xFF9E86D9),
    background = Color(0xFF0B0D10),
    onBackground = Color(0xFFF4F0E8),
    surface = Color(0xFF181C22),
    onSurface = Color(0xFFF4F0E8),
    surfaceVariant = Color(0xFF242932),
    onSurfaceVariant = Color(0xFFA49D91),
    outline = Color(0xFF3A414B)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF7A5A16),
    onPrimary = Color.White,
    secondary = Color(0xFF6D5F4D),
    tertiary = Color(0xFF6750A4),
    background = Color(0xFFFAF7F0),
    onBackground = Color(0xFF191713),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF191713),
    surfaceVariant = Color(0xFFE9E0D2),
    onSurfaceVariant = Color(0xFF51493E),
    outline = Color(0xFF7A7166)

    /* Other default colors to override
    background = Color(0xFFFFFBFE),
    surface = Color(0xFFFFFBFE),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
    */
)

@Composable
fun NotchTouchTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
