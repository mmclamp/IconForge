package com.mmclamp.iconforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mmclamp.iconforge.data.Pack
import com.mmclamp.iconforge.data.PackRepository
import com.mmclamp.iconforge.ui.theme.Accent
import com.mmclamp.iconforge.ui.theme.AccentSoft
import com.mmclamp.iconforge.ui.theme.Bg
import com.mmclamp.iconforge.ui.theme.Ink
import com.mmclamp.iconforge.ui.theme.Line
import com.mmclamp.iconforge.ui.theme.Muted
import com.mmclamp.iconforge.ui.theme.Surface

/** 01 我的图标包（DESIGN.md §3-01）：大标题 + 包卡片列表 + 新建 + 空状态。 */
@Composable
fun PackListScreen(
    repository: PackRepository,
    onOpenPack: (Pack) -> Unit,
    onCreated: (Pack) -> Unit,
) {
    var packs by remember { mutableStateOf(repository.listPacks()) }
    var showCreate by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Bg)) {
        Spacer(Modifier.height(32.dp))
        Text(
            "我的图标包",
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Ink,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            "共 ${packs.size} 个包",
            fontSize = 13.sp,
            color = Muted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )

        if (packs.isEmpty()) {
            // 空状态
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🎨", fontSize = 48.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("还没有图标包", fontSize = 15.sp, color = Muted)
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton("新建图标包") { showCreate = true }
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 20.dp, vertical = 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(packs, key = { it.id }) { p ->
                    PackCard(p) { onOpenPack(p) }
                }
            }
        }
    }

    if (showCreate) {
        CreatePackDialog(
            onConfirm = { name ->
                showCreate = false
                val p = repository.createPack(name)
                packs = repository.listPacks()
                onCreated(p)
            },
            onDismiss = { showCreate = false },
        )
    }
}

@Composable
private fun PackCard(pack: Pack, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Surface, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 封面拼贴（4 枚色块示意，真实图标预览待图标文件接入）
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val colors = listOf(Accent, AccentSoft, Color(0xFF1F9D66), Ink)
                colors.take(4).forEach { c ->
                    Box(
                        Modifier
                            .size(24.dp)
                            .background(c, RoundedCornerShape(8.dp)),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(pack.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text(
                    "${pack.icons.size} 个图标 · v${pack.versionName}",
                    fontSize = 13.sp, color = Muted,
                )
            }
            // 状态胶囊
            Box(
                Modifier
                    .background(AccentSoft, RoundedCornerShape(100))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("草稿", fontSize = 11.sp, color = Accent)
            }
        }
    }
}

@Composable
private fun CreatePackDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建图标包", color = Ink) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("包名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.ifBlank { "新图标包" }) },
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
            ) { Text("创建") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = Muted) }
        },
        containerColor = Surface,
    )
}

/** 主按钮：accent 底、白字、圆角 16、高 52（DESIGN.md §2）。 */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.height(52.dp).padding(horizontal = 0.dp),
    ) {
        Text(text, fontSize = 15.sp)
    }
}
