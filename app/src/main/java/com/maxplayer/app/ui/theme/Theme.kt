package com.maxplayer.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.maxplayer.app.data.AppThemeMode

val MaxGreen = Color(0xFF1DB954)
val MaxDarkBg = Color(0xFF121212)
val MaxDarkSurface = Color(0xFF1E1E1E)
val MaxDarkSurfaceVariant = Color(0xFF2A2A2A)

private val MaxDarkColorScheme = darkColorScheme(
    primary = MaxGreen,
    onPrimary = Color.Black,
    background = MaxDarkBg,
    onBackground = Color.White,
    surface = MaxDarkSurface,
    onSurface = Color.White,
    surfaceVariant = MaxDarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB3B3B3)
)

private val MaxAmoledColorScheme = darkColorScheme(
    primary = MaxGreen,
    onPrimary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF0A0A0A),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFFA8A8A8)
)

private val MaxLightColorScheme = lightColorScheme(
    primary = Color(0xFF158A3E),
    onPrimary = Color.White,
    background = Color(0xFFF7F7F7),
    onBackground = Color(0xFF121212),
    surface = Color.White,
    onSurface = Color(0xFF121212),
    surfaceVariant = Color(0xFFEAEAEA),
    onSurfaceVariant = Color(0xFF555555)
)

@Composable
fun MaxPlayerTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val colors = when (themeMode) {
        AppThemeMode.DARK -> MaxDarkColorScheme
        AppThemeMode.AMOLED -> MaxAmoledColorScheme
        AppThemeMode.LIGHT -> MaxLightColorScheme
    }
    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
