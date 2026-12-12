@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.tianse.weather.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.tianse.weather.data.City
import com.tianse.weather.data.CityWeather
import com.tianse.weather.data.Sky
import com.tianse.weather.data.fmtClock
import com.tianse.weather.share.ShareCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TianseApp(vm: MainViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val favs = vm.favs
    val cur = vm.currentCity
    val s = vm.settings

    // ---------- 权限 ----------
    fun hasLoc() = listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        .any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.any { it }) vm.locate(false) else vm.showToast("没有定位权限,可在系统设置里开启")
    }
    val requestLocate: (Boolean) -> Unit = { silent ->
        if (hasLoc()) vm.locate(silent)
        else if (!silent) {
            try {
                locLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            } catch (_: Exception) {
                vm.showToast("没有定位权限,可在系统设置里开启")
            }
        }
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) vm.showToast("未获得通知权限,请在系统设置里允许天色天气发送通知")
    }
    val ensureNotifPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            try { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) } catch (_: Exception) {}
        }
    }

    LaunchedEffect(Unit) {
        if (vm.favs.isEmpty()) requestLocate(false)
        else if (vm.favs.any { it.loc }) requestLocate(true)
    }

    // ---------- 数据加载 ----------
    LaunchedEffect(cur?.id, cur?.lat, cur?.lon) { cur?.let { vm.ensureLoaded(it) } }
    LaunchedEffect(cur?.id) {
        while (true) { delay(MainViewModel.REFRESH_MS); vm.refreshCurrent(false) }
    }
    var minuteTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); minuteTick++ } }

    // ---------- 主题 ----------
    val w = cur?.let { vm.weather[it.id] }
    val kind = w?.kind ?: cur?.let { vm.briefs[it.id]?.kind } ?: "night"
    val alt = remember(cur?.id, minuteTick) { cur?.let { Sky.solarElevation(System.currentTimeMillis(), it.lat, it.lon) } }
    val target = Themes.withLight(kind, alt)
    val anim = tween<Color>(500)
    val pal = target.copy(
        bg1 = animateColorAsState(target.bg1, anim, label = "bg1").value,
        bg2 = animateColorAsState(target.bg2, anim, label = "bg2").value,
        tx = animateColorAsState(target.tx, tween(300), label = "tx").value,
        mu = animateColorAsState(target.mu, tween(300), label = "mu").value,
    )

    val view = LocalView.current
    SideEffect {
        val act = view.context as? Activity ?: return@SideEffect
        val c = WindowCompat.getInsetsController(act.window, view)
        c.isAppearanceLightStatusBars = target.isLight
        c.isAppearanceLightNavigationBars = target.isLight
    }

    var overlay by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    BackHandler(enabled = overlay != null || menu) { if (menu) menu = false else overlay = null }

    val listStates = remember { HashMap<String, LazyListState>() }

    CompositionLocalProvider(LocalPalette provides pal, LocalFx provides s.fx) {
        Box(
            Modifier.fillMaxSize().background(Brush.verticalGradient(0f to pal.bg1, 0.7f to pal.bg2, 1f to pal.bg2))
        ) {
            if (s.fx) WeatherBackdrop(w?.let { com.tianse.weather.data.fxKind(kind, it.code, it.isDay) } ?: kind)

            val curState = cur?.let { c -> listStates.getOrPut(c.id) { LazyListState() } }
            val density = LocalDensity.current
            val scrolled by remember(curState) {
                derivedStateOf {
                    curState != null && (curState.firstVisibleItemIndex > 0 || curState.firstVisibleItemScrollOffset > with(density) { 220.dp.toPx() })
                }
            }

            // 顶栏浮在内容上方：顶栏变化不再改变列表高度，避免整页（尤其底部）跳动闪烁
            Box(Modifier.fillMaxSize()) {
                if (favs.isEmpty() || cur == null) {
                    EmptyState(vm.locating, onLocate = { requestLocate(false) }, onAdd = { overlay = "picker" })
                } else {
                    val startIdx = favs.indexOfFirst { it.id == cur.id }.coerceAtLeast(0)
                    val pager = rememberPagerState(initialPage = startIdx) { favs.size }
                    // 只有用户手动滑动才改当前城市；添加/选择城市时由 currentId 驱动翻页，避免两边互相覆盖
                    val dragged by pager.interactionSource.collectIsDraggedAsState()
                    var userSwiped by remember { mutableStateOf(false) }
                    LaunchedEffect(dragged) { if (dragged) userSwiped = true }
                    // 滑过一半就切换顶部城市名，不等动画停稳
                    LaunchedEffect(pager.currentPage, userSwiped) {
                        if (userSwiped) vm.favs.getOrNull(pager.currentPage)?.let { vm.select(it.id) }
                    }
                    LaunchedEffect(pager.isScrollInProgress, dragged) {
                        if (!pager.isScrollInProgress && !dragged && userSwiped) {
                            vm.favs.getOrNull(pager.settledPage)?.let { vm.select(it.id) }
                            userSwiped = false
                        }
                    }
                    LaunchedEffect(cur.id, favs.size) {
                        withFrameNanos { }  // 等新的页数完成布局
                        val i = vm.favs.indexOfFirst { it.id == cur.id }
                        if (i >= 0 && i != pager.currentPage) pager.scrollToPage(i)
                    }
                    HorizontalPager(pager, Modifier.fillMaxSize(), key = { favs.getOrNull(it)?.id ?: it }, beyondBoundsPageCount = 0) { page ->
                        val c = favs.getOrNull(page) ?: return@HorizontalPager
                        CityPage(vm, c, listStates.getOrPut(c.id) { LazyListState() }, onRadar = { overlay = "radar" })
                    }
                }
            }

                TopBar(
                    city = cur, weather = w, favs = favs, scrolled = scrolled,
                    onPicker = { overlay = "picker" }, menu = menu, onMenu = { menu = it },
                    onShare = {
                        val cw = w
                        if (cw == null) vm.showToast("天气还没加载好")
                        else scope.launch { if (!ShareCard.share(ctx, cw, target)) vm.showToast("分享失败,再试一次") }
                    },
                    onSettings = { overlay = "settings" },
                )

            // Toast
            val toast = vm.toast
            AnimatedVisibility(toast != null, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 32.dp), enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.padding(horizontal = 28.dp).clip(RoundedCornerShape(999.dp)).background(Color(0, 0, 0, 199)).padding(horizontal = 16.dp, vertical = 9.dp)) {
                    T(toast ?: "", 13.sp, Color.White, align = TextAlign.Center)
                }
            }

            // 覆盖层
            AnimatedVisibility(overlay == "picker", enter = slideInHorizontally { it / 5 } + fadeIn(), exit = slideOutHorizontally { it / 5 } + fadeOut()) {
                CityPickerScreen(vm, onClose = { overlay = null }, onLocate = { requestLocate(false) })
            }
            AnimatedVisibility(overlay == "settings", enter = slideInHorizontally { it / 5 } + fadeIn(), exit = slideOutHorizontally { it / 5 } + fadeOut()) {
                SettingsScreen(vm, onClose = { overlay = null }, ensureNotifPermission = ensureNotifPermission)
            }
            AnimatedVisibility(overlay == "radar" && cur != null, enter = slideInVertically { it / 12 } + fadeIn(), exit = slideOutVertically { it / 12 } + fadeOut()) {
                cur?.let { RadarScreen(it.lat, it.lon, it.name, onClose = { overlay = null }) }
            }
        }
    }
}

