package com.tianse.jumprope.ui

import android.Manifest
import android.content.pm.PackageManager
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.tianse.jumprope.Counter
import com.tianse.jumprope.Crash
import com.tianse.jumprope.JumpSensor
import com.tianse.jumprope.Phase
import com.tianse.jumprope.PoseJump
import com.tianse.jumprope.Record
import com.tianse.jumprope.Stats
import com.tianse.jumprope.Store
import com.tianse.jumprope.mmss
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

private val SENS = floatArrayOf(8f, 5f, 3f)          // 低 中 高
private val MODES = intArrayOf(0, 30, 60, 120, 180)   // 秒，0=自由
private val MODE_NAME = listOf("自由", "30秒", "1分钟", "2分钟", "3分钟")

@Composable
fun JumpApp(c: Counter, sensor: JumpSensor, store: Store) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val clip = LocalClipboardManager.current

    var records by remember { mutableStateOf(store.load()) }
    var tab by remember { mutableIntStateOf(0) }
    var mode by remember { mutableIntStateOf(store.mode.coerceIn(0, MODES.size - 1)) }
    var sens by remember { mutableIntStateOf(store.sens.coerceIn(0, 2)) }
    var method by remember {
        mutableIntStateOf(store.method.coerceIn(0, 2).let { if (it == 0 && !sensor.available) 1 else it })
    }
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
    var sheet by remember { mutableStateOf<Pair<Record, Boolean>?>(null) }   // 成绩预览（记录, 是否新纪录）
    var toDelete by remember { mutableStateOf<Record?>(null) }
    val limit = MODES[mode]
    val manual = method == 1
    val camMode = method == 2

    val now = System.currentTimeMillis()
    val today = Stats.day(records, now, 0)

    LaunchedEffect(sens) { sensor.threshold = SENS[sens] }

    fun finish() {
        sensor.stop()
        if (c.count > 0) {
            val r = Record(
                System.currentTimeMillis(), c.count,
                (c.elapsedMs / 1000).toInt().coerceAtLeast(1), c.best(), c.breaks(),
            )
            val newBest = records.isNotEmpty() && r.count > Stats.best(records)
            store.add(r); records = store.load()
            sheet = r to newBest
        }
        c.phase = Phase.Done
        runCatching { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
    }

    LaunchedEffect(c.phase) {
        when (c.phase) {
            Phase.Ready -> {
                for (i in 3 downTo 1) {
                    c.ready = i
                    runCatching { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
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

    LaunchedEffect(c.count) {
        if (c.count > 0 && c.count % 100 == 0) runCatching { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
    }

    fun start() { c.reset(); pose.reset(); c.phase = Phase.Ready }
    val active = c.phase == Phase.Ready || c.phase == Phase.Running || c.phase == Phase.Paused

    BackHandler(enabled = sheet != null) { sheet = null }

    Box(Modifier.fillMaxSize()) {
        Backdrop()
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f)) {
                if (tab == 0 || active) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Header(today, Stats.streak(records, now), now)
                        Spacer(Modifier.height(18.dp))

                        if (!active) {
                            Segmented(MODE_NAME, mode) { mode = it; store.mode = it }
                            Spacer(Modifier.height(18.dp))
                        }

                        if (camMode && hasCam) {
                            CameraPanel(c, limit, front, pose, seen, camErr,
                                onJump = { c.jump() }, onVisible = { seen = it }, onError = { camErr = it })
                        } else {
                            Ring(
                                c = c, limit = limit, manual = manual, today = today,
                                onTap = { c.jump(); runCatching { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } },
                                onLong = { c.undo() },
                                onStart = { start() },
                            )
                        }

                        Spacer(Modifier.height(18.dp))
                        val sec = (c.elapsedMs / 1000).toInt()
                        val running = c.phase == Phase.Running
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(if (limit > 0) "剩余" else "用时",
                                mmss(if (limit > 0) (limit - sec).coerceAtLeast(0) else sec), Modifier.weight(1f), icon = Ic.Timer)
                            StatTile("当前节奏", if (running) "${c.live()}/分" else "—", Modifier.weight(1f), Gold, Ic.Bolt)
                            StatTile("平均", if (c.pace() > 0) "${c.pace()}/分" else "—", Modifier.weight(1f), icon = Ic.Trend)
                        }

                        Spacer(Modifier.height(20.dp))
                        when (c.phase) {
                            Phase.Idle, Phase.Done -> Btn("开始跳绳", true, Modifier.fillMaxWidth()) { start() }
                            Phase.Ready -> Btn("取消", false, Modifier.fillMaxWidth()) { c.reset() }
                            Phase.Running -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                RoundBtn(Ic.Pause, "暂停", false) { c.tick(); c.phase = Phase.Paused }
                                RoundBtn(Ic.Check, "完成", true, 72.dp) { c.tick(); finish() }
                            }
                            Phase.Paused -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                RoundBtn(Ic.Close, "放弃", false) { c.reset() }
                                RoundBtn(Ic.Play, "继续", true, 72.dp) { c.resume(); c.phase = Phase.Running }
                                RoundBtn(Ic.Check, "完成", false) { finish() }
                            }
                        }

                        if (!active) {
                            Spacer(Modifier.height(20.dp))
                            GlassCard {
                                SectionTitle("计数方式")
                                Spacer(Modifier.height(12.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MethodCard(Ic.Phone, "感应", if (sensor.available) "握持/口袋" else "不支持",
                                        method == 0, Modifier.weight(1f)) {
                                        if (sensor.available) { method = 0; store.method = 0 }
                                    }
                                    MethodCard(Ic.Tap, "手动", "点按计数", method == 1, Modifier.weight(1f)) {
                                        method = 1; store.method = 1
                                    }
                                    MethodCard(Ic.Camera, "摄像头", "姿态识别", method == 2, Modifier.weight(1f)) {
                                        if (hasCam) { method = 2; store.method = 2; camErr = null }
                                        else askCam.launch(Manifest.permission.CAMERA)
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                when (method) {
                                    0 -> {
                                        Text("灵敏度", color = Dim, fontSize = 12.sp)
                                        Spacer(Modifier.height(6.dp))
                                        Segmented(listOf("低", "中", "高"), sens) { sens = it; store.sens = it }
                                        Spacer(Modifier.height(8.dp))
                                        Text("手机握在手里或放进贴身口袋；漏数调高，多数调低。", color = Dim, fontSize = 12.sp)
                                    }
                                    1 -> Text("点圆环 +1，长按 −1。", color = Dim, fontSize = 12.sp)
                                    else -> {
                                        Text("镜头", color = Dim, fontSize = 12.sp)
                                        Spacer(Modifier.height(6.dp))
                                        Segmented(listOf("前置", "后置"), if (front) 0 else 1) { front = it == 0; store.front = front }
                                        Spacer(Modifier.height(8.dp))
                                        Text("手机竖放在 2–3 米外，肩到髋完整入镜，光线充足。", color = Dim, fontSize = 12.sp)
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                } else {
                    StatsScreen(records, now,
                        onOpen = { r -> sheet = r to false },
                        onDelete = { toDelete = it })
                }
            }
            if (!active) BottomBar(tab) { tab = it }
        }

        AnimatedVisibility(
            visible = sheet != null,
            enter = fadeIn() + slideInVertically { it / 4 },
            exit = fadeOut() + slideOutVertically { it / 4 },
        ) {
            val s = sheet
            if (s != null) ResultSheet(s.first, s.second, records,
                onClose = { sheet = null },
                onAgain = { sheet = null; tab = 0; start() })
        }
    }

    crash?.let { t ->
        AlertDialog(
            onDismissRequest = { crash = null },
            title = { Text("上次异常退出") },
            text = {
                Text(t, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.height(260.dp).verticalScroll(rememberScrollState()))
            },
            confirmButton = { TextButton(onClick = { clip.setText(AnnotatedString(t)); crash = null }) { Text("复制日志") } },
            dismissButton = { TextButton(onClick = { crash = null }) { Text("关闭") } },
        )
    }

    toDelete?.let { d ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("删除记录？") },
            text = { Text("${d.count} 次 · ${mmss(d.sec)}") },
            confirmButton = {
                TextButton(onClick = { store.remove(d); records = store.load(); toDelete = null }) { Text("删除", color = Red) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun Header(today: Int, streak: Int, now: Long) {
    val date = remember(now / 86_400_000L) { SimpleDateFormat("M月d日", Locale.CHINA).format(now) + " 周" + Stats.weekday(now) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column {
            Text("天色跳绳", color = Gold, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(date, color = Dim, fontSize = 12.sp)
        }
        Spacer(Modifier.weight(1f))
        Pill(Ic.Flame, Amber, "$streak 天")
        Spacer(Modifier.width(8.dp))
        Pill(Ic.Pulse, Gold, "今日 $today")
    }
}

@Composable
private fun Pill(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, t: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Glass)
            .border(1.dp, Edge, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ico(icon, tint, 14.dp); Spacer(Modifier.width(5.dp))
            Text(t, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BottomBar(tab: Int, onTab: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xCC141A44))
            .border(1.dp, Edge, RoundedCornerShape(22.dp))
            .padding(6.dp),
    ) {
        listOf(Ic.Timer to "训练", Ic.Chart to "统计").forEachIndexed { i, (ic, t) ->
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .then(if (i == tab) Modifier.background(Brush.linearGradient(listOf(Gold.copy(0.22f), Amber.copy(0.12f)))) else Modifier)
                    .clickable { onTab(i) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ico(ic, if (i == tab) Gold else Dim, 18.dp); Spacer(Modifier.width(6.dp))
                    Text(t, color = if (i == tab) Gold else Dim, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CameraPanel(
    c: Counter, limit: Int, front: Boolean, pose: PoseJump, seen: Boolean, camErr: String?,
    onJump: () -> Unit, onVisible: (Boolean) -> Unit, onError: (String) -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(shape)
            .background(Panel)
            .border(1.5.dp, Gold.copy(alpha = 0.5f), shape),
    ) {
        CameraView(front, pose, onJump, onVisible, onError, Modifier.fillMaxSize())
        // 状态
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0x99000000))
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            val ok = seen && camErr == null
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ico(Ic.Dot, if (ok) Mint else Red, 10.dp); Spacer(Modifier.width(4.dp))
                Text(camErr ?: if (seen) "已识别" else "请让肩到髋入镜", color = if (ok) Mint else Red, fontSize = 12.sp)
            }
        }
        // 底部计数
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                .padding(top = 30.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val ready = c.phase == Phase.Ready
            Text(if (ready) "${c.ready}" else "${c.count}", color = if (ready) Gold else Ink,
                fontSize = 64.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            if (limit > 0) {
                val p = (c.elapsedMs / (limit * 1000f)).coerceIn(0f, 1f)
                Box(Modifier.padding(horizontal = 24.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Glass)) {
                    Box(Modifier.fillMaxWidth(p).height(4.dp).background(GoldBrush))
                }
            }
        }
    }
}
