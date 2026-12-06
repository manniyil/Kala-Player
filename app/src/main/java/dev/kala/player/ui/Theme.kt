package dev.kala.player.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val KalaBg = Color(0xFF000000)
val KalaSurface = Color(0xFF171717)
val KalaSurface2 = Color(0xFF242424)
val KalaText = Color(0xFFFFFFFF)
val KalaText2 = Color(0xFFB0B0B0)
val KalaAccent = Color(0xFF2196F3)
val KalaBadge = Color(0xFFE53935)

private val KalaColors = darkColorScheme(
    primary = KalaAccent,
    onPrimary = Color.White,
    background = KalaBg,
    onBackground = KalaText,
    surface = KalaSurface,
    onSurface = KalaText,
    surfaceVariant = KalaSurface2,
    onSurfaceVariant = KalaText2,
    secondary = KalaAccent,
    onSecondary = Color.White
)

@Composable
fun KalaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = KalaColors, content = content)
}
