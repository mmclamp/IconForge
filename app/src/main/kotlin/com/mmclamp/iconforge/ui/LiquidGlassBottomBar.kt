package com.mmclamp.iconforge.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.mmclamp.iconforge.ui.liquid.lens
import com.mmclamp.iconforge.ui.liquid.vibrancy
import com.mmclamp.iconforge.ui.theme.Accent
import com.mmclamp.iconforge.ui.theme.Muted
import com.mmclamp.iconforge.ui.theme.Surface
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.drawEdgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/** 底栏 Tab 规格：文案 + 图标。 */
data class BottomTab(val label: String, val icon: ImageVector)

/** iOS 高光描边：双光源边缘光，让玻璃轮廓像真玻璃一样折射环境光。 */
private val IosEdgeSpecular = EdgeStroke(
    width = 1.dp,
    bevel = 2.dp,
    color = Color.White.copy(alpha = 0.18f),
    primary = EdgeLightSource(0.5f, -0.3f, -0.05f),
    secondary = EdgeLightSource(0.5f, 0.8f, -0.5f, intensity = 0.4f),
    peak = EdgePeak.Dual,
)

// ===== 跟手拖动手感（ω²=stiffness，damping=2ζω，质量 1）=====
// 拖动过程不用弹簧：snapTo 直接贴手（真机实测高刚度弹簧的拖尾被感知为「不跟手」）。
// 弹簧只用于有表现力的四段：
// REACH：起手离指示器远时先快速"够过去"，差一点不回弹
private val ReachSpec = spring<Float>(dampingRatio = 0.9f, stiffness = 784f)
// GLIDE：松手滑回落位
private val GlideSpec = spring<Float>(dampingRatio = 0.84f, stiffness = 400f)
// LIFT：按下抬起（欠阻尼 → Q 弹）；SET_DOWN：落定（近临界 → 稳稳落下）
private val LiftUpSpec = spring<Float>(dampingRatio = 0.72f, stiffness = 676f)
private val SetDownSpec = spring<Float>(dampingRatio = 0.95f, stiffness = 361f)

/** 按住时整条 bar 的膨胀量。 */
private val BarSwell = 10.dp
/** 边缘橡皮筋最大让位。 */
private val Overdrag = 7.dp
/** 橡皮筋衰减长度（px）：越拉越"硬"的手感来源。 */
private const val RubberFalloffPx = 40f
/** 抬起时指示器放大比例（x 略大于 y，透镜"鼓出来"的感觉）。 */
private const val IndicatorLiftScaleX = 0.14f
private const val IndicatorLiftScaleY = 0.10f
/** 松手落定后等 external（Pager）收敛的最长时间，超时让位防卡死。 */
private const val SettleYieldMs = 800L
/** internal 与 external 差多少 tab 以内视为同位，可无缝交还（bouncy 过冲 ≤0.15，须严于此）。 */
private const val SettleEps = 0.05f

/**
 * 液态玻璃悬浮底部导航（PLAN.md §10，iOS 风格玻璃质感）。
 *
 * 玻璃链（miuix-blur，AGSL RuntimeShader，API 33+）：
 * 鲜活性 vibrancy（饱和度 1.5）→ 高斯模糊 blur(3dp) → 透镜折射 lens（边缘 24dp 折射高度 +
 * 24dp 折射量，边缘把背景"弯"进来）→ 双光源边缘光描边。
 * 指示器是第二块玻璃：强调色染色 + 透镜折射，切换时沿运动方向拉伸回弹（morph 手感）；
 * 弹簧动画跟随 + 选中 Tab 内容 1.15 倍放大。
 * API < 33 或无 RuntimeShader 时自动降级：不透明胶囊 + accent 15% 指示器。
 */
