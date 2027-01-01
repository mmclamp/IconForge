package com.mmclamp.iconforge.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mmclamp.iconforge.data.ThemeMode
import com.mmclamp.iconforge.ui.theme.Accent
import com.mmclamp.iconforge.ui.theme.AccentOptions
import com.mmclamp.iconforge.ui.theme.Bg
import com.mmclamp.iconforge.ui.theme.Ink
import com.mmclamp.iconforge.ui.theme.Line
import com.mmclamp.iconforge.ui.theme.LocalPalette
import com.mmclamp.iconforge.ui.theme.Muted
import com.mmclamp.iconforge.ui.theme.Surface

/**
 * 设置页：底栏样式切换（液态玻璃 ↔ Material Design）与主题切换（跟随系统 / 浅色 / 深色）。
 * 入口在首页右上角齿轮；选择即时持久化，界面实时生效。
 */
@Composable
fun SettingsScreen(
    useLiquidGlass: Boolean,
    onSetUseLiquidGlass: (Boolean) -> Unit,
    themeMode: ThemeMode,
    onSetThemeMode: (ThemeMode) -> Unit,
    accentKey: String,
    onSetAccentKey: (String) -> Unit,
    onOpenCredits: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()),
    ) {
        // 顶部：返回 + 标题
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(Surface, CircleShape)
                    .border(1.dp, Line, CircleShape)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center,
            ) { Text("‹", fontSize = 20.sp, color = Ink, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(12.dp))
            Text("设置", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
        }

        SectionHeader("主题", "界面配色跟随所选模式，切换后立即生效")

        ThemeOptionRow(
            selected = themeMode == ThemeMode.SYSTEM,
            icon = Icons.Outlined.Contrast,
            title = "跟随系统",
            description = "与系统深浅色模式保持一致",
            onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
        )
        ThemeOptionRow(
            selected = themeMode == ThemeMode.LIGHT,
            icon = Icons.Outlined.LightMode,
            title = "浅色",
            description = "暖白底 + 墨黑字 + 珊瑚橙强调",
            onClick = { onSetThemeMode(ThemeMode.LIGHT) },
        )
        ThemeOptionRow(
            selected = themeMode == ThemeMode.DARK,
            icon = Icons.Outlined.DarkMode,
            title = "深色",
            description = "暖黑底，夜间观看更舒适",
            onClick = { onSetThemeMode(ThemeMode.DARK) },
        )

        SectionHeader("强调色", "全局主色，按钮、指示器与高亮即时跟随")
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 深浅色模式下各用对应亮度版本的色板
            val isDarkBg = LocalPalette.current.bg.luminance() < 0.5f
            AccentOptions.forEach { option ->
                val swatch = if (isDarkBg) option.dark else option.light
                val selected = accentKey == option.key
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .background(swatch, CircleShape)
                        .border(
                            if (selected) 2.5.dp else 1.dp,
                            if (selected) Ink else Line,
                            CircleShape,
                        )
                        .clickable { onSetAccentKey(option.key) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = option.label,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        SectionHeader("导航栏样式", "包编辑器底部的导航栏观感，切换后立即生效")

        StyleOption(
            selected = useLiquidGlass,
            icon = Icons.Outlined.Window,
            title = "液态玻璃（iOS 风格）",
            description = "悬浮胶囊 + 背景模糊 + 透镜折射，Android 13+ 全效果，低版本自动降级",
            onClick = { onSetUseLiquidGlass(true) },
        )
        StyleOption(
            selected = !useLiquidGlass,
            icon = Icons.Outlined.Info,
            title = "Material Design",
            description = "标准 Material 3 底部导航栏，系统规范样式，性能开销更低",
            onClick = { onSetUseLiquidGlass(false) },
        )

        SectionHeader("致谢", "本项目依赖的开源项目与许可证")

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .background(Surface, RoundedCornerShape(14.dp))
                .border(1.dp, Line, RoundedCornerShape(14.dp))
                .clickable { onOpenCredits() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("开源依赖", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text(
                    "构建依赖的开源项目与许可证，点击查看",
                    fontSize = 12.sp,
                    color = Muted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Text("›", fontSize = 18.sp, color = Muted)
        }

        Text(
            "IconForge v0.5.3 · 设置保存在本机，卸载应用后重置",
            fontSize = 11.sp,
            color = Muted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
        )
    }
}

/** 主题选项行：与导航样式选项一致的单选卡片，仅提示文案不同。 */
@Composable
private fun ThemeOptionRow(
    selected: Boolean,
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
) = StyleOption(selected, icon, title, description, onClick)

@Composable
private fun SectionHeader(title: String, hint: String) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(hint, fontSize = 12.sp, color = Muted, modifier = Modifier.padding(top = 2.dp))
    }
}

/** 样式选项卡：单选行为，选中时 accent 描边 + 圆点。 */
@Composable
private fun StyleOption(
    selected: Boolean,
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp)
            .background(Surface, RoundedCornerShape(16.dp))
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) Accent else Line,
                RoundedCornerShape(16.dp),
            )
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .background(
                    if (selected) Accent.copy(alpha = 0.12f) else Bg,
                    RoundedCornerShape(12.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) Accent else Muted, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text(
                description,
                fontSize = 12.sp,
                color = Muted,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        // 单选圆点
        Box(
            Modifier
                .size(20.dp)
                .border(
                    2.dp,
                    if (selected) Accent else Line,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(10.dp).background(Accent, CircleShape))
            }
        }
    }
}
