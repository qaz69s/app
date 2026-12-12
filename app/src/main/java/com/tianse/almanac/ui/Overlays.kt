package com.tianse.almanac.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tianse.almanac.Almanac
import com.tianse.almanac.BuildConfig
import com.tianse.almanac.Palette

/** 全屏弹层的外框：底色 bg2，内容最宽 420dp，避开状态栏 / 导航栏 */
@Composable
private fun Sheet(t: Palette, content: @Composable () -> Unit) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(Modifier.fillMaxSize().background(t.bg2C).tap {}.verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp + top, bottom = 40.dp + bottom)) {
            content()
        }
    }
}

/** 下拉选择框（代替网页里的 <select>）：点开是一个可滚动列表，自动滚到当前值 */
@Composable
private fun Select(t: Palette, value: Int, options: List<Pair<Int, String>>, label: String, modifier: Modifier, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val cur = options.firstOrNull { it.first == value }?.second ?: ""
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, t.lnC, RoundedCornerShape(10.dp)).background(t.bg2C)
            .tap { open = true }.padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(cur, fontSize = 15.sp, color = t.txC, maxLines = 1)
            Text(" ▾", fontSize = 10.sp, color = t.muC)
        }
    }
    if (open) Dialog(onDismissRequest = { open = false }) {
        val idx = options.indexOfFirst { it.first == value }.coerceAtLeast(0)
        val st = rememberLazyListState((idx - 3).coerceAtLeast(0))
        Column(Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(16.dp)).background(t.bg2C).border(1.dp, t.lnC, RoundedCornerShape(16.dp))) {
            Text(label, fontSize = 13.sp, color = t.muC, modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 6.dp))
            LazyColumn(Modifier.heightIn(max = 420.dp), state = st) {
                itemsIndexed(options) { _, (v, s) ->
                    Text(
                        s, fontSize = 16.sp, color = if (v == value) t.acC else t.txC,
                        fontWeight = if (v == value) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().tap { onChange(v); open = false }.padding(vertical = 11.dp),
                    )
                }
            }
        }
    }
}

