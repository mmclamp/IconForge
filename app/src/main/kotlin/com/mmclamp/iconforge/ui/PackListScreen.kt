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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mmclamp.iconforge.data.Pack
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Delete
import com.mmclamp.iconforge.ui.theme.Accent
import com.mmclamp.iconforge.ui.theme.AccentSoft
import com.mmclamp.iconforge.ui.theme.Bg
import com.mmclamp.iconforge.ui.theme.Ink
import com.mmclamp.iconforge.ui.theme.Line
import com.mmclamp.iconforge.ui.theme.Muted
import com.mmclamp.iconforge.ui.theme.Success
import com.mmclamp.iconforge.ui.theme.SuccessSoft
import com.mmclamp.iconforge.ui.theme.Surface
import java.io.File

/** 01 我的图标包（DESIGN.md §3-01）：大标题 + 包卡片列表 + 新建 + 空状态。 */
@Composable
fun PackListScreen(
    packs: List<Pack>,
    loading: Boolean,
    iconFile: (packId: String, iconId: String) -> File?,
    onOpenPack: (String) -> Unit,
    onCreate: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDeletePack: (String) -> Unit,
) {
    var showCreate by rememberSaveable { mutableStateOf(false) }
    // 左滑删除确认（swipe 触发，确认后才真正删除）
    var deleting by remember { mutableStateOf<Pack?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            // edge-to-edge 下避开状态栏与导航栏
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // 标题 + 设置入口
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "我的图标包",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink,
                )
                Text(
                    "共 ${packs.size} 个包",
                    fontSize = 13.sp,
                    color = Muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            // 设置（齿轮）
            Box(
                Modifier
                    .size(40.dp)
                    .background(Surface, RoundedCornerShape(100))
                    .border(1.dp, Line, RoundedCornerShape(100))
                    .clickable { onOpenSettings() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = "设置",
                    tint = Ink,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        if (packs.isEmpty()) {
            // 空状态
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (loading) {
                    CircularProgressIndicator(color = Accent)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(84.dp)
                                .background(AccentSoft, RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Text("🎨", fontSize = 40.sp) }
                        Spacer(Modifier.height(16.dp))
                        Text("还没有图标包", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.height(6.dp))
                        Text("新建一个包，导入 PNG 开始制作", fontSize = 13.sp, color = Muted)
                        Spacer(Modifier.height(20.dp))
                        PrimaryButton("新建图标包", onClick = { showCreate = true })
                    }
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(packs, key = { it.id }) { p ->
                    // 左滑（EndToStart）露出右侧删除按钮；滑到底弹确认框，确认才删除
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                deleting = p
                            }
                            // 返回 false：卡片弹回原位，等用户在确认框里决定
                            false
                        },
                    )
                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        enableDismissFromEndToStart = true,
                        backgroundContent = {
                            // 左滑露出的删除按钮（右侧）
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(72.dp)
                                    .padding(start = 12.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .background(
                                            androidx.compose.ui.graphics.Color(0xFFB3261E),
                                            RoundedCornerShape(20.dp),
                                        )
                                        .clickable {
                                            deleting = p
                                        }
                                        .padding(horizontal = 18.dp, vertical = 12.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "删除",
                                        tint = androidx.compose.ui.graphics.Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        "删除",
                                        fontSize = 11.sp,
                                        color = androidx.compose.ui.graphics.Color.White,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                        },
                    ) {
                        PackCard(p, iconFile) { onOpenPack(p.id) }
                    }
                }
            }
        }

        if (packs.isNotEmpty()) {
            PrimaryButton(
                text = if (loading) "处理中…" else "新建图标包",
                onClick = { showCreate = true },
                enabled = !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }

    if (showCreate) {
        CreatePackDialog(
            onConfirm = { name ->
                showCreate = false
                onCreate(name)
            },
            onDismiss = { showCreate = false },
        )
    }

    // 左滑删除确认框
    deleting?.let { pack ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除图标包？", fontSize = 17.sp, color = Ink) },
            text = {
                Text(
                    "「${pack.name}」（${pack.icons.size} 图标 · ${pack.adaptations.size} 适配）将被彻底删除，导出的安装包与适配关系不可恢复。",
                    fontSize = 14.sp,
                    color = Muted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePack(pack.id)
                    deleting = null
                    android.widget.Toast.makeText(context, "已删除「${pack.name}」", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("删除", color = androidx.compose.ui.graphics.Color(0xFFB3261E)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("取消", color = Muted) }
            },
        )
    }
}

/** 包状态：按内容推导（草稿 → 制作中 → 可导出），不再永远显示"草稿"。 */
@Composable
private fun statusOf(pack: Pack): Triple<String, Color, Color> = when {
    pack.icons.isEmpty() -> Triple("草稿", Muted, Surface)
    pack.adaptations.isEmpty() -> Triple("制作中", Accent, AccentSoft)
    else -> Triple("可导出", Success, SuccessSoft)
}

@Composable
private fun PackCard(pack: Pack, iconFile: (String, String) -> File?, onClick: () -> Unit) {
    val (statusText, statusColor, statusBg) = statusOf(pack)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Surface, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 封面：前 4 个真实图标拼贴；没有图标时用包名首字母占位
        CoverCollage(pack, iconFile)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(pack.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text(
                "${pack.icons.size} 图标 · ${pack.adaptations.size} 适配 · v${pack.versionName}",
                fontSize = 12.sp, color = Muted,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        // 状态胶囊（按内容推导）
        Box(
            Modifier
                .background(statusBg, RoundedCornerShape(100))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(statusText, fontSize = 11.sp, color = statusColor)
        }
    }
}

/** 2×2 图标拼贴封面（48dp）；无图标时回退为首字母色块。 */
@Composable
private fun CoverCollage(pack: Pack, iconFile: (String, String) -> File?) {
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp)),
    ) {
        if (pack.icons.isEmpty()) {
            Box(
                Modifier.fillMaxSize().background(AccentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    (pack.name.firstOrNull()?.uppercase() ?: "I"),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Accent,
                )
            }
        } else {
            Column(Modifier.fillMaxSize().background(Line)) {
                listOf(0, 2).forEach { rowStart ->
                    Row(Modifier.weight(1f).height(24.dp)) {
                        listOf(rowStart, rowStart + 1).forEach { index ->
                            val icon = pack.icons.getOrNull(index)
                            Box(
                                Modifier.weight(1f).height(24.dp).background(Surface),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (icon != null) {
                                    val bmp = remember(pack.id, icon.id) {
                                        iconFile(pack.id, icon.id)?.let { decodeIconPng(it, 64) }
                                    }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = icon.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatePackDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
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
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = Accent,
            contentColor = Surface,
            disabledContainerColor = AccentSoft,
            disabledContentColor = Muted,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.height(52.dp),
    ) {
        Text(text, fontSize = 15.sp)
    }
}
