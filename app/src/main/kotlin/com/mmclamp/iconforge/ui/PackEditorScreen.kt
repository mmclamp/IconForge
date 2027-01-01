package com.mmclamp.iconforge.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mmclamp.iconforge.data.Adaptation
import com.mmclamp.iconforge.data.IconItem
import com.mmclamp.iconforge.data.Pack
import com.mmclamp.iconforge.ui.theme.Accent
import com.mmclamp.iconforge.ui.theme.AccentSoft
import com.mmclamp.iconforge.ui.theme.Bg
import com.mmclamp.iconforge.ui.theme.Ink
import com.mmclamp.iconforge.ui.theme.Line
import com.mmclamp.iconforge.ui.theme.Muted
import com.mmclamp.iconforge.ui.theme.Success
import com.mmclamp.iconforge.ui.theme.Surface
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import kotlin.math.abs
import kotlin.math.roundToInt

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

/** 安装导出的 APK。要点：
 * 1. manifest 必须声明 REQUEST_INSTALL_PACKAGES，否则 intent 被系统静默丢弃（点了没反应）；
 * 2. 首次使用需「安装未知应用」授权：未授权时 ColorOS 会静默吞掉安装请求（连确认页都不弹），
 *    先带用户去本应用的授权开关页，允许一次后续直接走安装流程；
 * 3. 走 ACTION_INSTALL_PACKAGE + FileProvider URI（本 ROM 实测可用）；
 *    PackageInstaller 会话方案在此 ROM 上 commit 成功但确认页从不出现，弃用。 */
