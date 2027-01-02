package com.mmclamp.iconforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mmclamp.iconforge.ui.theme.Accent
import com.mmclamp.iconforge.ui.theme.Bg
import com.mmclamp.iconforge.ui.theme.Ink
import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt

// ============================ 拼音首字母分组 ============================

/**
 * 拼音分桶边界字：Collator（中文拼音序）下每个字母段的起始汉字。
 * 把汉字应用名的首字与这些边界字比较，命中的最后一段即其拼音首字母——
 * 不引入拼音库就能给中文做 A-Z 索引；多音字偶有偏差，对索引场景可接受。
 */
private val PINYIN_BOUNDS = linkedMapOf(
    'A' to "阿", 'B' to "八", 'C' to "擦", 'D' to "搭", 'E' to "蛾", 'F' to "发",
    'G' to "噶", 'H' to "哈", 'J' to "击", 'K' to "喀", 'L' to "垃", 'M' to "妈",
    'N' to "拿", 'O' to "哦", 'P' to "拍", 'Q' to "七", 'R' to "然", 'S' to "撒",
    'T' to "塌", 'W' to "挖", 'X' to "希", 'Y' to "压", 'Z' to "匝",
)

private val labelCollator: Collator = Collator.getInstance(Locale.SIMPLIFIED_CHINESE)

/** 应用名比较：中文按拼音（Collator），等值时退回字符串比较保证稳定。 */
fun compareLabels(a: String, b: String): Int {
    val c = labelCollator.compare(a, b)
    return if (c != 0) c else a.compareTo(b)
}

/** "#" 桶排在 Z 之后。 */
private fun groupRank(letter: String): Int =
    if (letter == "#") 'Z'.code + 1 else letter[0].code

/** 应用名 → 索引字母：拉丁字母直接取大写；文字按拼音边界字分桶；其余归 "#"。 */
fun indexLetter(label: String): String {
    val c = label.trim().firstOrNull() ?: return "#"
    return when {
        c in 'A'..'Z' -> c.toString()
        c in 'a'..'z' -> c.uppercaseChar().toString()
        c.isLetter() -> {
            var bucket = "#"
            for ((letter, bound) in PINYIN_BOUNDS) {
                if (labelCollator.compare(c.toString(), bound) >= 0) {
                    bucket = letter.toString()
                } else break
            }
            bucket
        }
        else -> "#"
    }
}

/** 一个索引字母分组：letter 为组字母，items 已按应用名拼音排好。 */
data class LetterGroup<T>(val letter: String, val items: List<T>)

/** 按索引字母分组：字母升序、"#" 殿后，组内按应用名拼音排序。 */
fun <T> groupByLetter(items: List<T>, labelOf: (T) -> String): List<LetterGroup<T>> {
    val sorted = items
        .map { it to indexLetter(labelOf(it)) }
        .sortedWith { (a, la), (b, lb) ->
            val ra = groupRank(la)
            val rb = groupRank(lb)
            if (ra != rb) ra.compareTo(rb) else compareLabels(labelOf(a), labelOf(b))
        }
    return sorted
        .groupBy { it.second }
        .map { (letter, list) -> LetterGroup(letter, list.map { it.first }) }
}

// ============================ 字母导航条 ============================

/** 手指在字母条上的纵向位置 → 字母（size 只在 PointerInputScope 可用）。 */
private fun PointerInputScope.letterAt(letters: List<String>, y: Float): String {
    val i = (y / size.height * letters.size).toInt().coerceIn(0, letters.size - 1)
    return letters[i]
}

/** 列表滚动进度 0..1（thumb 沿轨道的位置）。 */
fun LazyListState.scrollFraction(): Float {
    val info = layoutInfo
    val visible = info.visibleItemsInfo
    // 跳过已吸顶的组头（pinned 时 offset < 0），否则组头钉住/松开瞬间 thumb 回跳一截，滚动看着卡
    val first = visible.firstOrNull { it.offset >= 0 } ?: visible.lastOrNull() ?: return 0f
    if (info.totalItemsCount <= visible.size) return 0f
    val scrolled = first.index + first.offset.toFloat() / first.size.coerceAtLeast(1)
    return (scrolled / (info.totalItemsCount - visible.size)).coerceIn(0f, 1f)
}

/** 网格滚动进度 0..1（同列表算法，供图标网格的滚动条用）。 */
fun LazyGridState.scrollFraction(): Float {
    val info = layoutInfo
    val visible = info.visibleItemsInfo
    // 同列表版：跳过已吸顶组头（offset.y < 0）
    val first = visible.firstOrNull { it.offset.y >= 0 } ?: visible.lastOrNull() ?: return 0f
    if (info.totalItemsCount <= visible.size) return 0f
    val scrolled = first.index + first.offset.y.toFloat() / first.size.height.coerceAtLeast(1)
    return (scrolled / (info.totalItemsCount - visible.size)).coerceIn(0f, 1f)
}

