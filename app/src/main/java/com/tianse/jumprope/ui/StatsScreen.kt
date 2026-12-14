package com.tianse.jumprope.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.jumprope.Record
import com.tianse.jumprope.Stats
import com.tianse.jumprope.mmss
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StatsScreen(records: List<Record>, now: Long, onOpen: (Record) -> Unit, onDelete: (Record) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text("统计", color = Gold, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("累计 ${records.size} 次训练 · ${records.sumOf { it.count }} 下", color = Dim, fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("今日", "${Stats.day(records, now, 0)}", Modifier.weight(1f), Gold, Ic.Sun)
            StatTile("本周", "${Stats.week(records, now)}", Modifier.weight(1f), icon = Ic.Calendar)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("连续打卡", "${Stats.streak(records, now)} 天", Modifier.weight(1f), Mint, Ic.Flame)
            StatTile("单次最高", "${Stats.best(records)}", Modifier.weight(1f), icon = Ic.Trophy)
        }

        Spacer(Modifier.height(16.dp))
        GlassCard {
            val w = Stats.days(records, now, 7)
            SectionTitle("近 7 天", "共 ${w.sum()} 下")
            Spacer(Modifier.height(14.dp))
            WeekBars(w, now)
        }

        Spacer(Modifier.height(16.dp))
        GlassCard {
            SectionTitle("打卡日历", "近 5 周")
            Spacer(Modifier.height(12.dp))
            Heat(records, now)
        }

        Spacer(Modifier.height(16.dp))
        GlassCard(pad = 12.dp) {
            SectionTitle("训练记录", "点击看成绩图 · 长按删除")
            Spacer(Modifier.height(8.dp))
            if (records.isEmpty()) {
                Text("还没有记录，去跳一组吧。", color = Dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 16.dp))
            }
            val fmt = remember { SimpleDateFormat("M月d日 HH:mm", Locale.CHINA) }
            val best = Stats.best(records)
            records.take(60).forEach { r ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x0FFFFFFF))
                        .combinedClickable(onClick = { onOpen(r) }, onLongClick = { onDelete(r) })
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(38.dp).clip(CircleShape)
                            .background(if (r.count == best) GoldBrush else Brush.linearGradient(listOf(Glass, Glass))),
                        contentAlignment = Alignment.Center,
                    ) { Ico(if (r.count == best) Ic.Trophy else Ic.Pulse, if (r.count == best) Navy else Gold, 18.dp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${r.count} 下", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("${fmt.format(r.time)} · ${mmss(r.sec)} · ${r.pace}/分", color = Dim, fontSize = 12.sp)
                    }
                    Text("分享 ›", color = Gold, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun WeekBars(days: IntArray, now: Long) {
    val max = (days.maxOrNull() ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(150.dp), verticalAlignment = Alignment.Bottom) {
        days.forEachIndexed { i, n ->
            val t = Stats.dayStart(now, 6 - i)
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom) {
                if (n > 0) Text("$n", color = if (i == 6) Gold else Dim, fontSize = 10.sp)
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier
                        .width(20.dp)
                        .height((86f * n / max).coerceAtLeast(4f).dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (i == 6) Brush.verticalGradient(listOf(Gold, Amber))
                            else Brush.verticalGradient(listOf(Gold.copy(alpha = if (n > 0) 0.55f else 0.15f), Gold.copy(alpha = 0.15f)))
                        ),
                )
                Spacer(Modifier.height(6.dp))
                Text(if (i == 6) "今" else Stats.weekday(t), color = if (i == 6) Gold else Dim, fontSize = 11.sp)
            }
        }
    }
}

/** 近 5 周热力日历，周一起 */
@Composable
private fun Heat(records: List<Record>, now: Long) {
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    val dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7      // 周一=0
    val total = 35
    val firstBack = 28 + dow                                // 网格第一格距今天数
    val vals = IntArray(total) { i -> val back = firstBack - i; if (back < 0) -1 else Stats.day(records, now, back) }
    val max = vals.maxOrNull()?.coerceAtLeast(1) ?: 1
    Row(Modifier.fillMaxWidth()) {
        listOf("一", "二", "三", "四", "五", "六", "日").forEach {
            Text(it, color = Dim, fontSize = 10.sp, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
    Spacer(Modifier.height(6.dp))
    for (w in 0 until 5) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (d in 0 until 7) {
                val v = vals[w * 7 + d]
                val isToday = firstBack - (w * 7 + d) == 0
                Box(
                    Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when {
                                v < 0 -> Color.Transparent
                                v == 0 -> Color(0x12FFFFFF)
                                else -> Gold.copy(alpha = 0.25f + 0.75f * v / max)
                            }
                        )
                        .then(if (isToday) Modifier.border(1.5.dp, Ink, RoundedCornerShape(6.dp)) else Modifier),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}
