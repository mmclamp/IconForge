package com.mmclamp.iconforge.data

import android.content.Context

/** 主题模式。 */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * 应用级设置（SharedPreferences，键值极少，无需 DataStore 依赖）。
 * 底栏样式（液态玻璃 / Material Design）与主题模式（跟随系统 / 浅色 / 深色）。
 */
object AppSettings {

    private const val FILE = "iconforge_settings"
    private const val KEY_LIQUID_GLASS = "bottom_bar_liquid_glass"
    private const val KEY_THEME_MODE = "theme_mode"

    /** 底栏样式：true = 液态玻璃（默认，DESIGN.md 的特色项）；false = Material 3 NavigationBar。 */
    fun useLiquidGlass(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(KEY_LIQUID_GLASS, true)

    fun setUseLiquidGlass(context: Context, value: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LIQUID_GLASS, value).apply()
    }

    /** 主题模式：默认跟随系统。 */
    fun themeMode(context: Context): ThemeMode =
        runCatching {
            ThemeMode.valueOf(
                context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                    .getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)!!,
            )
        }.getOrDefault(ThemeMode.SYSTEM)

    fun setThemeMode(context: Context, mode: ThemeMode) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY_THEME_MODE, mode.name).apply()
    }
}