@Composable
fun LiquidGlassBottomBar(
    tabs: List<BottomTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    selectedProgress: Float? = null,
    onDragProgress: ((Float) -> Unit)? = null,
    onDragEnd: ((Int) -> Unit)? = null,
    onPreviewCancel: (() -> Unit)? = null,
) {
    LiquidGlassSegmentedTabs(
        tabs = tabs,
        selected = selected,
        onSelect = onSelect,
        backdrop = backdrop,
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 8.dp),
        barHeight = 64.dp,
        slotHeight = 56.dp,
        horizontalPadding = 28.dp,
        selectedProgress = selectedProgress,
        onDragProgress = onDragProgress,
        onDragEnd = onDragEnd,
        onPreviewCancel = onPreviewCancel,
    )
}

/** 适配页顶部二级 Tab：同一套玻璃容器 + Q 弹指示器，小尺寸下用柔和填充指示器（透镜描边在小胶囊里显脏）。 */
@Composable
fun LiquidGlassSubTabBar(
    tabs: List<BottomTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    LiquidGlassSegmentedTabs(
        tabs = tabs,
        selected = selected,
        onSelect = onSelect,
        backdrop = backdrop,
        modifier = modifier,
        barHeight = 52.dp,
        slotHeight = 44.dp,
        horizontalPadding = 20.dp,
        showIcons = false,
        tintedIndicator = true,
    )
}

