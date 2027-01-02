package com.maxplayer.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.maxplayer.app.data.AppThemeMode

val MaxGreen = Color(0xFF1DB954)
val MaxDarkBg = Color(0xFF0D0F11)
val MaxDarkSurface = Color(0xFF15181C)
val MaxDarkSurfaceVariant = Color(0xFF20242A)

private val MaxDarkColorScheme = darkColorScheme(
    primary = MaxGreen,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF143522),
    onPrimaryContainer = Color(0xFF9DF0B8),
    secondary = Color(0xFFB4BCC6),
    onSecondary = Color(0xFF111417),
    secondaryContainer = Color(0xFF22272E),
    onSecondaryContainer = Color(0xFFE6EBF0),
    background = MaxDarkBg,
    onBackground = Color(0xFFF3F5F7),
    surface = MaxDarkSurface,
    onSurface = Color(0xFFF3F5F7),
    surfaceVariant = MaxDarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF9DA5B0),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFF0A0C0E),
    surfaceContainerLow = Color(0xFF121518),
    surfaceContainer = Color(0xFF161A1E),
    surfaceContainerHigh = Color(0xFF1B1F24),
    surfaceContainerHighest = Color(0xFF22272E),
    outline = Color(0xFF39404A),
    outlineVariant = Color(0xFF272C33),
    error = Color(0xFFFF6B6B),
    onError = Color.Black
)

private val MaxAmoledColorScheme = darkColorScheme(
    primary = MaxGreen,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF112D1D),
    onPrimaryContainer = Color(0xFF9DF0B8),
    secondary = Color(0xFFAAB2BC),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF1B1F24),
    onSecondaryContainer = Color(0xFFF0F3F6),
    background = Color.Black,
    onBackground = Color(0xFFF5F7F9),
    surface = Color(0xFF0C0E10),
    onSurface = Color(0xFFF5F7F9),
    surfaceVariant = Color(0xFF181C20),
    onSurfaceVariant = Color(0xFF969EA8),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0D0F),
    surfaceContainer = Color(0xFF111417),
    surfaceContainerHigh = Color(0xFF15191D),
    surfaceContainerHighest = Color(0xFF1C2126),
    outline = Color(0xFF323840),
    outlineVariant = Color(0xFF22262C),
    error = Color(0xFFFF6B6B),
    onError = Color.Black
)

private val MaxLightColorScheme = lightColorScheme(
    primary = Color(0xFF158A3E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8F3E1),
    onPrimaryContainer = Color(0xFF0B3D1D),
    secondary = Color(0xFF4A535E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7EBEF),
    onSecondaryContainer = Color(0xFF1A1E24),
    background = Color(0xFFF4F6F8),
    onBackground = Color(0xFF111418),
    surface = Color.White,
    onSurface = Color(0xFF111418),
    surfaceVariant = Color(0xFFECEFF3),
    onSurfaceVariant = Color(0xFF5A636E),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F9FB),
    surfaceContainer = Color(0xFFF2F4F7),
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE8ECF0),
    outline = Color(0xFFC5CCD4),
    outlineVariant = Color(0xFFE1E5EA),
    error = Color(0xFFD32F2F),
    onError = Color.White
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
