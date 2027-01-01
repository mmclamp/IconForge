package com.mmclamp.iconforge.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/**
 * 设计语言：暖白底 + 墨黑字 + 珊瑚橙强调（DESIGN.md §1）。
 * 不启用 dynamicColor，保持品牌色一致；深浅色跟随系统，
 * 自定义调色板通过 [LocalPalette] 供界面直取。
 */
@Composable
private fun lightScheme() = lightColorScheme(
    primary = Accent,
    onPrimary = Surface,
    secondary = Ink,
    onSecondary = Surface,
    background = Bg,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    surfaceVariant = AccentSoft,
    onSurfaceVariant = Muted,
    outline = Line,
    error = LightPalette.error,
)

private val darkScheme = darkColorScheme(
    primary = DarkPalette.accent,
    onPrimary = DarkPalette.ink,
    secondary = DarkPalette.ink,
    onSecondary = DarkPalette.bg,
    background = DarkPalette.bg,
    onBackground = DarkPalette.ink,
    surface = DarkPalette.surface,
    onSurface = DarkPalette.ink,
    surfaceVariant = DarkPalette.accentSoft,
    onSurfaceVariant = DarkPalette.muted,
    outline = DarkPalette.line,
    error = DarkPalette.error,
)

@Composable
fun IconForgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) darkScheme else lightScheme(),
            content = content,
        )
    }
}
