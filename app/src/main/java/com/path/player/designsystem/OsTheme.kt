package com.path.player.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Canonical OS palette. Keep visual tokens centralized and independent from feature screens. */
object OsPalette {
    val background = Color(0xFF0B0D12)
    val surface = Color(0xFF121722)
    val surfaceRaised = Color(0xFF1A2130)
    val surfaceElevated = Color(0xFF242D3D)
    val textPrimary = Color(0xFFF4F2FA)
    val textSecondary = Color(0xFFA5ADBD)
    val textMuted = Color(0xFF747F93)
    val accent = Color(0xFFB9A5FF)
    val accentPressed = Color(0xFF9E87F2)
    val success = Color(0xFF63C99A)
    val warning = Color(0xFFE9B96E)
    val error = Color(0xFFF17E88)
    val divider = Color(0xFF293142)
}

private val OsDarkColorScheme = darkColorScheme(
    primary = OsPalette.accent,
    onPrimary = OsPalette.background,
    secondary = OsPalette.accentPressed,
    background = OsPalette.background,
    onBackground = OsPalette.textPrimary,
    surface = OsPalette.surface,
    onSurface = OsPalette.textPrimary,
    surfaceVariant = OsPalette.surfaceRaised,
    onSurfaceVariant = OsPalette.textSecondary,
    error = OsPalette.error,
    onError = OsPalette.background,
    outline = OsPalette.divider
)

/** Applies the approved dark visual system consistently to every app state. */
@Composable
fun OsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OsDarkColorScheme,
        content = content
    )
}