private fun installApk(context: android.content.Context, apk: java.io.File) {
    if (!context.packageManager.canRequestPackageInstalls()) {
        val consent = Intent(
            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        )
        runCatching { context.startActivity(consent) }
            .onFailure { toast(context, "请在系统设置中允许本应用「安装未知应用」后重试") }
        return
    }
    val uri = androidx.core.content.FileProvider.getUriForFile(
        context,
        "${context.packageName}.exports",
        apk,
    )
    val install = Intent(Intent.ACTION_INSTALL_PACKAGE)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(install) }
        .onFailure { toast(context, "无法启动安装器：${it.message ?: "未知错误"}") }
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
    // Pager 驱动 Tab：内容区可左右滑动切换；rememberPagerState 自带 saveable，旋转后停留原 Tab
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState { TABS.size }
    // Tab 切走时 Pager 会回收离屏页组合；用 SaveableStateHolder 按 Tab 保留其表单状态，
    // 否则「外观」等页面里未保存的输入会在切回来时被重置为 pack 的旧值。
    val saveableStateHolder = rememberSaveableStateHolder()
    val backdrop = rememberLayerBackdrop()
    // 平滑落位：点击 Tab、拖动松手、滑动松手共用同一 spring 规格（无过冲，不回弹）
    val bouncySnap = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        )
    }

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

            // 内容区左右滑动切换 Tab；指示器由 Pager offset 驱动跟手，松手 Q 弹落位。
            // 离屏页保持组合，配合 SaveableStateHolder 保留各页表单状态。
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = TABS.size - 1,
            ) { page ->
                saveableStateHolder.SaveableStateProvider(page) {
                    // 移出视野的页面随位移距离淡隐：快速切换/跨页甩动时相邻页不再拖影。
                    // graphicsLayer lambda 内读 Pager 状态：每帧只改层 alpha，不触发重组。
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val distance = abs(
                                    pagerState.currentPage - page +
                                        pagerState.currentPageOffsetFraction,
                                )
                                alpha = 1f - distance.coerceIn(0f, 1f)
                            },
                    ) {
                        when (page) {
                            0 -> IconsTab(pack, viewModel, onOpenAdaptations = {
                                scope.launch { pagerState.animateScrollToPage(1, 0f, bouncySnap) }
                            })
                            1 -> AdaptTab(pack, viewModel)
                            2 -> AppearanceTab(pack, viewModel)
                            else -> ExportTab(pack, viewModel)
                        }
                    }
                }
            }
        }

        // 底栏：设置页可在液态玻璃 / Material Design 之间切换。
        // 按住底栏拖动：内容实时跟手（scrollToPage 整数页 + 小数偏移），
        // 松手落到哪个 Tab 就 spring 落位。
        var barDragProgress by remember { mutableStateOf<Float?>(null) }
        val useLiquidGlass by viewModel.useLiquidGlass.collectAsStateWithLifecycle()
        if (useLiquidGlass) {
            LiquidGlassBottomBar(
                tabs = TABS,
                selected = barDragProgress?.roundToInt()?.coerceIn(0, TABS.size - 1)
                    ?: pagerState.currentPage,
                onSelect = { page ->
                    barDragProgress = null // 点击确认：清掉预览，选中态交回 Pager
                    scope.launch { pagerState.animateScrollToPage(page, 0f, bouncySnap) }
                },
                backdrop = backdrop,
                // 指示器位置 = Pager 连续位置（内容滑动 1:1 跟手）；按住底栏拖动时显示
                // 由底栏内部接管（贴手 + REACH/GLIDE 手感），拖动过程只做高亮预览，
                // 内容页不跟着切，松手才落到对应页。
                selectedProgress = pagerState.currentPage + pagerState.currentPageOffsetFraction,
                onDragProgress = { barDragProgress = it },
                onDragEnd = { target ->
                    barDragProgress = null
                    // 松手才切页：spring 落位滑向落点 Tab；底栏指示器同步 GLIDE，
                    // 两边收敛后无缝交还跟随。
                    scope.launch { pagerState.animateScrollToPage(target, 0f, bouncySnap) }
                },
                // 按下预览后触摸未成形（划出边界/被取消）：回滚按下时的高亮
                onPreviewCancel = { barDragProgress = null },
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
                        selected = pagerState.currentPage == i,
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(i, 0f, bouncySnap) }
                        },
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

    Box(Modifier.fillMaxSize()) {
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
            }

        if (pack.icons.isEmpty()) {
            EmptyHint("还没有图标", "点右下角「导入 PNG」从相册或文件多选图片")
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

        // 右下角：导入 PNG（圆形 FAB，悬浮于玻璃底栏上方，仅图标 Tab 显示）
        val pngFabInteraction = remember { MutableInteractionSource() }
        val iconsLiquid by viewModel.useLiquidGlass.collectAsStateWithLifecycle()
        FloatingActionButton(
            onClick = { pickPngs.launch(arrayOf("image/png")) },
            interactionSource = pngFabInteraction,
            shape = CircleShape,
            containerColor = Accent,
            contentColor = androidx.compose.ui.graphics.Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .fabLiquidPress(iconsLiquid, pngFabInteraction),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "导入 PNG")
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

private fun appKey(app: AppInfo): String = "${app.packageName}/${app.activity}"

@Composable
private fun AdaptTab(pack: Pack, viewModel: MainViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // 顶部二级玻璃 Tab 需要独立 backdrop：drawBackdrop 必须采样同层的兄弟内容层，
    // 放在 layerBackdrop 内部会采不到背景，玻璃胶囊就消失了。
    val subBackdrop = rememberLayerBackdrop()
    val apps by viewModel.installedApps.collectAsStateWithLifecycle()
    val pending by viewModel.pendingApps.collectAsStateWithLifecycle()
    var pickingIconFor by remember { mutableStateOf<AppInfo?>(null) }
    var removing by remember { mutableStateOf<Adaptation?>(null) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var subTab by rememberSaveable(pack.id) { mutableIntStateOf(0) }
    // 自定义适配（未安装应用）：先填包名信息，再挑图标
    var showCustomDialog by remember { mutableStateOf(false) }
    var customTarget by remember { mutableStateOf<CustomTarget?>(null) }

    LaunchedEffect(Unit) { viewModel.ensureAppsLoaded() }

    val adaptedKeys = pack.adaptations.map { "${it.packageName}/${it.activity}" }.toSet()
    val pendingKeys = pending.map(::appKey).toSet()
    val candidates = apps.filterNot { appKey(it) in adaptedKeys || appKey(it) in pendingKeys }
    val subTabs = listOf(
        BottomTab("已适配 (${pack.adaptations.size})", Icons.Outlined.CheckCircle),
        BottomTab("待适配 (${pending.size})", Icons.Outlined.Schedule),
    )

    Box(Modifier.fillMaxSize()) {
        // 内容层：作为顶部玻璃 Tab 的采样背景
        Column(Modifier.fillMaxSize().layerBackdrop(subBackdrop).padding(horizontal = 20.dp)) {
            Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.CenterStart) {
                Text("适配管理", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
            }

            // 两个明确操作：适配本机应用 / 自定义适配
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(AccentSoft, RoundedCornerShape(14.dp))
                        .border(1.dp, Accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clickable {
                            viewModel.ensureAppsLoaded()
                            pickerOpen = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Apps, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("适配本机应用", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Accent)
                    }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Surface, RoundedCornerShape(14.dp))
                        .border(1.dp, Line, RoundedCornerShape(14.dp))
                        .clickable { showCustomDialog = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("自定义适配", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
                    }
                }
            }

            Spacer(Modifier.height(64.dp)) // 12dp 间距 + 52dp 悬浮玻璃 Tab

            when (subTab) {
                0 -> AdaptedList(
                    pack = pack,
                    apps = apps,
                    viewModel = viewModel,
                    onRebind = { a ->
                        val matched = apps.firstOrNull { it.packageName == a.packageName && it.activity == a.activity }
                        if (matched != null) {
                            pickingIconFor = matched
                        } else {
                            customTarget = CustomTarget(a.packageName, a.activity, a.appLabel)
                        }
                    },
                    onRemove = { removing = it },
                )
                else -> PendingList(
                    pending = pending,
                    onClick = { pickingIconFor = it },
                    onPickApps = { pickerOpen = true },
                )
            }
        }

        // 与底栏同款透明玻璃二级 Tab 悬浮在内容层之上（弹簧指示器 + 缩放 Q 弹动画）
        LiquidGlassSubTabBar(
            tabs = subTabs,
            selected = subTab,
            onSelect = { subTab = it },
            backdrop = subBackdrop,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 96.dp),
        )
    }

    // 本机应用多选弹窗：可搜索、可全选 → 加入待适配
    if (pickerOpen) {
        AppPickerDialog(
            apps = candidates,
            onAdd = { selected ->
                viewModel.addPendingApps(selected)
                pickerOpen = false
                subTab = 1
                toast(context, "已加入 ${selected.size} 个待适配应用")
            },
            onDismiss = { pickerOpen = false },
        )
    }

    // 为待适配 / 已适配应用挑图标的对话框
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

/** 已适配列表：应用名 + 包名 + 绑定图标，点击行可改绑图标，右侧可解除。 */
@Composable
private fun AdaptedList(
    pack: Pack,
    apps: List<AppInfo>,
    viewModel: MainViewModel,
    onRebind: (Adaptation) -> Unit,
    onRemove: (Adaptation) -> Unit,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        if (pack.adaptations.isEmpty()) {
            item { EmptyHint("还没有已适配的应用", "点击「适配本机应用」勾选应用加入待适配后再选图标") }
        }
        items(pack.adaptations, key = { "${it.iconId}-${it.packageName}-${it.activity}" }) { a ->
            val iconName = pack.icons.firstOrNull { it.id == a.iconId }?.name ?: a.iconId
            val boundApp = apps.firstOrNull { it.packageName == a.packageName }
            val boundIconFile = viewModel.iconFile(pack.id, a.iconId)
            val boundBmp = remember(a.iconId) { decodeIconPng(boundIconFile, 64) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Surface, RoundedCornerShape(14.dp))
                    .clickable { onRebind(a) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).background(Bg, RoundedCornerShape(10.dp)),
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
                            fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Muted,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.appLabel.ifBlank { a.packageName }, fontSize = 14.sp, color = Ink, maxLines = 1)
                    Text(
                        a.packageName,
                        fontSize = 11.sp, color = Muted, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Text(
                        "图标：${iconName} ›",
                        fontSize = 11.sp, color = Accent, maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Box(
                    Modifier.size(36.dp).background(Bg, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (boundBmp != null) {
                        Image(
                            bitmap = boundBmp.asImageBitmap(),
                            contentDescription = iconName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "解除",
                    fontSize = 12.sp, color = Muted,
                    modifier = Modifier.clickable { onRemove(a) },
                )
            }
        }
    }
}

/** 待适配列表：点击条目即可为其选择包内图标，完成后移入「已适配」。 */
@Composable
private fun PendingList(
    pending: List<AppInfo>,
    onClick: (AppInfo) -> Unit,
    onPickApps: () -> Unit,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        if (pending.isEmpty()) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(top = 32.dp)) {
                    Text("待适配列表为空", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text("点击「适配本机应用」勾选要适配的应用", fontSize = 13.sp, color = Muted, modifier = Modifier.padding(top = 6.dp))
                    TextButton(onClick = onPickApps, modifier = Modifier.padding(top = 8.dp)) {
                        Text("适配本机应用", color = Accent, fontSize = 14.sp)
                    }
                }
            }
        }
        items(pending, key = ::appKey) { app ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Surface, RoundedCornerShape(14.dp))
                    .clickable { onClick(app) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).background(Bg, RoundedCornerShape(10.dp)),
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
                            fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Muted,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, fontSize = 14.sp, color = Ink, maxLines = 1)
                    Text(
                        app.packageName,
                        fontSize = 11.sp, color = Muted, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Text("选图标 ›", fontSize = 12.sp, color = Accent)
            }
        }
    }
}

