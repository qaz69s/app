package com.tianse.almanac.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.almanac.Almanac
import com.tianse.almanac.Palette
import kotlin.math.abs
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow

/** 月历卡片：左右滑动（跟手分页）或 ‹ › 翻月，点标题打开"查日子"，点日期切换当天，休 / 班角标 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MonthCalendar(
    y: Int, m: Int, sel: String, today: String, t: Palette, monFirst: Boolean, holiday: Boolean, hv: Int, dir: Int, fx: Boolean,
    onTitle: () -> Unit, onPick: (Int, Int, Int) -> Unit, onMonth: (Int) -> Unit, onToday: () -> Unit,
) {
    val order = if (monFirst) listOf(1, 2, 3, 4, 5, 6, 0) else listOf(0, 1, 2, 3, 4, 5, 6)
    val viewingToday = today.startsWith("$y-${Almanac.pad(m)}")
    val target = (y - BASE_Y) * 12 + (m - 1)
    val pager = rememberPagerState(initialPage = target) { PAGES }
    val onMonthNow by rememberUpdatedState(onMonth)
    val targetNow by rememberUpdatedState(target)
    val scope = rememberCoroutineScope()

    var auto by remember { mutableStateOf(false) }
    // 外部改了月份（箭头、查日子、回到今天）→ 翻到那一页；远的先跳到相邻页再滑过去，避免一路滚过几十页卡顿
    LaunchedEffect(target) {
        if (pager.currentPage != target && !pager.isScrollInProgress) {
            auto = true
            try {
                val d = target - pager.currentPage
                if (fx) {
                    if (abs(d) > 1) pager.scrollToPage(target - if (d > 0) 1 else -1)
                    pager.animateScrollToPage(target, animationSpec = tween(300, easing = EaseOutCubic))
                } else pager.scrollToPage(target)
            } finally { auto = false }
        }
    }
    // 手指翻页停下 → 同步月份
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { p -> if (!auto && p != targetNow) onMonthNow(p - targetNow) }
    }
    // 后台预算前后 3 个月的格子，滑过去时直接显示
    LaunchedEffect(target, monFirst, hv) {
        withContext(Dispatchers.Default) {
            for (o in listOf(1, -1, 2, -2, 3, -3)) {
                val p = target + o; if (p !in 0 until PAGES) continue
                val py = BASE_Y + p / 12; val pm = p % 12 + 1
                if (!Almanac.hasGrid(py, pm, monFirst, hv)) try { Almanac.monthGrid(py, pm, monFirst, hv) } catch (_: Exception) {}
            }
        }
    }

    Column {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp, 30.dp).clip(RoundedCornerShape(10.dp)).tap { onMonth(-1) }, contentAlignment = Alignment.Center) {
                Text("‹", fontSize = 20.sp, lineHeight = 20.sp, color = t.txC)
            }
            Text(
                buildAnnotatedString {
                    append("${y}年${m}月 ")
                    withStyle(SpanStyle(fontSize = 11.sp, color = t.muC, fontWeight = FontWeight.Normal)) { append("▾") }
                },
                fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = t.txC, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).tap(onTitle),
            )
            Box(Modifier.size(34.dp, 30.dp).clip(RoundedCornerShape(10.dp)).tap { onMonth(1) }, contentAlignment = Alignment.Center) {
                Text("›", fontSize = 20.sp, lineHeight = 20.sp, color = t.txC)
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (d in order) Text(Almanac.WEEK[d], fontSize = 12.sp, color = t.muC, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        }
        HorizontalPager(
            state = pager, modifier = Modifier.fillMaxWidth(), pageSpacing = 16.dp, beyondBoundsPageCount = 2,
            verticalAlignment = Alignment.Top,
        ) { page ->
            val py = BASE_Y + page / 12; val pm = page % 12 + 1
            val cells = remember(py, pm, monFirst, hv) { Almanac.monthGrid(py, pm, monFirst, hv) }
            Column(
                Modifier.graphicsLayer {
                    // 离开中心的一页稍微淡出，翻页更柔和
                    val off = abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                    alpha = 1f - off * .5f
                },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (row in cells.chunked(7)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in row) {
                        val k = Almanac.key(c.y, c.m, c.d)
                        Box(Modifier.weight(1f)) {
                            DayCell(c, t, k == sel, k == today, holiday, fx) { onPick(c.y, c.m, c.d) }
                        }
                    }
                }
            }
        }
        // 按钮位置常驻（隐藏时透明且不可点），避免出现/消失时卡片高度跳动
        val showToday = !viewingToday || sel != today
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).graphicsLayer { alpha = if (showToday) 1f else 0f }, contentAlignment = Alignment.Center) {
            Text(
                "回到今天", fontSize = 13.sp, color = t.acC,
                modifier = Modifier.clip(RoundedCornerShape(999.dp)).border(1.dp, t.lnC, RoundedCornerShape(999.dp))
                    .then(if (showToday) Modifier.tap(onToday) else Modifier).padding(horizontal = 16.dp, vertical = 5.dp),
            )
        }
    }
}

private const val BASE_Y = 1900
private const val PAGES = (2100 - BASE_Y + 1) * 12