/** 字母导航「最后一个字母」的信号：滚到列表最底，而不是把尾组组头钉到顶部。 */
private const val SCROLL_TO_END = -1

/** 字母导航跳转（列表）：最后一个字母 = 滚到最底（requestScrollToItem 末条会自动收在滚动范围底），其余跳组头。 */
fun LazyListState.requestLetterIndexScroll(idx: Int) {
    if (idx < 0) requestScrollToItem((layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) else requestScrollToItem(idx)
}

/** 字母导航跳转（网格）：同列表版。 */
fun LazyGridState.requestLetterIndexScroll(idx: Int) {
    if (idx < 0) requestScrollToItem((layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) else requestScrollToItem(idx)
}

/**
 * 右缘字母快速导航 + 侧边滚动进度条（规范见 docs/DESIGN.md §7.6）：
 * 静止 = Ink 20% 小竖条进度 thumb，随列表滚动沿轨道下滑/上滑；
 * 按住右缘滑动 = 进度条变胶囊跟手 + 圆形字母泡贴其左侧，松手消失。
 * scrollFraction 已跳过吸顶组头（pinned 时 offset < 0），避免 thumb 回跳。
 * scrollProgress 由调用方给 0..1 进度（scrollFraction() 对 List/Grid 都适用）；
 * onRequestScroll 收条目下标，调用方用 requestLetterIndexScroll() 落地
 * （最后一个字母 = 列表最底）。
 */
@Composable
fun LetterIndexRail(
    letters: List<String>,
    scrollProgress: () -> Float,
    onRequestScroll: (Int) -> Unit,
    itemIndex: (String) -> Int?,
    modifier: Modifier = Modifier,
) {
    if (letters.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    var active by remember { mutableStateOf<String?>(null) }
    var activeY by remember { mutableStateOf<Float?>(null) }
    val fraction by remember(scrollProgress) { derivedStateOf(scrollProgress) }

    fun select(letter: String, y: Float) {
        if (active != letter) {
            active = letter
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        activeY = y
        // 滑到最底 = 列表最底：尾组内容不足一屏时若只跳组头会钉在顶部，再也没法往下
        val idx = if (letter == letters.last()) SCROLL_TO_END else itemIndex(letter) ?: return
        onRequestScroll(idx)
    }

    BoxWithConstraints(modifier) {
        val trackH = maxHeight
        // 静止：小竖条进度 thumb（素色 Ink 20%，任何底色可读）
        val thumbH = minOf(56.dp, trackH / 4)
        // 触控层：整条右缘区域
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(letters) {
                    detectTapGestures { pos -> select(letterAt(letters, pos.y), pos.y) }
                }
                .pointerInput(letters) {
                    detectVerticalDragGestures(
                        onDragStart = { pos -> select(letterAt(letters, pos.y), pos.y) },
                        onDragEnd = { active = null; activeY = null },
                        onDragCancel = { active = null; activeY = null },
                    ) { change, _ ->
                        change.consume()
                        select(letterAt(letters, change.position.y), change.position.y)
                    }
                },
        )
        val letter = active
        val y = activeY
        if (letter == null || y == null) {
            // 静止：小竖条进度 thumb，位置 = 滚动进度，随内容下滑/上滑
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        IntOffset(0, ((trackH - thumbH).toPx() * fraction).roundToInt())
                    }
                    .width(6.dp)
                    .height(thumbH)
                    .background(Ink.copy(alpha = 0.20f), CircleShape),
            )
        } else {
            // 长按滑动：进度条变胶囊跟手（Ink 32%），圆形字母泡贴其左侧，松手消失
            val capsuleH = minOf(120.dp, trackH / 2)
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        IntOffset(
                            0,
                            (y - capsuleH.toPx() / 2)
                                .coerceIn(0f, (trackH - capsuleH).toPx())
                                .roundToInt(),
                        )
                    }
                    .width(8.dp)
                    .height(capsuleH)
                    .background(Ink.copy(alpha = 0.32f), CircleShape),
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        val cy = y.coerceIn(22.dp.toPx(), (trackH - 22.dp).toPx())
                        IntOffset(-(14.dp).toPx().roundToInt(), (cy - 22.dp.toPx()).roundToInt())
                    }
                    .size(44.dp)
                    .background(Accent, CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(letter, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

/** 列表字母组头（配 stickyHeader 使用）：垫底色避免滚动行透出。 */
@Composable
fun LetterHeader(letter: String, bg: Color = Bg) {
    Box(Modifier.fillMaxWidth().background(bg)) {
        Text(
            letter,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Accent,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
        )
    }
}
