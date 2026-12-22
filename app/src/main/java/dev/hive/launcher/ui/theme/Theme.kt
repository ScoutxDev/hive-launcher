package dev.hive.launcher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Amber,
    onPrimary = Charcoal,
    background = Charcoal,
    onBackground = Mist,
    surface = Slate,
    onSurface = Mist,
    surfaceVariant = Slate,
    onSurfaceVariant = Color(0xFF9AA4B2),
)

private val LightColors = lightColorScheme(
    primary = Honey,
    onPrimary = Color.White,
    background = Color(0xFFF7F8FA),
    onBackground = Charcoal,
    surface = Color.White,
    onSurface = Charcoal,
    surfaceVariant = Color(0xFFEDF0F4),
    onSurfaceVariant = Color(0xFF4A5568),
)

@Composable
fun HiveLauncherTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
