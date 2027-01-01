package com.mmclamp.iconforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mmclamp.iconforge.data.Pack
import com.mmclamp.iconforge.data.PackRepository
import com.mmclamp.iconforge.ui.theme.Accent
import com.mmclamp.iconforge.ui.theme.Bg
import com.mmclamp.iconforge.ui.theme.Ink
import com.mmclamp.iconforge.ui.theme.Line
import com.mmclamp.iconforge.ui.theme.Muted
import com.mmclamp.iconforge.ui.theme.Surface

/**
 * 02-04 包编辑器（DESIGN.md §3-02~04）：底部 Tab 图标 / 适配 / 外观 / 导出。
 * 本批次交付骨架：Tab 切换 + 图标 Tab（网格 + 导入入口占位），
 * 外观表单与导出流程在后续批次接入引擎 PackExporter。
 */
@Composable
fun PackEditorScreen(
    repository: PackRepository,
    pack: Pack,
    onBack: () -> Unit,
    onPackUpdated: (Pack) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("图标", "适配", "外观", "导出")

    Column(Modifier.fillMaxSize().background(Bg)) {
        // 顶部：返回 + 包名
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) {
                Text("‹ 返回", color = Ink, fontSize = 15.sp)
            }
            Text(
                pack.name,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        // Tab 行（普通底栏；液态玻璃悬浮栏按 PLAN.md §10 在后续批次实现）
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp)
                .background(Surface, androidx.compose.foundation.shape.RoundedCornerShape(100.dp)),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            tabs.forEachIndexed { i, label ->
                val selected = i == tab
                Text(
                    label,
                    fontSize = 13.sp,
                    color = if (selected) Accent else Muted,
                    modifier = Modifier
                        .padding(vertical = 10.dp)
                        .clickable { tab = i },
                )
            }
        }

        // 内容区
        when (tab) {
            0 -> IconsTab(repository, pack)
            1 -> PlaceholderTab("适配", "为图标绑定已安装应用的组件（待实现）")
            2 -> PlaceholderTab("外观", "名称 / 作者 / 包名 / 遮罩 / 壁纸（待实现）")
            3 -> PlaceholderTab("导出", "四步导出进度（待接入 PackExporter）")
        }
    }
}

@Composable
private fun IconsTab(repository: PackRepository, pack: Pack) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(
            "共 ${pack.icons.size} 个图标",
            fontSize = 13.sp, color = Muted,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        // 导入入口 + 网格在下一批次实现（SAF 多选 PNG → addIcon）
        Column(
            Modifier
                .fillMaxWidth()
                .background(Surface, androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                .padding(16.dp),
        ) {
            Text("导入图标", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text(
                "从相册或文件多选 PNG，自动生成安全资源名",
                fontSize = 13.sp, color = Muted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun PlaceholderTab(title: String, hint: String) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(hint, fontSize = 13.sp, color = Muted, modifier = Modifier.padding(top = 4.dp))
    }
}
