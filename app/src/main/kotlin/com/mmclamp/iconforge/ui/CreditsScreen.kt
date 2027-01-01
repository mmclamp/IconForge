package com.mmclamp.iconforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mmclamp.iconforge.ui.theme.Bg
import com.mmclamp.iconforge.ui.theme.Ink
import com.mmclamp.iconforge.ui.theme.Line
import com.mmclamp.iconforge.ui.theme.Muted
import com.mmclamp.iconforge.ui.theme.Surface

/** 致谢条目：构建依赖的开源项目 + 用途 + 许可证 + 主页。 */
data class Credit(val name: String, val usage: String, val license: String, val url: String)

/** 致谢列表：仅列 build.gradle 声明的构建依赖。 */
val CREDITS = listOf(
    Credit("apksig", "APK 签名（v1 / v2 / v3）", "Apache 2.0", "https://developer.android.com/tools/revisions/apksigner"),
    Credit("miuix-blur", "液态玻璃背景采样与透镜折射", "Apache 2.0", "https://github.com/compose-miuix-ui/miuix"),
    Credit("Jetpack Compose", "UI 框架（Material 3）", "Apache 2.0", "https://developer.android.com/jetpack/compose"),
)

/**
 * 致谢页：从设置页进入，展示本项目实际依赖的开源项目，
 * 点击条目打开其主页。样式与设置页一致（暖色卡片 + 圆形返回按钮）。
 */
@Composable
fun CreditsScreen(onBack: () -> Unit) {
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
            Text("致谢", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
        }

        Text(
            "IconForge 构建依赖的开源项目，感谢这些作者。点击条目可访问其主页。",
            fontSize = 12.sp,
            color = Muted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        CREDITS.forEach { credit ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .background(Surface, RoundedCornerShape(14.dp))
                    .border(1.dp, Line, RoundedCornerShape(14.dp))
                    .clickable {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(credit.url),
                                ),
                            )
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(credit.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.width(8.dp))
                        Text(credit.license, fontSize = 11.sp, color = Muted)
                    }
                    Text(
                        credit.usage,
                        fontSize = 12.sp,
                        color = Muted,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                Text("↗", fontSize = 14.sp, color = Muted)
            }
        }

        Text(
            "IconForge v0.5.3",
            fontSize = 11.sp,
            color = Muted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
        )
    }
}
