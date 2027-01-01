package com.slora.ai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.slora.ai.data.AppSettings
import com.slora.ai.domain.ThemeMode

/** Accent palette. Original SLORA colors, not Gemini's. */
val AccentPalette: List<Color> = listOf(
    Color(0xFF4F8CFF), // azure
    Color(0xFF8E6CFF), // violet
    Color(0xFF1FB38E), // teal
    Color(0xFFFF7A59), // coral
    Color(0xFFF5B82E), // amber
    Color(0xFFE8618C), // rose
)

@Composable
fun SloraTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val accent = AccentPalette[settings.accentIndex.coerceIn(0, AccentPalette.lastIndex)]
    val scheme = if (dark) {
        val base = if (settings.amoled) Color.Black else Color(0xFF121316)
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.28f),
            onPrimaryContainer = Color.White,
            background = base,
            onBackground = Color(0xFFE6E8EE),
            surface = if (settings.amoled) Color.Black else Color(0xFF1B1C20),
            onSurface = Color(0xFFE6E8EE),
            surfaceVariant = Color(0xFF24262C),
            onSurfaceVariant = Color(0xFFB9BCC6),
            outline = Color(0xFF4A4E58),
            error = Color(0xFFFF6B6B),
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.14f),
            onPrimaryContainer = Color(0xFF1C1D21),
            background = Color(0xFFF8F9FC),
            onBackground = Color(0xFF1C1D21),
            surface = Color.White,
            onSurface = Color(0xFF1C1D21),
            surfaceVariant = Color(0xFFEEF0F6),
            onSurfaceVariant = Color(0xFF5B5F6B),
            outline = Color(0xFFC5C9D4),
            error = Color(0xFFB3261E),
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
