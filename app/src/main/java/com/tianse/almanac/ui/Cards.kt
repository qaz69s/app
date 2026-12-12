package com.tianse.almanac.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.almanac.Almanac
import com.tianse.almanac.Palette

private fun Palette.luckColor(w: String) = if (w == "吉" || w == "黄道") goodC else badC

/** 顶部大字：公历日期、农历月日、干支、节日标签 */
@Composable
fun Hero(i: Almanac.Day, t: Palette) {
    val tags = buildList {
        if (i.jieqi.isNotEmpty()) add(i.jieqi)
        addAll(i.festivals.take(2))
        i.holiday?.let { add(it.name + if (it.work) "·班" else "·休") }
    }.take(3)
    val w = LocalConfiguration.current.screenWidthDp
    val big = (w * 0.17f).coerceIn(54f, 72f)
    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${i.y}年${i.m}月${i.d}日 · 星期${i.week}", fontSize = 13.sp, color = t.muC)
        Text(
            i.lunarMD, fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = big.sp, lineHeight = (big * 1.1f).sp,
            letterSpacing = 4.sp, color = t.txC, modifier = Modifier.padding(top = 10.dp), maxLines = 1, softWrap = false,
        )
        Text(
            buildAnnotatedString {
                append(i.yearGZ)
                withStyle(SpanStyle(color = t.acC)) { append(i.animal) }
                append("年 · ${i.monthGZ}月 · ${i.dayGZ}日")
            },
            fontSize = 15.sp, color = t.txC, modifier = Modifier.padding(top = 8.dp),
        )
        Row(
            Modifier.padding(top = 12.dp).height(26.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            for (tag in tags) {
                Box(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(Color(246, 180, 74, 56))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) { Text(tag, fontSize = 13.sp, color = t.txC, maxLines = 1, softWrap = false) }
            }
        }
    }
}

/** 宜 / 忌 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YiJi(i: Almanac.Day, t: Palette) {
    @Composable
    fun Col(mark: String, items: List<String>, bg: Color, m: Modifier) {
        Column(m) {
            Box(Modifier.padding(bottom = 8.dp).size(30.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                Text(mark, color = Color.White, fontFamily = Serif, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            if (items.isEmpty()) Text("诸事不宜", fontSize = 15.sp, color = t.muC, lineHeight = 26.sp)
            else FlowRow {
                for (s in items) Text(s, fontSize = 15.sp, lineHeight = 26.sp, color = t.txC, modifier = Modifier.padding(end = 10.dp))
            }
        }
    }
    // 不用 IntrinsicSize：FlowRow 的固有高度只算一行，会把多行的宜/忌裁掉
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Col("宜", i.yi, t.goodC, Modifier.weight(1f))
        Col("忌", i.ji, t.badC, Modifier.weight(1f).drawBehind {
            val x = -14.dp.toPx()
            drawLine(t.lnC, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 1.dp.toPx())
        })
    }
}

@Composable
private fun Grid(cols: Int, rowGap: Int, items: List<@Composable () -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(rowGap.dp)) {
        for (row in items.chunked(cols)) Row(Modifier.fillMaxWidth()) {
            for (c in row) Box(Modifier.weight(1f)) { c() }
            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** 冲煞 / 值神 / 建除 / 星宿 / 纳音 / 年纳音 + 彭祖百忌 */
@Composable
fun Details(i: Almanac.Day, t: Palette) {
    fun tagged(main: String, tag: String) = buildAnnotatedString {
        append(main)
        withStyle(SpanStyle(fontSize = 11.sp, color = t.luckColor(tag))) { append(" $tag") }
    }
    val items = listOf(
        "冲煞" to buildAnnotatedString { append("冲${i.chongAnimal} 煞${i.sha}") },
        "值神" to tagged(i.tianshen, i.tianshenType),
        "建除" to buildAnnotatedString { append("${i.zhixing}日") },
        "星宿" to tagged(i.xiu + i.zheng + i.xiuAnimal, i.xiuLuck),
        "纳音" to buildAnnotatedString { append(i.dayNaYin) },
        "年纳音" to buildAnnotatedString { append(i.yearNaYin) },
    )
    Grid(3, 14, items.map { (k, v) ->
        @Composable {
            Column {
                Text(k, fontSize = 12.sp, color = t.muC)
                Text(v, fontSize = 15.sp, color = t.txC, modifier = Modifier.padding(top = 4.dp))
            }
        }
    })
    Divider(t)
    Text("彭祖百忌", fontSize = 12.sp, color = t.muC, modifier = Modifier.padding(top = 12.dp))
    Text(
        "${i.pzGan}\n${i.pzZhi}", fontFamily = Serif, fontSize = 15.sp, lineHeight = 27.sp, color = t.txC,
        modifier = Modifier.padding(top = 4.dp),
    )
}

/** 吉神方位 + 胎神占方 */
@Composable
fun Positions(i: Almanac.Day, t: Palette) {
    SectionTitle(t, "吉神方位")
    val d = listOf("财神" to i.cai, "喜神" to i.xi, "福神" to i.fu, "阳贵" to i.yang, "阴贵" to i.yin)
    Row(Modifier.fillMaxWidth()) {
        for ((k, v) in d) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(k, fontSize = 12.sp, color = t.muC)
            Text(v, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = t.txC, modifier = Modifier.padding(top = 4.dp))
        }
    }
    Divider(t, 14.dp)
    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("胎神占方", fontSize = 12.sp, color = t.muC)
        Text(i.tai, fontSize = 15.sp, color = t.txC, modifier = Modifier.padding(start = 10.dp))
    }
}

