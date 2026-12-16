package hu.sleepy.radio

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Az ikon palettájából: éjkék alap + borostyán "skála-fény"
private val Night = Color(0xFF0C1428)
private val Amber = Color(0xFFFFB000)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B2F63), onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E2FF), onPrimaryContainer = Color(0xFF0B1B44),
    secondary = Color(0xFF8A5A00), secondaryContainer = Color(0xFFFFDDA8),
    background = Color(0xFFF4F6FB), surface = Color(0xFFF4F6FB),
    surfaceVariant = Color(0xFFE1E5F0), onSurface = Color(0xFF15192A), onSurfaceVariant = Color(0xFF454B5E),
    surfaceContainer = Color(0xFFECEFF8), surfaceContainerHigh = Color(0xFFE4E8F4),
)

private val DarkColors = darkColorScheme(
    primary = Amber, onPrimary = Color(0xFF101B33),
    primaryContainer = Color(0xFF4A3500), onPrimaryContainer = Color(0xFFFFDEA0),
    secondary = Color(0xFFA9C0FF), secondaryContainer = Color(0xFF26396B),
    background = Night, surface = Night,
    surfaceVariant = Color(0xFF1E2C52), onSurface = Color(0xFFE8ECF4), onSurfaceVariant = Color(0xFFB7C0D8),
    surfaceContainer = Color(0xFF141F3C), surfaceContainerHigh = Color(0xFF1A2748),
)

@Composable
fun RadioTheme(mode: Int, content: @Composable () -> Unit) {
    val dark = when (mode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
