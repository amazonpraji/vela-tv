package dev.velatv.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val VelaColors = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color.White,
    secondary = Color(0xFF22D3EE),
    onSecondary = Color(0xFF042F2E),
    background = Color(0xFF0B1020),
    onBackground = Color(0xFFE5E7EB),
    surface = Color(0xFF141B31),
    onSurface = Color(0xFFE5E7EB),
    surfaceVariant = Color(0xFF1E2742),
    onSurfaceVariant = Color(0xFF9CA3AF),
    outline = Color(0xFF334155),
)

@Composable
fun VelaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = VelaColors, content = content)
}
