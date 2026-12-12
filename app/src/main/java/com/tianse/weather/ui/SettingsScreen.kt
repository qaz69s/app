package com.tianse.weather.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tianse.weather.BuildConfig
import kotlinx.coroutines.launch

/** 设置页（键与语义同 Web 版 SettingsSheet）。 */
@Composable
fun SettingsScreen(vm: MainViewModel, onClose: () -> Unit, ensureNotifPermission: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = vm.settings
    val mainCity = vm.favs.firstOrNull()?.let { displayName(it) } ?: ""
    var host by remember { mutableStateOf(s.qwHost) }
    var key by remember { mutableStateOf(s.qwKey) }
    var notifyMsg by remember { mutableStateOf("") }
    var rainMsg by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.bg1, p.bg2))).clickable(enabled = false) {}
            .statusBarsPadding().navigationBarsPadding().imePadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            T("设置", 19.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            T("完成", 15.sp, p.ac, FontWeight.Medium, modifier = Modifier.clickable(onClick = onClose).padding(horizontal = 8.dp, vertical = 6.dp))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
            Group {
                SwitchRow("动画效果", "天气背景、动态图标和切换动画", s.fx) { vm.updateSettings(s.copy(fx = it)) }
                SwitchRow("桌面图标随天气", "回到桌面后按主城市天气切换图标(部分桌面会短暂刷新)", s.dynIcon) { vm.updateSettings(s.copy(dynIcon = it)) }
                SwitchRow("每日天气推送", "每天定时推送${mainCity}的天气和穿衣带伞建议", s.notify) {
                    vm.updateSettings(s.copy(notify = it)); if (it) ensureNotifPermission()
                }
                if (s.notify) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        T("推送时间", 15.sp, modifier = Modifier.weight(1f))
                        T(s.notifyTime, 15.sp, p.ac, mono = true, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(p.ln).clickable {
                            val (h, m) = s.notifyTime.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 7) to (it.getOrNull(1)?.toIntOrNull() ?: 30) }
                            TimePickerDialog(ctx, { _, hh, mm ->
                                vm.updateSettings(vm.settings.copy(notifyTime = String.format(java.util.Locale.US, "%02d:%02d", hh, mm)))
                            }, h, m, true).show()
                        }.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                    ActionRow(notifyMsg.ifEmpty { "立即发一条看看效果" }, "测试推送") {
                        ensureNotifPermission()
                        notifyMsg = "发送中…"
                        scope.launch { notifyMsg = vm.testNotify() }
                    }
                }
                SwitchRow("降雨提醒", "约每 30 分钟检查一次,${mainCity}两小时内要下雨时通知你(23:00~7:00 免打扰)", s.rainAlert) {
                    vm.updateSettings(s.copy(rainAlert = it)); if (it) ensureNotifPermission()
                }
                if (s.rainAlert) {
                    ActionRow(rainMsg.ifEmpty { "现在检查一次" }, "检查降雨") {
                        ensureNotifPermission()
                        rainMsg = "检查中…"
                        scope.launch { rainMsg = vm.testRain() }
                    }
                }
            }

            SectionTitle("短时降水数据源")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Triple("qw", "和风天气", "雷达临近 · 5 分钟 · 仅国内"), Triple("om", "Open-Meteo", "模型插值 · 15 分钟 · 全球")).forEach { (id, name, desc) ->
                    val on = s.rainSrc == id
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) p.ln else Color.Transparent)
                            .border(1.dp, if (on) p.ac else p.ln, RoundedCornerShape(12.dp))
                            .clickable { vm.updateSettings(s.copy(rainSrc = id)) }.padding(12.dp)
                    ) {
                        T(name, 15.sp, weight = FontWeight.Medium)
                        T(desc, 12.sp, p.mu, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
            if (s.rainSrc == "qw" && !s.hasQw) {
                T("填好下面的和风 Key 后生效,未填或在境外时自动用 Open-Meteo。", 12.sp, p.mu, modifier = Modifier.padding(top = 8.dp))
            }

            SectionTitle("和风天气 Key(预警 + 分钟级降水)")
            T("在 console.qweather.com 免费注册,「设置」里复制 API Host,「项目管理」里创建 API KEY。", 12.sp, p.mu, lineHeight = 18.sp)
            Field(host, { host = it }, "API Host,如 abc123.qweatherapi.com", false)
            Field(key, { key = it }, "API KEY", true)
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.clip(RoundedCornerShape(999.dp)).background(p.ac).clickable {
                    vm.updateSettings(s.copy(qwHost = host.trim(), qwKey = key.trim())); vm.showToast("已保存")
                }.padding(horizontal = 20.dp, vertical = 9.dp)) { T("保存", 15.sp, p.bg2, FontWeight.SemiBold) }
                if (s.qwHost.isNotEmpty() || s.qwKey.isNotEmpty()) {
                    Box(Modifier.clip(RoundedCornerShape(999.dp)).border(1.dp, p.ln, RoundedCornerShape(999.dp)).clickable {
                        host = ""; key = ""; vm.updateSettings(s.copy(qwHost = "", qwKey = ""))
                    }.padding(horizontal = 20.dp, vertical = 9.dp)) { T("清除", 15.sp) }
                }
            }

            T(
                "小组件:长按桌面空白处 → 小组件(或“插件”)→ 找到「天色天气」,有 2×2、4×1 横条、4×2 带 12 小时曲线三种尺寸,都会显示空气质量。\n" +
                    "数据来源:Open-Meteo(天气、空气质量、城市搜索),和风天气(预警、分钟级降水),BigDataCloud(定位地名),RainViewer(雷达),高德地图(底图)。\n" +
                    "空气质量按国标 HJ 633 由 PM2.5、PM10、O₃、NO₂、SO₂、CO 换算。\n" +
                    "天色、黄金/蓝调时刻、火烧云指数、农历与节气均在本机推算;生活指数为规则估算,仅供参考。\n" +
                    "天色天气 v${BuildConfig.VERSION_NAME}(原生版)",
                12.sp, p.mu, lineHeight = 19.sp, modifier = Modifier.padding(top = 28.dp),
            )
        }
    }
}

