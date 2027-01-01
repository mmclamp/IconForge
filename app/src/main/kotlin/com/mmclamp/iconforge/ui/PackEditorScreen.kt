package com.mmclamp.iconforge.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mmclamp.iconforge.data.Adaptation
import com.mmclamp.iconforge.data.IconItem
import com.mmclamp.iconforge.data.Pack
import com.mmclamp.iconforge.ui.theme.Accent
import com.mmclamp.iconforge.ui.theme.Bg
import com.mmclamp.iconforge.ui.theme.Ink
import com.mmclamp.iconforge.ui.theme.Line
import com.mmclamp.iconforge.ui.theme.Muted
import com.mmclamp.iconforge.ui.theme.Success
import com.mmclamp.iconforge.ui.theme.Surface
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

private val TABS = listOf(
    BottomTab("图标", Icons.Outlined.Image),
    BottomTab("适配", Icons.Outlined.Link),
    BottomTab("外观", Icons.Outlined.Palette),
    BottomTab("导出", Icons.Outlined.IosShare),
)

/** 轻量操作反馈。 */
private fun toast(context: android.content.Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

/**
 * 02-04 包编辑器（DESIGN.md §3-02~04）：底部 Tab 图标 / 适配 / 外观 / 导出。
 * 图标 Tab：SAF 多选导入 PNG + 网格管理；适配 Tab：绑定已安装应用；
 * 外观 Tab：包元数据表单；导出 Tab：引擎四步进度 + 分享。
 */
@Composable
fun PackEditorScreen(
    pack: Pack,
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    // rememberSaveable：旋转/重建后仍停留在原来的 Tab
    var tab by rememberSaveable(pack.id) { mutableIntStateOf(0) }
    val backdrop = rememberLayerBackdrop()

    Box(
        Modifier
            .fillMaxSize()
            .background(Bg),
    ) {
        // 内容层：液态玻璃底栏对其做背景采样（layerBackdrop）
        Column(
            Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 84.dp), // 给悬浮底栏留空间
        ) {
            // 顶部：圆形返回按钮 + 包名 + 概览统计
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 40dp 圆形返回按钮，比文字链接好按
                Box(
                    Modifier
                        .size(40.dp)
                        .background(Surface, CircleShape)
                        .border(1.dp, Line, CircleShape)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) { Text("‹", fontSize = 20.sp, color = Ink, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        pack.name,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${pack.icons.size} 图标 · ${pack.adaptations.size} 适配 · v${pack.versionName}",
                        fontSize = 12.sp,
                        color = Muted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }

            // Tab 内容切换：淡入 + 轻微滑动，比硬切柔和
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 16 })
                        .togetherWith(fadeOut(tween(110)))
                },
                label = "editorTab",
            ) { t ->
                when (t) {
                    0 -> IconsTab(pack, viewModel, onOpenAdaptations = { tab = 1 })
                    1 -> AdaptTab(pack, viewModel)
                    2 -> AppearanceTab(pack, viewModel)
                    else -> ExportTab(pack, viewModel)
                }
            }
        }

        // 底栏：设置页可在液态玻璃 / Material Design 之间切换
        val useLiquidGlass by viewModel.useLiquidGlass.collectAsStateWithLifecycle()
        if (useLiquidGlass) {
            LiquidGlassBottomBar(
                tabs = TABS,
                selected = tab,
                onSelect = { tab = it },
                backdrop = backdrop,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            NavigationBar(
                containerColor = Surface,
                tonalElevation = 3.dp,
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                TABS.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = {
                            Icon(
                                t.icon,
                                contentDescription = t.label,
                            )
                        },
                        label = { Text(t.label, fontSize = 11.sp) },
                    )
                }
            }
        }
    }
}

// ============================== 图标 Tab ====================================

