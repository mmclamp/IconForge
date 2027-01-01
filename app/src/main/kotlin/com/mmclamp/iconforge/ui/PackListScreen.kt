package com.mmclamp.iconforge.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mmclamp.iconforge.data.Pack
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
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
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PackListScreen(
    packs: List<Pack>,
    loading: Boolean,
    liquid: Boolean,
    iconFile: (packId: String, iconId: String) -> File?,
    onOpenPack: (String) -> Unit,
    onCreate: (String) -> Unit,
    onImportPackApk: (android.net.Uri, (String?) -> Unit) -> Unit,
    installedIconPacks: List<com.mmclamp.iconforge.ui.AppInfo>,
    iconPacksLoading: Boolean,
    onLoadInstalledIconPacks: () -> Unit,
    onImportInstalledIconPack: (com.mmclamp.iconforge.ui.AppInfo, (String?) -> Unit) -> Unit,
    onOpenSettings: () -> Unit,
    onDeletePack: (String) -> Unit,
) {
    var showCreate by rememberSaveable { mutableStateOf(false) }
    // 左滑删除确认（swipe 触发，确认后才真正删除）
    var deleting by remember { mutableStateOf<Pack?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    // 「导入图标包」：SAF 选 APK，解析成功后按文件名建新包，结果用 toast 反馈
    val importApkLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        onImportPackApk(uri) { ok ->
            android.widget.Toast.makeText(
                context,
                if (ok != null) "图标包已导入" else "导入失败：无法识别该 APK 中的图标",
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }

    Box(Modifier.fillMaxSize()) {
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
                        Text("点右下角「新建图标包」，导入 PNG 开始制作", fontSize = 13.sp, color = Muted)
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
    }

    // 右下角悬浮操作：圆形主 FAB，点击展开速度盘（新建 / 导入 APK 文件 / 从已安装导入）
    var fabOpen by rememberSaveable { mutableStateOf(false) }
    var showInstalledPacks by remember { mutableStateOf(false) }
    Column(
        Modifier
            .align(Alignment.BottomEnd)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.End,
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = fabOpen,
            enter = androidx.compose.animation.fadeIn() +
                androidx.compose.animation.expandVertically(expandFrom = Alignment.Bottom),
            exit = androidx.compose.animation.fadeOut() +
                androidx.compose.animation.shrinkVertically(shrinkTowards = Alignment.Bottom),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.End,
            ) {
                SpeedDialItem(Icons.Outlined.Add, "新建图标包") {
                    fabOpen = false
                    showCreate = true
                }
                SpeedDialItem(Icons.Outlined.FolderOpen, "导入 APK 文件") {
                    fabOpen = false
                    importApkLauncher.launch(
                        arrayOf(
                            "application/vnd.android.package-archive",
                            "application/octet-stream",
                            "application/zip",
                        ),
                    )
                }
                SpeedDialItem(Icons.Outlined.Apps, "从已安装导入") {
                    fabOpen = false
                    showInstalledPacks = true
                }
            }
        }
        val fabInteraction = remember { MutableInteractionSource() }
        FloatingActionButton(
            onClick = { fabOpen = !fabOpen },
            interactionSource = fabInteraction,
            shape = CircleShape,
            containerColor = Accent,
            contentColor = Color.White,
            modifier = Modifier.fabLiquidPress(liquid, fabInteraction),
        ) {
            Icon(
                Icons.Outlined.Add,
                contentDescription = if (fabOpen) "收起" else "新建/导入图标包",
                modifier = Modifier.rotate(if (fabOpen) 45f else 0f),
            )
        }
    }

    // 从已安装导入：底部弹层列出扫描到的图标包应用
    if (showInstalledPacks) {
        LaunchedEffect(Unit) { onLoadInstalledIconPacks() }
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { showInstalledPacks = false }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp),
            ) {
                Text("从已安装导入", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text(
                    "扫描本机上带 appfilter 的图标包应用",
                    fontSize = 12.sp, color = Muted,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Spacer(Modifier.height(12.dp))
                when {
                    iconPacksLoading -> Row(
                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) { CircularProgressIndicator(color = Accent) }
                    installedIconPacks.isEmpty() -> Text(
                        "未发现图标包应用（本机没有安装图标包）",
                        fontSize = 13.sp, color = Muted,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                    else -> installedIconPacks.forEach { app ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onImportInstalledIconPack(app) { ok ->
                                        android.widget.Toast.makeText(
                                            context,
                                            if (ok != null) "已导入「${app.label}」" else "导入失败：无法识别其中的图标",
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                        if (ok != null) showInstalledPacks = false
                                    }
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(48.dp).background(AccentSoft, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (app.icon != null) {
                                    Image(
                                        bitmap = app.icon.asImageBitmap(),
                                        contentDescription = app.label,
                                        modifier = Modifier.size(32.dp),
                                    )
                                } else {
                                    Text(
                                        app.label.firstOrNull()?.toString() ?: "?",
                                        fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Accent,
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                                Text(app.packageName, fontSize = 11.sp, color = Muted)
                            }
                        }
                    }
                }
            }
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

/** 速度盘条目：文字标签胶囊 + 小号圆形按钮。 */
@Composable
private fun SpeedDialItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            label,
            fontSize = 13.sp, color = Ink,
            modifier = Modifier
                .background(Surface, RoundedCornerShape(12.dp))
                .border(1.dp, Line, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
        Box(
            Modifier
                .size(44.dp)
                .shadow(3.dp, CircleShape)
                .background(Surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = Accent, modifier = Modifier.size(20.dp))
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
