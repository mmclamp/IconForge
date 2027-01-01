package com.mmclamp.iconforge.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    color = Color.White.copy(alpha = 0.12f),
    primary = EdgeLightSource(0.5f, -0.3f, -0.05f),
    secondary = EdgeLightSource(0.5f, 0.8f, -0.5f, intensity = 0.4f),
    peak = EdgePeak.Dual,
)

/**
 * 液态玻璃悬浮底部导航（PLAN.md §10，iOS 风格玻璃质感）。
 *
 * 玻璃链（miuix-blur，AGSL RuntimeShader，API 33+）：
 * 鲜活性 vibrancy（饱和度 1.5）→ 高斯模糊 blur(4dp) → 透镜折射 lens（边缘 24dp 折射高度 +
 * 24dp 折射量，边缘把背景"弯"进来）→ 双光源边缘光描边。
 * 指示器是第二块玻璃：通过隐藏 Tab 副本（alpha 0 + layerBackdrop）采样
 * 「背景 + Tab 内容」的合成图层，指示器移动时把 Tab 图标一起折射，产生真玻璃观感；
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
) {
    val haptics = LocalHapticFeedback.current
    val blurEnabled = isRuntimeShaderSupported()
    val isInDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val pillShape = remember { RoundedCornerShape(32.dp) }
    val tabContentColor = if (isInDark) Color.White.copy(alpha = 0.85f) else Muted
    val containerColor = Surface.copy(alpha = if (blurEnabled) 0.40f else 1f)

    // 指示器折射采样：只采屏幕内容层。
    // 注意：不要用「隐藏 Tab 副本行 + 合成采样」的方案，
    // 副本行依赖 alpha(0f)+layerBackdrop 的组合，反复重组后可能被实际渲染出来，
    // 造成底栏 Tab 重叠（已实测踩坑），故移除。

    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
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
                                    blur(4.dp.toPx())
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
            val tabCount = tabs.size.coerceAtLeast(1)
            val tabWidth = (maxWidth - 8.dp) / tabCount
            val indicatorX by animateDpAsState(
                targetValue = tabWidth * selected,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "indicatorX",
            )

            // 玻璃指示器（第二块玻璃）：折射背景内容层。
            // 位置对齐 Tab 槽位：Tab 行有 4dp 内边距，槽位 x = 4 + i*tabWidth，
            // 指示器高 56dp 在 64dp 胶囊内垂直居中 → y = 4dp
            if (blurEnabled) {
                Box(
                    Modifier
                        .offset(x = 4.dp + indicatorX, y = 4.dp)
                        .height(56.dp)
                        .width(tabWidth)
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
                            onDrawSurface = {
                                drawRect(
                                    if (!isInDark) Color.Black.copy(alpha = 0.10f)
                                    else Color.White.copy(alpha = 0.10f),
                                )
                            },
                        ),
                )
            } else {
                Box(
                    Modifier
                        .offset(x = 4.dp + indicatorX, y = 4.dp)
                        .height(56.dp)
                        .width(tabWidth)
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
                            .height(56.dp)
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
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (isSelected) Accent else tabContentColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            tab.label,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Accent else tabContentColor,
                        )
                    }
                }
            }
        }
    }
}