@Composable
private fun IconsTab(pack: Pack, viewModel: MainViewModel, onOpenAdaptations: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val pickPngs = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.importIcons(uris, onDone = { count ->
                toast(context, if (count > 0) "已导入 $count 个图标" else "没有导入任何图标（需要 PNG 格式）")
            })
        }
    }
    var renaming by remember { mutableStateOf<String?>(null) } // iconId
    var renameText by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<String?>(null) }
    // 点击瓦片弹出操作菜单（重命名 / 适配管理 / 删除），比裸露的"删除"小字更好按
    var actionFor by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "共 ${pack.icons.size} 个图标",
                fontSize = 13.sp, color = Muted,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { pickPngs.launch(arrayOf("image/png")) },
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("导入 PNG", fontSize = 14.sp)
            }
        }

        if (pack.icons.isEmpty()) {
            EmptyHint("还没有图标", "点击「导入 PNG」从相册或文件多选图片")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().padding(top = 8.dp),
            ) {
                items(pack.icons, key = { it.id }) { icon ->
                    val file = viewModel.iconFile(pack.id, icon.id)
                    val bmp = remember(icon.id) { decodeIconPng(file, 128) }
                    val adapted = pack.adaptations.any { it.iconId == icon.id }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .background(Surface, RoundedCornerShape(16.dp))
                            .clickable { actionFor = icon.id }
                            .padding(vertical = 8.dp),
                    ) {
                        Box(Modifier.size(56.dp)) {
                            Box(
                                Modifier.size(56.dp).padding(6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = icon.name,
                                        contentScale = ContentScale.Fit,
                                    )
                                }
                            }
                            // 已适配小绿点：该图标至少绑定了一条应用适配
                            if (adapted) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .size(9.dp)
                                        .background(Success, CircleShape)
                                        .border(1.5.dp, Surface, CircleShape),
                                )
                            }
                        }
                        Text(
                            icon.name,
                            fontSize = 11.sp,
                            color = Ink,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Text(
                            if (adapted) "已适配 ✓" else " ",
                            fontSize = 9.sp,
                            color = Success,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    // 图标操作菜单
    actionFor?.let { iconId ->
        val icon = pack.icons.firstOrNull { it.id == iconId }
        AlertDialog(
            onDismissRequest = { actionFor = null },
            title = { Text(icon?.name ?: iconId, fontSize = 17.sp, color = Ink) },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            actionFor = null
                            renaming = iconId
                            renameText = icon?.name ?: ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("重命名", color = Ink, fontSize = 14.sp) }
                    TextButton(
                        onClick = {
                            actionFor = null
                            onOpenAdaptations()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("适配管理 ›", color = Ink, fontSize = 14.sp) }
                    TextButton(
                        onClick = {
                            actionFor = null
                            deleting = iconId
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("删除", color = androidx.compose.ui.graphics.Color(0xFFB3261E), fontSize = 14.sp) }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { actionFor = null }) { Text("取消", color = Muted) }
            },
        )
    }

    // 重命名对话框
    if (renaming != null) {
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("重命名图标", fontSize = 17.sp, color = Ink) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    // 显式边框色：默认 outline 与卡片底色过于接近，未聚焦时几乎不可见
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Line,
                        cursorColor = Accent,
                        focusedLabelColor = Accent,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameIcon(renaming!!, renameText)
                    renaming = null
                }) { Text("保存", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) { Text("取消", color = Muted) }
            },
        )
    }

    // 删除确认对话框
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除图标？", fontSize = 17.sp, color = Ink) },
            text = { Text("「${pack.icons.firstOrNull { it.id == deleting }?.name ?: deleting}」将被移除，其适配关系一并删除。", color = Muted, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteIcon(deleting!!)
                    deleting = null
                    toast(context, "已删除图标")
                }) { Text("删除", color = androidx.compose.ui.graphics.Color(0xFFB3261E)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("取消", color = Muted) }
            },
        )
    }
}

// ============================== 适配 Tab ====================================