@Composable
private fun LiquidGlassSegmentedTabs(
    tabs: List<BottomTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: LayerBackdrop,
    modifier: Modifier,
    barHeight: Dp,
    slotHeight: Dp,
    horizontalPadding: Dp,
    // 跟手拖动：selectedProgress 传入连续位置（Pager）时非拖动期指示器跟随；按住胶囊
    // 左右拖时指示器由内部贴手逻辑接管，onDragProgress 上报 pill 中心进度（中点翻选，
    // 仅做 Tab 高亮预览），松手 onDragEnd(落点 Tab) 后调用方再切换内容页。
    selectedProgress: Float? = null,
    onDragProgress: ((Float) -> Unit)? = null,
    onDragEnd: ((Int) -> Unit)? = null,
    onPreviewCancel: (() -> Unit)? = null,
    showIcons: Boolean = true,
    tintedIndicator: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val blurEnabled = isRuntimeShaderSupported()
    val isInDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val pillShape = remember { RoundedCornerShape(32.dp) }
    val tabContentColor = if (isInDark) Color.White.copy(alpha = 0.85f) else Muted
    // 透明玻璃：低 alpha 面板 + 轻模糊（macOS 侧栏质感，背景透出更多、轮廓靠指示器玻璃撑起）
    val containerColor = Surface.copy(alpha = if (blurEnabled) 0.26f else 1f)
    // Accent 是 @Composable getter，先读成局部值供 draw lambda 使用
    val accent = Accent
    // 跟手拖动状态:按住胶囊时指示器显示由内部弹簧接管（showInternal），
    // 位置以高刚度临界阻尼弹簧跟手（FOLLOW）；松手 GLIDE 落位，等 Pager 收敛后无缝交还。
    // dragNearest 记录起手/经过的 Tab（触觉反馈），松手上报落点。
    var dragNearest by remember { mutableIntStateOf(selected) }
    val tabCount = tabs.size.coerceAtLeast(1)
    val gestureEnabled = onDragProgress != null && onDragEnd != null
    // external：Pager 驱动的连续位置；rememberUpdatedState 让手势/落定协程读到实时值
    val external = rememberUpdatedState(selectedProgress ?: selected.toFloat())
    val dragPos = remember { Animatable(external.value) }
    var showInternal by remember { mutableStateOf(false) }
    var dragActive by remember { mutableStateOf(false) }
    val lift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val settleJob = remember { mutableStateOf<Job?>(null) }

    // 非接管期间 dragPos 持续贴住 external：起手 REACH / 松手 GLIDE 的起点永远正确
    LaunchedEffect(Unit) {
        snapshotFlow { external.value }.collect { ext ->
            if (!showInternal && !dragActive) dragPos.snapTo(ext)
        }
    }

    // 指示器折射采样：只采屏幕内容层。
    // 注意：不要用「隐藏 Tab 副本行 + 合成采样」的方案，
    // 副本行依赖 alpha(0f)+layerBackdrop 的组合，反复重组后可能被实际渲染出来，
    // 造成底栏 Tab 重叠（已实测踩坑），故移除。

    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.BottomCenter,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(barHeight)
                // 按住玻璃胶囊：指示器快速够向按下处（REACH）+ 玻璃 Q 弹抬起（lift），
                // 移动后高刚度临界阻尼弹簧跟手（FOLLOW，pill 中心正对手指 + 边缘橡皮筋），
                // 松手 GLIDE 落位、玻璃稳稳落下，等 Pager 收敛后无缝交还跟随。
                // down 即按手指起点换算 dragNearest：真机「点击」常带几像素横向微晃，
                // 越过 slop 后拖动判定会吃掉子项 clickable，若此时 dragNearest 仍是旧 Tab，
                // 松手就会切回原地（表现成点了没反应）。
                .then(
                    if (gestureEnabled) {
                        Modifier.pointerInput(tabCount) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                // Tab 行有 4dp 内边距：槽位 x = 4dp + i * tabWidth
                                val tabWidthPx = (size.width - 8.dp.toPx()) / tabCount
                                val overdragPx = Overdrag.toPx()
                                val startX = down.position.x
                                // 起手即上报预览（与移动段同一 pill 中心坐标）：按在哪个 Tab 上
                                // 高亮立刻过去（"按下即选中"的感知），死触摸由 onPreviewCancel 回滚
                                val startProgress = ((startX - 4.dp.toPx() - tabWidthPx / 2) / tabWidthPx)
                                    .coerceIn(0f, (tabCount - 1).toFloat())
                                val startIndex = startProgress.roundToInt()
                                dragNearest = startIndex
                                dragActive = false
                                showInternal = true
                                settleJob.value?.cancel()
                                onDragProgress?.invoke(startProgress)
                                var animJob = scope.launch {
                                    dragPos.animateTo(startIndex.toFloat(), ReachSpec)
                                }
                                var liftJob = scope.launch { lift.animateTo(1f, LiftUpSpec) }

                                var dragging = false
                                var clicked = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: break
                                    if (!change.pressed) {
                                        // 子项 clickable 确认点击会消费 up；未消费 = 点击未成形
                                        clicked = change.isConsumed
                                        break
                                    }
                                    val dx = change.position.x - startX
                                    if (!dragging && abs(dx) > viewConfiguration.touchSlop) {
                                        dragging = true
                                        dragActive = true
                                    }
                                    if (dragging) {
                                        change.consume()
                                        // pill 中心正对手指；越界时指数橡皮筋让位
                                        val raw = (change.position.x - 4.dp.toPx() - tabWidthPx / 2) /
                                            tabWidthPx
                                        val clamped = raw.coerceIn(0f, (tabCount - 1).toFloat())
                                        // 预览进度与 pill 同一坐标：中点翻选（滑过一个槽位的一半
                                        // 才切到下一个 Tab，pill 居中即选中），避免"刚碰到就选中"
                                        onDragProgress?.invoke(clamped)
                                        val pastPx = (raw - clamped) * tabWidthPx
                                        val give = sign(pastPx) * overdragPx *
                                            (1f - exp(-abs(pastPx) / RubberFalloffPx))
                                        animJob?.cancel()
                                        animJob = scope.launch {
                                            // snapTo 直接贴手：零拖尾 1:1 跟手；
                                            // 边缘橡皮筋让位仍生效（give 已含在目标里）
                                            dragPos.snapTo(clamped + give / tabWidthPx)
                                        }
                                        val nearest = clamped.roundToInt()
                                        if (nearest != dragNearest) {
                                            dragNearest = nearest
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                                // 松手：玻璃稳稳落下；指示器 GLIDE 落位后等 external 收敛再交还
                                liftJob?.cancel()
                                liftJob = scope.launch { lift.animateTo(0f, SetDownSpec) }
                                val settleTarget = when {
                                    // 拖动落点 / 点击成形：落向按住的手指处；未成形触摸：滑回原地
                                    dragging || clicked -> dragNearest.toFloat()
                                    else -> external.value
                                }
                                if (dragging) onDragEnd?.invoke(dragNearest)
                                // 既没拖动也没点击成形（划出边界/被系统取消）：
                                // 起手的预览不算数，让调用方回滚高亮
                                if (!dragging && !clicked) onPreviewCancel?.invoke()
                                animJob?.cancel()
                                settleJob.value = scope.launch {
                                    dragPos.animateTo(settleTarget, GlideSpec)
                                    // 点击场景：等 Pager 动画收敛到同一落点再交还，超时兜底防卡死
                                    val deadline = System.currentTimeMillis() + SettleYieldMs
                                    while (abs(external.value - dragPos.value) > SettleEps &&
                                        System.currentTimeMillis() < deadline
                                    ) {
                                        delay(16)
                                    }
                                    showInternal = false
                                }
                            }
                        }
                    } else {
                        Modifier
                    },
                )
                // 按住时整条 bar 轻微膨胀，落下即回
                .graphicsLayer {
                    val s = 1f + (BarSwell.toPx() / size.width.coerceAtLeast(1f)) * lift.value
                    scaleX = s
                    scaleY = s
                }
                .then(
                    if (blurEnabled) {
                        Modifier
                            .dropShadow(
                                shape = pillShape,
                                shadow = Shadow(
                                    radius = 10.dp,
                                    color = Color.Black,
                                    alpha = if (isInDark) 0.20f else 0.10f,
                                ),
                            )
                            .drawBackdrop(
                                backdrop = backdrop,
                                shape = { pillShape },
                                effects = {
                                    padding = maxOf(padding, 40.dp.toPx())
                                    vibrancy()
                                    blur(3.dp.toPx())
                                    lens(
                                        refractionHeight = 24.dp.toPx(),
                                        refractionAmount = 24.dp.toPx(),
                                    )
                                },
                                onDrawFront = { drawEdgeStroke(pillShape, IosEdgeSpecular, 0.75f) },
                                onDrawSurface = { drawRect(containerColor) },
                            )
                    } else {
                        Modifier
                            .background(containerColor, pillShape)
                            // 降级：简单投影 + 顶部高光，保持层次感
                            .drawBehind { drawRect(Color.White.copy(alpha = 0.05f)) }
                    },
                ),
        ) {
            // 抬起提亮：玻璃面在指下变亮，落下即褪（alpha 走 graphicsLayer，不触发重组）
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = lift.value }
                    .background(Color.White.copy(alpha = if (isInDark) 0.10f else 0.16f), pillShape),
            )
            val tabWidth = (maxWidth - 8.dp) / tabCount
            val slotOffset = (barHeight - slotHeight) / 2
            // 点击切换：spring Q 弹；跟手拖动（selectedProgress 非 null）：指示器直接贴手
            val animatedX by animateDpAsState(
                targetValue = tabWidth * selected,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "indicatorX",
            )
            // 指示器 x（px）：接管期（按住/落定中）用内部贴手位置；否则 Pager 连续位置；
            // 无手势组件（二级 Tab）用点击 spring 的 animatedX。
            // 放在 Modifier.offset {} lambda 里读：动画每帧只重排指示器节点，不重组整条 bar
            val indicatorXpx: Density.() -> Float = {
                val progress = when {
                    showInternal -> dragPos.value
                    selectedProgress != null -> selectedProgress
                    else -> animatedX / tabWidth
                }
                4.dp.toPx() + tabWidth.toPx() * progress
            }

            // 切换形变：指示器飞行时沿运动方向拉伸、垂直略压缩，落位回弹（液态玻璃 morph 手感）
            val morph = remember { Animatable(1f) }
            var lastSelected by remember { mutableIntStateOf(selected) }
            LaunchedEffect(selected) {
                if (selected != lastSelected) {
                    // 拖动中 selected 随手指快速翻动，跳过 snap 防拉伸闪烁；松手落位的拉伸保留
                    if (!dragActive) {
                        val travel = abs(selected - lastSelected)
                        morph.snapTo(1f + (travel * 0.10f).coerceAtMost(0.28f))
                    }
                    lastSelected = selected
                }
                morph.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 380f))
            }

            // 玻璃指示器（第二块玻璃）：折射背景内容层。
            // 位置对齐 Tab 槽位：Tab 行有 4dp 内边距，槽位 x = 4 + i*tabWidth，
            // 指示器在胶囊内垂直居中。
            if (tintedIndicator) {
                // 小尺寸二级 Tab：透镜描边在小胶囊里显脏，改用柔和填充胶囊
                Box(
                    Modifier
                        .offset { IntOffset(indicatorXpx().roundToInt(), slotOffset.toPx().roundToInt()) }
                        .height(slotHeight)
                        .width(tabWidth)
                        .background(Accent.copy(alpha = 0.16f), RoundedCornerShape(slotHeight / 2)),
                )
            } else if (blurEnabled) {
                Box(
                    Modifier
                        .offset { IntOffset(indicatorXpx().roundToInt(), slotOffset.toPx().roundToInt()) }
                        .height(slotHeight)
                        .width(tabWidth)
                        .graphicsLayer {
                            // morph 拉伸（液态 morph 手感）× lift 放大（按住时透镜鼓出来）
                            val m = morph.value
                            val l = lift.value
                            scaleX = m * (1f + IndicatorLiftScaleX * l)
                            scaleY = (1f - (m - 1f) * 0.45f) * (1f + IndicatorLiftScaleY * l)
                        }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { CircleShape },
                            effects = {
                                lens(
                                    refractionHeight = 10.dp.toPx(),
                                    refractionAmount = 14.dp.toPx(),
                                    depthEffect = true,
                                    chromaticAberration = 0.5f,
                                )
                            },
                            onDrawFront = { drawEdgeStroke(CircleShape, IosEdgeSpecular, 1f) },
                            // 强调色玻璃：与选中 Tab 文字/图标同色，整块玻璃随强调色设置联动
                            onDrawSurface = { drawRect(accent.copy(alpha = 0.16f)) },
                        ),
                )
            } else {
                Box(
                    Modifier
                        .offset { IntOffset(indicatorXpx().roundToInt(), slotOffset.toPx().roundToInt()) }
                        .height(slotHeight)
                        .width(tabWidth)
                        .graphicsLayer {
                            // morph 拉伸（液态 morph 手感）× lift 放大（按住时透镜鼓出来）
                            val m = morph.value
                            val l = lift.value
                            scaleX = m * (1f + IndicatorLiftScaleX * l)
                            scaleY = (1f - (m - 1f) * 0.45f) * (1f + IndicatorLiftScaleY * l)
                        }
                        .background(Accent.copy(alpha = 0.15f), RoundedCornerShape(28.dp)),
                )
            }

            // 可交互 Tab 行
            Row(Modifier.padding(4.dp)) {
                tabs.forEachIndexed { i, tab ->
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val isSelected = selected == i
                    val contentScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.15f else 1f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = 380f),
                        label = "tabScale",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
                        modifier = Modifier
                            .weight(1f)
                            .height(slotHeight)
                            .scale(if (pressed) 1.10f else contentScale)
                            .clickable(interactionSource = interaction, indication = null) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(i)
                            }
                            .semantics {
                                role = Role.Tab
                                this.selected = isSelected
                            },
                    ) {
                        if (showIcons) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (isSelected) Accent else tabContentColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            tab.label,
                            fontSize = if (showIcons) 10.sp else 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Accent else tabContentColor,
                        )
                    }
                }
            }
        }
    }
}