/** 十二时辰吉凶，点一个看详情；今天会框出当前时辰 */
@Composable
fun Times(i: Almanac.Day, t: Palette, nowZhi: Int, fx: Boolean) {
    var sel by remember(i.y, i.m, i.d) { mutableStateOf<Int?>(null) }
    SectionTitle(t, "时辰吉凶")
    Grid(6, 6, i.times.mapIndexed { b, q ->
        @Composable {
            val on = sel == b
            Column(
                Modifier.padding(horizontal = 3.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(if (on) Color(127, 127, 127, 71) else Color(127, 127, 127, 31))
                    .then(if (b == nowZhi) Modifier.border(1.5.dp, t.acC, RoundedCornerShape(12.dp)) else Modifier)
                    .pressable(fx) { sel = if (on) null else b }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(q.zhi, fontFamily = Serif, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = t.txC)
                Text(q.luck, fontSize = 11.sp, color = if (q.luck == "吉") t.goodC else t.badC, modifier = Modifier.padding(top = 1.dp))
            }
        }
    })
    val r = sel?.let { i.times[it] }
    if (r != null) Rise(fx, sel) {
        Column(Modifier.padding(top = 12.dp)) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("${r.gz}时") }
                    append(" ")
                    withStyle(SpanStyle(color = t.muC)) { append("${r.range}点 · ${r.tianshen} · 冲${r.chong} 煞${r.sha}") }
                },
                fontSize = 13.sp, lineHeight = 23.sp, color = t.txC,
            )
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = t.goodC)) { append("宜") }
                    append(" " + r.yi.joinToString(" ").ifEmpty { "—" })
                },
                fontSize = 13.sp, lineHeight = 23.sp, color = t.txC,
            )
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = t.badC)) { append("忌") }
                    append(" " + r.ji.joinToString(" ").ifEmpty { "—" })
                },
                fontSize = 13.sp, lineHeight = 23.sp, color = t.txC,
            )
        }
    }
}

/** 吉神宜趋 / 凶煞宜忌 */
@Composable
fun Shen(i: Almanac.Day, t: Palette) {
    @Composable
    fun Line(label: String, w: List<String>, c: Color) {
        Row(Modifier.padding(vertical = 4.dp)) {
            Text(label, fontSize = 12.sp, color = c, modifier = Modifier.width(52.dp).padding(top = 3.dp))
            Text(w.joinToString(" ").ifEmpty { "无" }, fontSize = 14.sp, lineHeight = 24.sp, color = t.txC, modifier = Modifier.padding(start = 12.dp))
        }
    }
    Line("吉神宜趋", i.jishen, t.goodC)
    Line("凶煞宜忌", i.xiongsha, t.badC)
}

/** 节气：上一个 / 下一个，物候、数九三伏、月相、星座 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JieQi(i: Almanac.Day, t: Palette) {
    val left = Almanac.daysBetween(Almanac.key(i.y, i.m, i.d), i.nextJQ.ymd)
    fun md(s: String): String { val p = s.split("-"); return "${p[1].toInt()}月${p[2].toInt()}日" }
    val extra = listOf(i.shujiu, i.fu3).filter { it.isNotEmpty() }.joinToString(" · ")
    SectionTitle(t, "节气")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f)) {
            Text(if (i.jieqi.isNotEmpty()) "今日" else md(i.prevJQ.ymd), fontSize = 12.sp, color = t.muC)
            Text(
                i.jieqi.ifEmpty { i.prevJQ.name }, fontFamily = Serif, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                color = t.txC, modifier = Modifier.padding(top = 2.dp),
            )
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text("${md(i.nextJQ.ymd)} · ${if (left == 1) "明天" else "$left 天后"}", fontSize = 12.sp, color = t.muC, textAlign = TextAlign.End)
            Text(
                i.nextJQ.name, fontFamily = Serif, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = t.acC,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
    Divider(t)
    FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("${i.hou} · ${i.wuhou}", fontSize = 13.sp, color = t.muC)
        if (extra.isNotEmpty()) Text(extra, fontSize = 13.sp, color = t.muC)
        Text("月相 ${i.yuexiang}", fontSize = 13.sp, color = t.muC)
        Text(i.xingzuo, fontSize = 13.sp, color = t.muC)
    }
}

/** 月历的一个格子 */
@Composable
fun DayCell(c: Almanac.Cell, t: Palette, selected: Boolean, isToday: Boolean, showHol: Boolean, fx: Boolean, onClick: () -> Unit) {
    val dow = Almanac.Ymd(c.y, c.m, c.d).dayOfWeek()
    val weekend = dow == 0 || dow == 6
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(shape)
            .background(if (selected) t.acC else Color.Transparent)
            .then(if (isToday && !selected) Modifier.border(1.5.dp, t.acC, shape) else Modifier)
            .pressable(fx, onClick)
            .then(if (c.other) Modifier.background(Color.Transparent) else Modifier),
    ) {
        val alpha = if (c.other) .38f else 1f
        Column(
            Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                c.d.toString(), fontSize = 16.sp, lineHeight = 18.sp,
                fontWeight = if (selected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                color = (if (selected) t.bg2C else if (weekend) t.acC else t.txC).copy(alpha = alpha),
            )
            val long = c.sub.length > 2
            Text(
                c.sub, fontSize = if (long) 9.sp else 10.sp, letterSpacing = if (long) (-0.6).sp else 0.sp, lineHeight = 13.sp,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, modifier = Modifier.padding(top = 1.dp),
                color = (if (selected) t.bg2C else if (c.hot) t.acC else t.muC).copy(alpha = alpha),
            )
        }
        if (showHol && c.hol != null) Text(
            c.hol, fontSize = 9.sp, lineHeight = 9.sp,
            color = (if (selected) t.bg2C else if (c.hol == "休") t.goodC else t.badC).copy(alpha = alpha),
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 3.dp),
        )
    }
}
