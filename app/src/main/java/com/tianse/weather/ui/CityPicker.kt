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
    LaunchedEffect(Unit) {
        delay(250)  // 等进场动画
        runCatching { focus.requestFocus(); kb?.show() }
    }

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
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.bg1, p.bg2))).clickable(enabled = false) {}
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
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.ln).padding(horizontal = 14.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (q.isEmpty()) T("搜索城市", 16.sp, p.mu)
                        inner()
                    }
                },
            )
            T("取消", 15.sp, p.mu, modifier = Modifier.clickable { q = ""; editing = false; kb?.hide(); onClose() }.padding(horizontal = 10.dp, vertical = 6.dp))
        }
        val t = q.trim()
        if (t.isNotEmpty()) {
            if (state != "idle") T(if (state == "loading") "搜索中…" else "网络异常", 13.sp, p.mu, modifier = Modifier.padding(top = 12.dp))
            LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
                items(results, key = { it.id }) { c ->
                    CityRow(c, vm, showDistrict = true, onClick = { kb?.hide(); vm.addCity(c); q = ""; onClose() })
                }
                if (state == "idle" && results.isEmpty()) item { T("没有找到「$t」", 14.sp, p.mu, modifier = Modifier.padding(vertical = 24.dp)) }
            }
        } else {
            Row(
                Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.ln)
                    .clickable(enabled = !vm.locating) { onLocate(); onClose() }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WIcon("locate", p.ac, 18.dp, animate = false)
                Spacer(Modifier.width(10.dp))
                T(if (vm.locating) "正在定位…" else if (vm.favs.any { it.loc }) "重新定位当前位置" else "定位当前城市", 15.sp)
            }
            Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                T("我的城市", 13.sp, p.mu, modifier = Modifier.weight(1f))
                T(if (editing) "完成" else "编辑", 15.sp, p.mu, modifier = Modifier.clickable { editing = !editing }.padding(horizontal = 6.dp, vertical = 4.dp))
            }
            LazyColumn(Modifier.fillMaxSize()) {
                val favs = vm.favs
                items(favs, key = { it.id }) { c ->
                    val i = favs.indexOf(c)
                    CityRow(c, vm, showDistrict = false, onClick = { vm.select(c.id); editing = false; onClose() }) {
                        if (editing) {
                            Row {
                                Act("↑", i > 0) { vm.moveCity(c.id, -1) }
                                Act("↓", i < favs.size - 1) { vm.moveCity(c.id, 1) }
                                Act("删除", favs.size > 1) { vm.removeCity(c.id) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Act(label: String, enabled: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    T(label, 15.sp, if (enabled) p.mu else p.mu.copy(alpha = 0.35f), modifier = Modifier.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp))
}

@Composable
private fun CityRow(c: City, vm: MainViewModel, showDistrict: Boolean, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    val p = LocalPalette.current
    val b = vm.briefs[c.id]
    val selected = c.id == vm.currentId
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(12.dp))
            .background(if (selected && !showDistrict) p.ln.copy(alpha = p.ln.alpha * 0.6f) else androidx.compose.ui.graphics.Color.Transparent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T((if (c.loc) "◎ " else "") + c.name, 16.sp, weight = FontWeight.Medium, maxLines = 1)
                if ((showDistrict || c.loc) && c.district.isNotEmpty()) T(c.district, 12.sp, p.mu, maxLines = 1)
            }
            T(b?.cond ?: "", 13.sp, p.mu)
            Spacer(Modifier.width(10.dp))
            T(b?.let { "${it.temp}°" } ?: "", 18.sp, mono = true)
        }
        trailing()
    }
}
