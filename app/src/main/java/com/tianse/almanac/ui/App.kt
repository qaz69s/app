package com.tianse.almanac.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.almanac.Almanac
import com.tianse.almanac.Almanac.Ymd
import com.tianse.almanac.AlmanacWidget
import com.tianse.almanac.Holidays
import com.tianse.almanac.Sky
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AlmanacApp(resumeTick: Int, onBars: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    var prefs by remember { mutableStateOf(Prefs.load(ctx)) }
    var minute by remember { mutableIntStateOf(0) }
    var today by remember { mutableStateOf(Ymd.today()) }
    var sel by remember { mutableStateOf(today) }
    var view by remember { mutableStateOf(today.y to today.m) }
    var dayDir by remember { mutableIntStateOf(1) }
    var monthDir by remember { mutableIntStateOf(1) }
    var overlay by remember { mutableStateOf<String?>(null) }
    var lastOverlay by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var hv by remember { mutableIntStateOf(0) }

    fun pick(y: Int, m: Int, d: Int) {
        val k = Almanac.key(y, m, d)
        // 同一天也要把月历翻回所在月份（选中今天、月历翻到别的月时点"回到今天"）
        if (k != sel.key) {
            dayDir = if (k > sel.key) 1 else -1
            sel = Ymd(y, m, d)
        }
        if (y != view.first || m != view.second) {
            monthDir = if (y * 12 + m > view.first * 12 + view.second) 1 else -1
            view = y to m
        }
    }
    fun moveMonth(h: Int) {
        monthDir = h
        val c = Calendar.getInstance(); c.clear(); c.set(view.first, view.second - 1 + h, 1)
        view = c.get(Calendar.YEAR) to c.get(Calendar.MONTH) + 1
    }
    fun shiftDay(h: Int) { val n = sel.plusDays(h); pick(n.y, n.m, n.d) }
    fun goToday() = pick(today.y, today.m, today.d)
    fun openOverlay(o: String?) { if (o != null) lastOverlay = o; overlay = o }

    // 每分钟检查一次是否跨天（以及回到前台时）
    LaunchedEffect(Unit) { while (true) { delay(60_000); minute++ } }
    LaunchedEffect(minute, resumeTick) {
        val n = Ymd.today()
        if (n != today) { if (sel == today) sel = n; today = n }
    }
    LaunchedEffect(sel) {
        if ((view.first != today.y || view.second != today.m) && sel == today) view = today.y to today.m
    }
    // 节假日数据：跨天时检查更新；有变化则重算界面
    LaunchedEffect(today) {
        val changed = withContext(Dispatchers.IO) { try { Holidays.refresh(ctx.applicationContext) } catch (_: Exception) { false } }
        if (changed) hv++
    }
    // 桌面小组件跟着刷新（原版是把 120 天数据同步给小组件，这里小组件自己算）
    LaunchedEffect(today, hv) {
        delay(1500)
        withContext(Dispatchers.IO) { try { AlmanacWidget.renderAll(ctx.applicationContext) } catch (_: Exception) {} }
    }

    // 天色配色
    val elev = remember(minute, resumeTick) { Sky.elevationNow() }
    val t = remember((elev * 2).roundToInt()) { Sky.palette(elev) }
    LaunchedEffect(t.light) { onBars(t.light) }
    val bg1 by animateColorAsState(t.bg1C, tween(500), label = "bg1")
    val bg2 by animateColorAsState(t.bg2C, tween(500), label = "bg2")

    val info = remember(sel, hv) { Almanac.day(sel.y, sel.m, sel.d) }
    val isToday = sel == today
    @Suppress("UNUSED_VARIABLE") val tickRead = minute + resumeTick // 每分钟重组，刷新当前时辰
    val nowZhi = if (isToday) ((Calendar.getInstance().get(Calendar.HOUR_OF_DAY) + 1) % 24) / 2 else -1

    BackHandler(enabled = menu || overlay != null) {
        if (menu) menu = false else openOverlay(null)
    }

    val scroll = rememberScrollState()
    val scrolled = scroll.value > with(density) { 160.dp.toPx() }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var headerH by remember { mutableIntStateOf(0) }
    var calRect by remember { mutableStateOf(Rect.Zero) }
    val screenH = LocalConfiguration.current.screenHeightDp.dp

    // 切换日期时内容淡入（原版 tsfade）
    val swap = remember(sel) { Animatable(if (prefs.fx) .35f else 1f) }
    LaunchedEffect(sel) { if (prefs.fx) swap.animateTo(1f, tween(220)) }

    val overlayNow by rememberUpdatedState(overlay)
    val shiftNow by rememberUpdatedState<(Int) -> Unit> { shiftDay(it) }

    Box(
        Modifier.fillMaxSize().background(bg2).pointerInput(Unit) {
            // 整页左右滑动切换前后一天（月历区域除外，它自己翻月）
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val noswipe = overlayNow != null || calRect.contains(down.position)
                var last = down.position
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                    last = c.position
                    if (!c.pressed) break
                }
                if (noswipe) return@awaitEachGesture
                val dx = (last.x - down.position.x) / density.density
                val dy = (last.y - down.position.y) / density.density
                if (abs(dx) > 70 && abs(dx) > abs(dy) * 1.6f) shiftNow(if (dx < 0) 1 else -1)
            }
        },
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = screenH + top + bottom)
                    .background(Brush.verticalGradient(0f to bg1, .7f to bg2)),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 36.dp + bottom)) {
                    Spacer(Modifier.height(with(density) { headerH.toDp() }))
                    Box(Modifier.graphicsLayer { alpha = swap.value }) { Hero(info, t) }
                    Box(Modifier.onGloballyPositioned { calRect = it.boundsInRoot() }) {
                        Card(t) {
                            MonthCalendar(
                                y = view.first, m = view.second, sel = sel.key, today = today.key, t = t,
                                monFirst = prefs.monFirst, holiday = prefs.holiday, hv = hv, dir = monthDir, fx = prefs.fx,
                                onTitle = { openOverlay("pick") }, onPick = ::pick, onMonth = ::moveMonth, onToday = ::goToday,
                            )
                        }
                    }
                    Column(Modifier.graphicsLayer { alpha = swap.value }) {
                        Card(t) { YiJi(info, t) }
                        Card(t) { Details(info, t) }
                        Card(t) { Positions(info, t) }
                        Card(t) { Times(info, t, nowZhi, prefs.fx) }
                        Card(t) { Shen(info, t) }
                        Card(t) { JieQi(info, t) }
                    }
                }
            }
        }

        // 顶部栏：滚动后变为实色并显示农历小字
        // 背景随滚动渐显（滚 24dp 即完全不透明），内容不会和标题叠在一起
        val headA = with(density) { (scroll.value / 24.dp.toPx()).coerceIn(0f, 1f) }
        val headBg = bg1.copy(alpha = headA)
        Column(Modifier.fillMaxWidth().onSizeChanged { headerH = it.height }.background(headBg)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp + top, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp).clip(CircleShape).tap { openOverlay("pick") }, contentAlignment = Alignment.Center) { PlusIcon(t.txC) }
                Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (isToday) "今天" else "${sel.m}月${sel.d}日", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = t.txC,
                        modifier = Modifier.tap { goToday() },
                    )
                    Box(Modifier.padding(top = 2.dp).height(14.dp)) {
                        if (scrolled) Text("${info.lunarMD} · ${info.dayGZ}日", fontSize = 12.sp, lineHeight = 14.sp, color = t.muC)
                    }
                }
                Box(Modifier.size(40.dp).clip(CircleShape).tap { menu = !menu }, contentAlignment = Alignment.Center) { MoreIcon(t.txC) }
            }
            if (scrolled) Spacer(Modifier.fillMaxWidth().height(1.dp).background(t.lnC))
        }

        // 更多菜单
        if (menu) {
            Box(Modifier.fillMaxSize().tap { menu = false })
            val pop = remember { Animatable(if (prefs.fx) .85f else 1f) }
            LaunchedEffect(Unit) { if (prefs.fx) pop.animateTo(1f, tween(180, easing = EaseOutBack)) }
            val items = buildList {
                if (!isToday) add("回到今天" to { goToday() })
                add("查日子" to { openOverlay("pick") })
                add("设置" to { openOverlay("settings") })
            }
            Column(
                Modifier.align(Alignment.TopEnd).padding(top = top + 8.dp + 42.dp, end = 24.dp)
                    .graphicsLayer {
                        scaleX = pop.value; scaleY = pop.value; alpha = ((pop.value - .85f) / .15f).coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(1f, 0f)
                    }
                    .shadow(12.dp, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(t.bg2C)
                    .widthIn(min = 120.dp).padding(6.dp),
            ) {
                for ((label, act) in items) Text(
                    label, fontSize = 15.sp, color = t.txC,
                    modifier = Modifier.widthIn(min = 108.dp).clip(RoundedCornerShape(10.dp)).tap { menu = false; act() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        // 全屏弹层：查日子 / 设置
        AnimatedVisibility(
            visible = overlay != null,
            enter = if (prefs.fx) slideInHorizontally(tween(280, easing = EaseOutBack)) { (it * .18f).toInt() } + fadeIn(tween(280)) else EnterTransition.None,
            exit = if (prefs.fx) slideOutHorizontally(tween(220)) { (it * .18f).toInt() } + fadeOut(tween(220)) else ExitTransition.None,
        ) {
            when (lastOverlay) {
                "pick" -> PickScreen(t, sel.key, prefs.fx, onPick = ::pick, onClose = { openOverlay(null) })
                "settings" -> SettingsScreen(t, prefs, onChange = { prefs = it; it.save(ctx) }, onClose = { openOverlay(null) })
            }
        }
    }
}
