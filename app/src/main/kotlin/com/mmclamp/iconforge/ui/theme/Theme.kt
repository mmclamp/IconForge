package com.mmclamp.iconforge.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * 设计语言：暖白底 + 墨黑字 + 珊瑚橙强调（DESIGN.md §1）。
 * 不启用 dynamicColor，保持品牌色一致。
 */
private val LightScheme = lightColorScheme(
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
    error = Accent,
)

@Composable
fun IconForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightScheme,
        content = content,
    )
}