/** 应用多选弹窗：可搜索、可全选，勾选后一次性加入「待适配」。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppPickerDialog(
    apps: List<AppInfo>,
    onAdd: (List<AppInfo>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
    val filtered = apps.filter { app ->
        query.isBlank() ||
            app.label.contains(query, ignoreCase = true) ||
            app.packageName.contains(query, ignoreCase = true)
    }
    val selectedApps = apps.filter { appKey(it) in selected }
    val allFilteredSelected = filtered.isNotEmpty() && filtered.all { appKey(it) in selected }

    // 打开即展开到内容高度；外层限制约 86% 屏高（既够高又不至于全屏），列表自适应剩余空间
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Surface,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            val sheetHeight = maxHeight * 0.86f
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(sheetHeight),
            ) {
                // 顶部操作行：标题 + 取消；「加入待适配」也放顶部，列表很长时按钮始终可见
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "适配本机应用",
                        fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismiss) { Text("取消", color = Muted, fontSize = 13.sp) }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("搜索应用名或包名", fontSize = 13.sp, color = Muted) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = Muted, modifier = Modifier.size(20.dp))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        enabled = filtered.isNotEmpty(),
                        onClick = {
                            val keys = filtered.map(::appKey).toSet()
                            selected = if (allFilteredSelected) selected - keys else selected + keys
                        },
                    ) { Text(if (allFilteredSelected) "取消全选" else "全选", color = Accent, fontSize = 13.sp) }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "已勾选 ${selectedApps.size} 个 · 共 ${filtered.size} 个可选",
                        fontSize = 12.sp, color = Muted, modifier = Modifier.weight(1f),
                    )
                    Button(
                        enabled = selectedApps.isNotEmpty(),
                        onClick = { onAdd(selectedApps) },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) { Text("加入待适配 (${selectedApps.size})", fontSize = 13.sp) }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyHint(
                            if (apps.isEmpty()) "没有可添加的应用" else "没有匹配的应用",
                            if (apps.isEmpty()) "应用均已加入待适配或已完成适配" else "换个关键词试试，支持应用名与包名",
                        )
                    }
                }
                items(filtered, key = ::appKey) { app ->
                    val key = appKey(app)
                    val checked = key in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                selected = if (checked) selected - key else selected + key
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Box(
                            Modifier.size(36.dp).background(Bg, RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (app.icon != null) {
                                Image(
                                    bitmap = app.icon.asImageBitmap(),
                                    contentDescription = app.label,
                                    modifier = Modifier.size(28.dp),
                                )
                            } else {
                                Text(
                                    app.label.firstOrNull()?.uppercase() ?: "?",
                                    fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Muted,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontSize = 14.sp, color = Ink, maxLines = 1)
                            Text(
                                app.packageName,
                                fontSize = 11.sp, color = Muted, maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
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
    // 设置行交互：editing 记录正在编辑的字段键（null = 无弹窗），弹窗确定即写回当前包
    var editing by remember(pack.id) { mutableStateOf<String?>(null) }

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

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        // ---- 包信息 ----
        item {
            AppearanceGroup("包信息") {
                AppearanceRow("图标包名称", pack.name) { editing = "name" }
                RowDivider()
                AppearanceRow("作者", pack.author.ifBlank { "未设置" }) { editing = "author" }
                RowDivider()
                AppearanceRow("描述", pack.description.ifBlank { "未设置" }) { editing = "desc" }
            }
        }

        // ---- 版本与包名（写进导出 APK 的 Manifest）----
        item {
            AppearanceGroup("版本与包名") {
                AppearanceRow("版本名", pack.versionName) { editing = "version" }
                RowDivider()
                AppearanceRow("应用包名", pack.applicationId.ifBlank { "自动生成" }) { editing = "appid" }
                RowDivider()
                AppearanceRow("图标缩放", pack.scaleFactor.toString()) { editing = "scale" }
            }
        }

        // ---- 找到我：联系邮箱随包导出，展示在图标包「关于」页并接收适配申请 ----
        item {
            AppearanceGroup("找到我", "邮箱会显示在图标包「关于」页，也是用户申请图标适配的收件地址") {
                AppearanceRow("联系邮箱", pack.requestEmail.ifBlank { "未设置" }) { editing = "email" }
            }
        }

        // ---- 启动图标 ----
        item {
            AppearanceGroup("启动图标", "导出 APK 的桌面图标，建议 512×512 以上 PNG，正方形无圆角") {
                val launcherFile = viewModel.launcherIconFile(pack.id)
                val launcherBmp = remember(launcherFile?.absolutePath) { launcherFile?.let { decodeIconPng(it, 192) } }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 72dp 大预览框：比遮罩小格直观
                    Box(
                        Modifier
                            .size(72.dp)
                            .background(Bg, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (launcherBmp != null) {
                            Image(
                                bitmap = launcherBmp.asImageBitmap(),
                                contentDescription = "启动图标",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(56.dp),
                            )
                        } else {
                            Text("+", fontSize = 24.sp, color = Muted)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (launcherBmp != null) "已设置" else "未设置",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (launcherBmp != null) Success else Ink,
                        )
                        Text(
                            "正方形无圆角，由系统遮罩成圆角",
                            fontSize = 11.sp, color = Muted, modifier = Modifier.padding(top = 2.dp),
                        )
                        Button(
                            onClick = { pickLauncher.launch(arrayOf("image/png")) },
                            colors = ButtonDefaults.buttonColors(containerColor = Accent),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.padding(top = 8.dp),
                        ) { Text(if (launcherBmp != null) "更换图标" else "选择 PNG", fontSize = 13.sp) }
                    }
                }
            }
        }

        // ---- 遮罩三格 ----
        item {
            AppearanceGroup("遮罩（可选）", "iconback 底图 / iconmask 形状 / iconupon 高光，叠加渲染图标") {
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
                Text("长按遮罩格清除", fontSize = 11.sp, color = Muted, modifier = Modifier.padding(top = 8.dp))
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }

    // 编辑弹窗：确定即写回当前图标包（设置行交互，没有整页保存按钮）
    editing?.let { key ->
        val (dlgTitle, initial, hint) = when (key) {
            "name" -> Triple("图标包名称", pack.name, null)
            "author" -> Triple("作者", pack.author, null)
            "desc" -> Triple("描述", pack.description, null)
            "version" -> Triple("版本名", pack.versionName, null)
            "appid" -> Triple("应用包名", pack.applicationId, "留空自动生成：${pack.effectiveApplicationId()}")
            "scale" -> Triple("图标缩放比例", pack.scaleFactor.toString(), "0.5 ~ 1.5，超出自动收敛")
            else -> Triple("联系邮箱", pack.requestEmail, null)
        }
        AppearanceEditDialog(
            title = dlgTitle,
            initial = initial,
            hint = hint,
            onConfirm = { v ->
                viewModel.updateCurrentPack { p ->
                    when (key) {
                        "name" -> p.name = v.trim().ifBlank { p.name }
                        "author" -> p.author = v.trim()
                        "desc" -> p.description = v.trim()
                        "version" -> p.versionName = v.trim().ifBlank { "1.0" }
                        "appid" -> p.applicationId = v.trim()
                        "scale" -> p.scaleFactor =
                            v.toFloatOrNull()?.coerceIn(0.5f, 1.5f) ?: p.scaleFactor
                        else -> p.requestEmail = v.trim()
                    }
                }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

/**
 * 外观分组卡：小节标签 + 可选提示 + 无描边圆角卡（与设置页同款 M3 分组样式），
 * 卡内容整体 16dp 内边距。
 */
