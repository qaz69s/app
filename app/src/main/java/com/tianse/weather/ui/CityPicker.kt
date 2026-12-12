package com.tianse.weather.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.weather.data.City
import com.tianse.weather.data.WeatherApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 城市管理：搜索（Open-Meteo 地理编码）、定位、收藏排序与删除。 */
@Composable
fun CityPickerScreen(vm: MainViewModel, onClose: () -> Unit, onLocate: () -> Unit) {
    val p = LocalPalette.current
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<City>>(emptyList()) }
    var state by remember { mutableStateOf("idle") }
    var editing by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current

    LaunchedEffect(q) {
        val t = q.trim()
        if (t.isEmpty()) { results = emptyList(); state = "idle"; return@LaunchedEffect }
        state = "loading"
        delay(350)
        state = try {
            results = withContext(Dispatchers.IO) { WeatherApi.searchCities(t) }
            "idle"
        } catch (e: Exception) {
            "error"
        }
    }

    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.bg1, p.bg2))).blockTouches()
            .statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                q, { q = it }, singleLine = true,
                textStyle = TextStyle(color = p.tx, fontSize = 16.sp),
                cursorBrush = SolidColor(p.ac),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { kb?.hide() }),
                modifier = Modifier.weight(1f).focusRequester(focus),
                decorationBox = { inner ->
                    Row(
                        Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(23.dp)).background(p.ln).padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WIcon("search", p.mu, 18.dp, animate = false)
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.weight(1f)) {
                            if (q.isEmpty()) T("搜索城市", 16.sp, p.mu)
                            inner()
                        }
                        if (q.isNotEmpty()) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(17.dp)).clickable { q = "" }, contentAlignment = Alignment.Center) {
                                WIcon("x", p.mu, 16.dp, animate = false)
                            }
                        }
                    }
                },
            )
            Spacer(Modifier.width(10.dp))
            // 定位按钮
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(23.dp)).background(p.ln)
                    .clickable(enabled = !vm.locating) { kb?.hide(); onLocate(); onClose() },
                contentAlignment = Alignment.Center,
            ) { WIcon("locate", p.ac, 20.dp, animate = vm.locating) }
        }
        val t = q.trim()
        if (t.isNotEmpty()) {
            if (state != "idle") T(if (state == "loading") "搜索中…" else "网络异常", 13.sp, p.mu, modifier = Modifier.padding(start = 4.dp, top = 14.dp))
            LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
                items(results, key = { it.id }) { c ->
                    ResultRow(c) { kb?.hide(); vm.addCity(c); q = ""; onClose() }
                }
                if (state == "idle" && results.isEmpty()) item { T("没有找到「$t」", 14.sp, p.mu, modifier = Modifier.padding(start = 4.dp, top = 20.dp)) }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T("我的城市", 13.sp, p.mu, modifier = Modifier.weight(1f).padding(start = 4.dp))
                if (vm.favs.size > 1) T(if (editing) "完成" else "编辑", 14.sp, if (editing) p.ac else p.mu, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { editing = !editing }.padding(horizontal = 6.dp, vertical = 4.dp))
            }
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val favs = vm.favs
                items(favs, key = { it.id }) { c ->
                    val i = favs.indexOf(c)
                    CityRow(c, vm, onClick = { if (!editing) { vm.select(c.id); onClose() } }) {
                        if (editing) {
                            Row {
                                Act("↑", i > 0) { vm.moveCity(c.id, -1) }
                                Act("↓", i < favs.size - 1) { vm.moveCity(c.id, 1) }
                                Act("删除", favs.size > 1, danger = true) { vm.removeCity(c.id) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(c: City, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp)) {
        T(c.name, 16.sp, weight = FontWeight.Medium, maxLines = 1)
        if (c.district.isNotEmpty()) T(c.district, 12.sp, p.mu, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun Act(label: String, enabled: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    val col = if (danger) androidx.compose.ui.graphics.Color(0xFFFF7A6B) else p.tx
    T(label, 15.sp, if (enabled) col else p.mu.copy(alpha = 0.35f), modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp))
}

@Composable
private fun CityRow(c: City, vm: MainViewModel, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    val p = LocalPalette.current
    val b = vm.briefs[c.id]
    val selected = c.id == vm.currentId
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.ln.copy(alpha = p.ln.alpha * 0.7f))
            .clickable(onClick = onClick).padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(c.name, 17.sp, if (selected) p.ac else p.tx, FontWeight.Medium, maxLines = 1)
                if (c.loc) { Spacer(Modifier.width(6.dp)); WIcon("locate", p.mu, 13.dp, animate = false) }
            }
            val sub = listOfNotNull(c.district.takeIf { c.loc && it.isNotEmpty() }, b?.cond).joinToString(" · ")
            if (sub.isNotEmpty()) T(sub, 12.sp, p.mu, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
        }
        T(b?.let { "${it.temp}°" } ?: "", 26.sp, weight = FontWeight.Light, mono = true)
        trailing()
    }
}
