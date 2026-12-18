package com.clipdrop.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.clipdrop.app.data.ThemeMode

@Immutable
data class ClipColors(
    val bg: Color, val card: Color, val border: Color,
    val text: Color, val textSecondary: Color, val accent: Color,
)

private val DarkClip = ClipColors(
    bg = Color(0xFF0A0A0A), card = Color(0xFF141414), border = Color(0xFF242424),
    text = Color(0xFFFFFFFF), textSecondary = Color(0xFFA1A1AA), accent = Color(0xFFEF4444),
)
private val LightClip = ClipColors(
    bg = Color(0xFFFAFAFA), card = Color(0xFFFFFFFF), border = Color(0xFFE5E5E5),
    text = Color(0xFF111111), textSecondary = Color(0xFF52525B), accent = Color(0xFFDC2626),
)

val LocalClip = staticCompositionLocalOf { DarkClip }

@Composable
fun isDarkFor(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
}

@Composable
fun ClipDropTheme(dark: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkClip else LightClip
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c.accent, onPrimary = Color.White,
        background = c.bg, onBackground = c.text,
        surface = c.card, onSurface = c.text,
        surfaceVariant = c.card, onSurfaceVariant = c.textSecondary,
        surfaceContainerLowest = c.bg, surfaceContainerLow = c.card, surfaceContainer = c.card,
        surfaceContainerHigh = c.card, surfaceContainerHighest = c.card,
        outline = c.border, outlineVariant = c.border,
        secondaryContainer = c.border, onSecondaryContainer = c.text,
        error = c.accent,
    )
    CompositionLocalProvider(LocalClip provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
