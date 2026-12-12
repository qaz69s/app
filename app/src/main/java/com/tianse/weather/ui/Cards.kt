@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.tianse.weather.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.drawText
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.weather.data.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

// ======================= 顶部主信息 =======================

@Composable
fun DayInfoCard(c: CityWeather) {
    val p = LocalPalette.current
    val fx = LocalFx.current
    val line = remember(c.localIso) { Astro.dateLine(c.localIso) }
    val term = line?.term
    val shown by animateIntAsState(c.temp, if (fx) tween(700) else tween(0), label = "temp")
    val phase = c.sky?.phase?.takeIf { it == "黄金时刻" || it == "蓝调时刻" }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (line != null) {
            Row(horizontalArrangement = Arrangement.Center) {
                T(line.text, 13.sp, p.mu)
                if (term != null && term.inDays <= 7) {
                    Spacer(Modifier.width(8.dp))
                    T(if (term.inDays == 0) "今日${term.name}节气" else "${term.inDays} 天后${term.name}节气", 13.sp, p.ac)
                }
            }
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
            T("$shown", 112.sp, p.tx, FontWeight.ExtraLight, lineHeight = 116.sp)
            T("°", 36.sp, p.tx, FontWeight.Light, modifier = Modifier.padding(top = 14.dp))
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            WIcon(c.hours.firstOrNull()?.icon ?: c.tipIcon, p.ac, 22.dp)
            Spacer(Modifier.width(8.dp))
            T(c.cond, 20.sp, weight = FontWeight.Medium)
            Spacer(Modifier.width(8.dp))
            T("${c.hi}° / ${c.lo}°", 16.sp, p.mu)
        }
        FlowRow(
            Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (c.aqi != null && c.aqi > 0) Chip("空气 ${c.aqiLabel} ${c.aqi}", dot = argb(Aqi.color(c.aqi)))
            Chip("体感 ${c.feels}°")
            c.vsYesterday?.let { Chip(it) }
            if (phase != null) Chip("此刻 · $phase", bg = Color(255, 190, 120, 71))
        }
        T(c.tip, 14.sp, p.mu, modifier = Modifier.padding(top = 10.dp, start = 8.dp, end = 8.dp), align = TextAlign.Center, lineHeight = 20.sp)
        if (term != null && term.inDays == 0 && term.note.isNotEmpty()) {
            T("${term.name} · ${term.note}", 13.sp, p.ac, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

// ======================= 预警 =======================

@Composable
fun AlertsCard(c: CityWeather) {
    if (c.alerts.isEmpty()) return
    val p = LocalPalette.current
    var open by remember { mutableStateOf<String?>(null) }
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (a in c.alerts) {
            val col = argb(a.color)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, col, RoundedCornerShape(8.dp))
                    .drawBehind { drawRect(col, size = Size(4.dp.toPx(), size.height)) }
                    .clickable { open = if (open == a.id) null else a.id }
            ) {
                Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.clip(RoundedCornerShape(4.dp)).background(col).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            T(a.type + if (a.level.isNotEmpty()) " · ${a.level}" else "", 11.sp, Color.White)
                        }
                        Spacer(Modifier.width(8.dp))
                        T(a.title, 14.sp, weight = FontWeight.SemiBold)
                    }
                    AnimatedVisibility(open == a.id) {
                        Column(Modifier.padding(top = 8.dp)) {
                            T(a.text, 13.sp, p.mu, lineHeight = 20.sp)
                            T(a.sender + if (a.expire.isNotEmpty()) " · 有效至 ${a.expire}" else "", 12.sp, p.mu, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

// ======================= 短时降水 =======================

@Composable
fun MinutelyRainCard(c: CityWeather) {
    val bars = c.rainBars ?: return
    val p = LocalPalette.current
    val dense = bars.size > 12
    var grown by remember(c.id, c.time) { mutableStateOf(false) }
    LaunchedEffect(c.id, c.time) { grown = true }
    val k by animateFloatAsState(if (grown || !LocalFx.current) 1f else 0f, tween(600), label = "grow")
    WCard {
        CardTitle("短时降水 · 未来 2 小时")
        c.rainSrc?.let { T(it + (c.rainSlots?.let { s -> " · 每 $s 分钟" } ?: ""), 11.sp, p.mu, modifier = Modifier.padding(bottom = 6.dp).offset(y = (-4).dp)) }
        c.rainText?.let { T(it, 16.sp, weight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp)) }
        Row(Modifier.fillMaxWidth().height(32.dp), horizontalArrangement = Arrangement.spacedBy(if (dense) 2.dp else 5.dp), verticalAlignment = Alignment.Bottom) {
            bars.forEach { v ->
                Box(
                    Modifier.weight(1f).fillMaxHeight(v / 100f * k + 0.0001f)
                        .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                        .background(p.ac.copy(alpha = if (v <= 4) 0.3f else 0.85f))
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("现在", "30 分", "1 小时", "90 分", "2 小时").forEach { T(it, 11.sp, p.mu) }
        }
    }
}

// ======================= 逐小时 =======================

/** 平滑曲线（与 Web 版 smoothPath 相同的三次贝塞尔） */
fun smoothPath(pts: List<Offset>): Path {
    val path = Path()
    if (pts.size < 2) return path
    path.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) {
        val (f, d) = pts[i - 1]; val (h, y) = pts[i]
        val g = (f + h) / 2
        path.cubicTo(g, d, g, y, h, y)
    }
    return path
}

@Composable
fun HourlyCard(c: CityWeather) {
    if (c.hours.isEmpty()) return
    val p = LocalPalette.current
    var sel by remember(c.id) { mutableStateOf<Int?>(null) }
    val chartH = 72.dp
    val n = c.hours.size
    val temps = c.hours.map { it.temp }
    val mn = temps.min(); val mx = temps.max(); val span = max(mx - mn, 1)
    val fx = LocalFx.current
    var drawn by remember(c.id, c.time) { mutableStateOf(false) }
    LaunchedEffect(c.id, c.time) { drawn = true }
    val prog by animateFloatAsState(if (drawn || !fx) 1f else 0f, tween(1200, 250), label = "draw")
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    WCard {
        T(c.hoursTitle, 13.sp, p.mu, FontWeight.Medium, modifier = Modifier.padding(bottom = 6.dp))
        // 一屏看完 24 小时：曲线铺满卡片宽度，每 3 小时标一次温度/图标/时间，点任意位置看那一小时
        val step = if (n > 12) 3 else 1
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val colW = maxWidth / n
            Column(Modifier.fillMaxWidth().clickableColumns(n) { sel = if (sel == it) null else it }) {
                Canvas(Modifier.fillMaxWidth().height(chartH)) {
                    val cw = size.width / n
                    val top = 22.dp.toPx(); val bot = 8.dp.toPx()
                    val pts = temps.mapIndexed { i, t -> Offset(cw * i + cw / 2, top + (1 - (t - mn).toFloat() / span) * (size.height - top - bot)) }
                    sel?.let { i -> drawRoundRect(p.ln, Offset(cw * i, 0f), androidx.compose.ui.geometry.Size(cw, size.height), androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())) }
                    val line = smoothPath(pts)
                    val area = Path().apply { addPath(line); lineTo(pts.last().x, size.height); lineTo(pts[0].x, size.height); close() }
                    drawPath(area, Brush.verticalGradient(listOf(p.ac.copy(alpha = 0.28f * prog), Color.Transparent)))
                    clipRect(right = size.width * prog) {
                        drawPath(line, p.ac, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                    }
                    pts.forEachIndexed { i, o ->
                        val mark = i % step == 0 || i == sel
                        if (sel == i) {
                            drawCircle(p.bg2, 4.5.dp.toPx(), o)
                            drawCircle(p.ac, 4.5.dp.toPx(), o, style = Stroke(2.dp.toPx()))
                        } else if (mark) drawCircle(p.ac, 2.4.dp.toPx(), o)
                        if (mark) {
                            val tl = measurer.measure("${temps[i]}°", androidx.compose.ui.text.TextStyle(color = p.tx, fontSize = 11.sp, fontFeatureSettings = "tnum"))
                            val x = (o.x - tl.size.width / 2f).coerceIn(0f, size.width - tl.size.width)
                            drawText(tl, topLeft = Offset(x, o.y - 6.dp.toPx() - tl.size.height))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    for (g in 0 until n step step) {
                        val h = c.hours[g]
                        Box(Modifier.width(colW * minOf(step, n - g))) {
                            Column(
                                Modifier.width(colW).wrapContentWidth(unbounded = true).padding(vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                WIcon(h.icon, p.tx)
                                val rain = c.hours.subList(g, minOf(g + step, n)).maxOf { it.pop }
                                T(h.extra ?: if (rain >= 20) "$rain%" else "", 10.sp, RAIN_BLUE, modifier = Modifier.height(14.dp).padding(top = 1.dp), maxLines = 1)
                                val strong = g == 0 || h.label == "明天"
                                T(h.label, 11.sp, if (strong) p.tx else p.mu, if (strong) FontWeight.SemiBold else null, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        val s = sel
        if (s != null && s < n) {
            val h = c.hours[s]
            Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.ln).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(if (h.label == "明天") "明天 0时" else h.label, 14.sp, weight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp)); WIcon(h.icon, p.ac); Spacer(Modifier.width(8.dp))
                    T("${h.d.cond} · ${h.temp}°" + (h.sun?.let { " · $it" } ?: ""), 14.sp)
                    Spacer(Modifier.weight(1f))
                    T("×", 18.sp, p.mu, modifier = Modifier.clickable { sel = null }.padding(horizontal = 6.dp))
                }
                val items = listOfNotNull(
                    "体感" to "${h.d.feels}°", "降水概率" to "${h.d.pop}%", "降水量" to "${oneDecimal(h.d.mm)} mm",
                    "风" to h.d.wind, "湿度" to "${h.d.hum}%",
                    if (h.d.aqi != null) "空气" to "${h.d.aqi} ${Aqi.shortLabel(h.d.aqi)}" else h.d.uv?.let { "紫外线" to "$it" },
                )
                Grid(items, 3) { (k, v) -> Column(Modifier.padding(vertical = 4.dp)) { T(k, 11.sp, p.mu); T(v, 14.sp, mono = true) } }
            }
        }
    }
}

/** 简单网格 */
@Composable
fun <X> Grid(items: List<X>, cols: Int, gap: androidx.compose.ui.unit.Dp = 8.dp, cell: @Composable (X) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(gap / 2)) {
        items.chunked(cols).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { Box(Modifier.weight(1f)) { cell(it) } }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// ======================= 逐日 =======================

@Composable
fun AqiBadge(a: Int?) {
    if (a == null) return
    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(argb(Aqi.color(a))).padding(horizontal = 5.dp, vertical = 1.dp)) {
        T(Aqi.shortLabel(a), 10.sp, if (a > 150) Color.White else hex("#1b2430"), maxLines = 1)
    }
}

private fun estimatePeriods(d: DayItem): List<Period> {
    val u = d.hi - d.lo
    return listOf(
        Period("早晨", jsRound(d.lo + u * 0.2), d.icon), Period("午后", jsRound(d.lo + u * 0.9), d.icon),
        Period("傍晚", jsRound(d.lo + u * 0.55), d.icon), Period("夜间", d.lo, d.icon),
    )
}

@Composable
fun DayDetail(d: DayItem) {
    val p = LocalPalette.current
    val periods = d.periods.ifEmpty { estimatePeriods(d) }
    Column(Modifier.padding(bottom = 14.dp)) {
        T("${d.name} ${d.date} · ${d.cond},${d.lo}° 到 ${d.hi}°", 13.sp, p.mu, modifier = Modifier.padding(bottom = 8.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            periods.forEachIndexed { i, x ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(p.ln))
                Column(Modifier.weight(1f).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    T(x.name, 12.sp, p.mu)
                    WIcon(x.icon, p.tx, modifier = Modifier.padding(vertical = 4.dp))
                    T("${x.temp}°", 16.sp, weight = FontWeight.Medium, mono = true)
                }
            }
        }
        val rows = listOfNotNull(
            "降水" to "${d.pop}% · ${oneDecimal(d.mm)} mm",
            "风" to d.wind,
            d.uv?.let { "紫外线" to "$it" },
            d.hum?.let { "湿度" to "$it%" },
            if (d.rise != null && d.set != null) "日出 / 日落" to "${d.rise} / ${d.set}" else null,
            d.aqi?.let { "空气" to "$it ${Aqi.shortLabel(it)}" },
        )
        Spacer(Modifier.height(10.dp))
        Grid(rows, 2, 14.dp) { (k, v) ->
            Row(Modifier.fillMaxWidth()) { T(k, 12.sp, p.mu); Spacer(Modifier.weight(1f)); T(v, 12.sp, mono = true) }
        }
    }
}

@Composable
fun DailyForecastCard(c: CityWeather, mode: String, onMode: (String) -> Unit) {
    if (c.days.isEmpty()) return
    val p = LocalPalette.current
    var sel by remember(c.id) { mutableStateOf<Int?>(null) }
    var all by remember(c.id) { mutableStateOf(false) }
    val total = c.days.size
    val days = if (mode == "trend" || all) c.days else c.days.take(7)
    val mn = days.minOf { it.lo }; val mx = days.maxOf { it.hi }; val span = max(mx - mn, 1).toFloat()
    WCard {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            T("$total 日预报", 13.sp, p.mu, FontWeight.Medium, modifier = Modifier.weight(1f))
            listOf("list" to "列表", "trend" to "趋势").forEach { (k, l) ->
                Box(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(if (mode == k) p.ln else Color.Transparent)
                        .clickable { onMode(k); sel = null }.padding(horizontal = 10.dp, vertical = 3.dp)
                ) { T(l, 12.sp, if (mode == k) p.tx else p.mu) }
            }
        }
        if (mode == "trend") {
            TrendChart(days, sel) { sel = if (sel == it) null else it }
            val s = sel
            if (s != null && s < days.size) {
                Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(1.dp).background(p.ln))
                Box(Modifier.padding(top = 10.dp)) { DayDetail(days[s]) }
            }
        } else {
            Box(Modifier.fillMaxWidth().height(1.dp).background(p.ln))
            days.forEachIndexed { i, d ->
                val open = sel == i
                Column {
                    Row(
                        Modifier.fillMaxWidth().clickable { sel = if (open) null else i }.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.width(52.dp)) {
                            T(d.name, 14.sp, if (i == 0) p.ac else p.tx, if (i == 0) FontWeight.SemiBold else null)
                            T(d.date, 11.sp, p.mu)
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.width(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            WIcon(d.icon, p.mu)
                            if (d.pop >= 30) T("${d.pop}%", 10.sp, RAIN_BLUE)
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Canvas(Modifier.weight(1f).height(4.dp)) {
                                val r = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
                                drawRoundRect(p.ln, cornerRadius = r)
                                val l = (d.lo - mn) / span * size.width
                                val w = max((d.hi - d.lo) / span * size.width, 6.dp.toPx())
                                drawRoundRect(
                                    Brush.horizontalGradient(listOf(RAIN_BLUE, p.ac), startX = l, endX = l + w),
                                    topLeft = Offset(l.coerceAtMost(size.width - w), 0f), size = Size(w, size.height), cornerRadius = r,
                                )
                            }
                            if (d.aqi != null) { Spacer(Modifier.width(6.dp)); AqiBadge(d.aqi) }
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(Modifier.width(76.dp), horizontalArrangement = Arrangement.End) {
                            T("${d.lo}° ", 13.sp, p.mu, mono = true)
                            T("${d.hi}°", 13.sp, p.tx, FontWeight.Medium, mono = true)
                        }
                        val rot by animateFloatAsState(if (open) 180f else 0f, label = "chev")
                        Spacer(Modifier.width(6.dp))
                        WIcon("chevron", p.mu, 12.dp, Modifier.rotate(rot), animate = false)
                    }
                    AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { DayDetail(d) }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(p.ln))
                }
            }
            if (total > 7) {
                T(
                    if (all) "收起" else "查看 $total 天预报", 13.sp, p.ac, align = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clickable { all = !all; sel = null }.padding(top = 12.dp, bottom = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun TrendChart(days: List<DayItem>, sel: Int?, onPick: (Int) -> Unit) {
    val p = LocalPalette.current
    val colW = 58.dp
    val n = days.size
    val mn = days.minOf { it.lo }; val mx = days.maxOf { it.hi }; val span = max(mx - mn, 1).toFloat()
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val hiColor = hex("#f0a45a")
    Box(Modifier.fillMaxWidth().horizontalScrollCompat()) {
        Column(Modifier.width(colW * n)) {
            Row {
                days.forEachIndexed { i, d ->
                    Column(
                        Modifier.width(colW).clip(RoundedCornerShape(10.dp)).background(if (sel == i) p.ln else Color.Transparent)
                            .clickable { onPick(i) }.padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        T(d.name, 13.sp, if (i == 0) p.ac else p.tx, if (i == 0) FontWeight.SemiBold else null)
                        T(d.date, 11.sp, p.mu)
                        WIcon(d.icon, p.tx, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
                        T(d.cond, 11.sp, p.mu, maxLines = 1)
                    }
                }
            }
            Canvas(Modifier.width(colW * n).height(120.dp).clickableColumns(n, onPick)) {
                val cw = size.width / n
                val sy = size.height / 120f
                fun y(t: Int) = (20 + (1 - (t - mn) / span) * 80) * sy
                val hp = days.mapIndexed { i, d -> Offset(cw * i + cw / 2, y(d.hi)) }
                val lp = days.mapIndexed { i, d -> Offset(cw * i + cw / 2, y(d.lo)) }
                drawPath(smoothPath(hp), hiColor, style = Stroke(2.dp.toPx()))
                drawPath(smoothPath(lp), RAIN_BLUE, style = Stroke(2.dp.toPx()))
                val st = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontFamily = Mono)
                hp.forEachIndexed { i, o ->
                    drawCircle(hiColor, 3.dp.toPx(), o)
                    val tl = measurer.measure("${days[i].hi}°", st.copy(color = p.tx))
                    drawText(tl, topLeft = Offset(o.x - tl.size.width / 2f, o.y - 7.dp.toPx() - tl.size.height))
                }
                lp.forEachIndexed { i, o ->
                    drawCircle(RAIN_BLUE, 3.dp.toPx(), o)
                    val tl = measurer.measure("${days[i].lo}°", st.copy(color = p.mu))
                    drawText(tl, topLeft = Offset(o.x - tl.size.width / 2f, o.y + 4.dp.toPx()))
                }
            }
            Row {
                days.forEach { d ->
                    Column(Modifier.width(colW), horizontalAlignment = Alignment.CenterHorizontally) {
                        T(if (d.pop >= 30) "${d.pop}%" else "", 11.sp, RAIN_BLUE, modifier = Modifier.height(15.dp))
                        Box(Modifier.height(18.dp)) { AqiBadge(d.aqi) }
                    }
                }
            }
        }
    }
}

// ======================= 空气质量 =======================

@Composable
fun AirQualityCard(c: CityWeather) {
    val aqi = c.aqi ?: return
    if (aqi <= 0) return
    val p = LocalPalette.current
    val f = c.aqiDetail
    WCard {
        CardTitle("空气质量")
        Row(verticalAlignment = Alignment.Bottom) {
            T("$aqi", 44.sp, weight = FontWeight.Light, mono = true, lineHeight = 48.sp)
            Spacer(Modifier.width(10.dp))
            T(c.aqiLabel ?: "", 15.sp, argb(Aqi.color(aqi)), FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
            Spacer(Modifier.weight(1f))
            if (f != null && f.primary != "—") T("首要污染物 ${f.primary}", 12.sp, p.mu, modifier = Modifier.padding(bottom = 8.dp))
        }
        Row(Modifier.padding(top = 10.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) {
            Aqi.COLORS.forEach { Box(Modifier.weight(1f).fillMaxHeight().background(argb(it))) }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(12.dp)) {
            val x = maxWidth * (aqi / 500f).coerceAtMost(1f)
            Box(Modifier.offset(x = x - 1.dp, y = 2.dp).width(2.dp).height(10.dp).background(p.tx))
        }
        if (f != null) {
            val items = listOf(
                Triple("PM2.5", f.pm25?.toString(), "μg/m³"), Triple("PM10", f.pm10?.toString(), "μg/m³"),
                Triple("O₃", f.o3?.toString(), "μg/m³"), Triple("NO₂", f.no2?.toString(), "μg/m³"),
                Triple("SO₂", f.so2?.toString(), "μg/m³"), Triple("CO", f.co?.let { oneDecimal(it) }, "mg/m³"),
            )
            Spacer(Modifier.height(8.dp))
            Grid(items, 3, 8.dp) { (k, v, u) ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.ln).padding(horizontal = 8.dp, vertical = 6.dp)) {
                    T(k, 11.sp, p.mu)
                    Row(verticalAlignment = Alignment.Bottom) { T(v ?: "--", 15.sp, mono = true); T(" $u", 10.sp, p.mu, maxLines = 1) }
                }
            }
            val h = f.hourly
            if (h.size > 3) {
                val top = max(100, h.maxOf { it.aqi }).toFloat()
                T("未来 24 小时空气", 12.sp, p.mu, modifier = Modifier.padding(top = 14.dp))
                Row(Modifier.padding(top = 6.dp).fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                    h.forEach {
                        Box(Modifier.weight(1f).fillMaxHeight(max(0.08f, it.aqi / top)).clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)).background(argb(Aqi.color(it.aqi)).copy(alpha = 0.9f)))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    T("现在", 11.sp, p.mu); T(h[h.size / 2].label, 11.sp, p.mu); T(h.last().label, 11.sp, p.mu)
                }
            }
        }
    }
}

// ======================= 大风 =======================

@Composable
fun WindCard(c: CityWeather) {
    val g = c.gust ?: return
    val p = LocalPalette.current
    WCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(84.dp).border(1.dp, p.ln, CircleShape)) {
                T("北", 11.sp, p.mu, modifier = Modifier.align(Alignment.TopCenter).padding(top = 3.dp))
                Canvas(Modifier.fillMaxSize().rotate(g.angle.toFloat())) {
                    val s = size.width / 84f
                    val path = Path().apply {
                        moveTo(42 * s, 16 * s); lineTo(49 * s, 50 * s); lineTo(42 * s, 44 * s); lineTo(35 * s, 50 * s); close()
                    }
                    drawPath(path, p.ac)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column {
                T(g.level, 34.sp, weight = FontWeight.Light, mono = true)
                T(g.dir, 13.sp, p.mu, modifier = Modifier.padding(top = 4.dp))
                T(g.speed, 13.sp, p.mu)
            }
        }
    }
}

// ======================= 生活指数 =======================

@Composable
fun LifeIndexCard(c: CityWeather) {
    if (c.life.isEmpty()) return
    val p = LocalPalette.current
    var sel by remember(c.id) { mutableStateOf<String?>(null) }
    WCard {
        CardTitle("生活指数 · 点一项看建议")
        Grid(c.life, 4, 6.dp) { y ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (sel == y.key) p.ln else Color.Transparent)
                    .clickable { sel = if (sel == y.key) null else y.key }.padding(vertical = 6.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                T(y.name, 12.sp, p.mu)
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(LIFE_COLORS[y.good.coerceIn(0, 2)]))
                    Spacer(Modifier.width(4.dp))
                    T(y.level, 15.sp, weight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        val d = c.life.firstOrNull { it.key == sel }
        if (d != null) {
            Box(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.ln).padding(horizontal = 12.dp, vertical = 10.dp)) {
                androidx.compose.material3.Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append("${d.name} · ${d.level}"); pop()
                        append(" "); append(d.detail)
                    },
                    color = p.tx, fontSize = 13.sp, lineHeight = 21.sp,
                )
            }
        }
    }
}

// ======================= 此刻详情 =======================

@Composable
fun NowDetailsCard(c: CityWeather) {
    val p = LocalPalette.current
    WCard {
        CardTitle("此刻详情")
        Grid(c.stats, 2, 8.dp) { a ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.ln).padding(horizontal = 12.dp, vertical = 8.dp)) {
                T(a.label, 12.sp, p.mu)
                T(a.value, 20.sp, weight = FontWeight.Medium, mono = true, modifier = Modifier.padding(top = 2.dp))
                T(a.note, 12.sp, p.mu, modifier = Modifier.padding(top = 2.dp), maxLines = 1)
            }
        }
    }
}

// ======================= 天色 =======================

@Composable
fun SkyColorCard(c: CityWeather) {
    val a = c.sky ?: return
    if (a.strip.isEmpty()) return
    val p = LocalPalette.current
    WCard {
        Row(Modifier.padding(bottom = 8.dp)) {
            T("天色 · 此刻${a.phase}", 13.sp, p.mu, FontWeight.Medium)
            T("(太阳高度 ${a.alt}°)", 13.sp, p.mu.copy(alpha = 0.7f), FontWeight.Medium)
        }
        Row(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(10.dp))) {
            a.strip.forEach { Box(Modifier.weight(1f).fillMaxHeight().background(hex(it.second))) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            T("现在", 11.sp, p.mu)
            listOf(6, 12, 18).forEach { i -> T(a.strip.getOrNull(i)?.first ?: "", 11.sp, p.mu) }
            T(a.strip.last().first, 11.sp, p.mu)
        }
        if (a.dawn != null || a.dusk != null) {
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("朝霞" to a.dawn, "晚霞" to a.dusk).forEach { (name, g) ->
                    if (g != null) {
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(p.ln).padding(horizontal = 12.dp, vertical = 10.dp)) {
                            T("$name · ${g.time}", 12.sp, p.mu)
                            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
                                T("${g.score}", 24.sp, if (g.score >= 45) hex("#f08a4b") else p.tx, FontWeight.Medium, mono = true)
                                Spacer(Modifier.width(6.dp)); T(g.label, 13.sp, modifier = Modifier.padding(bottom = 3.dp))
                            }
                            Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(p.ln)) {
                                Box(Modifier.fillMaxWidth(g.score / 100f).fillMaxHeight().background(Brush.horizontalGradient(listOf(hex("#f6c46a"), hex("#f08a4b"), hex("#d9477a")))))
                            }
                        }
                    }
                }
            }
        }
        Column(Modifier.padding(top = 10.dp)) {
            listOf("清晨蓝调" to a.blueAm, "清晨黄金时刻" to a.goldenAm, "傍晚黄金时刻" to a.goldenPm, "傍晚蓝调" to a.bluePm).forEach { (k, v) ->
                if (v != null) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) { T(k, 13.sp, p.mu); Spacer(Modifier.weight(1f)); T(v, 13.sp, mono = true) }
            }
        }
        T("火烧云指数由中高云量、低云、降水和能见度估算,适合拍照参考。", 11.sp, p.mu, modifier = Modifier.padding(top = 6.dp), lineHeight = 16.sp)
    }
}

// ======================= 日出日落 · 紫外线 · 月相 =======================

@Composable
fun SunMoonCard(c: CityWeather) {
    val a = c.sun ?: return
    val p = LocalPalette.current
    val fx = LocalFx.current
    val f = a.progress.toFloat()
    val up = f > 0 && f < 1
    val glow = if (fx && up) {
        val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "glow")
        tr.animateFloat(1f, 1.25f, androidx.compose.animation.core.infiniteRepeatable(tween(1500), androidx.compose.animation.core.RepeatMode.Reverse), label = "g").value
    } else 1f
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    WCard {
        CardTitle("日出日落 · 紫外线 · 月相")
        Canvas(Modifier.fillMaxWidth().aspectRatio(320f / 110f)) {
            val s = size.width / 320f
            fun pt(t: Float) = Offset((160 - 140 * cos(PI * t)).toFloat() * s, (92 - 72 * sin(PI * t)).toFloat() * s)
            val arc = Path().apply {
                moveTo(20 * s, 92 * s)
                for (i in 1..60) { val o = pt(i / 60f); lineTo(o.x, o.y) }
            }
            drawPath(arc, p.ln, style = Stroke(2 * s, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4 * s, 5 * s))))
            if (up) {
                val done = Path().apply {
                    moveTo(20 * s, 92 * s)
                    val steps = max(2, (60 * f).toInt())
                    for (i in 1..steps) { val o = pt(f * i / steps); lineTo(o.x, o.y) }
                }
                drawPath(done, p.ac, style = Stroke(2.5f * s, cap = StrokeCap.Round))
            }
            drawLine(p.ln, Offset(8 * s, 92 * s), Offset(312 * s, 92 * s), s)
            val sun = pt(f)
            drawCircle(if (up) p.ac else p.mu.copy(alpha = 0.5f), (if (up) 8f * glow else 6f) * s, sun)
            val st = androidx.compose.ui.text.TextStyle(color = p.mu, fontSize = 11.sp)
            fun label(t: String, x: Float, y: Float) {
                val tl = measurer.measure(t, st)
                drawText(tl, topLeft = Offset(x * s - tl.size.width / 2f, y * s - tl.size.height * 0.8f))
            }
            label(a.rise, 20f, 108f); label(a.set, 300f, 108f); label("白昼 ${a.dayLen}", 160f, 72f)
        }
        Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(1.dp).background(p.ln))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Column(Modifier.weight(1f).padding(top = 10.dp, bottom = 4.dp, end = 12.dp)) {
                T("紫外线(今日最高)", 12.sp, p.mu)
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
                    T(if (a.uv == Math.floor(a.uv)) "${a.uv.toInt()}" else "${a.uv}", 22.sp)
                    T(" ${a.uvLabel}", 13.sp, p.mu, modifier = Modifier.padding(bottom = 3.dp))
                }
                BoxWithConstraints(Modifier.padding(top = 8.dp).fillMaxWidth().height(10.dp)) {
                    Box(
                        Modifier.align(Alignment.CenterStart).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            .background(Brush.horizontalGradient(listOf("#7ed3a0", "#e8d96b", "#f0a45a", "#e0675a", "#a0508c").map { hex(it) }))
                    )
                    val x = maxWidth * (a.uv / 11.0).coerceIn(0.0, 1.0).toFloat()
                    Box(Modifier.offset(x = x - 5.dp).size(10.dp).clip(CircleShape).background(p.bg2).padding(2.dp).clip(CircleShape).background(p.tx))
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(p.ln))
            Row(Modifier.weight(1f).padding(top = 10.dp, bottom = 4.dp, start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                MoonGlyph(a.moonAge, p.ln)
                Spacer(Modifier.width(10.dp))
                Column {
                    T("月相", 12.sp, p.mu)
                    T(a.moonName, 16.sp, modifier = Modifier.padding(top = 2.dp))
                    T("亮度 ${a.moonIllum}%", 12.sp, p.mu)
                }
            }
        }
    }
}

@Composable
fun MoonGlyph(age: Double, dark: Color, size: androidx.compose.ui.unit.Dp = 34.dp) {
    Canvas(Modifier.size(size)) {
        val k = this.size.width / 34f
        val r = 15f * k; val cx = 17f * k; val cy = 17f * k
        drawCircle(dark, r, Offset(cx, cy))
        val syn = 29.530588853
        val g = cos(2 * PI * age / syn)
        val rx = (abs(g) * r).toFloat()
        val waning = age > syn / 2
        // 右半圆 + 椭圆半边构成亮面；亏月镜像
        val lit = Path().apply {
            addArc(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r), -90f, 180f)
            arcTo(androidx.compose.ui.geometry.Rect(cx - rx, cy - r, cx + rx, cy + r), 90f, if (g > 0) -180f else 180f, false)
            close()
        }
        if (waning) {
            scale(-1f, 1f, Offset(cx, cy)) { drawPath(lit, hex("#f3ecd2")) }
        } else drawPath(lit, hex("#f3ecd2"))
    }
}
