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

@Composable
private fun darkScheme() = darkColorScheme(
    primary = Accent,
    onPrimary = Ink,
    secondary = Ink,
    onSecondary = Bg,
    background = Bg,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    surfaceVariant = AccentSoft,
    onSurfaceVariant = Muted,
    outline = Line,
    error = Error,
)

/**
 * 强调色覆盖：默认珊瑚橙直接用原调色板；自定义强调色替换 accent，
 * accentSoft 用同色 alpha 派生（浅底通铺，深浅色模式都成立）。
 */
@Composable
fun IconForgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentKey: String = DefaultAccentKey,
    content: @Composable () -> Unit,
) {
    val base = if (darkTheme) DarkPalette else LightPalette
    val option = accentOption(accentKey)
    val chosen = if (darkTheme) option.dark else option.light
    val palette = if (option.key == DefaultAccentKey) {
        base
    } else {
        base.copy(accent = chosen, accentSoft = chosen.copy(alpha = 0.16f))
    }
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) darkScheme() else lightScheme(),
            content = content,
        )
    }
}
