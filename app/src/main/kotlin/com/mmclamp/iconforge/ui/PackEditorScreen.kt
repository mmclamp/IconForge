package com.mmclamp.iconforge.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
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
import kotlinx.coroutines.delay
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

@OptIn(ExperimentalFoundationApi::class)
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
            // 按图标名拼音分组；每行 4 个瓦片分行使字母组头真吸顶（LazyVerticalGrid 无 stickyHeader）
            val groups = remember(pack.icons) { groupByLetter(pack.icons) { it.name } }
            val groupRows = remember(groups) { groups.map { g -> g to g.items.chunked(4) } }
            val listState = rememberLazyListState()
            // 字母 → LazyColumn 条目下标（每组 = 1 个吸顶头 + N 行）
            val headerIndex = remember(groupRows) {
                buildMap {
                    var idx = 0
                    groupRows.forEach { (g, rows) -> put(g.letter, idx); idx += rows.size + 1 }
                }
            }
            // 图标名 → 条目下标（搜索跳转用）
            val nameIndex = remember(groupRows) {
                buildMap {
                    var idx = 0
                    groupRows.forEach { (_, rows) ->
                        idx += 1
                        rows.forEach { row ->
                            row.forEach { put(it.name, idx) }
                            idx += 1
                        }
                    }
                }
            }
            // 搜索：输入即预测图标名（下拉候选），回车/点候选跳转并高亮，未命中抖动
            var query by remember { mutableStateOf("") }
            var suppressed by remember { mutableStateOf<String?>(null) } // 跳转后收起候选，输入变化即重置
            var highlight by remember { mutableStateOf<String?>(null) }
            var shakeTick by remember { mutableIntStateOf(0) }
            val shakeX = remember { Animatable(0f) }
            val allNames = remember(pack.icons) { pack.icons.map { it.name } }
            val iconsByName = remember(pack.icons) { pack.icons.associateBy { it.name } }
            val matches = remember(query, allNames) {
                val q = query.trim()
                if (q.isEmpty()) {
                    emptyList()
                } else {
                    allNames
                        .filter { it.contains(q, ignoreCase = true) }
                        .sortedWith(
                            compareByDescending<String> { it.startsWith(q, ignoreCase = true) }
                                .thenBy { it.length },
                        )
                        .take(5)
                }
            }
            val focusManager = LocalFocusManager.current
            fun jumpTo(name: String) {
                val idx = nameIndex[name] ?: return
                listState.requestScrollToItem(idx)
                highlight = name
                suppressed = query
                focusManager.clearFocus()
            }
            fun commitSearch() {
                val q = query.trim()
                if (q.isEmpty()) return
                // 命中规则：精确 > 前缀 > 包含
                val hit = allNames.firstOrNull { it.equals(q, ignoreCase = true) }
                    ?: allNames.firstOrNull { it.startsWith(q, ignoreCase = true) }
                    ?: allNames.firstOrNull { it.contains(q, ignoreCase = true) }
                if (hit == null) {
                    highlight = null
                    shakeTick++
                } else {
                    jumpTo(hit)
                }
            }
            LaunchedEffect(shakeTick) {
                if (shakeTick == 0) return@LaunchedEffect
                listOf(-14f, 14f, -9f, 9f, -5f, 5f, 0f).forEach {
                    shakeX.animateTo(it, tween(45, easing = LinearEasing))
                }
            }
            LaunchedEffect(highlight) {
                if (highlight != null) {
                    delay(2200)
                    highlight = null
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .offset { IntOffset(shakeX.value.roundToInt(), 0) },
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; suppressed = null },
                    placeholder = { Text("搜索图标名", fontSize = 13.sp, color = Muted) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = Muted, modifier = Modifier.size(20.dp))
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { commitSearch() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(Modifier.fillMaxSize().padding(top = 8.dp)) {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 26.dp, bottom = 8.dp),
                ) {
                    groupRows.forEach { (g, rows) ->
                        stickyHeader(key = "hdr-${g.letter}") { LetterHeader(g.letter, bg = Bg) }
                        rows.forEachIndexed { r, row ->
                            item(key = "row-${g.letter}-$r") {
                                Row(Modifier.fillMaxWidth()) {
                                    row.forEach { icon ->
                                        Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                                            val file = viewModel.iconFile(pack.id, icon.id)
                                            val bmp = remember(icon.id) { decodeIconPng(file, 128) }
                                            val adapted = pack.adaptations.any { it.iconId == icon.id }
                                            val isHit = highlight == icon.name
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .background(if (isHit) AccentSoft else Surface, RoundedCornerShape(16.dp))
                                                    .then(
                                                        if (isHit) {
                                                            Modifier.border(2.dp, Accent, RoundedCornerShape(16.dp))
                                                        } else {
                                                            Modifier
                                                        },
                                                    )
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
                                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
                // 底部让开「导入 PNG」FAB
                LetterIndexRail(
                    letters = groups.map { it.letter },
                    scrollProgress = { listState.scrollFraction() },
                    onRequestScroll = { listState.requestLetterIndexScroll(it) },
                    itemIndex = { headerIndex[it] },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(bottom = 92.dp)
                        .width(26.dp),
                )
                // 搜索候选：屏幕底部简洁列表（缩略图 + 名称），点击跳转并收起键盘；不用下拉菜单
                if (matches.isNotEmpty() && suppressed != query) {
                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = 20.dp)
                            .background(Surface.copy(alpha = 0.97f), RoundedCornerShape(14.dp))
                            .border(1.dp, Line, RoundedCornerShape(14.dp))
                            .widthIn(max = 252.dp),
                    ) {
                        matches.forEach { name ->
                            val item = iconsByName[name] ?: return@forEach
                            val bmp = remember(item.id) { decodeIconPng(viewModel.iconFile(pack.id, item.id), 96) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { jumpTo(name) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }
                                }
                                Text(
                                    name,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (name == highlight) Accent else Ink,
                                    modifier = Modifier.padding(start = 10.dp),
                                )
                            }
                        }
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
    // 已适配行点击：自定义适配信息弹窗预填当前项（可改信息，图标不动）；点图标缩略图/「图标」行直接换图标
    var editingAdaptation by remember { mutableStateOf<Adaptation?>(null) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var subTab by rememberSaveable(pack.id) { mutableIntStateOf(0) }
    // 自定义适配（未安装应用）：先填包名信息，再挑图标（原两步流程）
    var showCustomDialog by remember { mutableStateOf(false) }
    var customTarget by remember { mutableStateOf<CustomTarget?>(null) }
    // 待适配项点击：直接弹同一个信息弹窗，预填当前项内容（可改）
    var pendingEditFor by remember { mutableStateOf<AppInfo?>(null) }
    // 列表过滤：搜索当前显示的已适配/待适配内容（两个操作入口移到右下角 FAB）
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { viewModel.ensureAppsLoaded() }

    val adaptedKeys = pack.adaptations.map { "${it.packageName}/${it.activity}" }.toSet()
    val pendingKeys = pending.map(::appKey).toSet()
    val candidates = apps.filterNot { appKey(it) in adaptedKeys || appKey(it) in pendingKeys }
    val subTabs = listOf(
        BottomTab("已适配 (${pack.adaptations.size})", Icons.Outlined.CheckCircle),
        BottomTab("待适配 (${pending.size})", Icons.Outlined.Schedule),
    )

    // 已适配行「换图标」：本机装了按组件匹配走 AppInfo，否则按自定义目标走
    fun rebindAdaptation(a: Adaptation) {
        val matched = apps.firstOrNull { it.packageName == a.packageName && it.activity == a.activity }
        if (matched != null) {
            pickingIconFor = matched
        } else {
            customTarget = CustomTarget(a.packageName, a.activity, a.appLabel)
        }
    }

    Box(Modifier.fillMaxSize()) {
        // 内容层：作为顶部玻璃 Tab 的采样背景
        Column(Modifier.fillMaxSize().layerBackdrop(subBackdrop).padding(horizontal = 20.dp)) {
            Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.CenterStart) {
                Text("适配管理", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
            }

            // 列表搜索：过滤当前显示的已适配/待适配内容
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索应用名、包名", fontSize = 13.sp, color = Muted) },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = Muted, modifier = Modifier.size(20.dp))
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(64.dp)) // 12dp 间距 + 52dp 悬浮玻璃 Tab

            when (subTab) {
                0 -> AdaptedList(
                    pack = pack,
                    apps = apps,
                    query = query,
                    viewModel = viewModel,
                    onRebind = ::rebindAdaptation,
                    onEdit = { editingAdaptation = it },
                    onRemove = { removing = it },
                )
                else -> PendingList(
                    pending = pending,
                    query = query,
                    onClick = { pendingEditFor = it },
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

        // 右下角 FAB 对：自定义适配（次，小圆钮）/ 适配本机应用（主，大 FAB）
        val fabLiquid by viewModel.useLiquidGlass.collectAsStateWithLifecycle()
        val customFabInteraction = remember { MutableInteractionSource() }
        val mainFabInteraction = remember { MutableInteractionSource() }
        Row(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallFloatingActionButton(
                onClick = { showCustomDialog = true },
                interactionSource = customFabInteraction,
                shape = CircleShape,
                containerColor = Surface,
                contentColor = Ink,
                modifier = Modifier.fabLiquidPress(fabLiquid, customFabInteraction),
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = "自定义适配")
            }
            FloatingActionButton(
                onClick = {
                    viewModel.ensureAppsLoaded()
                    pickerOpen = true
                },
                interactionSource = mainFabInteraction,
                shape = CircleShape,
                containerColor = Accent,
                contentColor = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.fabLiquidPress(fabLiquid, mainFabInteraction),
            ) {
                Icon(Icons.Outlined.Apps, contentDescription = "适配本机应用")
            }
        }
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

    // 待适配项点击：直接弹自定义适配的信息弹窗，预填当前项内容（可改）→ 下一步选图标
    pendingEditFor?.let { app ->
        CustomTargetDialog(
            title = "编辑适配信息",
            initial = CustomTarget(app.packageName, app.activity, app.label),
            onConfirm = { t ->
                pendingEditFor = null
                customTarget = t
            },
            onDismiss = { pendingEditFor = null },
        )
    }

    // 自定义包名：第一步填信息，第二步挑图标（原流程不变）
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

    // 已适配行点击：自定义适配信息弹窗预填当前项（可改信息，图标不动），保存即写回
    editingAdaptation?.let { a ->
        CustomTargetDialog(
            title = "编辑适配信息",
            initial = CustomTarget(a.packageName, a.activity, a.appLabel),
            confirmText = "保存",
            onConfirm = { t ->
                viewModel.updateAdaptationInfo(a.packageName, a.activity, t.packageName, t.activity, t.label)
                editingAdaptation = null
                toast(context, "已保存 ${t.label.ifBlank { t.packageName }}")
            },
            onDismiss = { editingAdaptation = null },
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

/** 已适配列表：按应用名拼音分组 + 右侧字母导航条；点击行弹信息编辑弹窗（预填可改，不动图标），点图标缩略图或「图标」行直接换图标，左滑露出解除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AdaptedList(
    pack: Pack,
    apps: List<AppInfo>,
    query: String,
    viewModel: MainViewModel,
    onRebind: (Adaptation) -> Unit,
    onEdit: (Adaptation) -> Unit,
    onRemove: (Adaptation) -> Unit,
) {
    // 搜索过滤：应用名 / 包名 / 绑定的图标名
    val filtered = remember(pack.adaptations, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            pack.adaptations
        } else {
            pack.adaptations.filter { a ->
                a.appLabel.contains(q, ignoreCase = true) ||
                    a.packageName.contains(q, ignoreCase = true) ||
                    (pack.icons.firstOrNull { it.id == a.iconId }?.name?.contains(q, ignoreCase = true) ?: false)
            }
        }
    }
    val groups = remember(filtered) {
        groupByLetter(filtered) { it.appLabel.ifBlank { it.packageName } }
    }
    val listState = rememberLazyListState()
    // 字母 → LazyColumn 条目下标（每组 = 1 个 sticky 头 + N 行）
    val headerIndex = remember(groups) {
        buildMap {
            var idx = 0
            groups.forEach { g -> put(g.letter, idx); idx += g.items.size + 1 }
        }
    }
    Box(Modifier.fillMaxSize().padding(top = 8.dp)) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 24.dp),
        ) {
            if (groups.isEmpty()) {
                item {
                    if (query.isNotBlank()) {
                        EmptyHint("没有匹配「${query.trim()}」的结果", "换个关键词试试")
                    } else {
                        EmptyHint("还没有已适配的应用", "点右下角「适配本机应用」勾选应用加入待适配后再选图标")
                    }
                }
            }
            groups.forEach { g ->
                stickyHeader(key = "hdr-${g.letter}") { LetterHeader(g.letter) }
                items(g.items, key = { "${it.iconId}-${it.packageName}-${it.activity}" }) { a ->
                    val iconName = pack.icons.firstOrNull { it.id == a.iconId }?.name ?: a.iconId
                    val boundApp = apps.firstOrNull { it.packageName == a.packageName }
                    val boundIconFile = viewModel.iconFile(pack.id, a.iconId)
                    val boundBmp = remember(a.iconId) { decodeIconPng(boundIconFile, 64) }
                    // 应用原始图标：本机应用列表是异步加载的（几百个应用取图标要几秒），
                    // 没就绪时不再退化成字母占位——直接同步查 PackageManager 兜底
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val originalIcon = remember(a.packageName) {
                        boundApp?.icon ?: try {
                            context.packageManager.getApplicationIcon(a.packageName).toBitmap(72, 72)
                        } catch (_: Exception) {
                            null
                        }
                    }
                    // 左滑露出解除按钮：滑动只露按钮、可划回隐藏，点按钮才解除（不弹确认框）
                    val deleteRevealPx = with(androidx.compose.ui.platform.LocalDensity.current) { 76.dp.toPx() }
                    val swipeOffset = remember { Animatable(0f) }
                    val swipeScope = rememberCoroutineScope()
                    fun settleSwipe() {
                        val target = if (swipeOffset.targetValue < -deleteRevealPx / 2) -deleteRevealPx else 0f
                        swipeScope.launch { swipeOffset.animateTo(target, spring(stiffness = Spring.StiffnessMedium)) }
                    }
                    Box(Modifier.fillMaxWidth().clipToBounds()) {
                        // 底层解除按钮（行闭合时被内容层盖住）
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(androidx.compose.ui.graphics.Color(0xFFB3261E), RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.unbind(a)
                                    toast(context, "已解除 ${a.appLabel.ifBlank { a.packageName }}")
                                },
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Outlined.Delete, contentDescription = "解除", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(20.dp))
                                Text("解除", fontSize = 11.sp, color = androidx.compose.ui.graphics.Color.White, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        Row(
                            Modifier
                                .offset { IntOffset(swipeOffset.value.roundToInt(), 0) }
                                .fillMaxWidth()
                                .background(Surface, RoundedCornerShape(14.dp))
                                .pointerInput(a) {
                                    detectHorizontalDragGestures(
                                        onDragEnd = { settleSwipe() },
                                        onDragCancel = { settleSwipe() },
                                    ) { change, dragAmount ->
                                        change.consume()
                                        swipeScope.launch {
                                            swipeOffset.snapTo((swipeOffset.value + dragAmount).coerceIn(-deleteRevealPx, 0f))
                                        }
                                    }
                                }
                                .clickable { onEdit(a) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                        Box(
                            Modifier.size(40.dp).background(Bg, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (originalIcon != null) {
                                Image(
                                    bitmap = originalIcon.asImageBitmap(),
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
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .clickable { onRebind(a) },
                            )
                        }
                        // 右侧绑定图标缩略图：点击直接换图标（整行点击是编辑信息）
                        Box(
                            Modifier
                                .size(36.dp)
                                .background(Bg, RoundedCornerShape(9.dp))
                                .clickable { onRebind(a) },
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
                    }
                    }
                }
            }
        }
        LetterIndexRail(
            letters = groups.map { it.letter },
            scrollProgress = { listState.scrollFraction() },
onRequestScroll = { listState.requestLetterIndexScroll(it) },
            itemIndex = { headerIndex[it] },
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(bottom = 92.dp).width(24.dp),
        )
    }
}

/** 待适配列表：按应用名拼音分组 + 右侧字母导航条，点击条目即可为其选择包内图标，完成后移入「已适配」。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PendingList(
    pending: List<AppInfo>,
    query: String,
    onClick: (AppInfo) -> Unit,
    onPickApps: () -> Unit,
) {
    // 搜索过滤：应用名 / 包名
    val filtered = remember(pending, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            pending
        } else {
            pending.filter {
                it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
            }
        }
    }
    val groups = remember(filtered) { groupByLetter(filtered) { it.label } }
    val listState = rememberLazyListState()
    // 字母 → LazyColumn 条目下标（每组 = 1 个 sticky 头 + N 行）
    val headerIndex = remember(groups) {
        buildMap {
            var idx = 0
            groups.forEach { g -> put(g.letter, idx); idx += g.items.size + 1 }
        }
    }
    Box(Modifier.fillMaxSize().padding(top = 8.dp)) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 24.dp),
        ) {
            if (groups.isEmpty()) {
                item {
                    if (query.isNotBlank()) {
                        EmptyHint("没有匹配「${query.trim()}」的结果", "换个关键词试试")
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(top = 32.dp)) {
                            Text("待适配列表为空", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                            Text("点右下角「适配本机应用」勾选要适配的应用", fontSize = 13.sp, color = Muted, modifier = Modifier.padding(top = 6.dp))
                            TextButton(onClick = onPickApps, modifier = Modifier.padding(top = 8.dp)) {
                                Text("适配本机应用", color = Accent, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
            groups.forEach { g ->
                stickyHeader(key = "hdr-${g.letter}") { LetterHeader(g.letter) }
                items(g.items, key = ::appKey) { app ->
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
                        Text("适配 ›", fontSize = 12.sp, color = Accent)
                    }
                }
            }
        }
        LetterIndexRail(
            letters = groups.map { it.letter },
            scrollProgress = { listState.scrollFraction() },
onRequestScroll = { listState.requestLetterIndexScroll(it) },
            itemIndex = { headerIndex[it] },
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(bottom = 92.dp).width(24.dp),
        )
    }
}

/** 应用多选弹窗：可搜索、可全选，勾选后一次性加入「待适配」。列表按拼音分组 + 右侧字母导航条。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
    val groups = remember(filtered) { groupByLetter(filtered) { it.label } }
    val listState = rememberLazyListState()
    // 字母 → LazyColumn 条目下标（每组 = 1 个 sticky 头 + N 行）
    val headerIndex = remember(groups) {
        buildMap {
            var idx = 0
            groups.forEach { g -> put(g.letter, idx); idx += g.items.size + 1 }
        }
    }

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
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 8.dp),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(end = 22.dp),
                    ) {
                        if (groups.isEmpty()) {
                            item {
                                EmptyHint(
                                    if (apps.isEmpty()) "没有可添加的应用" else "没有匹配的应用",
                                    if (apps.isEmpty()) "应用均已加入待适配或已完成适配" else "换个关键词试试，支持应用名与包名",
                                )
                            }
                        }
                        groups.forEach { g ->
                            stickyHeader(key = "hdr-${g.letter}") { LetterHeader(g.letter, bg = Surface) }
                            items(g.items, key = ::appKey) { app ->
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
                    LetterIndexRail(
                        letters = groups.map { it.letter },
                        scrollProgress = { listState.scrollFraction() },
onRequestScroll = { listState.requestLetterIndexScroll(it) },
                        itemIndex = { headerIndex[it] },
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(24.dp),
                    )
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
                // 点图标立即返回（换图标的快捷路径）
                IconPickerGrid(
                    pack = pack,
                    viewModel = viewModel,
                    selectedId = null,
                    height = 260.dp,
                    onSelect = onPicked,
                )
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

/** 自定义包名信息对话框（手动添加 / 待适配项编辑共用）：包名必填（格式校验），应用名与启动 Activity 可选；传入 initial 时预填当前项内容。确认后由调用方进入选图标。 */
@Composable
private fun CustomTargetDialog(
    title: String = "手动添加适配",
    initial: CustomTarget? = null,
    confirmText: String = "下一步，选图标",
    onConfirm: (CustomTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    var pkg by rememberSaveable { mutableStateOf(initial?.packageName ?: "") }
    var label by rememberSaveable { mutableStateOf(initial?.label ?: "") }
    var activity by rememberSaveable { mutableStateOf(initial?.activity ?: "") }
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
        title = { Text(title, fontSize = 17.sp, color = Ink) },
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
                    label = { Text("启动 Activity") },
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
            }) { Text(confirmText, color = Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = Muted) }
        },
    )
}

/** 包内图标选择网格（拼音分组 + 右缘导航）：PickIconDialog / CustomAdaptDialog 共用；selectedId 用于选中高亮。 */
@Composable
private fun IconPickerGrid(
    pack: Pack,
    viewModel: MainViewModel,
    selectedId: String?,
    height: Dp,
    onSelect: (IconItem) -> Unit,
) {
    val groups = remember(pack.icons) { groupByLetter(pack.icons) { it.name } }
    val listState = rememberLazyGridState()
    val headerIndex = remember(groups) {
        buildMap {
            var idx = 0
            groups.forEach { g -> put(g.letter, idx); idx += g.items.size + 1 }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 24.dp),
        ) {
            groups.forEach { g ->
                item(key = "hdr-${g.letter}", span = { GridItemSpan(maxLineSpan) }) {
                    LetterHeader(g.letter, bg = Surface)
                }
                items(g.items, key = { it.id }) { icon ->
                    val file = viewModel.iconFile(pack.id, icon.id)
                    val bmp = remember(icon.id) { decodeIconPng(file, 96) }
                    val isSel = icon.id == selectedId
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .then(
                                if (isSel) {
                                    Modifier.border(2.dp, Accent, RoundedCornerShape(10.dp))
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { onSelect(icon) },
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
        LetterIndexRail(
            letters = groups.map { it.letter },
            scrollProgress = { listState.scrollFraction() },
            onRequestScroll = { listState.requestLetterIndexScroll(it) },
            itemIndex = { headerIndex[it] },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(24.dp),
        )
    }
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