@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.card).padding(horizontal = 14.dp, vertical = 4.dp), content = content)
}

@Composable
private fun SectionTitle(t: String) = T(t, 13.sp, LocalPalette.current.mu, FontWeight.Medium, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))

@Composable
private fun SwitchRow(title: String, desc: String?, value: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            T(title, 15.sp)
            if (desc != null) T(desc, 12.sp, p.mu, modifier = Modifier.padding(top = 2.dp), lineHeight = 17.sp)
        }
        Switch(
            value, onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = p.ac, checkedThumbColor = p.bg2, uncheckedTrackColor = p.ln,
                uncheckedThumbColor = p.mu, uncheckedBorderColor = p.ln,
            ),
        )
    }
}

@Composable
private fun ActionRow(text: String, button: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        T(text, 13.sp, p.mu, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Box(Modifier.clip(RoundedCornerShape(999.dp)).border(1.dp, p.ac, RoundedCornerShape(999.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp)) {
            T(button, 13.sp, p.ac)
        }
    }
}

@Composable
private fun Field(v: String, on: (String) -> Unit, hint: String, secret: Boolean) {
    val p = LocalPalette.current
    Box(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.ln).padding(horizontal = 12.dp, vertical = 11.dp)) {
        if (v.isEmpty()) T(hint, 14.sp, p.mu)
        BasicTextField(
            v, on, singleLine = true, textStyle = TextStyle(color = p.tx, fontSize = 14.sp, fontFamily = Mono),
            cursorBrush = SolidColor(p.ac),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else KeyboardType.Uri, autoCorrect = false),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
