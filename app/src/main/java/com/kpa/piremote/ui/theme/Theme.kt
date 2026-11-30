package com.kpa.piremote.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** 深色：偏终端/夜间风格，青色主色 */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF4DD0E1),
    onPrimary = Color(0xFF00343F),
    primaryContainer = Color(0xFF004A57),
    onPrimaryContainer = Color(0xFFBFEFFC),
    secondary = Color(0xFF82D8E8),
    onSecondary = Color(0xFF00363F),
    secondaryContainer = Color(0xFF12434E),
    onSecondaryContainer = Color(0xFFB8E6F2),
    tertiary = Color(0xFFF2C979),
    onTertiary = Color(0xFF3A2A06),
    background = Color(0xFF0B1014),
    onBackground = Color(0xFFE6EDF1),
    surface = Color(0xFF12181D),
    onSurface = Color(0xFFE6EDF1),
    surfaceVariant = Color(0xFF1B232A),
    onSurfaceVariant = Color(0xFFB7C3CC),
    outline = Color(0xFF3E4A52),
    error = Color(0xFFEFB3AB),
    onError = Color(0xFF690005)
)

/** 浅色：干净克制 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF00677E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFAFF3FF),
    onPrimaryContainer = Color(0xFF001F26),
    secondary = Color(0xFF006674),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFAFF3FF),
    onSecondaryContainer = Color(0xFF001F26),
    tertiary = Color(0xFF7A5B17),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F9FB),
    onBackground = Color(0xFF1A1E22),
    surface = Color(0xFFFBFDFF),
    onSurface = Color(0xFF1A1E22),
    surfaceVariant = Color(0xFFDEE4E9),
    onSurfaceVariant = Color(0xFF42484E),
    outline = Color(0xFF72787E),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF)
)

@Composable
fun PiRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