@Composable
private fun AppearanceGroup(label: String, hint: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, fontSize = 13.sp, color = Muted, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        if (hint != null) {
            Text(hint, fontSize = 11.sp, color = Muted, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(Surface, RoundedCornerShape(20.dp))
                .padding(16.dp),
        ) { content() }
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

/** 外观设置行：紧凑单行（标题 + 当前值），点击弹窗编辑。 */
@Composable
private fun AppearanceRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 14.sp, color = Ink)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            fontSize = 12.sp,
            color = Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 外观行分隔线：左内缩到文字起始位置。 */
@Composable
private fun RowDivider() {
    HorizontalDivider(
        Modifier.padding(start = 16.dp),
        thickness = 1.dp,
        color = Line.copy(alpha = 0.55f),
    )
}

/** 外观编辑弹窗：单字段输入，确定即写回（onConfirm）。 */
@Composable
private fun AppearanceEditDialog(
    title: String,
    initial: String,
    hint: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                supportingText = if (hint != null) {
                    { Text(hint, fontSize = 11.sp, color = Muted) }
                } else null,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) { Text("确定", color = Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = Muted) }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = Surface,
    )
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ExportTab(pack: Pack, viewModel: MainViewModel) {
    val state by viewModel.export.collectAsStateWithLifecycle()
    val exported by viewModel.exportedApks.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    // 进入导出页/导出完成后刷新列表
    LaunchedEffect(state) { viewModel.refreshExportedApks() }
    var deletingApk by remember { mutableStateOf<java.io.File?>(null) }
    // 刚导出的 APK：列表里高亮它，代替原「导出完成」大按钮
    val doneApk = (state as? ExportState.Done)?.apk

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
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
                is ExportState.Idle -> {}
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
                }
            }

            // 已导出 APK 管理：文件名 + 大小/日期 + 分享/删除
            Text(
                "已导出（${exported.size}）",
                fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink,
                modifier = Modifier.padding(top = 24.dp, bottom = 4.dp),
            )
            if (exported.isEmpty()) {
                Text("还没有导出过 APK；点右下角「导出 APK」生成", fontSize = 12.sp, color = Muted)
            } else {
                exported.forEach { apk ->
                    ExportedApkRow(
                        apk = apk,
                        highlighted = apk == doneApk,
                        onDelete = { deletingApk = apk },
                    )
                }
            }
        }

        // 右下角导出圆形 FAB：随导出状态切换（进行中转圈禁用，失败重试）；
        // 长按显示用途提示 + 按钮 Q 弹一下。
        // 定位必须挂在外层 Box 上：TooltipBox 会把 modifier 用到自己的浮层布局，
        // 直接挂它身上 align 会失效（FAB 掉到左上角）。
        val running = state is ExportState.Running
        val liquid by viewModel.useLiquidGlass.collectAsStateWithLifecycle()
        val fabScale = remember { Animatable(1f) }
        val fabScope = rememberCoroutineScope()
        val fabPressInteraction = remember { MutableInteractionSource() }
        Box(Modifier.align(Alignment.BottomEnd)) {
            TooltipBox(
                positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                tooltip = {
                    PlainTooltip { Text("导出 APK：打包图标并签名生成图标包") }
                },
                state = rememberTooltipState(),
            ) {
                FloatingActionButton(
                    onClick = {
                        if (running) return@FloatingActionButton
                        when (state) {
                            is ExportState.Error -> {
                                viewModel.resetExport()
                                viewModel.startExport()
                            }
                            else -> viewModel.startExport()
                        }
                    },
                    interactionSource = fabPressInteraction,
                    shape = CircleShape,
                    containerColor = Accent.copy(alpha = if (running) 0.5f else 1f),
                    contentColor = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier
                        .padding(16.dp)
                        .fabLiquidPress(liquid, fabPressInteraction)
                        .graphicsLayer { scaleX = fabScale.value; scaleY = fabScale.value }
                        .combinedClickable(
                            interactionSource = null,
                            indication = null,
                            // 长按：提示弹出的同时按钮压扁回弹（Q 弹）
                            onLongClick = {
                                fabScope.launch {
                                    fabScale.snapTo(0.85f)
                                    fabScale.animateTo(
                                        1f,
                                        spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    )
                                }
                            },
                            onClick = {},
                        ),
                ) {
                    if (running) {
                        CircularProgressIndicator(
                            color = androidx.compose.ui.graphics.Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Icon(Icons.Outlined.IosShare, contentDescription = "导出 APK")
                    }
                }
            }
        }
    }

    // 删除已导出 APK 的确认框
    deletingApk?.let { apk ->
        AlertDialog(
            onDismissRequest = { deletingApk = null },
            title = { Text("删除 APK？", fontSize = 17.sp, color = Ink) },
            text = { Text("「${apk.name}」将被删除；再次导出即可重新生成。", fontSize = 14.sp, color = Muted) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteExportedApk(apk)
                    deletingApk = null
                }) { Text("删除", color = androidx.compose.ui.graphics.Color(0xFFB3261E)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingApk = null }) { Text("取消", color = Muted) }
            },
        )
    }
}

