package com.mmclamp.iconforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mmclamp.iconforge.data.ThemeMode
import com.mmclamp.iconforge.ui.theme.Accent
import com.mmclamp.iconforge.ui.theme.AccentOptions
import com.mmclamp.iconforge.ui.theme.AccentSoft
import com.mmclamp.iconforge.ui.theme.Bg
import com.mmclamp.iconforge.ui.theme.Ink
import com.mmclamp.iconforge.ui.theme.Line
import com.mmclamp.iconforge.ui.theme.LocalPalette
import com.mmclamp.iconforge.ui.theme.Muted
import com.mmclamp.iconforge.ui.theme.Surface

/**
 * 设置页（主流 M3 分组样式）：主题模式、强调色、导航栏样式、关于（项目主页 / 开源依赖 / 版本）。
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
    val context = LocalContext.current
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

        SettingsGroup("主题") {
            SettingsRow(
                icon = Icons.Outlined.Contrast,
                title = "跟随系统",
                summary = "与系统深浅色保持一致",
                selected = themeMode == ThemeMode.SYSTEM,
                onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
            )
            GroupDivider()
            SettingsRow(
                icon = Icons.Outlined.LightMode,
                title = "浅色",
                summary = "暖白底 + 珊瑚橙强调",
                selected = themeMode == ThemeMode.LIGHT,
                onClick = { onSetThemeMode(ThemeMode.LIGHT) },
            )
            GroupDivider()
            SettingsRow(
                icon = Icons.Outlined.DarkMode,
                title = "深色",
                summary = "暖黑底，夜间更舒适",
                selected = themeMode == ThemeMode.DARK,
                onClick = { onSetThemeMode(ThemeMode.DARK) },
            )
        }

        SettingsGroup("强调色") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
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
        }

        SettingsGroup("导航栏") {
            SettingsRow(
                icon = Icons.Outlined.WaterDrop,
                title = "液态玻璃",
                summary = "悬浮胶囊 + 背景模糊 + 透镜折射，低版本自动降级",
                selected = useLiquidGlass,
                onClick = { onSetUseLiquidGlass(true) },
            )
            GroupDivider()
            SettingsRow(
                icon = Icons.Outlined.Android,
                title = "Material 设计",
                summary = "标准 Material 3 样式，性能开销更低",
                selected = !useLiquidGlass,
                onClick = { onSetUseLiquidGlass(false) },
            )
        }

        SettingsGroup("关于") {
            SettingsRow(
                icon = Icons.Outlined.Language,
                title = "项目主页",
                summary = "github.com/mmclamp/IconForge",
                onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse(PROJECT_URL),
                            ),
                        )
                    }
                },
            )
            GroupDivider()
            SettingsRow(
                icon = Icons.Outlined.Code,
                title = "开源依赖",
                summary = "构建依赖的开源项目与许可证",
                onClick = onOpenCredits,
                trailing = { Text("›", fontSize = 18.sp, color = Muted) },
            )
            GroupDivider()
            SettingsRow(
                icon = Icons.Outlined.Info,
                title = "版本",
                trailing = { Text("v0.5.3", fontSize = 13.sp, color = Muted) },
            )
        }

        Text(
            "设置保存在本机，卸载应用后重置",
            fontSize = 11.sp,
            color = Muted,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
        )
    }
}

/** 设置分组：小节标签 + 无描边圆角卡（M3 主流分组样式），行间用内嵌分隔线。 */
@Composable
private fun SettingsGroup(label: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            label,
            fontSize = 13.sp,
            color = Muted,
            modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .background(Surface, RoundedCornerShape(20.dp)),
            content = content,
        )
    }
}

/**
 * 设置行：前导图标（强调色浅底圆）+ 标题/说明 + 尾部。
 * 单选行给 [selected]（M3 RadioButton，强调色）；链接行给 [onClick] + [trailing]。
 */
@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    summary: String? = null,
    selected: Boolean? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable { onClick() } else it }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .background(AccentSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Accent, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = Ink)
            if (summary != null) {
                Text(
                    summary,
                    fontSize = 12.sp,
                    color = Muted,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        if (selected != null) {
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = Accent,
                    unselectedColor = Muted,
                ),
            )
        }
        trailing?.invoke()
    }
}

/** 分组内行分隔线：左侧内缩到文字起始位置（图标圆 16+34+14 = 64dp）。 */
@Composable
private fun GroupDivider() {
    HorizontalDivider(
        Modifier.padding(start = 64.dp),
        thickness = 1.dp,
        color = Line.copy(alpha = 0.55f),
    )
}
