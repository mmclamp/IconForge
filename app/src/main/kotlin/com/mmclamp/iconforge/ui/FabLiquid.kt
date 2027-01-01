package com.mmclamp.iconforge.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * FAB 液态按压：手指按上时整颗按钮 Q 弹压扁（欠阻尼弹簧），
 * 松手带过冲回弹（MediumBouncy）。仅液态玻璃模式（设置页开关）生效；
 * M3 模式原样返回，保留 Material 默认波纹。
 *
 * 用法：把同一个 [interactionSource] 传给 FAB 和本 Modifier：
 * ```
 * val fabInteraction = remember { MutableInteractionSource() }
 * FloatingActionButton(
 *     interactionSource = fabInteraction,
 *     modifier = Modifier.fabLiquidPress(liquid, fabInteraction),
 * )
 * ```
 */
@Composable
fun Modifier.fabLiquidPress(
    liquid: Boolean,
    interactionSource: MutableInteractionSource,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pressed, liquid) {
        if (!liquid) {
            if (scale.value != 1f) scale.snapTo(1f)
            return@LaunchedEffect
        }
        if (pressed) {
            scale.animateTo(0.92f, spring(dampingRatio = 0.72f, stiffness = 676f))
        } else {
            scale.animateTo(
                1f,
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }
    return if (liquid) {
        graphicsLayer { scaleX = scale.value; scaleY = scale.value }
    } else {
        this
    }
}