/** 已导出 APK 行：名称 + 大小/日期 + 行内「分享」「安装」「删除」；刚导出的高亮。 */
@Composable
private fun ExportedApkRow(apk: java.io.File, highlighted: Boolean, onDelete: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val shareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(
                if (highlighted) Accent.copy(alpha = 0.10f)
                else androidx.compose.ui.graphics.Color.Transparent,
                RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    apk.name,
                    fontSize = 13.sp, color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // 大小与日期各占一行：挤一行会被三个操作按钮压到换行
                Text(
                    String.format(java.util.Locale.US, "%.1f MB", apk.length() / 1048576.0),
                    fontSize = 11.sp, color = Muted,
                )
                Text(
                    java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
                        .format(java.util.Date(apk.lastModified())),
                    fontSize = 11.sp, color = Muted,
                )
            }
            TextButton(onClick = {
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.exports",
                    apk,
                )
                val send = Intent(Intent.ACTION_SEND)
                    .setType("application/vnd.android.package-archive")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                shareLauncher.launch(Intent.createChooser(send, "分享图标包 APK"))
            }) { Text("分享", color = Accent, fontSize = 13.sp) }
            TextButton(onClick = { installApk(context, apk) }) {
                Text("安装", color = Accent, fontSize = 13.sp)
            }
            TextButton(onClick = { onDelete() }) {
                Icon(Icons.Outlined.Delete, contentDescription = "删除", tint = Accent, modifier = Modifier.size(16.dp))
            }
        }
    }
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