fun displayName(c: City): String =
    if (c.loc && c.district.isNotEmpty()) c.district.split(Regex("\\s*·\\s*"))[0] else c.name

private val TOP_BAR_H = 60.dp

@Composable
private fun TopBar(
    city: City?, weather: CityWeather?, favs: List<City>, scrolled: Boolean,
    onPicker: () -> Unit, menu: Boolean, onMenu: (Boolean) -> Unit, onShare: () -> Unit, onSettings: () -> Unit,
) {
    val p = LocalPalette.current
    val bg by animateColorAsState(if (scrolled) p.bg1.copy(alpha = 0.94f) else Color.Transparent, tween(300), label = "bar")
    Row(
        Modifier.fillMaxWidth().background(bg).statusBarsPadding().height(TOP_BAR_H).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onPicker), contentAlignment = Alignment.Center) {
            WIcon("plus", p.tx, 22.dp, animate = false)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onPicker).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (city?.loc == true) {
                    androidx.compose.foundation.Canvas(Modifier.size(14.dp)) {
                        val k = size.width / 24f
                        val path = androidx.compose.ui.graphics.vector.PathParser()
                            .parsePathString("M12 2a7 7 0 0 0-7 7c0 5 7 13 7 13s7-8 7-13a7 7 0 0 0-7-7zm0 9.5A2.5 2.5 0 1 1 12 6.5a2.5 2.5 0 0 1 0 5z").toPath()
                        scale(k, k, androidx.compose.ui.geometry.Offset.Zero) { drawPath(path, p.tx.copy(alpha = 0.8f)) }
                    }
                    Spacer(Modifier.width(4.dp))
                }
                T(city?.let { displayName(it) } ?: "天色天气", 19.sp, weight = FontWeight.SemiBold, maxLines = 1)
            }
            // 第二行固定高度：切换时顶栏高度不变，避免列表位移导致来回触发而闪烁
            Box(Modifier.padding(top = 3.dp).height(15.dp), contentAlignment = Alignment.Center) {
                androidx.compose.animation.Crossfade(scrolled && weather != null, animationSpec = tween(200), label = "sub") { sub ->
                    if (sub && weather != null) {
                        T("${weather.temp}° · ${weather.cond} · ${weather.hi}°/${weather.lo}°", 12.sp, p.mu, maxLines = 1)
                    } else {
                        Row(Modifier.height(15.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (favs.size > 1) favs.forEach { f ->
                                val on = f.id == city?.id
                                Box(Modifier.width(if (on) 12.dp else 5.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (on) p.tx else p.ln))
                            }
                        }
                    }
                }
            }
        }
        Box {
            Box(Modifier.size(40.dp).clip(CircleShape).clickable { onMenu(!menu) }, contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(Modifier.size(20.dp)) {
                    val k = size.width / 24f
                    listOf(5f, 12f, 19f).forEach { x -> drawCircle(p.tx, 1.9f * k, androidx.compose.ui.geometry.Offset(x * k, 12 * k)) }
                }
            }
            DropdownMenu(menu, onDismissRequest = { onMenu(false) }, modifier = Modifier.background(p.bg2)) {
                DropdownMenuItem(text = { T("分享", 15.sp) }, onClick = { onMenu(false); onShare() })
                DropdownMenuItem(text = { T("设置", 15.sp) }, onClick = { onMenu(false); onSettings() })
            }
        }
    }
}

