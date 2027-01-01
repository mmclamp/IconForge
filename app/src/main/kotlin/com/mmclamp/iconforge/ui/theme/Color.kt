package com.mmclamp.iconforge.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 设计语言：暖白底 + 墨黑字 + 珊瑚橙强调（DESIGN.md §1）。
 *
 * 颜色按调色板 [ForgeColors] 组织并通过 [LocalPalette] 提供，
 * 下面的 `val Xxx @Composable get()` 包装让既有界面代码（直接引用 Ink/Bg 等）
 * 自动跟随系统深浅色模式，无需逐处传参。
 */
@Immutable
data class ForgeColors(
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val accentSoft: Color,
    val line: Color,
    val success: Color,
    val successSoft: Color,
    val error: Color,
)

/** 暖白浅色（默认）。 */
val LightPalette = ForgeColors(
    bg = Color(0xFFFAF6F0),          // 页面背景（暖白）
    surface = Color(0xFFFFFFFF),     // 卡片/输入框底
    ink = Color(0xFF1C1917),         // 主文字
    muted = Color(0xFF78716C),       // 次要文字
    accent = Color(0xFFFF5C38),      // 强调色（珊瑚橙）
    accentSoft = Color(0xFFFFE8E0),  // 强调色浅底
    line = Color(0xFFD9CFC2),        // 分隔线、卡片描边（与底色拉开对比，输入框/卡片边框可见）
    success = Color(0xFF1F9D66),     // 成功/已适配状态
    successSoft = Color(0xFFDFF3EA), // 成功色浅底
    error = Color(0xFFB3261E),       // 危险操作（不能与强调色同色，否则校验错误像高亮）
)

/** 暖黑深色（跟系统）。 */
val DarkPalette = ForgeColors(
    bg = Color(0xFF161211),
    surface = Color(0xFF221D1A),
    ink = Color(0xFFF2EDE7),
    muted = Color(0xFF9C948B),
    accent = Color(0xFFFF6B4A),      // 深色下提高一点亮度
    accentSoft = Color(0x33FF5C38),
    line = Color(0xFF463C33),
    success = Color(0xFF4CC38A),
    successSoft = Color(0x264CC38A),
    error = Color(0xFFFF6E5E),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

// ---- 强调色可选方案（设置页切换，Theme.kt 覆盖调色板） ----

/** 默认强调色 key：珊瑚橙（品牌色，保留原 accentSoft 不透明浅底）。 */
const val DefaultAccentKey = "coral"

/** 单个可选强调色：key 持久化用，浅色/深色模式各给一版（深色下提高亮度）。 */
@Immutable
data class AccentOption(
    val key: String,
    val label: String,
    val light: Color,
    val dark: Color,
)

val AccentOptions = listOf(
    AccentOption("coral", "珊瑚橙", Color(0xFFFF5C38), Color(0xFFFF6B4A)),
    AccentOption("ocean", "海雾蓝", Color(0xFF2E7CF6), Color(0xFF5B9BFF)),
    AccentOption("emerald", "翡翠绿", Color(0xFF0FA968), Color(0xFF3DCE8E)),
    AccentOption("violet", "紫罗兰", Color(0xFF7C5CF0), Color(0xFF9D85FF)),
    AccentOption("rose", "樱花粉", Color(0xFFE8467C), Color(0xFFFF6FA0)),
    AccentOption("amber", "琥珀金", Color(0xFFE8930C), Color(0xFFFFB13D)),
)

/** 按 key 取强调色方案；未知 key（旧版本数据）回退默认珊瑚橙。 */
fun accentOption(key: String): AccentOption =
    AccentOptions.firstOrNull { it.key == key } ?: AccentOptions.first()

// ---- 兼容旧代码的颜色入口（@Composable get 自动跟随深浅色） ----

val Bg: Color @Composable get() = LocalPalette.current.bg
val Surface: Color @Composable get() = LocalPalette.current.surface
val Ink: Color @Composable get() = LocalPalette.current.ink
val Muted: Color @Composable get() = LocalPalette.current.muted
val Accent: Color @Composable get() = LocalPalette.current.accent
val AccentSoft: Color @Composable get() = LocalPalette.current.accentSoft
val Line: Color @Composable get() = LocalPalette.current.line
val Success: Color @Composable get() = LocalPalette.current.success
val SuccessSoft: Color @Composable get() = LocalPalette.current.successSoft
val Error: Color @Composable get() = LocalPalette.current.error

/** 深色卡片（导出区），两套模式同用暖黑。 */
val DarkCard = Color(0xFF221D1A)
