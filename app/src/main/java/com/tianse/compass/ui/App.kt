package com.tianse.compass.ui

import android.hardware.SensorManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.compass.FS
import com.tianse.compass.Heading
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

val Bg = Color(0xFF0F1530)
val Panel = Color(0xFF18204A)
val Gold = Color(0xFFFFD58A)
val Red = Color(0xFFE05A4F)
val Good = Color(0xFF8FE0A8)
val Ink = Color(0xFFF2EEE4)
val Muted = Color(0xFFA9AEC8)
private val Serif = FontFamily.Serif

// 九宫排列：上南下北
private val GRID = listOf(listOf(4, 9, 2), listOf(3, 5, 7), listOf(8, 1, 6))

@Composable
fun CompassApp(h: Heading, decl: Float) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("compass", 0) }
    var trueNorth by remember { mutableStateOf(prefs.getBoolean("true", true)) }
    val hasDecl = !decl.isNaN()
    val useTrue = trueNorth && hasDecl
    val live = FS.norm(h.azimuth + if (useTrue) decl else 0f)
    var locked by remember { mutableStateOf<Float?>(null) }
    val deg = locked ?: live
    var tab by remember { mutableIntStateOf(0) }

    val lastM = remember { intArrayOf(-1) }
    val face = FS.mountain(deg, lastM[0]).also { lastM[0] = it }
    val view = LocalView.current
    LaunchedEffect(face) {
        if (locked == null) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    val gx by animateFloatAsState(h.gx, spring(stiffness = Spring.StiffnessLow), label = "gx")
    val gy by animateFloatAsState(h.gy, spring(stiffness = Spring.StiffnessLow), label = "gy")
    val tilted = hypot(h.gx, h.gy) > .3f
    val status = when {
        !h.available -> "无磁力传感器"
        h.disturbed -> "附近有磁干扰，远离金属电器"
        h.accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "画 8 字校准"
        locked != null -> "已锁定"
        tilted -> "请放平"
        else -> "点盘锁定"
    }
    val warn = !h.available || h.disturbed || h.accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW || tilted

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("天色罗盘", color = Gold, fontSize = 22.sp, fontFamily = Serif, fontWeight = FontWeight.Bold)
                val sc by animateColorAsState(if (warn) Red else if (locked != null) Gold else Muted, tween(250), label = "sc")
                Crossfade(status, animationSpec = tween(250), label = "st") { Text(it, color = sc, fontSize = 12.sp) }
            }
            Chip(if (useTrue) "真北" else "磁北", true) {
                if (hasDecl) {
                    trueNorth = !trueNorth
                    prefs.edit().putBoolean("true", trueNorth).apply()
                }
            }
        }

        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth(.78f)
                .aspectRatio(1f)
                .padding(vertical = 6.dp)
                .clickable(remember { MutableInteractionSource() }, null) {
                    locked = if (locked == null) live else null
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                },
        ) {
            Dial(deg, gx, gy, locked != null, Modifier.fillMaxSize())
        }

        Reading(deg, face)

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("方位", "飞星", "八宅").forEachIndexed { i, t ->
                Chip(t, tab == i, Modifier.weight(1f)) { tab = i }
            }
        }
        Spacer(Modifier.height(8.dp))
        Crossfade(tab, animationSpec = tween(220), label = "tab") {
            when (it) {
                0 -> InfoTab(deg, face, decl, useTrue, h)
                1 -> StarTab(face)
                else -> BazhaiTab(face)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Reading(deg: Float, face: Int) {
    val sit = (face + 12) % 24
    val note = FS.note(deg)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "%.1f°".format(FS.norm(Math.round(deg * 10) / 10f)), color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light,
        )
        Fade("${FS.DIR[FS.dir8(deg)]} · 坐${FS.MOUNTAINS[sit]}向${FS.MOUNTAINS[face]}") {
            Text(it, color = Gold, fontSize = 20.sp, fontFamily = Serif)
        }
        Fade(note ?: " ") {
            Text(it, color = if (it.endsWith("空亡")) Red else Muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun InfoTab(deg: Float, face: Int, decl: Float, useTrue: Boolean, h: Heading) {
    val sit = (face + 12) % 24
    val zhai = FS.palace(sit)
    val back = FS.norm(deg + 180f)
    Card {
        Line("向", "${FS.MOUNTAINS[face]}山 · ${FS.GUA[FS.palace(face)]}宫 · ${deg.roundToInt() % 360}°")
        Line("坐", "${FS.MOUNTAINS[sit]}山 · ${FS.GUA[zhai]}宫 · ${back.roundToInt() % 360}°")
        Line("宅卦", "${FS.GUA[zhai]}宅 · ${if (FS.eastGroup(zhai)) "东四宅" else "西四宅"}")
        Line("基准", if (useTrue) "真北" else "磁北")
        Line(
            "磁偏角",
            if (decl.isNaN()) "无定位" else "%s %.1f°".format(if (decl >= 0) "东" else "西", abs(decl)),
        )
        Line(
            "精度", when (h.accuracy) {
                SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "高"
                SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "中"
                else -> "低，需校准"
            },
        )
    }
}

@Composable
private fun StarTab(face: Int) {
    val y = FS.solarYear()
    val c = FS.chart(face * 15f, y)
    Card {
        Text(
            "${c.period}运 · 坐${FS.MOUNTAINS[c.sit]}向${FS.MOUNTAINS[c.face]}" +
                if (c.pattern.isNotEmpty()) " · ${c.pattern}" else "",
            color = Gold, fontSize = 15.sp, fontFamily = Serif,
        )
        Spacer(Modifier.height(8.dp))
        FadeGrid(face) { p ->
            val dir = if (p == 5) "中" else FS.DIR[FS.palaceOf(p)]
            val mark = when (p) { c.sitP -> "坐"; c.faceP -> "向"; else -> "" }
            Text("$dir$mark", color = if (mark.isNotEmpty()) Gold else Muted, fontSize = 10.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Star(c.shan[p], c.period, 16.sp)
                Text(" ${c.yun[p]} ", color = Muted, fontSize = 12.sp)
                Star(c.xiang[p], c.period, 16.sp)
            }
            Text("年${c.nian[p]}", color = Gold.copy(alpha = .7f), fontSize = 10.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text("左山星 · 中运星 · 右向星", color = Muted, fontSize = 11.sp)
        val center = c.nian[5]
        Text(
            "流年${FS.STAR_NAME[center]}入中。" + (1..9).filter { c.nian[it] == 5 || c.nian[it] == 2 }
                .joinToString("，") { "${FS.STAR_NAME[c.nian[it]]}到${if (it == 5) "中" else FS.DIR[FS.palaceOf(it)]}" } + "，宜静忌动。",
            color = Muted, fontSize = 12.sp,
        )
    }
}

@Composable
private fun Star(n: Int, period: Int, size: TextUnit) {
    val col = when (n) {
        period, 8, 1 -> Gold
        5, 2 -> Red
        else -> Ink
    }
    Text("$n", color = col, fontSize = size, fontWeight = FontWeight.Bold)
}

@Composable
private fun BazhaiTab(face: Int) {
    val sit = (face + 12) % 24
    val zhai = FS.palace(sit)
    Card {
        Text(
            "${FS.GUA[zhai]}宅 · ${if (FS.eastGroup(zhai)) "东四宅" else "西四宅"}",
            color = Gold, fontSize = 15.sp, fontFamily = Serif,
        )
        Spacer(Modifier.height(8.dp))
        FadeGrid(face) { p ->
            if (p == 5) {
                Text(FS.GUA_SYM[zhai], color = Gold, fontSize = 18.sp)
                Text("${FS.GUA[zhai]}宅", color = Muted, fontSize = 11.sp)
            } else {
                val d = FS.palaceOf(p)
                val s = FS.bazhai(zhai, d)
                Text(FS.DIR[d], color = Muted, fontSize = 10.sp)
                Text(s, color = if (FS.good(s)) Good else Red, fontSize = 15.sp, fontFamily = Serif, fontWeight = FontWeight.Bold)
                Text(FS.BAZHAI_MEAN[s] ?: "", color = Muted, fontSize = 10.sp)
            }
        }
    }
}

// 居中淡入淡出
@Composable
private fun Fade(t: String, content: @Composable (String) -> Unit) {
    Crossfade(t, animationSpec = tween(200), label = "fade") {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { content(it) }
    }
}

@Composable
private fun FadeGrid(key: Int, cell: @Composable (Int) -> Unit) {
    Crossfade(key, animationSpec = tween(220), label = "grid") { Grid(cell) }
}

@Composable
private fun Grid(cell: @Composable (Int) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GRID.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { p ->
                    Column(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1.9f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Bg.copy(alpha = .55f)),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { cell(p) }
                }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Panel)
            .padding(12.dp),
    ) { content() }
}

@Composable
private fun Line(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(k, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(v, color = Ink, fontSize = 14.sp, textAlign = TextAlign.End)
    }
}

@Composable
private fun Chip(t: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) Gold.copy(alpha = .18f) else Panel, tween(200), label = "bg")
    val bd by animateColorAsState(if (on) Gold.copy(alpha = .6f) else Color.Transparent, tween(200), label = "bd")
    val fg by animateColorAsState(if (on) Gold else Muted, tween(200), label = "fg")
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, bd, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(t, color = fg, fontSize = 13.sp)
    }
}