/** 查日子：公历 / 农历跳转到任意日期（1900–2100），以及按事项挑未来 120 天的吉日 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PickScreen(t: Palette, sel: String, fx: Boolean, onPick: (Int, Int, Int) -> Unit, onClose: () -> Unit) {
    val s0 = remember { Almanac.Ymd.parse(sel) }
    var what by remember { mutableStateOf("") }
    var lunar by remember { mutableStateOf(false) }
    var ye by remember { mutableIntStateOf(s0.y) }
    var mo by remember { mutableIntStateOf(s0.m) }
    var da by remember { mutableIntStateOf(s0.d) }
    val years = remember { (1900..2100).map { it to "${it}年" } }
    val months = remember(lunar, ye) { Almanac.monthOptions(lunar, ye) }
    val mo2 = if (months.any { it.first == mo }) mo else months[0].first
    val count = remember(lunar, ye, mo2) { Almanac.dayCount(lunar, ye, mo2) }
    val da2 = minOf(da, count)
    val found = remember(what) { if (what.isEmpty()) emptyList() else Almanac.goodDays(Almanac.Ymd.today(), 120, what) }

    fun switchMode(toLunar: Boolean) {
        if (toLunar == lunar) return
        val r = if (toLunar) Almanac.solarToLunar(ye, mo2, da2) else Almanac.lunarToSolar(ye, mo2, da2)
        ye = r.y; mo = r.m; da = r.d; lunar = toLunar
    }

    Sheet(t) {
        OverlayHeader(t, "查日子", onClose)
        Row(Modifier.padding(top = 18.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("跳到日期", fontSize = 13.sp, color = t.muC, modifier = Modifier.weight(1f))
            listOf("公历", "农历").forEachIndexed { f, u ->
                val on = lunar == (f == 1)
                Text(
                    u, fontSize = 13.sp, color = if (on) t.bg2C else t.muC,
                    modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(999.dp)).background(if (on) t.acC else Color.Transparent)
                        .tap { switchMode(f == 1) }.padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
        }
        Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Select(t, ye, years, "年", Modifier.weight(1.4f)) { ye = it }
            Select(t, mo2, months, "月", Modifier.weight(1f)) { mo = it }
            Select(t, da2, (1..count).map { it to if (lunar) Almanac.LUNAR_DAYS[it - 1] else "${it}日" }, "日", Modifier.weight(1f)) { da = it }
            Text(
                "查看", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = t.bg2C,
                modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(t.acC).tap {
                    if (lunar) { val r = Almanac.lunarToSolar(ye, mo2, da2); onPick(r.y, r.m, r.d) } else onPick(ye, mo2, da2)
                    onClose()
                }.padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
        Text("择吉日 · 未来 120 天", fontSize = 13.sp, color = t.muC, modifier = Modifier.padding(top = 24.dp))
        FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((u, f) in Almanac.PICKS) {
                val on = what == f
                Box(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(if (on) t.acC else Color.Transparent)
                        .border(1.dp, if (on) t.acC else t.lnC, RoundedCornerShape(999.dp))
                        .pressable(fx) { what = if (on) "" else f }.padding(horizontal = 14.dp, vertical = 7.dp),
                ) { Text(u, fontSize = 14.sp, color = if (on) t.bg2C else t.txC) }
            }
        }
        if (what.isNotEmpty()) Rise(fx, what) {
            Column(Modifier.padding(top = 16.dp)) {
                if (found.isEmpty()) Text(
                    "没有合适的日子", fontSize = 14.sp, color = t.muC, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                )
                found.forEachIndexed { f, u ->
                    if (f == 0 || found[f - 1].m != u.m) Text(
                        "${u.y}年${u.m}月", fontSize = 12.sp, color = t.muC, modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 14.dp, bottom = 4.dp),
                    )
                    Column(Modifier.fillMaxWidth().tap { onPick(u.y, u.m, u.d); onClose() }) {
                        Row(Modifier.padding(horizontal = 2.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                buildAnnotatedString {
                                    append("${u.m}月${u.d}日 ")
                                    withStyle(SpanStyle(fontSize = 12.sp, color = t.muC)) { append("周${u.week}") }
                                },
                                fontSize = 15.sp, color = t.txC, modifier = Modifier.padding(end = 12.dp).widthIn(min = 92.dp),
                            )
                            Text("${u.lunar} · ${u.gz} · ${u.chong}", fontSize = 13.sp, color = t.muC, modifier = Modifier.weight(1f))
                            Text(u.luck, fontSize = 12.sp, color = if (u.luck == "黄道") t.goodC else t.muC, modifier = Modifier.padding(start = 12.dp))
                        }
                        Spacer(Modifier.fillMaxWidth().height(1.dp).background(t.lnC))
                    }
                }
            }
        }
    }
}

/** 设置 */
@Composable
fun SettingsScreen(t: Palette, s: Prefs, onChange: (Prefs) -> Unit, onClose: () -> Unit) {
    Sheet(t) {
        OverlayHeader(t, "设置", onClose)
        Column(Modifier.padding(top = 12.dp)) {
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(t.lnC))
            @Composable
            fun RowItem(label: String, on: Boolean, flip: () -> Unit) {
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, fontSize = 16.sp, color = t.txC, modifier = Modifier.weight(1f))
                    Switch(t, on, label, flip)
                }
                Spacer(Modifier.fillMaxWidth().height(1.dp).background(t.lnC))
            }
            RowItem("动画效果", s.fx) { onChange(s.copy(fx = !s.fx)) }
            RowItem("周一为每周第一天", s.monFirst) { onChange(s.copy(monFirst = !s.monFirst)) }
            RowItem("显示休 / 班", s.holiday) { onChange(s.copy(holiday = !s.holiday)) }
        }
        Text(
            "小组件:长按桌面 → 小组件 → 天色黄历\n黄历数据本机离线计算(lunar),仅供参考\n天色黄历 v${BuildConfig.VERSION_NAME}",
            fontSize = 12.sp, lineHeight = 20.sp, color = t.muC, modifier = Modifier.padding(top = 30.dp),
        )
    }
}
