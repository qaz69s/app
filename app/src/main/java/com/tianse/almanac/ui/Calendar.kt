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

/** 月历卡片：左右滑动或 ‹ › 翻月，点标题打开"查日子"，点日期切换当天，休 / 班角标 */
@Composable
fun MonthCalendar(
    y: Int, m: Int, sel: String, today: String, t: Palette, monFirst: Boolean, holiday: Boolean, hv: Int, dir: Int, fx: Boolean,
    onTitle: () -> Unit, onPick: (Int, Int, Int) -> Unit, onMonth: (Int) -> Unit, onToday: () -> Unit,
) {
    val cells = remember(y, m, monFirst, hv) { Almanac.monthGrid(y, m, monFirst) }
    val order = if (monFirst) listOf(1, 2, 3, 4, 5, 6, 0) else listOf(0, 1, 2, 3, 4, 5, 6)
    val viewingToday = today.startsWith("$y-${Almanac.pad(m)}")
    val density = LocalDensity.current
    var drag by remember { mutableFloatStateOf(0f) }
    val dragShown by animateFloatAsState(drag, if (drag == 0f) tween(200) else tween(0), label = "drag")
    val onMonthNow by rememberUpdatedState(onMonth)

    // 翻月动画：从 dir 方向 40dp 处淡入（原版 tsmonth）
    val enter = remember("$y-$m") { Animatable(if (fx) 0f else 1f) }
    LaunchedEffect("$y-$m") { if (fx) enter.animateTo(1f, tween(300, easing = EaseOutBack)) }

    Column(
        Modifier.pointerInput(Unit) {
            // 只观察不消费：横向拖动跟手，松手超过 50dp 翻月；纵向滚动不受影响
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val sx = down.position.x; val sy = down.position.y
                var lx = sx; var ly = sy
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                    lx = c.position.x; ly = c.position.y
                    val dx = lx - sx; val dy = ly - sy
                    if (abs(dx) > abs(dy)) drag = (dx * 0.5f / density.density).coerceIn(-80f, 80f)
                    if (!c.pressed) break
                }
                drag = 0f
                val dx = (lx - sx) / density.density; val dy = (ly - sy) / density.density
                if (abs(dx) > 50 && abs(dx) > abs(dy) * 1.4f) onMonthNow(if (dx < 0) 1 else -1)
            }
        },
    ) {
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
        Column(
            Modifier.graphicsLayer {
                translationX = dragShown * density.density + (1 - enter.value) * dir * 40.dp.toPx()
                alpha = enter.value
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
        if (!viewingToday || sel != today) {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                Text(
                    "回到今天", fontSize = 13.sp, color = t.acC,
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).border(1.dp, t.lnC, RoundedCornerShape(999.dp))
                        .tap(onToday).padding(horizontal = 16.dp, vertical = 5.dp),
                )
            }
        }
    }
}
