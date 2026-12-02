package ru.droidforge.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ForgeColors = darkColorScheme(
    primary = Color(0xFF9B8CFF),
    onPrimary = Color(0xFF17102F),
    primaryContainer = Color(0xFF30265B),
    secondary = Color(0xFF67DCC2),
    background = Color(0xFF0B0D12),
    surface = Color(0xFF131720),
    surfaceVariant = Color(0xFF202633),
    onBackground = Color(0xFFE9ECF4),
    onSurface = Color(0xFFE9ECF4),
    onSurfaceVariant = Color(0xFFA8B0C0),
    error = Color(0xFFFF7185)
)

@Composable
fun DroidForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ForgeColors, content = content)
}