@Composable
private fun AdaptTab(pack: Pack, viewModel: MainViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val apps by viewModel.installedApps.collectAsStateWithLifecycle()
    var pickingIconFor by remember { mutableStateOf<AppInfo?>(null) }
    var removing by remember { mutableStateOf<Adaptation?>(null) }
    // 搜索：按应用名或包名过滤候选应用（不区分大小写）
    var query by rememberSaveable { mutableStateOf("") }
    // 手动添加适配（未安装应用）：先填包名信息，再挑图标
    var showCustomDialog by remember { mutableStateOf(false) }
    var customTarget by remember { mutableStateOf<CustomTarget?>(null) }

    LaunchedEffect(Unit) { viewModel.ensureAppsLoaded() }

    val filteredApps = apps.filter { app ->
        query.isBlank() ||
            app.label.contains(query, ignoreCase = true) ||
            app.packageName.contains(query, ignoreCase = true)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text(
            "已绑定 ${pack.adaptations.size} 条",
            fontSize = 13.sp, color = Muted,
            modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("搜索应用名或包名", fontSize = 13.sp, color = Muted) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            // 已绑定的适配清单：应用图标（未安装用首字母占位）+ 应用名 + 包名 + 绑定的包内图标
            if (pack.adaptations.isNotEmpty()) {
                item {
                    Text("绑定清单", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                }
                items(pack.adaptations, key = { "${it.iconId}-${it.packageName}-${it.activity}" }) { a ->
                    val iconName = pack.icons.firstOrNull { it.id == a.iconId }?.name ?: a.iconId
                    // 已安装的应用取真实图标；自定义（未安装）的用首字母占位
                    val boundApp = apps.firstOrNull { it.packageName == a.packageName }
                    val boundIconFile = viewModel.iconFile(pack.id, a.iconId)
                    val boundBmp = remember(a.iconId) { decodeIconPng(boundIconFile, 64) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Surface, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 目标应用图标
                        Box(
                            Modifier
                                .size(40.dp)
                                .background(Bg, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (boundApp?.icon != null) {
                                Image(
                                    bitmap = boundApp.icon.asImageBitmap(),
                                    contentDescription = a.appLabel,
                                    modifier = Modifier.size(30.dp),
                                )
                            } else {
                                Text(
                                    (a.appLabel.ifBlank { a.packageName }).firstOrNull()?.uppercase() ?: "?",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Muted,
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.appLabel.ifBlank { a.packageName }, fontSize = 14.sp, color = Ink, maxLines = 1)
                            Text(
                                a.packageName,
                                fontSize = 11.sp, color = Muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        // 绑定的包内图标缩略图
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .background(Bg, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (boundBmp != null) {
                                    Image(
                                        bitmap = boundBmp.asImageBitmap(),
                                        contentDescription = iconName,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                            Text(
                                iconName,
                                fontSize = 9.sp, color = Muted,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "解除",
                            fontSize = 12.sp, color = Accent,
                            modifier = Modifier.clickable { removing = a },
                        )
                    }
                }
            }

            // 手动添加适配：未安装应用也能绑定（自定义包名）
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Accent.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .border(1.dp, Accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .clickable { showCustomDialog = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = null,
                        tint = Accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("手动添加适配", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text(
                            "为未安装的应用自定义包名绑定图标",
                            fontSize = 11.sp, color = Muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            // 可绑定的应用列表
            item {
                Text(
                    "点击应用，为其选择包内图标",
                    fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (apps.isEmpty()) {
                item { EmptyHint("正在加载应用列表…", "或当前系统未返回可启动应用") }
            } else if (filteredApps.isEmpty() && query.isNotBlank()) {
                item { EmptyHint("没有匹配的应用", "换个关键词试试，搜索支持应用名和包名") }
            }
            items(filteredApps, key = { "${it.packageName}/${it.activity}" }) { app ->
                val bound = pack.adaptations.firstOrNull {
                    it.packageName == app.packageName && it.activity == app.activity
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Surface, RoundedCornerShape(14.dp))
                        .clickable { pickingIconFor = app }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 应用真实图标（加载失败用首字母占位）
                    Box(
                        Modifier
                            .size(40.dp)
                            .background(Bg, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (app.icon != null) {
                            Image(
                                bitmap = app.icon.asImageBitmap(),
                                contentDescription = app.label,
                                modifier = Modifier.size(30.dp),
                            )
                        } else {
                            Text(
                                app.label.firstOrNull()?.uppercase() ?: "?",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Muted,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(app.label, fontSize = 14.sp, color = Ink)
                        Text(app.packageName, fontSize = 11.sp, color = Muted, maxLines = 1)
                    }
                    // 绑定状态胶囊
                    Box(
                        Modifier
                            .background(
                                if (bound != null) Accent.copy(alpha = 0.12f) else Line,
                                RoundedCornerShape(100),
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            bound?.let { "已绑定" } ?: "绑定",
                            fontSize = 11.sp,
                            color = if (bound != null) Accent else Muted,
                        )
                    }
                }
            }
        }
    }

    // 为已安装应用挑图标的对话框
    pickingIconFor?.let { app ->
        PickIconDialog(
            title = "为「${app.label}」选择图标",
            pack = pack,
            viewModel = viewModel,
            onPicked = { icon ->
                viewModel.bindApp(icon.id, app)
                pickingIconFor = null
                toast(context, "${app.label} → ${icon.name} 已绑定")
            },
            onDismiss = { pickingIconFor = null },
        )
    }

    // 自定义包名：第一步填信息，第二步挑图标
    if (showCustomDialog) {
        CustomTargetDialog(
            onConfirm = { target ->
                showCustomDialog = false
                customTarget = target
            },
            onDismiss = { showCustomDialog = false },
        )
    }
    customTarget?.let { t ->
        PickIconDialog(
            title = "为「${t.label.ifBlank { t.packageName }}」选择图标",
            pack = pack,
            viewModel = viewModel,
            onPicked = { icon ->
                viewModel.bindCustom(icon.id, t.packageName, t.activity, t.label)
                customTarget = null
                toast(context, "${t.packageName} → ${icon.name} 已绑定")
            },
            onDismiss = { customTarget = null },
        )
    }

    // 解绑确认
    removing?.let { a ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("解除绑定？", fontSize = 17.sp, color = Ink) },
            text = { Text("${a.appLabel} → ${a.packageName}", color = Muted, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.unbind(a)
                    removing = null
                }) { Text("解除", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text("取消", color = Muted) }
            },
        )
    }
}

/** 挑图标对话框：为安装应用 / 自定义包名应用选择包内图标（共用）。 */
@Composable
private fun PickIconDialog(
    title: String,
    pack: Pack,
    viewModel: MainViewModel,
    onPicked: (IconItem) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 16.sp, color = Ink, maxLines = 2) },
        text = {
            if (pack.icons.isEmpty()) {
                Text("包内还没有图标，请先在「图标」页导入。", color = Muted, fontSize = 13.sp)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(260.dp),
                ) {
                    items(pack.icons, key = { it.id }) { icon ->
                        val file = viewModel.iconFile(pack.id, icon.id)
                        val bmp = remember(icon.id) { decodeIconPng(file, 96) }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { onPicked(icon) },
                        ) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = icon.name,
                                        contentScale = ContentScale.Fit,
                                    )
                                }
                            }
                            Text(icon.name, fontSize = 10.sp, color = Ink, maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = Muted) }
        },
    )
}

/** 手动添加适配的目标信息（未安装应用）。 */
private data class CustomTarget(
    val packageName: String,
    val activity: String,
    val label: String,
)

/** 自定义包名对话框：包名必填（格式校验），应用名与 Activity 可选。 */
@Composable
private fun CustomTargetDialog(
    onConfirm: (CustomTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    var pkg by rememberSaveable { mutableStateOf("") }
    var label by rememberSaveable { mutableStateOf("") }
    var activity by rememberSaveable { mutableStateOf("") }
    var showPkgError by rememberSaveable { mutableStateOf(false) }
    // Java 包名格式：字母开头、点分段、段字母开头，如 com.example.app
    val pkgRegex = remember { Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$") }
    val tfColors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Accent,
        unfocusedBorderColor = Line,
        cursorColor = Accent,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("手动添加适配", fontSize = 17.sp, color = Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pkg,
                    onValueChange = {
                        pkg = it
                        showPkgError = false
                    },
                    label = { Text("包名 *") },
                    placeholder = { Text("com.example.app", fontSize = 13.sp, color = Muted) },
                    singleLine = true,
                    isError = showPkgError,
                    supportingText = {
                        if (showPkgError) {
                            Text("包名格式不正确，示例：com.example.app", color = androidx.compose.ui.graphics.Color(0xFFB3261E), fontSize = 11.sp)
                        }
                    },
                    colors = tfColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("应用名称") },
                    placeholder = { Text("可选，显示在绑定清单里", fontSize = 13.sp, color = Muted) },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = activity,
                    onValueChange = { activity = it },
                    label = { Text("Activity") },
                    placeholder = { Text("默认使用 包名.MainActivity", fontSize = 13.sp, color = Muted) },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (pkgRegex.matches(pkg.trim())) {
                    onConfirm(CustomTarget(pkg.trim(), activity.trim(), label.trim()))
                } else {
                    showPkgError = true
                }
            }) { Text("下一步，选图标", color = Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = Muted) }
        },
    )
}

// ============================== 外观 Tab ====================================
@Composable
private fun AppearanceTab(pack: Pack, viewModel: MainViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // 表单初值来自当前包；保存后 ViewModel 会 reload，输入框保持本地状态避免打断输入
    var name by rememberSaveable(pack.id) { mutableStateOf(pack.name) }
    var author by rememberSaveable(pack.id) { mutableStateOf(pack.author) }
    var description by rememberSaveable(pack.id) { mutableStateOf(pack.description) }
    var versionName by rememberSaveable(pack.id) { mutableStateOf(pack.versionName) }
    var appId by rememberSaveable(pack.id) { mutableStateOf(pack.applicationId) }
    var scale by rememberSaveable(pack.id) { mutableStateOf(pack.scaleFactor.toString()) }
    var email by rememberSaveable(pack.id) { mutableStateOf(pack.requestEmail) }
    var saved by remember { mutableStateOf(false) }

    val pickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let {
        viewModel.setLauncherIcon(it, onDone = { ok ->
            toast(context, if (ok) "启动图标已更新" else "设置失败（需要 PNG 格式）")
        })
    } }
    var pendingMaskKind by remember { mutableStateOf<String?>(null) }
    val pickMask = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val kind = pendingMaskKind
        pendingMaskKind = null
        if (kind != null && uri != null) {
            viewModel.setMask(kind, uri, onDone = { ok ->
                toast(context, if (ok) "遮罩 $kind 已更新" else "设置失败（需要 PNG 格式）")
            })
        }
    }
    val pickWallpaper = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let {
        viewModel.addWallpaper(it, onDone = { ok ->
            toast(context, if (ok) "已添加壁纸" else "添加失败（最多 5 张，需要 PNG 格式）")
        })
    } }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }
        item {
            Field("图标包名称", name) { name = it; saved = false }
        }
        item { Field("作者", author) { author = it; saved = false } }
        item { Field("描述", description) { description = it; saved = false } }
        item { Field("版本名", versionName) { versionName = it; saved = false } }
        item {
            Field(
                "应用包名（留空自动生成：${pack.effectiveApplicationId()}）",
                appId,
            ) { appId = it; saved = false }
        }
        item { Field("图标缩放比例（0.5 ~ 1.5）", scale) { scale = it; saved = false } }
        item { Field("申请适配邮箱", email) { email = it; saved = false } }
        item {
            Button(
                onClick = {
                    val s = scale.toFloatOrNull()?.coerceIn(0.5f, 1.5f) ?: pack.scaleFactor
                    viewModel.updateCurrentPack { p ->
                        p.name = name.trim().ifBlank { p.name }
                        p.author = author.trim()
                        p.description = description.trim()
                        p.versionName = versionName.trim().ifBlank { "1.0" }
                        p.applicationId = appId.trim()
                        p.scaleFactor = s
                        p.requestEmail = email.trim()
                    }
                    saved = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) { Text("保存", fontSize = 15.sp) }
        }
        if (saved) {
            item {
                Text("已保存 ✓", fontSize = 13.sp, color = Accent, modifier = Modifier.padding(top = 4.dp))
            }
        }

        // ---- 启动图标 ----
        item {
            SectionTitle("启动图标", "导出 APK 的桌面图标")
            ImageUploadTile(
                "启动图标",
                file = viewModel.launcherIconFile(pack.id),
                onClick = {
                    pickLauncher.launch(arrayOf("image/png"))
                },
            )
        }

        // ---- 遮罩三格 ----
        item {
            SectionTitle(
                "遮罩（可选）",
                "iconback 底图 / iconmask 形状 / iconupon 高光，叠加渲染图标",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("iconback", "iconmask", "iconupon").forEach { kind ->
                    ImageUploadTile(
                        kind,
                        file = viewModel.maskFile(pack.id, kind),
                        onClick = {
                            pendingMaskKind = kind
                            pickMask.launch(arrayOf("image/png"))
                        },
                        onLongClick = { viewModel.clearMask(kind) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // ---- 壁纸 ----
        item {
            SectionTitle("壁纸（最多 5 张）", "导出到图标包的壁纸页")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (0 until pack.wallpaperCount).forEach { index ->
                    val file = viewModel.wallpaperFile(pack.id, index)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(72.dp)
                            .background(Surface, RoundedCornerShape(12.dp))
                            .clickable { viewModel.deleteWallpaper(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = remember(file?.absolutePath, pack.wallpaperCount) {
                            file?.let { decodeIconPng(it, 144) }
                        }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "壁纸 $index",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
                if (pack.wallpaperCount < 5) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(72.dp)
                            .background(Surface.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .border(1.dp, Line, RoundedCornerShape(12.dp))
                            .clickable { pickWallpaper.launch(arrayOf("image/png")) },
                        contentAlignment = Alignment.Center,
                    ) { Text("+", fontSize = 22.sp, color = Muted) }
                }
            }
        }
        item { Text("长按遮罩格清除；点击壁纸删除", fontSize = 11.sp, color = Muted) }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun SectionTitle(title: String, hint: String) {
    Column(Modifier.padding(top = 12.dp)) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(hint, fontSize = 11.sp, color = Muted, modifier = Modifier.padding(top = 2.dp))
    }
}

/** 图片上传格：有图显示缩略图，无图显示 + 提示。长按清除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImageUploadTile(
    label: String,
    file: java.io.File?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val bmp = remember(file?.absolutePath) { file?.let { decodeIconPng(it, 144) } }
    Column(
        modifier
            .background(Surface, RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text("+", fontSize = 20.sp, color = Muted)
            }
        }
        Text(label, fontSize = 10.sp, color = Muted, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Field(label: String, value: String, onValue: (String) -> Unit) {
    Column {
        Text(label, fontSize = 12.sp, color = Muted, modifier = Modifier.padding(bottom = 4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValue,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
        )
    }
}

// ============================== 导出 Tab ====================================

/** 导出四步的固定名称，与 PackExporter 的 step 1~4 一一对应。 */
private val EXPORT_STEPS = listOf("校验", "注入", "打包", "签名")

/** 四步圆点进度：已完成的步填色打勾，当前步描边高亮，未到的步灰显。 */
@Composable
private fun StepDots(currentStep: Int) {
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EXPORT_STEPS.forEachIndexed { index, label ->
            val n = index + 1
            val done = n < currentStep
            val current = n == currentStep
            Box(
                Modifier.size(30.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(26.dp)
                        .then(
                            when {
                                done -> Modifier.background(Accent, androidx.compose.foundation.shape.CircleShape)
                                current -> Modifier.border(2.dp, Accent, androidx.compose.foundation.shape.CircleShape)
                                else -> Modifier.border(2.dp, Line, androidx.compose.foundation.shape.CircleShape)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (done) "✓" else "$n",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            done -> Surface
                            current -> Accent
                            else -> Muted
                        },
                    )
                }
            }
            if (n < EXPORT_STEPS.size) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(2.dp)
                        .background(if (n < currentStep) Accent else Line),
                )
            }
        }
    }
    // 步骤名行
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
    ) {
        EXPORT_STEPS.forEachIndexed { index, label ->
            val n = index + 1
            Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                Text(
                    label,
                    fontSize = 10.sp,
                    color = if (n <= currentStep) Ink else Muted,
                )
            }
            if (n < EXPORT_STEPS.size) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun ExportTab(pack: Pack, viewModel: MainViewModel) {
    val state by viewModel.export.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        InfoCard(
            title = "导出信息",
            lines = listOf(
                "名称：${pack.name}",
                "包名：${pack.effectiveApplicationId()}",
                "版本：v${pack.versionName}（code ${pack.versionCode}）",
                "图标：${pack.icons.size} 个 · 适配 ${pack.adaptations.size} 条",
                "签名：首次导出自动生成 RSA-2048 身份并持久复用",
            ),
        )

        when (val s = state) {
            is ExportState.Idle -> {
                Button(
                    onClick = { viewModel.startExport() },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                ) { Text("导出已签名 APK", fontSize = 15.sp) }
            }
            is ExportState.Running -> {
                StepDots(currentStep = s.step)
                Text(
                    "第 ${s.step}/4 步：${s.label}",
                    fontSize = 13.sp, color = Muted,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            is ExportState.Error -> {
                Text(
                    "导出失败",
                    fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Accent,
                    modifier = Modifier.padding(top = 16.dp),
                )
                Text(
                    s.message,
                    fontSize = 12.sp, color = Muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
                OutlinedButton(
                    onClick = { viewModel.resetExport() },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("重试", color = Ink) }
            }
            is ExportState.Done -> {
                Text(
                    "导出完成 ✓",
                    fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Accent,
                    modifier = Modifier.padding(top = 16.dp),
                )
                Text(
                    s.apk.name,
                    fontSize = 12.sp, color = Muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
                ShareApkButton(s.apk)
                OutlinedButton(
                    onClick = { viewModel.resetExport() },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("再次导出", color = Ink) }
            }
        }
    }
}

@Composable
private fun ShareApkButton(apk: java.io.File) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { }
    Button(
        onClick = {
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.exports",
                apk,
            )
            val send = Intent(Intent.ACTION_SEND)
                .setType("application/vnd.android.package-archive")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            launcher.launch(Intent.createChooser(send, "分享图标包 APK"))
        },
        colors = ButtonDefaults.buttonColors(containerColor = Accent),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
    ) { Text("安装 / 分享 APK", fontSize = 15.sp) }
}

// ============================== 公共小组件 ==================================

@Composable
private fun EmptyHint(title: String, hint: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(hint, fontSize = 13.sp, color = Muted, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun InfoCard(title: String, lines: List<String>) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Surface, RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
        HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 10.dp))
        lines.forEach {
            Text(it, fontSize = 13.sp, color = Muted, modifier = Modifier.padding(vertical = 3.dp))
        }
    }
}
