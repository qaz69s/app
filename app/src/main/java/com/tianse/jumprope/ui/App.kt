package com.tianse.jumprope.ui

import android.Manifest
import android.content.pm.PackageManager
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.core.content.ContextCompat
import com.tianse.jumprope.Crash
import com.tianse.jumprope.PoseJump
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.jumprope.Counter
import com.tianse.jumprope.JumpSensor
import com.tianse.jumprope.Phase
import com.tianse.jumprope.Record
import com.tianse.jumprope.Share
import com.tianse.jumprope.Store
import com.tianse.jumprope.mmss
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

val Panel = Color(0xFF18204A)
val Gold = Color(0xFFFFD58A)
val Red = Color(0xFFE05A4F)
val Ink = Color(0xFFF2EEE4)
val Dim = Color(0xFF9AA3C7)

private val SENS = floatArrayOf(8f, 5f, 3f)          // 低 中 高
private val SENS_NAME = listOf("低", "中", "高")
private val MODES = intArrayOf(0, 30, 60, 120, 180)   // 秒，0=自由
private val MODE_NAME = listOf("自由", "30秒", "1分钟", "2分钟", "3分钟")

private fun dayStart(t: Long, back: Int = 0): Long = Calendar.getInstance().run {
    timeInMillis = t
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_YEAR, -back)
    timeInMillis
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun JumpApp(c: Counter, sensor: JumpSensor, store: Store) {
    val ctx = LocalContext.current
    val view = LocalView.current
    var records by remember { mutableStateOf(store.load()) }
    var mode by remember { mutableIntStateOf(store.mode.coerceIn(0, MODES.size - 1)) }
    var sens by remember { mutableIntStateOf(store.sens.coerceIn(0, 2)) }
    var method by remember {
        mutableIntStateOf(store.method.coerceIn(0, 2).let { if (it == 0 && !sensor.available) 1 else it })
    }
    val manual = method == 1
    val camMode = method == 2
    var front by remember { mutableStateOf(store.front) }
    var hasCam by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val askCam = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        hasCam = ok
        if (ok) { method = 2; store.method = 2 }
    }
    val pose = remember { PoseJump() }
    var seen by remember { mutableStateOf(false) }
    var camErr by remember { mutableStateOf<String?>(null) }
    var crash by remember { mutableStateOf(Crash.take(ctx)) }
    val clip = LocalClipboardManager.current
    var last by remember { mutableStateOf<Record?>(null) }
    var toDelete by remember { mutableStateOf<Record?>(null) }
    val limit = MODES[mode]

    val now = System.currentTimeMillis()
    val today = records.filter { it.time >= dayStart(now) }.sumOf { it.count }

    LaunchedEffect(sens) { sensor.threshold = SENS[sens] }

    fun finish() {
        sensor.stop()
        if (c.count > 0) {
            val r = Record(
                System.currentTimeMillis(), c.count,
                (c.elapsedMs / 1000).toInt().coerceAtLeast(1), c.best(), c.breaks(),
            )
            store.add(r); records = store.load(); last = r
        }
        c.phase = Phase.Done
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    LaunchedEffect(c.phase) {
        when (c.phase) {
            Phase.Ready -> {
                for (i in 3 downTo 1) {
                    c.ready = i
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    delay(1000)
                }
                c.resume(); c.phase = Phase.Running
            }
            Phase.Running -> {
                if (method == 0) sensor.start()
                while (true) {
                    delay(50); c.tick()
                    if (limit > 0 && c.elapsedMs >= limit * 1000L) {
                        c.elapsedMs = limit * 1000L; finish(); break
                    }
                }
            }
            else -> sensor.stop()
        }
    }

    // 每 100 次震动提示
    LaunchedEffect(c.count) {
        if (c.count > 0 && c.count % 100 == 0) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    fun start() { c.reset(); pose.reset(); last = null; c.phase = Phase.Ready }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("天色跳绳", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("今日 $today 次", color = Dim, fontSize = 14.sp)
        }

        Spacer(Modifier.height(16.dp))

        val running = c.phase == Phase.Running
        if (camMode && hasCam) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Panel),
            ) {
                CameraView(
                    front = front, pose = pose,
                    onJump = { c.jump() },
                    onVisible = { seen = it },
                    onError = { camErr = it },
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color(0x99000000))
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (c.phase == Phase.Ready) "${c.ready}" else "${c.count}",
                        color = if (c.phase == Phase.Ready) Gold else Ink,
                        fontSize = 56.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        camErr ?: if (seen) "已识别人体" else "请后退，让肩到髋完整入镜",
                        color = if (seen && camErr == null) Gold else Red, fontSize = 13.sp,
                    )
                }
            }
        } else {
        // 计数环
        val progress = if (limit > 0) (c.elapsedMs / (limit * 1000f)).coerceIn(0f, 1f) else 0f
        Box(
            Modifier
                .size(260.dp)
                .clip(RoundedCornerShape(130.dp))
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = running && manual,
                    onLongClick = { c.undo() },
                    onClick = {
                        c.jump()
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val sw = 14.dp.toPx()
                val r = Size(size.width - sw, size.height - sw)
                val o = Offset(sw / 2, sw / 2)
                drawArc(Panel, 0f, 360f, false, o, r, style = Stroke(sw))
                val sweep = if (limit > 0) progress * 360f else if (running) 360f else 0f
                if (sweep > 0f) drawArc(if (running) Gold else Dim, -90f, sweep, false, o, r,
                    style = Stroke(sw, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (c.phase == Phase.Ready) {
                    Text("${c.ready}", color = Gold, fontSize = 96.sp, fontWeight = FontWeight.Bold)
                    Text("准备", color = Dim, fontSize = 14.sp)
                } else {
                    Text("${c.count}", color = Ink, fontSize = 80.sp, fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace)
                    Text(
                        when {
                            running && manual -> "点击 +1 · 长按 −1"
                            c.phase == Phase.Paused -> "已暂停"
                            else -> "次"
                        },
                        color = Dim, fontSize = 13.sp,
                    )
                }
            }
        }

        }

        Spacer(Modifier.height(14.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            val sec = (c.elapsedMs / 1000).toInt()
            Stat(if (limit > 0) "剩余" else "用时", mmss(if (limit > 0) (limit - sec).coerceAtLeast(0) else sec))
            Stat("当前节奏", if (running) "${c.live()}/分" else "—")
            Stat("平均", if (c.pace() > 0) "${c.pace()}/分" else "—")
        }

        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            when (c.phase) {
                Phase.Idle, Phase.Done -> Btn("开始", Gold, Modifier.weight(1f)) { start() }
                Phase.Ready -> Btn("取消", Panel, Modifier.weight(1f)) { c.reset() }
                Phase.Running -> {
                    Btn("暂停", Panel, Modifier.weight(1f)) { c.tick(); c.phase = Phase.Paused }
                    Btn("完成", Gold, Modifier.weight(1f)) { c.tick(); finish() }
                }
                Phase.Paused -> {
                    Btn("继续", Gold, Modifier.weight(1f)) { c.resume(); c.phase = Phase.Running }
                    Btn("完成", Panel, Modifier.weight(1f)) { finish() }
                    Btn("放弃", Panel, Modifier.weight(1f)) { c.reset() }
                }
            }
        }

        // 本次成绩
        val r = last
        if (c.phase == Phase.Done && r != null) {
            Spacer(Modifier.height(16.dp))
            Card {
                Text("本次成绩", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("次数", "${r.count}")
                    Stat("用时", mmss(r.sec))
                    Stat("平均", "${r.pace}/分")
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("最快", "${r.best}/分")
                    Stat("中断", "${r.breaks} 次")
                    Stat("消耗≈", "%.0f千卡".format(r.kcal))
                }
                Spacer(Modifier.height(12.dp))
                Btn("分享成绩", Gold, Modifier.fillMaxWidth()) { Share.record(ctx, r, today) }
            }
        }

        // 设置（未运行时可改）
        if (c.phase == Phase.Idle || c.phase == Phase.Done) {
            Spacer(Modifier.height(16.dp))
            Card {
                Label("模式")
                Chips(MODE_NAME, mode) { mode = it; store.mode = it }
                Spacer(Modifier.height(10.dp))
                Label("计数方式")
                Chips(listOf("感应", "手动", "摄像头"), method) {
                    when {
                        it == 0 && !sensor.available -> {}
                        it == 2 && !hasCam -> askCam.launch(Manifest.permission.CAMERA)
                        else -> { method = it; store.method = it; camErr = null }
                    }
                }
                if (camMode) {
                    Spacer(Modifier.height(10.dp))
                    Label("镜头")
                    Chips(listOf("前置", "后置"), if (front) 0 else 1) { front = it == 0; store.front = front }
                    Spacer(Modifier.height(8.dp))
                    Text("手机竖放在 2–3 米外，全身或上半身入镜，光线充足。", color = Dim, fontSize = 12.sp)
                } else if (method == 0) {
                    Spacer(Modifier.height(10.dp))
                    Label("灵敏度")
                    Chips(SENS_NAME, sens) { sens = it; store.sens = it }
                    Spacer(Modifier.height(8.dp))
                    Text("手机握在手里或放进贴身口袋；漏数调高，多数调低。", color = Dim, fontSize = 12.sp)
                } else if (!sensor.available) {
                    Spacer(Modifier.height(8.dp))
                    Text("本机无加速度传感器，仅可手动计数。", color = Dim, fontSize = 12.sp)
                }
            }
        }

        // 近 7 天
        Spacer(Modifier.height(16.dp))
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("近 7 天", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("累计 ${records.sumOf { it.count }} 次", color = Dim, fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))
            Week(records, now)
        }

        // 历史
        if (records.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Card {
                Text("记录", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("点击分享 · 长按删除", color = Dim, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                val fmt = remember { SimpleDateFormat("M-d HH:mm", Locale.CHINA) }
                records.take(50).forEach { rec ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = { Share.record(ctx, rec, today) },
                                onLongClick = { toDelete = rec },
                            )
                            .padding(vertical = 9.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(fmt.format(rec.time), color = Dim, fontSize = 13.sp, modifier = Modifier.width(92.dp))
                        Text("${rec.count} 次", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f))
                        Text("${mmss(rec.sec)} · ${rec.pace}/分", color = Dim, fontSize = 13.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    crash?.let { t ->
        AlertDialog(
            onDismissRequest = { crash = null },
            title = { Text("上次异常退出") },
            text = {
                Text(t, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.height(260.dp).verticalScroll(rememberScrollState()))
            },
            confirmButton = {
                TextButton(onClick = { clip.setText(AnnotatedString(t)); crash = null }) { Text("复制日志") }
            },
            dismissButton = { TextButton(onClick = { crash = null }) { Text("关闭") } },
        )
    }

    toDelete?.let { d ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("删除记录？") },
            text = { Text("${d.count} 次 · ${mmss(d.sec)}") },
            confirmButton = {
                TextButton(onClick = { store.remove(d); records = store.load(); toDelete = null }) {
                    Text("删除", color = Red)
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun Week(records: List<Record>, now: Long) {
    val days = (6 downTo 0).map { back ->
        val s = dayStart(now, back); val e = s + 86_400_000L
        records.filter { it.time in s until e }.sumOf { it.count }
    }
    val max = (days.maxOrNull() ?: 0).coerceAtLeast(1)
    val names = listOf("日", "一", "二", "三", "四", "五", "六")
    val cal = Calendar.getInstance()
    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom) {
        days.forEachIndexed { i, n ->
            cal.timeInMillis = dayStart(now, 6 - i)
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom) {
                if (n > 0) Text("$n", color = Dim, fontSize = 10.sp)
                Box(
                    Modifier
                        .width(18.dp)
                        .height((70f * n / max).coerceAtLeast(3f).dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (i == 6) Gold else Gold.copy(alpha = 0.45f)),
                )
                Spacer(Modifier.height(4.dp))
                Text(if (i == 6) "今" else names[cal.get(Calendar.DAY_OF_WEEK) - 1], color = Dim, fontSize = 11.sp)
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
            .padding(14.dp),
    ) { content() }
}

@Composable
private fun Label(t: String) {
    Text(t, color = Dim, fontSize = 12.sp)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun Stat(k: String, v: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(k, color = Dim, fontSize = 12.sp)
    }
}

@Composable
private fun Btn(t: String, bg: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(t, color = if (bg == Gold) Color(0xFF0F1530) else Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Chips(items: List<String>, sel: Int, onSel: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, t ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (i == sel) Gold else Color(0x22FFFFFF))
                    .clickable { onSel(i) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(t, color = if (i == sel) Color(0xFF0F1530) else Ink, fontSize = 13.sp)
            }
        }
    }
}