@Composable
private fun EmptyState(locating: Boolean, onLocate: () -> Unit, onAdd: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        T(if (locating) "正在定位…" else "还没有城市", 17.sp, weight = FontWeight.Medium)
        T(if (locating) "第一次打开需要允许定位权限" else "定位当前位置,或者搜索添加你关心的城市", 14.sp, p.mu, modifier = Modifier.padding(top = 8.dp), align = TextAlign.Center)
        if (!locating) {
            Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.clip(RoundedCornerShape(999.dp)).background(p.ac).clickable(onClick = onLocate).padding(horizontal = 18.dp, vertical = 10.dp)) {
                    T("定位当前城市", 15.sp, p.bg2, FontWeight.SemiBold)
                }
                Box(
                    Modifier.clip(RoundedCornerShape(999.dp)).border1(p.ln).clickable(onClick = onAdd).padding(horizontal = 18.dp, vertical = 10.dp)
                ) { T("添加城市", 15.sp) }
            }
        }
    }
}

private fun Modifier.border1(c: Color) = this.then(Modifier.border(1.dp, c, RoundedCornerShape(999.dp)))

@Composable
private fun CityPage(vm: MainViewModel, city: City, state: LazyListState, onRadar: () -> Unit) {
    val p = LocalPalette.current
    val w = vm.weather[city.id]
    val st = vm.status[city.id]
    val at = vm.fetchedAt[city.id]
    val pull = rememberPullToRefreshState()
    if (pull.isRefreshing) {
        LaunchedEffect(true) { vm.ensureLoaded(city, true) }
        LaunchedEffect(Unit) { delay(25_000); pull.endRefresh() }
    }
    LaunchedEffect(st) { if (st != "loading" && pull.isRefreshing) pull.endRefresh() }

    Box(Modifier.fillMaxSize().nestedScroll(pull.nestedScrollConnection)) {
        LazyColumn(
            Modifier.fillMaxSize(), state = state,
            contentPadding = PaddingValues(
                start = 20.dp, end = 20.dp,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + TOP_BAR_H,
                bottom = 36.dp,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (w != null) {
                item("info") { Box(Modifier.widthIn(max = 520.dp)) { DayInfoCard(w) } }
                item("alerts") { Box(Modifier.widthIn(max = 520.dp)) { AlertsCard(w) } }
                item("rain") { Box(Modifier.widthIn(max = 520.dp)) { MinutelyRainCard(w) } }
                item("hourly") { Box(Modifier.widthIn(max = 520.dp)) { HourlyCard(w) } }
                item("daily") { Box(Modifier.widthIn(max = 520.dp)) { DailyForecastCard(w, vm.weekMode, vm::setWeekModeTo) } }
                item("aqi") { Box(Modifier.widthIn(max = 520.dp)) { AirQualityCard(w) } }
                item("wind") { Box(Modifier.widthIn(max = 520.dp)) { WindCard(w) } }
                item("life") { Box(Modifier.widthIn(max = 520.dp)) { LifeIndexCard(w) } }
                item("now") { Box(Modifier.widthIn(max = 520.dp)) { NowDetailsCard(w) } }
                item("sky") { Box(Modifier.widthIn(max = 520.dp)) { SkyColorCard(w) } }
                item("sun") { Box(Modifier.widthIn(max = 520.dp)) { SunMoonCard(w) } }
                item("radar") {
                    Box(Modifier.widthIn(max = 520.dp)) {
                        WCard(onClick = onRadar) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                WIcon("radar", p.ac, 22.dp, animate = false)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    T("降雨雷达", 15.sp, weight = FontWeight.Medium)
                                    T("过去 2 小时降雨回放", 12.sp, p.mu)
                                }
                                T("›", 18.sp, p.mu)
                            }
                        }
                    }
                }
            } else {
                item("placeholder") {
                    Column(Modifier.fillMaxWidth().padding(vertical = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        T(
                            if (st == "error") "暂时拿不到${city.name}的天气,下拉重试" else "正在获取${city.name}的天气…",
                            14.sp, p.mu, align = TextAlign.Center,
                        )
                        if (st == "error") {
                            Box(
                                Modifier.padding(top = 16.dp).clip(RoundedCornerShape(999.dp)).background(p.ln)
                                    .clickable { vm.ensureLoaded(city, true) }.padding(horizontal = 18.dp, vertical = 8.dp)
                            ) { T("重试", 14.sp) }
                        }
                    }
                }
            }
            item("footer") {
                val text = when {
                    st == "loading" && at == null -> "正在获取实时天气…"
                    at != null -> "${fmtClock(at)} 更新" +
                        when (st) { "error" -> " · 离线"; "loading" -> " · 刷新中…"; else -> "" }
                    else -> "网络异常,暂无数据"
                }
                T(text, 12.sp, p.mu, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 24.dp).navigationBarsPadding())
            }
        }
        if (pull.isRefreshing || pull.progress > 0f) {
            PullToRefreshContainer(pull, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = TOP_BAR_H), containerColor = p.bg2, contentColor = p.ac)
        }
    }
}
