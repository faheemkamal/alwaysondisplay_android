package io.github.faheemkamal.alwaysondisplay.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// A warm amber palette to match the sun on the button and the app icon.
private val LightColors = lightColorScheme(
    primary = Color(0xFF8A5100),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCBE),
    onPrimaryContainer = Color(0xFF2C1600),
    background = Color(0xFFFFF8F5),
    onBackground = Color(0xFF211A14),
    surface = Color(0xFFFFF8F5),
    onSurface = Color(0xFF211A14),
    surfaceVariant = Color(0xFFF2DFD1),
    onSurfaceVariant = Color(0xFF51443B),
    surfaceContainerHighest = Color(0xFFECE0D9),
    outline = Color(0xFF84746A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB870),
    onPrimary = Color(0xFF4A2800),
    primaryContainer = Color(0xFF693C00),
    onPrimaryContainer = Color(0xFFFFDCBE),
    background = Color(0xFF19120C),
    onBackground = Color(0xFFEFE0D6),
    surface = Color(0xFF19120C),
    onSurface = Color(0xFFEFE0D6),
    surfaceVariant = Color(0xFF51443B),
    onSurfaceVariant = Color(0xFFD5C3B5),
    surfaceContainerHighest = Color(0xFF3C332C),
    outline = Color(0xFF9D8E81),
)

@Composable
fun AlwaysOnDisplayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
